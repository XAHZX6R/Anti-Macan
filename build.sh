#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
WORK="${BUILD_WORK_DIR:-$ROOT/.build}"
DIST="${BUILD_DIST_DIR:-$ROOT/dist}"
EXPECTED_RELEASE_CERT_SHA256="2c851a305b6d53f676671ed5f922d341925dd96aadd9ed5960ecdfa4f602da23"
REQUIRE_RELEASE="${REQUIRE_RELEASE_SIGNING:-0}"

for arg in "$@"; do
  case "$arg" in
    --release)
      REQUIRE_RELEASE=1
      ;;
    --help|-h)
      echo "Использование: ./build.sh [--release]"
      echo "  --release  Строгий режим: только официальный релизный ключ (fail-closed по SHA-256)."
      exit 0
      ;;
    *)
      echo "ОШИБКА: неизвестный аргумент: $arg" >&2
      exit 1
      ;;
  esac
done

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

echo "[1/5] Модульные тесты ядра Anti-Macan (-Xlint:all -Werror)..."
CORE_SOURCES=()
while IFS= read -r -d '' f; do CORE_SOURCES+=("$f"); done < <(find "$ROOT/src/main/java/com/changan/antimacan/core" -name '*.java' -print0)
TEST_SOURCES=()
while IFS= read -r -d '' f; do TEST_SOURCES+=("$f"); done < <(find "$ROOT/src/test/java" -name '*.java' -print0)

javac -Xlint:all -Werror -encoding UTF-8 --release 11 \
  -d "$WORK/test_classes" \
  "${CORE_SOURCES[@]}" \
  "${TEST_SOURCES[@]}"
java -cp "$WORK/test_classes" com.changan.antimacan.core.AntiMacanCoreTest

if [[ -d "$ROOT/installer/test" ]]; then
  if command -v node >/dev/null 2>&1; then
    echo "[2/5] Модульные тесты авто-инсталлятора (node --test)..."
    node --test "$ROOT/installer/test/"*.test.mjs
  else
    echo "[2/5] Node.js не найден — тесты авто-инсталлятора пропущены."
  fi
else
  echo "[2/5] Каталог installer/test отсутствует — шаг пропущен."
fi

echo "[3/5] Компиляция ресурсов aapt2 (v${VERSION})..."
"$BT/aapt2" compile --dir "$ROOT/src/main/res" -o "$WORK/res/compiled.zip"
"$BT/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/src/main/AndroidManifest.xml" \
  --java "$WORK/gen" \
  -o "$WORK/base_unaligned.apk" \
  "$WORK/res/compiled.zip"

echo "[4/5] Компиляция Java -> DEX (0 warnings, -Werror)..."
APP_SOURCES=()
while IFS= read -r -d '' f; do APP_SOURCES+=("$f"); done < <(find "$ROOT/src/main/java" "$WORK/gen" -name '*.java' -print0)

javac -Xlint:all -Werror -encoding UTF-8 --release 11 \
  -classpath "$ANDROID_JAR" \
  -d "$WORK/classes" \
  "${APP_SOURCES[@]}"

CLASS_FILES=()
while IFS= read -r -d '' f; do CLASS_FILES+=("$f"); done < <(find "$WORK/classes" -name '*.class' -print0)
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$WORK/dex" "${CLASS_FILES[@]}"

echo "[5/5] Упаковка, проверка прав, zipalign и подпись APK..."
cp "$WORK/base_unaligned.apk" "$WORK/tmp.apk"
(cd "$WORK/dex" && zip -q "$WORK/tmp.apk" classes.dex)
"$BT/zipalign" -f 4 "$WORK/tmp.apk" "$WORK/aligned.apk"

