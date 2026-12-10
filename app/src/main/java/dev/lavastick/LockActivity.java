package dev.lavastick;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fullscreen PIN pad — the only way out while the TV is locked. */
public class LockActivity extends Activity {

    private static final int PIN_LEN = 6;

    private final StringBuilder entered = new StringBuilder();
    private LinearLayout dotsRow;
    private TextView msg;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_lock);
        dotsRow = (LinearLayout) findViewById(R.id.lock_dots);
        msg = (TextView) findViewById(R.id.lock_msg);
        android.widget.ImageView logo = (android.widget.ImageView) findViewById(R.id.lock_logo);
        if (logo != null) {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeResource(
                    getResources(), R.drawable.logo_ls);
            android.graphics.drawable.BitmapDrawable bd =
                    new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
            bd.setFilterBitmap(false);
            bd.setAntiAlias(false);
            logo.setImageDrawable(bd);
        }
        buildDots();
        buildPad();
        Fonts.apply(this, findViewById(android.R.id.content));

        // pixel wifi bars: 3 ascending blocks, lit by signal strength
        final LinearLayout barsBox = (LinearLayout) findViewById(R.id.lock_bars);
        final View[] bars = new View[3];
        if (barsBox != null) {
            int[] hts = {10, 16, 22};
            for (int i = 0; i < 3; i++) {
                View bar = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        (int) (8 * getResources().getDisplayMetrics().density),
                        (int) (hts[i] * getResources().getDisplayMetrics().density));
                lp.setMargins((int) (3 * getResources().getDisplayMetrics().density), 0, 0, 0);
                bar.setLayoutParams(lp);
                bar.setBackgroundColor(0x33FFFFFF);
                barsBox.addView(bar);
                bars[i] = bar;
            }
        }

        final TextView clk = (TextView) findViewById(R.id.lock_clock);
        final java.text.SimpleDateFormat fmt =
                new java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault());
        final android.os.Handler h = new android.os.Handler();
        final Runnable tick = new Runnable() {
            @Override public void run() {
                if (clk != null) clk.setText(fmt.format(new java.util.Date()));
                int lit = 0;
                try {
                    android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                            getApplicationContext().getSystemService(android.content.Context.WIFI_SERVICE);
                    int rssi = wm != null && wm.getConnectionInfo() != null
                            ? wm.getConnectionInfo().getRssi() : -127;
                    if (rssi > -120) {
                        int pct = Math.max(0, Math.min(100, (rssi + 100) * 100 / 45));
                        lit = pct >= 66 ? 3 : pct >= 33 ? 2 : 1;
                    }
                } catch (Throwable ignored) { }
                for (int i = 0; i < bars.length; i++)
                    if (bars[i] != null)
                        bars[i].setBackgroundColor(i < lit ? 0xF2FFFFFF : 0x33FFFFFF);
                h.postDelayed(this, 10000);
            }
        };
        tick.run();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!Lock.hasPin(this) || !Lock.isLocked(this)) finish();
    }

    private void buildDots() {
        TextView dots = new TextView(this);
        dots.setTextSize(30);
        dots.setTextColor(0xFFFFFFFF);
        dots.setTag("dots");
        dotsRow.addView(dots);
        refreshDots();
    }

    private void refreshDots() {
        // Windows-style: only as many dots as digits typed — the PIN
        // length is never revealed. Entry length is uncapped visually.
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < entered.length(); i++) b.append("● ");
        TextView dots = (TextView) dotsRow.findViewWithTag("dots");
        if (dots != null) dots.setText(b.toString().trim());
    }

    private void buildPad() {
        LinearLayout pad = (LinearLayout) findViewById(R.id.lock_pad);
        String[][] keys = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {"DEL", "0", "OK"},
        };
        for (String[] row : keys) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (String k : row) line.addView(padButton(k));
            pad.addView(line);
        }
        ((LinearLayout) pad.getChildAt(3)).getChildAt(1).requestFocus();
    }

    private TextView padButton(final String label) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(label.length() > 1 ? 22 : 32);
        b.setTextColor(0xE6FFFFFF);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setBackgroundResource(R.drawable.pad_focus);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(150, 96);
        lp.setMargins(12, 12, 12, 12);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onPadKey(label); }
        });
        return b;
    }

    private void onPadKey(String label) {
        if ("DEL".equals(label)) {
            if (entered.length() > 0) entered.deleteCharAt(entered.length() - 1);
        } else if ("OK".equals(label)) {
            refreshDots();
            tryPin();
            return;
        } else if (entered.length() < 12) {
            entered.append(label);
        }
        refreshDots();
    }

    private void tryPin() {
        if (Lock.checkPin(this, entered.toString())) {
            Lock.unlock(this);
            finish();
            return;
        }
        entered.setLength(0);
        refreshDots();
        msg.setText("Wrong PIN — try again");
        msg.setTextColor(0xFFFF5D5D);
    }

    /** Locked means locked — no backing into Home. */
    @Override public void onBackPressed() { }
}
