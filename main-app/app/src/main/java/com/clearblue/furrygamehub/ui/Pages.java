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

import java.util.List;

/** 页面分发与共用组件（标题、卡片、列表行、筛选片、网格、按钮、分类名）。 */
public final class Pages {

    public interface Host {
        void openTab(int index);
    }

    public static final int TAB_HOME = 0;
    public static final int TAB_APPS = 1;
    public static final int TAB_AI = 2;
    public static final int TAB_FURRY = 3;
    public static final int TAB_PLUGINS = 4;
    public static final int TAB_SETTINGS = 5;
    /** 第 7 项原来是「关于」，现在换成「个人」；TAB_ABOUT 保留别名指同一序号，避免旧调用点失效。 */
    public static final int TAB_ME = 6;
    /** 第 8 项：用户（公开名片搜索与随机推荐）。 */
    public static final int TAB_USERS = 7;
    public static final int TAB_ABOUT = TAB_ME;

    private Pages() {
    }

    /**
     * 造一页。任何一页在构建时抛异常都不许把整个界面带崩：
     * 写一份崩溃记录（含出错页标识），然后给一张「这一页没打开」的兜底卡片，点一下重来即可。
     * 这一层是最后一道网，页面内部该 catch 的地方仍然各自 catch。
     */
    public static View build(Activity a, Palette p, LayoutCfg cfg, int tab, Host host) {
        try {
            return buildOrThrow(a, p, cfg, tab, host);
        } catch (Throwable t) {
            try {
                com.clearblue.furrygamehub.core.CrashLog.write(a, Thread.currentThread(), t);
            } catch (Throwable ignored) {}
            try {
                return brokenPage(a, p, tab, t);
            } catch (Throwable ignored) {
                return new android.widget.FrameLayout(a);
            }
        }
    }

