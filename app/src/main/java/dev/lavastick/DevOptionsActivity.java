package dev.lavastick;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** System-level hooks: home takeover, boot/redirect services, root, MAC. */
public class DevOptionsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_devoptions);

        setupHomeRow();

        setupToggleRow(R.id.row_boot, "Launch LavaStick on boot",
                "Wakes to this screen instead of Amazon's home",
                Prefs.KEY_LAUNCH_ON_BOOT, true);

        setupToggleRow(R.id.row_redirect, "Home button redirect",
                "Requires the accessibility service enabled below",
                Prefs.KEY_REDIRECT_ENABLED, true);

        row(R.id.row_accessibility, "Enable home-redirect service",
                "Opens Android accessibility settings — turn on LavaStick")
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                        catch (Exception ignored) { }
                    }
                });

        setupRootRow();
        setupMacRow();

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
                Prefs.get(DevOptionsActivity.this).edit().putBoolean(key, on).apply();
            }
        });
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ((Switch) v.findViewById(R.id.row_switch)).toggle();
            }
        });
    }

    /* ---------- home claim row ---------- */

    private void setupHomeRow() {
        View r = row(R.id.row_home, "Set as Home screen", "");
        updateHomeSub(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHomeDialog(); }
        });
    }

    private void updateHomeSub(View r) {
        ((TextView) r.findViewById(R.id.row_sub)).setText(
                HomeClaim.isCurrentHome(this)
                        ? "LavaStick owns the Home button — tap to release"
                        : "Make Home land here instead of Amazon's launcher");
    }

    private void showHomeDialog() {
        if (HomeClaim.isCurrentHome(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Home screen")
                    .setMessage("Re-enable Amazon's launcher? The Home button will go back "
                            + "to the Fire TV home screen.\n\n(Needs one root run — tiny "
                            + "chance the TV reboots.)")
                    .setPositiveButton("Restore", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String err = HomeClaim.release(DevOptionsActivity.this);
                            updateHomeSub(findViewById(R.id.row_home));
                            Toast.makeText(DevOptionsActivity.this,
                                    err != null ? "Failed: " + err
                                            : "Amazon launcher restored",
                                    Toast.LENGTH_LONG).show();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Home screen")
                .setMessage("This disables Amazon's launcher package, so the Home button "
                        + "lands on LavaStick. Amazon's UI stays installed and you can "
                        + "restore it here anytime.\n\n(Needs one root run — tiny "
                        + "chance the TV reboots.)")
                .setPositiveButton("Take over Home", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String err = HomeClaim.claim(DevOptionsActivity.this);
                        updateHomeSub(findViewById(R.id.row_home));
                        Toast.makeText(DevOptionsActivity.this,
                                err != null ? "Failed: " + err
                                        : "LavaStick owns Home — press Home to see it",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /* ---------- root row ---------- */

    private void setupRootRow() {
        View r = row(R.id.row_root, "Root access", "");
        updateRootSub(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showRootDialog(); }
        });
    }

    private void updateRootSub(View r) {
        TextView sub = (TextView) r.findViewById(R.id.row_sub);
        if (MacSpoof.rootEnabled(this)) {
            sub.setText("Enabled — root ops run instantly, no exploit");
        } else if (MacSpoof.hasExploit(this)) {
            sub.setText("Off — tap to enable (~40s once per boot)");
        } else {
            sub.setText("Root kit not installed — root ops unavailable");
        }
    }

    private void showRootDialog() {
        if (MacSpoof.rootEnabled(this)) {
            Toast.makeText(this, "root service is already running",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!MacSpoof.hasExploit(this)) {
            Toast.makeText(this, "root kit not installed", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Enable root")
                .setMessage("This runs the exploit once and starts a root service "
                        + "that stays up until the next reboot — afterwards every "
                        + "root op (MAC, debloat, cleanup, home) is instant.\n\n"
                        + "Small chance (~2%) the TV reboots itself — it comes "
                        + "straight back and nothing is lost.\n\nEnable now?")
                .setPositiveButton("Enable", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { rootOp(); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean rootBusy;

    private void rootOp() {
        if (rootBusy) return;
        rootBusy = true;
        Toast.makeText(this, "Enabling root — up to ~60s…",
                Toast.LENGTH_LONG).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = MacSpoof.enableRoot(DevOptionsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        rootBusy = false;
                        updateRootSub(findViewById(R.id.row_root));
                        updateMacSub(findViewById(R.id.row_mac));
                        Toast.makeText(DevOptionsActivity.this,
                                err != null ? "Failed: " + err
                                        : "Root enabled — ops are instant now",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    /* ---------- MAC row ---------- */

    private void setupMacRow() {
        View r = row(R.id.row_mac, "Wi-Fi MAC address", "");
        updateMacSub(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMacDialog(); }
        });
    }

    private void updateMacSub(View r) {
        TextView sub = (TextView) r.findViewById(R.id.row_sub);
        if (!MacSpoof.isRootAvailable(this)) {
            sub.setText("Current: " + MacSpoof.currentMac()
                    + "  •  change requires root — not available");
            return;
        }
        String desired = MacSpoof.desiredMac(this);
        String cur = MacSpoof.currentMac();
        String state = desired == null ? "original"
                : desired.equalsIgnoreCase(cur) ? "set to " + desired
                : "next boot: " + desired;
        String hint = MacSpoof.rootEnabled(this)
                ? "tap to change"
                : "tap to change (runs the exploit once — or enable Root access)";
        sub.setText("Current: " + cur + "  •  " + state + "  •  " + hint);
    }

    private void showMacDialog() {
        if (!MacSpoof.isRootAvailable(this)) {
            if (!MacSpoof.hasExploit(this)) {
                new AlertDialog.Builder(this)
                        .setTitle("MAC address")
                        .setMessage("Changing the Wi-Fi MAC needs root access, and the root kit "
                                + "isn't installed.\n\nCurrent MAC: " + MacSpoof.currentMac())
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Enable root")
                    .setMessage("Root is installed but the kernel needs re-escalating after "
                            + "every reboot.\n\nRunning it takes a second. There is a small "
                            + "chance (~2%) the TV reboots itself — it comes straight back "
                            + "and nothing is lost.\n\nEnable root now?")
                    .setPositiveButton("Enable", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String err = MacSpoof.enableRoot(DevOptionsActivity.this);
                            Toast.makeText(DevOptionsActivity.this,
                                    err != null ? "Failed: " + err : "Root enabled",
                                    Toast.LENGTH_LONG).show();
                            updateMacSub(findViewById(R.id.row_mac));
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        CharSequence[] items = {"Random MAC", "Custom MAC…", "Restore original"};
        new AlertDialog.Builder(this)
                .setTitle("Wi-Fi MAC address")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            String mac = MacSpoof.randomMac();
                            macOp(mac, "MAC set to " + mac);
                        } else if (which == 1) {
                            showMacInput();
                        } else {
                            macOp(null, "Original MAC restored");
                        }
                    }
                })
                .show();
    }

    private boolean macBusy;

    /**
     * MAC ops are one idme write — instant — but go through the exploit, so
     * they can take up to ~40s while it escalates. Runs on a background
     * thread; Wi-Fi is never touched. null mac = restore original.
     */
    private void macOp(final String mac, final String okMsg) {
        if (macBusy) {
            Toast.makeText(this, "already working — wait for the toast",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        macBusy = true;
        Toast.makeText(this, "Saving (root op — up to ~40s)…",
                Toast.LENGTH_LONG).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = mac != null
                        ? MacSpoof.apply(DevOptionsActivity.this, mac)
                        : MacSpoof.restoreOriginal(DevOptionsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        macBusy = false;
                        report(err, okMsg);
                        if (err == null) offerReboot();
                    }
                });
            }
        }).start();
    }

    /** idme is read at boot — offer to reboot so the new MAC goes live. */
    private void offerReboot() {
        new AlertDialog.Builder(this)
                .setTitle("Reboot to apply")
                .setMessage("Saved to device provisioning — it becomes the live MAC "
                        + "on the next boot and stays for good.\n\nReboot now?")
                .setPositiveButton("Reboot", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Toast.makeText(DevOptionsActivity.this, "Rebooting…",
                                Toast.LENGTH_LONG).show();
                        new Thread(new Runnable() {
                            @Override public void run() {
                                // svc power reboot = orderly reboot (like
                                // adb reboot): full boot → idme re-provisions
                                // the Wi-Fi MAC. A bare `reboot` syscall does
                                // NOT — the chip keeps its old address.
                                RootOps.exec(DevOptionsActivity.this,
                                        "sync; svc power reboot");
                            }
                        }).start();
                    }
                })
                .setNegativeButton("Later", null)
                .show();
    }

    private void showMacInput() {
        final EditText input = new EditText(this);
        input.setHint("aa:bb:cc:dd:ee:ff");
        input.setSingleLine();
        new AlertDialog.Builder(this)
                .setTitle("Custom MAC")
                .setView(input)
                .setPositiveButton("Apply", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String mac = input.getText().toString().trim();
                        macOp(mac, "MAC set to " + mac);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void report(String err, String okMsg) {
        Toast.makeText(this, err != null ? err : okMsg, Toast.LENGTH_LONG).show();
        updateMacSub(findViewById(R.id.row_mac));
    }
}
