package com.changan.antimacan;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.provider.Settings;
import com.changan.antimacan.core.GtLicenseVerifier;
import com.changan.antimacan.core.UiLayoutAdvisor;

/**
 * Вспомогательные системные проверки устройства:
 * - локальный неперсональный код AM-XXXX-XXXX для оффлайн-ключей GT Edition;
 * - определение режима телевизора (Android TV / Google TV / Яндекс ТВ / Салют ТВ).
 */
public final class DeviceIdHelper {
    private DeviceIdHelper() {
    }

    public static String getDeviceCode(Context ctx) {
        if (ctx == null) {
            return GtLicenseVerifier.computeDeviceCode("unknown");
        }
        String raw = "";
        try {
            String id = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ANDROID_ID);
            if (id != null) {
                raw = id;
            }
        } catch (Throwable ignored) {
        }
        return GtLicenseVerifier.computeDeviceCode(raw);
    }

    public static boolean isTelevision(Context ctx) {
        if (ctx == null) {
            return false;
        }
        Configuration cfg = ctx.getResources().getConfiguration();
        boolean tvUi = (cfg.uiMode & Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION;
        boolean leanback = false;
        try {
            PackageManager pm = ctx.getPackageManager();
            if (pm != null) {
                leanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK);
            }
        } catch (Throwable ignored) {
        }
        return UiLayoutAdvisor.isTelevision(tvUi, leanback);
    }
}
