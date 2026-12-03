package dev.lavastick;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Options menu for an app tile — dark TV dialog, opened via the remote's menu button. */
public final class AppMenu {

    private AppMenu() {}

    private static Dialog openDialog;

    /** The quick panel opens over whatever's up — drop any live app menu first. */
    public static void dismissOpen() {
        if (openDialog != null) {
            try { openDialog.dismiss(); } catch (Exception ignored) { }
            openDialog = null;
        }
    }

    public static void launch(Activity a, AppEntry e) {
        Placement.bump(a, e.packageName);
        try { a.startActivity(e.launchIntent); } catch (Exception ignored) { }
    }

    private interface Action { void run(); }

    public static void show(final Activity a, final AppEntry e, final Runnable onChanged) {
        final String cur = Placement.of(a, e.packageName);
        final List<String> labels = new ArrayList<>();
        final List<Action> actions = new ArrayList<>();

        labels.add("Open");
        actions.add(new Action() {
            @Override public void run() { launch(a, e); }
        });

        labels.add(Placement.FAV.equals(cur) ? "Remove from Favorites" : "Add to Favorites");
        actions.add(new Action() {
            @Override public void run() {
                Placement.set(a, e.packageName,
                        Placement.FAV.equals(cur) ? "More" : Placement.FAV);
                onChanged.run();
            }
        });

        labels.add("Move to folder…");
        actions.add(new Action() {
            @Override public void run() { showMoveTo(a, e, cur, onChanged); }
        });

        labels.add("Hide");
        actions.add(new Action() {
            @Override public void run() {
                Placement.set(a, e.packageName, Placement.HIDDEN);
                onChanged.run();
            }
        });

        labels.add("App info");
        actions.add(new Action() {
            @Override public void run() {
                try {
                    a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + e.packageName)));
                } catch (Exception ignored) { }
            }
        });

        labels.add("Uninstall");
        actions.add(new Action() {
            @Override public void run() {
                try {
                    a.startActivity(new Intent(Intent.ACTION_DELETE,
                            Uri.parse("package:" + e.packageName)));
                } catch (Exception ignored) { }
            }
        });

        optionDialog(a, e.label, e, labels, actions);
    }

    private static void showMoveTo(final Activity a, final AppEntry e, String cur,
                                   final Runnable onChanged) {
        final List<String> labels = new ArrayList<>();
        final List<Action> actions = new ArrayList<>();
        for (final String f : Placement.FOLDERS) {
            if (f.equals(cur)) continue;
            labels.add(f);
            actions.add(new Action() {
                @Override public void run() {
                    Placement.set(a, e.packageName, f);
                    onChanged.run();
                }
            });
        }
        optionDialog(a, "Move " + e.label + " to…", e, labels, actions);
    }

    /** Options for a folder card: rename (keyboard) or reorder in the row. */
    public static void showFolder(final Activity a, final String key,
                                  final Runnable onChanged) {
        List<String> labels = new ArrayList<>();
        List<Action> actions = new ArrayList<>();
        labels.add("Rename folder…");
        actions.add(new Action() {
            @Override public void run() {
                final android.widget.EditText input = new android.widget.EditText(a);
                input.setText(Placement.folderName(a, key));
                input.setSingleLine();
                new android.app.AlertDialog.Builder(a)
                        .setTitle("Rename folder")
                        .setView(input)
                        .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                Placement.setFolderName(a, key, input.getText().toString());
                                onChanged.run();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        labels.add("Move left");
        actions.add(new Action() {
            @Override public void run() { Placement.moveFolder(a, key, -1); onChanged.run(); }
        });
        labels.add("Move right");
        actions.add(new Action() {
            @Override public void run() { Placement.moveFolder(a, key, +1); onChanged.run(); }
        });
        labels.add("Open folder");
        actions.add(new Action() {
            @Override public void run() {
                Intent i = new Intent(a, FolderActivity.class);
                i.putExtra("name", Placement.folderName(a, key));
                i.putExtra("key", key);
                a.startActivity(i);
            }
        });
        optionDialog(a, Placement.folderName(a, key), null, labels, actions);
    }

    private static void optionDialog(Activity a, String title, AppEntry e,
                                     final List<String> labels, final List<Action> actions) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(R.layout.dialog_app_menu);
        if (e != null) {
            AppListLoader.ensureIcon(a, e);
            ((ImageView) d.findViewById(R.id.menu_icon)).setImageDrawable(e.icon);
        } else {
            d.findViewById(R.id.menu_icon).setVisibility(View.GONE);
        }
        ((TextView) d.findViewById(R.id.menu_title)).setText(title);
        ListView lv = (ListView) d.findViewById(R.id.menu_list);
        lv.setAdapter(new ArrayAdapter<>(a, R.layout.row_menu, R.id.menu_row_text, labels));
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                d.dismiss();
                actions.get(i).run();
            }
        });
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.55f;
            w.setAttributes(lp);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        openDialog = d;
        d.show();
        lv.requestFocus();
    }
}
