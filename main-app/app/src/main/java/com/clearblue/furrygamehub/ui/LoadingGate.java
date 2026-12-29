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

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * 统一的"正在加载"浮层。
 *
 * 八万条应用库不适合一次性铺满屏幕：列表、标签、分类、链接体检都改成先显示这层，
 * 后台分批取数据，浮层上实时写"已加载 12,345 / 83,818（15%）"，取完再撤掉。
 * 浮层铺满宿主并且吃掉触摸，避免加载中误点到下面的条目。
 */
public final class LoadingGate {

    private final Activity a;
    private final Palette p;
    private final FrameLayout layer;
    private final TextView label;
    private final TextView percent;
    private final ProgressBar bar;
    private final Spin spin;
    private boolean cancelled;

    public LoadingGate(Activity a, Palette p, ViewGroup host) {
        this.a = a;
        this.p = p;
        layer = new FrameLayout(a);
        layer.setVisibility(View.GONE);
        layer.setClickable(true);
        layer.setFocusable(true);
        layer.setBackgroundColor(0xB3000000);

        LinearLayout card = Ui.col(a);
        int pad = Ui.dp(a, 18);
        card.setPadding(pad, Ui.dp(a, 14), pad, Ui.dp(a, 14));
        card.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surface, 14, p.divider, 1));

        /* 先转圈再写字：只有一行字的话，用户分不出是在算还是已经卡死 */
        spin = new Spin(a, Spin.colorOf(a, p), 2.6f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.dp(a, 26), Ui.dp(a, 26));
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        sp.bottomMargin = Ui.dp(a, 10);
        card.addView(spin, sp);

        label = Ui.tv(a, "", 13.5f, p.text, true);
        label.setGravity(Gravity.CENTER);
        card.addView(label);

        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgress(0);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(a, 180), Ui.dp(a, 4));
        bp.topMargin = Ui.dp(a, 10);
        card.addView(bar, bp);

        percent = Ui.tv(a, "", 11.5f, p.textSub, false);
        percent.setGravity(Gravity.CENTER);
        percent.setPadding(0, Ui.dp(a, 7), 0, 0);
        card.addView(percent);

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.CENTER;
        layer.addView(card, cp);
        host.addView(layer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** 纯文字态：还不知道总量时用。 */
    public void show(String text) {
        cancelled = false;
        label.setText(text);
        percent.setText("");
        bar.setProgress(0);
        layer.setVisibility(View.VISIBLE);
        layer.bringToFront();
        if (spin != null) spin.resume();
    }

    /** 进度态：已加载 done / 总量 total，自动算百分比。 */
    public void progress(String text, int done, int total) {
        cancelled = false;
        label.setText(text);
        if (total > 0) {
            int pct = (int) Math.min(100L, Math.round(done * 100.0 / total));
            percent.setText(fmt(done) + " / " + fmt(total) + "（" + pct + "%）");
            bar.setProgress((int) Math.min(1000L, Math.round(done * 1000.0 / total)));
        } else {
            percent.setText(fmt(done));
            bar.setProgress(0);
        }
        layer.setVisibility(View.VISIBLE);
        layer.bringToFront();
        if (spin != null) spin.resume();
    }

    public void hide() {
        layer.setVisibility(View.GONE);
        if (spin != null) spin.pause();
    }

    public boolean visible() { return layer.getVisibility() == View.VISIBLE; }

    /** 用户在浮层上点了取消（部分长任务才给取消）。 */
    public void cancel() { cancelled = true; }

    public boolean cancelled() { return cancelled; }

    private static String fmt(int n) {
        String s = String.valueOf(n);
        StringBuilder b = new StringBuilder();
        int c = 0;
        for (int i = s.length() - 1; i >= 0; i--) {
            b.append(s.charAt(i));
            if (++c % 3 == 0 && i > 0) b.append(',');
        }
        return b.reverse().toString();
    }

    /** 给一个页面找可挂浮层的宿主：优先内容根，其次 decorView。 */
    public static ViewGroup hostOf(Activity a) {
        ViewGroup root = (ViewGroup) a.findViewById(android.R.id.content);
        if (root != null) return root;
        return (ViewGroup) a.getWindow().getDecorView();
    }

    public static LoadingGate attach(Activity a, Palette p) {
        return new LoadingGate(a, p, hostOf(a));
    }

    /** 统一的百分比文字，给不方便用浮层的行内文字复用。 */
    public static String line(Context c, String prefix, int done, int total) {
        int pct = total <= 0 ? 0 : (int) Math.min(100L, Math.round(done * 100.0 / total));
        return prefix + "  " + done + " / " + total + "（" + pct + "%）";
    }

    /** 静态卡片底色，三套风格都不会白底黑字看不清。 */
    static int solid(Palette p) { return p.surface == 0 ? Color.TRANSPARENT : p.surface; }
}
