package dev.lavastick;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import java.security.MessageDigest;

/**
 * 6-digit TV lock. Arming: DimActivity sets the locked flag every time the
 * idle clock shows (only when a PIN is configured). Gating: every LavaStick
 * activity calls gate() from onResume, so a locked TV always lands back on
 * LockActivity — including across reboots (the flag persists).
 *
 * Scope note: this locks the launcher, not the OS — a third-party app
 * started directly bypasses it. On this debloated build every sane path
 * (Home, folders, settings, recents→Home) funnels through our activities.
 */
public final class Lock {

    private static final String KEY_PIN = "pin_hash";
    private static final String KEY_LOCKED = "locked";

    private Lock() {}

    public static boolean hasPin(Context c) {
        return Prefs.get(c).getString(KEY_PIN, null) != null;
    }

    public static void setPin(Context c, String pin) {
        Prefs.get(c).edit().putString(KEY_PIN, hash(pin)).apply();
    }

    public static void clearPin(Context c) {
        Prefs.get(c).edit().remove(KEY_PIN).remove(KEY_LOCKED).apply();
    }

    public static boolean checkPin(Context c, String pin) {
        String saved = Prefs.get(c).getString(KEY_PIN, null);
        return saved != null && saved.equals(hash(pin));
    }

    public static void lock(Context c) {
        Prefs.get(c).edit().putBoolean(KEY_LOCKED, true).apply();
    }

    public static void unlock(Context c) {
        Prefs.get(c).edit().putBoolean(KEY_LOCKED, false).apply();
    }

    public static boolean isLocked(Context c) {
        return Prefs.get(c).getBoolean(KEY_LOCKED, false);
    }

    /** Push the lock screen over whatever tried to resume while locked. */
    public static void gate(Activity a) {
        if (hasPin(a) && isLocked(a)) {
            a.startActivity(new Intent(a, LockActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        }
    }

    private static String hash(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(("lava:" + pin).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
