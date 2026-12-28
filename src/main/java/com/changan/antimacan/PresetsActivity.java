package com.changan.antimacan;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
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
import com.changan.antimacan.core.ArtistBlockMatcher;
import com.changan.antimacan.core.ArtistPreset;
import com.changan.antimacan.core.UiLayoutAdvisor;
import com.changan.antimacan.core.UiThemeTokens;
import com.changan.antimacan.ui.FlowChipLayout;
import com.changan.antimacan.ui.InstrumentViews;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Экран «Пресеты и профили»:
 * - личный список на главном экране никогда не затирается;
 * - профили («С девушкой», «С родителями», свои наборы) и готовые GT-паки работают как включаемые слои;
 * - в бесплатной версии активен 1 свой профиль, в GT Edition — любое количество одновременно + готовые подборки.
 */
public final class PresetsActivity extends Activity {
    private AntiMacanConfig config;
    private UiThemeTokens tokens = UiThemeTokens.dark();
    private boolean isTvMode = false;
    private boolean gtUnlocked = false;
    private String editingPresetId = "";
    private final Set<String> expandedBuiltInIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = PrefsRepo.load(this);
        rebuildUi();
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

    private int dp(float v) {
        return InstrumentViews.dp(this, v);
    }

    private void rebuildUi() {
        Configuration resCfg = getResources().getConfiguration();
        isTvMode = DeviceIdHelper.isTelevision(this);
        String deviceCode = DeviceIdHelper.getDeviceCode(this);
        gtUnlocked = config.isGtUnlockedForDevice(deviceCode);
        boolean twoColumn = isTvMode || UiLayoutAdvisor.isTwoColumnDashboard(resCfg.screenWidthDp, resCfg.screenHeightDp);
        boolean systemNight = (resCfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        tokens = UiThemeTokens.resolve(
                UiLayoutAdvisor.resolveDarkTheme(config.getThemeMode(), systemNight, twoColumn),
                config.effectiveGtTheme(gtUnlocked));

        InstrumentViews.applySystemBarAppearance(this, tokens);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(tokens.chassisBg);
        int padH = dp(isTvMode ? 28 : (twoColumn ? 20 : 14));
        int padV = dp(isTvMode ? 20 : (twoColumn ? 14 : 12));
        root.setPadding(padH, padV, padH, dp(28));

        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView intro = new TextView(this);
        String baseText = "Личный список (" + config.getBlockedArtists().size()
                + ") на главном экране не затирается. Включайте любые пресеты поверх — хоть несколько одновременно (например, «С девушкой» и «С родителями»).";
        intro.setText(gtUnlocked
                ? baseText
                : (baseText + "\nБесплатно активен 1 свой профиль; комбинация нескольких сразу и готовые подборки — в GT Edition."));
        intro.setTextColor(tokens.textSecondary);
        intro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        intro.setLineSpacing(0f, 1.18f);
        intro.setPadding(dp(4), dp(10), dp(4), dp(12));
        root.addView(intro);

        View myPanel = buildMyProfilesPanel();
        View builtInPanel = buildBuiltInPacksPanel();

        if (twoColumn) {
            LinearLayout cols = new LinearLayout(this);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpLeft.rightMargin = dp(14);
            cols.addView(myPanel, lpLeft);
            cols.addView(builtInPanel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            root.addView(cols);
        } else {
            LinearLayout.LayoutParams mpLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mpLp.bottomMargin = dp(12);
            root.addView(myPanel, mpLp);
            root.addView(builtInPanel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(tokens.chassisBg);
        scroll.setFillViewport(true);
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private View buildHeader() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        Button backBtn = InstrumentViews.makeOutlineButton(this, tokens, "← Назад");
        backBtn.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        bLp.rightMargin = dp(12);
        bar.addView(backBtn, bLp);

        TextView title = new TextView(this);
        title.setText("ПРЕСЕТЫ И ПРОФИЛИ");
        title.setTextColor(tokens.textPrimary);
        title.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setLetterSpacing(0.02f);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int totalProtected = config.effectiveBlockedArtists(gtUnlocked).size();
        TextView totalPill = new TextView(this);
        totalPill.setText("В ЗАЩИТЕ: " + totalProtected);
        totalPill.setTextColor(tokens.signalActive);
        totalPill.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        totalPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        totalPill.setPadding(dp(10), dp(6), dp(10), dp(6));
        totalPill.setBackground(InstrumentViews.roundedBox(this, tokens.panelBg, tokens.signalActive, 999, 1));
        bar.addView(totalPill);
        return bar;
    }

    private View buildMyProfilesPanel() {
        LinearLayout panel = InstrumentViews.makePanel(this, tokens);
        panel.addView(makeSectionTitle("Мои профили (" + config.getCustomPresets().size() + "/" + ArtistPreset.MAX_CUSTOM_PRESETS + ")"));

        // Быстрое создание популярных профилей салона в 1 тап
        FlowChipLayout quickAdd = new FlowChipLayout(this, dp(6), dp(6));
        String[] templates = {"С девушкой", "С родителями", "С детьми"};
        for (final String tpl : templates) {
            Button b = InstrumentViews.makeOutlineButton(this, tokens, "+ " + tpl);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            b.setPadding(dp(10), 0, dp(10), 0);
            b.setOnClickListener(v -> createProfileAndEdit(tpl));
            quickAdd.addView(b, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        }
        Button customBtn = InstrumentViews.makeAccentButton(this, tokens, "+ Свой профиль");
        customBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        customBtn.setPadding(dp(11), 0, dp(11), 0);
        customBtn.setOnClickListener(v -> showCreateCustomProfileDialog());
        quickAdd.addView(customBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        addWithBottomGap(panel, quickAdd, 12);

        List<ArtistPreset> custom = config.getCustomPresets();
        if (custom.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Пока нет своих профилей. Нажмите «+ С девушкой», «+ С родителями» или «+ Свой профиль», чтобы собрать отдельный список.");
            empty.setTextColor(tokens.textSecondary);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            empty.setPadding(dp(2), dp(6), dp(2), dp(4));
            panel.addView(empty);
            return panel;
        }

        for (final ArtistPreset preset : custom) {
            addWithBottomGap(panel, buildCustomProfileCard(preset), 10);
        }
        return panel;
    }

    private View buildCustomProfileCard(final ArtistPreset preset) {
        boolean isOn = config.isPresetEnabled(preset.getId(), gtUnlocked);
        boolean isEditing = preset.getId().equals(editingPresetId);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.setBackground(InstrumentViews.roundedBox(
                this,
                isOn ? tokens.chipEditBg : tokens.inputBg,
                isOn ? tokens.signalActive : tokens.panelHighlight,
                12,
                isOn ? 1.5f : 1f));

        // Верхняя строка: название + счётчик + тумблер ВКЛ/ВЫКЛ
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView nameTv = new TextView(this);
        nameTv.setText(preset.getName());
        nameTv.setTextColor(tokens.textPrimary);
        nameTv.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        titleCol.addView(nameTv);

        TextView metaTv = new TextView(this);
        metaTv.setText(buildPresetSummary(preset));
        metaTv.setTextColor(tokens.textSecondary);
        metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        metaTv.setMaxLines(2);
        metaTv.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(metaTv);
        top.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button toggleBtn = isOn
                ? InstrumentViews.makeAccentButton(this, tokens, "ВКЛ")
                : InstrumentViews.makeOutlineButton(this, tokens, "ВЫКЛ");
        toggleBtn.setMinWidth(dp(64));
        toggleBtn.setOnClickListener(v -> onToggleCustomProfile(preset, isOn));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        tLp.leftMargin = dp(8);
        top.addView(toggleBtn, tLp);
        card.addView(top);

        // Кнопки управления профилем
        FlowChipLayout actions = new FlowChipLayout(this, dp(8), dp(6));
        Button editBtn = InstrumentViews.makeOutlineButton(this, tokens, isEditing ? "Скрыть редактор" : "Состав / Изменить");
        editBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        editBtn.setOnClickListener(v -> {
            editingPresetId = isEditing ? "" : preset.getId();
            rebuildUi();
        });
        actions.addView(editBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));

        Button delBtn = InstrumentViews.makeOutlineButton(this, tokens, "Удалить");
        delBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        delBtn.setOnClickListener(v -> {
            if (preset.getId().equals(editingPresetId)) {
                editingPresetId = "";
            }
            config = config.removeCustomPreset(preset.getId());
            PrefsRepo.save(this, config);
            MediaWatchListenerService.triggerImmediateCheck();
            rebuildUi();
        });
        actions.addView(delBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));

        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(8);
        card.addView(actions, aLp);

        if (isEditing) {
            card.addView(buildInlineProfileEditor(preset));
        }
        return card;
    }

    private View buildInlineProfileEditor(final ArtistPreset preset) {
        LinearLayout editor = new LinearLayout(this);
        editor.setOrientation(LinearLayout.VERTICAL);
        editor.setPadding(dp(10), dp(10), dp(10), dp(10));
        editor.setBackground(InstrumentViews.roundedBox(this, tokens.panelBg, tokens.panelHighlight, 10, 1));
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eLp.topMargin = dp(10);
        editor.setLayoutParams(eLp);

        // Переименование профиля
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText nameEt = new EditText(this);
        nameEt.setText(preset.getName());
        nameEt.setHint("Название профиля");
        nameEt.setSingleLine(true);
        nameEt.setTextColor(tokens.textPrimary);
        nameEt.setHintTextColor(tokens.textSecondary);
        nameEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        nameEt.setPadding(dp(10), dp(6), dp(10), dp(6));
        nameEt.setBackground(InstrumentViews.roundedBox(this, tokens.inputBg, tokens.inputBorder, 8, 1));
        LinearLayout.LayoutParams nrLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        nrLp.rightMargin = dp(6);
        nameRow.addView(nameEt, nrLp);

        Button saveNameBtn = InstrumentViews.makeOutlineButton(this, tokens, "Переименовать");
        saveNameBtn.setOnClickListener(v -> {
            String nextName = nameEt.getText() != null ? nameEt.getText().toString() : "";
            config = config.updateCustomPreset(
                    preset.getId(), nextName, preset.getArtists(),
                    preset.isBlockSpedUp(), preset.isBlockSlowed(), preset.isBlockRemix(), preset.isBlockLive());
            PrefsRepo.save(this, config);
            rebuildUi();
        });
        nameRow.addView(saveNameBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        addWithBottomGap(editor, nameRow, 8);

        // Добавление артиста в профиль
        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText artistEt = new EditText(this);
        artistEt.setHint("Исполнитель в этот профиль");
        artistEt.setSingleLine(true);
        artistEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        artistEt.setTextColor(tokens.textPrimary);
        artistEt.setHintTextColor(tokens.textSecondary);
        artistEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        artistEt.setPadding(dp(10), dp(6), dp(10), dp(6));
        artistEt.setBackground(InstrumentViews.roundedBox(this, tokens.inputBg, tokens.inputBorder, 8, 1));
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        arLp.rightMargin = dp(6);
        addRow.addView(artistEt, arLp);

        Button addBtn = InstrumentViews.makeAccentButton(this, tokens, "+ Добавить");
        addBtn.setOnClickListener(v -> {
            String raw = artistEt.getText() != null ? artistEt.getText().toString() : "";
            String clean = ArtistBlockMatcher.sanitizeEntry(raw);
            if (clean.isEmpty()) {
                return;
            }
            List<String> nextArtists = new ArrayList<>(preset.getArtists());
            nextArtists.add(clean);
            config = config.updateCustomPreset(
                    preset.getId(), preset.getName(), nextArtists,
                    preset.isBlockSpedUp(), preset.isBlockSlowed(), preset.isBlockRemix(), preset.isBlockLive());
            PrefsRepo.save(this, config);
            MediaWatchListenerService.triggerImmediateCheck();
            rebuildUi();
        });
        addRow.addView(addBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        addWithBottomGap(editor, addRow, 8);

        // Чипы артистов внутри профиля
        if (!preset.getArtists().isEmpty()) {
            FlowChipLayout chips = new FlowChipLayout(this, dp(6), dp(6));
            for (final String artist : preset.getArtists()) {
                LinearLayout chip = new LinearLayout(this);
                chip.setOrientation(LinearLayout.HORIZONTAL);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setPadding(dp(10), dp(2), dp(4), dp(2));
                chip.setBackground(InstrumentViews.roundedBox(this, tokens.chipBg, tokens.chipBorder, 8, 1));

                TextView tv = new TextView(this);
                tv.setText(artist);
                tv.setTextColor(tokens.textPrimary);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                chip.addView(tv);

                Button del = InstrumentViews.makeOutlineButton(this, tokens, "×");
                del.setBackground(null);
                del.setPadding(dp(6), 0, dp(4), 0);
                del.setOnClickListener(v -> {
                    List<String> nextArtists = new ArrayList<>(preset.getArtists());
                    nextArtists.remove(artist);
                    config = config.updateCustomPreset(
                            preset.getId(), preset.getName(), nextArtists,
                            preset.isBlockSpedUp(), preset.isBlockSlowed(), preset.isBlockRemix(), preset.isBlockLive());
                    PrefsRepo.save(this, config);
                    MediaWatchListenerService.triggerImmediateCheck();
                    rebuildUi();
                });
                chip.addView(del, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)));
                chips.addView(chip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
            }
            addWithBottomGap(editor, chips, 8);
        }

        // Фильтры версий, привязанные к этому профилю
        FlowChipLayout flagsRow = new FlowChipLayout(this, dp(8), dp(4));
        flagsRow.addView(makePresetCheck(preset, "Sped Up", 1));
        flagsRow.addView(makePresetCheck(preset, "Slowed", 2));
        flagsRow.addView(makePresetCheck(preset, "Remix", 3));
        flagsRow.addView(makePresetCheck(preset, "Live", 4));
        addWithBottomGap(editor, flagsRow, 8);

        FlowChipLayout bottomBtns = new FlowChipLayout(this, dp(8), dp(6));
        Button importBaseBtn = InstrumentViews.makeOutlineButton(this, tokens, "+ Из личного списка");
        importBaseBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        importBaseBtn.setOnClickListener(v -> {
            List<String> merged = new ArrayList<>(preset.getArtists());
            merged.addAll(config.getBlockedArtists());
            config = config.updateCustomPreset(
                    preset.getId(), preset.getName(), merged,
                    preset.isBlockSpedUp(), preset.isBlockSlowed(), preset.isBlockRemix(), preset.isBlockLive());
            PrefsRepo.save(this, config);
            MediaWatchListenerService.triggerImmediateCheck();
            rebuildUi();
        });
        bottomBtns.addView(importBaseBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));

        Button doneBtn = InstrumentViews.makeAccentButton(this, tokens, "Готово");
        doneBtn.setOnClickListener(v -> {
            editingPresetId = "";
            rebuildUi();
        });
        bottomBtns.addView(doneBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        editor.addView(bottomBtns);
        return editor;
    }

    private CheckBox makePresetCheck(final ArtistPreset preset, String label, final int kind) {
        boolean checked = (kind == 1 && preset.isBlockSpedUp())
                || (kind == 2 && preset.isBlockSlowed())
                || (kind == 3 && preset.isBlockRemix())
                || (kind == 4 && preset.isBlockLive());
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(tokens.textPrimary);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        cb.setButtonTintList(ColorStateList.valueOf(tokens.signalActive));
        cb.setChecked(checked);
        cb.setOnCheckedChangeListener((btn, isChecked) -> {
            boolean su = kind == 1 ? isChecked : preset.isBlockSpedUp();
            boolean sl = kind == 2 ? isChecked : preset.isBlockSlowed();
            boolean rm = kind == 3 ? isChecked : preset.isBlockRemix();
            boolean lv = kind == 4 ? isChecked : preset.isBlockLive();
            config = config.updateCustomPreset(preset.getId(), preset.getName(), preset.getArtists(), su, sl, rm, lv);
            PrefsRepo.save(this, config);
            MediaWatchListenerService.triggerImmediateCheck();
        });
        return cb;
    }

    private void onToggleCustomProfile(final ArtistPreset preset, boolean currentlyOn) {
        if (currentlyOn) {
            config = config.togglePresetEnabled(preset.getId(), gtUnlocked);
            PrefsRepo.save(this, config);
            MediaWatchListenerService.triggerImmediateCheck();
            rebuildUi();
            return;
        }
        int activeCount = config.effectiveEnabledPresets(gtUnlocked).size();
        if (!gtUnlocked && activeCount >= 1) {
            new AlertDialog.Builder(this)
                    .setTitle("Включить второй профиль сразу?")
                    .setMessage("В бесплатной версии одновременно активен 1 свой профиль. Переключить на «"
                            + preset.getName() + "» или открыть GT Edition, чтобы комбинировать сразу несколько?")
                    .setPositiveButton("Переключить на этот", (d, w) -> {
                        config = config.togglePresetEnabled(preset.getId(), false);
                        PrefsRepo.save(this, config);
                        MediaWatchListenerService.triggerImmediateCheck();
                        rebuildUi();
                    })
                    .setNeutralButton("Открыть GT Edition", (d, w) -> startActivity(new Intent(this, SettingsActivity.class)))
                    .setNegativeButton("Отмена", null)
                    .show();
            return;
        }
        config = config.togglePresetEnabled(preset.getId(), gtUnlocked);
        PrefsRepo.save(this, config);
        MediaWatchListenerService.triggerImmediateCheck();
        rebuildUi();
    }

    private View buildBuiltInPacksPanel() {
        LinearLayout panel = InstrumentViews.makePanel(this, tokens);
        panel.addView(makeSectionTitle("Готовые подборки GT"));

        for (final ArtistPreset pack : ArtistPreset.builtInPresets()) {
            addWithBottomGap(panel, buildBuiltInPackCard(pack), 10);
        }
        return panel;
    }

    private View buildBuiltInPackCard(final ArtistPreset pack) {
        boolean isOn = config.isPresetEnabled(pack.getId(), gtUnlocked);
        boolean expanded = expandedBuiltInIds.contains(pack.getId());

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.setBackground(InstrumentViews.roundedBox(
                this,
                isOn ? tokens.chipEditBg : tokens.inputBg,
                isOn ? tokens.signalActive : tokens.panelHighlight,
                12,
                isOn ? 1.5f : 1f));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView nameTv = new TextView(this);
        nameTv.setText(pack.getName());
        nameTv.setTextColor(tokens.textPrimary);
        nameTv.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        titleCol.addView(nameTv);

        TextView previewTv = new TextView(this);
        previewTv.setText(buildPresetSummary(pack));
        previewTv.setTextColor(tokens.textSecondary);
        previewTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        previewTv.setMaxLines(2);
        previewTv.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(previewTv);
        top.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button actionBtn;
        if (!gtUnlocked) {
            actionBtn = InstrumentViews.makeOutlineButton(this, tokens, "GT");
            actionBtn.setOnClickListener(v -> {
                Toast.makeText(this, "Подборки и мульти-слои входят в GT Edition", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, SettingsActivity.class));
            });
        } else {
            actionBtn = isOn
                    ? InstrumentViews.makeAccentButton(this, tokens, "ВКЛ")
                    : InstrumentViews.makeOutlineButton(this, tokens, "ВЫКЛ");
            actionBtn.setOnClickListener(v -> {
                config = config.togglePresetEnabled(pack.getId(), true);
                PrefsRepo.save(this, config);
                MediaWatchListenerService.triggerImmediateCheck();
                rebuildUi();
            });
        }
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        bLp.leftMargin = dp(8);
        top.addView(actionBtn, bLp);
        card.addView(top);

        FlowChipLayout footer = new FlowChipLayout(this, dp(8), dp(6));
        if (!pack.getArtists().isEmpty()) {
            Button showAllBtn = InstrumentViews.makeOutlineButton(
                    this, tokens,
                    expanded ? "Свернуть состав" : ("Показать всех (" + pack.getArtists().size() + ")"));
            showAllBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            showAllBtn.setOnClickListener(v -> {
                if (expanded) {
                    expandedBuiltInIds.remove(pack.getId());
                } else {
                    expandedBuiltInIds.add(pack.getId());
                }
                rebuildUi();
            });
            footer.addView(showAllBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
        }

        Button cloneBtn = InstrumentViews.makeOutlineButton(this, tokens, "Копия в мои");
        cloneBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        cloneBtn.setOnClickListener(v -> {
            if (!gtUnlocked) {
                Toast.makeText(this, "Клонирование GT-подборок доступно в GT Edition", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, SettingsActivity.class));
                return;
            }
            if (config.getCustomPresets().size() >= ArtistPreset.MAX_CUSTOM_PRESETS) {
                Toast.makeText(this, "Достигнут лимит своих профилей (12)", Toast.LENGTH_SHORT).show();
                return;
            }
            config = config.addCustomPreset(
                    pack.getName(), pack.getArtists(),
                    pack.isBlockSpedUp(), pack.isBlockSlowed(), pack.isBlockRemix(), pack.isBlockLive(),
                    System.currentTimeMillis(), false, true);
            List<ArtistPreset> list = config.getCustomPresets();
            editingPresetId = list.get(list.size() - 1).getId();
            PrefsRepo.save(this, config);
            Toast.makeText(this, "Копия сохранена — можно убрать лишних артистов", Toast.LENGTH_SHORT).show();
            rebuildUi();
        });
        footer.addView(cloneBtn, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));

        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = dp(8);
        card.addView(footer, fLp);

        if (expanded && !pack.getArtists().isEmpty()) {
            FlowChipLayout allChips = new FlowChipLayout(this, dp(6), dp(6));
            for (String a : pack.getArtists()) {
                TextView chip = new TextView(this);
                chip.setText(a);
                chip.setTextColor(tokens.textPrimary);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                chip.setPadding(dp(8), dp(4), dp(8), dp(4));
                chip.setBackground(InstrumentViews.roundedBox(this, tokens.panelBg, tokens.chipBorder, 7, 1));
                allChips.addView(chip);
            }
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.topMargin = dp(8);
            card.addView(allChips, cLp);
        }
        return card;
    }

    private void createProfileAndEdit(String name) {
        if (config.getCustomPresets().size() >= ArtistPreset.MAX_CUSTOM_PRESETS) {
            Toast.makeText(this, "Достигнут лимит своих профилей (12)", Toast.LENGTH_SHORT).show();
            return;
        }
        config = config.addCustomPreset(
                name, Collections.emptyList(), false, false, false, false,
                System.currentTimeMillis(), false, gtUnlocked);
        List<ArtistPreset> custom = config.getCustomPresets();
        editingPresetId = custom.isEmpty() ? "" : custom.get(custom.size() - 1).getId();
        PrefsRepo.save(this, config);
        rebuildUi();
    }

    private void showCreateCustomProfileDialog() {
        final EditText input = new EditText(this);
        input.setHint("Например: Поездки на дачу, Ночь, Друзья");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int pad = dp(16);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(pad, dp(8), pad, 0);
        wrap.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Новый профиль")
                .setView(wrap)
                .setPositiveButton("Создать", (d, w) -> {
                    String name = ArtistPreset.sanitizeName(input.getText() != null ? input.getText().toString() : "");
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Введите название профиля", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    createProfileAndEdit(name);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private String buildPresetSummary(ArtistPreset p) {
        List<String> parts = new ArrayList<>();
        if (!p.getArtists().isEmpty()) {
            int max = Math.min(4, p.getArtists().size());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < max; i++) {
                if (i > 0) sb.append(", ");
                sb.append(p.getArtists().get(i));
            }
            if (p.getArtists().size() > max) {
                sb.append(" и ещё ").append(p.getArtists().size() - max);
            }
            parts.add(sb.toString());
        }
        List<String> flags = new ArrayList<>();
        if (p.isBlockSpedUp()) flags.add("Sped Up");
        if (p.isBlockSlowed()) flags.add("Slowed");
        if (p.isBlockRemix()) flags.add("Remix");
        if (p.isBlockLive()) flags.add("Live");
        if (!flags.isEmpty()) {
            parts.add("Версии: " + String.join(", ", flags));
        }
        return parts.isEmpty() ? "Пока пусто — нажмите «Состав», чтобы добавить исполнителей" : String.join(" · ", parts);
    }

    private TextView makeSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(tokens.textPrimary);
        tv.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setPadding(dp(2), 0, 0, dp(10));
        return tv;
    }

    private void addWithBottomGap(LinearLayout parent, View child, int gapDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(gapDp);
        parent.addView(child, lp);
    }
}
