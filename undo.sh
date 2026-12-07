#!/usr/bin/env bash
# Takes the Home button away from Bayt (Home goes back to Amazon's screen) and restores the alarm
# setting from before install.sh. Bayt stays installed: adb uninstall app.bayt removes it.
set -euo pipefail
cd "$(dirname "$0")"; [ -f .env ] && { set -a; . ./.env; set +a; }
S=${1:-${STICK_ADB:-}}; [ -n "$S" ] || { echo "usage: ./undo.sh STICK_IP"; exit 1; }
case "$S" in *:*) ;; *) S=$S:5555;; esac
adb connect "$S" >/dev/null 2>&1 || true
a() { adb -s "$S" shell "$@" </dev/null | tr -d '\r'; }
keep=$(a settings get secure enabled_accessibility_services | tr ':' '\n' | { grep -v -e '^app.bayt/' -e '^null$' -e '^$' || true; } | paste -sd: -)
if [ -n "$keep" ]; then a settings put secure enabled_accessibility_services "$keep"
else a settings delete secure enabled_accessibility_services >/dev/null; a settings put secure accessibility_enabled 0; fi
alarm=$(cat .alarm-before 2>/dev/null || true)
if [ -n "$alarm" ]; then a settings put global alarm_manager_constants "$alarm"; else a settings delete global alarm_manager_constants >/dev/null; fi
echo "Home handed back to Amazon. accessibility: $(a settings get secure enabled_accessibility_services)"
