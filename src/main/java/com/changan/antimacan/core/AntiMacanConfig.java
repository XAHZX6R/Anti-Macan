package com.changan.antimacan.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Полная энергонезависимая конфигурация и память последних состояний «Анти-Макан»:
 * - состояние главного тумблера (enabled);
 * - флаг автозапуска с системой (autostartEnabled, по умолчанию ВКЛ);
 * - редактируемый список запрещённых исполнителей (по умолчанию предпрописан "MACAN");
 * - счётчик отбитых треков (skippedCount);
 * - информация о последнем пропущенном треке (lastSkippedInfo);
 * - режим темы оформления (AUTO / DARK / LIGHT).
 */
public final class AntiMacanConfig {
    public enum ThemeMode {
        AUTO,
        DARK,
        LIGHT;

        public static ThemeMode parse(String raw) {
            if (raw == null) {
                return AUTO;
            }
            String norm = raw.trim().toUpperCase(Locale.ROOT);
            if ("DARK".equals(norm)) {
                return DARK;
            }
            if ("LIGHT".equals(norm)) {
                return LIGHT;
            }
            return AUTO;
        }

        public ThemeMode next() {
            switch (this) {
                case AUTO:
                    return DARK;
                case DARK:
                    return LIGHT;
                default:
                    return AUTO;
            }
        }

        public String labelRu() {
            switch (this) {
                case DARK:
                    return "Ночь";
                case LIGHT:
                    return "День";
                default:
                    return "Авто";
            }
        }
    }

    public static final String KEY_ENABLED = "filter_enabled";
    public static final String KEY_AUTOSTART = "autostart_enabled";
    public static final String KEY_ARTISTS = "blocked_artists_v1";
    public static final String KEY_INITIALIZED = "list_initialized";
    public static final String KEY_SKIPPED_COUNT = "skipped_count";
    public static final String KEY_LAST_SKIPPED = "last_skipped_info";
    public static final String KEY_THEME_MODE = "theme_mode";
    public static final String DEFAULT_ARTIST = "MACAN";
    public static final String DEFAULT_LAST_SKIPPED = "Пока ни одного трека не переключено";
    private static final String SEP = "\n";

    private final boolean enabled;
    private final boolean autostartEnabled;
    private final List<String> blockedArtists;
    private final int skippedCount;
    private final String lastSkippedInfo;
    private final ThemeMode themeMode;

    public AntiMacanConfig(
            boolean enabled,
            List<String> blockedArtists,
            int skippedCount,
            boolean autostartEnabled,
            String lastSkippedInfo,
            ThemeMode themeMode) {
        this.enabled = enabled;
        this.autostartEnabled = autostartEnabled;
        List<String> clean = new ArrayList<>();
        if (blockedArtists != null) {
            for (String raw : blockedArtists) {
                String entry = ArtistBlockMatcher.sanitizeEntry(raw);
                if (!entry.isEmpty() && !containsIgnoreCase(clean, entry)) {
                    clean.add(entry);
                }
            }
        }
        this.blockedArtists = Collections.unmodifiableList(clean);
        this.skippedCount = Math.max(0, skippedCount);
        String trimmedInfo = lastSkippedInfo != null ? lastSkippedInfo.trim() : "";
        this.lastSkippedInfo = trimmedInfo.isEmpty() ? DEFAULT_LAST_SKIPPED : trimmedInfo;
        this.themeMode = themeMode != null ? themeMode : ThemeMode.AUTO;
    }

    public AntiMacanConfig(
            boolean enabled,
            List<String> blockedArtists,
            int skippedCount,
            boolean autostartEnabled,
            String lastSkippedInfo) {
        this(enabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, ThemeMode.AUTO);
    }

    public AntiMacanConfig(boolean enabled, List<String> blockedArtists, int skippedCount) {
        this(enabled, blockedArtists, skippedCount, true, DEFAULT_LAST_SKIPPED, ThemeMode.AUTO);
    }

    public static AntiMacanConfig defaults() {
        return new AntiMacanConfig(
                true,
                Collections.singletonList(DEFAULT_ARTIST),
                0,
                true,
                DEFAULT_LAST_SKIPPED,
                ThemeMode.AUTO);
    }

