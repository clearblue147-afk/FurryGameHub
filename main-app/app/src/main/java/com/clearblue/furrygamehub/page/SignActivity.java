package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.ProfileStore;
import com.clearblue.furrygamehub.data.Xp;
import com.clearblue.furrygamehub.ui.Bars;
import com.clearblue.furrygamehub.ui.LevelLook;
import com.clearblue.furrygamehub.ui.Pages;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;

/**
 * 签到页：一屏看一个月，签到只认手动按按钮。
 *
 * 上面是等级与经验：等级圆片、进度条、连续天数、本月已签、累计天数；
 * 下面是日历：签过的日子用等级色填满并打勾，今天单独描一圈，往后的日子压暗。
 * 经验只从按按钮来，打开应用本身不加，否则上线退线能反复刷。
 */
public class SignActivity extends Activity {

    private Palette p;
    private LinearLayout body;
    private LinearLayout grid;
    private TextView monthView;
    private TextView monthStat;
    private Calendar shown = Calendar.getInstance();
    private HashSet<String> marked = new HashSet<String>();

    public static void open(Context c) {
        try {
            c.startActivity(new Intent(c, SignActivity.class));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SignActivity"); }
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(com.clearblue.furrygamehub.LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        Bars.edgeToEdge(getWindow());
        try { Bars.sync(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SignActivity"); }
        View built = build();
        setContentView(built);
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(this)) {
            com.clearblue.furrygamehub.ui.GlassPages.legibleTree(this, p, built);
        }
        repaint();
    }

    @Override protected void onResume() {
        super.onResume();
        /* 从别处回来（比如管理层刚改了等级）顺手重画一次 */
        try { repaint(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SignActivity"); }
    }

    private View build() {
        /* 独立页也要跟主界面同一套底：玻璃下铺壁纸透镜，新春下铺宣纸，
           不然签到页在玻璃里是一块死黑、在新春里是一块平涂米色。 */
        android.widget.FrameLayout shell = new android.widget.FrameLayout(this);
        LinearLayout root = Ui.col(this);
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(this)) {
            shell.setBackgroundColor(p.bg);
            android.widget.FrameLayout backdrop = new android.widget.FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new com.clearblue.furrygamehub.ui.GlassWallpaperView(this,
                            com.clearblue.furrygamehub.wallpaper.WallpaperStore.resolve(this)),
                    new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new com.clearblue.furrygamehub.ui.GlassSheenView(this),
                    new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            shell.addView(backdrop, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) {
            root.setBackgroundColor(p.bg);
        }
        int pad = Ui.dp(this, 16);

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 4));
        TextView back = Ui.tv(this, "‹", 26, p.text, true);
        back.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 10), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        head.addView(Ui.tv(this, tr("签到", "簽到", "Check in"), 18, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView thisMonth = Ui.tv(this, tr("回到本月", "回到本月", "This month"), 12, p.primary, true);
        thisMonth.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        thisMonth.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                shown = Calendar.getInstance();
                repaint();
            }
        });
        head.addView(thisMonth);
        root.addView(head);

        ScrollView sv = new ScrollView(this);
        body = Ui.col(this);
        body.setPadding(pad, 0, pad, Ui.dp(this, 28));
        sv.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        shell.addView(root, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return shell;
    }

    /** 圆角按风格走：新春用方正小角，其余保持原样。 */
    private float corner(float mint) {
        return com.clearblue.furrygamehub.ui.SpringStyle.on(this) ? 3f : mint;
    }

    private GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(this, r));
        g.setColor(color);
        return g;
    }

