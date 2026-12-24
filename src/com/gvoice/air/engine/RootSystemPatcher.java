package com.gvoice.air.engine;

import android.content.Context;
import android.os.Build;
import com.gvoice.air.core.LogStore;
import com.gvoice.air.core.OemProfileRegistry;
import com.gvoice.air.core.Prefs;
import com.gvoice.air.core.RootBridge;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Root 模式系统层直改引擎（安全可逆，自动备份原值，支持一键无损还原）：
 * 1. 系统层直改默认数字助理（ASSISTANT role + secure assistant/voice_interaction_service）与长按电源键直唤助理；
 *    针对 Android 8–17 与各主流品牌（OriginOS / HyperOS / ColorOS / HarmonyOS / MagicOS / One UI / AOSP 等）精准适配键位；
 * 2. 系统层安全冻结/恢复本机官方自带语音助手（仅针对 safeFreezeAssistantPkgs，使用可逆 pm disable-user，绝不删包）；
 * 3. 一键无损还原：自动恢复已冻结官方助手，并写回修改前备份的默认助理与电源键键值。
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
     * 系统层一键写入默认数字助理 + 长按电源键直接唤起助理（自动适配当前品牌与 Android 版本）。
     */
    public static PatchResult applySystemAssistantAndPowerKey(Context ctx, String targetId) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限（请检查 Magisk / KernelSU / APatch 授权）", "");
        }

        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        AiTargetCatalog.AiItem item = AiTargetCatalog.find(targetId);

        // 自动确定写入系统的目标数字助理包名、VoiceInteractionService 与 Assist Activity：
        // 只要当前所选 AI（如 ChatGPT / Grok / Muse / Perplexity / Copilot）自身声明了系统助理能力，就精准写入该 AI，绝不误写回 Google！
        String targetPkg = "";
        String targetVis = "";
        String targetAssist = "";
        String displayName = "";
        if (!item.systemBuiltIn && !Prefs.TARGET_NONE.equals(targetId)) {
            String candidatePkg = item.findInstalledPackage(ctx);
            if (!candidatePkg.isEmpty() && AssistantSetupHelper.supportsSystemAssistant(ctx, candidatePkg)) {
                targetPkg = candidatePkg;
                targetVis = AssistantSetupHelper.resolveVoiceInteractionService(ctx, targetPkg);
                targetAssist = !targetVis.isEmpty() ? targetVis : AssistantSetupHelper.resolveAssistActivity(ctx, targetPkg);
                displayName = item.shortName;
            }
        }
        if (targetPkg.isEmpty()) {
            targetPkg = AssistantSetupHelper.PKG_GOOGLE;
            targetVis = AssistantSetupHelper.resolveVoiceInteractionService(ctx, targetPkg);
            if (targetVis.isEmpty()) targetVis = AssistantSetupHelper.GSA_VIS;
            targetAssist = targetVis;
            displayName = "Google / Gemini";
        }

        if (!AssistantSetupHelper.hasPkg(ctx, targetPkg)) {
            return new PatchResult(false, "本机未安装 " + displayName + " (" + targetPkg + ")", "");
        }

        // 1. 首次修改前自动备份原系统值（支持一键无损还原）
        backupOriginalSystemKeysIfNeeded(ctx, oem.romFamily);

        StringBuilder cmd = new StringBuilder();
        // Android 10+ (API 29+) 写入 ASSISTANT Role
        if (Build.VERSION.SDK_INT >= 29) {
            cmd.append("(cmd role add-role-holder --user 0 android.app.role.ASSISTANT ")
                    .append(targetPkg)
                    .append(" 2>/dev/null || cmd role add-role-holder android.app.role.ASSISTANT ")
                    .append(targetPkg).append(" 2>/dev/null || true); ");
        }
        // 全版本 Android 8–17 写入 secure assistant（仅当存在合法 VIS 时才写 voice_interaction_service）
        if (!targetVis.isEmpty()) {
            String safeVis = targetVis.replace("'", "");
            cmd.append("settings put secure assistant '").append(safeVis).append("'; ");
            cmd.append("settings put secure voice_interaction_service '").append(safeVis).append("'; ");
        } else if (!targetAssist.isEmpty()) {
            String safeAssist = targetAssist.replace("'", "");
            cmd.append("settings put secure assistant '").append(safeAssist).append("'; ");
        } else {
            cmd.append("settings put secure assistant '").append(targetPkg).append("'; ");
        }
        cmd.append("settings put secure assist_structure_enabled 1 2>/dev/null || true; ");
        cmd.append("settings put secure assist_screenshot_enabled 1 2>/dev/null || true; ");

        boolean patchPowerKey = Prefs.isRootPatchPowerKey(ctx);
        if (patchPowerKey) {
            // AOSP Android 12–17 标准：长按电源键触发数字助理 (5 = LONG_PRESS_POWER_ASSISTANT)
            cmd.append("settings put global power_button_long_press 5 2>/dev/null || true; ");

            // 各主流品牌 ROM 专属长按电源键系统项适配
            if ("HyperOS".equals(oem.romFamily)) {
                cmd.append("settings put system long_press_power_key launch_google_search 2>/dev/null || true; ");
            } else if ("ColorOS".equals(oem.romFamily)) {
                cmd.append("settings put secure oplus_customize_power_key_long_press 1 2>/dev/null || true; ");
            } else if ("OriginOS".equals(oem.romFamily) || "FuntouchOS".equals(oem.romFamily)) {
                cmd.append("settings put secure vivo_power_key_long_press_type 1 2>/dev/null || true; ");
            } else if ("OneUI".equals(oem.romFamily)) {
                cmd.append("settings put global function_key_config_longpress_type 0 2>/dev/null || true; ");
            }
        }

        cmd.append("echo assist=$(settings get secure assistant); ");
        cmd.append("echo vis=$(settings get secure voice_interaction_service); ");
        cmd.append("echo pwr=$(settings get global power_button_long_press)");

        RootBridge.ExecResult r = RootBridge.execRoot(cmd.toString(), 6000);
        boolean ok = r.ok && (r.stdout.contains(targetPkg) || AssistantSetupHelper.isPackageDefaultAssistant(ctx, targetPkg));
        if (ok) {
            LogStore.ok("[Root 系统层] 已写入 " + displayName + (patchPowerKey ? " + 长按电源键直唤" : "（保留原厂电源键）")
                    + " (" + r.stdout.replace("\n", " · ") + ")");
            return new PatchResult(true,
                    patchPowerKey
                            ? ("Root 已直改为 " + displayName + "（含长按电源键）")
                            : ("Root 已直改默认助理为 " + displayName + "（保留原厂电源键）"),
                    r.stdout);
        }
        LogStore.warn("[Root 系统层] 写入未完全命中：" + r.summary());
        return new PatchResult(false, "系统层写入返回异常：" + r.summary(), r.stdout + "\n" + r.stderr);
    }

    /**
     * 系统层安全冻结或恢复本机官方语音助手（仅操作 safeFreezeAssistantPkgs，使用可逆 pm disable-user）。
     */
    public static PatchResult toggleFreezeOfficialAssistant(Context ctx) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }
        Set<String> alreadyFrozen = Prefs.getRootFrozenPackages(ctx);
        if (!alreadyFrozen.isEmpty()) {
            return restoreFrozenOfficialAssistants(ctx);
        }

        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        List<String> targets = new ArrayList<>();
        for (String pkg : oem.safeFreezeAssistantPkgs) {
            if (AssistantSetupHelper.hasPkg(ctx, pkg)) {
                targets.add(pkg);
            }
        }
        if (targets.isEmpty()) {
            return new PatchResult(false, "未检测到可安全冻结的 " + oem.officialAssistantName + " 包", "");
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
            LogStore.ok("[Root 系统层] 已安全冻结官方助手(" + frozenNow.size() + "个): " + frozenNow);
            return new PatchResult(true,
                    "已安全冻结 " + oem.officialAssistantName + "（" + frozenNow.size() + " 个包，随时可一键恢复）",
                    detail.toString());
        }
        LogStore.warn("[Root 系统层] 冻结官方助手失败: " + detail);
        return new PatchResult(false, "冻结失败：" + detail, detail.toString());
    }

    public static PatchResult restoreFrozenOfficialAssistants(Context ctx) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }
        Set<String> frozen = Prefs.getRootFrozenPackages(ctx);
        if (frozen.isEmpty()) {
            return new PatchResult(true, "当前没有被冻结的官方助手", "");
        }
        StringBuilder detail = new StringBuilder();
        for (String pkg : frozen) {
            RootBridge.ExecResult r = RootBridge.execRoot("pm enable " + pkg, 4000);
            detail.append(pkg).append(": ").append(r.ok ? "已恢复" : r.summary()).append('\n');
        }
        Prefs.clearRootFrozenPackages(ctx);
        LogStore.ok("[Root 系统层] 已恢复全部已冻结官方助手");
        return new PatchResult(true, "已恢复官方自带语音助手", detail.toString());
    }

    /**
     * 一键无损还原：恢复冻结的官方助手 + 写回修改前备份的默认助理与长按电源键键值。
     */
    public static PatchResult rollbackAllRootChanges(Context ctx) {
        if (!RootBridge.checkAndRequestRoot()) {
            return new PatchResult(false, "未获得 Root 权限", "");
        }
        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        StringBuilder detail = new StringBuilder();

        // 1. 恢复冻结的官方助手
        Set<String> frozen = Prefs.getRootFrozenPackages(ctx);
        for (String pkg : frozen) {
            RootBridge.ExecResult r = RootBridge.execRoot("pm enable " + pkg, 4000);
            detail.append("enable ").append(pkg).append(": ").append(r.ok ? "OK" : r.summary()).append('\n');
        }
        Prefs.clearRootFrozenPackages(ctx);

        // 2. 还原系统备份的默认助理与电源键键值
        StringBuilder cmd = new StringBuilder();
        appendRestoreSetting(cmd, "secure", "assistant", Prefs.getRootBackupValue(ctx, "assistant"));
        appendRestoreSetting(cmd, "secure", "voice_interaction_service", Prefs.getRootBackupValue(ctx, "voice_interaction_service"));
        appendRestoreSetting(cmd, "global", "power_button_long_press", Prefs.getRootBackupValue(ctx, "power_button_long_press"));

        if ("HyperOS".equals(oem.romFamily)) {
            appendRestoreSetting(cmd, "system", "long_press_power_key", Prefs.getRootBackupValue(ctx, "long_press_power_key"));
        } else if ("ColorOS".equals(oem.romFamily)) {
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

    private static void backupOriginalSystemKeysIfNeeded(Context ctx, String romFamily) {
        if (Prefs.hasRootBackup(ctx)) return;
        StringBuilder q = new StringBuilder();
        q.append("echo K_assistant=$(settings get secure assistant 2>/dev/null); ");
        q.append("echo K_voice_interaction_service=$(settings get secure voice_interaction_service 2>/dev/null); ");
        q.append("echo K_power_button_long_press=$(settings get global power_button_long_press 2>/dev/null); ");
        if ("HyperOS".equals(romFamily)) {
            q.append("echo K_long_press_power_key=$(settings get system long_press_power_key 2>/dev/null); ");
        } else if ("ColorOS".equals(romFamily)) {
            q.append("echo K_oplus_customize_power_key_long_press=$(settings get secure oplus_customize_power_key_long_press 2>/dev/null); ");
        } else if ("OriginOS".equals(romFamily) || "FuntouchOS".equals(romFamily)) {
            q.append("echo K_vivo_power_key_long_press_type=$(settings get secure vivo_power_key_long_press_type 2>/dev/null); ");
        } else if ("OneUI".equals(romFamily)) {
            q.append("echo K_function_key_config_longpress_type=$(settings get global function_key_config_longpress_type 2>/dev/null); ");
        }
        RootBridge.ExecResult r = RootBridge.execRoot(q.toString(), 4000);
        if (r.ok && !r.stdout.isEmpty()) {
            for (String line : r.stdout.split("\n")) {
                if (!line.startsWith("K_")) continue;
                int eq = line.indexOf('=');
                if (eq > 2) {
                    String key = line.substring(2, eq).trim();
                    String val = line.substring(eq + 1).trim();
                    Prefs.setRootBackupValue(ctx, key, val);
                }
            }
            Prefs.setHasRootBackup(ctx, true);
        }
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