    /** 兜底页：说明哪一页没打开、给个能点的重来，顺带把异常类名露出来（不露整条堆栈）。 */
    private static View brokenPage(Activity a, Palette p, int tab, Throwable t) {
        FrameLayout root = new FrameLayout(a);
        ScrollView sv = Ui.scroll(a);
        LinearLayout col = Ui.col(a);
        int pad = Ui.dp(a, 18);
        col.setPadding(pad + SystemBars.left(), pad + SystemBars.top(), pad + SystemBars.right(), pad);
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        /* 顺序必须和 TAB_* 常量一致：0 主页 / 1 应用 / 2 字海 / 3 兽库 / 4 插件 / 5 设置 / 6 个人 / 7 用户。
           之前少写了一项、后面整体错位，兜底页会报错栏目名（比如设置页说成「个人」）。 */
        String names = "主页,应用,字海,兽库,插件,设置,个人,用户";
        String which = String.valueOf(tab);
        try {
            String[] arr = names.split(",");
            if (tab >= 0 && tab < arr.length) which = arr[tab];
        } catch (Throwable ignored) {}

        LinearLayout card = card(a, p);
        card.addView(Ui.tv(a, com.clearblue.furrygamehub.L10n.tr(a, "「" + which + "」这一页没打开",
                        "「" + which + "」這一頁沒開啟", "The \"" + which + "\" page did not open"),
                15f, p.text));
        card.addView(Ui.tv(a, com.clearblue.furrygamehub.L10n.tr(a,
                        "这页在组装界面时出了点问题，数据没有损坏。点下面的按钮重来一次，多半就好了。",
                        "這頁在組裝介面時出了點問題，資料沒有損壞。點下面的按鈕重來一次，多半就好了。",
                        "Something went wrong while building this page; your data is fine. "
                                + "Tap below to try again."),
                12.5f, p.textSub));
        String why = t == null ? "" : t.getClass().getSimpleName();
        if (why.length() > 0) {
            TextView tip = Ui.tv(a, com.clearblue.furrygamehub.L10n.tr(a, "原因类型：" + why,
                    "原因類型：" + why, "Kind: " + why), 11f, p.textSub);
            tip.setPadding(0, Ui.dp(a, 6), 0, 0);
            card.addView(tip);
        }
        TextView again = button(a, p, com.clearblue.furrygamehub.L10n.tr(a, "重来一次", "重來一次", "Try again"), true);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { ((Activity) v.getContext()).recreate(); } catch (Throwable ignored) {}
            }
        });
        LinearLayout wrap = Ui.col(a);
        wrap.setPadding(0, Ui.dp(a, 10), 0, 0);
        wrap.addView(again);
        card.addView(wrap);
        col.addView(card);
        return root;
    }

    private static View buildOrThrow(Activity a, Palette p, LayoutCfg cfg, int tab, Host host) {
        switch (tab) {
            case TAB_HOME:
                return new PageHome(a, p, cfg, host);
            case TAB_APPS:
                return new PageApps(a, p, cfg, host);
            case TAB_AI:
                return new PageAi(a, p, cfg, host);
            case TAB_FURRY:
                return new PageFurry(a, p, cfg, host);
            case TAB_PLUGINS:
                return new PagePlugins(a, p, cfg, host);
            case TAB_SETTINGS:
                return new PageSettings(a, p, cfg, host);
            case TAB_USERS:
                return new PageUsers(a, p, cfg, host);
            default:
                return new PageMe(a, p, cfg, host);
        }
    }

    /** 页面主体：滚动容器 + 纵向内容列（已按当前排版比例留出边距）。 */
    public static LinearLayout body(FrameLayout host, Activity a, Palette p, LayoutCfg cfg) {
        if (SpringStyle.on(a)) return SpringPages.body(host, a, p, cfg);
        if (GlassStyle.on(a)) return GlassPages.body(host, a, p, cfg);
        ScrollView sv = Ui.scroll(a);
        LinearLayout col = Ui.col(a);
        col.setPadding(Ui.dp(a, cfg.pad) + SystemBars.left(),
                Ui.dp(a, cfg.pad * 0.8f) + SystemBars.top(),
                Ui.dp(a, cfg.pad) + SystemBars.right(), Ui.dp(a, cfg.pad));
        sv.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinePullRefresh refresh = new LinePullRefresh(a, p, sv);
        host.addView(refresh, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return col;
    }

    /** 页面外壳的三段结构：根容器 / 固定页头 / 可回弹的滚动内容列。 */
    public static class PageShell {
        public LinearLayout root;
        public LinearLayout header;
        public LinearLayout body;
        public BounceScrollView scroll;
    }

    /**
     * 页面外壳：页头固定在顶部不随滚动移动，内容区使用带边缘回弹的滚动容器。
     */
    public static PageShell shell(FrameLayout host, Activity a, Palette p, LayoutCfg cfg) {
        if (SpringStyle.on(a)) return SpringPages.shell(host, a, p, cfg);
        if (GlassStyle.on(a)) return GlassPages.shell(host, a, p, cfg);
        PageShell s = new PageShell();
        s.root = Ui.col(a);
        s.root.setPadding(Ui.dp(a, cfg.pad) + SystemBars.left(),
                Ui.dp(a, cfg.pad * 0.8f) + SystemBars.top(),
                Ui.dp(a, cfg.pad) + SystemBars.right(), 0);
        host.addView(s.root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        s.header = Ui.col(a);
        s.root.addView(s.header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        BounceScrollView sv = new BounceScrollView(a);
        s.scroll = sv;
        s.body = Ui.col(a);
        s.body.setPadding(0, 0, 0, Ui.dp(a, cfg.pad));
        sv.addView(s.body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinePullRefresh refresh = new LinePullRefresh(a, p, sv);
        s.root.addView(refresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return s;
    }

    public static void header(Activity a, Palette p, LinearLayout col, CharSequence title, CharSequence sub) {
        if (SpringStyle.on(a)) { SpringPages.header(a, p, col, title, sub); return; }
        if (GlassStyle.on(a)) {
            GlassPages.header(a, p, col, title, sub);
            return;
        }
        /* 页头字号跟着屏宽走：320dp 这类小屏 27sp 会顶到右边，压到 24sp */
        int titleSp = a.getResources().getDisplayMetrics().widthPixels < Ui.dp(a, 360) ? 24 : 27;
        col.addView(Ui.tv(a, title, titleSp, p.text, true));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(a, sub, 13, p.textSub);
            s.setPadding(0, Ui.dp(a, 5), 0, 0);
            col.addView(s);
        }
        col.addView(Ui.spacer(a, 14));
    }

    public static void sectionTitle(Activity a, Palette p, LinearLayout col, CharSequence title) {
        if (SpringStyle.on(a)) { SpringPages.sectionTitle(a, p, col, title); return; }
        if (GlassStyle.on(a)) {
            GlassPages.sectionTitle(a, p, col, title);
            return;
        }
        /* 分组标题上下留白：上一组最后一行不再挂虚线，靠这点空白分组才看得出来 */
        col.addView(Ui.spacer(a, 12));
        col.addView(Ui.tv(a, title, 16, p.text, true));
        col.addView(Ui.spacer(a, 8));
    }

    /**
     * 卡片底色：三套风格各走自己的令牌。
     * 以前很多页面只判断了玻璃和薄荷，新春风格下会掉出一块薄荷色圆角卡片落在宣纸上，
     * 所以统一收口到这里，页面只调这一个方法就够。
     */
    public static android.graphics.drawable.Drawable cardBg(Activity a, Palette p, float r) {
        if (SpringStyle.on(a)) return SpringStyle.panel(a, Math.min(r, 4f));
        if (GlassStyle.on(a)) return GlassStyle.panel(a, r);
        return Ui.bg(a, p.surface, r);
    }

    /** 输入框 / 次级块的底色。 */
    public static android.graphics.drawable.Drawable fieldBg(Activity a, Palette p, float r) {
        if (SpringStyle.on(a)) return SpringStyle.fill(a, SpringStyle.chip(a), r);
        if (GlassStyle.on(a)) return GlassStyle.row(a, p.primary);
        return Ui.bg(a, p.primary, r);
    }

    /**
     * 按压反馈：任何能点的块都过一遍这里。
     * 薄荷＝水面涟漪；玻璃＝缩小+提亮；新春＝压暗一层宣纸色（不出现薄荷绿）。
     */
    public static void tap(Activity a, View v, float r) {
        tap(a, v, r, null);
    }

    public static void tap(Activity a, View v, float r, Palette p) {
        if (v == null) return;
        if (SpringStyle.on(a)) {
            android.graphics.drawable.Drawable base = v.getBackground();
            if (base instanceof android.graphics.drawable.RippleDrawable) {
                /* 页面别处套过薄荷涟漪的话，换成新春的按压色，别在宣纸上冒绿光 */
                v.setBackground(Ui.pressTint(a, r, SpringStyle.dark(a) ? 0x33E8D9B8 : 0x2BB23A2E));
                return;
            }
            android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
            android.graphics.drawable.GradientDrawable pressed = SpringStyle.fill(a,
                    SpringStyle.dark(a) ? 0x33241F18 : 0x22A97832, r);
            sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
            if (base != null) sl.addState(new int[0], base);
            v.setBackground(sl);
            return;
        }
        if (GlassStyle.on(a)) {
            GlassTouch.install(v);
            return;
        }
        android.graphics.drawable.Drawable base = v.getBackground();
        if (base == null) return;
        v.setBackground(Ui.ripple(a, base, p == null || p.dark ? 0x33FFFFFF : 0x3316B98C));
    }

    /** 新春风格的大标题：换宋体、朱砂色；其它风格原样返回。 */
    public static TextView titleText(Activity a, TextView t) {
        if (t == null) return null;
        if (SpringStyle.on(a)) {
            t.setTypeface(SpringStyle.typeface(a, true));
            t.setTextColor(SpringStyle.accent(a));
        }
        return t;
    }

    public static LinearLayout card(Activity a, Palette p) {
        if (SpringStyle.on(a)) return SpringPages.card(a, p);
        if (GlassStyle.on(a)) return GlassPages.card(a, p);
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.bg(a, p.surface, 8));
        c.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        return c;
    }

    public static LinearLayout listRow(Activity a, Palette p, int iconRes, CharSequence title, CharSequence sub) {
        if (SpringStyle.on(a)) return SpringPages.listRow(a, p, iconRes, title, sub);
        if (GlassStyle.on(a)) return GlassPages.listRow(a, p, iconRes, title, sub);
        LinearLayout r = Ui.row(a);
        r.setMinimumHeight(Ui.rowMinHeight(a, sub != null && sub.length() > 0));
        r.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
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
        /* 只给底色，不设 setClickable：放进 ListView 时行若可点会吃掉点击事件，
           导致列表的条目点击监听收不到事件（表现就是「点了没反应」）。 */
        Ui.rowSurface(a, r, p, 12);
        return r;
    }

    public static LinearLayout chip(Activity a, Palette p, CharSequence text, boolean selected) {
        if (SpringStyle.on(a)) return SpringPages.chip(a, p, text, selected);
        if (GlassStyle.on(a)) return GlassPages.chip(a, p, text, selected);
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER);
        c.setPadding(Ui.dp(a, 13), Ui.dp(a, 7), Ui.dp(a, 13), Ui.dp(a, 7));
        c.setMinimumHeight(Ui.dp(a, 36));
        c.setBackground(Ui.bgStroke(a, selected ? p.primary : p.chipBg, 20, selected ? p.primary : p.divider, 1));
        c.addView(Ui.tv(a, text, 13, selected ? p.onPrimary : p.text, selected));
        Ui.clickable(a, c, p, 20);
        return c;
    }

    /**
     * 带图案的标签片：左边是自绘图形，右边是名称和可选数量。
     * 标签不再是纯文字胶囊；图形按标签语义取色，选中时只换底和字色，不破坏图标。
     */
    /** 列表里的轻量标签：只留图标和文字，不加底板，避免卡片里再套卡片。 */
    public static LinearLayout tagInline(Activity a, Palette p, String key, CharSequence text) {
        if (GlassStyle.on(a)) return GlassPages.tagInline(a, p, text);
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        TagIconView icon = new TagIconView(a);
        icon.setTag(key);
        c.addView(icon, new LinearLayout.LayoutParams(Ui.dp(a, 14), Ui.dp(a, 14)));
        c.addView(Ui.hspacer(a, 4));
        c.addView(Ui.tv(a, text, 11.5f, p.textSub));
        return c;
    }

    public static LinearLayout tagChip(Activity a, Palette p, String key, CharSequence text,
                                       int count, boolean selected, boolean clickable) {
        if (GlassStyle.on(a)) return GlassPages.tagChip(a, p, text, count, selected, clickable);
        LinearLayout c = Ui.row(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(Ui.dp(a, 9), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
        c.setMinimumHeight(Ui.dp(a, 38));
        c.setBackground(Ui.bgStroke(a, selected ? p.primary : p.chipBg, 9,
                selected ? p.primary : p.divider, 1));
        TagIconView icon = new TagIconView(a);
        icon.setTag(key);
        c.addView(icon, new LinearLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22)));
        c.addView(Ui.hspacer(a, 7));
        TextView tv = Ui.tv(a, text, 12.5f, selected ? p.onPrimary : p.text, selected);
        tv.setSingleLine(true);
        c.addView(tv);
        if (count >= 0) {
            TextView n = Ui.tv(a, String.valueOf(count), 11f,
                    selected ? p.onPrimary : p.textSub);
            n.setAlpha(selected ? 0.9f : 0.85f);
            c.addView(Ui.hspacer(a, 5));
            c.addView(n);
        }
        if (clickable) Ui.clickable(a, c, p, 9);
        return c;
    }

    public static TextView button(Activity a, Palette p, CharSequence text, boolean filled) {
        if (SpringStyle.on(a)) return SpringPages.button(a, p, text, filled);
        if (GlassStyle.on(a)) return GlassPages.button(a, p, text, filled);
        TextView b = Ui.tv(a, text, 14, filled ? p.onPrimary : p.text, filled);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
        b.setMinHeight(Ui.dp(a, 44));
        b.setBackground(Ui.ripple(a, Ui.bg(a, filled ? p.primary : p.surfaceAlt, 12),
                filled ? 0x40FFFFFF : 0x22000000));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** 把卡片按列数排布成网格，平板 / 折叠屏靠改变列数排版，而不是等比放大。 */
    public static void addGrid(Activity a, LinearLayout container, List<View> cells, int columns, int gapDp) {
        int cols = columns < 1 ? 1 : columns;
        int i = 0;
        while (i < cells.size()) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            for (int c = 0; c < cols; c++) {
                if (c > 0) row.addView(Ui.hspacer(a, gapDp));
                View v;
                if (i < cells.size()) {
                    v = cells.get(i);
                    i++;
                } else {
                    v = new View(a);
                }
                row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            container.addView(row);
            container.addView(Ui.spacer(a, gapDp));
        }
    }

    public static LinearLayout kv(Activity a, Palette p, CharSequence k, CharSequence v) {
        if (SpringStyle.on(a)) return SpringPages.kv(a, p, k, v);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.TOP);
        r.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
        TextView kt = Ui.tv(a, k, 12.5f, p.textSub);
        r.addView(kt, new LinearLayout.LayoutParams(Ui.dp(a, 72), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView vt = Ui.tv(a, v, 13, p.text);
        vt.setMaxLines(4);
        vt.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(vt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    /**
     * 分类归类：数据里的 category 有时写的是「视频」「社区」「商城」这类同义说法，
     * 或者是「游戏 · 休闲」这种带后缀的写法，这里统一收敛到游戏/工具/社交/其他/交易/资源六类，
     * 免得因为字面没对上就直接掉进「未分类」。
     */
    private static String catToken(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.length() == 0) return null;
        // VPN 专区沿用同一套「分类 + 标签」逻辑，但分类只按商业模式划分，独立于普通应用库。
        if (s.contains("免费 VPN") || s.contains("免費 VPN") || s.contains("Free VPN")) return "vpn-cat-free";
        if (s.contains("广告 VPN") || s.contains("廣告 VPN") || s.contains("Ads VPN")) return "vpn-cat-ads";
        if (s.contains("付费 VPN") || s.contains("付費 VPN") || s.contains("Paid VPN")) return "vpn-cat-paid";
        if (s.contains("游戏")) return "game";
        // 「特殊工具」也包含「工具」两个字，必须先判 special，否则会被吞成普通工具。
        if (s.contains("特殊工具") || s.contains("玩机") || s.contains("root") || s.contains("面具")) return "special";
        if (s.contains("工具")) return "tool";
        if (s.contains("社交")) return "social";
        if (s.contains("其他")) return "other";
        if (s.contains("交易")) return "trade";
        if (s.contains("资源")) return "resource";
        if (s.contains("视频") || s.contains("社区") || s.contains("直播")
                || s.contains("论坛") || s.contains("交友") || s.contains("聊天")) return "social";
        if (s.contains("商店") || s.contains("商城") || s.contains("市场") || s.contains("买卖")) return "trade";
        if (s.contains("下载") || s.contains("素材") || s.contains("图库")
                || s.contains("网盘") || s.contains("资料")) return "resource";
        return null;
    }

    public static CharSequence catLabel(Activity a, String raw) {
        if ("anime".equals(raw)) return L10n.tr(a, "二次元", "二次元", "Anime");
        if ("doujin".equals(raw)) return L10n.tr(a, "同人", "同人", "Doujin");
        if ("fanwork".equals(raw)) return L10n.tr(a, "二创", "二創", "Fan work");
        String k = catKey(raw);
        if ("vpn-cat-free".equals(k)) return L10n.tr(a, "免费 VPN", "免費 VPN", "Free VPN");
        if ("vpn-cat-ads".equals(k)) return L10n.tr(a, "广告 VPN", "廣告 VPN", "Ads VPN");
        if ("vpn-cat-paid".equals(k)) return L10n.tr(a, "付费 VPN", "付費 VPN", "Paid VPN");
        if ("game".equals(k)) return a.getString(R.string.cat_game);
        if ("tool".equals(k)) return a.getString(R.string.cat_tool);
        if ("special".equals(k)) return a.getString(R.string.cat_special);
        if ("social".equals(k)) return a.getString(R.string.cat_social);
        if ("other".equals(k)) return a.getString(R.string.cat_other);
        if ("trade".equals(k)) return a.getString(R.string.cat_trade);
        if ("resource".equals(k)) return a.getString(R.string.cat_resource);
        return a.getString(R.string.cat_none);
    }

    public static String catKey(String raw) {
        String k = catToken(raw);
        return k == null ? "none" : k;
    }

    private static final java.util.Map<String, String[]> TAG_NAMES = new java.util.HashMap<>();
    static {
        // 一级/二级基础标签
        put("all-ages", "全年龄", "全年齡", "All ages");
        put("adult", "成人向 18+", "成人向 18+", "Adult 18+");
        put("adult-contains", "含成人内容", "含成人內容", "Contains adult");
        put("adult-optional", "成人内容可选", "成人內容可選", "Optional adult");
        put("adult-low", "低概率成人触发", "低機率成人觸發", "Low-probability adult");
        put("adult-unknown", "成人分级待核", "成人分級待核", "Adult rating pending");
        put("audit-reviewed", "已审", "已審", "Reviewed");
        put("audit-pending", "未审", "未審", "Unreviewed");
        put("audit-archived", "已归档", "已封存", "Archived");
        put("vpn", "VPN", "VPN", "VPN");
        put("vpn-free", "免费/开源", "免費/開源", "Free/open source");
        put("vpn-ads", "免费+广告", "免費+廣告", "Free with ads");
        put("vpn-paid", "付费/订阅", "付費/訂閱", "Paid/subscription");
        put("cn-yes", "国内可下", "國內可下", "Available in China");
        put("cn-no", "国内不可下", "國內不可下", "Not in China");
        put("icon-fallback", "图标非原图标", "圖示非原圖示", "Placeholder icon");
        // 内容形态与语言
        put("content-anthro", "兽人", "獸人", "Anthro");
        put("content-bara", "壮兽/Bara", "壯獸/Bara", "Bara");
        put("content-feral", "纯兽", "純獸", "Feral");
        put("content-scalie", "鳞兽", "鱗獸", "Scalie");
        put("content-human", "含人类", "含人類", "Includes human");
        put("content-mixed", "混合种族", "混合種族", "Mixed species");
        put("lang-zh", "简中", "簡中", "Simplified Chinese");
        put("lang-tw", "繁中", "繁中", "Traditional Chinese");
        put("lang-en", "英语", "英語", "English");
        put("lang-ja", "日语", "日語", "Japanese");
        put("lang-ko", "韩语", "韓語", "Korean");
        put("lang-multi", "多语言", "多語言", "Multi-language");
        put("lang-unknown", "语言待核", "語言待核", "Language pending");
        put("site-index", "索引站", "索引站", "Index site");
        put("site-community", "社区站", "社群站", "Community site");
        put("site-art", "创作站", "創作站", "Art site");
        put("site-news", "资讯站", "資訊站", "News site");
        put("site-wiki", "Wiki", "Wiki", "Wiki");
        put("access-free", "免费", "免費", "Free");
        put("access-paid", "付费", "付費", "Paid");
        put("access-demo", "试玩", "試玩", "Demo");
        put("access-early", "抢先体验", "搶先體驗", "Early access");
        put("access-subscription", "订阅", "訂閱", "Subscription");
        put("access-unknown", "获取方式待核", "取得方式待核", "Access pending");
        put("access-open-source", "开源获取", "開源取得", "Open source");
        put("source-taptap", "TapTap", "TapTap", "TapTap");
        put("source-appstore", "App Store", "App Store", "App Store");
        put("source-itch", "itch.io", "itch.io", "itch.io");
        put("source-github", "GitHub", "GitHub", "GitHub");
        put("license-open", "开源许可", "開源許可", "Open license");
        put("license-proprietary", "闭源", "閉源", "Proprietary");
        put("license-unknown", "许可待核", "許可待核", "License pending");
        // itch 批量条目扩展标签
        put("style-2d", "2D", "2D", "2D");
        put("style-3d", "3D", "3D", "3D");
        put("style-pixel", "像素风", "像素風", "Pixel art");
        put("style-retro", "复古", "復古", "Retro");
        put("style-cute", "可爱", "可愛", "Cute");
        put("style-cozy", "温馨", "溫馨", "Cozy");
        put("style-handdrawn", "手绘", "手繪", "Hand-drawn");
        put("style-anime", "动画风", "動畫風", "Anime");
        put("style-topdown", "俯视角", "俯視角", "Top-down");
        put("feature-singleplayer", "单人", "單人", "Singleplayer");
        put("feature-story-rich", "剧情丰富", "劇情豐富", "Story-rich");
        put("feature-atmospheric", "氛围向", "氛圍向", "Atmospheric");
        put("feature-narrative", "叙事向", "敘事向", "Narrative");
        put("feature-female-protagonist", "女性主角", "女性主角", "Female protagonist");
        put("feature-multiple-endings", "多结局", "多重結局", "Multiple endings");
        put("feature-first-person", "第一人称", "第一人稱", "First-person");
        put("feature-exploration", "探索", "探索", "Exploration");
        put("feature-turn-based", "回合制战斗", "回合制戰鬥", "Turn-based combat");
        put("feature-choices", "选择影响", "選擇影響", "Choices matter");
        put("feature-customization", "角色自定义", "角色自訂", "Character customization");
        put("feature-coop", "合作", "合作", "Co-op");
        put("feature-no-ai", "无 AI", "無 AI", "No AI");
        put("theme-lgbt", "LGBT / 多元取向", "LGBT / 多元取向", "LGBT / Queer");
        put("fantasy", "奇幻", "奇幻", "Fantasy");
        put("theme-comedy", "喜剧", "喜劇", "Comedy");
        put("theme-scifi", "科幻", "科幻", "Sci-fi");
        put("theme-mystery", "悬疑", "懸疑", "Mystery");
        put("theme-slice-of-life", "日常", "日常", "Slice of life");
        put("type-arcade", "街机", "街機", "Arcade");
        put("type-roguelike", "肉鸽", "肉鴿", "Roguelike");
        put("type-point-click", "点击解谜", "點擊解謎", "Point & click");
        put("type-text", "文字向", "文字向", "Text-based");
        put("type-kinetic", "动态小说", "動態小說", "Kinetic novel");
        put("type-fangame", "同人游戏", "同人遊戲", "Fangame");
        put("type-card", "卡牌", "卡牌", "Card game");
        put("type-action", "动作", "動作", "Action");
        put("type-adventure", "冒险", "冒險", "Adventure");
        put("type-puzzle", "解谜", "解謎", "Puzzle");
        put("type-strategy", "策略", "策略", "Strategy");
        put("type-shooter", "射击", "射擊", "Shooter");
        put("type-racing", "竞速", "競速", "Racing");
        put("type-sports", "体育", "體育", "Sports");
        put("type-horror", "恐怖", "恐怖", "Horror");
        put("type-platformer", "平台跳跃", "平台跳躍", "Platformer");
        put("type-rhythm", "音游", "音遊", "Rhythm");
        put("type-fighting", "格斗", "格鬥", "Fighting");
        put("type-escape", "逃脱", "逃脫", "Escape");
        put("type-idle", "放置", "放置", "Idle");
        put("type-sandbox", "沙盒", "沙盒", "Sandbox");
        put("type-survival", "生存", "生存", "Survival");
        put("type-education", "教育", "教育", "Educational");
        put("type-mmo", "网游", "網遊", "MMO");
        put("type-gacha", "抽卡", "抽卡", "Gacha");
        put("type-tower-defense", "塔防", "塔防", "Tower defense");
        put("type-match3", "三消", "三消", "Match-3");
        put("type-open-world", "开放世界", "開放世界", "Open world");
        put("type-party", "聚会", "聚會", "Party");
        put("tone-horror", "恐怖", "恐怖", "Horror");
        put("tone-apocalypse", "末日", "末日", "Apocalyptic");
        put("tone-isekai", "异世界", "異世界", "Isekai");
        put("tone-harem", "后宫", "後宮", "Harem");
        put("tone-sports", "体育", "體育", "Sports");
        put("tone-myth", "神话传说", "神話傳說", "Mythology");
        put("tone-cute", "可爱", "可愛", "Cute");
        put("engine-renpy", "Ren'Py", "Ren'Py", "Ren'Py");
        put("engine-unity", "Unity", "Unity", "Unity");
        put("engine-godot", "Godot", "Godot", "Godot");
        put("engine-rpgmaker", "RPG Maker", "RPG Maker", "RPG Maker");
        put("length-short", "短篇", "短篇", "Short");
        put("species-dragon", "龙", "龍", "Dragons");
        put("indie", "独立", "獨立", "Indie");
        // 旧标签兼容显示名
        put("fvn", "兽人视觉小说", "獸人視覺小說", "FVN");
        put("visual-novel", "视觉小说", "視覺小說", "Visual novel");
        put("interactive-fiction", "互动小说", "互動小說", "Interactive fiction");
        put("role-playing", "角色扮演", "角色扮演", "RPG");
        put("simulation", "模拟经营", "模擬經營", "Simulation");
        put("dating-sim", "恋爱模拟", "戀愛模擬", "Dating sim");
        put("bara", "壮兽/Bara", "壯獸/Bara", "Bara");
        put("anthro", "兽人", "獸人", "Anthro");
        put("feral", "纯兽", "純獸", "Feral");
        put("scalie", "鳞兽", "鱗獸", "Scalie");
        put("mobile", "移动端", "行動端", "Mobile");
        put("pc", "Windows", "Windows", "Windows");
        put("mac", "macOS", "macOS", "macOS");
        put("free", "免费", "免費", "Free");
        put("paid", "付费", "付費", "Paid");
        put("demo", "试玩", "試玩", "Demo");
        put("early-access", "抢先体验", "搶先體驗", "Early access");
        // 物种
        put("species-wolf", "狼", "狼", "Wolf");
        put("species-fox", "狐", "狐", "Fox");
        put("species-cat", "猫", "貓", "Cat");
        put("species-dog", "犬", "犬", "Dog");
        put("species-bear", "熊", "熊", "Bear");
        put("species-dragon", "龙", "龍", "Dragon");
        put("species-bird", "鸟", "鳥", "Bird");
        put("species-otter", "水獭", "水獺", "Otter");
        put("species-shark", "鲨", "鯊", "Shark");
        put("species-rabbit", "兔", "兔", "Rabbit");
        put("species-reptile", "爬行类", "爬行類", "Reptile");
        put("species-insect", "虫类", "蟲類", "Insect");
        put("species-tiger", "虎", "虎", "Tiger");
        put("species-cow", "牛", "牛", "Cow");
        put("species-horse", "马", "馬", "Horse");
        put("species-hybrid", "混种", "混種", "Hybrid");
        // 语气与题材
        put("tone-romance", "恋爱", "戀愛", "Romance");
        put("tone-bl", "BL/同性", "BL/同性", "BL / gay");
        put("tone-yuri", "百合", "百合", "Yuri");
        put("tone-dark", "黑暗", "黑暗", "Dark");
        put("tone-comedy", "喜剧", "喜劇", "Comedy");
        put("tone-tragedy", "悲剧", "悲劇", "Tragedy");
        put("tone-mystery", "悬疑", "懸疑", "Mystery");
        put("tone-supernatural", "超自然", "超自然", "Supernatural");
        put("tone-scifi", "科幻", "科幻", "Sci-fi");
        put("tone-fantasy", "奇幻", "奇幻", "Fantasy");
        put("tone-school", "校园", "校園", "School");
        put("tone-urban", "都市", "都市", "Urban");
        put("tone-historical", "历史", "歷史", "Historical");
        put("tone-crime", "犯罪", "犯罪", "Crime");
        put("tone-war", "战争", "戰爭", "War");
        put("tone-politics", "政治", "政治", "Politics");
        // 功能与来源
        put("feature-offline", "离线", "離線", "Offline");
        put("feature-online", "在线", "在線", "Online");
        put("feature-multiplayer", "多人", "多人", "Multiplayer");
        put("feature-controller", "手柄", "手柄", "Controller");
        put("feature-vr", "VR", "VR", "VR");
        put("feature-desktop", "桌面", "桌面", "Desktop");
        put("feature-demo", "试玩", "試玩", "Demo");
        put("feature-early", "抢先体验", "搶先體驗", "Early access");
        put("feature-open-source", "开源", "開源", "Open source");
        put("feature-paid", "付费", "付費", "Paid");
        put("feature-free", "免费", "免費", "Free");
        put("feature-mod", "模组", "模組", "Mod");
        put("source-steam", "Steam", "Steam", "Steam");
        put("source-itch", "itch.io", "itch.io", "itch.io");
        put("source-google-play", "Google Play", "Google Play", "Google Play");
        put("theme-school", "校园", "校園", "School");
        put("theme-mystery", "悬疑", "懸疑", "Mystery");
        put("theme-supernatural", "超自然", "超自然", "Supernatural");
        put("theme-slice-of-life", "日常", "日常", "Slice of life");
        put("theme-historical", "历史", "歷史", "Historical");
        put("theme-comedy", "喜剧", "喜劇", "Comedy");
        put("theme-lgbt", "LGBT", "LGBT", "LGBT");
        put("theme-christian", "宗教", "宗教", "Religious");
        put("theme-military", "军事", "軍事", "Military");
        put("fantasy", "奇幻", "奇幻", "Fantasy");
        put("ai-yes", "AI 作品", "AI 作品", "AI-made");
        put("ai-no", "非 AI 作品", "非 AI 作品", "Not AI-made");
        put("ai-other", "AI 待定", "AI 待定", "AI unknown");
        put("adult-other", "暂定成年性", "暫定成年性", "Adult rating unknown");
        put("type-other", "其他类型", "其他類型", "Other type");
        put("shooter", "射击", "射擊", "Shooter");
        put("racing", "竞速", "競速", "Racing");
        put("fighting", "格斗", "格鬥", "Fighting");
        put("sports", "体育", "體育", "Sports");
        put("card", "卡牌", "卡牌", "Card");
        put("tower-defense", "塔防", "塔防", "Tower defense");
        put("roguelike", "Roguelike", "Roguelike", "Roguelike");
        put("rhythm", "音游", "音遊", "Rhythm");
        put("idle", "放置", "放置", "Idle");
        put("mmo", "MMO", "MMO", "MMO");
        put("survival", "生存", "生存", "Survival");
        put("pixel-art", "像素风", "像素風", "Pixel art");
        put("voice-work", "音声/配音", "音聲/配音", "Voice work");
        put("3d-model", "3D 模型", "3D 模型", "3D model");
        put("asset-pack", "素材包", "素材包", "Asset pack");
        put("cyberpunk", "赛博朋克", "賽博朋克", "Cyberpunk");
        put("post-apocalyptic", "末日", "末日", "Post-apocalyptic");
        put("zombie", "丧尸", "喪屍", "Zombie");
        put("vampire", "吸血鬼", "吸血鬼", "Vampire");
        put("idol", "偶像", "偶像", "Idol");
        put("detective", "推理", "推理", "Detective");
        put("anime-style", "二次元画风", "二次元畫風", "Anime style");
        put("fmt-web", "网页在线", "網頁在線", "Web");
        put("fmt-pc", "PC 安装包", "PC 安裝包", "PC installer");
        put("fmt-android", "安卓安装包", "安卓安裝包", "Android");
        put("fmt-ios", "iOS 应用", "iOS 應用", "iOS");
        put("fmt-asset", "素材/模型", "素材/模型", "Assets");
        put("fmt-audio", "音声/音乐", "音聲/音樂", "Audio");
        put("fmt-book", "书刊/图集", "書刊/圖集", "Books");
        put("fmt-3d", "3D 资产", "3D 資產", "3D assets");
        put("fmt-other", "形式待定", "形式待定", "Unsure");
        put("type-general", "普通/综合", "普通/綜合", "General");
        put("tycoon", "经营", "經營", "Tycoon");
        put("escape-room", "密室脱出", "密室脫出", "Escape room");
        put("hidden-object", "寻物", "尋物", "Hidden object");
        put("bullet-hell", "弹幕", "彈幕", "Bullet hell");
        put("gacha", "抽卡", "抽卡", "Gacha");
        put("open-world", "开放世界", "開放世界", "Open world");
        put("farming", "种田经营", "種田經營", "Farming");
        put("crafting", "合成", "合成", "Crafting");
        put("stealth", "潜行", "潛行", "Stealth");
        put("battle-royale", "大逃杀", "大逃殺", "Battle royale");
        put("kind-game", "游戏", "遊戲", "Game");
        put("kind-app", "应用（非游戏）", "應用（非遊戲）", "App (not a game)");
        put("kind-tool", "游戏工具", "遊戲工具", "Game tool");
        put("kind-other", "其他（待定）", "其他（待定）", "Other (undetermined)");
        put("source-chocolatey", "Chocolatey", "Chocolatey", "Chocolatey");
        put("source-winget", "winget", "winget", "winget");
        put("source-scoop", "Scoop", "Scoop", "Scoop");
        put("source-izzyondroid", "IzzyOnDroid", "IzzyOnDroid", "IzzyOnDroid");
        put("source-steam", "Steam", "Steam", "Steam");
        put("source-booth", "BOOTH", "BOOTH", "BOOTH");
        put("source-github", "GitHub", "GitHub", "GitHub");
        put("source-gitlab", "GitLab", "GitLab", "GitLab");
        put("source-vndb", "VNDB", "VNDB", "VNDB");
        put("source-wikidata", "Wikidata", "Wikidata", "Wikidata");
        put("source-game-jolt", "Game Jolt", "Game Jolt", "Game Jolt");
        put("source-gamemonetize", "GameMonetize", "GameMonetize", "GameMonetize");
        put("source-freem", "ふりーむ！", "ふりーむ！", "Freem!");
        put("source-lagged", "Lagged", "Lagged", "Lagged");
        put("source-gamefaqs", "GameFAQs", "GameFAQs", "GameFAQs");
        put("source-gamersgate", "GamersGate", "GamersGate", "GamersGate");
        put("source-silvergames", "SilverGames", "SilverGames", "SilverGames");
        put("source-gog", "GOG", "GOG", "GOG");
        put("source-gamehouse", "GameHouse", "GameHouse", "GameHouse");
        put("source-fdroid", "F-Droid", "F-Droid", "F-Droid");
        put("source-izzyondroid", "IzzyOnDroid", "IzzyOnDroid", "IzzyOnDroid");
        put("source-wildtangent", "WildTangent", "WildTangent", "WildTangent");
        put("source-plays", "Plays.org", "Plays.org", "Plays.org");
        put("source-flathub", "Flathub", "Flathub", "Flathub");
        put("source-y8", "Y8", "Y8", "Y8");
        put("source-gogy", "Gogy", "Gogy", "Gogy");
        put("source-armorgames", "Armor Games", "Armor Games", "Armor Games");
        put("source-wingamestore", "Wingamestore", "Wingamestore", "Wingamestore");
        put("source-gamebanana", "GameBanana", "GameBanana", "GameBanana");
        put("source-itch", "itch.io", "itch.io", "itch.io");
        put("source-crazygames", "CrazyGames", "CrazyGames", "CrazyGames");
        put("source-google-play", "Google Play", "Google Play", "Google Play");
        put("source-4399", "4399", "4399", "4399");
        put("source-7k7k", "7k7k", "7k7k", "7k7k");
        put("source-newgrounds", "Newgrounds", "Newgrounds", "Newgrounds");
        put("source-dlsite", "DLsite", "DLsite", "DLsite");
        put("source-furaffinity", "FurAffinity", "FurAffinity", "FurAffinity");
        put("source-fgi", "FGI 索引", "FGI 索引", "FGI index");
        put("source-apkpure", "APKPure", "APKPure", "APKPure");
        put("source-aptoide", "Aptoide", "Aptoide", "Aptoide");
        put("source-appchina", "应用汇", "應用匯", "AppChina");
        put("source-yingyongbao", "应用宝", "應用寶", "Tencent MyApp");
        put("source-xiaomi", "小米商店", "小米商店", "Mi Store");
        put("source-wandoujia", "豌豆荚", "豌豆莢", "Wandoujia");
        put("source-coolapk", "酷安", "酷安", "Coolapk");
        put("source-qihu360", "360 手机助手", "360 手機助手", "360 Mobile");
        put("source-moddb", "ModDB", "ModDB", "ModDB");
        put("source-nexusmods", "Nexus Mods", "Nexus Mods", "Nexus Mods");
        put("source-patreon", "Patreon", "Patreon", "Patreon");
        put("source-other", "其他来源", "其他來源", "Other source");
        put("source-app-store", "App Store", "App Store", "App Store");
        put("source-github", "GitHub", "GitHub", "GitHub");
        put("source-flathub", "Flathub", "Flathub", "Flathub");
        put("source-fdroid", "F-Droid", "F-Droid", "F-Droid");
        put("source-vndb", "VNDB", "VNDB", "VNDB");
        put("source-fgi", "FGI 索引", "FGI 索引", "FGI index");
        put("source-kemono", "Kemono Games", "Kemono Games", "Kemono Games");
        put("source-booth", "BOOTH", "BOOTH", "BOOTH");
        put("source-gamejolt", "Game Jolt", "Game Jolt", "Game Jolt");
        put("theme-anime", "二次元", "二次元", "Anime");
        put("theme-doujin", "同人", "同人", "Doujin");
        put("theme-fanwork", "二创", "二創", "Fan work");
        put("theme-oc", "原创角色", "原創角色", "Original character");
        put("tone-mild-horror", "微恐", "微恐", "Mild horror");
        put("type-harem", "后宫", "後宮", "Harem");
        put("source-gog", "GOG", "GOG", "GOG");
        put("source-gamebanana", "GameBanana", "GameBanana", "GameBanana");
        put("source-modrinth", "Modrinth", "Modrinth", "Modrinth");
        put("source-sidequest", "SideQuest", "SideQuest", "SideQuest");
        put("source-kongregate", "Kongregate", "Kongregate", "Kongregate");
        put("type-gacha", "抽卡", "抽卡", "Gacha");
        put("type-otome", "乙女向", "乙女向", "Otome");
        put("type-vtuber", "虚拟主播", "虛擬主播", "VTuber");
        put("source-freem", "ふりーむ！", "ふりーむ！", "Freem!");
        put("platform-xbox", "Xbox", "Xbox", "Xbox");
        put("platform-switch", "Switch", "Switch", "Switch");
        put("platform-nintendo", "任天堂", "任天堂", "Nintendo");
        put("platform-playstation", "PlayStation", "PlayStation", "PlayStation");
        put("type-yiff", "成人向", "成人向", "Adult content");
        put("type-bara", "Bara", "Bara", "Bara");
        put("type-gore", "血腥", "血腥", "Gore");
        put("type-roulette", "轮盘赌", "輪盤賭", "Roulette");
        put("source-fgi-index", "FGI 索引", "FGI 索引", "FGI index");
        put("source-gitlab", "GitLab", "GitLab", "GitLab");
        put("popular", "热门", "熱門", "Popular");
        put("network", "网络", "網路", "Network");
        put("security", "安全", "安全", "Security");
        put("dev", "开发", "開發", "Development");
        put("media", "媒体", "媒體", "Media");
        put("graphics", "图形", "圖形", "Graphics");
        put("notes", "笔记", "筆記", "Notes");
        put("system", "系统", "系統", "System");
        put("education", "教育", "教育", "Education");
        put("health", "健康", "健康", "Health");
        put("finance", "财务", "財務", "Finance");
        put("source-lanzou", "蓝奏云", "藍奏雲", "Lanzou");
        put("source-official", "官方来源", "官方來源", "Official");
        put("source-third-party", "第三方来源", "第三方來源", "Third-party");
    }

    private static void put(String key, String zh, String tw, String en) {
        TAG_NAMES.put(key, new String[]{zh, tw, en});
    }

    /** 内置标签的三语显示名；没有映射的标签原样显示。 */
    public static CharSequence tagLabel(Activity a, String key) {
        key = canonicalTag(key);
        String[] names = TAG_NAMES.get(key);
        if (names != null) return L10n.tr(a, names[0], names[1], names[2]);
        if ("audit-reviewed".equals(key)) return L10n.tr(a, "已审", "已審", "Reviewed");
        if ("audit-pending".equals(key)) return L10n.tr(a, "未审", "未審", "Unreviewed");
        if ("platform-android".equals(key)) return L10n.tr(a, "安卓", "安卓", "Android");
        if ("platform-ios".equals(key)) return "iOS";
        if ("platform-windows".equals(key)) return "Windows";
        if ("platform-macos".equals(key)) return "macOS";
        if ("platform-linux".equals(key)) return "Linux";
        if ("platform-harmony".equals(key)) return L10n.tr(a, "鸿蒙", "鴻蒙", "HarmonyOS");
        if ("platform-web".equals(key)) return L10n.tr(a, "网页", "網頁", "Web");
        if ("platform-quest".equals(key)) return "Quest";
        if ("platform-roblox".equals(key)) return "Roblox";
        if ("platform-other".equals(key)) return L10n.tr(a, "其他", "其他", "Other");
        if ("all-ages".equals(key)) return L10n.tr(a, "全年龄", "全年齡", "All ages");
        if ("adult".equals(key)) return L10n.tr(a, "成人向 18+", "成人向 18+", "Adult 18+");
        if ("adult-contains".equals(key)) return L10n.tr(a, "含成人内容", "含成人內容", "Contains adult");
        if ("adult-optional".equals(key)) return L10n.tr(a, "成人内容可选", "成人內容可選", "Optional adult");
        if ("adult-low".equals(key)) return L10n.tr(a, "低概率成人触发", "低機率成人觸發", "Low-probability adult");
        if ("adult-unknown".equals(key)) return L10n.tr(a, "成人分级待核", "成人分級待核", "Adult rating pending");
        if ("adult-other".equals(key)) return L10n.tr(a, "暂定成年性", "暫定成年性", "Adult rating unknown");
        if ("type-other".equals(key)) return L10n.tr(a, "其他类型", "其他類型", "Other type");
        if ("ai-other".equals(key)) return L10n.tr(a, "AI 待定", "AI 待定", "AI unknown");
        if ("furry".equals(key)) return "Furry";
        if ("nonfurry".equals(key)) return L10n.tr(a, "其他题材", "其他題材", "Other theme");
        if ("game".equals(key)) return a.getString(R.string.cat_game);
        if ("app".equals(key)) return L10n.tr(a, "应用", "應用", "App");
        if ("tool".equals(key)) return a.getString(R.string.cat_tool);
        if ("social".equals(key)) return a.getString(R.string.cat_social);
        if ("resource".equals(key)) return a.getString(R.string.cat_resource);
        if ("special".equals(key)) return a.getString(R.string.cat_special);
        if ("trade".equals(key)) return a.getString(R.string.cat_trade);
        if ("other".equals(key)) return a.getString(R.string.cat_other);
        if ("other-platform".equals(key)) return L10n.tr(a, "其他平台", "其他平台", "Other platform");
        if ("vn".equals(key)) return L10n.tr(a, "视觉小说", "視覺小說", "Visual novel");
        if ("romance".equals(key)) return L10n.tr(a, "恋爱", "戀愛", "Romance");
        if ("sim".equals(key)) return L10n.tr(a, "模拟经营", "模擬經營", "Simulation");
        if ("action".equals(key)) return L10n.tr(a, "动作", "動作", "Action");
        if ("rpg".equals(key)) return L10n.tr(a, "角色扮演", "角色扮演", "RPG");
        if ("puzzle".equals(key)) return L10n.tr(a, "解谜", "解謎", "Puzzle");
        if ("horror".equals(key)) return L10n.tr(a, "恐怖", "恐怖", "Horror");
        if ("sandbox".equals(key)) return L10n.tr(a, "沙盒", "沙盒", "Sandbox");
        if ("music".equals(key)) return L10n.tr(a, "音乐", "音樂", "Music");
        if ("multiplayer".equals(key)) return L10n.tr(a, "多人", "多人", "Multiplayer");
        if ("platformer".equals(key)) return L10n.tr(a, "平台跳跃", "平台跳躍", "Platformer");
        if ("strategy".equals(key)) return L10n.tr(a, "策略", "策略", "Strategy");
        if ("adventure".equals(key)) return L10n.tr(a, "冒险", "冒險", "Adventure");
        if ("casual".equals(key)) return L10n.tr(a, "休闲", "休閒", "Casual");
        if ("community".equals(key)) return L10n.tr(a, "社区", "社群", "Community");
        if ("download".equals(key)) return L10n.tr(a, "下载", "下載", "Download");
        if ("file".equals(key)) return L10n.tr(a, "文件", "檔案", "Files");
        if ("browser".equals(key)) return L10n.tr(a, "浏览器", "瀏覽器", "Browser");
        if ("translation".equals(key)) return L10n.tr(a, "翻译", "翻譯", "Translation");
        if ("screen".equals(key)) return L10n.tr(a, "屏幕/桌面", "螢幕/桌面", "Screen/Desktop");
        if ("ai".equals(key)) return "AI";
        return key;
    }

    private static final java.util.Map<String, String> TAG_ALIAS = new java.util.HashMap<>();
    static {
        alias("visual-novel", "vn"); alias("fvn", "vn"); alias("interactive-fiction", "vn");
        alias("role-playing", "rpg"); alias("simulation", "sim"); alias("dating-sim", "romance");
        alias("bara", "content-bara"); alias("anthro", "content-anthro");
        alias("feral", "content-feral"); alias("scalie", "content-scalie");
        alias("free", "access-free"); alias("paid", "access-paid");
        alias("demo", "access-demo"); alias("early-access", "access-early");
        alias("feature-free", "access-free"); alias("feature-paid", "access-paid");
        alias("feature-demo", "access-demo"); alias("feature-early", "access-early");
        alias("android", "platform-android"); alias("ios", "platform-ios");
        alias("pc", "platform-windows"); alias("windows", "platform-windows");
        alias("mac", "platform-macos"); alias("macos", "platform-macos");
        alias("linux", "platform-linux");
        alias("source-appstore", "source-app-store");
        alias("source-googleplay", "source-google-play");
        alias("anime", "theme-anime"); alias("doujin", "theme-doujin");
        alias("fanwork", "theme-fanwork"); alias("derivative", "theme-fanwork");

        alias("feature-multiplayer", "multiplayer");
        alias("theme-romance", "romance"); alias("theme-horror", "horror");
        alias("theme-music", "music");
        alias("type-visual-novel", "vn"); alias("type-platformer", "platformer");
        alias("type-puzzle", "puzzle"); alias("type-rpg", "rpg");
        alias("type-action", "action"); alias("type-adventure", "adventure");
        alias("type-role-playing", "rpg"); alias("type-dating-sim", "romance");
        alias("type-casual", "casual"); alias("type-bara", "content-bara");
        alias("type-simulation", "sim"); alias("type-strategy", "strategy");
        alias("category-web", "platform-web");
    }
    private static void alias(String from, String to) { TAG_ALIAS.put(from, to); }

    /** 把旧数据里的同义标签归一到当前标签键，避免旧条目被新筛选漏掉。 */
    public static String canonicalTag(String key) {
        if (key == null) return "";
        String v = TAG_ALIAS.get(key);
        return v == null ? key : v;
    }

    /** 同时兼容旧标签名和当前标签名。 */
    public static boolean hasTag(DataStore.Software s, String key) {
        if (s == null || s.tags == null) return false;
        String canon = canonicalTag(key);
        for (String t : s.tags) if (t.equals(key) || canonicalTag(t).equals(canon)) return true;
        return false;
    }

    public static boolean isUrl(String v) {
        return v != null && (v.startsWith("http://") || v.startsWith("https://"));
    }
}