/**
 * Чистый ES-модуль протокола ADB (CNXN / AUTH / OPEN / OKAY / WRTE / CLSE + SYNC).
 * Не зависит от DOM — используется одновременно браузером (WebUSB) и Node.js тестами.
 */

export const CMD_CNXN = 0x4e584e43; // "CNXN"
export const CMD_AUTH = 0x48545541; // "AUTH"
export const CMD_OPEN = 0x4e45504f; // "OPEN"
export const CMD_OKAY = 0x59414b4f; // "OKAY"
export const CMD_WRTE = 0x45545257; // "WRTE"
export const CMD_CLSE = 0x45534c43; // "CLSE"
export const CMD_SYNC = 0x434e5953; // "SYNC"

export const ADB_VERSION = 0x01000000;
export const ADB_MAX_DATA = 256 * 1024;

export const AUTH_TOKEN = 1;
export const AUTH_SIGNATURE = 2;
export const AUTH_RSAPUBLICKEY = 3;

export const REMOTE_APK_PATH = '/data/local/tmp/antimacan_install.apk';
export const LISTENER_COMPONENT = 'com.changan.antimacan/com.changan.antimacan.MediaWatchListenerService';
export const PACKAGE_NAME = 'com.changan.antimacan';
export const INSTALL_OK_MARKER = 'ANTIMACAN_INSTALL_OK';

const SHA1_DIGEST_INFO = Uint8Array.from([
  0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
  0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14,
]);

const textEncoder = new TextEncoder();
const textDecoder = new TextDecoder();

export function computeChecksum(payload) {
  let sum = 0;
  for (let i = 0; i < payload.length; i += 1) {
    sum = (sum + payload[i]) >>> 0;
  }
  return sum;
}

export function encodePacket(command, arg0, arg1, payload = new Uint8Array(0)) {
  const bytes = payload instanceof Uint8Array ? payload : new Uint8Array(payload);
  const header = new Uint8Array(24);
  const view = new DataView(header.buffer);
  view.setUint32(0, command >>> 0, true);
  view.setUint32(4, arg0 >>> 0, true);
  view.setUint32(8, arg1 >>> 0, true);
  view.setUint32(12, bytes.length >>> 0, true);
  view.setUint32(16, computeChecksum(bytes), true);
  view.setUint32(20, (command ^ 0xffffffff) >>> 0, true);
  return { header, payload: bytes };
}

export function decodeHeader(headerBytes) {
  if (!headerBytes || headerBytes.length !== 24) {
    throw new Error('Некорректная длина заголовка ADB-пакета');
  }
  const view = new DataView(headerBytes.buffer, headerBytes.byteOffset, 24);
  const command = view.getUint32(0, true);
  const arg0 = view.getUint32(4, true);
  const arg1 = view.getUint32(8, true);
  const length = view.getUint32(12, true);
  const checksum = view.getUint32(16, true);
  const magic = view.getUint32(20, true);

  if (((command ^ 0xffffffff) >>> 0) !== magic) {
    throw new Error('Нарушен контрольный magic ADB-пакета');
  }
  if (length > ADB_MAX_DATA) {
    throw new Error(`Превышен допустимый размер ADB-пакета: ${length}`);
  }
  return { command, arg0, arg1, length, checksum, magic };
}

export function verifyPayloadChecksum(header, payload) {
  if (payload.length !== header.length) {
    throw new Error('Несовпадение длины тела ADB-пакета');
  }
  const actual = computeChecksum(payload);
  if (actual !== header.checksum) {
    throw new Error('Несовпадение контрольной суммы ADB-пакета');
  }
}

export function base64UrlToBigInt(b64u) {
  const b64 = b64u.replace(/-/g, '+').replace(/_/g, '/');
  const padded = b64 + '='.repeat((4 - (b64.length % 4)) % 4);
  const raw = atob(padded);
  let value = 0n;
  for (let i = 0; i < raw.length; i += 1) {
    value = (value << 8n) | BigInt(raw.charCodeAt(i));
  }
  return value;
}

export function bytesToBigInt(bytes) {
  let value = 0n;
  for (let i = 0; i < bytes.length; i += 1) {
    value = (value << 8n) | BigInt(bytes[i]);
  }
  return value;
}

export function bigIntToBytes(value, byteLength) {
  const out = new Uint8Array(byteLength);
  let cur = value;
  for (let i = byteLength - 1; i >= 0; i -= 1) {
    out[i] = Number(cur & 0xffn);
    cur >>= 8n;
  }
  return out;
}

export function modPow(base, exponent, modulus) {
  if (modulus === 1n) return 0n;
  let result = 1n;
  let b = ((base % modulus) + modulus) % modulus;
  let e = exponent;
  while (e > 0n) {
    if ((e & 1n) === 1n) {
      result = (result * b) % modulus;
    }
    e >>= 1n;
    b = (b * b) % modulus;
  }
  return result;
}

