package com.vynvoice.app.core;

import android.content.Context;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 全品牌手机 OEM 实体按键模式、官方语音助手识别与 Root 系统层键位适配注册表：
 * 覆盖 vivo/iQOO (OriginOS & FuntouchOS)、小米/Redmi/POCO (HyperOS & MIUI)、
 * OPPO/一加/realme (ColorOS & OxygenOS & realme UI)、华为 (HarmonyOS & EMUI)、
 * 荣耀 (MagicOS)、三星 (One UI)、魅族 (Flyme)、努比亚/红魔/中兴 (MyOS & REDMAGIC OS)、
 * 摩托罗拉/联想 (Hello UI & ZUXOS/ZUI)、华硕/ROG (ZenUI/ROG UI)、Nothing (Nothing OS)、
 * 索尼 (Xperia UI)、传音 (HiOS/XOS)、Google Pixel 与类原生 AOSP。
 */
public final class OemProfileRegistry {

    public enum RiskLevel {
        SAFE,       // 本机未占用，最推荐
        ISOLATED,   // 本机占用息屏/锁屏，已自动亮屏隔离
        CAUTION     // 本机可能与快捷操作冲突，谨慎使用
    }

    public static final class SlotAdvice {
        public final RiskLevel risk;
        public final String tag;
        public final String detail;

        public SlotAdvice(RiskLevel risk, String tag, String detail) {
            this.risk = risk;
            this.tag = tag;
            this.detail = detail;
        }
    }

    public static final class OemProfile {
        public final String romFamily;
        public final String romName;
        public final String brandGroup;
        public final String officialAssistantName;
        public final String wakePhrase;
        public final String officialCircleName;
        public final List<String> officialAssistantPkgs;
        public final List<String> officialCirclePkgs;
        /** Root 模式「冻结官方助手」允许安全禁用的包名（严格排除 aiengine 等底层框架） */
        public final List<String> safeFreezeAssistantPkgs;
        public final List<String> detectedInstalledOfficialPkgs;
        public final String oemSummary;
        public final boolean systemA11yVolumeShortcutOn;
        private final Map<String, SlotAdvice> slotAdvices;
        private final Map<String, String> defaultSlotTargets;

        public OemProfile(
                String romFamily, String romName, String brandGroup, String officialAssistantName,
                String wakePhrase, String officialCircleName,
                List<String> officialAssistantPkgs, List<String> officialCirclePkgs,
                List<String> safeFreezeAssistantPkgs,
                List<String> detectedInstalledOfficialPkgs,
                String oemSummary, boolean systemA11yVolumeShortcutOn,
                Map<String, SlotAdvice> slotAdvices, Map<String, String> defaultSlotTargets) {
            this.romFamily = romFamily;
            this.romName = romName;
            this.brandGroup = brandGroup;
            this.officialAssistantName = officialAssistantName;
            this.wakePhrase = wakePhrase;
            this.officialCircleName = officialCircleName;
            this.officialAssistantPkgs = Collections.unmodifiableList(officialAssistantPkgs);
            this.officialCirclePkgs = Collections.unmodifiableList(officialCirclePkgs);
            this.safeFreezeAssistantPkgs = Collections.unmodifiableList(safeFreezeAssistantPkgs);
            this.detectedInstalledOfficialPkgs = Collections.unmodifiableList(detectedInstalledOfficialPkgs);
            this.oemSummary = oemSummary;
            this.systemA11yVolumeShortcutOn = systemA11yVolumeShortcutOn;
            this.slotAdvices = slotAdvices;
            this.defaultSlotTargets = defaultSlotTargets;
        }

        public SlotAdvice adviceFor(String slotKey) {
            SlotAdvice a = slotAdvices.get(slotKey);
            return a != null ? a : new SlotAdvice(RiskLevel.SAFE, "可用", "短按已原生放行");
        }

        public String defaultTargetForSlot(String slotKey) {
            String t = defaultSlotTargets.get(slotKey);
            return t != null ? t : Prefs.TARGET_NONE;
        }

        public Set<String> allInterceptPackages(Context ctx) {
            Set<String> all = new LinkedHashSet<>(officialAssistantPkgs);
            all.addAll(Prefs.getCustomInterceptPackages(ctx));
            return all;
        }

