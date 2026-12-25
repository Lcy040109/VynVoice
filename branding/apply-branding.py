#!/usr/bin/env python3
"""
VynVoice（灵语）自动化品牌化改造脚本。
基于上游 ken-0819/GVoice-Air 源码，幂等地应用 VynVoice 的名称、包名、Logo 资源、
启动页、更新地址、构建脚本、NOTICE 与 README，同时完整保留上游功能、架构与版本号。
"""

import json
import os
import re
import shutil
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw
except ImportError as exc:
    raise SystemExit("ERROR: Pillow is required. Install via: pip install pillow") from exc


ROOT = Path(__file__).resolve().parent.parent
BRANDING_DIR = ROOT / "branding"
CONFIG_PATH = BRANDING_DIR / "brand-config.json"
LOGO_SOURCE = BRANDING_DIR / "logo-source.jpg"
README_TEMPLATE = BRANDING_DIR / "README.template.md"


def load_config() -> dict:
    return json.loads(CONFIG_PATH.read_text(encoding="utf-8"))


def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def write_text(path: Path, content: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content, encoding="utf-8", newline="\n")


def extract_version(manifest_path: Path) -> tuple[str, str]:
    text = read_text(manifest_path)
    m_name = re.search(r'android:versionName="([^"]+)"', text)
    m_code = re.search(r'android:versionCode="([^"]+)"', text)
    if not m_name or not m_code:
        raise RuntimeError("Failed to parse versionName / versionCode from AndroidManifest.xml")
    return m_name.group(1), m_code.group(1)


def make_vertical_bg(size: int) -> Image.Image:
    """生成与原 Logo 四角完全一致的深蓝紫渐变背景。"""
    img = Image.new("RGBA", (size, size))
    px = img.load()
    denom = max(1, size - 1)
    for y in range(size):
        fy = y / denom
        r = int(round(8.0 * (1.0 - fy) + 2.0 * fy))
        g = int(round(1.0 * (1.0 - fy) + 2.0 * fy))
        b = int(round(48.0 * (1.0 - fy) + 34.0 * fy))
        for x in range(size):
            px[x, y] = (r, g, b, 255)
    return img


def extract_foreground(orig_rgba: Image.Image) -> Image.Image:
    """从原 Logo 中平滑提取 V 字母与语音波形前景，保留蓝紫渐变与边缘抗锯齿。"""
    w, h = orig_rgba.size
    src = orig_rgba.load()
    fg = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    dst = fg.load()
    denom = max(1, h - 1)
    for y in range(h):
        fy = y / denom
        bg_r = 7.5 * (1.0 - fy) + 2.5 * fy
        bg_g = 1.0 * (1.0 - fy) + 2.5 * fy
        bg_b = 48.0 * (1.0 - fy) + 34.0 * fy
        for x in range(w):
            r, g, b, _ = src[x, y]
            dist = abs(r - bg_r) + abs(g - bg_g) + abs(b - bg_b)
            if dist <= 18.0:
                a = 0
            elif dist >= 48.0:
                a = 255
            else:
                a = int(((dist - 18.0) / 30.0) * 255.0)
            dst[x, y] = (r, g, b, a)
    return fg


def make_aa_mask(size: int, mode: str) -> Image.Image:
    """使用 4x 超采样生成高平滑抗锯齿圆角/圆形遮罩。"""
    ss = size * 4
    mask = Image.new("L", (ss, ss), 0)
    draw = ImageDraw.Draw(mask)
    if mode == "circle":
        draw.ellipse((2, 2, ss - 3, ss - 3), fill=255)
    elif mode == "rounded":
        radius = int(round(ss * 0.22))
        draw.rounded_rectangle((2, 2, ss - 3, ss - 3), radius=radius, fill=255)
    else:
        draw.rectangle((0, 0, ss, ss), fill=255)
    return mask.resize((size, size), Image.Resampling.LANCZOS)


def render_icon(src_img: Image.Image, size: int, scale: float, with_bg: bool, clip_mode: str) -> Image.Image:
    canvas = make_vertical_bg(size) if with_bg else Image.new("RGBA", (size, size), (0, 0, 0, 0))
    dw = max(1, int(round(size * scale)))
    dh = max(1, int(round(size * scale)))
    resized = src_img.resize((dw, dh), Image.Resampling.LANCZOS)
    dx = int(round((size - dw) / 2.0))
    # 原图 V 图形几何中心略偏下 1.8%，轻微上移居中以保证各形状图标平衡不裁切
    dy = int(round((size - dh) / 2.0 - dh * 0.018))
    canvas.alpha_composite(resized, (dx, dy))
    if clip_mode in ("circle", "rounded"):
        mask = make_aa_mask(size, clip_mode)
        out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out.paste(canvas, (0, 0), mask)
        return out
    return canvas


