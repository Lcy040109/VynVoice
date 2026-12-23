package com.gvoice.air.service;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import com.gvoice.air.core.LogStore;
import com.gvoice.air.core.OemProfileRegistry;
import com.gvoice.air.core.Prefs;
import com.gvoice.air.core.RootBridge;
import com.gvoice.air.core.ShizukuBridge;
import com.gvoice.air.engine.AiTargetCatalog;
import com.gvoice.air.engine.AssistantSetupHelper;
import com.gvoice.air.engine.GoogleTriggerEngine;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 实体音量键「原生放行 + 达时长触发」状态机 + 官方语音助手拦截替换引擎（v1.7.0）：
 *
 * 核心设计原则：
 * 1. 点按（短按）音量上/下键全程 return false 100% 原生放行给系统！
 *    彻底解决「开启长按音量下键后点按无法降音量」问题，完整保留各品牌精细音量步进、媒体/铃声/通话自动音量流与零延迟手势；
 * 2. 严格对称（ACTION_DOWN / REPEAT / ACTION_UP 返回值完全一致），彻底杜绝音量条被拖住或卡死；
 * 3. 长按达到设定判定时长（如 480ms）后才触发目标 AI，并在触发瞬间与松手时静默恢复按住前的原始音量（不额外弹窗）；
 * 4. 连上无障碍瞬间同步拉起前台保活服务，断开时通知无障碍自动守护立即尝试拉回。
 */
public class VolumeKeyAccessibilityService extends AccessibilityService {
    private static volatile boolean running = false;
    private static volatile long captureUntilMs = 0L;
    private static volatile String lastCapturedPkg = "";
    private static volatile String lastCapturedClass = "";
    private static volatile Runnable captureCallback = null;

