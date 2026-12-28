package com.changan.antimacan;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.GtLicenseVerifier;
import com.changan.antimacan.core.UiLayoutAdvisor;
import com.changan.antimacan.core.UiThemeTokens;
import com.changan.antimacan.ui.InstrumentViews;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Генератор постерной карточки итогов (1080x1350 PNG) для Stories / Telegram
 * с художественным фоном, водяным знаком «АНТИ-МАКАН» и поддержкой тем/шильдика GT Edition.
 */
public final class StatsCardRenderer {
    private static final int CARD_W = 1080;
    private static final int CARD_H = 1350;
    private static final int COLOR_INK = 0xFFF7F4EE;
    private static final int COLOR_MUTED = 0xFFD4D0C8;

    private static final class CardStyle {
        final int accent;
        final int accentSoft;
        final int accentLight;
        final String topTag;
        final boolean gtActive;

        CardStyle(int accent, int accentSoft, int accentLight, String topTag, boolean gtActive) {
            this.accent = accent;
            this.accentSoft = accentSoft;
            this.accentLight = accentLight;
            this.topTag = topTag;
            this.gtActive = gtActive;
        }

        int withAlpha(int rgbColor, int alpha) {
            return (rgbColor & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
        }
    }

    private StatsCardRenderer() {
    }

    private static CardStyle resolveStyle(Context ctx, AntiMacanConfig cfg) {
        String code = DeviceIdHelper.getDeviceCode(ctx);
        GtLicenseVerifier.VerificationResult vr = GtLicenseVerifier.verifyForDevice(cfg.getGtLicenseKey(), code);
        boolean gt = vr.isValid();
        AntiMacanConfig.GtTheme theme = cfg.effectiveGtTheme(gt);

        int accent = 0xFFFF5722;
        int soft = 0xFFFF7A4D;
        int light = 0xFFFF9E7D;
        if (theme == AntiMacanConfig.GtTheme.CARBON_GOLD) {
            accent = 0xFFFFB300;
            soft = 0xFFFFC947;
            light = 0xFFFFDF8A;
        } else if (theme == AntiMacanConfig.GtTheme.COBALT_SPORT) {
            accent = 0xFF00C2FF;
            soft = 0xFF4CD6FF;
            light = 0xFF9BE7FF;
        } else if (theme == AntiMacanConfig.GtTheme.TUBE_HIFI) {
            accent = 0xFFFF7A2F;
            soft = 0xFFFF9A5A;
            light = 0xFFFFBE91;
        }

        String tag = "ЧИСТЫЙ ЭФИР";
        if (gt) {
            String custom = cfg.getGtCustomBadge();
            if (custom == null || custom.isEmpty()) {
                custom = vr.getBadge();
            }
            tag = (custom != null && !custom.isEmpty()) ? custom.toUpperCase(Locale.ROOT) : "GT EDITION";
        }
        return new CardStyle(accent, soft, light, tag, gt);
    }

    public static void shareStatsCard(Context ctx, AntiMacanConfig cfg) throws Exception {
        Bitmap bmp = render(ctx, cfg);
        File outFile = new File(ShareFileProvider.getShareDir(ctx), ShareFileProvider.STATS_FILE_NAME);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
            fos.flush();
        } finally {
            bmp.recycle();
        }