def generate_logo_assets() -> None:
    if not LOGO_SOURCE.is_file():
        raise FileNotFoundError(f"Logo source not found: {LOGO_SOURCE}")

    orig = Image.open(LOGO_SOURCE).convert("RGBA")
    fg_hires = extract_foreground(orig)

    densities = [
        ("mdpi", 48, 108),
        ("hdpi", 72, 162),
        ("xhdpi", 96, 216),
        ("xxhdpi", 144, 324),
        ("xxxhdpi", 192, 432),
    ]

    for name, legacy_px, adaptive_px in densities:
        m_dir = ROOT / "res" / f"mipmap-{name}"
        m_dir.mkdir(parents=True, exist_ok=True)
        render_icon(orig, legacy_px, 1.0, True, "rounded").save(m_dir / "ic_launcher.png", "PNG")
        render_icon(orig, legacy_px, 0.82, True, "circle").save(m_dir / "ic_launcher_round.png", "PNG")
        make_vertical_bg(adaptive_px).save(m_dir / "ic_launcher_background.png", "PNG")
        render_icon(fg_hires, adaptive_px, 0.68, False, "none").save(m_dir / "ic_launcher_foreground.png", "PNG")

    # 软件内部品牌图标
    for name, px in [("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        d_dir = ROOT / "res" / f"drawable-{name}"
        d_dir.mkdir(parents=True, exist_ok=True)
        render_icon(orig, px, 1.0, True, "rounded").save(d_dir / "ic_brand_logo.png", "PNG")

    # Android 12+ 启动页 Logo（适配 160dp/288dp 安全圆，避免裁切）
    for name, px in [("xxhdpi", 432), ("xxxhdpi", 576)]:
        d_dir = ROOT / "res" / f"drawable-{name}"
        d_dir.mkdir(parents=True, exist_ok=True)
        render_icon(fg_hires, px, 0.72, False, "none").save(d_dir / "ic_splash_logo.png", "PNG")

    # GitHub README 展示图片
    docs_dir = ROOT / "docs"
    docs_dir.mkdir(parents=True, exist_ok=True)
    render_icon(orig, 512, 1.0, True, "rounded").save(docs_dir / "vynvoice-logo.png", "PNG")

    # 移除原项目品牌图片与旧矢量启动图标
    for obsolete in [
        ROOT / "docs" / "icon.svg",
        ROOT / "res" / "drawable" / "ic_launcher_bg.xml",
        ROOT / "res" / "drawable" / "ic_launcher_fg.xml",
    ]:
        if obsolete.exists():
            obsolete.unlink()

    # 自适应图标 XML（同时兼容普通与圆形）
    adaptive_xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
"""
    write_text(ROOT / "res" / "mipmap-anydpi-v26" / "ic_launcher.xml", adaptive_xml)
    write_text(ROOT / "res" / "mipmap-anydpi-v26" / "ic_launcher_round.xml", adaptive_xml)

    # 状态栏通知 / 控制中心磁贴单色矢量轮廓（Android 系统要求单色 alpha 通道，严格对应 VynVoice 的 V + 波形造型）
    tile_xml = """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <!-- V 字母轮廓 -->
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M4.2,6.2 L7.6,6.2 L12.0,15.4 L16.4,6.2 L19.8,6.2 L13.7,18.2 C13.0,19.4 11.0,19.4 10.3,18.2 Z" />
    <!-- 顶部 5 段语音波形 -->
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M9.6,8.8 L10.3,8.8 L10.3,10.6 L9.6,10.6 Z M10.8,7.9 L11.5,7.9 L11.5,11.5 L10.8,11.5 Z M11.65,7.0 L12.35,7.0 L12.35,12.4 L11.65,12.4 Z M12.5,7.9 L13.2,7.9 L13.2,11.5 L12.5,11.5 Z M13.7,8.8 L14.4,8.8 L14.4,10.6 L13.7,10.6 Z" />
</vector>
"""
    write_text(ROOT / "res" / "drawable" / "ic_tile_voice.xml", tile_xml)


def migrate_java_package(old_pkg: str, new_pkg: str) -> None:
    old_dir = ROOT / "src" / Path(*old_pkg.split("."))
    new_dir = ROOT / "src" / Path(*new_pkg.split("."))
    if old_dir.exists() and old_dir != new_dir:
        if new_dir.exists():
            shutil.rmtree(new_dir)
        new_dir.parent.mkdir(parents=True, exist_ok=True)
        shutil.move(str(old_dir), str(new_dir))
        # 清理残留空目录 src/com/gvoice
        parent = old_dir.parent
        while parent != ROOT / "src" and parent.exists():
            try:
                parent.rmdir()
                parent = parent.parent
            except OSError:
                break


def patch_xml_resources(cfg: dict) -> None:
    old_pkg = "com.gvoice.air"
    new_pkg = cfg["package_name"]
    app_name = cfg["app_name"]
    splash_bg = cfg["splash_bg_hex"]

    # AndroidManifest.xml
    manifest = ROOT / "AndroidManifest.xml"
    m_txt = read_text(manifest)
    m_txt = m_txt.replace(old_pkg, new_pkg)
    m_txt = m_txt.replace("Theme.GVoiceAir", "Theme.VynVoice")
    write_text(manifest, m_txt)

    # res/xml/shortcuts.xml & accessibility_service_config.xml
    for xml_rel in ["res/xml/shortcuts.xml", "res/xml/accessibility_service_config.xml"]:
        p = ROOT / xml_rel
        if p.exists():
            write_text(p, read_text(p).replace(old_pkg, new_pkg))

    # res/values/strings.xml
    strings_path = ROOT / "res" / "values" / "strings.xml"
    s_txt = read_text(strings_path)
    s_txt = re.sub(r'(<string name="app_name">)[^<]*(</string>)', rf'\g<1>{app_name}\g<2>', s_txt)
    s_txt = re.sub(
        r'(<string name="a11y_service_label">)[^<]*(</string>)',
        rf'\g<1>{app_name}快捷助手\g<2>',
        s_txt,
    )
    write_text(strings_path, s_txt)

    # res/values/themes.xml & res/values-night/themes.xml
    for theme_rel in ["res/values/themes.xml", "res/values-night/themes.xml"]:
        p = ROOT / theme_rel
        if p.exists():
            write_text(p, read_text(p).replace("Theme.GVoiceAir", "Theme.VynVoice"))

    # Android 12+ (API 31+) 启动页主题配置（保留原有亮/暗色页面背景，仅增加系统启动页 VynVoice Logo）
    v31_light = f"""<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.VynVoice" parent="@android:style/Theme.DeviceDefault.Light.NoActionBar">
        <item name="android:windowBackground">#EFF3FB</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowSplashScreenBackground">{splash_bg}</item>
        <item name="android:windowSplashScreenAnimatedIcon">@drawable/ic_splash_logo</item>
    </style>

    <style name="Theme.VynVoice.Translucent" parent="@android:style/Theme.Translucent.NoTitleBar">
        <item name="android:windowIsTranslucent">true</item>
        <item name="android:windowBackground">@android:color/transparent</item>
        <item name="android:windowNoTitle">true</item>
        <item name="android:backgroundDimEnabled">false</item>
        <item name="android:windowAnimationStyle">@null</item>
    </style>
</resources>
"""
    v31_night = f"""<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.VynVoice" parent="@android:style/Theme.DeviceDefault.NoActionBar">
        <item name="android:windowBackground">#080B13</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowSplashScreenBackground">{splash_bg}</item>
        <item name="android:windowSplashScreenAnimatedIcon">@drawable/ic_splash_logo</item>
    </style>
</resources>
"""
    write_text(ROOT / "res" / "values-v31" / "themes.xml", v31_light)
    write_text(ROOT / "res" / "values-night-v31" / "themes.xml", v31_night)


def patch_java_sources(cfg: dict) -> None:
    old_pkg = "com.gvoice.air"
    new_pkg = cfg["package_name"]
    app_name = cfg["app_name"]
    en_name = cfg["en_name"]
    owner = cfg["github_owner"]
    repo = cfg["github_repo"]
    apk_prefix = cfg["apk_prefix"]

    pkg_root = ROOT / "src" / Path(*new_pkg.split("."))
    # 1. 使用 VynVoice 自定义三合一捐赠收款/红包码替换上游收款码
    for old_qr in [
        ROOT / "res" / "drawable-nodpi" / "donate_qr_combined.webp.nomedia",
        ROOT / "res" / "drawable-nodpi" / "donate_qr_combined.webp",
    ]:
        if old_qr.exists():
            old_qr.unlink()

    donate_dir = BRANDING_DIR / "donate"
    if (donate_dir / "wechat.png").is_file() and (donate_dir / "alipay.jpg").is_file() and (donate_dir / "alipay-redpacket.jpg").is_file():
        pad, gap, cw, ch = 24, 20, 446, 646
        W, H = pad * 2 + cw * 2 + gap, pad * 2 + ch * 2 + gap
        board = Image.new("RGBA", (W, H), (245, 247, 252, 255))

        def place_card(img_path: Path, x: int, y: int) -> None:
            im = Image.open(img_path).convert("RGBA")
            ratio = min(cw / im.width, ch / im.height)
            dw, dh = max(1, int(round(im.width * ratio))), max(1, int(round(im.height * ratio)))
            resized = im.resize((dw, dh), Image.Resampling.LANCZOS)
            board.alpha_composite(resized, (x + (cw - dw) // 2, y + (ch - dh) // 2))

        place_card(donate_dir / "wechat.png", pad, pad)
        place_card(donate_dir / "alipay.jpg", pad + cw + gap, pad)
        place_card(donate_dir / "alipay-redpacket.jpg", (W - cw) // 2, pad + ch + gap)
        out_qr = ROOT / "res" / "drawable-nodpi" / "donate_qr_combined.png.nomedia"
        out_qr.parent.mkdir(parents=True, exist_ok=True)
        board.save(out_qr, "PNG")

    # 2. 重命名残留的 GVoice 类文件为 VynVoice 类名
    rename_classes = [
        (pkg_root / "core" / "GVoiceApp.java", pkg_root / "core" / "VynVoiceApp.java"),
        (pkg_root / "core" / "GVoiceShizukuProvider.java", pkg_root / "core" / "VynVoiceShizukuProvider.java"),
    ]
    for old_f, new_f in rename_classes:
        if old_f.exists():
            if new_f.exists():
                new_f.unlink()
            shutil.move(str(old_f), str(new_f))

    # 同步 AndroidManifest.xml 中的类引用
    manifest_p = ROOT / "AndroidManifest.xml"
    m_txt = read_text(manifest_p)
    m_txt = m_txt.replace("GVoiceApp", "VynVoiceApp").replace("GVoiceShizukuProvider", "VynVoiceShizukuProvider")
    write_text(manifest_p, m_txt)

    for java_file in sorted(pkg_root.rglob("*.java")):
        txt = read_text(java_file)

        # 1. 包名与组件导入替换
        txt = txt.replace(old_pkg, new_pkg)
        txt = txt.replace("GVoiceApp", "VynVoiceApp")
        txt = txt.replace("GVoiceShizukuProvider", "VynVoiceShizukuProvider")

        # 2. 统一品牌名称、日志标识与本地存储前缀替换（不改变功能逻辑）
        replacements = [
            ("Pictures/GVoice Air", f"Pictures/{en_name}"),
            ("GVoice_Air_Donate_", f"{en_name}_Donate_"),
            ("GVoiceAir-SaveDonateQR", f"{en_name}-SaveDonateQR"),
            ("GVoiceAirLogs", f"{en_name}Logs"),
            ("GVoiceCrash", f"{en_name}Crash"),
            ("GVoice-Air/", f"{en_name}/"),
            ("/GVoice-Air-", f"/{apk_prefix}-"),
            ("github.com/ken-0819/GVoice-Air", f"github.com/{owner}/{repo}"),
            ("GVoice Air", app_name),
            ('"GVoiceAir"', f'"{en_name}"'),
            ('"gvoice_air_prefs"', '"vynvoice_prefs"'),
            ('"gvoice_air_logs"', '"vynvoice_logs"'),
            ('"gvoice_air_crash"', '"vynvoice_crash"'),
            ('"gvoice_keep_alive_silent"', '"vynvoice_keep_alive_silent"'),
            ('"gvoice_air"', '"vynvoice"'),
            ('"gvoice-shizuku-restore"', '"vynvoice-shizuku-restore"'),
            ('"gvoice-trigger"', '"vynvoice-trigger"'),
            ('"gvoice-pwr-ctrl"', '"vynvoice-pwr-ctrl"'),
            ('"gvoice-ev-"', '"vynvoice-ev-"'),
            ('"gvoice-a11y-heal"', '"vynvoice-a11y-heal"'),
            ('"gvoice-intercept"', '"vynvoice-intercept"'),
            ('"gvoice-main-bg"', '"vynvoice-main-bg"'),
        ]
        for old_s, new_s in replacements:
            txt = txt.replace(old_s, new_s)

        write_text(java_file, txt)

    # 3. 精确更新 AppMeta.java（保留上游 VERSION_NAME 和 VERSION_CODE）
    app_meta = pkg_root / "core" / "AppMeta.java"
    am = read_text(app_meta)
    am = re.sub(r'public static final String APP_NAME = "[^"]*";', f'public static final String APP_NAME = "{app_name}";', am)
    am = re.sub(r'public static final String PACKAGE_NAME = "[^"]*";', f'public static final String PACKAGE_NAME = "{new_pkg}";', am)
    am = re.sub(r'public static final String DOUYIN_ID = "[^"]*";', 'public static final String DOUYIN_ID = "";', am)
    am = re.sub(r'public static final String GITHUB_OWNER = "[^"]*";', f'public static final String GITHUB_OWNER = "{owner}";', am)
    am = re.sub(r'public static final String GITHUB_REPO = "[^"]*";', f'public static final String GITHUB_REPO = "{repo}";', am)
    write_text(app_meta, am)

    # 4. 在 MainActivity 顶部主标题旁展示软件内部品牌 Logo（不改变原有页面布局），并更新底部关于信息
    main_act = pkg_root / "MainActivity.java"
    ma = read_text(main_act)

    # 注入头部品牌 Logo（幂等检查）
    old_title_block = """        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.textPrimary);
        box.addView(title);"""

    new_title_block = """        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.textPrimary);
        if (showDeviceBadge) {
            LinearLayout titleBrandRow = new LinearLayout(this);
            titleBrandRow.setOrientation(LinearLayout.HORIZONTAL);
            titleBrandRow.setGravity(Gravity.CENTER_VERTICAL);
            ImageView brandLogo = new ImageView(this);
            brandLogo.setImageResource(R.drawable.ic_brand_logo);
            brandLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(dp(36), dp(36));
            brandLp.rightMargin = dp(10);
            titleBrandRow.addView(brandLogo, brandLp);
            titleBrandRow.addView(title);
            box.addView(titleBrandRow);
        } else {
            box.addView(title);
        }"""

    if "R.drawable.ic_brand_logo" not in ma and old_title_block in ma:
        ma = ma.replace(old_title_block, new_title_block, 1)

    # 更新设置页底部产品品牌与仓库声明
    old_footer = f'footer.setText("{app_name} " + ChangelogRegistry.CURRENT_VERSION + " · Android 8–17 全品牌适配 · Root / 免 Root 双模");'
    new_footer = (
        f'footer.setText("{app_name} " + ChangelogRegistry.CURRENT_VERSION '
        '+ " · Android 8–17 全品牌适配 · Root / 免 Root 双模\\n"'
        '+ "Apache-2.0 开源 · github.com/" + AppMeta.GITHUB_OWNER + "/" + AppMeta.GITHUB_REPO);'
    )
    if old_footer in ma:
        ma = ma.replace(old_footer, new_footer, 1)

    # 更新 DonateSheet 与 MainActivity 捐赠文案适配三码合一（微信 / 支付宝 / 支付宝领红包）
    ma = ma.replace("通过免责声明后可查看付款码", "通过免责声明后可查看微信 / 支付宝 / 红包码")
    write_text(main_act, ma)

    donate_sheet = pkg_root / "ui" / "DonateSheet.java"
    if donate_sheet.is_file():
        ds = read_text(donate_sheet)
        ds = ds.replace(
            "勾选上方免责声明后将显示微信 / 支付宝付款码",
            "勾选上方免责声明后将显示微信 / 支付宝收款码与领红包码",
        )
        ds = ds.replace(
            "左：微信支付  ·  右：支付宝\\n可使用另一台设备扫码，或保存到相册后在微信 / 支付宝扫一扫中选取",
            "左上：微信支付  ·  右上：支付宝  ·  下方：支付宝扫码领红包\\n可使用另一台设备扫码，或保存到相册后在微信 / 支付宝扫一扫中选取",
        )
        write_text(donate_sheet, ds)


def patch_build_script(cfg: dict) -> None:
    apk_prefix = cfg["apk_prefix"]
    build_sh = f"""#!/usr/bin/env bash
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
export LANG=C.UTF-8
export LC_ALL=C.UTF-8

