#!/usr/bin/env bash
# Turn every package in packages.txt back on and restore settings-before.txt. Home stays as it is.
set -euo pipefail
cd "$(dirname "$0")"; [ -f ../.env ] && { set -a; . ../.env; set +a; }
: "${STICK_ADB:?set STICK_ADB=<stick ip>:5555 in .env or the environment}"
a() { adb -s "$STICK_ADB" shell "$@" </dev/null | tr -d '\r'; }
for pkg in $(grep -oE '^[a-z][A-Za-z0-9_.]+' packages.txt); do
  { a pm enable "$pkg" 2>&1 || true; } | grep -q "new state" && echo "enabled   $pkg" || true
done
[ -f settings-before.txt ] && while read -r ns key val; do
  if [ "$val" = null ]; then a settings delete "$ns" "$key" >/dev/null; else a settings put "$ns" "$key" "$val"; fi
  echo "restored  $ns $key=$val"
done < settings-before.txt
echo "Done. Restart the stick: adb -s $STICK_ADB reboot"
