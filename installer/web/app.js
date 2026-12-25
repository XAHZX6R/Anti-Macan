/**
 * Интерфейс локального WebADB-установщика «Анти-Макан».
 * Строгий CSP: без inline-скриптов/стилей, только безопасный textContent и без записи данных в браузерное хранилище.
 */

import {
  AdbSession,
  generateEphemeralRsaIdentity,
  installAntiMacan,
} from './adb-protocol.js';
import { isWebUsbSupported, openWebUsbAdbTransport } from './adb-webusb.js';
import { CAR_GUIDES } from './car-guides.js';

const els = {
  browserDot: document.getElementById('browser-dot'),
  browserStatusText: document.getElementById('browser-status-text'),
  modeTabs: Array.from(document.querySelectorAll('.mode-tab')),
  paneUsb: document.getElementById('pane-usb'),
  paneWifi: document.getElementById('pane-wifi'),
  paneFlash: document.getElementById('pane-flash'),
  apkStatusText: document.getElementById('apk-status-text'),
  apkFileInput: document.getElementById('apk-file-input'),
  installUsbBtn: document.getElementById('install-usb-btn'),
  installBtnTitle: document.getElementById('install-btn-title'),
  installBtnSub: document.getElementById('install-btn-sub'),
  usbFallbackNote: document.getElementById('usb-fallback-note'),
  progressPct: document.getElementById('progress-pct'),
  installLog: document.getElementById('install-log'),
  copyCmdBtn: document.getElementById('copy-cmd-btn'),
  manualAdbCmd: document.getElementById('manual-adb-cmd'),
  copyFeedback: document.getElementById('copy-feedback'),
  brandChips: document.getElementById('brand-chips'),
  guideCount: document.getElementById('guide-count'),
  guideBrand: document.getElementById('guide-brand'),
  guideRec: document.getElementById('guide-rec'),
  guideModels: document.getElementById('guide-models'),
  guideSteps: document.getElementById('guide-steps'),
  guideNote: document.getElementById('guide-note'),
};

let selectedApkBytes = null;
let selectedApkName = 'Anti-Macan.apk';
let isInstalling = false;

function appendLog(message, kind = 'normal') {
  const line = document.createElement('div');
  line.className = kind === 'error'
    ? 'oled-line oled-err'
    : (kind === 'muted' ? 'oled-line oled-muted' : 'oled-line');
  const time = new Date().toLocaleTimeString('ru-RU', { hour12: false });
  line.textContent = `[${time}] ${message}`;
  els.installLog.appendChild(line);
  els.installLog.scrollTop = els.installLog.scrollHeight;
}

function clearLog() {
  while (els.installLog.firstChild) {
    els.installLog.removeChild(els.installLog.firstChild);
  }
}

function setActiveStep(stepNum, doneAll = false) {
  for (let i = 1; i <= 4; i += 1) {
    const node = document.getElementById(`step-${i}`);
    if (!node) continue;
    node.classList.remove('is-active', 'is-done');
    if (doneAll || i < stepNum) {
      node.classList.add('is-done');
    } else if (i === stepNum) {
      node.classList.add('is-active');
    }
  }
}

function selectMode(mode) {
  const panes = {
    usb: els.paneUsb,
    wifi: els.paneWifi,
    flash: els.paneFlash,
  };
  for (const tab of els.modeTabs) {
    const active = tab.dataset.mode === mode;
    tab.classList.toggle('is-active', active);
    tab.setAttribute('aria-selected', active ? 'true' : 'false');
  }
  for (const [key, pane] of Object.entries(panes)) {
    const active = key === mode;
    pane.hidden = !active;
    pane.classList.toggle('is-active', active);
  }
}

function renderBrandGuide(guideId) {
  const guide = CAR_GUIDES.find((g) => g.id === guideId) || CAR_GUIDES[0];
  Array.from(els.brandChips.children).forEach((btn) => {
    const active = btn.dataset.guideId === guide.id;
    btn.classList.toggle('is-active', active);
    btn.setAttribute('aria-selected', active ? 'true' : 'false');
  });
  els.guideBrand.textContent = guide.brand;
  els.guideRec.textContent = guide.recommended;
  els.guideModels.textContent = guide.models;
  while (els.guideSteps.firstChild) {
    els.guideSteps.removeChild(els.guideSteps.firstChild);
  }
  for (const stepText of guide.steps) {
    const li = document.createElement('li');
    li.textContent = stepText;
    els.guideSteps.appendChild(li);
  }
  els.guideNote.textContent = guide.note;
}

