package com.changan.antimacan;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.ArtistBlockMatcher;
import com.changan.antimacan.core.UiLayoutAdvisor;
import com.changan.antimacan.core.UiThemeTokens;
import com.changan.antimacan.ui.FlowChipLayout;
import com.changan.antimacan.ui.TactileRockerView;
import java.util.List;

/**
 * Интерфейс «Анти-Макан» v1.3.0 (стиль 1A — тактильный прибор Braun / Teenage Engineering).
 * - На экранах автомагнитол ГУ (1920x720 / 1280x720) и планшетах: две сбалансированные панели, ночная тема по умолчанию.
 * - На смартфонах в портрете: одна вертикальная колонка, авто-переключение День/Ночь по теме ОС.
 * - Чистая Java без внешних зависимостей, 0 сетевых разрешений, полная поддержка клавиатуры/DPAD и reduced motion.
 */
public final class MainActivity extends Activity implements MediaWatchListenerService.LiveUiListener {
    private static final String ADB_LISTENER_CMD =
            "adb shell cmd notification allow_listener com.changan.antimacan/com.changan.antimacan.MediaWatchListenerService";
    private static final long UNDO_TIMEOUT_MS = 5000L;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideUndoRunnable = this::clearUndoBanner;

    private AntiMacanConfig config;
    private UiThemeTokens tokens = UiThemeTokens.dark();
    private int editingIndex = -1;
    private String pendingUndoName = null;
    private int pendingUndoIndex = -1;
    private boolean adbFallbackExpanded = false;
    private boolean mobileListExpanded = false;
    private int lastDisplayedSkipped = -1;
    private boolean lastAccessGranted = true;
    private boolean lastServiceConnected = false;
    private String lastSourceBadge = "ЭФИР";
    private String lastTrackLine = "Эфир тихий — включите музыку в плеере или по Bluetooth";
    private boolean lastIsPlaying = false;

    private View serviceDotView;
    private TextView serviceStatusText;
    private Button themeBtn;

    private LinearLayout accessCard;
    private LinearLayout adbHelpBox;
    private TactileRockerView rockerView;

    private TextView oledSourceBadge;
    private TextView oledTrackView;
    private TextView oledOdometerView;
    private TextView oledLastSkipView;

    private TextView blocklistCountView;
    private EditText artistInput;
    private Button addOrSaveBtn;
    private LinearLayout undoBar;
    private TextView undoMessageView;
    private TextView editHintView;
    private ScrollView listScrollView;
    private Button expandListBtn;
    private FlowChipLayout chipContainer;
    private TextView emptyListHint;
    private CheckBox autostartCheck;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = PrefsRepo.load(this);
        PrefsRepo.save(this, config);
        lastDisplayedSkipped = config.getSkippedCount();
        AntiMacanBootService.syncAutostartState(this);
        rebuildUi(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        MediaWatchListenerService.setUiListener(this, this);
        MediaWatchListenerService.triggerImmediateCheck();
        renderDynamicState();
    }

