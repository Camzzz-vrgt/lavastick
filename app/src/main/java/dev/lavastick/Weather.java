package dev.lavastick;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Kingsland, GA weather from open-meteo (no API key). Cached in prefs for
 * 30 min; HomeActivity calls refreshIfStale and renders cached() text.
 */
public final class Weather {

    private static final String KEY_TEXT = "weather_text";
    private static final String KEY_TIME = "weather_time";
    private static final long TTL_MS = 3 * 60 * 1000;

    private static final String URL =
            "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=30.80&longitude=-81.69"
                    + "&current=temperature_2m,weather_code"
                    + "&temperature_unit=fahrenheit&timezone=America%2FNew_York";

    private Weather() {}

    /** Cached display string like "72°F · rain", or "" if nothing yet. */
    public static String cached(Context c) {
        return Prefs.get(c).getString(KEY_TEXT, "");
    }

    /** Fetch if the cache is stale; calls done on the UI thread when text changed. */
    public static void refreshIfStale(final Context c, final Runnable done) {
        long t = Prefs.get(c).getLong(KEY_TIME, 0);
        if (System.currentTimeMillis() - t < TTL_MS) return;
        new Thread(new Runnable() {
            @Override public void run() {
                String s = fetch();
                if (s == null) return;
                Prefs.get(c).edit()
                        .putString(KEY_TEXT, s)
                        .putLong(KEY_TIME, System.currentTimeMillis())
                        .apply();
                if (done != null) done.run();
            }
        }).start();
    }

    private static String fetch() {
        try {
            HttpURLConnection con = (HttpURLConnection) new URL(URL).openConnection();
            con.setConnectTimeout(10000);
            con.setReadTimeout(10000);
            BufferedReader r = new BufferedReader(
                    new InputStreamReader(con.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            con.disconnect();
            JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
            int temp = (int) Math.round(cur.getDouble("temperature_2m"));
            int code = cur.optInt("weather_code", -1);
            return String.format(Locale.US, "%d°F · %s", temp, codeText(code));
        } catch (Exception e) {
            return null;
        }
    }

    private static String codeText(int code) {
        if (code == 0) return "clear";
        if (code == 1) return "mostly clear";
        if (code == 2) return "partly cloudy";
        if (code == 3) return "overcast";
        if (code == 45 || code == 48) return "fog";
        if (code >= 51 && code <= 57) return "drizzle";
        if (code >= 61 && code <= 67) return "rain";
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return "snow";
        if (code >= 80 && code <= 82) return "showers";
        if (code >= 95) return "thunderstorm";
        return "";
    }
}
