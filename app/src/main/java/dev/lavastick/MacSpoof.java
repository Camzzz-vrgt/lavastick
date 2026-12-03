package dev.lavastick;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.util.Random;

/**
 * Wi-Fi MAC change: random, restore original, custom.
 *
 * The driver reads its MAC from `idme mac_addr` (device provisioning) once
 * per boot. Writing it is instant, touches no live Wi-Fi state, survives
 * every reboot, and — crucially — is how Amazon's own factory MAC got
 * there, so the whole stack treats the result as native.
 *
 * Hard rule discovered empirically: the Fire remote talks to the stick over
 * Wi-Fi Direct, and the driver derives the P2P interface MAC by setting the
 * locally-administered bit on the wlan0 MAC. If the base MAC already has
 * that bit set (02:, 5a:, …) the derived P2P MAC collides, group creation
 * fails, and the entire Wi-Fi stack crash-loops ("Wi-Fi off"). Only
 * globally-administered addresses (first byte with bits 0x03 clear) are
 * accepted here — e.g. fc:49:2d:… keeps the factory OUI and works.
 *
 * Root comes from GhostLock (CVE-2026-43499): each op runs gl_exploit -c,
 * which escalates that one process to uid 0 + permissive SELinux (~40s,
 * ~2% kernel-panic lottery). The planted /system/xbin/lavasu is a plain
 * sh copy — mksh drops euid, so it never yields root; every op costs one
 * exploit run. idme itself needs uid 0 (/dev/block/mmcblk0boot1).
 */
public final class MacSpoof {

    private static final String KEY_DESIRED_MAC = "desired_mac";
    private static final String KEY_ORIGINAL_MAC = "original_mac";
    private static final String SYSFS_MAC = "/sys/class/net/wlan0/address";

    /** This unit's factory MAC — fallback if the saved original is unusable. */
    private static final String FACTORY_MAC = "fc:49:2d:48:14:f9";

    /* Boot-proven MAC forms on this hardware: factory OUI fc:49:2d:…
     * and fully random foreign OUIs (70:9c:da:… booted clean — P2P
     * derived main|0x02 as designed). The only requirement is a first
     * byte with bits 0x03 clear: globally administered unicast. */

    private MacSpoof() {}

    /* ---------- root plumbing ---------- */

    private static File exploit(Context c) { return new File(c.getFilesDir(), "gl_exploit"); }

    /** Exploit binary present (bundled asset extracted on first use). */
    public static boolean hasExploit(Context c) {
        if (exploit(c).exists()) return true;
        try {
            InputStream in = c.getAssets().open("gl_exploit");
            File out = exploit(c);
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.close(); in.close();
            out.setExecutable(true, false);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Root ops are possible: a live setuid helper, a running root daemon,
     * or the exploit binary as a last resort (costs one run per op).
     */
    public static boolean isRootAvailable(Context c) {
        return RootOps.hasSystemSu() || RootOps.daemonAlive(c) || hasExploit(c);
    }

    /** True when the per-boot root daemon is live — ops are instant+safe. */
    public static boolean rootEnabled(Context c) {
        return RootOps.hasSystemSu() || RootOps.daemonAlive(c);
    }

    /**
     * One exploit run that spawns the persistent root daemon for this boot.
     * Afterwards every op (MAC, debloat, cleanup, home) is instant with no
     * further exploit runs. ~40s, small chance of a kernel-panic reboot.
     */
    public static String enableRoot(Context c) {
        if (!hasExploit(c)) return "root kit not installed";
        return RootOps.enableDaemon(c);
    }

    /* ---------- MAC state ---------- */

    public static String currentMac() {
        try {
            BufferedReader r = new BufferedReader(new FileReader(new File(SYSFS_MAC)));
            String mac = r.readLine();
            r.close();
            return mac != null ? mac.trim().toLowerCase() : "unknown";
        } catch (Exception e) {
            return "unknown";
        }
    }

    /** The saved factory MAC; falls back to the known-good value for this unit. */
    public static String originalMac(Context c) {
        SharedPreferences sp = Prefs.get(c);
        String saved = sp.getString(KEY_ORIGINAL_MAC, null);
        if (isOuiSafeMac(saved)) return saved;
        String live = currentMac();
        saved = isOuiSafeMac(live) && !live.equalsIgnoreCase(desiredMac(c))
                ? live : FACTORY_MAC;
        sp.edit().putString(KEY_ORIGINAL_MAC, saved).apply();
        return saved;
    }

    /** The MAC waiting to go live at next boot, or null when on original. */
    public static String desiredMac(Context c) {
        return Prefs.get(c).getString(KEY_DESIRED_MAC, null);
    }

    public static boolean isSpoofed(Context c) {
        String desired = desiredMac(c);
        return desired != null && desired.equalsIgnoreCase(currentMac());
    }

    /** Fully random MAC — random OUI + serial. First byte is drawn from
     *  the 64 values with bits 0x03 clear (0x00/04/…/FC): unicast +
     *  globally administered, the only form this driver tolerates. */
    public static String randomMac() {
        Random r = new Random();
        return String.format("%02x:%02x:%02x:%02x:%02x:%02x",
                r.nextInt(64) * 4, r.nextInt(256), r.nextInt(256),
                r.nextInt(256), r.nextInt(256), r.nextInt(256));
    }

    public static boolean isValidMac(String mac) {
        return mac != null && mac.matches("([0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}");
    }

    /**
     * Unicast + globally administered — the only form this driver/remote
     * pair tolerates. Locally-administered bases (bit 0x02 set) make the
     * derived Wi-Fi Direct MAC collide and crash-loop the stack.
     */
    public static boolean isOuiSafeMac(String mac) {
        if (!isValidMac(mac)) return false;
        return (Integer.parseInt(mac.substring(0, 2), 16) & 0x03) == 0;
    }

    /* ---------- apply ---------- */

    private static void saveLog(Context c, String out) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(new File(c.getFilesDir(), "last_mac.log"));
            w.write(out != null ? out : "null output\n");
            w.close();
        } catch (Exception ignored) {}
    }

    /**
     * Write the MAC to provisioning (idme). Live Wi-Fi is untouched — the
     * address goes live at next boot and persists from then on. Returns
     * null on success, an error string otherwise.
     */
    private static String setMac(Context c, String mac) {
        String hex = mac.replace(":", "").toUpperCase();
        String out = RootOps.exec(c,
                "idme mac_addr " + hex + "; idme print mac_addr; sync; echo RC:$?");
        saveLog(c, out);
        if (out == null) return "no root available — enable root first";
        if (!out.toUpperCase().contains(hex))
            return "idme write did not stick (log saved)";
        return null;
    }

    /** Save a new MAC into provisioning. Returns null on success. */
    public static String apply(Context c, String mac) {
        if (!isValidMac(mac)) return "Invalid MAC format";
        if (!isOuiSafeMac(mac))
            return "That MAC family breaks the Fire remote — the first byte "
                    + "must be an even value like fc/d8/44 (keeps Wi-Fi "
                    + "Direct working).";
        originalMac(c);
        String err = setMac(c, mac);
        if (err != null) return err;
        Prefs.get(c).edit().putString(KEY_DESIRED_MAC, mac.toLowerCase()).apply();
        return null;
    }

    public static String restoreOriginal(Context c) {
        String err = setMac(c, originalMac(c));
        if (err != null) return err;
        Prefs.get(c).edit().remove(KEY_DESIRED_MAC).apply();
        return null;
    }
}
