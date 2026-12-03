package dev.lavastick;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Toggle switches for Amazon's background packages — root via RootOps. */
public class DebloatActivity extends Activity {

    private static final String[][] PKGS = {
            {"com.amazon.tv.launcher", "Amazon Launcher (home UI)"},
            {"com.amazon.tv.livetv", "Amazon Live TV service"},
            {"com.amazon.kso.blackbird", "Ad screensaver service"},
            {"com.amazon.ftv.screensaver", "Amazon screensaver"},
            {"com.amazon.hedwig", "Amazon News"},
            {"com.amazon.minitv.android.app", "Amazon miniTV"},
            {"com.amazon.shoptv.firetv.client", "Amazon Live Shopping"},
            {"com.imdb.livingroom.firetv", "IMDb TV row"},
            {"com.amazon.imdb.tv.android.app", "IMDb app"},
            {"com.amazon.alexashopping", "Alexa Shopping"},
            {"com.amazon.tahoe", "Amazon Kids"},
            {"com.amazon.ftv.profilepicker", "Profile picker"},
            {"com.amazon.firehomestarter", "Amazon home starter"},
            {"com.amazon.bueller.music", "Amazon Music"},
            {"com.amazon.bueller.photos", "Amazon Photos"},
    };

    private final List<String> labels = new ArrayList<>();

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_debloat);
        refresh();
        ((ListView) findViewById(R.id.debloat_list)).setOnItemClickListener(
                new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                toggle(i);
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        Lock.gate(this);
    }

    private boolean isOff(String pkg) {
        try {
            int s = getPackageManager().getApplicationEnabledSetting(pkg);
            return s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
        } catch (Exception e) {
            return false;
        }
    }

    private void refresh() {
        labels.clear();
        for (String[] p : PKGS) {
            boolean installed;
            try { getPackageManager().getPackageInfo(p[0], 0); installed = true; }
            catch (Exception e) { installed = false; }
            if (!installed) continue;
            labels.add(p[1] + "    —    " + (isOff(p[0]) ? "OFF" : "ON"));
        }
        ((ListView) findViewById(R.id.debloat_list)).setAdapter(
                new ArrayAdapter<>(this, R.layout.row_menu, R.id.menu_row_text, labels));
    }

    private void toggle(int i) {
        String pkg = null;
        for (String[] p : PKGS) if (labels.get(i).startsWith(p[1])) pkg = p[0];
        if (pkg == null) return;
        String cmd = isOff(pkg)
                ? "pm enable " + pkg
                : "pm disable-user --user 0 " + pkg;
        if (!RootOps.ok(this, cmd)) {
            Toast.makeText(this, "root needed — enable it in Settings → Root access",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, isOff(pkg) ? pkg + " on" : pkg + " off",
                Toast.LENGTH_SHORT).show();
        refresh();
    }
}
