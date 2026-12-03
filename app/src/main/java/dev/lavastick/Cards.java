package dev.lavastick;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Builds the focusable cards used on the home screen and inside folders. */
public final class Cards {

    public interface Listener {
        void onOpen(AppEntry e);
        void onMenu(AppEntry e);
    }

    private Cards() {}

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static View app(Context c, ViewGroup parent, final AppEntry e, int wDp, int hDp,
                           final Listener l) {
        AppListLoader.ensureVisuals(c, e);
        View root = LayoutInflater.from(c).inflate(R.layout.card_app, parent, false);
        View frame = root.findViewById(R.id.card_frame);
        frame.setLayoutParams(new LinearLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        ImageView banner = (ImageView) root.findViewById(R.id.card_banner);
        ImageView icon = (ImageView) root.findViewById(R.id.card_icon);
        if (e.banner != null) {
            banner.setImageDrawable(e.banner);
            icon.setVisibility(View.GONE);
        } else {
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{lighten(e.tint), e.tint});
            bg.setCornerRadius(dp(c, 14));
            banner.setImageDrawable(bg);
            icon.setImageDrawable(e.icon);
        }
        final TextView label = (TextView) root.findViewById(R.id.card_label);
        label.setText(e.label);
        frame.setTag(e.packageName);
        frame.setClipToOutline(true);
        frame.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.playSoundEffect(android.view.SoundEffectConstants.CLICK);
                l.onOpen(e);
            }
        });
        ((FrameLayout) frame).setForeground(Ui.focusSelector(c));
        focusFx(root, frame, label);
        Fonts.apply(c, root);
        return root;
    }

    public static View folder(Context c, ViewGroup parent, String title, String sub,
                              List<AppEntry> preview, String glyph, View.OnClickListener click) {
        View root = LayoutInflater.from(c).inflate(R.layout.card_folder, parent, false);
        View frame = root.findViewById(R.id.card_frame);
        ((TextView) root.findViewById(R.id.folder_title)).setText(title);
        ((TextView) root.findViewById(R.id.folder_sub)).setText(sub);
        int[] ids = {R.id.mini0, R.id.mini1, R.id.mini2, R.id.mini3};
        for (int i = 0; i < ids.length; i++) {
            ImageView iv = (ImageView) root.findViewById(ids[i]);
            if (preview != null && i < preview.size()) {
                AppListLoader.ensureIcon(c, preview.get(i));
                iv.setImageDrawable(preview.get(i).icon);
            }
            else iv.setVisibility(View.INVISIBLE);
        }
        TextView g = (TextView) root.findViewById(R.id.folder_glyph);
        if (glyph != null) {
            g.setText(glyph);
            g.setVisibility(View.VISIBLE);
            root.findViewById(R.id.mini_grid).setVisibility(View.GONE);
        }
        frame.setTag("folder:" + title);
        frame.setOnClickListener(click);
        ((FrameLayout) frame).setForeground(Ui.focusSelector(c));
        focusFx(root, frame, (TextView) root.findViewById(R.id.folder_sub));
        Fonts.apply(c, root);
        return root;
    }

    private static final android.view.animation.Interpolator EASE =
            new android.view.animation.DecelerateInterpolator(2f);

    /**
     * One consistent focus treatment for every card: the whole card (tile + label)
     * lifts together, unfocused cards sit slightly dimmed, label brightens.
     */
    private static void focusFx(final View root, final View frame, final TextView label) {
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                 int ol, int ot, int or, int ob) {
                v.setPivotX((r - l) / 2f);
                v.setPivotY(frame.getHeight() / 2f);
            }
        });
        frame.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                float s = has ? 1.06f : 1f;
                root.animate().cancel();
                root.animate().scaleX(s).scaleY(s).withLayer()
                        .setInterpolator(EASE).setDuration(150).start();
                if (label != null) label.setTextColor(has ? 0xFFFFFFFF : 0xFF8C8C99);
                if (has) scrollCardIntoView(root);
            }
        });
    }

    /**
     * Correct edge cases only — the stock scroll already handles normal moves.
     * First card in a row snaps the row fully home; a card whose edge is truly
     * clipped gets pulled just enough. No-op for everything else so it never
     * fights the native scroll animation.
     */
    private static void scrollCardIntoView(View card) {
        ViewGroup row = card.getParent() instanceof ViewGroup
                ? (ViewGroup) card.getParent() : null;
        int ax = card.getLeft();
        int hsvX = -1;
        HorizontalScrollView hsv = null;
        android.view.ViewParent p = card.getParent();
        while (p instanceof ViewGroup && hsv == null) {
            ViewGroup par = (ViewGroup) p;
            if (par instanceof HorizontalScrollView) {
                hsv = (HorizontalScrollView) par;
                hsvX = ax;
            }
            ax += par.getLeft();
            p = par.getParent();
        }
        if (hsv != null) {
            int sl = hsv.getScrollX(), w = hsv.getWidth();
            // breathing room so focused cards (which scale up 6%) never sit
            // half-clipped at either edge — mirrors the left-edge snap.
            int margin = dp(hsv.getContext(), 26);
            boolean last = row != null && row.indexOfChild(card) == row.getChildCount() - 1;
            if (row != null && row.indexOfChild(card) == 0) {
                if (sl != 0) hsv.smoothScrollTo(0, hsv.getScrollY());
            } else if (last && hsvX + card.getWidth() + margin > sl + w) {
                int total = row.getWidth() + hsv.getPaddingLeft() + hsv.getPaddingRight();
                hsv.smoothScrollTo(Math.min(hsvX + card.getWidth() + margin - w,
                        Math.max(0, total - w)), hsv.getScrollY());
            } else if (hsvX - margin < sl) {
                hsv.smoothScrollTo(Math.max(0, hsvX - margin), hsv.getScrollY());
            } else if (hsvX + card.getWidth() + margin > sl + w) {
                hsv.smoothScrollTo(hsvX + card.getWidth() + margin - w, hsv.getScrollY());
            }
        }
        // Vertical: the native ScrollView already scrolls a newly-focused child
        // into view — correcting it here just stacks a second animation on top.
    }

    private static int lighten(int c) {
        int r = Math.min(255, ((c >> 16) & 0xFF) + 40);
        int g = Math.min(255, ((c >> 8) & 0xFF) + 40);
        int b = Math.min(255, (c & 0xFF) + 40);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
