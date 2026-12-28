package com.changan.antimacan.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import com.changan.antimacan.core.UiThemeTokens;

/**
 * Общие приборные примитивы стиля 1A (Braun / Teenage Engineering) для MainActivity и SettingsActivity.
 */
public final class InstrumentViews {
    private InstrumentViews() {
    }

    public static int dp(Context ctx, float v) {
        return Math.round(dpF(ctx, v));
    }

    public static float dpF(Context ctx, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }

    public static GradientDrawable roundedBox(Context ctx, int fill, int stroke, float radiusDp, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dpF(ctx, radiusDp));
        d.setColor(fill);
        if (strokeDp > 0) {
            d.setStroke(Math.max(1, dp(ctx, strokeDp)), stroke);
        }
        return d;
    }

    public static RippleDrawable rippleBox(
            Context ctx, UiThemeTokens tokens, int fill, int stroke, float radiusDp, float strokeDp) {
        boolean isAccentFill = fill == tokens.signalActive;
        int focusStroke = isAccentFill ? 0xFFFFFFFF : tokens.signalActive;
        float focusStrokeDp = Math.max(2.5f, strokeDp);

        StateListDrawable states = new StateListDrawable();
        states.addState(
                new int[] {android.R.attr.state_focused},
                roundedBox(ctx, fill, focusStroke, radiusDp, focusStrokeDp));
        states.addState(
                new int[] {},
                roundedBox(ctx, fill, stroke, radiusDp, strokeDp));

        int rippleColor = tokens.dark ? 0x29FFFFFF : 0x1F000000;
        return new RippleDrawable(
                ColorStateList.valueOf(rippleColor),
                states,
                roundedBox(ctx, Color.WHITE, 0, radiusDp, 0));
    }

    public static LinearLayout makePanel(Context ctx, UiThemeTokens tokens) {
        LinearLayout panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14));
        panel.setBackground(roundedBox(ctx, tokens.panelBg, tokens.panelHighlight, 18, 1));
        return panel;
    }

    public static Button makeAccentButton(Context ctx, UiThemeTokens tokens, String label) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(tokens.onSignalText);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0);
        b.setStateListAnimator(null);
        b.setBackground(rippleBox(ctx, tokens, tokens.signalActive, tokens.signalActive, 10, 0));
        return b;
    }

    public static Button makeOutlineButton(Context ctx, UiThemeTokens tokens, String label) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(tokens.textPrimary);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0);
        b.setStateListAnimator(null);
        b.setBackground(rippleBox(ctx, tokens, tokens.subtleBtnBg, tokens.subtleBtnBorder, 8, 1));
        return b;
    }

    @SuppressWarnings("deprecation")
    public static void applySystemBarAppearance(Activity activity, UiThemeTokens t) {
        try {
            Window w = activity.getWindow();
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
}
