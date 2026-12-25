package com.changan.antimacan;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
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
import com.changan.antimacan.core.UiLayoutAdvisor;
import com.changan.antimacan.core.UiThemeTokens;
import com.changan.antimacan.ui.InstrumentViews;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;

/**
 * Генератор приборной карточки статистики (1080x1350 PNG) для Stories / Telegram без интернета.
 */
public final class StatsCardRenderer {
    private static final int CARD_W = 1080;
    private static final int CARD_H = 1350;

    private StatsCardRenderer() {
    }

    public static void shareStatsCard(Context ctx, AntiMacanConfig cfg) throws Exception {
        Bitmap bmp = render(cfg);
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
        send.putExtra(Intent.EXTRA_TEXT, "Анти-Макан спас мои уши " + cfg.getSkippedCount()
                + " раз. Без интернета, ~50 КБ.");
        send.setClipData(ClipData.newRawUri("Анти-Макан статистика", uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        Intent chooser = Intent.createChooser(send, "Поделиться карточкой итогов");
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ctx.startActivity(chooser);
    }

    public static Bitmap renderPreviewBitmap(AntiMacanConfig cfg) {
        Bitmap full = render(cfg);
        try {
            return Bitmap.createScaledBitmap(full, 540, 675, true);
        } finally {
            full.recycle();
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
        int maxImgH = Math.max(InstrumentViews.dp(activity, 200), (dm.heightPixels * 54) / 100);
        final Bitmap preview = renderPreviewBitmap(cfg);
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

    private static Bitmap render(AntiMacanConfig cfg) {
        Bitmap bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Фон прибора
        c.drawColor(0xFF111214);
        RectF panel = new RectF(56f, 56f, CARD_W - 56f, CARD_H - 56f);
        p.setColor(0xFF1A1C20);
        c.drawRoundRect(panel, 44f, 44f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0xFF2B2E35);
        c.drawRoundRect(panel, 44f, 44f, p);
        p.setStyle(Paint.Style.FILL);

        // Логотип в шапке
        p.setColor(0xFFFF5722);
        c.drawRoundRect(new RectF(116f, 126f, 140f, 174f), 8f, 8f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setColor(0xFFF2F0EB);
        p.setTextSize(48f);
        c.drawText("АНТИ-МАКАН", 164f, 167f, p);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(0xFF9C9993);
        p.setTextSize(26f);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText("ИТОГИ ПОЕЗДОК", CARD_W - 116f, 161f, p);
        p.setTextAlign(Paint.Align.LEFT);

        // Одометр в утопленном OLED-окошке
        RectF well = new RectF(116f, 240f, CARD_W - 116f, 650f);
        p.setColor(0xFF0B0C0E);
        c.drawRoundRect(well, 34f, 34f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(0xFF252830);
        c.drawRoundRect(well, 34f, 34f, p);
        p.setStyle(Paint.Style.FILL);

        // Сигнальная фаска снизу OLED-блока
        p.setColor(0xFFFF5722);
        c.drawRoundRect(new RectF(140f, 636f, CARD_W - 140f, 646f), 5f, 5f, p);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(0xFFFF7A4D);
        p.setTextSize(30f);
        c.drawText("УШИ СПАСЕНЫ", 166f, 318f, p);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(0xFFF2F0EB);
        String bigNum = UiLayoutAdvisor.formatOdometer(cfg.getSkippedCount());
        p.setTextSize(bigNum.length() > 4 ? 140f : 186f);
        c.drawText(bigNum, 160f, 520f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setColor(0xFF9C9993);
        p.setTextSize(32f);
        c.drawText("перехваченных треков автоматически пропущено", 166f, 588f, p);

        // Топ перехватов
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setColor(0xFFF2F0EB);
        p.setTextSize(34f);
        c.drawText("Топ перехватов", 116f, 742f, p);

        List<Map.Entry<String, Integer>> top = cfg.topHits(3);
        float rowY = 782f;
        if (top.isEmpty()) {
            RectF emptyRow = new RectF(116f, rowY, CARD_W - 116f, rowY + 104f);
            p.setColor(0xFF23262C);
            c.drawRoundRect(emptyRow, 22f, 22f, p);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
            p.setColor(0xFF9C9993);
            p.setTextSize(30f);
            c.drawText("Пока тишина — фильтр на дежурстве", 156f, rowY + 62f, p);
        } else {
            int rank = 1;
            for (Map.Entry<String, Integer> entry : top) {
                RectF row = new RectF(116f, rowY, CARD_W - 116f, rowY + 96f);
                p.setColor(0xFF23262C);
                c.drawRoundRect(row, 22f, 22f, p);

                p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
                p.setColor(rank == 1 ? 0xFFFF5722 : 0xFF9C9993);
                p.setTextSize(32f);
                c.drawText("0" + rank, 152f, rowY + 59f, p);

                p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                p.setColor(0xFFF2F0EB);
                p.setTextSize(32f);
                String name = entry.getKey();
                if (name.length() > 26) {
                    name = name.substring(0, 25) + "…";
                }
                c.drawText(name, 224f, rowY + 59f, p);

                p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
                p.setColor(0xFFFF7A4D);
                p.setTextSize(32f);
                p.setTextAlign(Paint.Align.RIGHT);
                c.drawText(entry.getValue() + "×", CARD_W - 154f, rowY + 59f, p);
                p.setTextAlign(Paint.Align.LEFT);

                rowY += 116f;
                rank++;
            }
        }

        // Футер карточки
        p.setColor(0xFF2B2E35);
        c.drawRect(116f, 1148f, CARD_W - 116f, 1151f, p);

        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setColor(0xFFF2F0EB);
        p.setTextSize(26f);
        c.drawText("В БЛОК-ЛИСТЕ: " + cfg.getBlockedArtists().size(), 116f, 1214f, p);

        p.setColor(0xFF9C9993);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText("0 МС · 0 ПРАВ НА ИНТЕРНЕТ", CARD_W - 116f, 1214f, p);
        p.setTextAlign(Paint.Align.LEFT);

        return bmp;
    }
}
