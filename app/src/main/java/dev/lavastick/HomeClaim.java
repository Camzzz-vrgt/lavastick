package dev.lavastick;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Owns the HOME intent: disables Amazon's launcher package, clears the
 * user_setup_complete flag that makes Fire OS refuse to start HOME
 * activities, then pins LavaStick as the always-preferred HOME activity
 * (the thing the "Always" button in the picker never actually writes).
 * Needs root (GhostLock). Fully reversible via release().
 */
public final class HomeClaim {

    private static final String AMAZON_LAUNCHER = "com.amazon.tv.launcher";

    private HomeClaim() {}

    /** Returns null on success, error string otherwise. */
    public static String claim(Context c) {
        if (!MacSpoof.hasExploit(c)) return "root needed — install root kit first";
        String cmd = "pm disable-user --user 0 " + AMAZON_LAUNCHER + "; "
                + "pm disable com.amazon.avod/.client.activity.FireTvHomeScreenActivity; "
                + "settings put secure user_setup_complete 1";
        String dex = dexPath(c);
        if (dex != null)
            cmd += "; CLASSPATH=" + dex + " app_process /system/bin SetHome";
        if (!RootOps.ok(c, cmd)) return "root command failed";
        return isCurrentHome(c) ? null : "claimed — restart if Home still lands elsewhere";
    }

    /** Bundled preferred-activity writer; extracts on first use. */
    private static String dexPath(Context c) {
        File out = new File(c.getFilesDir(), "sethome.dex");
        if (out.exists()) return out.getAbsolutePath();
        try {
            InputStream in = c.getAssets().open("sethome.dex");
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.close(); in.close();
            return out.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    public static String release(Context c) {
        if (!MacSpoof.hasExploit(c)) return "root needed — install root kit first";
        if (!RootOps.ok(c, "pm enable " + AMAZON_LAUNCHER + "; "
                + "pm enable com.amazon.avod/.client.activity.FireTvHomeScreenActivity")) {
            return "root command failed";
        }
        try {
            c.getPackageManager()
                    .clearPackagePreferredActivities(c.getPackageName());
        } catch (Throwable ignored) { }
        return null;
    }

    public static boolean isCurrentHome(Context c) {
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = c.getPackageManager()
                .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null
                && c.getPackageName().equals(ri.activityInfo.packageName);
    }
}
