package dev.lavastick;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * System-wide ad & tracker blocking via /system/etc/hosts — the same
 * network-domain rules uBlock Origin ships in its default lists
 * (EasyList, EasyPrivacy, Peter Lowe's adserver list). Filter lists are
 * fetched on-device, domain rules extracted, and written as a hosts file
 * through the root daemon. Toggle + count persist in prefs.
 */
public final class AdBlock {

    private static final String KEY_ON = "adblock_on";
    private static final String KEY_COUNT = "adblock_count";

    // uBO's own CDN mirrors on github.io — identical list data to
    // easylist.to, but on certs this old Android can still validate
    // (easylist.to uses Let's Encrypt, dead on API 22).
    private static final String[] SOURCES = {
            "https://ublockorigin.github.io/uAssets/thirdparties/easylist.txt",
            "https://ublockorigin.github.io/uAssets/thirdparties/easyprivacy.txt",
            "https://ublockorigin.github.io/uAssets/filters/filters.txt",
            "https://pgl.yoyo.org/adservers/serverlist.php"
                    + "?hostformat=hosts&mimetype=plaintext",
    };

    private static final Pattern DOMAIN_RULE =
            Pattern.compile("^\\|\\|([a-zA-Z0-9.\\-*]+)\\^");
    private static final Pattern HOSTS_LINE =
            Pattern.compile("^(?:0\\.0\\.0\\.0|127\\.0\\.0\\.1)\\s+(\\S+)");
    private static final Pattern VALID_HOST =
            Pattern.compile("^[a-z0-9]([a-z0-9.-]*[a-z0-9])?$");

    private AdBlock() {}

    public static boolean enabled(Context c) {
        return Prefs.get(c).getBoolean(KEY_ON, false);
    }

    public static int count(Context c) {
        return Prefs.get(c).getInt(KEY_COUNT, 0);
    }

    /**
     * Fetch lists with the daemon's curl (-sk: this old Android's CA bundle
     * can't verify modern certs — list content is public, nothing secret
     * rides the connection), extract domains, install as /system/etc/hosts.
     * Runs on a background thread. Returns null on success or an error.
     */
    public static String apply(Context c) {
        File dir = c.getFilesDir();
        StringBuilder fetch = new StringBuilder("cd ")
                .append(dir.getAbsolutePath()).append("; rm -f list.*; ");
        for (int i = 0; i < SOURCES.length; i++) {
            fetch.append("curl -sk --max-time 45 -o list.").append(i)
                    .append(" '").append(SOURCES[i]).append("' & ");
        }
        fetch.append("wait; echo FETCH_DONE");
        String fr = RootOps.exec(c, fetch.toString());
        if (fr == null || !fr.contains("FETCH_DONE"))
            return "list download failed" + (fr != null ? ": " + fr : "");

        Set<String> domains = new HashSet<>();
        StringBuilder err = new StringBuilder();
        for (int i = 0; i < SOURCES.length; i++) {
            File f = new File(dir, "list." + i);
            if (!f.exists() || f.length() < 1000) {
                if (err.length() > 0) err.append("; ");
                err.append(SOURCES[i].substring(0, Math.min(45, SOURCES[i].length())));
                continue;
            }
            try {
                BufferedReader r = new BufferedReader(new FileReader(f), 65536);
                String line;
                while ((line = r.readLine()) != null) {
                    String d = null;
                    Matcher m = DOMAIN_RULE.matcher(line);
                    if (m.find()) {
                        // Only whole-domain rules: ||dom^ or ||dom^$opts.
                        // ||dom^*/path or ||dom^/path are path-scoped —
                        // hosts would over-block (googleapis.com, etc).
                        int e = m.end();
                        if (e >= line.length() || line.charAt(e) == '$')
                            d = m.group(1);
                    } else {
                        m = HOSTS_LINE.matcher(line);
                        if (m.find()) d = m.group(1);
                    }
                    if (d == null) continue;
                    d = d.toLowerCase();
                    if (d.indexOf('*') >= 0 || d.indexOf('_') >= 0
                            || "localhost".equals(d)) continue;
                    if (VALID_HOST.matcher(d).matches()) domains.add(d);
                }
                r.close();
            } catch (Exception ignored) { }
            f.delete();
        }
        if (domains.isEmpty()) return "no list content — " + err;

        List<String> sorted = new ArrayList<>(domains);
        Collections.sort(sorted);
        File out = new File(c.getFilesDir(), "hosts.block");
        try {
            FileWriter w = new FileWriter(out);
            w.write("# LavaStick blocklist — " + sorted.size() + " domains\n");
            w.write("127.0.0.1 localhost\n::1 localhost\n");
            for (String d : sorted) w.write("0.0.0.0 " + d + "\n");
            w.close();
        } catch (Exception e) {
            return "write failed: " + e.getMessage();
        }

        String res = RootOps.exec(c,
                "mkdir -p /sdcard/lavastick-backups; "
                        + "[ -f /sdcard/lavastick-backups/hosts.orig ] || "
                        + "cp /system/etc/hosts /sdcard/lavastick-backups/hosts.orig; "
                        + "mount -o remount,rw /system; "
                        + "cp " + out.getAbsolutePath() + " /system/etc/hosts; "
                        + "chmod 644 /system/etc/hosts; sync; "
                        + "mount -o remount,ro /system; "
                        + "echo INSTALLED");
        if (res == null || !res.contains("INSTALLED"))
            return "root install failed" + (res != null ? ": " + res : "");

        Prefs.get(c).edit()
                .putBoolean(KEY_ON, true)
                .putInt(KEY_COUNT, sorted.size())
                .apply();
        return err.length() > 0 ? "applied, but a list failed — " + err : null;
    }

    /** Restore the pre-blocklist hosts file. Null on success. */
    public static String remove(Context c) {
        String res = RootOps.exec(c,
                "mount -o remount,rw /system; "
                        + "if [ -f /sdcard/lavastick-backups/hosts.orig ]; then "
                        + "cp /sdcard/lavastick-backups/hosts.orig /system/etc/hosts; "
                        + "else echo '127.0.0.1 localhost' > /system/etc/hosts; fi; "
                        + "chmod 644 /system/etc/hosts; sync; "
                        + "mount -o remount,ro /system; echo DONE");
        if (res == null || !res.contains("DONE"))
            return "restore failed" + (res != null ? ": " : "");
        Prefs.get(c).edit().putBoolean(KEY_ON, false).apply();
        return null;
    }
}
