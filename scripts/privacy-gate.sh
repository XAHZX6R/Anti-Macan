#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

FAILED=0
fail() {
  echo "PRIVACY GATE FAIL: $1" >&2
  FAILED=1
}

# 1. Проверка отсутствия сетевых разрешений в AndroidManifest.xml
if grep -qiE 'android\.permission\.(INTERNET|ACCESS_NETWORK_STATE|ACCESS_WIFI_STATE|CHANGE_NETWORK_STATE)' src/main/AndroidManifest.xml; then
  fail "В AndroidManifest.xml найдено сетевое разрешение"
fi

# 2. Запрет ключей подписи и локальных env-файлов в отслеживаемом дереве
TRACKED_FILES="$(git ls-files)"
if echo "$TRACKED_FILES" | grep -qiE '\.(jks|keystore|pem|pk8|key|idsig|apk)$|(^|/)\.env($|\.)'; then
  fail "В git-индексе обнаружены ключи, .env или бинарные APK"
fi

# 3. Проверка отсутствия приватных путей хоста и приватных ключей в текстовых файлах
CUR_USER="$(id -un)"
CHECK_FILES=()
while IFS= read -r f; do
  [[ -z "$f" || ! -f "$f" ]] && continue
  case "$f" in
    *.png|*.jpg|*.jpeg|*.webp|*.gif|*.ico|*.apk|*.jks|*.keystore|scripts/privacy-gate.sh)
      continue
      ;;
  esac
  CHECK_FILES+=("$f")
done < <(git ls-files --cached --others --exclude-standard)

if (( ${#CHECK_FILES[@]} > 0 )); then
  # Приватные пути /Users/..., /home/... (кроме плейсхолдеров), реальные ключи PEM
  if grep -nE '/Users/[^[:space:]"'"'"']+' "${CHECK_FILES[@]}" >/dev/null 2>&1; then
    fail "Найден абсолютный локальный путь macOS (/Users/...)"
  fi
  if [[ "$CUR_USER" != "runner" && "$CUR_USER" != "root" && "$CUR_USER" != "user" && ${#CUR_USER} -ge 4 ]]; then
    if grep -nF "$CUR_USER" "${CHECK_FILES[@]}" >/dev/null 2>&1; then
      fail "В файлах репозитория найдено имя локального пользователя хоста"
    fi
  fi
  if grep -nE 'BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY' "${CHECK_FILES[@]}" >/dev/null 2>&1; then
    fail "Найден маркер приватного ключа в файлах репозитория"
  fi
fi

# 4. Проверка строгого CSP и отсутствия опасных паттернов в installer/web/
if [[ -d installer/web ]]; then
  HTML="installer/web/index.html"
  if [[ ! -f "$HTML" ]]; then
    fail "Отсутствует $HTML"
  else
    if ! grep -q "Content-Security-Policy" "$HTML"; then
      fail "В $HTML отсутствует meta Content-Security-Policy"
    fi
    if ! grep -q "script-src 'self'" "$HTML" || ! grep -q "style-src 'self'" "$HTML"; then
      fail "В $HTML CSP не ограничивает script-src/style-src значением 'self'"
    fi
    if grep -nE '\sstyle="' "$HTML" >/dev/null 2>&1; then
      fail "В $HTML найдены inline-стили (style=...)"
    fi
    if grep -nE '<script(?![^>]*\bsrc=)[^>]*>' "$HTML" >/dev/null 2>&1; then
      fail "В $HTML найден inline-тег <script>"
    fi
  fi

  # В JS-файлах веб-инсталлятора запрещены innerHTML/outerHTML/eval/new Function и внешние CDN
  if grep -rnE 'innerHTML|outerHTML|document\.write|\beval\s*\(|new\s+Function\s*\(|localStorage|sessionStorage' installer/web/ >/dev/null 2>&1; then
    fail "В installer/web/ найден небезопасный DOM-паттерн (innerHTML/eval/storage)"
  fi
  if grep -rnE '(src|href)="https?://(cdn\.|unpkg\.|fonts\.googleapis|cdnjs\.)' installer/web/ >/dev/null 2>&1; then
    fail "В installer/web/ найдено подключение внешнего CDN"
  fi
fi

if (( FAILED != 0 )); then
  exit 1
fi
echo "PRIVACY & CSP GATE: OK"
