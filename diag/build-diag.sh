#!/bin/bash
# GeckoView diagnosis build.  ./build-diag.sh <abi> <geckoview.aar>
set -e
cd "$(dirname "$0")"
SDK=${SDK:-/workspace/gf}
ABI=${1:-arm64-v8a}
AAR=${2:-$SDK/dl/gv.aar}
BT=$SDK/bt/android-16
AJ=$SDK/plat/android-36/android.jar
if [ -z "$JAVA_HOME" ] || [ ! -x "$JAVA_HOME/bin/javac" ]; then export JAVA_HOME=$(ls -d $SDK/jdk-17* | head -1); fi
export PATH="$JAVA_HOME/bin:$BT:$PATH"
rm -rf out aarx stage && mkdir -p out/classes out/gen aarx stage/lib/$ABI
(cd aarx && unzip -q -o "$AAR")
python3 make_manifest.py aarx/AndroidManifest.xml AndroidManifest.xml com.goldenfalcon.goldenfox.diag
# GeckoView's engine data (omni.ja) lives in the AAR's assets and must ship inside the APK.
mkdir -p assets && cp -a aarx/assets/. assets/
ls -l assets/omni.ja
aapt2 link -o out/base.apk -I "$AJ" --manifest AndroidManifest.xml -A assets \
  --java out/gen --min-sdk-version 26 --target-sdk-version 33 --version-code 1 --version-name diag
javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" -classpath "$AJ:aarx/classes.jar" \
  -d out/classes $(find src out/gen -name '*.java')
d8 --lib "$AJ" --min-api 26 --output out $(find out/classes -name '*.class') aarx/classes.jar
cp out/base.apk out/app.apk
(cd out && zip -q app.apk classes.dex)
cp aarx/jni/$ABI/*.so stage/lib/$ABI/
(cd stage && zip -q -r -X ../out/app.apk lib)
zipalign -f 4 out/app.apk "out/goldenfox-diag-$ABI.apk"
if [ ! -f $SDK/diagkey.jks ]; then
  head -c 24 /dev/urandom | base64 | tr -d '/+=\n' | head -c 20 > $SDK/diagkey.pass
  keytool -genkeypair -keystore $SDK/diagkey.jks -alias diag -keyalg RSA -keysize 2048 -validity 3650 \
    -storepass "$(cat $SDK/diagkey.pass)" -keypass "$(cat $SDK/diagkey.pass)" -dname "CN=Golden Fox Diag" >/dev/null 2>&1
fi
apksigner sign --ks $SDK/diagkey.jks --ks-key-alias diag \
  --ks-pass "pass:$(cat $SDK/diagkey.pass)" --key-pass "pass:$(cat $SDK/diagkey.pass)" \
  --out "out/goldenfox-diag-$ABI-signed.apk" "out/goldenfox-diag-$ABI.apk"
echo "APK: out/goldenfox-diag-$ABI-signed.apk"
ls -l "out/goldenfox-diag-$ABI-signed.apk"
