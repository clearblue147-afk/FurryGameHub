package com.clearblue.zihai;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * 字海：汉字、繁体、民族文字与乡音的离线查阅。
 * 版式刻意不复用主软件和别的插件：上部是“字海”题签，搜索压在题签下沿，
 * 下面是带编号的字签长卷；每一行由 ListView 按可见区域生成，滑到哪才画到哪。
 */
public class MainActivity extends Activity implements View.OnClickListener {
    private Palette p;
    private SearchEditText search;
    private ListView list;
    private LinearLayout chipRow;
    private View pinyinScroll;
    private String letter = "";
    private TextView loading, empty, countLine, footer;
    private Adapter adapter;
    private HanziStore.Data data;
    private final List<Entry> shown = new ArrayList<>();
    private String query = "";
    private String cat = "all";
    private long searchToken = 0;
    private FrameLayout shell;
    private View drawerScrim;
    private LinearLayout drawer;
    private LinearLayout bottomBar;
    private TextView navLib, navCat, navAuthor, navAbout, langTop;
    private boolean drawerOpen;

    private static final String[] CAT_KEYS = {"all", "common", "rare", "traditional", "ethnic", "dialect", "idiom", "phrase"};
    private static final int MAX_SEARCH_RESULTS = 2000;
    private final ExecutorService filterExec = Executors.newSingleThreadExecutor();
    private Future<?> filterFuture;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
L10n.init(this);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        if (!p.dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        build();
        load();
    }

    private void build() {
        shell = new FrameLayout(this);
        shell.setBackgroundColor(p.bg);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        root.setClipChildren(false);

        root.addView(masthead(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 166)));

