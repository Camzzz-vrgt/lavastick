package dev.lavastick;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** Pixter-Display everywhere: one shared typeface + a tree walker that
 *  stamps it onto every TextView (buttons included — they're TextViews).
 *  Missing glyphs (emoji, dots) silently fall back per-glyph. */
public final class Fonts {

    private static Typeface pixter;

    private Fonts() {}

    public static Typeface get(Context c) {
        if (pixter == null)
            pixter = Typeface.createFromAsset(c.getAssets(), "pixter.ttf");
        return pixter;
    }

    /** Recursively apply Pixter to every TextView in the tree. */
    public static void apply(Context c, View v) {
        if (v == null) return;
        Typeface t = get(c);
        if (v instanceof TextView) ((TextView) v).setTypeface(t);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) apply(c, g.getChildAt(i));
        }
    }
}
