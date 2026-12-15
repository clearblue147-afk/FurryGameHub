package com.clearblue.furrywall;

import android.app.Activity;
import android.app.Dialog;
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

/** 薄荷底部抽屉：圆角、握条、上滑入场，不做液态玻璃。 */
public final class MintSheet {
    private MintSheet() {}

    public static Dialog show(Activity a, CharSequence title, View content, float heightFraction, boolean scrollable) {
        LinearLayout body = MintUi.col(a);
        body.setPadding(MintUi.dp(a, 18), MintUi.dp(a, 8), MintUi.dp(a, 18), MintUi.dp(a, 16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(MintPalette.SURFACE);
        bg.setCornerRadii(new float[]{MintUi.dp(a, 26), MintUi.dp(a, 26),
                MintUi.dp(a, 26), MintUi.dp(a, 26), 0, 0, 0, 0});
        body.setBackground(bg);

        LinearLayout gripRow = MintUi.row(a);
        gripRow.setGravity(Gravity.CENTER);
        View grip = new View(a);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(0x33102A24);
        gb.setCornerRadius(MintUi.dp(a, 3));
        grip.setBackground(gb);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(MintUi.dp(a, 38), MintUi.dp(a, 5));
        glp.bottomMargin = MintUi.dp(a, 10);
        gripRow.addView(grip, glp);
        body.addView(gripRow, new LinearLayout.LayoutParams(-1, -2));

        if (title != null && title.length() > 0) {
            TextView t = MintUi.tv(a, title, 20, MintPalette.TEXT, true);
            t.setPadding(0, 0, 0, MintUi.dp(a, 10));
            body.addView(t);
        }

        View contentView = content;
        if (scrollable) {
            ScrollView sv = new ScrollView(a);
            sv.setFillViewport(false);
            sv.setClipToPadding(false);
            sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
            contentView = sv;
        }
        body.addView(contentView, new LinearLayout.LayoutParams(-1, 0, 1f));

        FrameLayout root = new FrameLayout(a);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1,
                heightFraction > 0 ? Math.round(a.getResources().getDisplayMetrics().heightPixels * heightFraction) : -2,
                Gravity.BOTTOM);
        root.addView(body, lp);

        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(root);
        d.setCanceledOnTouchOutside(true);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.18f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.BOTTOM);
        }
        d.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
            @Override public void onShow(android.content.DialogInterface di) {
                body.setTranslationY(MintUi.dp(a, 80));
                body.animate().translationY(0f).setDuration(420)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f)).start();
            }
        });
        d.show();
        SpringStyle.animateDialog(d);
        return d;
    }


    /** 右侧栏：图源多选使用，宽度约 88%，从右侧滑入。 */
    public static Dialog showSide(Activity a, CharSequence title, View content) {
        LinearLayout body = MintUi.col(a);
        body.setPadding(MintUi.dp(a, 16), MintUi.dp(a, 18), MintUi.dp(a, 14), MintUi.dp(a, 14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(MintPalette.SURFACE);
        bg.setCornerRadii(new float[]{MintUi.dp(a, 24), MintUi.dp(a, 24), 0, 0,
                MintUi.dp(a, 24), MintUi.dp(a, 24), 0, 0});
        body.setBackground(bg);
        LinearLayout head = MintUi.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = MintUi.tv(a, title, 20, MintPalette.TEXT, true);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = MintUi.tv(a, "×", 22, MintPalette.TEXT_SUB, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(MintUi.dp(a, 8), 0, MintUi.dp(a, 8), 0);
        head.addView(close);
        body.addView(head, new LinearLayout.LayoutParams(-1, -2));
        body.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        FrameLayout root = new FrameLayout(a);
        int w = Math.round(a.getResources().getDisplayMetrics().widthPixels * 0.88f);
        root.addView(body, new FrameLayout.LayoutParams(w, -1, Gravity.END));
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(root);
        d.setCanceledOnTouchOutside(true);
        Window win = d.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            win.setDimAmount(0.22f);
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.setGravity(Gravity.END);
        }
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        d.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
            @Override public void onShow(android.content.DialogInterface di) {
                body.setTranslationX(w);
                body.animate().translationX(0f).setDuration(360)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.3f)).start();
            }
        });
        d.show();
        SpringStyle.animateDialog(d);
        return d;
    }

    public static LinearLayout body(Activity a) {
        LinearLayout l = MintUi.col(a);
        l.setPadding(MintUi.dp(a, 2), MintUi.dp(a, 2), MintUi.dp(a, 2), MintUi.dp(a, 2));
        return l;
    }
}
