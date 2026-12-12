package com.guard5g;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

public final class GuardTile extends TileService {
    static void requestRefresh(Context context) {
        try {
            TileService.requestListeningState(context, new ComponentName(context, GuardTile.class));
        } catch (RuntimeException error) {
            Log.w("GuardTile", "Could not request tile refresh", error);
        }
    }

    @Override public void onStartListening() {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(GuardService.running ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(getString(GuardService.running ? R.string.tile_monitoring : R.string.tile_off));
        tile.updateTile();
    }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated") // Android 12 and 13 only expose the Intent overload.
    @Override public void onClick() {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 42, open, PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(open);
        }
    }
}
