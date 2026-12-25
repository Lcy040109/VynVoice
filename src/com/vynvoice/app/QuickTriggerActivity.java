package com.vynvoice.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;
import com.vynvoice.app.core.Prefs;
import com.vynvoice.app.engine.GoogleTriggerEngine;

public class QuickTriggerActivity extends Activity {
    public static final String ACTION_TRIGGER_VOICE = "com.vynvoice.app.ACTION_TRIGGER_VOICE";
    public static final String ACTION_TRIGGER_CTS = "com.vynvoice.app.ACTION_TRIGGER_CTS";
    public static final String ACTION_TRIGGER_TARGET = "com.vynvoice.app.ACTION_TRIGGER_TARGET";
    public static final String EXTRA_TARGET_ID = "target_id";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean handled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 严禁透明中转页拦截触控或返回键（防 HyperOS / Android 15 偶发透明页卡屏）
        try {
            Window w = getWindow();
            if (w != null) {
                w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            }
        } catch (Throwable ignored) {}
        dispatchIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handled = false;
        dispatchIntent(intent);
    }

    private void dispatchIntent(Intent intent) {
        if (handled) return;
        handled = true;
        String action = intent != null ? intent.getAction() : ACTION_TRIGGER_VOICE;
        boolean fromTile = intent != null && intent.getBooleanExtra("from_tile", false);
        String targetId;
        if (ACTION_TRIGGER_CTS.equals(action)) {
            targetId = Prefs.TARGET_CTS;
        } else if (ACTION_TRIGGER_TARGET.equals(action)) {
            targetId = intent != null ? intent.getStringExtra(EXTRA_TARGET_ID) : null;
            if (targetId == null || targetId.isEmpty()) targetId = Prefs.getInterceptReplaceTarget(this);
        } else {
            targetId = Prefs.getInterceptReplaceTarget(this);
        }
        final String finalTargetId = targetId;
        final String src = fromTile ? "快捷磁贴" : "快捷入口";

        long delayMs = fromTile ? 220L : 30L;
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(() -> {
            GoogleTriggerEngine.triggerTargetAsync(getApplicationContext(), finalTargetId, src, true, res -> {
                if (!res.ok) {
                    Toast.makeText(getApplicationContext(),
                            "唤起失败：" + res.channel + "，请打开 VynVoice（灵语） 检查日志",
                            Toast.LENGTH_SHORT).show();
                }
            });
            safeFinish();
        }, delayMs);
    }

    @Override
    protected void onStop() {
        super.onStop();
        safeFinish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void safeFinish() {
        try {
            if (!isFinishing()) {
                finish();
                overridePendingTransition(0, 0);
            }
        } catch (Throwable ignored) {}
    }
}
