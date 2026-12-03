# LavaStick — Research Report
**Date:** 2026-11-08
**Goal:** Replace the Amazon Fire TV UI with our own simple, clean, ad-free TV interface, on a Fire TV Stick the user already owns. Keep the ability to add our own apps (sideload).

## 0. OUR DEVICE — Fire TV Stick 2nd Gen (`tank`, AFTT, Fire OS 5.2.9.5, ~6GB free)

Confirmed 2026-11-08 by user. Facts that shape the plan:

- **Fire OS 5 = Android 5.1.1 (API 22).** Lollipop-era. Our app must support `minSdk 22`.
- **Hardware is weak:** MTK8127-class quad Cortex-A7 (32-bit), 1 GB RAM, 1080p only. Launcher must be LEAN — classic Android Views will beat Compose/Flutter here. (Actually a blessing: "simple and clean" is exactly what a low-spec device forces.)
- **EOL device.** Last real update March 2023; AFTVnews EOL table says Fire OS 5 devices are done being updated. Amazon will likely never patch/revert anything we do — the reversion risk drops to ~zero (the app-blacklist is server-delivered though).
- **⚠ KEY LIMITATION found** (Gathin23/cleanyourtv discussion #2656 — someone tested THIS exact build): on 5.2.9.5 the ADB **shell user cannot change package states at all** — `pm disable-user` → SecurityException, `pm hide` → no-op. So **ADB debloat is dead on this firmware.** Cleanup instead = in-settings privacy toggles + DNS-level blocking + our launcher replacing what you see.
- **Sideloading works** (Apps from Unknown Sources) — our launcher installs fine.
- **Home-button redirect:** modern tools don't support FO5 (Home on Fire: FO6-), but the OLD accessibility-redirect lineage lives here: LauncherHijack → **FTVLaunchX (explicitly tested on tank)** → we bake the same trick into LavaStick (accessibility service sees `com.amazon.tv.launcher` go foreground → launch our activity on top). Amazon home may flash ~250ms. Amazon's launcher package name can't be disabled anyway — redirect is the only option, and it's the right one.
- **pm-disable not working means Amazon home CANNOT be removed/hidden** — it just gets covered. This is fine.
- **What still might work via ADB** (test on device): `settings put` globals (ad-tracking opt-outs etc.), `pm uninstall --user 0` (probably also refused), `dumpsys`/`screencap` for verification, `am` starts.
- **Bootloader unlock exists** (amonet/tank, manufactured-before-Dec-2019, open + short CLK) but user chose easy+safe → skipped; noted for completeness.

### Storage (user has ~1.25 GB free, USB thumb drives available)

- tank's micro-USB port does **USB host** with an OTG **Y-cable** (power to stick, drive on the host leg). FAT32 drives mount under `/storage/usb*` for media/APK source out of the box.
- **Adoptable-storage trick:** `adb shell sm set-force-adoptable true` → `sm partition disk:X,Y private` formats USB as ext4 internal storage → `pm move-package <pkg> <UUID>` moves whole apps onto USB. Works on mantis/needle (FO6) *without root* (documented XDA). **Unknown on tank/5.2.9.5** — `sm` is a different service than `pm` so it may not be locked; test in Phase 0. If it works: near-unlimited app space, user's thumb drives become the app store.
- Caveats: no GUI for eject/migrate (adb only); OTA updates of moved apps can fail; don't pull the drive while apps live on it; drive is encrypted to the stick once private.
- Space freeing without pm rights: Settings → Applications → Manage Installed Applications → clear cache/data, uninstall updates where offered, remove unwanted user apps; delete leftover APKs in `/sdcard/Download` etc. via `adb shell rm`.
- OTG Y-cable is a ~$5-10 purchase; user has the drives already.

---

## TL;DR

- **Yes, this is doable** — Fire OS is Android. The practical route for most sticks: **custom launcher APK (ours) + ADB debloat + home-button redirect**. No root needed, fully reversible.
- **"Scrap ALL existing shit"** (replace Fire OS itself / custom ROM) is only possible on specific models with bootloader-unlock exploits. If the user's stick isn't on the unlockable list, Plan B still gets ~90% of the experience.
- **Vega OS is the enemy.** Every NEW Fire TV Stick (4K Select 2025, 3rd-gen 4K 2026, 2nd-gen HD 2026) runs Amazon's non-Android Vega OS — **no sideloading at all, no custom launcher, dead end.** Must verify the user's stick is a Fire OS (Android) model.
- **Big 2026 development:** the karat/mantra family (Fire TV Stick 4K 2nd gen 2023, 4K Max 2nd gen 2023, 4K Plus 2025) got a **full bootloader unlock + TWRP in Aug 2026** via GhostLock temp root → amonet. Even an experimental LineageOS 20 exists. High brick risk, but it's the real "wipe Amazon entirely" path.

---

## 1. Which stick do you have? (this decides EVERYTHING)

Check on the stick: **Settings → My Fire TV → About → Device Model / Software Version**.

| Device | Codename / Model # | OS | Sideload? | Bootloader unlock? |
|---|---|---|---|---|
| Fire TV Stick 4K (1st gen, 2018) | `mantis` AFTMM | Fire OS 6 (Android 7.1) | Yes | **Yes** — kamakiri, needs opening + shorting a pin |
| **Fire TV Stick 2 (2016–19) ← OURS** | `tank` AFTT | Fire OS 5.2.9.5 (EOL, Android 5.1) | Yes | amonet exists (needs disassembly + shorting) — skipping |
| Fire TV Stick 3 / Lite (2020) | `sheldon`/`sheldonp` | Fire OS 7 (Android 9) | Yes | **Yes** — kamakiri (needs OLD firmware, mtk-su temp root) |
| Fire TV Stick 4K Max (1st gen, 2021) | `kara` | Fire OS 7 | Yes | **NO unlock** — debloat + launcher only |
| Fire TV Cube 2 (2019) | `raven` | Fire OS 7 | Yes | Temp exploit (non-persistent, re-run each boot) |
| Fire TV Cube 3 (2022) | `gazelle` AFTGAZL | Fire OS 7 | Yes | Temp root (Mali GPU CVEs, fw ≤ PS7652) + BL unlock guide, firmware-gated |
| **Fire TV Stick 4K (2nd gen, 2023)** | `mantra` AFTKM | Fire OS 8 (Android 11) | Yes | **Yes — NEW Aug 2026** (amonet-karat) |
| **Fire TV Stick 4K Max (2nd gen, 2023)** | `karat` AFTKRT | Fire OS 8 | Yes | **Yes — NEW Aug 2026** |
| **Fire TV Stick 4K Plus (2025)** | `mantra_plus` AFTMA08C15 | Fire OS 8 | Yes | **Yes — NEW Aug 2026** |
| Fire TV Stick HD (1st gen, 2024) | Fire OS | Yes | No known unlock — launcher route only |
| ⛔ Fire TV Stick 4K Select (2025) | — | **Vega OS** | **NO** | No |
| ⛔ Fire TV Stick HD (2nd gen, 2026) | — | **Vega OS** | **NO** | No |
| ⛔ Fire TV Stick 4K (3rd gen, 2026) | — | **Vega OS** | **NO** | No |

**Identification tricks:** Vega check — Settings → About → software version starting with "1" or "2" = Vega. 3rd-gen 4K (Vega) has "4K" printed next to the HDMI plug + white box. 4K Select = "Select" in the name.

---

## 2. The routes

### Route A — Software-only (works on ALL Fire OS sticks, no root, reversible)

This is where LavaStick starts regardless. Layers:

1. **LavaStick launcher APK** — our own home-screen app. Installs like any sideloaded app.
2. **Home-button redirect** — Amazon removed the ability to set a default home app; Launcher Manager was blacklisted; the Sept-2025 system-user exploit was patched Oct 2025 (FireOS7 ≥PS7706 / FireOS8 ≥RS8153). **Current working method = [Home on Fire](https://github.com/toolicious/homeonfire)** — an accessibility service that watches for Amazon's home activity going foreground and launches your target over it.
   - Fire OS 8: instant, invisible (~250ms Amazon flash at most).
   - Fire OS 7: works but Android holds the launch up to ~5s (app-switch lock); it covers the delay with a loading animation; remappable spare buttons skip it.
   - Fire OS 6 (mantis): not supported — needs Launcher Manager Mini v2 or the unlocked-ROM route anyway.
   - **Design note:** nothing stops us baking this accessibility-service redirect INTO the LavaStick app itself (it's small, GPL-3.0 — license compatible if we also go GPL, or reimplement the idea). One APK = launcher + home hijack + boot autostart.
3. **Debloat** — `adb shell pm disable-user --user 0 <pkg>` turns off Amazon telemetry/ads/preinstalled junk without uninstalling. Well-documented package lists exist:
   - github.com/ivantrj/firetv-glass-launcher (launcher + debloat + restore scripts)
   - github.com/WB2024/firestrip (package DB with SAFE/RISKY/TELEMETRY/NEVER_TOUCH tiers)
   - github.com/roy9611/firetv-safe-debloat, debloattv.com lists
   - Settings-level kills: `amazon:device_metrics_opt_in=0`, `limit_ad_tracking=1`, `amazon:interest_based_ads=0`, `amazon:sidewalk_enabled=0`, `usage_stats=0`, private DNS (AdGuard) on Fire OS 7+.
   - ~8 packages are protected (can't disable without root): crash/log managers, `device.metrics`, core OTA service.
4. **OTA block** — so Amazon can't undo it:
   - ADB: `pm disable com.amazon.device.software.ota` (+ `.override`, `com.amazon.sneakpeek`, `com.amazon.client.metrics`) — needs system-user perms on new firmware; on older firmware `disable-user` works; verify after reboot, `sync` before rebooting.
   - Router/DNS belt-and-suspenders: block `softwareupdates.amazon.com`, `updates.amazon.com`, `amzdigitaldownloads.edgesuite.net`, `amzdigital-a.akamaihd.net`, `d1s31zyz7dcc2d.cloudfront.net`, `prod.ota-cloudfront.net` (Pi-hole/AdGuard/router URL filter).
5. **Ad/telemetry DNS blocking** — Pi-hole lists exist (Perflyst/PiHoleBlocklist AmazonFireTV.txt): `device-messaging-na`, `fls-*`, `mads-*`, `aax-*.amazon-adsystem.com`, `mobileanalytics.*.amazonaws.com`. Careful: blocking `mas-ext.amazon.com` / `amazonadsi-a.akamaihd.net` breaks app installs.

**What you still can't remove without root:** Amazon home stays installed as OS-level home (it's just never seen); some protected telemetry; Amazon's remote app-blacklist mechanism; Alexa/Amazon services. First-boot still requires an Amazon account.

### Route B — Bootloader unlock (true "wipe it all") — karat/mantra, NEW Aug 2026

Chain: **GhostLock** (kernel LPE, CVE-2026-43499 → temp root shell, non-persistent) → **amonet-karat** (persistent BL unlock, replaces recovery with TWRP, hacked fastboot). Works on Fire OS 8.1.4.5–8.1.8.2 per GhostLock's table.
- After unlock: Magisk root, debloat to the metal, post-OTA script (rooted ADB, local ADB restore, OTA block), flash whatever.
- **Experimental LineageOS 20 (Android TV 13) for karat exists** — github.com/jrobdog/lineage-karat. Booted on ONE dev device; research release, ARM32 userspace quirks, not a daily driver yet. On an unlocked stick, vanilla-Android LineageOS = literally zero Amazon UI.
- **Risk: high.** XDA OP says permanent-brick risk; needs USB cable to PC; serial# and firmware gates apply.

### Route B′ — Older unlockable sticks

- **mantis** (4K 1st gen 2018): kamakiri — open the stick, short DAT0/CLK to ground, Live-ISO from github.com/amonet-kamakiri/fireiso. Serials containing VM190+ may be unexploitable. LineageOS 18.1 builds exist.
- **sheldon/sheldonp** (Stick 3/Lite 2020): kamakiri, no disassembly needed, but requires OLD Fire OS (must not have updated past the mtk-su window). Unofficial LineageOS 18.1 (Android TV 11) — Netflix crash quirk, SELinux permissive.
- **tank** (Stick 2): ancient, amonet + shorting, LineageOS 5.1-era builds.
- **gazelle** (Cube 3): temp roots (gazelle_shrinker/gazelle_buf, Mali CVEs) on ≤PS7652 + BL unlock guide by Pro-me3us.
- **kara** (4K Max 1st gen): **nothing.** Community tried for years; locked tight.

### Route C — Different hardware (the honest alternative)

If the goal is "clean UI + own apps" and the stick turns out to be Vega or unlock-resistant:
- **Any Android TV / Google TV box** (Onn 4K, etc.) — default home app can just be SET, no exploits, sideloading native. LavaStick launcher installs like a normal app.
- This is worth keeping in mind: LavaStick-the-app is hardware-agnostic. The Fire-specific engineering is only the "become home" hack + debloat.

---

## 3. Building the LavaStick interface (the fun part)

**What a TV launcher actually is:** a normal Android APK whose activity has intent filters `HOME` + `DEFAULT` (+ `LEANBACK_LAUNCHER` so it appears in TV app lists), which enumerates other apps via `queryIntentActivities(LEANBACK_LAUNCHER)` and launches them. D-pad navigation, focus-based UI, no touchscreen assumptions, banner + icon assets, `singleTask`, `stateNotNeeded`.

**Stack options:**
- **Kotlin + Compose for TV (`androidx.tv:tv-material`, `tv-foundation`)** — official modern stack, min API 21 (covers Fire OS 6+… actually tv-material wants higher; check). Leanback lib is deprecated but works. → Best fit, smallest APK, native feel.
- **Flutter** — FLauncher and LtvLauncher are both Flutter; forking = fast start, bigger APK, heavier footprint on 1GB sticks.
- **React Native TVOS** — viable, same heaviness concern.

**Open-source launchers to study/fork:**
| Project | Lang | Notes |
|---|---|---|
| [FLauncher](https://gitlab.com/flauncher/flauncher) (orig) + [osrosal fork](https://github.com/osrosal/flauncher) | Flutter | Categories, reorder, wallpapers, grid/row, non-TV app support, nav sounds. GPL-3.0. Stale ~2023 but functional. |
| [LtvLauncher](https://github.com/LeanBitLab/LtvLauncher) | Flutter | FLauncher fork, actively maintained, minimal/OLED-friendly, 466★. GPL-3.0. **Best fork candidate.** |
| [Home on Fire](https://github.com/toolicious/homeonfire) | Kotlin(?) | The home-redirect accessibility service. GPL-3.0, tiny. Could merge into ours. |
| [firetv-glass-launcher](https://github.com/ivantrj/firetv-glass-launcher) | ? | Launcher + debloat/restore shell scripts — good reference for the setup pipeline. |
| Projectivy / Wolf Launcher / ChillHub | closed | Design references only. Projectivy is the community favorite. |
| product-noob/android-tv-launcher | Compose | Minimal Compose TV launcher w/ TMDB row — code reference. |

**Feature wishlist for LavaStick (draft):** flat grid of installed apps (that's it — no rows of sponsored content), custom wallpaper, hide/reorder apps, clock+date, one settings screen, "open Android settings" escape hatch, maybe folder/category tabs later. Everything else the user hates on Fire OS simply doesn't exist in our app — that's the point.

**Extras to consider later:** remote button remapping (Home on Fire supports custom key→app binds), USB-OTG storage for apps, Pi-hole on the network, HA/ADB control channel, replacing Amazon's screensaver.

---

## 4. Threat model / gotchas

1. **Amazon OTA updates are the reversion risk** — can re-enable disabled packages, patch exploits, blacklist apps. Mitigate: disable OTA + router domain block. Verify `pm list packages -d` after any update.
2. **Amazon's remote app blacklist** — since late 2025 Amazon blocks INSTALL + launch of apps it flags ("provides access to unlicensed content"). Aimed at piracy apps; a custom launcher is unlikely to be listed, but the mechanism exists and can't be removed without root. (System-user could disable it — patched now.)
3. **ADB debugging can silently reset across reboots** on some builds (esp. `adb_wifi_enabled` → 0). Helper: adb-keeper-style watchdog (WRITE_SECURE_SETTINGS) or fix via `persist.adb.tcp.port`/`service.adb.tcp.port` on rooted devices.
4. **`pm disable` state can fail to persist** — run `sync` after package changes before reboot; verify with `pm list packages -d`.
5. **Bootloop risk if you disable the wrong thing** — never disable `com.amazon.tv.settings` or system core; the XDA thread warns the `hidden_api_blacklist_exemptions` step must be done exactly right. Keep ADB access alive as the escape hatch; stock recovery (`adb reboot recovery` → factory reset) is the last resort.
6. **First boot needs an Amazon account** — unavoidable on Fire OS; also initial setup auto-updates (router-block OTA domains during setup to stay on exploitable firmware if going Route B).
7. **Vega OS has no route at all** — developer-mode sideloading requires registering the device to an Amazon dev account, pushes Vega-format apps only (React Native), no custom icons even. If that's what's on the TV, LavaStick-the-Fire-mod is dead; LavaStick-the-app could still ship for Android TV hardware.

---

## 5. Proposed plan — for OUR tank (easy & safe chosen)

- **Phase 0 — recon:** enable ADB on the stick; `adb connect`; dump `pm list packages`, build props, screen info; test whether `settings put` globals still work; confirm `pm` package-state changes are indeed refused on 5.2.9.5 (verify the cleanyourtv report ourselves). Router: block OTA domains (cheap insurance — device is EOL anyway).
- **Phase 1 — LavaStick v0 launcher:** Android Studio project targeting **minSdk 22**, lightweight **Views** UI (no Compose/Flutter — 1GB RAM): flat grid of installed apps, clock, wallpaper, hide/reorder. Sideload, launch manually from Apps list to see it on the real screen.
- **Phase 2 — make it HOME:** integrate the accessibility-redirect (FTVLaunchX/Home-on-Fire technique) INTO LavaStick + launch-on-boot. Home press → ~250ms Amazon flash → our UI. Escape hatch: a mapped key combo back to Amazon home, and everything reversible by uninstalling our APK / disabling the accessibility service.
- **Phase 3 — cleanup without pm rights:** privacy toggles (device usage data, app usage, interest-based ads), video autoplay off, AdGuard/Pi-hole DNS at router (no Private DNS on FO5), whatever `settings put` survives, in-app "open Android settings" shortcut.
- **Phase 4 — polish:** remote button remaps, wallpapers/themes, maybe a tiny companion "app store" screen listing APK URLs the user curates. Write-up + field note for the KB (nothing exists on Fire TV there — we'd be first).

**Verification oracle:** `adb exec-out screencap -p > shot.png` + `dumpsys activity recents`/`window` to prove our activity is foreground after Home press.

**Verification oracle for each phase:** screenshot via `adb exec-out screencap -p` + `adb shell dumpsys activity` to confirm our activity owns Home.

---

## 6. Sources

Exploits/unlocks:
- xdaforums.com/t/unlock-root-twrp-unbrick-fire-tv-stick-4k-2nd-gen-series-karat-mantra.4798951 — amonet-karat v1.3.0
- github.com/R0rt1z2/GhostLock — CVE-2026-43499 temp root, karat firmware table
- xdaforums.com/t/unlock-root-twrp-unbrick-fire-tv-stick-4k-mantis.3978459 — kamakiri/mantis
- xda-developers.com LineageOS 18.1 on sheldonp article
- github.com/jrobdog/lineage-karat — experimental LOS20 for karat
- github.com/Pro-me3us/raven-root + XDA gazelle temp-root threads (Pro-me3us), daivietpda guide
- xdaforums.com/t/system-user-fire-cube-stick-tv-tablet-ps7704-fireos7-rs8149-fireos8.4759215 — system-user exploit, PATCHED Oct 2025 (PS7706+/RS8153+)
- canirootit.com/devices/amazon-fire-tv-stick-4k-max-2nd-gen-karat
- blog.r0rt1z2.com/posts/dissecting-a-mantis — kamakiri internals

Launchers / home-button:
- github.com/toolicious/homeonfire — accessibility redirect, works 8.1.7.4–8.1.8.2 (May 2026); FO7 has ~5s lock delay; FO6 unsupported
- gitlab.com/flauncher/flauncher + github.com/osrosal/flauncher
- github.com/LeanBitLab/LtvLauncher
- github.com/ivantrj/firetv-glass-launcher, github.com/WB2024/firestrip, github.com/roy9611/firetv-safe-debloat, debloattv.com
- developer.android.com/training/tv (LEANBACK_LAUNCHER, Compose for TV), kitrank.dev TV-launcher guide
- koditips.com/best-launcher-for-firestick — OS-version compatibility table

Vega OS / Amazon enforcement:
- aftvnews.com/sideloading-is-truly-dead-on-the-fire-tv-stick-4k-select-with-vega-os
- aftvnews.com/these-are-the-fire-tvs-that-dont-support-sideloading-or-downloader-due-to-vega-os-replacing-fire-os — buy/avoid list
- arstechnica.com/gadgets/2026/04/amazon-wont-release-fire-sticks-that-support-sideloading-anymore
- arstechnica.com/gadgets/2026/06/exec-blames-malware-threat-for-amazon-blocking-sideloading-on-new-fire-sticks
- 9to5google.com/2026/01/31 — install-time app blocking
- aftvnews.com/new-fire-tv-exploit-once-again-allows-custom-launchers-... — Sept 2025 system-user exploit

OTA/DNS blocking:
- troypoint.com/block-amazon-fire-tv-updates — router URL list
- github.com/Perflyst/PiHoleBlocklist/blob/master/AmazonFireTV.txt
- github.com/ReverseTelnet/PiHoleBlockList amazon-firestick-updates.txt
- zer0byte.cc/firestick/block-updates — 3 methods

ADB quirks:
- github.com/surdy/adb-keeper — keeps wireless ADB alive across reboots
- xdaforums.com/t/adb-debugging-not-working-on-reboot.4524127 — `persist.adb.tcp.port`/`service.adb.tcp.port` fix (root)

**Not found / gaps:** no custom ROM for kara (no unlock exists — confirmed dead end); Home on Fire on Fire OS 6 unsupported; Vega OS has zero modding surface; whether tv-material min-API covers Fire OS 6 needs checking (worst case: Views/Leanback for FO6 build flavor).

## Home-button fix — verified working (tank, Fire OS 5.2.9.5)

Two separate bugs made the remote Home key appear dead:

1. **`Settings.Secure.user_setup_complete` was `null`** on this unit. With it unset, ActivityManager refuses to start HOME-intent activities and logs "Not starting activity because user setup is in progress" (seen in logcat via `FireTVKeyPolicyManager.handleHomeKey`). Fix: `settings put secure user_setup_complete 1` — works as plain adb shell (uid 2000), takes effect live (ActivityManager observes the key), persists across reboots.

2. **No preferred HOME activity** → every Home press raised the "Select a Home app" ResolverActivity. On this build the chooser's "ALWAYS" never writes the preference. Fix: reflection-based dex (`tools-src/SetHome.java`, bundled as `assets/sethome.dex`) run via `CLASSPATH=<dex> app_process /system/bin SetHome` calls `IPackageManager.addPreferredActivity(filter, match, set[], dev.lavastick/.HomeActivity, 0)` — works as shell uid 2000, no root needed for this specific call. Writes `mAlways=true` into `dumpsys package` Preferred Activities + `package-restrictions.xml` (persists).

HOME candidates on this unit: `dev.lavastick/.HomeActivity`, `com.wolf.firelauncher/.screens.launcher.LauncherActivity`, `com.amazon.tv.settings.v2/.system.FallbackHome` (the invisible third candidate that kept stealing resolution).

Also: remote Home goes through `com.amazon.policy.keypolicymanager.FireTVKeyPolicyManager` → broadcasts `amazon.intent.action.HOME_PRESSED` + HDMI-CEC onetouchplay, then launches the HOME intent. `firehomestarter` disabled does NOT block the remote key.

All of the above is wired into `HomeClaim.claim()` so the app's "Set as Home screen" row re-applies the full fix (it still needs GhostLock for the pm disables; the sethome dex runs under whatever uid RootOps yields).

## MAC spoofing — SOLVED (2026-11-10): `idme` provisioning write + clean reboot

The permanent mechanism, verified end-to-end three times on this unit:

- The `bcmdhd` driver takes its `wlan0` MAC from **`idme mac_addr`** (Amazon provisioning on `/dev/block/mmcblk0boot1`, offset 0x84), read by the bootloader/early-boot path. Write once as root: `idme mac_addr FC492D4814FE` → clean `reboot` → the driver registers the new address as its own factory value. Survives power cycles; no runtime hacks needed.
- **Hard constraint — the MAC must be globally administered** (first byte with bits `0x03` clear: `fc`, `d8`, `44`, …). The Fire remote talks over Wi-Fi Direct, and the driver derives the P2P interface MAC by setting the locally-administered bit on the wlan0 MAC. A base MAC that already has bit 0x02 set (`02:`, `5a:`…) makes the derived P2P MAC collide → `createGroup failed: System Busy` → the whole Wi-Fi stack crash-loops (this was the "Wi-Fi off"/"reverts after minutes" symptom all along — not a driver revert).
- `idme` writes verify via `idme print mac_addr` immediately, but only take effect on the **next clean reboot** — a crash-style reset can keep the previously-cached value. `sync` after writing is cheap insurance.
- Runtime `ip link`/`wl` MAC flips are retired code — they wedge the driver, and anything launched over adb dies mid-flip (adbd SIGKILLs its process group on disconnect).

## Root daemon — per-boot persistent root (`lavasvc`)

`gl_exploit -c <cmd>` runs any command as uid 0 — including spawning a background daemon. `RootOps.enableDaemon` writes `files/lavasvc/svc.sh` and starts it via one exploit run. The daemon polls `files/lavasvc/q.<id>` scripts, executes them as root, and atomically renames results to `r.<id>`; `beat` is refreshed each ~1s loop (liveness = mtime < 4s). Only LavaStick can write the queue (app-private dir, default 700 — do NOT chmod 777, that reopens it to other apps).

- `RootOps.exec` order: `lavasu` setuid (currently inert — mksh drops euid) → daemon (~1s/op) → fresh `gl_exploit -c` (~40s, ~2% panic).
- Settings → **Root access** row is the user-facing enable button; daemon dies at reboot, so it needs one tap per boot.
- `idme` writes via the daemon verified live: `uid=0(root)`, `idme print` readable.

## Verified device facts (2026-11-10)

- MAC `fc:49:2d:4f:f7:62` live + persistent across power cycles; factory `fc:49:2d:48:14:f9` preserved in app prefs.
- USB ADB works headless: `USB\VID_1949&PID_0222` serial `G070L82291572HAT`. If it sticks `offline`, replug the cable.
- `com.amazon.tv.settings.v2` is enabled — launch `…/.tv.device.DeviceActivity` (My Fire TV hub) or `…/.tv.network.NetworkActivity` (Wi-Fi) by explicit component. `android.settings.WIFI_SETTINGS` also resolves. The stock gear menu lived in `com.amazon.tv.launcher` (disabled).
- `pm uninstall` + `pm clear` on disabled Amazon packages work fine; freed ~1.7 GB (9 games ~1.6 GB, Amazon caches ~800 MB). `/data` was 4.7G→3.0G used.

## TV lock (PIN)

- 6-digit PIN, SHA-256("lava:"+pin) in `lavastick` prefs (`pin_hash`); `locked` boolean flag.
- **Arming**: `DimActivity.onCreate` sets `locked=true` when a PIN exists — the idle clock IS the lock trigger.
- **Gating**: `Lock.gate()` from `onResume` in Home/Settings/Folder/Debloat pushes `LockActivity` (REORDER_TO_FRONT, singleTop) over anything — covers Home key, folders, reboots (flag persists).
- `LockActivity` swallows Back; wrong PIN → clear + "try again"; correct → `locked=false` + finish.
- Reset path if PIN forgotten: `pm clear dev.lavastick` over USB (wipes prefs + PIN + layout).
- Scope: locks the launcher, not the OS — a directly-launched third-party app bypasses it.
