import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';
import {
  AdbSession,
  AUTH_RSAPUBLICKEY,
  AUTH_SIGNATURE,
  AUTH_TOKEN,
  CMD_AUTH,
  CMD_CLSE,
  CMD_CNXN,
  CMD_OKAY,
  CMD_OPEN,
  CMD_WRTE,
  INSTALL_OK_MARKER,
  LISTENER_COMPONENT,
  REMOTE_APK_PATH,
  buildActivationShellCommand,
  decodeHeader,
  encodeAndroidRsaPublicKey,
  encodePacket,
  generateEphemeralRsaIdentity,
  installAntiMacan,
  signAdbAuthToken,
  verifyPayloadChecksum,
} from '../web/adb-protocol.js';
import { CAR_GUIDES } from '../web/car-guides.js';

const enc = new TextEncoder();
const dec = new TextDecoder();

test('кодирование/декодирование ADB-пакетов и fail-closed проверка magic/checksum', () => {
  const payload = enc.encode('host::features=shell_v2,cmd\0');
  const pkt = encodePacket(CMD_CNXN, 0x01000000, 4096, payload);
  assert.equal(pkt.header.length, 24);
  const decoded = decodeHeader(pkt.header);
  assert.equal(decoded.command, CMD_CNXN);
  assert.equal(decoded.arg0, 0x01000000);
  assert.equal(decoded.length, payload.length);
  verifyPayloadChecksum(decoded, pkt.payload);

  // Мутация magic должна отклоняться
  const badMagic = new Uint8Array(pkt.header);
  badMagic[20] ^= 0x01;
  assert.throws(() => decodeHeader(badMagic), /magic/);

  // Мутация контрольной суммы должна отклоняться
  const badPayload = new Uint8Array(pkt.payload);
  badPayload[0] ^= 0x42;
  assert.throws(() => verifyPayloadChecksum(decoded, badPayload), /контрольной суммы/);
});

test('Android RSA-2048 публичный ключ имеет формат 524 байта + метка и PKCS#1 v1.5 подпись проверяется через crypto.publicDecrypt', () => {
  const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  const pubJwk = publicKey.export({ format: 'jwk' });
  const privJwk = privateKey.export({ format: 'jwk' });

  const encoded = encodeAndroidRsaPublicKey(pubJwk, 'test@car');
  const text = dec.decode(encoded);
  assert.ok(text.endsWith(' test@car\0'));
  const b64Part = text.split(' ')[0];
  const rawStruct = Buffer.from(b64Part, 'base64');
  assert.equal(rawStruct.length, 524);
  assert.equal(rawStruct.readUInt32LE(0), 64); // 2048 / 32
  assert.equal(rawStruct.readUInt32LE(520), 65537); // exponent e

  const token = crypto.randomBytes(20);
  const sig = signAdbAuthToken(token, privJwk);
  assert.equal(sig.length, 256);

  const recovered = crypto.publicDecrypt(
    { key: publicKey, padding: crypto.constants.RSA_PKCS1_PADDING },
    Buffer.from(sig),
  );
  // 15 байт DigestInfo(SHA-1) + 20 байт токена
  assert.equal(recovered.length, 35);
  assert.deepEqual(recovered.subarray(15), token);
});

test('идемпотентная команда shell безопасна и не затирает соседние NotificationListener', () => {
  assert.throws(() => buildActivationShellCommand('/tmp/evil.apk; id'), /Недопустимый путь/);

  const cmd = buildActivationShellCommand(REMOTE_APK_PATH);
  assert.ok(cmd.includes(`pm install -r ${REMOTE_APK_PATH}`));
  assert.ok(cmd.includes(`cmd notification allow_listener`));
  assert.ok(cmd.includes(INSTALL_OK_MARKER));

  // Реальная проверка ветки case $CUR в POSIX sh через безопасную подстановку переменных
  const snippet = [
    `COMP="${LISTENER_COMPONENT}"`,
    `PKG="com.changan.antimacan"`,
    `merge() { CUR="$1"; case "$CUR" in ""|"null") echo "$COMP" ;; *"\${PKG}/"*) echo "$CUR" ;; *) echo "\${CUR}:\${COMP}" ;; esac; }`,
    `echo "EMPTY=$(merge '')"`,
    `echo "NULL=$(merge 'null')"`,
    `echo "OTHER=$(merge 'com.oem.music/.Listener')"`,
    `echo "DUP=$(merge 'com.oem.music/.Listener:${LISTENER_COMPONENT}')"`,
  ].join('\n');
  const out = execFileSync('sh', ['-c', snippet], { encoding: 'utf8' });
  assert.ok(out.includes(`EMPTY=${LISTENER_COMPONENT}`));
  assert.ok(out.includes(`NULL=${LISTENER_COMPONENT}`));
  assert.ok(out.includes(`OTHER=com.oem.music/.Listener:${LISTENER_COMPONENT}`));
  assert.ok(out.includes(`DUP=com.oem.music/.Listener:${LISTENER_COMPONENT}`));
});

