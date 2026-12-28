package com.changan.antimacan.core;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Locale;

/**
 * Оффлайн-проверка ключей Anti-Macan GT Edition (EC P-256 / SHA256withECDSA).
 * Приложение проверяет подпись полностью локально — 0 сетевых разрешений, без ПДн.
 */
public final class GtLicenseVerifier {
    public static final String KEY_PREFIX = "AMGT1.";
    public static final String PROD_PUBLIC_KEY_SPKI_B64 =
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEnnF+J7BOUtoU7dKsvrSRAxo82hWxguQYg3qFDIGHkzfZhDk0J2uEzE1q2Iq7ng8eOlq6lV98REwPZdBL6YD2UQ==";
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int MAX_KEY_LEN = 512;

    private GtLicenseVerifier() {
    }

    public static final class VerificationResult {
        private final boolean valid;
        private final String message;
        private final String deviceCode;
        private final String badge;
        private final long issuedEpochSec;

        private VerificationResult(boolean valid, String message, String deviceCode, String badge, long issuedEpochSec) {
            this.valid = valid;
            this.message = message;
            this.deviceCode = deviceCode;
            this.badge = badge;
            this.issuedEpochSec = issuedEpochSec;
        }

        public static VerificationResult ok(String deviceCode, String badge, long issuedEpochSec) {
            return new VerificationResult(true, "GT Edition активирован", deviceCode, badge == null ? "" : badge, issuedEpochSec);
        }

        public static VerificationResult invalid(String message) {
            return new VerificationResult(false, message == null ? "Неверный ключ" : message, "", "", 0L);
        }

        public static VerificationResult wrongDevice(String signedFormattedCode) {
            return new VerificationResult(
                    false,
                    "Ключ выдан для другого устройства (" + signedFormattedCode + ")",
                    signedFormattedCode,
                    "",
                    0L);
        }

        public boolean isValid() {
            return valid;
        }

        public String getMessage() {
            return message;
        }

        public String getDeviceCode() {
            return deviceCode;
        }

        public String getBadge() {
            return badge;
        }

        public long getIssuedEpochSec() {
            return issuedEpochSec;
        }
    }

