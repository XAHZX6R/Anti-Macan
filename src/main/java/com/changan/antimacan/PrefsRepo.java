package com.changan.antimacan;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;
import com.changan.antimacan.core.AntiMacanConfig;
import java.util.HashMap;
import java.util.Map;

/**
 * Энергонезависимое хранилище состояний «Анти-Макан» в Device-Protected Storage (user_de):
 * - доступно сразу на раннем старте ГУ (LOCKED_BOOT_COMPLETED до разблокировки);
 * - автоматически мигрирует ранее сохранённые настройки из обычного хранилища;
 * - пишет синхронным commit(), чтобы внезапное выключение зажигания не теряло последнее состояние.
 */
public final class PrefsRepo {
    private static final String PREFS_NAME = "anti_macan_prefs";
    private static volatile boolean migratedChecked = false;

    private PrefsRepo() {
    }

    private static Context storageContext(Context ctx) {
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        Context dp = app.createDeviceProtectedStorageContext();
        if (dp == null) {
            return app;
        }
        if (!migratedChecked) {
            try {
                UserManager um = app.getSystemService(UserManager.class);
                if (um != null && um.isUserUnlocked()) {
                    SharedPreferences dpPrefs = dp.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                    if (!dpPrefs.contains(AntiMacanConfig.KEY_INITIALIZED)) {
                        dp.moveSharedPreferencesFrom(app, PREFS_NAME);
                    }
                    migratedChecked = true;
                }
            } catch (Throwable ignored) {
            }
        }
        return dp;
    }

    public static synchronized AntiMacanConfig load(Context ctx) {
        SharedPreferences sp = storageContext(ctx).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Map<String, String> raw = new HashMap<>();
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getValue() != null) {
                raw.put(e.getKey(), String.valueOf(e.getValue()));
            }
        }
        return AntiMacanConfig.fromMap(raw);
    }

    public static synchronized void save(Context ctx, AntiMacanConfig cfg) {
        SharedPreferences sp = storageContext(ctx).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        for (Map.Entry<String, String> e : cfg.toMap().entrySet()) {
            ed.putString(e.getKey(), e.getValue());
        }
        ed.commit();
        SystemSurfacesSync.notifyAll(ctx);
    }
}