        public Set<String> allCircleInterceptPackages(Context ctx) {
            Set<String> all = new LinkedHashSet<>(officialCirclePkgs);
            all.addAll(Prefs.getCustomCirclePackages(ctx));
            return all;
        }
    }

    private static volatile OemProfile cachedProfile = null;
    private static volatile long cachedProfileAtMs = 0L;
    private static final long PROFILE_CACHE_TTL_MS = 30_000L;

    private OemProfileRegistry() {}

    /**
     * 轻量内存缓存版 ROM/助手配置探测（30s TTL），供无障碍高频事件路径零 Binder IPC 调用，
     * 彻底避免在 HyperOS 2 / Android 15 主线程频繁查询 PackageManager / Settings 引发卡屏或返回键阻塞。
     */
    public static OemProfile detectCached(Context ctx) {
        long now = android.os.SystemClock.uptimeMillis();
        OemProfile p = cachedProfile;
        if (p != null && (now - cachedProfileAtMs) < PROFILE_CACHE_TTL_MS) {
            return p;
        }
        return detect(ctx);
    }

    public static void invalidateCache() {
        cachedProfile = null;
        cachedProfileAtMs = 0L;
    }

    public static OemProfile detect(Context ctx) {
        DeviceDetector.Profile dev = DeviceDetector.detect(ctx);
        String fam = dev.romFamily;

        boolean a11yShortcutOn = isSystemA11yShortcutEnabled(ctx);

        Map<String, SlotAdvice> adv = new HashMap<>();
        Map<String, String> defs = new HashMap<>();

        String assistName;
        String wakePhrase;
        String circleName = "系统圈选/识屏";
        List<String> assistPkgs;
        List<String> circlePkgs = Collections.emptyList();
        List<String> safeFreezePkgs;
        String summary;

        if ("OriginOS".equals(fam) || "FuntouchOS".equals(fam)) {
            boolean isFuntouch = "FuntouchOS".equals(fam);
            assistName = isFuntouch ? "Jovi / 系统语音助手" : "蓝心小V / Jovi";
            wakePhrase = isFuntouch ? "Hi Jovi" : "小V小V";
            circleName = isFuntouch ? "Jovi 智慧识屏" : "小V圈搜 / 蓝心识屏";
            assistPkgs = Arrays.asList(
                    "com.vivo.agent",
                    "com.vivo.ai.copilot",
                    "com.vivo.assistant",
                    "com.vivo.voicewakeup",
                    "com.vivo.aiengine"
            );
            circlePkgs = Arrays.asList(
                    "com.vivo.contentcatcher",
                    "com.vivo.ai.vision",
                    "com.vivo.ai.circle"
            );
            // 严格排除 com.vivo.aiengine，避免影响系统其他 AI 能力
            safeFreezePkgs = Arrays.asList(
                    "com.vivo.agent",
                    "com.vivo.ai.copilot",
                    "com.vivo.assistant"
            );
            boolean vivoQuickOn = probeAnyEnabled(ctx,
                    "smartkey_primary_switch", "vivo_quick_launch", "quick_start_switch");
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：系统占「息屏长按音量- 快捷启动(手电筒/抓拍)」与「电源+音量- 截屏」"
                    + (vivoQuickOn ? "（检测到快捷启动已开）" : "") + "；推荐用「音量±同按」与「长按音量+」。";

            adv.put(Prefs.SLOT_COMBO_BOTH, new SlotAdvice(
                    a11yShortcutOn ? RiskLevel.ISOLATED : RiskLevel.SAFE,
                    a11yShortcutOn ? "系统3秒快捷键已开·短按无冲突" : "本机推荐 · 零冲突",
                    dev.romName + " 未占用短按同时按音量±，短按 0 延迟"));
            adv.put(Prefs.SLOT_LONG_UP, new SlotAdvice(
                    RiskLevel.SAFE, dev.romName + " 安全推荐",
                    "未占用音量上键，短按原生调音量，长按不冲突"));
            adv.put(Prefs.SLOT_LONG_DOWN, new SlotAdvice(
                    RiskLevel.ISOLATED, "息屏快捷启动 · 已隔离",
                    "vivo/iQOO 息屏长按音量- 为快捷启动(手电筒等)，已自动息屏放行 + 防截屏误触"));
            adv.put(Prefs.SLOT_DOUBLE_UP, new SlotAdvice(
                    RiskLevel.SAFE, "安全可用",
                    "未占用双击音量+，单击原生调音量"));
            adv.put(Prefs.SLOT_DOUBLE_DOWN, new SlotAdvice(
                    RiskLevel.ISOLATED, "注意连续按降音量",
                    "亮屏双击音量- 需注意避免与快速连按减音量混淆"));

            defs.put(Prefs.SLOT_COMBO_BOTH, Prefs.TARGET_GOOGLE_VOICE);
            defs.put(Prefs.SLOT_LONG_UP, Prefs.TARGET_CTS);
            defs.put(Prefs.SLOT_LONG_DOWN, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_UP, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_DOWN, Prefs.TARGET_NONE);

        } else if ("HyperOS".equals(fam)) {
            assistName = "超级小爱 / 小爱同学";
            wakePhrase = "小爱同学";
            circleName = "超级小爱圈屏 / 传送门";
            assistPkgs = Arrays.asList(
                    "com.miui.voiceassist",
                    "com.miui.voicetrigger",
                    "com.xiaomi.aiasst.service",
                    "com.xiaomi.voiceassistant"
            );
            circlePkgs = Arrays.asList(
                    "com.xiaomi.aiasst.vision",
                    "com.miui.contentextension"
            );
            safeFreezePkgs = Arrays.asList(
                    "com.miui.voiceassist",
                    "com.xiaomi.voiceassistant"
            );
            boolean miCamOn = probeAnyEnabled(ctx, "volumekey_launch_camera", "long_press_volume_down");
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：系统占「息屏双击音量- 街拍相机」与「长按电源 0.5s 呼小爱」"
                    + (miCamOn ? "（街拍已开）" : "") + "；推荐「音量±同按」与「长按音量+」。";

            adv.put(Prefs.SLOT_COMBO_BOTH, new SlotAdvice(RiskLevel.SAFE, "HyperOS 推荐 · 零冲突", "不与小爱和街拍冲突"));
            adv.put(Prefs.SLOT_LONG_UP, new SlotAdvice(RiskLevel.SAFE, "HyperOS 安全推荐", "小米/Redmi 未占用亮屏长按音量+"));
            adv.put(Prefs.SLOT_LONG_DOWN, new SlotAdvice(RiskLevel.ISOLATED, "已防电源+音量-截屏", "息屏自动放行系统切歌/快拍"));
            adv.put(Prefs.SLOT_DOUBLE_UP, new SlotAdvice(RiskLevel.SAFE, "HyperOS 安全可用", "未占用双击音量+"));
            adv.put(Prefs.SLOT_DOUBLE_DOWN, new SlotAdvice(
                    RiskLevel.CAUTION, miCamOn ? "系统街拍已开 · 建议避开" : "息屏街拍键 · 已隔离",
                    "小米/Redmi 默认息屏双击音量- 启动相机/街拍，息屏已放行"));

            defs.put(Prefs.SLOT_COMBO_BOTH, Prefs.TARGET_GOOGLE_VOICE);
            defs.put(Prefs.SLOT_LONG_UP, Prefs.TARGET_CTS);
            defs.put(Prefs.SLOT_LONG_DOWN, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_UP, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_DOWN, Prefs.TARGET_NONE);

        } else if ("ColorOS".equals(fam)) {
            assistName = "小布助手 (Breeno)";
            wakePhrase = "小布小布";
            circleName = "小布识屏 / 圈搜";
            assistPkgs = Arrays.asList(
                    "com.heytap.speechassist",
                    "com.coloros.speechassist",
                    "com.oplus.speechassist",
                    "com.oppo.speechassist",
                    "com.oplus.breeno"
            );
            circlePkgs = Arrays.asList(
                    "com.coloros.directui",
                    "com.oplus.directui",
                    "com.heytap.directui"
            );
            safeFreezePkgs = assistPkgs;
            boolean oppoCamOn = probeAnyEnabled(ctx, "oplus_double_press_volume_down", "quick_launch_camera");
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：系统占「息屏双击音量- 闪拍相机」；推荐「音量±同按」与「长按音量+」。";

            adv.put(Prefs.SLOT_COMBO_BOTH, new SlotAdvice(RiskLevel.SAFE, "本机推荐 · 零冲突", "短按组合不触发系统快捷方式"));
            adv.put(Prefs.SLOT_LONG_UP, new SlotAdvice(RiskLevel.SAFE, "安全推荐", "未占用音量上键"));
            adv.put(Prefs.SLOT_LONG_DOWN, new SlotAdvice(RiskLevel.ISOLATED, "已防截屏误触", "电源+音量- 截屏自动避让"));
            adv.put(Prefs.SLOT_DOUBLE_UP, new SlotAdvice(RiskLevel.SAFE, "安全可用", "未占用双击音量+"));
            adv.put(Prefs.SLOT_DOUBLE_DOWN, new SlotAdvice(
                    RiskLevel.CAUTION, oppoCamOn ? "系统闪拍已开 · 建议避开" : "息屏闪拍键 · 已隔离",
                    "OPPO/一加/realme 息屏双击音量- 默认启动相机"));

            defs.put(Prefs.SLOT_COMBO_BOTH, Prefs.TARGET_GOOGLE_VOICE);
            defs.put(Prefs.SLOT_LONG_UP, Prefs.TARGET_CTS);
            defs.put(Prefs.SLOT_LONG_DOWN, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_UP, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_DOWN, Prefs.TARGET_NONE);

        } else if ("HarmonyOS".equals(fam) || "MagicOS".equals(fam)) {
            boolean isHonor = "MagicOS".equals(fam);
            assistName = isHonor ? "YOYO 助理" : "小艺 (Celia)";
            wakePhrase = isHonor ? "你好 YOYO" : "小艺小艺";
            circleName = isHonor ? "YOYO 识屏 / 任意门" : "小艺智慧识屏";
            assistPkgs = isHonor
                    ? Arrays.asList("com.hihonor.magicvoice", "com.hihonor.voiceassistant", "com.hihonor.yoyo", "com.huawei.vassistant")
                    : Arrays.asList("com.huawei.vassistant", "com.huawei.hiassistant", "com.huawei.voicewakeup");
            circlePkgs = isHonor
                    ? Arrays.asList("com.hihonor.hitouch", "com.hihonor.magictext", "com.huawei.hitouch")
                    : Arrays.asList("com.huawei.hitouch");
            safeFreezePkgs = isHonor
                    ? Arrays.asList("com.hihonor.magicvoice", "com.hihonor.voiceassistant")
                    : Arrays.asList("com.huawei.vassistant", "com.huawei.hiassistant");
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：系统占「息屏双击音量- 熄屏快拍」与「息屏长按音量- 语音快呼」；强推用「音量±同按」与「长按音量+」。";

            adv.put(Prefs.SLOT_COMBO_BOTH, new SlotAdvice(RiskLevel.SAFE, "本机推荐 · 零冲突", "完美避开熄屏快拍与快呼"));
            adv.put(Prefs.SLOT_LONG_UP, new SlotAdvice(RiskLevel.SAFE, "本机安全推荐", "系统未占用音量上键"));
            adv.put(Prefs.SLOT_LONG_DOWN, new SlotAdvice(RiskLevel.CAUTION, "系统息屏快呼键 · 已隔离", "息屏长按音量- 可能触发语音拨号"));
            adv.put(Prefs.SLOT_DOUBLE_UP, new SlotAdvice(RiskLevel.SAFE, "本机安全可用", "未占用双击音量+"));
            adv.put(Prefs.SLOT_DOUBLE_DOWN, new SlotAdvice(RiskLevel.CAUTION, "系统熄屏快拍键 · 已隔离", "默认息屏双击音量- 为熄屏快拍"));

            defs.put(Prefs.SLOT_COMBO_BOTH, Prefs.TARGET_GOOGLE_VOICE);
            defs.put(Prefs.SLOT_LONG_UP, Prefs.TARGET_CTS);
            defs.put(Prefs.SLOT_LONG_DOWN, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_UP, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_DOWN, Prefs.TARGET_NONE);

        } else if ("OneUI".equals(fam)) {
            assistName = "Bixby";
            wakePhrase = "Hi Bixby";
            assistPkgs = Arrays.asList("com.samsung.android.bixby.agent", "com.samsung.android.bixby.wakeup");
            safeFreezePkgs = assistPkgs;
            summary = "已识别三星 " + dev.romName + "：侧键承担相机快启，音量键较宽松；已内置截屏与 3 秒无障碍防冲突。";

            adv.put(Prefs.SLOT_COMBO_BOTH, new SlotAdvice(RiskLevel.SAFE, "One UI 安全可用", "短按组合不触发 3 秒系统快捷键"));
            adv.put(Prefs.SLOT_LONG_UP, new SlotAdvice(RiskLevel.SAFE, "One UI 推荐", "短按原生调音量"));
            adv.put(Prefs.SLOT_LONG_DOWN, new SlotAdvice(RiskLevel.SAFE, "One UI 推荐", "已防电源+音量- 截屏"));
            adv.put(Prefs.SLOT_DOUBLE_UP, new SlotAdvice(RiskLevel.SAFE, "安全可用", "未占用双击音量+"));
            adv.put(Prefs.SLOT_DOUBLE_DOWN, new SlotAdvice(RiskLevel.SAFE, "安全可用", "未占用双击音量-"));

            defs.put(Prefs.SLOT_COMBO_BOTH, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_LONG_UP, Prefs.TARGET_GOOGLE_VOICE);
            defs.put(Prefs.SLOT_LONG_DOWN, Prefs.TARGET_CTS);
            defs.put(Prefs.SLOT_DOUBLE_UP, Prefs.TARGET_NONE);
            defs.put(Prefs.SLOT_DOUBLE_DOWN, Prefs.TARGET_NONE);

        } else if ("Flyme".equals(fam)) {
            assistName = "Aicy 语音";
            wakePhrase = "你好 Aicy";
            circleName = "Aicy 识屏";
            assistPkgs = Arrays.asList("com.meizu.voiceassistant", "com.meizu.ai.assistant");
            circlePkgs = Arrays.asList("com.meizu.aicy.vision", "com.meizu.contentextension");
            safeFreezePkgs = assistPkgs;
            summary = "已识别魅族 " + dev.romName + "：音量键冲突少，已适配 Aicy 拦截与截屏/息屏避让。";

            fillStandardSafeSlots(adv, defs, "Flyme");

        } else if ("MyOS".equals(fam)) {
            assistName = "星云 AI / 小兴语音";
            wakePhrase = "你好小兴";
            assistPkgs = Arrays.asList("cn.nubia.voiceassistant", "com.zte.voiceassistant");
            safeFreezePkgs = assistPkgs;
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：已隔离游戏肩键/侧滑键，音量键已配置截屏与息屏保护。";

            fillStandardSafeSlots(adv, defs, dev.romName);

        } else if ("ZUI".equals(fam)) {
            assistName = "天禧 AI / 乐语音";
            wakePhrase = "你好小天";
            assistPkgs = Arrays.asList("com.zui.voiceassistant", "com.lenovo.voiceassistant", "com.motorola.motoassistant");
            safeFreezePkgs = assistPkgs;
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：音量键布局宽松，兼容手势快启与截屏防误触。";

            fillStandardSafeSlots(adv, defs, dev.romName);

        } else if ("NothingOS".equals(fam)) {
            assistName = "系统助手 / Essential";
            wakePhrase = "系统语音唤醒";
            assistPkgs = Arrays.asList("com.nothing.smartcenter");
            safeFreezePkgs = Collections.emptyList();
            summary = "已识别 Nothing " + dev.romName + "：接近原生 Android 键位，兼容侧边快捷键与标准截屏避让。";

            fillStandardSafeSlots(adv, defs, "Nothing OS");

        } else if ("ZenUI".equals(fam)) {
            assistName = "系统语音助手";
            wakePhrase = "系统语音唤醒";
            assistPkgs = Collections.emptyList();
            safeFreezePkgs = Collections.emptyList();
            summary = "已识别华硕 " + dev.romName + "：兼容 AirTriggers 肩键与音量键独立映射。";

            fillStandardSafeSlots(adv, defs, dev.romName);

        } else if ("XperiaUI".equals(fam)) {
            assistName = "系统语音助手";
            wakePhrase = "系统语音唤醒";
            assistPkgs = Collections.emptyList();
            safeFreezePkgs = Collections.emptyList();
            summary = "已识别索尼 " + dev.romName + "：具备独立实体快门键，音量键映射空间充裕。";

            fillStandardSafeSlots(adv, defs, "Xperia UI");

        } else if ("HiOS".equals(fam)) {
            assistName = "Folax AI 助手";
            wakePhrase = "Hi Folax";
            assistPkgs = Arrays.asList("com.transsion.aivoiceassistant", "com.transsion.ella");
            safeFreezePkgs = assistPkgs;
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：已适配 Folax/Ella 拦截与截屏/息屏保护。";

            fillStandardSafeSlots(adv, defs, dev.romName);

        } else {
            assistName = "Pixel".equals(fam) ? "Google / 系统默认助理" : "系统默认语音助手";
            wakePhrase = "系统语音唤醒";
            assistPkgs = Collections.emptyList();
            safeFreezePkgs = Collections.emptyList();
            summary = "已识别 " + dev.brandGroup + " " + dev.romName + "：标准 AOSP 按键布局，已内置截屏、息屏与相机自动避让。";

            fillStandardSafeSlots(adv, defs, dev.romName);
        }

        List<String> installedOfficial = new ArrayList<>();
        for (String p : assistPkgs) {
            if (hasPkg(ctx, p)) installedOfficial.add(p);
        }

        OemProfile result = new OemProfile(
                fam, dev.romName, dev.brandGroup, assistName, wakePhrase, circleName,
                assistPkgs, circlePkgs, safeFreezePkgs,
                installedOfficial, summary, a11yShortcutOn, adv, defs
        );
        cachedProfile = result;
        cachedProfileAtMs = android.os.SystemClock.uptimeMillis();
        return result;
    }

