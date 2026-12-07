#!/usr/bin/env bash
# Disable the packages in packages.txt and apply settings.txt. Usage: ./apply.sh [--dry-run]
set -euo pipefail
cd "$(dirname "$0")"; [ -f ../.env ] && { set -a; . ../.env; set +a; }
: "${STICK_ADB:?set STICK_ADB=<stick ip>:5555 in .env or the environment}"
DRY=${1:-}; a() { adb -s "$STICK_ADB" shell "$@" </dev/null | tr -d '\r'; }
[ "$(adb -s "$STICK_ADB" get-state)" = device ] || { echo "stick not connected"; exit 1; }
inst=$(a pm list packages -u | sed 's/package://'); off=$(a pm list packages -d | sed 's/package://')
# Save the settings as they were, once, so undo.sh can put them back.
if [ ! -f settings-before.txt ]; then
  grep -v '^#' settings.txt | while read -r ns key _; do echo "$ns $key $(a settings get "$ns" "$key")"; done > settings-before.txt
fi
for pkg in $(grep -oE '^[a-z][A-Za-z0-9_.]+' packages.txt); do
  if ! grep -qx "$pkg" <<<"$inst"; then echo "absent    $pkg"; continue; fi
  if grep -qx "$pkg" <<<"$off"; then echo "already   $pkg"; continue; fi
  if [ "$DRY" = --dry-run ]; then echo "would     $pkg"; continue; fi
  r=$(a pm disable-user --user 0 "$pkg" 2>&1 | grep -m1 -E "new state|protected|Exception:" || true)
  case "$r" in *"new state: disabled"*) echo "disabled  $pkg";; *protected*) echo "refused   $pkg (protected)";; *) echo "error     $pkg: $r";; esac
done
grep -v '^#' settings.txt | while read -r ns key val; do
  [ "$DRY" = --dry-run ] && { echo "would set $ns $key=$val (now $(a settings get "$ns" "$key"))"; continue; }
  a settings put "$ns" "$key" "$val"; echo "set       $ns $key=$val"
done
