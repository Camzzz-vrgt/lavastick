package dev.lavastick;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.view.View;
import android.view.WindowManager;

import java.util.Calendar;

/**
 * Night light — a full-screen warm-orange overlay in front of everything
 * (touches pass straight through), like the Windows feature. Modes:
 * off / on / scheduled between two wall-clock times; intensity sets how
 * orange it gets. A sticky service re-evaluates every 30s so it keeps
 * working inside other apps.
 */
public final class NightLight {

    public static final String KEY_MODE = "nl_mode";          // 0=off 1=schedule 2=on
    public static final String KEY_INTENSITY = "nl_intensity"; // 0-100
    public static final String KEY_ON_MIN = "nl_on_min";       // minutes since midnight
    public static final String KEY_OFF_MIN = "nl_off_min";

    private NightLight() {}

    public static int mode(Context c) { return Prefs.get(c).getInt(KEY_MODE, 1); }
    public static int intensity(Context c) { return Prefs.get(c).getInt(KEY_INTENSITY, 60); }
    public static int onMin(Context c) { return Prefs.get(c).getInt(KEY_ON_MIN, 19 * 60); }
    public static int offMin(Context c) { return Prefs.get(c).getInt(KEY_OFF_MIN, 7 * 60); }

    public static boolean activeNow(Context c) {
        int m = mode(c);
        if (m == 2) return true;
        if (m == 0) return false;
        Calendar now = Calendar.getInstance();
        int mins = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int on = onMin(c), off = offMin(c);
        if (on == off) return false;
        if (on < off) return mins >= on && mins < off;      // daytime window
        return mins >= on || mins < off;                    // overnight window
    }

    /* ---------- overlay ---------- */

    private static View overlay;
    private static boolean shown;

    /** Add/remove the tint to match the current state. Safe to call often. */
    public static synchronized void tick(Context c) {
        boolean want = activeNow(c) && intensity(c) > 0;
        if (want == shown) {
            if (shown && overlay != null) tint(c);  // intensity may have changed
            return;
        }
        if (want) show(c); else hide(c);
    }

    private static void show(Context c) {
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) return;
        if (overlay == null) {
            overlay = new View(c.getApplicationContext());
        }
        tint(c);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        try {
            wm.addView(overlay, lp);
            shown = true;
        } catch (Exception ignored) { }
    }

    private static void hide(Context c) {
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        if (wm != null && overlay != null) {
            try { wm.removeView(overlay); } catch (Exception ignored) { }
        }
        shown = false;
    }

    /** Warm tint color scaled by intensity: 100% = deep orange @ ~45% alpha. */
    private static void tint(Context c) {
        if (overlay == null) return;
        int i = intensity(c);                       // 0-100
        int alpha = 0x14 + (0x64 - 0x14) * i / 100; // ~8%..40% alpha
        // warmer (less blue) as intensity grows
        int r = 0xFF, g = 0xA0 - (0x30 * i / 100), b = 0x30 - (0x20 * i / 100);
        overlay.setBackgroundColor((alpha << 24) | (r << 16) | (g << 8) | b);
    }

    /* ---------- ticking service ---------- */

    public static final class TickService extends Service {
        private final Handler h = new Handler();
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                NightLight.tick(getApplicationContext());
                h.postDelayed(this, 30000);
            }
        };

        @Override public int onStartCommand(Intent i, int flags, int startId) {
            h.removeCallbacks(tick);
            h.post(tick);
            return START_STICKY;
        }

        @Override public IBinder onBind(Intent i) { return null; }
    }

    /** Cheap ensure — called from activity resumes and the boot receiver. */
    public static void ensureService(Context c) {
        try {
            c.startService(new Intent(c, TickService.class));
        } catch (Exception ignored) { }
        tick(c);
    }
}
