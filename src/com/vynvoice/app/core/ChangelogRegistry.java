package com.vynvoice.app.core;

import java.util.Arrays;
import java.util.List;

/**
 * VynVoice（灵语） 完整版本更新日志注册表（供设置页「更新日志」二级菜单渲染）。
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
                    "v2.0.3", "最新正式版", "修复澎湃 OS 4.0 长按延迟缺失导致 0ms 误触发电源键 · 兼容 Stellar 提权识别",
                    Arrays.asList(
                            "根治小米澎湃 OS（含 HyperOS 4.0）secure/long_press_timeout 键值缺失（null）引发的 0ms 电源键问题：小米 MiuiShortcutTriggerHelper 在该键缺失时默认返回 0ms，导致开启电源键唤醒或直唤 AI 后轻碰即触发小爱/关机菜单、无法短按锁屏。现于开启直唤前与一键还原时，只要检测到该键缺失、非数字或小于 150ms，一律自动补写安全值 400ms，并顺带清理旧版残留 power_button_long_press=5。",
                            "扩展免提权异常检测覆盖 HyperOS long_press_timeout 缺失状态，临时 Root 失效时首页也会主动展示快捷「一键还原」入口，并在修复缺失长按延迟后提示按需重启一次使 PowerKeyRule 重新加载。",
                            "完善 Shizuku 兼容生态识别：ShizukuBridge 与清单 queries 新增对 Stellar（roro.stellar.manager）、Shizuku Plus（af.shizuku.plus.api）及活跃 Binder 的直接识别，免去无谓的未安装提示。"
                    )),
            new Release(
                    "v2.0.2", "正式版", "修复小米澎湃 OS Root 电源键冲突与无损还原 · 支持临时 Root 失效后经 Shizuku 还原",
                    Arrays.asList(
                            "修复小米澎湃 OS / MIUI（含 HyperOS 3/4）Root 模式双轨电源键冲突：写入长按电源键策略时不再触碰 global/power_button_long_press，仅精准操作小米系统键 system/long_press_power_key，彻底避免与小米自研 PowerKeyRule 冲突引发电源键短按锁屏异常或误弹关机菜单。",
                            "重构一键无损还原与防删键机制：HyperOS 还原永不执行 settings delete 删除电源键项，而是显式写回安全值（power_button_long_press=1、long_press_power_key=备份值或 none）并自动修复旧版残留 5 / launch_google_search 及异常极小长按时长（<150ms）；补齐 android.app.role.ASSISTANT 增量备份还原、--user 0 用户槽适配及无备份兜底恢复，还原失败时保留备份不清空。",
                            "新增临时 Root 友好的 Shizuku 降级还原通道：即使临时 Root 重启失效，只要启动 Shizuku 仍可直接恢复已冻结官方助手并完成系统电源键无损还原，并在首页自动检测残留电源键覆盖显示快捷「一键还原」入口。"
                    )),
            new Release(
                    "v2.0.1", "正式版", "录屏启动保护",
                    Arrays.asList("录屏窗口优先于语音与圈选匹配，录屏启动时取消待执行的助手转接，避免误返回。")),
            new Release(
                    "v2.0.0", "正式版",
                    "大幅降低语音拦截延迟 · 修复取消唤起后短按电源键熄屏误重唤",
                    Arrays.asList(
                            "重构悬浮语音窗扫描为 Leading + Trailing 合并尾随补扫（冷却 110ms，事件缓冲 25ms），彻底修复 OriginOS 等 ROM 先出流光动画触发冷却导致 50ms 后弹出的蓝心小V底栏被丢弃、干等 500~600ms 才拦截的问题，同时保留 HyperOS 2 侧滑返回防卡屏保护。",
                            "优化浮层窗口前置尺寸过滤，保留底部刚滑出的语音条（首帧抢拦），继续过滤 0x0 隐藏窗与侧边细长手势条；Google 语音（VIS）拦截转接缓冲压缩至 45~55ms，独占音频焦点脉冲同步压缩至 35ms 避免抢麦。",
                            "新增熄屏/锁屏过渡五重防误唤保护：动态监听 ACTION_SCREEN_OFF 立即取消挂起补扫与转接任务、拦截前校验亮屏交互态与刚进入锁屏 1.6 秒静默保护、过滤纯窗口移除事件（WINDOWS_CHANGE_REMOVED），并对同一残留 windowId 去重，彻底修复「长按电源键唤起再取消后，短按熄屏又把 Gemini 唤出来」的问题。",
                            "「Shizuku / Root 强力释麦与减闪屏」调整为默认关闭，避免每次拦截都 force-stop 蓝心小V/小爱导致下次唤醒被迫冷启动拖慢半秒（仅在遇占麦或残影时手动开启即可）。"
                    )
            ),
            new Release(
                    "v1.9.7",
                    "Root 电源键与稳定性修复版",
                    "修复 Root 冻结官方助手后长按电源键无响应 · 修复小米 15 / HyperOS 2 卡屏与返回键失灵",
                    Arrays.asList(
                            "新增 Root 底层物理电源键直通守护（RootPowerKeyWatcher）：在 ColorOS 15 / OriginOS / HyperOS 国行等硬编码官方助手的 ROM 中，冻结小布/小V/小爱或将默认 AI 设为 Muse / DeepSeek / Claude / 豆包等非系统原生助理时，通过 UID 0 精准监听实体电源键节点（严格剔除触摸屏与传感器，待机 0% CPU），长按电源键直接唤起当前所选 AI，彻底修复「冻结官方助手后长按电源键直接出不来了」的问题，并完整避让短按锁屏、息屏亮屏、通话、截屏与电源+音量关机菜单。",
                            "修复 RootSystemPatcher 写入与还原：补齐 ColorOS 14/15 真实系统键 system/quick_turn_on_voice_assistant 的增量备份、写入与一键还原；清理残留或已冻结的 voice_interaction_service；支持非系统助理目标独立写入电源键直通；恢复/还原自动识别系统实际已禁用的官方包。",
                            "彻底修复小米 15（HyperOS 2 / Android 15）偶发卡屏与返回键/侧滑返回无法使用的问题：缓存 OemProfile 消除无障碍事件路径上的高频 PackageManager/Settings Binder IPC；普通应用零 getRootInActiveWindow() 查询；浮层扫描前置过滤输入法、系统栏与细长手势边缘窗并增加可见面积校验与同包连触 25 秒熔断保护；新增无障碍动态标志精简（关闭音量键手势时自动卸除 FLAG_REQUEST_FILTER_KEY_EVENTS，返回键彻底零经过本服务）；加固透明快捷中转页为不可触控/不可聚焦防止遮挡。"
                    )
            ),
            new Release(
                    "v1.9.6",
                    "圈搜独立版",
                    "模型列表新增「谷歌圈搜」独立选项 · 主按钮智能去重通栏放大",
                    Arrays.asList(
                            "首页「默认 AI 模型」展开网格直接加入「谷歌圈搜」胶囊，可直接将默认 AI、音量键手势、语音拦截与快捷磁贴一键设为谷歌圈搜。",
                            "当默认 AI 已选「谷歌圈搜」时自动隐藏右侧重复副按钮并将主按钮通栏拉满；选 Google 语音 / Gemini 时并排展示「谷歌圈搜」；选非 Google 模型时隐藏并通栏拉满。"
                    )
            ),
            new Release(
                    "v1.9.5",
                    "国产圈选替换版",
                    "国产圈选自动换谷歌圈选 · 全品牌圈搜/识屏精准识别与一键捕捉",
                    Arrays.asList(
                            "新增「国产圈选自动换谷歌圈选」（默认开启，仅当默认 AI 为 Google 语音 / Gemini / 谷歌圈选时生效）：触发本机自带圈选或识屏（OriginOS 小V圈搜 / HyperOS 超级小爱圈屏·传送门 / ColorOS 小布识屏 / HarmonyOS 智慧识屏 / MagicOS YOYO 识屏 / Flyme Aicy 识屏）时，自动退掉国产遮罩层并无缝切换为谷歌圈选（Circle to Search），绝不误拦正常截屏与录屏。",
                            "自动捕捉模式升级支持「加入语音拦截」与「加入圈选替换」双按钮，遇到新版 ROM 改包名时 15 秒一键录入即可生效。"
                    )
            ),
            new Release(
                    "v1.9.4",
                    "音量键自选与通栏布局版",
                    "音量键自由调节开关 · 非谷歌模型主按钮通栏放大 · 150 级精细音量精准还原",
                    Arrays.asList(
                            "实体按键手势新增「允许音量键正常调节音量」自选开关（默认开启）：开启时点按 100% 原生调音量，唤起 AI 后自动适配 OriginOS / HyperOS / ColorOS 150 级精细音量精准还原（含 Shizuku/Root 兜底）；关闭后已开启手势的对应按键彻底不调节音量、不弹音量条。",
                            "首页快捷按钮按所选模型自适应排布：选中 Google 语音 / Gemini 时并排显示「谷歌圈选」；切换为非 Google 模型（ChatGPT / Muse / Grok / Claude 等）时自动隐藏「谷歌圈选」并将左侧主按钮通栏拉满。"
                    )
            ),
            new Release(
                    "v1.9.3",
                    "语音唤醒拦截与 Grok 修复版",
                    "国产语音助手唤醒自动拦截 · Grok 精准路由与语音直达",
                    Arrays.asList(
                            "新增「语音唤醒 · 国产助手自动拦截」并提升至功能页核心位：喊本机自带唤醒词（小V小V / 小爱同学 / 小布小布 / 你好YOYO / 小艺小艺等）或长按电源键时，通过悬浮语音窗口深度扫描（TYPE_WINDOWS_CHANGED + InteractiveWindows）自动检测并拦截国产助手，瞬时音频焦点脉冲 + Shizuku/Root 强力释麦后无缝转接所选 AI，无需再依赖音量键。",
                            "彻底修复选中 Grok 时误调用 Google 语音的问题：修正桌面快捷入口（QuickTriggerActivity）、Root 默认助理写入（RootSystemPatcher）与 Shizuku 自动恢复（VynVoiceShizukuProvider）对第三方 AI 的硬编码覆盖，新增「Grok 语音对话」多级直达引擎并保留「Grok」主界面快捷入口。"
                    )
            ),
            new Release(
                    "v1.9.2",
                    "Meta Muse 适配版",
                    "新增 Meta Muse（语音对话 & 主界面）全链路适配与多级语音直达引擎",
                    Arrays.asList(
                            "多 AI 生态正式新增 Meta Muse（com.facebook.aura），提供「Muse 语音对话」与「Muse 文字对话」双目标选项，自动联动默认 AI 卡片、官方助手拦截替换、5 组实体音量键手势与控制中心快捷磁贴。",
                            "为「Muse 语音对话」打造四级智能语音直达引擎：优先探测系统助理入口（VoiceInteractionService / ACTION_ASSIST）与标准语音指令（ACTION_VOICE_COMMAND），再动态探测导出/Root 私有语音 Activity；若未暴露外部语音入口，则必达拉起 Muse 主界面，并在无障碍已开启时触发 4.5 秒一次性安全语音按钮自动点击（内置已在通话防误挂保护，不匹配时自动回落主界面并输出候选按钮诊断日志）。",
                            "同步完善默认数字助理识别与 Root / Shizuku 通道对 Muse 的兼容判断，绝不在未声明系统助理能力时误改系统默认助理。"
                    )
            ),
            new Release(
                    "v1.9.1",
                    "原生圈选增强版",
                    "Android 15+ CSService 原生圈选直通 · VIS 冷启动重绑退避重试",
                    Arrays.asList(
                            "新增 Android 15–17 原生 ContextualSearchManager（CSService）圈选通道：当系统已注册 contextual_search 且具备 UID 0（Root 模式或 Root 版 Shizuku）时，触发圈选搜索无需热切默认数字助理、无 180ms 延迟与边闪；若厂商默认包为空或非 Google，自动执行 5 秒临时覆写（cmd contextual_search set temporary-package），零系统文件修改、到期自动还原。",
                            "全面升级免 Root / Shizuku 场景的 VIS 唤起稳定性：新增后台被杀冷启动重绑退避重试机制（第 1 次返回 false 触发系统重新绑定 VIS 后，短延迟 220ms/300ms 自动补试），显著降低被国产 ROM 杀后台后误降级成 Google Lens 的概率。",
                            "设置页「Google 底层通道与行为」新增 CSService 15+ 手动通道与本机 contextual_search 实时探测状态条，并同步输出至实时诊断日志方便真机排查。"
                    )
            ),
            new Release(
                    "v1.9.0",
                    "液态玻璃与 Root 重设计版",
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
                            "正式接入 GitHub 官方仓库（github.com/Lcy040109/VynVoice）自动更新系统：支持 GitHub Releases API + Web 重定向双通道防限流检测、启动 6 小时静默检查、新版本弹窗与 APK 直链下载，以及版本升级后首次打开的「新版本亮点」提示。",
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
                            "无障碍服务更名为「VynVoice（灵语） 快捷助手」并补全 flagDefault|flagRequestFilterKeyEvents 规范声明。"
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
