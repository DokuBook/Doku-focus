#!/usr/bin/env bash
# SDK-only build: no Android Studio, no Gradle, no remote dependencies.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK" ]]; then echo "Set ANDROID_HOME (or ANDROID_SDK_ROOT) to your Android SDK folder."; exit 1; fi
BT="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
[[ -f "$ANDROID_JAR" && -x "$BT/aapt2" && -x "$BT/d8" && -x "$BT/apksigner" && -x "$BT/zipalign" ]] || { echo "Install Android SDK platform 35 and Build Tools 35.0.0";exit 1; }
if [[ -n "${JAVA_HOME:-}" ]];then export PATH="$JAVA_HOME/bin:$PATH";fi
command -v java >/dev/null || { echo "Install JDK 17+ or set JAVA_HOME.";exit 1; }
# A complete JDK has the launchers; Java module invocation also works on trimmed JDKs with the compiler installed.
if command -v javac >/dev/null; then JAVAC=(javac); else JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
if command -v jar >/dev/null; then JAR=(jar); else JAR=(java -m jdk.jartool/sun.tools.jar.Main); fi
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP"/{gen,classes,dex} dist "$HOME/.android"
sed 's/<manifest /<manifest package="io.dokubook.focus" /' app/src/main/AndroidManifest.xml >"$TMP/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$TMP/res.zip"
"$BT/aapt2" link -I "$ANDROID_JAR" --manifest "$TMP/AndroidManifest.xml" --java "$TMP/gen" \
    --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 0.3.0 \
    -o "$TMP/base.apk" "$TMP/res.zip"
mapfile -d '' SOURCES < <(find app/src/main/java "$TMP/gen" -name '*.java' -print0)
"${JAVAC[@]}" -encoding UTF-8 -source 17 -target 17 -cp "$ANDROID_JAR" -d "$TMP/classes" "${SOURCES[@]}"
"${JAR[@]}" cf "$TMP/classes.jar" -C "$TMP/classes" .
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$TMP/dex" "$TMP/classes.jar"
"${JAR[@]}" uf "$TMP/base.apk" -C "$TMP/dex" classes.dex
"$BT/zipalign" -f -p 4 "$TMP/base.apk" "$TMP/aligned.apk"
KEY="$HOME/.android/doku-focus-debug.keystore"
if [[ ! -f "$KEY" ]]; then
    keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias nicetrydebug \
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Doku Focus Debug,O=Local Development,C=XX"
fi
"$BT/apksigner" sign --ks "$KEY" --ks-key-alias nicetrydebug --ks-pass pass:android --key-pass pass:android \
    --out dist/doku-focus-debug.apk "$TMP/aligned.apk"
"$BT/apksigner" verify --verbose dist/doku-focus-debug.apk
echo "APK: $(pwd)/dist/doku-focus-debug.apk"
