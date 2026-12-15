package com.inkshelf.reader;

import android.app.Activity;
import com.inkshelf.core.ui.InkTr;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 墨阁外壳：4 个目的地，首页/书架/探索/我的；无桌面图标，由主软件启动。 */
public class MainActivity extends Activity {
    private static final int REQ_TREE = 3101;
    private Palette p;
    private FrameLayout content;
    private LinearLayout nav;
    private int page;
    private int shelfFilter;
    private String shelfQuery = "";
    private String shelfCategory = "";
    private boolean shelfSelect;
    private final java.util.Set<String> shelfSelected = new java.util.HashSet<>();
    private boolean customPage;
    private long readStarted;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        InkTr.setLanguage(LocaleHelper.language(this));
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        Backup.auto(this);
        Lock.gate(this, () -> {
            buildShell();
            if (!handleDeepLink(getIntent())) show(0);
            UpdateCenter.auto(this, (added, checked) -> runOnUiThread(() -> {
                if (added > 0) {
                    Tr.toast(this, "自动检查完成：发现 " + added + " 个新章节", Toast.LENGTH_LONG).show();
                    if (page == 0) show(0);
                }
            }));
        });
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (!handleDeepLink(intent)) show(0);
    }

    /** inkshelf://book/{id} 与 MangaDex 作品链接；打开失败就回首页。 */
    private boolean handleDeepLink(Intent intent) {
        if (intent == null || intent.getData() == null) return false;
        android.net.Uri uri = intent.getData();
        String id = "";
        if ("inkshelf".equals(uri.getScheme()) && "book".equals(uri.getHost()))
            id = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        if (id.length() > 0) {
            Store.Manga m = Store.manga(id, this);
            if (m != null) { openDetail(m); return true; }
            Tr.toast(this, "书架里没有这本书", Toast.LENGTH_SHORT).show();
            return false;
        }
        if ("mangadex.org".equals(uri.getHost())) {
            String path = uri.getPath() == null ? "" : uri.getPath();
            String remote = path.replaceFirst("^/(manga|title)/", "").replaceAll("/.*", "");
            if (remote.length() > 0) {
                Tr.toast(this, "正在打开 MangaDex 作品…", Toast.LENGTH_SHORT).show();
                MangaDexSource.loadManga(remote, (manga, error) -> runOnUiThread(() -> {
                    if (error != null || manga == null) {
                        Tr.toast(this, "打开失败：" + error, Toast.LENGTH_LONG).show(); return;
                    }
                    Store.Manga old = Store.manga(manga.id, this);
                    if (old != null) { openDetail(old); return; }
                    Store.save(this, manga);
                    openDetail(manga);
                }));
                return true;
            }
        }
        return false;
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{p.bg, p.mintPanel}));
        int status = statusHeight();
        root.setPadding(0, status, 0, 0);
        setContentView(root);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        nav.setBackground(Ui.strokeBg(this, p.surface, p.divider, 22, 0.6f));
        nav.setElevation(Ui.dp(this, 8));
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 64));
        navLp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 10));
        root.addView(nav, navLp);
        String[] labels = {"首页", "书架", "探索", "我的"};
        int[] icons = {R.drawable.ic_nav_home, R.drawable.ic_nav_shelf, R.drawable.ic_nav_explore, R.drawable.ic_nav_mine};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = Ui.col(this);
            item.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(this);
            iv.setImageResource(icons[i]);
            item.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            TextView label = Ui.tv(this, labels[i], 10.5f, p.textSub);
            label.setGravity(Gravity.CENTER);
            label.setIncludeFontPadding(false);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(this, 2);
            item.addView(label, llp);
            item.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            item.setOnClickListener(v -> show(idx));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            ilp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            nav.addView(item, ilp);
        }
    }

    private int statusHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Ui.dp(this, 24);
    }

    private void show(int idx) {
        page = idx; customPage = false;
        content.removeAllViews();
        for (int i = 0; i < nav.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) nav.getChildAt(i);
            ImageView icon = (ImageView) item.getChildAt(0);
            TextView label = (TextView) item.getChildAt(1);
            label.setGravity(Gravity.CENTER);
            int color = i == idx ? p.primary : p.textSub;
            icon.setColorFilter(color);
            label.setTextColor(color);
            label.setTypeface(Typeface.DEFAULT, i == idx ? Typeface.BOLD : Typeface.NORMAL);
            item.setBackground(i == idx ? Ui.bg(this, p.mintPanel, 18) : null);
            item.animate().scaleX(i == idx ? 1f : 0.96f).scaleY(i == idx ? 1f : 0.96f)
                    .setDuration(180).start();
        }
        if (idx == 0) content.addView(homePage());
        else if (idx == 1) content.addView(shelfPage());
        else if (idx == 2) content.addView(explorePage());
        else content.addView(minePage());
        content.setAlpha(0f);
        content.setTranslationY(Ui.dp(this, 10));
        content.animate().alpha(1f).translationY(0f).setDuration(260)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    private ScrollView scrollPage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(p.bg);
        return sv;
    }

    private LinearLayout pageCol(ScrollView sv) {
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 24));
        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return col;
    }

    private View homePage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        LinearLayout head = Ui.row(this);
        LinearLayout title = Ui.col(this);
        title.addView(Ui.tv(this, "墨阁", 28, p.text, true));
        title.addView(Ui.tv(this, "把喜欢的故事，安静地收进自己的书架。", 12, p.textSub));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mark = Ui.tv(this, "INKSHELF", 10, p.primary, true);
        head.addView(mark);
        col.addView(head);
        col.addView(Ui.spacer(this, 16));

        List<Store.Manga> lib = Store.library(this);
        if (lib.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.tv(this, "书架还是空的", 18, p.text, true));
            empty.addView(Ui.tv(this, "墨阁不内置任何漫画。导入本地文件夹，或搜索 MangaDex 在线源开始。", 12, p.textSub));
            empty.addView(Ui.spacer(this, 10));
            empty.addView(action("从本地文件夹开始", p.primary, p.onPrimary, v -> pickFolder()));
            empty.addView(Ui.spacer(this, 8));
            empty.addView(action("搜索 MangaDex 在线源", p.surfaceAlt, p.text, v -> startActivity(new Intent(this, OnlineActivity.class))));
            col.addView(empty);
        } else {
            Store.Manga picked = lib.get(0);
            for (Store.Manga x : lib) if (x.updated > picked.updated) picked = x;
            final Store.Manga m = picked;
            LinearLayout hero = card();
            LinearLayout row = Ui.row(this);
            row.addView(cover(m, 96, 128));
            row.addView(Ui.hspacer(this, 12));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, "继续阅读", 10, p.primary, true));
            info.addView(Ui.tv(this, m.title, 18, p.text, true));
            info.addView(Ui.tv(this, m.source + " · " + m.total + " 页", 11, p.textSub));
            info.addView(Ui.spacer(this, 8));
            TextView go = action("查看详情", p.primary, p.onPrimary, v -> openDetail(m));
            info.addView(go);
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            hero.addView(row);
            col.addView(hero);
        }
        col.addView(Ui.spacer(this, 12));

        LinearLayout stats = Ui.row(this);
        stat(stats, "书架", String.valueOf(lib.size()), p.text);
        int unread = 0; for (Store.Manga m : lib) unread += m.unread;
        stat(stats, "未读", String.valueOf(unread), p.primary);
        stat(stats, "图源", String.valueOf(sourceCount()), p.text);
        stat(stats, "今日", String.valueOf(todayCount()), p.text);
        col.addView(stats);
        int cached = OfflineCache.count(this);
        int queued = DownloadQueue.size(this);
        if (cached > 0 || queued > 0) {
            col.addView(Ui.spacer(this, 8));
            LinearLayout dl = Ui.row(this);
            dl.setBackground(Ui.bg(this, p.surfaceAlt, 12));
            dl.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
            dl.addView(Ui.tv(this, "离线 " + cached + " 章" + (queued > 0 ? " · 队列 " + queued : ""), 11, p.text, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            dl.addView(Ui.tv(this, "查看 ›", 11, p.primary, true));
            dl.setOnClickListener(v -> startActivity(new Intent(this, DownloadsActivity.class)));
            col.addView(dl);
        }
        col.addView(Ui.spacer(this, 14));

        col.addView(Ui.tv(this, "快捷入口", 14, p.text, true));
        col.addView(Ui.spacer(this, 8));
        LinearLayout grid1 = Ui.row(this);
        quick(grid1, "更新中心", "检查扩展与书架更新", v -> showInfo("更新中心", updateBody()));
        quick(grid1, "下载管理", "离线章节缓存与存储", v -> startActivity(new Intent(this, DownloadsActivity.class)));
        col.addView(grid1);
        col.addView(Ui.spacer(this, 8));
        LinearLayout grid2 = Ui.row(this);
        quick(grid2, "历史记录", "本地阅读时间线", v -> startActivity(new Intent(this, HistoryActivity.class)));
        quick(grid2, "统计", "阅读时长与章节", v -> startActivity(new Intent(this, StatsActivity.class)));
        col.addView(grid2);
        col.addView(Ui.spacer(this, 8));
        LinearLayout grid3 = Ui.row(this);
        quick(grid3, "扩展仓库", "添加 index.json 地址", v -> openRepo(null));
        quick(grid3, "设置", "主题、阅读与数据", v -> startActivity(new Intent(this, SettingsActivity.class)));
        col.addView(grid3);

        if (!lib.isEmpty()) {
            col.addView(Ui.spacer(this, 16));
            col.addView(Ui.tv(this, "最近加入", 14, p.text, true));
            col.addView(Ui.spacer(this, 8));
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = Ui.row(this);
            for (int i = 0; i < Math.min(5, lib.size()); i++) {
                Store.Manga m = lib.get(lib.size() - 1 - i);
                LinearLayout card = Ui.col(this);
                card.setBackground(Ui.bg(this, p.surface, 16));
                card.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
                card.addView(cover(m, 110, 150));
                TextView t = Ui.tv(this, m.title, 12, p.text, true);
                t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END);
                t.setPadding(0, Ui.dp(this, 6), 0, 0);
                card.addView(t);
                card.setOnClickListener(v -> openDetail(m));
                row.addView(card, new LinearLayout.LayoutParams(Ui.dp(this, 126), ViewGroup.LayoutParams.WRAP_CONTENT));
                row.addView(Ui.hspacer(this, 8));
            }
            hs.addView(row);
            col.addView(hs);
        }
        return sv;
    }

    private int sourceCount() {
        java.util.HashSet<String> set = new java.util.HashSet<>();
        for (Store.Repo r : Store.repos(this)) set.add("repo:" + r.url);
        for (Store.Manga m : Store.library(this)) if (m.source != null && m.source.length() > 0) set.add(m.source);
        return set.size();
    }

    private int todayCount() {
        int n = 0; long today = System.currentTimeMillis() / 86400000L;
        for (Store.Manga m : Store.library(this)) if (m.updated / 86400000L == today) n++;
        return n;
    }

    private void stat(LinearLayout row, String label, String value, int color) {
        LinearLayout box = Ui.col(this);
        box.setGravity(Gravity.CENTER);
        box.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        box.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        box.addView(Ui.tv(this, value, 20, color, true));
        box.addView(Ui.tv(this, label, 10, p.textSub));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        row.addView(box, lp);
    }

    private void quick(LinearLayout row, String title, String sub, View.OnClickListener l) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bg(this, p.surface, 16));
        card.setPadding(Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13), Ui.dp(this, 12));
        card.setOnClickListener(l);
        card.addView(Ui.tv(this, title, 14, p.text, true));
        TextView s = Ui.tv(this, sub, 10.5f, p.textSub);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(s);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        row.addView(card, lp);
    }

    private View shelfPage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        LinearLayout head = Ui.row(this);
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, "书架", 26, p.text, true));
        t.addView(Ui.tv(this, "本地优先 · 分类与进度都在本机", 11, p.textSub));
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView search = action(shelfQuery.length() == 0 ? "搜索" : "已筛选", p.surfaceAlt, p.text, v -> searchDialog());
        head.addView(search);
        head.addView(Ui.hspacer(this, 6));
        TextView add = action("导入", p.primary, p.onPrimary, v -> pickFolder());
        head.addView(add);
        head.addView(Ui.hspacer(this, 6));
        head.addView(action(shelfSelect ? "完成" : "管理", p.surfaceAlt, p.text, v -> {
            shelfSelect = !shelfSelect; if (!shelfSelect) shelfSelected.clear(); show(1);
        }));
        col.addView(head);
        col.addView(Ui.spacer(this, 12));

        LinearLayout filters = Ui.row(this);
        String[] labels = {"全部", "未读", "本地", "已读"};
        for (int i = 0; i < labels.length; i++) {
            final int f = i;
            TextView chip = Ui.chip(this, p, labels[i], shelfFilter == f);
            chip.setOnClickListener(v -> { shelfFilter = f; show(1); });
            filters.addView(chip);
            filters.addView(Ui.hspacer(this, 6));
        }
        filters.addView(Ui.hspacer(this, 1), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView cat = Ui.tv(this, "分类", 11, p.primary, true);
        cat.setOnClickListener(v -> categoriesDialog());
        filters.addView(cat);
        col.addView(filters);

        LinearLayout cats = Ui.row(this);
        cats.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView allCat = Ui.chip(this, p, "全部分类", shelfCategory.length() == 0);
        allCat.setOnClickListener(v -> { shelfCategory = ""; show(1); });
        cats.addView(allCat);
        cats.addView(Ui.hspacer(this, 6));
        for (String cc : Store.visibleCategories(this)) {
            TextView chip = Ui.chip(this, p, cc, cc.equals(shelfCategory));
            chip.setOnClickListener(v -> { shelfCategory = cc; show(1); });
            chip.setOnLongClickListener(v -> { hideCategoryDialog(cc); return true; });
            cats.addView(chip);
            cats.addView(Ui.hspacer(this, 6));
        }
        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.addView(cats);
        col.addView(catScroll);
        col.addView(Ui.spacer(this, 12));

        List<Store.Manga> lib = new ArrayList<>();
        for (Store.Manga m : Store.library(this)) {
            if (shelfFilter == 1 && m.unread <= 0) continue;
            if (shelfFilter == 2 && !"本地".equals(m.source)) continue;
            if (shelfFilter == 3 && m.unread < m.total) continue;
            if (shelfCategory.length() > 0 && !hasCategory(m.category, shelfCategory)) continue;
            if (shelfQuery.length() > 0
                    && !(m.title + " " + m.author + " " + m.category).toLowerCase().contains(shelfQuery)) continue;
            lib.add(m);
        }
        if (lib.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.tv(this, "这里还没有书", 17, p.text, true));
            empty.addView(Ui.tv(this, "墨阁不提供内容。导入一个本地文件夹，或到探索页搜索 MangaDex 在线源。", 12, p.textSub));
            empty.addView(Ui.spacer(this, 10));
            empty.addView(action("导入本地文件夹", p.primary, p.onPrimary, v -> pickFolder()));
            col.addView(empty);
            return sv;
        }
        if (Store.sp(this).getBoolean("shelf_list", false)) {
            for (Store.Manga m : lib) col.addView(shelfRow(m));
        } else {
            for (int i = 0; i < lib.size(); i += 2) {
                LinearLayout row = Ui.row(this);
                row.setPadding(0, 0, 0, Ui.dp(this, 10));
                row.addView(shelfCard(lib.get(i)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(Ui.hspacer(this, 10));
                if (i + 1 < lib.size()) row.addView(shelfCard(lib.get(i + 1)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                else { View v = new View(this); row.addView(v, new LinearLayout.LayoutParams(0, 1, 1f)); }
                col.addView(row);
            }
        }
        if (shelfSelect) col.addView(batchBar(lib));
        return sv;
    }

    private boolean hasCategory(String category, String wanted) {
        if (category == null) return false;
        for (String c : category.split(" / ")) if (c.equals(wanted)) return true;
        return false;
    }

    private void toggleSelect(Store.Manga m, View v) {
        if (shelfSelected.contains(m.id)) shelfSelected.remove(m.id);
        else shelfSelected.add(m.id);
        show(1);
    }

    private View batchBar(java.util.List<Store.Manga> visible) {
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.bg(this, p.surface, 16));
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        bar.addView(action("全选", p.surfaceAlt, p.text, v -> {
            if (shelfSelected.size() >= visible.size()) shelfSelected.clear();
            else for (Store.Manga m : visible) shelfSelected.add(m.id);
            show(1);
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(Ui.hspacer(this, 6));
        bar.addView(action("分类", p.surfaceAlt, p.text, v -> batchCategory()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(Ui.hspacer(this, 6));
        bar.addView(action("删除", p.surfaceAlt, 0xFFE06C75, v -> batchDelete()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout wrap = Ui.col(this);
        wrap.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        wrap.addView(bar);
        return wrap;
    }

    private void categoryPicker(Store.Manga manga) {
        List<String> cats = Store.categories(this);
        String[] cur = manga.category == null ? new String[0] : manga.category.split(" / ");
        boolean[] checked = new boolean[cats.size()];
        for (int i = 0; i < cats.size(); i++) for (String c : cur) if (c.equals(cats.get(i))) checked[i] = true;
        new TrAlertDialogBuilder(this).setTitle("选择分类（可多选）")
                .setMultiChoiceItems(cats.toArray(new String[0]), checked, (d, w, isChecked) -> checked[w] = isChecked)
                .setPositiveButton("保存", (d, w) -> {
                    StringBuilder b = new StringBuilder();
                    for (int i = 0; i < cats.size(); i++) if (checked[i]) {
                        if (b.length() > 0) b.append(" / "); b.append(cats.get(i));
                    }
                    manga.category = b.length() == 0 ? Store.defaultCategory(this) : b.toString();
                    Store.save(this, manga); show(1);
                })
                .setNegativeButton("取消", null).show();
    }

    private void batchCategory() {
        if (shelfSelected.isEmpty()) { Tr.toast(this, "先选择书", Toast.LENGTH_SHORT).show(); return; }
        List<String> cats = Store.categories(this);
        boolean[] checked = new boolean[cats.size()];
        new TrAlertDialogBuilder(this).setTitle("移到分类（可多选）")
                .setMultiChoiceItems(cats.toArray(new String[0]), checked, (d, w, isChecked) -> checked[w] = isChecked)
                .setPositiveButton("保存", (d, w) -> {
                    StringBuilder b = new StringBuilder();
                    for (int i = 0; i < cats.size(); i++) if (checked[i]) {
                        if (b.length() > 0) b.append(" / "); b.append(cats.get(i));
                    }
                    String cat = b.length() == 0 ? Store.defaultCategory(this) : b.toString();
                    for (Store.Manga m : Store.library(this)) if (shelfSelected.contains(m.id)) {
                        m.category = cat; Store.save(this, m);
                    }
                    shelfSelected.clear(); shelfSelect = false; show(1);
                })
                .setNegativeButton("取消", null).show();
    }

    private void batchDelete() {
        if (shelfSelected.isEmpty()) { Tr.toast(this, "先选择书", Toast.LENGTH_SHORT).show(); return; }
        new TrAlertDialogBuilder(this).setMessage("从书架移除选中的 " + shelfSelected.size() + " 本？不会删除原文件夹。")
                .setPositiveButton("移除", (d, w) -> {
                    for (String id : new java.util.ArrayList<>(shelfSelected)) Store.remove(this, id);
                    shelfSelected.clear(); shelfSelect = false; show(1);
                }).setNegativeButton("取消", null).show();
    }

    private View shelfRow(Store.Manga m) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.bg(this, p.surface, 14));
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        row.addView(cover(m, 54, 74));
        row.addView(Ui.hspacer(this, 12));
        LinearLayout info = Ui.col(this);
        info.addView(Ui.tv(this, m.title, 14, p.text, true));
        info.addView(Ui.tv(this, m.source + " · " + m.chapters.size() + " 章 · " + m.total + " 页", 10, p.textSub));
        int progress = m.total <= 0 ? 0 : (int) ((m.total - m.unread) * 100f / m.total);
        info.addView(Ui.tv(this, progress + "% · " + m.category, 10, p.primary, true));
        row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, "›", 20, p.textSub, true));
        row.setOnClickListener(v -> { if (shelfSelect) toggleSelect(m, row); else openDetail(m); });
        row.setOnLongClickListener(v -> { if (!shelfSelect) mangaMenu(m); return true; });
        if (shelfSelect) row.setBackground(shelfSelected.contains(m.id)
                ? Ui.strokeBg(this, p.surface, p.primary, 14, 2f) : Ui.bg(this, p.surface, 14));
        LinearLayout wrap = Ui.col(this);
        wrap.setPadding(0, 0, 0, Ui.dp(this, 8));
        wrap.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private View shelfCard(Store.Manga m) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bg(this, p.surface, 16));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10));
        card.setOnClickListener(v -> { if (shelfSelect) toggleSelect(m, card); else openDetail(m); });
        card.setOnLongClickListener(v -> { if (!shelfSelect) mangaMenu(m); return true; });
        card.addView(cover(m, 150, 200));
        TextView title = Ui.tv(this, m.title, 13, p.text, true);
        title.setMaxLines(1); title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(0, Ui.dp(this, 7), 0, 0);
        card.addView(title);
        card.addView(Ui.tv(this, m.source + " · " + m.chapters.size() + " 章 · " + m.total + " 页", 10, p.textSub));
        int progress = m.total <= 0 ? 0 : (int) ((m.total - m.unread) * 100f / m.total);
        TextView pbar = Ui.tv(this, progress + "%", 10, p.primary, true);
        pbar.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(pbar);
        if (shelfSelect) card.setBackground(shelfSelected.contains(m.id)
                ? Ui.strokeBg(this, p.surface, p.primary, 16, 2f) : Ui.bg(this, p.surface, 16));
        return card;
    }

    private View explorePage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        LinearLayout head = Ui.row(this);
        LinearLayout t = Ui.col(this);
        t.addView(Ui.tv(this, "探索", 26, p.text, true));
        t.addView(Ui.tv(this, "扩展图源 · 只加载你主动添加的仓库", 11, p.textSub));
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(action("添加仓库", p.primary, p.onPrimary, v -> openRepo(null)));
        col.addView(head);
        col.addView(Ui.spacer(this, 12));

        LinearLayout online = card();
        LinearLayout onlineRow = Ui.row(this);
        onlineRow.addView(icon(R.drawable.ic_nav_explore, p.primary));
        onlineRow.addView(Ui.hspacer(this, 10));
        LinearLayout onlineInfo = Ui.col(this);
        onlineInfo.addView(Ui.tv(this, "MangaDex 在线源", 15, p.text, true));
        onlineInfo.addView(Ui.tv(this, "公共 API · 搜索后加入书架 · 不内置内容", 11, p.textSub));
        onlineRow.addView(onlineInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        online.addView(onlineRow);
        online.addView(Ui.spacer(this, 8));
        online.addView(action("搜索在线漫画", p.primary, p.onPrimary, v -> startActivity(new Intent(this, OnlineActivity.class))));
        col.addView(online);
        col.addView(Ui.spacer(this, 12));

        if (hasLocal()) {
            LinearLayout local = card();
            LinearLayout row = Ui.row(this);
            row.addView(icon(R.drawable.ic_nav_shelf, p.primary));
            row.addView(Ui.hspacer(this, 10));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, "本地文件夹", 15, p.text, true));
            info.addView(Ui.tv(this, "SAF 目录 · 直接读取图片，不上传", 11, p.textSub));
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            local.addView(row);
            local.addView(Ui.spacer(this, 8));
            local.addView(action("再导入一个文件夹", p.surfaceAlt, p.text, v -> pickFolder()));
            col.addView(local);
            col.addView(Ui.spacer(this, 12));
        }

        List<Store.Repo> repos = Store.repos(this);
        if (repos.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.tv(this, "还没有扩展仓库", 17, p.text, true));
            empty.addView(Ui.tv(this, "添加一个 index.json 地址，仓库内容会直接显示在这里；不内置任何站点或图源。", 12, p.textSub));
            empty.addView(Ui.spacer(this, 10));
            empty.addView(action("输入仓库地址", p.primary, p.onPrimary, v -> openRepo(null)));
            empty.addView(Ui.spacer(this, 8));
            empty.addView(action("从剪贴板识别", p.surfaceAlt, p.text, v -> fromClipboard()));
            col.addView(empty);
            return sv;
        }
        for (Store.Repo r : repos) {
            LinearLayout repo = card();
            LinearLayout row = Ui.row(this);
            LinearLayout info = Ui.col(this);
            info.addView(Ui.tv(this, r.name, 16, p.text, true));
            info.addView(Ui.tv(this, r.exts.size() + " 个扩展 · " + (r.synced > 0
                    ? "同步于 " + new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(r.synced))
                    : "尚未同步"), 10.5f, p.textSub));
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView arrow = Ui.tv(this, "›", 24, p.primary, true);
            row.addView(arrow);
            repo.addView(row);
            if (!r.exts.isEmpty()) {
                repo.addView(Ui.spacer(this, 8));
                for (int i = 0; i < Math.min(3, r.exts.size()); i++) {
                    Store.Ext e = r.exts.get(i);
                    repo.addView(Ui.tv(this, "· " + e.name + "  " + e.version, 11.5f, p.textSub));
                }
                if (r.exts.size() > 3) repo.addView(Ui.tv(this, "还有 " + (r.exts.size() - 3) + " 个扩展", 10.5f, p.textSub));
            }
            repo.setOnClickListener(v -> openRepo(r.url));
            col.addView(repo);
            col.addView(Ui.spacer(this, 10));
        }
        return sv;
    }

    private View minePage() {
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        col.addView(Ui.tv(this, "我的", 26, p.text, true));
        col.addView(Ui.tv(this, "单机 · 无账号 · 无广告 · 无服务器上传", 11, p.textSub));
        col.addView(Ui.spacer(this, 12));

        LinearLayout profile = card();
        LinearLayout row = Ui.row(this);
        row.addView(icon(R.drawable.ic_inkshelf, p.primary));
        row.addView(Ui.hspacer(this, 12));
        LinearLayout info = Ui.col(this);
        info.addView(Ui.tv(this, "墨阁 InkShelf", 17, p.text, true));
        info.addView(Ui.tv(this, "v" + versionName() + " · 本地阅读器", 11, p.textSub));
        row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        profile.addView(row);
        col.addView(profile);
        col.addView(Ui.spacer(this, 12));

        menu(col, "扩展仓库", "添加、刷新、安装与更新扩展", v -> openRepo(null));
        menu(col, "下载管理", "整条队列进度、暂停与取消", v -> startActivity(new Intent(this, DownloadsActivity.class)));
        menu(col, "更新中心", "检查扩展与书架更新", v -> showInfo("更新中心", updateBody()));
        menu(col, "书签", "章节与页码，本地保存", v -> startActivity(new Intent(this, BookmarksActivity.class)));
        menu(col, "历史记录", "按天分组，本地保存", v -> startActivity(new Intent(this, HistoryActivity.class)));
        menu(col, "统计", "阅读时长、章节与最近 7 天", v -> startActivity(new Intent(this, StatsActivity.class)));
        menu(col, "备份与恢复", "ZIP + CRC 校验的完整快照", v -> backupDialog());
        menu(col, "权限说明与授权", "安装未知应用、通知、后台缓存等", v -> startActivity(new Intent(this, PermissionsActivity.class)));
        menu(col, "清除缓存", "离线页与扩展 APK 临时文件", v -> confirmClear("清除缓存",
                "会删除已缓存的漫画页和扩展下载临时文件，不影响书架与设置。", () -> {
                    OfflineCache.clear(this);
                    deleteTree(getCacheDir());
                    toast("缓存已清除");
                }));
        menu(col, "存储与清理", "缓存、队列、书签、历史与统计", v -> storageDialog());
        menu(col, "恢复出厂", "清空书架、仓库、缓存与全部设置", v -> factoryResetDialog());
        menu(col, "设置", "主题、阅读模式与默认分类", v -> startActivity(new Intent(this, SettingsActivity.class)));
        menu(col, "关于", "许可、参考说明与免责声明", v -> startActivity(new Intent(this, AboutActivity.class)));

        col.addView(Ui.spacer(this, 14));
        col.addView(Ui.tv(this, "外观", 14, p.text, true));
        col.addView(Ui.spacer(this, 8));
        LinearLayout themes = Ui.row(this);
        themes.addView(themeChip("浅色", "light"));
        themes.addView(Ui.hspacer(this, 6));
        themes.addView(themeChip("深色", "dark"));
        themes.addView(Ui.hspacer(this, 6));
        themes.addView(themeChip("跟随系统", "auto"));
        themes.addView(Ui.hspacer(this, 6));
        themes.addView(themeChip("纯黑", "amoled"));
        col.addView(themes);
        return sv;
    }

    private void menu(LinearLayout col, String title, String sub, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        row.setBackgroundColor(p.surface);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        LinearLayout text = Ui.col(this);
        text.addView(Ui.tv(this, title, 15, p.text, true));
        text.addView(Ui.tv(this, sub, 10.5f, p.textSub));
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.tv(this, "›", 22, p.textSub, true));
        row.setOnClickListener(l);
        col.addView(row);
        View div = new View(this); div.setBackgroundColor(p.divider);
        col.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
    }

    private TextView themeChip(String label, String mode) {
        boolean on = mode.equals(Palette.mode(this));
        TextView t = Ui.chip(this, p, label, on);
        t.setOnClickListener(v -> { Palette.setMode(this, mode); recreate(); });
        return t;
    }

    private void showInfo(String title, String body) {
        customPage = true;
        content.removeAllViews();
        ScrollView sv = scrollPage();
        LinearLayout col = pageCol(sv);
        LinearLayout head = Ui.row(this);
        head.addView(backIcon());
        head.addView(Ui.hspacer(this, 8));
        head.addView(Ui.tv(this, title, 22, p.text, true));
        col.addView(head);
        col.addView(Ui.spacer(this, 12));
        LinearLayout card = card();
        TextView t = Ui.tv(this, body, 13, p.textSub);
        t.setLineSpacing(0, 1.25f);
        card.addView(t);
        col.addView(card);
        content.addView(sv);
    }

    private View backIcon() {
        TextView t = Ui.tv(this, "‹", 28, p.primary, true);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        t.setOnClickListener(v -> show(page));
        return t;
    }

    private String historyBody() {
        try {
            org.json.JSONArray a = new org.json.JSONArray(Store.sp(this).getString("history", "[]"));
            if (a.length() == 0) return "还没有阅读记录。\n\n打开任意本地条目后，这里会按时间显示。";
            StringBuilder b = new StringBuilder();
            for (int i = a.length() - 1; i >= 0; i--) {
                org.json.JSONObject o = a.getJSONObject(i);
                b.append(new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(o.optLong("at"))))
                        .append("  ").append(o.optString("title")).append("\n");
            }
            return b.toString();
        } catch (Throwable t) { return "历史读取失败。"; }
    }

    private String statsBody() {
        long ms = Store.statMs(this);
        int ch = Store.statChapters(this);
        long min = ms / 60000;
        return "累计阅读 " + (min < 60 ? min + " 分钟" : (min / 60) + " 小时 " + (min % 60) + " 分钟")
                + "\n已读章节 " + ch + " 次\n书架条目 " + Store.library(this).size() + " 本\n\n趋势图将在更多阅读数据后显示。";
    }

    private String updateBody() {
        int updates = 0, exts = 0;
        for (Store.Repo r : Store.repos(this)) {
            exts += r.exts.size();
            for (Store.Ext e : r.exts) if (installedCode(e.pkg) > 0 && installedCode(e.pkg) < e.code) updates++;
        }
        return "扩展 " + exts + " 个，可更新 " + updates + " 个。\n\n书架更新需要扩展图源接入后才能逐本检查；本地条目不会自动更新。";
    }

    private int installedCode(String pkg) {
        try { return getPackageManager().getPackageInfo(pkg, 0).versionCode; } catch (Throwable t) { return 0; }
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable t) { return "1.4.0034"; }
    }

    private void backupDialog() { Backup.dialog(this, p); }

    private void downloadsDialog() {
        int n = OfflineCache.count(this);
        int queued = DownloadQueue.size(this);
        long bytes = OfflineCache.size(this);
        String size = bytes < 1024 * 1024 ? (bytes / 1024) + " KB" : String.format(java.util.Locale.CHINA, "%.1f MB", bytes / 1048576f);
        AlertDialog.Builder b = new TrAlertDialogBuilder(this)
                .setTitle("下载管理")
                .setMessage((n == 0 ? "还没有离线缓存。" : "已缓存 " + n + " 章，占用 " + size + "。")
                        + (queued > 0 ? "\n\n后台队列还有 " + queued + " 章待处理，通知栏可查看。" : "")
                        + "\n\n缓存只在本机，不会上传；打开详情页可「缓存本章」或把整本加入后台队列。")
                .setPositiveButton(n == 0 ? "知道了" : "清除全部缓存", (d, w) -> {
                    if (n == 0) return;
                    OfflineCache.clear(this);
                    Tr.toast(this, "已清除离线缓存", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("关闭", null);
        if (queued > 0) b.setNeutralButton("清空队列", (d, w) -> {
            DownloadQueue.clear(this);
            stopService(new Intent(this, DownloadService.class));
            Tr.toast(this, "已清空下载队列", Toast.LENGTH_SHORT).show();
        });
        b.show();
    }

    private void storageDialog() {
        String[] items = {
                "清除离线缓存（" + OfflineCache.count(this) + " 章）",
                "清空下载队列（" + DownloadQueue.size(this) + " 章）",
                "清除全部书签",
                "清除历史与阅读统计",
                "清除书架与仓库（不删已安装扩展）"
        };
        AlertDialog.Builder b = new TrAlertDialogBuilder(this)
                .setTitle("存储与清理")
                .setItems(items, (d, w) -> {
                    if (w == 0) confirmClear("清除离线缓存", "只删除已下载章节，不影响书架。", () -> {
                        OfflineCache.clear(this); toast("离线缓存已清除");
                    });
                    else if (w == 1) confirmClear("清空下载队列", "会停止后台下载，已下载的页保留。", () -> {
                        DownloadService.cancel(this); toast("下载队列已清空");
                    });
                    else if (w == 2) confirmClear("清除全部书签", "书架条目和阅读进度不受影响。", () -> {
                        Store.clearBookmarks(this); toast("书签已清除");
                    });
                    else if (w == 3) confirmClear("清除历史与统计", "会清空阅读历史、累计时长与每日统计。", () -> {
                        Store.clearHistory(this); Store.resetStats(this); toast("历史与统计已清除");
                    });
                    else if (w == 4) confirmClear("清除书架与仓库", "会删除书架条目、仓库地址和分类；已安装扩展不会被卸载。", () -> {
                        for (Store.Manga m : Store.library(this)) Store.remove(this, m.id);
                        for (Store.Repo r : Store.repos(this)) Store.removeRepo(this, r.url);
                        Store.sp(this).edit().remove("library").remove("repos").apply();
                        toast("书架与仓库已清除");
                    });
                }).setNegativeButton("关闭", null);
        b.show();
    }

    private void factoryResetDialog() {
        new TrAlertDialogBuilder(this)
                .setTitle("恢复出厂设置")
                .setMessage("会清空书架、书签、历史、统计、下载缓存、仓库和全部设置。\n\n已安装的扩展 APK 属于独立应用，不会被卸载；需要时可在系统设置中删除。")
                .setPositiveButton("恢复出厂", (d, w) -> confirmClear("最后确认", "此操作不可撤销。", () -> {
                    DownloadService.cancel(this);
                    DownloadQueue.clear(this);
                    OfflineCache.clear(this);
                    deleteTree(getCacheDir());
                    Store.sp(this).edit().clear().apply();
                    toast("已恢复出厂，正在重新载入");
                    content.postDelayed(this::recreate, 300);
                }))
                .setNegativeButton("取消", null).show();
    }

    private void confirmClear(String title, String message, Runnable action) {
        new TrAlertDialogBuilder(this).setTitle(title).setMessage(message)
                .setPositiveButton("确定", (d, w) -> action.run())
                .setNegativeButton("取消", null).show();
    }

    private void toast(String s) { Tr.toast(this, s, Toast.LENGTH_SHORT).show(); }

    private void deleteTree(java.io.File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            java.io.File[] kids = f.listFiles();
            if (kids != null) for (java.io.File k : kids) deleteTree(k);
        }
        f.delete();
    }

    private void openDetail(Store.Manga m) {
        if (m == null || (m.pages.isEmpty() && m.chapters.isEmpty())) { Tr.toast(this, "这本还没有页", Toast.LENGTH_SHORT).show(); return; }
        Intent i = new Intent(this, BookDetailActivity.class); i.putExtra("id", m.id); startActivity(i);
    }

    private void openReader(Store.Manga m) {
        if (m.pages.isEmpty() && m.chapters.isEmpty()) { Tr.toast(this, "这本还没有页", Toast.LENGTH_SHORT).show(); return; }
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra("id", m.id); i.putExtra("chapter", m.chapterIndex); i.putExtra("page", m.pageIndex);
        startActivity(i);
    }

    private void openRepo(String url) {
        Intent i = new Intent(this, RepoActivity.class);
        if (url != null) i.putExtra("url", url);
        startActivity(i);
    }

    private void fromClipboard() {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            CharSequence s = cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0 ? null
                    : cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (s == null || !s.toString().startsWith("http")) { Tr.toast(this, "剪贴板里没有 http 地址", Toast.LENGTH_SHORT).show(); return; }
            openRepo(s.toString().trim());
        } catch (Throwable t) { Tr.toast(this, "读取剪贴板失败", Toast.LENGTH_SHORT).show(); }
    }

    private void pickFolder() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(i, REQ_TREE);
        } catch (Throwable t) { Tr.toast(this, "没有可用的文件选择器", Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == Backup.REQ_EXPORT && res == RESULT_OK && data != null && data.getData() != null) {
            Backup.write(this, data.getData()); return;
        }
        if (req == Backup.REQ_IMPORT && res == RESULT_OK && data != null && data.getData() != null) {
            Backup.restore(this, data.getData()); show(1); return;
        }
        if (req == REQ_TREE && res == RESULT_OK && data != null && data.getData() != null) {
            Uri tree = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                Store.Manga m = LocalImport.scan(this, tree);
                if (m.pages.isEmpty()) { Tr.toast(this, "这个文件夹里没有图片", Toast.LENGTH_LONG).show(); return; }
                Store.Manga old = Store.manga(m.id, this);
                boolean again = old != null;
                if (again) {
                    // 同一个文件夹再次导入时保留阅读进度、收藏和已读章节，不把进度清零
                    m.chapterIndex = old.chapterIndex;
                    m.pageIndex = old.pageIndex;
                    m.favorite = old.favorite;
                    m.readingMs = old.readingMs;
                    m.updated = Math.max(m.updated, old.updated);
                    for (Store.Chapter nc : m.chapters) {
                        for (Store.Chapter oc : old.chapters) {
                            if (nc.id.equals(oc.id) && oc.read) { nc.read = true; break; }
                        }
                    }
                    int unread = 0;
                    for (Store.Chapter ch : m.chapters) if (!ch.read) unread++;
                    m.unread = unread;
                }
                Store.save(this, m);
                Tr.toast(this, (again ? "已刷新同一文件夹：" : "已导入 ")
                        + m.chapters.size() + " 章 / " + m.pages.size() + " 页"
                        + (again ? "，阅读进度已保留" : ""), Toast.LENGTH_SHORT).show();
                show(1);
            } catch (Throwable t) { Tr.toast(this, "导入失败：" + t.getMessage(), Toast.LENGTH_LONG).show(); }
        }
    }

    private void mangaMenu(Store.Manga m) {
        new TrAlertDialogBuilder(this)
                .setTitle(m.title)
                .setItems(new String[]{"详情", "打开阅读", "设为默认分类", "从书架移除"}, (d, which) -> {
                    if (which == 0) openDetail(m);
                    else if (which == 1) openReader(m);
                    else if (which == 2) {
                        categoryPicker(m);
                    } else {
                        new TrAlertDialogBuilder(this).setMessage("只从书架移除，不会删除原文件夹。")
                                .setPositiveButton("移除", (dd, w) -> { Store.remove(this, m.id); show(1); })
                                .setNegativeButton("取消", null).show();
                    }
                }).show();
    }

    private void hideCategoryDialog(String cat) {
        new TrAlertDialogBuilder(this).setTitle(cat)
                .setMessage("把这个分类从筛选条里隐藏？书不会被删除。")
                .setPositiveButton("隐藏分类", (d, w) -> {
                    Store.hideCategory(this, cat);
                    if (cat.equals(shelfCategory)) shelfCategory = "";
                    show(1);
                })
                .setNegativeButton("取消", null).show();
    }

    private void categoriesDialog() {
        List<String> cats = Store.categories(this);
        EditText e = new TrEditText(this);
        e.setHint("新分类名");
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        box.addView(Ui.tv(this, "当前分类：" + TextUtils.join(" / ", cats), 11, p.textSub));
        box.addView(e);
        new TrAlertDialogBuilder(this).setTitle("分类")
                .setView(box)
                .setPositiveButton("添加", (d, w) -> {
                    String s = e.getText().toString().trim();
                    if (s.length() == 0) return;
                    cats.add(s); Store.setCategories(this, cats); show(1);
                })
                .setNeutralButton("恢复隐藏", (d, w) -> { Store.unhideCategories(this); show(1); })
                .setNegativeButton("关闭", null).show();
    }

    private void searchDialog() {
        EditText e = new TrEditText(this);
        e.setSingleLine(true);
        e.setHint("标题 / 作者 / 分类");
        e.setText(shelfQuery);
        e.setTextColor(p.text); e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        e.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(e);
        new TrAlertDialogBuilder(this).setTitle("搜索书架")
                .setView(box)
                .setPositiveButton("搜索", (d, w) -> { shelfQuery = e.getText().toString().trim().toLowerCase(); show(1); })
                .setNeutralButton("清除", (d, w) -> { shelfQuery = ""; show(1); })
                .setNegativeButton("取消", null).show();
    }

    private View cover(Store.Manga m, int w, int h) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageLoader.load(this, iv, m.cover, p.surfaceAlt);
        int unread = Store.unreadChapters(m);
        if (unread > 0) {
            TextView badge = Ui.tv(this, unread > 99 ? "99+" : String.valueOf(unread), 9.5f, p.onPrimary, true);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(Ui.dp(this, 20));
            badge.setPadding(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
            badge.setBackground(Ui.bg(this, p.primary, 8));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 19));
            blp.gravity = Gravity.TOP | Gravity.END;
            blp.setMargins(0, Ui.dp(this, 4), Ui.dp(this, 4), 0);
            f.addView(badge, blp);
        }
        f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, w), Ui.dp(this, h)));
        return f;
    }

    private ImageView icon(int res, int color) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        iv.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        return iv;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.bg(this, p.surface, 18));
        c.setPadding(Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14));
        return c;
    }

    private TextView action(String s, int fill, int color, View.OnClickListener l) {
        TextView t = Ui.button(this, p, s, fill, color, 13);
        t.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        t.setOnClickListener(l);
        return t;
    }

    private boolean hasLocal() {
        for (Store.Manga m : Store.library(this)) if ("本地".equals(m.source)) return true;
        return false;
    }

    @Override public void onBackPressed() {
        if (shelfSelect) { shelfSelect = false; shelfSelected.clear(); show(1); return; }
        if (customPage) { show(page); return; }
        if (page != 0) { show(0); return; }
        super.onBackPressed();
    }
}
