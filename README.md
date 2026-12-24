<p align="center">
  <img src="docs/icon.svg" width="92" alt="GVoice Air 图标">
</p>
<h1 align="center">GVoice Air</h1>
<p align="center">面向全品牌 Android（Android 8.0 – 17）的轻量级免 Root / Root 多 AI 语音快捷唤起、官方助手拦截与无障碍保活工具。</p>
<p align="center">
  <a href="https://github.com/ken-0819/GVoice-Air/releases/latest"><img alt="最新版本" src="https://img.shields.io/github/v/release/ken-0819/GVoice-Air?style=flat-square&amp;color=0071E3"></a>
  <img alt="Android 8.0 - 17" src="https://img.shields.io/badge/Android-8.0%20--%2017-1E8E3E?style=flat-square">
  <img alt="APK 体积" src="https://img.shields.io/badge/APK-~258%20KB-1A1D26?style=flat-square">
  <a href="LICENSE"><img alt="Apache 2.0" src="https://img.shields.io/badge/License-Apache--2.0-5D6472?style=flat-square"></a>
</p>
<p align="center">
  <a href="https://github.com/ken-0819/GVoice-Air/releases/download/v1.9.7/GVoice-Air-1.9.7.apk"><strong>下载 v1.9.7 APK</strong></a> ·
  <a href="https://github.com/ken-0819/GVoice-Air/releases">全部版本</a> ·
  <a href="https://github.com/ken-0819/GVoice-Air/issues">反馈问题</a>
</p>

## 为什么做 GVoice Air

在国产 Android 系统（OriginOS、HyperOS、ColorOS、HarmonyOS / MagicOS 等）上，长按电源键通常被锁死在厂商自带语音助手（蓝心小V、小爱同学、小布、YOYO、小艺等），很难像海外机一样顺手唤起 **Google 语音 / Gemini 浮层**、**圈选搜索（Circle to Search）** 或 **ChatGPT 悬浮语音球**。

**GVoice Air** 采用纯 Java 原生自绘界面，零第三方 UI 框架依赖，安装包仅约 **258 KB**。它既可以在**免 Root + 无线调试（Shizuku）**下直接打通默认数字助理、双悬浮语音球热切与实体音量键无冲突唤起，也提供可选的 **Root 系统层模式**，让已 Root 设备从系统层一步到位修改电源键与默认助理。

---

## 核心功能

### 1. 多 AI 快捷唤起与双悬浮球热切
- **Google 语音 / Gemini 浮层**：四层自动降级触发引擎（`VIS 原生直调（含后台冷启动重绑退避重试）` → `VIS Shizuku 代理` → `KEYCODE_ASSIST 219` → `Google Voice / Gemini Direct Intent`）。
- **Google 圈选搜索（Circle to Search）**：Android 15–17 具备 UID 0 时优先走原生 `CSService (ContextualSearchManager)` 免切默认助理直通（支持 5 秒临时目标包覆写），其余场景无缝走 `VIS omni.entry_point=1`（含重绑重试）并兜底 Google Lens。
- **ChatGPT 透明悬浮语音球热切**：授权 Shizuku 或 Root 时，触发「ChatGPT 语音」自动毫秒级热切系统默认数字助理至 ChatGPT 并弹出悬浮语音球；下次唤起 Google 语音或圈选搜索时自动无感切回 Google，无需手动反复切换。
- **Meta Muse 语音多级直达**：新增 **Muse 语音对话 / Muse 文字对话**（`com.facebook.aura`），按「系统助理 VIS/ASSIST → `ACTION_VOICE_COMMAND` → 动态语音 Activity / Root 穿透 → 主界面 + 4.5s 无障碍安全自动点语音（带已在通话防误挂保护）」四级自动降级。
- **扩展多 AI 生态**：内置支持 **Meta Muse、Claude、DeepSeek、Grok、豆包 / 小豆、Operit AI、Kimi、Perplexity、通义千问 / Qwen、腾讯元宝、Microsoft Copilot**，并在后台唤起时自动走 Root / Shizuku `am start` 与 Android 14–17 BAL 放行。
- **全局联动**：顶部默认 AI 切换后，主界面快捷按钮、官方助手拦截目标、实体音量键手势与系统控制中心快捷磁贴自动同步。

