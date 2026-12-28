package com.changan.antimacan.core;

/**
 * Дизайн-токены «Анти-Макан» v1.3.0 (характер 1A — тактильный прибор Braun / Teenage Engineering).
 * Хранится в чистой Java (ARGB int) без android.*, чтобы палитра и контраст проверялись модульными тестами.
 */
public final class UiThemeTokens {
    public final boolean dark;
    public final int chassisBg;
    public final int panelBg;
    public final int panelHighlight;
    public final int inputBg;
    public final int inputBorder;
    public final int oledWellBg;
    public final int oledWellBorder;
    public final int textPrimary;
    public final int textSecondary;
    public final int oledTextPrimary;
    public final int oledTextMuted;
    public final int signalActive;
    public final int signalActiveDim;
    public final int onSignalText;
    public final int amberWarn;
    public final int amberWarnBg;
    public final int amberWarnBorder;
    public final int rockerWellBg;
    public final int rockerFaceOn;
    public final int rockerLipOn;
    public final int rockerTextOn;
    public final int rockerSubOn;
    public final int rockerFaceOff;
    public final int rockerLipOff;
    public final int rockerTextOff;
    public final int rockerSubOff;
    public final int chipBg;
    public final int chipBorder;
    public final int chipEditBg;
    public final int chipEditBorder;
    public final int subtleBtnBg;
    public final int subtleBtnBorder;
    public final int undoBarBg;
    public final int undoBarText;
    public final int undoBarAction;

    private UiThemeTokens(
            boolean dark,
            int chassisBg,
            int panelBg,
            int panelHighlight,
            int inputBg,
            int inputBorder,
            int oledWellBg,
            int oledWellBorder,
            int textPrimary,
            int textSecondary,
            int oledTextPrimary,
            int oledTextMuted,
            int signalActive,
            int signalActiveDim,
            int onSignalText,
            int amberWarn,
            int amberWarnBg,
            int amberWarnBorder,
            int rockerWellBg,
            int rockerFaceOn,
            int rockerLipOn,
            int rockerTextOn,
            int rockerSubOn,
            int rockerFaceOff,
            int rockerLipOff,
            int rockerTextOff,
            int rockerSubOff,
            int chipBg,
            int chipBorder,
            int chipEditBg,
            int chipEditBorder,
            int subtleBtnBg,
            int subtleBtnBorder,
            int undoBarBg,
            int undoBarText,
            int undoBarAction) {
        this.dark = dark;
        this.chassisBg = chassisBg;
        this.panelBg = panelBg;
        this.panelHighlight = panelHighlight;
        this.inputBg = inputBg;
        this.inputBorder = inputBorder;
        this.oledWellBg = oledWellBg;
        this.oledWellBorder = oledWellBorder;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.oledTextPrimary = oledTextPrimary;
        this.oledTextMuted = oledTextMuted;
        this.signalActive = signalActive;
        this.signalActiveDim = signalActiveDim;
        this.onSignalText = onSignalText;
        this.amberWarn = amberWarn;
        this.amberWarnBg = amberWarnBg;
        this.amberWarnBorder = amberWarnBorder;
        this.rockerWellBg = rockerWellBg;
        this.rockerFaceOn = rockerFaceOn;
        this.rockerLipOn = rockerLipOn;
        this.rockerTextOn = rockerTextOn;
        this.rockerSubOn = rockerSubOn;
        this.rockerFaceOff = rockerFaceOff;
        this.rockerLipOff = rockerLipOff;
        this.rockerTextOff = rockerTextOff;
        this.rockerSubOff = rockerSubOff;
        this.chipBg = chipBg;
        this.chipBorder = chipBorder;
        this.chipEditBg = chipEditBg;
        this.chipEditBorder = chipEditBorder;
        this.subtleBtnBg = subtleBtnBg;
        this.subtleBtnBorder = subtleBtnBorder;
        this.undoBarBg = undoBarBg;
        this.undoBarText = undoBarText;
        this.undoBarAction = undoBarAction;
    }

    public static UiThemeTokens dark() {
        return new UiThemeTokens(
                true,
                0xFF111214, // chassisBg — матовый тёплый антрацит
                0xFF1A1C20, // panelBg
                0xFF282B30, // panelHighlight
                0xFF121316, // inputBg
                0xFF32363E, // inputBorder
                0xFF0B0C0E, // oledWellBg
                0xFF23262B, // oledWellBorder
                0xFFF2F0EB, // textPrimary
                0xFF9C9993, // textSecondary (контраст >= 4.5 на #1A1C20)
                0xFFF2F0EB, // oledTextPrimary
                0xFF9699A0, // oledTextMuted
                0xFFFF5722, // signalActive — сигнальный вермилион
                0xFF3B1D14, // signalActiveDim
                0xFF111214, // onSignalText (высокий контраст на #FF5722)
                0xFFFFB020, // amberWarn
                0xFF2B2110, // amberWarnBg
                0xFF6B4D18, // amberWarnBorder
                0xFF0C0D10, // rockerWellBg
                0xFF23262C, // rockerFaceOn
                0xFFFF5722, // rockerLipOn
                0xFFF4F2ED, // rockerTextOn
                0xFFB5B2AC, // rockerSubOn
                0xFF17191D, // rockerFaceOff
                0xFF2E3239, // rockerLipOff
                0xFFD4D1CB, // rockerTextOff
                0xFF8C8983, // rockerSubOff
                0xFF23262C, // chipBg
                0xFF353942, // chipBorder
                0xFF362018, // chipEditBg
                0xFFFF5722, // chipEditBorder
                0xFF24272D, // subtleBtnBg
                0xFF363A42, // subtleBtnBorder
                0xFF2A2D34, // undoBarBg
                0xFFF2F0EB, // undoBarText
                0xFFFF7A4D  // undoBarAction
        );
    }

