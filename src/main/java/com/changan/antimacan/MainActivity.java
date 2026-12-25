package com.changan.antimacan;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
import java.util.List;

/**
 * Адаптивный интерфейс «Анти-Макан» для автомобильных ГУ (1920x720 / 1280x720) и Android-смартфонов:
 * - в горизонтальном режиме ГУ/планшета: две карточки рядом (слева огромный тумблер, справа список артистов);
 * - в портретном режиме смартфона: вертикальная прокручиваемая раскладка одной колонкой.
 */
public final class MainActivity extends Activity implements MediaWatchListenerService.LiveUiListener {
    private static final int COLOR_BG = Color.parseColor("#0B0F14");
    private static final int COLOR_CARD = Color.parseColor("#151B23");
    private static final int COLOR_BORDER = Color.parseColor("#2D3642");
    private static final int COLOR_ON_BG = Color.parseColor("#198754");
    private static final int COLOR_ON_STROKE = Color.parseColor("#3DD598");
    private static final int COLOR_OFF_BG = Color.parseColor("#262E38");
    private static final int COLOR_OFF_STROKE = Color.parseColor("#4B5563");
    private static final int COLOR_ACCENT = Color.parseColor("#2F81F7");
    private static final int COLOR_DANGER = Color.parseColor("#8B2635");
    private static final int COLOR_TEXT = Color.parseColor("#F0F6FC");
    private static final int COLOR_MUTED = Color.parseColor("#8B949E");
    private static final int COLOR_WARN = Color.parseColor("#E3B341");

    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private AntiMacanConfig config;
    private int editingIndex = -1;

    private LinearLayout hugeToggleBox;
    private TextView hugeToggleStateText;
    private TextView hugeToggleSubText;
    private TextView accessWarningBanner;
    private TextView nowPlayingView;
    private TextView skippedCounterView;
    private TextView lastSkippedView;
    private CheckBox autostartCheck;

