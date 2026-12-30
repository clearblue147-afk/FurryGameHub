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
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 新春风格的独立版式。
 *
 * 这里不是给薄荷/玻璃换颜色：页头、卡片、列表、筛选片、按钮、键值行全部换了一套
 * 结构——卷首题签、朱砂竖签、双线金边、无圆角纸片、竹简式列表、方形印章片。
 * 所有尺寸都按当前屏幕密度重算，横竖屏、平板和折叠屏共用同一套规则。
 */
public final class SpringPages {

    private SpringPages() {
    }

    public static LinearLayout body(FrameLayout host, Activity a, Palette p, LayoutCfg cfg) {
        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.col(a);
        int pad = SpringStyle.dp(a, Math.max(16, cfg.pad * 0.86f));
        /* 侧栏已经自己吃掉左右系统 inset；底栏模式才需要页面再让左右。 */
        int sideL = cfg.rail ? 0 : SystemBars.left();
        int sideR = cfg.rail ? 0 : SystemBars.right();
        col.setPadding(pad + sideL, SpringStyle.dp(a, 10) + SystemBars.top(),
                SpringStyle.dp(a, 16) + sideR,
                SpringStyle.dp(a, 30) + SystemBars.bottom());
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        host.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        /* 入场动效：子页以前完全没有，只有主界面有；这里挂在滚动容器上，
           只做一次位移 + 淡入，不额外加绘制层，也不改排版。 */
        enterLater(sv, a);
        attachPattern(host);
        return col;
    }

    public static Pages.PageShell shell(FrameLayout host, Activity a, Palette p, LayoutCfg cfg) {
        Pages.PageShell s = new Pages.PageShell();
        int sideL = cfg.rail ? 0 : SystemBars.left();
        int sideR = cfg.rail ? 0 : SystemBars.right();
        s.root = Ui.col(a);
        s.root.setPadding(SpringStyle.dp(a, Math.max(16, cfg.pad * 0.86f)) + sideL,
                SpringStyle.dp(a, 8) + SystemBars.top(),
                SpringStyle.dp(a, 16) + sideR, 0);
        host.addView(s.root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        s.header = Ui.col(a);
        s.root.addView(s.header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        BounceScrollView sv = new BounceScrollView(a);
        s.scroll = sv;
        sv.setVerticalScrollBarEnabled(false);
        s.body = Ui.col(a);
        s.body.setPadding(0, 0, 0, SpringStyle.dp(a, 34) + SystemBars.bottom());
        sv.addView(s.body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        s.root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        enterLater(s.root, a);
        attachPattern(host);
        return s;
    }

    /**
     * 新春的窗棂角线：只画四个角的短线（见 {@link SpringStyle.Pattern}），
     * 以前只在主界面有（`SpringStyle.install` 里加在内容下面），子页整片素纸。
     * 这里铺在页面容器上，不挡点击（View 本身不可点），也不改任何排版。
     */
    private static void attachPattern(android.widget.FrameLayout host) {
        if (host == null) return;
        try {
            if (host.findViewWithTag("fgh_spring_pattern") != null) return;
            SpringStyle.Pattern pattern = new SpringStyle.Pattern(host.getContext());
            pattern.setClickable(false);
            pattern.setFocusable(false);
            pattern.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            host.addView(pattern, new android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SpringPages"); }
    }

    /** 页面根第一次量出尺寸后再跑入场动效，避免以左上角为轴心乱缩。 */
    private static void enterLater(final View root, final Activity a) {
        if (root == null || a == null) return;
        root.post(new Runnable() {
            @Override public void run() {
                try {
                    float f = com.clearblue.furrygamehub.LocaleHelper.animFactor(a);
                    if (f <= 0f) return;   /* 关掉动效就真的不动，别留个半速动画 */
                    SpringStyle.enterPage(root, a, f);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SpringPages"); }
            }
        });
    }

    /** 卷首：左侧一条朱砂书脊，右侧大标题与说明；版式留白不对称，不再堆徽章和英文小字。 */
    public static void header(Activity a, Palette p, LinearLayout col, CharSequence title, CharSequence sub) {
        FrameLayout head = new FrameLayout(a);
        LinearLayout text = Ui.col(a);
        text.setPadding(SpringStyle.dp(a, 22), SpringStyle.dp(a, 6),
                SpringStyle.dp(a, 46), SpringStyle.dp(a, 16));

        TextView t = Ui.tv(a, title, 27, SpringStyle.ink(a), true);
        t.setTypeface(SpringStyle.typeface(a, true));
        t.setLetterSpacing(0.09f);
        text.addView(t);

        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(a, sub, 11.5f, SpringStyle.subInk(a), false);
            s.setTypeface(SpringStyle.typeface(a, false));
            s.setLineSpacing(SpringStyle.dp(a, 4), 1.06f);
            s.setPadding(0, SpringStyle.dp(a, 6), 0, 0);
            text.addView(s);
        }
        head.addView(text, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View spine = new View(a);
        spine.setBackgroundColor(SpringStyle.accent(a));
        FrameLayout.LayoutParams spineLp = new FrameLayout.LayoutParams(
                SpringStyle.dp(a, 5), SpringStyle.dp(a, 64));
        spineLp.gravity = Gravity.START | Gravity.TOP;
        spineLp.topMargin = SpringStyle.dp(a, 8);
        head.addView(spine, spineLp);

        TextView seal = Ui.tv(a, "春", 9, SpringStyle.onAccent(a), true);
        seal.setGravity(Gravity.CENTER);
        seal.setTypeface(SpringStyle.typeface(a, true));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SpringStyle.accent(a));
        bg.setCornerRadius(SpringStyle.dp(a, 1));
        bg.setStroke(Math.max(1, SpringStyle.dp(a, 0.8f)), SpringStyle.gold(a));
        seal.setBackground(bg);
        seal.setAlpha(0.86f);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                SpringStyle.dp(a, 22), SpringStyle.dp(a, 22));
        slp.gravity = Gravity.END | Gravity.TOP;
        slp.topMargin = SpringStyle.dp(a, 8);
        slp.rightMargin = SpringStyle.dp(a, 4);
        head.addView(seal, slp);

        View line = new View(a);
        line.setBackgroundColor(SpringStyle.goldSoft(a));
        FrameLayout.LayoutParams lineLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 1));
        lineLp.gravity = Gravity.BOTTOM;
        lineLp.leftMargin = SpringStyle.dp(a, 22);
        head.addView(line, lineLp);

        col.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(Ui.spacer(a, 12));
    }

    public static void sectionTitle(Activity a, Palette p, LinearLayout col, CharSequence title) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(SpringStyle.dp(a, 2), SpringStyle.dp(a, 15),
                SpringStyle.dp(a, 2), SpringStyle.dp(a, 9));
        View diamond = new View(a);
        diamond.setBackgroundColor(SpringStyle.accent(a));
        row.addView(diamond, new LinearLayout.LayoutParams(
                SpringStyle.dp(a, 4), SpringStyle.dp(a, 4)));
        TextView t = Ui.tv(a, title, 14, SpringStyle.ink(a), true);
        t.setTypeface(SpringStyle.typeface(a, true));
        t.setLetterSpacing(0.14f);
        t.setPadding(SpringStyle.dp(a, 9), 0, SpringStyle.dp(a, 10), 0);
        row.addView(t);
        View rule = new View(a);
        rule.setBackgroundColor(SpringStyle.divider(a));
        row.addView(rule, new LinearLayout.LayoutParams(0, SpringStyle.dp(a, 1), 1f));
        col.addView(row);
    }

    public static LinearLayout card(Activity a, Palette p) {
        LinearLayout c = Ui.col(a);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{SpringStyle.paperTop(a), SpringStyle.surface(a)});
        bg.setCornerRadius(0f);
        bg.setStroke(0, 0x00000000);
        c.setBackground(bg);
        c.setPadding(SpringStyle.dp(a, 18), SpringStyle.dp(a, 16),
                SpringStyle.dp(a, 14), SpringStyle.dp(a, 18));
        c.setElevation(0f);
        return c;
    }

