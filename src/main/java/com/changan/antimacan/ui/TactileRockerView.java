package com.changan.antimacan.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.UiThemeTokens;

/**
 * Тактильная аппаратная клавиша-рокер в стиле Braun / Teenage Engineering:
 * - утопленная шахта, физическая фаска хода (5dp -> 2dp при нажатии);
 * - встроенная светодиодная капсула (LED) и бейдж статуса;
 * - три тактильные риски-насечки внизу клавиши;
 * - уважает отключение системных анимаций (ValueAnimator.areAnimatorsEnabled());
 * - полная поддержка фокуса с кнопок руля / шайбы ГУ (DPAD_CENTER / ENTER / SPACE).
 */
public final class TactileRockerView extends View {
    private static final PathInterpolator EASE_OUT = new PathInterpolator(0.23f, 1f, 0.32f, 1f);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF wellRect = new RectF();
    private final RectF lipRect = new RectF();
    private final RectF faceRect = new RectF();
    private final RectF ledRect = new RectF();
    private final RectF focusRect = new RectF();
    private final RectF badgeRect = new RectF();
    private final RectF grooveRect = new RectF();

    private UiThemeTokens tokens = UiThemeTokens.dark();
    private AntiMacanConfig.RockerStyle rockerStyle = AntiMacanConfig.RockerStyle.CLASSIC;
    private boolean filterOn = true;
    private boolean accessGranted = true;
    private boolean compact = false;
    private String headline = "ФИЛЬТР ВКЛЮЧЁН";
    private String subtitle = "Нажмите для паузы";
    private String statusBadge = "НА ДЕЖУРСТВЕ";

    private float pressProgress = 0f;
    private ValueAnimator pressAnimator = null;

    public TactileRockerView(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);
        setFocusableInTouchMode(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        updateContentDescription();
    }

    public void setTheme(UiThemeTokens newTokens) {
        this.tokens = newTokens != null ? newTokens : UiThemeTokens.dark();
        invalidate();
    }

    public void setRockerStyle(AntiMacanConfig.RockerStyle style) {
        this.rockerStyle = style != null ? style : AntiMacanConfig.RockerStyle.CLASSIC;
        invalidate();
    }

    public void setCompact(boolean compact) {
        this.compact = compact;
        invalidate();
    }

    public void setState(
            boolean filterOn,
            boolean accessGranted,
            String headline,
            String subtitle,
            String statusBadge) {
        this.filterOn = filterOn;
        this.accessGranted = accessGranted;
        this.headline = headline != null ? headline : "";
        this.subtitle = subtitle != null ? subtitle : "";
        this.statusBadge = statusBadge != null ? statusBadge : "";
        updateContentDescription();
        invalidate();
    }

