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
                0xFFE64A19, // signalActive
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
