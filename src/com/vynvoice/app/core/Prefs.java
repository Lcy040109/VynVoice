package com.vynvoice.app.core;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.LinkedHashSet;
import java.util.Set;

public final class Prefs {
    private static final String FILE = "vynvoice_prefs";

    public static final String GLASS_LIQUID = "liquid";
    public static final String GLASS_FROSTED = "frosted";

    public static final String ENGINE_AUTO = "auto";
    public static final String ENGINE_CS_SERVICE = "cs_service";
    public static final String ENGINE_VIS_DIRECT = "vis_direct";
    public static final String ENGINE_VIS_SHIZUKU = "vis_shizuku";
    public static final String ENGINE_SHIZUKU_KEY = "shizuku_key";
    public static final String ENGINE_GOOGLE_INTENT = "google_intent";
    public static final String ENGINE_GEMINI_DIRECT = "gemini_direct";

    // 通用目标 ID（兼容旧版 voice / cts 并扩展至 ChatGPT / Claude / DeepSeek / Grok 等多 AI）
    public static final String TARGET_NONE = "none";
    public static final String TARGET_GOOGLE_VOICE = "voice";
    public static final String TARGET_CTS = "cts";
    public static final String TARGET_GEMINI_APP = "gemini_app";
    public static final String TARGET_CHATGPT_VOICE = "chatgpt_voice";
    public static final String TARGET_CHATGPT_CHAT = "chatgpt_chat";
    public static final String TARGET_MUSE_VOICE = "muse_voice";
    public static final String TARGET_MUSE = "muse";
    public static final String TARGET_CLAUDE = "claude";
    public static final String TARGET_DEEPSEEK = "deepseek";
    public static final String TARGET_GROK_VOICE = "grok_voice";
    public static final String TARGET_GROK = "grok";
    public static final String TARGET_DOUBAO = "doubao";
    public static final String TARGET_OPERIT = "operit";
    public static final String TARGET_KIMI = "kimi";
    public static final String TARGET_PERPLEXITY = "perplexity";
    public static final String TARGET_QWEN = "qwen";
    public static final String TARGET_YUANBAO = "yuanbao";
    public static final String TARGET_COPILOT = "copilot";

    // 5 组独立实体音量键手势槽位
    public static final String SLOT_COMBO_BOTH = "slot_combo_both";
    public static final String SLOT_LONG_UP = "slot_long_up";
    public static final String SLOT_LONG_DOWN = "slot_long_down";
    public static final String SLOT_DOUBLE_UP = "slot_double_up";
    public static final String SLOT_DOUBLE_DOWN = "slot_double_down";

    public static final int DEFAULT_LONG_PRESS_MS = 480;
    public static final int DEFAULT_DOUBLE_TAP_MS = 280;

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // --- 玻璃外观 ---
    public static String getGlassMode(Context ctx) {
        String v = sp(ctx).getString("glass_mode", GLASS_LIQUID);
        return GLASS_FROSTED.equals(v) ? GLASS_FROSTED : GLASS_LIQUID;
    }

    public static void setGlassMode(Context ctx, String mode) {
        String safe = GLASS_FROSTED.equals(mode) ? GLASS_FROSTED : GLASS_LIQUID;
        sp(ctx).edit().putString("glass_mode", safe).apply();
    }

    public static int getGlassLiquidStrength(Context ctx) {
        return clamp(sp(ctx).getInt("glass_liquid", 72), 0, 100);
    }

    public static int getGlassFrostedStrength(Context ctx) {
        return clamp(sp(ctx).getInt("glass_frosted", 65), 0, 100);
    }

    public static int getActiveGlassStrength(Context ctx) {
        return GLASS_FROSTED.equals(getGlassMode(ctx))
                ? getGlassFrostedStrength(ctx)
                : getGlassLiquidStrength(ctx);
    }

    public static void setActiveGlassStrength(Context ctx, int strength) {
        int val = clamp(strength, 0, 100);
        String key = GLASS_FROSTED.equals(getGlassMode(ctx)) ? "glass_frosted" : "glass_liquid";
        sp(ctx).edit().putInt(key, val).apply();
    }

    public static void resetGlassDefaults(Context ctx) {
        sp(ctx).edit()
                .putString("glass_mode", GLASS_LIQUID)
                .putInt("glass_liquid", 72)
                .putInt("glass_frosted", 65)
                .apply();
    }

    // --- Google 底层触发引擎 ---
    public static String getEngineMode(Context ctx) {
        return sp(ctx).getString("engine_mode", ENGINE_AUTO);
    }

    public static void setEngineMode(Context ctx, String mode) {
        sp(ctx).edit().putString("engine_mode", mode == null ? ENGINE_AUTO : mode).apply();
    }

