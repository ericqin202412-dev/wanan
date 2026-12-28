#!/bin/sh
# 在 Ubuntu 24.04 上重新打包：apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java default-jdk
set -e
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS
J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/gen out/cls out/t
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -I $J
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $J -d out/cls $(find src out/gen -name '*.java') 2>&1 | grep -v -i "warning" || true
javac -encoding UTF-8 -cp out/cls -d out/t test/RulesTest.java && java -cp out/cls:out/t RulesTest
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/cls
aapt package -f -M AndroidManifest.xml -S res -I $J -F out/raw.apk
(cd out && aapt add raw.apk classes.dex >/dev/null)
zipalign -f 4 out/raw.apk out/aligned.apk
[ -f sign.jks ] || keytool -genkeypair -keystore sign.jks -storepass zaowan-local -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=zaowan"
apksigner sign --ks sign.jks --ks-pass pass:zaowan-local --out out/zaowan.apk out/aligned.apk