        Uri uri = ShareFileProvider.buildStatsUri();
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("image/png");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        int skipped = cfg.getSkippedCount();
        String shareText;
        if (skipped > 0) {
            String word = UiLayoutAdvisor.russianCountWord(skipped, "раз", "раза", "раз");
            shareText = "Анти-Макан спас мои уши уже " + skipped + " " + word + "!";
        } else {
            shareText = "В моих колонках включён фильтр «Анти-Макан» — ни одного лишнего трека в эфире.";
        }
        send.putExtra(Intent.EXTRA_TEXT, shareText);
        send.setClipData(ClipData.newRawUri("Анти-Макан статистика", uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        Intent chooser = Intent.createChooser(send, "Поделиться карточкой итогов");
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ctx.startActivity(chooser);
    }

    public static Bitmap renderPreviewBitmap(Context ctx, AntiMacanConfig cfg) {
        CardStyle st = resolveStyle(ctx, cfg);
        Bitmap full = renderWithStyle(ctx, cfg, st);
        Bitmap scaled = null;
        try {
            int pw = 540;
            int ph = 675;
            scaled = Bitmap.createScaledBitmap(full, pw, ph, true);
            Bitmap out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            RectF rect = new RectF(0f, 0f, pw, ph);
            Path clip = new Path();
            clip.addRoundRect(rect, 26f, 26f, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            c.drawBitmap(scaled, 0f, 0f, p);
            c.restore();

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f);
            p.setColor(st.withAlpha(st.accentSoft, 0x55));
            c.drawRoundRect(new RectF(1f, 1f, pw - 1f, ph - 1f), 26f, 26f, p);
            return out;
        } finally {
            if (scaled != null && scaled != full && !scaled.isRecycled()) {
                scaled.recycle();
            }
            if (!full.isRecycled()) {
                full.recycle();
            }
        }
    }

    public static void showShareCardDialog(
            Activity activity,
            AntiMacanConfig cfg,
            UiThemeTokens tokens,
            Runnable onOpenHistory) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = InstrumentViews.dp(activity, 16);
        box.setPadding(pad, pad, pad, pad);
        box.setBackground(InstrumentViews.roundedBox(activity, tokens.panelBg, tokens.panelHighlight, 20, 1));

        LinearLayout head = new LinearLayout(activity);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(activity);
        title.setText("КАРТОЧКА ИТОГОВ");
        title.setTextColor(tokens.textPrimary);
        title.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setLetterSpacing(0.06f);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button closeX = InstrumentViews.makeOutlineButton(activity, tokens, "×");
        closeX.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        closeX.setPadding(InstrumentViews.dp(activity, 10), 0, InstrumentViews.dp(activity, 10), 0);
        closeX.setOnClickListener(v -> dialog.dismiss());
        head.addView(closeX, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, InstrumentViews.dp(activity, 32)));
        box.addView(head);

        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int maxImgH = Math.max(InstrumentViews.dp(activity, 220), (dm.heightPixels * 56) / 100);
        final Bitmap preview = renderPreviewBitmap(activity, cfg);
        final ImageView previewView = new ImageView(activity);
        previewView.setImageBitmap(preview);
        previewView.setAdjustViewBounds(true);
        previewView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewView.setMaxHeight(maxImgH);
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        imgLp.topMargin = InstrumentViews.dp(activity, 12);
        imgLp.bottomMargin = InstrumentViews.dp(activity, 14);
        box.addView(previewView, imgLp);

        Button sendBtn = InstrumentViews.makeAccentButton(activity, tokens, "Отправить в Stories / Telegram");
        sendBtn.setOnClickListener(v -> {
            try {
                shareStatsCard(activity, cfg);
                dialog.dismiss();
            } catch (Throwable t) {
                Toast.makeText(activity, "Не удалось сформировать карточку для отправки", Toast.LENGTH_SHORT).show();
            }
        });
        box.addView(sendBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, InstrumentViews.dp(activity, 46)));

        LinearLayout footerRow = new LinearLayout(activity);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = InstrumentViews.dp(activity, 8);