    // --- 实体音量键总开关与多槽位绑定（首次默认自动适配当前品牌 OEM 零冲突推荐方案） ---
    public static boolean isVolumeTriggerEnabled(Context ctx) {
        return sp(ctx).getBoolean("vol_master_enabled", true);
    }

    public static void setVolumeTriggerEnabled(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean("vol_master_enabled", enabled).apply();
    }

    /**
     * 是否允许已绑定手势的音量键正常调节音量（默认开启）：
     * - true：短按原生放行调音量，触发 AI 后自动精准还原原音量；
     * - false：已开启手势的对应按键严格对称拦截，完全不调节音量、不弹音量条。
     */
    public static boolean isVolumeKeyAdjustEnabled(Context ctx) {
        return sp(ctx).getBoolean("vol_allow_adjust", true);
    }

    public static void setVolumeKeyAdjustEnabled(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean("vol_allow_adjust", enabled).apply();
    }

    public static String getSlotTarget(Context ctx, String slotKey) {
        SharedPreferences p = sp(ctx);
        if (!p.contains(slotKey)) {
            return TARGET_NONE.equals(OemProfileRegistry.detect(ctx).defaultTargetForSlot(slotKey)) ? TARGET_NONE : getInterceptReplaceTarget(ctx);
        }
        String v = p.getString(slotKey, TARGET_NONE);
        return (v == null || v.trim().isEmpty() || TARGET_NONE.equals(v.trim())) ? TARGET_NONE : getInterceptReplaceTarget(ctx);
    }

    public static void setSlotTarget(Context ctx, String slotKey, String targetId) {
        sp(ctx).edit().putString(slotKey, (targetId == null || targetId.trim().isEmpty()) ? TARGET_NONE : targetId.trim()).apply();
    }

    public static int getLongPressMs(Context ctx) {
        return clamp(sp(ctx).getInt("vol_long_ms", DEFAULT_LONG_PRESS_MS), 340, 720);
    }

    public static void setLongPressMs(Context ctx, int ms) {
        sp(ctx).edit().putInt("vol_long_ms", clamp(ms, 340, 720)).apply();
    }

    public static int getDoubleTapMs(Context ctx) {
        return clamp(sp(ctx).getInt("vol_double_ms", DEFAULT_DOUBLE_TAP_MS), 200, 420);
    }

    public static void setDoubleTapMs(Context ctx, int ms) {
        sp(ctx).edit().putInt("vol_double_ms", clamp(ms, 200, 420)).apply();
    }

    /**
     * 一键恢复按键时长与当前手机品牌自动适配的零冲突默认键位。
     */
    public static void resetKeyBindingsToOemDefaults(Context ctx) {
        OemProfileRegistry.OemProfile oem = OemProfileRegistry.detect(ctx);
        sp(ctx).edit()
                .putBoolean("vol_master_enabled", true)
                .putBoolean("vol_allow_adjust", true)
                .putInt("vol_long_ms", DEFAULT_LONG_PRESS_MS)
                .putInt("vol_double_ms", DEFAULT_DOUBLE_TAP_MS)
                .putString(SLOT_COMBO_BOTH, oem.defaultTargetForSlot(SLOT_COMBO_BOTH))
                .putString(SLOT_LONG_UP, oem.defaultTargetForSlot(SLOT_LONG_UP))
                .putString(SLOT_LONG_DOWN, oem.defaultTargetForSlot(SLOT_LONG_DOWN))
                .putString(SLOT_DOUBLE_UP, oem.defaultTargetForSlot(SLOT_DOUBLE_UP))
                .putString(SLOT_DOUBLE_DOWN, oem.defaultTargetForSlot(SLOT_DOUBLE_DOWN))
                .apply();
    }

    // --- 官方助手拦截启动重定向（长按电源键唤起蓝心小V/小爱/小布/YOYO/小艺 -> 秒换目标 AI） ---
    public static boolean isInterceptOfficialEnabled(Context ctx) {
        return sp(ctx).getBoolean("intercept_official_enabled", false);
    }

    public static void setInterceptOfficialEnabled(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean("intercept_official_enabled", enabled).apply();
    }

    public static boolean isGoogleTarget(String targetId) {
        return TARGET_GOOGLE_VOICE.equals(targetId)
                || TARGET_GEMINI_APP.equals(targetId)
                || TARGET_CTS.equals(targetId);
    }

    public static String getInterceptReplaceTarget(Context ctx) {
        String v = sp(ctx).getString("intercept_replace_target", TARGET_GOOGLE_VOICE);
        return (v == null || v.isEmpty() || TARGET_NONE.equals(v)) ? TARGET_GOOGLE_VOICE : v;
    }

    public static void setInterceptReplaceTarget(Context ctx, String targetId) {
        String safe = (targetId == null || targetId.isEmpty() || TARGET_NONE.equals(targetId))
                ? TARGET_GOOGLE_VOICE : targetId;
        sp(ctx).edit().putString("intercept_replace_target", safe).apply();
    }

