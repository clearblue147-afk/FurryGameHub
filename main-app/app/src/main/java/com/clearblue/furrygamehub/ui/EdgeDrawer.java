package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.core.SystemBars;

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
 * 这里把它们整体收进抽屉：平时不占位，需要时点底部那颗小条拉出来，
 * 拉出来的时候列表往右让一格，收起时再退回去。
 *
 * 唤出的那颗小条放在**屏幕下沿**，不放左边缘：左侧是软件自己的侧边栏手势区，
 * 贴着左边缘放一颗按钮就会和「从左边往右滑出侧栏」抢同一块地方。
 * 放到下沿之后两边互不干涉，点一下或往上划都能开，不依赖系统手势。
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
    private TextView handle;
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
        /* 面板内容是从屏幕左沿、顶沿开始画的，得让它让开状态栏与挖孔，
           否则横屏时标题正好压在左上角的时间上。
           内边距加在**面板里的内容**上而不是面板本身：面板如果有底色，仍要铺满到屏幕边。 */
        insetContent();

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        slp.leftMargin = width;
        scrim.setTranslationX(0);
        host.addView(scrim, slp);

        /* 下沿那颗小条：贴着屏幕底部放，不碰左边缘（左边留给软件自己的侧栏手势）；点一下开合。 */
        final TextView arrow = Ui.tv(a, "▲", 11, p.primary, true);
        arrow.setGravity(Gravity.CENTER);
        /* 三种风格都适配：新春用宣纸卡 + 墨色箭头，玻璃用玻璃行，薄荷用半透明白胶囊 */
        if (SpringStyle.on(a)) {
            arrow.setBackground(SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 14));
            arrow.setTextColor(SpringStyle.ink(a));
            arrow.setTypeface(SpringStyle.typeface(a, true));
            arrow.setTextSize(11);
        } else if (GlassStyle.on(a)) {
            arrow.setBackground(GlassStyle.row(a, p.primary));
        } else {
            GradientDrawable ab = new GradientDrawable();
            ab.setColor(p.dark ? 0x66FFFFFF : 0xCCFFFFFF);
            ab.setCornerRadius(Ui.dp(a, 14));
            arrow.setBackground(ab);
        }
        /* 唤出条放在屏幕「下面正中」，不再贴左边缘：左边那条竖区要留给软件自己的侧栏手势，
           两者叠在一起会互相抢触摸。横向 84 × 28dp 的小胶囊落在下沿中间，离系统导航条留出空档。 */
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(Ui.dp(a, 84), Ui.dp(a, 28));
        alp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM;
        alp.bottomMargin = SystemBars.bottom() + Ui.dp(a, 8);
        host.addView(arrow, alp);
        handle = arrow;
        arrow.setAlpha(0.92f);
        /* 没人碰的时候把唤出条淡下去，别一直压在列表上；手指一挨上来立刻回原亮度。
           这是「不挡视线」和「找得到入口」之间的折中，不做位移、不做闪动。 */
        dimHandleSoon();
        arrow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (open) close(); else open();
            }
        });

        /* 往上划开、往下划合：只在那一小条上生效，不和列表滚动、也不和左侧侧栏抢手势。 */
        arrow.setOnTouchListener(new View.OnTouchListener() {
            private float downY;
            private boolean dragged;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getY();
                        dragged = false;
                        arrow.animate().alpha(0.92f).setDuration(90).start();
                        arrow.removeCallbacks(dimHandle);
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getY() - downY) > Ui.dp(a, 14)) dragged = true;
                        return false;
                    case MotionEvent.ACTION_UP:
                        dimHandleSoon();
                        if (dragged) {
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

    /** 闲置一小会儿就把唤出条压到 45% 透明，落手即复亮。 */
    private void dimHandleSoon() {
        if (handle == null) return;
        handle.removeCallbacks(dimHandle);
        handle.postDelayed(dimHandle, 3200);
    }

    private final Runnable dimHandle = new Runnable() {
        @Override public void run() {
            if (handle == null || moving) { if (handle != null) handle.postDelayed(this, 1200); return; }
            handle.animate().alpha(open ? 0.7f : 0.45f).setDuration(260).start();
        }
    };

    /** 给面板里的内容让出系统栏与挖孔的位置（见 {@link #insetContent} 的调用点）。 */
    private void insetContent() {
        View content = null;
        if (panel instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) panel;
            if (vg.getChildCount() > 0) content = vg.getChildAt(0);
        }
        /* 面板常常是「滚动的壳 + 里面真正带底色的列」：内边距要加在带底色的那一层，
           加在壳上会在顶部留一条没底色的缝。 */
        while (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() == 1
                && (content instanceof android.widget.ScrollView
                || content instanceof android.widget.HorizontalScrollView)) {
            content = ((ViewGroup) content).getChildAt(0);
        }
        if (content == null) return;
        content.setPadding(Math.max(content.getPaddingLeft(), SystemBars.left() + Ui.dp(a, 10)),
                Math.max(content.getPaddingTop(), SystemBars.top() + Ui.dp(a, 8)),
                Math.max(content.getPaddingRight(), Ui.dp(a, 12)),
                Math.max(content.getPaddingBottom(), SystemBars.bottom() + Ui.dp(a, 12)));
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
        if (handle != null) {
            handle.setText("▼");
            handle.setAlpha(0.92f);
            dimHandleSoon();
        }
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
        if (handle != null) {
            handle.setText("▲");
            handle.setAlpha(0.92f);
            dimHandleSoon();
        }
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
