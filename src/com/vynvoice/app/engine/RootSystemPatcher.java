package com.vynvoice.app.engine;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import com.vynvoice.app.core.LogStore;
import com.vynvoice.app.core.OemProfileRegistry;
import com.vynvoice.app.core.Prefs;
import com.vynvoice.app.core.RootBridge;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Root 模式系统层直改引擎（安全可逆，自动备份原值，支持一键无损还原）：
 * 1. 系统层直改默认数字助理（ASSISTANT role + secure assistant/voice_interaction_service）与长按电源键直唤助理；
 *    针对 Android 8–17 与各主流品牌（OriginOS / HyperOS / ColorOS / HarmonyOS / MagicOS / One UI / AOSP 等）精准适配键位；
 * 2. 联动 RootPowerKeyWatcher（UID 0 底层实体电源键直通监听）：
 *    彻底解决 ColorOS 15 / OriginOS / HyperOS 国行等硬编码官方助手的 ROM 在冻结官方助手后，
 *    或选择非系统原生助理 AI（如 Muse 语音 / DeepSeek / Claude / 豆包 / 谷歌圈搜）时，长按电源键无反应的问题；
 * 3. 系统层安全冻结/恢复本机官方自带语音助手（仅针对 safeFreezeAssistantPkgs，使用可逆 pm disable-user，绝不删包）；
 * 4. 一键无损还原：停止底层电源键监听、恢复全部已冻结官方助手，并写回修改前备份的默认助理与电源键键值。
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

        // 2. 首次修改前自动增量备份原系统值（支持从旧版升级后补齐 ColorOS 新键值，一键无损还原）
        backupMissingSystemKeys(ctx, oem.romFamily);

        StringBuilder cmd = new StringBuilder();
        if (!targetPkg.isEmpty()) {
            // Android 10+ (API 29+) 写入 ASSISTANT Role
            if (Build.VERSION.SDK_INT >= 29) {
                cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT ")
                        .append(targetPkg)
                        .append(" 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT ")
                        .append(targetPkg).append(" 2>/dev/null || true); ");
            }
            // 全版本 Android 8–17 写入 secure assistant；仅有 Activity 无 VIS 时清理旧的残留/已冻结 VIS
            if (!targetVis.isEmpty()) {
                String safeVis = targetVis.replace("'", "");
                cmd.append("settings put secure assistant '").append(safeVis).append("'; ");
                cmd.append("settings put secure voice_interaction_service '").append(safeVis).append("'; ");
            } else if (!targetAssist.isEmpty()) {
                String safeAssist = targetAssist.replace("'", "");
                cmd.append("settings put secure assistant '").append(safeAssist).append("'; ");
                cmd.append("settings delete secure voice_interaction_service 2>/dev/null || true; ");
            } else {
                cmd.append("settings put secure assistant '").append(targetPkg).append("'; ");
                cmd.append("settings delete secure voice_interaction_service 2>/dev/null || true; ");
            }
            cmd.append("settings put secure assist_structure_enabled 1 2>/dev/null || true; ");
            cmd.append("settings put secure assist_screenshot_enabled 1 2>/dev/null || true; ");
        }

        if (patchPowerKey) {
            appendEnablePowerKeyAssistantCmd(cmd, oem.romFamily);
        }

        cmd.append("echo assist=$(settings get secure assistant 2>/dev/null); ");
        cmd.append("echo vis=$(settings get secure voice_interaction_service 2>/dev/null); ");
        cmd.append("echo pwr=$(settings get global power_button_long_press 2>/dev/null)");
        if ("ColorOS".equals(oem.romFamily)) {
            cmd.append("; echo oplus_q=$(settings get system quick_turn_on_voice_assistant 2>/dev/null)");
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
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }
        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        Set<String> alreadyFrozen = getEffectiveFrozenPackages(ctx, oem);
        if (!alreadyFrozen.isEmpty()) {
            return restoreFrozenOfficialAssistants(ctx);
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
            StringBuilder pwrCmd = new StringBuilder();
            appendEnablePowerKeyAssistantCmd(pwrCmd, oem.romFamily);
            RootBridge.execRoot(pwrCmd.toString(), 4000);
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

    public static PatchResult restoreFrozenOfficialAssistants(Context ctx) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }
        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        Set<String> frozen = getEffectiveFrozenPackages(ctx, oem);
        if (frozen.isEmpty()) {
            Prefs.clearRootFrozenPackages(ctx);
            return new PatchResult(true, "当前没有被冻结的官方助手", "");
        }
        StringBuilder detail = new StringBuilder();
        for (String pkg : frozen) {
            RootBridge.ExecResult r = RootBridge.execRoot("pm enable " + pkg, 4000);
            detail.append(pkg).append(": ").append(r.ok ? "已恢复" : r.summary()).append('\n');
        }
        Prefs.clearRootFrozenPackages(ctx);
        LogStore.ok("[Root 系统层] 已恢复全部已冻结官方助手: " + frozen);
        return new PatchResult(true, "已恢复官方自带语音助手（" + frozen.size() + " 个包）", detail.toString());
    }

    /**
     * 一键无损还原：停止 Root 电源键监听 + 恢复冻结的官方助手 + 写回修改前备份的默认助理与长按电源键键值。
     */
    public static PatchResult rollbackAllRootChanges(Context ctx) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }
        RootPowerKeyWatcher.stop();

        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        StringBuilder detail = new StringBuilder();

        // 1. 恢复全部已冻结官方助手（含本应用记录与系统实际禁用状态）
        Set<String> frozen = getEffectiveFrozenPackages(ctx, oem);
        for (String pkg : frozen) {
            RootBridge.ExecResult r = RootBridge.execRoot("pm enable " + pkg, 4000);
            detail.append("enable ").append(pkg).append(": ").append(r.ok ? "OK" : r.summary()).append('\n');
        }
        Prefs.clearRootFrozenPackages(ctx);

        // 2. 还原系统备份的默认助理与电源键键值
        StringBuilder cmd = new StringBuilder();
        String origAssist = Prefs.getRootBackupValue(ctx, "assistant");
        if (Build.VERSION.SDK_INT >= 29 && origAssist != null && !origAssist.isEmpty() && !"null".equalsIgnoreCase(origAssist)) {
            int slash = origAssist.indexOf('/');
            String origPkg = (slash > 0 ? origAssist.substring(0, slash) : origAssist).replace("'", "").trim();
            if (!origPkg.isEmpty() && origPkg.contains(".")) {
                cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT '").append(origPkg)
                        .append("' 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT '").append(origPkg)
                        .append("' 2>/dev/null || true); ");
            }
        }
        appendRestoreSetting(cmd, "secure", "assistant", origAssist);
        appendRestoreSetting(cmd, "secure", "voice_interaction_service", Prefs.getRootBackupValue(ctx, "voice_interaction_service"));
        appendRestoreSetting(cmd, "global", "power_button_long_press", Prefs.getRootBackupValue(ctx, "power_button_long_press"));

        if ("HyperOS".equals(oem.romFamily)) {
            appendRestoreSetting(cmd, "system", "long_press_power_key", Prefs.getRootBackupValue(ctx, "long_press_power_key"));
        } else if ("ColorOS".equals(oem.romFamily)) {
            appendRestoreSetting(cmd, "system", "quick_turn_on_voice_assistant",
                    Prefs.getRootBackupValue(ctx, "quick_turn_on_voice_assistant"));
            appendRestoreSetting(cmd, "secure", "oplus_customize_power_key_long_press",
                    Prefs.getRootBackupValue(ctx, "oplus_customize_power_key_long_press"));
        } else if ("OriginOS".equals(oem.romFamily) || "FuntouchOS".equals(oem.romFamily)) {
            appendRestoreSetting(cmd, "secure", "vivo_power_key_long_press_type",
                    Prefs.getRootBackupValue(ctx, "vivo_power_key_long_press_type"));
        } else if ("OneUI".equals(oem.romFamily)) {
            appendRestoreSetting(cmd, "global", "function_key_config_longpress_type",
                    Prefs.getRootBackupValue(ctx, "function_key_config_longpress_type"));
        }

        if (cmd.length() > 0) {
            RootBridge.ExecResult r = RootBridge.execRoot(cmd.toString(), 5000);
            detail.append("restore_settings: ").append(r.ok ? "OK" : r.summary());
        }
        Prefs.clearRootBackups(ctx);
        LogStore.ok("[Root 系统层] 已一键还原全部系统改动");
        return new PatchResult(true, "已还原全部 Root 系统改动与官方助手", detail.toString());
    }

    private static void appendEnablePowerKeyAssistantCmd(StringBuilder cmd, String romFamily) {
        // AOSP Android 12–17 标准：长按电源键触发数字助理 (5 = LONG_PRESS_POWER_ASSISTANT)
        cmd.append("settings put global power_button_long_press 5 2>/dev/null || true; ");

        // 各主流品牌 ROM 专属长按电源键系统项适配（确保 0.5s 长按由系统按助手手势消费，松手不锁屏、不弹关机菜单）
        if ("HyperOS".equals(romFamily)) {
            cmd.append("settings put system long_press_power_key launch_google_search 2>/dev/null || true; ");
        } else if ("ColorOS".equals(romFamily)) {
            cmd.append("settings put system quick_turn_on_voice_assistant 1 2>/dev/null || true; ");
            cmd.append("settings put secure oplus_customize_power_key_long_press 1 2>/dev/null || true; ");
        } else if ("OriginOS".equals(romFamily) || "FuntouchOS".equals(romFamily)) {
            cmd.append("settings put secure vivo_power_key_long_press_type 1 2>/dev/null || true; ");
        } else if ("OneUI".equals(romFamily)) {
            cmd.append("settings put global function_key_config_longpress_type 0 2>/dev/null || true; ");
        }
    }

    /**
     * 逐键增量备份：仅备份尚未记录过的系统原值，绝不覆盖首次保存的原始备份，
     * 同时兼容从旧版本升级后新增的 ColorOS 等专属键值。
     */
    private static void backupMissingSystemKeys(Context ctx, String romFamily) {
        StringBuilder q = new StringBuilder();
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

    private static void appendQueryIfNotBackedUp(Context ctx, StringBuilder q,
                                                 String bakKey, String ns, String sysKey) {
        if (Prefs.getRootBackupValue(ctx, bakKey) != null) return;
        q.append("echo K_").append(bakKey).append("=$(settings get ")
                .append(ns).append(' ').append(sysKey).append(" 2>/dev/null); ");
    }

    private static void appendRestoreSetting(StringBuilder cmd, String ns, String key, String val) {
        if (val == null) return;
        if (val.isEmpty() || "null".equalsIgnoreCase(val)) {
            cmd.append("settings delete ").append(ns).append(' ').append(key).append(" 2>/dev/null || true; ");
        } else {
            String safe = val.replace("'", "");
            cmd.append("settings put ").append(ns).append(' ').append(key).append(" '").append(safe).append("' 2>/dev/null || true; ");
        }
    }

}
