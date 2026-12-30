package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.L10n;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 横屏时从屏幕左下方往上划出来的「功能抽屉」。
 *
 * 为什么要有它：横屏本来高度就少，搜索框、分类、排序、翻页这些控件全挤在顶上，
 * 列表只剩一条缝；再窄一点搜索框就被压得看不见字。
 * 这里把它们整体收进左侧抽屉：平时不占位，需要时往上划（或点左侧那颗箭头）拉出来，
 * 拉出来的时候列表往右让一格，收起时再退回去。
 *
 * 手势导航的手机没有实体返回键，边缘上划很容易被系统抢走，所以左侧始终留一颗箭头，
 * 点一下就能开合，不依赖手势。
 */
public final class EdgeDrawer {

    private final Activity a;
    private final FrameLayout host;
    private final View panel;
    private final View shift;
    private final View scrim;
    private final int width;
    private boolean open;
    private boolean moving;

    private EdgeDrawer(Activity a, FrameLayout host, View panel, View shift, int width) {
        this.a = a;
        this.host = host;
        this.panel = panel;
        this.shift = shift;
        this.width = width;
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x11000000);
        scrim = new View(a);
        scrim.setBackground(g);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        });
    }

    /**
     * 装一个抽屉。panel 会被挂到 host 上（自己不要先 addView），宽度取 width；
     * shift 是要跟着让位的那个视图（一般是列表所在的容器）。
     */
    public static EdgeDrawer install(Activity a, FrameLayout host, View panel, View shift,
                                     int width, Palette p) {
        if (a == null || host == null || panel == null || shift == null || width <= 0) return null;
        EdgeDrawer d = new EdgeDrawer(a, host, panel, shift, width);
        d.build(p);
        return d;
    }

    private void build(Palette p) {
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(width,
                ViewGroup.LayoutParams.MATCH_PARENT);
        plp.gravity = Gravity.START | Gravity.TOP;
        panel.setTranslationX(-width);
        host.addView(panel, plp);

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        slp.leftMargin = width;
        scrim.setTranslationX(0);
        host.addView(scrim, slp);

        /* 左下角那颗箭头：位置固定、不吃内容宽度，点一下开合。 */
        final TextView arrow = Ui.tv(a, "›", 15, p.primary, true);
        arrow.setGravity(Gravity.CENTER);
        GradientDrawable ab = new GradientDrawable();
        ab.setColor(p.dark ? 0x66FFFFFF : 0xCCFFFFFF);
        ab.setCornerRadius(Ui.dp(a, 14));
        arrow.setBackground(ab);
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(Ui.dp(a, 26), Ui.dp(a, 76));
        alp.gravity = Gravity.START | Gravity.BOTTOM;
        alp.bottomMargin = Ui.dp(a, 96);
        host.addView(arrow, alp);
        arrow.setAlpha(0.92f);
        arrow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (open) close(); else open();
            }
        });

        /* 上划开、下划合：从箭头那一小条上划，不和列表滚动抢手势。 */
        arrow.setOnTouchListener(new View.OnTouchListener() {
            private float downY;
            private boolean dragged;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getY();
                        dragged = false;
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getY() - downY) > Ui.dp(a, 14)) dragged = true;
                        return false;
                    case MotionEvent.ACTION_UP:
                        if (!dragged && Math.abs(e.getY() - downY) > Ui.dp(a, 14)) {
                            if (e.getY() < downY) open(); else close();
                            return true;
                        }
                        return false;
                    default:
                        return false;
                }
            }
        });
    }

    /** 拉出来：列表往右让一格，中间先让条目淡掉、原地浮一颗小动画，动画停在终点再放回来。 */
    public void open() {
        if (open || moving) return;
        open = true;
        moving = true;
        final TinyBob bob = showBob();
        shift.animate().alpha(0f).setDuration(90).start();
        panel.animate().translationX(0).setDuration(230).start();
        shift.animate().translationX(width).setDuration(230).withEndAction(new Runnable() {
            @Override public void run() {
                moving = false;
                shift.animate().alpha(1f).setDuration(140).start();
                hideBob(bob);
                scrim.setVisibility(View.VISIBLE);
            }
        }).start();
    }

    public void close() {
        if (!open || moving) return;
        open = false;
        moving = true;
        final TinyBob bob = showBob();
        shift.animate().alpha(0f).setDuration(90).start();
        panel.animate().translationX(-width).setDuration(230).start();
        shift.animate().translationX(0).setDuration(230).withEndAction(new Runnable() {
            @Override public void run() {
                moving = false;
                shift.animate().alpha(1f).setDuration(140).start();
                hideBob(bob);
                scrim.setVisibility(View.GONE);
            }
        }).start();
    }

    /** 在让位后的内容区正中浮一颗上下移动的小胶囊。 */
    private TinyBob showBob() {
        TinyBob bob = new TinyBob(a, Palette.of(a));
        bob.setText(L10n.tr(a, "载入中…", "載入中…", "Loading…"));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        host.addView(bob, lp);
        bob.start();
        return bob;
    }

    private void hideBob(final TinyBob bob) {
        if (bob == null) return;
        bob.postDelayed(new Runnable() {
            @Override public void run() {
                bob.stop();
                ViewGroup vg = (ViewGroup) bob.getParent();
                if (vg != null) vg.removeView(bob);
            }
        }, 220L);
    }

    /** 横屏抽屉宽度：屏幕宽度的三分之一，但不超过 340dp，也不小于 220dp。 */
    public static int widthFor(Activity a) {
        int w = a.getResources().getDisplayMetrics().widthPixels / 3;
        int max = Ui.dp(a, 340);
        int min = Ui.dp(a, 220);
        int v = Math.min(max, Math.max(min, w));
        return Math.min(v, (int) (a.getResources().getDisplayMetrics().widthPixels * 0.42f));
    }
}
