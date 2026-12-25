package com.vynvoice.app.core;

import android.content.Context;
import android.os.Build;
import java.lang.reflect.Method;
import java.util.Locale;

/**
 * 全品牌手机 ROM 与主流 Android 版本（Android 8.0 / API 26 ~ Android 17 / API 37）识别引擎：
 * 覆盖 vivo/iQOO、小米/Redmi/POCO、OPPO/一加/realme、华为、荣耀、三星、魅族、
 * 努比亚/红魔/中兴、摩托罗拉/联想、华硕/ROG、Nothing/CMF、索尼、传音(TECNO/Infinix/itel)、Google Pixel 及类原生 AOSP。
 */
public final class DeviceDetector {
    public static final class Profile {
        public final String romName;
        public final String romFamily;
        public final String brandGroup;
        public final String modelLabel;
        public final String androidRelease;
        public final int sdkInt;
        public final float cardRadiusDp;
        public final int accentLight;
        public final int accentDark;
        public final int accentEndDark;

        public Profile(String romName, String romFamily, String brandGroup, String modelLabel,
                       String androidRelease, int sdkInt,
                       float cardRadiusDp, int accentLight, int accentDark, int accentEndDark) {
            this.romName = romName;
            this.romFamily = romFamily;
            this.brandGroup = brandGroup;
            this.modelLabel = modelLabel;
            this.androidRelease = androidRelease;
            this.sdkInt = sdkInt;
            this.cardRadiusDp = cardRadiusDp;
            this.accentLight = accentLight;
            this.accentDark = accentDark;
            this.accentEndDark = accentEndDark;
        }

        public String badge() {
            return modelLabel + " · " + romName + " · Android " + androidRelease;
        }

        public String androidCompatTier() {
            if (sdkInt >= 35) return "Android " + androidRelease + " (API " + sdkInt + " · ECM/BAL 全适配)";
            if (sdkInt >= 33) return "Android " + androidRelease + " (API " + sdkInt + " · 受限设置适配)";
            if (sdkInt >= 29) return "Android " + androidRelease + " (API " + sdkInt + " · Role/手势适配)";
            return "Android " + androidRelease + " (API " + sdkInt + " · 经典兼容模式)";
        }
    }

    private static volatile Profile cached;

    private DeviceDetector() {}

