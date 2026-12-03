package dev.lavastick;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Full-screen overlay showing one folder's apps as a card grid. */
public class FolderActivity extends Activity implements Cards.Listener {

    public static final String EXTRA_FOLDER = "folder";
    private static final int COLS = 4;

    private String folder;
    private LinearLayout grid;
    private String focusTag;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_folder);
        folder = getIntent().getStringExtra(EXTRA_FOLDER);
        ((TextView) findViewById(R.id.folder_name)).setText(
                Placement.folderName(this, folder));
        grid = (LinearLayout) findViewById(R.id.folder_grid);
    }

    private void rebuild() {
        View cur = getCurrentFocus();
        if (cur != null && cur.getTag() != null) focusTag = cur.getTag().toString();
        List<AppEntry> apps = Placement.in(this, AppListLoader.loadAll(this), folder);
        ((TextView) findViewById(R.id.folder_count)).setText(apps.size() + (apps.size() == 1 ? " app" : " apps"));
        grid.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % COLS == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                grid.addView(row);
            }
            row.addView(Cards.app(this, row, apps.get(i), 192, 108, this));
        }
        if (apps.isEmpty()) { finish(); return; }
        View target = focusTag != null ? grid.findViewWithTag(focusTag) : null;
        if (target == null) target = grid.findViewWithTag(apps.get(0).packageName);
        if (target != null) target.requestFocus();
    }

    @Override public void onOpen(AppEntry e) { AppMenu.launch(this, e); }

    @Override public void onMenu(AppEntry e) {
        AppMenu.show(this, e, new Runnable() {
            @Override public void run() { rebuild(); }
        });
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (QuickPanel.menuLongPress(event)) {
                QuickPanel.show(this);
                return true;
            }
            if (event.getRepeatCount() > 0) return true;
            View cur = getCurrentFocus();
            if (cur != null && cur.getTag() != null) {
                for (AppEntry e : AppListLoader.loadAll(this)) {
                    if (e.packageName.equals(cur.getTag().toString())) { onMenu(e); break; }
                }
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Lock.gate(this);
        rebuild();
    }
}
