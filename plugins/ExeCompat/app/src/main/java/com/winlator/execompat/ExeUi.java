package com.winlator.execompat;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class ExeUi {
    public static final int BG = 0xFF0B0D10;
    public static final int CARD = 0xFF151A21;
    public static final int CARD2 = 0xFF1B222C;
    public static final int LINE = 0xFF2A323D;
    public static final int AMBER = 0xFFFFB020;
    public static final int ORANGE = 0xFFFF6B35;
    public static final int GREEN = 0xFF4ADE80;
    public static final int RED = 0xFFFF5C5C;
    public static final int TEXT = 0xFFE8EDF5;
    public static final int MUTED = 0xFF98A2B3;
    public static final int DIM = 0xFF5B6675;

    private ExeUi() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static Typeface display() { return Typeface.create("sans-serif-condensed", Typeface.BOLD); }
    public static Typeface mono() { return Typeface.create("monospace", Typeface.NORMAL); }

    public static GradientDrawable box(int color, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }

    public static GradientDrawable gradient(int top, int bottom, float radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        d.setCornerRadius(radius);
        return d;
    }

    public static TextView text(Context c, String s, float size, int color, Typeface tf) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(tf);
        v.setIncludeFontPadding(false);
        v.setLineSpacing(dp(c, 2), 1f);
        return v;
    }

    public static TextView label(Context c, String s) {
        TextView v = text(c, s, 10, MUTED, mono());
        v.setLetterSpacing(0.08f);
        v.setAllCaps(true);
        return v;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 28, TEXT, display());
    }

    public static TextView body(Context c, String s) {
        return text(c, s, 13, MUTED, Typeface.create("sans-serif", Typeface.NORMAL));
    }

    public static TextView button(Context c, String s, boolean primary) {
        TextView v = text(c, s, 12, primary ? BG : AMBER, Typeface.create("sans-serif-condensed", Typeface.BOLD));
        v.setGravity(Gravity.CENTER);
        v.setAllCaps(true);
        v.setLetterSpacing(0.04f);
        v.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        GradientDrawable bg = box(primary ? AMBER : CARD2, primary ? 0 : LINE, dp(c, 10));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? 0x66FFFFFF : 0x33FFB020), bg, null));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        l.setBackground(box(CARD, LINE, dp(c, 16)));
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View spacer(Context c, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
        lp.topMargin = dp(c, 12);
        lp.bottomMargin = dp(c, 12);
        v.setLayoutParams(lp);
        return v;
    }

    public static TextView dot(Context c, int color) {
        TextView v = text(c, "●", 12, color, Typeface.DEFAULT);
        v.setPadding(0, 0, dp(c, 8), 0);
        return v;
    }

    public static TextView pill(Context c, String s, int color) {
        TextView v = text(c, s, 10, color, mono());
        v.setAllCaps(true);
        v.setLetterSpacing(0.06f);
        v.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        GradientDrawable bg = box(0x22111111, color, dp(c, 20));
        bg.setColor(Color.argb(24, Color.red(color), Color.green(color), Color.blue(color)));
        v.setBackground(bg);
        return v;
    }

    public static ScrollView scroll(Context c) {
        SpringScrollView s = new SpringScrollView(c);
        s.setFillViewport(true);
        s.setClipToPadding(false);
        s.setPadding(0, 0, 0, dp(c, 24));
        return s;
    }

}