    public static boolean isInterceptForceStopWithShizuku(Context ctx) {
        return sp(ctx).getBoolean("intercept_force_stop_shizuku", false);
    }

    public static void setInterceptForceStopWithShizuku(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("intercept_force_stop_shizuku", v).apply();
    }

    public static boolean isInterceptOverlayScanEnabled(Context ctx) {
        return sp(ctx).getBoolean("intercept_overlay_scan", true);
    }

    public static void setInterceptOverlayScanEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("intercept_overlay_scan", v).apply();
    }

    /**
     * 当默认 AI 为 Google（Google 语音 / Gemini / 谷歌圈选）时，
     * 触发国产手机自带圈选/识屏（小V圈搜 / 超级小爱圈屏 / 小布识屏 / 智慧识屏等）自动换为谷歌圈选。
     */
    public static boolean isInterceptCircleToGoogleEnabled(Context ctx) {
        return sp(ctx).getBoolean("intercept_circle_to_google", true);
    }

    public static void setInterceptCircleToGoogleEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("intercept_circle_to_google", v).apply();
    }

    public static Set<String> getCustomCirclePackages(Context ctx) {
        Set<String> raw = sp(ctx).getStringSet("intercept_custom_circle_pkgs", null);
        Set<String> out = new LinkedHashSet<>();
        if (raw != null) {
            for (String s : raw) {
                if (s != null && !s.trim().isEmpty()) out.add(s.trim());
            }
        }
        return out;
    }

    public static void addCustomCirclePackage(Context ctx, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return;
        Set<String> cur = getCustomCirclePackages(ctx);
        cur.add(pkg.trim());
        sp(ctx).edit().putStringSet("intercept_custom_circle_pkgs", cur).apply();
    }

    public static void clearCustomCirclePackages(Context ctx) {
        sp(ctx).edit().remove("intercept_custom_circle_pkgs").apply();
    }

    public static Set<String> getCustomInterceptPackages(Context ctx) {
        Set<String> raw = sp(ctx).getStringSet("intercept_custom_pkgs", null);
        Set<String> out = new LinkedHashSet<>();
        if (raw != null) {
            for (String s : raw) {
                if (s != null && !s.trim().isEmpty()) out.add(s.trim());
            }
        }
        return out;
    }

    public static void addCustomInterceptPackage(Context ctx, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return;
        Set<String> cur = getCustomInterceptPackages(ctx);
        cur.add(pkg.trim());
        sp(ctx).edit().putStringSet("intercept_custom_pkgs", cur).apply();
    }

    public static void clearCustomInterceptPackages(Context ctx) {
        sp(ctx).edit().remove("intercept_custom_pkgs").apply();
    }

    // --- 系统冲突避让保护 ---
    public static boolean isGuardScreenOff(Context ctx) {
        return sp(ctx).getBoolean("guard_screen_off", true);
    }

    public static void setGuardScreenOff(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("guard_screen_off", v).apply();
    }

    public static boolean isGuardLockscreen(Context ctx) {
        return sp(ctx).getBoolean("guard_lockscreen", true);
    }

    public static void setGuardLockscreen(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("guard_lockscreen", v).apply();
    }

    public static boolean isGuardCamera(Context ctx) {
        return sp(ctx).getBoolean("guard_camera", true);
    }

    public static void setGuardCamera(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("guard_camera", v).apply();
    }

    public static boolean isGuardMediaPlaying(Context ctx) {
        return sp(ctx).getBoolean("guard_media_playing", false);
    }

    public static void setGuardMediaPlaying(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("guard_media_playing", v).apply();
    }

    public static void resetGuardDefaults(Context ctx) {
        sp(ctx).edit()
                .putBoolean("guard_screen_off", true)
                .putBoolean("guard_lockscreen", true)
                .putBoolean("guard_camera", true)
                .putBoolean("guard_media_playing", false)
                .apply();
    }

    // --- Root 系统层模式与无损备份 ---
    public static boolean isRootModeEnabled(Context ctx) {
        return sp(ctx).getBoolean("root_mode_enabled", false);
    }

    public static void setRootModeEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("root_mode_enabled", v).apply();
    }

    public static boolean isRootPatchPowerKey(Context ctx) {
        return sp(ctx).getBoolean("root_patch_power_key", true);
    }

    public static void setRootPatchPowerKey(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("root_patch_power_key", v).apply();
    }

    public static Set<String> getRootFrozenPackages(Context ctx) {
        Set<String> raw = sp(ctx).getStringSet("root_frozen_pkgs", null);
        Set<String> out = new LinkedHashSet<>();
        if (raw != null) {
            for (String s : raw) {
                if (s != null && !s.trim().isEmpty()) out.add(s.trim());
            }
        }
        return out;
    }

    public static void setRootFrozenPackages(Context ctx, Set<String> pkgs) {
        sp(ctx).edit().putStringSet("root_frozen_pkgs", new LinkedHashSet<>(pkgs)).apply();
    }

    public static void clearRootFrozenPackages(Context ctx) {
        sp(ctx).edit().remove("root_frozen_pkgs").apply();
    }

    public static boolean hasRootBackup(Context ctx) {
        return sp(ctx).getBoolean("root_has_backup", false);
    }

    public static void setHasRootBackup(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("root_has_backup", v).apply();
    }

    public static void setRootBackupValue(Context ctx, String key, String val) {
        sp(ctx).edit().putString("root_bak_" + key, val == null ? "null" : val).apply();
    }

    public static String getRootBackupValue(Context ctx, String key) {
        if (!sp(ctx).contains("root_bak_" + key)) return null;
        return sp(ctx).getString("root_bak_" + key, null);
    }

    public static void clearRootBackups(Context ctx) {
        SharedPreferences p = sp(ctx);
        SharedPreferences.Editor ed = p.edit().remove("root_has_backup");
        for (String k : p.getAll().keySet()) {
            if (k.startsWith("root_bak_")) ed.remove(k);
        }
        ed.apply();
    }

    // --- 后台隐身与无障碍保活 ---
    public static boolean isHideFromRecents(Context ctx) {
        return sp(ctx).getBoolean("hide_from_recents", false);
    }

    public static void setHideFromRecents(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("hide_from_recents", v).apply();
    }

    public static boolean isKeepAliveServiceEnabled(Context ctx) {
        return sp(ctx).getBoolean("keep_alive_fgs", true);
    }

    public static void setKeepAliveServiceEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("keep_alive_fgs", v).apply();
    }

    public static boolean isA11yAutoHealEnabled(Context ctx) {
        return sp(ctx).getBoolean("a11y_auto_heal", true);
    }

    public static void setA11yAutoHealEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("a11y_auto_heal", v).apply();
    }

    public static boolean hasAnyA11yFeatureEnabled(Context ctx) {
        if (isInterceptOfficialEnabled(ctx) || isInterceptCircleToGoogleEnabled(ctx)) return true;
        if (!isVolumeTriggerEnabled(ctx)) return false;
        return !TARGET_NONE.equals(getSlotTarget(ctx, SLOT_COMBO_BOTH))
                || !TARGET_NONE.equals(getSlotTarget(ctx, SLOT_LONG_UP))
                || !TARGET_NONE.equals(getSlotTarget(ctx, SLOT_LONG_DOWN))
                || !TARGET_NONE.equals(getSlotTarget(ctx, SLOT_DOUBLE_UP))
                || !TARGET_NONE.equals(getSlotTarget(ctx, SLOT_DOUBLE_DOWN));
    }

    // --- GitHub 自动检查更新与首次更新弹窗 ---
    public static boolean isAutoCheckUpdateEnabled(Context ctx) {
        return sp(ctx).getBoolean("auto_check_update", true);
    }

    public static void setAutoCheckUpdateEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("auto_check_update", v).apply();
    }

    public static long getLastUpdateCheckTime(Context ctx) {
        return sp(ctx).getLong("last_update_check_ms", 0L);
    }

    public static void setLastUpdateCheckTime(Context ctx, long ms) {
        sp(ctx).edit().putLong("last_update_check_ms", ms).apply();
    }

    public static String getIgnoredUpdateVersion(Context ctx) {
        String v = sp(ctx).getString("ignored_update_ver", "");
        return v == null ? "" : v.trim();
    }

    public static void setIgnoredUpdateVersion(Context ctx, String ver) {
        sp(ctx).edit().putString("ignored_update_ver", ver == null ? "" : ver.trim()).apply();
    }

    public static String getLastShownWhatsNewVersion(Context ctx) {
        String v = sp(ctx).getString("last_whats_new_ver", "");
        return v == null ? "" : v.trim();
    }

    public static void setLastShownWhatsNewVersion(Context ctx, String ver) {
        sp(ctx).edit().putString("last_whats_new_ver", ver == null ? "" : ver.trim()).apply();
    }

    // --- 通用行为 ---
    public static boolean isVibrateEnabled(Context ctx) {
        return sp(ctx).getBoolean("vibrate_enabled", true);
    }

    public static void setVibrateEnabled(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("vibrate_enabled", v).apply();
    }

    public static boolean isAutoRestoreAssistant(Context ctx) {
        return sp(ctx).getBoolean("auto_restore_assist", true);
    }

    public static void setAutoRestoreAssistant(Context ctx, boolean v) {
        sp(ctx).edit().putBoolean("auto_restore_assist", v).apply();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
