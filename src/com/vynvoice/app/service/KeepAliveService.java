package com.vynvoice.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import com.vynvoice.app.MainActivity;
import com.vynvoice.app.R;
import com.vynvoice.app.core.LogStore;
import com.vynvoice.app.core.Prefs;
import com.vynvoice.app.core.RootBridge;
import com.vynvoice.app.core.ShizukuBridge;
import com.vynvoice.app.engine.AssistantSetupHelper;
import com.vynvoice.app.engine.RootPowerKeyWatcher;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 后台常驻前台保活服务 + 无障碍掉线自动守护引擎：
 * 1. 通过静音最小化前台服务（Android 14–17 specialUse 类型）将进程存活权重提升至前台级，
 *    配合「后台隐藏最近任务卡片」让应用在多任务列表隐身同时持续存活；
 * 2. 注册实时 Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES ContentObserver 与轻量巡检，
 *    在 OriginOS / 国产系统退出无障碍页或清理后台时偷偷关闭无障碍后，
 *    通过已授权的持久 WRITE_SECURE_SETTINGS / Shizuku / Root 在 350ms 内自动拉回；
 * 3. 内置防死循环熔断器（15 秒内最多自愈 4 次），遇到 Android 17 高级保护硬拦截时自动停手并输出精准诊断。
 */
public class KeepAliveService extends Service {
    private static final String CHANNEL_ID = "vynvoice_keep_alive_silent";
    private static final int NOTIF_ID = 1701;
    private static final long HEALTH_CHECK_INTERVAL_MS = 8000L;
    private static final long HEAL_WINDOW_MS = 15000L;
    private static final int MAX_HEALS_PER_WINDOW = 4;

