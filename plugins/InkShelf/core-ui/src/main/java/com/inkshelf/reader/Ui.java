package com.inkshelf.reader;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class Ui {
    private Ui() {}
    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    public static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    public static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    public static TextView tv(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }
    public static TextView tv(Context c, CharSequence s, float sp, int color) { return tv(c, s, sp, color, false); }
    public static GradientDrawable bg(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(c, radius)); return g;
    }
    public static GradientDrawable strokeBg(Context c, int fill, int stroke, float radius, float sw) {
        GradientDrawable g = bg(c, fill, radius); g.setStroke(dp(c, sw), stroke); return g;
    }
    public static void pad(View v, Context c, float l, float t, float r, float b) { v.setPadding(dp(c,l), dp(c,t), dp(c,r), dp(c,b)); }
    public static View spacer(Context c, float h) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c,h))); return v; }
    public static View hspacer(Context c, float w) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(dp(c,w), 1)); return v; }
    public static TextView button(Context c, Palette p, CharSequence s, int fill, int color, float radius) {
        TextView t = tv(c, s, 14, color, true); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(c, 48));
        t.setBackground(bg(c, fill, radius)); t.setClickable(true); return t;
    }
    public static TextView chip(Context c, Palette p, CharSequence s, boolean on) {
        TextView t = tv(c, s, 12, on ? p.onPrimary : p.text, on); t.setGravity(Gravity.CENTER);
        pad(t, c, 14, 8, 14, 8); t.setBackground(bg(c, on ? p.primary : p.surfaceAlt, 14)); return t;
    }
    public static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }
}
