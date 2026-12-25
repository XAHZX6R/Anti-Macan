package com.changan.antimacan;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.widget.RemoteViews;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.UiLayoutAdvisor;

/**
 * Компактный приборный виджет 2x1 для главного экрана автомагнитолы и смартфона.
 */
public final class AntiMacanWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_TOGGLE = "com.changan.antimacan.ACTION_WIDGET_TOGGLE";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && ACTION_TOGGLE.equals(intent.getAction())) {
            AntiMacanConfig cfg = PrefsRepo.load(context);
            long nowWall = System.currentTimeMillis();
            boolean tempPaused = cfg.isTempTimedPauseActive(nowWall) || cfg.isAllowOneTrackActive();
            AntiMacanConfig next = (!cfg.isEnabled() || tempPaused)
                    ? cfg.withEnabled(true)
                    : cfg.withEnabled(false);
            PrefsRepo.save(context, next);
            MediaWatchListenerService.triggerImmediateCheck();
        }
    }

    public static void updateWidgets(Context context, AppWidgetManager manager, int[] widgetIds) {
        if (context == null || manager == null || widgetIds == null) {
            return;
        }
        AntiMacanConfig cfg = PrefsRepo.load(context);
        boolean granted = MediaWatchListenerService.isNotificationAccessGranted(context);
        long nowWall = System.currentTimeMillis();
        boolean tempPaused = cfg.isTempTimedPauseActive(nowWall) || cfg.isAllowOneTrackActive();
        boolean active = cfg.isEnabled() && granted && !tempPaused;

        String sub;
        String btnText;
        if (!granted) {
            sub = "НУЖЕН ДОСТУП";
            btnText = "ОТКР";
        } else if (!cfg.isEnabled()) {
            sub = "НА ПАУЗЕ · " + UiLayoutAdvisor.formatOdometer(cfg.getSkippedCount());
            btnText = "ВЫКЛ";
        } else if (cfg.isAllowOneTrackActive()) {
            sub = "1 ТРЕК · " + UiLayoutAdvisor.formatOdometer(cfg.getSkippedCount());
            btnText = "ПАУЗА";
        } else if (tempPaused) {
            int mins = Math.max(1, (cfg.remainingTempPauseSeconds(nowWall) + 59) / 60);
            sub = "ПАУЗА " + mins + " МИН";
            btnText = "ПАУЗА";
        } else {
            sub = "ОТБИТО " + UiLayoutAdvisor.formatOdometer(cfg.getSkippedCount());
            btnText = "ВКЛ";
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                context, 101, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent toggleIntent = new Intent(context, AntiMacanWidgetProvider.class);
        toggleIntent.setAction(ACTION_TOGGLE);
        PendingIntent togglePi = PendingIntent.getBroadcast(
                context, 102, toggleIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        for (int widgetId : widgetIds) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_antimacan);
            rv.setTextViewText(R.id.widget_sub, sub);
            rv.setTextViewText(R.id.widget_toggle_btn, btnText);
            rv.setInt(R.id.widget_toggle_btn, "setBackgroundResource",
                    active ? R.drawable.widget_btn_on : R.drawable.widget_btn_off);
            rv.setTextColor(R.id.widget_toggle_btn,
                    active ? Color.parseColor("#111214") : Color.parseColor("#F2F0EB"));
            rv.setOnClickPendingIntent(R.id.widget_root, openPi);
            rv.setOnClickPendingIntent(R.id.widget_toggle_btn, granted ? togglePi : openPi);
            manager.updateAppWidget(widgetId, rv);
        }
    }
}
