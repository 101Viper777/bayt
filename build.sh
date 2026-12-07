#!/usr/bin/env bash
# Builds out/bayt.apk with the bare Android SDK tools (no Gradle).
# Needs JDK 17 and the Android SDK with platforms;android-34 and build-tools;34.0.0 (see README).
#   JAVA_HOME     JDK 17 (default: ~/jdk/jdk-17*, else the java on PATH)
#   ANDROID_HOME  Android SDK (default: ~/Android/Sdk)
#   BAYT_KEYSTORE signing key (default: ./bayt.keystore, made on the first build; keep it, since
#                 updates must be signed with the same key)
set -euo pipefail
cd "$(dirname "$0")"
if [ -z "${JAVA_HOME:-}" ] && ls -d "$HOME"/jdk/jdk-17* >/dev/null 2>&1; then JAVA_HOME=$(ls -d "$HOME"/jdk/jdk-17* | head -1); fi
[ -n "${JAVA_HOME:-}" ] && export PATH=$JAVA_HOME/bin:$PATH
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}; BT=$SDK/build-tools/34.0.0; JAR=$SDK/platforms/android-34/android.jar
[ -f "$JAR" ] && [ -x "$BT/d8" ] || { echo "Android SDK not found at $SDK (needs platforms;android-34 and build-tools;34.0.0)" >&2; exit 1; }
[ -f .env ] && { set -a; . ./.env; set +a; }

# Prayer-time library: Adhan by Batoul Apps (MIT), from Maven Central, checked against its hash.
ADHAN=libs/adhan-1.2.1.jar
ADHAN_SHA256=eba99a3d6a3ab47cd6a622bdece60fff75aaf02f801b54bdb9d3b6edd867bdd8
if [ ! -f $ADHAN ]; then
  mkdir -p libs
  curl -fsSL -o $ADHAN.part https://repo1.maven.org/maven2/com/batoulapps/adhan/adhan/1.2.1/adhan-1.2.1.jar
  mv $ADHAN.part $ADHAN
fi
echo "$ADHAN_SHA256  $ADHAN" | sha256sum -c --quiet - || { echo "$ADHAN does not match its expected hash" >&2; rm -f $ADHAN; exit 1; }

rm -rf out; mkdir -p out/classes out/dex out/gen/app/bayt
# Optional default server from .env (JELLYFIN_URL), so a household's own build skips the server screen.
# It can be changed on the stick. No credentials ever go into the APK.
printf 'package app.bayt;\nfinal class Config {\n    static final String SERVER = "%s";\n}\n' "${JELLYFIN_URL:-}" > out/gen/app/bayt/Config.java
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$JAR" --manifest AndroidManifest.xml --min-sdk-version 28 --target-sdk-version 30 --java out/gen out/res.zip
# Any compile error stops the build: never package a partial app.
javac -nowarn -Xlint:-options -encoding UTF-8 -source 1.8 -target 1.8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" \
  -cp $ADHAN -d out/classes $(find src out/gen -name '*.java') || { echo "javac failed" >&2; exit 1; }
"$BT/d8" --min-api 28 --release --lib "$JAR" --output out/dex $(find out/classes -name '*.class') $ADHAN
cp out/base.apk out/unsigned.apk; (cd out/dex && jar uf ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
KS=${BAYT_KEYSTORE:-bayt.keystore}; PASS=${BAYT_KEYSTORE_PASS:-bayt-local}
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias bayt \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Bayt" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$PASS" --out out/bayt.apk out/aligned.apk
echo "Built out/bayt.apk ($(du -k out/bayt.apk | cut -f1) KB)"
