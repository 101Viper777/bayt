#!/usr/bin/env bash
# Installs Bayt on a Fire TV over adb and gives it the Home button.
#   ./install.sh [--build] [STICK_IP]      e.g. ./install.sh 192.168.1.50
# The stick's address can also be set once in .env (STICK_ADB=192.168.1.50:5555). Without --build it
# installs out/bayt.apk, or bayt.apk next to this script (from the Releases page).
# Undo with ./undo.sh. Keeps any other accessibility services; replaces Home on Fire/Projectivy takeovers.
set -euo pipefail
cd "$(dirname "$0")"; [ -f .env ] && { set -a; . ./.env; set +a; }
[ "${1:-}" = --build ] && { ./build.sh; shift; }
S=${1:-${STICK_ADB:-}}; [ -n "$S" ] || { echo "usage: ./install.sh [--build] STICK_IP   (Fire TV: Settings > My Fire TV > About > Network)"; exit 1; }
case "$S" in *:*) ;; *) S=$S:5555;; esac
a() { adb -s "$S" shell "$@" </dev/null | tr -d '\r'; }
PKG=app.bayt; GUARD=$PKG/$PKG.Guard
APK=out/bayt.apk; [ -f $APK ] || APK=bayt.apk; [ -f $APK ] || { echo "no APK: run ./build.sh, or put bayt.apk from the Releases page next to this script"; exit 1; }
adb connect "$S" >/dev/null 2>&1 || true
[ "$(adb -s "$S" get-state 2>/dev/null)" = device ] || { echo "stick not connected: turn on Settings > My Fire TV > Developer options > ADB debugging, accept the prompt on the TV, and run again"; exit 1; }
adb -s "$S" install -r $APK | grep -m1 -E 'Success|Failure'
a dumpsys deviceidle whitelist +$PKG >/dev/null
# Alarms normally wait at least 5 s; Bayt's Home launch needs them at once (Android 11 setting).
cur=$(a settings get global alarm_manager_constants); [ "$cur" = null ] && cur=
[ -f .alarm-before ] || printf '%s' "$cur" > .alarm-before
new=$(printf '%s' "$cur" | tr ',' '\n' | { grep -v -e '^min_futurity=' -e '^$' || true; } | paste -sd, -)
a settings put global alarm_manager_constants "${new:+$new,}min_futurity=0"
# Accessibility: drop other Home takeovers, add Bayt's Guard. Off then on so Fire OS rebinds.
orig=$(a settings get secure enabled_accessibility_services); [ "$orig" = null ] && orig=

keep=$(printf '%s' "$orig" | tr ':' '\n' | { grep -v -e '^io.github.toolicious.homeonfire/' -e '^com.spocky.projengmenu/' -e "^$PKG/" -e '^$' || true; } | paste -sd: -)
a settings put secure accessibility_enabled 0
a settings put secure enabled_accessibility_services '""'
sleep 1
a settings put secure enabled_accessibility_services "${keep:+$keep:}$GUARD"
a settings put secure accessibility_enabled 1
for i in $(seq 1 15); do a dumpsys accessibility | grep -q 'Bayt Home button' && { echo "Home guard bound"; break; }; sleep 1; done
a input keyevent KEYCODE_WAKEUP
a am start -n $PKG/.Home >/dev/null
echo "accessibility: $(a settings get secure enabled_accessibility_services)"
