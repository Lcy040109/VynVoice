#!/usr/bin/env bash
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
export LANG=C.UTF-8
export LC_ALL=C.UTF-8

# 自动发现 Android SDK（兼容 GitHub Actions 与本地 Linux 环境）
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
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

AAPT2="${AAPT2:-$(command -v aapt2 || true)}"
D8="${D8:-$(command -v d8 || true)}"
APKSIGNER="${APKSIGNER:-$(command -v apksigner || true)}"

if [ -z "$AAPT2" ] || [ -z "$D8" ] || [ -z "$APKSIGNER" ]; then
  echo "ERROR: Android build-tools (aapt2/d8/apksigner) not found. SDK_ROOT=$SDK_ROOT" >&2
  exit 1
fi

ANDROID_JAR="${ANDROID_JAR:-}"
if [ -z "$ANDROID_JAR" ] && [ -n "$SDK_ROOT" ] && [ -f "$SDK_ROOT/platforms/android-35/android.jar" ]; then
  ANDROID_JAR="$SDK_ROOT/platforms/android-35/android.jar"
fi
if [ -z "$ANDROID_JAR" ] || [ ! -f "$ANDROID_JAR" ]; then
  ANDROID_JAR="$(find "${SDK_ROOT:-/usr/local/lib/android/sdk}" /root /opt /usr -name 'android.jar' 2>/dev/null | sort -V | tail -n 1 || true)"
fi
if [ -z "$ANDROID_JAR" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: android.jar not found" >&2
  exit 1
fi

WORK="/tmp/vynvoice-build"
VER_NAME="$(python3 -c "import re, pathlib; s=pathlib.Path('$PROJ/AndroidManifest.xml').read_text(encoding='utf-8'); print(re.search(r'versionName=\"([^\"]+)\"', s).group(1))")"
OUT_APK="$PROJ/dist/VynVoice-${VER_NAME}.apk"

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
    mv "$f" "${f%.nomedia}"
  fi
done

# 1. 编译与链接资源
"$AAPT2" compile --dir "$WORK/res_clean" -o "$WORK/compiled_res/res.zip"
"$AAPT2" link \
  -I "$ANDROID_JAR" \
  --manifest "$PROJ/AndroidManifest.xml" \
  --java "$WORK/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --auto-add-overlay \
  -o "$WORK/unsigned.apk" \
  "$WORK/compiled_res/res.zip"

# 2. 编译 Java 源码
find "$WORK/src_work" -name "*.java" ! -name "R.java" > "$WORK/sources.list"
find "$WORK/gen" -name "*.java" >> "$WORK/sources.list"

javac -source 11 -target 11 -encoding UTF-8 \
  -cp "$ANDROID_JAR" \
  -d "$WORK/classes" \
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
            zi.extra = b'\x00' * pad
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
        assert off % 4 == 0, f"resources.arsc not 4-byte aligned: offset={off}"
        print(f"Verified resources.arsc: STORED, 4-byte aligned (offset={off})")
PY

# 5. APK 签名证书（优先使用 CI / 环境变量注入的独立正式签名证书；本地调试缺省生成 dev 证书）
KEYSTORE="${VYNVOICE_KEYSTORE_PATH:-$PROJ/scripts/vynvoice-dev.jks}"
KS_PASS="${VYNVOICE_KEYSTORE_PASSWORD:-vynvoicedevpass}"
KEY_PASS="${VYNVOICE_KEY_PASSWORD:-$KS_PASS}"
KEY_ALIAS="${VYNVOICE_KEY_ALIAS:-vynvoice}"

if [ "${REQUIRE_RELEASE_KEYSTORE:-0}" = "1" ] && [ ! -f "$KEYSTORE" ]; then
  echo "ERROR: Release keystore is required but missing at $KEYSTORE" >&2
  exit 1
fi

if [ ! -f "$KEYSTORE" ]; then
  echo "Generating local dev signing keystore at $KEYSTORE ..."
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storetype PKCS12 \
    -storepass "$KS_PASS" \
    -keypass "$KEY_PASS" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=VynVoice, OU=Release, O=Lcy040109, L=Local, S=Local, C=CN"
fi

# 6. v1+v2+v3 签名并校验
"$APKSIGNER" sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KEY_PASS" \
  --ks-key-alias "$KEY_ALIAS" \
  --out "$WORK/signed.apk" \
  "$WORK/aligned.apk"

"$APKSIGNER" verify --verbose "$WORK/signed.apk"
cp "$WORK/signed.apk" "$OUT_APK"
ls -lh "$OUT_APK"
sha256sum "$OUT_APK"
md5sum "$OUT_APK"
