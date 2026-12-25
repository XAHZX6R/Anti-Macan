package com.changan.antimacan.core;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/**
 * Кодирование и декодирование блок-листа для обмена через буфер обмена и мессенджеры без интернета.
 * Поддерживает компактный формат ANTIMACAN1:<base64url> и обычный текст через запятую/перенос строки.
 */
public final class BlocklistCodec {
    public static final String PREFIX = "ANTIMACAN1:";
    public static final int MAX_INPUT_CHARS = 32768;
    public static final int MAX_IMPORT_ITEMS = 500;

    private BlocklistCodec() {
    }

    public static String encode(List<String> artists) {
        if (artists == null || artists.isEmpty()) {
            return PREFIX;
        }
        List<String> clean = new ArrayList<>();
        for (String raw : artists) {
            String item = ArtistBlockMatcher.sanitizeEntry(raw);
            if (!item.isEmpty() && !containsIgnoreCase(clean, item)) {
                clean.add(item);
            }
            if (clean.size() >= MAX_IMPORT_ITEMS) {
                break;
            }
        }
        String joined = String.join("\n", clean);
        String b64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(joined.getBytes(StandardCharsets.UTF_8));
        return PREFIX + b64;
    }

    public static List<String> decode(String rawText) {
        if (rawText == null) {
            return Collections.emptyList();
        }
        String trimmed = rawText.trim();
        if (trimmed.isEmpty()) {
            return Collections.emptyList();
        }
        if (trimmed.length() > MAX_INPUT_CHARS) {
            trimmed = trimmed.substring(0, MAX_INPUT_CHARS);
        }

        int prefixIdx = trimmed.indexOf(PREFIX);
        if (prefixIdx >= 0) {
            return decodePrefixed(trimmed, prefixIdx + PREFIX.length());
        }
        return parsePlainList(trimmed);
    }

    private static List<String> decodePrefixed(String text, int start) {
        int end = start;
        while (end < text.length()) {
            char c = text.charAt(end);
            boolean valid = (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '-' || c == '_';
            if (!valid) {
                break;
            }
            end++;
        }
        String token = text.substring(start, end);
        if (token.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(token);
            String body = new String(decoded, StandardCharsets.UTF_8);
            return parseLines(body.split("\n"));
        } catch (IllegalArgumentException ignored) {
            // Fail-closed: битый код ANTIMACAN1 не должен импортироваться как мусорный исполнитель.
            return Collections.emptyList();
        }
    }

    private static List<String> parsePlainList(String text) {
        String[] parts = text.split("[\r\n,;]+");
        return parseLines(parts);
    }

    private static List<String> parseLines(String[] parts) {
        List<String> out = new ArrayList<>();
        for (String part : parts) {
            String item = ArtistBlockMatcher.sanitizeEntry(part);
            if (!item.isEmpty() && !containsIgnoreCase(out, item)) {
                out.add(item);
            }
            if (out.size() >= MAX_IMPORT_ITEMS) {
                break;
            }
        }
        return out;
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
}
