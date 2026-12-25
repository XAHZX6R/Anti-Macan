#!/usr/bin/env bash
set -euo pipefail

# Универсальный установщик «Анти-Макан» в 1 клик (USB + Wi-Fi автопоиск порта 5555)
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PKG="com.changan.antimacan"
COMP="${PKG}/${PKG}.MediaWatchListenerService"
RELEASE_URL="https://github.com/XAHZX6R/Anti-Macan/releases/latest/download/Anti-Macan.apk"
TMP_APK=""
trap '[[ -n "$TMP_APK" && -f "$TMP_APK" ]] && rm -f "$TMP_APK"' EXIT

echo "=========================================="
echo "  Анти-Макан — Установщик для авто ГУ"
echo "=========================================="

# 1. Поиск ADB
ADB_BIN=""
for cand in \
  "$(command -v adb 2>/dev/null || true)" \
  "$SCRIPT_DIR/adb" \
  "$SCRIPT_DIR/platform-tools/adb" \
  "$HOME/Library/Android/sdk/platform-tools/adb" \
  "$HOME/Android/Sdk/platform-tools/adb"; do
  if [[ -n "$cand" && -x "$cand" ]]; then
    ADB_BIN="$cand"
    break
  fi
done

if [[ -z "$ADB_BIN" ]]; then
  echo "ОШИБКА: adb не найден." >&2
  echo "Установите Android Platform Tools (на macOS: brew install android-platform-tools)" >&2
  echo "либо используйте веб-установщик в браузере по кабелю USB/OTG." >&2
  exit 1
fi

# 2. Поиск Anti-Macan.apk (сначала локально, затем из официального GitHub Release)
APK_PATH=""
for cand in \
  "${1:-}" \
  "$SCRIPT_DIR/Anti-Macan.apk" \
  "$SCRIPT_DIR/../../dist/Anti-Macan.apk" \
  "$SCRIPT_DIR/../web/Anti-Macan.apk"; do
  if [[ -n "$cand" && -f "$cand" ]]; then
    APK_PATH="$cand"
    break
  fi
done

if [[ -z "$APK_PATH" ]]; then
  if ! command -v curl >/dev/null 2>&1; then
    echo "ОШИБКА: не найден локальный Anti-Macan.apk и отсутствует curl." >&2
    exit 1
  fi
  echo "Локальный APK не найден — скачиваю свежий релиз с GitHub..."
  TMP_APK="$(mktemp "${TMPDIR:-/tmp}/antimacan.XXXXXX.apk")"
  curl -fsSL "$RELEASE_URL" -o "$TMP_APK"
  APK_PATH="$TMP_APK"
fi

echo "APK: $APK_PATH"

# 3. Выбор уже подключённого USB/Wi-Fi устройства либо автопоиск по подсети :5555
"$ADB_BIN" start-server >/dev/null 2>&1 || true

pick_ready_device() {
  "$ADB_BIN" devices | awk 'NR>1 && $2=="device" {print $1; exit}'
}

SERIAL="$(pick_ready_device)"
if [[ -z "$SERIAL" ]]; then
  echo "USB-магнитола не найдена — сканирую локальную сеть на открытый порт ADB (:5555)..."
  FOUND_IP=""
  if command -v python3 >/dev/null 2>&1; then
    FOUND_IP="$(python3 - <<'PY'
import concurrent.futures, ipaddress, re, socket, subprocess, sys

def local_prefixes():
    nets = set()
    cmds = [['ifconfig'], ['ip', '-4', 'addr', 'show']]
    for cmd in cmds:
        try:
            out = subprocess.check_output(cmd, text=True, stderr=subprocess.DEVNULL)
        except Exception:
            continue
        for m in re.finditer(r'inet\s+(\d+\.\d+\.\d+\.\d+)', out):
            ip_s = m.group(1)
            try:
                ip = ipaddress.IPv4Address(ip_s)
            except ValueError:
                continue
            if ip.is_loopback or not ip.is_private:
                continue
            net = ipaddress.IPv4Network(f"{ip_s}/24", strict=False)
            nets.add((net, str(ip)))
    return list(nets)

def probe(ip_str):
    try:
        with socket.create_connection((ip_str, 5555), timeout=0.25):
            return ip_str
    except OSError:
        return None

targets = []
for net, my_ip in local_prefixes():
    for host in net.hosts():
        hs = str(host)
        if hs != my_ip:
            targets.append(hs)

if not targets:
    sys.exit(0)

with concurrent.futures.ThreadPoolExecutor(max_workers=64) as ex:
    for res in ex.map(probe, targets):
        if res:
            print(res)
            break
PY
)"
  fi

  if [[ -n "$FOUND_IP" ]]; then
    echo "Найдена магнитола: ${FOUND_IP}:5555 — подключаюсь..."
    "$ADB_BIN" connect "${FOUND_IP}:5555"
    echo "Если на экране ГУ появился запрос «Разрешить отладку» — нажмите «Разрешить»."
    for _ in $(seq 1 20); do
      SERIAL="$(pick_ready_device)"
      [[ -n "$SERIAL" ]] && break
      sleep 1
    done
  fi
fi

if [[ -z "$SERIAL" ]]; then
  echo "ОШИБКА: не удалось найти авторизованную магнитолу." >&2
  echo "Проверьте, что USB/Wi-Fi отладка ADB включена и вы находитесь в одной сети с ГУ." >&2
  exit 1
fi

echo "Подключено устройство: $SERIAL"
echo "[1/4] Установка APK..."
"$ADB_BIN" -s "$SERIAL" install -r "$APK_PATH"

echo "[2/4] Выдача системного доступа к медиасессиям..."
"$ADB_BIN" -s "$SERIAL" shell "
COMP='$COMP'
cmd notification allow_listener \"\$COMP\" >/dev/null 2>&1 || true
CUR=\"\$(settings get secure enabled_notification_listeners 2>/dev/null || true)\"
case \"\$CUR\" in
  ''|'null') settings put secure enabled_notification_listeners \"\$COMP\" ;;
  *'${PKG}/'*) ;;
  *) settings put secure enabled_notification_listeners \"\${CUR}:\${COMP}\" ;;
esac
"

echo "[3/4] Защита от фоновых киллеров и энергосбережения..."
"$ADB_BIN" -s "$SERIAL" shell "
dumpsys deviceidle whitelist +${PKG} >/dev/null 2>&1 || true
cmd appops set ${PKG} RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true
cmd appops set ${PKG} RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true
"

echo "[4/4] Запуск «Анти-Макан» и проверка..."
"$ADB_BIN" -s "$SERIAL" shell "am start -n ${PKG}/.MainActivity >/dev/null 2>&1 || true"
VERIFY="$("$ADB_BIN" -s "$SERIAL" shell "PKG_OK=\$(pm path ${PKG} 2>/dev/null || true); LST_OK=\$(settings get secure enabled_notification_listeners 2>/dev/null || true); case \"\$PKG_OK:\$LST_OK\" in package:*'${PKG}/'*) echo ANTIMACAN_INSTALL_OK ;; *) echo ANTIMACAN_ERR_VERIFY ;; esac")"

if [[ "$VERIFY" != *"ANTIMACAN_INSTALL_OK"* ]]; then
  echo "ОШИБКА: ГУ не подтвердило выдачу доступа: $VERIFY" >&2
  exit 2
fi

echo ""
echo "ГОТОВО! Анти-Макан установлен, получил доступ и запущен на магнитоле."
