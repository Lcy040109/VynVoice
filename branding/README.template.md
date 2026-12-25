<p align="center">
  <img src="docs/vynvoice-logo.png" width="116" alt="VynVoice（灵语）Logo">
</p>
<h1 align="center">VynVoice（灵语）</h1>
<p align="center">VynVoice 灵语｜全品牌 Android（Android 8.0 – 17）多 AI 语音助手快捷唤起与管理工具</p>
<p align="center">
  <a href="https://github.com/Lcy040109/VynVoice/releases/latest"><img alt="最新版本" src="https://img.shields.io/github/v/release/Lcy040109/VynVoice?style=flat-square&amp;color=4F46E5"></a>
  <img alt="Android 8.0 - 17" src="https://img.shields.io/badge/Android-8.0%20--%2017-1E8E3E?style=flat-square">
  <img alt="Package" src="https://img.shields.io/badge/Package-com.vynvoice.app-1A1D26?style=flat-square">
  <a href="LICENSE"><img alt="Apache 2.0" src="https://img.shields.io/badge/License-Apache--2.0-5D6472?style=flat-square"></a>
</p>
<p align="center">
  <a href="https://github.com/Lcy040109/VynVoice/releases/download/v{{VERSION}}/VynVoice-{{VERSION}}.apk"><strong>下载 v{{VERSION}} APK</strong></a> ·
  <a href="https://github.com/Lcy040109/VynVoice/releases">全部版本</a> ·
  <a href="https://github.com/Lcy040109/VynVoice/issues">反馈问题</a>
</p>

## 简介

**VynVoice（灵语）** 是一款面向全品牌 Android（Android 8.0 – 17）的轻量级免 Root / Root 多 AI 语音助手快捷唤起、官方助手拦截与无障碍保活工具。

