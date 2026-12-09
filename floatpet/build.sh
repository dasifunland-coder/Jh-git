#!/usr/bin/env bash
# 안드로이드 스튜디오 없이 APK를 만드는 스크립트.
# 필요한 것: JDK, aapt2, zipalign, apksigner (우분투: apt install aapt zipalign apksigner)
#   ANDROID_JAR  안드로이드 14(API 34) 프레임워크 jar 경로
#   R8_JAR       r8 jar 경로 (d8 포함)
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?ANDROID_JAR 경로를 지정하세요}"
: "${R8_JAR:?R8_JAR 경로를 지정하세요}"

rm -rf build && mkdir -p build/gen build/classes build/dex
aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/base.apk -I "$ANDROID_JAR" --manifest AndroidManifest.xml --java build/gen build/res.zip
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -d build/classes \
    $(find src build/gen -name '*.java')
java -cp "$R8_JAR" com.android.tools.r8.D8 --min-api 26 --lib "$ANDROID_JAR" --output build/dex \
    $(find build/classes -name '*.class')
(cd build/dex && zip -q -j ../base.apk classes.dex)
zipalign -f -p 4 build/base.apk build/aligned.apk

# 서명 키가 없으면 테스트용 키를 만든다. 같은 키로 서명해야 덮어쓰기 설치가 된다.
if [ ! -f debug.keystore ]; then
    keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias debug \
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Debug" >/dev/null 2>&1
fi
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
    --out mongle.apk build/aligned.apk
rm -f mongle.apk.idsig
echo "완성: $(pwd)/mongle.apk"