    private GradientDrawable ring(int color, int strokePx, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(this, r));
        g.setColor(0);
        g.setStroke(strokePx, color);
        return g;
    }

    /** 整页重画：等级、经验条、三格数据、日历、按钮全跟着签到状态变。 */
    private void repaint() {
        String uid = ProfileStore.id(this);
        marked = new HashSet<String>(Xp.signedDays(this, uid));
        body.removeAllViews();

        int lv = Xp.level(this, uid);
        long into = Xp.into(this, uid);
        long need = Xp.needFor(lv);
        long total = Xp.total(this, uid);
        float ratio = lv >= Xp.MAX_LEVEL ? 1f : (need <= 0 ? 0f : (float) Math.min(1d, (double) into / (double) need));
        int lvColor = LevelLook.color(lv);

        /* ---- 等级与经验 ---- */
        LinearLayout hero = Ui.col(this);
        hero.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        hero.setBackground(Pages.cardBg(this, p, 16));

        LinearLayout topRow = Ui.row(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = new TextView(this);
        badge.setText(String.valueOf(lv));
        badge.setTextSize(19);
        badge.setTypeface(badge.getTypeface(), android.graphics.Typeface.BOLD);
        badge.setTextColor(0xFFFFFFFF);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(lvColor);
        badge.setBackground(badgeBg);
        topRow.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));

        LinearLayout heroText = Ui.col(this);
        LinearLayout.LayoutParams hTxtLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hTxtLp.leftMargin = Ui.dp(this, 12);
        heroText.addView(Ui.tv(this, tr("Lv." + lv + " · 共 " + total + " 经验",
                "Lv." + lv + " · 共 " + total + " 經驗", "Lv." + lv + " · " + total + " XP total"),
                15, p.text, true));
        heroText.addView(Ui.tv(this, lv >= Xp.MAX_LEVEL
                        ? tr("已满级，不用再攒", "已滿級，不用再攢", "Max level reached")
                        : tr("还差 " + Math.max(0, need - into) + " 点到 Lv." + (lv + 1),
                        "還差 " + Math.max(0, need - into) + " 點到 Lv." + (lv + 1),
                        Math.max(0, need - into) + " XP to Lv." + (lv + 1)),
                11.5f, p.textSub));
        topRow.addView(heroText, hTxtLp);
        hero.addView(topRow);

        /* 进度条：填色用等级色，深浅主题都压得住 */
        LinearLayout bar = Ui.row(this);
        bar.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        if (ratio > 0f) {
            View fill = new View(this);
            fill.setBackground(round(lvColor, 4));
            bar.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(this, 7), ratio));
        }
        View track = new View(this);
        track.setBackground(round(p.dark ? 0x22FFFFFF : 0x14000000, 4));
        bar.addView(track, new LinearLayout.LayoutParams(0, Ui.dp(this, 7), Math.max(0.001f, 1f - ratio)));
        hero.addView(bar);
        hero.addView(Ui.tv(this, lv >= Xp.MAX_LEVEL ? "" : (into + " / " + need),
                10.5f, p.textSub));

        /* 三格数据 */
        LinearLayout stats = Ui.row(this);
        stats.setPadding(0, Ui.dp(this, 12), 0, 0);
        stats.addView(statCell(tr("连续", "連續", "Streak"), tr(Xp.streak(this, uid) + " 天", Xp.streak(this, uid) + " 天",
                Xp.streak(this, uid) + " d")), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stats.addView(statCell(tr("本月", "本月", "This month"), tr(monthSigned() + " 天", monthSigned() + " 天",
                monthSigned() + " d")), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stats.addView(statCell(tr("累计", "累計", "Total"), tr(marked.size() + " 天", marked.size() + " 天",
                marked.size() + " d")), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(stats);
        body.addView(hero);
        body.addView(Ui.spacer(this, 12));

        /* ---- 日历 ---- */
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        card.setBackground(Pages.cardBg(this, p, 16));

        LinearLayout mrow = Ui.row(this);
        mrow.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = Ui.tv(this, "‹", 20, p.textSub, true);
        prev.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 2));
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                shown.add(Calendar.MONTH, -1);
                repaint();
            }
        });
        mrow.addView(prev);
        LinearLayout mtitle = Ui.col(this);
        monthView = Ui.tv(this, "", 15, p.text, true);
        monthView.setGravity(Gravity.CENTER);
        mtitle.addView(monthView);
        monthStat = Ui.tv(this, "", 10.5f, p.textSub);
        monthStat.setGravity(Gravity.CENTER);
        mtitle.addView(monthStat);
        mrow.addView(mtitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView next = Ui.tv(this, "›", 20, p.textSub, true);
        next.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 2));
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                shown.add(Calendar.MONTH, 1);
                repaint();
            }
        });
        mrow.addView(next);
        card.addView(mrow);
        card.addView(Ui.spacer(this, 6));

        String[] week = {tr("日", "日", "S"), tr("一", "一", "M"), tr("二", "二", "T"),
                tr("三", "三", "W"), tr("四", "四", "T"), tr("五", "五", "F"), tr("六", "六", "S")};
        LinearLayout wr = Ui.row(this);
        for (int i = 0; i < 7; i++) {
            TextView w = Ui.tv(this, week[i], 10, p.textSub, false);
            w.setGravity(Gravity.CENTER);
            wr.addView(w, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        card.addView(wr);
        card.addView(Ui.spacer(this, 4));

        grid = Ui.col(this);
        card.addView(grid);
        body.addView(card);
        body.addView(Ui.spacer(this, 10));

        /* 图例：省得有人问打了勾的是哪种状态 */
        LinearLayout legend = Ui.row(this);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        legend.addView(dot(lvColor, 10), new LinearLayout.LayoutParams(Ui.dp(this, 9), Ui.dp(this, 9)));
        legend.addView(padLeft(Ui.tv(this, tr("已签到", "已簽到", "Checked in"), 10.5f, p.textSub), 5));
        View gap = new View(this);
        legend.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 14), 1));
        legend.addView(dotRing(p.primary), new LinearLayout.LayoutParams(Ui.dp(this, 9), Ui.dp(this, 9)));
        legend.addView(padLeft(Ui.tv(this, tr("今天", "今天", "Today"), 10.5f, p.textSub), 5));
        body.addView(legend);
        body.addView(Ui.spacer(this, 12));

        /* ---- 签到按钮 ---- */
        boolean done = Xp.signedToday(this, uid);
        TextView btn = Ui.tv(this, done ? tr("今天已签到 ✓", "今天已簽到 ✓", "Checked in today ✓")
                        : tr("签到 · +5 经验", "簽到 · +5 經驗", "Check in · +5 XP"),
                15, 0xFFFFFFFF, true);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 15));
        if (done) {
            btn.setTextColor(p.textSub);
            btn.setBackground(round(p.dark ? 0x14FFFFFF : 0x0F000000, corner(16)));
        } else {
            GradientDrawable g = round(lvColor, corner(16));
            btn.setBackground(g);
            final int before = lv;
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int got = Xp.sign(SignActivity.this, ProfileStore.id(SignActivity.this));
                    if (got > 0) {
                        int now = Xp.level(SignActivity.this, ProfileStore.id(SignActivity.this));
                        Toast.makeText(SignActivity.this, now > before
                                        ? tr("签到成功，+5 经验，升到 Lv." + now + " 了", "簽到成功，+5 經驗，升到 Lv." + now + " 了",
                                        "Checked in, +5 XP, now Lv." + now)
                                        : tr("签到成功，+5 经验", "簽到成功，+5 經驗", "Checked in, +5 XP"),
                                Toast.LENGTH_SHORT).show();
                    }
                    repaint();
                }
            });
        }
        body.addView(btn);
        body.addView(Ui.spacer(this, 8));
        body.addView(Ui.tv(this, tr("只在手动签到后给经验；打开应用本身不加。连续签到只是记录，没有额外奖励。",
                        "只在手動簽到後給經驗；開啟應用本身不加。連續簽到只是記錄，沒有額外獎勵。",
                        "XP only when you press the button. Opening the app never grants XP; the streak is just a record."),
                11, p.textSub));

        paintMonth();
    }

    private View statCell(String key, String value) {
        LinearLayout c = Ui.col(this);
        c.setGravity(Gravity.CENTER);
        c.addView(Ui.tv(this, value, 14, p.text, true));
        c.addView(Ui.tv(this, key, 10.5f, p.textSub));
        return c;
    }

    private View dot(int color, float r) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        v.setBackground(g);
        return v;
    }

    private View dotRing(int color) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0);
        g.setStroke(Ui.dp(this, 1), color);
        v.setBackground(g);
        return v;
    }

    private View padLeft(View v, int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, dp);
        v.setLayoutParams(lp);
        return v;
    }

    private View spacer(int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, dp), 1));
        return v;
    }

    /** 本月签了几天（按当前显示的月份算）。 */
    private int monthSigned() {
        String prefix = new SimpleDateFormat("yyyy-MM", Locale.US).format(shown.getTime());
        int n = 0;
        for (String d : marked) if (d.startsWith(prefix)) n++;
        return n;
    }

    private void paintMonth() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        int lang = com.clearblue.furrygamehub.LocaleHelper.langIndex(this);
        String title;
        if (lang == 2) {
            title = new SimpleDateFormat("MMMM yyyy", Locale.US).format(shown.getTime());
        } else if (lang == 1) {
            title = new SimpleDateFormat("yyyy 年 M 月", Locale.US).format(shown.getTime());
        } else {
            title = new SimpleDateFormat("yyyy 年 M 月", Locale.CHINA).format(shown.getTime());
        }
        monthView.setText(title);
        int daysThisMonth = shown.getActualMaximum(Calendar.DAY_OF_MONTH);
        monthStat.setText(tr("本月签了 " + monthSigned() + " / " + daysThisMonth + " 天",
                "本月簽了 " + monthSigned() + " / " + daysThisMonth + " 天",
                monthSigned() + " / " + daysThisMonth + " days this month"));

        Calendar first = (Calendar) shown.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int lead = first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        Calendar nowCal = Calendar.getInstance();
        nowCal.set(Calendar.HOUR_OF_DAY, 0);
        nowCal.set(Calendar.MINUTE, 0);
        nowCal.set(Calendar.SECOND, 0);
        nowCal.set(Calendar.MILLISECOND, 0);

        String todayKey = f.format(nowCal.getTime());
        int lv = LevelLook.color(Xp.level(this, ProfileStore.id(this)));

        grid.removeAllViews();
        LinearLayout row = null;
        int col = 0;
        for (int i = 0; i < lead; i++) {
            if (col == 0) row = addRow();
            addCell(row, "", false, false);
            col++;
        }
        for (int d = 1; d <= days; d++) {
            if (col == 0) row = addRow();
            Calendar c = (Calendar) first.clone();
            c.set(Calendar.DAY_OF_MONTH, d);
            String key = f.format(c.getTime());
            boolean signed = marked.contains(key);
            boolean today = key.equals(todayKey);
            boolean future = c.after(nowCal);
            addCell(row, String.valueOf(d), signed, today, future);
            col++;
            if (col == 7) col = 0;
        }
        if (col != 0 && row != null) {
            while (col < 7) { addCell(row, "", false, false); col++; }
        }
    }

    private LinearLayout addRow() {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        grid.addView(r);
        return r;
    }

    private void addCell(LinearLayout row, String label, boolean signed, boolean today) {
        addCell(row, label, signed, today, false);
    }

    private void addCell(LinearLayout row, String label, boolean signed, boolean today, boolean future) {
        TextView t = new TextView(this);
        t.setText(signed ? "✓" : label);
        t.setTextSize(11.5f);
        t.setGravity(Gravity.CENTER);
        int lv = Xp.level(this, ProfileStore.id(this));
        int lvColor = LevelLook.color(lv);
        if (signed) {
            t.setTextColor(0xFFFFFFFF);
            t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
            t.setBackground(round(lvColor, corner(9)));
        } else if (today) {
            t.setTextColor(p.primary);
            t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
            t.setBackground(ring(p.primary, Math.max(1, Ui.dp(this, 1)), corner(9)));
        } else {
            t.setTextColor(future ? (p.dark ? 0x40FFFFFF : 0x33000000) : p.textSub);
            t.setBackground(null);
        }
        if (label.length() == 0 && !signed) t.setText("");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f);
        lp.setMargins(Ui.dp(this, 2), Ui.dp(this, 1), Ui.dp(this, 2), Ui.dp(this, 1));
        row.addView(t, lp);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
