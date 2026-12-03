package dev.lavastick;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** SharedPreferences wrapper — one file, well-known keys. */
public final class Prefs {

    public static final String KEY_LAUNCH_ON_BOOT = "launch_on_boot";
    public static final String KEY_REDIRECT_ENABLED = "redirect_enabled";
    public static final String KEY_HIDDEN_APPS = "hidden_apps";
    public static final String KEY_ACCENT = "accent";
    public static final String KEY_LAYOUT_VERSION = "layout_version";

    private static final String FILE = "lavastick";

    private Prefs() {}

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean launchOnBoot(Context c) {
        return get(c).getBoolean(KEY_LAUNCH_ON_BOOT, true);
    }

    public static boolean redirectEnabled(Context c) {
        return get(c).getBoolean(KEY_REDIRECT_ENABLED, true);
    }

    public static int accent(Context c) {
        return get(c).getInt(KEY_ACCENT, 0xFFFF7A3D);
    }

    public static void bumpLayoutVersion(Context c) {
        get(c).edit().putInt(KEY_LAYOUT_VERSION,
                get(c).getInt(KEY_LAYOUT_VERSION, 0) + 1).apply();
    }

    public static Set<String> hiddenApps(Context c) {
        return get(c).getStringSet(KEY_HIDDEN_APPS, new HashSet<String>());
    }

    public static void setHiddenApps(Context c, Set<String> apps) {
        get(c).edit().putStringSet(KEY_HIDDEN_APPS, apps).apply();
    }
}
