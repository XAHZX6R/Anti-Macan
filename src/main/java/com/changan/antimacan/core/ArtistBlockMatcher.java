package com.changan.antimacan.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Поиск запрещённых исполнителей в метаданных трека (любой регистр, фиты, перечисления через запятую/&/feat,
 * защита от смешения похожих латинских/кириллических букв и автоматический алиас MACAN <-> Макан).
 */
public final class ArtistBlockMatcher {
    public static final int MAX_ARTIST_LEN = 64;

    private ArtistBlockMatcher() {
    }

    public static String sanitizeEntry(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                sb.append(c);
            }
        }
        String trimmed = collapseSpaces(sb.toString().trim());
        if (trimmed.length() > MAX_ARTIST_LEN) {
            return trimmed.substring(0, MAX_ARTIST_LEN).trim();
        }
        return trimmed;
    }

    private static String collapseSpaces(String s) {
        StringBuilder out = new StringBuilder(s.length());
        boolean prevSpace = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t') {
                if (!prevSpace) {
                    out.append(' ');
                    prevSpace = true;
                }
            } else {
                out.append(c);
                prevSpace = false;
            }
        }
        return out.toString();
    }

    /**
     * Нормализация строки для регистронезависимого сравнения (Locale.ROOT + ё->е).
     */
    public static String normalizeLower(String s) {
        if (s == null) return "";
        String lower = s.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return collapseSpaces(lower.trim());
    }

    /**
     * Сворачивает визуально идентичные кириллические буквы в латинские для защиты от смешанного написания (напр. MАCАN).
     */
    public static String foldHomoglyphsToLatin(String lower) {
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            switch (c) {
                case 'а': sb.append('a'); break;
                case 'в': sb.append('b'); break;
                case 'е': sb.append('e'); break;
                case 'к': sb.append('k'); break;
                case 'м': sb.append('m'); break;
                case 'н': sb.append('h'); break;
                case 'о': sb.append('o'); break;
                case 'р': sb.append('p'); break;
                case 'с': sb.append('c'); break;
                case 'т': sb.append('t'); break;
                case 'у': sb.append('y'); break;
                case 'х': sb.append('x'); break;
                default: sb.append(c); break;
            }
        }
        return sb.toString();
    }

    private static List<String> expandVariants(String blockedEntry) {
        String norm = normalizeLower(blockedEntry);
        if (norm.isEmpty()) return Collections.emptyList();
        List<String> variants = new ArrayList<>(3);
        variants.add(norm);
        String folded = foldHomoglyphsToLatin(norm);
        if (!variants.contains(folded)) {
            variants.add(folded);
        }
        // Для MACAN покрываем и латиницу "macan", и русскую транслитерацию "макан" (где 'к'/'н' != homoglyph 'c'/'n')
        if ("macan".equals(norm) || "макан".equals(norm) || "macah".equals(folded)) {
            if (!variants.contains("macan")) variants.add("macan");
            if (!variants.contains("макан")) variants.add("макан");
        }
        return variants;
    }

    /**
     * Возвращает имя сработавшего исполнителя из списка blockedArtists или null, если трек разрешён.
     * Проверяются поля исполнителя (artist, albumArtist, author, subtitle) и заголовок (на случай "MACAN - Кино" или "(feat. MACAN)").
     */
    public static String findMatchedArtist(
            List<String> blockedArtists,
            String artist,
            String albumArtist,
            String subtitle,
            String title
    ) {
        if (blockedArtists == null || blockedArtists.isEmpty()) {
            return null;
        }
        String[] fields = {artist, albumArtist, subtitle, title};
        for (String blocked : blockedArtists) {
            if (blocked == null) continue;
            String cleanDisplay = sanitizeEntry(blocked);
            if (cleanDisplay.isEmpty()) continue;

            List<String> variants = expandVariants(cleanDisplay);
            for (String field : fields) {
                if (field == null || field.isEmpty()) continue;
                String normField = normalizeLower(field);
                String foldedField = foldHomoglyphsToLatin(normField);
                for (String target : variants) {
                    if (containsTokenPhrase(normField, target) || containsTokenPhrase(foldedField, target)) {
                        return cleanDisplay;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Проверяет вхождение имени исполнителя по границам слов/разделителей (запятая, пробел, &, /, скобки, дефис),
     * чтобы ловить "OG Buda, MACAN" и "(feat. MACAN)", но не давать ложных срабатываний внутри чужих длинных слов.
     */
    public static boolean containsTokenPhrase(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty() || haystack.length() < needle.length()) {
            return false;
        }
        int from = 0;
        while (true) {
            int idx = haystack.indexOf(needle, from);
            if (idx < 0) return false;
            int end = idx + needle.length();
            boolean leftBoundary = (idx == 0) || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
            boolean rightBoundary = (end == haystack.length()) || !Character.isLetterOrDigit(haystack.charAt(end));
            if (leftBoundary && rightBoundary) {
                return true;
            }
            from = idx + 1;
        }
    }

    /**
     * Извлекает отдельных исполнителей из полей artist / title текущего трека для кнопки «+ В блок» в 1 тап.
     */
    public static List<String> extractIndividualArtists(String artistField, String titleField) {
        String source = sanitizeEntry(artistField);
        String lowerSource = normalizeLower(source);
        if (source.isEmpty()
                || "неизв. исполнитель".equals(lowerSource)
                || "unknown".equals(lowerSource)
                || "<unknown>".equals(lowerSource)
                || "unknown artist".equals(lowerSource)) {
            String title = sanitizeEntry(titleField);
            int dash = title.indexOf(" — ");
            if (dash < 0) {
                dash = title.indexOf(" - ");
            }
            source = dash > 0 ? title.substring(0, dash).trim() : "";
        }
        if (source.isEmpty()) {
            return Collections.emptyList();
        }
        String unified = source.replaceAll("(?i)\\s+(?:feat\\.?|ft\\.?|featuring|with)\\s+", ",");
        String[] parts = unified.split("[,;&/()]+");
        List<String> result = new ArrayList<>();
        for (String rawPart : parts) {
            String clean = sanitizeEntry(rawPart);
            if (clean.length() < 2) {
                continue;
            }
            String norm = normalizeLower(clean);
            if ("feat".equals(norm) || "ft".equals(norm) || "prod".equals(norm) || "various artists".equals(norm)) {
                continue;
            }
            boolean exists = false;
            for (String existing : result) {
                if (normalizeLower(existing).equals(norm)) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                result.add(clean);
            }
        }
        return result;
    }
}
