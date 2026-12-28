import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import {
  formatDeviceCode,
  getOrderStatus,
  initKeyPair,
  issueLicense,
  normalizeDevice8,
} from '../../scripts/gt-keygen.mjs';

function makeTempDir() {
  return fs.mkdtempSync(path.join(os.tmpdir(), 'am-gt-test-'));
}

test('gt-keygen: нормализация и форматирование кода устройства', () => {
  assert.equal(normalizeDevice8('AM-4K8P-9W2X'), '4K8P9W2X');
  assert.equal(normalizeDevice8('4k8p 9w2x'), '4K8P9W2X');
  assert.equal(formatDeviceCode('4K8P9W2X'), 'AM-4K8P-9W2X');
  assert.equal(normalizeDevice8('AM-0000-IIII'), ''); // 0 и I исключены из алфавита
  assert.equal(normalizeDevice8('BAD'), '');
});

test('gt-keygen: 3 активации на заказ (авто + телефон + ТВ), идемпотентный перевыпуск, отказ на 4-м', () => {
  const dir = makeTempDir();
  try {
    const { publicKeySpkiB64, created } = initKeyPair(dir);
    assert.equal(created, true);
    assert.ok(publicKeySpkiB64.length > 80);

    const k1 = issueLicense({ orderId: 'tip-9001', deviceCode: 'AM-AAAA-2222', badge: 'CHANGAN UNI-V', dir });
    assert.equal(k1.usedSlots, 1);
    assert.equal(k1.reissued, false);
    assert.ok(k1.key.startsWith('AMGT1.'));

    // Валидация ECDSA SHA-256 подписи публичным ключом
    const parts = k1.key.split('.');
    assert.equal(parts.length, 3);
    const payload = Buffer.from(parts[1], 'base64url');
    const sig = Buffer.from(parts[2], 'base64url');
    const pubKey = crypto.createPublicKey({
      key: Buffer.from(publicKeySpkiB64, 'base64'),
      format: 'der',
      type: 'spki',
    });
    assert.equal(crypto.verify('sha256', payload, pubKey, sig), true);

    // Мутация 1 байта подписи не проходит проверку
    const badSig = Buffer.from(sig);
    badSig[badSig.length - 1] ^= 0x01;
    assert.equal(crypto.verify('sha256', payload, pubKey, badSig), false);

    // 2-е и 3-е устройство
    const k2 = issueLicense({ orderId: 'tip-9001', deviceCode: 'AM-BBBB-3333', dir });
    assert.equal(k2.usedSlots, 2);
    const k3 = issueLicense({ orderId: 'tip-9001', deviceCode: 'AM-CCCC-4444', dir });
    assert.equal(k3.usedSlots, 3);

    // Повторный выпуск для уже привязанного устройства (например, после сброса ГУ) не тратит слот
    const k2Re = issueLicense({ orderId: 'tip-9001', deviceCode: 'AM-BBBB-3333', dir });
    assert.equal(k2Re.usedSlots, 3);
    assert.equal(k2Re.reissued, true);

    // 4-е уникальное устройство отклоняется с exitCode=2
    assert.throws(
      () => issueLicense({ orderId: 'tip-9001', deviceCode: 'AM-DDDD-5555', dir }),
      (err) => err.exitCode === 2 && /LIMIT_EXCEEDED/.test(err.message),
    );

    const status = getOrderStatus('tip-9001', dir);
    assert.equal(status.usedSlots, 3);
    assert.deepEqual(status.devices, ['AM-AAAA-2222', 'AM-BBBB-3333', 'AM-CCCC-4444']);

    // CLI-вызов на 4-м устройстве также возвращает код 2
    const scriptPath = path.resolve('scripts/gt-keygen.mjs');
    assert.throws(
      () => execFileSync(process.execPath, [scriptPath, 'issue', '--order', 'tip-9001', '--device', 'AM-EEEE-6666'], {
        env: { ...process.env, ANTIMACAN_SIGNING_DIR: dir },
        stdio: 'pipe',
      }),
      (err) => err.status === 2,
    );
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});
