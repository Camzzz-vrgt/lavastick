package dev.lavastick;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SettingsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        row(R.id.row_hidden, "Hidden apps",
                "Choose which apps don't appear on the home grid")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showHiddenAppsDialog(); }
                });

        row(R.id.row_wifi, "Wi-Fi & network",
                "Connect, forget, or repair the network")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { openWifiSettings(); }
                });

        setupLockRow();

        setupAdBlockRow();

        row(R.id.row_storage, "Storage manager",
                "Per-app sizes, cache & data clearing")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, StorageActivity.class));
                    }
                });

        row(R.id.row_accent, "Accent color",
                "Focus rings and the background glow")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showAccentDialog(); }
                });

        row(R.id.row_debloat, "Amazon packages",
                "Toggle Amazon's apps and services on/off")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, DebloatActivity.class));
                    }
                });

        row(R.id.row_cleanup, "Clear Amazon caches",
                "Frees storage used by disabled Amazon apps")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { cleanupCaches(); }
                });

        row(R.id.row_backup, "Back up layout",
                "Saves folders, favorites and settings to the stick")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String err = Backup.save(SettingsActivity.this);
                        Toast.makeText(SettingsActivity.this,
                                err != null ? err : "Saved to /sdcard/lavastick-backup.json",
                                Toast.LENGTH_LONG).show();
                    }
                });

        row(R.id.row_restore, "Restore layout",
                "Loads a previous backup from the stick")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String err = Backup.restore(SettingsActivity.this);
                        Toast.makeText(SettingsActivity.this,
                                err != null ? err : "Layout restored — go Home to see it",
                                Toast.LENGTH_LONG).show();
                    }
                });

        row(R.id.row_android_settings, "Android settings",
                "Device options, about, developer settings")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { openAndroidSettings(); }
                });

        setupNightLightRows();

        row(R.id.row_devoptions, "Developer options",
                "Home takeover, boot services, root & MAC address")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, DevOptionsActivity.class));
                    }
                });

        String ver = "0.1";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) { }
        long free = new java.io.File("/data").getUsableSpace() / (1024 * 1024);
        row(R.id.row_about, "About LavaStick",
                "v" + ver + " — your TV, minus the slop  •  " + free + " MB free");

        Fonts.apply(this, findViewById(android.R.id.content));
    }

    private View row(int id, String title, String sub) {
        View r = findViewById(id);
        ((TextView) r.findViewById(R.id.row_title)).setText(title);
        ((TextView) r.findViewById(R.id.row_sub)).setText(sub);
        return r;
    }

    private void setupToggleRow(int id, String title, String sub, final String key, boolean def) {
        View r = row(id, title, sub);
        Switch sw = (Switch) r.findViewById(R.id.row_switch);
        sw.setVisibility(View.VISIBLE);
        sw.setChecked(Prefs.get(this).getBoolean(key, def));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                Prefs.get(SettingsActivity.this).edit().putBoolean(key, on).apply();
            }
        });
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ((Switch) v.findViewById(R.id.row_switch)).toggle();
            }
        });
    }

    /* ---------- TV lock row ---------- */

    private void setupLockRow() {
        View r = row(R.id.row_lock, "TV lock", "");
        updateLockSub(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showLockDialog(); }
        });
    }

    private void updateLockSub(View r) {
        ((TextView) r.findViewById(R.id.row_sub)).setText(Lock.hasPin(this)
                ? "PIN set — TV locks whenever the clock screen shows"
                : "off — tap to set a PIN");
    }

    private void showLockDialog() {
        if (!Lock.hasPin(this)) {
            showPinEntry(null);
            return;
        }
        CharSequence[] items = {"Lock now", "Change PIN", "Remove PIN"};
        new AlertDialog.Builder(this)
                .setTitle("TV lock")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            Lock.lock(SettingsActivity.this);
                            Lock.gate(SettingsActivity.this);
                        } else if (which == 1) {
                            showPinEntry(null);
                        } else {
                            confirmRemovePin();
                        }
                    }
                })
                .show();
    }

    private void confirmRemovePin() {
        new AlertDialog.Builder(this)
                .setTitle("Remove TV lock")
                .setMessage("Anyone will be able to use the TV without a PIN.")
                .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Lock.clearPin(SettingsActivity.this);
                        updateLockSub(findViewById(R.id.row_lock));
                        Toast.makeText(SettingsActivity.this, "TV lock removed",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Two-step PIN entry: enter 6 digits → re-enter to confirm → save. */
    private void showPinEntry(final String first) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setFilters(new InputFilter[]{ new InputFilter.LengthFilter(6) });
        input.setHint("4-8 digits");
        new AlertDialog.Builder(this)
                .setTitle(first == null ? "Set lock PIN" : "Confirm PIN")
                .setMessage(first == null
                        ? "Locks whenever the idle clock shows. Don't forget it — "
                        + "the only reset is wiping LavaStick's data over USB."
                        : null)
                .setView(input)
                .setPositiveButton(first == null ? "Next" : "Save",
                        new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String pin = input.getText().toString().trim();
                        if (pin.length() < 4 || pin.length() > 8) {
                            Toast.makeText(SettingsActivity.this,
                                    "PIN must be 4-8 digits",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        if (first == null) {
                            showPinEntry(pin);
                        } else if (!first.equals(pin)) {
                            Toast.makeText(SettingsActivity.this,
                                    "PINs didn't match — start over",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            Lock.setPin(SettingsActivity.this, pin);
                            updateLockSub(findViewById(R.id.row_lock));
                            Toast.makeText(SettingsActivity.this,
                                    "PIN set — TV locks when the clock shows",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /* ---------- ad blocking row ---------- */

    private void setupAdBlockRow() {
        View r = row(R.id.row_adblock, "Ad & tracker blocking", "");
        updateAdBlockSub(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAdBlockDialog(); }
        });
    }

    private void updateAdBlockSub(View r) {
        TextView sub = (TextView) r.findViewById(R.id.row_sub);
        if (AdBlock.enabled(this)) {
            sub.setText("ON — blocking " + AdBlock.count(this)
                    + " domains system-wide (tap to update/off)");
        } else {
            sub.setText("off — uBlock's lists as a system hosts file, tap to enable");
        }
    }

    private boolean adBusy;

    private void showAdBlockDialog() {
        if (!MacSpoof.isRootAvailable(this)) {
            Toast.makeText(this, "root needed — enable it in the Root access row",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (AdBlock.enabled(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Ad blocking")
                    .setItems(new CharSequence[]{ "Update blocklist", "Turn off" },
                            new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            if (which == 0) adOp(true);
                            else adOp(false);
                        }
                    })
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Ad blocking")
                    .setMessage("Downloads uBlock Origin's default filter lists "
                            + "(EasyList, EasyPrivacy, Peter Lowe's) and installs "
                            + "them as the system hosts file — ads and trackers die "
                            + "in every app, not just a browser.\n\nEnable?")
                    .setPositiveButton("Enable", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            adOp(true);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    private void adOp(final boolean enable) {
        if (adBusy) {
            Toast.makeText(this, "already working — wait for the toast",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        adBusy = true;
        Toast.makeText(this,
                enable ? "Downloading lists & applying — ~30s…" : "Removing blocklist…",
                Toast.LENGTH_LONG).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = enable
                        ? AdBlock.apply(SettingsActivity.this)
                        : AdBlock.remove(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        adBusy = false;
                        updateAdBlockSub(findViewById(R.id.row_adblock));
                        Toast.makeText(SettingsActivity.this,
                                err != null ? err
                                        : enable ? "Ad blocking ON — "
                                                + AdBlock.count(SettingsActivity.this)
                                                + " domains blocked"
                                                : "Blocklist removed",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    /**
     * The stock gear menu lived in the (now disabled) Amazon launcher, and
     * generic android.settings.SETTINGS has no handler on Fire OS. The
     * settings.v2 package's own screens are the working replacement —
     * DeviceActivity is the "My Fire TV" hub.
     */
    private void openAndroidSettings() {
        String[] comps = {
                "com.amazon.tv.settings.v2/.tv.device.DeviceActivity",
                "com.amazon.tv.settings.v2/.tv.preferences.PreferencesActivity",
        };
        for (String c : comps) {
            try {
                Intent i = new Intent();
                i.setComponent(ComponentName.unflattenFromString(c));
                startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
        Toast.makeText(this, "no settings screen available", Toast.LENGTH_LONG).show();
    }

    /** Wi-Fi recovery path that doesn't depend on the Amazon launcher. */
    private void openWifiSettings() {
        try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); return; }
        catch (Exception ignored) { }
        try {
            Intent i = new Intent();
            i.setComponent(ComponentName.unflattenFromString(
                    "com.amazon.tv.settings.v2/.tv.network.NetworkActivity"));
            startActivity(i);
            return;
        } catch (Exception ignored) { }
        Toast.makeText(this, "no Wi-Fi screen available", Toast.LENGTH_LONG).show();
    }

    private static final int[] ACCENTS = {
            0xFFFF7A3D, 0xFF4EA8FF, 0xFF5FD68B, 0xFFB28BFF, 0xFFFF5D5D, 0xFF45D0C8, 0xFFFF8AC2};
    private static final String[] ACCENT_NAMES = {
            "Lava orange", "Blue", "Green", "Purple", "Red", "Teal", "Pink"};

    private void showAccentDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Accent color")
                .setItems(ACCENT_NAMES, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.get(SettingsActivity.this).edit()
                                .putInt(Prefs.KEY_ACCENT, ACCENTS[which]).apply();
                        Toast.makeText(SettingsActivity.this,
                                "Accent set — applies as screens reopen",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void cleanupCaches() {
        if (!MacSpoof.isRootAvailable(this)) {
            Toast.makeText(this, "root needed — enable it in the Root access row",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String out = RootOps.exec(this,
                "for p in com.amazon.tv.launcher com.amazon.tv.livetv "
                        + "com.amazon.kso.blackbird com.amazon.hedwig "
                        + "com.amazon.minitv.android.app com.amazon.shoptv.firetv.client "
                        + "com.imdb.livingroom.firetv com.amazon.imdb.tv.android.app "
                        + "com.amazon.alexashopping com.amazon.tahoe "
                        + "com.amazon.ftv.profilepicker com.amazon.firehomestarter; do "
                        + "rm -rf /data/data/$p/cache/* 2>/dev/null; done; "
                        + "rm -rf /sdcard/Android/data/com.amazon.tv.launcher/cache/* 2>/dev/null; "
                        + "echo DONE");
        Toast.makeText(this,
                out != null && out.contains("DONE")
                        ? "Amazon caches cleared" : "cleanup failed — check root",
                Toast.LENGTH_LONG).show();
    }

    private void showHiddenAppsDialog() {
        final List<AppEntry> apps = AppListLoader.loadAll(this);
        final String[] labels = new String[apps.size()];
        final boolean[] checked = new boolean[apps.size()];
        final boolean[] was = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i).label;
            checked[i] = was[i] = !Placement.HIDDEN.equals(Placement.of(this, apps.get(i).packageName));
        }
        new AlertDialog.Builder(this)
                .setTitle("Visible apps")
                .setMultiChoiceItems(labels, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int which, boolean isChecked) {
                        checked[which] = isChecked;
                    }
                })
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        for (int i = 0; i < checked.length; i++) {
                            if (checked[i] == was[i]) continue;
                            Placement.set(SettingsActivity.this, apps.get(i).packageName,
                                    checked[i] ? "More" : Placement.HIDDEN);
                        }
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Lock.gate(this);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.getRepeatCount() == 0) QuickPanel.show(this);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /* ---------- night light rows ---------- */

    private void setupNightLightRows() {
        final View r = row(R.id.row_nightlight, "Night light", "");
        updateNlSub(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showNlModeDialog(); }
        });

        row(R.id.row_nl_intensity, "Night light strength",
                "How orange the screen gets — tap to cycle")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { cycleNlIntensity(); }
                });
        updateNlIntensitySub();

        row(R.id.row_nl_on, "Night light turns on",
                "Tap to change the schedule start")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showNlTimeDialog(true); }
                });
        updateNlTimeSubs();

        row(R.id.row_nl_off, "Night light turns off",
                "Tap to change the schedule end")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showNlTimeDialog(false); }
                });
    }

    private void updateNlSub(View r) {
        String[] names = {"Off", "On a schedule", "Always on"};
        ((TextView) r.findViewById(R.id.row_sub)).setText(
                names[NightLight.mode(this)]
                        + (NightLight.activeNow(this) ? " — active now" : ""));
    }

    private void updateNlIntensitySub() {
        View r = findViewById(R.id.row_nl_intensity);
        if (r != null) ((TextView) r.findViewById(R.id.row_sub)).setText(
                NightLight.intensity(this) + "% orange — tap to cycle");
    }

    private static String fmtTime(int mins) {
        int h = mins / 60, m = mins % 60;
        String ap = h < 12 ? "am" : "pm";
        int hh = h % 12 == 0 ? 12 : h % 12;
        return hh + (m == 0 ? "" : ":" + (m < 10 ? "0" : "") + m) + ap;
    }

    private void updateNlTimeSubs() {
        View on = findViewById(R.id.row_nl_on), off = findViewById(R.id.row_nl_off);
        if (on != null) ((TextView) on.findViewById(R.id.row_sub)).setText(
                "Schedule starts at " + fmtTime(NightLight.onMin(this)));
        if (off != null) ((TextView) off.findViewById(R.id.row_sub)).setText(
                "Schedule ends at " + fmtTime(NightLight.offMin(this)));
    }

    private void showNlModeDialog() {
        final String[] names = {"Off", "On a schedule", "Always on"};
        new AlertDialog.Builder(this)
                .setTitle("Night light")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.get(SettingsActivity.this).edit()
                                .putInt(NightLight.KEY_MODE, which).apply();
                        NightLight.tick(SettingsActivity.this);
                        updateNlSub(findViewById(R.id.row_nightlight));
                    }
                })
                .show();
    }

    private void cycleNlIntensity() {
        int[] steps = {20, 40, 60, 80, 100};
        int cur = NightLight.intensity(this), next = steps[0];
        for (int i = 0; i < steps.length; i++)
            if (cur == steps[i]) { next = steps[(i + 1) % steps.length]; break; }
        Prefs.get(this).edit().putInt(NightLight.KEY_INTENSITY, next).apply();
        NightLight.tick(this);
        updateNlIntensitySub();
    }

    private void showNlTimeDialog(final boolean start) {
        // hour choices spanning the evening / morning in half-hour steps
        final int lo = start ? 17 * 60 : 4 * 60, hi = start ? 24 * 60 : 10 * 60;
        final int[] vals = new int[(hi - lo) / 30];
        String[] names = new String[vals.length];
        for (int i = 0; i < vals.length; i++) {
            vals[i] = lo + i * 30;
            if (vals[i] >= 24 * 60) vals[i] -= 24 * 60;
            names[i] = fmtTime(vals[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle(start ? "Turns on at" : "Turns off at")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.get(SettingsActivity.this).edit()
                                .putInt(start ? NightLight.KEY_ON_MIN : NightLight.KEY_OFF_MIN,
                                        vals[which]).apply();
                        NightLight.tick(SettingsActivity.this);
                        updateNlTimeSubs();
                        updateNlSub(findViewById(R.id.row_nightlight));
                    }
                })
                .show();
    }
}
