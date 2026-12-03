package dev.lavastick;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.KeyEvent;
import android.widget.Toast;

/**
 * Quick panel — hold the remote's Menu (☰) key ~½s, or press Play/Pause.
 * A small control center: home, dim/lock, Wi-Fi, root, reboot.
 */
public final class QuickPanel {

    private QuickPanel() {}

    /** Menu auto-repeats ~every 50ms while held; 10 repeats ≈ a ½s hold.
     *  isLongPress() catches the flag-set event too (remotes and
     *  `input keyevent --longpress` set it at the threshold). */
    public static boolean menuLongPress(KeyEvent e) {
        return e.getRepeatCount() >= 10 || e.isLongPress();
    }

    private static boolean showing;

    public static void show(final Activity a) {
        if (showing) return;
        showing = true;
        AppMenu.dismissOpen();

        CharSequence[] items = {
                "Back to home",
                "Dim screen now",
                "Lock now",
                "Wi-Fi settings",
                MacSpoof.rootEnabled(a) ? "Root: enabled" : "Enable root",
                "Restart Fire Stick",
        };
        new AlertDialog.Builder(a)
                .setTitle("Quick panel")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        switch (which) {
                            case 0: backToHome(a); break;
                            case 1: a.startActivity(new Intent(a, DimActivity.class)); break;
                            case 2: lockNow(a); break;
                            case 3: openWifi(a); break;
                            case 4: enableRoot(a); break;
                            case 5: reboot(a); break;
                        }
                    }
                })
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(DialogInterface d) { showing = false; }
                })
                .show();
    }

    private static void backToHome(Activity a) {
        a.startActivity(new Intent(a, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
    }

    private static void lockNow(Activity a) {
        if (!Lock.hasPin(a)) {
            Toast.makeText(a, "Set a PIN first — Settings → TV lock",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Lock.lock(a);
        Lock.gate(a);
    }

    private static void openWifi(Activity a) {
        try {
            a.startActivity(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS));
            return;
        } catch (Exception ignored) { }
        try {
            Intent i = new Intent();
            i.setComponent(ComponentName.unflattenFromString(
                    "com.amazon.tv.settings.v2/.tv.network.NetworkActivity"));
            a.startActivity(i);
        } catch (Exception ignored) {
            Toast.makeText(a, "no Wi-Fi screen available", Toast.LENGTH_LONG).show();
        }
    }

    private static void enableRoot(final Activity a) {
        if (MacSpoof.rootEnabled(a)) {
            Toast.makeText(a, "root service is already running",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!MacSpoof.hasExploit(a)) {
            Toast.makeText(a, "root kit not installed", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(a, "Enabling root — up to ~60s…", Toast.LENGTH_LONG).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final String err = MacSpoof.enableRoot(a);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(a,
                                err != null ? "Failed: " + err
                                        : "Root enabled — ops are instant now",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private static void reboot(final Activity a) {
        if (!MacSpoof.isRootAvailable(a)) {
            Toast.makeText(a, "needs root — enable it first", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(a)
                .setTitle("Restart Fire Stick")
                .setMessage("The TV will reboot — takes about a minute to come back.")
                .setPositiveButton("Reboot", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        new Thread(new Runnable() {
                            @Override public void run() {
                                // svc power reboot = orderly reboot — the
                                // only path that re-provisions a pending MAC.
                                RootOps.exec(a, "sync; svc power reboot");
                            }
                        }).start();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
