package com.clearblue.sparkguard;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 全部自绘的弹窗：没有系统 AlertDialog 的标题栏、分割线和默认按钮。 */
public final class Sheet {
    private Sheet() {}

    public static LinearLayout body(Context c, Palette p) {
        LinearLayout col = Ui.col(c);
        col.setBackground(Ui.bg(c, p.surface, 20));
        col.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 14));
        return col;
    }

    public static TextView title(Context c, Palette p, CharSequence s) {
        TextView t = Ui.tv(c, s, 18, p.text, true);
        t.setPadding(0, 0, 0, Ui.dp(c, 8));
        return t;
    }

    public static TextView note(Context c, Palette p, CharSequence s) {
        TextView t = Ui.tv(c, s, 13, p.textSub, false);
        t.setLineSpacing(Ui.dp(c, 4), 1f);
        t.setPadding(0, 0, 0, Ui.dp(c, 12));
        return t;
    }

    public static LinearLayout choice(Context c, Palette p, CharSequence s, boolean selected) {
        LinearLayout r = Ui.row(c);
        r.setPadding(Ui.dp(c, 14), Ui.dp(c, 13), Ui.dp(c, 14), Ui.dp(c, 13));
        TextView t = Ui.tv(c, s, 14.5f, selected ? p.primary : p.text, selected);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView dot = Ui.tv(c, selected ? "●" : "○", 16, selected ? p.primary : p.textSub, false);
        r.addView(dot);
        r.setBackground(Ui.bg(c, p.surfaceAlt, 12));
        Ui.clickable(r, p);
        return r;
    }

    public static LinearLayout action(Context c, Palette p, CharSequence s, int color, boolean primary) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER);
        r.setMinimumHeight(Ui.dp(c, 48));
        TextView t = Ui.tv(c, s, 14, color, true);
        t.setGravity(Gravity.CENTER);
        r.addView(t);
        r.setBackground(Ui.bg(c, primary ? p.primary : p.surfaceAlt, 14));
        Ui.clickable(r, p);
        return r;
    }

    public static ScrollView scroll(Context c, View content, float heightDp) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, heightDp)));
        return sv;
    }

    public static Dialog show(Context c, Palette p, View body) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout scrim = new FrameLayout(c);
        scrim.setBackgroundColor(0x99000000);
        scrim.setPadding(Ui.dp(c, 18), Ui.dp(c, 28), Ui.dp(c, 18), Ui.dp(c, 28));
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
            int width = c.getResources().getDisplayMetrics().widthPixels - Ui.dp(c, 36);
            w.setLayout(Math.min(width, Ui.dp(c, 560)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }
}