    @Override
    protected void onPause() {
        MediaWatchListenerService.setUiListener(null, this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacks(hideUndoRunnable);
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        String draft = currentInputDraft();
        rebuildUi(draft);
        MediaWatchListenerService.setUiListener(this, this);
    }

    @Override
    public void onStateUpdated(
            final String nowPlayingText,
            final String lastSkipText,
            final int skippedCount,
            final boolean accessGranted) {
        onRichStateUpdated(
                lastSourceBadge,
                nowPlayingText,
                lastIsPlaying,
                lastSkipText,
                skippedCount,
                accessGranted,
                MediaWatchListenerService.isConnectedLive());
    }

    @Override
    public void onRichStateUpdated(
            final String sourceBadge,
            final String trackTitle,
            final boolean isPlaying,
            final String lastSkipText,
            final int skippedCount,
            final boolean accessGranted,
            final boolean serviceConnected) {
        uiHandler.post(() -> {
            config = PrefsRepo.load(this);
            lastSourceBadge = (sourceBadge == null || sourceBadge.trim().isEmpty()) ? "ЭФИР" : sourceBadge.trim();
            lastTrackLine = (trackTitle == null || trackTitle.trim().isEmpty())
                    ? "Эфир тихий — включите музыку в плеере или по Bluetooth"
                    : trackTitle.trim();
            lastIsPlaying = isPlaying;
            lastAccessGranted = accessGranted;
            lastServiceConnected = serviceConnected;
            if (skippedCount != lastDisplayedSkipped && lastDisplayedSkipped >= 0) {
                pulseOdometer();
            }
            lastDisplayedSkipped = skippedCount;
            renderDynamicState(lastSkipText, skippedCount);
        });
    }

    private String currentInputDraft() {
        return artistInput != null && artistInput.getText() != null
                ? artistInput.getText().toString()
                : "";
    }

    private void rebuildUi(String draft) {
        Configuration resCfg = getResources().getConfiguration();
        boolean twoColumn = UiLayoutAdvisor.isTwoColumnDashboard(resCfg.screenWidthDp, resCfg.screenHeightDp);
        boolean systemNight = (resCfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean useDark = UiLayoutAdvisor.resolveDarkTheme(config.getThemeMode(), systemNight, twoColumn);
        tokens = UiThemeTokens.resolve(useDark);

        applySystemBarAppearance(tokens);
        setContentView(buildRootLayout(resCfg, twoColumn));

        if (draft != null && !draft.isEmpty() && artistInput != null) {
            artistInput.setText(draft);
            artistInput.setSelection(draft.length());
        }
        lastAccessGranted = MediaWatchListenerService.isNotificationAccessGranted(this);
        lastServiceConnected = MediaWatchListenerService.isConnectedLive();
        renderConfigState();
        renderDynamicState(config.getLastSkippedInfo(), config.getSkippedCount());
    }

    @SuppressWarnings("deprecation")
    private void applySystemBarAppearance(UiThemeTokens t) {
        try {
            Window w = getWindow();
            if (w == null) {
                return;
            }
            w.setStatusBarColor(t.chassisBg);
            w.setNavigationBarColor(t.chassisBg);
            View decor = w.getDecorView();
            if (decor != null) {
                int flags = decor.getSystemUiVisibility();
                if (t.dark) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                decor.setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }

    private View buildRootLayout(Configuration resCfg, boolean twoColumn) {
        int padH = dp(twoColumn ? 20 : 14);
        int padV = dp(twoColumn ? 14 : 12);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(tokens.chassisBg);
        root.setPadding(padH, padV, padH, padV);

        root.addView(buildTopBar(twoColumn), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(twoColumn ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, twoColumn ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT, twoColumn ? 1f : 0f);
        bodyLp.topMargin = dp(twoColumn ? 12 : 10);

        boolean carHeadUnit = isCarHeadUnitConfig(resCfg);
        View controlPanel = buildControlPanel(resCfg, twoColumn, carHeadUnit);
        View listPanel = buildBlocklistPanel(twoColumn, carHeadUnit);

        if (twoColumn) {
            LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.08f);
            leftLp.rightMargin = dp(14);
            body.addView(controlPanel, leftLp);

            LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.92f);
            body.addView(listPanel, rightLp);
            root.addView(body, bodyLp);
            return root;
        }

        LinearLayout.LayoutParams topCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topCardLp.bottomMargin = dp(12);
        body.addView(controlPanel, topCardLp);

        body.addView(listPanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(body, bodyLp);

        ScrollView outerScroll = new ScrollView(this);
        outerScroll.setBackgroundColor(tokens.chassisBg);
        outerScroll.setFillViewport(true);
        outerScroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return outerScroll;
    }

    private View buildTopBar(boolean twoColumn) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), dp(2), dp(4), dp(2));

        // Малый аппаратный логотип + название
        View mark = new View(this);
        GradientDrawable markBg = new GradientDrawable();
        markBg.setShape(GradientDrawable.RECTANGLE);
        markBg.setCornerRadius(dp(3));
        markBg.setColor(tokens.signalActive);
        mark.setBackground(markBg);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(dp(10), dp(18));
        markLp.rightMargin = dp(10);
        bar.addView(mark, markLp);

        TextView title = new TextView(this);
        title.setText("АНТИ-МАКАН");
        title.setTextColor(tokens.textPrimary);
        title.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, twoColumn ? 19 : 17);
        title.setLetterSpacing(0.02f);
        bar.addView(title);

        View spacer = new View(this);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        // Индикатор работы слушателя
        LinearLayout statusPill = new LinearLayout(this);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setPadding(dp(10), dp(6), dp(10), dp(6));
        statusPill.setBackground(roundedBox(tokens.panelBg, tokens.panelHighlight, 999, 1));

        serviceDotView = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.rightMargin = dp(7);
        statusPill.addView(serviceDotView, dotLp);

        serviceStatusText = new TextView(this);
        serviceStatusText.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        serviceStatusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        serviceStatusText.setLetterSpacing(0.05f);
        statusPill.addView(serviceStatusText);

        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.rightMargin = dp(8);
        bar.addView(statusPill, pillLp);

        themeBtn = makeOutlineButton(twoColumn ? ("Тема: " + config.getThemeMode().labelRu()) : config.getThemeMode().labelRu());
        themeBtn.setContentDescription("Переключить тему, сейчас " + config.getThemeMode().labelRu());
        themeBtn.setOnClickListener(v -> {
            config = config.nextThemeMode();
            PrefsRepo.save(this, config);
            rebuildUi(currentInputDraft());
        });
        bar.addView(themeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));