    private static final long COMBO_WINDOW_MS = 300L;
    private static final long INTERCEPT_COOLDOWN_MS = 1800L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gvoice-intercept");
        t.setDaemon(true);
        return t;
    });

    private volatile String foregroundPkg = "";
    private volatile long lastInterceptAtMs = 0L;

    private final class KeySlot {
        final int keyCode;
        final String longPrefKey;
        final String doublePrefKey;
        final String longLabel;
        final String doubleLabel;

        boolean held = false;
        boolean consumedThisPress = false; // 严格保证 DOWN / REPEAT / UP 返回值完全对称
        boolean longFired = false;
        long downAtMs = 0L;
        long lastShortUpAtMs = 0L;

        int prePressMusicVol = -1;
        int prePressRingVol = -1;
        int preDoubleMusicVol = -1;
        int preDoubleRingVol = -1;

        final Runnable longTask = new Runnable() {
            @Override
            public void run() {
                if (!held || comboConsumed) return;
                String target = Prefs.getSlotTarget(VolumeKeyAccessibilityService.this, longPrefKey);
                if (Prefs.TARGET_NONE.equals(target)) return;
                lastShortUpAtMs = 0L;
                longFired = true;
                // 达到判定时长才触发 AI，并静默还原按住期间系统变动的那 1 格音量
                restoreVolumesSilently(prePressMusicVol, prePressRingVol);
                fireTarget(target, longLabel);
            }
        };

        KeySlot(int keyCode, String longPrefKey, String doublePrefKey,
                String longLabel, String doubleLabel) {
            this.keyCode = keyCode;
            this.longPrefKey = longPrefKey;
            this.doublePrefKey = doublePrefKey;
            this.longLabel = longLabel;
            this.doubleLabel = doubleLabel;
        }

        void cancelPendingTimers() {
            handler.removeCallbacks(longTask);
        }
    }

    private final KeySlot upSlot = new KeySlot(
            KeyEvent.KEYCODE_VOLUME_UP,
            Prefs.SLOT_LONG_UP, Prefs.SLOT_DOUBLE_UP,
            "长按音量+", "双击音量+");

    private final KeySlot downSlot = new KeySlot(
            KeyEvent.KEYCODE_VOLUME_DOWN,
            Prefs.SLOT_LONG_DOWN, Prefs.SLOT_DOUBLE_DOWN,
            "长按音量-", "双击音量-");

    private boolean comboConsumed = false;
    private int preComboMusicVol = -1;
    private int preComboRingVol = -1;

    public static boolean isRunning() {
        return running;
    }

    public static void startCaptureWindow(long durationMs, Runnable onCaptured) {
        captureUntilMs = SystemClock.uptimeMillis() + Math.max(3000L, durationMs);
        lastCapturedPkg = "";
        lastCapturedClass = "";
        captureCallback = onCaptured;
        LogStore.info("已开启官方助手窗口捕捉模式（15秒内请长按电源键唤起官方助手）");
    }

    public static boolean isCapturing() {
        return SystemClock.uptimeMillis() < captureUntilMs;
    }

    public static String getLastCapturedPkg() {
        return lastCapturedPkg;
    }

    public static String getLastCapturedClass() {
        return lastCapturedClass;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = true;
        try {
            LogStore.init(this);
            KeepAliveService.resetCircuitBreaker();
            if (Prefs.isKeepAliveServiceEnabled(this)) {
                KeepAliveService.startSafe(this);
            }
            KeepAliveService.notifyStateChanged();
            OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(this);
            LogStore.ok("无障碍服务已连接 · 自动识别 " + oem.romName + "（官方助手: " + oem.officialAssistantName + "）");
        } catch (Throwable ignored) {}
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        running = false;
        cancelAllPending();
        try {
            boolean stillListed = AssistantSetupHelper.isListedInSecureSettings(this);
            LogStore.warn(stillListed
                    ? "无障碍服务已解绑（系统列表仍勾选，多为后台清理或覆盖安装待重连）"
                    : "无障碍服务已断开（已被系统移出列表，无障碍守护将尝试自动拉回）");
            KeepAliveService.notifyA11yDisconnected(this);
        } catch (Throwable ignored) {}
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        running = false;
        cancelAllPending();
        handler.removeCallbacksAndMessages(null);
        try {
            bgExec.shutdownNow();
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        try {
            handleAccessibilityEventInternal(event);
        } catch (Throwable ignored) {}
    }

    private void handleAccessibilityEventInternal(AccessibilityEvent event) {
        if (event == null) return;
        CharSequence pkgCs = event.getPackageName();
        if (pkgCs == null || pkgCs.length() == 0) return;
        final String pkg = pkgCs.toString();
        final String cls = event.getClassName() != null ? event.getClassName().toString() : "";
        final String clsLow = cls.toLowerCase(Locale.ROOT);
        foregroundPkg = pkg;

        // 系统截屏或关机菜单出现时，立即取消挂起的按键定时
        if (clsLow.contains("screenshot") || clsLow.contains("globalactions") || pkg.contains("screenshot")) {
            cancelAllPending();
            upSlot.lastShortUpAtMs = 0L;
            downSlot.lastShortUpAtMs = 0L;
            return;
        }

        // 捕捉模式：记录官方助手弹窗包名
        if (isCapturing()) {
            if (!isIgnoredCapturePackage(pkg)) {
                lastCapturedPkg = pkg;
                lastCapturedClass = cls;
                captureUntilMs = 0L;
                LogStore.ok("捕捉到候选窗口: " + pkg + (cls.isEmpty() ? "" : (" / " + cls)));
                Runnable cb = captureCallback;
                if (cb != null) handler.post(cb);
            }
            return;
        }

        // 官方助手拦截替换（绝不拦截自身与系统设置页）
        if (!Prefs.isInterceptOfficialEnabled(this)) return;
        if (getPackageName().equals(pkg) || isSystemSettingsPackage(pkg)) return;

        long now = SystemClock.uptimeMillis();
        if (now - lastInterceptAtMs < INTERCEPT_COOLDOWN_MS) return;

        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(this);
        Set<String> targets = oem.allInterceptPackages(this);
        boolean matched = targets.contains(pkg) || isLikelyOfficialAssistantWindow(oem.romFamily, pkg, clsLow);
        if (!matched) return;

        String replaceTargetId = Prefs.getInterceptReplaceTarget(this);
        AiTargetCatalog.AiItem replaceItem = AiTargetCatalog.find(replaceTargetId);
        if (replaceItem.candidatePackages != null && replaceItem.candidatePackages.contains(pkg)) {
            return;
        }

        lastInterceptAtMs = now;
        LogStore.ok("拦截到官方助手 [" + pkg + "] -> 切换至 " + replaceItem.shortName);

        try {
            performGlobalAction(GLOBAL_ACTION_BACK);
        } catch (Throwable ignored) {}

        if (Prefs.isInterceptForceStopWithShizuku(this)) {
            if (Prefs.isRootModeEnabled(this) && RootBridge.isGrantedCached()) {
                try { bgExec.execute(() -> RootBridge.execRoot("am force-stop " + pkg, 1500)); } catch (Throwable ignored) {}
            } else if (ShizukuBridge.isGranted()) {
                try { bgExec.execute(() -> ShizukuBridge.execShell("am force-stop " + pkg, 1500)); } catch (Throwable ignored) {}
            }
        }

        handler.postDelayed(() -> GoogleTriggerEngine.triggerTargetAsync(
                VolumeKeyAccessibilityService.this,
                replaceTargetId,
                "拦截" + oem.officialAssistantName,
                true,
                null), 110L);
    }

    @Override
    public void onInterrupt() {
        cancelAllPending();
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        try {
            return handleKeyEventInternal(event);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean handleKeyEventInternal(KeyEvent event) {
        if (event == null) return false;
        int code = event.getKeyCode();
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false;
        }
        if (!Prefs.isVolumeTriggerEnabled(this)) {
            return false;
        }

        final KeySlot slot = (code == KeyEvent.KEYCODE_VOLUME_UP) ? upSlot : downSlot;
        final KeySlot other = (code == KeyEvent.KEYCODE_VOLUME_UP) ? downSlot : upSlot;
        final int action = event.getAction();
        final long now = SystemClock.uptimeMillis();

        if (action == KeyEvent.ACTION_DOWN) {
            // 重复帧严格沿用首帧决定，保证 DOWN / REPEAT / UP 绝对对称
            if (event.getRepeatCount() > 0) {
                return slot.consumedThisPress;
            }

            // 场景冲突避让检查（通话 / 息屏 / 锁屏 / 相机 / 媒体播放）-> 100% 放行
            if (detectConflictReason() != null) {
                slot.held = false;
                slot.consumedThisPress = false;
                return false;
            }

            final String comboTarget = Prefs.getSlotTarget(this, Prefs.SLOT_COMBO_BOTH);
            final String longTarget = Prefs.getSlotTarget(this, slot.longPrefKey);
            final String doubleTarget = Prefs.getSlotTarget(this, slot.doublePrefKey);

            final boolean hasCombo = !Prefs.TARGET_NONE.equals(comboTarget);
            final boolean hasLong = !Prefs.TARGET_NONE.equals(longTarget);
            final boolean hasDouble = !Prefs.TARGET_NONE.equals(doubleTarget);

            if (!hasCombo && !hasLong && !hasDouble) {
                slot.held = false;
                slot.consumedThisPress = false;
                return false;
            }

            int curMusic = getStreamVolSafe(AudioManager.STREAM_MUSIC);
            int curRing = getStreamVolSafe(AudioManager.STREAM_RING);

            if (!slot.held && !other.held) {
                comboConsumed = false;
                preComboMusicVol = curMusic;
                preComboRingVol = curRing;
            }

            slot.held = true;
            slot.downAtMs = now;
            slot.longFired = false;
            slot.prePressMusicVol = curMusic;
            slot.prePressRingVol = curRing;

            // 1) 优先检测「同时按 音量+ 与 音量-」：仅对称接管第 2 颗键并还原第 1 颗的 1 格音量
            if (hasCombo && other.held && (now - other.downAtMs) <= COMBO_WINDOW_MS) {
                comboConsumed = true;
                slot.consumedThisPress = true;
                cancelAllPending();
                upSlot.lastShortUpAtMs = 0L;
                downSlot.lastShortUpAtMs = 0L;
                restoreVolumesSilently(preComboMusicVol, preComboRingVol);
                fireTarget(comboTarget, "音量±同按");
                return true;
            }

            // 2) 长按 / 双击：首帧原生放行（return false），确保点按 100% 原生调音量、绝不失效；
            //    仅当按住达到 longPressMs 时才触发 AI 并静默恢复原音量！
            slot.consumedThisPress = false;
            if (hasLong) {
                handler.removeCallbacks(slot.longTask);
                handler.postDelayed(slot.longTask, Prefs.getLongPressMs(this));
            }
            return false;
        }

        if (action == KeyEvent.ACTION_UP) {
            final boolean wasConsumed = slot.consumedThisPress;
            slot.held = false;
            slot.consumedThisPress = false;
            handler.removeCallbacks(slot.longTask);

            if (comboConsumed) {
                if (!upSlot.held && !downSlot.held) {
                    comboConsumed = false;
                }
                return wasConsumed;
            }

            // 截屏等系统组合键取消事件 -> 清理不误触
            int flags = event.getFlags();
            if ((flags & KeyEvent.FLAG_CANCELED) != 0 || (flags & KeyEvent.FLAG_CANCELED_LONG_PRESS) != 0) {
                slot.cancelPendingTimers();
                slot.lastShortUpAtMs = 0L;
                slot.longFired = false;
                return wasConsumed;
            }

            if (slot.longFired) {
                // 长按触发后松手，再次静默确认还原按住期间的连发音量变动，绝不影响正常音量
                restoreVolumesSilently(slot.prePressMusicVol, slot.prePressRingVol);
                slot.longFired = false;
                return wasConsumed;
            }

            // 普通短按松手：因为已全程 return false 放行给系统，点按音量已原生生效；仅在开启双击时做双击检测
            String doubleTarget = Prefs.getSlotTarget(this, slot.doublePrefKey);
            if (!Prefs.TARGET_NONE.equals(doubleTarget)) {
                int doubleWindow = Prefs.getDoubleTapMs(this);
                if (slot.lastShortUpAtMs > 0L && (now - slot.lastShortUpAtMs) <= doubleWindow) {
                    slot.lastShortUpAtMs = 0L;
                    restoreVolumesSilently(slot.preDoubleMusicVol, slot.preDoubleRingVol);
                    fireTarget(doubleTarget, slot.doubleLabel);
                } else {
                    slot.lastShortUpAtMs = now;
                    slot.preDoubleMusicVol = slot.prePressMusicVol;
                    slot.preDoubleRingVol = slot.prePressRingVol;
                }
            }
            return wasConsumed;
        }

        return false;
    }

    private int getStreamVolSafe(int stream) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            return am != null ? am.getStreamVolume(stream) : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private void restoreVolumesSilently(int targetMusicVol, int targetRingVol) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (targetMusicVol >= 0) {
                int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                int delta = Math.abs(cur - targetMusicVol);
                if (delta > 0 && delta <= 3) {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, targetMusicVol, 0);
                }
            }
            // 仅在正常响铃模式下还原铃声音量，严禁干扰静音/震动或勿扰状态
            if (targetRingVol >= 0 && am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL) {
                int curRing = am.getStreamVolume(AudioManager.STREAM_RING);
                int deltaRing = Math.abs(curRing - targetRingVol);
                if (deltaRing > 0 && deltaRing <= 3) {
                    am.setStreamVolume(AudioManager.STREAM_RING, targetRingVol, 0);
                }
            }
        } catch (Throwable ignored) {}
    }

    private boolean isSystemSettingsPackage(String pkg) {
        if (pkg == null) return false;
        String low = pkg.toLowerCase(Locale.ROOT);
        return low.equals("com.android.settings")
                || low.equals("com.vivo.settings")
                || low.equals("com.miui.securitycenter")
                || low.equals("com.coloros.settings");
    }

    private boolean isLikelyOfficialAssistantWindow(String romFamily, String pkg, String clsLow) {
        if ("OriginOS".equals(romFamily) || "FuntouchOS".equals(romFamily)) {
            if (pkg.startsWith("com.vivo.ai.") && (clsLow.contains("agent") || clsLow.contains("voice") || clsLow.contains("copilot") || clsLow.contains("assist"))) {
                return true;
            }
        }
        if ("HyperOS".equals(romFamily) && (pkg.contains("voiceassist") || pkg.contains("aiasst"))) {
            return true;
        }
        if ("ColorOS".equals(romFamily) && pkg.contains("speechassist")) {
            return true;
        }
        if (("HarmonyOS".equals(romFamily) || "MagicOS".equals(romFamily))
                && (pkg.contains("vassistant") || pkg.contains("magicvoice") || pkg.contains("voiceassistant"))) {
            return true;
        }
        if ("OneUI".equals(romFamily) && pkg.contains("bixby")) {
            return true;
        }
        if (("Flyme".equals(romFamily) || "MyOS".equals(romFamily) || "ZUI".equals(romFamily) || "HiOS".equals(romFamily))
                && (pkg.contains("voiceassistant") || pkg.contains("aivoiceassistant") || pkg.contains("motoassistant"))) {
            return true;
        }
        return false;
    }

    private boolean isIgnoredCapturePackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        if (getPackageName().equals(pkg) || isSystemSettingsPackage(pkg)) return true;
        String low = pkg.toLowerCase(Locale.ROOT);
        return low.equals("com.android.systemui")
                || low.contains("launcher")
                || low.contains("inputmethod")
                || low.contains("gboard")
                || low.contains("keyboard");
    }

    private String detectConflictReason() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int mode = am.getMode();
                if (mode == AudioManager.MODE_RINGTONE
                        || mode == AudioManager.MODE_IN_CALL
                        || mode == AudioManager.MODE_IN_COMMUNICATION) {
                    return "通话/来电中";
                }
                if (Prefs.isGuardMediaPlaying(this) && am.isMusicActive()) {
                    return "媒体播放中";
                }
            }
        } catch (Throwable ignored) {}

        if (Prefs.isGuardScreenOff(this)) {
            try {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) {
                    return "息屏状态";
                }
            } catch (Throwable ignored) {}
        }

        if (Prefs.isGuardLockscreen(this)) {
            try {
                KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                if (km != null && km.isKeyguardLocked()) {
                    return "锁屏界面";
                }
            } catch (Throwable ignored) {}
        }

        if (Prefs.isGuardCamera(this) && isCameraPackage(foregroundPkg)) {
            return "相机拍照中";
        }
        return null;
    }

    private boolean isCameraPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String low = pkg.toLowerCase(Locale.ROOT);
        return low.contains("camera")
                || low.equals("com.vivo.cam")
                || low.equals("com.oplus.camera")
                || low.equals("com.oneplus.camera")
                || low.equals("com.hihonor.camera")
                || low.equals("com.huawei.camera")
                || low.equals("com.sec.android.app.camera")
                || low.equals("com.android.camera2")
                || low.equals("com.google.android.googlecamera")
                || low.equals("com.meizu.media.camera")
                || low.equals("com.sonyericsson.android.camera")
                || low.equals("com.sonymobile.photopro")
                || low.equals("com.motorola.camera3")
                || low.equals("com.asus.camera")
                || low.equals("com.nothing.camera")
                || low.equals("com.transsion.camera");
    }

    private void fireTarget(String targetId, String source) {
        GoogleTriggerEngine.triggerTargetAsync(this, targetId, source, true, null);
    }

    private void cancelAllPending() {
        upSlot.cancelPendingTimers();
        downSlot.cancelPendingTimers();
    }
}
