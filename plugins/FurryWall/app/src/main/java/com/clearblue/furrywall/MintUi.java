package com.clearblue.furrywall;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/** framework-only 薄荷组件。8dp 网格、18dp 卡片、轻微按压回弹。 */
public final class MintUi {
    private MintUi() {}

    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static TextView tv(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(L.tr(c, s));
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.create(t.getTypeface(), Typeface.BOLD));
        return t;
    }

    public static TextView tv(Context c, CharSequence s, float sp, int color) {
        return tv(c, s, sp, color, false);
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

    public static GradientDrawable bg(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable stroke(Context c, int color, float radiusDp, int strokeColor, float widthDp) {
        GradientDrawable d = bg(c, color, radiusDp);
        d.setStroke(Math.max(1, dp(c, widthDp)), strokeColor);
        return d;
    }

    public static Drawable ripple(Context c, Drawable content, int color) {
        if (Build.VERSION.SDK_INT >= 21) {
            return new RippleDrawable(ColorStateList.valueOf(color), content, null);
        }
        return content;
    }

    public static View spacer(Context c, float h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, h)));
        return v;
    }

    public static View hspacer(Context c, float w) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, w), 1));
        return v;
    }

    public static LinearLayout body(Context c) {
        LinearLayout l = col(c);
        l.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
        return l;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        l.setBackground(stroke(c, MintPalette.SURFACE, 18, MintPalette.DIVIDER, 1));
        if (Build.VERSION.SDK_INT >= 21) l.setElevation(dp(c, 2));
        return l;
    }

    public static LinearLayout pill(Context c, CharSequence text, boolean on) {
        LinearLayout p = row(c);
        p.setGravity(Gravity.CENTER);
        p.setPadding(dp(c, 12), dp(c, 5), dp(c, 12), dp(c, 5));
        p.setBackground(stroke(c, on ? MintPalette.PRIMARY : MintPalette.SURFACE_ALT,
                18, on ? MintPalette.PRIMARY : MintPalette.DIVIDER, 1));
        TextView t = tv(c, text, 12, on ? MintPalette.ON_PRIMARY : MintPalette.CHIP_TEXT, true);
        p.addView(t);
        p.setTag(t);
        press(p);
        return p;
    }

    /** 薄荷按压：按下缩到 0.96，松手带一点回弹。 */
    public static void press(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().cancel();
                        view.animate().scaleX(0.965f).scaleY(0.965f).setDuration(110).start();
                        return false;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().cancel();
                        view.animate().scaleX(1f).scaleY(1f)
                                .setDuration(360).setInterpolator(new OvershootInterpolator(1.35f)).start();
                        return false;
                    default: return false;
                }
            }
        });
    }

    public static void clickable(Context c, View v) {
        v.setClickable(true);
        v.setFocusable(true);
        press(v);
    }

    public static void setTextColor(View pill, int color) {
        Object t = pill.getTag();
        if (t instanceof TextView) ((TextView) t).setTextColor(color);
    }
}