# 自动发现 Android SDK（兼容 GitHub Actions 与本地 Linux 环境）
SDK_ROOT="${{ANDROID_SDK_ROOT:-${{ANDROID_HOME:-}}}}"
if [ -z "$SDK_ROOT" ]; then
  for candidate in /usr/local/lib/android/sdk /opt/android-sdk /root/android-sdk "$HOME/Android/Sdk"; do
    if [ -d "$candidate" ]; then
      SDK_ROOT="$candidate"
      break
    fi
  done
fi

BUILD_TOOLS_DIR=""
if [ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT/build-tools" ]; then
  BUILD_TOOLS_DIR="$(find "$SDK_ROOT/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1 || true)"
fi

if [ -n "$BUILD_TOOLS_DIR" ]; then
  export PATH="$BUILD_TOOLS_DIR:$PATH"
fi
export PATH="/root/android-sdk:/usr/local/bin:$PATH"

AAPT2="${{AAPT2:-$(command -v aapt2 || true)}}"
D8="${{D8:-$(command -v d8 || true)}}"
APKSIGNER="${{APKSIGNER:-$(command -v apksigner || true)}}"

if [ -z "$AAPT2" ] || [ -z "$D8" ] || [ -z "$APKSIGNER" ]; then
  echo "ERROR: Android build-tools (aapt2/d8/apksigner) not found. SDK_ROOT=$SDK_ROOT" >&2
  exit 1
