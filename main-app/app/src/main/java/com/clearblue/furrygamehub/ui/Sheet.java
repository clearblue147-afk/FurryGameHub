package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * 统一的弹窗容器。
 *
 * 弹窗窗口本身由 {@link Dialog} 自绘：无系统标题栏、无系统默认底板，
 * 内容全部是普通 View；宽度受限，长内容用固定高度滚动区承载。
 */
public final class Sheet {

    /** 弹窗左右各自留出的边距（dp）。 */
    private static final int MARGIN_DP = 20;
    /** 弹窗最大宽度（dp）。 */
    private static final int MAX_WIDTH_DP = 560;

    /** 每个页面各自的弹窗栈（后进先出），供返回键按顺序关闭。 */
    private static final WeakHashMap<Context, ArrayList<WeakReference<Dialog>>> LIVE =
            new WeakHashMap<Context, ArrayList<WeakReference<Dialog>>>();
    /** 最近一次创建的弹窗，仅供自动化测试与自检定位，不持有强引用。 */
    private static WeakReference<Dialog> LAST = new WeakReference<Dialog>(null);

    private Sheet() {
    }

    /** 弹窗内容列：圆角底 + 统一内边距。 */
    public static LinearLayout body(Context c, Palette p) {
        if (GlassStyle.on(c)) return GlassSheet.body(c, p);
        LinearLayout col = Ui.col(c);
        if (GlassStyle.on(c)) {
            col.setBackground(GlassStyle.panel(c, 28));
            col.setPadding(Ui.dp(c, 18), Ui.dp(c, 10), Ui.dp(c, 18), Ui.dp(c, 14));
            /* iOS 底部弹层顶部的拖拽指示条 */
            LinearLayout gripRow = Ui.row(c);
            gripRow.setGravity(Gravity.CENTER);
            View grip = new View(c);
            GradientDrawable gripBg = new GradientDrawable();
            gripBg.setColor(GlassStyle.dark(c) ? 0x66FFFFFF : 0x33000000);
            gripBg.setCornerRadius(Ui.dp(c, 3));
            grip.setBackground(gripBg);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(c, 38), Ui.dp(c, 5));
            glp.bottomMargin = Ui.dp(c, 12);
            gripRow.addView(grip, glp);
            col.addView(gripRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else if (SpringStyle.on(c)) {
            /* 新春：方角宣纸片 + 金线，不下圆角；不画玻璃的拖拽条，改用一道朱砂细规则线。 */
            GradientDrawable paper = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{SpringStyle.paperTop(c), SpringStyle.surface(c)});
            paper.setCornerRadius(SpringStyle.dp(c, 2));
            paper.setStroke(Math.max(1, SpringStyle.dp(c, 0.9f)), SpringStyle.gold(c));
            col.setBackground(paper);
            col.setPadding(SpringStyle.dp(c, 18), SpringStyle.dp(c, 14),
                    SpringStyle.dp(c, 18), SpringStyle.dp(c, 12));
            View rule = new View(c);
            rule.setBackgroundColor(SpringStyle.accent(c));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    SpringStyle.dp(c, 26), Math.max(1, SpringStyle.dp(c, 2)));
            rlp.bottomMargin = SpringStyle.dp(c, 12);
            col.addView(rule, rlp);
        } else {
            col.setBackground(Ui.bg(c, p.surface, 18));
            col.setPadding(Ui.dp(c, 18), Ui.dp(c, 16), Ui.dp(c, 18), Ui.dp(c, 12));
        }
        return col;
    }

    public static TextView title(Context c, Palette p, CharSequence text) {
        if (GlassStyle.on(c)) return GlassSheet.title(c, p, text);
        TextView t = Ui.tv(c, text, 17, p.text, true);
        t.setPadding(0, 0, 0, Ui.dp(c, 8));
        return t;
    }

    public static TextView note(Context c, Palette p, CharSequence text) {
        if (GlassStyle.on(c)) return GlassSheet.note(c, p, text);
        TextView t = Ui.tv(c, text, 13, p.textSub);
        t.setPadding(0, 0, 0, Ui.dp(c, 10));
        return t;
    }

    /** 可点选项行（一行主文本，可选第二行说明）。 */
    public static LinearLayout row(Context c, Palette p, CharSequence label, CharSequence sub, int labelColor) {
        if (GlassStyle.on(c)) return GlassSheet.row(c, p, label, sub, labelColor);
        LinearLayout r = Ui.col(c);
        r.setPadding(Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12));
        r.setMinimumHeight(Ui.dp(c, 50));
        TextView t = Ui.tv(c, label, 15, labelColor, true);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(c, sub, 12, p.textSub);
            s.setMaxLines(2);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            s.setPadding(0, Ui.dp(c, 3), 0, 0);
            r.addView(s);
        }
        Ui.clickable(c, r, p, 12);
        return r;
    }

    /** 单选型选项行：左侧圆点 + 文本，选中态用主色。 */
    public static LinearLayout choice(Context c, Palette p, CharSequence label, boolean selected) {
        if (GlassStyle.on(c)) return GlassSheet.choice(c, p, label, selected);
        LinearLayout r = Ui.row(c);
        r.setPadding(Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12));
        r.setMinimumHeight(Ui.dp(c, 50));

        View dot = new View(c);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(selected ? p.primary : (GlassStyle.on(c) ? (p.dark ? 0x66FFFFFF : 0x33000000) : p.divider));
        dot.setBackground(g);
        r.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 12), Ui.dp(c, 12)));
        r.addView(Ui.hspacer(c, 12));
        r.addView(Ui.tv(c, label, 15, selected ? p.primary : p.text, selected),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Ui.clickable(c, r, p, 12);
        return r;
    }

    /** 固定高度的滚动容器，用于承载可能较长的内容。 */
    public static ScrollView scroll(Context c, View content, int heightDp) {
        if (GlassStyle.on(c)) return GlassSheet.scroll(c, content, heightDp);
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(false);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, heightDp)));
        return sv;
    }

    /** 屏幕高度乘以比例，返回 dp，用于给滚动区定高。 */
    public static int heightDp(Context c, float fraction) {
        if (GlassStyle.on(c)) return GlassSheet.heightDp(c, fraction);
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.max(120, Math.round(m.heightPixels / m.density * fraction));
    }

    /** 展示弹窗：宽度受控、高度自适应内容，不对窗口调用 setLayout。 */
    public static Dialog show(Context c, Palette p, View body) {
        return show(c, p, body, 0);
    }

    public static Dialog show(Context c, Palette p, View body, int fixedHeightDp) {
        if (GlassStyle.on(c)) {
            Dialog d = GlassSheet.show(c, p, body, fixedHeightDp, true);
            list(c).add(new WeakReference<Dialog>(d));
            return d;
        }
        Dialog d = create(c, body, fixedHeightDp);
        list(c).add(new WeakReference<Dialog>(d));
        return d;
    }

    /**
     * 展示一个不参与「返回键关闭」的弹窗：退出确认框用此方法。
     * 它自行处理返回键，因此不能由 {@link #dismissTop(Context)} 抢先关闭。
     */
    public static Dialog showUntracked(Context c, View body) {
        return showUntracked(c, body, 0);
    }

    public static Dialog showUntracked(Context c, View body, int fixedHeightDp) {
        if (GlassStyle.on(c)) return GlassSheet.show(c, null, body, fixedHeightDp, false);
        return create(c, body, fixedHeightDp);
    }

    static void markLast(Dialog d) { LAST = new WeakReference<Dialog>(d); }

    private static Dialog create(Context c, View body, int fixedHeightDp) {
        float screenW = c.getResources().getDisplayMetrics().widthPixels;
        int width = Math.round(screenW) - Ui.dp(c, MARGIN_DP * 2);
        int maxW = Ui.dp(c, MAX_WIDTH_DP);
        if (width > maxW) width = maxW;
        /* 横屏下屏宽很大而 560dp 上限又偏窄时，至少给到七成宽，别把面板吊在中间一条 */
        int floorW = Math.min(Ui.dp(c, 320), Math.round(screenW * 0.72f));
        if (width < floorW) width = floorW;

        LinearLayout shell = Ui.col(c);
        shell.addView(body, new LinearLayout.LayoutParams(width,
                fixedHeightDp > 0 ? Ui.dp(c, fixedHeightDp) : ViewGroup.LayoutParams.WRAP_CONTENT));

        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(shell);
        d.setCanceledOnTouchOutside(true);
        Window pre = d.getWindow();
        if (pre != null) {
            pre.setBackgroundDrawable(new ColorDrawable(0x00000000));
            /* 弹窗没有继承 Activity 的软键盘策略：改密码、写留言、改名这些输入框
               会被键盘直接盖住看不见自己打的字。弹窗窗口也要求「顶上去」。 */
            pre.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED);
        }
        LAST = new WeakReference<Dialog>(d);
        /* Activity 正在 finish / 已 destroy 时 show() 会抛 BadTokenException。
           启动公告、条款、从通知返回等场景都可能撞上，这里统一吞掉，不让弹窗把进程带崩。 */
        if (!canShow(c)) return d;
        try {
            d.show();
        } catch (Throwable t) {
            try { d.dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Sheet"); }
            return d;
        }
        Window win = d.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            win.setLayout(width, fixedHeightDp > 0 ? Ui.dp(c, fixedHeightDp)
                    : ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        if (SpringStyle.on(c)) SpringStyle.animateDialog(d);
        return d;
    }

    /** 判断这个 Context 现在是否还允许挂弹窗；非 Activity 的 Context 不拦。 */
    public static boolean canShow(Context c) {
        if (!(c instanceof android.app.Activity)) return true;
        android.app.Activity a = (android.app.Activity) c;
        if (a.isFinishing()) return false;
        return !a.isDestroyed();
    }

    /** 当前 Activity 是否还有正在显示的弹窗；用于决定 onResume 兜底清模糊能不能执行。 */
    public static boolean hasVisible(Context c) {
        ArrayList<WeakReference<Dialog>> live = list(c);
        for (int i = live.size() - 1; i >= 0; i--) {
            Dialog d = live.get(i).get();
            if (d != null && d.isShowing()) return true;
            if (d == null) live.remove(i);
        }
        return false;
    }



    /** 关闭当前页面上最上层的弹窗；该页面没有弹窗时返回 false。 */
    public static boolean dismissTop(Context c) {
        ArrayList<WeakReference<Dialog>> live = list(c);
        for (int i = live.size() - 1; i >= 0; i--) {
            Dialog d = live.get(i).get();
            if (d == null) {
                live.remove(i);
                continue;
            }
            if (d.isShowing()) {
                d.dismiss();
                return true;
            }
        }
        return false;
    }

    /** 按页面（Activity）各自记录弹窗：一个页面退出后不会影响另一个页面的返回键判断。 */
    private static ArrayList<WeakReference<Dialog>> list(Context c) {
        ArrayList<WeakReference<Dialog>> live = LIVE.get(c);
        if (live == null) {
            live = new ArrayList<WeakReference<Dialog>>();
            LIVE.put(c, live);
        }
        return live;
    }
}
