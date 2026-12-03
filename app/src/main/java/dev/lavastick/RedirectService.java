package dev.lavastick;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Watches for Amazon's home activity coming to the foreground and pushes
 * LavaStick over it. Redirect, not replacement: Amazon's launcher stays
 * installed underneath (this device can't disable packages anyway).
 */
public class RedirectService extends AccessibilityService {

    private static final Set<String> AMAZON_HOME = new HashSet<>(Arrays.asList(
            "com.amazon.tv.launcher",
            "com.amazon.firehomestarter"
    ));

    private long lastLaunch = 0;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!Prefs.redirectEnabled(this)) return;
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !AMAZON_HOME.contains(pkg.toString())) return;

        long now = System.currentTimeMillis();
        if (now - lastLaunch < 300) return;
        lastLaunch = now;

        Intent i = new Intent(this, HomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
    }

    @Override
    public void onInterrupt() { }
}