    public static UiThemeTokens light() {
        return new UiThemeTokens(
                false,
                0xFFECEAE4, // chassisBg — тёплый анодированный алюминий
                0xFFF7F6F2, // panelBg
                0xFFDAD7CE, // panelHighlight
                0xFFECEAE3, // inputBg
                0xFFC8C4BA, // inputBorder
                0xFF15171A, // oledWellBg — контрастное тёмное табло в светлом корпусе
                0xFF2A2D33, // oledWellBorder
                0xFF161719, // textPrimary
                0xFF5F5D58, // textSecondary (контраст >= 4.5 на #F7F6F2)
                0xFFF4F2ED, // oledTextPrimary
                0xFF9EA1A8, // oledTextMuted
                0xFFD04012, // signalActive (WCAG AA >= 4.5 с белым текстом)
                0xFFFBE6DF, // signalActiveDim
                0xFFFFFFFF, // onSignalText
                0xFF9E5D00, // amberWarn
                0xFFFFF3DC, // amberWarnBg
                0xFFDFA644, // amberWarnBorder
                0xFFD9D5CC, // rockerWellBg
                0xFF1F2126, // rockerFaceOn — тёмная графитовая клавиша на алюминии
                0xFFE64A19, // rockerLipOn
                0xFFF4F2ED, // rockerTextOn
                0xFFB5B2AC, // rockerSubOn
                0xFFE4E1D9, // rockerFaceOff
                0xFFC3BFB4, // rockerLipOff
                0xFF26282C, // rockerTextOff
                0xFF62605A, // rockerSubOff
                0xFFEAE7DF, // chipBg
                0xFFCFCBC0, // chipBorder
                0xFFFCE8E1, // chipEditBg
                0xFFE64A19, // chipEditBorder
                0xFFEAE7DF, // subtleBtnBg
                0xFFCFCBC0, // subtleBtnBorder
                0xFF1F2126, // undoBarBg
                0xFFF4F2ED, // undoBarText
                0xFFFF8357  // undoBarAction
        );
    }

    public static UiThemeTokens resolve(boolean dark) {
        return dark ? dark() : light();
    }

    public static UiThemeTokens resolve(boolean dark, AntiMacanConfig.GtTheme gtTheme) {
        AntiMacanConfig.GtTheme effective = gtTheme != null ? gtTheme : AntiMacanConfig.GtTheme.BRAUN;
        switch (effective) {
            case CARBON_GOLD:
                return dark ? carbonGoldDark() : carbonGoldLight();
            case COBALT_SPORT:
                return dark ? cobaltSportDark() : cobaltSportLight();
            case TUBE_HIFI:
                return dark ? tubeHifiDark() : tubeHifiLight();
            default:
                return resolve(dark);
        }
    }

    public static UiThemeTokens carbonGoldDark() {
        return new UiThemeTokens(
                true,
                0xFF0D0E11, 0xFF16181E, 0xFF2B2821, 0xFF0F1115, 0xFF39342A,
                0xFF08090C, 0xFF29251D, 0xFFF5F1E6, 0xFFA7A091, 0xFFF5F1E6, 0xFF9E988B,
                0xFFFFB300, 0xFF332609, 0xFF111214,
                0xFFFFC107, 0xFF2A210D, 0xFF6B5318,
                0xFF08090B, 0xFF1E2027, 0xFFFFB300, 0xFFF7F3E9, 0xFFBEB7A6,
                0xFF15171C, 0xFF2C2F38, 0xFFD6D2C7, 0xFF8D887D,
                0xFF1F2128, 0xFF3B362C, 0xFF302612, 0xFFFFB300,
                0xFF202229, 0xFF3B362C, 0xFF27241D, 0xFFF5F1E6, 0xFFFFCA28);
    }

    public static UiThemeTokens carbonGoldLight() {
        return new UiThemeTokens(
                false,
                0xFFECEAE3, 0xFFF8F6F0, 0xFFD8D2C4, 0xFFECE9E1, 0xFFC6BFA9,
                0xFF141518, 0xFF2D2920, 0xFF161618, 0xFF5D574B, 0xFFF5F1E6, 0xFFA6A092,
                0xFF9A6200, 0xFFF7EBD0, 0xFFFFFFFF,
                0xFF8A5400, 0xFFFFF3DC, 0xFFD9A33E,
                0xFFD7D2C6, 0xFF1D1F24, 0xFFB87700, 0xFFF5F1E6, 0xFFBDB6A6,
                0xFFE4E0D6, 0xFFC0BAAC, 0xFF262628, 0xFF605B50,
                0xFFEAE6DB, 0xFFCFC8B8, 0xFFF8EED6, 0xFF9A6200,
                0xFFEAE6DB, 0xFFCFC8B8, 0xFF1D1F24, 0xFFF5F1E6, 0xFFFFCA28);
    }

