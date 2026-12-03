package dev.lavastick;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.StatFs;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends Activity implements Cards.Listener {

    private static final long IDLE_MS = 5 * 60 * 1000;

    private LinearLayout favRow, folderRow;
    private TextView clockView, dateView, greetView, statusView;
    private String focusTag;
    private final Handler clockHandler = new Handler();
    private final Handler idleHandler = new Handler();
    private boolean resumed;
    private final SimpleDateFormat clockFmt = new SimpleDateFormat("h:mm a", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault());

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            clockView.setText(clockFmt.format(now));
            dateView.setText(dateFmt.format(now));
            String wx = Weather.cached(HomeActivity.this);
            greetView.setText(wx);
            clockHandler.postDelayed(this, 15000);
        }
    };

    private final Runnable goDim = new Runnable() {
        @Override public void run() {
            if (resumed) startActivity(new Intent(HomeActivity.this, DimActivity.class));
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            AppListLoader.invalidate();
            rebuild(true);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Amazon's screensaver is disabled; without this the system blanks the
        // panel ~1 min after inactivity and our dim clock never gets to show.
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_home);
        clockView = (TextView) findViewById(R.id.clock);
        dateView = (TextView) findViewById(R.id.date);
        greetView = (TextView) findViewById(R.id.greeting);
        statusView = (TextView) findViewById(R.id.status);
        favRow = (LinearLayout) findViewById(R.id.fav_row);
        folderRow = (LinearLayout) findViewById(R.id.folder_row);
        greetView.setTextColor(Prefs.accent(this));

        // Pixel-art wordmark — nearest-neighbor scaling or it turns to mush.
        android.widget.ImageView brand = (android.widget.ImageView) findViewById(R.id.brand_logo);
        if (brand != null) {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeResource(
                    getResources(), R.drawable.logo_word);
            android.graphics.drawable.BitmapDrawable bd =
                    new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
            bd.setFilterBitmap(false);
            bd.setAntiAlias(false);
            brand.setImageDrawable(bd);
        }
        Fonts.apply(this, findViewById(android.R.id.content));

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
    }

    private int lastVersion = -1;

    /** Rebuilds views only when the layout version moved. */
    private void rebuild() { rebuild(false); }

    private void rebuild(boolean force) {
        int version = Prefs.get(this).getInt(Prefs.KEY_LAYOUT_VERSION, 0);
        if (!force && version == lastVersion) return;
        lastVersion = version;

        View cur = getCurrentFocus();
        if (cur != null && cur.getTag() != null) focusTag = cur.getTag().toString();

        List<AppEntry> all = AppListLoader.loadAll(this);

        favRow.removeAllViews();
        for (AppEntry e : Placement.in(this, all, Placement.FAV)) {
            favRow.addView(Cards.app(this, favRow, e, 256, 144, this));
        }

        folderRow.removeAllViews();
        for (final String key : Placement.folders(this)) {
            List<AppEntry> apps = Placement.in(this, all, key);
            if (apps.isEmpty()) continue;
            View card = Cards.folder(this, folderRow, Placement.folderName(this, key),
                    apps.size() + (apps.size() == 1 ? " app" : " apps"), apps, null,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { openFolder(key); }
                    });
            card.findViewById(R.id.card_frame).setTag("folder:" + key);
            folderRow.addView(card);
        }
        View lockTile = Cards.folder(this, folderRow, "Lock", "PIN lock", null, "\uD83D\uDD12",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (Lock.hasPin(HomeActivity.this)) {
                            Lock.lock(HomeActivity.this);
                            Lock.gate(HomeActivity.this);
                        } else openSettings();
                    }
                });
        lockTile.findViewById(R.id.card_frame).setTag("folder:Lock");
        folderRow.addView(lockTile);

        View gear = Cards.folder(this, folderRow, "Settings", "LavaStick", null, "\u2699",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openSettings(); }
                });
        gear.findViewById(R.id.card_frame).setTag("folder:Settings");
        folderRow.addView(gear);

        View target = focusTag != null ? findViewById(android.R.id.content).findViewWithTag(focusTag) : null;
        if (target == null && favRow.getChildCount() > 0) target = favRow.getChildAt(0).findViewById(R.id.card_frame);
        if (target == null && folderRow.getChildCount() > 0) target = folderRow.getChildAt(0).findViewById(R.id.card_frame);
        if (target != null) target.requestFocus();
    }

    private void openFolder(String key) {
        startActivity(new Intent(this, FolderActivity.class)
                .putExtra(FolderActivity.EXTRA_FOLDER, key));
    }

    private void updateStatus() {
        String wifi = "Wi-Fi off";
        try {
            WifiManager wm = (WifiManager) getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            int rssi = wm != null && wm.getConnectionInfo() != null
                    ? wm.getConnectionInfo().getRssi() : -127;
            if (rssi > -120) {
                // -100 dBm = 0%, -55 dBm = 100%
                int pct = Math.max(0, Math.min(100, (rssi + 100) * 100 / 45));
                wifi = "Wi-Fi " + pct + "%";
            }
            int ip = wm != null && wm.getConnectionInfo() != null
                    ? wm.getConnectionInfo().getIpAddress() : 0;
            if (ip != 0) {
                wifi += String.format(Locale.US, "  ·  %d.%d.%d.%d",
                        ip & 0xff, (ip >> 8) & 0xff, (ip >> 16) & 0xff, (ip >> 24) & 0xff);
            }
        } catch (Throwable ignored) { }
        String disk = "";
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            disk = String.format(Locale.US, "  ·  %.1f GB free",
                    fs.getAvailableBlocksLong() * fs.getBlockSizeLong() / 1e9);
        } catch (Throwable ignored) { }
        statusView.setText(wifi + disk);
    }

    @Override public void onOpen(AppEntry e) { AppMenu.launch(this, e); }

    @Override public void onMenu(AppEntry e) {
        AppMenu.show(this, e, new Runnable() {
            @Override public void run() { rebuild(true); }
        });
    }

    private AppEntry byPackage(String tag) {
        for (AppEntry e : AppListLoader.loadAll(this)) {
            if (e.packageName.equals(tag)) return e;
        }
        return null;
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        resetIdle();
        return super.dispatchKeyEvent(event);
    }

    private void resetIdle() {
        idleHandler.removeCallbacks(goDim);
        idleHandler.postDelayed(goDim, IDLE_MS);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (QuickPanel.menuLongPress(event)) {
                QuickPanel.show(this);
                return true;
            }
            if (event.getRepeatCount() > 0) return true;   // held — swallow repeats
            View cur = getCurrentFocus();
            String tag = cur != null && cur.getTag() != null ? cur.getTag().toString() : null;
            if (tag != null && tag.startsWith("folder:")) {
                String key = tag.substring(7);
                if ("Settings".equals(key)) openSettings();
                else AppMenu.showFolder(this, key, new Runnable() {
                    @Override public void run() { rebuild(true); }
                });
            } else {
                AppEntry e = tag != null ? byPackage(tag) : null;
                if (e != null) onMenu(e); else openSettings();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            QuickPanel.show(this);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Lock.gate(this);
        NightLight.ensureService(this);
        resumed = true;
        Weather.refreshIfStale(this, new Runnable() {
            @Override public void run() {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (resumed) clockTick.run();
                    }
                });
            }
        });
        clockTick.run();
        updateStatus();
        resetIdle();
        rebuild();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        clockHandler.removeCallbacks(clockTick);
        idleHandler.removeCallbacks(goDim);
        View cur = getCurrentFocus();
        if (cur != null && cur.getTag() != null) focusTag = cur.getTag().toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(pkgReceiver);
    }

    /**
     * HOME intent arrives here even when DimActivity sits on top of us —
     * the system never delivers HOME keypresses to apps, so we clear the
     * dim screen ourselves or the user gets trapped on it.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        DimActivity.dismissIfShowing();
    }

    /** We never want the Back key to dump the user into Amazon's home underneath. */
    @Override
    public void onBackPressed() {
        // swallow
    }
}