    public static LinearLayout listRow(Activity a, Palette p, int iconRes, CharSequence title, CharSequence sub) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(SpringStyle.dp(a, 4), SpringStyle.dp(a, 10),
                SpringStyle.dp(a, 4), SpringStyle.dp(a, 10));
        if (iconRes != 0) {
            ImageView iv = new ImageView(a);
            iv.setImageResource(iconRes);
            iv.setColorFilter(SpringStyle.accent(a));
            r.addView(iv, new LinearLayout.LayoutParams(SpringStyle.dp(a, 20), SpringStyle.dp(a, 20)));
            r.addView(Ui.hspacer(a, 10));
        }
        LinearLayout text = Ui.col(a);
        TextView t = Ui.tv(a, title, 13.5f, SpringStyle.ink(a), true);
        t.setTypeface(SpringStyle.typeface(a, true));
        text.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(a, sub, 10.5f, SpringStyle.subInk(a));
            s.setPadding(0, SpringStyle.dp(a, 2), 0, 0);
            text.addView(s);
        }
        r.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = Ui.tv(a, "→", 12, SpringStyle.gold(a), false);
        arrow.setPadding(0, 0, SpringStyle.dp(a, 2), 0);
        r.addView(arrow);

        View line = new View(a);
        line.setBackgroundColor(SpringStyle.divider(a));
        r.setTag(line);
        LinearLayout wrap = Ui.col(a);
        wrap.addView(r, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.8f));
        lineLp.leftMargin = SpringStyle.dp(a, iconRes != 0 ? 34 : 4);
        wrap.addView(line, lineLp);
        return wrap;
    }

    public static LinearLayout chip(Activity a, Palette p, CharSequence text, boolean selected) {
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER);
        c.setPadding(SpringStyle.dp(a, 11), SpringStyle.dp(a, 5),
                SpringStyle.dp(a, 11), SpringStyle.dp(a, 5));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? SpringStyle.accent(a) : SpringStyle.chip(a));
        bg.setCornerRadius(SpringStyle.dp(a, 2));
        bg.setStroke(Math.max(1, SpringStyle.dp(a, 0.8f)),
                selected ? SpringStyle.gold(a) : SpringStyle.divider(a));
        c.setBackground(bg);
        TextView t = Ui.tv(a, text, 11, selected ? SpringStyle.onAccent(a) : SpringStyle.chipText(a), selected);
        t.setTypeface(SpringStyle.typeface(a, selected));
        c.addView(t);
        return c;
    }

    public static TextView button(Activity a, Palette p, CharSequence text, boolean filled) {
        TextView b = Ui.tv(a, text, 12.5f,
                filled ? SpringStyle.onAccent(a) : SpringStyle.accent(a), true);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(SpringStyle.typeface(a, true));
        b.setPadding(SpringStyle.dp(a, 16), SpringStyle.dp(a, 9),
                SpringStyle.dp(a, 16), SpringStyle.dp(a, 9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(filled ? SpringStyle.accent(a) : 0x00000000);
        bg.setCornerRadius(SpringStyle.dp(a, 2));
        bg.setStroke(Math.max(1, SpringStyle.dp(a, 1f)), SpringStyle.gold(a));
        b.setBackground(bg);
        return b;
    }

    /** 标签片：新春版不带薄荷绿色的自绘图标，改用朱砂小方点，选中时整片压朱砂。 */
    public static LinearLayout tagChip(Activity a, Palette p, CharSequence text, int count,
                                       boolean selected, boolean clickable) {
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(SpringStyle.dp(a, 10), SpringStyle.dp(a, 6),
                SpringStyle.dp(a, 11), SpringStyle.dp(a, 6));
        c.setMinimumHeight(SpringStyle.dp(a, 34));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(SpringStyle.dp(a, 2));
        bg.setColor(selected ? SpringStyle.accent(a) : SpringStyle.chip(a));
        bg.setStroke(Math.max(1, SpringStyle.dp(a, 0.8f)),
                selected ? SpringStyle.gold(a) : SpringStyle.divider(a));
        c.setBackground(bg);
        View dot = new View(a);
        dot.setBackgroundColor(selected ? SpringStyle.onAccent(a) : SpringStyle.accent(a));
        c.addView(dot, new LinearLayout.LayoutParams(
                SpringStyle.dp(a, 3), SpringStyle.dp(a, 3)));
        c.addView(Ui.hspacer(a, 7));
        TextView tv = Ui.tv(a, text, 11.5f,
                selected ? SpringStyle.onAccent(a) : SpringStyle.chipText(a), selected);
        tv.setSingleLine(true);
        tv.setTypeface(SpringStyle.typeface(a, selected));
        c.addView(tv);
        if (count >= 0) {
            TextView n = Ui.tv(a, String.valueOf(count), 10,
                    selected ? SpringStyle.onAccent(a) : SpringStyle.gold(a));
            n.setAlpha(0.9f);
            c.addView(Ui.hspacer(a, 5));
            c.addView(n);
        }
        if (clickable) Pages.tap(a, c, 2f, p);
        return c;
    }

    /** 列表里的轻标签：朱砂小方点 + 墨色小字，不铺底板、不出绿色。 */
    public static LinearLayout tagInline(Activity a, Palette p, CharSequence text) {
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(a);
        dot.setBackgroundColor(SpringStyle.gold(a));
        c.addView(dot, new LinearLayout.LayoutParams(
                SpringStyle.dp(a, 3), SpringStyle.dp(a, 3)));
        c.addView(Ui.hspacer(a, 6));
        c.addView(Ui.tv(a, text, 11, SpringStyle.subInk(a)));
        return c;
    }

    /** 键值行改成上下结构：上面小号朱砂标签，下面墨色正文，更像谱录条目。 */
    public static LinearLayout kv(Activity a, Palette p, CharSequence k, CharSequence v) {
        LinearLayout col = Ui.col(a);
        col.setPadding(SpringStyle.dp(a, 4), SpringStyle.dp(a, 8),
                SpringStyle.dp(a, 4), SpringStyle.dp(a, 8));
        TextView key = Ui.tv(a, k, 9.5f, SpringStyle.accent(a), true);
        key.setLetterSpacing(0.1f);
        key.setTypeface(SpringStyle.typeface(a, true));
        col.addView(key);
        TextView val = Ui.tv(a, v, 12.5f, SpringStyle.ink(a), false);
        val.setTypeface(SpringStyle.typeface(a, false));
        val.setPadding(0, SpringStyle.dp(a, 2), 0, 0);
        col.addView(val);
        View line = new View(a);
        line.setBackgroundColor(SpringStyle.divider(a));
        col.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.8f)));
        return col;
    }
}
