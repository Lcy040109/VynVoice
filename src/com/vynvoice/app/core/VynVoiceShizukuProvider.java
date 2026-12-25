package com.vynvoice.app.core;

import android.content.Context;
import android.os.Bundle;
import com.vynvoice.app.engine.AiTargetCatalog;
import com.vynvoice.app.engine.AssistantSetupHelper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.ShizukuProvider;

public class VynVoiceShizukuProvider extends ShizukuProvider {
    private static final ExecutorService AUTO_RESTORE_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "vynvoice-shizuku-restore");
        t.setDaemon(true);
        return t;
    });

    @Override
    public boolean onCreate() {
        try {
            ShizukuBridge.ensureHiddenApiBypass();
        } catch (Throwable ignored) {}
        try {
            Context ctx = getContext();
            if (ctx != null) {
                LogStore.init(ctx);
            }
        } catch (Throwable ignored) {}
        try {
            return super.onCreate();
        } catch (Throwable ignored) {
            return true;
        }
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        ShizukuBridge.ensureHiddenApiBypass();
        Bundle res = super.call(method, arg, extras);
        if (res != null && METHOD_SEND_BINDER.equals(method)) {
            final Context ctx = getContext();
            if (ctx != null && Prefs.isAutoRestoreAssistant(ctx)) {
                final Context appCtx = ctx.getApplicationContext();
                AUTO_RESTORE_EXEC.execute(() -> {
                    try {
                        Thread.sleep(600);
                        if (!ShizukuBridge.isGranted()) return;
                        String preferred = Prefs.getInterceptReplaceTarget(appCtx);
                        AiTargetCatalog.AiItem prefItem = AiTargetCatalog.find(preferred);
                        if (!prefItem.systemBuiltIn && !Prefs.TARGET_NONE.equals(preferred)) {
                            String prefPkg = prefItem.findInstalledPackage(appCtx);
                            if (!prefPkg.isEmpty() && AssistantSetupHelper.supportsSystemAssistant(appCtx, prefPkg)) {
                                if (!AssistantSetupHelper.isPackageDefaultAssistant(appCtx, prefPkg)) {
                                    LogStore.info("检测到 Shizuku 就绪且首选为 " + prefItem.shortName + "，自动保持该 AI 为默认助理…");
                                    AssistantSetupHelper.switchDefaultAssistantPrivileged(appCtx, prefPkg);
                                }
                                return;
                            }
                        }
                        if (!AssistantSetupHelper.isGoogleDefaultAssistant(appCtx)) {
                            LogStore.info("检测到 Shizuku 就绪且默认助理非 Google，自动恢复中…");
                            AssistantSetupHelper.SetupReport report = AssistantSetupHelper.applyGoogleAssistantViaShizuku(appCtx);
                            if (report.ok) {
                                LogStore.ok("重启自动恢复 Google 默认助理成功");
                            } else {
                                LogStore.warn("自动恢复默认助理未完全成功: " + report.summary);
                            }
                        }
                    } catch (Throwable ignored) {}
                });
            }
        }
        return res;
    }
}
