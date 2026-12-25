package com.vynvoice.app.engine;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;
import com.vynvoice.app.core.LogStore;
import com.vynvoice.app.core.Prefs;
import com.vynvoice.app.core.RootBridge;
import com.vynvoice.app.core.ShizukuBridge;
import com.vynvoice.app.service.VolumeKeyAccessibilityService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class AssistantSetupHelper {
    public static final String PKG_GOOGLE = "com.google.android.googlequicksearchbox";
    public static final String PKG_GEMINI = "com.google.android.apps.bard";
    public static final String PKG_CHATGPT = "com.openai.chatgpt";
    public static final String PKG_MUSE = "com.facebook.aura";
    public static final String PKG_GROK = "ai.x.grok";
    public static final String GSA_VIS = PKG_GOOGLE + "/com.google.android.voiceinteraction.GsaVoiceInteractionService";

    public enum A11yState {
        RUNNING,            // 服务进程真实已绑定运行
        STALE_NEED_REBIND,  // 系统设置仍勾选，但进程未绑定或被系统暂停
        DISABLED            // 系统设置未开启（或被侧载受限设置/安全管控移出）
    }

    public static final class EnvSnapshot {
        public final boolean googleInstalled;
        public final boolean geminiInstalled;
        public final boolean shizukuInstalled;
        public final boolean shizukuAlive;
        public final boolean shizukuGranted;
        public final int shizukuUid;
        public final boolean rootModeEnabled;
        public final boolean rootGranted;
        public final boolean hasWriteSecureSettings;
        public final boolean ignoringBatteryOpt;
        public final A11yState a11yState;
        public final String currentAssistant;
        public final String currentVoiceService;
        public final boolean googleIsDefault;

        public EnvSnapshot(boolean googleInstalled, boolean geminiInstalled, boolean shizukuInstalled,
                           boolean shizukuAlive, boolean shizukuGranted, int shizukuUid,
                           boolean rootModeEnabled, boolean rootGranted,
                           boolean hasWriteSecureSettings, boolean ignoringBatteryOpt,
                           A11yState a11yState, String currentAssistant, String currentVoiceService,
                           boolean googleIsDefault) {
            this.googleInstalled = googleInstalled;
            this.geminiInstalled = geminiInstalled;
            this.shizukuInstalled = shizukuInstalled;
            this.shizukuAlive = shizukuAlive;
            this.shizukuGranted = shizukuGranted;
            this.shizukuUid = shizukuUid;
            this.rootModeEnabled = rootModeEnabled;
            this.rootGranted = rootGranted;
            this.hasWriteSecureSettings = hasWriteSecureSettings;
            this.ignoringBatteryOpt = ignoringBatteryOpt;
            this.a11yState = a11yState;
            this.currentAssistant = currentAssistant;
            this.currentVoiceService = currentVoiceService;
            this.googleIsDefault = googleIsDefault;
        }

        public boolean isA11yRunning() {
            return a11yState == A11yState.RUNNING;
        }

        public boolean canAutoFixA11y() {
            return (rootModeEnabled && rootGranted) || shizukuGranted || hasWriteSecureSettings;
        }

        public String assistantShortName() {
            String raw = !currentVoiceService.isEmpty() ? currentVoiceService : currentAssistant;
            if (raw.isEmpty()) return "未设置 / 系统默认";
            if (raw.contains(PKG_GOOGLE)) return "Google (已就绪)";
            if (raw.contains(PKG_CHATGPT)) return "ChatGPT (已就绪)";
            if (raw.contains(PKG_MUSE)) return "Muse (已就绪)";
            if (raw.contains(PKG_GROK)) return "Grok (已就绪)";
            if (raw.contains("vivo")) return "蓝心小V / Jovi (" + shortPkg(raw) + ")";
            if (raw.contains("miui") || raw.contains("xiaomi")) return "小爱同学 (" + shortPkg(raw) + ")";
            if (raw.contains("heytap") || raw.contains("oplus") || raw.contains("oppo")) return "小布助手 (" + shortPkg(raw) + ")";
            if (raw.contains("hihonor") || raw.contains("honor")) return "YOYO (" + shortPkg(raw) + ")";
            if (raw.contains("huawei")) return "小艺 (" + shortPkg(raw) + ")";
            if (raw.contains("samsung") || raw.contains("bixby")) return "Bixby (" + shortPkg(raw) + ")";
            if (raw.contains("meizu")) return "Aicy (" + shortPkg(raw) + ")";
            return shortPkg(raw);
        }

        private static String shortPkg(String comp) {
            int idx = comp.indexOf('/');
            return idx > 0 ? comp.substring(0, idx) : comp;
        }
    }

    public static final class SetupReport {
        public final boolean ok;
        public final String summary;
        public final String detail;

        public SetupReport(boolean ok, String summary, String detail) {
            this.ok = ok;
            this.summary = summary;
            this.detail = detail;
        }
    }

    private AssistantSetupHelper() {}

    public static EnvSnapshot inspect(Context ctx) {
        boolean google = hasPkg(ctx, PKG_GOOGLE);
        boolean gemini = hasPkg(ctx, PKG_GEMINI);
        boolean shiInst = ShizukuBridge.isShizukuInstalled(ctx);
        boolean shiAlive = ShizukuBridge.isBinderAlive();
        boolean shiGrant = ShizukuBridge.isGranted();
        int shiUid = ShizukuBridge.getServerUid();
        boolean rootMode = Prefs.isRootModeEnabled(ctx);
        boolean rootOk = RootBridge.isGrantedCached();
        boolean writeSecure = hasWriteSecureSettings(ctx);
        boolean ignoreBat = isIgnoringBatteryOptimizations(ctx);
        A11yState a11y = getAccessibilityState(ctx);

        String assist = readSecure(ctx, "assistant");
        String vis = readSecure(ctx, "voice_interaction_service");
        boolean isG = assist.contains(PKG_GOOGLE) || vis.contains(PKG_GOOGLE);

        return new EnvSnapshot(google, gemini, shiInst, shiAlive, shiGrant, shiUid,
                rootMode, rootOk, writeSecure, ignoreBat, a11y, assist, vis, isG);
    }

    public static boolean hasWriteSecureSettings(Context ctx) {
        try {
            return ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isIgnoringBatteryOptimizations(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isListedInSecureSettings(Context ctx) {
        try {
            String enabled = Settings.Secure.getString(ctx.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null || enabled.trim().isEmpty()) return false;
            ComponentName service = new ComponentName(ctx, VolumeKeyAccessibilityService.class);
            for (String entry : enabled.split(":")) {
                ComponentName cn = ComponentName.unflattenFromString(entry.trim());
                if (service.equals(cn)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static A11yState getAccessibilityState(Context ctx) {
        try {
            boolean listed = isListedInSecureSettings(ctx);
            boolean active = Settings.Secure.getInt(ctx.getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1;
            if (listed) {
                return active && VolumeKeyAccessibilityService.isRunning()
                        ? A11yState.RUNNING : A11yState.STALE_NEED_REBIND;
            }
            if (VolumeKeyAccessibilityService.isRunning()) {
                return A11yState.RUNNING;
            }
        } catch (RuntimeException e) {
            LogStore.warn("无法读取无障碍状态：" + e.getMessage());
        }
        return A11yState.DISABLED;
    }

    public static boolean isAccessibilityEnabled(Context ctx) {
        return getAccessibilityState(ctx) == A11yState.RUNNING;
    }

    public static boolean isGoogleDefaultAssistant(Context ctx) {
        return isPackageDefaultAssistant(ctx, PKG_GOOGLE);
    }

    public static boolean isPackageDefaultAssistant(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String a = readSecure(ctx, "assistant");
        String v = readSecure(ctx, "voice_interaction_service");
        return a.contains(pkg) || v.contains(pkg);
    }

    /**
     * 通过 Root (UID 0) 或 Shizuku (UID 2000) 毫秒级热切系统默认数字助理，
     * 使 ChatGPT 原生悬浮语音球 与 Google 语音 / 圈选搜索(CTS) 能够免 Root 无缝共存。
     */
    public static synchronized boolean switchDefaultAssistantPrivileged(Context ctx, String targetPkg) {
        if (targetPkg == null || targetPkg.isEmpty() || !hasPkg(ctx, targetPkg)) return false;
        if (isPackageDefaultAssistant(ctx, targetPkg)) return true;

        boolean rootOk = Prefs.isRootModeEnabled(ctx) && (RootBridge.isGrantedCached() || RootBridge.checkAndRequestRoot());
        boolean shizukuOk = ShizukuBridge.isGranted();
        if (!rootOk && !shizukuOk) return false;

        String targetVis = PKG_GOOGLE.equals(targetPkg) ? GSA_VIS : resolveVoiceInteractionService(ctx, targetPkg);
        String targetAssist = !targetVis.isEmpty() ? targetVis : resolveAssistActivity(ctx, targetPkg);
        String safeVis = targetVis.replace("'", "");
        String safeAssist = targetAssist.replace("'", "");

        StringBuilder cmd = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 29) {
            cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT ").append(targetPkg)
                    .append(" 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT ").append(targetPkg)
                    .append(" 2>/dev/null || true); ");
        }
        cmd.append("cur=$(settings get secure assistant 2>/dev/null); ");
        cmd.append("case \"$cur\" in *").append(targetPkg).append("*) ;; *) ");
        if (!safeVis.isEmpty()) {
            cmd.append("settings put secure assistant '").append(safeVis).append("'; ");
            cmd.append("settings put secure voice_interaction_service '").append(safeVis).append("'; ");
        } else if (!safeAssist.isEmpty()) {
            // 仅有 ACTION_ASSIST Activity 而无 VoiceInteractionService 时，切勿将 Activity 写入 voice_interaction_service
            cmd.append("settings put secure assistant '").append(safeAssist).append("'; ");
        } else {
            cmd.append("settings put secure assistant '").append(targetPkg).append("'; ");
        }
        cmd.append(";; esac; ");
        cmd.append("echo assist=$(settings get secure assistant) vis=$(settings get secure voice_interaction_service)");

        String out = execPrivileged(cmd.toString(), rootOk, shizukuOk, 4000);
        boolean ok = (out != null && out.contains(targetPkg)) || isPackageDefaultAssistant(ctx, targetPkg);
        if (ok) {
            LogStore.info("默认数字助理已热切为: " + targetPkg);
        } else {
            LogStore.warn("热切默认助理(" + targetPkg + ")未命中: " + out);
        }
        return ok;
    }

    public static String resolveVoiceInteractionService(Context ctx, String pkg) {
        try {
            Intent it = new Intent("android.service.voice.VoiceInteractionService");
            it.setPackage(pkg);
            List<ResolveInfo> list = ctx.getPackageManager().queryIntentServices(it, PackageManager.GET_META_DATA);
            if (list != null && !list.isEmpty() && list.get(0).serviceInfo != null) {
                return new ComponentName(list.get(0).serviceInfo.packageName, list.get(0).serviceInfo.name).flattenToString();
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public static String resolveAssistActivity(Context ctx, String pkg) {
        try {
            Intent it = new Intent(Intent.ACTION_ASSIST).setPackage(pkg);
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(it, 0);
            if (ri != null && ri.activityInfo != null) {
                return new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name).flattenToString();
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public static String resolveAssistantComponent(Context ctx, String pkg) {
        String vis = resolveVoiceInteractionService(ctx, pkg);
        return !vis.isEmpty() ? vis : resolveAssistActivity(ctx, pkg);
    }

    public static boolean supportsSystemAssistant(Context ctx, String pkg) {
        return !resolveAssistantComponent(ctx, pkg).isEmpty();
    }

    private static String settingsCmdBase() {
        return Build.VERSION.SDK_INT >= 31 ? "settings --user current" : "settings --user 0";
    }

    private static String execPrivileged(String cmd, boolean useRoot, boolean useShizuku, long timeoutMs) {
        if (useRoot) {
            RootBridge.ExecResult rr = RootBridge.execRoot(cmd, timeoutMs);
            if (rr.ok) return rr.stdout;
        }
        if (useShizuku) {
            ShizukuBridge.ExecResult sr = ShizukuBridge.execShell(cmd, timeoutMs);
            if (sr.ok) return sr.stdout;
        }
        return null;
    }

    /**
     * 通过 Root (UID 0) / Shizuku (UID 2000) / 已持久授予的 WRITE_SECURE_SETTINGS 安全开启并保活无障碍服务，
     * 全面适配 Android 8.0 ~ Android 17（API 26–37）。
     */
    public static synchronized SetupReport enableAccessibilityViaShizuku(Context ctx) {
        if (isAccessibilityEnabled(ctx)) {
            return new SetupReport(true, "无障碍已运行中 ✓", "");
        }
        boolean rootOk = Prefs.isRootModeEnabled(ctx) && RootBridge.checkAndRequestRoot();
        boolean shizukuOk = ShizukuBridge.isGranted();
        boolean localWrite = hasWriteSecureSettings(ctx);

        if (!rootOk && !shizukuOk && !localWrite) {
            return new SetupReport(false, "未启用 Root/Shizuku 且无直写权限",
                    "请开启 Root 模式、授权 Shizuku，或点「解锁受限设置」后前往无障碍页手动开启。");
        }

        final String pkg = ctx.getPackageName();
        final int uid = Process.myUid();
        final ComponentName selfCn = new ComponentName(ctx, VolumeKeyAccessibilityService.class);
        final String fullComp = selfCn.flattenToString();
        final StringBuilder log = new StringBuilder();
        final String channel = rootOk ? "Root(UID 0)" : (shizukuOk ? "Shizuku" : "WRITE_SECURE");

        // 1. 一次性放行持久 WRITE_SECURE_SETTINGS + 解除受限设置 + 电池白名单 + 后台运行/弹窗放行
        if (rootOk || shizukuOk) {
            StringBuilder prep = new StringBuilder();
            prep.append("pm grant ").append(pkg).append(" android.permission.WRITE_SECURE_SETTINGS 2>/dev/null || true; ");
            if (Build.VERSION.SDK_INT >= 33) {
                prep.append("(appops set ").append(pkg).append(" ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null || ")
                        .append("cmd appops set --user 0 ").append(pkg).append(" ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null || true); ");
                if (rootOk) {
                    prep.append("cmd appops set --uid ").append(uid).append(" ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null || true; ");
                }
            }
            prep.append("appops set ").append(pkg).append(" RUN_IN_BACKGROUND allow 2>/dev/null || true; ");
            if (Build.VERSION.SDK_INT >= 28) {
                prep.append("appops set ").append(pkg).append(" RUN_ANY_IN_BACKGROUND allow 2>/dev/null || true; ");
                prep.append("am set-standby-bucket ").append(pkg).append(" active 2>/dev/null || true; ");
            }
            prep.append("appops set ").append(pkg).append(" SYSTEM_ALERT_WINDOW allow 2>/dev/null || true; ");
            prep.append("dumpsys deviceidle whitelist +").append(pkg).append(" 2>/dev/null || true; ");
            prep.append("echo prep_done");

            String prepOut = execPrivileged(prep.toString(), rootOk, shizukuOk, 4500);
            localWrite = hasWriteSecureSettings(ctx);
            log.append(channel).append("放行: ").append(prepOut != null ? "OK" : "PARTIAL")
                    .append(" (WRITE_SECURE=").append(localWrite ? "已授" : "未授").append(")\n");
        }

        // 2. 安全读取现有无障碍列表（空列表属于正常状态，绝不早退！）
        String rawList = readSecure(ctx, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (rawList.isEmpty() && (rootOk || shizukuOk)) {
            String out = execPrivileged(
                    settingsCmdBase() + " get secure enabled_accessibility_services 2>/dev/null || settings get secure enabled_accessibility_services 2>/dev/null",
                    rootOk, shizukuOk, 2500);
            if (out != null && !"null".equalsIgnoreCase(out.trim())) {
                rawList = out.trim();
            }
        }

        Set<String> others = new LinkedHashSet<>();
        boolean alreadyListed = false;
        if (!rawList.isEmpty() && !"null".equalsIgnoreCase(rawList)) {
            for (String item : rawList.split(":")) {
                String trimmed = item.trim();
                if (trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed)) continue;
                ComponentName cn = ComponentName.unflattenFromString(trimmed);
                if (cn == null) continue;
                if (selfCn.equals(cn)) {
                    alreadyListed = true;
                } else {
                    others.add(trimmed);
                }
            }
        }

        // 3. 仅僵尸绑定时先摘除等待 450ms，避免竞态
        if (alreadyListed && !VolumeKeyAccessibilityService.isRunning()) {
            String withoutSelf = TextUtils.join(":", others);
            writeA11ySettings(ctx, withoutSelf, others.isEmpty() ? 0 : 1, localWrite, rootOk, shizukuOk);
            log.append("清理僵尸绑定: 已摘除并等待 450ms\n");
            try { Thread.sleep(450); } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        List<String> finalList = new ArrayList<>(others);
        finalList.add(fullComp);
        String merged = TextUtils.join(":", finalList);
        boolean writeOk = writeA11ySettings(ctx, merged, 1, localWrite, rootOk, shizukuOk);
        log.append("写入无障碍列表(").append(finalList.size()).append("项): ")
                .append(writeOk ? "OK" : "FAIL").append('\n');

        // 4. 轮询等待连接（最长 3.6s），连上后额外复查 700ms 确认稳定
        boolean everConnected = false;
        for (int i = 0; i < 24; i++) {
            if (VolumeKeyAccessibilityService.isRunning()) {
                everConnected = true;
                break;
            }
            try { Thread.sleep(150); } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        if (everConnected) {
            try { Thread.sleep(700); } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        A11yState state = getAccessibilityState(ctx);
        log.append("连接复查: state=").append(state)
                .append(", everConnected=").append(everConnected)
                .append(", batteryWhitelist=").append(isIgnoringBatteryOptimizations(ctx));

        if (state == A11yState.RUNNING) {
            LogStore.ok("无障碍服务已通过 " + channel + " 稳定连接");
            return new SetupReport(true, "无障碍已通过 " + channel + " 稳定开启 ✓", log.toString());
        }

        if (rootOk || shizukuOk) {
            String diagCmd = (Build.VERSION.SDK_INT >= 33
                    ? ("echo ops=$(appops get " + pkg + " ACCESS_RESTRICTED_SETTINGS 2>/dev/null | tr '\\n' ' '); ")
                    : "")
                    + "echo cur=$(settings get secure enabled_accessibility_services 2>/dev/null); "
                    + "echo en=$(settings get secure accessibility_enabled 2>/dev/null)";
            String diag = execPrivileged(diagCmd, rootOk, shizukuOk, 2500);
            if (diag != null && !diag.isEmpty()) {
                log.append("\n系统现场: ").append(diag);
            }
        }

        LogStore.warn("无障碍开启未稳定：" + log.toString().replace("\n", " | "));

        String reason;
        if (Build.VERSION.SDK_INT < 33) {
            reason = "系统尚未绑定无障碍服务，请打开无障碍页手动切换一次开关，并允许应用后台运行。";
        } else if (everConnected) {
            reason = "无障碍刚连上即被系统主动断开（Android 13–17 侧载受限设置 / 厂商后台安全拦截）。\n"
                    + "请做两步永久解除：\n"
                    + "1. 点「解锁受限设置」→ 右上角 ⋮ → 允许受限制的设置；\n"
                    + "2. 点「后台不限制」设为允许后台高耗电，并在最近任务加锁。";
        } else {
            reason = "系统拦截了无障碍写入（Android 13–17 受限设置保护）。\n"
                    + "请点「解锁受限设置」→ 右上角 ⋮ → 允许受限制的设置，再点「打开无障碍页」手动打开一次即可。";
        }
        return new SetupReport(false, reason, log.toString());
    }

    private static boolean writeA11ySettings(Context ctx, String value, int enabledInt,
                                             boolean hasLocalPerm, boolean hasRoot, boolean hasShizuku) {
        boolean ok = false;
        if (hasLocalPerm && !hasRoot) {
            try {
                Settings.Secure.putString(ctx.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, value);
                Settings.Secure.putInt(ctx.getContentResolver(),
                        Settings.Secure.ACCESSIBILITY_ENABLED, enabledInt);
                ok = true;
            } catch (Throwable ignored) {}
        }
        if (!ok && (hasRoot || hasShizuku)) {
            String safeVal = value.replace("'", "");
            String base = settingsCmdBase();
            String putList = safeVal.isEmpty()
                    ? ("(" + base + " delete secure enabled_accessibility_services 2>/dev/null || settings delete secure enabled_accessibility_services 2>/dev/null || true)")
                    : ("(" + base + " put secure enabled_accessibility_services '" + safeVal + "' 2>/dev/null || settings put secure enabled_accessibility_services '" + safeVal + "')");
            String putEn = "(" + base + " put secure accessibility_enabled " + enabledInt + " 2>/dev/null || settings put secure accessibility_enabled " + enabledInt + ")";
            String out = execPrivileged(putList + " && " + putEn + " && echo ok", hasRoot, hasShizuku, 3000);
            ok = out != null;
        }
        if (!ok && hasLocalPerm) {
            try {
                Settings.Secure.putString(ctx.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, value);
                Settings.Secure.putInt(ctx.getContentResolver(),
                        Settings.Secure.ACCESSIBILITY_ENABLED, enabledInt);
                ok = true;
            } catch (Throwable ignored) {}
        }
        return ok;
    }

    public static SetupReport applyGoogleAssistantViaShizuku(Context ctx) {
        if (!hasPkg(ctx, PKG_GOOGLE)) {
            return new SetupReport(false, "未安装 Google App", "请先安装 com.google.android.googlequicksearchbox 后再试。");
        }
        boolean rootOk = Prefs.isRootModeEnabled(ctx) && RootBridge.checkAndRequestRoot();
        boolean shizukuOk = ShizukuBridge.isGranted();
        if (!rootOk && !shizukuOk) {
            return new SetupReport(false, "Shizuku / Root 未授权", "请先启动 Shizuku 或启用 Root 模式后再试。");
        }

        StringBuilder cmd = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 29) {
            cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT ").append(PKG_GOOGLE)
                    .append(" 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT ").append(PKG_GOOGLE)
                    .append(" 2>/dev/null || true); ");
        }
        cmd.append("settings put secure assistant ").append(GSA_VIS)
                .append(" && settings put secure voice_interaction_service ").append(GSA_VIS).append("; ")
                .append("echo assist=$(settings get secure assistant) vis=$(settings get secure voice_interaction_service)");

        String out = execPrivileged(cmd.toString(), rootOk, shizukuOk, 5000);
        boolean verified = (out != null && out.contains(PKG_GOOGLE)) || isGoogleDefaultAssistant(ctx);
        if (verified) {
            LogStore.ok("已将系统默认数字助理切换为 Google (" + (out != null ? out : "OK") + ")");
            return new SetupReport(true, "默认数字助理已设为 Google", out != null ? out : "");
        }
        LogStore.warn("写入默认助理后校验未命中 Google: " + out);
        return new SetupReport(false, "系统拦截或未立即生效，可点手动入口确认", out != null ? out : "");
    }

    public static boolean openBatteryOptimizationSettings(Context ctx) {
        Intent[] intents = new Intent[]{
                new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + ctx.getPackageName())),
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + ctx.getPackageName()))
        };
        for (Intent it : intents) {
            try {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(it);
                LogStore.info("已打开后台电池白名单设置（建议设为允许后台高耗电/无限制）");
                return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    public static boolean openAppDetailsForRestrictedUnlock(Context ctx) {
        try {
            Intent it = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.getPackageName()));
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(it);
            LogStore.info("已打开应用信息页：点右上角 ⋮ -> 允许受限制的设置");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean openSystemAssistantSettings(Context ctx) {
        Intent[] intents = new Intent[]{
                new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
                new Intent().setComponent(new ComponentName("com.android.settings", "com.android.settings.Settings$ManageAssistActivity")),
                new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + PKG_GOOGLE))
        };
        for (Intent it : intents) {
            try {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(it);
                LogStore.info("已打开系统默认助理设置页: " + (it.getAction() != null ? it.getAction() : it.getComponent()));
                return true;
            } catch (Throwable ignored) {}
        }
        LogStore.warn("当前系统未开放默认助理设置入口");
        return false;
    }

    public static boolean openAccessibilitySettings(Context ctx) {
        try {
            Intent it = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(it);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String readSecure(Context ctx, String key) {
        try {
            String v = Settings.Secure.getString(ctx.getContentResolver(), key);
            return v == null ? "" : v.trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static boolean hasPkg(Context ctx, String pkg) {
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
