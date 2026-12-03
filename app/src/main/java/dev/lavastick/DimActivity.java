package dev.lavastick;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** LavaStick's idle screen: dim clock + date. Any key exits. */
public class DimActivity extends Activity {

    private static DimActivity instance;

    /** HOME lands on our task with this activity on top — HomeActivity calls this to clear it. */
    public static void dismissIfShowing() {
        if (instance != null) instance.finish();
    }

    private final Handler h = new Handler();
    /** System broadcasts this on HOME press even though apps never get the key itself. */
    private final BroadcastReceiver homeKey = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            ((TextView) findViewById(R.id.dim_clock)).setText(
                    new SimpleDateFormat("h:mm", Locale.getDefault()).format(now));
            ((TextView) findViewById(R.id.dim_date)).setText(
                    new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now));
            h.postDelayed(this, 30000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // Deprecated on modern Android but still honored on this 5.1 build:
        // delivers the HOME key to this window so it can dismiss itself.
        getWindow().addFlags(0x80000000 /* FLAG_HOMEKEY_DISPATCHED */);
        setContentView(R.layout.activity_dim);
        Fonts.apply(this, findViewById(android.R.id.content));
        instance = this;
        // The clock is the lock trigger: once it shows, the TV stays locked
        // until the PIN is entered. Re-arms every time the clock appears.
        if (Lock.hasPin(this)) Lock.lock(this);
        registerReceiver(homeKey,
                new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        addKeyOverlay();
        tick.run();
    }

    private View keyOverlay;

    /**
     * HOME never reaches a normal activity's window on this build — the
     * system eats it before dispatch. A focusable TYPE_SYSTEM_ALERT overlay
     * still takes the input focus on 5.x, which is the only remaining path
     * that lets HOME (and everything else) dismiss the dim screen.
     */
    private void addKeyOverlay() {
        android.view.WindowManager wm =
                (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
        android.view.WindowManager.LayoutParams lp =
                new android.view.WindowManager.LayoutParams(
                        android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                        0 /* focusable: no FLAG_NOT_FOCUSABLE */,
                        android.graphics.PixelFormat.TRANSLUCENT);
        lp.width = lp.height = 1;
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        keyOverlay = new View(this);
        keyOverlay.setFocusableInTouchMode(true);
        keyOverlay.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) finish();
                return true;
            }
        });
        try {
            wm.addView(keyOverlay, lp);
            keyOverlay.requestFocus();
        } catch (Exception e) {
            keyOverlay = null;
        }
    }

    @Override protected void onDestroy() {
        if (instance == this) instance = null;
        try { unregisterReceiver(homeKey); } catch (Exception ignored) { }
        if (keyOverlay != null) {
            try {
                ((android.view.WindowManager) getSystemService(WINDOW_SERVICE))
                        .removeView(keyOverlay);
            } catch (Exception ignored) { }
            keyOverlay = null;
        }
        h.removeCallbacks(tick);
        super.onDestroy();
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        finish();
        return true;
    }
}
