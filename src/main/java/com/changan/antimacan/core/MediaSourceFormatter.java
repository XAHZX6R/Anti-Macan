package com.changan.antimacan.core;

import java.util.Locale;

/**
 * Определяет человекочитаемое название источника воспроизведения по имени пакета Android MediaSession.
 */
public final class MediaSourceFormatter {
    private MediaSourceFormatter() {
    }

    public static String friendlySource(String packageName) {
        if (packageName == null) {
            return "Медиа";
        }
        String trimmed = packageName.trim();
        if (trimmed.isEmpty()) {
            return "Медиа";
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if (lower.contains("bluetooth") || lower.contains("btmusic") || lower.contains("btaudio")) {
            return "Bluetooth телефон";
        }
        if (lower.contains("yandex.music") || lower.contains("siren")) {
            return "Яндекс Музыка";
        }
        if (lower.contains("spotify")) {
            return "Spotify";
        }
        if (lower.contains("musicvk") || lower.contains("vkontakte") || lower.contains("vk.music") || lower.contains("boom")) {
            return "VK Музыка";
        }
        if (lower.contains("youtube.music") || lower.contains("youtubemusic") || lower.contains("vanced.android.apps.youtube.music")) {
            return "YouTube Music";
        }
        if (lower.contains("youtube")) {
            return "YouTube";
        }
        if (lower.contains("apple.android.music")) {
            return "Apple Music";
        }
        if (lower.contains("sberzvuk") || lower.contains("zvuk")) {
            return "Звук";
        }
        if (lower.contains("mts.music")) {
            return "МТС Музыка";
        }
        if (lower.contains("telegram")) {
            return "Telegram";
        }
        if (lower.contains("diplay") || lower.contains("carplay") || lower.contains("zlink") || lower.contains("autokit")) {
            return "CarPlay";
        }
        if (lower.contains("projection.gearhead") || lower.contains("androidauto")) {
            return "Android Auto";
        }
        if (lower.contains("poweramp")) {
            return "Poweramp";
        }
        if (lower.contains("aimp")) {
            return "AIMP";
        }
        if (lower.contains("videolan.vlc")) {
            return "VLC";
        }
        if (lower.contains("googlequicksearchbox")) {
            return "Google";
        }
        return trimmed;
    }

    /**
     * Короткая метка источника для OLED-окошка эфира (не длиннее 14 символов).
     */
    public static String badgeLabel(String packageName) {
        String friendly = friendlySource(packageName);
        if (friendly.equals("Bluetooth телефон")) {
            return "BLUETOOTH";
        }
        if (friendly.equals("Яндекс Музыка")) {
            return "Я.МУЗЫКА";
        }
        if (friendly.equals("YouTube Music")) {
            return "YT MUSIC";
        }
        if (friendly.equals("Android Auto")) {
            return "A.AUTO";
        }
        if (friendly.equals("Apple Music")) {
            return "APPLE";
        }
        if (friendly.equals("МТС Музыка")) {
            return "МТС";
        }
        if (friendly.contains(".") && friendly.equals(packageName == null ? "" : packageName.trim())) {
            int dot = friendly.lastIndexOf('.');
            if (dot >= 0 && dot < friendly.length() - 1) {
                friendly = friendly.substring(dot + 1);
            }
        }
        String upper = friendly.toUpperCase(Locale.ROOT).trim();
        if (upper.length() > 14) {
            return upper.substring(0, 13) + "…";
        }
        return upper.isEmpty() ? "МЕДИА" : upper;
    }
}