function initBrandChips() {
  els.guideCount.textContent = `[${CAR_GUIDES.length}]`;
  for (const guide of CAR_GUIDES) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'brand-chip';
    btn.setAttribute('role', 'tab');
    btn.dataset.guideId = guide.id;
    btn.textContent = guide.brand;
    btn.addEventListener('click', () => renderBrandGuide(guide.id));
    els.brandChips.appendChild(btn);
  }
  renderBrandGuide(CAR_GUIDES[0].id);
}

async function resolveApkBytes() {
  if (selectedApkBytes) {
    return selectedApkBytes;
  }
  const resp = await fetch('Anti-Macan.apk', { cache: 'no-store' });
  if (!resp.ok) {
    throw new Error('Не найден Anti-Macan.apk рядом со страницей. Нажмите «Выбрать свой APK» и укажите скачанный файл.');
  }
  const buf = await resp.arrayBuffer();
  return new Uint8Array(buf);
}

async function runUsbInstall() {
  if (isInstalling) return;
  isInstalling = true;
  els.installUsbBtn.disabled = true;
  els.progressPct.textContent = '0%';
  setActiveStep(1);
  clearLog();

  let transport = null;
  try {
    const apkBytes = await resolveApkBytes();
    appendLog(`Загружен ${selectedApkName} (${Math.round(apkBytes.length / 1024)} КБ)`, 'muted');

    transport = await openWebUsbAdbTransport();
    appendLog(`USB-устройство: ${transport.deviceName}`);

    const identity = await generateEphemeralRsaIdentity();
    const session = new AdbSession(transport, identity, (msg) => appendLog(msg));

    await installAntiMacan(session, apkBytes, {
      onStage(stage, label) {
        setActiveStep(stage, stage === 4);
        els.installBtnTitle.textContent = stage === 4 ? 'Готово — Анти-Макан установлен!' : label;
        appendLog(label);
      },
      onProgress(sent, total) {
        const pct = total > 0 ? Math.min(100, Math.round((sent / total) * 100)) : 0;
        els.progressPct.textContent = `${pct}%`;
      },
    });
    els.installBtnSub.textContent = 'Можно отключить кабель — фильтр уже работает и сам поднимется с зажиганием';
  } catch (err) {
    setActiveStep(0);
    const msg = err && err.message ? err.message : 'Не удалось завершить установку';
    appendLog(`Ошибка: ${msg}`, 'error');
    els.installBtnTitle.textContent = 'Повторить подключение и установку';
    els.installBtnSub.textContent = 'Проверьте режим отладки ADB и нажмите ещё раз';
  } finally {
    if (transport) {
      await transport.close().catch(() => {});
    }
    els.installUsbBtn.disabled = false;
    isInstalling = false;
  }
}

async function copyManualCommands() {
  const text = els.manualAdbCmd.textContent;
  try {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      await navigator.clipboard.writeText(text);
      els.copyFeedback.textContent = 'Команды скопированы в буфер обмена.';
      return;
    }
  } catch {
    // fallback выделением текста ниже
  }
  const range = document.createRange();
  range.selectNodeContents(els.manualAdbCmd);
  const sel = window.getSelection();
  if (sel) {
    sel.removeAllRanges();
    sel.addRange(range);
  }
  els.copyFeedback.textContent = 'Текст команд выделен — нажмите Ctrl+C / ⌘+C.';
}

function init() {
  const supported = isWebUsbSupported();
  if (supported) {
    els.browserDot.classList.add('is-ready');
    els.browserStatusText.textContent = 'WEBUSB ГОТОВ';
  } else {
    els.browserStatusText.textContent = 'НЕТ WEBUSB';
    els.installUsbBtn.disabled = true;
    els.usbFallbackNote.hidden = false;
    els.usbFallbackNote.textContent = 'Этот браузер не поддерживает прямое подключение USB (например, Safari или Firefox). Откройте страницу в Chrome, Edge или Яндекс.Браузере либо перейдите во вкладку «По Wi-Fi без кабеля».';
  }

  for (const tab of els.modeTabs) {
    tab.addEventListener('click', () => selectMode(tab.dataset.mode));
  }

  els.apkFileInput.addEventListener('change', async (ev) => {
    const file = ev.target.files && ev.target.files[0];
    if (!file) return;
    if (!file.name.toLowerCase().endsWith('.apk')) {
      els.apkStatusText.textContent = 'Выберите файл с расширением .apk';
      return;
    }
    const buf = await file.arrayBuffer();
    selectedApkBytes = new Uint8Array(buf);
    selectedApkName = file.name;
    els.apkStatusText.textContent = `Выбран: ${file.name} (${Math.round(file.size / 1024)} КБ)`;
    appendLog(`Выбран локальный файл: ${file.name}`, 'muted');
  });

  els.installUsbBtn.addEventListener('click', runUsbInstall);
  els.copyCmdBtn.addEventListener('click', copyManualCommands);
  initBrandChips();
}

init();