    private static boolean containsIgnoreCase(List<String> list, String candidate) {
        String norm = ArtistBlockMatcher.normalizeLower(candidate);
        for (String item : list) {
            if (ArtistBlockMatcher.normalizeLower(item).equals(norm)) {
                return true;
            }
        }
        return false;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isAutostartEnabled() {
        return autostartEnabled;
    }

    public List<String> getBlockedArtists() {
        return blockedArtists;
    }

    public int getSkippedCount() {
        return skippedCount;
    }

    public String getLastSkippedInfo() {
        return lastSkippedInfo;
    }

    public ThemeMode getThemeMode() {
        return themeMode;
    }

    public AntiMacanConfig withEnabled(boolean newEnabled) {
        return new AntiMacanConfig(newEnabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode);
    }

    public AntiMacanConfig withAutostartEnabled(boolean newAutostart) {
        return new AntiMacanConfig(enabled, blockedArtists, skippedCount, newAutostart, lastSkippedInfo, themeMode);
    }

    public AntiMacanConfig withThemeMode(ThemeMode newThemeMode) {
        return new AntiMacanConfig(
                enabled,
                blockedArtists,
                skippedCount,
                autostartEnabled,
                lastSkippedInfo,
                newThemeMode != null ? newThemeMode : ThemeMode.AUTO);
    }

    public AntiMacanConfig nextThemeMode() {
        return withThemeMode(themeMode.next());
    }

    public AntiMacanConfig addArtist(String rawArtist) {
        String clean = ArtistBlockMatcher.sanitizeEntry(rawArtist);
        if (clean.isEmpty() || containsIgnoreCase(blockedArtists, clean)) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        next.add(clean);
        return new AntiMacanConfig(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode);
    }

    public AntiMacanConfig insertArtistAt(int index, String rawArtist) {
        String clean = ArtistBlockMatcher.sanitizeEntry(rawArtist);
        if (clean.isEmpty() || containsIgnoreCase(blockedArtists, clean)) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        int pos = Math.max(0, Math.min(index, next.size()));
        next.add(pos, clean);
        return new AntiMacanConfig(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode);
    }

    public AntiMacanConfig replaceArtist(int index, String newArtist) {
        if (index < 0 || index >= blockedArtists.size()) {
            return addArtist(newArtist);
        }
        String clean = ArtistBlockMatcher.sanitizeEntry(newArtist);
        List<String> next = new ArrayList<>(blockedArtists);
        if (clean.isEmpty()) {
            next.remove(index);
        } else {
            next.set(index, clean);
        }
        return new AntiMacanConfig(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode);
    }

    public AntiMacanConfig removeArtistAt(int index) {
        if (index < 0 || index >= blockedArtists.size()) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        next.remove(index);
        return new AntiMacanConfig(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode);
    }

    public AntiMacanConfig resetToDefaultMacan() {
        return new AntiMacanConfig(
                enabled,
                Collections.singletonList(DEFAULT_ARTIST),
                skippedCount,
                autostartEnabled,
                lastSkippedInfo,
                themeMode);
    }

    public AntiMacanConfig recordSkippedTrack(String newLastSkippedInfo) {
        return new AntiMacanConfig(
                enabled,
                blockedArtists,
                skippedCount + 1,
                autostartEnabled,
                newLastSkippedInfo,
                themeMode);
    }

    public AntiMacanConfig withLastSkippedInfo(String info) {
        return new AntiMacanConfig(
                enabled,
                blockedArtists,
                skippedCount,
                autostartEnabled,
                info,
                themeMode);
    }

    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put(KEY_INITIALIZED, "true");
        map.put(KEY_ENABLED, Boolean.toString(enabled));
        map.put(KEY_AUTOSTART, Boolean.toString(autostartEnabled));
        map.put(KEY_ARTISTS, String.join(SEP, blockedArtists));
        map.put(KEY_SKIPPED_COUNT, Integer.toString(skippedCount));
        map.put(KEY_LAST_SKIPPED, lastSkippedInfo);
        map.put(KEY_THEME_MODE, themeMode.name());
        return map;
    }

    public static AntiMacanConfig fromMap(Map<String, String> map) {
        if (map == null || !"true".equalsIgnoreCase(map.get(KEY_INITIALIZED))) {
            return defaults();
        }
        String enRaw = map.get(KEY_ENABLED);
        boolean en = (enRaw == null) || !"false".equalsIgnoreCase(enRaw.trim());

        String autoRaw = map.get(KEY_AUTOSTART);
        boolean auto = (autoRaw == null) || !"false".equalsIgnoreCase(autoRaw.trim());

        String rawList = map.get(KEY_ARTISTS);
        List<String> parsed = new ArrayList<>();
        if (rawList != null && !rawList.isEmpty()) {
            for (String line : rawList.split("\n")) {
                String entry = ArtistBlockMatcher.sanitizeEntry(line);
                if (!entry.isEmpty()) {
                    parsed.add(entry);
                }
            }
        }

        int count = 0;
        try {
            String cntRaw = map.get(KEY_SKIPPED_COUNT);
            if (cntRaw != null) count = Integer.parseInt(cntRaw.trim());
        } catch (NumberFormatException ignored) {
        }

        String lastInfo = map.get(KEY_LAST_SKIPPED);
        ThemeMode theme = ThemeMode.parse(map.get(KEY_THEME_MODE));
        return new AntiMacanConfig(en, parsed, count, auto, lastInfo, theme);
    }
}
