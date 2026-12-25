package com.changan.antimacan;

import android.app.Activity;
import android.app.StatusBarManager;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.BlocklistCodec;
import com.changan.antimacan.core.UiLayoutAdvisor;
import com.changan.antimacan.core.UiThemeTokens;
import com.changan.antimacan.ui.FlowChipLayout;
import com.changan.antimacan.ui.InstrumentViews;
import java.util.List;
import java.util.Map;

/**
 * Раздел «Настройки и журнал»: сюда вынесено всё, что не нужно на главном экране водителя:
 * - автозагрузка, добавление плитки в шторку и виджета 2x1 на рабочий стол, звук реле, тема;
 * - фильтры навязчивых версий (Sped Up / Slowed / Remix / Live);
 * - экспорт и импорт блок-листа кодом через буфер обмена без интернета;
 * - журнал последних 20 перехватов, топ срабатываний и шеринг карточки итогов PNG.
 */
public final class SettingsActivity extends Activity {
    public static final String EXTRA_SCROLL_TO_HISTORY = "scroll_to_history";

    private AntiMacanConfig config;
    private UiThemeTokens tokens = UiThemeTokens.dark();
    private boolean manualImportOpen = false;
    private ScrollView outerScroll;
    private View historyPanelRef;
    private EditText importInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = PrefsRepo.load(this);
        rebuildUi();
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_SCROLL_TO_HISTORY, false)) {
            scrollToHistory();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        config = PrefsRepo.load(this);
        rebuildUi();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        rebuildUi();
    }

    private void scrollToHistory() {
        if (outerScroll != null && historyPanelRef != null) {
            outerScroll.post(() -> outerScroll.smoothScrollTo(0, historyPanelRef.getTop()));
        }
    }

    private int dp(float v) {
        return InstrumentViews.dp(this, v);
    }

    private void rebuildUi() {
        Configuration resCfg = getResources().getConfiguration();
        boolean twoColumn = UiLayoutAdvisor.isTwoColumnDashboard(resCfg.screenWidthDp, resCfg.screenHeightDp);
        boolean systemNight = (resCfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean carUi = (resCfg.uiMode & Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_CAR;
        boolean carHeadUnit = UiLayoutAdvisor.isCarHeadUnit(
                resCfg.smallestScreenWidthDp, resCfg.screenWidthDp, resCfg.screenHeightDp, carUi);
        tokens = UiThemeTokens.resolve(UiLayoutAdvisor.resolveDarkTheme(config.getThemeMode(), systemNight, twoColumn));

        InstrumentViews.applySystemBarAppearance(this, tokens);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(tokens.chassisBg);
        root.setPadding(dp(twoColumn ? 20 : 14), dp(twoColumn ? 14 : 12), dp(twoColumn ? 20 : 14), dp(24));

        // Верхняя шапка
        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        addWithBottomGap(leftCol, buildSystemPanel(carHeadUnit), 12);
        addWithBottomGap(leftCol, buildVersionFiltersPanel(), 12);
        leftCol.addView(buildExchangePanel());

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        historyPanelRef = buildHistoryAndSharePanel();
        rightCol.addView(historyPanelRef);

        if (twoColumn) {
            LinearLayout columns = new LinearLayout(this);
            columns.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.topMargin = dp(12);

            LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            leftLp.rightMargin = dp(14);
            columns.addView(leftCol, leftLp);
            columns.addView(rightCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
            root.addView(columns, cLp);
        } else {
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            colLp.topMargin = dp(12);
            root.addView(leftCol, colLp);
            LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hLp.topMargin = dp(12);
            root.addView(rightCol, hLp);
        }

        outerScroll = new ScrollView(this);
        outerScroll.setBackgroundColor(tokens.chassisBg);
        outerScroll.setFillViewport(true);
        outerScroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(outerScroll);
    }

    private View buildHeader() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(2), dp(2), dp(2), dp(2));

        Button backBtn = InstrumentViews.makeOutlineButton(this, tokens, "← Назад");
        backBtn.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        bLp.rightMargin = dp(12);
        bar.addView(backBtn, bLp);

        TextView title = new TextView(this);
        title.setText("НАСТРОЙКИ И ЖУРНАЛ");
        title.setTextColor(tokens.textPrimary);
        title.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setLetterSpacing(0.02f);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    private View buildSystemPanel(boolean carHeadUnit) {
        LinearLayout panel = InstrumentViews.makePanel(this, tokens);
        panel.addView(makeSectionTitle("Система, шторка и рабочий стол"));

        CheckBox autostartCheck = makeStyledCheck(
                UiLayoutAdvisor.autostartLabel(carHeadUnit),
                config.isAutostartEnabled());
        autostartCheck.setOnCheckedChangeListener((btn, checked) -> {
            config = config.withAutostartEnabled(checked);
            PrefsRepo.save(this, config);
            AntiMacanBootService.syncAutostartState(this);
        });
        panel.addView(autostartCheck);

        // Кнопки добавления плитки в шторку и виджета 2x1 на экран
        FlowChipLayout shortcutsRow = new FlowChipLayout(this, dp(8), dp(8));
        Button tileBtn = InstrumentViews.makeOutlineButton(this, tokens, "Добавить плитку в шторку");
        tileBtn.setOnClickListener(v -> requestAddQuickSettingsTile());
        shortcutsRow.addView(tileBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        Button widgetBtn = InstrumentViews.makeOutlineButton(this, tokens, "Виджет 2×1 на экран");
        widgetBtn.setOnClickListener(v -> requestPinHomeWidget());
        shortcutsRow.addView(widgetBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srLp.topMargin = dp(10);
        panel.addView(shortcutsRow, srLp);

        // Щелчок реле
        LinearLayout relayRow = new LinearLayout(this);
        relayRow.setOrientation(LinearLayout.HORIZONTAL);
        relayRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rrLp.topMargin = dp(10);

        CheckBox relayCheck = makeStyledCheck("Тихий щелчок реле при перехвате", config.isRelayClickEnabled());
        relayCheck.setOnCheckedChangeListener((btn, checked) -> {
            config = config.withRelayClickEnabled(checked);
            PrefsRepo.save(this, config);
            if (checked) {
                RelayClickSynthesizer.playClick();
            }
        });
        relayRow.addView(relayCheck, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button testClickBtn = InstrumentViews.makeOutlineButton(this, tokens, "Тест");
        testClickBtn.setOnClickListener(v -> RelayClickSynthesizer.playClick());
        relayRow.addView(testClickBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        panel.addView(relayRow, rrLp);

        // Тема оформления
        TextView themeLabel = new TextView(this);
        themeLabel.setText("Тема оформления");
        themeLabel.setTextColor(tokens.textSecondary);
        themeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        themeLabel.setPadding(dp(2), dp(12), 0, dp(6));
        panel.addView(themeLabel);

        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        AntiMacanConfig.ThemeMode[] modes = {
                AntiMacanConfig.ThemeMode.AUTO,
                AntiMacanConfig.ThemeMode.DARK,
                AntiMacanConfig.ThemeMode.LIGHT
        };
        for (int i = 0; i < modes.length; i++) {
            final AntiMacanConfig.ThemeMode mode = modes[i];
            boolean selected = config.getThemeMode() == mode;
            Button btn = selected
                    ? InstrumentViews.makeAccentButton(this, tokens, mode.labelRu())
                    : InstrumentViews.makeOutlineButton(this, tokens, mode.labelRu());
            btn.setOnClickListener(v -> {
                config = config.withThemeMode(mode);
                PrefsRepo.save(this, config);
                rebuildUi();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            if (i < modes.length - 1) {
                lp.rightMargin = dp(8);
            }
            themeRow.addView(btn, lp);
        }
        panel.addView(themeRow);
        return panel;
    }

    private View buildVersionFiltersPanel() {
        LinearLayout panel = InstrumentViews.makePanel(this, tokens);
        panel.addView(makeSectionTitle("Фильтр навязчивых версий треков"));

        TextView sub = new TextView(this);
        sub.setText("Пропускает ускорения и ремиксы, даже если сам исполнитель разрешён.");
        sub.setTextColor(tokens.textSecondary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setPadding(dp(2), 0, 0, dp(8));
        panel.addView(sub);

        CheckBox spedUp = makeStyledCheck("Sped Up / Nightcore (ускоренные)", config.isBlockSpedUp());
        CheckBox slowed = makeStyledCheck("Slowed + Reverb (замедленные)", config.isBlockSlowed());
        CheckBox remix = makeStyledCheck("Remix / Ремиксы / Bootleg", config.isBlockRemix());
        CheckBox live = makeStyledCheck("Live (концертные версии)", config.isBlockLive());

        View.OnClickListener saveVersions = v -> {
            config = config.withVersionFilters(
                    spedUp.isChecked(), slowed.isChecked(), remix.isChecked(), live.isChecked());
            PrefsRepo.save(this, config);
            MediaWatchListenerService.triggerImmediateCheck();
        };
        spedUp.setOnClickListener(saveVersions);
        slowed.setOnClickListener(saveVersions);
        remix.setOnClickListener(saveVersions);
        live.setOnClickListener(saveVersions);

        panel.addView(spedUp);
        panel.addView(slowed);
        panel.addView(remix);
        panel.addView(live);
        return panel;
    }

    private View buildExchangePanel() {
        LinearLayout panel = InstrumentViews.makePanel(this, tokens);
        panel.addView(makeSectionTitle("Обмен блок-листом (без интернета)"));

        TextView sub = new TextView(this);
        sub.setText("Экспортируйте свой список из " + config.getBlockedArtists().size()
                + " исполнителей компактным кодом или загрузите готовый пак из буфера обмена.");
        sub.setTextColor(tokens.textSecondary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setPadding(dp(2), 0, 0, dp(10));
        panel.addView(sub);

        FlowChipLayout row = new FlowChipLayout(this, dp(8), dp(8));
        Button copyBtn = InstrumentViews.makeOutlineButton(this, tokens, "Скопировать код");
        copyBtn.setOnClickListener(v -> copyBlocklistCode());
        row.addView(copyBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        Button shareBtn = InstrumentViews.makeOutlineButton(this, tokens, "Отправить список");
        shareBtn.setOnClickListener(v -> shareBlocklistCode());
        row.addView(shareBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        Button importBtn = InstrumentViews.makeAccentButton(this, tokens, "Импорт из буфера");
        importBtn.setOnClickListener(v -> importFromClipboard());
        row.addView(importBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        Button manualToggleBtn = InstrumentViews.makeOutlineButton(
                this, tokens, manualImportOpen ? "Скрыть поле" : "Вставить вручную");
        manualToggleBtn.setOnClickListener(v -> {
            manualImportOpen = !manualImportOpen;
            rebuildUi();
        });
        row.addView(manualToggleBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        panel.addView(row);

        if (manualImportOpen) {
            importInput = new EditText(this);
            importInput.setHint("Вставьте код ANTIMACAN1:... или имена через запятую");
            importInput.setHintTextColor(tokens.textSecondary);
            importInput.setTextColor(tokens.textPrimary);
            importInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            importInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            importInput.setMinLines(2);
            importInput.setPadding(dp(12), dp(10), dp(12), dp(10));
            importInput.setBackground(InstrumentViews.roundedBox(this, tokens.inputBg, tokens.inputBorder, 10, 1));
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            iLp.topMargin = dp(10);
            panel.addView(importInput, iLp);

            Button applyManual = InstrumentViews.makeAccentButton(this, tokens, "Добавить в блок-лист");
            applyManual.setOnClickListener(v -> applyImportText(
                    importInput.getText() != null ? importInput.getText().toString() : ""));
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            aLp.topMargin = dp(8);
            panel.addView(applyManual, aLp);
        }

        return panel;
    }

    private View buildHistoryAndSharePanel() {
        LinearLayout panel = InstrumentViews.makePanel(this, tokens);
        panel.addView(makeSectionTitle("Журнал перехватов и итоги"));

        // Компактное OLED-табло итогов и топа
        LinearLayout well = new LinearLayout(this);
        well.setOrientation(LinearLayout.VERTICAL);
        well.setPadding(dp(14), dp(12), dp(14), dp(12));
        well.setBackground(InstrumentViews.roundedBox(this, tokens.oledWellBg, tokens.oledWellBorder, 14, 1));

        TextView totalView = new TextView(this);
        totalView.setText("ВСЕГО ОТБИТО: " + UiLayoutAdvisor.formatOdometer(config.getSkippedCount()));
        totalView.setTextColor(0xFFFF7A4D);
        totalView.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        totalView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        totalView.setLetterSpacing(0.06f);
        well.addView(totalView);

        List<Map.Entry<String, Integer>> top = config.topHits(3);
        if (!top.isEmpty()) {
            StringBuilder sb = new StringBuilder("Топ: ");
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) sb.append("  ·  ");
                sb.append(top.get(i).getKey()).append(" (").append(top.get(i).getValue()).append("×)");
            }
            TextView topView = new TextView(this);
            topView.setText(sb.toString());
            topView.setTextColor(tokens.oledTextPrimary);
            topView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            topView.setPadding(0, dp(6), 0, 0);
            well.addView(topView);
        }
        panel.addView(well);

        FlowChipLayout actions = new FlowChipLayout(this, dp(8), dp(8));
        Button shareCardBtn = InstrumentViews.makeAccentButton(this, tokens, "Поделиться карточкой итогов");
        shareCardBtn.setOnClickListener(v -> {
            try {
                StatsCardRenderer.shareStatsCard(this, config);
            } catch (Throwable t) {
                Toast.makeText(this, "Не удалось сформировать карточку для отправки", Toast.LENGTH_SHORT).show();
            }
        });
        actions.addView(shareCardBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));

        Button clearBtn = InstrumentViews.makeOutlineButton(this, tokens, "Очистить журнал");
        clearBtn.setOnClickListener(v -> {
            config = config.clearStatistics();
            PrefsRepo.save(this, config);
            Toast.makeText(this, "Журнал и счётчик очищены (блок-лист сохранён)", Toast.LENGTH_SHORT).show();
            rebuildUi();
        });
        actions.addView(clearBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));

        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(10);
        actLp.bottomMargin = dp(12);
        panel.addView(actions, actLp);

        List<String> history = config.getSkipHistory();
        if (history.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Журнал пока пуст — здесь появятся последние 20 автоматически пропущенных треков.");
            empty.setTextColor(tokens.textSecondary);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            panel.addView(empty);
        } else {
            for (String line : history) {
                TextView row = new TextView(this);
                row.setText(line);
                row.setTextColor(tokens.textPrimary);
                row.setTypeface(Typeface.MONOSPACE);
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                row.setSingleLine(true);
                row.setEllipsize(TextUtils.TruncateAt.END);
                row.setPadding(dp(10), dp(8), dp(10), dp(8));
                row.setBackground(InstrumentViews.roundedBox(this, tokens.inputBg, tokens.panelHighlight, 8, 1));
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(6);
                panel.addView(row, rLp);
            }
        }
        return panel;
    }

    private void requestAddQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                StatusBarManager sbm = getSystemService(StatusBarManager.class);
                if (sbm != null) {
                    sbm.requestAddTileService(
                            new ComponentName(this, AntiMacanTileService.class),
                            "Анти-Макан",
                            Icon.createWithResource(this, R.drawable.ic_stat_antimacan),
                            getMainExecutor(),
                            code -> {
                                if (code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                                    Toast.makeText(this, "Плитка добавлена в шторку", Toast.LENGTH_SHORT).show();
                                } else if (code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                                    Toast.makeText(this, "Плитка уже есть в шторке", Toast.LENGTH_SHORT).show();
                                }
                            });
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        Toast.makeText(this, "Опустите шторку → нажмите «Изменить» и перетащите плитку «Анти-Макан»", Toast.LENGTH_LONG).show();
    }

    private void requestPinHomeWidget() {
        try {
            AppWidgetManager awm = AppWidgetManager.getInstance(this);
            if (awm != null && awm.isRequestPinAppWidgetSupported()) {
                awm.requestPinAppWidget(new ComponentName(this, AntiMacanWidgetProvider.class), null, null);
                return;
            }
        } catch (Throwable ignored) {
        }
        Toast.makeText(this, "Удерживайте пустое место на экране → Виджеты → «Анти-Макан» (2×1)", Toast.LENGTH_LONG).show();
    }

    private void copyBlocklistCode() {
        String code = BlocklistCodec.encode(config.getBlockedArtists());
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Anti-Macan blocklist", code));
                Toast.makeText(this, "Код списка скопирован (" + config.getBlockedArtists().size() + ")", Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Throwable ignored) {
        }
        Toast.makeText(this, "Буфер обмена недоступен — нажмите «Отправить список»", Toast.LENGTH_SHORT).show();
    }

    private void shareBlocklistCode() {
        String code = BlocklistCodec.encode(config.getBlockedArtists());
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, "Мой блок-лист для Анти-Макан ("
                + config.getBlockedArtists().size() + "):\n" + code);
        try {
            startActivity(Intent.createChooser(share, "Отправить блок-лист"));
        } catch (Throwable ignored) {
            Toast.makeText(this, "Не найдено приложение для отправки текста", Toast.LENGTH_SHORT).show();
        }
    }

    private void importFromClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData clip = cm.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence cs = clip.getItemAt(0).coerceToText(this);
                    applyImportText(cs != null ? cs.toString() : "");
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
        Toast.makeText(this, "Буфер обмена пуст — скопируйте код ANTIMACAN1: или список имён", Toast.LENGTH_SHORT).show();
    }

    private void applyImportText(String raw) {
        List<String> incoming = BlocklistCodec.decode(raw);
        if (incoming.isEmpty()) {
            Toast.makeText(this, "Не удалось распознать список исполнителей", Toast.LENGTH_SHORT).show();
            return;
        }
        int before = config.getBlockedArtists().size();
        config = config.importArtists(incoming);
        int added = config.getBlockedArtists().size() - before;
        PrefsRepo.save(this, config);
        MediaWatchListenerService.triggerImmediateCheck();
        manualImportOpen = false;
        Toast.makeText(this, added > 0
                ? ("Добавлено новых исполнителей: " + added)
                : "Все исполнители из списка уже в блоке", Toast.LENGTH_SHORT).show();
        rebuildUi();
    }

    private TextView makeSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(tokens.textPrimary);
        tv.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setPadding(dp(2), 0, 0, dp(8));
        return tv;
    }

    private CheckBox makeStyledCheck(String label, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(tokens.textPrimary);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        cb.setButtonTintList(ColorStateList.valueOf(tokens.signalActive));
        cb.setChecked(checked);
        return cb;
    }

    private void addWithBottomGap(LinearLayout parent, View child, int gapDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(gapDp);
        parent.addView(child, lp);
    }
}