if [[ "$REQUIRE_RELEASE" == "1" ]]; then
  set +x
  SIGNING_ENV_FILE="${SIGNING_ENV_PATH:-$HOME/.config/antimacan-signing/signing.env}"
  DEFAULT_KS_FILE="$HOME/.config/antimacan-signing/antimacan_public_release.jks"
  if [[ -z "${KEYSTORE_PASS:-}" && -f "$SIGNING_ENV_FILE" ]]; then
    # Тихая загрузка локального конфига подписи без трассировки и вывода значений
    # shellcheck source=/dev/null
    source "$SIGNING_ENV_FILE"
  fi
  if [[ -z "${KEYSTORE_PATH:-}" && -f "$DEFAULT_KS_FILE" ]]; then
    KEYSTORE_PATH="$DEFAULT_KS_FILE"
  fi
  if [[ -z "${KEYSTORE_PATH:-}" || ! -f "$KEYSTORE_PATH" ]]; then
    echo "ОШИБКА (--release): файл релизного ключа не найден. Проверьте KEYSTORE_PATH или $DEFAULT_KS_FILE." >&2
    exit 1
  fi

  KS_PATH="$KEYSTORE_PATH"
  KS_PASS="${KEYSTORE_PASS:-}"
  KEY_ALIAS_NAME="${KEY_ALIAS:-}"

  prompt_macos_password() {
    local msg="$1"
    local title="$2"
    local entered=""
    entered="$(/usr/bin/osascript - "$msg" "$title" 2>/dev/null <<'APPLESCRIPT'
on run argv
  set promptMsg to item 1 of argv
  set dlgTitle to item 2 of argv
  try
    tell application "System Events"
      activate
      set dlg to display dialog promptMsg default answer "" with title dlgTitle buttons {"Отмена", "Подписать"} default button "Подписать" with hidden answer
      return text returned of dlg
    end tell
  on error errMsg number errNum
    if errNum is -128 then error number -128
    set dlg to display dialog promptMsg default answer "" with title dlgTitle buttons {"Отмена", "Подписать"} default button "Подписать" with hidden answer
    return text returned of dlg
  end try
end run
APPLESCRIPT
)" || return 1
    printf '%s' "$entered"
  }

  detect_key_alias() {
    local pass_val="$1"
    KS_PASS_ENV="$pass_val" keytool -list -v -keystore "$KS_PATH" -storepass:env KS_PASS_ENV 2>/dev/null \
      | awk '/Alias name:/{a=$3} /Entry type: PrivateKeyEntry/{print a; exit}'
  }

  if [[ -z "$KS_PASS" && -x /usr/bin/osascript ]]; then
    for attempt in 1 2 3; do
      if [[ "$attempt" -eq 1 ]]; then
        PROMPT_MSG="Введите пароль от релизного ключа Anti-Macan (antimacan_public_release.jks):"
      else
        PROMPT_MSG="Неверный пароль хранилища. Попробуйте ещё раз (попытка ${attempt} из 3):"
      fi
      if ! KS_PASS="$(prompt_macos_password "$PROMPT_MSG" "Анти-Макан v${VERSION} — Подпись релиза")"; then
        echo "ОТМЕНЕНО: ввод пароля прерван пользователем." >&2
        exit 1
      fi
      DETECTED_ALIAS="$(detect_key_alias "$KS_PASS" || true)"
      if [[ -n "$DETECTED_ALIAS" ]]; then
        if [[ -z "$KEY_ALIAS_NAME" ]]; then
          KEY_ALIAS_NAME="$DETECTED_ALIAS"
        fi
        break
      fi
      KS_PASS=""
    done
  fi

  if [[ -z "$KS_PASS" ]]; then
    echo "ОШИБКА (--release): пароль релизного ключа не введён или не подошёл. Подпись debug-ключом запрещена." >&2
    exit 1
  fi
  if [[ -z "$KEY_ALIAS_NAME" ]]; then
    KEY_ALIAS_NAME="$(detect_key_alias "$KS_PASS" || true)"
  fi
  if [[ -z "$KEY_ALIAS_NAME" ]]; then
    echo "ОШИБКА (--release): не удалось определить alias ключа в keystore (проверьте пароль или KEY_ALIAS)." >&2
    unset KS_PASS KEYSTORE_PASS KEY_PASS
    exit 1
  fi
  KEY_PASS_VAL="${KEY_PASS:-$KS_PASS}"
