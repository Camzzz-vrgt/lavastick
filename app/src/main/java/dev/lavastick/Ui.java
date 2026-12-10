package dev.lavastick;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.content.res.ColorStateList;

/** Accent-aware drawable builders — everything visual keyed off the user's color. */
public final class Ui {

    private Ui() {}

    /** Focus stroke + press flash for cards, in the accent color. */
    public static Drawable focusSelector(Context c) {
        int accent = Prefs.accent(c);
        int r = Cards.dp(c, 14);
        StateListDrawable s = new StateListDrawable();
        s.setEnterFadeDuration(120);
        s.setExitFadeDuration(120);

        GradientDrawable press = new GradientDrawable();
        press.setShape(GradientDrawable.RECTANGLE);
        press.setCornerRadius(0);
        press.setColor(withAlpha(accent, 0x55));
        s.addState(new int[]{android.R.attr.state_pressed}, press);

        GradientDrawable focused = new GradientDrawable();
        focused.setShape(GradientDrawable.RECTANGLE);
        focused.setCornerRadius(0);
        focused.setStroke(Cards.dp(c, 1), withAlpha(accent, 0xDD));
        s.addState(new int[]{android.R.attr.state_focused}, focused);

        s.addState(new int[0], new ColorDrawable(0x00000000));
        return s;
    }

    /** Dark base — glow re-add once the draw issue is sorted. */
    public static Drawable homeBg(Context c) {
        return new ColorDrawable(0xFF0A0A0F);
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}
