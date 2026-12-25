#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
WORK="${BUILD_WORK_DIR:-$ROOT/.build}"
DIST="${BUILD_DIST_DIR:-$ROOT/dist}"

# Автопоиск совместимого JDK 17/21 для Android build-tools (d8/R8 несовместим с JDK 24+)
if [[ -z "${JAVA_HOME:-}" ]]; then
  for candidate in \
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    /opt/homebrew/Cellar/openjdk@17/*/libexec/openjdk.jdk/Contents/Home \
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"; do
    if [[ -x "$candidate/bin/javac" ]]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
  if [[ -z "${JAVA_HOME:-}" ]] && [[ -x "/usr/libexec/java_home" ]]; then
    JH17="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
    if [[ -n "$JH17" && -x "$JH17/bin/javac" ]]; then
      export JAVA_HOME="$JH17"
    fi
  fi
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

# Автопоиск Android SDK
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -z "$SDK" ]]; then
  for candidate in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" "/usr/local/lib/android/sdk"; do
    if [[ -d "$candidate" ]]; then
      SDK="$candidate"
      break
    fi
  done
fi

if [[ -z "$SDK" || ! -d "$SDK" ]]; then
  echo "ОШИБКА: Android SDK не найден. Укажите ANDROID_SDK_ROOT или ANDROID_HOME." >&2
  exit 1
fi

BT="$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -V | tail -n 1)"
PLATFORM_DIR="$(find "$SDK/platforms" -mindepth 1 -maxdepth 1 -type d -name 'android-*' 2>/dev/null | sort -V | tail -n 1)"
ANDROID_JAR="$PLATFORM_DIR/android.jar"

if [[ -z "$BT" || ! -x "$BT/aapt2" || ! -f "$ANDROID_JAR" ]]; then
  echo "ОШИБКА: В Android SDK ($SDK) не найдены build-tools (aapt2/d8/apksigner) или platforms/android-*/android.jar." >&2
  exit 1
fi

VERSION="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$ROOT/src/main/AndroidManifest.xml" | head -n 1)"
VERSION="${VERSION:-1.0.0}"

rm -rf "$WORK"
mkdir -p "$WORK/test_classes" "$WORK/classes" "$WORK/dex" "$WORK/res" "$WORK/gen" "$DIST"

echo "[1/4] Модульные тесты ядра Anti-Macan (-Xlint:all -Werror)..."
CORE_SOURCES=()
while IFS= read -r -d '' f; do CORE_SOURCES+=("$f"); done < <(find "$ROOT/src/main/java/com/changan/antimacan/core" -name '*.java' -print0)
TEST_SOURCES=()
while IFS= read -r -d '' f; do TEST_SOURCES+=("$f"); done < <(find "$ROOT/src/test/java" -name '*.java' -print0)

javac -Xlint:all -Werror -encoding UTF-8 --release 11 \
  -d "$WORK/test_classes" \
  "${CORE_SOURCES[@]}" \
  "${TEST_SOURCES[@]}"
java -cp "$WORK/test_classes" com.changan.antimacan.core.AntiMacanCoreTest

echo "[2/4] Компиляция ресурсов aapt2 (v${VERSION})..."
"$BT/aapt2" compile --dir "$ROOT/src/main/res" -o "$WORK/res/compiled.zip"
"$BT/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/src/main/AndroidManifest.xml" \
  --java "$WORK/gen" \
  -o "$WORK/base_unaligned.apk" \
  "$WORK/res/compiled.zip"

echo "[3/4] Компиляция Java -> DEX (0 warnings, -Werror)..."
APP_SOURCES=()
while IFS= read -r -d '' f; do APP_SOURCES+=("$f"); done < <(find "$ROOT/src/main/java" "$WORK/gen" -name '*.java' -print0)

javac -Xlint:all -Werror -encoding UTF-8 --release 11 \
  -classpath "$ANDROID_JAR" \
  -d "$WORK/classes" \
  "${APP_SOURCES[@]}"

CLASS_FILES=()
while IFS= read -r -d '' f; do CLASS_FILES+=("$f"); done < <(find "$WORK/classes" -name '*.class' -print0)
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$WORK/dex" "${CLASS_FILES[@]}"

echo "[4/4] Упаковка, zipalign и подпись APK..."
cp "$WORK/base_unaligned.apk" "$WORK/tmp.apk"
(cd "$WORK/dex" && zip -q "$WORK/tmp.apk" classes.dex)
"$BT/zipalign" -f 4 "$WORK/tmp.apk" "$WORK/aligned.apk"

KS_PATH="${KEYSTORE_PATH:-$WORK/debug.keystore}"
KS_PASS="${KEYSTORE_PASS:-android}"
KEY_ALIAS_NAME="${KEY_ALIAS:-androiddebugkey}"
KEY_PASS_VAL="${KEY_PASS:-$KS_PASS}"

if [[ ! -f "$KS_PATH" ]]; then
  keytool -genkeypair \
    -keystore "$KS_PATH" \
    -storepass "$KS_PASS" \
    -alias "$KEY_ALIAS_NAME" \
    -keypass "$KEY_PASS_VAL" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

OUT_VERSIONED="$DIST/Anti-Macan-v${VERSION}.apk"
OUT_LATEST="$DIST/Anti-Macan.apk"

"$BT/apksigner" sign \
  --ks "$KS_PATH" \
  --ks-pass "pass:${KS_PASS}" \
  --ks-key-alias "$KEY_ALIAS_NAME" \
  --key-pass "pass:${KEY_PASS_VAL}" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --out "$OUT_VERSIONED" \
  "$WORK/aligned.apk"

rm -f "${OUT_VERSIONED}.idsig" "${OUT_LATEST}.idsig"
cp "$OUT_VERSIONED" "$OUT_LATEST"

if command -v shasum >/dev/null 2>&1; then
  (cd "$DIST" && shasum -a 256 "Anti-Macan-v${VERSION}.apk" > "Anti-Macan-v${VERSION}.apk.sha256")
elif command -v sha256sum >/dev/null 2>&1; then
  (cd "$DIST" && sha256sum "Anti-Macan-v${VERSION}.apk" > "Anti-Macan-v${VERSION}.apk.sha256")
fi

"$BT/apksigner" verify --verbose "$OUT_VERSIONED" | head -n 4
ls -lh "$OUT_VERSIONED"
