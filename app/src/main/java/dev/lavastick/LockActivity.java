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

        final TextView clk = (TextView) findViewById(R.id.lock_clock);
        final java.text.SimpleDateFormat fmt =
                new java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault());
        final android.os.Handler h = new android.os.Handler();
        final Runnable tick = new Runnable() {
            @Override public void run() {
                if (clk != null) clk.setText(fmt.format(new java.util.Date()));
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
        for (int i = 0; i < PIN_LEN; i++) {
            TextView dot = new TextView(this);
            dot.setText("●");
            dot.setTextSize(30);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(12, 0, 12, 0);
            dot.setLayoutParams(lp);
            dotsRow.addView(dot);
        }
        refreshDots();
    }

    private void refreshDots() {
        for (int i = 0; i < dotsRow.getChildCount(); i++) {
            ((TextView) dotsRow.getChildAt(i)).setTextColor(
                    i < entered.length() ? 0xFFFFFFFF : 0x33FFFFFF);
        }
    }

    private void buildPad() {
        LinearLayout pad = (LinearLayout) findViewById(R.id.lock_pad);
        String[][] keys = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {"CLR", "0", "DEL"},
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
        b.setBackgroundResource(R.drawable.card_focus);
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
        } else if ("CLR".equals(label)) {
            entered.setLength(0);
        } else if (entered.length() < PIN_LEN) {
            entered.append(label);
        }
        refreshDots();
        if (entered.length() == PIN_LEN) tryPin();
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