### 2. 语音唤醒拦截（借道国产语音助手）与可选 Root 系统层模式
- **国产圈选自动换谷歌圈选**：当默认 AI 设为 Google / Gemini 时，触发本机自带圈选/识屏（小V圈搜、超级小爱圈屏/传送门、小布识屏、智慧识屏、YOYO 识屏等）自动退掉国产遮罩并无缝切换为 Google 圈选搜索（内置防正常截屏/录屏误触，支持 15 秒自定义捕捉录入）。
- **语音唤醒 & 官方助手自动拦截（无需音量键）**：自动识别本机 ROM 唤醒词（小V小V / 小爱同学 / 小布小布 / 你好 YOYO / 小艺小艺等）与官方助手包名，结合悬浮语音窗口深度扫描（`TYPE_WINDOWS_CHANGED` + InteractiveWindows）在喊出国产语音助手或长按电源键的瞬间自动退窗、抢占瞬时音频焦点释放麦克风（支持 Shizuku / Root `force-stop` 秒清占麦与闪屏），随即无感转接首选 AI；支持 15 秒语音唤醒/电源键窗口自动捕捉。
- **Root 模式（可选，支持 Magisk / KernelSU / APatch）**：
  - 实时三格诊断仪表条（提权通道 / 电源键策略 / 系统快照）与一键 `su` 自检；
  - 支持自由选择长按电源键策略（`直唤默认 AI` 或 `仅改默认助理、保留原厂电源键`），UID 0 直接写入 `ROLE_ASSISTANT`、`assistant` / `voice_interaction_service` 及各品牌电源键配置；
  - 可逆冻结 / 恢复本机自带官方语音助手（仅使用 `pm disable-user`，不删包、不触碰底层系统 AI 引擎）；
  - 首次修改前自动备份系统原始键值，支持随时一键无损还原。

### 3. 原生放行实体按键手势与全品牌 150 级音量精准还原
- **点按 100% 原生放行 + 唤起自动精准还原**：普通点按音量上/下键始终 100% 原生放行（Android 8–17 绝不失效）；触发 AI 与松手后通过多拍异步精准还原（全面适配 OriginOS / HyperOS / ColorOS 150 级精细音量，支持 Shizuku / Root 兜底还原）自动把音量静默恢复至按下前原值，绝不干扰静音/震动状态。
- **5 组独立手势**：支持「同时按音量±」「长按音量+」「长按音量-」「双击音量+」「双击音量-」，关闭总开关后自动收起分项并将音量键完全交还系统。
- **全品牌自动识别与避让**：自动识别息屏快拍/手电筒、电源+音量- 截屏、锁屏、相机快门、来电/通话与媒体播放场景并自动避让。

### 4. 后台隐身卡片与无障碍掉线自动守护
- **最近任务隐身**：支持 `setExcludeFromRecents`，让应用从多任务卡片消失，一键清理后台也不会误杀进程。
- **静音最小化前台保活**：采用 Android 14–17 规范的 `specialUse` 前台服务提升进程保活权重，支持开机与覆盖更新后自动恢复。
- **无障碍自动拉回**：声明 `android:isAccessibilityTool="true"` 并监听 `ENABLED_ACCESSIBILITY_SERVICES` 变化，系统悄悄关闭无障碍后通过持久 `WRITE_SECURE_SETTINGS` / Shizuku / Root 自动拉回（内置 15 秒 4 次防死循环熔断与自身写入防抖）。

### 5. 高定中性光学玻璃外观与内置更新
- 亮/暗色自适应中性光学玻璃界面，支持「**磨砂玻璃（默认 65%）**」与「**液态玻璃（默认 72%）**」双模式独立记忆强度调节。
- 内置 24×24 自绘矢量图标引擎与底部水滴玻璃导航栏，双页采用协同物理交错滑入，二级页采用 iOS 风格推入视差转场。
- 内置 GitHub Releases API + Web 重定向双通道自动检查更新与实时诊断日志（均收纳于设置页二级菜单）。

---

## 通道能力对比