    private static void fillStandardSafeSlots(Map<String, SlotAdvice> adv, Map<String, String> defs, String romLabel) {
        adv.put(Prefs.SLOT_COMBO_BOTH, new SlotAdvice(RiskLevel.SAFE, romLabel + " 推荐 · 零冲突", "不与系统单键冲突"));
        adv.put(Prefs.SLOT_LONG_UP, new SlotAdvice(RiskLevel.SAFE, "安全推荐", "短按原生调音量，长按不冲突"));
        adv.put(Prefs.SLOT_LONG_DOWN, new SlotAdvice(RiskLevel.ISOLATED, "已防截屏误触", "电源+音量- 截屏自动避让"));
        adv.put(Prefs.SLOT_DOUBLE_UP, new SlotAdvice(RiskLevel.SAFE, "安全可用", "单击原生调音量"));
        adv.put(Prefs.SLOT_DOUBLE_DOWN, new SlotAdvice(RiskLevel.SAFE, "安全可用", "单击原生调音量"));

        defs.put(Prefs.SLOT_COMBO_BOTH, Prefs.TARGET_GOOGLE_VOICE);
        defs.put(Prefs.SLOT_LONG_UP, Prefs.TARGET_CTS);
        defs.put(Prefs.SLOT_LONG_DOWN, Prefs.TARGET_NONE);
        defs.put(Prefs.SLOT_DOUBLE_UP, Prefs.TARGET_NONE);
        defs.put(Prefs.SLOT_DOUBLE_DOWN, Prefs.TARGET_NONE);
    }

    private static boolean isSystemA11yShortcutEnabled(Context ctx) {
        try {
            String target = Settings.Secure.getString(ctx.getContentResolver(), "accessibility_shortcut_target_service");
            return target != null && !target.trim().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean probeAnyEnabled(Context ctx, String... keys) {
        for (String k : keys) {
            try {
                int v1 = Settings.System.getInt(ctx.getContentResolver(), k, 0);
                if (v1 > 0) return true;
            } catch (Throwable ignored) {}
            try {
                int v2 = Settings.Secure.getInt(ctx.getContentResolver(), k, 0);
                if (v2 > 0) return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static boolean hasPkg(Context ctx, String pkg) {
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
