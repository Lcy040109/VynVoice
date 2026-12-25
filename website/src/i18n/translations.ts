export type Locale = 'zh-CN' | 'zh-TW' | 'en';

export const LOCALE_PREFIX: Record<Locale, string> = {
  'zh-CN': '',
  'zh-TW': 'zh-tw/',
  en: 'en/',
};

export const LOCALE_LABELS: Record<Locale, string> = {
  'zh-CN': '简体中文',
  'zh-TW': '繁體中文',
  en: 'English',
};

export function localizePath(base: string, locale: Locale, subPath = ''): string {
  const cleanBase = base.endsWith('/') ? base : `${base}/`;
  const cleanSub = subPath.replace(/^\/+/, '');
  return `${cleanBase}${LOCALE_PREFIX[locale]}${cleanSub}`;
}

export interface SiteDict {
  langAttr: string;
  siteName: string;
  shortName: string;
  slogan: string;
  metaDesc: string;
  nav: {
    home: string;
    downloads: string;
    docs: string;
    about: string;
    github: string;
    themeToggle: string;
    menuToggle: string;
  };
  hero: {
    badgePrefix: string;
    title: string;
    subtitle: string;
    downloadApk: string;
    viewGithub: string;
    allReleases: string;
    statAndroid: string;
    statAndroidVal: string;
    statPkg: string;
    statLicense: string;
    statMode: string;
    statModeVal: string;
  };
  features: {
    eyebrow: string;
    heading: string;
    subheading: string;
    items: Array<{ title: string; desc: string; tag: string }>;
  };
  aiEcosystem: {
    eyebrow: string;
    heading: string;
    subheading: string;
    targets: Array<{ name: string; desc: string }>;
  };
  screenshots: {
    eyebrow: string;
    heading: string;
    subheading: string;
    emptyTitle: string;
    emptyDesc: string;
    emptyHint: string;
  };
  matrix: {
    eyebrow: string;
    heading: string;
    cols: [string, string, string, string];
    rows: Array<[string, string, string, string]>;
  };
  downloads: {
    title: string;
    subtitle: string;
    latestBadge: string;
    downloadBtn: string;
    sha256Btn: string;
    releasePageBtn: string;
    publishedLabel: string;
    sizeLabel: string;
    pkgLabel: string;
    notesTitle: string;
    historyTitle: string;
    historyEmpty: string;
    autoSyncHint: string;
    liveChecking: string;
    liveUpToDate: string;
    installTipTitle: string;
    installTipBody: string;
  };
  docs: {
    title: string;
    subtitle: string;
    tocTitle: string;
    sections: Array<{
      id: string;
      badge: string;
      title: string;
      intro: string;
      steps: Array<{ title: string; detail: string }>;
      note?: string;
    }>;
  };
  about: {
    title: string;
    subtitle: string;
    licenseTitle: string;
    licenseBody: string;
    thirdPartyTitle: string;
    thirdPartyNote: string;
    repoTitle: string;
    repoBody: string;
    repoBtn: string;
    issuesBtn: string;
    privacyTitle: string;
    privacyPoints: Array<{ title: string; desc: string }>;
    changelogTitle: string;
    changelogSubtitle: string;
  };
  footer: {
    tagline: string;
    linksTitle: string;
    resourcesTitle: string;
    rights: string;
  };
}

