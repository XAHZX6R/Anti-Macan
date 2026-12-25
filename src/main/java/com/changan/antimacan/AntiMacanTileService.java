package com.changan.antimacan;

import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import com.changan.antimacan.core.AntiMacanConfig;

/**
 * Плитка быстрого переключения «Анти-Макан» в шторке Android (Quick Settings Tile).
 */
public final class AntiMacanTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        syncTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        AntiMacanConfig cfg = PrefsRepo.load(this);
        long nowWall = System.currentTimeMillis();
        boolean tempPaused = cfg.isTempTimedPauseActive(nowWall) || cfg.isAllowOneTrackActive();
        AntiMacanConfig next;
        if (!cfg.isEnabled() || tempPaused) {
            next = cfg.withEnabled(true);
        } else {
            next = cfg.withEnabled(false);
        }
        PrefsRepo.save(this, next);
        MediaWatchListenerService.triggerImmediateCheck();
        syncTile();
    }

    private void syncTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        AntiMacanConfig cfg = PrefsRepo.load(this);
        boolean granted = MediaWatchListenerService.isNotificationAccessGranted(this);
        long nowWall = System.currentTimeMillis();
        boolean tempPaused = cfg.isTempTimedPauseActive(nowWall) || cfg.isAllowOneTrackActive();

        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_stat_antimacan));
        tile.setLabel("Анти-Макан");

        String sub;
        int state;
        if (!granted) {
            state = Tile.STATE_INACTIVE;
            sub = "Нужен доступ";
        } else if (!cfg.isEnabled()) {
            state = Tile.STATE_INACTIVE;
            sub = "Пауза";
        } else if (tempPaused) {
            state = Tile.STATE_ACTIVE;
            sub = cfg.isAllowOneTrackActive() ? "1 трек" : "Таймер паузы";
        } else {
            state = Tile.STATE_ACTIVE;
            sub = "Отбито: " + cfg.getSkippedCount();
        }
        tile.setState(state);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(sub);
        }
        tile.updateTile();
    }
}
