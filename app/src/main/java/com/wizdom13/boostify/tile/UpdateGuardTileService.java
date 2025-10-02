
package com.wizdom13.boostify.tiles;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.wizdom13.boostify.util.PrefsCompat;

public class UpdateGuardTileService extends TileService {

    private static final long TEMP_ALLOW_MS = 15 * 60 * 1000L;

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        SharedPreferences sp = getSharedPreferences(PrefsCompat.PREFS_NAME, MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long until = sp.getLong("block_updates_temp_until", 0L);
        if (now < until) {
            sp.edit().putLong("block_updates_temp_until", 0L).apply();
        } else {
            sp.edit().putLong("block_updates_temp_until", now + 15L*60L*1000L).apply();
        }
        // >>> Make the XML visible to system_server immediately
        PrefsCompat.ensureWorldReadable(getApplicationContext());

        updateTile();
    }

    private void updateTile() {
        Tile t = getQsTile();
        if (t == null) return;
        long now = System.currentTimeMillis();
        long until = getSharedPreferences("boostify_prefs", MODE_PRIVATE).getLong("block_updates_temp_until", 0L);
        boolean allowing = now < until;
        t.setState(allowing ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        t.setLabel(allowing ? "WA Updates: ALLOW 15m" : "WA Updates: BLOCK");
        t.updateTile();
    }
}
