package com.vynvoice.app.engine;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import com.vynvoice.app.core.LogStore;
import com.vynvoice.app.core.OemProfileRegistry;
import com.vynvoice.app.core.Prefs;
import com.vynvoice.app.core.RootBridge;
import com.vynvoice.app.core.ShizukuBridge;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Root 模式系统层直改引擎（安全可逆，自动备份原值，支持 Root / Shizuku 一键无损还原）：
 * 1. 系统层直改默认数字助理（ASSISTANT role + secure assistant/voice_interaction_service）与长按电源键直唤助理；
 *    针对 Android 8–17 与各主流品牌（OriginOS / HyperOS / ColorOS / HarmonyOS / MagicOS / One UI / AOSP 等）精准适配键位；
 *    - 小米澎湃 OS / MIUI 专属隔离：仅操作 system/long_press_power_key，绝不改写 global/power_button_long_press，
 *      避免与小米自研 PowerKeyRule / MiuiShortcutTriggerHelper 产生双轨冲突导致电源键短按锁屏异常或误弹关机菜单；
 * 2. 联动 RootPowerKeyWatcher（UID 0 底层实体电源键直通监听）：
 *    彻底解决 ColorOS 15 / OriginOS / HyperOS 国行等硬编码官方助手的 ROM 在冻结官方助手后，
 *    或选择非系统原生助理 AI（如 Muse 语音 / DeepSeek / Claude / 豆包 / 谷歌圈搜）时，长按电源键无反应的问题；
 * 3. 系统层安全冻结/恢复本机官方自带语音助手（仅针对 safeFreezeAssistantPkgs，使用可逆 pm disable-user，绝不删包）；
 * 4. 一键无损还原（支持临时 Root 失效后自动降级走 Shizuku UID 2000 还原）：
 *    停止底层电源键监听、恢复全部已冻结官方助手，并写回备份/安全原厂键值（HyperOS 永不 settings delete 电源键项）。
 */
public final class RootSystemPatcher {

    public static final class PatchResult {
        public final boolean ok;
        public final String summary;
        public final String detail;

        public PatchResult(boolean ok, String summary, String detail) {
            this.ok = ok;
            this.summary = summary;
            this.detail = detail;
        }
    }

    private static final class PrivExecResult {
        final boolean ok;
        final String channel;
        final String stdout;
        final String stderr;
        final String summary;

        PrivExecResult(boolean ok, String channel, String stdout, String stderr, String summary) {
            this.ok = ok;
            this.channel = channel;
            this.stdout = stdout == null ? "" : stdout;
            this.stderr = stderr == null ? "" : stderr;
            this.summary = summary == null ? "" : summary;
        }
    }

    private RootSystemPatcher() {}

