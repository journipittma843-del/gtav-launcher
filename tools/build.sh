#!/usr/bin/env bash
# 构建脚本：把启动器源码打进你自己提供的基础 APK
#
# 用法：
#   BASE_APK=base.apk ./tools/build.sh out.apk
#
# 需要：
#   - JDK（javac / d8）
#   - Android SDK build-tools（d8 / aapt）
#   - android.jar（对应平台的 platforms/android-XX/android.jar）
#   - 一个可用的签名密钥（自签即可），或用 apksigner 签名
set -euo pipefail

BASE_APK="${BASE_APK:?请设置 BASE_APK=你的基础包.apk}"
OUT="${1:-out.apk}"
AJ="${ANDROID_JAR:?请设置 ANDROID_JAR=.../android.jar}"
D8="${D8:-d8}"
KEY="${KEY:?请设置 KEY=签名密钥.pk8 和 CERT=证书.pem}"

echo "[1/4] 编译启动器"
mkdir -p build/classes build/dex
javac --release 8 -classpath "$AJ" -d build/classes \
      src/com/gtavsource/android/StoragePermissionActivity.java

echo "[2/4] 转 dex"
"$D8" --release --min-api 30 --lib "$AJ" --output build/dex build/classes/com/gtavsource/android/*.class

echo "[3/4] 重打包"
python3 tools/build_apk.py build/dex/classes.dex "$BASE_APK" "$OUT"

echo "[4/4] 签名（apksigner 示例）"
echo "  apksigner sign --key $KEY --cert $CERT $OUT"
echo "完成：$OUT"
