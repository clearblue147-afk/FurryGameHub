package com.clearblue.homedeck;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;

/** 自绘轻提示：不用系统 Toast，颜色、圆角、位置都由桌面控制。 */
final class HdToast {

    private static WeakReference<TextView> last = new WeakReference<>(null);

    private HdToast() {
    }

    static void show(final Activity a, String msg) {
        if (a == null || a.isFinishing() || msg == null) return;
        final ViewGroup root = a.findViewById(android.R.id.content);
        if (root == null) return;

        TextView old = last.get();
        if (old != null && old.getParent() instanceof ViewGroup) {
            ((ViewGroup) old.getParent()).removeView(old);
        }

        final TextView t = new TextView(a);
        t.setText(msg);
        t.setTextSize(12);
        t.setTextColor(0xFFF2F5F7);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setPadding(dp(a, 18), dp(a, 11), dp(a, 18), dp(a, 11));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(a, 18));
        bg.setColor(0xE61A1F26);
        bg.setStroke(dp(a, 1), 0x33FFFFFF);
        t.setBackground(bg);
        t.setElevation(dp(a, 8));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(a, 92);
        lp.leftMargin = dp(a, 24);
        lp.rightMargin = dp(a, 24);
        root.addView(t, lp);
        last = new WeakReference<>(t);

        t.setAlpha(0f);
        t.animate().alpha(1f).setDuration(140).start();
        t.postDelayed(new Runnable() {
            @Override
            public void run() {
                t.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (t.getParent() instanceof ViewGroup) {
                            ((ViewGroup) t.getParent()).removeView(t);
                        }
                        if (last.get() == t) last = new WeakReference<>(null);
                    }
                }).start();
            }
        }, 2200);
    }

    private static int dp(Activity a, float v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }
}
