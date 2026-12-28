#!/usr/bin/env node
/**
 * Генератор оффлайн-ключей Anti-Macan GT Edition (EC P-256 / SHA256withECDSA).
 * Приватный ключ и реестр заказов хранятся СТРОГО вне репозитория (~/.config/antimacan-signing/).
 * Жёсткий лимит: 3 уникальных устройства (машина + телефон + ТВ) на 1 заказ/донат.
 */
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

export const ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
export const MAX_DEVICES_PER_ORDER = 3;

const ALLOWED_SET = new Set(ALPHABET.split(''));

export function resolveSigningDir() {
  const override = process.env.ANTIMACAN_SIGNING_DIR;
  if (override && override.trim()) {
    return path.resolve(override.trim());
  }
  return path.join(os.homedir(), '.config', 'antimacan-signing');
}

export function normalizeDevice8(raw) {
  if (!raw || typeof raw !== 'string') {
    return '';
  }
  let s = raw.trim().toUpperCase().replace(/[\s\-_]/g, '');
  if (s.startsWith('AM') && s.length === 10) {
    s = s.slice(2);
  }
  if (s.length !== 8) {
    return '';
  }
  for (const ch of s) {
    if (!ALLOWED_SET.has(ch)) {
      return '';
    }
  }
  return s;
}

export function formatDeviceCode(device8) {
  const d = normalizeDevice8(device8);
  if (!d) {
    return '';
  }
  return `AM-${d.slice(0, 4)}-${d.slice(4, 8)}`;
}

export function sanitizeBadge(raw) {
  if (!raw || typeof raw !== 'string') {
    return '';
  }
  const cleaned = raw.replace(/[\r\n\t|]/g, ' ').replace(/\s+/g, ' ').trim();
  return cleaned.length > 28 ? cleaned.slice(0, 28).trim() : cleaned;
}

function keyPaths(dir) {
  return {
    privPath: path.join(dir, 'gt_license_private.pem'),
    pubPath: path.join(dir, 'gt_license_public.spki.b64'),
    ordersPath: path.join(dir, 'gt_orders.json'),
  };
}

function ensureDir(dir) {
  fs.mkdirSync(dir, { recursive: true, mode: 0o700 });
}

function atomicWrite(filePath, content) {
  const tmpPath = `${filePath}.tmp.${process.pid}`;
  fs.writeFileSync(tmpPath, content, { encoding: 'utf8', mode: 0o600 });
  fs.renameSync(tmpPath, filePath);
}

export function initKeyPair(dir = resolveSigningDir()) {
  ensureDir(dir);
  const { privPath, pubPath } = keyPaths(dir);
  if (fs.existsSync(privPath) && fs.existsSync(pubPath)) {
    return {
      publicKeySpkiB64: fs.readFileSync(pubPath, 'utf8').trim(),
      created: false,
    };
  }
  if (fs.existsSync(privPath) && !fs.existsSync(pubPath)) {
    const privPem = fs.readFileSync(privPath, 'utf8');
    const pubDer = crypto.createPublicKey(privPem).export({ type: 'spki', format: 'der' });
    const pubB64 = pubDer.toString('base64');
    atomicWrite(pubPath, `${pubB64}\n`);
    return { publicKeySpkiB64: pubB64, created: false };
  }
  const { privateKey, publicKey } = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
  const privPem = privateKey.export({ type: 'pkcs8', format: 'pem' });
  const pubDer = publicKey.export({ type: 'spki', format: 'der' });
  const pubB64 = pubDer.toString('base64');
  atomicWrite(privPath, privPem);
  atomicWrite(pubPath, `${pubB64}\n`);
  return { publicKeySpkiB64: pubB64, created: true };
}

function loadOrders(ordersPath) {
  if (!fs.existsSync(ordersPath)) {
    return {};
  }
  const raw = fs.readFileSync(ordersPath, 'utf8').trim();
  if (!raw) {
    return {};
  }
  const parsed = JSON.parse(raw);
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new Error('Повреждён файл реестра заказов gt_orders.json');
  }
  return parsed;
}

