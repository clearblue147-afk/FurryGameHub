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
    private Runnable beforeOpen;
    /** 返回键的一层：抽屉开着时先吃一次返回，收起抽屉，不会直接把整页退掉。 */
    private final BackStack.Layer layer = new BackStack.Layer() {
        @Override public boolean back() {
            if (!open) return false;
            close();
            return true;
        }
    };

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
        /* 「点任意位置收回」可以在设置里关掉；关掉时这层不吃触摸，直接透给列表。 */
        if (com.clearblue.furrygamehub.data.DrawerCfg.tapClose(a)) {
            scrim.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { close(); }
            });
        } else {
            scrim.setClickable(false);
        }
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
        /* 三种风格都适配：新春用宣纸卡 + 墨色箭头，玻璃用玻璃行，薄荷用半透明白胶囊 */
        if (SpringStyle.on(a)) {
            arrow.setBackground(SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 14));
            arrow.setTextColor(SpringStyle.ink(a));
            arrow.setTypeface(SpringStyle.typeface(a, true));
            arrow.setTextSize(15);
        } else if (GlassStyle.on(a)) {
            arrow.setBackground(GlassStyle.row(a, p.primary));
        } else {
            GradientDrawable ab = new GradientDrawable();
            ab.setColor(p.dark ? 0x66FFFFFF : 0xCCFFFFFF);
            ab.setCornerRadius(Ui.dp(a, 14));
            arrow.setBackground(ab);
        }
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
    /** 打开前先让页面收掉别的浮层（例如右侧标签面板），免得两层叠在一起。 */
    public void setBeforeOpen(Runnable r) {
        beforeOpen = r;
    }

    public void open() {
        if (open || moving) return;
        if (beforeOpen != null) {
            try { beforeOpen.run(); } catch (Throwable t) {
                com.clearblue.furrygamehub.core.Err.silent(t, "EdgeDrawer.beforeOpen");
            }
        }
        open = true;
        moving = true;
        BackStack.push(layer);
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
        BackStack.pop(layer);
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

    /**
     * 横屏抽屉宽度：不是死板的「三分之一」，按屏幕实际宽度分档。
     *
     * 小屏手机（横屏 <600dp）三分之一刚好；中等屏（600–839dp，折叠/小平板）给 0.32 屏宽、
     * 上限 300dp，免得占掉一半列表；大平板（≥840dp）固定 320–380dp 的「一栏宽」，
     * 三分之一会宽到空得离谱。用户在设置里选窄/宽时在此基础上再收/放。
     */
    public static int widthFor(Activity a) {
        int px = a.getResources().getDisplayMetrics().widthPixels;
        int widthDp = (int) (px / a.getResources().getDisplayMetrics().density + 0.5f);
        int w;
        if (widthDp >= 840) {
            /* 平板：按「一栏」给，不按比例，屏再宽也不会越拉越宽 */
            w = Ui.dp(a, 360);
        } else if (widthDp >= 600) {
            w = (int) (px * 0.32f);
            w = Math.min(w, Ui.dp(a, 300));
        } else {
            w = px / 3;
        }
        int mode = com.clearblue.furrygamehub.data.DrawerCfg.widthMode(a);
        if (mode == com.clearblue.furrygamehub.data.DrawerCfg.NARROW) w = (int) (w * 0.82f);
        if (mode == com.clearblue.furrygamehub.data.DrawerCfg.WIDE) w = (int) (w * 1.22f);
        int min = Ui.dp(a, widthDp >= 840 ? 260 : 200);
        int max = Math.min(Ui.dp(a, 440), (int) (px * 0.52f));
        return Math.max(min, Math.min(w, max));
    }
}
