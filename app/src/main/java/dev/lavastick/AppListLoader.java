package dev.lavastick;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Launchable apps with icon, TV banner and a tint colour. Cached until packages change. */
public final class AppListLoader {

    private static List<AppEntry> cache;

    private AppListLoader() {}

    public static synchronized void invalidate() { cache = null; }

    public static synchronized List<AppEntry> loadAll(Context context) {
        if (cache != null) return cache;
        PackageManager pm = context.getPackageManager();
        Map<String, AppEntry> apps = new LinkedHashMap<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) add(context, pm, apps, ri);
        }
        List<AppEntry> out = new ArrayList<>(apps.values());
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        cache = out;
        return out;
    }

    private static void add(Context c, PackageManager pm, Map<String, AppEntry> apps, ResolveInfo ri) {
        String pkg = ri.activityInfo.packageName;
        if (apps.containsKey(pkg) || pkg.equals(c.getPackageName())) return;
        Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
        if (launch == null) return;
        AppEntry e = new AppEntry(ri.loadLabel(pm).toString(), pkg, launch);
        e.info = ri.activityInfo;
        apps.put(pkg, e);
    }

    /** Icon only, downscaled. Cheap enough for folder previews. */
    public static void ensureIcon(Context c, AppEntry e) {
        if (e.icon != null) return;
        Drawable d = e.info.loadIcon(c.getPackageManager());
        e.icon = shrink(c, d, 96, 96, Bitmap.Config.ARGB_8888);
        e.tint = tintOf(e.icon);
    }

    /** Banner + icon, loaded lazily only for cards actually on screen. */
    public static void ensureVisuals(Context c, AppEntry e) {
        ensureIcon(c, e);
        if (e.bannerLoaded) return;
        e.bannerLoaded = true;
        PackageManager pm = c.getPackageManager();
        Drawable b = null;
        try {
            b = e.info.loadBanner(pm);
            if (b == null) b = e.info.applicationInfo.loadBanner(pm);
        } catch (Throwable ignored) { }
        if (b != null) e.banner = shrink(c, b, 320, 180, Bitmap.Config.RGB_565);
    }

    private static Drawable shrink(Context c, Drawable d, int w, int h, Bitmap.Config cfg) {
        try {
            Bitmap bm = Bitmap.createBitmap(w, h, cfg);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, w, h);
            d.draw(cv);
            return new android.graphics.drawable.BitmapDrawable(c.getResources(), bm);
        } catch (Throwable t) {
            return d;
        }
    }

    /** Average icon colour, darkened — used behind apps that ship no TV banner. */
    private static int tintOf(Drawable d) {
        try {
            Bitmap b = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            d.setBounds(0, 0, 8, 8);
            d.draw(cv);
            long r = 0, g = 0, bl = 0, n = 0;
            for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) {
                int p = b.getPixel(x, y);
                if (Color.alpha(p) < 128) continue;
                r += Color.red(p); g += Color.green(p); bl += Color.blue(p); n++;
            }
            b.recycle();
            if (n == 0) return 0xFF22222C;
            return Color.rgb((int) (r / n * 0.45), (int) (g / n * 0.45), (int) (bl / n * 0.45));
        } catch (Throwable t) {
            return 0xFF22222C;
        }
    }
}
