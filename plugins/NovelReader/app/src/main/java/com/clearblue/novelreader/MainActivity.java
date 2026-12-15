package com.clearblue.novelreader;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 墨卷主界面：书架、在线库、设置；不声明桌面图标，只由主软件插件页启动。 */
public final class MainActivity extends Activity {
    private static final int REQ_ZIP = 0x4E01;
    private static final int REQ_COVER = 0x4E02;
    private static final int PAGE_SIZE = 30;

    private Palette p;
    private LinearLayout screen;
    private TextView tabShelf, tabOnline, tabSettings;
    private int tab = 0;
    private String langFilter = "";
    private String sourceFilter = "";
    private String query = "";
    private int onlinePageIndex = 0;
    private List<Catalog.Meta> onlineResults = new ArrayList<>();
    private LinearLayout onlineList;
    private TextView pagerInfo;
    private TextView onlineStatus;
    private Handler searchHandler = new Handler(Looper.getMainLooper());
    private Book pendingCover;
    private boolean firstResume = true;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LocaleHelper.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) {
            recreate();
            return;
        }
        p = Palette.of(this);
        setContentView(buildRoot());
        showTab(0);
    }

    @Override protected void onResume() {
        super.onResume();
        if (firstResume) { firstResume = false; return; }
        if (tab == 0 || tab == 1) showTab(tab);
    }

    private String t(String zh, String tw, String en) { return L10n.t(this, zh, tw, en); }

    private View buildRoot() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        LinearLayout head = Ui.row(this);
        Ui.pad(head, this, 18, 14, 18, 8);
        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.medium(this, "墨卷", 25, p.text));
        titles.addView(Ui.text(this, t("本地 ZIP · 在线书库 · 多语言", "本地 ZIP · 線上書庫 · 多語言", "Local ZIP · Online library · Multilingual"), 12.5f, p.textSub, false));
        head.addView(titles, Ui.lp(0, -2, 1));
        TextView lang = Ui.chip(this, p, "简/繁/EN", false);
        lang.setOnClickListener(v -> cycleLanguage());
        head.addView(lang);
        root.addView(head);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 8));
        tabShelf = tabButton(t("书架", "書架", "Library"), 0);
        tabOnline = tabButton(t("在线", "線上", "Online"), 1);
        tabSettings = tabButton(t("设置", "設定", "Settings"), 2);
        bar.addView(tabShelf, Ui.lp(0, Ui.dp(this, 44), 1));
        bar.addView(tabOnline, Ui.lp(0, Ui.dp(this, 44), 1));
        bar.addView(tabSettings, Ui.lp(0, Ui.dp(this, 44), 1));
        root.addView(bar);

        screen = Ui.col(this);
        root.addView(screen, Ui.lp(-1, 0, 1));
        return root;
    }

    private TextView tabButton(String s, int idx) {
        TextView t = Ui.text(this, s, 14, p.textSub, idx == tab);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.bg(this, idx == tab ? p.surface : Color.TRANSPARENT, 14));
        t.setOnClickListener(v -> showTab(idx));
        return t;
    }

    private void showTab(int idx) {
        tab = idx;
        if (tabShelf != null) {
            styleTab(tabShelf, idx == 0); styleTab(tabOnline, idx == 1); styleTab(tabSettings, idx == 2);
        }
        screen.removeAllViews();
        if (idx == 1) { screen.addView(onlineRoot(), Ui.match()); return; }
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout page = Ui.col(this);
        Ui.pad(page, this, 16, 8, 16, 24);
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        screen.addView(sv, Ui.match());
        if (idx == 0) shelf(page); else settings(page);
    }

    private void styleTab(TextView v, boolean on) {
        v.setTextColor(on ? p.text : p.textSub);
        v.setTypeface(Typeface.create("sans-serif", on ? Typeface.BOLD : Typeface.NORMAL));
        v.setBackground(Ui.bg(this, on ? p.surface : Color.TRANSPARENT, 14));
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.strokeBg(this, p.surface, 18, p.divider, 0.7f));
        Ui.pad(c, this, 12, 12, 12, 12);
        return c;
    }

    private void shelf(LinearLayout page) {
        List<Book> books = Store.all(this);
        Collections.sort(books, (a, b) -> Long.compare(b.lastRead, a.lastRead));
        LinearLayout hero = Ui.col(this);
        hero.setBackground(Ui.gradient(this, new int[]{p.primaryDeep, p.primary}, 20));
        Ui.pad(hero, this, 16, 15, 16, 15);
        hero.addView(Ui.medium(this, t("你的书架", "你的書架", "Your library"), 20, Color.WHITE));
        int read = 0; for (Book x : books) if (x.lastRead > 0) read++;
        hero.addView(Ui.text(this, books.size() + t(" 本 · 读过 ", " 本 · 讀過 ", " books · read ") + read
                + t(" 本 · 数据只在本机", " 本 · 資料只在本機", " books · stored on device"), 12.5f, 0xE6FFFFFF, false));
        LinearLayout heroRow = Ui.row(this);
        TextView imp = Ui.button(this, p, t("＋ 导入压缩包", "＋ 匯入壓縮包", "＋ Import archive"), 0xCCFFFFFF, p.primaryDeep, 14);
        imp.setOnClickListener(v -> pickZip());
        heroRow.addView(imp, Ui.lp(0, Ui.dp(this, 42), 1));
        heroRow.addView(Ui.hspacer(this, 10));
        TextView note = Ui.text(this, t("TXT / MD / HTML\n自动识别编码", "TXT / MD / HTML\n自動識別編碼", "TXT / MD / HTML\nauto encoding"), 11, 0xD9FFFFFF, false);
        note.setGravity(Gravity.CENTER);
        heroRow.addView(note);
        hero.addView(heroRow, Ui.lp(-1, -2, 0));
        page.addView(hero, Ui.lp(-1, -2, 0));
        page.addView(Ui.spacer(this, 12));

        if (books.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.medium(this, t("还没有本地小说", "還沒有本地小說", "No local books yet"), 16, p.text));
            empty.addView(Ui.text(this, t(
                    "点“导入压缩包”选择一个 ZIP。压缩包内 .txt/.md/.html 等文本都按文件名或章节标题分章；不显示任何封面，书目只用文字排版。",
                    "點「匯入壓縮包」選擇一個 ZIP。壓縮包內 .txt/.md/.html 等文字都按檔名或章節標題分章；不顯示任何封面，書目只用文字排版。",
                    "Choose a ZIP. Text files such as .txt/.md/.html are split by filename or headings; No cover is shown anywhere; books use a text-only layout."), 13, p.textSub, false));
            page.addView(empty);
            return;
        }

        LinearLayout grid = Ui.col(this);
        for (int i = 0; i < books.size(); i += 2) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.TOP);
            row.addView(bookCard(books.get(i)), Ui.lp(0, -2, 1));
            row.addView(Ui.hspacer(this, 10));
            if (i + 1 < books.size()) row.addView(bookCard(books.get(i + 1)), Ui.lp(0, -2, 1));
            else { View v = new View(this); row.addView(v, Ui.lp(0, 1, 1)); }
            grid.addView(row, Ui.lp(-1, -2, 0));
            grid.addView(Ui.spacer(this, 10));
        }
        page.addView(grid);
    }

    private View bookCard(Book b) {
        LinearLayout c = card();
        TextView title = Ui.medium(this, b.title, 14, p.text);
        title.setMaxLines(2); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(title, Ui.lp(-1, -2, 0));
        c.addView(Ui.text(this, b.author, 11, p.textSub, false));
        int pct = b.progressPercent;
        c.addView(Ui.text(this, b.count() + t(" 章 · ", " 章 · ", " ch · ")
                + (b.lastRead > 0 ? t("读至第 ", "讀至第 ", "at ch. ") + (b.progressChapter + 1)
                + t(" 章 ", " 章 ", " ") + pct + "%" : t("未开始", "未開始", "not started")),
                10.5f, p.textSub, false));
        c.setOnClickListener(v -> openBook(b));
        c.setOnLongClickListener(v -> { bookMenu(b); return true; });
        return c;
    }

    private void bookMenu(Book b) {
        String[] items = {b.favorite ? t("取消收藏", "取消收藏", "Unfavourite") : t("收藏", "收藏", "Favourite"),
                t("查看目录", "查看目錄", "Contents"), t("删除这本书", "刪除這本書", "Delete book")};
        new AlertDialog.Builder(this).setTitle(b.title).setItems(items, (d, w) -> {
            if (w == 0) { b.favorite = !b.favorite; Store.save(this, b); showTab(0); }
            else if (w == 1) chaptersDialog(b);
            else {
                new AlertDialog.Builder(this).setMessage(t("只删除插件内的书和缓存，不会删你选择的原 ZIP。", "只刪除插件內的書和快取，不會刪你選擇的原 ZIP。", "Only the copy inside this plugin is removed; your original ZIP is untouched."))
                        .setPositiveButton(t("删除", "刪除", "Delete"), (dd, ww) -> { Store.remove(this, b); showTab(0); })
                        .setNegativeButton(t("取消", "取消", "Cancel"), null).show();
            }
        }).show();
    }

    /** 在线页：搜索/筛选/分页/刷新固定在顶部，只有下面的书目列表滚动。 */
    private LinearLayout onlineRoot() {
        LinearLayout root = Ui.col(this);
        LinearLayout fixed = Ui.col(this);
        Ui.pad(fixed, this, 16, 6, 16, 4);
        root.addView(fixed, Ui.lp(-1, -2, 0));

        EditText search = new EditText(this);
        search.setHint(t("搜索在线库里的书名或作者", "搜尋線上書庫裡的書名或作者", "Search title or author"));
        search.setText(query); search.setTextSize(13);
        search.setSingleLine(true); search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setTextColor(p.text); search.setHintTextColor(p.textSub);
        search.setBackground(Ui.strokeBg(this, p.surface, 14, p.divider, 0.7f));
        Ui.pad(search, this, 12, 0, 12, 0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                onlinePageIndex = 0;
                searchHandler.removeCallbacksAndMessages(null);
                searchHandler.postDelayed(() -> renderOnline(), 260);
            }
            public void afterTextChanged(Editable s) { }
        });
        fixed.addView(search, Ui.lp(-1, Ui.dp(this, 42), 0));
        fixed.addView(Ui.spacer(this, 7));

        String[][] langs = {{"", t("全部", "全部", "All")}, {"zh", t("中文", "中文", "Chinese")}, {"en", "English"},
                {"fr", "Français"}, {"de", "Deutsch"}, {"es", "Español"}, {"it", "Italiano"}, {"ru", "Русский"},
                {"ja", "日本語"}, {"fi", "Suomi"}, {"hu", "Magyar"}, {"other", t("其他", "其他", "Other")}};
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(this);
        for (String[] l : langs) {
            TextView chip = Ui.chip(this, p, l[1], langFilter.equals(l[0]));
            chip.setOnClickListener(v -> { langFilter = l[0]; onlinePageIndex = 0; showTab(1); });
            LinearLayout.LayoutParams lp = Ui.wrap(); lp.rightMargin = Ui.dp(this, 6);
            chips.addView(chip, lp);
        }
        hs.addView(chips); fixed.addView(hs);

        HorizontalScrollView shs = new HorizontalScrollView(this);
        shs.setHorizontalScrollBarEnabled(false);
        LinearLayout sco = Ui.row(this);
        TextView allSrc = Ui.chip(this, p, t("全部来源", "全部來源", "All sources"), sourceFilter.length() == 0);
        allSrc.setOnClickListener(v -> { sourceFilter = ""; onlinePageIndex = 0; showTab(1); });
        LinearLayout.LayoutParams alp = Ui.wrap(); alp.rightMargin = Ui.dp(this, 6);
        sco.addView(allSrc, alp);
        for (Catalog.Source src : Catalog.sources()) {
            TextView chip = Ui.chip(this, p, src.name + " " + src.count, sourceFilter.equals(src.id));
            chip.setOnClickListener(v -> { sourceFilter = src.id; onlinePageIndex = 0; showTab(1); });
            LinearLayout.LayoutParams lp = Ui.wrap(); lp.rightMargin = Ui.dp(this, 6);
            sco.addView(chip, lp);
        }
        shs.addView(sco); fixed.addView(shs);
        fixed.addView(Ui.spacer(this, 4));

        LinearLayout statusRow = Ui.row(this);
        onlineStatus = Ui.text(this, onlineStatusText(), 11.5f, p.textSub, false);
        statusRow.addView(onlineStatus, Ui.lp(0, -2, 1));
        TextView refresh = Ui.chip(this, p, t("刷新在线目录", "重新整理線上目錄", "Refresh"), false);
        refresh.setOnClickListener(v -> {
            refresh.setEnabled(false);
            refresh.setText(t("刷新中…", "重新整理中…", "Refreshing…"));
            Catalog.reload(this, (ok, msg) -> {
                onlinePageIndex = 0;
                showTab(1);
                toast(ok ? t("在线目录已刷新", "線上目錄已重新整理", "Catalogue refreshed") : t("刷新失败：", "重新整理失敗：", "Refresh failed: ") + msg);
            });
        });
        statusRow.addView(refresh);
        fixed.addView(statusRow);
        fixed.addView(Ui.spacer(this, 6));

        LinearLayout pager = Ui.row(this);
        pager.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        pager.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3));
        TextView prev = Ui.chip(this, p, "‹ " + t("上一页", "上一頁", "Prev"), false);
        prev.setOnClickListener(v -> { if (onlinePageIndex > 0) { onlinePageIndex--; renderOnline(); } });
        pager.addView(prev);
        pagerInfo = Ui.text(this, "", 11.5f, p.text, true);
        pagerInfo.setGravity(Gravity.CENTER);
        pager.addView(pagerInfo, Ui.lp(0, -2, 1));
        TextView next = Ui.chip(this, p, t("下一页", "下一頁", "Next") + " ›", false);
        next.setOnClickListener(v -> {
            int pages = pageCount();
            if (onlinePageIndex + 1 < pages) { onlinePageIndex++; renderOnline(); }
        });
        pager.addView(next);
        fixed.addView(pager);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        onlineList = Ui.col(this);
        Ui.pad(onlineList, this, 16, 8, 16, 24);
        sv.addView(onlineList, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, Ui.lp(-1, 0, 1));
        renderOnline();
        return root;
    }

    private int pageCount() {
        return Math.max(1, (onlineResults.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private String onlineStatusText() {
        if (Catalog.state().equals("ready")) {
            String text = t("在线库 · ", "線上書庫 · ", "Online · ") + Catalog.sourceCount()
                    + t(" 个来源 · ", " 個來源 · ", " sources · ") + Catalog.allSize()
                    + t(" 本 · 中文 ", " 本 · 中文 ", " books · Chinese ") + Catalog.zhSize();
            if (sourceFilter.length() > 0) {
                Catalog.Source src = Catalog.source(sourceFilter);
                if (src != null) text += " · " + src.name + " " + src.count;
            }
            if (langFilter.length() > 0) text += " · " + (langFilter.equals("other") ? t("其他语言", "其他語言", "Other languages") : Book.langName(langFilter));
            return text;
        }
        if (Catalog.state().equals("loading")) return t("正在连接在线书库…", "正在連線線上書庫…", "Connecting to online library…");
        return t("在线库连接失败，请检查网络后重试。本插件不内置目录。", "線上書庫連線失敗，請檢查網路後重試。本插件不內建目錄。", "Online library failed to load. Check your network and retry.");
    }

    private void renderOnline() {
        if (onlineList == null) return;
        if (onlineStatus != null) onlineStatus.setText(onlineStatusText());
        onlineList.removeAllViews();
        if (Catalog.state().equals("idle") || Catalog.state().equals("error")) {
            Catalog.load(this, (ok, msg) -> { if (tab == 1) showTab(1); });
        }
        onlineResults = Catalog.search(query, langFilter, sourceFilter);
        if (Catalog.state().equals("loading")) {
            onlineList.addView(Ui.text(this, t("正在读取目录…", "正在讀取目錄…", "Loading catalogue…"), 13, p.textSub, false));
            updatePager();
            return;
        }
        if (onlineResults.isEmpty()) {
            onlineList.addView(Ui.text(this, t("没有匹配的在线条目。可换关键词、切换语言或来源。", "沒有符合的線上條目。可換關鍵字、切換語言或來源。", "No matching records. Try another keyword, language or source."), 13, p.textSub, false));
            updatePager();
            return;
        }
        int pages = pageCount();
        if (onlinePageIndex >= pages) onlinePageIndex = pages - 1;
        if (onlinePageIndex < 0) onlinePageIndex = 0;
        int start = onlinePageIndex * PAGE_SIZE;
        int end = Math.min(onlineResults.size(), start + PAGE_SIZE);
        for (int i = start; i < end; i++) {
            onlineList.addView(onlineRow(onlineResults.get(i)), Ui.lp(-1, -2, 0));
            onlineList.addView(Ui.spacer(this, 8));
        }
        updatePager();
    }

    private void updatePager() {
        if (pagerInfo == null) return;
        int pages = pageCount();
        int current = Math.min(onlinePageIndex + 1, pages);
        pagerInfo.setText(t("第 ", "第 ", "Page ") + current + " / " + pages
                + t(" 页 · 每页 30 本", " 頁 · 每頁 30 本", " · 30 per page"));
    }

    private View onlineRow(Catalog.Meta o) {
        LinearLayout c = card();
        c.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout info = Ui.col(this);
        TextView t = Ui.medium(this, o.title, 14, p.text);
        t.setMaxLines(2); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(t);
        info.addView(Ui.text(this, o.author + " · " + Book.langName(o.lang), 11.5f, p.textSub, false));
        boolean have = Store.findByOnline(this, o.onlineId()) != null;
        info.addView(Ui.text(this, have ? t("已在书架", "已在書架", "In library") : o.sourceName() + t(" · 可下载", " · 可下載", " · downloadable"), 10.5f, have ? p.primaryDeep : p.textSub, false));
        c.addView(info, Ui.lp(0, -2, 1));
        TextView go = Ui.chip(this, p, have ? t("打开", "開啟", "Open") : t("详情", "詳情", "Details"), have);
        go.setOnClickListener(v -> { if (have) openSaved(o); else openOnline(o); });
        c.addView(go);
        c.setOnClickListener(v -> { if (have) openSaved(o); else openOnline(o); });
        return c;
    }

    private void openSaved(Catalog.Meta o) {
        Book b = Store.findByOnline(this, o.onlineId());
        if (b != null) openBook(b); else openOnline(o);
    }

    private void openOnline(Catalog.Meta o) {
        Intent i = new Intent(this, OnlineDetailActivity.class);
        i.putExtra("onlineId", o.onlineId());
        i.putExtra("title", o.title);
        i.putExtra("author", o.author);
        i.putExtra("lang", o.lang);
        i.putExtra("sourceName", o.sourceName());
        i.putExtra("fgh_lang", LocaleHelper.language(this));
        startActivity(i);
    }

    private void openBook(Book b) {
        Intent i = new Intent(this, BookDetailActivity.class);
        i.putExtra("book", b.id);
        i.putExtra("fgh_lang", LocaleHelper.language(this));
        startActivity(i);
    }

    private void chaptersDialog(Book b) {
        if (b.count() == 0) { Toast.makeText(this, t("这本书没有章节", "這本書沒有章節", "No chapters"), Toast.LENGTH_SHORT).show(); return; }
        Dialog d = fullDialog();
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(p.bg); Ui.pad(page, this, 16, 12, 16, 20);
        LinearLayout top = Ui.row(this);
        TextView back = Ui.chip(this, p, "‹ " + t("目录", "目錄", "Contents"), false); back.setOnClickListener(v -> d.dismiss()); top.addView(back);
        top.addView(Ui.medium(this, b.title, 17, p.text), Ui.lp(0, -2, 1));
        page.addView(top);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = Ui.col(this);
        for (int i = 0; i < b.count(); i++) {
            TextView tx = Ui.text(this, (i + 1) + ". " + b.chapterTitle(i), 13, i == b.progressChapter ? p.primaryDeep : p.text, i == b.progressChapter);
            tx.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
            tx.setBackground(Ui.bg(this, i == b.progressChapter ? p.surfaceAlt : Color.TRANSPARENT, 10));
            final int idx = i;
            tx.setOnClickListener(v -> { d.dismiss(); openReader(b, idx); });
            list.addView(tx);
        }
        sv.addView(list); page.addView(sv, Ui.lp(-1, 0, 1));
        d.setContentView(page); d.show();
    }

    private void settings(LinearLayout page) {
        page.addView(Ui.medium(this, t("阅读与显示", "閱讀與顯示", "Reading & display"), 19, p.text));
        page.addView(Ui.spacer(this, 6));
        LinearLayout langCard = card();
        langCard.addView(Ui.medium(this, t("界面语言", "介面語言", "Interface language"), 15, p.text));
        LinearLayout lr = Ui.row(this);
        String[] codes = {"zh-CN", "zh-TW", "en"};
        String[] names = {"简体中文", "繁體中文", "English"};
        String curLang = LocaleHelper.language(this);
        if (curLang.length() == 0) curLang = LocaleHelper.systemLanguage(this);
        for (int i = 0; i < codes.length; i++) {
            TextView btn = Ui.chip(this, p, names[i], curLang.equals(codes[i]));
            final String code = codes[i];
            btn.setOnClickListener(v -> {
                LocaleHelper.setLanguage(this, code);
                getIntent().removeExtra("fgh_lang");
                recreate();
            });
            LinearLayout.LayoutParams lp = Ui.wrap(); lp.rightMargin = Ui.dp(this, 6);
            lr.addView(btn, lp);
        }
        langCard.addView(lr);
        page.addView(langCard); page.addView(Ui.spacer(this, 8));

        LinearLayout theme = card();
        theme.addView(Ui.medium(this, t("主题", "主題", "Theme"), 15, p.text));
        LinearLayout tr = Ui.row(this);
        String[] modes = {"auto", "light", "dark"};
        String[] labels = {t("跟随系统", "跟隨系統", "System"), t("浅色", "淺色", "Light"), t("深色", "深色", "Dark")};
        String cur = Palette.mode(this);
        if ("paper".equals(cur) || "green".equals(cur) || "light".equals(cur)) cur = "light";
        if ("system".equals(cur)) cur = "auto";
        for (int i = 0; i < modes.length; i++) {
            TextView btn = Ui.chip(this, p, labels[i], modes[i].equals(cur));
            final String mode = modes[i];
            btn.setOnClickListener(v -> { Palette.setMode(this, mode); recreate(); });
            LinearLayout.LayoutParams lp = Ui.wrap(); lp.rightMargin = Ui.dp(this, 6);
            tr.addView(btn, lp);
        }
        theme.addView(tr);
        page.addView(theme); page.addView(Ui.spacer(this, 8));

        LinearLayout about = card();
        about.addView(Ui.medium(this, "墨卷 1.4.0018", 15, p.text));
        about.addView(Ui.text(this, t(
                "独立文字小说阅读插件。不声明桌面图标，只能从主软件插件页进入；不申请存储权限，导入、导出都走系统文件选择器。",
                "獨立文字小說閱讀插件。不宣告桌面圖示，只能從主軟體插件頁進入；不申請儲存權限，匯入、匯出都走系統檔案選擇器。",
                "A standalone text-novel reader plugin. No launcher icon; open it from the host app's plugin page. No storage permission; import/export use the system file picker."), 12.5f, p.textSub, false));
        about.addView(Ui.text(this, t(
                "本地压缩包：.txt/.md/.markdown/.html/.htm 以及其他可识别文本都按文件名或章节标题分章；自动识别 UTF-8/GBK/Big5/UTF-16；不显示封面，书目只用文字排版。",
                "本地壓縮包：.txt/.md/.markdown/.html/.htm 以及其他可識別文字都按檔名或章節標題分章；自動識別 UTF-8/GBK/Big5/UTF-16；不顯示封面，書目只用文字排版。",
                "Local archives: .txt/.md/.markdown/.html/.htm and other detectable text are split by filename or headings; UTF-8/GBK/Big5/UTF-16 are auto-detected; no cover is shown anywhere; books use a text-only layout."), 12.5f, p.textSub, false));
        about.addView(Ui.text(this, t(
                "在线库已接入殆知阁、Project Gutenberg 和中文网文开放语料，共 " + Catalog.allSize() + " 条、中文 " + Catalog.zhSize() + " 条。在线详情是独立页面；封面只用来源原封面，没有就留空；每页固定 30 本，分页和刷新固定在顶部。",
                "線上書庫已接入殆知閣、Project Gutenberg 和中文網文開放語料，共 " + Catalog.allSize() + " 條、中文 " + Catalog.zhSize() + " 條。線上詳情是獨立頁面；封面只用來源原封面，沒有就留空；每頁固定 30 本，分頁和重新整理固定在頂部。",
                "Online sources include Daizhige, Project Gutenberg and an open Chinese web-novel corpus: " + Catalog.allSize() + " records, " + Catalog.zhSize() + " Chinese. Details open on a full page; covers are not shown anywhere; fixed 30 per page with pagination and refresh pinned on top."), 12.5f, p.textSub, false));
        about.addView(Ui.text(this, t(
                "阅读器：目录、书签、章节内搜索、字号/行距、夜间、朗读、跨章、进度保存、阅读计时。正文与封面只保存在本机。",
                "閱讀器：目錄、書籤、章節內搜尋、字號/行距、夜間、朗讀、跨章、進度儲存、閱讀計時。正文與封面只保存在本機。",
                "Reader: contents, bookmarks, in-chapter search, font/line spacing, night mode, read-aloud, cross-chapter navigation, progress and reading time. Text stays on this device."), 12.5f, p.textSub, false));
        page.addView(about);
    }

    private void pickZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        try { startActivityForResult(i, REQ_ZIP); } catch (Throwable t) { toast(t("没有可用的文件选择器", "沒有可用的檔案選擇器", "No file picker")); }
    }

    private void pickCover() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try { startActivityForResult(i, REQ_COVER); } catch (Throwable t) { toast(t("没有可用的图片选择器", "沒有可用的圖片選擇器", "No image picker")); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_ZIP) {
            toast(t("正在导入压缩包…", "正在匯入壓縮包…", "Importing archive…"));
            Catalog.run(() -> {
                try {
                    Book b = Importer.importZip(this, uri);
                    Store.save(this, b);
                    Catalog.ui(() -> { showTab(0); toast(t("已导入：", "已匯入：", "Imported: ") + b.title + " · " + b.count() + t(" 章", " 章", " chapters")); });
                } catch (Throwable th) {
                    Catalog.ui(() -> toast(t("导入失败：", "匯入失敗：", "Import failed: ") + (th.getMessage() == null ? t("压缩包无法读取", "壓縮包無法讀取", "unreadable archive") : th.getMessage())));
                }
            });
        } else if (req == REQ_COVER && pendingCover != null) {
            Book b = pendingCover; pendingCover = null;
            Catalog.run(() -> {
                try { Importer.setCover(this, b, uri); Catalog.ui(() -> { showTab(0); toast(t("封面已更新", "封面已更新", "Cover updated")); }); }
                catch (Throwable th) { Catalog.ui(() -> toast(t("封面设置失败：", "封面設定失敗：", "Cover failed: ") + th.getMessage())); }
            });
        }
    }

    private void cycleLanguage() {
        String cur = LocaleHelper.language(this);
        if (cur.length() == 0) cur = LocaleHelper.systemLanguage(this);
        String next = cur.equals("zh-CN") ? "zh-TW" : (cur.equals("zh-TW") ? "en" : "zh-CN");
        LocaleHelper.setLanguage(this, next);
        getIntent().removeExtra("fgh_lang");
        recreate();
    }

    private void openReader(Book b, int chapter) {
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra("book", b.id); i.putExtra("chapter", chapter);
        i.putExtra("fgh_lang", LocaleHelper.language(this));
        startActivity(i);
    }

    private Dialog fullDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return d;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