fi

ANDROID_JAR="${{ANDROID_JAR:-}}"
if [ -z "$ANDROID_JAR" ] && [ -n "$SDK_ROOT" ] && [ -f "$SDK_ROOT/platforms/android-35/android.jar" ]; then
  ANDROID_JAR="$SDK_ROOT/platforms/android-35/android.jar"
fi
if [ -z "$ANDROID_JAR" ] || [ ! -f "$ANDROID_JAR" ]; then
  ANDROID_JAR="$(find "${{SDK_ROOT:-/usr/local/lib/android/sdk}}" /root /opt /usr -name 'android.jar' 2>/dev/null | sort -V | tail -n 1 || true)"
fi
if [ -z "$ANDROID_JAR" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: android.jar not found" >&2
  exit 1
fi

WORK="/tmp/vynvoice-build"
VER_NAME="$(python3 -c "import re, pathlib; s=pathlib.Path('$PROJ/AndroidManifest.xml').read_text(encoding='utf-8'); print(re.search(r'versionName=\\"([^\\"]+)\\"', s).group(1))")"
OUT_APK="$PROJ/dist/{apk_prefix}-${{VER_NAME}}.apk"

rm -rf "$WORK"
mkdir -p "$WORK/res_clean" "$WORK/compiled_res" "$WORK/gen" "$WORK/src_work" "$WORK/classes" "$WORK/dex" "$PROJ/dist" "$PROJ/scripts"

cp -r "$PROJ/src/"* "$WORK/src_work/"
cp -r "$PROJ/res/"* "$WORK/res_clean/"

# 清理 .nomedia 占位，仅在临时构建目录还原图片后缀
find "$WORK/res_clean" -type f -name '*.nomedia' | while IFS= read -r f; do
  base="$(basename "$f")"
  if [ "$base" = ".nomedia" ]; then
    rm -f "$f"
  else
    mv "$f" "${{f%.nomedia}}"
  fi
done

# 1. 编译与链接资源
"$AAPT2" compile --dir "$WORK/res_clean" -o "$WORK/compiled_res/res.zip"
"$AAPT2" link \\
  -I "$ANDROID_JAR" \\
  --manifest "$PROJ/AndroidManifest.xml" \\
  --java "$WORK/gen" \\
  --min-sdk-version 26 \\
  --target-sdk-version 35 \\
  --auto-add-overlay \\
  -o "$WORK/unsigned.apk" \\
  "$WORK/compiled_res/res.zip"

# 2. 编译 Java 源码
find "$WORK/src_work" -name "*.java" ! -name "R.java" > "$WORK/sources.list"
find "$WORK/gen" -name "*.java" >> "$WORK/sources.list"

javac -source 11 -target 11 -encoding UTF-8 \\
  -cp "$ANDROID_JAR" \\
  -d "$WORK/classes" \\
  @"$WORK/sources.list"

# 3. D8 打包 DEX
find "$WORK/classes" -name "*.class" > "$WORK/classes.list"
"$D8" --min-api 26 --lib "$ANDROID_JAR" --output "$WORK/dex" @"$WORK/classes.list"

# 4. 合入 classes.dex 并确保 resources.arsc 未压缩且 4 字节对齐
python3 - "$WORK/unsigned.apk" "$WORK/dex/classes.dex" "$WORK/aligned.apk" <<'PY'
import sys, zipfile

in_apk, dex_path, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]