| 功能能力 | 纯免 Root | 免 Root + Shizuku | Root 模式（UID 0） |
| --- | :---: | :---: | :---: |
| 快捷唤起主流 AI / 控制中心磁贴 | ✓ | ✓ | ✓ |
| 实体音量键原生放行长按 / 双击触发 | ✓ | ✓ | ✓ |
| 官方语音助手弹出拦截替换 | ✓ | ✓（支持 force-stop 减闪屏） | ✓（支持可逆冻结官方助手） |
| 一键设置默认数字助理（Google / ChatGPT） | 手动跳转设置页 | ✓（无线调试一键写入） | ✓（系统层直改 + 电源键直唤） |
| ChatGPT 透明悬浮语音球与 Google 双浮层热切 | 仅单默认助理生效 | ✓（毫秒级自动热切） | ✓（毫秒级热切 + 私有入口穿透） |
| 一键开启无障碍 & 掉线自动守护 | 需手动开启 | ✓（自动授 `WRITE_SECURE_SETTINGS`） | ✓（UID 0 强开与锁定） |

---

## 快速上手

1. 前往 [Releases](https://github.com/ken-0819/GVoice-Air/releases/latest) 下载最新 `GVoice-Air-x.x.x.apk` 安装（要求 Android 8.0 / API 26 及以上）。
2. **推荐配置（免 Root）**：启动 [Shizuku](https://github.com/RikkaApps/Shizuku)（无线调试），打开 GVoice Air → 切至底部「设置」→ 授权 Shizuku → 点击「Shizuku 设默认助理」与「一键开启无障碍」。
3. **Android 13 – 17 受限设置提示**：如系统禁止侧载应用开启无障碍，点击「解锁受限设置」进入应用信息页 → 点右上角 `⋮` → 允许受限制的设置，再返回开启无障碍即可。
4. **防杀保活建议**：在「设置 → 后台隐身与无障碍保活」中开启「后台隐藏卡片」「前台常驻保活服务」与「无障碍掉线自动守护」，并在电池设置中允许应用后台无限制运行。
5. **已 Root 设备**：可直接在首页开启「Root 模式（系统层直改）」，所有修改会自动备份原值，随时支持一键还原。

---

## 已适配 Android 版本与手机系统

- **Android 版本**：Android 8.0（API 26）~ Android 17（API 37），涵盖 Android 13+ 受限设置、Android 14+ `specialUse` 前台服务与 BAL 后台启动限制适配。
- **主流 ROM 家族**：vivo / iQOO（OriginOS / FuntouchOS）、小米 / Redmi / POCO（HyperOS / MIUI）、OPPO / 一加 / realme（ColorOS / OxygenOS / realme UI）、华为（HarmonyOS / EMUI）、荣耀（MagicOS）、三星（One UI）、魅族（Flyme）、努比亚 / 红魔 / 中兴（MyOS / REDMAGIC OS）、摩托罗拉 / 联想（Hello UI / ZUXOS）、华硕 / ROG（ZenUI / ROG UI）、Nothing OS、索尼 Xperia UI、传音 HiOS / XOS、Google Pixel 及类原生 AOSP。

---

## 从源码构建

本项目不依赖 Gradle 或重型 IDE，仅需标准 Android Build-Tools（`aapt2`、`d8`、`apksigner`）、`android-35` `android.jar`、JDK 11+ 与 Python 3 即可在 Linux / PRoot 环境下秒级编译：

```bash
git clone https://github.com/ken-0819/GVoice-Air.git
cd GVoice-Air
bash build.sh
```

- 首次本地构建若不存在 `scripts/gvoice-air.jks`，脚本会自动生成本地测试签名密钥（已通过 `.gitignore` 严格忽略，不会被提交至仓库）。
- 签名产物默认输出至 `dist/GVoice-Air-<version>.apk`，并自动校验 `resources.arsc` 未压缩且 4 字节对齐及 APK v2/v3 签名。

---

## 开源协议与致谢

本项目基于 [Apache License 2.0](LICENSE) 开源，完全免费使用。

项目集成了以下优秀开源组件（详见 [NOTICE](NOTICE)）：
- [RikkaApps / Shizuku-API](https://github.com/RikkaApps/Shizuku-API)（MIT License）
- [LSPosed / AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)（Apache License 2.0）

> 声明：本工具仅用于合法的系统快捷唤起与辅助操作，请遵循各平台与 AI 服务的使用条款；软件按“原样”提供，作者不对因系统策略更新或第三方应用变动导致的功能差异承担责任。
