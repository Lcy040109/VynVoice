#!/usr/bin/env bash
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
export LANG=C.UTF-8
export LC_ALL=C.UTF-8
export PATH="/root/android-sdk:/usr/local/bin:$PATH"

AAPT2="${AAPT2:-$( [ -x /root/android-sdk/aapt2 ] && echo /root/android-sdk/aapt2 || command -v aapt2 )}"
ANDROID_JAR="${ANDROID_JAR:-/root/android-sdk/platforms/android-35/android.jar}"
if [ ! -f "$ANDROID_JAR" ]; then
  ANDROID_JAR="$(find /root /opt /usr -name 'android.jar' 2>/dev/null | head -n 1 || true)"
fi
if [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: android.jar not found" >&2
  exit 1
fi

WORK="/tmp/gvoice-air-build"
KEYSTORE="$PROJ/scripts/gvoice-air.jks"
VER_NAME="$(python3 -c "import re, pathlib; s=pathlib.Path('$PROJ/AndroidManifest.xml').read_text(); print(re.search(r'versionName=\"([^\"]+)\"', s).group(1))")"
OUT_APK="$PROJ/dist/GVoice-Air-${VER_NAME}.apk"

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
d8 --min-api 26 --lib "$ANDROID_JAR" --output "$WORK/dex" @"$WORK/classes.list"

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

# 5. 生成专用签名密钥（如不存在）
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass gvoiceairpass \
    -keypass gvoiceairpass \
    -alias gvoiceair \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=GVoice Air, OU=Dev, O=KeYanken, L=Local, S=Local, C=CN"
fi

# 6. v1+v2+v3 签名并校验
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:gvoiceairpass \
  --key-pass pass:gvoiceairpass \
  --ks-key-alias gvoiceair \
  --out "$WORK/signed.apk" \
  "$WORK/aligned.apk"

apksigner verify --verbose "$WORK/signed.apk"
cp "$WORK/signed.apk" "$OUT_APK"
ls -lh "$OUT_APK"
sha256sum "$OUT_APK"
md5sum "$OUT_APK"