本项目基于开源项目 [ken-0819/GVoice-Air](https://github.com/ken-0819/GVoice-Air)（Apache-2.0）进行独立品牌化维护，完整保留上游全部核心功能、界面架构与版本号，采用独立包名（`com.vynvoice.app`）、独立签名证书与自动化上游同步发布流程。

---

## 核心功能

### 1. 多 AI 快捷唤起与双悬浮球热切
- **Google 语音 / Gemini 浮层**：四层自动降级触发引擎（`VIS 原生直调（含后台冷启动重绑退避重试）` → `VIS Shizuku 代理` → `KEYCODE_ASSIST 219` → `Google Voice / Gemini Direct Intent`）。
- **Google 圈选搜索（Circle to Search）**：Android 15–17 具备 UID 0 时优先走原生 `CSService (ContextualSearchManager)` 免切默认助理直通（支持 5 秒临时目标包覆写），其余场景无缝走 `VIS omni.entry_point=1`（含重绑重试）并兜底 Google Lens。
- **ChatGPT 透明悬浮语音球热切**：授权 Shizuku 或 Root 时，触发「ChatGPT 语音」自动毫秒级热切系统默认数字助理至 ChatGPT 并弹出悬浮语音球；下次唤起 Google 语音或圈选搜索时自动无感切回 Google，无需手动反复切换。
- **Meta Muse 语音多级直达**：支持 **Muse 语音对话 / Muse 文字对话**（`com.facebook.aura`）四级智能语音直达引擎。
- **扩展多 AI 生态**：内置支持 **Meta Muse、Claude、DeepSeek、Grok、豆包 / 小豆、Operit AI、Kimi、Perplexity、通义千问 / Qwen、腾讯元宝、Microsoft Copilot**，并在后台唤起时自动走 Root / Shizuku `am start` 与 Android 14–17 BAL 放行。
- **全局联动**：顶部默认 AI 切换后，主界面快捷按钮、官方助手拦截目标、实体音量键手势与系统控制中心快捷磁贴自动同步。

### 2. 语音唤醒拦截与可选 Root 系统层模式
- **国产圈选自动换谷歌圈选**：当默认 AI 设为 Google / Gemini 时，触发本机自带圈选/识屏（小V圈搜、超级小爱圈屏/传送门、小布识屏、智慧识屏、YOYO 识屏等）自动退掉国产遮罩并无缝切换为 Google 圈选搜索（内置防正常截屏/录屏误触，支持 15 秒自定义捕捉录入）。
- **语音唤醒 & 官方助手自动拦截（无需音量键）**：自动识别本机 ROM 唤醒词（小V小V / 小爱同学 / 小布小布 / 你好 YOYO / 小艺小艺等）与官方助手包名，在喊出国产语音助手或长按电源键的瞬间自动退窗、释放麦克风并无感转接首选 AI；支持 15 秒语音唤醒/电源键窗口自动捕捉。
- **Root 模式（可选，支持 Magisk / KernelSU / APatch）**：
  - 实时三格诊断仪表条（提权通道 / 电源键策略 / 系统快照）与一键 `su` 自检；
  - 支持自由选择长按电源键策略（`直唤默认 AI` 或 `仅改默认助理、保留原厂电源键`）与底层物理电源键直通监听；
  - 可逆冻结 / 恢复本机自带官方语音助手（仅使用 `pm disable-user`，不删包、不触碰底层系统 AI 引擎）；
  - 首次修改前自动备份系统原始键值，支持随时一键无损还原。

### 3. 原生放行实体按键手势与全品牌 150 级音量精准还原
- **点按 100% 原生放行 + 唤起自动精准还原**：普通点按音量上/下键始终 100% 原生放行；触发 AI 与松手后通过多拍异步精准还原（全面适配 OriginOS / HyperOS / ColorOS 150 级精细音量），绝不干扰静音/震动状态。
- **5 组独立手势**：支持「同时按音量±」「长按音量+」「长按音量-」「双击音量+」「双击音量-」。
- **全品牌自动识别与避让**：自动识别息屏快拍/手电筒、电源+音量- 截屏、锁屏、相机快门、来电/通话与媒体播放场景并自动避让。

### 4. 后台隐身卡片与无障碍掉线自动守护
- **最近任务隐身**：支持 `setExcludeFromRecents`，防止一键清理后台误杀进程。
- **静音最小化前台保活**：采用 Android 14–17 规范的 `specialUse` 前台服务提升保活权重，支持开机与覆盖更新后自动恢复。
- **无障碍自动拉回**：声明 `android:isAccessibilityTool="true"` 并监听 `ENABLED_ACCESSIBILITY_SERVICES` 变化，系统悄悄关闭无障碍后通过 `WRITE_SECURE_SETTINGS` / Shizuku / Root 自动拉回。

### 5. 光学玻璃外观与内置自动更新
- 亮/暗色自适应中性光学玻璃界面，支持「磨砂玻璃」与「液态玻璃」双模式独立调节。
- 内置 GitHub Releases API + Web 重定向双通道自动检查更新（指向 `Lcy040109/VynVoice`）与实时诊断日志。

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

1. 前往 [Releases](https://github.com/Lcy040109/VynVoice/releases/latest) 下载最新 `VynVoice-{{VERSION}}.apk` 安装（要求 Android 8.0 / API 26 及以上）。
2. **推荐配置（免 Root）**：启动 [Shizuku](https://github.com/RikkaApps/Shizuku)（无线调试），打开 **VynVoice（灵语）** → 切至底部「设置」→ 授权 Shizuku → 点击「Shizuku 设默认助理」与「一键开启无障碍」。
3. **Android 13 – 17 受限设置提示**：如系统禁止侧载应用开启无障碍，点击「解锁受限设置」进入应用信息页 → 点右上角 `⋮` → 允许受限制的设置，再返回开启无障碍即可。
4. **防杀保活建议**：在「设置 → 后台隐身与无障碍保活」中开启「后台隐藏卡片」「前台常驻保活服务」与「无障碍掉线自动守护」，并在电池设置中允许应用后台无限制运行。
5. **已 Root 设备**：可直接在首页开启「Root 模式（系统层直改）」，所有修改会自动备份原值，随时支持一键还原。

---

## 已适配 Android 版本与手机系统

- **Android 版本**：Android 8.0（API 26）~ Android 17（API 37）。
- **主流 ROM 家族**：vivo / iQOO（OriginOS / FuntouchOS）、小米 / Redmi / POCO（HyperOS / MIUI）、OPPO / 一加 / realme（ColorOS / OxygenOS / realme UI）、华为（HarmonyOS / EMUI）、荣耀（MagicOS）、三星（One UI）、魅族（Flyme）、努比亚 / 红魔 / 中兴（MyOS / REDMAGIC OS）、摩托罗拉 / 联想（Hello UI / ZUXOS）、华硕 / ROG（ZenUI / ROG UI）、Nothing OS、索尼 Xperia UI、传音 HiOS / XOS、Google Pixel 及类原生 AOSP。

---

## 自动跟随上游更新机制

本仓库内置 GitHub Actions 自动化同步与发布工作流：
- **定时检查**：每隔 **6 小时**自动检查上游仓库 [`ken-0819/GVoice-Air`](https://github.com/ken-0819/GVoice-Air) 的最新版本；亦支持手动触发同步与构建。
- **自动化品牌应用**：通过 `branding/apply-branding.py` 自动将 VynVoice（灵语）的名称、包名（`com.vynvoice.app`）、Logo 资源、更新地址与文档重新应用到最新上游源码，版本号始终与上游保持一致。
- **自动编译、校验与发布**：使用 GitHub Secrets 中托管的独立签名证书编译并校验 APK（`aapt2` + `apksigner verify`），仅在全部校验通过后自动发布 GitHub Release；若出现同步冲突或构建失败则立即停止发布并自动创建告警 Issue 通知维护者。

---

## 从源码构建

本项目不依赖 Gradle，仅需标准 Android Build-Tools（`aapt2`、`d8`、`apksigner`）、`android-35` `android.jar`、JDK 11+ 与 Python 3 即可编译：

```bash
git clone https://github.com/Lcy040109/VynVoice.git
cd VynVoice
bash build.sh
```

- 正式发布构建通过环境变量（GitHub Secrets）注入独立签名证书，私钥永不提交至代码仓库。
- 本地构建如未指定正式证书，脚本将自动生成本地测试签名密钥（位于 `scripts/vynvoice-dev.jks`，已加入 `.gitignore`）。
- 签名产物输出至 `dist/VynVoice-<version>.apk`，自动校验 `resources.arsc` 未压缩 4 字节对齐与 v1+v2+v3 签名完整性。

---

## 开源协议与致谢

本项目遵循 [Apache License 2.0](LICENSE) 开源协议，完整保留上游及第三方开源组件的版权与许可声明（详见 [NOTICE](NOTICE)）：

- 上游项目：[ken-0819 / GVoice-Air](https://github.com/ken-0819/GVoice-Air)（Apache License 2.0，Copyright 2026 ken-0819 / KeYanken）
- [RikkaApps / Shizuku-API](https://github.com/RikkaApps/Shizuku-API)（MIT License）
- [LSPosed / AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)（Apache License 2.0）

> 声明：本工具仅用于合法的系统快捷唤起与辅助操作，请遵循各平台与 AI 服务的使用条款；软件按“原样”提供，作者不对因系统策略更新或第三方应用变动导致的功能差异承担责任。