        if (onOpenHistory != null) {
            Button logBtn = InstrumentViews.makeOutlineButton(
                    activity, tokens, "Журнал (" + cfg.getSkipHistory().size() + ")");
            logBtn.setOnClickListener(v -> {
                dialog.dismiss();
                onOpenHistory.run();
            });
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    0, InstrumentViews.dp(activity, 38), 1f);
            lLp.rightMargin = InstrumentViews.dp(activity, 8);
            footerRow.addView(logBtn, lLp);
        }

        Button closeBtn = InstrumentViews.makeOutlineButton(activity, tokens, "Закрыть");
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        footerRow.addView(closeBtn, new LinearLayout.LayoutParams(
                onOpenHistory != null ? 0 : ViewGroup.LayoutParams.MATCH_PARENT,
                InstrumentViews.dp(activity, 38),
                onOpenHistory != null ? 1f : 0f));
        box.addView(footerRow, fLp);

        dialog.setContentView(box);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int targetW = Math.min(dm.widthPixels - InstrumentViews.dp(activity, 28),
                    InstrumentViews.dp(activity, 430));
            win.setLayout(targetW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.setOnDismissListener(d -> {
            previewView.setImageDrawable(null);
            if (!preview.isRecycled()) {
                preview.recycle();
            }
        });
        dialog.show();
    }

    private static Bitmap render(Context ctx, AntiMacanConfig cfg) {
        return renderWithStyle(ctx, cfg, resolveStyle(ctx, cfg));
    }

    private static Bitmap renderWithStyle(Context ctx, AntiMacanConfig cfg, CardStyle st) {
        Bitmap bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        drawArtworkBackground(c, ctx, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(st.gtActive ? 3f : 2.5f);
        p.setColor(st.gtActive ? st.withAlpha(st.accent, 0x55) : 0x2EFFFFFF);
        c.drawRoundRect(new RectF(28f, 28f, CARD_W - 28f, CARD_H - 28f), 38f, 38f, p);
        p.setStyle(Paint.Style.FILL);

        drawDiagonalWatermark(c, st);
        drawTopHeader(c, p, st);

        if (cfg.getSkippedCount() > 0) {
            drawActiveStatsContent(c, p, cfg, st);
        } else {
            drawReadyShieldContent(c, p, cfg, st);
        }

        drawBottomWatermarkStamp(c, p, cfg.effectiveBlockedArtists(st.gtActive).size(), st);
        return bmp;
    }

    private static void drawArtworkBackground(Canvas c, Context ctx, Paint p) {
        c.drawColor(0xFF0A0B0E);
        boolean drewArt = false;
        if (ctx != null) {
            Bitmap art = null;
            try {
                art = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.share_card_art);
                if (art != null) {
                    Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                    c.drawBitmap(art, null, new Rect(0, 0, CARD_W, CARD_H), bp);
                    drewArt = true;
                }
            } catch (Throwable ignored) {
                drewArt = false;
            } finally {
                if (art != null && !art.isRecycled()) {
                    art.recycle();
                }
            }
        }
        if (!drewArt) {
            p.setShader(new LinearGradient(
                    0f, 0f, CARD_W, CARD_H,
                    new int[] {0xFF12141A, 0xFF1F1614, 0xFF0B0C0F},
                    new float[] {0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, CARD_W, CARD_H, p);
            p.setShader(null);
        }

        p.setShader(new LinearGradient(
                0f, 0f, 0f, CARD_H,
                new int[] {0xCC090A0D, 0x5A090A0D, 0x62090A0D, 0xE8090A0D},
                new float[] {0f, 0.34f, 0.62f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, CARD_W, CARD_H, p);
        p.setShader(null);
    }

    private static void drawDiagonalWatermark(Canvas c, CardStyle st) {
        Paint wm = new Paint(Paint.ANTI_ALIAS_FLAG);
        wm.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        wm.setTextSize(94f);
        wm.setLetterSpacing(0.08f);
        wm.setStyle(Paint.Style.STROKE);
        wm.setStrokeWidth(2.2f);
        wm.setTextAlign(Paint.Align.CENTER);

        c.save();
        c.rotate(-13f, CARD_W / 2f, CARD_H / 2f);
        wm.setColor(st.withAlpha(st.accentSoft, 0x22));
        c.drawText("АНТИ-МАКАН  ·  АНТИ-МАКАН", CARD_W / 2f, 185f, wm);
        wm.setColor(0x18FFFFFF);
        c.drawText("АНТИ-МАКАН  ·  АНТИ-МАКАН", CARD_W / 2f, 690f, wm);
        wm.setColor(st.withAlpha(st.accentSoft, 0x24));
        c.drawText("АНТИ-МАКАН  ·  АНТИ-МАКАН", CARD_W / 2f, 1170f, wm);
        c.restore();
    }

    private static void drawTopHeader(Canvas c, Paint p, CardStyle st) {
        RectF brandPill = new RectF(68f, 70f, 408f, 136f);
        p.setColor(0xC6121419);
        c.drawRoundRect(brandPill, 33f, 33f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(st.withAlpha(st.accent, 0x77));
        c.drawRoundRect(brandPill, 33f, 33f, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(st.withAlpha(st.accent, 0x44));
        c.drawCircle(104f, 103f, 16f, p);
        p.setColor(st.accent);
        c.drawCircle(104f, 103f, 8.5f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setColor(COLOR_INK);
        p.setTextSize(30f);
        p.setLetterSpacing(0.07f);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText("АНТИ-МАКАН", 132f, 113f, p);
        p.setLetterSpacing(0f);

        // Правый бейдж автоматически подстраивается под шильдик GT Edition
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextSize(20f);
        p.setLetterSpacing(0.06f);
        String tagText = ellipsize(st.topTag, 24);
        float maxTagW = 560f;
        float pillW = Math.min(maxTagW, Math.max(250f, p.measureText(tagText) + 56f));
        RectF tagPill = new RectF(CARD_W - 68f - pillW, 70f, CARD_W - 68f, 136f);

        p.setColor(st.gtActive ? st.withAlpha(st.accent, 0x26) : 0xB0121419);
        c.drawRoundRect(tagPill, 33f, 33f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(st.gtActive ? 2.2f : 1.8f);
        p.setColor(st.gtActive ? st.withAlpha(st.accentSoft, 0xAA) : 0x36FFFFFF);
        c.drawRoundRect(tagPill, 33f, 33f, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(st.gtActive ? st.accentLight : 0xFFE6E2DA);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(tagText, tagPill.centerX(), 110f, p);
        p.setLetterSpacing(0f);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private static void drawHeroPanel(Canvas c, Paint p, RectF hero, CardStyle st) {
        p.setShader(new LinearGradient(
                hero.left, hero.top, hero.left, hero.bottom,
                new int[] {0xC8151820, 0xB80E1015},
                new float[] {0f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRoundRect(hero, 36f, 36f, p);
        p.setShader(null);

        p.setShader(new LinearGradient(
                hero.left, hero.top, hero.right, hero.top + 130f,
                new int[] {st.withAlpha(st.accentSoft, 0x24), st.withAlpha(st.accentSoft, 0x00)},
                new float[] {0f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(hero.left + 2f, hero.top + 2f, hero.right - 2f, hero.top + 130f), 34f, 34f, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(st.withAlpha(st.accentSoft, 0x55));
        c.drawRoundRect(hero, 36f, 36f, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void drawActiveStatsContent(Canvas c, Paint p, AntiMacanConfig cfg, CardStyle st) {
        RectF hero = new RectF(68f, 176f, CARD_W - 68f, 646f);
        drawHeroPanel(c, p, hero, st);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(st.accentSoft);
        p.setTextSize(24f);
        p.setLetterSpacing(0.08f);
        c.drawText(st.gtActive ? "GT · ИТОГИ ЗАЩИТЫ ЭФИРА" : "ИТОГИ ЗАЩИТЫ ЭФИРА", hero.left + 52f, hero.top + 74f, p);
        p.setLetterSpacing(0f);

        int count = cfg.getSkippedCount();
        String countStr = String.valueOf(count);
        String countWord = UiLayoutAdvisor.russianCountWord(count, "РАЗ", "РАЗА", "РАЗ");

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setColor(COLOR_INK);
        p.setTextSize(countStr.length() >= 4 ? 152f : 196f);
        p.setShadowLayer(26f, 0f, 6f, st.withAlpha(st.accent, 0x66));
        float numX = hero.left + 48f;
        float numY = hero.top + 286f;
        c.drawText(countStr, numX, numY, p);
        float numWidth = p.measureText(countStr);
        p.clearShadowLayer();

        float labelX = numX + numWidth + 28f;
        if (labelX < hero.right - 220f) {
            RectF wordPill = new RectF(labelX, hero.top + 150f, labelX + 122f, hero.top + 206f);
            p.setColor(st.withAlpha(st.accent, 0x33));
            c.drawRoundRect(wordPill, 16f, 16f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f);
            p.setColor(st.withAlpha(st.accentSoft, 0x99));
            c.drawRoundRect(wordPill, 16f, 16f, p);
            p.setStyle(Paint.Style.FILL);

            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setColor(st.accentLight);
            p.setTextSize(26f);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(countWord, wordPill.centerX(), wordPill.top + 37f, p);
            p.setTextAlign(Paint.Align.LEFT);

            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setColor(COLOR_INK);
            p.setTextSize(42f);
            c.drawText("СПАСЕНЫ", labelX, hero.top + 258f, p);
            c.drawText("УШИ", labelX, hero.top + 302f, p);
        }

        p.setColor(st.accent);
        c.drawRoundRect(new RectF(hero.left + 52f, hero.top + 344f, hero.left + 166f, hero.top + 351f), 4f, 4f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setColor(COLOR_MUTED);
        p.setTextSize(29f);
        c.drawText("Ни одного случайного трека из чёрного", hero.left + 52f, hero.top + 398f, p);
        c.drawText("списка не прозвучало в колонках.", hero.left + 52f, hero.top + 436f, p);

        drawSectionEyebrow(c, p, "НЕ ПРОРВАЛИСЬ В КОЛОНКИ", 68f, 676f, st);

        List<Map.Entry<String, Integer>> top = cfg.topHits(3);
        float rowY = 732f;
        int drawn = 0;
        for (Map.Entry<String, Integer> entry : top) {
            boolean isFirst = drawn == 0;
            RectF row = new RectF(68f, rowY, CARD_W - 68f, rowY + 104f);
            drawGlassRow(c, p, row, isFirst, st);

            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            p.setColor(isFirst ? st.accent : 0xFFB8B4AC);
            p.setTextSize(30f);
            c.drawText("#" + (drawn + 1), row.left + 38f, row.top + 63f, p);

            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setColor(COLOR_INK);
            p.setTextSize(34f);
            c.drawText(ellipsize(entry.getKey(), 22), row.left + 106f, row.top + 64f, p);

            drawRightBadge(c, p, row, entry.getValue() + "×", isFirst, st);

            rowY += 120f;
            drawn++;
        }

        if (drawn < 3) {
            RectF summary = new RectF(68f, rowY, CARD_W - 68f, rowY + 104f);
            drawGlassRow(c, p, summary, false, st);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setColor(COLOR_INK);
            p.setTextSize(28f);
            c.drawText("На страже против: " + ellipsize(joinTopArtists(cfg.effectiveBlockedArtists(st.gtActive), 3), 25),
                    summary.left + 38f, summary.top + 61f, p);
            drawRightBadge(c, p, summary, "БЛОК", false, st);
        }
    }

    private static void drawReadyShieldContent(Canvas c, Paint p, AntiMacanConfig cfg, CardStyle st) {
        RectF hero = new RectF(68f, 176f, CARD_W - 68f, 636f);
        drawHeroPanel(c, p, hero, st);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(st.accentSoft);
        p.setTextSize(24f);
        p.setLetterSpacing(0.08f);
        c.drawText(st.gtActive ? "GT · ФЕЙСКОНТРОЛЬ ВКЛЮЧЁН" : "ФЕЙСКОНТРОЛЬ КОЛОНОК ВКЛЮЧЁН",
                hero.left + 52f, hero.top + 76f, p);
        p.setLetterSpacing(0f);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setColor(COLOR_INK);
        p.setTextSize(92f);
        c.drawText("МОИ УШИ", hero.left + 48f, hero.top + 194f, p);

        p.setColor(st.accent);
        p.setShadowLayer(24f, 0f, 4f, st.withAlpha(st.accent, 0x55));
        c.drawText("ПОД ЗАЩИТОЙ", hero.left + 48f, hero.top + 288f, p);
        p.clearShadowLayer();

        p.setColor(st.accent);
        c.drawRoundRect(new RectF(hero.left + 52f, hero.top + 324f, hero.left + 166f, hero.top + 331f), 4f, 4f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setColor(COLOR_MUTED);
        p.setTextSize(29f);
        c.drawText("Нежелательные артисты и совместные фиты", hero.left + 52f, hero.top + 378f, p);
        c.drawText("переключаются раньше первой ноты.", hero.left + 52f, hero.top + 416f, p);

        drawSectionEyebrow(c, p, "В ЧЁРНОМ СПИСКЕ ЭФИРА", 68f, 668f, st);

        List<String> artists = cfg.effectiveBlockedArtists(st.gtActive);
        float rowY = 724f;
        int rowsDrawn = 0;

        if (artists.isEmpty()) {
            RectF row = new RectF(68f, rowY, CARD_W - 68f, rowY + 104f);
            drawGlassRow(c, p, row, true, st);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setColor(COLOR_INK);
            p.setTextSize(30f);
            c.drawText("Добавьте первого артиста в фильтр", row.left + 38f, row.top + 62f, p);
            drawRightBadge(c, p, row, "ГОТОВ", true, st);
            rowY += 120f;
            rowsDrawn++;
        } else {
            for (int i = 0; i < Math.min(3, artists.size()); i++) {
                RectF row = new RectF(68f, rowY, CARD_W - 68f, rowY + 104f);
                drawGlassRow(c, p, row, i == 0, st);
                p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
                p.setColor(i == 0 ? st.accent : 0xFFB8B4AC);
                p.setTextSize(28f);
                c.drawText("0" + (i + 1), row.left + 38f, row.top + 62f, p);

                p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                p.setColor(COLOR_INK);
                p.setTextSize(34f);
                c.drawText(ellipsize(artists.get(i), 22), row.left + 104f, row.top + 64f, p);

                drawRightBadge(c, p, row, "БЛОК", true, st);
                rowY += 120f;
                rowsDrawn++;
            }
        }

        if (rowsDrawn < 3) {
            RectF featRow = new RectF(68f, rowY, CARD_W - 68f, rowY + 104f);
            drawGlassRow(c, p, featRow, false, st);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setColor(COLOR_INK);
            p.setTextSize(28f);
            c.drawText("Сольные треки, гостевые куплеты и feat.", featRow.left + 38f, featRow.top + 62f, p);
            drawRightBadge(c, p, featRow, "АКТИВНО", false, st);
            rowY += 120f;
            rowsDrawn++;
        }

        if (rowsDrawn < 3) {
            RectF srcRow = new RectF(68f, rowY, CARD_W - 68f, rowY + 104f);
            drawGlassRow(c, p, srcRow, false, st);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setColor(COLOR_INK);
            p.setTextSize(28f);
            c.drawText("Авто, смартфон и Android TV", srcRow.left + 38f, srcRow.top + 62f, p);
            drawRightBadge(c, p, srcRow, "24/7", false, st);
        }
    }

    private static void drawSectionEyebrow(Canvas c, Paint p, String text, float left, float top, CardStyle st) {
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextSize(22f);
        p.setLetterSpacing(0.08f);
        float textW = p.measureText(text);
        RectF pill = new RectF(left, top, left + textW + 38f, top + 40f);
        p.setColor(0xD00D0F14);
        c.drawRoundRect(pill, 12f, 12f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f);
        p.setColor(st.withAlpha(st.accentSoft, 0x44));
        c.drawRoundRect(pill, 12f, 12f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(st.accentLight);
        c.drawText(text, left + 19f, top + 28f, p);
        p.setLetterSpacing(0f);
    }

    private static void drawGlassRow(Canvas c, Paint p, RectF row, boolean accent, CardStyle st) {
        p.setColor(accent ? 0xCE18191F : 0xB814171D);
        c.drawRoundRect(row, 26f, 26f, p);

        if (accent) {
            p.setColor(st.accent);
            c.drawRoundRect(new RectF(row.left + 10f, row.top + 22f, row.left + 18f, row.bottom - 22f), 4f, 4f, p);
        }

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(accent ? 2.2f : 1.6f);
        p.setColor(accent ? st.withAlpha(st.accent, 0x88) : 0x33FFFFFF);
        c.drawRoundRect(row, 26f, 26f, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void drawRightBadge(Canvas c, Paint p, RectF row, String label, boolean accent, CardStyle st) {
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextSize(22f);
        float textW = p.measureText(label);
        float pillW = Math.max(96f, textW + 40f);
        RectF pill = new RectF(row.right - 30f - pillW, row.top + 26f, row.right - 30f, row.bottom - 26f);

        p.setColor(accent ? st.withAlpha(st.accent, 0x2E) : 0x20FFFFFF);
        c.drawRoundRect(pill, 16f, 16f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(accent ? st.withAlpha(st.accentSoft, 0xAA) : 0x44FFFFFF);
        c.drawRoundRect(pill, 16f, 16f, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(accent ? st.accentLight : 0xFFE6E2DA);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(label, pill.centerX(), pill.top + 34f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private static void drawBottomWatermarkStamp(Canvas c, Paint p, int blockedCount, CardStyle st) {
        p.setShader(new LinearGradient(
                100f, 1172f, CARD_W - 100f, 1172f,
                new int[] {st.withAlpha(st.accent, 0x00), st.withAlpha(st.accent, 0xAA), st.withAlpha(st.accent, 0x00)},
                new float[] {0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
        p.setStrokeWidth(2.5f);
        c.drawLine(100f, 1172f, CARD_W - 100f, 1172f, p);
        p.setShader(null);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setTextSize(38f);
        p.setLetterSpacing(0.14f);
        String markText = "АНТИ-МАКАН";
        float textW = p.measureText(markText);
        float iconW = 36f;
        float gap = 18f;
        float startX = (CARD_W - (iconW + gap + textW)) / 2f;

        p.setColor(st.accent);
        c.drawRoundRect(new RectF(startX, 1216f, startX + 8f, 1236f), 4f, 4f, p);
        c.drawRoundRect(new RectF(startX + 14f, 1204f, startX + 22f, 1236f), 4f, 4f, p);
        c.drawRoundRect(new RectF(startX + 28f, 1211f, startX + 36f, 1236f), 4f, 4f, p);

        p.setColor(0xEBFFF6F2);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText(markText, startX + iconW + gap, 1234f, p);
        p.setLetterSpacing(0f);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(st.withAlpha(st.accentLight, 0xCC));
        p.setTextSize(21f);
        p.setLetterSpacing(0.08f);
        p.setTextAlign(Paint.Align.CENTER);
        String footerLine = (st.gtActive ? "GT EDITION  ·  " : "ФИЛЬТР ЧИСТОГО ЭФИРА  ·  ")
                + "ЧЁРНЫЙ СПИСОК: " + blockedCount;
        c.drawText(footerLine, CARD_W / 2f, 1276f, p);
        p.setLetterSpacing(0f);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private static String joinTopArtists(List<String> artists, int max) {
        if (artists == null || artists.isEmpty()) {
            return "не задан";
        }
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(max, artists.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(artists.get(i));
        }
        if (artists.size() > limit) {
            sb.append(" +").append(artists.size() - limit);
        }
        return sb.toString();
    }

    private static String ellipsize(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        String trimmed = s.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, Math.max(1, maxLen - 1)).trim() + "…";
    }
}