def write_aligned(zout, filename, data, compress_type):
    zi = zipfile.ZipInfo(filename)
    zi.compress_type = compress_type
    if compress_type == zipfile.ZIP_STORED:
        pos = zout.fp.tell()
        data_offset = pos + 30 + len(filename.encode('utf-8'))
        pad = (4 - (data_offset % 4)) % 4
        if pad:
            zi.extra = b'\\x00' * pad
    zout.writestr(zi, data)

with zipfile.ZipFile(in_apk, 'r') as zin, zipfile.ZipFile(out_apk, 'w') as zout:
    for item in zin.infolist():
        data = zin.read(item.filename)
        ctype = zipfile.ZIP_STORED if item.filename == 'resources.arsc' else item.compress_type
        write_aligned(zout, item.filename, data, ctype)
    with open(dex_path, 'rb') as f:
        dex_bytes = f.read()
    write_aligned(zout, 'classes.dex', dex_bytes, zipfile.ZIP_DEFLATED)

with zipfile.ZipFile(out_apk, 'r') as zchk:
    info = zchk.getinfo('resources.arsc')
    with open(out_apk, 'rb') as f:
        f.seek(info.header_offset)
        hdr = f.read(30)
        fname_len = int.from_bytes(hdr[26:28], 'little')
        extra_len = int.from_bytes(hdr[28:30], 'little')
        off = info.header_offset + 30 + fname_len + extra_len
        assert info.compress_type == zipfile.ZIP_STORED, "resources.arsc not STORED"
        assert off % 4 == 0, f"resources.arsc not 4-byte aligned: offset={{off}}"
        print(f"Verified resources.arsc: STORED, 4-byte aligned (offset={{off}})")
