package com.changan.antimacan.core;

/**
 * Фильтр навязчивых версий треков (Sped Up / Slowed + Reverb / Remix / Live).
 * Работает по границам слов и аккуратным маркерам, чтобы не блокировать обычные песни вроде "Alive" или "Live Forever".
 */
public final class TrackVersionFilter {
    private static final String[] SPED_UP_MARKERS = {
            "sped up", "speed up", "spedup", "nightcore", "ускоренная", "ускоренный"
    };
    private static final String[] SLOWED_MARKERS = {
            "slowed", "reverb", "slow + reverb", "замедленная", "замедленный"
    };
    private static final String[] REMIX_MARKERS = {
            "remix", "ремикс", "bootleg", "vip mix", "phonk remix"
    };
    private static final String[] LIVE_MARKERS = {
            "(live)", "[live]", "(live ", "[live ", " - live", " — live", "live version", "live at "
    };

    private TrackVersionFilter() {
    }

    public static String findMatchedVersionLabel(
            boolean blockSpedUp,
            boolean blockSlowed,
            boolean blockRemix,
            boolean blockLive,
            String title,
            String subtitle
    ) {
        if (!blockSpedUp && !blockSlowed && !blockRemix && !blockLive) {
            return null;
        }
        String normTitle = ArtistBlockMatcher.normalizeLower(title);
        String normSub = ArtistBlockMatcher.normalizeLower(subtitle);

        if (blockSpedUp && (matchesAnyToken(normTitle, SPED_UP_MARKERS) || matchesAnyToken(normSub, SPED_UP_MARKERS))) {
            return "Sped Up";
        }
        if (blockSlowed && (matchesAnyToken(normTitle, SLOWED_MARKERS) || matchesAnyToken(normSub, SLOWED_MARKERS))) {
            return "Slowed";
        }
        if (blockRemix && (matchesAnyToken(normTitle, REMIX_MARKERS) || matchesAnyToken(normSub, REMIX_MARKERS))) {
            return "Remix";
        }
        if (blockLive && (matchesLive(normTitle) || matchesLive(normSub))) {
            return "Live";
        }
        return null;
    }

    private static boolean matchesAnyToken(String normalized, String[] markers) {
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }
        for (String marker : markers) {
            if (ArtistBlockMatcher.containsTokenPhrase(normalized, marker)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesLive(String normalized) {
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }
        for (String marker : LIVE_MARKERS) {
            int idx = normalized.indexOf(marker);
            if (idx < 0) {
                continue;
            }
            if (" - live".equals(marker) || " — live".equals(marker)) {
                int end = idx + marker.length();
                if (end == normalized.length() || !Character.isLetterOrDigit(normalized.charAt(end))) {
                    return true;
                }
            } else {
                return true;
            }
        }
        return false;
    }
}
