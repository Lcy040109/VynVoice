package com.gvoice.air;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.gvoice.air.core.Prefs;
import com.gvoice.air.engine.GoogleTriggerEngine;

public class QuickTriggerActivity extends Activity {
    public static final String ACTION_TRIGGER_VOICE = "com.gvoice.air.ACTION_TRIGGER_VOICE";
    public static final String ACTION_TRIGGER_CTS = "com.gvoice.air.ACTION_TRIGGER_CTS";
    public static final String ACTION_TRIGGER_TARGET = "com.gvoice.air.ACTION_TRIGGER_TARGET";
    public static final String EXTRA_TARGET_ID = "target_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String action = getIntent() != null ? getIntent().getAction() : ACTION_TRIGGER_VOICE;
        boolean fromTile = getIntent() != null && getIntent().getBooleanExtra("from_tile", false);
        String targetId;
        if (ACTION_TRIGGER_CTS.equals(action)) {
            targetId = Prefs.TARGET_CTS;
        } else if (ACTION_TRIGGER_TARGET.equals(action)) {
            targetId = getIntent().getStringExtra(EXTRA_TARGET_ID);
            if (targetId == null || targetId.isEmpty()) targetId = Prefs.getInterceptReplaceTarget(this);
        } else {
            targetId = Prefs.getInterceptReplaceTarget(this);
        }
        final String finalTargetId = targetId;
        final String src = fromTile ? "快捷磁贴" : "快捷入口";

        long delayMs = fromTile ? 240L : 40L;
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            GoogleTriggerEngine.triggerTargetAsync(getApplicationContext(), finalTargetId, src, true, res -> {
                if (!res.ok) {
                    Toast.makeText(getApplicationContext(),
                            "唤起失败：" + res.channel + "，请打开 GVoice Air 检查日志",
                            Toast.LENGTH_SHORT).show();
                }
            });
            finish();
            overridePendingTransition(0, 0);
        }, delayMs);
    }
}
