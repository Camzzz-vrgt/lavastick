package dev.lavastick;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Export/import the whole LavaStick layout to /sdcard/lavastick-backup.json. */
public final class Backup {

    private Backup() {}

    private static File file() {
        return new File(Environment.getExternalStorageDirectory(), "lavastick-backup.json");
    }

    public static String save(Context c) {
        try {
            SharedPreferences sp = Prefs.get(c);
            JSONObject root = new JSONObject();
            JSONObject place = new JSONObject();
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                String k = e.getKey();
                if (k.startsWith("place:") || k.startsWith("count:")
                        || k.startsWith("last:") || k.startsWith("fname:"))
                    place.put(k, e.getValue());
            }
            root.put("place", place);
            root.put("hidden", new JSONArray(new java.util.ArrayList<>(Prefs.hiddenApps(c))));
            root.put("forder", sp.getString("forder", ""));
            root.put("accent", Prefs.accent(c));
            root.put("desired_mac", sp.getString("desired_mac", ""));
            root.put("original_mac", sp.getString("original_mac", ""));
            FileOutputStream fos = new FileOutputStream(file());
            fos.write(root.toString(2).getBytes("UTF-8"));
            fos.close();
            return null;
        } catch (Exception e) {
            return "backup failed: " + e.getMessage();
        }
    }

    public static String restore(Context c) {
        try {
            File f = file();
            if (!f.exists()) return "no backup file found on the stick";
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return "backup file is empty";
            JSONObject root = new JSONObject(new String(buf, 0, n, "UTF-8"));
            SharedPreferences.Editor ed = Prefs.get(c).edit();
            JSONObject place = root.optJSONObject("place");
            if (place != null) {
                JSONArray names = place.names();
                for (int i = 0; names != null && i < names.length(); i++) {
                    String k = names.getString(i);
                    Object v = place.get(k);
                    if (v instanceof Integer) ed.putInt(k, (Integer) v);
                    else if (v instanceof Long) ed.putLong(k, (Long) v);
                    else ed.putString(k, String.valueOf(v));
                }
            }
            JSONArray hidden = root.optJSONArray("hidden");
            if (hidden != null) {
                Set<String> h = new HashSet<>();
                for (int i = 0; i < hidden.length(); i++) h.add(hidden.getString(i));
                ed.putStringSet(Prefs.KEY_HIDDEN_APPS, h);
            }
            String forder = root.optString("forder", "");
            if (!forder.isEmpty()) ed.putString("forder", forder);
            if (root.has("accent")) ed.putInt(Prefs.KEY_ACCENT, root.getInt("accent"));
            String dm = root.optString("desired_mac", "");
            if (!dm.isEmpty()) ed.putString("desired_mac", dm);
            String om = root.optString("original_mac", "");
            if (!om.isEmpty()) ed.putString("original_mac", om);
            ed.apply();
            Prefs.bumpLayoutVersion(c);
            return null;
        } catch (Exception e) {
            return "restore failed: " + e.getMessage();
        }
    }
}
