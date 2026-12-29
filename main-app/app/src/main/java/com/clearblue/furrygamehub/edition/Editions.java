package com.clearblue.furrygamehub.edition;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 改版（CE 版、兽聊版）的固定信息与「改版下载」卡片。
 *
 * <p>主页与关于页共用同一份数据：每个改版只说明作者、负责范围和下载页，
 * 主软件不托管安装包。卡片默认收起，点开后按真实高度展开，薄荷 / 液态玻璃 /
 * 新春三套风格各自取色，不复用同一套色值。</p>
 */
public final class Editions {

    /** 共创者 Furrime 的联系 QQ。 */
    public static final String FURRIME_QQ = "3369205186";
    /** 兽聊版作者 WNBA 的联系 QQ。 */
    public static final String WNBA_QQ = "2517247016";

    /** 兽聊改版的下载页。 */
    public static final String SL_URL = "https://shouliao-wnba-8f3a.deed.page/";
    public static final String SL_NAME = "兽聊 · Furry Game Hub";
    public static final String SL_AUTHOR = "WNBA";
    public static final String SL_DOMAIN = "shouliao-wnba-8f3a.deed.page";

    /** 一个改版条目。 */
    public static final class Item {
        public String badge = "";
        public String name = "";
        public String role = "";
        public String owner = "";
        public String note = "";
        public String url = "";
        public String apk = "";
        public String apkNote = "";
        /** 该改版自己的详情页类型（DetailActivity 的 TYPE_*）。 */
        public String type = "";
        /** 0 无独立页面，1 CE 版页面，2 兽聊版页面。 */
        public int page = 0;
    }

    private Editions() {
    }

    public static Item ce(Context c) {
        Item it = new Item();
        it.badge = "CE";
        it.name = CeInfo.title(c);
        it.role = L10n.tr(c, "CE版作者", "CE版作者", "CE edition author");
        it.owner = "Furrime（QQ：" + FURRIME_QQ + "）";
        it.note = CeInfo.intro(c);
        it.url = CeInfo.URL;
        it.apk = CeInfo.LITE_APK_URL;
        it.apkNote = L10n.tr(c, "CE 精简版 APK 直接下载", "CE 精簡版 APK 直接下載",
                "Download the CE Lite APK directly");
        it.type = DetailActivity.TYPE_CE;
        it.page = 1;
        return it;
    }

    public static Item shouliao(Context c) {
        Item it = new Item();
        it.badge = L10n.tr(c, "聊", "聊", "SL");
        it.name = SL_NAME;
        it.role = L10n.tr(c, "兽聊版作者", "獸聊版作者", "Shouliao edition author");
        it.owner = SL_AUTHOR + "（QQ：" + WNBA_QQ + "）";
        it.note = L10n.tr(c,
                "兽聊改版以官方版为基础，由 WNBA 改编制作与维护，与 CE 版并列；独立增加新的一项功能：可以在软件内进行聊天。它在开发过程中与主软件作者共享了部分技术。",
                "獸聊改版以官方版為基礎，由 WNBA 改編製作與維護，與 CE 版並列；獨立增加新的一項功能：可以在軟體內進行聊天。它在開發過程中與主軟體作者共享了部分技術。",
                "Based on the official build, the Shouliao edition is adapted and maintained by WNBA alongside the CE edition, and adds one feature of its own: chat inside the app. Part of its technology is shared with the main app's author during development.");
        it.url = SL_URL;
        it.type = DetailActivity.TYPE_SL;
        it.page = 2;
        return it;
    }

    public static Item[] all(Context c) {
        return new Item[]{ce(c), shouliao(c)};
    }

    public static String cardTitle(Context c) {
        return L10n.tr(c, "改版下载", "改版下載", "Edition downloads");
    }

    /** 打开该改版自己的整页：CE 版与兽聊版各有一页，不直接跳浏览器。 */
    public static void openPage(Activity a, Item it) {
        if (it == null) return;
        if (it.type != null && it.type.length() > 0) {
            DetailActivity.open(a, it.type, -1, it.name);
            return;
        }
        if (it.url != null && it.url.length() > 0) {
            WebSheet.openSingle(a, Palette.of(a), it.name, it.url);
        }
    }

    public static String goLabel(Context c) {
        return L10n.tr(c, "前往下载", "前往下載", "Go to download");
    }

