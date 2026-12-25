#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
bash "$SCRIPT_DIR/install-antimacan.sh" "$@"
echo ""
read -r -p "Нажмите Enter, чтобы закрыть окно..." _
