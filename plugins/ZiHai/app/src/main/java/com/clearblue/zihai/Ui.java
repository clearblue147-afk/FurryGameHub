package com.clearblue.zihai;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(bold ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                : Typeface.create("sans-serif", Typeface.NORMAL));
        return t;
    }

    public static TextView textFont(Context c, CharSequence s, float sp, int color, String family, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Fonts.get(family, bold));
        return t;
    }

    public static TextView glyph(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color, false);
        t.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static GradientDrawable bg(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color);
        g.setCornerRadius(dp(c, radius)); return g;
    }

    public static GradientDrawable stroke(Context c, int color, float radius, int stroke, float w) {
        GradientDrawable g = bg(c, color, radius); g.setStroke(dp(c, w), stroke); return g;
    }

    public static GradientDrawable gradient(Context c, int[] colors, float radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(c, radius)); return g;
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    public static View spacer(Context c, float h) {
        View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h))); return v;
    }

    public static View hspacer(Context c, float w) {
        View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, w), 1)); return v;
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.weight = weight; return p;
    }
}