export function issueLicense({
  orderId,
  deviceCode,
  badge = '',
  dir = resolveSigningDir(),
  nowEpochSec = Math.floor(Date.now() / 1000),
}) {
  const cleanOrder = String(orderId || '').trim();
  if (!cleanOrder || cleanOrder.length > 80) {
    throw new Error('Укажите корректный --order <id_заказа>');
  }
  const device8 = normalizeDevice8(deviceCode);
  if (!device8) {
    throw new Error('Неверный формат кода устройства. Ожидается AM-XXXX-XXXX');
  }

  ensureDir(dir);
  const { privPath, ordersPath } = keyPaths(dir);
  if (!fs.existsSync(privPath)) {
    throw new Error('Ключ подписи не найден. Сначала выполните: node scripts/gt-keygen.mjs init-key');
  }

  const orders = loadOrders(ordersPath);
  const nowIso = new Date(nowEpochSec * 1000).toISOString();
  const existing = orders[cleanOrder] || {
    devices: [],
    createdAt: nowIso,
    updatedAt: nowIso,
  };
  if (!Array.isArray(existing.devices)) {
    existing.devices = [];
  }

  const alreadyBound = existing.devices.includes(device8);
  if (!alreadyBound && existing.devices.length >= MAX_DEVICES_PER_ORDER) {
    const err = new Error(
      `LIMIT_EXCEEDED: Заказ ${cleanOrder} уже использовал ${MAX_DEVICES_PER_ORDER} из ${MAX_DEVICES_PER_ORDER} активаций (машина + телефон + ТВ)`,
    );
    err.exitCode = 2;
    throw err;
  }

  if (!alreadyBound) {
    existing.devices.push(device8);
  }
  existing.updatedAt = nowIso;
  orders[cleanOrder] = existing;
  atomicWrite(ordersPath, `${JSON.stringify(orders, null, 2)}\n`);

  const cleanBadge = sanitizeBadge(badge);
  const payload = `v1|${device8}|${Math.floor(nowEpochSec)}|${cleanBadge}`;
  const privPem = fs.readFileSync(privPath, 'utf8');
  const sigDer = crypto.sign('sha256', Buffer.from(payload, 'utf8'), privPem);

  const payloadB64Url = Buffer.from(payload, 'utf8').toString('base64url');
  const sigB64Url = sigDer.toString('base64url');
  return {
    key: `AMGT1.${payloadB64Url}.${sigB64Url}`,
    deviceCode: formatDeviceCode(device8),
    usedSlots: existing.devices.length,
    maxSlots: MAX_DEVICES_PER_ORDER,
    reissued: alreadyBound,
  };
}

export function getOrderStatus(orderId, dir = resolveSigningDir()) {
  const cleanOrder = String(orderId || '').trim();
  if (!cleanOrder) {
    throw new Error('Укажите --order <id_заказа>');
  }
  const { ordersPath } = keyPaths(dir);
  const orders = loadOrders(ordersPath);
  const entry = orders[cleanOrder];
  const devices = entry && Array.isArray(entry.devices) ? entry.devices.map(formatDeviceCode) : [];
  return {
    orderId: cleanOrder,
    usedSlots: devices.length,
    maxSlots: MAX_DEVICES_PER_ORDER,
    devices,
  };
}

function parseFlag(args, name) {
  const idx = args.indexOf(name);
  if (idx === -1 || idx + 1 >= args.length) {
    return '';
  }
  return args[idx + 1];
}

function runCli() {
  const args = process.argv.slice(2);
  const cmd = args[0] || '';
  if (cmd === 'init-key') {
    const res = initKeyPair();
    console.log(`PUBLIC_KEY_SPKI_B64=${res.publicKeySpkiB64}`);
    console.log(`KEY_STATUS=${res.created ? 'CREATED' : 'EXISTS'}`);
    return;
  }
  if (cmd === 'issue') {
    const orderId = parseFlag(args, '--order');
    const deviceCode = parseFlag(args, '--device');
    const badge = parseFlag(args, '--badge');
    const res = issueLicense({ orderId, deviceCode, badge });
    console.log(res.key);
    console.log(`DEVICE=${res.deviceCode}`);
    console.log(`SLOTS=${res.usedSlots}/${res.maxSlots}`);
    console.log(`REISSUED=${res.reissued}`);
    return;
  }
  if (cmd === 'status') {
    const orderId = parseFlag(args, '--order');
    const st = getOrderStatus(orderId);
    console.log(`ORDER=${st.orderId}`);
    console.log(`SLOTS=${st.usedSlots}/${st.maxSlots}`);
    console.log(`DEVICES=${st.devices.join(', ')}`);
    return;
  }
  console.error('Использование:');
  console.error('  node scripts/gt-keygen.mjs init-key');
  console.error('  node scripts/gt-keygen.mjs issue --order <id> --device <AM-XXXX-XXXX> [--badge "CHANGAN UNI-V"]');
  console.error('  node scripts/gt-keygen.mjs status --order <id>');
  process.exit(1);
}

const isDirectMain = process.argv[1] && path.resolve(process.argv[1]) === path.resolve(new URL(import.meta.url).pathname);
if (isDirectMain) {
  try {
    runCli();
  } catch (err) {
    console.error(err.message || String(err));
    process.exit(err && typeof err.exitCode === 'number' ? err.exitCode : 1);
  }
}
