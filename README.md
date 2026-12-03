# LavaStick

A clean, ad-free replacement home launcher for the **Amazon Fire TV Stick
2nd gen** (`tank`, Fire OS 5.2.9.5 / Android 5.1.1). No stock Amazon UI,
no ads, no slop — your apps, your layout, pixel-art aesthetic.

![made with Devin](https://img.shields.io/badge/built%20with-Devin-orange)

## What it does

- **Custom home screen** — favorites row, folders you arrange, app tiles
  with real banners. Pixter-Display pixel font everywhere, LavaStick
  wordmark branding.
- **System-wide ad & tracker blocking** — uBlock Origin's filter lists
  (EasyList, EasyPrivacy, uBO filters, Peter Lowe) compiled into
  `/system/etc/hosts` (~95k domains). Works in every app.
- **Night light** — warm orange overlay system-wide with strength control
  (20–100%) and an on/off schedule, like the Windows feature.
- **TV lock** — 6-digit PIN lock screen that arms when the idle clock
  shows; lock tile on the home row.
- **Wi-Fi MAC randomization** — fully random globally-administered MACs
  written to device provisioning (`idme`), survives reboots. Restore
  original anytime. (In Developer options — proven stable, don't fix
  what isn't broken.)
- **Storage manager** — per-app app+data sizes, clear cache/data,
  uninstall.
- **Debloat tools** — toggle Amazon packages, clear Amazon caches.
- **Quick panel** — Menu-hold or play/pause: home, dim clock, lock,
  Wi-Fi settings, root status, restart.
- **Weather** — Open-Meteo, refreshes every 3 minutes, no API key.
- **Backup/restore** of the whole layout to JSON.

## How it works (the interesting part)

Fire OS 5.x has no official launcher replacement path, so:

- **Root** comes from the GhostLock exploit (`gl_exploit`, bundled in
  assets) run once per boot, which spawns a persistent root daemon
  (`lavasvc`) that survives app reinstalls via its own session.
- **Home-button ownership** disables Amazon's launcher components and
  pins LavaStick as the preferred HOME target (helper `sethome.dex`,
  also bundled).
- The MAC lives in `idme` provisioning; write + orderly reboot
  (`svc power reboot` — a raw `reboot` skips provisioning).

## Building

No Gradle needed — `build.sh` drives aapt2/javac/d8/zipalign/apksigner
directly against a local Android SDK (not included in this repo —
install cmdline-tools + platform android-22 + build-tools and point
`build.sh` at it).

```sh
bash build.sh   # produces out/lavastick.apk
```

## Installing

See `kit/` — it has the APK, the exploit, `install.sh` and a README
covering the full setup flow on a fresh stick (enable ADB → install →
root → claim home → debloat → adblock). Tested on the Fire TV Stick
2nd gen only; anything else is uncharted territory.

## Safety notes

- The root exploit has a small (~2%) chance of rebooting the stick once
  per enable. Nothing is lost; it comes straight back.
- MAC first bytes must end in 0/4/8/c — the locally-administered family
  crash-loops the Fire remote's Wi-Fi Direct stack. The app enforces this.
- Uninstall path: release home ownership in Developer options first, then
  uninstall normally.

## Credits

- GhostLock exploit — original researchers; binary redistributed as-is.
- Filter lists — uBlock Origin / EasyList / EasyPrivacy / Peter Lowe.
- Weather — Open-Meteo. Font — Pixter-Display. Logo — pixeled by hand.
