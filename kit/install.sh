#!/usr/bin/env bash
# LavaStick kit — reproduces the full custom-launcher setup on a
# Fire TV Stick 2nd gen (AFTT "tank", Fire OS 5.x / Android 5.1).
#
# Requirements: developer options + ADB debugging enabled on the stick,
# and this PC reachable to it (USB ADB, or network ADB already enabled).
#
# Usage:   ADB=/path/to/adb ./install.sh [device-serial]
set -e
cd "$(dirname "$0")"
ADB="${ADB:-adb}"
SERIAL="${1:+ -s $1}"

echo "== waiting for device =="
$ADB$SERIAL wait-for-device
$ADB$SERIAL shell "getprop ro.product.model; getprop ro.build.version.release" || true

echo "== installing LavaStick =="
$ADB$SERIAL install -r lavastick.apk

echo "== launching once so its files stage =="
$ADB$SERIAL shell am start -n dev.lavastick/.HomeActivity || true

cat <<'EOF'

Done — LavaStick is installed. Finish setup on the TV with the remote:

  1. Settings -> Root access -> Enable
       One GhostLock run (~40s, ~2% chance the stick reboots itself —
       harmless, just try again). After that all root ops are instant
       until the next reboot.
  2. Settings -> Own the Home button -> Claim home
       Disables Amazon's launcher, pins LavaStick as Home. Reversible
       (Release home) any time.
  3. Settings -> Debloat Amazon
       Turn off the Amazon pieces you don't want (ads, appstore nag,
       recommendations). Clears ~1GB of their cached data too.
  4. Settings -> Ad & tracker blocking -> Enable -> Update blocklist
       Downloads uBlock Origin's default lists (EasyList, EasyPrivacy,
       uBO filters, Peter Lowe) -> ~95k domains blocked system-wide.
  5. Optional: TV lock (6-digit PIN, arms on the idle clock),
             Wi-Fi MAC address (fully random MAC per boot),
             Storage manager, Quick panel (hold Menu on Home).

After every reboot, tap Root access once to get instant root back.
Everything else (Home, debloat, MAC, hosts blocklist) is permanent.
EOF
