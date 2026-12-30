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
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 液态玻璃专用页面排版。与薄荷的 Pages 分开：边距、圆角、页头、区块、卡片、列表行全部独立。 */
public final class GlassPages {
    private GlassPages() {}

    public static Pages.PageShell shell(FrameLayout host, Activity a, Palette p, LayoutCfg cfg) {
        Pages.PageShell s = new Pages.PageShell();
        s.root = Ui.col(a);
        /* iOS 大标题页：左右 18dp，顶部比薄荷更松，内容贴近底部浮层 */
        s.root.setPadding(Ui.dp(a, 18) + SystemBars.left(),
                Ui.dp(a, 14) + SystemBars.top(),
                Ui.dp(a, 18) + SystemBars.right(), 0);
        host.addView(s.root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        s.header = Ui.col(a);
        s.root.addView(s.header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        BounceScrollView sv = new BounceScrollView(a);
        s.scroll = sv;
        s.body = Ui.col(a);
        s.body.setPadding(0, 0, 0, Ui.dp(a, cfg.rail ? 16 : 112));
        sv.addView(s.body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinePullRefresh refresh = new LinePullRefresh(a, p, sv);
        s.root.addView(refresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return s;
    }

    public static LinearLayout body(FrameLayout host, Activity a, Palette p, LayoutCfg cfg) {
        ScrollView sv = Ui.scroll(a);
        LinearLayout col = Ui.col(a);
        col.setPadding(Ui.dp(a, 18) + SystemBars.left(),
                Ui.dp(a, 10) + SystemBars.top(),
                Ui.dp(a, 18) + SystemBars.right(), Ui.dp(a, cfg.rail ? 22 : 104));
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinePullRefresh refresh = new LinePullRefresh(a, p, sv);
        host.addView(refresh, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return col;
    }

    /** 浅色文字直接压在森林壁纸上会糊；给玻璃页头一层很轻的方向性文字阴影。 */
    /** 玻璃态下给整棵视图里的文字统一垫一层柔和阴影，壁纸上直接放的标题也不会糊成一片。 */
    public static void legibleTree(Activity a, Palette p, View root) {
        if (root == null || !GlassStyle.on(a)) return;
        try {
            if (root instanceof TextView) legible(a, p, (TextView) root);
            if (root instanceof android.view.ViewGroup) {
                android.view.ViewGroup g = (android.view.ViewGroup) root;
                for (int i = 0; i < g.getChildCount(); i++) legibleTree(a, p, g.getChildAt(i));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPages"); }
    }

    public static void legible(Activity a, Palette p, TextView t) {
        /* 输入框里的字要「清」，加一层阴影反而像没对上焦；提示文字本来就浅，也不描。 */
        if (t instanceof android.widget.EditText) return;
        t.setShadowLayer(Ui.dp(a, 4), 0, Ui.dp(a, 1),
                p.dark ? 0xCC000000 : 0xB8FFFFFF);
    }

    public static void header(Activity a, Palette p, LinearLayout col, CharSequence title, CharSequence sub) {
        /* 小号状态行 + 大标题，模拟 iOS 的大标题层级；不使用薄荷的 27sp 标题 */
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView eyebrow = Ui.tv(a, "FURRY GAME HUB", 10.5f, p.primary, true);
        eyebrow.setLetterSpacing(0.14f);
        top.addView(eyebrow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(top);

        TextView t = Ui.tv(a, title, 31, p.text, true);
        t.setLetterSpacing(-0.035f);
        t.setPadding(0, Ui.dp(a, 7), 0, 0);
        legible(a, p, t);
        col.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(a, sub, 13.5f, p.text, true);
            s.setAlpha(0.88f);
            s.setPadding(0, Ui.dp(a, 4), 0, 0);
            legible(a, p, s);
            col.addView(s);
        }
        col.addView(Ui.spacer(a, 22));
    }

    public static void sectionTitle(Activity a, Palette p, LinearLayout col, CharSequence title) {
        col.addView(Ui.spacer(a, 15));
        TextView t = Ui.tv(a, title, 12.5f, p.text, true);
        t.setLetterSpacing(0.09f);
        t.setAllCaps(false);
        legible(a, p, t);
        col.addView(t);
        col.addView(Ui.spacer(a, 10));
    }

    public static LinearLayout card(Activity a, Palette p) {
        LinearLayout c = Ui.col(a);
        c.setBackground(GlassStyle.panel(a, 24));
        c.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        c.setElevation(Ui.dp(a, 3));
        c.setClipToOutline(true);
        return c;
    }

    public static LinearLayout listRow(Activity a, Palette p, int iconRes, CharSequence title, CharSequence sub) {
        LinearLayout r = Ui.row(a);
        r.setMinimumHeight(Ui.dp(a, sub != null && sub.length() > 0 ? 78 : 62));
        r.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        if (iconRes != 0) {
            ImageView iv = new ImageView(a);
            iv.setImageResource(iconRes);
            r.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 42)));
            r.addView(Ui.hspacer(a, 12));
        }
        LinearLayout t = Ui.col(a);
        t.addView(Ui.tv(a, title, 15, p.text, true));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(a, sub, 12.5f, p.textSub);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            t.addView(s);
        }
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setBackground(GlassStyle.row(a, p.primary));
        return r;
    }

    public static LinearLayout chip(Activity a, Palette p, CharSequence text, boolean selected) {
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER);
        c.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
        c.setMinimumHeight(Ui.dp(a, 38));
        if (selected) {
            android.graphics.drawable.GradientDrawable d = GlassStyle.button(a, p.primary, true);
            d.setCornerRadius(Ui.dp(a, 24));
            c.setBackground(d);
        } else {
            c.setBackground(GlassStyle.row(a, p.primary));
        }
        c.addView(Ui.tv(a, text, 13, selected ? p.text : p.textSub, selected));
        Ui.clickable(a, c, p, 24);
        return c;
    }

    /** 玻璃标签：薄玻璃胶囊，不再使用薄荷的彩色 TagIconView。 */
    public static LinearLayout tagChip(Activity a, Palette p, CharSequence text, int count,
                                       boolean selected, boolean clickable) {
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(Ui.dp(a, 13), Ui.dp(a, 8), Ui.dp(a, 13), Ui.dp(a, 8));
        c.setMinimumHeight(Ui.dp(a, 38));
        c.setBackground(selected ? GlassStyle.selection(a, 19) : GlassStyle.row(a, p.primary));
        TextView tv = Ui.tv(a, text, 12.5f, selected ? p.text : p.text, selected);
        tv.setSingleLine(true);
        c.addView(tv);
        if (count >= 0) {
            TextView n = Ui.tv(a, String.valueOf(count), 11, p.textSub);
            c.addView(Ui.hspacer(a, 7));
            c.addView(n);
        }
        if (clickable) Ui.glassPress(a, c);
        return c;
    }

    /** 列表中不占底板的轻标签：只留一个冷色小点 + 文字。 */
    public static LinearLayout tagInline(Activity a, Palette p, CharSequence text) {
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(a);
        dot.setBackground(Ui.bg(a, p.primary, 3));
        c.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 5), Ui.dp(a, 5)));
        c.addView(Ui.hspacer(a, 6));
        c.addView(Ui.tv(a, text, 11.5f, p.textSub));
        return c;
    }

    public static TextView button(Activity a, Palette p, CharSequence text, boolean filled) {
        TextView b = Ui.tv(a, text, 14, p.text, filled);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(a, 20), Ui.dp(a, 12), Ui.dp(a, 20), Ui.dp(a, 12));
        b.setMinHeight(Ui.dp(a, 48));
        b.setBackground(GlassStyle.button(a, p.primary, filled));
        b.setElevation(Ui.dp(a, 2));
        b.setClickable(true);
        b.setFocusable(true);
        Ui.glassPress(a, b);
        return b;
    }
}
