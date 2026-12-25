package com.vynvoice.app.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.vynvoice.app.core.LogStore;
import com.vynvoice.app.core.Prefs;

/**
 * 开机自启 / 覆盖更新后自动恢复前台保活服务与无障碍守护。
 */
public class KeepAliveBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String act = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(act)
                || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(act)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(act)) {
            try {
                LogStore.init(context);
                if (Prefs.isKeepAliveServiceEnabled(context)) {
                    KeepAliveService.startSafe(context);
                }
            } catch (Throwable ignored) {}
        }
    }
}
