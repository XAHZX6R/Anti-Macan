package com.changan.antimacan.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Полная энергонезависимая конфигурация и память последних состояний «Анти-Макан»:
 * - состояние главного тумблера (enabled) и временной паузы (на 1 трек или на N минут);
 * - флаг автозапуска с системой (autostartEnabled, по умолчанию ВКЛ);
 * - редактируемый список запрещённых исполнителей (по умолчанию предпрописан "MACAN");
 * - фильтры навязчивых версий треков (Sped Up, Slowed, Remix, Live);
 * - опциональный тихий щелчок реле при перехвате;
 * - счётчик, журнал последних 20 перехватов и топ срабатываний для карточки итогов;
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
    public static final String KEY_TEMP_PAUSE_UNTIL = "temp_pause_until_ms";
    public static final String KEY_ALLOW_ONE_SIG = "allow_one_track_sig";
    public static final String KEY_RELAY_CLICK = "relay_click_enabled";
    public static final String KEY_BLOCK_SPED_UP = "block_sped_up";
    public static final String KEY_BLOCK_SLOWED = "block_slowed";
    public static final String KEY_BLOCK_REMIX = "block_remix";
    public static final String KEY_BLOCK_LIVE = "block_live";
    public enum GtTheme {
        BRAUN("Классика Braun", false),
        CARBON_GOLD("Карбон Gold", true),
        COBALT_SPORT("Кобальт Sport", true),
        TUBE_HIFI("Ламповый Hi-Fi", true);

        private final String labelRu;
        private final boolean requiresGt;

        GtTheme(String labelRu, boolean requiresGt) {
            this.labelRu = labelRu;
            this.requiresGt = requiresGt;
        }

        public String labelRu() {
            return labelRu;
        }

        public boolean requiresGt() {
            return requiresGt;
        }

        public static GtTheme parse(String raw) {
            if (raw == null) {
                return BRAUN;
            }
            String norm = raw.trim().toUpperCase(Locale.ROOT);
            for (GtTheme t : values()) {
                if (t.name().equals(norm)) {
                    return t;
                }
            }
            return BRAUN;
        }
    }

    public enum RockerStyle {
        CLASSIC("Классика Braun", false),
        CARBON_GT("Карбон GT", true),
        TITAN_LINE("Титан Sport Line", true);

        private final String labelRu;
        private final boolean requiresGt;

        RockerStyle(String labelRu, boolean requiresGt) {
            this.labelRu = labelRu;
            this.requiresGt = requiresGt;
        }

        public String labelRu() {
            return labelRu;
        }

        public boolean requiresGt() {
            return requiresGt;
        }

        public static RockerStyle parse(String raw) {
            if (raw == null) {
                return CLASSIC;
            }
            String norm = raw.trim().toUpperCase(Locale.ROOT);
            // Миграция устаревшего стиля VU_METER -> TITAN_LINE
            if ("VU_METER".equals(norm)) {
                return TITAN_LINE;
            }
            for (RockerStyle s : values()) {
                if (s.name().equals(norm)) {
                    return s;
                }
            }
            return CLASSIC;
        }
    }

    public static final String KEY_SKIP_HISTORY = "skip_history_v1";
    public static final String KEY_HIT_COUNTS = "hit_counts_v1";
    public static final String KEY_GT_LICENSE = "gt_license_key_v1";
    public static final String KEY_GT_THEME = "gt_theme_v1";
    public static final String KEY_ROCKER_STYLE = "gt_rocker_style_v1";
    public static final String KEY_GT_BADGE = "gt_custom_badge_v1";
    public static final String KEY_CUSTOM_PRESETS = "custom_presets_v1";
    public static final String KEY_ACTIVE_PRESET = "active_preset_id_v1";
    public static final String KEY_ENABLED_PRESETS = "enabled_preset_ids_v1";

    public static final String DEFAULT_ARTIST = "MACAN";
    public static final String DEFAULT_LAST_SKIPPED = "Пока ни одного трека не переключено";
    public static final String ALLOW_ONE_WILDCARD = "*";
    public static final int MAX_HISTORY_ITEMS = 20;
    public static final int MAX_HIT_KEYS = 50;
    public static final long MAX_TEMP_PAUSE_WINDOW_MS = 24L * 3600_000L;

    private static final String SEP = "\n";
    private static final String TAB = "\t";

    private final boolean enabled;
    private final boolean autostartEnabled;
    private final List<String> blockedArtists;
    private final int skippedCount;
    private final String lastSkippedInfo;
    private final ThemeMode themeMode;
    private final long tempPauseUntilMs;
    private final String allowOneTrackSig;
    private final boolean relayClickEnabled;
    private final boolean blockSpedUp;
    private final boolean blockSlowed;
    private final boolean blockRemix;
    private final boolean blockLive;
    private final List<String> skipHistory;
    private final Map<String, Integer> hitCounts;
    private final String gtLicenseKey;
    private final GtTheme gtTheme;
    private final RockerStyle rockerStyle;
    private final String gtCustomBadge;
    private final List<ArtistPreset> customPresets;
    private final List<String> enabledPresetIds;

    public AntiMacanConfig(
            boolean enabled,
            List<String> blockedArtists,
            int skippedCount,
            boolean autostartEnabled,
            String lastSkippedInfo,
            ThemeMode themeMode,
            long tempPauseUntilMs,
            String allowOneTrackSig,
            boolean relayClickEnabled,
            boolean blockSpedUp,
            boolean blockSlowed,
            boolean blockRemix,
            boolean blockLive,
            List<String> skipHistory,
            Map<String, Integer> hitCounts) {
        this(
                enabled,
                blockedArtists,
                skippedCount,
                autostartEnabled,
                lastSkippedInfo,
                themeMode,
                tempPauseUntilMs,
                allowOneTrackSig,
                relayClickEnabled,
                blockSpedUp,
                blockSlowed,
                blockRemix,
                blockLive,
                skipHistory,
                hitCounts,
                "",
                GtTheme.BRAUN,
                RockerStyle.CLASSIC,
                "",
                Collections.emptyList(),
                Collections.emptyList());
    }

    public AntiMacanConfig(
            boolean enabled,
            List<String> blockedArtists,
            int skippedCount,
            boolean autostartEnabled,
            String lastSkippedInfo,
            ThemeMode themeMode,
            long tempPauseUntilMs,
            String allowOneTrackSig,
            boolean relayClickEnabled,
            boolean blockSpedUp,
            boolean blockSlowed,
            boolean blockRemix,
            boolean blockLive,
            List<String> skipHistory,
            Map<String, Integer> hitCounts,
            String gtLicenseKey,
            GtTheme gtTheme,
            RockerStyle rockerStyle,
            String gtCustomBadge,
            List<ArtistPreset> customPresets,
            List<String> enabledPresetIds) {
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
        this.tempPauseUntilMs = Math.max(0L, tempPauseUntilMs);
        this.allowOneTrackSig = allowOneTrackSig != null ? allowOneTrackSig.trim() : "";
        this.relayClickEnabled = relayClickEnabled;
        this.blockSpedUp = blockSpedUp;
        this.blockSlowed = blockSlowed;
        this.blockRemix = blockRemix;
        this.blockLive = blockLive;

        List<String> cleanHistory = new ArrayList<>();
        if (skipHistory != null) {
            for (String rawLine : skipHistory) {
                String safeLine = sanitizeSingleLine(rawLine, 140);
                if (!safeLine.isEmpty()) {
                    cleanHistory.add(safeLine);
                }
                if (cleanHistory.size() >= MAX_HISTORY_ITEMS) {
                    break;
                }
            }
        }
        this.skipHistory = Collections.unmodifiableList(cleanHistory);

        Map<String, Integer> cleanHits = new LinkedHashMap<>();
        if (hitCounts != null) {
            for (Map.Entry<String, Integer> e : hitCounts.entrySet()) {
                if (cleanHits.size() >= MAX_HIT_KEYS) {
                    break;
                }
                String key = sanitizeSingleLine(e.getKey(), ArtistBlockMatcher.MAX_ARTIST_LEN);
                int val = e.getValue() != null ? e.getValue() : 0;
                if (!key.isEmpty() && val > 0) {
                    cleanHits.put(key, val);
                }
            }
        }
        this.hitCounts = Collections.unmodifiableMap(cleanHits);
        this.gtLicenseKey = gtLicenseKey != null ? gtLicenseKey.trim() : "";
        this.gtTheme = gtTheme != null ? gtTheme : GtTheme.BRAUN;
        this.rockerStyle = rockerStyle != null ? rockerStyle : RockerStyle.CLASSIC;
        this.gtCustomBadge = GtLicenseVerifier.sanitizeBadge(gtCustomBadge);
        List<ArtistPreset> cleanPresets = new ArrayList<>();
        if (customPresets != null) {
            for (ArtistPreset p : customPresets) {
                if (p != null && !p.isBuiltIn() && !p.getName().isEmpty() && cleanPresets.size() < ArtistPreset.MAX_CUSTOM_PRESETS) {
                    cleanPresets.add(p);
                }
            }
        }
        this.customPresets = Collections.unmodifiableList(cleanPresets);
        List<String> cleanIds = new ArrayList<>();
        if (enabledPresetIds != null) {
            for (String rawId : enabledPresetIds) {
                if (rawId != null) {
                    String safeId = rawId.trim();
                    if (!safeId.isEmpty() && !ArtistPreset.BASE_PRESET_ID.equals(safeId) && !cleanIds.contains(safeId)) {
                        cleanIds.add(safeId);
                    }
                }
            }
        }
        this.enabledPresetIds = Collections.unmodifiableList(cleanIds);
    }

    public AntiMacanConfig(
            boolean enabled,
            List<String> blockedArtists,
            int skippedCount,
            boolean autostartEnabled,
            String lastSkippedInfo,
            ThemeMode themeMode) {
        this(
                enabled,
                blockedArtists,
                skippedCount,
                autostartEnabled,
                lastSkippedInfo,
                themeMode,
                0L,
                "",
                false,
                false,
                false,
                false,
                false,
                Collections.emptyList(),
                Collections.emptyMap());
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

    private static String sanitizeSingleLine(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= 0x20 && c != 0x7F && c != '\t') {
                sb.append(c);
            } else if (c == '\t') {
                sb.append(' ');
            }
        }
        String trimmed = sb.toString().trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen).trim() : trimmed;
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

    private AntiMacanConfig copyWith(
            boolean newEnabled,
            List<String> newArtists,
            int newSkippedCount,
            boolean newAutostart,
            String newLastInfo,
            ThemeMode newTheme,
            long newTempPauseUntilMs,
            String newAllowOneSig,
            boolean newRelayClick,
            boolean newBlockSpedUp,
            boolean newBlockSlowed,
            boolean newBlockRemix,
            boolean newBlockLive,
            List<String> newHistory,
            Map<String, Integer> newHits) {
        return new AntiMacanConfig(
                newEnabled,
                newArtists,
                newSkippedCount,
                newAutostart,
                newLastInfo,
                newTheme,
                newTempPauseUntilMs,
                newAllowOneSig,
                newRelayClick,
                newBlockSpedUp,
                newBlockSlowed,
                newBlockRemix,
                newBlockLive,
                newHistory,
                newHits,
                this.gtLicenseKey,
                this.gtTheme,
                this.rockerStyle,
                this.gtCustomBadge,
                this.customPresets,
                this.enabledPresetIds);
    }

    private AntiMacanConfig withGtFields(
            List<String> newArtists,
            boolean newBlockSpedUp,
            boolean newBlockSlowed,
            boolean newBlockRemix,
            boolean newBlockLive,
            String newLicenseKey,
            GtTheme newGtTheme,
            RockerStyle newRockerStyle,
            String newBadge,
            List<ArtistPreset> newPresets,
            List<String> newEnabledPresetIds) {
        return new AntiMacanConfig(
                this.enabled,
                newArtists,
                this.skippedCount,
                this.autostartEnabled,
                this.lastSkippedInfo,
                this.themeMode,
                this.tempPauseUntilMs,
                this.allowOneTrackSig,
                this.relayClickEnabled,
                newBlockSpedUp,
                newBlockSlowed,
                newBlockRemix,
                newBlockLive,
                this.skipHistory,
                this.hitCounts,
                newLicenseKey,
                newGtTheme,
                newRockerStyle,
                newBadge,
                newPresets,
                newEnabledPresetIds);
    }

    public String getGtLicenseKey() {
        return gtLicenseKey;
    }

    public GtTheme getGtTheme() {
        return gtTheme;
    }

    public RockerStyle getRockerStyle() {
        return rockerStyle;
    }

    public String getGtCustomBadge() {
        return gtCustomBadge;
    }

    public List<ArtistPreset> getCustomPresets() {
        return customPresets;
    }

    public List<String> getEnabledPresetIds() {
        return enabledPresetIds;
    }

    public ArtistPreset findPresetById(String presetId) {
        if (presetId == null || presetId.trim().isEmpty()) {
            return null;
        }
        for (ArtistPreset p : customPresets) {
            if (p.getId().equals(presetId)) {
                return p;
            }
        }
        for (ArtistPreset p : ArtistPreset.builtInPresets()) {
            if (p.getId().equals(presetId)) {
                return p;
            }
        }
        return null;
    }

    public List<ArtistPreset> effectiveEnabledPresets(boolean gtUnlocked) {
        if (enabledPresetIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<ArtistPreset> out = new ArrayList<>();
        boolean freeCustomUsed = false;
        for (String id : enabledPresetIds) {
            ArtistPreset p = findPresetById(id);
            if (p == null) {
                continue;
            }
            if (p.isRequiresGt() && !gtUnlocked) {
                continue;
            }
            if (!gtUnlocked && !p.isRequiresGt()) {
                if (freeCustomUsed) {
                    continue;
                }
                freeCustomUsed = true;
            }
            out.add(p);
        }
        return Collections.unmodifiableList(out);
    }

    public boolean isPresetEnabled(String presetId, boolean gtUnlocked) {
        for (ArtistPreset p : effectiveEnabledPresets(gtUnlocked)) {
            if (p.getId().equals(presetId)) {
                return true;
            }
        }
        return false;
    }

    public List<String> effectiveBlockedArtists(boolean gtUnlocked) {
        List<ArtistPreset> active = effectiveEnabledPresets(gtUnlocked);
        if (active.isEmpty()) {
            return blockedArtists;
        }
        List<String> merged = new ArrayList<>(blockedArtists);
        for (ArtistPreset p : active) {
            for (String artist : p.getArtists()) {
                if (!artist.isEmpty() && !containsIgnoreCase(merged, artist)) {
                    merged.add(artist);
                }
            }
        }
        return Collections.unmodifiableList(merged);
    }

    public boolean effectiveBlockSpedUp(boolean gtUnlocked) {
        if (blockSpedUp) {
            return true;
        }
        for (ArtistPreset p : effectiveEnabledPresets(gtUnlocked)) {
            if (p.isBlockSpedUp()) {
                return true;
            }
        }
        return false;
    }

    public boolean effectiveBlockSlowed(boolean gtUnlocked) {
        if (blockSlowed) {
            return true;
        }
        for (ArtistPreset p : effectiveEnabledPresets(gtUnlocked)) {
            if (p.isBlockSlowed()) {
                return true;
            }
        }
        return false;
    }

    public boolean effectiveBlockRemix(boolean gtUnlocked) {
        if (blockRemix) {
            return true;
        }
        for (ArtistPreset p : effectiveEnabledPresets(gtUnlocked)) {
            if (p.isBlockRemix()) {
                return true;
            }
        }
        return false;
    }

    public boolean effectiveBlockLive(boolean gtUnlocked) {
        if (blockLive) {
            return true;
        }
        for (ArtistPreset p : effectiveEnabledPresets(gtUnlocked)) {
            if (p.isBlockLive()) {
                return true;
            }
        }
        return false;
    }

    public boolean isGtUnlockedForDevice(String localDeviceCode) {
        return GtLicenseVerifier.verifyForDevice(gtLicenseKey, localDeviceCode).isValid();
    }

    public GtTheme effectiveGtTheme(boolean gtUnlocked) {
        return (!gtUnlocked && gtTheme.requiresGt()) ? GtTheme.BRAUN : gtTheme;
    }

    public RockerStyle effectiveRockerStyle(boolean gtUnlocked) {
        return (!gtUnlocked && rockerStyle.requiresGt()) ? RockerStyle.CLASSIC : rockerStyle;
    }

    public AntiMacanConfig withGtLicenseKey(String key) {
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                key, gtTheme, rockerStyle, gtCustomBadge, customPresets, enabledPresetIds);
    }

    public AntiMacanConfig withGtTheme(GtTheme newGtTheme) {
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, newGtTheme, rockerStyle, gtCustomBadge, customPresets, enabledPresetIds);
    }

    public AntiMacanConfig withRockerStyle(RockerStyle newRockerStyle) {
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, gtTheme, newRockerStyle, gtCustomBadge, customPresets, enabledPresetIds);
    }

    public AntiMacanConfig withGtCustomBadge(String newBadge) {
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, gtTheme, rockerStyle, newBadge, customPresets, enabledPresetIds);
    }

    public AntiMacanConfig togglePresetEnabled(String presetId, boolean gtUnlocked) {
        ArtistPreset target = findPresetById(presetId);
        if (target == null) {
            return this;
        }
        if (target.isRequiresGt() && !gtUnlocked) {
            return this;
        }
        List<String> next = new ArrayList<>(enabledPresetIds);
        if (next.contains(target.getId())) {
            next.remove(target.getId());
        } else {
            if (!gtUnlocked && !target.isRequiresGt()) {
                // В бесплатной версии одновременно активен 1 свой профиль
                next.removeIf(id -> {
                    ArtistPreset p = findPresetById(id);
                    return p != null && !p.isRequiresGt();
                });
            }
            next.add(target.getId());
        }
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, gtTheme, rockerStyle, gtCustomBadge, customPresets, next);
    }

    public AntiMacanConfig addCustomPreset(
            String rawName,
            List<String> artists,
            boolean spedUp,
            boolean slowed,
            boolean remix,
            boolean live,
            long nowMs,
            boolean enableImmediately,
            boolean gtUnlocked) {
        String name = ArtistPreset.sanitizeName(rawName);
        if (name.isEmpty()) {
            return this;
        }
        List<ArtistPreset> nextPresets = new ArrayList<>(customPresets);
        if (nextPresets.size() >= ArtistPreset.MAX_CUSTOM_PRESETS) {
            return this;
        }
        ArtistPreset created = ArtistPreset.createCustom(
                name, artists, spedUp, slowed, remix, live, nowMs);
        nextPresets.add(created);

        List<String> nextEnabled = new ArrayList<>(enabledPresetIds);
        if (enableImmediately) {
            if (!gtUnlocked) {
                nextEnabled.removeIf(id -> {
                    ArtistPreset p = findPresetById(id);
                    return p != null && !p.isRequiresGt();
                });
            }
            nextEnabled.add(created.getId());
        }
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, gtTheme, rockerStyle, gtCustomBadge, nextPresets, nextEnabled);
    }

    public AntiMacanConfig updateCustomPreset(
            String presetId,
            String newName,
            List<String> newArtists,
            boolean spedUp,
            boolean slowed,
            boolean remix,
            boolean live) {
        if (presetId == null || presetId.trim().isEmpty()) {
            return this;
        }
        List<ArtistPreset> nextPresets = new ArrayList<>(customPresets);
        boolean updated = false;
        for (int i = 0; i < nextPresets.size(); i++) {
            ArtistPreset p = nextPresets.get(i);
            if (p.getId().equals(presetId)) {
                nextPresets.set(i, p.withUpdatedContent(newName, newArtists, spedUp, slowed, remix, live));
                updated = true;
                break;
            }
        }
        if (!updated) {
            return this;
        }
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, gtTheme, rockerStyle, gtCustomBadge, nextPresets, enabledPresetIds);
    }

    public AntiMacanConfig saveCurrentAsCustomPreset(String rawName, long nowMs) {
        return addCustomPreset(
                rawName, blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive, nowMs, false, true);
    }

    public AntiMacanConfig removeCustomPreset(String presetId) {
        if (presetId == null || presetId.trim().isEmpty()) {
            return this;
        }
        List<ArtistPreset> next = new ArrayList<>();
        for (ArtistPreset p : customPresets) {
            if (!p.getId().equals(presetId)) {
                next.add(p);
            }
        }
        List<String> nextEnabled = new ArrayList<>(enabledPresetIds);
        nextEnabled.remove(presetId);
        return withGtFields(blockedArtists, blockSpedUp, blockSlowed, blockRemix, blockLive,
                gtLicenseKey, gtTheme, rockerStyle, gtCustomBadge, next, nextEnabled);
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

    public long getTempPauseUntilMs() {
        return tempPauseUntilMs;
    }

    public String getAllowOneTrackSig() {
        return allowOneTrackSig;
    }

    public boolean isAllowOneTrackActive() {
        return enabled && !allowOneTrackSig.isEmpty();
    }

    public boolean isTempTimedPauseActive(long nowWallMs) {
        return enabled
                && tempPauseUntilMs > nowWallMs
                && (tempPauseUntilMs - nowWallMs) <= MAX_TEMP_PAUSE_WINDOW_MS;
    }

    public int remainingTempPauseSeconds(long nowWallMs) {
        if (!isTempTimedPauseActive(nowWallMs)) {
            return 0;
        }
        return (int) Math.max(1L, (tempPauseUntilMs - nowWallMs + 999L) / 1000L);
    }

    public boolean isRelayClickEnabled() {
        return relayClickEnabled;
    }

    public boolean isBlockSpedUp() {
        return blockSpedUp;
    }

    public boolean isBlockSlowed() {
        return blockSlowed;
    }

    public boolean isBlockRemix() {
        return blockRemix;
    }

    public boolean isBlockLive() {
        return blockLive;
    }

    public List<String> getSkipHistory() {
        return skipHistory;
    }

    public Map<String, Integer> getHitCounts() {
        return hitCounts;
    }

    public List<Map.Entry<String, Integer>> topHits(int limit) {
        if (limit <= 0 || hitCounts.isEmpty()) {
            return Collections.emptyList();
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(hitCounts.entrySet());
        sorted.sort((a, b) -> {
            int cmp = Integer.compare(b.getValue(), a.getValue());
            return cmp != 0 ? cmp : a.getKey().compareToIgnoreCase(b.getKey());
        });
        return sorted.size() > limit ? sorted.subList(0, limit) : sorted;
    }

    public AntiMacanConfig withEnabled(boolean newEnabled) {
        return copyWith(newEnabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                0L, "", relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive, skipHistory, hitCounts);
    }

    public AntiMacanConfig withAutostartEnabled(boolean newAutostart) {
        return copyWith(enabled, blockedArtists, skippedCount, newAutostart, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig withThemeMode(ThemeMode newThemeMode) {
        return copyWith(enabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo,
                newThemeMode != null ? newThemeMode : ThemeMode.AUTO,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig nextThemeMode() {
        return withThemeMode(themeMode.next());
    }

    public AntiMacanConfig withTempPauseMinutes(int minutes, long nowWallMs) {
        int safeMinutes = Math.max(1, Math.min(minutes, 180));
        long until = nowWallMs + safeMinutes * 60_000L;
        return copyWith(true, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                until, "", relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive, skipHistory, hitCounts);
    }

    public AntiMacanConfig withAllowOneTrack(String sigOrWildcard) {
        String clean = sigOrWildcard != null ? sigOrWildcard.trim() : ALLOW_ONE_WILDCARD;
        if (clean.isEmpty()) {
            clean = ALLOW_ONE_WILDCARD;
        }
        return copyWith(true, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                0L, clean, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive, skipHistory, hitCounts);
    }

    public AntiMacanConfig withClearedTempPause() {
        if (tempPauseUntilMs == 0L && allowOneTrackSig.isEmpty()) {
            return this;
        }
        return copyWith(enabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                0L, "", relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive, skipHistory, hitCounts);
    }

    public AntiMacanConfig withRelayClickEnabled(boolean value) {
        return copyWith(enabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, value, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig withVersionFilters(boolean spedUp, boolean slowed, boolean remix, boolean live) {
        return copyWith(enabled, blockedArtists, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, spedUp, slowed, remix, live,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig addArtist(String rawArtist) {
        String clean = ArtistBlockMatcher.sanitizeEntry(rawArtist);
        if (clean.isEmpty() || containsIgnoreCase(blockedArtists, clean)) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        next.add(clean);
        return copyWith(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig importArtists(List<String> incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        int added = 0;
        for (String raw : incoming) {
            String clean = ArtistBlockMatcher.sanitizeEntry(raw);
            if (!clean.isEmpty() && !containsIgnoreCase(next, clean)) {
                next.add(clean);
                added++;
            }
        }
        if (added == 0) {
            return this;
        }
        return copyWith(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig insertArtistAt(int index, String rawArtist) {
        String clean = ArtistBlockMatcher.sanitizeEntry(rawArtist);
        if (clean.isEmpty() || containsIgnoreCase(blockedArtists, clean)) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        int pos = Math.max(0, Math.min(index, next.size()));
        next.add(pos, clean);
        return copyWith(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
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
        return copyWith(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig removeArtistAt(int index) {
        if (index < 0 || index >= blockedArtists.size()) {
            return this;
        }
        List<String> next = new ArrayList<>(blockedArtists);
        next.remove(index);
        return copyWith(enabled, next, skippedCount, autostartEnabled, lastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig resetToDefaultMacan() {
        return copyWith(enabled, Collections.singletonList(DEFAULT_ARTIST), skippedCount, autostartEnabled,
                lastSkippedInfo, themeMode, tempPauseUntilMs, allowOneTrackSig, relayClickEnabled,
                blockSpedUp, blockSlowed, blockRemix, blockLive, skipHistory, hitCounts);
    }

    public AntiMacanConfig recordSkippedTrack(String newLastSkippedInfo) {
        return copyWith(enabled, blockedArtists, skippedCount + 1, autostartEnabled, newLastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
    }

    public AntiMacanConfig recordSkippedEvent(String newLastSkippedInfo, String hitKey, String historyLine) {
        List<String> nextHistory = new ArrayList<>(skipHistory.size() + 1);
        String cleanLine = sanitizeSingleLine(historyLine, 140);
        if (!cleanLine.isEmpty()) {
            nextHistory.add(cleanLine);
        }
        for (String existing : skipHistory) {
            if (nextHistory.size() >= MAX_HISTORY_ITEMS) {
                break;
            }
            nextHistory.add(existing);
        }

        Map<String, Integer> nextHits = new LinkedHashMap<>(hitCounts);
        String cleanKey = sanitizeSingleLine(hitKey, ArtistBlockMatcher.MAX_ARTIST_LEN);
        if (!cleanKey.isEmpty()) {
            String existingKey = null;
            String normKey = ArtistBlockMatcher.normalizeLower(cleanKey);
            for (String k : nextHits.keySet()) {
                if (ArtistBlockMatcher.normalizeLower(k).equals(normKey)) {
                    existingKey = k;
                    break;
                }
            }
            if (existingKey != null) {
                nextHits.put(existingKey, nextHits.get(existingKey) + 1);
            } else if (nextHits.size() < MAX_HIT_KEYS) {
                nextHits.put(cleanKey, 1);
            }
        }

        return copyWith(enabled, blockedArtists, skippedCount + 1, autostartEnabled, newLastSkippedInfo, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                nextHistory, nextHits);
    }

    public AntiMacanConfig clearStatistics() {
        return copyWith(enabled, blockedArtists, 0, autostartEnabled, DEFAULT_LAST_SKIPPED, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                Collections.emptyList(), Collections.emptyMap());
    }

    public AntiMacanConfig withLastSkippedInfo(String info) {
        return copyWith(enabled, blockedArtists, skippedCount, autostartEnabled, info, themeMode,
                tempPauseUntilMs, allowOneTrackSig, relayClickEnabled, blockSpedUp, blockSlowed, blockRemix, blockLive,
                skipHistory, hitCounts);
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
        map.put(KEY_TEMP_PAUSE_UNTIL, Long.toString(tempPauseUntilMs));
        map.put(KEY_ALLOW_ONE_SIG, allowOneTrackSig);
        map.put(KEY_RELAY_CLICK, Boolean.toString(relayClickEnabled));
        map.put(KEY_BLOCK_SPED_UP, Boolean.toString(blockSpedUp));
        map.put(KEY_BLOCK_SLOWED, Boolean.toString(blockSlowed));
        map.put(KEY_BLOCK_REMIX, Boolean.toString(blockRemix));
        map.put(KEY_BLOCK_LIVE, Boolean.toString(blockLive));
        map.put(KEY_SKIP_HISTORY, String.join(SEP, skipHistory));

        StringBuilder hitsBuf = new StringBuilder();
        for (Map.Entry<String, Integer> e : hitCounts.entrySet()) {
            if (hitsBuf.length() > 0) {
                hitsBuf.append(SEP);
            }
            hitsBuf.append(e.getKey()).append(TAB).append(e.getValue());
        }
        map.put(KEY_HIT_COUNTS, hitsBuf.toString());
        map.put(KEY_GT_LICENSE, gtLicenseKey);
        map.put(KEY_GT_THEME, gtTheme.name());
        map.put(KEY_ROCKER_STYLE, rockerStyle.name());
        map.put(KEY_GT_BADGE, gtCustomBadge);
        map.put(KEY_CUSTOM_PRESETS, ArtistPreset.encodeCustomPresets(customPresets));
        map.put(KEY_ENABLED_PRESETS, String.join(SEP, enabledPresetIds));
        return map;
    }

    private static boolean parseBool(String raw, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        String norm = raw.trim();
        if ("true".equalsIgnoreCase(norm)) {
            return true;
        }
        if ("false".equalsIgnoreCase(norm)) {
            return false;
        }
        return fallback;
    }

    public static AntiMacanConfig fromMap(Map<String, String> map) {
        if (map == null || !"true".equalsIgnoreCase(map.get(KEY_INITIALIZED))) {
            return defaults();
        }
        boolean en = parseBool(map.get(KEY_ENABLED), true);
        boolean auto = parseBool(map.get(KEY_AUTOSTART), true);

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

        long tempUntil = 0L;
        try {
            String rawUntil = map.get(KEY_TEMP_PAUSE_UNTIL);
            if (rawUntil != null) tempUntil = Long.parseLong(rawUntil.trim());
        } catch (NumberFormatException ignored) {
        }

        List<String> history = new ArrayList<>();
        String rawHistory = map.get(KEY_SKIP_HISTORY);
        if (rawHistory != null && !rawHistory.isEmpty()) {
            for (String line : rawHistory.split("\n")) {
                String safe = sanitizeSingleLine(line, 140);
                if (!safe.isEmpty()) {
                    history.add(safe);
                }
            }
        }

        Map<String, Integer> hits = new LinkedHashMap<>();
        String rawHits = map.get(KEY_HIT_COUNTS);
        if (rawHits != null && !rawHits.isEmpty()) {
            for (String line : rawHits.split("\n")) {
                int tab = line.lastIndexOf('\t');
                if (tab <= 0 || tab >= line.length() - 1) {
                    continue;
                }
                String k = line.substring(0, tab);
                try {
                    int v = Integer.parseInt(line.substring(tab + 1).trim());
                    if (v > 0) {
                        hits.put(k, v);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }

        List<String> enabledIds = new ArrayList<>();
        String rawEnabled = map.get(KEY_ENABLED_PRESETS);
        if (rawEnabled != null) {
            if (!rawEnabled.isEmpty()) {
                for (String line : rawEnabled.split("\n")) {
                    String safe = line.trim();
                    if (!safe.isEmpty() && !enabledIds.contains(safe)) {
                        enabledIds.add(safe);
                    }
                }
            }
        } else {
            String legacyActive = map.get(KEY_ACTIVE_PRESET);
            if (legacyActive != null && !legacyActive.trim().isEmpty()
                    && !ArtistPreset.BASE_PRESET_ID.equals(legacyActive.trim())) {
                enabledIds.add(legacyActive.trim());
            }
        }

        return new AntiMacanConfig(
                en,
                parsed,
                count,
                auto,
                map.get(KEY_LAST_SKIPPED),
                ThemeMode.parse(map.get(KEY_THEME_MODE)),
                tempUntil,
                map.get(KEY_ALLOW_ONE_SIG),
                parseBool(map.get(KEY_RELAY_CLICK), false),
                parseBool(map.get(KEY_BLOCK_SPED_UP), false),
                parseBool(map.get(KEY_BLOCK_SLOWED), false),
                parseBool(map.get(KEY_BLOCK_REMIX), false),
                parseBool(map.get(KEY_BLOCK_LIVE), false),
                history,
                hits,
                map.get(KEY_GT_LICENSE),
                GtTheme.parse(map.get(KEY_GT_THEME)),
                RockerStyle.parse(map.get(KEY_ROCKER_STYLE)),
                map.get(KEY_GT_BADGE),
                ArtistPreset.decodeCustomPresets(map.get(KEY_CUSTOM_PRESETS)),
                enabledIds);
    }
}
