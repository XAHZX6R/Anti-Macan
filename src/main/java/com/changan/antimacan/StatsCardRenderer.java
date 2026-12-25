package com.changan.antimacan;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.UiLayoutAdvisor;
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