PY

# 5. APK 签名证书（优先使用 CI / 环境变量注入的独立正式签名证书；本地调试缺省生成 dev 证书）
KEYSTORE="${{VYNVOICE_KEYSTORE_PATH:-$PROJ/scripts/vynvoice-dev.jks}}"
KS_PASS="${{VYNVOICE_KEYSTORE_PASSWORD:-vynvoicedevpass}}"
KEY_PASS="${{VYNVOICE_KEY_PASSWORD:-$KS_PASS}}"
KEY_ALIAS="${{VYNVOICE_KEY_ALIAS:-vynvoice}}"

if [ "${{REQUIRE_RELEASE_KEYSTORE:-0}}" = "1" ] && [ ! -f "$KEYSTORE" ]; then
  echo "ERROR: Release keystore is required but missing at $KEYSTORE" >&2
  exit 1
fi

if [ ! -f "$KEYSTORE" ]; then
  echo "Generating local dev signing keystore at $KEYSTORE ..."
  keytool -genkeypair -v \\
    -keystore "$KEYSTORE" \\
    -storetype PKCS12 \\
    -storepass "$KS_PASS" \\
    -keypass "$KEY_PASS" \\
    -alias "$KEY_ALIAS" \\
    -keyalg RSA -keysize 2048 -validity 10000 \\
    -dname "CN=VynVoice, OU=Release, O=Lcy040109, L=Local, S=Local, C=CN"