    private void updateContentDescription() {
        String state = filterOn
                ? (accessGranted ? "включён" : "включён, требуется доступ к медиасессиям")
                : "выключен";
        setContentDescription("Фильтр исполнителей " + state + ". " + subtitle);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    private void animatePress(float target, long durationMs) {
        if (pressAnimator != null) {
            pressAnimator.cancel();
            pressAnimator = null;
        }
        if (!ValueAnimator.areAnimatorsEnabled() || Math.abs(pressProgress - target) < 0.001f) {
            pressProgress = target;
            setScaleX(1f - 0.015f * target);
            setScaleY(1f - 0.015f * target);
            invalidate();
            return;
        }
        pressAnimator = ValueAnimator.ofFloat(pressProgress, target);
        pressAnimator.setDuration(durationMs);
        pressAnimator.setInterpolator(EASE_OUT);
        pressAnimator.addUpdateListener(anim -> {
            float val = (Float) anim.getAnimatedValue();
            pressProgress = val;
            setScaleX(1f - 0.015f * val);
            setScaleY(1f - 0.015f * val);
            invalidate();
        });
        pressAnimator.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            animatePress(1f, 90L);
            return super.onTouchEvent(event);
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            animatePress(0f, 150L);
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        return super.performClick();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_SPACE) {
            if (event.getRepeatCount() == 0) {
                animatePress(1f, 90L);
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_SPACE) {
            animatePress(0f, 150L);
            performClick();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pressAnimator != null) {
            pressAnimator.cancel();
            pressAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float pad = dp(4f);
        float wellRadius = dp(24f);
        float faceRadius = dp(20f);
        float maxTravel = dp(6f);
        float currentLip = dp(6f) - dp(3.5f) * pressProgress;
        float topOffset = dp(3.5f) * pressProgress;

        // 1. Утопленная шахта клавиши
        wellRect.set(pad, pad, w - pad, h - pad);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(tokens.rockerWellBg);
        canvas.drawRoundRect(wellRect, wellRadius, wellRadius, paint);

        // 2. Видимое 10-foot кольцо фокуса для кнопок руля, шайбы ГУ и пульта ТВ
        if (isFocused()) {
            focusRect.set(pad - dp(1.5f), pad - dp(1.5f), w - pad + dp(1.5f), h - pad + dp(1.5f));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3.2f));
            paint.setColor(tokens.signalActive);
            canvas.drawRoundRect(focusRect, wellRadius + dp(1.5f), wellRadius + dp(1.5f), paint);
        }

        float innerInset = dp(5f);
        float faceLeft = wellRect.left + innerInset;
        float faceRight = wellRect.right - innerInset;
        float faceTop = wellRect.top + innerInset + topOffset;
        float faceBottom = wellRect.bottom - innerInset - currentLip;

        // 3. Физическая нижняя грань / сигнальная фаска клавиши
        int lipColor = filterOn
                ? (accessGranted ? tokens.rockerLipOn : tokens.amberWarn)
                : tokens.rockerLipOff;
        lipRect.set(faceLeft, faceTop + maxTravel * 0.5f, faceRight, wellRect.bottom - innerInset);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(lipColor);
        canvas.drawRoundRect(lipRect, faceRadius, faceRadius, paint);

        // 4. Лицевая матовая поверхность клавиши
        faceRect.set(faceLeft, faceTop, faceRight, faceBottom);
        paint.setColor(filterOn ? tokens.rockerFaceOn : tokens.rockerFaceOff);
        canvas.drawRoundRect(faceRect, faceRadius, faceRadius, paint);

        // Текстура кованого карбона для стиля CARBON_GT
        if (rockerStyle == AntiMacanConfig.RockerStyle.CARBON_GT) {
            canvas.save();
            android.graphics.Path clip = new android.graphics.Path();
            clip.addRoundRect(faceRect, faceRadius, faceRadius, android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.2f));
            paint.setColor(filterOn ? 0x14FFFFFF : 0x0EFFFFFF);
            float step = dp(11f);
            float span = faceRect.height();
            for (float x = faceRect.left - span; x < faceRect.right + span; x += step) {
                canvas.drawLine(x, faceRect.bottom, x + span, faceRect.top, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            canvas.restore();
        }

        // Тонкая верхняя грань-блик
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(rockerStyle == AntiMacanConfig.RockerStyle.CARBON_GT ? 1.5f : 1f));
        paint.setColor(rockerStyle == AntiMacanConfig.RockerStyle.CARBON_GT && filterOn
                ? ((tokens.signalActive & 0x00FFFFFF) | 0x66000000)
                : (filterOn ? 0x26FFFFFF : (tokens.dark ? 0x18FFFFFF : 0x38FFFFFF)));
        canvas.drawRoundRect(
                faceRect.left + dp(0.5f),
                faceRect.top + dp(0.5f),
                faceRect.right - dp(0.5f),
                faceRect.bottom - dp(0.5f),
                faceRadius - dp(0.5f),
                faceRadius - dp(0.5f),
                paint);

        // 5. Верхняя строка клавиши: физическая LED-капсула + бейдж статуса
        float contentPadX = dp(compact ? 18f : 22f);
        float ledTop = faceRect.top + dp(compact ? 16f : 20f);
        float ledW = dp(compact ? 30f : 38f);
        float ledH = dp(10f);
        ledRect.set(faceRect.left + contentPadX, ledTop, faceRect.left + contentPadX + ledW, ledTop + ledH);
        paint.setStyle(Paint.Style.FILL);
        int ledColor;
        if (!filterOn) {
            ledColor = tokens.dark ? 0xFF3E424A : 0xFFB0ACA2;
        } else if (!accessGranted) {
            ledColor = tokens.amberWarn;
        } else {
            ledColor = tokens.signalActive;
        }
        paint.setColor(ledColor);
        canvas.drawRoundRect(ledRect, ledH / 2f, ledH / 2f, paint);

        if (rockerStyle == AntiMacanConfig.RockerStyle.CARBON_GT) {
            RectF led2 = new RectF(ledRect.right + dp(6f), ledTop, ledRect.right + dp(20f), ledTop + ledH);
            paint.setColor(filterOn ? ((ledColor & 0x00FFFFFF) | 0x77000000) : 0x22FFFFFF);
            canvas.drawRoundRect(led2, ledH / 2f, ledH / 2f, paint);

            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            textPaint.setTextSize(sp(9.5f));
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(filterOn ? tokens.signalActive : tokens.rockerSubOff);
            Paint.FontMetrics gtfm = textPaint.getFontMetrics();
            canvas.drawText("GT", led2.right + dp(7f), ledRect.centerY() - (gtfm.ascent + gtfm.descent) / 2f, textPaint);
        }

        // Бейдж статуса справа от LED
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(sp(compact ? 10.5f : 11.5f));
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setLetterSpacing(0.08f);
        float badgeTextW = textPaint.measureText(statusBadge);
        float badgePadX = dp(10f);
        float badgeH = dp(24f);
        float badgeLeft = faceRect.right - contentPadX - badgeTextW - badgePadX * 2f;
        float badgeTop = ledTop - (badgeH - ledH) / 2f;
        badgeRect.set(badgeLeft, badgeTop, badgeLeft + badgeTextW + badgePadX * 2f, badgeTop + badgeH);
        paint.setColor(filterOn ? 0x24FFFFFF : (tokens.dark ? 0x16FFFFFF : 0x14000000));
        canvas.drawRoundRect(badgeRect, dp(6f), dp(6f), paint);

        Paint.FontMetrics bfm = textPaint.getFontMetrics();
        float badgeBaseline = badgeRect.centerY() - (bfm.ascent + bfm.descent) / 2f;
        textPaint.setColor(filterOn ? (accessGranted ? tokens.signalActive : tokens.amberWarn) : tokens.rockerSubOff);
        canvas.drawText(statusBadge, badgeRect.left + badgePadX, badgeBaseline, textPaint);

        // 6. Крупный заголовок состояния
        textPaint.setLetterSpacing(-0.02f);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        float headlineSize = sp(compact ? 27f : 38f);
        float maxTextW = faceRect.width() - contentPadX * 2f;
        textPaint.setTextSize(headlineSize);
        while (textPaint.measureText(headline) > maxTextW && headlineSize > sp(20f)) {
            headlineSize -= sp(1f);
            textPaint.setTextSize(headlineSize);
        }
        textPaint.setColor(filterOn ? tokens.rockerTextOn : tokens.rockerTextOff);
        textPaint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics hfm = textPaint.getFontMetrics();
        float centerY = faceRect.centerY() - dp(compact ? 8f : 12f);
        float headlineBaseline = centerY - (hfm.ascent + hfm.descent) / 2f;
        canvas.drawText(headline, faceRect.centerX(), headlineBaseline, textPaint);

        // 7. Спокойный подзаголовок (с явным зазором от заголовка)
        textPaint.setLetterSpacing(0f);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        float subSize = sp(compact ? 13f : 15f);
        textPaint.setTextSize(subSize);
        Paint.FontMetrics sfm = textPaint.getFontMetrics();
        String fittedSub = ellipsizeToWidth(subtitle, textPaint, maxTextW);
        textPaint.setColor(filterOn ? tokens.rockerSubOn : tokens.rockerSubOff);
        float subBaseline = headlineBaseline + hfm.descent - sfm.ascent + dp(compact ? 8f : 11f);
        canvas.drawText(fittedSub, faceRect.centerX(), subBaseline, textPaint);

        // 8. Нижний приборный элемент: 3 риски (CLASSIC/CARBON_GT) или шкала студийного VU-метра (VU_METER)
        if (rockerStyle == AntiMacanConfig.RockerStyle.VU_METER) {
            drawVuMeterScale(canvas, faceRect, contentPadX, compact);
        } else {
            float grooveW = dp(38f);
            float grooveH = dp(2.2f);
            float grooveGap = dp(5f);
            float grooveTop = faceRect.bottom - dp(compact ? 22f : 26f);
            paint.setColor(filterOn ? 0x29FFFFFF : (tokens.dark ? 0x1FFFFFFF : 0x24000000));
            for (int i = 0; i < 3; i++) {
                float gy = grooveTop + i * grooveGap;
                grooveRect.set(
                        faceRect.centerX() - grooveW / 2f,
                        gy,
                        faceRect.centerX() + grooveW / 2f,
                        gy + grooveH);
                canvas.drawRoundRect(grooveRect, grooveH / 2f, grooveH / 2f, paint);
            }
        }
    }

