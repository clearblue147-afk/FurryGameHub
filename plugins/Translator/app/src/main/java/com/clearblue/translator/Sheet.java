package com.clearblue.translator;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 翻译插件统一自绘弹窗，不使用系统 AlertDialog 的标题栏与按钮。 */
public final class Sheet {
    private Sheet() {}

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    public static LinearLayout body(Context c, Palette p) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackground(round(c, p.surface, 20));
        col.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 12));
        return col;
    }

    public static TextView title(Context c, Palette p, CharSequence s) {
        TextView t = new TrTextView(c);
        t.setText(s);
        t.setTextSize(17);
        t.setTextColor(p.text);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(c, 8));
        return t;
    }

    public static TextView note(Context c, Palette p, CharSequence s) {
        TextView t = new TrTextView(c);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(p.textSub);
        t.setLineSpacing(dp(c, 4), 1f);
        t.setPadding(0, 0, 0, dp(c, 10));
        return t;
    }

    public static LinearLayout row(Context c, Palette p, CharSequence label, CharSequence sub, int color) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        TextView t = new TrTextView(c);
        t.setText(label);
        t.setTextSize(14.5f);
        t.setTextColor(color);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setMaxLines(2);
        r.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = new TrTextView(c);
            s.setText(sub);
            s.setTextSize(11.5f);
            s.setTextColor(p.textSub);
            s.setPadding(0, dp(c, 3), 0, 0);
            r.addView(s);
        }
        r.setBackground(round(c, p.surfaceAlt, 12));
        r.setClickable(true);
        return r;
    }

    public static LinearLayout action(Context c, Palette p, CharSequence s, boolean primary) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER);
        r.setMinimumHeight(dp(c, 46));
        TextView t = new TrTextView(c);
        t.setText(s);
        t.setTextSize(14);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setTextColor(primary ? p.onPrimary : p.textSub);
        r.addView(t);
        r.setBackground(round(c, primary ? p.primary : p.surfaceAlt, 14));
        r.setClickable(true);
        return r;
    }

    public static ScrollView scroll(Context c, View content, float heightDp) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp)));
        return sv;
    }

    public static Dialog showFixed(Context c, Palette p, View body, int heightPx) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout scrim = new FrameLayout(c);
        scrim.setBackgroundColor(0x99000000);
        scrim.setPadding(dp(c, 18), dp(c, 18), dp(c, 18), dp(c, 18));
        scrim.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx, Gravity.CENTER));
        scrim.setClickable(true);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        body.setClickable(true);
        d.setContentView(scrim);
        d.setCanceledOnTouchOutside(true);
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.25f);
            int width = c.getResources().getDisplayMetrics().widthPixels - dp(c, 36);
            w.setLayout(Math.min(width, dp(c, 560)), heightPx);
        }
        return d;
    }

    public static Dialog show(Context c, Palette p, View body) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout scrim = new FrameLayout(c);
        scrim.setBackgroundColor(0x99000000);
        scrim.setPadding(dp(c, 18), dp(c, 26), dp(c, 18), dp(c, 26));
        scrim.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        scrim.setClickable(true);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        body.setClickable(true);
        d.setContentView(scrim);
        d.setCanceledOnTouchOutside(true);
        d.show();
        SpringStyle.animateDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.25f);
            int width = c.getResources().getDisplayMetrics().widthPixels - dp(c, 36);
            w.setLayout(Math.min(width, dp(c, 560)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }
}