        return bar;
    }

    private static boolean isCarHeadUnitConfig(Configuration resCfg) {
        boolean carUi = (resCfg.uiMode & Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_CAR;
        return UiLayoutAdvisor.isCarHeadUnit(
                resCfg.smallestScreenWidthDp, resCfg.screenWidthDp, resCfg.screenHeightDp, carUi);
    }

    private View buildControlPanel(Configuration resCfg, boolean twoColumn, boolean carHeadUnit) {
        LinearLayout panel = makePanel();

        // 1. Онбординг выдачи доступа в 1 шаг (+ fallback для скрытых настроек ГУ)
        accessCard = buildAccessCard(carHeadUnit);
        LinearLayout.LayoutParams accLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        accLp.bottomMargin = dp(12);
        panel.addView(accessCard, accLp);

        // 2. Главная тактильная клавиша-рокер
        rockerView = new TactileRockerView(this);
        rockerView.setTheme(tokens);
        rockerView.setCompact(!twoColumn || resCfg.screenHeightDp < 440);
        rockerView.setOnClickListener(v -> {
            config = config.withEnabled(!config.isEnabled());
            PrefsRepo.save(this, config);
            renderConfigState();
            renderDynamicState(config.getLastSkippedInfo(), config.getSkippedCount());
            MediaWatchListenerService.triggerImmediateCheck();
        });

        int rockerHeightDp = UiLayoutAdvisor.recommendedToggleHeightDp(twoColumn, resCfg.screenHeightDp);
        if (twoColumn) {
            LinearLayout.LayoutParams rockerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            rockerLp.bottomMargin = dp(12);
            panel.addView(rockerView, rockerLp);
        } else {
            LinearLayout.LayoutParams rockerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(rockerHeightDp));
            rockerLp.bottomMargin = dp(12);
            panel.addView(rockerView, rockerLp);
        }

        // 3. Контрастное тёмное OLED-табло эфира и одометр срабатываний
        panel.addView(buildOledMonitor(twoColumn), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return panel;
    }

    private LinearLayout buildAccessCard(boolean carHeadUnit) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(roundedBox(tokens.amberWarnBg, tokens.amberWarnBorder, 14, 1));
        card.setVisibility(View.GONE);

        TextView head = new TextView(this);
        head.setText("Шаг 1 из 1: нужен доступ к медиасессиям");
        head.setTextColor(tokens.amberWarn);
        head.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        card.addView(head);

        TextView desc = new TextView(this);
        desc.setText("Без него Android не показывает текущий трек. Личные уведомления и сообщения не читаются.");
        desc.setTextColor(tokens.textPrimary);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        desc.setPadding(0, dp(3), 0, dp(10));
        card.addView(desc);

        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);

        Button grantBtn = makeAccentButton("Разрешить доступ");
        grantBtn.setOnClickListener(v -> openNotificationAccessSettings());
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        gLp.rightMargin = dp(8);
        actionsRow.addView(grantBtn, gLp);

        Button hiddenMenuBtn = makeOutlineButton(UiLayoutAdvisor.hiddenSettingsButtonLabel(carHeadUnit));
        hiddenMenuBtn.setOnClickListener(v -> {
            adbFallbackExpanded = !adbFallbackExpanded;
            if (adbHelpBox != null) {
                adbHelpBox.setVisibility(adbFallbackExpanded ? View.VISIBLE : View.GONE);
            }
        });
        actionsRow.addView(hiddenMenuBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        card.addView(actionsRow);

        adbHelpBox = new LinearLayout(this);
        adbHelpBox.setOrientation(LinearLayout.VERTICAL);
        adbHelpBox.setPadding(dp(10), dp(10), dp(10), dp(10));
        adbHelpBox.setBackground(roundedBox(tokens.oledWellBg, tokens.oledWellBorder, 10, 1));
        adbHelpBox.setVisibility(adbFallbackExpanded ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.topMargin = dp(10);

        TextView helpText = new TextView(this);
        helpText.setText("На части прошивок и штатных магнитол системный экран вырезан. Выдайте доступ в 1 клик через веб-установщик или выполните команду ADB:");
        helpText.setTextColor(tokens.oledTextMuted);
        helpText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        adbHelpBox.addView(helpText);

        TextView cmdView = new TextView(this);
        cmdView.setText(ADB_LISTENER_CMD);
        cmdView.setTextColor(tokens.oledTextPrimary);
        cmdView.setTypeface(Typeface.MONOSPACE);
        cmdView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        cmdView.setTextIsSelectable(true);
        cmdView.setPadding(0, dp(6), 0, dp(8));
        adbHelpBox.addView(cmdView);

        Button copyBtn = makeOutlineButton("Скопировать команду ADB");
        copyBtn.setOnClickListener(v -> copyAdbCommand());
        adbHelpBox.addView(copyBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));

        card.addView(adbHelpBox, hLp);
        return card;
    }

    private View buildOledMonitor(boolean twoColumn) {
        LinearLayout well = new LinearLayout(this);
        well.setOrientation(LinearLayout.VERTICAL);
        well.setPadding(dp(14), dp(12), dp(14), dp(12));
        well.setBackground(roundedBox(tokens.oledWellBg, tokens.oledWellBorder, 14, 1));

        // Строка 1: бейдж плеера + текущий трек
        LinearLayout trackRow = new LinearLayout(this);
        trackRow.setOrientation(LinearLayout.HORIZONTAL);
        trackRow.setGravity(Gravity.CENTER_VERTICAL);

        oledSourceBadge = new TextView(this);
        oledSourceBadge.setTextColor(tokens.oledTextPrimary);
        oledSourceBadge.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        oledSourceBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        oledSourceBadge.setLetterSpacing(0.06f);
        oledSourceBadge.setSingleLine(true);
        oledSourceBadge.setEllipsize(TextUtils.TruncateAt.END);
        oledSourceBadge.setMaxWidth(dp(128));
        oledSourceBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        oledSourceBadge.setBackground(roundedBox(0xFF23262C, 0xFF353942, 6, 1));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.rightMargin = dp(10);
        trackRow.addView(oledSourceBadge, badgeLp);

        oledTrackView = new TextView(this);
        oledTrackView.setTextColor(tokens.oledTextPrimary);
        oledTrackView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        oledTrackView.setSingleLine(true);
        oledTrackView.setEllipsize(TextUtils.TruncateAt.END);
        trackRow.addView(oledTrackView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        well.addView(trackRow);

        // Тонкий разделитель OLED-панели
        View divider = new View(this);
        divider.setBackgroundColor(0xFF22252B);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.topMargin = dp(10);
        divLp.bottomMargin = dp(9);
        well.addView(divider, divLp);

        // Строка 2: одометр отбитых треков + последний пропуск
        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(twoColumn ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        statsRow.setGravity(twoColumn ? Gravity.CENTER_VERTICAL : Gravity.START);

        oledOdometerView = new TextView(this);
        oledOdometerView.setTextColor(0xFFFF7A4D);
        oledOdometerView.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        oledOdometerView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        oledOdometerView.setLetterSpacing(0.06f);
        statsRow.addView(oledOdometerView);

        oledLastSkipView = new TextView(this);
        oledLastSkipView.setTextColor(tokens.oledTextMuted);
        oledLastSkipView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        oledLastSkipView.setSingleLine(true);
        oledLastSkipView.setEllipsize(TextUtils.TruncateAt.END);
        oledLastSkipView.setPadding(twoColumn ? dp(14) : 0, twoColumn ? 0 : dp(3), 0, 0);
        statsRow.addView(oledLastSkipView, new LinearLayout.LayoutParams(
                twoColumn ? 0 : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                twoColumn ? 1f : 0f));

        well.addView(statsRow);
        return well;
    }

    private View buildBlocklistPanel(boolean twoColumn, boolean carHeadUnit) {
        LinearLayout panel = makePanel();

        // Шапка блок-листа
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView heading = new TextView(this);
        heading.setText("Блок-лист");
        heading.setTextColor(tokens.textPrimary);
        heading.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        headerRow.addView(heading);

        blocklistCountView = new TextView(this);
        blocklistCountView.setTextColor(tokens.textSecondary);
        blocklistCountView.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        blocklistCountView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        blocklistCountView.setPadding(dp(8), 0, 0, 0);
        headerRow.addView(blocklistCountView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button resetBtn = makeOutlineButton("Сброс: MACAN");
        resetBtn.setOnClickListener(v -> {
            editingIndex = -1;
            clearUndoBanner();
            artistInput.setText("");
            config = config.resetToDefaultMacan();
            PrefsRepo.save(this, config);
            renderConfigState();
            MediaWatchListenerService.triggerImmediateCheck();
        });
        headerRow.addView(resetBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        panel.addView(headerRow);

        // Поле ввода + кнопка "+ Добавить"
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irLp.topMargin = dp(12);
        inputRow.setLayoutParams(irLp);

        artistInput = new EditText(this);
        artistInput.setHint("Исполнитель (напр. MACAN)");
        artistInput.setHintTextColor(tokens.textSecondary);
        artistInput.setTextColor(tokens.textPrimary);
        artistInput.setSingleLine(true);
        artistInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        artistInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        artistInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        artistInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        artistInput.setBackground(roundedBox(tokens.inputBg, tokens.inputBorder, 10, 1));
        artistInput.setOnEditorActionListener((v, actionId, event) -> {
            onSubmitArtistInput();
            return true;
        });

        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        etLp.rightMargin = dp(8);
        inputRow.addView(artistInput, etLp);

        addOrSaveBtn = makeAccentButton("+ Добавить");
        addOrSaveBtn.setOnClickListener(v -> onSubmitArtistInput());
        inputRow.addView(addOrSaveBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46)));
        panel.addView(inputRow);

        // Временная плашка Undo при удалении чипа
        undoBar = new LinearLayout(this);
        undoBar.setOrientation(LinearLayout.HORIZONTAL);
        undoBar.setGravity(Gravity.CENTER_VERTICAL);
        undoBar.setPadding(dp(12), dp(8), dp(10), dp(8));
        undoBar.setBackground(roundedBox(tokens.undoBarBg, tokens.signalActive, 10, 1));
        undoBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams undoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        undoLp.topMargin = dp(10);

        undoMessageView = new TextView(this);
        undoMessageView.setTextColor(tokens.undoBarText);
        undoMessageView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        undoMessageView.setSingleLine(true);
        undoMessageView.setEllipsize(TextUtils.TruncateAt.END);
        undoBar.addView(undoMessageView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button undoBtn = makeOutlineButton("Вернуть");
        undoBtn.setTextColor(tokens.undoBarAction);
        undoBtn.setOnClickListener(v -> restorePendingUndo());
        undoBar.addView(undoBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
        panel.addView(undoBar, undoLp);

        // Подсказка прямо над списком исполнителей (без технических слов вроде «чип»)
        editHintView = new TextView(this);
        editHintView.setText("Нажмите на исполнителя, чтобы изменить  ·  × — удалить");
        editHintView.setTextColor(tokens.textSecondary);
        editHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        editHintView.setPadding(dp(2), dp(10), dp(2), dp(6));
        panel.addView(editHintView);

        // Прокручиваемый список исполнителей
        chipContainer = new FlowChipLayout(this, dp(8), dp(8));
        emptyListHint = new TextView(this);
        emptyListHint.setText("Блок-лист пуст — фильтр пропускает всю музыку. Добавьте исполнителя выше или нажмите «Сброс: MACAN».");
        emptyListHint.setTextColor(tokens.textSecondary);
        emptyListHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        emptyListHint.setPadding(dp(2), dp(10), dp(2), dp(10));
        emptyListHint.setVisibility(View.GONE);

        expandListBtn = makeOutlineButton("Показать все");
        expandListBtn.setVisibility(View.GONE);
        expandListBtn.setOnClickListener(v -> {
            mobileListExpanded = !mobileListExpanded;
            renderConfigState();
        });
        LinearLayout.LayoutParams expLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        expLp.topMargin = dp(10);

        LinearLayout listBody = new LinearLayout(this);
        listBody.setOrientation(LinearLayout.VERTICAL);
        listBody.setPadding(0, dp(4), 0, dp(8));
        listBody.addView(emptyListHint);
        listBody.addView(chipContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listBody.addView(expandListBtn, expLp);

        if (twoColumn) {
            listScrollView = new ScrollView(this);
            listScrollView.addView(listBody);
            panel.addView(listScrollView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            listScrollView = null;
            panel.addView(listBody, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // Тонкий разделитель и футер панели
        View footerLine = new View(this);
        footerLine.setBackgroundColor(tokens.panelHighlight);
        LinearLayout.LayoutParams flLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        flLp.topMargin = dp(6);
        flLp.bottomMargin = dp(10);
        panel.addView(footerLine, flLp);

        autostartCheck = new CheckBox(this);
        autostartCheck.setText(UiLayoutAdvisor.autostartLabel(carHeadUnit));
        autostartCheck.setTextColor(tokens.textPrimary);
        autostartCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        autostartCheck.setButtonTintList(ColorStateList.valueOf(tokens.signalActive));
        autostartCheck.setChecked(config.isAutostartEnabled());
        autostartCheck.setOnCheckedChangeListener((btn, checked) -> {
            if (config.isAutostartEnabled() != checked) {
                config = config.withAutostartEnabled(checked);
                PrefsRepo.save(this, config);
                AntiMacanBootService.syncAutostartState(this);
            }
        });
        panel.addView(autostartCheck);

        // Некликабельный промо-баннер возможностей фильтра
        LinearLayout promoBanner = buildCapabilitiesBanner();
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(10);
        panel.addView(promoBanner, pbLp);

        return panel;
    }

    private LinearLayout buildCapabilitiesBanner() {
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setClickable(false);
        banner.setFocusable(false);
        banner.setPadding(dp(12), dp(10), dp(12), dp(10));
        banner.setBackground(roundedBox(tokens.inputBg, tokens.panelHighlight, 12, 1));

        FlowChipLayout badges = new FlowChipLayout(this, dp(6), dp(6));
        badges.setClickable(false);
        badges.setFocusable(false);
        badges.addView(makeSpecPill("ЛЮБОЙ РЕГИСТР", true));
        badges.addView(makeSpecPill("RU / EN РАСКЛАДКА", false));
        badges.addView(makeSpecPill("СОЛО И FEAT.", false));
        banner.addView(badges, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView desc = new TextView(this);
        desc.setText("Достаточно добавить имя один раз — фильтр сам распознает MACAN, Macan, Макан, похожие буквы и совместные треки.");
        desc.setTextColor(tokens.textSecondary);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        desc.setLineSpacing(0f, 1.18f);
        desc.setPadding(dp(2), dp(7), dp(2), 0);
        banner.addView(desc);
        return banner;
    }

    private View makeSpecPill(String text, boolean withDot) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setClickable(false);
        pill.setFocusable(false);
        pill.setPadding(dp(7), dp(3), dp(7), dp(3));
        pill.setBackground(roundedBox(tokens.panelBg, tokens.panelHighlight, 6, 1));

        if (withDot) {
            View dot = new View(this);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(tokens.signalActive);
            dot.setBackground(d);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(5), dp(5));
            dlp.rightMargin = dp(5);
            pill.addView(dot, dlp);
        }

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(withDot ? tokens.textPrimary : tokens.textSecondary);
        tv.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setLetterSpacing(0.05f);
        pill.addView(tv);
        return pill;
    }

    private void onSubmitArtistInput() {
        String typed = ArtistBlockMatcher.sanitizeEntry(currentInputDraft());
        if (typed.isEmpty()) {
            Toast.makeText(this, "Введите имя исполнителя", Toast.LENGTH_SHORT).show();
            return;
        }
        clearUndoBanner();
        boolean addedNew = false;
        if (editingIndex >= 0 && editingIndex < config.getBlockedArtists().size()) {
            config = config.replaceArtist(editingIndex, typed);
            editingIndex = -1;
        } else {
            int beforeSize = config.getBlockedArtists().size();
            config = config.addArtist(typed);
            addedNew = config.getBlockedArtists().size() > beforeSize;
        }
        artistInput.setText("");
        hideKeyboard();
        PrefsRepo.save(this, config);
        renderConfigState();
        if (addedNew && listScrollView != null) {
            listScrollView.post(() -> listScrollView.fullScroll(View.FOCUS_DOWN));
        }
        MediaWatchListenerService.triggerImmediateCheck();
    }

    private void renderConfigState() {
        List<String> artists = config.getBlockedArtists();
        boolean twoColumn = UiLayoutAdvisor.isTwoColumnDashboard(
                getResources().getConfiguration().screenWidthDp,
                getResources().getConfiguration().screenHeightDp);

        if (blocklistCountView != null) {
            blocklistCountView.setText("[" + artists.size() + "]");
        }
        if (addOrSaveBtn != null) {
            addOrSaveBtn.setText(editingIndex >= 0 ? "Сохранить" : "+ Добавить");
        }
        if (autostartCheck != null) {
            autostartCheck.setText(UiLayoutAdvisor.autostartLabel(isCarHeadUnitConfig(getResources().getConfiguration())));
            if (autostartCheck.isChecked() != config.isAutostartEnabled()) {
                autostartCheck.setChecked(config.isAutostartEnabled());
            }
        }
        if (themeBtn != null) {
            themeBtn.setText(twoColumn ? ("Тема: " + config.getThemeMode().labelRu()) : config.getThemeMode().labelRu());
        }

        if (editHintView != null) {
            if (artists.isEmpty()) {
                editHintView.setVisibility(View.GONE);
            } else if (editingIndex >= 0 && editingIndex < artists.size()) {
                editHintView.setVisibility(View.VISIBLE);
                editHintView.setTextColor(tokens.signalActive);
                editHintView.setText("Редактирование «" + artists.get(editingIndex)
                        + "» — сохраните выше или нажмите на него снова для отмены");
            } else {
                editHintView.setVisibility(View.VISIBLE);
                editHintView.setTextColor(tokens.textSecondary);
                editHintView.setText("Нажмите на исполнителя, чтобы изменить  ·  × — удалить");
            }
        }

        if (chipContainer != null) {
            chipContainer.removeAllViews();
            if (artists.isEmpty()) {
                emptyListHint.setVisibility(View.VISIBLE);
                if (expandListBtn != null) {
                    expandListBtn.setVisibility(View.GONE);
                }
            } else {
                emptyListHint.setVisibility(View.GONE);
                int chipH = UiLayoutAdvisor.recommendedChipHeightDp(twoColumn);
                boolean shouldCollapse = !twoColumn
                        && !mobileListExpanded
                        && editingIndex < UiLayoutAdvisor.MOBILE_COLLAPSED_ARTIST_LIMIT
                        && artists.size() > UiLayoutAdvisor.MOBILE_COLLAPSED_ARTIST_LIMIT;
                if (shouldCollapse) {
                    int headCount = UiLayoutAdvisor.MOBILE_COLLAPSED_ARTIST_LIMIT - 1;
                    for (int i = 0; i < headCount; i++) {
                        chipContainer.addView(buildArtistChip(i, artists.get(i), chipH));
                    }
                    int lastIdx = artists.size() - 1;
                    chipContainer.addView(buildArtistChip(lastIdx, artists.get(lastIdx), chipH));
                    if (expandListBtn != null) {
                        expandListBtn.setText("Показать все (" + artists.size() + ")");
                        expandListBtn.setVisibility(View.VISIBLE);
                    }
                } else {
                    for (int i = 0; i < artists.size(); i++) {
                        chipContainer.addView(buildArtistChip(i, artists.get(i), chipH));
                    }
                    if (expandListBtn != null) {
                        if (!twoColumn && artists.size() > UiLayoutAdvisor.MOBILE_COLLAPSED_ARTIST_LIMIT) {
                            expandListBtn.setText("Свернуть список");
                            expandListBtn.setVisibility(View.VISIBLE);
                        } else {
                            expandListBtn.setVisibility(View.GONE);
                        }
                    }
                }
            }
        }
        updateRockerText();
    }

    private void renderDynamicState() {
        renderDynamicState(config.getLastSkippedInfo(), config.getSkippedCount());
    }

    private void renderDynamicState(String lastSkipInfo, int skippedCount) {
        if (accessCard != null) {
            accessCard.setVisibility(lastAccessGranted ? View.GONE : View.VISIBLE);
        }
        if (serviceDotView != null && serviceStatusText != null) {
            boolean twoColumn = UiLayoutAdvisor.isTwoColumnDashboard(
                    getResources().getConfiguration().screenWidthDp,
                    getResources().getConfiguration().screenHeightDp);
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            if (!lastAccessGranted) {
                dot.setColor(tokens.amberWarn);
                serviceStatusText.setText(twoColumn ? "НУЖЕН ДОСТУП" : "ДОСТУП");
                serviceStatusText.setTextColor(tokens.amberWarn);
            } else if (!config.isEnabled()) {
                dot.setColor(tokens.textSecondary);
                serviceStatusText.setText(twoColumn ? "НА ПАУЗЕ" : "ПАУЗА");
                serviceStatusText.setTextColor(tokens.textSecondary);
            } else if (lastServiceConnected) {
                dot.setColor(tokens.signalActive);
                serviceStatusText.setText(twoColumn ? "ЭФИР АКТИВЕН" : "АКТИВЕН");
                serviceStatusText.setTextColor(tokens.textPrimary);
            } else {
                dot.setColor(tokens.amberWarn);
                serviceStatusText.setText(twoColumn ? "ПЕРЕПОДКЛЮЧЕНИЕ" : "СВЯЗЬ");
                serviceStatusText.setTextColor(tokens.textSecondary);
            }
            serviceDotView.setBackground(dot);
        }
        if (oledSourceBadge != null) {
            oledSourceBadge.setText(lastSourceBadge);
        }
        if (oledTrackView != null) {
            String prefix = lastIsPlaying ? "▶  " : "";
            oledTrackView.setText(prefix + lastTrackLine);
        }
        if (oledOdometerView != null) {
            oledOdometerView.setText("ОТБИТО " + UiLayoutAdvisor.formatOdometer(skippedCount));
        }
        if (oledLastSkipView != null) {
            oledLastSkipView.setText(lastSkipInfo == null || lastSkipInfo.isEmpty()
                    ? AntiMacanConfig.DEFAULT_LAST_SKIPPED
                    : lastSkipInfo);
        }
        updateRockerText();
    }

    private void updateRockerText() {
        if (rockerView == null) {
            return;
        }
        boolean on = config.isEnabled();
        List<String> artists = config.getBlockedArtists();
        String headline;
        String subtitle;
        String badge;
        if (!on) {
            headline = "ФИЛЬТР ВЫКЛЮЧЕН";
            subtitle = "Нажмите клавишу, чтобы включить автопропуск";
            badge = "ПАУЗА";
        } else if (!lastAccessGranted) {
            headline = "ЖДЁТ ДОСТУП";
            subtitle = "Выдайте разрешение в карточке сверху — 1 шаг";
            badge = "ДОСТУП";
        } else if (artists.isEmpty()) {
            headline = "СПИСОК ПУСТ";
            subtitle = "Добавьте исполнителя справа или сбросьте к MACAN";
            badge = "ОЖИДАНИЕ";
        } else {
            headline = "ФИЛЬТР ВКЛЮЧЁН";
            subtitle = UiLayoutAdvisor.formatActiveFilterSubtitle(artists);
            badge = "НА ДЕЖУРСТВЕ";
        }
        rockerView.setState(on, lastAccessGranted, headline, subtitle, badge);
    }

    private View buildArtistChip(final int idx, final String name, int chipHeightDp) {
        boolean editing = (idx == editingIndex);
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(14), 0, dp(6), 0);
        chip.setMinimumHeight(dp(chipHeightDp));
        int bg = editing ? tokens.chipEditBg : tokens.chipBg;
        int stroke = editing ? tokens.chipEditBorder : tokens.chipBorder;
        chip.setBackground(rippleBox(bg, stroke, 12, editing ? 2 : 1));

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextColor(tokens.textPrimary);
        label.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setPadding(0, dp(8), dp(10), dp(8));
        label.setContentDescription("Изменить исполнителя " + name);
        label.setOnClickListener(v -> {
            if (editingIndex == idx) {
                editingIndex = -1;
                artistInput.setText("");
                hideKeyboard();
                renderConfigState();
                return;
            }
            editingIndex = idx;
            artistInput.setText(name);
            artistInput.setSelection(artistInput.getText().length());
            artistInput.requestFocus();
            showKeyboard(artistInput);
            renderConfigState();
        });
        chip.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView removeBtn = new TextView(this);
        removeBtn.setText("×");
        removeBtn.setTextColor(tokens.textSecondary);
        removeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        removeBtn.setGravity(Gravity.CENTER);
        removeBtn.setContentDescription("Удалить " + name);
        removeBtn.setBackground(rippleBox(Color.TRANSPARENT, Color.TRANSPARENT, 8, 0));
        removeBtn.setOnClickListener(v -> removeArtistWithUndo(idx, name));
        chip.addView(removeBtn, new LinearLayout.LayoutParams(dp(34), dp(chipHeightDp - 8)));
        return chip;
    }

    private void removeArtistWithUndo(int idx, String name) {
        if (editingIndex == idx) {
            editingIndex = -1;
            artistInput.setText("");
        } else if (editingIndex > idx) {
            editingIndex--;
        }
        pendingUndoName = name;
        pendingUndoIndex = idx;
        config = config.removeArtistAt(idx);
        PrefsRepo.save(this, config);
        renderConfigState();
        showUndoBanner(name);
        MediaWatchListenerService.triggerImmediateCheck();
    }

    private void showUndoBanner(String name) {
        uiHandler.removeCallbacks(hideUndoRunnable);
        if (undoBar != null && undoMessageView != null) {
            undoMessageView.setText("Удалён: " + name);
            undoBar.setVisibility(View.VISIBLE);
        }
        uiHandler.postDelayed(hideUndoRunnable, UNDO_TIMEOUT_MS);
    }

    private void restorePendingUndo() {
        uiHandler.removeCallbacks(hideUndoRunnable);
        if (pendingUndoName != null) {
            config = config.insertArtistAt(pendingUndoIndex, pendingUndoName);
            PrefsRepo.save(this, config);
            pendingUndoName = null;
            pendingUndoIndex = -1;
            renderConfigState();
            MediaWatchListenerService.triggerImmediateCheck();
        }
        if (undoBar != null) {
            undoBar.setVisibility(View.GONE);
        }
    }

    private void clearUndoBanner() {
        uiHandler.removeCallbacks(hideUndoRunnable);
        pendingUndoName = null;
        pendingUndoIndex = -1;
        if (undoBar != null) {
            undoBar.setVisibility(View.GONE);
        }
    }

    private void pulseOdometer() {
        if (oledOdometerView == null || !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        oledOdometerView.animate().cancel();
        oledOdometerView.setAlpha(0.35f);
        oledOdometerView.animate().alpha(1f).setDuration(180L).start();
    }

    private void openNotificationAccessSettings() {
        // Сначала пробуем прямой экран нашего сервиса (Android 11+), затем общий список.
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent detail = new Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS");
                detail.putExtra(
                        "android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME",
                        new ComponentName(this, MediaWatchListenerService.class).flattenToString());
                startActivity(detail);
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        } catch (Throwable ignored) {
            adbFallbackExpanded = true;
            if (adbHelpBox != null) {
                adbHelpBox.setVisibility(View.VISIBLE);
            }
            Toast.makeText(this, "На этой магнитоле меню скрыто — используйте команду ADB ниже", Toast.LENGTH_LONG).show();
        }
    }

    private void copyAdbCommand() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Anti-Macan ADB", ADB_LISTENER_CMD));
                Toast.makeText(this, "Команда скопирована", Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Throwable ignored) {
        }
        Toast.makeText(this, "Выделите и скопируйте команду вручную", Toast.LENGTH_SHORT).show();
    }

    private LinearLayout makePanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        panel.setBackground(roundedBox(tokens.panelBg, tokens.panelHighlight, 18, 1));
        return panel;
    }

    private Button makeAccentButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(tokens.onSignalText);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setStateListAnimator(null);
        b.setBackground(rippleBox(tokens.signalActive, tokens.signalActive, 10, 0));
        return b;
    }

    private Button makeOutlineButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(tokens.textPrimary);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setStateListAnimator(null);
        b.setBackground(rippleBox(tokens.subtleBtnBg, tokens.subtleBtnBorder, 8, 1));
        return b;
    }

    private GradientDrawable roundedBox(int fill, int stroke, float radiusDp, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dpF(radiusDp));
        d.setColor(fill);
        if (strokeDp > 0) {
            d.setStroke(Math.max(1, dp(strokeDp)), stroke);
        }
        return d;
    }

    private RippleDrawable rippleBox(int fill, int stroke, float radiusDp, float strokeDp) {
        GradientDrawable content = roundedBox(fill, stroke, radiusDp, strokeDp);
        int rippleColor = tokens.dark ? 0x29FFFFFF : 0x1F000000;
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, roundedBox(Color.WHITE, 0, radiusDp, 0));
    }

    private void showKeyboard(View target) {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(target, 0);
            }
        } catch (Throwable ignored) {
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            View v = getCurrentFocus();
            if (imm != null && v != null) {
                imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
        } catch (Throwable ignored) {
        }
    }

    private int dp(float v) {
        return Math.round(dpF(v));
    }

    private float dpF(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