function modInverse(a, m) {
  let t = 0n;
  let newT = 1n;
  let r = m;
  let newR = ((a % m) + m) % m;
  while (newR !== 0n) {
    const q = r / newR;
    [t, newT] = [newT, t - q * newT];
    [r, newR] = [newR, r - q * newR];
  }
  if (r !== 1n) {
    throw new Error('Не удалось вычислить обратный элемент по модулю');
  }
  return t < 0n ? t + m : t;
}

function bytesToBase64(bytes) {
  let binary = '';
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

/**
 * Кодирует открытый ключ RSA-2048 в формат Android RSAPublicKey (524 байта) + "\0" для AUTH_RSAPUBLICKEY.
 */
export function encodeAndroidRsaPublicKey(jwk, label = 'antimacan@web') {
  const n = base64UrlToBigInt(jwk.n);
  const e = base64UrlToBigInt(jwk.e);
  const words = 64; // 2048 / 32
  const r32 = 1n << 32n;
  const n0 = n & 0xffffffffn;
  const n0inv = (r32 - modInverse(n0, r32)) & 0xffffffffn;

  const r = 1n << 2048n;
  const rr = (r * r) % n;

  const struct = new Uint8Array(524);
  const view = new DataView(struct.buffer);
  view.setUint32(0, words, true);
  view.setUint32(4, Number(n0inv), true);

  let curN = n;
  for (let i = 0; i < words; i += 1) {
    view.setUint32(8 + i * 4, Number(curN & 0xffffffffn), true);
    curN >>= 32n;
  }
  let curRR = rr;
  for (let i = 0; i < words; i += 1) {
    view.setUint32(8 + 256 + i * 4, Number(curRR & 0xffffffffn), true);
    curRR >>= 32n;
  }
  view.setUint32(520, Number(e & 0xffffffffn), true);

  const safeLabel = String(label || 'antimacan@web').replace(/[^\x20-\x7e]/g, '').trim() || 'antimacan@web';
  return textEncoder.encode(`${bytesToBase64(struct)} ${safeLabel}\0`);
}

/**
 * Подписывает 20-байтный SHA-1 токен ADB_AUTH_TOKEN по PKCS#1 v1.5 (raw RSA m^d mod n).
 */
export function signAdbAuthToken(tokenBytes, jwkPrivate) {
  if (!tokenBytes || tokenBytes.length !== 20) {
    throw new Error('ADB AUTH_TOKEN обязан быть длиной 20 байт');
  }
  const n = base64UrlToBigInt(jwkPrivate.n);
  const d = base64UrlToBigInt(jwkPrivate.d);
  const k = 256; // RSA-2048
  const em = new Uint8Array(k);
  em[0] = 0x00;
  em[1] = 0x01;
  const psLen = k - 3 - SHA1_DIGEST_INFO.length - tokenBytes.length;
  if (psLen < 8) {
    throw new Error('Недостаточная длина RSA-модуля');
  }
  em.fill(0xff, 2, 2 + psLen);
  em[2 + psLen] = 0x00;
  em.set(SHA1_DIGEST_INFO, 3 + psLen);
  em.set(tokenBytes, 3 + psLen + SHA1_DIGEST_INFO.length);

  const sig = modPow(bytesToBigInt(em), d, n);
  return bigIntToBytes(sig, k);
}

/**
 * Генерирует эфемерную пару RSA-2048 в оперативной памяти вкладки (ничего не пишется на диск).
 */
export async function generateEphemeralRsaIdentity(cryptoApi = globalThis.crypto) {
  const keyPair = await cryptoApi.subtle.generateKey(
    {
      name: 'RSASSA-PKCS1-v1_5',
      modulusLength: 2048,
      publicExponent: new Uint8Array([1, 0, 1]),
      hash: 'SHA-1',
    },
    true,
    ['sign', 'verify'],
  );
  const publicJwk = await cryptoApi.subtle.exportKey('jwk', keyPair.publicKey);
  const privateJwk = await cryptoApi.subtle.exportKey('jwk', keyPair.privateKey);
  return {
    publicKeyPayload: encodeAndroidRsaPublicKey(publicJwk),
    signToken: (token) => signAdbAuthToken(token, privateJwk),
  };
}

/**
 * Строит атомарную идемпотентную команду shell для установки APK,
 * безопасной выдачи allow_listener (без затирания соседних сервисов ГУ),
 * исключения из энергосбережения и fail-closed проверки результата.
 */
export function buildActivationShellCommand(remoteApkPath = REMOTE_APK_PATH) {
  const safePath = String(remoteApkPath || '').trim();
  if (!/^\/data\/local\/tmp\/[a-zA-Z0-9._-]+\.apk$/.test(safePath)) {
    throw new Error(`Недопустимый путь временного APK на ГУ: ${safePath}`);
  }
  return [
    `pm install -r ${safePath}`,
    `INSTALL_RC=$?`,
    `rm -f ${safePath}`,
    `if [ "$INSTALL_RC" -ne 0 ]; then echo "ANTIMACAN_ERR_INSTALL=$INSTALL_RC"; exit 1; fi`,
    `COMP="${LISTENER_COMPONENT}"`,
    `cmd notification allow_listener "$COMP" >/dev/null 2>&1 || true`,
    `CUR="$(settings get secure enabled_notification_listeners 2>/dev/null || true)"`,
    `case "$CUR" in ""|"null") settings put secure enabled_notification_listeners "$COMP" ;; *"${PACKAGE_NAME}/"*) ;; *) settings put secure enabled_notification_listeners "\${CUR}:\${COMP}" ;; esac`,
    `dumpsys deviceidle whitelist +${PACKAGE_NAME} >/dev/null 2>&1 || true`,
    `cmd appops set ${PACKAGE_NAME} RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true`,
    `cmd appops set ${PACKAGE_NAME} RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true`,
    `am start -n ${PACKAGE_NAME}/.MainActivity >/dev/null 2>&1 || true`,
    `PKG_OK="$(pm path ${PACKAGE_NAME} 2>/dev/null || true)"`,
    `LST_OK="$(settings get secure enabled_notification_listeners 2>/dev/null || true)"`,
    `case "$PKG_OK:$LST_OK" in package:*"${PACKAGE_NAME}/"*) echo "${INSTALL_OK_MARKER}" ;; *) echo "ANTIMACAN_ERR_VERIFY"; exit 2 ;; esac`,
  ].join('; ');
}

function makeSyncHeader(idAscii, size) {
  const out = new Uint8Array(8);
  for (let i = 0; i < 4; i += 1) {
    out[i] = idAscii.charCodeAt(i);
  }
  const view = new DataView(out.buffer);
  view.setUint32(4, size >>> 0, true);
  return out;
}

/**
 * Пошаговый клиент ADB поверх любого транспорта с методами send(header, payload) и recv() -> { header, payload }.
 */
export class AdbSession {
  constructor(transport, identity, onLog = () => {}) {
    this.transport = transport;
    this.identity = identity;
    this.onLog = onLog;
    this.nextLocalId = 1;
    this.maxPayload = 4096;
  }

  async sendPacket(command, arg0, arg1, payload = new Uint8Array(0)) {
    const pkt = encodePacket(command, arg0, arg1, payload);
    await this.transport.send(pkt.header, pkt.payload);
  }

  async readPacket() {
    return this.transport.recv();
  }

  async connect() {
    const banner = textEncoder.encode('host::features=shell_v2,cmd\0');
    await this.sendPacket(CMD_CNXN, ADB_VERSION, ADB_MAX_DATA, banner);

    let sentSignature = false;
    let sentPublicKey = false;
    for (let step = 0; step < 12; step += 1) {
      const pkt = await this.readPacket();
      if (pkt.header.command === CMD_CNXN) {
        this.maxPayload = Math.max(4096, Math.min(pkt.header.arg1 || 4096, 65536));
        const info = textDecoder.decode(pkt.payload).replace(/\0+$/, '');
        this.onLog(`Соединение с ГУ установлено: ${info || 'Android'}`);
        return info;
      }
      if (pkt.header.command === CMD_AUTH && pkt.header.arg0 === AUTH_TOKEN) {
        if (!sentSignature) {
          const sig = this.identity.signToken(pkt.payload);
          sentSignature = true;
          await this.sendPacket(CMD_AUTH, AUTH_SIGNATURE, 0, sig);
          continue;
        }
        if (!sentPublicKey) {
          sentPublicKey = true;
          this.onLog('Нажмите «Разрешить отладку по USB» на экране магнитолы…');
          await this.sendPacket(CMD_AUTH, AUTH_RSAPUBLICKEY, 0, this.identity.publicKeyPayload);
          continue;
        }
        throw new Error('Магнитола отклонила запрос авторизации ADB');
      }
    }
    throw new Error('Превышено число попыток авторизации ADB');
  }

  async openStream(destination) {
    const localId = this.nextLocalId;
    this.nextLocalId += 1;
    await this.sendPacket(CMD_OPEN, localId, 0, textEncoder.encode(`${destination}\0`));
    while (true) {
      const pkt = await this.readPacket();
      if (pkt.header.command === CMD_OKAY && pkt.header.arg1 === localId) {
        return { localId, remoteId: pkt.header.arg0 };
      }
      if (pkt.header.command === CMD_CLSE && pkt.header.arg1 === localId) {
        throw new Error(`ГУ закрыло поток ${destination}`);
      }
    }
  }

  async writeStream(stream, data) {
    const chunkSize = Math.min(this.maxPayload, 32768);
    for (let offset = 0; offset < data.length; offset += chunkSize) {
      const slice = data.subarray(offset, Math.min(offset + chunkSize, data.length));
      await this.sendPacket(CMD_WRTE, stream.localId, stream.remoteId, slice);
      while (true) {
        const pkt = await this.readPacket();
        if (pkt.header.command === CMD_OKAY && pkt.header.arg1 === stream.localId) {
          break;
        }
        if (pkt.header.command === CMD_CLSE && pkt.header.arg1 === stream.localId) {
          throw new Error('ГУ прервало передачу файла');
        }
      }
    }
  }

  async pushApk(apkBytes, remotePath = REMOTE_APK_PATH, onProgress = () => {}) {
    const stream = await this.openStream('sync:');
    const targetSpec = textEncoder.encode(`${remotePath},0644`);
    const sendCmd = new Uint8Array(8 + targetSpec.length);
    sendCmd.set(makeSyncHeader('SEND', targetSpec.length), 0);
    sendCmd.set(targetSpec, 8);
    await this.writeStream(stream, sendCmd);

    const dataChunkMax = 32768;
    let sent = 0;
    while (sent < apkBytes.length) {
      const end = Math.min(sent + dataChunkMax, apkBytes.length);
      const part = apkBytes.subarray(sent, end);
      const frame = new Uint8Array(8 + part.length);
      frame.set(makeSyncHeader('DATA', part.length), 0);
      frame.set(part, 8);
      await this.writeStream(stream, frame);
      sent = end;
      onProgress(sent, apkBytes.length);
    }

    const doneTime = Math.floor(Date.now() / 1000);
    const doneFrame = new Uint8Array(16);
    doneFrame.set(makeSyncHeader('DONE', doneTime), 0);
    doneFrame.set(makeSyncHeader('QUIT', 0), 8);
    await this.writeStream(stream, doneFrame);

    // Дочитываем ответ OKAY/FAIL от sync-демона
    const responseChunks = [];
    for (let i = 0; i < 8; i += 1) {
      const pkt = await this.readPacket();
      if (pkt.header.command === CMD_WRTE && pkt.header.arg1 === stream.localId) {
        responseChunks.push(pkt.payload);
        await this.sendPacket(CMD_OKAY, stream.localId, stream.remoteId);
        const text = textDecoder.decode(pkt.payload);
        if (text.includes('FAIL')) {
          throw new Error(`Ошибка загрузки APK на ГУ: ${text}`);
        }
        if (text.includes('OKAY')) {
          break;
        }
      }
      if (pkt.header.command === CMD_CLSE && pkt.header.arg1 === stream.localId) {
        break;
      }
    }
    await this.sendPacket(CMD_CLSE, stream.localId, stream.remoteId).catch(() => {});
    return responseChunks;
  }

  async runShell(command) {
    const stream = await this.openStream(`shell:${command}`);
    const out = [];
    while (true) {
      const pkt = await this.readPacket();
      if (pkt.header.command === CMD_WRTE && pkt.header.arg1 === stream.localId) {
        out.push(textDecoder.decode(pkt.payload));
        await this.sendPacket(CMD_OKAY, stream.localId, stream.remoteId);
        continue;
      }
      if (pkt.header.command === CMD_CLSE && pkt.header.arg1 === stream.localId) {
        await this.sendPacket(CMD_CLSE, stream.localId, stream.remoteId).catch(() => {});
        break;
      }
    }
    return out.join('');
  }
}

/**
 * Полный сценарий установки и активации «Анти-Макан» в один шаг поверх AdbSession.
 */
export async function installAntiMacan(session, apkBytes, callbacks = {}) {
  const onStage = callbacks.onStage || (() => {});
  const onProgress = callbacks.onProgress || (() => {});
  if (!apkBytes || apkBytes.length < 1024) {
    throw new Error('Файл APK повреждён или пуст');
  }

  onStage(1, 'Подключение к магнитоле…');
  await session.connect();

  onStage(2, 'Передача Анти-Макан на ГУ…');
  await session.pushApk(apkBytes, REMOTE_APK_PATH, onProgress);

  onStage(3, 'Установка, выдача доступа к медиа и защита от сна…');
  const shellOutput = await session.runShell(buildActivationShellCommand(REMOTE_APK_PATH));
  if (!shellOutput.includes(INSTALL_OK_MARKER)) {
    throw new Error(`ГУ не подтвердило полную активацию. Ответ: ${shellOutput.trim() || 'пусто'}`);
  }

  onStage(4, 'Готово — Анти-Макан запущен на экране магнитолы');
  return shellOutput.trim();
}