function createFakeAdbTransport({ confirmInstallOk = true } = {}) {
  const queue = [];
  const received = { authTypes: [], syncBytes: 0, shellCmd: '' };
  let authCount = 0;
  let syncOpen = false;
  let syncStreamLocal = 0;
  let shellStreamLocal = 0;
  const fakeToken = new Uint8Array(20).fill(7);

  const enqueue = (cmd, arg0, arg1, payload = new Uint8Array(0)) => {
    const p = encodePacket(cmd, arg0, arg1, payload);
    queue.push({ header: decodeHeader(p.header), payload: p.payload });
  };

  return {
    received,
    async send(headerBytes, payload) {
      const h = decodeHeader(headerBytes);
      verifyPayloadChecksum(h, payload);
      if (h.command === CMD_CNXN) {
        enqueue(CMD_AUTH, AUTH_TOKEN, 0, fakeToken);
      } else if (h.command === CMD_AUTH) {
        received.authTypes.push(h.arg0);
        authCount += 1;
        if (authCount === 1) {
          assert.equal(h.arg0, AUTH_SIGNATURE);
          enqueue(CMD_AUTH, AUTH_TOKEN, 0, fakeToken);
        } else {
          assert.equal(h.arg0, AUTH_RSAPUBLICKEY);
          enqueue(CMD_CNXN, 0x01000000, 65536, enc.encode('device::ro.product.model=TEST_HU\0'));
        }
      } else if (h.command === CMD_OPEN) {
        const dest = dec.decode(payload).replace(/\0+$/, '');
        if (dest === 'sync:') {
          syncOpen = true;
          syncStreamLocal = h.arg0;
          enqueue(CMD_OKAY, 100, h.arg0);
        } else if (dest.startsWith('shell:')) {
          syncOpen = false;
          shellStreamLocal = h.arg0;
          received.shellCmd = dest.slice('shell:'.length);
          enqueue(CMD_OKAY, 200, h.arg0);
          enqueue(
            CMD_WRTE,
            200,
            shellStreamLocal,
            enc.encode(confirmInstallOk ? `${INSTALL_OK_MARKER}\n` : 'ANTIMACAN_ERR_VERIFY\n'),
          );
          enqueue(CMD_CLSE, 200, shellStreamLocal);
        }
      } else if (h.command === CMD_WRTE && syncOpen && h.arg0 === syncStreamLocal) {
        received.syncBytes += payload.length;
        enqueue(CMD_OKAY, 100, syncStreamLocal);
        if (dec.decode(payload).includes('QUIT')) {
          enqueue(CMD_WRTE, 100, syncStreamLocal, enc.encode('OKAY\0\0\0\0'));
          enqueue(CMD_CLSE, 100, syncStreamLocal);
        }
      }
    },
    async recv() {
      const next = queue.shift();
      assert.ok(next, 'Ожидался ответный пакет от тестового ГУ');
      return next;
    },
    async close() {},
  };
}

test('сквозная установка APK по ADB-сессии (AUTH_SIGNATURE -> AUTH_RSAPUBLICKEY -> SYNC -> shell) и fail-closed ошибка', async () => {
  const identity = await generateEphemeralRsaIdentity(crypto.webcrypto);
  const fakeApk = new Uint8Array(4096);
  fakeApk[0] = 0x50; // PK
  fakeApk[1] = 0x4b;

  const stages = [];
  const okTransport = createFakeAdbTransport({ confirmInstallOk: true });
  const okSession = new AdbSession(okTransport, identity);
  const result = await installAntiMacan(okSession, fakeApk, {
    onStage: (num) => stages.push(num),
  });
  assert.equal(result, INSTALL_OK_MARKER);
  assert.deepEqual(okTransport.received.authTypes, [AUTH_SIGNATURE, AUTH_RSAPUBLICKEY]);
  assert.deepEqual(stages, [1, 2, 3, 4]);
  assert.ok(okTransport.received.syncBytes > fakeApk.length);
  assert.ok(okTransport.received.shellCmd.includes('allow_listener'));

  const failTransport = createFakeAdbTransport({ confirmInstallOk: false });
  const failSession = new AdbSession(failTransport, identity);
  await assert.rejects(() => installAntiMacan(failSession, fakeApk), /не подтвердило полную активацию/);
});

test('карточки подготовки автомобилей покрывают ключевые бренды и не пустые', () => {
  assert.ok(CAR_GUIDES.length >= 7);
  const ids = new Set(CAR_GUIDES.map((g) => g.id));
  for (const required of ['changan', 'geely', 'haval', 'chery', 'ev', 'aftermarket', 'tv']) {
    assert.ok(ids.has(required), `Отсутствует карточка марки ${required}`);
  }
  for (const g of CAR_GUIDES) {
    assert.ok(g.brand && g.models && g.steps.length >= 2 && g.note);
  }
});