    /**
     * 检测本机当前处于冻结/禁用状态的官方语音助手包（兼容通过本应用或外部工具冻结的情况）。
     */
    public static Set<String> findDisabledOfficialAssistants(Context ctx, OemProfileRegistry.OemProfile oem) {
        Set<String> disabled = new LinkedHashSet<>();
        if (ctx == null || oem == null) return disabled;
        PackageManager pm = ctx.getPackageManager();
        for (String pkg : oem.safeFreezeAssistantPkgs) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                int state = pm.getApplicationEnabledSetting(pkg);
                boolean isDisabled = !ai.enabled
                        || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                        || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                        || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
                if (isDisabled) {
                    disabled.add(pkg);
                }
            } catch (Throwable ignored) {}
        }
        return disabled;
    }

    /**
     * 合并本应用记录与系统真实状态，获取全部已冻结官方助手包。
     */
    public static Set<String> getEffectiveFrozenPackages(Context ctx, OemProfileRegistry.OemProfile oem) {
        Set<String> merged = new LinkedHashSet<>(Prefs.getRootFrozenPackages(ctx));
        merged.addAll(findDisabledOfficialAssistants(ctx, oem));
        return merged;
    }

    /**
     * 免提权检测当前系统电源键是否仍残留被修改/污染状态（供临时 Root 失效或无备份时在 UI 显示快捷还原入口）。
     */
    public static boolean hasDetectablePowerKeyOverride(Context ctx, OemProfileRegistry.OemProfile oem) {
        if (ctx == null || oem == null) return false;
        try {
            if ("HyperOS".equals(oem.romFamily)) {
                String globalPwr = Settings.Global.getString(ctx.getContentResolver(), "power_button_long_press");
                String miPwr = Settings.System.getString(ctx.getContentResolver(), "long_press_power_key");
                if ("5".equals(trimSafe(globalPwr)) || "launch_google_search".equals(trimSafe(miPwr))) {
                    return true;
                }
                String dur = Settings.Global.getString(ctx.getContentResolver(), "power_button_long_press_duration_ms");
                if (isCorruptedTinyTimeout(dur)) {
                    return true;
                }
                String lpt = Settings.Secure.getString(ctx.getContentResolver(), "long_press_timeout");
                if (isMissingOrCorruptedTinyTimeout(lpt)) {
                    return true;
                }
            } else {
                String globalPwr = Settings.Global.getString(ctx.getContentResolver(), "power_button_long_press");
                if ("5".equals(trimSafe(globalPwr))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /**
     * 判断当前选定的 AI 目标是否已真实作为 Android 系统默认数字助理（用于 AOSP / 国际版防重复双触发）。
     */
    public static boolean isTargetCurrentlySystemDefaultAssistant(Context ctx, String targetId) {
        if (ctx == null || targetId == null || targetId.isEmpty() || Prefs.TARGET_NONE.equals(targetId)) {
            return false;
        }
        // 谷歌圈搜需要走专用 CSService/VIS 圈选参数，常规长按电源键系统助理不会直接拉起圈选
        if (Prefs.TARGET_CTS.equals(targetId)) {
            return false;
        }
        AiTargetCatalog.AiItem item = AiTargetCatalog.find(targetId);
        if (item.systemBuiltIn) {
            return AssistantSetupHelper.isGoogleDefaultAssistant(ctx);
        }
        String pkg = item.findInstalledPackage(ctx);
        if (pkg.isEmpty() || !AssistantSetupHelper.supportsSystemAssistant(ctx, pkg)) {
            return false;
        }
        return AssistantSetupHelper.isPackageDefaultAssistant(ctx, pkg);
    }

    /**
     * 系统层一键写入默认数字助理 + 长按电源键直接唤起首选 AI（自动适配当前品牌与 Android 版本）。
     */
    public static PatchResult applySystemAssistantAndPowerKey(Context ctx, String targetId) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限（请检查 Magisk / KernelSU / APatch 授权）", "");
        }

        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        AiTargetCatalog.AiItem item = AiTargetCatalog.find(targetId);
        boolean patchPowerKey = Prefs.isRootPatchPowerKey(ctx);

        // 1. 确定写入系统默认数字助理的包名与组件：
        //    - 若所选 AI 自身声明了系统助理能力（如 Google / ChatGPT / Grok / Perplexity 等），直接写入该 AI；
        //    - 若所选 AI 未声明系统助理（如 Muse 语音 / DeepSeek / Claude / 豆包 / 谷歌圈搜），
        //      在「直唤默认 AI」模式下仍写入电源键配置并启用 Root 底层电源键直通直唤该 AI（不因缺少 Google 而失败）。
        String targetPkg = "";
        String targetVis = "";
        String targetAssist = "";
        String systemAssistLabel = "";
        boolean targetSupportsNativeAssist = false;

        if (!item.systemBuiltIn && !Prefs.TARGET_NONE.equals(targetId)) {
            String candidatePkg = item.findInstalledPackage(ctx);
            if (!candidatePkg.isEmpty() && AssistantSetupHelper.supportsSystemAssistant(ctx, candidatePkg)) {
                targetPkg = candidatePkg;
                targetVis = AssistantSetupHelper.resolveVoiceInteractionService(ctx, targetPkg);
                targetAssist = !targetVis.isEmpty() ? targetVis : AssistantSetupHelper.resolveAssistActivity(ctx, targetPkg);
                systemAssistLabel = item.shortName;
                targetSupportsNativeAssist = true;
            }
        }
        if (targetPkg.isEmpty() && AssistantSetupHelper.hasPkg(ctx, AssistantSetupHelper.PKG_GOOGLE)) {
            targetPkg = AssistantSetupHelper.PKG_GOOGLE;
            targetVis = AssistantSetupHelper.resolveVoiceInteractionService(ctx, targetPkg);
            if (targetVis.isEmpty()) targetVis = AssistantSetupHelper.GSA_VIS;
            targetAssist = targetVis;
            systemAssistLabel = "Google / Gemini";
            targetSupportsNativeAssist = item.systemBuiltIn;
        }

        if (targetPkg.isEmpty() && !patchPowerKey) {
            return new PatchResult(false,
                    item.shortName + " 未声明系统助理接口且本机未安装 Google App（建议切回「直唤默认 AI」走底层电源键直通）",
                    "");
        }

        // 2. 首次修改前自动增量备份原系统值（含 ASSISTANT role 与各 ROM 电源键原值，一键无损还原）
        backupMissingSystemKeys(ctx, oem.romFamily);

        StringBuilder cmd = new StringBuilder();
        if (!targetPkg.isEmpty()) {
            // Android 10+ (API 29+) 写入 ASSISTANT Role
            if (Build.VERSION.SDK_INT >= 29) {
                String safePkg = sanitizeShellSingleQuoted(targetPkg);
                cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT '")
                        .append(safePkg)
                        .append("' 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT '")
                        .append(safePkg).append("' 2>/dev/null || true); ");
            }
            // 全版本 Android 8–17 写入 secure assistant（显式指定 --user 0 兼容小米双开/多用户）
            if (!targetVis.isEmpty()) {
                appendSettingsPut(cmd, "secure", "assistant", targetVis);
                appendSettingsPut(cmd, "secure", "voice_interaction_service", targetVis);
            } else if (!targetAssist.isEmpty()) {
                appendSettingsPut(cmd, "secure", "assistant", targetAssist);
                appendSettingsDelete(cmd, "secure", "voice_interaction_service");
            } else {
                appendSettingsPut(cmd, "secure", "assistant", targetPkg);
                appendSettingsDelete(cmd, "secure", "voice_interaction_service");
            }
            appendSettingsPut(cmd, "secure", "assist_structure_enabled", "1");
            appendSettingsPut(cmd, "secure", "assist_screenshot_enabled", "1");
        }

        boolean hyperOsTimeoutWasBroken = false;
        if ("HyperOS".equals(oem.romFamily) && patchPowerKey) {
            try {
                String lptNow = Settings.Secure.getString(ctx.getContentResolver(), "long_press_timeout");
                hyperOsTimeoutWasBroken = isMissingOrCorruptedTinyTimeout(lptNow);
            } catch (Throwable ignored) {}
        }

        if (patchPowerKey) {
            cmd.append(buildEnablePowerKeyAssistantCmd(oem.romFamily));
        }

        cmd.append("echo assist=$(").append(settingsGetExpr("secure", "assistant")).append("); ");
        cmd.append("echo vis=$(").append(settingsGetExpr("secure", "voice_interaction_service")).append("); ");
        cmd.append("echo pwr=$(").append(settingsGetExpr("global", "power_button_long_press")).append(")");
        if ("HyperOS".equals(oem.romFamily)) {
            cmd.append("; echo mi_pwr=$(").append(settingsGetExpr("system", "long_press_power_key")).append(")");
            cmd.append("; echo lpt=$(").append(settingsGetExpr("secure", "long_press_timeout")).append(")");
        } else if ("ColorOS".equals(oem.romFamily)) {
            cmd.append("; echo oplus_q=$(").append(settingsGetExpr("system", "quick_turn_on_voice_assistant")).append(")");
        }

        RootBridge.ExecResult r = RootBridge.execRoot(cmd.toString(), 6000);
        boolean assistOk = targetPkg.isEmpty()
                || (r.ok && (r.stdout.contains(targetPkg) || AssistantSetupHelper.isPackageDefaultAssistant(ctx, targetPkg)));

        // 同步启动或关闭 Root 底层物理电源键直通监听
        if (patchPowerKey) {
            RootPowerKeyWatcher.syncState(ctx);
        } else {
            RootPowerKeyWatcher.stop();
        }

        if (r.ok && assistOk) {
            String targetName = !Prefs.TARGET_NONE.equals(targetId) ? item.shortName : systemAssistLabel;
            String summary;
            if (patchPowerKey) {
                summary = targetSupportsNativeAssist
                        ? ("Root 已直改为 " + targetName + "（含长按电源键底层直通）")
                        : ("Root 电源键底层直通已生效 → 长按电源键直唤 " + targetName);
                if (hyperOsTimeoutWasBroken) {
                    summary += "；已补齐系统长按延迟 400ms（如仍秒弹请重启一次生效）";
                }
            } else {
                summary = "Root 已直改默认助理为 " + systemAssistLabel + "（保留原厂电源键）";
            }
            LogStore.ok("[Root 系统层] " + summary + " (" + r.stdout.replace("\n", " · ") + ")");
            return new PatchResult(true, summary, r.stdout);
        }
        LogStore.warn("[Root 系统层] 写入未完全命中：" + r.summary());
        return new PatchResult(false, "系统层写入返回异常：" + r.summary(), r.stdout + "\n" + r.stderr);
    }

    /**
     * 系统层安全冻结或恢复本机官方语音助手（仅操作 safeFreezeAssistantPkgs，使用可逆 pm disable-user）。
     * 冻结后若已开启「直唤默认 AI」，自动确保电源键处于助理模式并拉起 RootPowerKeyWatcher 底层电源键直通，
     * 彻底杜绝 ColorOS / OriginOS / HyperOS 冻结官方助手后长按电源键无反应的问题！
     */
    public static PatchResult toggleFreezeOfficialAssistant(Context ctx) {
        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        Set<String> alreadyFrozen = getEffectiveFrozenPackages(ctx, oem);
        if (!alreadyFrozen.isEmpty()) {
            return restoreFrozenOfficialAssistants(ctx);
        }
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }

        List<String> targets = new ArrayList<>();
        for (String pkg : oem.safeFreezeAssistantPkgs) {
            if (AssistantSetupHelper.hasPkg(ctx, pkg)) {
                targets.add(pkg);
            }
        }
        if (targets.isEmpty()) {
            return new PatchResult(false, "未检测到可安全冻结的 " + oem.officialAssistantName + " 包", "");
        }

        // 先增量备份原系统电源键/助理键值，若策略为「直唤默认 AI」同时确保电源键设为助手模式（释放不锁屏）
        backupMissingSystemKeys(ctx, oem.romFamily);
        boolean patchPowerKey = Prefs.isRootPatchPowerKey(ctx);
        if (patchPowerKey) {
            String pwrCmd = buildEnablePowerKeyAssistantCmd(oem.romFamily);
            if (!pwrCmd.isEmpty()) {
                RootBridge.execRoot(pwrCmd, 4000);
            }
        }

        Set<String> frozenNow = new LinkedHashSet<>();
        StringBuilder detail = new StringBuilder();
        for (String pkg : targets) {
            RootBridge.ExecResult r = RootBridge.execRoot(
                    "am force-stop " + pkg + " 2>/dev/null; pm disable-user --user 0 " + pkg, 4000);
            detail.append(pkg).append(": ").append(r.ok ? "已冻结" : r.summary()).append('\n');
            if (r.ok || r.stdout.contains("disabled")) {
                frozenNow.add(pkg);
            }
        }
        if (!frozenNow.isEmpty()) {
            Prefs.setRootFrozenPackages(ctx, frozenNow);
            if (patchPowerKey) {
                RootPowerKeyWatcher.syncState(ctx);
            }
            String chosenAi = AiTargetCatalog.shortName(Prefs.getInterceptReplaceTarget(ctx));
            LogStore.ok("[Root 系统层] 已安全冻结官方助手(" + frozenNow.size() + "个): " + frozenNow
                    + (patchPowerKey ? "，已联动开启 Root 电源键底层直通 -> " + chosenAi : ""));
            String msg = patchPowerKey
                    ? ("已冻结 " + oem.officialAssistantName + "，并启用 Root 电源键直通 → 长按电源键直唤 " + chosenAi)
                    : ("已安全冻结 " + oem.officialAssistantName + "（" + frozenNow.size() + " 个包，随时可一键恢复）");
            return new PatchResult(true, msg, detail.toString());
        }
        LogStore.warn("[Root 系统层] 冻结官方助手失败: " + detail);
        return new PatchResult(false, "冻结失败：" + detail, detail.toString());
    }

    /**
     * 恢复已冻结官方助手：优先使用 Root，若临时 Root 已失效则自动降级走 Shizuku (UID 2000)。
     */
    public static PatchResult restoreFrozenOfficialAssistants(Context ctx) {
        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        Set<String> frozen = getEffectiveFrozenPackages(ctx, oem);
        if (frozen.isEmpty()) {
            Prefs.clearRootFrozenPackages(ctx);
            return new PatchResult(true, "当前没有被冻结的官方助手", "");
        }
        boolean canRoot = RootBridge.isGrantedCached() || (RootBridge.hasSuBinary() && RootBridge.checkAndRequestRoot());
        boolean canShizuku = ShizukuBridge.isGranted();
        if (!canRoot && !canShizuku) {
            return new PatchResult(false, "未获得 Root 或 Shizuku 权限（临时 Root 失效时可启动 Shizuku 恢复）", "");
        }

        StringBuilder detail = new StringBuilder();
        boolean allOk = true;
        String usedChannel = canRoot ? "Root" : "Shizuku";
        for (String pkg : frozen) {
            PrivExecResult r = execPrivileged(
                    "(pm enable --user 0 " + pkg + " 2>/dev/null || pm enable " + pkg + ")",
                    canRoot, canShizuku, 4000);
            usedChannel = r.channel;
            boolean pkgOk = r.ok || r.stdout.contains("enabled");
            if (!pkgOk) allOk = false;
            detail.append(pkg).append(": ").append(pkgOk ? "已恢复" : r.summary).append('\n');
        }
        if (allOk) {
            Prefs.clearRootFrozenPackages(ctx);
            LogStore.ok("[" + usedChannel + "] 已恢复全部已冻结官方助手: " + frozen);
            return new PatchResult(true, "已通过 " + usedChannel + " 恢复官方语音助手（" + frozen.size() + " 个包）", detail.toString());
        }
        LogStore.warn("[" + usedChannel + "] 部分官方助手未能恢复: " + detail);
        return new PatchResult(false, "部分官方助手恢复失败，请重试", detail.toString());
    }

    /**
     * 一键无损还原（支持临时 Root 失效后自动降级走 Shizuku）：
     * 1. 停止 Root 底层电源键监听；
     * 2. 恢复全部已冻结的官方助手；
     * 3. 写回修改前备份的 Role / 默认助理 / 长按电源键键值；
     *    - HyperOS 绝不对电源键执行 settings delete，且在无备份或旧版残留 5 / launch_google_search 时强制写回原厂安全值（1 / none）并自愈异常长按时长；
     * 4. 仅在系统写入确认成功时清理本地备份，失败时保留备份以便重试。
     */
    public static PatchResult rollbackAllRootChanges(Context ctx) {
        RootPowerKeyWatcher.stop();

        boolean canRoot = RootBridge.isGrantedCached() || (RootBridge.hasSuBinary() && RootBridge.checkAndRequestRoot());
        boolean canShizuku = ShizukuBridge.isGranted();
        if (!canRoot && !canShizuku) {
            return new PatchResult(false,
                    "未获得 Root 或 Shizuku 权限（若临时 Root 重启后失效，开启 Shizuku 同样可一键无损还原）", "");
        }

        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        StringBuilder detail = new StringBuilder();
        String usedChannel = canRoot ? "Root" : "Shizuku";

        // 1. 恢复全部已冻结官方助手（含本应用记录与系统实际禁用状态）
        Set<String> frozen = getEffectiveFrozenPackages(ctx, oem);
        boolean unfreezeOk = true;
        for (String pkg : frozen) {
            PrivExecResult r = execPrivileged(
                    "(pm enable --user 0 " + pkg + " 2>/dev/null || pm enable " + pkg + ")",
                    canRoot, canShizuku, 4000);
            usedChannel = r.channel;
            boolean pkgOk = r.ok || r.stdout.contains("enabled");
            if (!pkgOk) unfreezeOk = false;
            detail.append("enable ").append(pkg).append(": ").append(pkgOk ? "OK" : r.summary).append('\n');
        }
        if (unfreezeOk) {
            Prefs.clearRootFrozenPackages(ctx);
        }

        // 2. 构造系统配置还原命令（无备份时也对各 OEM 电源键与官方助理提供安全兜底）
        boolean hasBackup = Prefs.hasRootBackup(ctx);
        String fallbackPkg = "";
        String fallbackVis = "";
        if (!hasBackup && !oem.detectedInstalledOfficialPkgs.isEmpty()) {
            for (String p : oem.detectedInstalledOfficialPkgs) {
                if (AssistantSetupHelper.supportsSystemAssistant(ctx, p)) {
                    fallbackPkg = p;
                    fallbackVis = AssistantSetupHelper.resolveVoiceInteractionService(ctx, p);
                    break;
                }
            }
        }

        String restoreCmd = buildRollbackSettingsCmd(
                oem.romFamily,
                Build.VERSION.SDK_INT,
                hasBackup,
                Prefs.getRootBackupValue(ctx, "role_assistant"),
                Prefs.getRootBackupValue(ctx, "assistant"),
                Prefs.getRootBackupValue(ctx, "voice_interaction_service"),
                Prefs.getRootBackupValue(ctx, "power_button_long_press"),
                Prefs.getRootBackupValue(ctx, "long_press_power_key"),
                Prefs.getRootBackupValue(ctx, "quick_turn_on_voice_assistant"),
                Prefs.getRootBackupValue(ctx, "oplus_customize_power_key_long_press"),
                Prefs.getRootBackupValue(ctx, "vivo_power_key_long_press_type"),
                Prefs.getRootBackupValue(ctx, "function_key_config_longpress_type"),
                fallbackPkg,
                fallbackVis
        );

        boolean hyperOsTimeoutWasBroken = false;
        if ("HyperOS".equals(oem.romFamily)) {
            try {
                String lptNow = Settings.Secure.getString(ctx.getContentResolver(), "long_press_timeout");
                hyperOsTimeoutWasBroken = isMissingOrCorruptedTinyTimeout(lptNow);
            } catch (Throwable ignored) {}
        }

        boolean settingsOk = true;
        if (!restoreCmd.isEmpty()) {
            String fullCmd = restoreCmd + "echo restore_done";
            PrivExecResult r = execPrivileged(fullCmd, canRoot, canShizuku, 6000);
            usedChannel = r.channel;
            settingsOk = r.ok && r.stdout.contains("restore_done");
            detail.append("restore_settings(").append(usedChannel).append("): ")
                    .append(settingsOk ? "OK" : r.summary);
        }

        if (unfreezeOk && settingsOk) {
            Prefs.clearRootBackups(ctx);
            String msg;
            if ("HyperOS".equals(oem.romFamily)) {
                msg = hyperOsTimeoutWasBroken
                        ? ("已通过 " + usedChannel + " 还原小米电源键并修复缺失的长按延迟（400ms），建议重启一次手机彻底生效")
                        : ("已通过 " + usedChannel + " 还原小米电源键与系统改动（建议重启一次手机彻底生效）");
            } else {
                msg = "已通过 " + usedChannel + " 还原全部系统改动与官方助手";
            }
            LogStore.ok("[" + usedChannel + " 系统还原] " + msg + " | " + detail.toString().replace("\n", " · "));
            return new PatchResult(true, msg, detail.toString());
        }
        LogStore.warn("[" + usedChannel + " 系统还原] 未完全成功（已保留备份可重试）: " + detail);
        return new PatchResult(false, "还原未完全成功，已保留备份，请检查权限后重试", detail.toString());
    }

    /**
     * 生成各品牌 ROM 长按电源键写入命令（package-private 便于纯 Java 离线单元测试）。
     */
    static String buildEnablePowerKeyAssistantCmd(String romFamily) {
        StringBuilder cmd = new StringBuilder();
        if ("HyperOS".equals(romFamily)) {
            // 小米澎湃 OS / MIUI 专属安全策略：
            // 1. 先自愈缺失（null）或异常极小（<150ms）的 secure/long_press_timeout（补写 400ms），
            //    避免小米 MiuiShortcutTriggerHelper 兜底读出 0ms 导致开启长按电源键后轻碰就瞬间触发长按；
            // 2. 若存在旧版残留的 global/power_button_long_press=5，自动清理回 1，绝不主动写入 5；
            // 3. 仅写入小米系统快捷手势键 system/long_press_power_key=launch_google_search。
            appendHyperOsTimeoutHealCmd(cmd);
            cmd.append("cur_gp=$(settings get global power_button_long_press 2>/dev/null); ")
                    .append("[ \"$cur_gp\" = \"5\" ] && (settings put global power_button_long_press 1 2>/dev/null || true) || true; ");
            appendSettingsPut(cmd, "system", "long_press_power_key", "launch_google_search");
            return cmd.toString();
        }

        // AOSP Android 12–17 标准：长按电源键触发数字助理 (5 = LONG_PRESS_POWER_ASSISTANT)
        appendSettingsPut(cmd, "global", "power_button_long_press", "5");

        // 各主流品牌 ROM 专属长按电源键系统项适配（确保 0.5s 长按由系统按助手手势消费，松手不锁屏、不弹关机菜单）
        if ("ColorOS".equals(romFamily)) {
            appendSettingsPut(cmd, "system", "quick_turn_on_voice_assistant", "1");
            appendSettingsPut(cmd, "secure", "oplus_customize_power_key_long_press", "1");
        } else if ("OriginOS".equals(romFamily) || "FuntouchOS".equals(romFamily)) {
            appendSettingsPut(cmd, "secure", "vivo_power_key_long_press_type", "1");
        } else if ("OneUI".equals(romFamily)) {
            appendSettingsPut(cmd, "global", "function_key_config_longpress_type", "0");
        }
        return cmd.toString();
    }

    /**
     * 生成一键还原命令（package-private 便于离线单元测试全覆盖）。
     */
    static String buildRollbackSettingsCmd(
            String romFamily,
            int sdkInt,
            boolean hasAnyBackup,
            String origRole,
            String origAssist,
            String origVis,
            String origPowerLong,
            String origMiLongPower,
            String origOplusQuick,
            String origOplusPwr,
            String origVivoPwr,
            String origOneUiPwr,
            String fallbackOfficialPkg,
            String fallbackOfficialVis) {
        StringBuilder cmd = new StringBuilder();

        // 1. 还原 Android 10+ ASSISTANT Role（兼容新备份 role_assistant、旧版仅备份 assistant、及无备份兜底）
        if (sdkInt >= 29) {
            if (origRole != null) {
                String cleanRole = sanitizeShellSingleQuoted(origRole);
                if (!isBlankOrNull(cleanRole) && cleanRole.contains(".")) {
                    appendAddAssistantRole(cmd, cleanRole);
                } else {
                    appendClearAssistantRole(cmd);
                }
            } else {
                String pkgFromAssist = extractPkgFromComponent(origAssist);
                if (!pkgFromAssist.isEmpty()) {
                    appendAddAssistantRole(cmd, pkgFromAssist);
                } else if (origAssist != null) {
                    appendClearAssistantRole(cmd);
                } else if (!hasAnyBackup && !isBlankOrNull(fallbackOfficialPkg)) {
                    appendAddAssistantRole(cmd, sanitizeShellSingleQuoted(fallbackOfficialPkg));
                }
            }
        }

        // 2. 还原默认助理与语音交互服务
        if (origAssist != null) {
            appendRestoreSetting(cmd, "secure", "assistant", origAssist);
        } else if (!hasAnyBackup && !isBlankOrNull(fallbackOfficialVis)) {
            appendSettingsPut(cmd, "secure", "assistant", fallbackOfficialVis);
        }
        if (origVis != null) {
            appendRestoreSetting(cmd, "secure", "voice_interaction_service", origVis);
        } else if (!hasAnyBackup && !isBlankOrNull(fallbackOfficialVis)) {
            appendSettingsPut(cmd, "secure", "voice_interaction_service", fallbackOfficialVis);
        }

        // 3. 还原电源键策略（HyperOS 专项防删键 + 自动修复旧版 v2.0.1 残留污染与异常时长）
        if ("HyperOS".equals(romFamily)) {
            String trimmedGlobal = trimSafe(origPowerLong);
            String safeGlobalPwr = (!isBlankOrNull(trimmedGlobal) && !"5".equals(trimmedGlobal) && isDigits(trimmedGlobal))
                    ? trimmedGlobal : "1";
            appendSettingsPut(cmd, "global", "power_button_long_press", safeGlobalPwr);

            String trimmedMi = trimSafe(origMiLongPower);
            String safeMiPwr = ("launch_voice_assistant".equals(trimmedMi) || "none".equals(trimmedMi))
                    ? trimmedMi : "none";
            appendSettingsPut(cmd, "system", "long_press_power_key", safeMiPwr);

            // 自愈缺失（null）或异常极小（<150ms）的长按时长，避免小米 MiuiShortcutTriggerHelper
            // 兜底返回 mDefaultLongPressTimeOut=0 导致电源键轻碰即触发长按、无法短按锁屏
            appendHyperOsTimeoutHealCmd(cmd);
        } else {
            if (origPowerLong != null) {
                appendRestoreSetting(cmd, "global", "power_button_long_press", origPowerLong);
            } else if (!hasAnyBackup) {
                cmd.append("cur_pwr=$(settings get global power_button_long_press 2>/dev/null); ")
                        .append("[ \"$cur_pwr\" = \"5\" ] && settings put global power_button_long_press 1 2>/dev/null || true; ");
            }

            if ("ColorOS".equals(romFamily)) {
                if (origOplusQuick != null) {
                    appendRestoreSetting(cmd, "system", "quick_turn_on_voice_assistant", origOplusQuick);
                } else if (!hasAnyBackup) {
                    appendSettingsPut(cmd, "system", "quick_turn_on_voice_assistant", "0");
                }
                if (origOplusPwr != null) {
                    appendRestoreSetting(cmd, "secure", "oplus_customize_power_key_long_press", origOplusPwr);
                } else if (!hasAnyBackup) {
                    appendSettingsPut(cmd, "secure", "oplus_customize_power_key_long_press", "0");
                }
            } else if ("OriginOS".equals(romFamily) || "FuntouchOS".equals(romFamily)) {
                if (origVivoPwr != null) {
                    appendRestoreSetting(cmd, "secure", "vivo_power_key_long_press_type", origVivoPwr);
                } else if (!hasAnyBackup) {
                    appendSettingsPut(cmd, "secure", "vivo_power_key_long_press_type", "0");
                }
            } else if ("OneUI".equals(romFamily)) {
                if (origOneUiPwr != null) {
                    appendRestoreSetting(cmd, "global", "function_key_config_longpress_type", origOneUiPwr);
                } else if (!hasAnyBackup) {
                    appendSettingsPut(cmd, "global", "function_key_config_longpress_type", "1");
                }
            }
        }
        return cmd.toString();
    }

    /**
     * 逐键增量备份：仅备份尚未记录过的系统原值，绝不覆盖首次保存的原始备份，
     * 同时兼容从旧版本升级后补齐 role_assistant / HyperOS / ColorOS 等专属键值。
     */
    private static void backupMissingSystemKeys(Context ctx, String romFamily) {
        StringBuilder q = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 29 && Prefs.getRootBackupValue(ctx, "role_assistant") == null) {
            q.append("echo K_role_assistant=$(cmd role get-role-holders --user 0 android.app.role.ASSISTANT 2>/dev/null | head -n 1); ");
        }
        appendQueryIfNotBackedUp(ctx, q, "assistant", "secure", "assistant");
        appendQueryIfNotBackedUp(ctx, q, "voice_interaction_service", "secure", "voice_interaction_service");
        appendQueryIfNotBackedUp(ctx, q, "power_button_long_press", "global", "power_button_long_press");

        if ("HyperOS".equals(romFamily)) {
            appendQueryIfNotBackedUp(ctx, q, "long_press_power_key", "system", "long_press_power_key");
        } else if ("ColorOS".equals(romFamily)) {
            appendQueryIfNotBackedUp(ctx, q, "quick_turn_on_voice_assistant", "system", "quick_turn_on_voice_assistant");
            appendQueryIfNotBackedUp(ctx, q, "oplus_customize_power_key_long_press", "secure", "oplus_customize_power_key_long_press");
        } else if ("OriginOS".equals(romFamily) || "FuntouchOS".equals(romFamily)) {
            appendQueryIfNotBackedUp(ctx, q, "vivo_power_key_long_press_type", "secure", "vivo_power_key_long_press_type");
        } else if ("OneUI".equals(romFamily)) {
            appendQueryIfNotBackedUp(ctx, q, "function_key_config_longpress_type", "global", "function_key_config_longpress_type");
        }

        if (q.length() == 0) return;

        RootBridge.ExecResult r = RootBridge.execRoot(q.toString(), 4000);
        if (r.ok && !r.stdout.isEmpty()) {
            boolean savedAny = false;
            for (String line : r.stdout.split("\n")) {
                if (!line.startsWith("K_")) continue;
                int eq = line.indexOf('=');
                if (eq > 2) {
                    String key = line.substring(2, eq).trim();
                    String val = line.substring(eq + 1).trim();
                    if (Prefs.getRootBackupValue(ctx, key) == null) {
                        Prefs.setRootBackupValue(ctx, key, val);
                        savedAny = true;
                    }
                }
            }
            if (savedAny) {
                Prefs.setHasRootBackup(ctx, true);
            }
        }
    }

    private static PrivExecResult execPrivileged(String cmd, boolean canRoot, boolean canShizuku, long timeoutMs) {
        if (canRoot) {
            RootBridge.ExecResult rr = RootBridge.execRoot(cmd, timeoutMs);
            if (rr.ok || !canShizuku) {
                return new PrivExecResult(rr.ok, "Root", rr.stdout, rr.stderr, rr.summary());
            }
        }
        if (canShizuku) {
            ShizukuBridge.ExecResult sr = ShizukuBridge.execShell(cmd, timeoutMs);
            return new PrivExecResult(sr.ok, "Shizuku", sr.stdout, sr.stderr, sr.summary());
        }
        return new PrivExecResult(false, "无权限", "", "", "Root 与 Shizuku 均不可用");
    }

    private static void appendQueryIfNotBackedUp(Context ctx, StringBuilder q,
                                                 String bakKey, String ns, String sysKey) {
        if (Prefs.getRootBackupValue(ctx, bakKey) != null) return;
        q.append("echo K_").append(bakKey).append("=$(")
                .append(settingsGetExpr(ns, sysKey)).append("); ");
    }

    private static String settingsGetExpr(String ns, String key) {
        if ("global".equals(ns)) {
            return "settings get global " + key + " 2>/dev/null";
        }
        return "settings --user 0 get " + ns + " " + key + " 2>/dev/null || settings get " + ns + " " + key + " 2>/dev/null";
    }

    private static void appendSettingsPut(StringBuilder cmd, String ns, String key, String val) {
        String safe = sanitizeShellSingleQuoted(val);
        if ("global".equals(ns)) {
            cmd.append("settings put global ").append(key).append(" '").append(safe).append("' 2>/dev/null || true; ");
        } else {
            cmd.append("(settings --user 0 put ").append(ns).append(' ').append(key)
                    .append(" '").append(safe).append("' 2>/dev/null || settings put ")
                    .append(ns).append(' ').append(key).append(" '").append(safe)
                    .append("' 2>/dev/null || true); ");
        }
    }

    private static void appendSettingsDelete(StringBuilder cmd, String ns, String key) {
        if ("global".equals(ns)) {
            cmd.append("settings delete global ").append(key).append(" 2>/dev/null || true; ");
        } else {
            cmd.append("(settings --user 0 delete ").append(ns).append(' ').append(key)
                    .append(" 2>/dev/null || settings delete ").append(ns).append(' ').append(key)
                    .append(" 2>/dev/null || true); ");
        }
    }

    private static void appendRestoreSetting(StringBuilder cmd, String ns, String key, String val) {
        if (val == null) return;
        if (isBlankOrNull(val)) {
            appendSettingsDelete(cmd, ns, key);
        } else {
            appendSettingsPut(cmd, ns, key, val);
        }
    }

    private static void appendAddAssistantRole(StringBuilder cmd, String pkg) {
        String safePkg = sanitizeShellSingleQuoted(pkg);
        cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT '").append(safePkg)
                .append("' 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT '").append(safePkg)
                .append("' 2>/dev/null || true); ");
    }

    private static void appendClearAssistantRole(StringBuilder cmd) {
        cmd.append("(cmd role clear-role-holders --user 0 android.app.role.ASSISTANT 2>/dev/null || ")
                .append("cmd role clear-role-holders android.app.role.ASSISTANT 2>/dev/null || true); ");
    }

    private static String extractPkgFromComponent(String comp) {
        if (isBlankOrNull(comp)) return "";
        int slash = comp.indexOf('/');
        String pkg = sanitizeShellSingleQuoted(slash > 0 ? comp.substring(0, slash) : comp);
        return pkg.contains(".") ? pkg : "";
    }

    private static String sanitizeShellSingleQuoted(String s) {
        if (s == null) return "";
        return s.replace("'", "").replace("\r", "").replace("\n", "").trim();
    }

    private static String trimSafe(String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean isBlankOrNull(String s) {
        if (s == null) return true;
        String t = s.trim();
        return t.isEmpty() || "null".equalsIgnoreCase(t);
    }

    private static boolean isDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static void appendHyperOsTimeoutHealCmd(StringBuilder cmd) {
        cmd.append("dur=$(settings get global power_button_long_press_duration_ms 2>/dev/null); ")
                .append("case \"$dur\" in ''|*[!0-9]*) ;; *) [ \"$dur\" -lt 150 ] && (settings delete global power_button_long_press_duration_ms 2>/dev/null || true) || true ;; esac; ");
        cmd.append("lpt=$(").append(settingsGetExpr("secure", "long_press_timeout")).append("); ")
                .append("case \"$lpt\" in ''|*[!0-9]*) ")
                .append("(settings --user 0 put secure long_press_timeout 400 2>/dev/null || settings put secure long_press_timeout 400 2>/dev/null || cmd settings put --user 0 secure long_press_timeout 400 2>/dev/null || true) ;; ")
                .append("*) [ \"$lpt\" -lt 150 ] && (settings --user 0 put secure long_press_timeout 400 2>/dev/null || settings put secure long_press_timeout 400 2>/dev/null || cmd settings put --user 0 secure long_press_timeout 400 2>/dev/null || true) || true ;; esac; ");
    }

    private static boolean isCorruptedTinyTimeout(String raw) {
        String t = trimSafe(raw);
        if (!isDigits(t)) return false;
        try {
            long ms = Long.parseLong(t);
            return ms >= 0L && ms < 150L;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isMissingOrCorruptedTinyTimeout(String raw) {
        if (isBlankOrNull(raw)) return true;
        String t = trimSafe(raw);
        if (!isDigits(t)) return true;
        try {
            long ms = Long.parseLong(t);
            return ms < 150L;
        } catch (Throwable ignored) {
            return true;
        }
    }
}
