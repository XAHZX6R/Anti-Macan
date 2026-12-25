package com.changan.antimacan.core;

/**
 * Расчёт адаптивной раскладки экрана «Анти-Макан»:
 * - двухколоночная приборная панель для автомобильных ГУ (1920x720, 1280x720), планшетов и горизонтального режима;
 * - вертикальная прокручиваемая раскладка одной колонкой для смартфонов в портретной ориентации.
 */
public final class UiLayoutAdvisor {
    public static final int TABLET_MIN_WIDTH_DP = 680;
    public static final int LANDSCAPE_MIN_WIDTH_DP = 560;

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
}
