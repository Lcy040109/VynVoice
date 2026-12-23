package com.gvoice.air.core;

import java.util.Arrays;
import java.util.List;

/**
 * GVoice Air 完整版本更新日志注册表（供设置页「更新日志」二级菜单渲染）。
 */
public final class ChangelogRegistry {

    public static final class Release {
        public final String version;
        public final String date;
        public final String highlight;
        public final List<String> notes;

        public Release(String version, String date, String highlight, List<String> notes) {
            this.version = version;
            this.date = date;
            this.highlight = highlight;
            this.notes = notes;
        }
    }

    public static final String CURRENT_VERSION = "v" + AppMeta.VERSION_NAME;

    private static final List<Release> RELEASES = Arrays.asList(
            new Release(
                    "v1.9.0",
                    "最新正式版",
                    "SIM Air 鲜活蓝河液态玻璃配色 · Root 系统层模式全面重设计",
                    Arrays.asList(
                            "参考 SIM Air 视觉体系全面升级鲜活色彩与高通透液态玻璃：背景升级为清爽鲜活的「蓝河晴空 + 冰川青蓝 + 翡翠薄荷」环境光池（零廉价蓝紫），大幅提升液态玻璃通透折射对比度与外圈晶亮高光，让液态玻璃(72%)与磨砂玻璃(65%)质感肉眼鲜明可见。",
                            "主操作按钮升级为 SIM Air 同款全品牌自适应纯净实心主色（OriginOS 蓝河 #2662FF / HyperOS #0D84FF / ColorOS #0F6EFF / Apple #007AFF），同步美化顶部设备胶囊、圈选搜索柔蓝图标按钮与默认 AI 胶囊。",
                            "全面重设计功能页「Root 系统层模式」：新增带盾牌终端角标的卡片头、三格实时诊断仪表条（提权通道 / 电源键策略 / 系统快照）、长按电源键策略分段选择器（直唤默认 AI vs 仅改默认助理保留原厂电源键），以及未 Root 引导与一键自检检测入口。"
                    )
            ),
            new Release(
                    "v1.8.0",
                    "矢量图标与深度修复版",
                    "去 AI 味高定视觉重塑 · 精绘矢量图标 · 丝滑协同转场 · 全量 Bug 排查修复",
                    Arrays.asList(
                            "彻底重塑色彩体系告别廉价蓝紫 AI 味：移除背景荧光蓝紫/青色光斑、主按钮蓝紫渐变与卡片底部蓝紫染色，全面升级为克制通透的 Apple HIG / iOS 26 中性光学玻璃画布、曜石黑 / 象牙白实心主按钮与纯净中性次级按钮，同步保留磨砂(65%)与液态(72%)双模式独立调节。",
                            "全新内置 24×24 精绘矢量图标引擎（VectorIcons）：全面替换顶部「首选 AI」与「圈选搜索」及底部导航、设置列表中的僵硬 Unicode 符号（✦、◎、⚙、↺、♥、▾、›、‹），主按钮随所选 AI 自动切换双星芒 / 声波 / 对话矢量图标，圈选搜索升级为断环取景框矢量图标。",
                            "重构「功能」与「设置」左右切页动画为双页协同物理交错滑入与微缩景深，二级菜单页（更新日志 / 实时诊断日志）升级为 iOS 原生推入视差转场，消除旧版瞬隐瞬显的僵硬生切感。",
                            "全代码深度排查并修复 14 项底层 Bug 与逻辑缺陷：消除 10 处未关闭线程池泄漏与 Handler 销毁泄漏、补全暗色/浅色系统切换即时重绘、修复无障碍静默恢复音量干扰静音/震动模式、修复无障碍自愈回环误触熔断、修复 ChatGPT 语音默认助理被 Shizuku 误覆写回 Google、修复仅有 ACTION_ASSIST 时错误写入 voice_interaction_service、修复保活开关与 Root 状态文案 UI 不同步及开关/分段器快速点击动画打架等隐患。"
                    )
            ),
            new Release(
                    "v1.7.1",
                    "自动更新与图标版",
                    "GitHub 自动检查更新 · 纯净双星新图标",
                    Arrays.asList(
                            "正式接入 GitHub 官方仓库（github.com/ken-0819/GVoice-Air）自动更新系统：支持 GitHub Releases API + Web 重定向双通道防限流检测、启动 6 小时静默检查、新版本弹窗与 APK 直链下载，以及版本升级后首次打开的「新版本亮点」提示。",
                            "设置页升级为「更新日志与检查更新」中心，可一键手动检查更新、开关启动自动检查或直达 GitHub Releases 页面。",
                            "精修应用桌面图标：移除前景圆环气泡与高光弧，仅保留纯净渐变双星与背景双半圆光晕，视觉更利落高级。"
                    )
            ),
            new Release(
                    "v1.7.0",
                    "保活与音量键重构",
                    "后台隐身保活 · 无障碍自动守护 · 原生放行长按音量键",
                    Arrays.asList(
                            "设置页新增「后台隐身与无障碍保活」：支持「后台隐藏卡片（最近任务隐身）」（免遭一键清后台误杀）、静音最小化「前台常驻保活服务」与「无障碍掉线自动守护」（系统悄悄关闭无障碍后 350ms 自动拉回，内置防循环熔断与开机自启恢复）。",
                            "无障碍服务配置补全 Android 17 关键属性 android:isAccessibilityTool=\"true\"，解决开启后侧滑退出设置页即被系统回收的问题。",
                            "重构实体音量键状态机为「点按 100% 原生放行 + 达到判定时长才触发 AI」：彻底解决开启长按音量下键后点按无法降低音量的问题，触发瞬间与松手后自动静默恢复原始音量且绝不卡住音量条。"
                    )
            ),
            new Release(
                    "v1.6.2",
                    "视觉与悬浮球版",
                    "全界面按钮网格统一 · ChatGPT 原生悬浮语音球热切 · OriginOS 识别修复",
                    Arrays.asList(
                            "统一功能页与设置页所有操作按钮网格：严格 1:1 等宽对齐、统一 40dp 高度、14dp 圆角与 12.5sp 字号，消除高低错位与中缝不齐。",
                            "新增 ChatGPT 语音原生悬浮球动态热切：已授权 Shizuku 或 Root 时，触发「ChatGPT 语音」自动毫秒级热切系统数字助理至 ChatGPT 并弹出透明悬浮语音球；下次触发 Google 语音或圈选搜索时自动无感切回 Google，实现双悬浮球无缝共存。",
                            "修复 OriginOS 7 因底层 ro.vivo.os.name 被误判为 FuntouchOS 导致「蓝心小V」显示为「Jovi」的问题，并修正 Root 模式等处硬编码文案。",
                            "无障碍服务更名为「GVoice Air 快捷助手」并补全 flagDefault|flagRequestFilterKeyEvents 规范声明。"
                    )
            ),
            new Release(
                    "v1.6.1",
                    "捐赠与免责版",
                    "捐赠支持 · 免责前置校验与收款码保存",
                    Arrays.asList(
                            "设置页新增「捐赠支持」入口，沿用双模式玻璃视觉风格。",
                            "内置完整「捐赠前免责声明」，严格勾选同意后才显示微信 / 支付宝合并付款码，取消勾选立即隐藏，并支持一键保存收款码至系统相册（兼容 Android 8–17）。"
                    )
            ),
            new Release(
                    "v1.6.0",
                    "功能里程碑",
                    "Root 系统层模式 · 全品牌全版本安卓适配 · 更新日志",
                    Arrays.asList(
                            "功能页新增「Root 模式（系统层直改）」，兼容 Magisk / KernelSU / APatch，支持一键系统层修改默认数字助理与长按电源键唤起、Root 穿透解锁并锁定无障碍、冻结/恢复自带官方语音助手，以及一键无损还原全部系统改动。",
                            "Root 模式开启时，ChatGPT 语音可直接以 UID 0 穿透拉起新版私有语音入口，后台唤起所有 AI 零延迟无 BAL 限制。",
                            "设置页新增「更新日志」独立二级菜单，清晰回溯每个版本改动。",
                            "全面适配 Android 8.0 ~ Android 17（API 26–37）及全主流品牌手机系统：vivo/iQOO (OriginOS/FuntouchOS)、小米/Redmi/POCO (HyperOS/MIUI)、OPPO/一加/realme (ColorOS/OxygenOS/realme UI)、华为 (HarmonyOS/EMUI)、荣耀 (MagicOS)、三星 (One UI)、魅族 (Flyme)、努比亚/红魔/中兴 (MyOS/REDMAGIC OS)、摩托罗拉/联想 (Hello UI/ZUXOS)、华硕/ROG (ZenUI/ROG UI)、Nothing OS、索尼 Xperia UI、传音 HiOS/XOS 与 Google Pixel。"
                    )
            ),
            new Release(
                    "v1.5.2",
                    "稳定性修复版",
                    "无障碍防断保活 · ChatGPT 强力唤起修复",
                    Arrays.asList(
                            "修复空无障碍列表被误判为读取失败导致「有时可以、有时不行」的 Bug。",
                            "Shizuku 一键放行永久 WRITE_SECURE_SETTINGS、电池白名单与后台弹窗，新增连接 700ms 稳定性复查与电池防杀入口。",
                            "修复 ChatGPT 非默认助理时 ACTION_ASSIST 静默秒退假成功问题，后台唤起自动走 Shizuku am start 与 API 34+ BAL 放行。"
                    )
            ),
            new Release(
                    "v1.5.1",
                    "视觉精修版",
                    "模型展开网格重做 · 日志二级页 · 滑块微缩点阵",
                    Arrays.asList(
                            "重做「默认 AI 模型」嵌入式选择器，展开为规整 2 列柔和玻璃胶囊网格。",
                            "「实时诊断日志」从设置页收纳进独立二级菜单，支持手势返回、清空与一键复制。",
                            "底部水滴导航点阵精细微缩并严格收进可拖动小滑块内部留白区。"
                    )
            ),
            new Release(
                    "v1.4.0",
                    "体验升级版",
                    "水滴玻璃导航 · 无障碍三态识别 · 首选 AI 全局联动",
                    Arrays.asList(
                            "按 glass-dock 规范原生重绘底部水滴玻璃导航栏，支持抛物线水滴、拖动预览吸附与磨砂/液态双模式独立记忆。",
                            "新增无障碍「运行中 / 已勾选未连接 / 未开启」三态识别与受限设置一键引导。",
                            "顶部主按钮、官方拦截目标与控制中心快捷磁贴双向同步。"
                    )
            ),
            new Release(
                    "v1.2.0 – v1.3.0",
                    "核心引擎版",
                    "对称防卡死音量键 · 官方助手拦截 · 多 AI 生态",
                    Arrays.asList(
                            "建立严格对称的音量键状态机，彻底解决长按后拖住音量条及短按无法调媒体音量的冲突。",
                            "新增官方语音助手拦截替换与 15 秒窗口包名捕捉，扩展支持 ChatGPT / Claude / DeepSeek / Grok / 豆包等十余款 AI。"
                    )
            ),
            new Release(
                    "v1.0.0 – v1.1.0",
                    "首个可用版",
                    "免 Root Google 语音 / 圈选搜索四层唤起引擎",
                    Arrays.asList(
                            "无线调试 Shizuku 设 Google 为默认数字助理，内置 VIS 直调 / Shizuku 代理 / 按键 219 / Intent 四层回退引擎。",
                            "支持 Apple HIG 磨砂与液态双模式玻璃外观及内置崩溃捕获页。"
                    )
            )
    );

    private ChangelogRegistry() {}

    public static List<Release> all() {
        return RELEASES;
    }
}
