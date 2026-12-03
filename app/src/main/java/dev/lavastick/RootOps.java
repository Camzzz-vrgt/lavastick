package dev.lavastick;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.util.Random;

/**
 * Root command execution, fastest path first:
 *
 *  1) /system/xbin/lavasu — a setuid helper (currently inert: a plain sh
 *     copy drops euid, so the probe fails and this path is skipped).
 *  2) Root daemon — a background sh loop spawned once per boot by one
 *     gl_exploit run (see enableDaemon). It polls the app's private
 *     lavasvc/ dir for q.<id> scripts and runs them as uid 0, writing
 *     r.<id>. ~1s per command, no exploit run, no panic lottery.
 *     Only LavaStick can write the queue (app-private dir).
 *  3) gl_exploit -c — the GhostLock binary itself: escalates one process
 *     to uid 0 + permissive SELinux. ~40s, ~2% kernel-panic chance.
 */
public final class RootOps {

    private static final String SU_PATH = "/system/xbin/lavasu";
    private static final String SVC_DIR = "lavasvc";

    private RootOps() {}

    private static Boolean suWorks;

    /** Re-probe lavasu after an exploit run flips SELinux permissive. */
    public static void resetSuProbe() { suWorks = null; }

    /** A setuid helper that actually yields uid 0 (a plain sh copy won't). */
    public static boolean hasSystemSu() {
        if (suWorks == null) {
            if (!new File(SU_PATH).canExecute()) { suWorks = false; }
            else {
                String out = run(new String[]{SU_PATH, "-c", "id -u"});
                suWorks = out != null && out.trim().startsWith("0");
            }
        }
        return suWorks;
    }

    private static String run(String[] argv) {
        try {
            final Process p = Runtime.getRuntime().exec(argv);
            Thread wd = new Thread(new Runnable() {
                @Override public void run() {
                    try { Thread.sleep(120000); } catch (InterruptedException e) { return; }
                    p.destroy();
                }
            });
            wd.setDaemon(true);
            wd.start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            p.waitFor();
            wd.interrupt();
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /* ---------- persistent root daemon ---------- */

    private static File svcDir(Context c) {
        return new File(c.getFilesDir(), SVC_DIR);
    }

    /** Daemon's heartbeat file is refreshed every ~1s while it lives. */
    public static boolean daemonAlive(Context c) {
        File beat = new File(svcDir(c), "beat");
        return beat.exists()
                && System.currentTimeMillis() - beat.lastModified() < 4000;
    }

    /**
     * The daemon loop, written into the app dir and started by one
     * gl_exploit run. Picks up q.<id> scripts, runs them, and renames the
     * result into place atomically so the app only ever sees complete
     * output.
     */
    private static final String SVC_SH =
            "#!/system/bin/sh\n"
          + "D=/data/data/dev.lavastick/files/lavasvc\n"
          + "mkdir -p $D; cd $D; umask 022; rm -f q.* r.* w.* beat\n"
          + "echo -17 > /proc/$$/oom_score_adj 2>/dev/null\n"
          + "while true; do\n"
          + "  for q in q.*; do\n"
          + "    [ -f \"$q\" ] || continue\n"
          + "    id=\"${q#q.}\"\n"
          + "    sh \"$q\" > \"w.$id\" 2>&1\n"
          + "    mv \"w.$id\" \"r.$id\"\n"
          + "    rm -f \"$q\"\n"
          + "  done\n"
          + "  echo x > beat\n"
          + "  sleep 1\n"
          + "done\n";

    /**
     * Spawn the daemon through one gl_exploit run (its -c child runs as
     * uid 0, so the daemon is root for the rest of the boot). Returns null
     * once the daemon heartbeat is observed.
     */
    public static String enableDaemon(Context c) {
        if (!MacSpoof.hasExploit(c)) return "root kit not installed";
        try {
            File d = svcDir(c);
            d.mkdirs();
            FileWriter w = new FileWriter(new File(d, "svc.sh"));
            w.write(SVC_SH);
            w.close();
        } catch (Exception e) {
            return "could not stage daemon: " + e.getMessage();
        }
        // `set -m` puts the background daemon in its OWN process group —
        // otherwise it stays in the app's group and dies on the next
        // force-stop (pm install, app info → force stop) via killProcessGroup.
        // nohup blocks the orphaned-group SIGHUP; svc.sh also pins oom_adj.
        String out = execExploit(c,
                "sh -c 'set -m; nohup sh " + svcDir(c).getAbsolutePath()
                        + "/svc.sh >/dev/null 2>&1 &'");
        if (out == null) return "exploit run produced no output";
        for (int i = 0; i < 40; i++) {
            if (daemonAlive(c)) { resetSuProbe(); return null; }
            try { Thread.sleep(500); } catch (InterruptedException e) { break; }
        }
        return "daemon did not start (exploit may have lost the race)";
    }

    /** Run cmd as uid 0 through the live daemon. Null = no reply/dead. */
    private static String execDaemon(Context c, String cmd) {
        try {
            File d = svcDir(c);
            String id = Long.toHexString(System.nanoTime())
                    + Integer.toHexString(new Random().nextInt());
            File tmp = new File(d, "t." + id);
            File q = new File(d, "q." + id);
            File r = new File(d, "r." + id);
            FileWriter w = new FileWriter(tmp);
            w.write(cmd);
            w.close();
            tmp.renameTo(q);
            for (int i = 0; i < 600; i++) {   // 60s — big jobs (list fetches) need it
                if (r.exists()) {
                    Thread.sleep(50);
                    StringBuilder sb = new StringBuilder();
                    BufferedReader br = new BufferedReader(new FileReader(r));
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    br.close();
                    r.delete();
                    return sb.toString();
                }
                Thread.sleep(100);
            }
            q.delete();
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /* ---------- dispatch ---------- */

    /** Run cmd as uid 0 via the best available path. Returns stdout or null. */
    public static String exec(Context c, String cmd) {
        if (hasSystemSu())
            return run(new String[]{SU_PATH, "-c", cmd});
        if (daemonAlive(c)) {
            String out = execDaemon(c, cmd);
            if (out != null) return out;
        }
        return execExploit(c, cmd);
    }

    /** Run via the GhostLock exploit binary (escalates + permissive). */
    public static String execExploit(Context c, String cmd) {
        File ex = new File(c.getFilesDir(), "gl_exploit");
        if (!ex.exists() && !MacSpoof.hasExploit(c)) return null;
        return run(new String[]{ex.getAbsolutePath(), "-c", cmd});
    }

    public static boolean ok(Context c, String cmd) {
        String out = exec(c, cmd + "; echo RC:$?");
        return out != null && out.contains("RC:0");
    }

    /** True while SELinux is permissive this boot (GhostLock leaves it off). */
    public static boolean permissive(Context c) {
        String out = exec(c, "cat /sys/fs/selinux/enforce 2>/dev/null || echo x");
        return out != null && out.trim().startsWith("0");
    }

    /**
     * Plant a persistent setuid sh at /system/xbin/lavasu so future root ops
     * don't need an exploit run. Requires a live permissive session.
     */
    public static String installSystemSu(Context c) {
        String out = execExploit(c,
                "mount -o remount,rw /system; "
                        + "cp /system/bin/sh " + SU_PATH + " && chmod 4755 " + SU_PATH
                        + " && mount -o remount,ro /system && echo SU_OK");
        return out != null && out.contains("SU_OK") ? null
                : "could not install system su";
    }
}
