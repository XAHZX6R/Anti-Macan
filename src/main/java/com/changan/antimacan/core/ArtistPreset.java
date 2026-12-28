package com.changan.antimacan.core;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Пресеты блок-листа: встроенные (базовый + GT-паки) и пользовательские профили (до 12 шт.).
 * Сериализуются безопасно через Base64url полей, чтобы любые символы в названиях не ломали разбор.
 */
public final class ArtistPreset {
    public static final int MAX_CUSTOM_PRESETS = 12;
    public static final int MAX_NAME_LEN = 24;
    public static final String BASE_PRESET_ID = "base-macan";

    private final String id;
    private final String name;
    private final List<String> artists;
    private final boolean builtIn;
    private final boolean requiresGt;
    private final boolean blockSpedUp;
    private final boolean blockSlowed;
    private final boolean blockRemix;
    private final boolean blockLive;

    public ArtistPreset(
            String id,
            String name,
            List<String> artists,
            boolean builtIn,
            boolean requiresGt,
            boolean blockSpedUp,
            boolean blockSlowed,
            boolean blockRemix,
            boolean blockLive) {
        this.id = sanitizeId(id);
        this.name = sanitizeName(name);
        List<String> clean = new ArrayList<>();
        if (artists != null) {
            for (String raw : artists) {
                String entry = ArtistBlockMatcher.sanitizeEntry(raw);
                if (!entry.isEmpty() && !containsIgnoreCase(clean, entry)) {
                    clean.add(entry);
                }
            }
        }
        this.artists = Collections.unmodifiableList(clean);
        this.builtIn = builtIn;
        this.requiresGt = requiresGt;
        this.blockSpedUp = blockSpedUp;
        this.blockSlowed = blockSlowed;
        this.blockRemix = blockRemix;
        this.blockLive = blockLive;
    }

    public static List<ArtistPreset> builtInPresets() {
        return Collections.unmodifiableList(Arrays.asList(
                new ArtistPreset(
                        "gt-charts",
                        "Кальян & Пацанский чарт",
                        Arrays.asList(
                                "MACAN", "Jakone", "A.V.G", "Xcho", "SCIRENA", "10AGE",
                                "Ramil'", "HammAli & Navai", "ELMAN", "Andro", "Gafur", "Santiz",
                                "NЮ", "Канги", "Bakr", "Janaga", "V $ X V PRiNCE", "Mona"),
                        true,
                        true,
                        false,
                        false,
                        false,
                        false),
                new ArtistPreset(
                        "gt-pop-tiktok",
                        "Попса & ТикТок-радио",
                        Arrays.asList(
                                "INSTASAMKA", "ANNA ASTI", "Егор Крид", "Клава Кока", "Ольга Бузова", "Филипп Киркоров",
                                "Люся Чеботина", "Валя Карнавал", "Милана Хаметова", "DAVA", "Хабиб", "NILETTO",
                                "GAYAZOV$ BROTHER$", "Artik & Asti", "Ханна", "Мари Краймбрери", "Zivert", "SHAMAN"),
                        true,
                        true,
                        false,
                        false,
                        false,
                        false),
                new ArtistPreset(
                        "gt-trap-new",
                        "Трэп & Автотюн",
                        Arrays.asList(
                                "MORGENSHTERN", "OG Buda", "MAYOT", "SODA LUV", "Toxi$", "Big Baby Tape",
                                "kizaru", "LOVV66", "163ONMYNECK", "Scally Milano", "uglystephan", "Платина",
                                "Pharaoh", "GONE.Fludd", "Bushido Zho", "Heronwater", "Kai Angel", "9mice"),
                        true,
                        true,
                        false,
                        false,
                        false,
                        false),
                new ArtistPreset(
                        "gt-pure-originals",
                        "Без Sped Up, Slowed и ремиксов",
                        Collections.emptyList(),
                        true,
                        true,
                        true,
                        true,
                        true,
                        false)
        ));
    }