fi

# 6. v1+v2+v3 签名并校验
"$APKSIGNER" sign \\
  --ks "$KEYSTORE" \\
  --ks-pass "pass:$KS_PASS" \\
  --key-pass "pass:$KEY_PASS" \\
  --ks-key-alias "$KEY_ALIAS" \\
  --out "$WORK/signed.apk" \\
  "$WORK/aligned.apk"

"$APKSIGNER" verify --verbose "$WORK/signed.apk"
cp "$WORK/signed.apk" "$OUT_APK"
ls -lh "$OUT_APK"
sha256sum "$OUT_APK"
md5sum "$OUT_APK"
"""
    write_text(ROOT / "build.sh", build_sh)
    os.chmod(ROOT / "build.sh", 0o755)


def patch_notice_and_readme(cfg: dict, version_name: str) -> None:
    notice_path = ROOT / "NOTICE"
    notice_txt = read_text(notice_path) if notice_path.exists() else ""
    vyn_header = (
        f"{cfg['app_name']} (https://github.com/{cfg['github_owner']}/{cfg['github_repo']})\n"
        f"Copyright 2026 {cfg['github_owner']}\n\n"
        "Licensed under the Apache License, Version 2.0 (see LICENSE).\n\n"
        "This software is a branded derivative distribution based on:\n"
    )
    if f"github.com/{cfg['github_owner']}/{cfg['github_repo']}" not in notice_txt:
        write_text(notice_path, vyn_header + notice_txt)

    # README.md 从模板生成并同步最新版本号
    readme = read_text(README_TEMPLATE).replace("{{VERSION}}", version_name)
    write_text(ROOT / "README.md", readme)


def verify_branding(cfg: dict, version_name: str) -> None:
    errors = []
    manifest_txt = read_text(ROOT / "AndroidManifest.xml")
    if f'package="{cfg["package_name"]}"' not in manifest_txt:
        errors.append("AndroidManifest.xml package name mismatch")
    if "com.gvoice.air" in manifest_txt:
        errors.append("AndroidManifest.xml still contains com.gvoice.air")
    if f'android:authorities="{cfg["package_name"]}.shizuku"' not in manifest_txt:
        errors.append("Shizuku provider authority mismatch in AndroidManifest.xml")

    app_meta_path = ROOT / "src" / Path(*cfg["package_name"].split(".")) / "core" / "AppMeta.java"
    if not app_meta_path.is_file():
        errors.append(f"Missing migrated AppMeta.java at {app_meta_path}")
    else:
        am_txt = read_text(app_meta_path)
        if f'GITHUB_OWNER = "{cfg["github_owner"]}"' not in am_txt:
            errors.append("AppMeta GITHUB_OWNER mismatch")
        if f'GITHUB_REPO = "{cfg["github_repo"]}"' not in am_txt:
            errors.append("AppMeta GITHUB_REPO mismatch")
        if f'VERSION_NAME = "{version_name}"' not in am_txt:
            errors.append("AppMeta VERSION_NAME does not match AndroidManifest.xml")

    required_assets = [
        "res/mipmap-mdpi/ic_launcher.png",
        "res/mipmap-hdpi/ic_launcher.png",
        "res/mipmap-xhdpi/ic_launcher.png",
        "res/mipmap-xxhdpi/ic_launcher.png",
        "res/mipmap-xxxhdpi/ic_launcher.png",
        "res/mipmap-xxxhdpi/ic_launcher_round.png",
        "res/mipmap-xxxhdpi/ic_launcher_foreground.png",
        "res/mipmap-xxxhdpi/ic_launcher_background.png",
        "res/mipmap-anydpi-v26/ic_launcher.xml",
        "res/mipmap-anydpi-v26/ic_launcher_round.xml",
        "res/drawable-xxxhdpi/ic_brand_logo.png",
        "res/drawable-xxxhdpi/ic_splash_logo.png",
        "res/drawable/ic_tile_voice.xml",
        "res/values-v31/themes.xml",
        "res/values-night-v31/themes.xml",
        "docs/vynvoice-logo.png",
        "LICENSE",
        "NOTICE",
        "README.md",
    ]
    for rel in required_assets:
        if not (ROOT / rel).is_file():
            errors.append(f"Missing required asset/file: {rel}")

    if (ROOT / "src" / "com" / "gvoice").exists():
        errors.append("Old package directory src/com/gvoice still exists")

    if errors:
        raise SystemExit("Branding verification FAILED:\n- " + "\n- ".join(errors))

    print(f"[OK] VynVoice branding applied & verified (v{version_name}, package={cfg['package_name']})")


def main() -> None:
    cfg = load_config()
    version_name, version_code = extract_version(ROOT / "AndroidManifest.xml")
    print(f"Applying VynVoice branding onto upstream v{version_name} (versionCode={version_code}) ...")
    migrate_java_package("com.gvoice.air", cfg["package_name"])
    patch_xml_resources(cfg)
    patch_java_sources(cfg)
    generate_logo_assets()
    patch_build_script(cfg)
    patch_notice_and_readme(cfg, version_name)
    verify_branding(cfg, version_name)


if __name__ == "__main__":
    main()