    private void drawVuMeterScale(Canvas canvas, RectF faceRect, float contentPadX, boolean compact) {
        float scaleW = Math.min(dp(compact ? 200f : 260f), faceRect.width() - contentPadX * 2f);
        float left = faceRect.centerX() - scaleW / 2f;
        float right = left + scaleW;
        float y = faceRect.bottom - dp(compact ? 18f : 22f);
        String[] ticks = {"-20", "-10", "-3", "0", "+3"};
        int segCount = 18;
        float segGap = dp(3f);
        float segW = (scaleW - segGap * (segCount - 1)) / segCount;
        float segH = dp(4.5f);
        int litCount = !filterOn ? 2 : (accessGranted ? 14 : 9);

        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < segCount; i++) {
            float sx = left + i * (segW + segGap);
            int c;
            if (i < litCount) {
                c = i >= 15 ? 0xFFFF3D00 : (i >= 11 ? tokens.signalActive : 0xFFD9D5CC);
            } else {
                c = 0x22FFFFFF;
            }
            paint.setColor(c);
            canvas.drawRoundRect(sx, y - segH, sx + segW, y, dp(1.5f), dp(1.5f), paint);
        }

        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(sp(8.5f));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setLetterSpacing(0.02f);
        textPaint.setColor(filterOn ? 0xAAFFFFFF : 0x66FFFFFF);
        for (int i = 0; i < ticks.length; i++) {
            float tx = left + (scaleW * i) / (ticks.length - 1);
            canvas.drawText(ticks[i], tx, y - segH - dp(4f), textPaint);
        }
        textPaint.setLetterSpacing(0f);
        textPaint.setTextAlign(Paint.Align.LEFT);
    }

    private static String ellipsizeToWidth(String text, Paint p, float maxWidth) {
        if (text == null || text.isEmpty() || p.measureText(text) <= maxWidth) {
            return text == null ? "" : text;
        }
        String suffix = "…";
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (p.measureText(text.substring(0, mid) + suffix) <= maxWidth) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo).trim() + suffix;
    }
}
