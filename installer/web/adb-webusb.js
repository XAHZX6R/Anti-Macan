/**
 * Тонкий WebUSB-транспорт поверх стандартного интерфейса Android ADB (0xFF / 0x42 / 0x01).
 */

import { decodeHeader, verifyPayloadChecksum } from './adb-protocol.js';

const ADB_FILTERS = [
  { classCode: 0xff, subclassCode: 0x42, protocolCode: 0x01 },
];

export function isWebUsbSupported() {
  return typeof navigator !== 'undefined' && Boolean(navigator.usb && typeof navigator.usb.requestDevice === 'function');
}

function findAdbEndpoints(device) {
  for (const cfg of device.configurations || []) {
    for (const iface of cfg.interfaces || []) {
      for (const alt of iface.alternates || []) {
        if (alt.interfaceClass === 0xff && alt.interfaceSubclass === 0x42 && alt.interfaceProtocol === 0x01) {
          const epIn = alt.endpoints.find((ep) => ep.direction === 'in' && ep.type === 'bulk');
          const epOut = alt.endpoints.find((ep) => ep.direction === 'out' && ep.type === 'bulk');
          if (epIn && epOut) {
            return {
              configurationValue: cfg.configurationValue,
              interfaceNumber: iface.interfaceNumber,
              alternateSetting: alt.alternateSetting,
              epIn: epIn.endpointNumber,
              epOut: epOut.endpointNumber,
            };
          }
        }
      }
    }
  }
  return null;
}

export async function openWebUsbAdbTransport() {
  if (!isWebUsbSupported()) {
    throw new Error('Этот браузер не поддерживает WebUSB. Откройте страницу в Chrome, Edge или Яндекс.Браузере либо используйте Wi-Fi установщик.');
  }

  const device = await navigator.usb.requestDevice({ filters: ADB_FILTERS });
  await device.open();

  const meta = findAdbEndpoints(device);
  if (!meta) {
    await device.close().catch(() => {});
    throw new Error('На выбранном устройстве не найден интерфейс отладки ADB.');
  }

  if (device.configuration === null || device.configuration.configurationValue !== meta.configurationValue) {
    await device.selectConfiguration(meta.configurationValue);
  }
  try {
    await device.claimInterface(meta.interfaceNumber);
  } catch {
    await device.close().catch(() => {});
    throw new Error('USB-интерфейс занят другой программой (часто это фоновый adb на компьютере). Выполните adb kill-server или используйте 1-клик скрипт.');
  }
  if (meta.alternateSetting !== 0) {
    await device.selectAlternateInterface(meta.interfaceNumber, meta.alternateSetting);
  }

  async function readExact(byteCount) {
    const out = new Uint8Array(byteCount);
    let offset = 0;
    while (offset < byteCount) {
      const res = await device.transferIn(meta.epIn, byteCount - offset);
      if (res.status !== 'ok' || !res.data || res.data.byteLength === 0) {
        throw new Error('Потеряно соединение USB с магнитолой');
      }
      const chunk = new Uint8Array(res.data.buffer, res.data.byteOffset, res.data.byteLength);
      out.set(chunk, offset);
      offset += chunk.byteLength;
    }
    return out;
  }

  return {
    deviceName: device.productName || 'Android ГУ',
    async send(header, payload) {
      await device.transferOut(meta.epOut, header);
      if (payload && payload.length > 0) {
        await device.transferOut(meta.epOut, payload);
      }
    },
    async recv() {
      const headerBytes = await readExact(24);
      const header = decodeHeader(headerBytes);
      const payload = header.length > 0 ? await readExact(header.length) : new Uint8Array(0);
      verifyPayloadChecksum(header, payload);
      return { header, payload };
    },
    async close() {
      await device.releaseInterface(meta.interfaceNumber).catch(() => {});
      await device.close().catch(() => {});
    },
  };
}
