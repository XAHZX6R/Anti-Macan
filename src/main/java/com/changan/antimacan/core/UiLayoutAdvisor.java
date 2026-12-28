package com.changan.antimacan.core;

import java.util.List;
import java.util.Locale;

/**
 * Расчёт адаптивной раскладки и темы «Анти-Макан»:
 * - двухколоночная приборная панель для автомобильных ГУ (1920x720, 1280x720), планшетов и горизонтального режима;
 * - вертикальная прокручиваемая раскладка одной колонкой для смартфонов в портретной ориентации;
 * - в режиме AUTO автомобильные ГУ используют антибликовую ночную консоль, а смартфоны следуют теме ОС.
 */
public final class UiLayoutAdvisor {
    public static final int TABLET_MIN_WIDTH_DP = 680;
    public static final int LANDSCAPE_MIN_WIDTH_DP = 560;
    public static final int MOBILE_COLLAPSED_ARTIST_LIMIT = 12;

    private UiLayoutAdvisor() {
    }

    public static boolean isTwoColumnDashboard(int widthDp, int heightDp) {
        int w = Math.max(0, widthDp);
        int h = Math.max(0, heightDp);
        if (w >= TABLET_MIN_WIDTH_DP) {
            return true;
        }
        return w > h && w >= LANDSCAPE_MIN_WIDTH_DP;
    }

    public static boolean isCarHeadUnit(int smallestWidthDp, int widthDp, int heightDp, boolean carUiMode) {
        if (carUiMode) {
            return true;
        }
        int w = Math.max(0, widthDp);
        int h = Math.max(0, heightDp);
        if (smallestWidthDp > 0) {
            return smallestWidthDp >= 600 && w > h;
        }
        return w >= TABLET_MIN_WIDTH_DP && w > h;
    }

    public static boolean isTelevision(boolean tvUiMode, boolean hasLeanbackFeature) {
        return tvUiMode || hasLeanbackFeature;
    }

    public static String autostartLabel(boolean carHeadUnit) {
        return autostartLabel(carHeadUnit, false);
    }

    public static String autostartLabel(boolean carHeadUnit, boolean isTv) {
        if (isTv) {
            return "Автозапуск при включении ТВ и удержание в фоне";
        }
        return carHeadUnit
                ? "Автозапуск со стартом ГУ и удержание в фоне"
                : "Автозагрузка после перезагрузки";
    }

    public static String hiddenSettingsButtonLabel(boolean carHeadUnit) {
        return hiddenSettingsButtonLabel(carHeadUnit, false);
    }

    public static String hiddenSettingsButtonLabel(boolean carHeadUnit, boolean isTv) {
        if (isTv) {
            return "Меню скрыто на ТВ?";
        }
        return carHeadUnit ? "Меню скрыто на ГУ?" : "Настройки скрыты?";
    }

    /**
     * Форматирует компактный подзаголовок главной клавиши для любого размера блок-листа (включая 100+ артистов).
     */
    public static String formatActiveFilterSubtitle(List<String> artists) {
        if (artists == null || artists.isEmpty()) {
            return "Добавьте исполнителя в блок-лист";
        }
        String first = artists.get(0) == null ? "" : artists.get(0).trim();
        if (artists.size() == 1) {
            return "В блоке: " + truncateName(first, 26) + "  ·  мгновенный пропуск";
        }
        if (artists.size() == 2) {
            String second = artists.get(1) == null ? "" : artists.get(1).trim();
            if (first.length() + second.length() <= 22) {
                return "В блоке: " + first + ", " + second + "  ·  автопропуск";
            }
        }
        return "В блоке: " + truncateName(first, 18) + " и ещё " + (artists.size() - 1) + "  ·  автопропуск";
    }

    public static String russianCountWord(int count, String one, String twoFour, String fivePlus) {
        int n = Math.abs(count) % 100;
        if (n >= 11 && n <= 19) {
            return fivePlus;
        }
        int n1 = n % 10;
        if (n1 == 1) {
            return one;
        }
        if (n1 >= 2 && n1 <= 4) {
            return twoFour;
        }
        return fivePlus;
    }

    private static String truncateName(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, Math.max(1, maxLen - 1)).trim() + "…";
    }

    public static boolean resolveDarkTheme(
            AntiMacanConfig.ThemeMode mode,
            boolean systemNightActive,
            boolean twoColumnCockpit) {
        if (mode == AntiMacanConfig.ThemeMode.DARK) {
            return true;
        }
        if (mode == AntiMacanConfig.ThemeMode.LIGHT) {
            return false;
        }
        return twoColumnCockpit || systemNightActive;
    }

    public static int recommendedToggleHeightDp(boolean twoColumn, int heightDp) {
        int h = Math.max(0, heightDp);
        if (twoColumn) {
            if (h > 0 && h < 420) {
                return 164;
            }
            return 230;
        }
        if (h > 0 && h < 640) {
            return 168;
        }
        return 196;
    }

    public static int recommendedChipHeightDp(boolean twoColumn) {
        return twoColumn ? 46 : 42;
    }

    public static String formatOdometer(int count) {
        int safe = Math.max(0, Math.min(count, 999999));
        if (safe < 1000) {
            return String.format(Locale.ROOT, "%03d", safe);
        }
        return Integer.toString(safe);
    }
}