    public ArtistPreset withUpdatedContent(
            String newName,
            List<String> newArtists,
            boolean newBlockSpedUp,
            boolean newBlockSlowed,
            boolean newBlockRemix,
            boolean newBlockLive) {
        String safeName = sanitizeName(newName);
        if (safeName.isEmpty()) {
            safeName = this.name;
        }
        return new ArtistPreset(
                this.id,
                safeName,
                newArtists,
                this.builtIn,
                this.requiresGt,
                newBlockSpedUp,
                newBlockSlowed,
                newBlockRemix,
                newBlockLive);
    }

    public static ArtistPreset createCustom(
            String rawName,
            List<String> artists,
            boolean blockSpedUp,
            boolean blockSlowed,
            boolean blockRemix,
            boolean blockLive,
            long seedTimeMs) {
        String name = sanitizeName(rawName);
        if (name.isEmpty()) {
            name = "Мой пресет";
        }
        String id = "u-" + Long.toString(Math.abs(seedTimeMs), 36) + "-" + Integer.toString(Math.abs(name.hashCode() % 1296), 36);
        return new ArtistPreset(id, name, artists, false, false, blockSpedUp, blockSlowed, blockRemix, blockLive);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<String> getArtists() {
        return artists;
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    public boolean isRequiresGt() {
        return requiresGt;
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

    public static String encodeCustomPresets(List<ArtistPreset> presets) {
        if (presets == null || presets.isEmpty()) {
            return "";
        }
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (ArtistPreset p : presets) {
            if (p == null || p.builtIn || p.name.isEmpty()) {
                continue;
            }
            if (count >= MAX_CUSTOM_PRESETS) {
                break;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            int flags = (p.blockSpedUp ? 1 : 0)
                    | (p.blockSlowed ? 2 : 0)
                    | (p.blockRemix ? 4 : 0)
                    | (p.blockLive ? 8 : 0);
            String artistsJoined = String.join("\n", p.artists);
            sb.append(enc.encodeToString(p.id.getBytes(StandardCharsets.UTF_8))).append('|')
                    .append(enc.encodeToString(p.name.getBytes(StandardCharsets.UTF_8))).append('|')
                    .append(flags).append('|')
                    .append(enc.encodeToString(artistsJoined.getBytes(StandardCharsets.UTF_8)));
            count++;
        }
        return sb.toString();
    }

    public static List<ArtistPreset> decodeCustomPresets(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        Base64.Decoder dec = Base64.getUrlDecoder();
        List<ArtistPreset> out = new ArrayList<>();
        for (String line : raw.split("\\r?\\n")) {
            if (out.size() >= MAX_CUSTOM_PRESETS) {
                break;
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\|", -1);
            if (parts.length != 4) {
                continue;
            }
            try {
                String id = new String(dec.decode(parts[0]), StandardCharsets.UTF_8);
                String name = new String(dec.decode(parts[1]), StandardCharsets.UTF_8);
                int flags = Integer.parseInt(parts[2]);
                String artistsRaw = new String(dec.decode(parts[3]), StandardCharsets.UTF_8);
                List<String> artists = new ArrayList<>();
                if (!artistsRaw.isEmpty()) {
                    for (String a : artistsRaw.split("\\r?\\n")) {
                        String entry = ArtistBlockMatcher.sanitizeEntry(a);
                        if (!entry.isEmpty()) {
                            artists.add(entry);
                        }
                    }
                }
                if (!name.trim().isEmpty()) {
                    out.add(new ArtistPreset(
                            id,
                            name,
                            artists,
                            false,
                            false,
                            (flags & 1) != 0,
                            (flags & 2) != 0,
                            (flags & 4) != 0,
                            (flags & 8) != 0));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return Collections.unmodifiableList(out);
    }

    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replaceAll("[\\r\\n\\t|]+", " ").replaceAll("\\s+", " ").trim();
        return cleaned.length() > MAX_NAME_LEN ? cleaned.substring(0, MAX_NAME_LEN).trim() : cleaned;
    }

    public static String sanitizeId(String raw) {
        if (raw == null) {
            return "custom";
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        if (cleaned.isEmpty()) {
            return "custom";
        }
        return cleaned.length() > 36 ? cleaned.substring(0, 36) : cleaned;
    }

    private static boolean containsIgnoreCase(List<String> list, String target) {
        for (String s : list) {
            if (s.equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }
}