    public static UiThemeTokens cobaltSportDark() {
        return new UiThemeTokens(
                true,
                0xFF0B0F16, 0xFF131A24, 0xFF233246, 0xFF0D131C, 0xFF2C3E55,
                0xFF070A0F, 0xFF1F2E42, 0xFFEDF4FC, 0xFF90A3B8, 0xFFEDF4FC, 0xFF8CA0B6,
                0xFF00C2FF, 0xFF0A2A3B, 0xFF081018,
                0xFFFFB020, 0xFF2B2110, 0xFF6B4D18,
                0xFF070A0F, 0xFF182230, 0xFF00C2FF, 0xFFF0F7FF, 0xFFA8BDD4,
                0xFF121923, 0xFF253244, 0xFFCDD8E6, 0xFF7D90A6,
                0xFF192230, 0xFF2D3F56, 0xFF0F2A3A, 0xFF00C2FF,
                0xFF1A2433, 0xFF2D3F56, 0xFF1B2738, 0xFFEDF4FC, 0xFF4CD6FF);
    }

    public static UiThemeTokens cobaltSportLight() {
        return new UiThemeTokens(
                false,
                0xFFE6ECF3, 0xFFF5F8FC, 0xFFCBD5E3, 0xFFE8EEF6, 0xFFB8C6D8,
                0xFF101620, 0xFF253348, 0xFF121821, 0xFF4E5E72, 0xFFEDF4FC, 0xFF96A7BC,
                0xFF005EB8, 0xFFDCEBFA, 0xFFFFFFFF,
                0xFF9E5D00, 0xFFFFF3DC, 0xFFDFA644,
                0xFFD0D9E6, 0xFF141D29, 0xFF0077E6, 0xFFEDF4FC, 0xFFAABBD0,
                0xFFDCE4EE, 0xFFB7C4D6, 0xFF202935, 0xFF536377,
                0xFFE3EAF2, 0xFFC2CEE0, 0xFFDCEBFA, 0xFF005EB8,
                0xFFE3EAF2, 0xFFC2CEE0, 0xFF141D29, 0xFFEDF4FC, 0xFF4CD6FF);
    }

    public static UiThemeTokens tubeHifiDark() {
        return new UiThemeTokens(
                true,
                0xFF14100E, 0xFF1E1815, 0xFF362B24, 0xFF16110E, 0xFF42352D,
                0xFF0C0908, 0xFF302620, 0xFFF7EFE6, 0xFFB2A192, 0xFFF7EFE6, 0xFFA89687,
                0xFFFF7A2F, 0xFF3B2012, 0xFF14100E,
                0xFFFFB74D, 0xFF2E2112, 0xFF6B4C20,
                0xFF0D0A09, 0xFF28201C, 0xFFFF7A2F, 0xFFFAF2E9, 0xFFC5B3A4,
                0xFF1B1512, 0xFF382D26, 0xFFD8CCC0, 0xFF98887A,
                0xFF271F1B, 0xFF43362D, 0xFF3A2315, 0xFFFF7A2F,
                0xFF28201C, 0xFF43362D, 0xFF2E241E, 0xFFF7EFE6, 0xFFFF9A5A);
    }

    public static UiThemeTokens tubeHifiLight() {
        return new UiThemeTokens(
                false,
                0xFFEFE8E1, 0xFFFAF5F0, 0xFFDDD1C5, 0xFFEFE8E0, 0xFFCBBCAE,
                0xFF1A1411, 0xFF362B24, 0xFF1B1512, 0xFF635449, 0xFFF7EFE6, 0xFFB1A092,
                0xFFC24914, 0xFFF8E4DA, 0xFFFFFFFF,
                0xFF9A5600, 0xFFFFF3DC, 0xFFDFA644,
                0xFFDDD2C6, 0xFF241C18, 0xFFC24914, 0xFFF7EFE6, 0xFFC3B2A3,
                0xFFE7DFD7, 0xFFC5B8AA, 0xFF2A211C, 0xFF64554A,
                0xFFEDE5DC, 0xFFD0C3B6, 0xFFF8E4DA, 0xFFC24914,
                0xFFEDE5DC, 0xFFD0C3B6, 0xFF241C18, 0xFFF7EFE6, 0xFFFF9A5A);
    }

    /**
     * Расчёт относительной яркости WCAG 2.1 для тестирования контраста палитры.
     */
    public static double relativeLuminance(int argb) {
        double r = linearize(((argb >> 16) & 0xFF) / 255.0);
        double g = linearize(((argb >> 8) & 0xFF) / 255.0);
        double b = linearize((argb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static double contrastRatio(int fg, int bg) {
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
