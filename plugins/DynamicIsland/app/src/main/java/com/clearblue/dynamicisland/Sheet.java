package com.clearblue.dynamicisland;

import android.app.AlertDialog;
import android.content.Context;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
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
 * 关键点：弹窗内容全部由普通 View 自行排版——不再使用 AlertDialog 的 items / singleChoiceItems
 * 选项列表，也不对弹窗窗口调用 setLayout。因此选项不会因为窗口测量时机问题被裁掉或点不到。
 * 宽度上限为「屏幕宽 − 边距」，长内容用固定高度的滚动区承载，保证内容始终落在可见范围内。
 */
public final class Sheet {

    /** 弹窗左右各自留出的边距（dp）。 */
    private static final int MARGIN_DP = 20;
    /** 弹窗最大宽度（dp）。 */
    private static final int MAX_WIDTH_DP = 560;

    /** 每个页面各自的弹窗栈（后进先出），供返回键按顺序关闭。 */
    private static final WeakHashMap<Context, ArrayList<WeakReference<AlertDialog>>> LIVE =
            new WeakHashMap<Context, ArrayList<WeakReference<AlertDialog>>>();

    private Sheet() {
    }

    /** 弹窗内容列：圆角底 + 统一内边距。 */
    public static LinearLayout body(Context c, Palette p) {
        LinearLayout col = Ui.col(c);
        col.setBackground(Ui.bg(c, p.surface, 18));
        col.setPadding(Ui.dp(c, 18), Ui.dp(c, 16), Ui.dp(c, 18), Ui.dp(c, 12));
        return col;
    }

    public static TextView title(Context c, Palette p, CharSequence text) {
        TextView t = Ui.tv(c, text, 17, p.text, true);
        t.setPadding(0, 0, 0, Ui.dp(c, 8));
        return t;
    }

    public static TextView note(Context c, Palette p, CharSequence text) {
        TextView t = Ui.tv(c, text, 13, p.textSub);
        t.setPadding(0, 0, 0, Ui.dp(c, 10));
        return t;
    }

    /** 可点选项行（一行主文本，可选第二行说明）。 */
    public static LinearLayout row(Context c, Palette p, CharSequence label, CharSequence sub, int labelColor) {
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
    /** 给弹窗里的那一行绑点击，返回同一个 View，方便直接 addView。 */
    public static LinearLayout tap(LinearLayout row, View.OnClickListener l) {
        row.setOnClickListener(l);
        return row;
    }

    public static LinearLayout choice(Context c, Palette p, CharSequence label, boolean selected) {
        LinearLayout r = Ui.row(c);
        r.setPadding(Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12));
        r.setMinimumHeight(Ui.dp(c, 50));

        View dot = new View(c);
        android.graphics.drawable.GradientDrawable g = Ui.bg(c, selected ? p.primary : p.divider, 20);
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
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
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.max(120, Math.round(m.heightPixels / m.density * fraction));
    }

    /** 展示弹窗：宽度受控、高度自适应内容，不对窗口调用 setLayout。 */
    public static AlertDialog show(Context c, Palette p, View body) {
        return show(c, p, body, 0);
    }

    public static AlertDialog show(Context c, Palette p, View body, int fixedHeightDp) {
        AlertDialog d = create(c, body, fixedHeightDp);
        list(c).add(new WeakReference<AlertDialog>(d));
        return d;
    }

    /**
     * 展示一个不参与「返回键关闭」的弹窗：退出确认框用此方法。
     * 它自行处理返回键，因此不能由 {@link #dismissTop(Context)} 抢先关闭。
     */
    public static AlertDialog showUntracked(Context c, View body) {
        return create(c, body, 0);
    }

    private static AlertDialog create(Context c, View body, int fixedHeightDp) {
        int w = c.getResources().getDisplayMetrics().widthPixels - Ui.dp(c, MARGIN_DP * 2);
        int maxW = Ui.dp(c, MAX_WIDTH_DP);
        if (w > maxW) w = maxW;
        if (w < Ui.dp(c, 240)) w = Ui.dp(c, 240);

        LinearLayout shell = Ui.col(c);
        shell.addView(body, new LinearLayout.LayoutParams(w,
                fixedHeightDp > 0 ? Ui.dp(c, fixedHeightDp) : ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog d = new TrAlertDialogBuilder(c).setView(shell).create();
        d.setCanceledOnTouchOutside(true);
        d.show();
        SpringStyle.animateDialog(d);
        return d;
    }

    /** 关闭当前页面上最上层的弹窗；该页面没有弹窗时返回 false。 */
    public static boolean dismissTop(Context c) {
        ArrayList<WeakReference<AlertDialog>> live = list(c);
        for (int i = live.size() - 1; i >= 0; i--) {
            AlertDialog d = live.get(i).get();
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
    private static ArrayList<WeakReference<AlertDialog>> list(Context c) {
        ArrayList<WeakReference<AlertDialog>> live = LIVE.get(c);
        if (live == null) {
            live = new ArrayList<WeakReference<AlertDialog>>();
            LIVE.put(c, live);
        }
        return live;
    }
}