    private static volatile boolean running = false;
    private static volatile KeepAliveService activeInstance = null;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService healExec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "vynvoice-a11y-heal");
        t.setDaemon(true);
        return t;
    });

    private ContentObserver a11yObserver;
    private long healWindowStartMs = 0L;
    private int healCountInWindow = 0;
    private boolean circuitBroken = false;
    private volatile boolean healInFlight = false;
    private volatile long lastSelfHealAtMs = 0L;

    private final Runnable scheduledHealTask = () -> attemptAutoHeal("监听到无障碍状态变化");

    private final Runnable periodicCheckTask = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (Prefs.isA11yAutoHealEnabled(KeepAliveService.this)
                    && Prefs.hasAnyA11yFeatureEnabled(KeepAliveService.this)
                    && !circuitBroken
                    && !VolumeKeyAccessibilityService.isRunning()) {
                attemptAutoHeal("定时保活巡检");
            }
            mainHandler.postDelayed(this, HEALTH_CHECK_INTERVAL_MS);
        }
    };

    public static boolean isRunning() {
        return running;
    }

    public static void syncFromPrefs(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        if (Prefs.isKeepAliveServiceEnabled(app)) {
            startSafe(app);
        } else {
            stopSafe(app);
        }
    }

    public static void startSafe(Context ctx) {
        if (ctx == null) return;
        try {
            Intent it = new Intent(ctx.getApplicationContext(), KeepAliveService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                ctx.getApplicationContext().startForegroundService(it);
            } else {
                ctx.getApplicationContext().startService(it);
            }
        } catch (Throwable e) {
            LogStore.warn("保活服务拉起降级: " + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    public static void stopSafe(Context ctx) {
        if (ctx == null) return;
        try {
            ctx.getApplicationContext().stopService(new Intent(ctx.getApplicationContext(), KeepAliveService.class));
        } catch (Throwable ignored) {}
    }

    public static void notifyA11yDisconnected(Context ctx) {
        KeepAliveService inst = activeInstance;
        if (inst != null && Prefs.isA11yAutoHealEnabled(ctx)) {
            inst.scheduleAutoHeal(380L);
        }
    }

    public static void notifyStateChanged() {
        KeepAliveService inst = activeInstance;
        if (inst != null) {
            inst.mainHandler.post(inst::refreshNotification);
        }
    }

    public static void resetCircuitBreaker() {
        KeepAliveService inst = activeInstance;
        if (inst != null) {
            inst.circuitBroken = false;
            inst.healCountInWindow = 0;
            inst.healWindowStartMs = 0L;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        LogStore.init(this);
        running = true;
        activeInstance = this;
        promoteToForeground();
        registerA11yObserver();
        RootPowerKeyWatcher.syncState(this);
        mainHandler.removeCallbacks(periodicCheckTask);
        mainHandler.postDelayed(periodicCheckTask, HEALTH_CHECK_INTERVAL_MS);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Prefs.isKeepAliveServiceEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        promoteToForeground();
        circuitBroken = false;
        RootPowerKeyWatcher.syncState(this);
        if (Prefs.isA11yAutoHealEnabled(this)
                && Prefs.hasAnyA11yFeatureEnabled(this)
                && !VolumeKeyAccessibilityService.isRunning()) {
            scheduleAutoHeal(450L);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (activeInstance == this) activeInstance = null;
        mainHandler.removeCallbacks(scheduledHealTask);
        mainHandler.removeCallbacks(periodicCheckTask);
        unregisterA11yObserver();
        if (!VolumeKeyAccessibilityService.isRunning() || !RootPowerKeyWatcher.shouldRun(this)) {
            RootPowerKeyWatcher.stop();
        }
        try {
            healExec.shutdownNow();
        } catch (Throwable ignored) {}
        try {
            stopForeground(true);
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void promoteToForeground() {
        try {
            ensureSilentChannel();
            Notification notif = buildNotification();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, notif);
            }
        } catch (Throwable e) {
            LogStore.warn("前台保活通知受限: " + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    private void ensureSilentChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "后台保活与无障碍守护",
                NotificationManager.IMPORTANCE_MIN
        );
        ch.setDescription("维持 VynVoice（灵语） 后台隐身存活并守护无障碍服务不断开");
        ch.setShowBadge(false);
        ch.setSound(null, null);
        ch.enableLights(false);
        ch.enableVibration(false);
        nm.createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, 1701, openIntent, piFlags);

        boolean a11yOn = VolumeKeyAccessibilityService.isRunning();
        boolean hidden = Prefs.isHideFromRecents(this);
        boolean rootPwrOn = RootPowerKeyWatcher.isActive();
        String text = (a11yOn ? "无障碍运行中" : "无障碍守护待命")
                + (rootPwrOn ? " · Root电源键直通中" : "")
                + (hidden ? " · 最近任务已隐身" : " · 后台保活运行中");

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_tile_voice)
                .setContentTitle("VynVoice（灵语） 保活运行中")
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(pi);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_DEFERRED);
        }
        return b.build();
    }

    public void refreshNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && running) {
                nm.notify(NOTIF_ID, buildNotification());
            }
        } catch (Throwable ignored) {}
    }

    private void registerA11yObserver() {
        if (a11yObserver != null) return;
        try {
            a11yObserver = new ContentObserver(mainHandler) {
                @Override
                public void onChange(boolean selfChange, Uri uri) {
                    if (!Prefs.isA11yAutoHealEnabled(KeepAliveService.this)) return;
                    if (!Prefs.hasAnyA11yFeatureEnabled(KeepAliveService.this)) return;
                    // 忽略自身刚写入无障碍配置引发的 1.6s 内回环通知，防止误触熔断器
                    if (healInFlight || (SystemClock.uptimeMillis() - lastSelfHealAtMs) < 1600L) {
                        refreshNotification();
                        return;
                    }
                    if (!AssistantSetupHelper.isListedInSecureSettings(KeepAliveService.this)
                            || !VolumeKeyAccessibilityService.isRunning()) {
                        scheduleAutoHeal(350L);
                    } else {
                        refreshNotification();
                    }
                }
            };
            getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                    false, a11yObserver);
            getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED),
                    false, a11yObserver);
        } catch (Throwable ignored) {}
    }

    private void unregisterA11yObserver() {
        if (a11yObserver == null) return;
        try {
            getContentResolver().unregisterContentObserver(a11yObserver);
        } catch (Throwable ignored) {}
        a11yObserver = null;
    }

    private void scheduleAutoHeal(long delayMs) {
        if (circuitBroken) return;
        mainHandler.removeCallbacks(scheduledHealTask);
        mainHandler.postDelayed(scheduledHealTask, delayMs);
    }

    private void attemptAutoHeal(String reason) {
        if (healInFlight || circuitBroken) return;
        if (VolumeKeyAccessibilityService.isRunning()) {
            refreshNotification();
            return;
        }
        boolean canHeal = AssistantSetupHelper.hasWriteSecureSettings(this)
                || ShizukuBridge.isGranted()
                || (Prefs.isRootModeEnabled(this) && RootBridge.isGrantedCached());
        if (!canHeal) return;

        long now = SystemClock.uptimeMillis();
        if (healWindowStartMs == 0L || now - healWindowStartMs > HEAL_WINDOW_MS) {
            healWindowStartMs = now;
            healCountInWindow = 0;
        }
        healCountInWindow++;
        if (healCountInWindow > MAX_HEALS_PER_WINDOW) {
            circuitBroken = true;
            LogStore.warn("系统在 15 秒内连续 " + MAX_HEALS_PER_WINDOW
                    + " 次强行撤回无障碍，已暂停自动拉回避免循环；请检查 Android 17「高级保护」或厂商安全中心拦截");
            refreshNotification();
            return;
        }

        healInFlight = true;
        lastSelfHealAtMs = SystemClock.uptimeMillis();
        try {
            healExec.execute(() -> {
                try {
                    AssistantSetupHelper.SetupReport rep = AssistantSetupHelper.enableAccessibilityViaShizuku(KeepAliveService.this);
                    if (rep.ok) {
                        LogStore.ok("[无障碍守护] " + reason + " -> 已自动拉回无障碍 ✓");
                    } else {
                        LogStore.warn("[无障碍守护] " + reason + " -> 自动拉回未稳定");
                    }
                } catch (Throwable ignored) {
                } finally {
                    lastSelfHealAtMs = SystemClock.uptimeMillis();
                    healInFlight = false;
                    mainHandler.post(KeepAliveService.this::refreshNotification);
                }
            });
        } catch (Throwable rejected) {
            healInFlight = false;
        }
    }
}