else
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
fi

OUT_VERSIONED="$DIST/Anti-Macan-v${VERSION}.apk"
OUT_LATEST="$DIST/Anti-Macan.apk"

set +x
KS_PASS_ENV="$KS_PASS" KEY_PASS_ENV="$KEY_PASS_VAL" "$BT/apksigner" sign \
  --ks "$KS_PATH" \
  --ks-pass env:KS_PASS_ENV \
  --ks-key-alias "$KEY_ALIAS_NAME" \
  --key-pass env:KEY_PASS_ENV \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --out "$OUT_VERSIONED" \
  "$WORK/aligned.apk"
SIGN_RC=$?
unset KS_PASS KEY_PASS_VAL KEYSTORE_PASS KEY_PASS KS_PASS_ENV KEY_PASS_ENV
if [[ "$SIGN_RC" -ne 0 ]]; then
  echo "ОШИБКА: apksigner завершился с кодом $SIGN_RC." >&2
  exit "$SIGN_RC"
fi

rm -f "${OUT_VERSIONED}.idsig" "${OUT_LATEST}.idsig"

# Fail-closed проверка отсутствия сетевых разрешений в собранном APK
PERMS="$("$BT/aapt2" dump permissions "$OUT_VERSIONED")"
if echo "$PERMS" | grep -qiE 'android\.permission\.(INTERNET|ACCESS_NETWORK_STATE|ACCESS_WIFI_STATE|CHANGE_NETWORK_STATE)'; then
  echo "ОШИБКА БЕЗОПАСНОСТИ: В APK обнаружены сетевые разрешения!" >&2
  echo "$PERMS" >&2
  rm -f "$OUT_VERSIONED"
  exit 1
fi
echo "PERMISSION GATE: OK (0 network permissions)"

if [[ "$REQUIRE_RELEASE" == "1" ]]; then
  ACTUAL_SHA256="$("$BT/apksigner" verify --print-certs "$OUT_VERSIONED" | awk -F': ' '/Signer #1 certificate SHA-256 digest:/{print tolower($2)}' | tr -d '[:space:]')"
  if [[ "$ACTUAL_SHA256" != "$EXPECTED_RELEASE_CERT_SHA256" ]]; then
    echo "ОШИБКА (--release): SHA-256 сертификата подписи ($ACTUAL_SHA256) не совпадает с официальным релизным ключом ($EXPECTED_RELEASE_CERT_SHA256)!" >&2
    rm -f "$OUT_VERSIONED"
    exit 1
  fi
  echo "RELEASE SIGNING GATE: OK (cert sha256 verified)"
fi

cp "$OUT_VERSIONED" "$OUT_LATEST"

if [[ -d "$ROOT/installer/web" ]]; then
  mkdir -p "$WORK/web_preview" "$WORK/web_preview/desktop"
  cp "$ROOT/installer/web/"* "$WORK/web_preview/"
  if [[ -d "$ROOT/installer/desktop" ]]; then
    cp "$ROOT/installer/desktop/"* "$WORK/web_preview/desktop/"
  fi
  cp "$OUT_VERSIONED" "$WORK/web_preview/Anti-Macan.apk"
fi

if command -v shasum >/dev/null 2>&1; then
  (cd "$DIST" && shasum -a 256 "Anti-Macan-v${VERSION}.apk" > "Anti-Macan-v${VERSION}.apk.sha256")
elif command -v sha256sum >/dev/null 2>&1; then
  (cd "$DIST" && sha256sum "Anti-Macan-v${VERSION}.apk" > "Anti-Macan-v${VERSION}.apk.sha256")
fi

"$BT/apksigner" verify --verbose "$OUT_VERSIONED" | head -n 4
ls -lh "$OUT_VERSIONED"
