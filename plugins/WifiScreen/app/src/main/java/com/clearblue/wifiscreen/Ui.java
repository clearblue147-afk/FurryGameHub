package com.clearblue.wifiscreen;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static TextView tv(Context c, CharSequence s, float size, int color, boolean bold) {
        TextView t = new TrTextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static GradientDrawable bg(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dpRadius(radius));
        return g;
    }

    private static float dpRadius(float v) { return v; }

    public static GradientDrawable bg(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    public static GradientDrawable strokeBg(Context c, int color, float radius, int stroke, float sw) {
        GradientDrawable g = bg(c, color, radius);
        g.setStroke(dp(c, sw), stroke);
        return g;
    }

    public static GradientDrawable circle(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setShape(GradientDrawable.OVAL);
        return g;
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    public static View spacer(Context c, float h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h)));
        return v;
    }

    public static View hspacer(Context c, float w) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, w), 1));
        return v;
    }

    public static void clickable(View v, Palette p) {
        int ripple = p.dark ? 0x33FFFFFF : 0x3316B98C;
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), v.getBackground(), null));
    }

    public static TextView button(Context c, Palette p, CharSequence s, int fill, int color, float radius) {
        TextView t = tv(c, s, 14, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 46));
        t.setBackground(bg(c, fill, radius));
        t.setClickable(true);
        return t;
    }

    public static TextView chip(Context c, Palette p, CharSequence s, boolean selected) {
        TextView t = tv(c, s, 12, selected ? p.onPrimary : p.text, selected);
        t.setGravity(Gravity.CENTER);
        pad(t, c, 12, 8, 12, 8);
        t.setBackground(bg(c, selected ? p.primary : p.surfaceAlt, 12));
        t.setClickable(true);
        return t;
    }
}
