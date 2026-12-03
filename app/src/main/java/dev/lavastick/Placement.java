package dev.lavastick;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Where each app lives: favorites row, a folder, or hidden. Seeded from the user's Wolf layout. */
public final class Placement {

    public static final String FAV = "fav";
    public static final String HIDDEN = "hidden";

    /** Stable folder keys — display names and order live in prefs. */
    public static final String[] FOLDERS = {"Games", "App Stores", "Tools"};

    private static final String KEY_FORDER = "forder";
    private static final String KEY_FNAME = "fname:";

    /** Folder keys in display order. */
    public static List<String> folders(Context c) {
        String saved = Prefs.get(c).getString(KEY_FORDER, null);
        List<String> out = new ArrayList<>();
        if (saved != null) {
            for (String s : saved.split(",")) if (!s.isEmpty()) out.add(s);
        }
        for (String f : FOLDERS) if (!out.contains(f)) out.add(f);
        return out;
    }

    /** Visible name for a folder key (user-renamable). */
    public static String folderName(Context c, String key) {
        return Prefs.get(c).getString(KEY_FNAME + key, key);
    }

    public static void setFolderName(Context c, String key, String name) {
        Prefs.get(c).edit().putString(KEY_FNAME + key,
                name == null || name.trim().isEmpty() ? key : name.trim()).apply();
        Prefs.bumpLayoutVersion(c);
    }

    /** Move a folder one step left (-1) or right (+1) in the row. */
    public static void moveFolder(Context c, String key, int dir) {
        List<String> order = folders(c);
        int i = order.indexOf(key);
        int j = i + dir;
        if (i < 0 || j < 0 || j >= order.size()) return;
        Collections.swap(order, i, j);
        StringBuilder sb = new StringBuilder();
        for (String f : order) { if (sb.length() > 0) sb.append(','); sb.append(f); }
        Prefs.get(c).edit().putString(KEY_FORDER, sb.toString()).apply();
        Prefs.bumpLayoutVersion(c);
    }

    private static final List<String> SEED = Arrays.asList(
            "com.disney.disneyplus", "com.netflix.ninja", "com.amazon.firebat",
            "com.hulu.plus", "com.amazon.firetv.youtube", "com.hbo.hbonow",
            "com.spotify.tv.android", "org.jellyfin.androidtv");

    private static final Map<String, String> DEFAULTS = new HashMap<>();

    static {
        for (String p : SEED) DEFAULTS.put(p, FAV);
        put("Games", "com.amazon.gamehub", "com.disney.disneycrossyroad_ama",
                "com.FDGEntertainment.RedBall4.amazon", "com.color.stack.ball",
                "com.fingersoft.hillclimbracing", "com.dotgears.flapfire",
                "com.renderedideas.lilyrun3d", "com.geniusapps.rolling.balls.rush.sky.run",
                "com.fgol.HungrySharkEvolution", "au.com.oddgames.monstertruckdestruction");
        put("App Stores", "com.amazon.venezia", "com.aurora.store", "com.apktime.apktime");
        put("Tools", "com.file.manager.explorer.fire.tabs.tv", "com.esaba.downloader",
                "com.yablio.sendfilestotv", "com.android.providers.downloads.ui",
                "com.amazon.cloud9", "com.amazon.ssm", "com.amazon.tv.launcher",
                "com.wolf.firelauncher");
        put(HIDDEN, "com.amazon.alexashopping", "com.amazon.avod", "com.amazon.tahoe",
                "com.amazon.shoptv.firetv.client", "com.amazon.bueller.music",
                "com.amazon.bueller.photos", "com.amazon.minitv.android.app",
                "eu.chainfire.tv.sideloadlauncher", "com.amazon.ftv.profilepicker",
                "com.imdb.livingroom.firetv", "com.amazon.imdb.tv.android.app",
                "com.amazon.ftv.screensaver", "com.amazon.hedwig", "org.pbskids.video",
                "com.baronkiko.launcherhijack");
    }

    private static void put(String place, String... pkgs) {
        for (String p : pkgs) DEFAULTS.put(p, place);
    }

    private Placement() {}

    public static String of(Context c, String pkg) {
        if (Prefs.hiddenApps(c).contains(pkg)) return HIDDEN;
        String v = Prefs.get(c).getString("place:" + pkg, null);
        if (v != null) return "More".equals(v) ? "Tools" : v;
        String d = DEFAULTS.get(pkg);
        String place = d != null ? d : "Tools";
        // the More folder was removed — anything legacy-placed there lands
        // in Tools instead so it stays reachable
        return "More".equals(place) ? "Tools" : place;
    }

    public static void set(Context c, String pkg, String place) {
        Set<String> h = new HashSet<>(Prefs.hiddenApps(c));
        if (HIDDEN.equals(place)) h.add(pkg); else h.remove(pkg);
        Prefs.setHiddenApps(c, h);
        Prefs.get(c).edit().putString("place:" + pkg, place).apply();
        Prefs.bumpLayoutVersion(c);
    }

    public static int count(Context c, String pkg) {
        return Prefs.get(c).getInt("count:" + pkg, 0);
    }

    public static long lastUsed(Context c, String pkg) {
        return Prefs.get(c).getLong("last:" + pkg, 0);
    }

    public static void bump(Context c, String pkg) {
        Prefs.get(c).edit()
                .putInt("count:" + pkg, count(c, pkg) + 1)
                .putLong("last:" + pkg, System.currentTimeMillis())
                .apply();
    }

    /** Most recently launched apps (non-hidden), newest first, capped at n. */
    public static List<AppEntry> recent(final Context c, Collection<AppEntry> all, int n) {
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry e : all) {
            if (!HIDDEN.equals(of(c, e.packageName)) && lastUsed(c, e.packageName) > 0)
                out.add(e);
        }
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                long d = lastUsed(c, b.packageName) - lastUsed(c, a.packageName);
                return d > 0 ? 1 : d < 0 ? -1 : 0;
            }
        });
        return out.subList(0, Math.min(n, out.size()));
    }

    public static List<AppEntry> in(final Context c, Collection<AppEntry> all, String place) {
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry e : all) if (place.equals(of(c, e.packageName))) out.add(e);
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                int d = count(c, b.packageName) - count(c, a.packageName);
                if (d != 0) return d;
                d = seed(a.packageName) - seed(b.packageName);
                return d != 0 ? d : a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    private static int seed(String pkg) {
        int i = SEED.indexOf(pkg);
        return i < 0 ? Integer.MAX_VALUE / 2 : i;
    }
}