    /** 关于页用的单个改版卡：徽标 + 名称 + 作者 + 一句说明 + 前往下载，整卡可点。 */
    public static View compactCard(final Activity a, final Palette p, final Item it) {
        final LinearLayout card = Pages.card(a, p);
        boolean spring = p.spring || SpringStyle.on(a);
        if (!GlassStyle.on(a) && !spring) {
            card.setBackground(Ui.bgStroke(a, p.surfaceAlt, 14, p.primary, 1));
        }
        int mainInk = spring ? SpringStyle.ink(a) : p.text;
        int subInk = spring ? SpringStyle.subInk(a) : p.textSub;
        int accent = spring ? SpringStyle.accent(a) : p.primary;

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.tv(a, it.badge, 15, spring ? SpringStyle.onAccent(a) : p.onPrimary, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.bg(a, accent, 11));
        head.addView(badge, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 42)));
        head.addView(Ui.hspacer(a, 11));
        LinearLayout titles = Ui.col(a);
        TextView name = Ui.tv(a, it.name, 15, mainInk, true);
        if (spring) name.setTypeface(SpringStyle.typeface(a, true));
        titles.addView(name);
        TextView sub = Ui.tv(a, it.role + " · " + it.owner, 11.5f, subInk);
        sub.setPadding(0, Ui.dp(a, 3), 0, 0);
        titles.addView(sub);
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(a, "\u203a", 21, accent, true));
        card.addView(head);

        TextView note = Ui.tv(a, it.note, 12.5f, subInk);
        note.setLineSpacing(Ui.dp(a, 4), 1f);
        note.setPadding(0, Ui.dp(a, 10), 0, 0);
        if (spring) note.setTypeface(SpringStyle.typeface(a, false));
        card.addView(note);

        TextView open = Ui.tv(a, L10n.tr(a, "\u524d\u5f80\u4e0b\u8f7d", "\u524d\u5f80\u4e0b\u8f09", "Go to download"), 12.5f, accent, true);
        open.setPadding(0, Ui.dp(a, 10), 0, 0);
        card.addView(open);

        Ui.clickable(a, card, p, 14);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPage(a, it);
            }
        });
        return card;
    }

    // ------------------------------------------------------------------
    // 卡片
    // ------------------------------------------------------------------

    /**
     * 「改版下载」卡片：标题行 + 前往下载 + 收起状态的改版列表。
     * 新春风格走独立排法（宣纸、朱砂、宋体），另外两套共用同一套薄荷 / 玻璃取色。
     */
    public static View card(final Activity a, final Palette p) {
        if (p.spring || SpringStyle.on(a)) return springCard(a, p);

        final boolean glass = GlassStyle.on(a);
        final LinearLayout card = Ui.col(a);
        card.setBackground(glass ? GlassStyle.panel(a, 26) : Ui.bg(a, p.surface, 18));
        card.setPadding(Ui.dp(a, glass ? 20 : 16), Ui.dp(a, glass ? 18 : 14),
                Ui.dp(a, glass ? 20 : 16), Ui.dp(a, glass ? 18 : 14));

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.tv(a, cardTitle(a), glass ? 12 : 15.5f, glass ? p.textSub : p.text, true);
        if (glass) title.setLetterSpacing(0.08f);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Item[] items = all(a);
        head.addView(Ui.tv(a, String.valueOf(items.length) + L10n.tr(a, " 个改版", " 個改版", " editions"),
                11.5f, p.textSub));
        final TextView arrow = Ui.tv(a, "▸", 15, p.primary, true);
        arrow.setPadding(Ui.dp(a, 8), 0, 0, 0);
        head.addView(arrow);
        card.addView(head);

        LinearLayout go = Ui.row(a);
        go.setGravity(Gravity.CENTER_VERTICAL);
        go.setPadding(0, Ui.dp(a, 10), 0, 0);
        go.addView(Ui.tv(a, goLabel(a), 14, p.primary, true));
        go.addView(Ui.hspacer(a, 8));
        go.addView(Ui.tv(a, L10n.tr(a, "CE版 · 兽聊版", "CE版 · 獸聊版", "CE · Shouliao"),
                11.5f, p.textSub), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(go);

        final LinearLayout list = Ui.col(a);
        list.setPadding(0, Ui.dp(a, 6), 0, 0);
        list.setVisibility(View.GONE);
        for (int i = 0; i < items.length; i++) {
            if (i > 0) list.addView(rule(a, p));
            list.addView(block(a, p, items[i]));
        }
        card.addView(list);

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean expand = list.getVisibility() != View.VISIBLE;
                animate(a, p, list, card, expand, arrow);
            }
        };
        Ui.clickable(a, card, p, 18);
        card.setOnClickListener(toggle);
        return card;
    }

    /** 新春版：没有圆角白卡，用纸面 + 朱砂细线与宋体标题排。 */
    private static View springCard(final Activity a, final Palette p) {
        final LinearLayout block = Ui.col(a);
        block.setPadding(0, SpringStyle.dp(a, 14), 0, SpringStyle.dp(a, 2));

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(a);
        bar.setBackgroundColor(SpringStyle.accent(a));
        head.addView(bar, new LinearLayout.LayoutParams(SpringStyle.dp(a, 4), SpringStyle.dp(a, 4)));
        TextView title = Ui.tv(a, cardTitle(a), 12, SpringStyle.accent(a), true);
        title.setTypeface(SpringStyle.typeface(a, true));
        title.setLetterSpacing(0.16f);
        title.setPadding(SpringStyle.dp(a, 9), 0, SpringStyle.dp(a, 12), 0);
        head.addView(title);

        View line = new View(a);
        line.setBackgroundColor(SpringStyle.divider(a));
        head.addView(line, new LinearLayout.LayoutParams(0, SpringStyle.dp(a, 1), 1f));

        Item[] items = all(a);
        TextView count = Ui.tv(a, String.valueOf(items.length) + L10n.tr(a, " 个改版", " 個改版", " editions"),
                10.5f, SpringStyle.subInk(a));
        count.setTypeface(SpringStyle.typeface(a, false));
        count.setPadding(SpringStyle.dp(a, 10), 0, 0, 0);
        head.addView(count);
        final TextView arrow = Ui.tv(a, "▸", 13, SpringStyle.accent(a), true);
        arrow.setTypeface(SpringStyle.typeface(a, true));
        arrow.setPadding(SpringStyle.dp(a, 6), 0, 0, 0);
        head.addView(arrow);
        block.addView(head);

        LinearLayout paper = Ui.col(a);
        paper.setBackground(Ui.bgStroke(a, SpringStyle.surface(a), 2, SpringStyle.divider(a), 1));
        paper.setPadding(SpringStyle.dp(a, 14), SpringStyle.dp(a, 12),
                SpringStyle.dp(a, 14), SpringStyle.dp(a, 12));

        LinearLayout go = Ui.row(a);
        go.setGravity(Gravity.CENTER_VERTICAL);
        TextView goText = Ui.tv(a, goLabel(a), 13.5f, SpringStyle.ink(a), true);
        goText.setTypeface(SpringStyle.typeface(a, true));
        goText.setLetterSpacing(0.06f);
        go.addView(goText);
        go.addView(Ui.hspacer(a, SpringStyle.dp(a, 8)));
        TextView goSub = Ui.tv(a, L10n.tr(a, "CE版 · 兽聊版", "CE版 · 獸聊版", "CE · Shouliao"),
                11, SpringStyle.subInk(a));
        goSub.setTypeface(SpringStyle.typeface(a, false));
        go.addView(goSub, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        paper.addView(go);

        final LinearLayout list = Ui.col(a);
        list.setPadding(0, SpringStyle.dp(a, 4), 0, 0);
        list.setVisibility(View.GONE);
        for (int i = 0; i < items.length; i++) {
            if (i > 0) list.addView(line(a));
            list.addView(block(a, p, items[i]));
        }
        paper.addView(list);
        block.addView(paper);

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean expand = list.getVisibility() != View.VISIBLE;
                animate(a, p, list, paper, expand, arrow);
            }
        };
        Ui.clickable(a, paper, p, 2);
        paper.setOnClickListener(toggle);
        return block;
    }

    /** 单个改版块：作者、负责范围、一句话说明、地址与下载按钮。 */
    private static View block(final Activity a, final Palette p, final Item it) {
        boolean spring = p.spring || SpringStyle.on(a);
        int mainInk = spring ? SpringStyle.ink(a) : p.text;
        int subInk = spring ? SpringStyle.subInk(a) : p.textSub;
        int accent = spring ? SpringStyle.accent(a) : p.primary;

        LinearLayout box = Ui.col(a);
        box.setPadding(Ui.dp(a, 2), Ui.dp(a, spring ? 12 : 12), Ui.dp(a, 2), Ui.dp(a, 6));

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.tv(a, it.badge, spring ? 11 : 12, spring ? SpringStyle.onAccent(a) : p.onPrimary, true);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
        badge.setBackground(Ui.bg(a, accent, 8));
        head.addView(badge);
        head.addView(Ui.hspacer(a, 9));
        TextView name = Ui.tv(a, it.name, 14, mainInk, true);
        if (spring) name.setTypeface(SpringStyle.typeface(a, true));
        head.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(head);

        TextView owner = Ui.tv(a, it.role + " · " + it.owner, 11.8f, accent, true);
        owner.setPadding(0, Ui.dp(a, 5), 0, 0);
        if (spring) owner.setTypeface(SpringStyle.typeface(a, true));
        box.addView(owner);

        TextView note = Ui.tv(a, it.note, 12, subInk);
        note.setLineSpacing(Ui.dp(a, 3), 1.02f);
        note.setPadding(0, Ui.dp(a, 5), 0, 0);
        if (spring) note.setTypeface(SpringStyle.typeface(a, false));
        box.addView(note);

        TextView url = Ui.tv(a, it.url, 11, accent);
        url.setPadding(0, Ui.dp(a, 6), 0, 0);
        box.addView(url);

        LinearLayout actions = Ui.row(a);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, Ui.dp(a, 8), 0, 0);
        TextView open = Ui.tv(a, L10n.tr(a, "查看改版页面", "檢視改版頁面", "Open edition page"),
                spring ? 11.5f : 12, spring ? SpringStyle.onAccent(a) : p.onPrimary, true);
        open.setGravity(Gravity.CENTER);
        open.setPadding(Ui.dp(a, 14), Ui.dp(a, 7), Ui.dp(a, 14), Ui.dp(a, 7));
        open.setBackground(Ui.bg(a, accent, 10));
        final Activity act = a;
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPage(act, it);
            }
        });
        actions.addView(open);

        if (it.apk != null && it.apk.length() > 0) {
            actions.addView(Ui.hspacer(a, 8));
            TextView lite = Ui.tv(a, L10n.tr(a, "精简版 APK", "精簡版 APK", "Lite APK"),
                    spring ? 11.5f : 12, accent, true);
            lite.setGravity(Gravity.CENTER);
            lite.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
            lite.setBackground(Ui.bgStroke(a, 0x00000000, 10, accent, 1));
            final String apkUrl = it.apk;
            lite.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Downloads.Task t = Downloads.add(act,
                            L10n.tr(act, "CE 精简版", "CE 精簡版", "CE Lite"),
                            L10n.tr(act, "应用下载", "應用下載", "App download"),
                            apkUrl, null);
                    if (t != null) Downloads.start(act, t.id);
                    Downloads.open(act);
                }
            });
            actions.addView(lite);
        }
        box.addView(actions);
        Ui.clickable(a, box, p, 10);
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPage(a, it);
            }
        });
        return box;
    }

    private static View rule(Activity a, Palette p) {
        View v = new View(a);
        v.setBackgroundColor(p.spring || SpringStyle.on(a) ? SpringStyle.divider(a) : p.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1));
        lp.topMargin = Ui.dp(a, 8);
        lp.bottomMargin = Ui.dp(a, 2);
        v.setLayoutParams(lp);
        return v;
    }

    private static View line(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(SpringStyle.divider(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 1));
        lp.topMargin = SpringStyle.dp(a, 10);
        v.setLayoutParams(lp);
        return v;
    }

    // ------------------------------------------------------------------
    // 展开动画
    // ------------------------------------------------------------------

    /** 按真实高度展开 / 收起，三套风格共用一套时长与插值，玻璃稍长一点。 */
    private static void animate(final Activity a, final Palette p, final LinearLayout list,
                                final View container, final boolean expand, final TextView arrow) {
        float factor = LocaleHelper.animFactor(a);
        arrow.animate().rotation(expand ? 90f : 0f)
                .setDuration(factor <= 0f ? 0 : (long) (240 * factor)).start();

        final LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) list.getLayoutParams();
        if (lp == null) return;
        if (factor <= 0f) {
            list.setVisibility(expand ? View.VISIBLE : View.GONE);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            list.requestLayout();
            return;
        }
        if (expand) {
            list.setVisibility(View.VISIBLE);
            int width = container.getWidth() - container.getPaddingLeft() - container.getPaddingRight();
            if (width <= 0) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                list.requestLayout();
                return;
            }
            list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            final int target = Math.max(1, list.getMeasuredHeight());
            lp.height = 0;
            list.requestLayout();
            ValueAnimator anim = ValueAnimator.ofInt(0, target);
            anim.setDuration((long) ((GlassStyle.on(a) ? 420 : 300) * factor));
            anim.setInterpolator(Fx.ease(a));
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    lp.height = (Integer) va.getAnimatedValue();
                    list.requestLayout();
                }
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    list.requestLayout();
                }
            });
            anim.start();
            return;
        }
        final int start = Math.max(1, list.getHeight());
        ValueAnimator anim = ValueAnimator.ofInt(start, 0);
        anim.setDuration((long) ((GlassStyle.on(a) ? 340 : 260) * factor));
        anim.setInterpolator(Fx.ease(a));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                lp.height = (Integer) va.getAnimatedValue();
                list.requestLayout();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                list.setVisibility(View.GONE);
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                list.requestLayout();
            }
        });
        anim.start();
    }
}