    public static Profile detect(Context ctx) {
        if (cached != null) return cached;
        String mfg = safe(Build.MANUFACTURER);
        String brand = safe(Build.BRAND);
        String model = safe(Build.MODEL);
        String disp = safe(Build.DISPLAY);
        String lowM = mfg.toLowerCase(Locale.ROOT);
        String lowB = brand.toLowerCase(Locale.ROOT);
        String lowDisp = disp.toLowerCase(Locale.ROOT);

        String market = firstNonEmpty(
                getProp("ro.product.marketname"),
                getProp("ro.vivo.market.name"),
                getProp("ro.vendor.oplus.market.name"),
                getProp("ro.oppo.market.name"),
                getProp("ro.config.marketing_name"),
                getProp("ro.product.vendor.marketname"),
                getProp("ro.product.odm.marketname"),
                getProp("ro.meizu.product.model")
        );
        if (market.isEmpty() || "null".equalsIgnoreCase(market)) {
            market = (!brand.isEmpty() && !model.toLowerCase(Locale.ROOT).startsWith(lowB))
                    ? (brand + " " + model) : model;
        }

        String romName = "Android " + safe(Build.VERSION.RELEASE);
        String romFamily = "AOSP";
        String brandGroup = brand.isEmpty() ? "Android" : brand;
        float cardRadius = 22f;
        int accL = 0xFF007AFF;
        int accD = 0xFF0A84FF;
        int accEndD = 0xFF409CFF;

        String vivoDisp = getProp("ro.vivo.os.build.display.id");
        String vivoName = getProp("ro.vivo.os.name");
        String hyperVer = getProp("ro.mi.os.version.name");
        String miuiVer = getProp("ro.miui.ui.version.name");
        String oplusVer = firstNonEmpty(getProp("ro.build.version.oplusrom"), getProp("ro.build.version.opporom"));
        String oxygenVer = getProp("ro.oxygen.version");
        String realmeVer = getProp("ro.build.version.realmeui");
        String magicVer = firstNonEmpty(getProp("ro.build.version.magic"), getProp("ro.honor.version"));
        String harmonyVer = firstNonEmpty(getProp("hw_sc.build.platform.version"), getProp("hw_sc.build.os.version"));
        String emuiVer = getProp("ro.build.version.emui");
        String oneUiRaw = getProp("ro.build.version.oneui");
        String flymeVer = firstNonEmpty(getProp("ro.flyme.version.id"), lowDisp.contains("flyme") ? disp : "");
        String nubiaVer = firstNonEmpty(getProp("ro.build.nubia.rom.code"), getProp("ro.build.MiFavor_version"));
        String zuiVer = firstNonEmpty(getProp("ro.com.zui.version"), getProp("ro.zui.version"));
        String nothingVer = firstNonEmpty(getProp("ro.nothing.version.id"), getProp("ro.build.nothing.version"));
        String asusVer = getProp("ro.build.asus.version");
        String transsionVer = firstNonEmpty(getProp("ro.tranos.version"), getProp("ro.os_product.version"));

        if (!vivoDisp.isEmpty() || !vivoName.isEmpty() || lowM.contains("vivo") || lowB.contains("vivo") || lowB.contains("iqoo")) {
            brandGroup = lowB.contains("iqoo") ? "iQOO" : "vivo";
            String dispLow = vivoDisp.toLowerCase(Locale.ROOT);
            String nameLow = vivoName.toLowerCase(Locale.ROOT);
            // OriginOS 底层 ro.vivo.os.name 仍可能保留 "Funtouch"，必须优先以 display.id 判断是否为 OriginOS
            boolean isOrigin = dispLow.contains("origin");
            boolean isFuntouch = !isOrigin && (dispLow.contains("funtouch") || (vivoDisp.isEmpty() && nameLow.contains("funtouch")));
            romFamily = isFuntouch ? "FuntouchOS" : "OriginOS";
            romName = !vivoDisp.isEmpty() ? vivoDisp : (isFuntouch ? "Funtouch OS" : "OriginOS");
            cardRadius = 24f;
            accL = 0xFF2662FF;
            accD = 0xFF4B84FF;
            accEndD = 0xFF70A1FF;
        } else if (!hyperVer.isEmpty() || !miuiVer.isEmpty()
                || lowM.contains("xiaomi") || lowB.contains("xiaomi") || lowB.contains("redmi") || lowB.contains("poco")) {
            brandGroup = lowB.contains("redmi") ? "Redmi" : (lowB.contains("poco") ? "POCO" : "小米");
            romFamily = "HyperOS";
            if (!hyperVer.isEmpty()) {
                romName = hyperVer.startsWith("OS") ? ("HyperOS " + hyperVer.substring(2)) : ("HyperOS " + hyperVer);
            } else if (!miuiVer.isEmpty()) {
                romName = miuiVer.startsWith("V") ? ("MIUI " + miuiVer.substring(1)) : ("MIUI " + miuiVer);
            } else {
                romName = "HyperOS";
            }
            cardRadius = 24f;
            accL = 0xFF0D84FF;
            accD = 0xFF2E96FF;
            accEndD = 0xFF56ADFF;
        } else if (!oplusVer.isEmpty() || !oxygenVer.isEmpty() || !realmeVer.isEmpty()
                || lowM.contains("oppo") || lowB.contains("oppo") || lowB.contains("oneplus") || lowB.contains("realme")) {
            boolean isOnePlus = lowB.contains("oneplus") || lowM.contains("oneplus");
            boolean isRealme = lowB.contains("realme") || lowM.contains("realme");
            brandGroup = isOnePlus ? "一加" : (isRealme ? "真我 realme" : "OPPO");
            romFamily = "ColorOS";
            if (!oxygenVer.isEmpty()) {
                romName = "OxygenOS " + cleanVer(oxygenVer);
            } else if (!realmeVer.isEmpty() && isRealme) {
                romName = "realme UI " + cleanVer(realmeVer);
            } else if (!oplusVer.isEmpty()) {
                romName = "ColorOS " + cleanVer(oplusVer);
            } else {
                romName = isOnePlus ? "ColorOS / OxygenOS" : (isRealme ? "realme UI" : "ColorOS");
            }
            cardRadius = 22f;
            accL = 0xFF0F6EFF;
            accD = 0xFF3388FF;
            accEndD = 0xFF5AA0FF;
        } else if (!magicVer.isEmpty() || lowB.contains("honor") || lowM.contains("honor")) {
            brandGroup = "荣耀";
            romFamily = "MagicOS";
            romName = !magicVer.isEmpty() ? ("MagicOS " + cleanVer(magicVer)) : "MagicOS";
            cardRadius = 22f;
            accL = 0xFF0A59F7;
            accD = 0xFF317AF7;
            accEndD = 0xFF5B96FF;
        } else if (!harmonyVer.isEmpty() || !emuiVer.isEmpty() || lowM.contains("huawei") || lowB.contains("huawei")) {
            brandGroup = "华为";
            romFamily = "HarmonyOS";
            if (!harmonyVer.isEmpty()) {
                romName = "HarmonyOS " + cleanVer(harmonyVer);
            } else if (!emuiVer.isEmpty()) {
                romName = emuiVer.toUpperCase(Locale.ROOT).contains("EMUI") ? emuiVer : ("EMUI " + cleanVer(emuiVer));
            } else {
                romName = "HarmonyOS";
            }
            cardRadius = 22f;
            accL = 0xFF0A59F7;
            accD = 0xFF317AF7;
            accEndD = 0xFF5B96FF;
        } else if (!oneUiRaw.isEmpty() || lowM.contains("samsung") || lowB.contains("samsung")) {
            brandGroup = "三星";
            romFamily = "OneUI";
            romName = formatOneUiVersion(oneUiRaw);
            cardRadius = 26f;
            accL = 0xFF0381FE;
            accD = 0xFF3E9BFF;
            accEndD = 0xFF66B2FF;
        } else if (!flymeVer.isEmpty() || lowM.contains("meizu") || lowB.contains("meizu")) {
            brandGroup = "魅族";
            romFamily = "Flyme";
            romName = !flymeVer.isEmpty() && flymeVer.toLowerCase(Locale.ROOT).contains("flyme")
                    ? flymeVer : "Flyme";
            cardRadius = 20f;
            accL = 0xFF1F75FE;
            accD = 0xFF3E8CFF;
            accEndD = 0xFF66A6FF;
        } else if (!nubiaVer.isEmpty() || lowM.contains("nubia") || lowB.contains("nubia")
                || lowB.contains("redmagic") || lowM.contains("zte") || lowB.contains("zte")) {
            boolean isRedMagic = lowB.contains("redmagic") || model.toLowerCase(Locale.ROOT).contains("nx");
            brandGroup = isRedMagic ? "红魔 / 努比亚" : (lowM.contains("zte") ? "中兴" : "努比亚");
            romFamily = "MyOS";
            romName = isRedMagic ? "REDMAGIC OS" : (!nubiaVer.isEmpty() ? ("MyOS " + cleanVer(nubiaVer)) : "MyOS");
            cardRadius = 22f;
            accL = 0xFFD92D4B;
            accD = 0xFFF43F5E;
            accEndD = 0xFFFB7185;
        } else if (!zuiVer.isEmpty() || lowM.contains("motorola") || lowB.contains("motorola")
                || lowM.contains("lenovo") || lowB.contains("lenovo")) {
            boolean isMoto = lowM.contains("motorola") || lowB.contains("motorola");
            brandGroup = isMoto ? "摩托罗拉" : "联想";
            romFamily = "ZUI";
            romName = !zuiVer.isEmpty() ? ("ZUXOS / ZUI " + cleanVer(zuiVer)) : (isMoto ? "Hello UI / MYUI" : "ZUI");
            cardRadius = 22f;
        } else if (!nothingVer.isEmpty() || lowM.contains("nothing") || lowB.contains("nothing") || lowB.contains("cmf")) {
            brandGroup = "Nothing";
            romFamily = "NothingOS";
            romName = !nothingVer.isEmpty() ? ("Nothing OS " + cleanVer(nothingVer)) : "Nothing OS";
            cardRadius = 24f;
        } else if (!asusVer.isEmpty() || lowM.contains("asus") || lowB.contains("asus")) {
            brandGroup = "华硕 / ROG";
            romFamily = "ZenUI";
            romName = model.toLowerCase(Locale.ROOT).contains("rog") ? "ROG UI" : "ZenUI";
            cardRadius = 20f;
        } else if (lowM.contains("sony") || lowB.contains("sony")) {
            brandGroup = "索尼";
            romFamily = "XperiaUI";
            romName = "Xperia UI";
            cardRadius = 20f;
        } else if (!transsionVer.isEmpty() || lowM.contains("transsion") || lowB.contains("tecno")
                || lowB.contains("infinix") || lowB.contains("itel")) {
            brandGroup = lowB.contains("infinix") ? "Infinix" : (lowB.contains("tecno") ? "TECNO" : "传音");
            romFamily = "HiOS";
            romName = lowB.contains("infinix") ? "XOS" : "HiOS";
            cardRadius = 22f;
        } else if (lowM.contains("google") || lowB.contains("google") || model.toLowerCase(Locale.ROOT).contains("pixel")) {
            brandGroup = "Google Pixel";
            romFamily = "Pixel";
            romName = "Pixel UI";
            cardRadius = 24f;
        }

        cached = new Profile(
                romName, romFamily, brandGroup, market,
                safe(Build.VERSION.RELEASE), Build.VERSION.SDK_INT,
                cardRadius, accL, accD, accEndD
        );
        return cached;
    }

    private static String formatOneUiVersion(String raw) {
        if (raw == null || raw.isEmpty()) return "One UI";
        try {
            int v = Integer.parseInt(raw.trim());
            int major = v / 10000;
            int minor = (v % 10000) / 100;
            int patch = v % 100;
            if (major > 0) {
                return patch > 0
                        ? ("One UI " + major + "." + minor + "." + patch)
                        : ("One UI " + major + "." + minor);
            }
        } catch (Throwable ignored) {}
        return "One UI";
    }

    private static String cleanVer(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("V") || s.startsWith("v")) s = s.substring(1);
        if (s.length() > 14) s = s.substring(0, 14);
        return s;
    }

    public static String getProp(String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            Object v = get.invoke(null, key, "");
            return v == null ? "" : v.toString().trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String firstNonEmpty(String... vals) {
        for (String v : vals) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
