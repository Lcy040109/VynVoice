package com.vynvoice.app.service;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import com.vynvoice.app.QuickTriggerActivity;
import com.vynvoice.app.core.Prefs;
import com.vynvoice.app.engine.AiTargetCatalog;

public class VoiceTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        Tile t = getQsTile();
        if (t != null) {
            t.setState(Tile.STATE_ACTIVE);
            t.setLabel(AiTargetCatalog.shortName(Prefs.getInterceptReplaceTarget(this)));
            t.updateTile();
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        Intent it = new Intent(this, QuickTriggerActivity.class);
        it.setAction(QuickTriggerActivity.ACTION_TRIGGER_TARGET);
        it.putExtra(QuickTriggerActivity.EXTRA_TARGET_ID, Prefs.getInterceptReplaceTarget(this));
        it.putExtra("from_tile", true);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pi = PendingIntent.getActivity(
                    this, 101, it,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapse(it);
        }
    }
}
