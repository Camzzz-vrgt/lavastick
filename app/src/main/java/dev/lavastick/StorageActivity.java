package dev.lavastick;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Storage manager: every package sized (APK always, /data/data + cache via
 * the root daemon when enabled), biggest first. Tap for clear-cache /
 * clear-data / uninstall actions.
 */
public class StorageActivity extends Activity {

    private static final int MAX_ROWS = 80;

    private static class Row {
        String pkg, label;
        long apkBytes, dataBytes, cacheBytes;
        boolean user;
        long total() { return apkBytes + dataBytes; }
    }

    private final List<Row> rows = new ArrayList<>();
    private boolean root;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_storage);
        root = MacSpoof.isRootAvailable(this);
        loadApkSizes();
        render();
        ((ListView) findViewById(R.id.storage_list)).setOnItemClickListener(
                new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                actions(rows.get(i));
            }
        });
        if (root) loadDataSizes();
    }

    @Override protected void onResume() {
        super.onResume();
        Lock.gate(this);
    }

    private void loadApkSizes() {
        rows.clear();
        PackageManager pm = getPackageManager();
        for (PackageInfo pi : pm.getInstalledPackages(0)) {
            Row r = new Row();
            r.pkg = pi.packageName;
            r.user = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0;
            try {
                r.label = pi.applicationInfo.loadLabel(pm).toString();
            } catch (Exception e) { r.label = r.pkg; }
            try {
                File f = new File(pi.applicationInfo.sourceDir);
                r.apkBytes = f.exists() ? f.length() : 0;
            } catch (Exception ignored) { }
            rows.add(r);
        }
    }

    /** One daemon call sizes every package's data + cache dirs. */
    private void loadDataSizes() {
        new Thread(new Runnable() {
            @Override public void run() {
                StringBuilder cmd = new StringBuilder();
                for (Row r : rows) {
                    cmd.append("du -sk /data/data/").append(r.pkg)
                            .append(" /data/data/").append(r.pkg).append("/cache; ");
                }
                String out = RootOps.exec(StorageActivity.this, cmd.toString());
                if (out != null) parseDu(out);
                runOnUiThread(new Runnable() {
                    @Override public void run() { render(); }
                });
            }
        }).start();
    }

    /** `du -sk` prints "<kb>\t<path>" pairs; cache lines get folded in. */
    private void parseDu(String out) {
        Map<String, Row> byPkg = new HashMap<>();
        for (Row r : rows) byPkg.put(r.pkg, r);
        for (String line : out.split("\n")) {
            String[] t = line.trim().split("\\s+", 2);
            if (t.length != 2) continue;
            long kb;
            try { kb = Long.parseLong(t[0]); } catch (Exception e) { continue; }
            String path = t[1];
            String pkg = path.startsWith("/data/data/")
                    ? path.substring(11) : path;
            if (pkg.endsWith("/cache")) {
                Row r = byPkg.get(pkg.substring(0, pkg.length() - 6));
                if (r != null) r.cacheBytes = kb * 1024;
            } else {
                Row r = byPkg.get(pkg);
                if (r != null) r.dataBytes = kb * 1024;
            }
        }
    }

    private void render() {
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long freeMb = fs.getAvailableBlocksLong() * fs.getBlockSizeLong() / (1024 * 1024);
        ((TextView) findViewById(R.id.storage_free)).setText(
                freeMb + " MB free on /data"
                        + (root ? "  —  tap an app for actions"
                        : "  —  enable Root access for data sizes & clearing"));

        List<Row> sorted = new ArrayList<>(rows);
        Collections.sort(sorted, new Comparator<Row>() {
            @Override public int compare(Row a, Row b) {
                return Long.compare(b.total(), a.total());
            }
        });
        rows.clear();
        rows.addAll(sorted.subList(0, Math.min(MAX_ROWS, sorted.size())));

        List<String> labels = new ArrayList<>();
        for (Row r : rows) {
            String size = r.dataBytes > 0
                    ? mb(r.total()) + "  (" + mb(r.apkBytes) + " app + "
                    + mb(r.dataBytes) + " data)"
                    : mb(r.apkBytes) + "  (app only)";
            labels.add(r.label + "    —    " + size);
        }
        ((ListView) findViewById(R.id.storage_list)).setAdapter(
                new ArrayAdapter<>(this, R.layout.row_menu, R.id.menu_row_text, labels));
    }

    private static String mb(long bytes) {
        return String.format(Locale.US, "%.0f MB", bytes / 1048576.0);
    }

    private void actions(final Row r) {
        if (!root) {
            Toast.makeText(this, "enable Root access first", Toast.LENGTH_LONG).show();
            return;
        }
        List<String> items = new ArrayList<>();
        items.add("Clear cache  (" + mb(r.cacheBytes) + ")");
        items.add("Clear all data  (" + mb(r.dataBytes) + ")");
        if (r.user) items.add("Uninstall");
        final String[] arr = items.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle(r.label)
                .setItems(arr, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            op("rm -rf /data/data/" + r.pkg + "/cache/*",
                                    r.label + " cache cleared");
                        } else if (which == 1) {
                            confirm("Clear ALL data for " + r.label + "? "
                                    + "Logins and settings will be lost.",
                                    "pm clear " + r.pkg, r.label + " data cleared");
                        } else {
                            confirm("Uninstall " + r.label + "?",
                                    "pm uninstall " + r.pkg, r.label + " uninstalled");
                        }
                    }
                })
                .show();
    }

    private void confirm(String msg, final String cmd, final String ok) {
        new AlertDialog.Builder(this)
                .setTitle("Storage")
                .setMessage(msg)
                .setPositiveButton("Do it", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { op(cmd, ok); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void op(final String cmd, final String ok) {
        new Thread(new Runnable() {
            @Override public void run() {
                final String out = RootOps.exec(StorageActivity.this, cmd + "; echo DONE");
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(StorageActivity.this,
                                out != null && out.contains("DONE") ? ok : "failed",
                                Toast.LENGTH_LONG).show();
                        loadDataSizes();
                    }
                });
            }
        }).start();
    }
}