    /**
     * Вычисляет короткий неперсональный код устройства AM-XXXX-XXXX (40 бит SHA-256).
     */
    public static String computeDeviceCode(String rawAndroidId) {
        String seed = "antimacan-gt-device-v1:" + (rawAndroidId == null ? "unknown" : rawAndroidId.trim().toLowerCase(Locale.ROOT));
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(seed.getBytes(StandardCharsets.UTF_8));
            long bits = 0L;
            for (int i = 0; i < 5; i++) {
                bits = (bits << 8) | (hash[i] & 0xFFL);
            }
            char[] out = new char[8];
            for (int i = 7; i >= 0; i--) {
                out[i] = ALPHABET.charAt((int) (bits & 0x1FL));
                bits >>>= 5;
            }
            String s = new String(out);
            return "AM-" + s.substring(0, 4) + "-" + s.substring(4, 8);
        } catch (Throwable t) {
            return "AM-AAAA-AAAA";
        }
    }

    public static String normalizeDevice8(String code) {
        if (code == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String up = code.trim().toUpperCase(Locale.ROOT);
        for (int i = 0; i < up.length(); i++) {
            char ch = up.charAt(i);
            if (ch == ' ' || ch == '-' || ch == '_') {
                continue;
            }
            sb.append(ch);
        }
        String cleaned = sb.toString();
        if (cleaned.startsWith("AM") && cleaned.length() == 10) {
            cleaned = cleaned.substring(2);
        }
        if (cleaned.length() != 8) {
            return "";
        }
        for (int i = 0; i < cleaned.length(); i++) {
            if (ALPHABET.indexOf(cleaned.charAt(i)) < 0) {
                return "";
            }
        }
        return cleaned;
    }

    public static String formatDeviceCode(String device8) {
        String d = normalizeDevice8(device8);
        if (d.isEmpty()) {
            return "";
        }
        return "AM-" + d.substring(0, 4) + "-" + d.substring(4, 8);
    }

    public static VerificationResult verifyForDevice(String licenseKey, String localDeviceCode) {
        return verifyWithPublicKey(licenseKey, localDeviceCode, PROD_PUBLIC_KEY_SPKI_B64);
    }

    public static VerificationResult verifyWithPublicKey(
            String licenseKey,
            String localDeviceCode,
            String publicKeySpkiB64) {
        if (licenseKey == null) {
            return VerificationResult.invalid("Ключ не указан");
        }
        String trimmed = licenseKey.trim();
        if (trimmed.isEmpty()) {
            return VerificationResult.invalid("Ключ пуст");
        }
        if (trimmed.length() > MAX_KEY_LEN) {
            return VerificationResult.invalid("Ключ слишком длинный");
        }
        if (!trimmed.startsWith(KEY_PREFIX)) {
            return VerificationResult.invalid("Неверный формат ключа (ожидается AMGT1.…)");
        }
        String local8 = normalizeDevice8(localDeviceCode);
        if (local8.isEmpty()) {
            return VerificationResult.invalid("Не удалось определить код устройства");
        }
        if (publicKeySpkiB64 == null || publicKeySpkiB64.trim().isEmpty()) {
            return VerificationResult.invalid("Публичный ключ проверки недоступен");
        }

        String[] parts = trimmed.split("\\.", -1);
        if (parts.length != 3 || !"AMGT1".equals(parts[0]) || parts[1].isEmpty() || parts[2].isEmpty()) {
            return VerificationResult.invalid("Неверный формат ключа");
        }

        final byte[] payloadBytes;
        final byte[] sigBytes;
        final byte[] pubBytes;
        try {
            payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            sigBytes = Base64.getUrlDecoder().decode(parts[2]);
            pubBytes = Base64.getDecoder().decode(publicKeySpkiB64.trim());
        } catch (IllegalArgumentException e) {
            return VerificationResult.invalid("Повреждённая кодировка ключа");
        }

        // Fail-closed: сначала проверяем криптографическую подпись ECDSA
        try {
            PublicKey pub = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(pubBytes));
            Signature sig = Signature.getInstance("SHA256withECDSA");
            sig.initVerify(pub);
            sig.update(payloadBytes);
            if (!sig.verify(sigBytes)) {
                return VerificationResult.invalid("Подпись ключа не подтверждена");
            }
        } catch (Throwable t) {
            return VerificationResult.invalid("Ошибка проверки подписи ключа");
        }

        String payload = new String(payloadBytes, StandardCharsets.UTF_8);
        String[] fields = payload.split("\\|", -1);
        if (fields.length < 3 || !"v1".equals(fields[0])) {
            return VerificationResult.invalid("Неподдерживаемая версия ключа");
        }
        String signed8 = normalizeDevice8(fields[1]);
        if (signed8.isEmpty()) {
            return VerificationResult.invalid("В ключе повреждён код устройства");
        }
        if (!local8.equals(signed8)) {
            return VerificationResult.wrongDevice(formatDeviceCode(signed8));
        }

        long issued = 0L;
        try {
            issued = Long.parseLong(fields[2].trim());
        } catch (NumberFormatException ignored) {
            return VerificationResult.invalid("В ключе повреждена дата выпуска");
        }
        String badge = fields.length >= 4 ? sanitizeBadge(fields[3]) : "";
        return VerificationResult.ok(formatDeviceCode(signed8), badge, issued);
    }

    public static String sanitizeBadge(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replaceAll("[\\r\\n\\t|]+", " ").replaceAll("\\s+", " ").trim();
        return cleaned.length() > 28 ? cleaned.substring(0, 28).trim() : cleaned;
    }
}