    private EditText artistInput;
    private Button addOrSaveBtn;
    private LinearLayout artistListContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = PrefsRepo.load(this);
        PrefsRepo.save(this, config);
        AntiMacanBootService.syncAutostartState(this);
        setContentView(buildLayout());
        renderConfigState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        MediaWatchListenerService.setUiListener(this, this);
        MediaWatchListenerService.triggerImmediateCheck();
    }

    @Override
    protected void onPause() {
        MediaWatchListenerService.setUiListener(null, this);
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        String draft = artistInput != null && artistInput.getText() != null
                ? artistInput.getText().toString() : "";
        setContentView(buildLayout());
        if (!draft.isEmpty() && artistInput != null) {
            artistInput.setText(draft);
            artistInput.setSelection(draft.length());
        }
        renderConfigState();
        MediaWatchListenerService.setUiListener(this, this);
    }

    @Override
    public void onStateUpdated(
            final String nowPlayingText,
            final String lastSkipText,
            final int skippedCount,
            final boolean accessGranted
    ) {
        uiHandler.post(() -> {
            config = PrefsRepo.load(this);
            nowPlayingView.setText(nowPlayingText);
            lastSkippedView.setText(lastSkipText);
            skippedCounterView.setText("Отбито треков: " + skippedCount);
            accessWarningBanner.setVisibility(accessGranted ? View.GONE : View.VISIBLE);
        });
    }

    private View buildLayout() {
        Configuration resCfg = getResources().getConfiguration();
        int widthDp = resCfg.screenWidthDp;
        int heightDp = resCfg.screenHeightDp;
        boolean twoColumn = UiLayoutAdvisor.isTwoColumnDashboard(widthDp, heightDp);
        int toggleHeightDp = UiLayoutAdvisor.recommendedToggleHeightDp(twoColumn, heightDp);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(twoColumn ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        container.setBackgroundColor(COLOR_BG);
        int padH = dp(twoColumn ? 20 : 14);
        int padV = dp(twoColumn ? 16 : 14);
        container.setPadding(padH, padV, padH, padV);

        // ── КАРТОЧКА 1: ОГРОМНЫЙ ТУМБЛЕР ──
        LinearLayout leftCard = makeCard();
        if (twoColumn) {
            LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f);
            leftLp.rightMargin = dp(16);
            leftCard.setLayoutParams(leftLp);
        } else {
            LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            leftLp.bottomMargin = dp(14);
            leftCard.setLayoutParams(leftLp);
        }
        leftCard.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView appTitle = new TextView(this);
        appTitle.setText("АНТИ-МАКАН • ФИЛЬТР ИСПОЛНИТЕЛЕЙ");
        appTitle.setTextColor(COLOR_TEXT);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, twoColumn ? 20 : 18);
        appTitle.setGravity(Gravity.CENTER);
        leftCard.addView(appTitle);

        accessWarningBanner = new TextView(this);
        accessWarningBanner.setText("⚠ Нажмите сюда один раз, чтобы разрешить чтение медиасессий");
        accessWarningBanner.setTextColor(COLOR_WARN);
        accessWarningBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        accessWarningBanner.setGravity(Gravity.CENTER);
        accessWarningBanner.setPadding(dp(12), dp(8), dp(12), dp(8));
        accessWarningBanner.setVisibility(View.GONE);
        accessWarningBanner.setOnClickListener(v -> {
            try {
                startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            } catch (Throwable ignored) {
            }
        });
        leftCard.addView(accessWarningBanner);

        // Центральная распорка + ОГРОМНЫЙ тумблер
        LinearLayout centerWrap = new LinearLayout(this);
        centerWrap.setOrientation(LinearLayout.VERTICAL);
        centerWrap.setGravity(Gravity.CENTER);
        if (twoColumn) {
            leftCard.addView(centerWrap, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            LinearLayout.LayoutParams cwLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cwLp.topMargin = dp(12);
            cwLp.bottomMargin = dp(8);
            leftCard.addView(centerWrap, cwLp);
        }

        hugeToggleBox = new LinearLayout(this);
        hugeToggleBox.setOrientation(LinearLayout.VERTICAL);
        hugeToggleBox.setGravity(Gravity.CENTER);
        hugeToggleBox.setClickable(true);
        hugeToggleBox.setFocusable(true);
        hugeToggleBox.setPadding(dp(20), dp(20), dp(20), dp(20));
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(toggleHeightDp));
        toggleLp.leftMargin = dp(twoColumn ? 18 : 6);
        toggleLp.rightMargin = dp(twoColumn ? 18 : 6);
        hugeToggleBox.setLayoutParams(toggleLp);
        hugeToggleBox.setOnClickListener(v -> {
            config = config.withEnabled(!config.isEnabled());
            PrefsRepo.save(this, config);
            renderConfigState();
            MediaWatchListenerService.triggerImmediateCheck();
        });

        hugeToggleStateText = new TextView(this);
        hugeToggleStateText.setTextColor(COLOR_TEXT);
        hugeToggleStateText.setTypeface(Typeface.DEFAULT_BOLD);
        hugeToggleStateText.setTextSize(TypedValue.COMPLEX_UNIT_SP, twoColumn ? 44 : 34);
        hugeToggleStateText.setGravity(Gravity.CENTER);
        hugeToggleBox.addView(hugeToggleStateText);

        hugeToggleSubText = new TextView(this);
        hugeToggleSubText.setTextColor(COLOR_TEXT);
        hugeToggleSubText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        hugeToggleSubText.setGravity(Gravity.CENTER);
        hugeToggleSubText.setPadding(0, dp(10), 0, 0);
        hugeToggleBox.addView(hugeToggleSubText);

        centerWrap.addView(hugeToggleBox);

        autostartCheck = new CheckBox(this);
        autostartCheck.setText("Автозапуск с системой (сохраняет тумблер, список и статистику)");
        autostartCheck.setTextColor(COLOR_TEXT);
        autostartCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        autostartCheck.setChecked(config.isAutostartEnabled());
        autostartCheck.setOnCheckedChangeListener((btn, checked) -> {
            if (config.isAutostartEnabled() != checked) {
                config = config.withAutostartEnabled(checked);
                PrefsRepo.save(this, config);
                AntiMacanBootService.syncAutostartState(this);
            }
        });
        LinearLayout.LayoutParams autoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        autoLp.topMargin = dp(10);
        centerWrap.addView(autostartCheck, autoLp);

        // Нижняя сводка живого плеера
        LinearLayout telemetryBox = new LinearLayout(this);
        telemetryBox.setOrientation(LinearLayout.VERTICAL);
        telemetryBox.setPadding(dp(12), dp(10), dp(12), dp(6));

        nowPlayingView = new TextView(this);
        nowPlayingView.setText("Ожидание воспроизведения музыки...");
        nowPlayingView.setTextColor(COLOR_TEXT);
        nowPlayingView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        nowPlayingView.setSingleLine(true);
        telemetryBox.addView(nowPlayingView);

        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(twoColumn ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        statsRow.setPadding(0, dp(4), 0, 0);

        skippedCounterView = new TextView(this);
        skippedCounterView.setTextColor(COLOR_ON_STROKE);
        skippedCounterView.setTypeface(Typeface.DEFAULT_BOLD);
        skippedCounterView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        statsRow.addView(skippedCounterView);

        lastSkippedView = new TextView(this);
        lastSkippedView.setTextColor(COLOR_MUTED);
        lastSkippedView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        lastSkippedView.setPadding(twoColumn ? dp(14) : 0, twoColumn ? 0 : dp(2), 0, 0);
        lastSkippedView.setSingleLine(true);
        statsRow.addView(lastSkippedView);

        telemetryBox.addView(statsRow);
        leftCard.addView(telemetryBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ── КАРТОЧКА 2: ПОЛЕ ВВОДА И СПИСОК ИСПОЛНИТЕЛЕЙ ──
        LinearLayout rightCard = makeCard();
        if (twoColumn) {
            LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 0.95f);
            rightCard.setLayoutParams(rightLp);
        } else {
            rightCard.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout listHeaderRow = new LinearLayout(this);
        listHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        listHeaderRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView listTitle = new TextView(this);
        listTitle.setText("Запрещённые исполнители (любой регистр)");
        listTitle.setTextColor(COLOR_TEXT);
        listTitle.setTypeface(Typeface.DEFAULT_BOLD);
        listTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        listHeaderRow.addView(listTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button resetDefaultBtn = makeSmallButton("Сброс: MACAN", Color.parseColor("#21262D"));
        resetDefaultBtn.setOnClickListener(v -> {
            editingIndex = -1;
            artistInput.setText("");
            config = config.resetToDefaultMacan();
            PrefsRepo.save(this, config);
            renderConfigState();
            MediaWatchListenerService.triggerImmediateCheck();
        });
        listHeaderRow.addView(resetDefaultBtn);
        rightCard.addView(listHeaderRow);

        // Поле ввода + кнопка "+ Добавить" / "Сохранить"
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams inRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inRowLp.topMargin = dp(12);
        inputRow.setLayoutParams(inRowLp);

        artistInput = new EditText(this);
        artistInput.setHint("Введите исполнителя (напр. MACAN, Инстасамка...)");
        artistInput.setHintTextColor(COLOR_MUTED);
        artistInput.setTextColor(COLOR_TEXT);
        artistInput.setSingleLine(true);
        artistInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        artistInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        artistInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        artistInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable inBg = new GradientDrawable();
        inBg.setCornerRadius(dp(10));
        inBg.setColor(COLOR_BG);
        inBg.setStroke(dp(1), COLOR_BORDER);
        artistInput.setBackground(inBg);
        artistInput.setOnEditorActionListener((v, actionId, event) -> {
            onSubmitArtistInput();
            return true;
        });

        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        etLp.rightMargin = dp(10);
        inputRow.addView(artistInput, etLp);

        addOrSaveBtn = makeSmallButton("+ Добавить", COLOR_ACCENT);
        addOrSaveBtn.setOnClickListener(v -> onSubmitArtistInput());
        inputRow.addView(addOrSaveBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46)));
        rightCard.addView(inputRow);

        TextView hintSub = new TextView(this);
        hintSub.setText("Автоматически пропускает сольные треки и фиты до первого другого артиста");
        hintSub.setTextColor(COLOR_MUTED);
        hintSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hintSub.setPadding(0, dp(6), 0, dp(8));
        rightCard.addView(hintSub);

        artistListContainer = new LinearLayout(this);
        artistListContainer.setOrientation(LinearLayout.VERTICAL);
        if (twoColumn) {
            ScrollView listScroll = new ScrollView(this);
            listScroll.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            listScroll.addView(artistListContainer);
            rightCard.addView(listScroll);
        } else {
            rightCard.addView(artistListContainer, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        container.addView(leftCard);
        container.addView(rightCard);

        if (twoColumn) {
            return container;
        }
        ScrollView outerScroll = new ScrollView(this);
        outerScroll.setBackgroundColor(COLOR_BG);
        outerScroll.setFillViewport(true);
        outerScroll.addView(container, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return outerScroll;
    }

    private void onSubmitArtistInput() {
        String typed = ArtistBlockMatcher.sanitizeEntry(artistInput.getText().toString());
        if (typed.isEmpty()) {
            Toast.makeText(this, "Введите имя исполнителя", Toast.LENGTH_SHORT).show();
            return;
        }
        if (editingIndex >= 0 && editingIndex < config.getBlockedArtists().size()) {
            config = config.replaceArtist(editingIndex, typed);
            editingIndex = -1;
        } else {
            config = config.addArtist(typed);
        }
        artistInput.setText("");
        hideKeyboard();
        PrefsRepo.save(this, config);
        renderConfigState();
        MediaWatchListenerService.triggerImmediateCheck();
    }

    private void renderConfigState() {
        boolean on = config.isEnabled();
        GradientDrawable toggleBg = new GradientDrawable();
        toggleBg.setCornerRadius(dp(28));
        toggleBg.setColor(on ? COLOR_ON_BG : COLOR_OFF_BG);
        toggleBg.setStroke(dp(3), on ? COLOR_ON_STROKE : COLOR_OFF_STROKE);
        hugeToggleBox.setBackground(toggleBg);

        List<String> artists = config.getBlockedArtists();
        hugeToggleStateText.setText(on ? "ВКЛЮЧЕНО" : "ВЫКЛЮЧЕНО");
        if (!on) {
            hugeToggleSubText.setText("Нажмите, чтобы включить автопропуск");
        } else if (artists.isEmpty()) {
            hugeToggleSubText.setText("Тумблер включён, но список исполнителей справа пуст");
        } else {
            hugeToggleSubText.setText("В блоке (" + artists.size() + "): "
                    + String.join(", ", artists) + "\nНажмите на кнопку, чтобы отключить");
        }

        addOrSaveBtn.setText(editingIndex >= 0 ? "Сохранить" : "+ Добавить");
        if (autostartCheck != null && autostartCheck.isChecked() != config.isAutostartEnabled()) {
            autostartCheck.setChecked(config.isAutostartEnabled());
        }
        skippedCounterView.setText("Отбито треков: " + config.getSkippedCount());
        lastSkippedView.setText(config.getLastSkippedInfo());
        accessWarningBanner.setVisibility(
                MediaWatchListenerService.isNotificationAccessGranted(this) ? View.GONE : View.VISIBLE);

        artistListContainer.removeAllViews();
        if (artists.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Список пуст — добавьте хотя бы одного исполнителя сверху или нажмите «Сброс: MACAN».");
            empty.setTextColor(COLOR_MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            empty.setPadding(dp(8), dp(16), dp(8), dp(16));
            artistListContainer.addView(empty);
            return;
        }

        for (int i = 0; i < artists.size(); i++) {
            final int idx = i;
            final String name = artists.get(i);
            artistListContainer.addView(buildArtistRow(idx, name));
        }
    }

    private View buildArtistRow(final int idx, final String name) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(10), dp(10));

        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setCornerRadius(dp(10));
        boolean beingEdited = (idx == editingIndex);
        rowBg.setColor(beingEdited ? Color.parseColor("#1D2D44") : COLOR_BG);
        rowBg.setStroke(dp(1), beingEdited ? COLOR_ACCENT : COLOR_BORDER);
        row.setBackground(rowBg);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(8);
        row.setLayoutParams(rowLp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(name);
        tvName.setTextColor(COLOR_TEXT);
        tvName.setTypeface(Typeface.DEFAULT_BOLD);
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        textCol.addView(tvName);

        TextView tvNote = new TextView(this);
        boolean isMacan = "macan".equals(ArtistBlockMatcher.normalizeLower(name))
                || "макан".equals(ArtistBlockMatcher.normalizeLower(name));
        tvNote.setText(isMacan
                ? "Ловит: MACAN / Macan / macan / Макан / фиты"
                : "Ловит в любом регистре (соло и фиты)");
        tvNote.setTextColor(COLOR_MUTED);
        tvNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        textCol.addView(tvNote);

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button editBtn = makeSmallButton("Изменить", Color.parseColor("#21262D"));
        editBtn.setOnClickListener(v -> {
            editingIndex = idx;
            artistInput.setText(name);
            artistInput.setSelection(artistInput.getText().length());
            artistInput.requestFocus();
            showKeyboard(artistInput);
            renderConfigState();
        });
        LinearLayout.LayoutParams edLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        edLp.rightMargin = dp(8);
        row.addView(editBtn, edLp);

        Button delBtn = makeSmallButton("✕ Удалить", COLOR_DANGER);
        delBtn.setOnClickListener(v -> {
            if (editingIndex == idx) {
                editingIndex = -1;
                artistInput.setText("");
            } else if (editingIndex > idx) {
                editingIndex--;
            }
            config = config.removeArtistAt(idx);
            PrefsRepo.save(this, config);
            renderConfigState();
            MediaWatchListenerService.triggerImmediateCheck();
        });
        row.addView(delBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        return row;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(COLOR_CARD);
        bg.setStroke(dp(1), COLOR_BORDER);
        card.setBackground(bg);
        return card;
    }

    private Button makeSmallButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COLOR_TEXT);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(9));
        bg.setColor(color);
        b.setBackground(bg);
        return b;
    }

    private void showKeyboard(View target) {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT);
        } catch (Throwable ignored) {
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            View v = getCurrentFocus();
            if (imm != null && v != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Throwable ignored) {
        }
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
