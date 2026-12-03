package dev.lavastick;

import android.content.Intent;
import android.graphics.drawable.Drawable;

public class AppEntry {
    public final String label;
    public final String packageName;
    public final Intent launchIntent;
    public Drawable icon;
    public Drawable banner;
    public int tint;
    public boolean bannerLoaded;
    public android.content.pm.ActivityInfo info;

    public AppEntry(String label, String packageName, Intent launchIntent) {
        this.label = label;
        this.packageName = packageName;
        this.launchIntent = launchIntent;
    }
}
