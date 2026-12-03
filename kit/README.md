# LavaStick kit

Everything needed to reproduce the custom Fire TV Stick setup on a
second device — a clean, ad-free launcher that replaces the Amazon UI
entirely. No hardware modding; everything is software and reversible.

## What's in here

| File | What it is |
|---|---|
| `lavastick.apk` | The launcher app. Self-contained: the GhostLock root exploit and the home-pinning helper are bundled assets — nothing else to push. |
| `install.sh` | One-shot installer: waits for ADB, installs the APK, launches it, prints the on-TV steps. |
| `gl_exploit` | Loose copy of the GhostLock binary (same one inside the APK). Handy for manual root work from the PC: `adb push` it to `/data/local/tmp/` then `adb shell /data/local/tmp/gl_exploit -c "cmd"`. |

## Target device

Tested on: **Fire TV Stick 2nd gen (AFTT, "tank", Fire OS 5.2.9.5 /
Android 5.1.1)**. The exploit is version-specific — other Fire OS
versions are untested and may panic or do nothing.

## Setup

1. On the stick: **Settings → My Fire TV → Developer Options →
   ADB debugging ON**. Find its IP (Settings → Network) or use USB.
2. PC: `adb connect <stick-ip>:5555` (or plug USB).
3. Run `./install.sh` — install + launch + printed instructions.
4. On the TV, finish with the remote (the script lists the steps —
   roughly: enable root, claim home, debloat, adblock, optional PIN/MAC).

## What persists vs. what needs a tap

**Permanent across reboots:** Home ownership, debloat/disabled
packages, hosts blocklist, MAC address (written to `idme`
provisioning), PIN, all settings and layout.

**Dies at reboot (by design):** the root daemon. One tap on
Settings → Root access brings it back (~40s). Everything still works
without it — root ops just fall back to a fresh exploit run each time.

## Uninstall

Settings → Own the Home button → **Release home** first (re-enables
Amazon's launcher + clears the HOME pin), then
`adb uninstall dev.lavastick`. To also restore the original hosts file:
`/sdcard/lavastick-backups/hosts.orig` is kept for exactly that —
the Ad blocking row's "Turn off" restores it automatically.

## Safety notes

- GhostLock (CVE-2026-43499): each fresh run carries a ~2% kernel-panic
  chance → spontaneous reboot. Bounded and recoverable; the root daemon
  exists precisely to make fresh runs rare.
- MAC changes write `idme` provisioning — they stick through factory
  resets of the OS partition, but "Restore original" puts the factory
  MAC back anytime.
- The PIN lock gates LavaStick's own screens. Forgotten PIN:
  `adb shell pm clear dev.lavastick` (wipes layout/settings too).
