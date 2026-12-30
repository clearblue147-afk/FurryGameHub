package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.view.animation.DecelerateInterpolator;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 主页：只做导航入口与软件说明——
 * 顶部是标志与副标题，下面是一圈 16 个纯文字入口（4 组 × 4 条，1.5 秒转一格），
 * 再往下是「软件详情」三条说明卡与「功能一览」五格卡片（高亮格同样 1.5 秒换一格）。
 */
public class PageHome extends FrameLayout {

    public PageHome(final Activity a, Palette p, LayoutCfg cfg, final Pages.Host host) {
        super(a);
        if (SpringStyle.on(a)) {
            buildSpringHome(a, p, cfg, host);
            return;
        }
        LinearLayout col = Pages.body(this, a, p, cfg);

        if (cfg.landscape) {
            /* 横屏单独排一版：左右两栏。
               左栏依次是紧凑版页头、软件详情、功能一览；右栏整块留给转盘，
               竖向空间矮，转盘按 0.88 压扁一点，两边高度接近，滚动最少。 */
            /* 横屏：转盘在左边（焦点也落在转盘的正左边），文字说明与两张白卡在右边 */
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);

            if (GlassStyle.on(a)) {
                row.addView(glassQuickLinks(a, p, host), weight(0.52f));
            } else {
                CardBoard landscapeBoard = new CardBoard(a, p, host, 0.86f, true);
                row.addView(landscapeBoard, weight(0.52f));
            }
            row.addView(Ui.hspacer(a, 16));

            LinearLayout right = Ui.col(a);
            right.addView(hero(a, p, true));
            right.addView(Ui.spacer(a, 12));
            right.addView(detailCard(a, p, cfg));
            right.addView(Ui.spacer(a, 12));
            right.addView(featuresCard(a, p, host));
            right.addView(Ui.spacer(a, 12));
            right.addView(Editions.card(a, p));

            row.addView(right, weight(0.48f));
            col.addView(row);
        } else {
            col.addView(hero(a, p, true));
            col.addView(Ui.spacer(a, 10));

            /* 四条文字沿圈顺时针转：转到正下方的放大、加粗，左右各一条，正对面那条透明（见 CardBoard） */
            if (GlassStyle.on(a)) {
                col.addView(glassQuickLinks(a, p, host));
            } else {
                CardBoard board = new CardBoard(a, p, host, CardBoard.PORTRAIT_H, false);
                col.addView(board, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            col.addView(Ui.spacer(a, 12));

            col.addView(detailCard(a, p, cfg));
            col.addView(Ui.spacer(a, 12));
            col.addView(featuresCard(a, p, host));
            col.addView(Ui.spacer(a, 12));
            col.addView(Editions.card(a, p));
        }
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
    }

    /** 行内等宽分配：宽度按比例，高度各自撑开。 */
    private static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    // ---------- 页头 ----------

    /** 薄荷面板：圆角底 + 斜纹，里面只有软件名与一行副标题，与参考图一致。 */
    private View hero(Activity a, Palette p, boolean compact) {
        if (GlassStyle.on(a)) return glassHero(a, p, compact);
        Deco.Panel panel = new Deco.Panel(a, p.mintPanel, 22, 0x00000000, 10f, 1.1f);

        LinearLayout text = Ui.col(a);
        text.setGravity(Gravity.CENTER_HORIZONTAL);
        text.setPadding(Ui.dp(a, 18), Ui.dp(a, compact ? 18 : 24),
                Ui.dp(a, 18), Ui.dp(a, compact ? 18 : 24));

        /* 页头只留文字，不放应用图标 */

        TextView title = Ui.tv(a, a.getString(R.string.app_name), compact ? 17 : 21, p.text, true);
        title.setGravity(Gravity.CENTER);
        /* 新春风格的标题是宋体，这里原来强行换成无衬线粗体，主页大标题就成了整页唯一一处不听话的字 */
        title.setTypeface(SpringStyle.on(a) ? SpringStyle.typeface(a, true)
                : Typeface.create(title.getTypeface(), Typeface.BOLD));
        text.addView(title);

        /* 标题下面这行是软件的态度，不是宣传语：三套语言各自写一遍 */
        TextView quote = Ui.tv(a, a.getString(R.string.home_quote), compact ? 10.5f : 11.8f, p.textSub);
        quote.setGravity(Gravity.CENTER);
        quote.setLineSpacing(Ui.dp(a, 2), 1.05f);
        quote.setPadding(Ui.dp(a, 4), Ui.dp(a, 9), Ui.dp(a, 4), 0);
        text.addView(quote);

        TextView sub = Ui.tv(a, a.getString(R.string.home_hero_sub), compact ? 11f : 12.5f, p.textSub);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(a, 8), 0, 0);
        text.addView(sub);

        panel.addView(text, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return panel;
    }

    /** 液态玻璃首页页头：左对齐大标题 + 玻璃面板，不再沿用薄荷斜纹横幅。 */
    private View glassHero(Activity a, Palette p, boolean compact) {
        LinearLayout panel = Ui.col(a);
        panel.setBackground(GlassStyle.panel(a, 28));
        panel.setPadding(Ui.dp(a, 22), Ui.dp(a, 20), Ui.dp(a, 22), Ui.dp(a, 20));
        panel.setElevation(Ui.dp(a, 4));
        panel.setClipToOutline(true);

        TextView eyebrow = Ui.tv(a, "FURRY GAME HUB", 10.5f, p.primary, true);
        eyebrow.setLetterSpacing(0.14f);
        panel.addView(eyebrow);

        TextView title = Ui.tv(a, a.getString(R.string.app_name), compact ? 22 : 24, p.text, true);
        title.setLetterSpacing(-0.02f);
        title.setPadding(0, Ui.dp(a, 6), 0, 0);
        panel.addView(title);

        TextView quote = Ui.tv(a, a.getString(R.string.home_quote), compact ? 11f : 12, p.textSub);
        quote.setLineSpacing(Ui.dp(a, 2), 1.08f);
        quote.setPadding(0, Ui.dp(a, 10), 0, 0);
        panel.addView(quote);

        TextView sub = Ui.tv(a, a.getString(R.string.home_hero_sub), compact ? 11f : 12.5f, p.primary, true);
        sub.setPadding(0, Ui.dp(a, 10), 0, 0);
        panel.addView(sub);
        return panel;
    }

    // ---------- 软件详情 ----------

    /** 一张白卡：竖条标题 + 三条要点，右边压一台淡手机轮廓做装饰。 */
    private View detailCard(Activity a, Palette p, LayoutCfg cfg) {
        boolean glass = GlassStyle.on(a);
        LinearLayout card = Ui.col(a);
        card.setBackground(glass ? GlassStyle.panel(a, 26) : Ui.bg(a, p.surface, 18));
        card.setPadding(Ui.dp(a, glass ? 20 : 18), Ui.dp(a, glass ? 18 : 16),
                Ui.dp(a, glass ? 20 : 14), Ui.dp(a, glass ? 18 : 16));
        if (glass) {
            card.setElevation(Ui.dp(a, 3));
            card.setClipToOutline(true);
        }

        card.addView(sectionHead(a, p, a.getString(R.string.home_detail_title)));

        LinearLayout body = Ui.row(a);
        body.setGravity(Gravity.TOP);
        body.setPadding(0, Ui.dp(a, 12), 0, 0);

        LinearLayout lines = Ui.col(a);
        lines.addView(bullet(a, p, a.getString(R.string.home_detail_b1)));
        lines.addView(bullet(a, p, a.getString(R.string.home_detail_b2)));
        lines.addView(bullet(a, p, a.getString(R.string.home_detail_b3)));
        body.addView(lines, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!glass) {
            int form = Deco.GhostPhone.PHONE_PORTRAIT;
            boolean tablet = !LayoutCfg.PHONE.equals(cfg.mode) && !LayoutCfg.LARGE_PHONE.equals(cfg.mode);
            if (cfg.landscape) {
                form = tablet ? Deco.GhostPhone.TABLET_LANDSCAPE : Deco.GhostPhone.PHONE_LANDSCAPE;
            } else if (tablet) {
                form = Deco.GhostPhone.TABLET_PORTRAIT;
            }
            boolean land = cfg.landscape;
            Deco.GhostPhone phone = new Deco.GhostPhone(a, p.divider, p.primary, form);
            phone.setAlpha(0.85f);
            body.addView(phone, new LinearLayout.LayoutParams(
                    Ui.dp(a, land ? 108 : tablet ? 84 : 54),
                    Ui.dp(a, land ? 60 : tablet ? 112 : 108)));
        }

        card.addView(body);
        return card;
    }

    private View bullet(Activity a, Palette p, String text) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        row.setPadding(0, 0, 0, Ui.dp(a, 9));

        LinearLayout dotBox = Ui.row(a);
        dotBox.setGravity(Gravity.TOP);
        dotBox.setPadding(0, Ui.dp(a, 5), 0, 0);
        View dot = new View(a);
        dot.setBackground(Ui.bg(a, p.primary, 3));
        dotBox.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 5), Ui.dp(a, 5)));
        row.addView(dotBox);

        row.addView(Ui.hspacer(a, 9));

        TextView tv = Ui.tv(a, text, 12, p.textSub);
        tv.setLineSpacing(Ui.dp(a, 4), 1f);
        row.addView(tv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    // ---------- 功能一览 ----------

    /** 液态玻璃首页入口：不用薄荷那个会转的 16 格圆盘，改成安静的 2×2 快捷卡。 */
    private View glassQuickLinks(Activity a, Palette p, final Pages.Host host) {
        LinearLayout card = GlassPages.card(a, p);
        card.addView(sectionHead(a, p, L10n.tr(a, "快捷入口", "快捷入口", "Shortcuts")));

        int[] titles = {R.string.card_title_apps, R.string.card_title_ai,
                R.string.card_title_furry, R.string.card_title_plug};
        int[] descs = {R.string.card_apps_desc, R.string.card_ai_desc,
                R.string.card_furry_desc, R.string.card_plug_desc};
        int[] tabs = {Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_FURRY, Pages.TAB_PLUGINS};

        for (int r = 0; r < 2; r++) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            if (r > 0) row.setPadding(0, Ui.dp(a, 4), 0, 0);
            for (int c = 0; c < 2; c++) {
                final int idx = r * 2 + c;
                if (c > 0) row.addView(Ui.hspacer(a, 10));
                LinearLayout cell = Ui.col(a);
                cell.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
                cell.setMinimumHeight(Ui.dp(a, 92));
                cell.setBackground(GlassStyle.row(a, p.primary));
                cell.addView(Ui.tv(a, a.getString(titles[idx]), 15.5f, p.text, true));
                TextView d = Ui.tv(a, a.getString(descs[idx]), 11.5f, p.textSub);
                d.setMaxLines(2);
                d.setEllipsize(TextUtils.TruncateAt.END);
                d.setPadding(0, Ui.dp(a, 4), 0, 0);
                cell.addView(d);
                final int tab = tabs[idx];
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (host != null) host.openTab(tab);
                    }
                });
                Ui.glassPress(a, cell);
                row.addView(cell, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            card.addView(row);
        }
        return card;
    }

    /* ---------------- 九格功能一览 ---------------- */

    private static final int FEAT_COLS = 3;
    private static final int FEAT_ROWS = 3;
    private static final int FEAT_N = FEAT_COLS * FEAT_ROWS;
    private static final int FEAT_CELL_D = 82;    /* dp：一格高 */
    private static final int FEAT_GAP_D = 5;      /* dp：列间隙 */
    private static final int FEAT_ROWGAP_D = 6;   /* dp：行间隙 */
    private static final int FEAT_TOP_D = 12;     /* dp：舞台顶部留白 */

    /** 这两格不是切页签，而是单独开一页：签到、我的合集。 */
    private static final int FEAT_SIGN = -1;
    private static final int FEAT_COL = -2;
    private static final int[] FEAT_TAB = {
            Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_FURRY,
            Pages.TAB_PLUGINS, Pages.TAB_ME, Pages.TAB_USERS,
            FEAT_SIGN, Pages.TAB_SETTINGS, FEAT_COL};

    private static String[][] featItems(Activity a) {
        return new String[][]{
                {a.getString(R.string.feat_1_title), a.getString(R.string.feat_1_desc)},
                {a.getString(R.string.feat_2_title), a.getString(R.string.feat_2_desc)},
                {a.getString(R.string.feat_3_title), a.getString(R.string.feat_3_desc)},
                {a.getString(R.string.feat_4_title), a.getString(R.string.feat_4_desc)},
                {a.getString(R.string.feat_5_title), a.getString(R.string.feat_5_desc)},
                {a.getString(R.string.feat_6_title), a.getString(R.string.feat_6_desc)},
                {a.getString(R.string.feat_7_title), a.getString(R.string.feat_7_desc)},
                {a.getString(R.string.feat_8_title), a.getString(R.string.feat_8_desc)},
                {a.getString(R.string.feat_9_title), a.getString(R.string.feat_9_desc)}};
    }

    /** 点某一格：多半是切底栏页签，签到与我的合集各自开页。 */
    private static void openFeat(Activity a, Pages.Host host, int slot) {
        int tab = FEAT_TAB[((slot % FEAT_N) + FEAT_N) % FEAT_N];
        if (tab == FEAT_SIGN) {
            SignActivity.open(a);
            return;
        }
        if (tab == FEAT_COL) {
            ColActivity.open(a);
            return;
        }
        if (host != null) host.openTab(tab);
    }

    /** 液态玻璃功能一览：留白列表，九条都能点。 */
    private View glassFeatures(Activity a, Palette p, final Pages.Host host) {
        LinearLayout card = GlassPages.card(a, p);
        card.addView(sectionHead(a, p, a.getString(R.string.home_features_title)));
        String[][] items = featItems(a);
        for (int i = 0; i < items.length; i++) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(a, i == 0 ? 14 : 11), 0, Ui.dp(a, 11));
            row.setClickable(true);
            row.setFocusable(true);
            TextView num = Ui.tv(a, String.format(java.util.Locale.US, "0%d", i + 1), 10.5f, p.primary, true);
            num.setLetterSpacing(0.08f);
            row.addView(num, new LinearLayout.LayoutParams(Ui.dp(a, 34),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout text = Ui.col(a);
            text.addView(Ui.tv(a, items[i][0], 14.5f, p.text, true));
            TextView desc = Ui.tv(a, items[i][1], 12, p.textSub);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            desc.setPadding(0, Ui.dp(a, 3), 0, 0);
            text.addView(desc);
            row.addView(text, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(a, "›", 15, p.primary, false));
            final int slot = i;
            row.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
                @Override public void onClick(View v) { openFeat((Activity) v.getContext(), host, slot); }
            }));
            Ui.glassPress(a, row);
            card.addView(row);
        }
        return card;
    }

    /**
     * 九格功能一览（3 × 3）：高亮不是某一格「变底色」，而是一块色块按上面的节奏一格一格滑过去，
     * 走到行尾接着换到下一行第一格，走完第九格从右下溜出画面、同时从左上再滑进来一块接上第一格；
     * 滑到位先停一下，边缘轻轻弹一下（0.3 秒），再停住等下一轮。九格各自可点。
     */
    private View featuresCard(Activity a, Palette p, final Pages.Host host) {
        if (GlassStyle.on(a)) return glassFeatures(a, p, host);
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.bg(a, p.surface, 18));
        card.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));

        card.addView(sectionHead(a, p, a.getString(R.string.home_features_title)));

        /* 不再给 stage 加内边距：色块和格子必须在同一套坐标里，否则会差出一截 */
        FrameLayout stage = new FrameLayout(a);

        final LinearLayout grid = Ui.col(a);
        String[][] items = featItems(a);
        final Cell[] cells = new Cell[FEAT_N];
        for (int r = 0; r < FEAT_ROWS; r++) {
            LinearLayout line = Ui.row(a);
            line.setGravity(Gravity.TOP);
            if (r > 0) line.setPadding(0, Ui.dp(a, FEAT_ROWGAP_D), 0, 0);
            for (int c = 0; c < FEAT_COLS; c++) {
                final int idx = r * FEAT_COLS + c;
                if (c > 0) line.addView(Ui.hspacer(a, FEAT_GAP_D));
                cells[idx] = cell(a, p, items[idx][0], items[idx][1]);
                View root = cells[idx].root;
                root.setClickable(true);
                root.setFocusable(true);
                root.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
                    @Override public void onClick(View v) { openFeat((Activity) v.getContext(), host, idx); }
                }));
                Ui.glassPress(a, root);
                line.addView(root, new LinearLayout.LayoutParams(0, Ui.dp(a, FEAT_CELL_D), 1f));
            }
            grid.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        /* 两块一样的色块交替用：一块溜出去的时候另一块从左上滑进来，接上第一格 */
        final View[] glows = new View[2];
        for (int i = 0; i < glows.length; i++) {
            View g = new View(a);
            g.setBackground(featureGlow(a, p));
            g.setAlpha(0f);
            stage.addView(g, new FrameLayout.LayoutParams(0, 0));
            glows[i] = g;
        }

        FrameLayout.LayoutParams gridLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.topMargin = Ui.dp(a, FEAT_TOP_D);
        stage.addView(grid, gridLp);
        card.addView(stage);

        final Handler ui = new Handler(Looper.getMainLooper());
        final int[] lit = {0};
        final int[] carrier = {0};
        final Runnable[] step = new Runnable[1];

        final Runnable snap = new Runnable() {
            @Override
            public void run() {
                if (grid.getWidth() < Ui.dp((Activity) grid.getContext(), 30)) {
                    ui.postDelayed(this, 30);
                    return;
                }
                applyGlowBox(glows[0], glowBox(a, grid, 0, 0));
                lit[0] = 0;
                carrier[0] = 0;
                glows[1].setAlpha(0f);
                styleCell(a, cells, p, 0);
                glows[0].setAlpha(1f);
                final Runnable settle = new Runnable() {
                    @Override
                    public void run() {
                        applyGlowBox(glows[0], glowBox(a, grid, 0, 0));
                    }
                };
                ui.postDelayed(settle, 80);
                ui.removeCallbacks(step[0]);
                ui.postDelayed(step[0], CardBoard.PERIOD_MS);
            }
        };

        step[0] = new Runnable() {
            @Override
            public void run() {
                int from = lit[0];
                int to = (from + 1) % FEAT_N;
                View now = glows[carrier[0]];
                View next = glows[1 - carrier[0]];
                if (to == 0) sweepGlow(a, grid, now, next, cells, p, lit, carrier);
                else moveGlow(a, grid, now, cells, p, from, to, lit);
                /* 节奏固定：一格滑完（0.9 秒）+ 弹一下（0.3 秒）+ 停住，等下一个 1.5 秒周期 */
                ui.postDelayed(this, CardBoard.PERIOD_MS);
            }
        };

        stage.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                ui.removeCallbacks(snap);
                ui.post(snap);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                ui.removeCallbacks(snap);
                ui.removeCallbacks(step[0]);
            }
        });
        return card;
    }

    /** 位移占整段动画的比例：后面那一段留给回弹抖动。 */
    private static final float SLIDE_PART = 0.78f;

    /**
     * 色块滑到下一格：移动中先横向拉长、纵向压扁（像一块果冻被推着走），
     * 带着惯性冲过格子再收回来，到位后余劲抖两下；行尾滑到下一行时纵向也要走一段。
     * 文字颜色跟着色块覆盖的位置渐变，块盖住哪格哪格才变白，块一挪开那格立刻回深色。
     */
    private void moveGlow(final Activity a, final View grid, final View glow, final Cell[] cells,
                          final Palette p, final int from, final int to, final int[] lit) {
        int[] fromBox = glowBox(a, grid, from);
        int[] toBox = glowBox(a, grid, to);
        final int spanX = toBox[0] - fromBox[0];
        final int spanY = toBox[1] - fromBox[1];
        applyGlowBox(glow, fromBox);

        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        final boolean glass = GlassStyle.on(a);
        anim.setDuration(glass ? 560 : 900);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator v) {
                float t = (float) v.getAnimatedValue();
                float moveT = Math.min(1f, t / SLIDE_PART);

                /* easeOutBack：滑出去时略微过头一点，再被拉回来，就是那种惯性 */
                float q = moveT - 1f;
                float e = glass ? GlassAnim.ease().getInterpolation(moveT)
                        : 1f + 2.15f * q * q * q + 1.15f * q * q;
                glow.setTranslationX(spanX * e);
                glow.setTranslationY(spanY * e);

                float squash;
                if (t < SLIDE_PART) {
                    squash = (float) Math.sin(Math.PI * moveT);          /* 推到一半时最扁 */
                } else {
                    /* 到位后阻尼振荡：抖两下就停，越抖越小 */
                    float b = (t - SLIDE_PART) / (1f - SLIDE_PART);
                    squash = -(float) (Math.exp(-3.6f * b) * Math.sin(Math.PI * 2.3f * b));
                }
                glow.setScaleX(1f + 0.085f * squash);
                glow.setScaleY(1f - 0.105f * squash);

                /* 蒙版：色块压到哪儿哪儿才变白，离开就恢复 */
                float k = Math.min(1f, Math.max(0f, (Math.min(e, 1f) - 0.10f) / 0.70f));
                tint(cells[from], p, 1f - k);
                tint(cells[to], p, k);
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator v) {
                placeGlow(glow, toBox[0], toBox[1]);
                glow.setScaleX(1f);
                glow.setScaleY(1f);
                styleCell(a, cells, p, to);
                lit[0] = to;
            }
        });
        anim.start();
    }

    /**
     * 走完第九格之后不是跳回第一格，而是接着往右滑出画面：同一时间，
     * 左上再滑进来一块新的落到第一格上，一进一出正好接上，看起来就是一整块在循环。
     */
    private void sweepGlow(final Activity a, final View grid, final View out, final View in,
                           final Cell[] cells, final Palette p,
                           final int[] lit, final int[] carrier) {
        int[] aBox = glowBox(a, grid, FEAT_COLS - 1, FEAT_ROWS - 1);       /* 现在待的地方 */
        int[] bBox = glowBox(a, grid, FEAT_COLS, FEAT_ROWS - 1);           /* 右边外面 */
        int[] cBox = glowBox(a, grid, -1, 0);                              /* 左上外面 */
        int[] dBox = glowBox(a, grid, 0, 0);                               /* 要接上的第一格 */

        applyGlowBox(out, aBox);
        applyGlowBox(in, cBox);
        in.setAlpha(1f);
        in.setScaleX(1f);
        in.setScaleY(1f);

        final int outSpan = bBox[0] - aBox[0];
        final int inSpan = dBox[0] - cBox[0];

        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        final boolean glass = GlassStyle.on(a);
        anim.setDuration(glass ? 560 : 900);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator v) {
                float t = (float) v.getAnimatedValue();
                float moveT = Math.min(1f, t / SLIDE_PART);
                float q = moveT - 1f;
                float e = glass ? GlassAnim.ease().getInterpolation(moveT)
                        : 1f + 2.15f * q * q * q + 1.15f * q * q;

                out.setTranslationX(outSpan * e);
                in.setTranslationX(inSpan * e);

                float squash;
                if (t < SLIDE_PART) {
                    squash = (float) Math.sin(Math.PI * moveT);
                } else {
                    float b = (t - SLIDE_PART) / (1f - SLIDE_PART);
                    squash = -(float) (Math.exp(-3.6f * b) * Math.sin(Math.PI * 2.3f * b));
                }
                out.setScaleX(1f + 0.085f * squash);
                out.setScaleY(1f - 0.105f * squash);
                in.setScaleX(1f + 0.085f * squash);
                in.setScaleY(1f - 0.105f * squash);

                float k = Math.min(1f, Math.max(0f, (Math.min(e, 1f) - 0.10f) / 0.70f));
                tint(cells[FEAT_N - 1], p, 1f - k);   /* 旧的盖住的那格慢慢褪回深字 */
                tint(cells[0], p, k);                 /* 新滑进来的那块把第一格顶成白字 */
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator v) {
                out.setAlpha(0f);
                out.setTranslationX(0);
                out.setTranslationY(0);
                out.setScaleX(1f);
                out.setScaleY(1f);
                placeGlow(in, dBox[0], dBox[1]);
                styleCell(a, cells, p, 0);
                lit[0] = 0;
                carrier[0] = 1 - carrier[0];
            }
        });
        anim.start();
    }

    /**
     * 色块在某格上的几何位置：按行、列直接算出来（等宽分列 + 固定列间隙，等高分行 + 固定行间隙），
     * 不去读 getWidth() 之外的东西——首帧尚未量完时量到的旧尺寸会让色块比格子小一圈。
     * col / row 允许越界一格（-1 或 = 列数 / 行数），那是「画面外」的位置。
     */
    private static int[] glowBox(Activity a, View grid, int col, int row) {
        int gap = Ui.dp(a, FEAT_GAP_D);
        int cw = Math.max(1, (grid.getWidth() - gap * (FEAT_COLS - 1)) / FEAT_COLS);
        int left = col * (cw + gap);
        int top = Ui.dp(a, FEAT_TOP_D) + row * (Ui.dp(a, FEAT_CELL_D) + Ui.dp(a, FEAT_ROWGAP_D));
        return new int[]{left, top, cw, Ui.dp(a, FEAT_CELL_D)};
    }

    private static int[] glowBox(Activity a, View grid, int index) {
        int i = ((index % FEAT_N) + FEAT_N) % FEAT_N;
        return glowBox(a, grid, i % FEAT_COLS, i / FEAT_COLS);
    }

    private static void applyGlowBox(View glow, int[] box) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) glow.getLayoutParams();
        lp.leftMargin = box[0];
        lp.topMargin = box[1];
        lp.width = box[2];
        lp.height = box[3];
        glow.setLayoutParams(lp);
        glow.setTranslationX(0);
        glow.setTranslationY(0);
    }

    /** 功能格上那块深色：一层实底 + 一层从顶部往下淡出的高光，看着像一块半透明的果冻。 */
    private static Drawable featureGlow(Activity a, Palette p) {
        GradientDrawable fill = Ui.bg(a, p.deep, 14);
        GradientDrawable shine = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x30FFFFFF, 0x00FFFFFF});
        shine.setCornerRadius(Ui.dp(a, 14));
        return new LayerDrawable(new Drawable[]{fill, shine});
    }

    /** 把色块落到某一格：改 margin 定位置，同时清掉过渡位移，避免两次位移叠加。 */
    private static void placeGlow(View glow, int left, int top) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) glow.getLayoutParams();
        lp.leftMargin = left;
        lp.topMargin = top;
        glow.setLayoutParams(lp);
        glow.setTranslationX(0);
        glow.setTranslationY(0);
    }

    /** 按「被色块盖住的程度」上色：on=1 白字，on=0 深字，中间就是过渡。 */
    private void tint(Cell c, Palette p, float on) {
        if (c.on == on) return;
        c.on = on;
        c.title.setTextColor(mix(p.text, 0xFFFFFFFF, on));
        c.desc.setTextColor(mix(p.textSub, 0xCCFFFFFF, on));
    }

    private static int mix(int from, int to, float k) {
        if (k <= 0f) return from;
        if (k >= 1f) return to;
        int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * k);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** 一格功能：标题 + 细虚线 + 说明。 */
    private static final class Cell {
        View root;
        TextView title;
        Deco.DashLine rule;
        TextView desc;
        Drawable stroke;
        float on = -1f;
    }

    private Cell cell(Activity a, Palette p, String title, String desc) {
        Cell out = new Cell();
        LinearLayout box = Ui.col(a);
        box.setPadding(Ui.dp(a, 5), Ui.dp(a, 9), Ui.dp(a, 5), Ui.dp(a, 9));
        box.setMinimumHeight(Ui.dp(a, FEAT_CELL_D));
        out.root = box;

        TextView t = Ui.tv(a, title, 9.5f, p.text, true);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        out.title = t;
        box.addView(t);

        Deco.DashLine rule = new Deco.DashLine(a, p.primary, 1f);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 5));
        ruleLp.topMargin = Ui.dp(a, 5);
        out.rule = rule;
        box.addView(rule, ruleLp);

        TextView d = Ui.tv(a, desc, 8.5f, p.textSub);
        d.setMaxLines(3);
        d.setLineSpacing(Ui.dp(a, 2), 1f);
        d.setPadding(0, Ui.dp(a, 4), 0, 0);
        out.desc = d;
        box.addView(d);
        return out;
    }

    /** 高亮格白字，其余深字；格子只画细描边，深色底由底下那块滑动的色块负责。 */
    private void styleCell(Activity a, Cell[] cells, Palette p, int lit) {
        for (int i = 0; i < cells.length; i++) {
            Cell c = cells[i];
            if (c.stroke == null) c.stroke = Ui.bgStroke(a, 0x00000000, 14, p.divider, 1);
            if (c.root.getBackground() != c.stroke) c.root.setBackground(c.stroke);
            tint(c, p, i == lit ? 1f : 0f);
        }
    }

    // ---------- 共用 ----------

    /** 板块标题：薄荷色竖条 + 标题，与参考图左侧那一小竖条一致。 */
    private View sectionHead(Activity a, Palette p, String title) {
        LinearLayout head = Ui.row(a);
        if (GlassStyle.on(a)) {
            TextView t = Ui.tv(a, title, 12, p.textSub, true);
            t.setLetterSpacing(0.08f);
            head.addView(t);
        } else {
            View bar = new View(a);
            bar.setBackground(Ui.bg(a, p.primary, 2));
            head.addView(bar, new LinearLayout.LayoutParams(Ui.dp(a, 4), Ui.dp(a, 17)));
            head.addView(Ui.hspacer(a, 9));
            head.addView(Ui.tv(a, title, 15.5f, p.text, true));
        }
        return head;
    }

    /* ------------------------------------------------------------------ */
    /* 新春首页：完全独立版式，不复用薄荷的圆盘、转盘和滑动色块             */
    /* ------------------------------------------------------------------ */

    private void buildSpringHome(Activity a, Palette p, LayoutCfg cfg, final Pages.Host host) {
        LinearLayout col = Pages.body(this, a, p, cfg);
        col.addView(springHero(a, p, cfg));
        col.addView(Ui.spacer(a, SpringStyle.dp(a, cfg.landscape ? 18 : 26)));
        col.addView(springQuickLinks(a, p, host));
        col.addView(Ui.spacer(a, SpringStyle.dp(a, cfg.landscape ? 16 : 24)));
        col.addView(springDetail(a, p, cfg));
        col.addView(Ui.spacer(a, SpringStyle.dp(a, cfg.landscape ? 16 : 24)));
        col.addView(springFeatures(a, p, host));
        col.addView(Ui.spacer(a, SpringStyle.dp(a, 14)));
        col.addView(Editions.card(a, p));
        Fx.appearOnScroll(col, LocaleHelper.animFactor(a));
    }

    /** 卷首不是一张卡片：左侧书脊、右侧大字与题跋，底下只留一根收卷细线。 */
    private View springHero(Activity a, Palette p, LayoutCfg cfg) {
        boolean compact = cfg.landscape;
        FrameLayout frame = new FrameLayout(a);
        int d = SpringStyle.dp(a, 1);
        LinearLayout paper = Ui.col(a);
        paper.setPadding(SpringStyle.dp(a, compact ? 20 : 26),
                SpringStyle.dp(a, compact ? 16 : 24),
                SpringStyle.dp(a, compact ? 18 : 24),
                SpringStyle.dp(a, compact ? 16 : 22));
        GradientDrawable paperBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{SpringStyle.paperTop(a), SpringStyle.paper(a)});
        paper.setBackground(paperBg);

        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView kicker = Ui.tv(a, "FGH", 9, SpringStyle.accent(a), true);
        kicker.setLetterSpacing(0.28f);
        kicker.setTypeface(SpringStyle.typeface(a, true));
        top.addView(kicker);
        View topRule = new View(a);
        topRule.setBackgroundColor(SpringStyle.goldSoft(a));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(0, d, 1f);
        trLp.leftMargin = SpringStyle.dp(a, 9);
        top.addView(topRule, trLp);
        TextView year = Ui.tv(a, "丙午 · 2027", 9, SpringStyle.gold(a), false);
        year.setLetterSpacing(0.12f);
        year.setPadding(SpringStyle.dp(a, 9), 0, 0, 0);
        top.addView(year);
        paper.addView(top);

        TextView title = Ui.tv(a, a.getString(R.string.app_name), compact ? 25 : 32,
                SpringStyle.ink(a), true);
        title.setTypeface(SpringStyle.typeface(a, true));
        title.setLetterSpacing(0.06f);
        title.setLineSpacing(SpringStyle.dp(a, 2), 1f);
        title.setPadding(0, SpringStyle.dp(a, compact ? 14 : 20), 0, 0);
        paper.addView(title);

        View shortRule = new View(a);
        shortRule.setBackgroundColor(SpringStyle.accent(a));
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                SpringStyle.dp(a, 48), SpringStyle.dp(a, 2));
        srLp.topMargin = SpringStyle.dp(a, 14);
        paper.addView(shortRule, srLp);

        TextView quote = Ui.tv(a, a.getString(R.string.home_quote), compact ? 11 : 12.5f,
                SpringStyle.subInk(a));
        quote.setTypeface(SpringStyle.typeface(a, false));
        quote.setLineSpacing(SpringStyle.dp(a, 5), 1.08f);
        quote.setPadding(0, SpringStyle.dp(a, 15), SpringStyle.dp(a, 34), 0);
        paper.addView(quote);

        LinearLayout foot = Ui.row(a);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(0, SpringStyle.dp(a, compact ? 16 : 22), 0, 0);
        TextView sub = Ui.tv(a, a.getString(R.string.home_hero_sub), compact ? 10 : 10.5f,
                SpringStyle.accent(a), true);
        sub.setTypeface(SpringStyle.typeface(a, true));
        sub.setLetterSpacing(0.03f);
        foot.addView(sub, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mark = Ui.tv(a, "春", 10, SpringStyle.onAccent(a), true);
        mark.setGravity(Gravity.CENTER);
        mark.setTypeface(SpringStyle.typeface(a, true));
        GradientDrawable seal = new GradientDrawable();
        seal.setColor(SpringStyle.accent(a));
        seal.setCornerRadius(SpringStyle.dp(a, 1));
        seal.setStroke(Math.max(1, d), SpringStyle.gold(a));
        mark.setBackground(seal);
        foot.addView(mark, new LinearLayout.LayoutParams(SpringStyle.dp(a, 21),
                SpringStyle.dp(a, 21)));
        paper.addView(foot);

        View spine = new View(a);
        spine.setBackgroundColor(SpringStyle.accent(a));
        FrameLayout.LayoutParams spineLp = new FrameLayout.LayoutParams(
                SpringStyle.dp(a, 5), ViewGroup.LayoutParams.MATCH_PARENT);
        spineLp.gravity = Gravity.START;
        frame.addView(spine, spineLp);
        frame.addView(paper, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View bottom = new View(a);
        bottom.setBackgroundColor(SpringStyle.goldSoft(a));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d);
        blp.gravity = Gravity.BOTTOM;
        blp.leftMargin = SpringStyle.dp(a, 12);
        blp.rightMargin = SpringStyle.dp(a, 12);
        frame.addView(bottom, blp);
        return frame;
    }

    /** 目录：序号是淡金大字，正文缩进，行距不平均，像书页目录而不是四张列表卡。 */
    private View springQuickLinks(Activity a, Palette p, final Pages.Host host) {
        LinearLayout block = Ui.col(a);
        block.addView(springSection(a, "目录 / INDEX"));
        int[] titles = {R.string.card_title_apps, R.string.card_title_ai,
                R.string.card_title_furry, R.string.card_title_plug};
        int[] descs = {R.string.card_apps_desc, R.string.card_ai_desc,
                R.string.card_furry_desc, R.string.card_plug_desc};
        int[] tabs = {Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_FURRY, Pages.TAB_PLUGINS};
        for (int i = 0; i < 4; i++) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            row.setPadding(0, SpringStyle.dp(a, 13), 0, SpringStyle.dp(a, 13));
            TextView num = Ui.tv(a, String.format(java.util.Locale.US, "%02d", i + 1),
                    22, SpringStyle.goldSoft(a), true);
            num.setTypeface(SpringStyle.typeface(a, true));
            num.setAlpha(0.72f);
            row.addView(num, new LinearLayout.LayoutParams(SpringStyle.dp(a, 44),
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout text = Ui.col(a);
            TextView t = Ui.tv(a, a.getString(titles[i]), 15.5f, SpringStyle.ink(a), true);
            t.setTypeface(SpringStyle.typeface(a, true));
            t.setLetterSpacing(0.04f);
            text.addView(t);
            TextView de = Ui.tv(a, a.getString(descs[i]), 11, SpringStyle.subInk(a));
            de.setTypeface(SpringStyle.typeface(a, false));
            de.setMaxLines(2);
            de.setEllipsize(TextUtils.TruncateAt.END);
            de.setPadding(0, SpringStyle.dp(a, 4), SpringStyle.dp(a, 12), 0);
            text.addView(de);
            row.addView(text, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView arrow = Ui.tv(a, "→", 12, SpringStyle.accent(a), false);
            row.addView(arrow);

            final int tab = tabs[i];
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (host != null) host.openTab(tab); }
            });
            Ui.glassPress(a, row);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = SpringStyle.dp(a, i % 2 == 0 ? 0 : 14);
            block.addView(row, lp);
            if (i < 3) {
                View line = new View(a);
                line.setBackgroundColor(SpringStyle.divider(a));
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.8f));
                llp.leftMargin = SpringStyle.dp(a, 44);
                block.addView(line, llp);
            }
        }
        return block;
    }

    /** 正文三段：朱砂小字作边注，正文直接落在纸上，不套第三个卡片。 */
    private View springDetail(Activity a, Palette p, LayoutCfg cfg) {
        LinearLayout block = Ui.col(a);
        block.addView(springSection(a, a.getString(R.string.home_detail_title)));
        String[] bullets = {a.getString(R.string.home_detail_b1),
                a.getString(R.string.home_detail_b2), a.getString(R.string.home_detail_b3)};
        String[] marks = {"一", "二", "三"};
        for (int i = 0; i < bullets.length; i++) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            row.setPadding(0, SpringStyle.dp(a, 10), 0, SpringStyle.dp(a, 10));
            TextView mark = Ui.tv(a, marks[i], 10, SpringStyle.accent(a), true);
            mark.setTypeface(SpringStyle.typeface(a, true));
            mark.setGravity(Gravity.CENTER);
            row.addView(mark, new LinearLayout.LayoutParams(SpringStyle.dp(a, 18),
                    SpringStyle.dp(a, 26)));
            TextView tv = Ui.tv(a, bullets[i], 12.5f, SpringStyle.ink(a));
            tv.setTypeface(SpringStyle.typeface(a, false));
            tv.setLineSpacing(SpringStyle.dp(a, 5), 1.08f);
            tv.setPadding(SpringStyle.dp(a, 12), 0, 0, 0);
            row.addView(tv, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            block.addView(row);
            if (i < bullets.length - 1) {
                View line = new View(a);
                line.setBackgroundColor(SpringStyle.divider(a));
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.7f));
                llp.leftMargin = SpringStyle.dp(a, 30);
                block.addView(line, llp);
            }
        }
        return block;
    }

    /** 功能谱：编号退到页边，标题与说明一高一低，九条都能点（点哪条进哪一页）。 */
    private View springFeatures(Activity a, Palette p, final Pages.Host host) {
        LinearLayout block = Ui.col(a);
        block.addView(springSection(a, a.getString(R.string.home_features_title)));
        String[][] items = featItems(a);
        for (int i = 0; i < items.length; i++) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            row.setPadding(0, SpringStyle.dp(a, i == 0 ? 12 : 9), 0,
                    SpringStyle.dp(a, 9));
            TextView num = Ui.tv(a, String.format(java.util.Locale.US, "%02d", i + 1),
                    9.5f, SpringStyle.gold(a), true);
            num.setLetterSpacing(0.04f);
            num.setTypeface(SpringStyle.typeface(a, true));
            row.addView(num, new LinearLayout.LayoutParams(SpringStyle.dp(a, 30),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout text = Ui.col(a);
            TextView t = Ui.tv(a, items[i][0], 14, SpringStyle.ink(a), true);
            t.setTypeface(SpringStyle.typeface(a, true));
            text.addView(t);
            TextView de = Ui.tv(a, items[i][1], 11.5f, SpringStyle.subInk(a));
            de.setTypeface(SpringStyle.typeface(a, false));
            de.setMaxLines(2);
            de.setEllipsize(TextUtils.TruncateAt.END);
            de.setLineSpacing(SpringStyle.dp(a, 3), 1.05f);
            de.setPadding(0, SpringStyle.dp(a, 3), SpringStyle.dp(a, 10), 0);
            text.addView(de);
            row.addView(text, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(a, "→", 11, SpringStyle.accent(a), false));
            final int slot = i;
            row.setClickable(true);
            row.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
                @Override public void onClick(View v) { openFeat((Activity) v.getContext(), host, slot); }
            }));
            Ui.glassPress(a, row);
            block.addView(row);
        }
        return block;
    }

    private View springSection(Activity a, String title) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, SpringStyle.dp(a, 14), 0, SpringStyle.dp(a, 8));
        View bar = new View(a);
        bar.setBackgroundColor(SpringStyle.accent(a));
        row.addView(bar, new LinearLayout.LayoutParams(
                SpringStyle.dp(a, 4), SpringStyle.dp(a, 4)));
        TextView t = Ui.tv(a, title, 12, SpringStyle.accent(a), true);
        t.setTypeface(SpringStyle.typeface(a, true));
        t.setLetterSpacing(0.16f);
        t.setPadding(SpringStyle.dp(a, 9), 0, SpringStyle.dp(a, 12), 0);
        row.addView(t);
        View line = new View(a);
        line.setBackgroundColor(SpringStyle.divider(a));
        row.addView(line, new LinearLayout.LayoutParams(0, SpringStyle.dp(a, 1), 1f));
        return row;
    }

}
