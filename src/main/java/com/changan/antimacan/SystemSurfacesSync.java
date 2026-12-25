package com.changan.antimacan;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.service.quicksettings.TileService;

/**
 * Единая точка синхронизации виджета рабочего стола и плитки в шторке Android.
 */
public final class SystemSurfacesSync {
    private SystemSurfacesSync() {
    }

    public static void notifyAll(Context ctx) {
        if (ctx == null) {
            return;
        }
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        try {
            AppWidgetManager awm = AppWidgetManager.getInstance(app);
            if (awm != null) {
                int[] ids = awm.getAppWidgetIds(new ComponentName(app, AntiMacanWidgetProvider.class));
                if (ids != null && ids.length > 0) {
                    AntiMacanWidgetProvider.updateWidgets(app, awm, ids);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            TileService.requestListeningState(app, new ComponentName(app, AntiMacanTileService.class));
        } catch (Throwable ignored) {
        }
    }
}