        // 搜索台：压住题签下沿，右侧叉号由 SearchEditText 自己画。
        FrameLayout deck = new FrameLayout(this);
        deck.setBackground(Ui.stroke(this, p.paper, 18, p.line, 1));
        deck.setElevation(Ui.dp(this, 6));
        LinearLayout deckRow = Ui.row(this);
        deckRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        TextView lens = Ui.textFont(this, "⌕", 22, p.primaryDeep, Fonts.UI, true);
        lens.setGravity(Gravity.CENTER);
        deckRow.addView(lens, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 40)));
        search = new SearchEditText(this);
        search.setClearColor(p.sub);
        search.setTextSize(14);
        search.setTextColor(p.ink);
        search.setHintTextColor(p.sub);
        search.setHint(L10n.tr("输入汉字、拼音、释义、作者或正文", "輸入漢字、拼音、釋義、作者或正文", "Character, pinyin, meaning, author or text"));
        search.setBackground(null);
        search.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        SearchBox.fix(this, search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim();
                if (query.length() > 0) letter = "";
                else updatePinyinRow();
                filterLater();
            }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    searchNow();
                    return true;
                }
                return false;
            }
        });
        deckRow.addView(search, new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));
        TextView go = Ui.textFont(this, L10n.tr("检索", "檢索", "Find"), 12, p.onPrimary, Fonts.UI, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        go.setBackground(Ui.bg(this, p.primary, 12));
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchNow(); }
        });
        deckRow.addView(go, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36)));
        deck.addView(deckRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = Ui.dp(this, 16); dlp.rightMargin = Ui.dp(this, 16); dlp.topMargin = Ui.dp(this, -23);
        root.addView(deck, dlp);

        // 分类按英文键名字母升序排列，不按数据出现顺序。
        chipRow = Ui.row(this);
        chipRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 6));
        String[][] cats = {
                {"all", L10n.tr("全部", "全部", "All")},
                {"book", L10n.tr("典籍", "典籍", "Classics")},
                {"common", L10n.tr("常用", "常用", "Common")},
                {"dialect", L10n.tr("乡音", "鄉音", "Dialect")},
                {"ethnic", L10n.tr("民族", "民族", "Ethnic")},
                {"idiom", L10n.tr("成语", "成語", "Idioms")},
                {"novel", L10n.tr("小说", "小說", "Fiction")},
                {"phrase", L10n.tr("短句", "短句", "Lines")},
                {"quote", L10n.tr("名言", "名言", "Quotes")},
                {"poetry", L10n.tr("诗文", "詩文", "Poetry")},
                {"rare", L10n.tr("生僻", "生僻", "Rare")},
                {"traditional", L10n.tr("繁体", "繁體", "Traditional")}};
        java.util.Arrays.sort(cats, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return a[0].compareTo(b[0]); }
        });
        for (String[] c : cats) {
            TextView chip = chip(c[0], c[1]);
            chipRow.addView(chip);
            chipRow.addView(Ui.hspacer(this, 7));
        }
        HorizontalScrollView chips = new HorizontalScrollView(this);
        chips.setHorizontalScrollBarEnabled(false);
        chips.addView(chipRow);
        root.addView(chips, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 常用 / 生僻 / 繁体汉字可按拼音首字母直接跳到对应段。
        LinearLayout py = Ui.row(this);
        py.setPadding(Ui.dp(this, 16), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 4));
        TextView pyLabel = Ui.textFont(this, L10n.tr("拼音", "拼音", "Pinyin"), 9.5f, p.primaryDeep, Fonts.META, true);
        py.addView(pyLabel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        for (char ch = 'A'; ch <= 'Z'; ch++) {
            final String L = String.valueOf(ch);
            TextView t = Ui.textFont(this, L, 9.5f, p.sub, Fonts.META, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.bg(this, p.chip, 7));
            t.setTag(L);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    letter = L;
                    applyFilter();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 21), Ui.dp(this, 24));
            lp.leftMargin = Ui.dp(this, 3);
            py.addView(t, lp);
        }
        HorizontalScrollView pys = new HorizontalScrollView(this);
        pys.setHorizontalScrollBarEnabled(false);
        pys.addView(py);
        pinyinScroll = pys;
        pinyinScroll.setVisibility(View.GONE);
        root.addView(pinyinScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 5));
        TextView label = Ui.textFont(this, L10n.tr("字 签 长 卷", "字 籤 長 卷", "THE CHARACTER SCROLL"), 10.5f, p.primaryDeep, Fonts.META, true);
        label.setLetterSpacing(0.2f);
        head.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        countLine = Ui.textFont(this, "", 10, p.sub, Fonts.META, false);
        head.addView(countLine);
        root.addView(head);

        // 内容区：左边是长卷，右边是竖向侧边栏。
        FrameLayout listArea = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setVerticalScrollBarEnabled(false);
        list.setClipToPadding(false);
        list.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 6), Ui.dp(this, 8));
        adapter = new Adapter();
        list.setAdapter(adapter);
        listArea.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loading = Ui.text(this, L10n.tr("正在铺开字海", "正在鋪開字海", "Opening the character sea"), 13, p.sub, false);
        loading.setGravity(Gravity.CENTER);
        listArea.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        empty = Ui.text(this, L10n.tr("没有对上这一笔，换个字或拼音试试。", "沒有對上這一筆，換個字或拼音試試。",
                "No match. Try another character or pinyin."), 13, p.sub, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        listArea.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(listArea, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        footer = Ui.textFont(this, "", 9.5f, p.sub, Fonts.META, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2));
        footer.setBackgroundColor(p.paperAlt);
        root.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bottomBar = Ui.row(this);
        bottomBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        bottomBar.setBackgroundColor(p.paper);
        navLib = navItem(L10n.tr("字库", "字庫", "Library"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { cat = "all"; refreshChips(); list.setSelection(0); applyFilter(); setActive(0); }
        });
        navAuthor = navItem(L10n.tr("作家", "作家", "Writers"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { setActive(1); startActivity(new Intent(MainActivity.this, AuthorsActivity.class)); }
        });
        navAbout = navItem(L10n.tr("简介", "簡介", "About"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { setActive(2); startActivity(new Intent(MainActivity.this, AboutActivity.class)); }
        });
        bottomBar.addView(navLib, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        bottomBar.addView(navAuthor, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        bottomBar.addView(navAbout, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        root.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 60)));

        shell.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(shell);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int s) {}
            @Override public void onScroll(AbsListView v, int first, int visible, int total) {
                int last = Math.min(total, first + visible);
                footer.setText(L10n.tr("滑到哪，画到哪 · 已画 " + last + " / " + total,
                        "滑到哪，畫到哪 · 已畫 " + last + " / " + total,
                        "Drawn on demand · " + last + " / " + total + " visible"));
            }
        });
    }

    private TextView chip(String key, String label) {
        TextView chip = Ui.textFont(this, label, 11.5f, key.equals(cat) ? p.onPrimary : p.chipText, Fonts.UI, true);
        chip.setGravity(Gravity.CENTER);
        chip.setTag(key);
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        chip.setBackground(Ui.bg(this, key.equals(cat) ? p.primary : p.chip, 14));
        chip.setOnClickListener(this);
        return chip;
    }

    private void refreshChips() {
        for (int i = 0; i < chipRow.getChildCount(); i++) {
            View child = chipRow.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView t = (TextView) child;
            boolean on = cat.equals(String.valueOf(t.getTag()));
            t.setTextColor(on ? p.onPrimary : p.chipText);
            t.setBackground(Ui.bg(this, on ? p.primary : p.chip, 14));
        }
    }

    private TextView navItem(String label, boolean active, View.OnClickListener l) {
        TextView t = Ui.textFont(this, label, 11.5f, active ? p.primaryDeep : p.sub, Fonts.UI, true);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
    }

    private void setActive(int which) {
        TextView[] all = {navLib, navAuthor, navAbout};
        for (int i = 0; i < all.length; i++) {
            if (all[i] == null) continue;
            all[i].setTextColor(i == which ? p.primaryDeep : p.sub);
            all[i].setBackground(i == which ? Ui.bg(this, p.chip, 12) : null);
        }
    }

    private View rightRail() {
        LinearLayout rail = Ui.col(this);
        rail.setPadding(0, Ui.dp(this, 2), Ui.dp(this, 4), 0);
        rail.setBackgroundColor(p.paperAlt);
        String[] marks = {"分", "作", "检", "Aa", "简"};
        View.OnClickListener[] acts = {
                new View.OnClickListener() { @Override public void onClick(View v) { openDrawer(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AuthorsActivity.class)); } },
                new View.OnClickListener() { @Override public void onClick(View v) { SearchBox.show(MainActivity.this, search); } },
                new View.OnClickListener() { @Override public void onClick(View v) { switchLang(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AboutActivity.class)); } }};
        for (int i = 0; i < marks.length; i++) {
            TextView b = Ui.textFont(this, marks[i], i == 3 ? 10f : 12f, p.primaryDeep, Fonts.UI, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.stroke(this, p.paper, 10, p.line, 1));
            b.setOnClickListener(acts[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 38));
            lp.topMargin = Ui.dp(this, 7);
            rail.addView(b, lp);
        }
        return rail;
    }

    private View leftDrawer() {
        FrameLayout layer = new FrameLayout(this);
        layer.setVisibility(View.GONE);
        drawerScrim = new View(this);
        drawerScrim.setBackgroundColor(0x9905100D);
        drawerScrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeDrawer(); }
        });
        layer.addView(drawerScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawer = Ui.col(this);
        drawer.setPadding(Ui.dp(this, 18), Ui.dp(this, 26), Ui.dp(this, 14), Ui.dp(this, 18));
        drawer.setBackgroundColor(p.paper);

        LinearLayout dh = Ui.row(this);
        TextView dt = Ui.textFont(this, L10n.tr("字 海 目 录", "字 海 目 錄", "ZI HAI INDEX"), 18, p.ink, Fonts.POETRY, true);
        dh.addView(dt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.textFont(this, "✕", 18, p.sub, Fonts.UI, true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeDrawer(); }
        });
        dh.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        drawer.addView(dh);
        TextView dsub = Ui.text(this, L10n.tr("分类按字母排列 · 作家按朝代分组", "分類按字母排列 · 作家按朝代分組",
                "Categories A–Z · writers grouped by dynasty"), 9.5f, p.sub, false);
        dsub.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 14));
        drawer.addView(dsub);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = Ui.col(this);
        scroll.addView(body);
        drawer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        String[][] items = {
                {"all", L10n.tr("全部条目", "全部條目", "Everything")},
                {"common", L10n.tr("常用汉字", "常用漢字", "Common Hanzi")},
                {"rare", L10n.tr("生僻汉字", "生僻漢字", "Rare Hanzi")},
                {"idiom", L10n.tr("成语", "成語", "Idioms")},
                {"phrase", L10n.tr("短句", "短句", "Short lines")},
                {"quote", L10n.tr("名人名言", "名人名言", "Famous quotes")},
                {"poetry", L10n.tr("诗词曲", "詩詞曲", "Poetry")},
                {"book", L10n.tr("典籍", "典籍", "Classics")},
                {"novel", L10n.tr("小说", "小說", "Fiction")},
                {"ethnic", L10n.tr("民族文字", "民族文字", "Ethnic scripts")},
                {"dialect", L10n.tr("乡音", "鄉音", "Dialects")}};
        java.util.Arrays.sort(items, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return a[0].compareTo(b[0]); }
        });
        for (String[] it : items) body.addView(drawerRow(it[0], it[1]));
        body.addView(drawerRow("author", L10n.tr("作家合集", "作家合集", "Author collections")));
        body.addView(drawerRow("about", L10n.tr("简介 · 三语说明", "簡介 · 三語說明", "About · languages")));
        drawer.setTranslationX(-Ui.dp(this, 286));
        layer.addView(drawer, new FrameLayout.LayoutParams(
                Ui.dp(this, 286), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.LEFT));
        return layer;
    }

    private View drawerRow(String key, String label) {
        TextView t = Ui.textFont(this, label, 14, "about".equals(key) ? p.accent : p.ink, Fonts.UI, false);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 13), Ui.dp(this, 4), Ui.dp(this, 13));
        t.setTag(key);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String k = String.valueOf(v.getTag());
                if ("about".equals(k)) { closeDrawer(); startActivity(new Intent(MainActivity.this, AboutActivity.class)); return; }
                if ("author".equals(k)) { closeDrawer(); startActivity(new Intent(MainActivity.this, AuthorsActivity.class)); return; }
                cat = k; refreshChips(); applyFilter(); closeDrawer(); setActive(0);
            }
        });
        View line = new View(this);
        line.setBackgroundColor(p.line);
        LinearLayout col = Ui.col(this);
        col.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        return col;
    }

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        View layer = drawer.getParent() instanceof View ? (View) drawer.getParent() : null;
        if (layer != null) layer.setVisibility(View.VISIBLE);
        drawer.setTranslationX(-Ui.dp(this, 300));
        drawer.animate().translationX(0f).setDuration(260).start();
        drawerScrim.setAlpha(0f);
        drawerScrim.animate().alpha(1f).setDuration(220).start();
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        drawer.animate().translationX(-Ui.dp(this, 300)).setDuration(220).start();
        drawerScrim.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
            @Override public void run() {
                if (drawer.getParent() instanceof View) ((View) drawer.getParent()).setVisibility(View.GONE);
            }
        }).start();
    }

    private void switchLang() {
        L10n.set(this, L10n.next());
        recreate();
    }

    private View masthead() {
        FrameLayout m = new FrameLayout(this);
        m.setBackground(Ui.gradient(this, new int[]{p.dark ? 0xFF08221B : 0xFF0B3D30,
                p.dark ? 0xFF0E3A2D : 0xFF126A50}, 0));
        TextView ghost = Ui.glyph(this, "字", 146f, 0x22FFFFFF);
        ghost.setRotation(-7f);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(Ui.dp(this, 180), Ui.dp(this, 180));
        glp.gravity = Gravity.RIGHT | Gravity.TOP;
        glp.rightMargin = Ui.dp(this, -10); glp.topMargin = Ui.dp(this, 8);
        m.addView(ghost, glp);

        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 22), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 22));
        LinearLayout top = Ui.row(this);
        TextView kicker = Ui.textFont(this, "M I N T   G L O S S A R Y   ·   1 9", 9.5f, 0xAAE6FFF6, Fonts.META, true);
        kicker.setLetterSpacing(0.18f);
        top.addView(kicker, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        langTop = Ui.textFont(this, L10n.label(), 10.5f, p.onPrimary, Fonts.UI, true);
        langTop.setGravity(Gravity.CENTER);
        langTop.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        langTop.setBackground(Ui.stroke(this, 0x22FFFFFF, 12, 0x55FFFFFF, 1));
        langTop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchLang(); }
        });
        top.addView(langTop);
        body.addView(top);
        body.addView(Ui.spacer(this, 14));
        LinearLayout titleRow = Ui.row(this);
        TextView title = Ui.text(this, "字 海", 34, Color.WHITE, true);
        title.setLetterSpacing(0.14f);
        titleRow.addView(title);
        TextView vol = Ui.text(this, L10n.tr("第一卷", "第一卷", "VOL. I"), 10, 0xCCD8FFF1, true);
        vol.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
        vol.setBackground(Ui.stroke(this, 0x22FFFFFF, 7, 0x44FFFFFF, 1));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = Ui.dp(this, 12);
        titleRow.addView(vol, vlp);
        body.addView(titleRow);
        TextView sub = Ui.text(this, L10n.tr("汉字 · 成语短句 · 诗文小说 · 民族乡音", "漢字 · 成語短句 · 詩文小說 · 民族鄉音",
                "Hanzi · Idioms · Poetry & fiction · Ethnic tongues"), 11.5f, 0xDDE8FFF8, false);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        body.addView(sub);
        m.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return m;
    }

    private void load() {
        new Thread(new Runnable() {
            @Override public void run() {
                final HanziStore.Data d = HanziStore.load(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        data = d;
                        loading.setVisibility(View.GONE);
                        countLine.setText(L10n.tr(d.hanziCount + " 字 · " + d.wordCount + " 词句 · " + d.quoteCount + " 名言 · " + d.literatureCount + " 诗文",
                                d.hanziCount + " 字 · " + d.wordCount + " 詞句 · " + d.quoteCount + " 名言 · " + d.literatureCount + " 詩文",
                                d.hanziCount + " Hanzi · " + d.wordCount + " words · " + d.quoteCount + " quotes · " + d.literatureCount + " works"));
                        applyFilter();
                    }
                });
            }
        }, "zihai-load").start();
    }

    private void searchNow() {
        if (search == null) return;
        query = search.getText() == null ? "" : search.getText().toString().trim();
        applyFilter();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && search.getWindowToken() != null) {
            imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
    }

    private void filterLater() {
        final long token = ++searchToken;
        search.postDelayed(new Runnable() {
            @Override public void run() {
                if (token == searchToken) applyFilter();
            }
        }, 280L);
    }

    private void applyFilter() {
        if (data == null || filterExec.isShutdown()) return;
        final String q = query;
        final String c = cat;
        final String l = letter;
        final long token = ++searchToken;
        if (filterFuture != null) filterFuture.cancel(true);
        filterFuture = filterExec.submit(new Runnable() {
            @Override public void run() {
                final List<Entry> next = new ArrayList<>();
                if (q.length() > 0) {
                    // 只保留排名最高的 2000 条，避免一次搜索把十万条结果塞进列表和内存。
                    PriorityQueue<Scored> top = new PriorityQueue<>(MAX_SEARCH_RESULTS + 1,
                            new Comparator<Scored>() {
                                @Override public int compare(Scored a, Scored b) {
                                    return a.rank - b.rank;
                                }
                            });
                    for (Entry e : data.all) {
                        if (Thread.currentThread().isInterrupted()) return;
                        if (!matchesCat(e, c)) continue;
                        if (l.length() > 0 && !e.nPinyin.startsWith(l.toLowerCase())) continue;
                        int rank = e.searchRank(q);
                        if (rank <= 0) continue;
                        if (top.size() < MAX_SEARCH_RESULTS) {
                            top.add(new Scored(e, rank));
                        } else if (rank > top.peek().rank) {
                            top.poll();
                            top.add(new Scored(e, rank));
                        }
                    }
                    final List<Scored> picked = new ArrayList<>(top);
                    Collections.sort(picked, new Comparator<Scored>() {
                        @Override public int compare(Scored a, Scored b) {
                            if (a.rank != b.rank) return b.rank - a.rank;
                            return a.e.text.compareTo(b.e.text);
                        }
                    });
                    for (Scored s : picked) next.add(s.e);
                } else {
                    for (Entry e : data.all) {
                        if (Thread.currentThread().isInterrupted()) return;
                        if (!matchesCat(e, c)) continue;
                        if (l.length() > 0 && !e.nPinyin.startsWith(l.toLowerCase())) continue;
                        next.add(e);
                    }
                    if ("common".equals(c) || "rare".equals(c) || "traditional".equals(c)) {
                        // 常用 / 生僻 / 繁体汉字按拼音 A–Z 排，同音按字形。
                        Collections.sort(next, new Comparator<Entry>() {
                            @Override public int compare(Entry a, Entry b) {
                                String pa = a.nPinyin, pb = b.nPinyin;
                                int cmp = pa.compareTo(pb);
                                return cmp != 0 ? cmp : a.text.compareTo(b.text);
                            }
                        });
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (token != searchToken) return;
                        shown.clear(); shown.addAll(next);
                        adapter.notifyDataSetChanged();
                        empty.setVisibility(next.isEmpty() ? View.VISIBLE : View.GONE);
                        if (countLine != null) {
                            if (!q.isEmpty()) {
                                int total = next.size();
                                countLine.setText(L10n.tr("“" + q + "” · 命中 " + total + " 条"
                                                + (total >= 2000 ? "（只列前 2000）" : ""),
                                        "「" + q + "」 · 命中 " + total + " 條"
                                                + (total >= 2000 ? "（只列前 2000）" : ""),
                                        "\"" + q + "\" · " + total + " hits"
                                                + (total >= 2000 ? " (first 2000)" : "")));
                            } else if (data != null) {
                                countLine.setText(L10n.tr(data.hanziCount + " 字 · " + data.wordCount + " 词句 · "
                                                + data.quoteCount + " 名言 · " + data.literatureCount + " 诗文",
                                        data.hanziCount + " 字 · " + data.wordCount + " 詞句 · "
                                                + data.quoteCount + " 名言 · " + data.literatureCount + " 詩文",
                                        data.hanziCount + " chars · " + data.wordCount + " phrases · "
                                                + data.quoteCount + " quotes · " + data.literatureCount + " texts"));
                            }
                        }
                        if (!next.isEmpty()) list.setSelection(0);
                        footer.setText(L10n.tr("滑到哪，画到哪 · 已画 0 / " + next.size(),
                                "滑到哪，畫到哪 · 已畫 0 / " + next.size(),
                                "Drawn on demand · 0 / " + next.size() + " visible"));
                    }
                });
            }
        });
    }
    private boolean matchesCat(Entry e, String c) {
        if ("all".equals(c)) return true;
        if ("common".equals(c)) return "common".equals(e.kind) && !e.tags.contains("繁体");
        if ("rare".equals(c)) return "rare".equals(e.kind) || "exta".equals(e.kind);
        if ("traditional".equals(c)) return e.tags.contains("繁体");
        if ("ethnic".equals(c)) return "ethnic".equals(e.kind);
        if ("dialect".equals(c)) return "dialect".equals(e.kind);
        if ("idiom".equals(c)) return e.isIdiom();
        if ("phrase".equals(c)) return e.isPhrase();
        if ("quote".equals(c)) return e.isQuote();
        if ("poetry".equals(c)) return e.isPoetry();
        if ("book".equals(c)) return "book".equals(e.kind);
        if ("novel".equals(c)) return e.isNovel();
        return true;
    }

    @Override protected void onResume() {
        super.onResume();
        if (bottomBar != null) setActive(0);
    }

    @Override protected void onDestroy() {
        if (filterFuture != null) filterFuture.cancel(true);
        filterExec.shutdownNow();
        super.onDestroy();
    }

    @Override public void onClick(View v) {
        Object tag = v.getTag();
        if (tag == null) return;
        if ("author".equals(tag.toString())) {
            startActivity(new Intent(this, AuthorsActivity.class));
            return;
        }
        cat = tag.toString();
        letter = "";
        updatePinyinRow();
        for (int i = 0; i < chipRow.getChildCount(); i++) {
            View child = chipRow.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView t = (TextView) child;
            boolean on = cat.equals(t.getTag());
            t.setTextColor(on ? p.onPrimary : p.chipText);
            t.setBackground(Ui.bg(this, on ? p.primary : p.chip, 14));
        }
        applyFilter();
    }

    private void updatePinyinRow() {
        if (pinyinScroll == null) return;
        boolean show = "common".equals(cat) || "rare".equals(cat) || "traditional".equals(cat);
        pinyinScroll.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) letter = "";
    }

    private String kindMark(Entry e) {
        if (e.isIdiom()) return "成";
        if (e.isPhrase()) return "句";
        if (e.isQuote()) return "言";
        if ("poem".equals(e.kind)) return "诗";
        if ("ci".equals(e.kind)) return "词";
        if ("qu".equals(e.kind)) return "曲";
        if ("book".equals(e.kind)) return "典";
        if (e.isNovel()) return "说";
        if (e.isHanzi()) return "字";
        if ("ethnic".equals(e.kind)) return "民";
        if ("dialect".equals(e.kind)) return "音";
        return "文";
    }

    private int kindColor(Entry e) {
        if ("poem".equals(e.kind)) return p.gold;
        if ("ci".equals(e.kind)) return p.accent;
        if ("qu".equals(e.kind)) return p.primaryDeep;
        if (e.isNovel() || "book".equals(e.kind)) return p.primaryDeep;
        if (e.isIdiom() || e.isPhrase() || e.isQuote()) return p.accent;
        return p.primary;
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Entry getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            if (convertView == null) {
                h = new Holder();
                FrameLayout wrap = new FrameLayout(MainActivity.this);
                LinearLayout row = Ui.row(MainActivity.this);
                row.setPadding(Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 10),
                        Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 10));
                row.setBackgroundColor(position % 2 == 0 ? p.paper : p.paperAlt);
                View spine = new View(MainActivity.this);
                h.spine = spine;
                spine.setBackgroundColor(p.primary);
                row.addView(spine, new LinearLayout.LayoutParams(Ui.dp(MainActivity.this, 3), Ui.dp(MainActivity.this, 58)));

                LinearLayout idx = Ui.col(MainActivity.this);
                idx.setGravity(Gravity.CENTER);
                idx.setPadding(Ui.dp(MainActivity.this, 7), 0, Ui.dp(MainActivity.this, 4), 0);
                h.index = Ui.textFont(MainActivity.this, "", 8.5f, p.sub, Fonts.META, true);
                h.index.setGravity(Gravity.CENTER);
                idx.addView(h.index);
                row.addView(idx, new LinearLayout.LayoutParams(Ui.dp(MainActivity.this, 35), Ui.dp(MainActivity.this, 58)));

                FrameLayout glyphBox = new FrameLayout(MainActivity.this);
                h.glyphBox = glyphBox;
                glyphBox.setBackground(Ui.stroke(MainActivity.this, p.chip, 11, p.line, 1));
                h.glyph = Ui.glyph(MainActivity.this, "", 34f, p.primaryDeep);
                glyphBox.addView(h.glyph, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                row.addView(glyphBox, new LinearLayout.LayoutParams(Ui.dp(MainActivity.this, 68), Ui.dp(MainActivity.this, 58)));

                LinearLayout textCol = Ui.col(MainActivity.this);
                textCol.setPadding(Ui.dp(MainActivity.this, 11), 0, Ui.dp(MainActivity.this, 2), 0);
                h.title = Ui.text(MainActivity.this, "", 16, p.ink, true);
                h.title.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL));
                h.title.setMaxLines(2);
                h.title.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(h.title);
                h.py = Ui.textFont(MainActivity.this, "", 12, p.accent, Fonts.META, true);
                h.py.setLetterSpacing(0.05f);
                textCol.addView(h.py);
                h.def = Ui.textFont(MainActivity.this, "", 12.2f, p.ink, Fonts.UI, false);
                h.def.setMaxLines(2);
                h.def.setEllipsize(TextUtils.TruncateAt.END);
                h.def.setPadding(0, Ui.dp(MainActivity.this, 2), 0, 0);
                textCol.addView(h.def);
                h.meta = Ui.textFont(MainActivity.this, "", 9.5f, p.sub, Fonts.META, false);
                h.meta.setPadding(0, Ui.dp(MainActivity.this, 4), 0, 0);
                textCol.addView(h.meta);
                row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView arrow = Ui.text(MainActivity.this, "›", 18, p.primary, true);
                arrow.setGravity(Gravity.CENTER);
                row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(MainActivity.this, 22), Ui.dp(MainActivity.this, 58)));
                wrap.addView(row, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                View line = new View(MainActivity.this);
                line.setBackgroundColor(p.line);
                FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(MainActivity.this, 1));
                llp.leftMargin = Ui.dp(MainActivity.this, 46); llp.bottomMargin = 0;
                llp.gravity = Gravity.BOTTOM;
                wrap.addView(line, llp);
                wrap.setTag(h);
                convertView = wrap;
            } else h = (Holder) convertView.getTag();

            Entry e = shown.get(position);
            h.index.setText(kindMark(e));
            h.index.setTextColor(kindColor(e));
            h.spine.setBackgroundColor(kindColor(e));
            if (e.isWord() || e.isLiterature() || e.isQuote()) {
                h.glyphBox.setVisibility(View.GONE);
                h.title.setVisibility(View.VISIBLE);
                h.title.setText(query.length() > 0
                        ? Search.highlight(e.text, query, p.accent, true) : e.text);
                h.title.setTextSize(e.isBook() ? 15f : (e.isQuote() ? 16f : (e.isPhrase() ? 14f : 17f)));
            } else {
                h.glyphBox.setVisibility(View.VISIBLE);
                h.title.setVisibility(View.GONE);
            }
            h.glyph.setText(e.text);
            int len = e.text.length();
            float size = len >= 10 ? 8.5f : (len >= 7 ? 10f : (len >= 5 ? 12f
                    : (len == 4 ? 15f : (len == 3 ? 21f : (len == 2 ? 27f : 34f)))));
            h.glyph.setTextSize(size);
            h.glyph.setMaxLines(3);
            h.glyph.setEllipsize(TextUtils.TruncateAt.END);
            if (e.isWord()) h.py.setPadding(0, Ui.dp(MainActivity.this, 2), 0, 0);
            h.py.setText(query.length() > 0 ? Search.highlight(e.pinyin, query, p.accent, true) : e.pinyin);
            h.def.setText(query.length() > 0 ? Search.highlight(e.definition, query, p.accent, false) : e.definition);
            if (e.isQuote()) {
                h.title.setTypeface(Fonts.get(Fonts.POETRY, true));
                h.title.setTextSize(16f);
                h.def.setTypeface(Fonts.get(Fonts.UI, false));
                h.def.setTextSize(12.5f);
                h.py.setVisibility(View.GONE);
            } else if (e.isIdiom()) {
                h.title.setTypeface(Fonts.get(Fonts.IDIOM, true));
                h.title.setTextSize(18f);
                h.def.setTypeface(Fonts.get(Fonts.UI, false));
                h.def.setTextSize(12.5f);
                h.py.setVisibility(View.VISIBLE);
            } else if (e.isPhrase()) {
                h.title.setTypeface(Fonts.get(Fonts.PHRASE, true));
                h.title.setTextSize(15f);
                h.def.setTypeface(Fonts.get(Fonts.POETRY, false));
                h.def.setTextSize(13f);
                h.def.setLineSpacing(Ui.dp(MainActivity.this, 3), 1f);
            } else if (e.isPoetry()) {
                h.title.setTypeface(Fonts.get(Fonts.POETRY, true));
                h.title.setTextSize(17f);
                h.def.setTypeface(Fonts.get(Fonts.POETRY, false));
                h.def.setTextSize(13f);
                h.def.setLineSpacing(Ui.dp(MainActivity.this, 4), 1f);
                h.py.setVisibility(View.GONE);
            } else if (e.isNovel()) {
                h.title.setTypeface(Fonts.get(Fonts.FICTION, true));
                h.title.setTextSize(15f);
                h.def.setTypeface(Fonts.get(Fonts.FICTION, false));
                h.def.setTextSize(12f);
                h.def.setLineSpacing(Ui.dp(MainActivity.this, 3), 1f);
            } else if (e.isBook()) {
                h.title.setTypeface(Fonts.get(Fonts.POETRY, true));
                h.title.setTextSize(15f);
                h.def.setTypeface(Fonts.get(Fonts.POETRY, false));
            } else {
                h.title.setTypeface(Fonts.get(Fonts.HANZI, true));
                h.def.setTypeface(Fonts.get(Fonts.UI, false));
                h.def.setTextSize(12.2f);
            }
            if (!e.isPoetry() && !e.isQuote()) h.py.setVisibility(View.VISIBLE);
            StringBuilder meta = new StringBuilder();
            if (e.isHanzi()) {
                if (!e.radical.isEmpty()) meta.append(L10n.tr("部首 ", "部首 ", "Radical ")).append(e.radical);
                if (!e.strokes.isEmpty()) meta.append("  ·  ").append(e.strokes).append(L10n.tr(" 画", " 畫", " strokes"));
                if (e.tags.contains("繁体")) meta.append("  ·  ").append(L10n.tr("繁体", "繁體", "Traditional"));
            } else if (e.isQuote()) {
                if (e.author.length() > 0) meta.append(e.author);
                if (e.source.length() > 0) {
                    if (meta.length() > 0) meta.append("  ·  ");
                    meta.append(e.source);
                }
            } else if (e.isLiterature()) {
                if (e.author.length() > 0 && !"佚名".equals(e.author)) meta.append(e.author);
                String tt = e.tagText();
                if (tt.length() > 0) {
                    if (meta.length() > 0) meta.append("  ·  ");
                    meta.append(tt);
                }
                if (e.source.length() > 0) {
                    if (meta.length() > 0) meta.append("  ·  ");
                    meta.append(e.source);
                }
            } else if (e.isWord()) {
                String tt = e.tagText();
                if (tt.length() > 0) meta.append(tt);
                if (e.region.length() > 0) {
                    if (meta.length() > 0) meta.append("  ·  ");
                    meta.append(e.region);
                }
            } else {
                meta.append(e.tagText());
                if (meta.length() == 0) meta.append(e.lang);
                if (e.region.length() > 0) meta.append("  ·  ").append(e.region);
            }
            h.meta.setText(meta);
            h.lastPos = position;
            if (shown.size() <= 500) {
                convertView.setAlpha(0f);
                convertView.setTranslationX(Ui.dp(MainActivity.this, 14));
                convertView.animate().alpha(1f).translationX(0f)
                        .setDuration(210L + (position % 5) * 28L)
                        .setStartDelay((position % 7) * 16L).start();
            } else {
                // 大结果集不做逐行入场动画，滑到哪画到哪，优先保证不卡。
                convertView.animate().cancel();
                convertView.setAlpha(1f);
                convertView.setTranslationX(0f);
            }
            final Entry item = e;
            convertView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(MainActivity.this, CharacterActivity.class);
                    i.putExtra("text", item.text); i.putExtra("py", item.pinyin);
                    i.putExtra("def", item.defOffset >= 0 ? "" : item.definition);
                    i.putExtra("defOffset", item.defOffset); i.putExtra("defLen", item.defLen); i.putExtra("rad", item.radical);
                    i.putExtra("st", item.strokes); i.putExtra("kind", item.kind);
                    i.putExtra("region", item.region); i.putExtra("lang", item.lang);
                    i.putExtra("tags", item.tags);
                    i.putExtra("author", item.author); i.putExtra("notes", item.notes);
                    i.putExtra("source", item.source);
                    startActivity(i);
                }
            });
            return convertView;
        }
    }

    private static final class Scored {
        final Entry e;
        final int rank;
        Scored(Entry e, int rank) { this.e = e; this.rank = rank; }
    }

    private static final class Holder {
        FrameLayout glyphBox;
        TextView title, index, glyph, py, def, meta;
        View spine;
        int lastPos = -100;
    }

    /** 只在本地弹键盘，不请求任何系统权限。 */
    static final class SearchBox {
        static void fix(final Activity a, final EditText input) {
            input.setFocusable(true); input.setFocusableInTouchMode(true); input.setShowSoftInputOnFocus(true);
            input.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show(a, input); }
            });
            input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean has) { if (has) show(a, input); }
            });
            input.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, android.view.MotionEvent event) {
                    if (event.getAction() == android.view.MotionEvent.ACTION_UP) show(a, input);
                    return false;
                }
            });
        }
        static void show(final Activity a, final EditText input) {
            if (a == null || input == null) return;
            input.requestFocus();
            final android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) a.getSystemService(INPUT_METHOD_SERVICE);
            if (imm == null) return;
            input.postDelayed(new Runnable() {
                @Override public void run() { imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT); }
            }, 60L);
            input.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!imm.isActive(input)) imm.toggleSoftInput(android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT, 0);
                }
            }, 220L);
        }
    }
}