export const DICT: Record<Locale, SiteDict> = {
  'zh-CN': {
    langAttr: 'zh-CN',
    siteName: 'VynVoice（灵语）官方网站',
    shortName: 'VynVoice 灵语',
    slogan: '让每一次唤醒，自由选择。',
    metaDesc: 'VynVoice（灵语）——面向全品牌 Android（Android 8.0–17）的多 AI 语音助手快捷唤起、官方助手拦截与无障碍保活工具。',
    nav: {
      home: '首页',
      downloads: '下载中心',
      docs: '使用文档',
      about: '项目与隐私',
      github: 'GitHub',
      themeToggle: '切换深色/浅色主题',
      menuToggle: '打开导航菜单',
    },
    hero: {
      badgePrefix: '最新正式版',
      title: 'VynVoice（灵语）',
      subtitle: '全品牌 Android（Android 8.0 – 17）轻量级免 Root / Root 多 AI 语音助手快捷唤起、官方助手拦截与无障碍保活工具。',
      downloadApk: '下载 Android APK',
      viewGithub: '查看 GitHub 仓库',
      allReleases: '查看全部版本与校验',
      statAndroid: '系统适配',
      statAndroidVal: 'Android 8.0 – 17',
      statPkg: '应用包名',
      statLicense: '开源协议',
      statMode: '运行模式',
      statModeVal: '免 Root / Shizuku / Root',
    },
    features: {
      eyebrow: '核心能力',
      heading: '轻巧原生架构，全场景无感唤起',
      subheading: '纯 Java 原生自绘光学玻璃界面，零第三方 UI 框架依赖，兼顾响应速度与系统稳定性。',
      items: [
        {
          tag: '多 AI 直唤',
          title: 'Google 语音 / Gemini 四层触发引擎',
          desc: '内置 VIS 原生直调（含后台冷启动重绑退避重试）、VIS Shizuku 代理、KEYCODE_ASSIST 与直连 Intent 四层自动降级通道，显著提升唤起成功率。',
        },
        {
          tag: '双悬浮球热切',
          title: 'ChatGPT 透明语音球与圈选搜索无缝共存',
          desc: '授权 Shizuku 或 Root 后，唤起 ChatGPT 语音自动毫秒级热切默认数字助理并弹出语音球，下次触发 Google 语音或圈选搜索自动无感切回。',
        },
        {
          tag: '官方助手拦截',
          title: '语音唤醒与国产圈选自动转接',
          desc: '支持识别各品牌语音唤醒词与长按电源键弹窗，自动退窗释麦并转接首选 AI；支持国产识屏/圈选自动切换为 Google 圈选搜索（含 15 秒窗口捕捉）。',
        },
        {
          tag: '按键手势',
          title: '实体音量键 100% 原生放行与 150 级音量还原',
          desc: '提供 5 组独立音量键手势，普通点按始终原生调音量；触发后多拍异步精准还原 OriginOS / HyperOS / ColorOS 精细音量，智能避让通话、相机与截屏。',
        },
        {
          tag: 'Root 系统层',
          title: '可选 UID 0 深度模式与一键无损还原',
          desc: '兼容 Magisk / KernelSU / APatch，支持底层物理电源键直通监听、系统层设置默认助理、可逆冻结官方助手，并在首次改动前自动备份原值。',
        },
        {
          tag: '隐身保活',
          title: '最近任务隐身与无障碍掉线自动守护',
          desc: '支持最近任务卡片隐身、Android 14–17 规范 specialUse 静音前台保活与无障碍掉线自动拉回（内置 15 秒熔断保护防死循环）。',
        },
      ],
    },
    aiEcosystem: {
      eyebrow: '多 AI 生态联动',
      heading: '一次切换默认 AI，全入口自动同步',
      subheading: '主界面快捷按钮、语音唤醒拦截目标、实体音量键手势与系统控制中心磁贴全局保持一致。',
      targets: [
        { name: 'Google 语音 / Gemini', desc: 'VIS 原生浮层四层降级直唤' },
        { name: 'Google 圈选搜索', desc: 'Android 15+ 原生 CSService 直通' },
        { name: 'ChatGPT 语音球', desc: '毫秒级默认助理热切透明悬浮球' },
        { name: 'Meta Muse', desc: '语音对话四级直达与文字入口' },
        { name: 'Claude / DeepSeek / Grok', desc: '后台 BAL 放行与快捷直唤' },
        { name: '豆包 / Kimi / 千问 / Copilot', desc: '主流国内外 AI 助手统一管理' },
      ],
    },
    screenshots: {
      eyebrow: '真实应用界面',
      heading: '真实截图展示',
      subheading: '仅展示真机实拍截图，绝不使用伪造界面图。',
      emptyTitle: '等待上传真机实拍截图',
      emptyDesc: '为严格遵守「仅展示真实软件截图、不伪造功能界面」原则，当前仓库尚未放入真机截图文件。所有功能均已通过真实 Android 8–17 构建校验并正式发布。',
      emptyHint: '维护者只需将真机 PNG/JPG/WebP 截图放入 website/public/screenshots/ 并推送，官网将自动展示真实截图画廊。',
    },
    matrix: {
      eyebrow: '通道能力对比',
      heading: '按你的设备环境灵活选择运行通道',
      cols: ['功能能力', '纯免 Root', '免 Root + Shizuku', 'Root 模式（UID 0）'],
      rows: [
        ['快捷唤起主流 AI / 控制中心磁贴', '支持', '支持', '支持'],
        ['实体音量键原生放行长按 / 双击触发', '支持', '支持', '支持'],
        ['官方语音助手弹出拦截替换', '支持', '支持（含 force-stop 减闪屏）', '支持（支持可逆冻结官方助手）'],
        ['一键设置默认数字助理（Google / ChatGPT）', '跳转系统设置页', '支持（无线调试一键写入）', '支持（系统层直改 + 电源键直唤）'],
        ['ChatGPT 悬浮语音球与 Google 双浮层热切', '单默认助理生效', '支持（毫秒级热切）', '支持（毫秒级热切 + 私有入口穿透）'],
        ['一键开启无障碍 & 掉线自动守护', '手动开启', '支持（自动授 WRITE_SECURE_SETTINGS）', '支持（UID 0 强开与锁定）'],
      ],
    },
    downloads: {
      title: '下载中心',
      subtitle: '自动同步 GitHub Releases 正式构建产物，所有 APK 均使用 VynVoice 独立发布证书签名并通过 v2/v3 完整性校验。',
      latestBadge: '最新正式版',
      downloadBtn: '直接下载 APK',
      sha256Btn: 'SHA-256 校验文件',
      releasePageBtn: 'GitHub Release 页面',
      publishedLabel: '发布日期',
      sizeLabel: '文件大小',
      pkgLabel: '应用包名',
      notesTitle: '本版本更新日志',
      historyTitle: '历史版本归档',
      historyEmpty: '当前为首个正式发布版本，后续新版本发布后将自动归档于此。',
      autoSyncHint: '每当 GitHub Releases 发布新版本，本页面版本号、APK 下载链接、更新日期与更新日志均会自动更新。',
      liveChecking: '正在与 GitHub Releases 核对最新数据…',
      liveUpToDate: '已同步 GitHub Releases 最新数据',
      installTipTitle: '安装与权限提示',
      installTipBody: '要求 Android 8.0（API 26）及以上系统。Android 13–17 侧载安装后如需开启无障碍，请在应用信息页右上角点击「⋮ → 允许受限制的设置」。',
    },
    docs: {
      title: '使用文档',
      subtitle: '覆盖安装、免 Root、Shizuku、Root 系统层模式、多 AI 配置与常见故障排查的完整指南。',
      tocTitle: '文档目录',
      sections: [
        {
          id: 'install',
          badge: '01 · 安装',
          title: '安装教程',
          intro: 'VynVoice（灵语）兼容 Android 8.0（API 26）至 Android 17（API 37），安装包轻量且无广告无冗余依赖。',
          steps: [
            { title: '下载正式签名 APK', detail: '前往「下载中心」下载最新版本的 VynVoice-x.x.x.apk，可选核对同名 .sha256 文件确认文件完整。' },
            { title: '允许安装未知来源应用', detail: '在浏览器或文件管理器中点击 APK 安装，如系统提示需要授权「安装未知应用」，允许后继续完成安装。' },
            { title: 'Android 13–17 解锁受限设置', detail: 'Android 13 及以上系统默认限制侧载应用开启无障碍：打开 VynVoice → 设置页点击「解锁受限设置」进入系统应用信息页 → 点击右上角「⋮」→ 选择「允许受限制的设置」。' },
          ],
        },
        {
          id: 'no-root',
          badge: '02 · 免 Root',
          title: '免 Root 使用教程',
          intro: '无需 Root 即可使用多 AI 快捷唤起、实体音量键手势、控制中心快捷磁贴与官方语音助手拦截转接。',
          steps: [
            { title: '选择默认 AI 助手', detail: '打开 VynVoice 首页，展开「默认 AI 模型」列表，选择 Google 语音 / Gemini、谷歌圈搜、ChatGPT 语音、Meta Muse、DeepSeek、Claude 或豆包等目标。' },
            { title: '开启无障碍服务', detail: '前往系统「设置 → 无障碍 → 已下载的应用」，开启「VynVoice（灵语）快捷助手」以启用实体按键手势与语音助手拦截。' },
            { title: '配置音量键手势与保活', detail: '在首页开启需要的音量键手势（如长按音量+、双击音量-），并在「设置 → 后台隐身与无障碍保活」中开启后台隐藏卡片与电池无限制。' },
          ],
        },
        {
          id: 'shizuku',
          badge: '03 · Shizuku',
          title: 'Shizuku 授权教程（推荐免 Root 方案）',
          intro: '搭配无线调试版 Shizuku，免 Root 即可实现一键设默认数字助理、ChatGPT / Google 双悬浮球毫秒级热切以及无障碍掉线自动拉回。',
          steps: [
            { title: '启动 Shizuku 服务', detail: '安装并打开 Shizuku，通过系统「开发者选项 → 无线调试」完成配对并启动 Shizuku 服务。' },
            { title: '在 VynVoice 中授权 Shizuku', detail: '打开 VynVoice 切至底部「设置」页，点击授权 Shizuku 并在弹窗中允许「始终允许」。' },
            { title: '一键写入默认助理与无障碍守护', detail: '授权后点击「Shizuku 设默认助理」与「一键开启无障碍」，系统将自动授予持久 WRITE_SECURE_SETTINGS 权限，防止系统回收无障碍服务。' },
          ],
          note: '若手机重启后无线调试失效，只需重新启动一次 Shizuku，VynVoice 会通过 VynVoiceShizukuProvider 自动恢复默认助理配置。',
        },
        {
          id: 'root',
          badge: '04 · Root 模式',
          title: 'Root 模式使用教程',
          intro: '面向已获取 Root 权限（Magisk / KernelSU / APatch）的设备，提供系统层 UID 0 写入、底层物理电源键直通与一键无损还原。',
          steps: [
            { title: '开启 Root 模式并完成 su 自检', detail: '在首页进入「Root 模式（系统层直改）」卡片，点击自检并授予 VynVoice 超级用户权限。' },
            { title: '选择长按电源键策略', detail: '支持「直唤默认 AI」与「仅改默认助理、保留原厂电源键」两种策略；首次修改前自动备份原始系统键值。' },
            { title: '可逆冻结官方助手与一键还原', detail: '如需屏蔽原厂助手闪屏，可点击可逆冻结（仅执行 pm disable-user，不删系统文件），随时可一键恢复或还原全部系统设置。' },
          ],
        },
        {
          id: 'ai-config',
          badge: '05 · AI 配置',
          title: 'AI 语音助手配置教程',
          intro: 'VynVoice 针对主流 AI 助手与国产 ROM 做了深度通道适配。',
          steps: [
            { title: 'Google 语音 / Gemini 与圈选搜索', detail: '请确保已安装 Google App 并开启网络代理；Android 15–17 具备 UID 0 时圈选搜索优先走原生 CSService 直通，其余环境自动走 VIS 与 Google Lens 兜底。' },
            { title: 'ChatGPT 透明悬浮语音球', detail: '在首页选中「ChatGPT 语音」且已授权 Shizuku 或 Root，即可在触发时自动热切默认助理并直接呼出透明悬浮语音球。' },
            { title: '语音唤醒与国产圈选拦截', detail: '开启「语音唤醒 · 国产助手自动拦截」与「国产圈选自动换谷歌圈选」后，喊出本机自带语音助手或触发自带识屏将自动转接至所选 AI；如新版 ROM 更改包名，可使用内置「15 秒窗口捕捉」一键录入。' },
          ],
        },
        {
          id: 'faq',
          badge: '06 · 故障排查',
          title: '常见问题及故障排查',
          intro: '遇到唤起失败、无障碍掉线或系统限制时，可按以下清单快速定位。',
          steps: [
            { title: '无障碍开关呈灰色无法点击', detail: '这是 Android 13–17 的「受限制的设置」保护机制。进入手机「应用信息 → VynVoice（灵语）→ 右上角 ⋮ → 允许受限制的设置」后再返回开启即可。' },
            { title: '退出设置页后无障碍自动关闭', detail: '请在「设置 → 后台隐身与无障碍保活」中开启前台保活服务与无障碍自动守护，并在系统电池管理中设为「允许后台高耗电 / 无限制」，锁定后台或开启最近任务隐身。' },
            { title: '长按音量键时音量条变动', detail: '默认开启「允许音量键正常调节音量」，唤起后会自动精准还原至按下前音量；如希望手势按键完全不调音量，可在实体按键手势中关闭该开关。' },
            { title: '导出实时诊断日志反馈问题', detail: '前往「设置 → 实时诊断日志」一键复制诊断日志，并前往 GitHub Issues 提交机型、系统版本与日志以便快速排查。' },
          ],
        },
      ],
    },
    about: {
      title: '项目相关与隐私政策',
      subtitle: '开放透明的 Apache-2.0 开源协议、本地零收集隐私承诺与完整版本演进记录。',
      licenseTitle: '开源协议与组件归属',
      licenseBody: 'VynVoice（灵语）遵循 Apache License 2.0 开源协议免费发布。项目完整保留开源许可证与版权归属文件，详见仓库根目录 LICENSE 与 NOTICE 文件。',
      thirdPartyTitle: '集成的开源组件',
      thirdPartyNote: '完整开源声明与归属记录请查阅仓库中的 LICENSE 与 NOTICE 文件。',
      repoTitle: '源码仓库与问题反馈',
      repoBody: '欢迎在 GitHub 查看完整源码、提交 Bug 报告或功能适配反馈（提交问题时建议附带设备型号、Android 版本与应用内实时诊断日志）。',
      repoBtn: '访问 GitHub 仓库',
      issuesBtn: '提交问题反馈 (Issues)',
      privacyTitle: '隐私政策',
      privacyPoints: [
        { title: '100% 本地运行，零数据收集', desc: 'VynVoice（灵语）不包含任何统计 SDK、广告框架或远程服务器，绝不收集、上传或共享您的语音内容、屏幕文本或个人数据。' },
        { title: '无障碍服务权限说明', desc: '无障碍权限仅在本地用于监听实体音量键手势、检测官方语音助手/圈选窗口并进行转接，以及在唤起语音模式时自动避让锁屏、通话、相机与截屏，绝不读取隐私表单或记录输入内容。' },
        { title: '网络权限说明', desc: '网络权限仅用于向 GitHub Releases 查询 VynVoice 新版本信息，您可随时在应用设置中关闭启动自动检查更新。' },
        { title: 'Shizuku / Root 提权说明', desc: '提权通道完全由您主动开启，仅用于写入默认数字助理、授予无障碍守护权限或执行您显式点击的 Root 策略；首次 Root 修改前会自动备份原始系统键值以便随时还原。' },
      ],
      changelogTitle: '更新日志',
      changelogSubtitle: '自动与 GitHub Releases 同步，完整记录每个正式版本的功能演进与问题修复。',
    },
    footer: {
      tagline: '让每一次唤醒，自由选择。',
      linksTitle: '快速导航',
      resourcesTitle: '项目资源',
      rights: '基于 Apache-2.0 开源协议发布。',
    },
  },
  'zh-TW': {
    langAttr: 'zh-Hant',
    siteName: 'VynVoice（靈語）官方網站',
    shortName: 'VynVoice 靈語',
    slogan: '讓每一次喚醒，自由選擇。',
    metaDesc: 'VynVoice（靈語）——面向全品牌 Android（Android 8.0–17）的多 AI 語音助手快捷喚起、官方助手攔截與無障礙保活工具。',
    nav: {
      home: '首頁',
      downloads: '下載中心',
      docs: '使用文件',
      about: '專案與隱私',
      github: 'GitHub',
      themeToggle: '切換深色/淺色主題',
      menuToggle: '開啟導覽選單',
    },
    hero: {
      badgePrefix: '最新正式版',
      title: 'VynVoice（靈語）',
      subtitle: '全品牌 Android（Android 8.0 – 17）輕量級免 Root / Root 多 AI 語音助手快捷喚起、官方助手攔截與無障礙保活工具。',
      downloadApk: '下載 Android APK',
      viewGithub: '前往 GitHub 倉庫',
      allReleases: '檢視全部版本與校驗',
      statAndroid: '系統支援',
      statAndroidVal: 'Android 8.0 – 17',
      statPkg: '套件名稱',
      statLicense: '開源授權',
      statMode: '運行模式',
      statModeVal: '免 Root / Shizuku / Root',
    },
    features: {
      eyebrow: '核心能力',
      heading: '輕巧原生架構，全場景無感喚起',
      subheading: '純 Java 原生自繪光學玻璃介面，零第三方 UI 框架依賴，兼顧反應速度與系統穩定性。',
      items: [
        {
          tag: '多 AI 直喚',
          title: 'Google 語音 / Gemini 四層觸發引擎',
          desc: '內建 VIS 原生直調（含背景冷啟動重綁退避重試）、VIS Shizuku 代理、KEYCODE_ASSIST 與直連 Intent 四層自動降級通道。',
        },
        {
          tag: '雙懸浮球熱切',
          title: 'ChatGPT 透明語音球與畫圈搜尋無縫共存',
          desc: '授權 Shizuku 或 Root 後，喚起 ChatGPT 語音自動毫秒級熱切預設數位助理並彈出語音球，下次喚起 Google 語音或畫圈搜尋自動無感切回。',
        },
        {
          tag: '官方助手攔截',
          title: '語音喚醒與系統識屏自動轉接',
          desc: '支援辨識各品牌語音喚醒詞與長按電源鍵彈窗，自動退窗釋放麥克風並轉接首選 AI；支援系統圈選自動切換為 Google 畫圈搜尋。',
        },
        {
          tag: '按鍵手勢',
          title: '實體音量鍵 100% 原生放行與精細音量還原',
          desc: '提供 5 組獨立音量鍵手勢，普通點按始終原生調整音量；觸發後自動精準還原 150 級精細音量，智慧避讓通話、相機與截圖。',
        },
        {
          tag: 'Root 系統層',
          title: '可選 UID 0 深度模式與一鍵無損還原',
          desc: '相容 Magisk / KernelSU / APatch，支援底層實體電源鍵直通監聽、系統層設定預設助理、可逆停用官方助手，首次改動前自動備份原值。',
        },
        {
          tag: '隱身保活',
          title: '最近任務隱身與無障礙斷線自動守護',
          desc: '支援最近任務卡片隱身、Android 14–17 規範 specialUse 靜音前景保活與無障礙斷線自動拉回（內建熔斷保護防迴圈）。',
        },
      ],
    },
    aiEcosystem: {
      eyebrow: '多 AI 生態聯動',
      heading: '一次切換預設 AI，全入口自動同步',
      subheading: '主畫面快捷按鈕、語音喚醒攔截目標、實體音量鍵手勢與控制中心快捷磁貼全域同步。',
      targets: [
        { name: 'Google 語音 / Gemini', desc: 'VIS 原生浮層四層降級直喚' },
        { name: 'Google 畫圈搜尋', desc: 'Android 15+ 原生 CSService 直通' },
        { name: 'ChatGPT 語音球', desc: '毫秒級預設助理熱切透明懸浮球' },
        { name: 'Meta Muse', desc: '語音對話四級直達與文字入口' },
        { name: 'Claude / DeepSeek / Grok', desc: '背景 BAL 放行與快捷直喚' },
        { name: '豆包 / Kimi / 千問 / Copilot', desc: '主流 AI 語音助手統一管理' },
      ],
    },
    screenshots: {
      eyebrow: '真實應用介面',
      heading: '真實截圖展示',
      subheading: '僅展示實機拍攝截圖，絕不使用偽造介面圖。',
      emptyTitle: '等待上傳實機截圖',
      emptyDesc: '為嚴格遵守「僅展示真實軟體截圖、不偽造功能介面」原則，目前倉庫尚未加入實機截圖檔案。所有功能皆已通過 Android 8–17 真實編譯校驗並正式發布。',
      emptyHint: '維護者僅需將實機 PNG/JPG/WebP 截圖放入 website/public/screenshots/ 並推送，官網將自動呈現截圖畫廊。',
    },
    matrix: {
      eyebrow: '通道能力對比',
      heading: '依裝置環境彈性選擇運行通道',
      cols: ['功能能力', '純免 Root', '免 Root + Shizuku', 'Root 模式（UID 0）'],
      rows: [
        ['快捷喚起主流 AI / 控制中心磁貼', '支援', '支援', '支援'],
        ['實體音量鍵原生放行長按 / 雙擊觸發', '支援', '支援', '支援'],
        ['官方語音助手彈出攔截替換', '支援', '支援（含 force-stop 減閃屏）', '支援（支援可逆凍結官方助手）'],
        ['一鍵設定預設數位助理（Google / ChatGPT）', '跳轉系統設定頁', '支援（無線偵錯一鍵寫入）', '支援（系統層直改 + 電源鍵直喚）'],
        ['ChatGPT 懸浮語音球與 Google 雙浮層熱切', '單預設助理生效', '支援（毫秒級熱切）', '支援（毫秒級熱切 + 私有入口穿透）'],
        ['一鍵開啟無障礙 & 斷線自動守護', '手動開啟', '支援（自動授 WRITE_SECURE_SETTINGS）', '支援（UID 0 強開與鎖定）'],
      ],
    },
    downloads: {
      title: '下載中心',
      subtitle: '自動同步 GitHub Releases 正式建置產物，所有 APK 均使用 VynVoice 獨立發布憑證簽章並通過 v2/v3 完整性校驗。',
      latestBadge: '最新正式版',
      downloadBtn: '直接下載 APK',
      sha256Btn: 'SHA-256 校驗檔',
      releasePageBtn: 'GitHub Release 頁面',
      publishedLabel: '發布日期',
      sizeLabel: '檔案大小',
      pkgLabel: '套件名稱',
      notesTitle: '本版本更新日誌',
      historyTitle: '歷史版本歸檔',
      historyEmpty: '目前為首個正式發布版本，後續新版本發布後將自動歸檔於此。',
      autoSyncHint: '每當 GitHub Releases 發布新版本，本頁版本號、APK 下載連結、更新日期與更新日誌皆會自動更新。',
      liveChecking: '正在向 GitHub Releases 核對最新資料…',
      liveUpToDate: '已同步 GitHub Releases 最新資料',
      installTipTitle: '安裝與權限提示',
      installTipBody: '需 Android 8.0（API 26）以上系統。Android 13–17 側載安裝後若要開啟無障礙，請於應用程式資訊頁右上角點選「⋮ → 允許受限制的設定」。',
    },
    docs: {
      title: '使用文件',
      subtitle: '完整涵蓋安裝、免 Root、Shizuku、Root 系統層模式、多 AI 設定與常見問題排解。',
      tocTitle: '文件目錄',
      sections: [
        {
          id: 'install',
          badge: '01 · 安裝',
          title: '安裝教學',
          intro: 'VynVoice（靈語）支援 Android 8.0（API 26）至 Android 17（API 37），輕巧無廣告。',
          steps: [
            { title: '下載正式簽章 APK', detail: '前往「下載中心」下載最新 VynVoice-x.x.x.apk，並可選擇比對 .sha256 驗證檔案完整。' },
            { title: '允許安裝未知來源應用', detail: '點擊 APK 完成安裝；如系統詢問「安裝未知應用程式」，授權後繼續即可。' },
            { title: 'Android 13–17 解鎖受限設定', detail: 'Android 13 以上預設限制側載應用開啟無障礙：在 VynVoice 設定頁點擊「解鎖受限設定」→ 右上角「⋮」→ 允許受限制的設定。' },
          ],
        },
        {
          id: 'no-root',
          badge: '02 · 免 Root',
          title: '免 Root 使用教學',
          intro: '無需 Root 即可使用多 AI 快捷喚起、實體音量鍵手勢、控制中心磁貼與官方助手攔截。',
          steps: [
            { title: '選擇預設 AI 助手', detail: '在首頁展開「預設 AI 模型」，選擇 Google 語音 / Gemini、畫圈搜尋、ChatGPT 語音、Meta Muse、DeepSeek 或 Claude。' },
            { title: '開啟無障礙服務', detail: '前往系統「設定 → 無障礙」，開啟「VynVoice（靈語）快捷助手」。' },
            { title: '設定音量鍵手勢與保活', detail: '依需求啟用 5 組音量鍵手勢，並於設定頁開啟「背景隱藏卡片」與電池無限制運行。' },
          ],
        },
        {
          id: 'shizuku',
          badge: '03 · Shizuku',
          title: 'Shizuku 授權教學（推薦）',
          intro: '搭配無線偵錯版 Shizuku，免 Root 即可一鍵寫入預設助理、雙懸浮語音球熱切與無障礙自動守護。',
          steps: [
            { title: '啟動 Shizuku 服務', detail: '透過系統「開發人員選項 → 無線偵錯」配對並啟動 Shizuku。' },
            { title: '於 VynVoice 授權 Shizuku', detail: '切至 VynVoice「設定」頁授權 Shizuku 並允許存取。' },
            { title: '一鍵寫入預設助理與無障礙守護', detail: '點擊「Shizuku 設預設助理」與「一鍵開啟無障礙」，自動授予持久 WRITE_SECURE_SETTINGS 權限。' },
          ],
          note: '裝置重開機後重新啟動 Shizuku，VynVoice 會自動恢復預設助理設定。',
        },
        {
          id: 'root',
          badge: '04 · Root 模式',
          title: 'Root 模式使用教學',
          intro: '支援 Magisk / KernelSU / APatch，提供系統層 UID 0 直改、實體電源鍵直通與一鍵還原。',
          steps: [
            { title: '開啟 Root 模式與 su 自檢', detail: '在首頁開啟「Root 模式（系統層直改）」並授予超級使用者權限。' },
            { title: '選擇長按電源鍵策略', detail: '自由選擇「直喚預設 AI」或「僅改預設助理、保留原廠電源鍵」，首次修改前自動備份系統原值。' },
            { title: '可逆停用官方助手與一鍵還原', detail: '僅透過 pm disable-user 可逆停用原廠助手，隨時可一鍵恢復。' },
          ],
        },
        {
          id: 'ai-config',
          badge: '05 · AI 設定',
          title: 'AI 語音助手設定教學',
          intro: '針對多款主流 AI 語音助手與各品牌 ROM 最佳化直連通道。',
          steps: [
            { title: 'Google 語音 / Gemini 與畫圈搜尋', detail: '請先安裝 Google App；Android 15–17 具備 UID 0 時優先走原生 CSService 直通。' },
            { title: 'ChatGPT 透明語音球', detail: '選擇「ChatGPT 語音」並授權 Shizuku 或 Root，即可在觸發時毫秒級熱切並彈出透明語音球。' },
            { title: '語音喚醒與自訂視窗捕捉', detail: '開啟官方助手攔截後，喚出系統自帶助手將自動轉接首選 AI；遇新系統改套件名可使用 15 秒視窗捕捉一鍵錄入。' },
          ],
        },
        {
          id: 'faq',
          badge: '06 · 故障排解',
          title: '常見問題與故障排解',
          intro: '快速排解權限受限、無障礙關閉與按鍵衝突等問題。',
          steps: [
            { title: '無障礙選項反灰無法開啟', detail: '請至系統應用程式資訊頁點選右上角「⋮ → 允許受限制的設定」後再返回開啟。' },
            { title: '離開設定頁後無障礙自動關閉', detail: '請啟用前景常駐保活服務與無障礙自動守護，並將電池策略設為無限制。' },
            { title: '實體音量鍵調整行為調整', detail: '若不希望綁定手勢的音量鍵調整音量，可在手勢設定中關閉「允許音量鍵正常調整音量」。' },
            { title: '複製即時診斷日誌回報問題', detail: '至「設定 → 即時診斷日誌」一鍵複製，並前往 GitHub Issues 附上機型與系統版本回報。' },
          ],
        },
      ],
    },
    about: {
      title: '專案相關與隱私政策',
      subtitle: '公開透明的 Apache-2.0 開源授權、純本機零收集隱私承諾與完整版本更新日誌。',
      licenseTitle: '開源授權與組件歸屬',
      licenseBody: 'VynVoice（靈語）依 Apache License 2.0 授權免費開源。完整授權條款與版權歸屬文件請見倉庫根目錄之 LICENSE 與 NOTICE。',
      thirdPartyTitle: '整合之開源組件',
      thirdPartyNote: '完整開源聲明與歸屬記錄請參閱倉庫中的 LICENSE 與 NOTICE 檔案。',
      repoTitle: '原始碼倉庫與問題回報',
      repoBody: '歡迎於 GitHub 檢視原始碼、回報問題或提供機型適配建議（回報時建議附上機型、Android 版本與即時診斷日誌）。',
      repoBtn: '前往 GitHub 倉庫',
      issuesBtn: '回報問題 (Issues)',
      privacyTitle: '隱私政策',
      privacyPoints: [
        { title: '100% 本機運作，零資料收集', desc: 'VynVoice（靈語）不含任何分析 SDK、廣告套件或遠端伺服器，絕不收集或上傳您的語音、螢幕內容或個人資料。' },
        { title: '無障礙服務權限說明', desc: '無障礙權限僅於本機偵測實體音量鍵手勢與官方助手視窗轉接，並自動避讓鎖定畫面、通話、相機與截圖。' },
        { title: '網路權限說明', desc: '網路權限僅用於向 GitHub Releases 檢查新版本，您可隨時在設定中關閉啟動自動檢查更新。' },
        { title: 'Shizuku / Root 提權說明', desc: '提權功能僅於您主動授權後執行指定操作，首次 Root 系統修改前皆會自動備份原值以便隨時無損還原。' },
      ],
      changelogTitle: '更新日誌',
      changelogSubtitle: '自動與 GitHub Releases 同步，完整記錄每個正式版本改進與修復。',
    },
    footer: {
      tagline: '讓每一次喚醒，自由選擇。',
      linksTitle: '快速導覽',
      resourcesTitle: '專案資源',
      rights: '依 Apache-2.0 開源授權發布。',
    },
  },
  en: {
    langAttr: 'en',
    siteName: 'VynVoice Official Website',
    shortName: 'VynVoice',
    slogan: 'Every wake-up, your choice.',
    metaDesc: 'VynVoice — Lightweight multi-AI voice assistant launcher, OEM assistant interceptor, and accessibility keep-alive utility for Android 8.0–17.',
    nav: {
      home: 'Home',
      downloads: 'Downloads',
      docs: 'Docs',
      about: 'Project & Privacy',
      github: 'GitHub',
      themeToggle: 'Toggle dark/light theme',
      menuToggle: 'Open navigation menu',
    },
    hero: {
      badgePrefix: 'Latest Stable',
      title: 'VynVoice',
      subtitle: 'Lightweight No-Root & Root multi-AI voice assistant launcher, OEM assistant handoff, and accessibility guardian for Android 8.0 – 17.',
      downloadApk: 'Download Android APK',
      viewGithub: 'View on GitHub',
      allReleases: 'All releases & checksums',
      statAndroid: 'Android Support',
      statAndroidVal: 'Android 8.0 – 17',
      statPkg: 'Package ID',
      statLicense: 'License',
      statMode: 'Privilege Modes',
      statModeVal: 'No-Root / Shizuku / Root',
    },
    features: {
      eyebrow: 'Core Capabilities',
      heading: 'Pure native speed, effortless AI wake-up',
      subheading: 'Built in pure Java with custom optical-glass UI and zero heavy third-party UI dependencies.',
      items: [
        {
          tag: 'Multi-AI Engine',
          title: '4-Tier Google Voice / Gemini Trigger Pipeline',
          desc: 'Cascades automatically through native VIS (with cold-start rebind retry), Shizuku VIS proxy, KEYCODE_ASSIST, and direct intent fallback.',
        },
        {
          tag: 'Dual Overlay Switch',
          title: 'Hot-Swap ChatGPT Voice Overlay & Circle to Search',
          desc: 'With Shizuku or Root, invoking ChatGPT Voice hot-swaps the default assistant in milliseconds and automatically restores Google for Voice or Circle to Search.',
        },
        {
          tag: 'OEM Handoff',
          title: 'Voice Wake-Up & Built-In Assistant Interception',
          desc: 'Detects OEM voice assistants and screen-circle overlays, dismisses them cleanly, frees the microphone, and hands off immediately to your preferred AI.',
        },
        {
          tag: 'Hardware Gestures',
          title: '100% Native Volume Tap + Precision Volume Restore',
          desc: '5 configurable volume-key gestures with native single-tap passthrough, 150-step volume restoration across major ROMs, and smart avoidance for calls, camera, and screenshots.',
        },
        {
          tag: 'Optional Root',
          title: 'UID 0 System Mode with One-Tap Reversible Restore',
          desc: 'Supports Magisk, KernelSU, and APatch with hardware power-key monitoring, system-level default assistant patching, reversible OEM assistant freezing, and automatic backup.',
        },
        {
          tag: 'Keep-Alive',
          title: 'Recents Stealth & Accessibility Auto-Guardian',
          desc: 'Hides from recents to avoid accidental clearing, runs an Android 14–17 specialUse silent foreground service, and automatically heals dropped accessibility with circuit-breaker protection.',
        },
      ],
    },
    aiEcosystem: {
      eyebrow: 'Unified AI Ecosystem',
      heading: 'Switch once, synced across every trigger',
      subheading: 'Home button, OEM voice handoff, hardware key gestures, and Quick Settings tile stay automatically in sync.',
      targets: [
        { name: 'Google Voice / Gemini', desc: '4-tier VIS overlay launch engine' },
        { name: 'Circle to Search', desc: 'Native CSService on Android 15–17' },
        { name: 'ChatGPT Voice', desc: 'Millisecond default-assistant overlay swap' },
        { name: 'Meta Muse', desc: '4-stage voice conversation & text routing' },
        { name: 'Claude / DeepSeek / Grok', desc: 'Background BAL bypass & direct trigger' },
        { name: 'Doubao / Kimi / Qwen / Copilot', desc: 'Unified multi-assistant management' },
      ],
    },
    screenshots: {
      eyebrow: 'Real App Interface',
      heading: 'Real Device Screenshots',
      subheading: 'Only authentic device captures are displayed here — never fabricated mockups.',
      emptyTitle: 'Awaiting Real Device Captures',
      emptyDesc: 'To strictly honor our commitment to real software screenshots with zero fabricated UI mockups, real device captures have not been uploaded to this repository yet. All features are verified in the live signed APK.',
      emptyHint: 'Maintainers can drop authentic PNG/JPG/WebP captures into website/public/screenshots/ and push to automatically populate this gallery.',
    },
    matrix: {
      eyebrow: 'Capability Matrix',
      heading: 'Flexible across every privilege tier',
      cols: ['Capability', 'No-Root Only', 'No-Root + Shizuku', 'Root Mode (UID 0)'],
      rows: [
        ['Quick launch AI & Quick Settings tile', 'Yes', 'Yes', 'Yes'],
        ['Hardware volume-key gestures with native tap', 'Yes', 'Yes', 'Yes'],
        ['OEM voice assistant interception & handoff', 'Yes', 'Yes (force-stop flash reduction)', 'Yes (reversible OEM freeze)'],
        ['One-tap default digital assistant setup', 'Opens system settings', 'Yes (Wireless ADB write)', 'Yes (system-level + power key)'],
        ['ChatGPT voice overlay & Google hot-swap', 'Single default only', 'Yes (millisecond hot-swap)', 'Yes (hot-swap + private activity)'],
        ['One-tap accessibility & drop auto-heal', 'Manual setup', 'Yes (WRITE_SECURE_SETTINGS)', 'Yes (UID 0 lock & auto-heal)'],
      ],
    },
    downloads: {
      title: 'Download Center',
      subtitle: 'Automatically synced with GitHub Releases. Every APK is signed with VynVoice’s independent release certificate and verified with APK Signature Scheme v2 + v3.',
      latestBadge: 'Latest Release',
      downloadBtn: 'Download APK',
      sha256Btn: 'SHA-256 Checksum',
      releasePageBtn: 'View on GitHub Releases',
      publishedLabel: 'Published',
      sizeLabel: 'File Size',
      pkgLabel: 'Package ID',
      notesTitle: 'Release Notes',
      historyTitle: 'Release History',
      historyEmpty: 'This is the initial official release. Future releases will be archived here automatically.',
      autoSyncHint: 'Whenever a new release is published on GitHub, version numbers, APK links, dates, and changelogs update automatically.',
      liveChecking: 'Checking GitHub Releases for the latest version…',
      liveUpToDate: 'Synced with latest GitHub Releases',
      installTipTitle: 'Installation & Android 13–17 Note',
      installTipBody: 'Requires Android 8.0 (API 26) or newer. On Android 13–17, enable "Allow restricted settings" in App Info (top-right menu ⋮) before activating Accessibility.',
    },
    docs: {
      title: 'Documentation',
      subtitle: 'Complete guides for installation, No-Root setup, Shizuku, Root mode, AI assistant routing, and troubleshooting.',
      tocTitle: 'Contents',
      sections: [
        {
          id: 'install',
          badge: '01 · Install',
          title: 'Installation Guide',
          intro: 'VynVoice supports Android 8.0 (API 26) through Android 17 (API 37) with zero ads or telemetry.',
          steps: [
            { title: 'Download the signed APK', detail: 'Grab the latest VynVoice-x.x.x.apk from the Download Center and optionally verify it against the companion .sha256 checksum.' },
            { title: 'Allow unknown app installs', detail: 'Open the APK on your Android device and grant install permission to your browser or file manager if prompted.' },
            { title: 'Unlock Restricted Settings (Android 13–17)', detail: 'Android 13+ restricts sideloaded accessibility apps by default. Tap "Unlock Restricted Settings" in VynVoice Settings → App Info → top-right ⋮ → Allow restricted settings.' },
          ],
        },
        {
          id: 'no-root',
          badge: '02 · No-Root',
          title: 'No-Root Setup Guide',
          intro: 'Launch multiple AI assistants, bind volume-key gestures, and intercept OEM assistants without root access.',
          steps: [
            { title: 'Choose your default AI', detail: 'Open VynVoice Home, expand Default AI Model, and choose Google Voice / Gemini, Circle to Search, ChatGPT Voice, Meta Muse, Claude, DeepSeek, or Grok.' },
            { title: 'Enable Accessibility Service', detail: 'Go to System Settings → Accessibility → Downloaded Apps and enable "VynVoice（灵语）快捷助手".' },
            { title: 'Configure Gestures & Keep-Alive', detail: 'Enable desired volume-key gestures on Home and turn on Hide from Recents + unrestricted battery usage in Settings.' },
          ],
        },
        {
          id: 'shizuku',
          badge: '03 · Shizuku',
          title: 'Shizuku Authorization (Recommended)',
          intro: 'Pair Wireless Debugging with Shizuku to unlock one-tap default assistant setup, ChatGPT/Google overlay hot-swap, and automatic accessibility healing without Root.',
          steps: [
            { title: 'Start Shizuku via Wireless Debugging', detail: 'Install Shizuku, pair it under Developer Options → Wireless Debugging, and start the Shizuku service.' },
            { title: 'Authorize VynVoice', detail: 'Open VynVoice → Settings tab → tap Shizuku Authorization and grant permission.' },
            { title: 'Enable Default Assistant & Auto-Heal', detail: 'Tap "Set Default Assistant via Shizuku" and "Enable Accessibility" to grant persistent WRITE_SECURE_SETTINGS for automatic drop recovery.' },
          ],
          note: 'After a device reboot, simply restart Shizuku — VynVoiceShizukuProvider will automatically restore your preferred assistant.',
        },
        {
          id: 'root',
          badge: '04 · Root Mode',
          title: 'Root Mode Guide',
          intro: 'Compatible with Magisk, KernelSU, and APatch for UID 0 system-level default assistant patching and hardware power-key monitoring.',
          steps: [
            { title: 'Enable Root Mode & Run Self-Check', detail: 'Enable Root System Mode on Home and grant superuser permission when prompted.' },
            { title: 'Pick Power-Key Strategy', detail: 'Choose either direct AI launch on long-press power or default-assistant-only mode. Original system values are backed up automatically before the first write.' },
            { title: 'Reversible Freeze & One-Tap Restore', detail: 'Optionally freeze built-in OEM voice assistants via pm disable-user (no system files removed) and revert everything anytime with one tap.' },
          ],
        },
        {
          id: 'ai-config',
          badge: '05 · AI Routing',
          title: 'AI Assistant Configuration',
          intro: 'Tailored launch pipelines for major global and regional AI assistants.',
          steps: [
            { title: 'Google Voice / Gemini & Circle to Search', detail: 'Ensure Google App is installed. On Android 15–17 with UID 0, Circle to Search uses native CSService directly; otherwise it falls back seamlessly through VIS and Google Lens.' },
            { title: 'ChatGPT Transparent Voice Overlay', detail: 'Select ChatGPT Voice with Shizuku or Root active to hot-swap the digital assistant and launch the floating voice orb automatically.' },
            { title: 'Wake-Word Interception & 15s Capture', detail: 'Enable OEM assistant interception to redirect wake words or power-key popups to your preferred AI. If a ROM changes package names, use the built-in 15-second window capture tool.' },
          ],
        },
        {
          id: 'faq',
          badge: '06 · FAQ',
          title: 'FAQ & Troubleshooting',
          intro: 'Quick fixes for the most common Android system restrictions.',
          steps: [
            { title: 'Accessibility toggle is grayed out', detail: 'Open System App Info for VynVoice → top-right ⋮ → Allow restricted settings (Android 13–17 requirement for sideloaded APKs).' },
            { title: 'Accessibility turns off after leaving Settings', detail: 'Enable Foreground Keep-Alive + Accessibility Auto-Guardian in VynVoice Settings and set Battery optimization to Unrestricted.' },
            { title: 'Volume bar appears during gestures', detail: 'By default volume keys keep native tap behavior and silently restore the exact volume level after triggering AI. Disable "Allow normal volume adjustment" in gesture settings if you prefer full capture.' },
            { title: 'Report an issue with diagnostic logs', detail: 'Copy logs from Settings → Live Diagnostic Logs and open a GitHub Issue with your device model and Android version.' },
          ],
        },
      ],
    },
    about: {
      title: 'Project, License & Privacy',
      subtitle: 'Transparent Apache-2.0 open-source licensing, strict local-only privacy, and complete release history.',
      licenseTitle: 'Open-Source License & Attribution',
      licenseBody: 'VynVoice is free and open-source software licensed under the Apache License 2.0. Full copyright and attribution records are preserved in the repository LICENSE and NOTICE files.',
      thirdPartyTitle: 'Integrated Open-Source Libraries',
      thirdPartyNote: 'See the LICENSE and NOTICE files in the repository for complete license texts and attributions.',
      repoTitle: 'Repository & Feedback',
      repoBody: 'Browse the full source code, track releases, or report device-specific issues on GitHub.',
      repoBtn: 'Visit GitHub Repository',
      issuesBtn: 'Report an Issue',
      privacyTitle: 'Privacy Policy',
      privacyPoints: [
        { title: '100% On-Device, Zero Data Collection', desc: 'VynVoice includes no analytics SDKs, ad networks, or backend servers. It never collects, stores externally, or transmits voice audio, screen text, or personal data.' },
        { title: 'Accessibility Service Usage', desc: 'Accessibility permission is used strictly on-device to detect volume-key gestures, hand off OEM assistant popups to your chosen AI, and avoid calls, camera, lockscreen, and screenshots.' },
        { title: 'Network Access Usage', desc: 'Internet permission is used solely to check GitHub Releases for newer versions of VynVoice. Automatic update checks can be disabled anytime in Settings.' },
        { title: 'Shizuku / Root Privilege Usage', desc: 'Elevated permissions are strictly opt-in and used only for actions you initiate (default assistant setup, accessibility healing, or reversible Root policies with automatic backup).' },
      ],
      changelogTitle: 'Changelog',
      changelogSubtitle: 'Automatically synced with GitHub Releases to record every stable update.',
    },
    footer: {
      tagline: 'Every wake-up, your choice.',
      linksTitle: 'Navigation',
      resourcesTitle: 'Resources',
      rights: 'Released under the Apache-2.0 License.',
    },
  },
};
