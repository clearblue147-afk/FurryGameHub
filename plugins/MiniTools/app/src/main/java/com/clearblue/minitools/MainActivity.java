package com.clearblue.minitools;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 首页：底部三页（最近 / 全部 / 收藏），三种排版（圆球 / 列表 / 卡片），
 * 每种排版都记住上次滑到哪儿，退出工具页回来还在原处。
 */
public class MainActivity extends Activity {

    private static final int LAYOUT_ORB = 0, LAYOUT_LIST = 1, LAYOUT_CARD = 2;

    private Palette p;
    private ScrollView scroller;
    private OrbGrid grid;
    private ListView listView;
    private ToolAdapter adapter;
    private LinearLayout chips;
    private LinearLayout layoutBar;
    private TextView subtitle;
    private EditText search;
    private LinearLayout nav;
    private final List<NavIcon> navIcons = new ArrayList<>();
    private final List<TextView> navLabels = new ArrayList<>();
    private final List<TextView> layoutPills = new ArrayList<>();
    private int page = 0;
    private int layout = LAYOUT_ORB;
    private String query = "";
    private String filter = "";
    private List<Tool> current = new ArrayList<>();
    private boolean animateNext = false;

    /** 滚动记忆：页面 + 排版 各存一份，内存一份、磁盘一份。 */
    private final java.util.HashMap<String, int[]> memory = new java.util.HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        SpringStyle.install(this);
LocaleHelper.applyIntent(this, getIntent());
        p = Palette.of(this);
        layout = prefs().getInt("layout", LAYOUT_ORB);
        page = prefs().getInt("page", 0);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(
                p.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        setContentView(build());
        render();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("minitools", MODE_PRIVATE);
    }

    private String key(int page, int layout) { return "s." + page + "." + layout; }

    private int[] mem(int page, int layout) {
        String k = key(page, layout);
        int[] v = memory.get(k);
        if (v == null) {
            v = new int[]{prefs().getInt(k + ".a", 0), prefs().getInt(k + ".b", 0)};
            memory.put(k, v);
        }
        return v;
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        int pad = Ui.dp(this, 18);

        // 顶部
        LinearLayout head = Ui.row(this);
        head.setPadding(pad, Ui.dp(this, 20), pad, 0);
        TextView logo = Ui.tv(this, "小", 19, p.onPrimary, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(Ui.bg(this, p.primary, 13));
        head.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        head.addView(Ui.hspacer(this, 12));
        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.tv(this, L.t(this, "小功能", "小功能", "Mini Tools"), 22, p.text, true));
        subtitle = Ui.tv(this, "", 11.5f, p.textSub, false);
        titles.addView(subtitle);
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView theme = Ui.tv(this, p.dark ? "☾" : "☀", 16, p.primary, true);
        theme.setGravity(Gravity.CENTER);
        theme.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        Ui.clickable(theme, p);
        theme.setOnClickListener(v -> {
            saveScroll();
            Palette.setMode(this, p.dark ? "light" : "dark");
            recreate();
        });
        head.addView(theme, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        root.addView(head);

        // 搜索
        LinearLayout searchWrap = Ui.col(this);
        searchWrap.setPadding(pad, Ui.dp(this, 14), pad, 0);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(13.5f);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setHint(L.t(this, "搜工具：汇率、正则、BMI、单位换算",
                "搜工具：匯率、正則、BMI、單位換算",
                "Search: rate, regex, BMI, units"));
        search.setBackground(Ui.strokeBg(this, p.surface, 14, p.divider, 1));
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 9), Ui.dp(this, 14), Ui.dp(this, 9));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                query = e.toString().trim().toLowerCase();
                render();
            }
        });
        searchWrap.addView(search);
        root.addView(searchWrap);

        // 排版切换
        LinearLayout layoutWrap = Ui.col(this);
        layoutWrap.setPadding(pad, Ui.dp(this, 10), pad, 0);
        layoutBar = Ui.row(this);
        String[] lz = {"圆球", "列表", "卡片"};
        String[] lt = {"圓球", "列表", "卡片"};
        String[] le = {"Spheres", "List", "Cards"};
        for (int i = 0; i < 3; i++) {
            TextView pill = Ui.tv(this, L.t(this, lz[i], lt[i], le[i]), 11.5f, p.textSub, false);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 7);
            pill.setLayoutParams(lp);
            final int idx = i;
            pill.setOnClickListener(v -> {
                if (layout == idx) return;
                saveScroll();
                layout = idx;
                animateNext = true;
                prefs().edit().putInt("layout", layout).apply();
                applyLayout();
                render();
            });
            Ui.clickable(pill, p);
            layoutBar.addView(pill);
            layoutPills.add(pill);
        }
        layoutWrap.addView(layoutBar);
        root.addView(layoutWrap);

        // 分类 chip
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chipWrap = Ui.col(this);
        chipWrap.setPadding(pad, Ui.dp(this, 10), pad, 0);
        chips = Ui.row(this);
        chipWrap.addView(chips);
        hs.addView(chipWrap);
        root.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // 内容区
        FrameLayout content = new FrameLayout(this);
        scroller = new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        grid = new OrbGrid(this, p);
        grid.setOnPick(this::open);
        scroller.addView(grid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(scroller, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setVerticalScrollBarEnabled(false);
        adapter = new ToolAdapter(this, p, ToolAdapter.LIST, this::open);
        listView.setAdapter(adapter);
        listView.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int state) {}
            public void onScroll(AbsListView v, int first, int visible, int total) {
                int[] m = mem(page, layout);
                m[0] = first;
                m[1] = v.getChildCount() > 0 && v.getChildAt(0) != null ? v.getChildAt(0).getTop() : 0;
            }
        });
        content.addView(listView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        listView.setVisibility(View.GONE);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        clp.topMargin = Ui.dp(this, 6);
        root.addView(content, clp);

        root.addView(navBar());
        return root;
    }

    private void applyLayout() {
        boolean orb = layout == LAYOUT_ORB;
        scroller.setVisibility(orb ? View.VISIBLE : View.GONE);
        listView.setVisibility(orb ? View.GONE : View.VISIBLE);
        adapter = new ToolAdapter(this, p, layout == LAYOUT_LIST ? ToolAdapter.LIST : ToolAdapter.CARD,
                this::open);
        listView.setAdapter(adapter);
        adapter.setData(current);
        for (int i = 0; i < layoutPills.size(); i++) {
            boolean on = i == layout;
            layoutPills.get(i).setTextColor(on ? p.onPrimary : p.textSub);
            layoutPills.get(i).setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 11));
        }
    }

    private View navBar() {
        LinearLayout wrap = Ui.col(this);
        wrap.setBackgroundColor(p.surface);
        View line = new View(this);
        line.setBackgroundColor(p.divider);
        wrap.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        nav = Ui.row(this);
        nav.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        String[] zh = {"最近", "全部", "收藏"};
        String[] tw = {"最近", "全部", "收藏"};
        String[] en = {"Recent", "All", "Starred"};
        for (int i = 0; i < 3; i++) {
            LinearLayout cell = Ui.col(this);
            cell.setGravity(Gravity.CENTER);
            NavIcon icon = new NavIcon(this, i);
            cell.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            TextView label = Ui.tv(this, L.t(this, zh[i], tw[i], en[i]), 10.5f, p.textSub, false);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, Ui.dp(this, 3), 0, 0);
            cell.addView(label);
            final int idx = i;
            cell.setOnClickListener(v -> {
                if (page == idx) return;
                saveScroll();
                page = idx;
                animateNext = true;
                prefs().edit().putInt("page", page).apply();
                render();
            });
            Ui.clickable(cell, p);
            nav.addView(cell, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            navIcons.add(icon);
            navLabels.add(label);
        }
        wrap.addView(nav);
        return wrap;
    }

    private void paintNav() {
        for (int i = 0; i < navIcons.size(); i++) {
            boolean on = i == page;
            navIcons.get(i).setActive(on);
            navIcons.get(i).animate().cancel();
            navIcons.get(i).animate().scaleX(on ? 1.12f : 1f).scaleY(on ? 1.12f : 1f)
                    .setDuration(180).start();
            navLabels.get(i).setTextColor(on ? p.primary : p.textSub);
            navLabels.get(i).invalidate();
        }
    }

    /** 记下当前排版滑到哪儿了。 */
    private void saveScroll() {
        if (scroller == null) return;
        int[] m = mem(page, layout);
        if (layout == LAYOUT_ORB) {
            m[0] = scroller.getScrollY();
        } else if (listView != null && listView.getChildCount() > 0) {
            m[0] = listView.getFirstVisiblePosition();
            m[1] = listView.getChildAt(0) == null ? 0 : listView.getChildAt(0).getTop();
        }
        prefs().edit()
                .putInt(key(page, layout) + ".a", m[0])
                .putInt(key(page, layout) + ".b", m[1])
                .apply();
    }

    private void restoreScroll() {
        int[] m = mem(page, layout);
        if (layout == LAYOUT_ORB) {
            scroller.post(() -> scroller.scrollTo(0, m[0]));
        } else {
            listView.post(() -> listView.setSelectionFromTop(m[0], m[1]));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (grid != null) render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveScroll();
    }

    private void renderChips() {
        chips.removeAllViews();
        chips.addView(chip("", L.t(this, "全部", "全部", "All")));
        for (Tools.Cat cat : Tools.CATS) chips.addView(chip(cat.id, cat.name(this)));
    }

    private View chip(final String id, String label) {
        boolean on = filter.equals(id);
        TextView t = Ui.tv(this, label, 11.5f, on ? p.onPrimary : p.textSub, on);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.bg(this, on ? p.primary : p.surface, 11));
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 7);
        t.setLayoutParams(lp);
        Ui.clickable(t, p);
        t.setOnClickListener(v -> {
            saveScroll();
            filter = on ? "" : id;
            renderChips();
            render();
        });
        return t;
    }

    private void render() {
        if (grid == null) return;
        chips.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        if (page == 1 && chips.getChildCount() == 0) renderChips();
        paintNav();

        List<Tool> list = new ArrayList<>();
        String empty;
        if (page == 0) {
            list.addAll(filterList(resolve(Store.recent(this))));
            empty = L.t(this, "还没有用过工具。去「全部」里点一个试试。",
                    "還沒有用過工具。去「全部」裡點一個試試。",
                    "Nothing yet — open one from All.");
            subtitle.setText(L.t(this, "最近用过 · " + list.size() + " 个",
                    "最近用過 · " + list.size() + " 個",
                    "Recently used · " + list.size()));
        } else if (page == 1) {
            List<Tool> base = new ArrayList<>();
            for (Tools.Cat cat : Tools.CATS) {
                if (!filter.isEmpty() && !filter.equals(cat.id)) continue;
                base.addAll(Tools.byCat(cat.id));
            }
            list.addAll(filterList(base));
            empty = L.t(this, "没有匹配的工具，换个词或换个分类。",
                    "沒有符合的工具，換個詞或換個分類。",
                    "No match — try another word or category.");
            subtitle.setText(filter.isEmpty()
                    ? L.t(this, "全部 " + Tools.ALL.size() + " 个 · " + Tools.CATS.length + " 类",
                    "全部 " + Tools.ALL.size() + " 個 · " + Tools.CATS.length + " 類",
                    Tools.ALL.size() + " tools · " + Tools.CATS.length + " categories")
                    : catName(filter) + " · " + list.size() + " 个");
        } else {
            list.addAll(filterList(resolve(Store.favs(this))));
            empty = L.t(this, "还没有收藏。打开工具后点右上角的星。",
                    "還沒有收藏。打開工具後點右上角的星。",
                    "No stars yet — tap the star inside a tool.");
            subtitle.setText(L.t(this, "收藏 · " + list.size() + " 个",
                    "收藏 · " + list.size() + " 個",
                    "Starred · " + list.size()));
        }
        current = list;
        grid.setData(list, empty);
        adapter.setData(list);
        applyLayout();
        restoreScroll();
        if (animateNext) {
            animateNext = false;
            final View shown = layout == LAYOUT_ORB ? scroller : listView;
            shown.animate().cancel();
            shown.setAlpha(0f);
            shown.setTranslationY(Ui.dp(this, 14));
            shown.animate().alpha(1f).translationY(0f)
                    .setDuration(240)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    private String catName(String id) {
        for (Tools.Cat c : Tools.CATS) if (c.id.equals(id)) return c.name(this);
        return id;
    }

    private List<Tool> filterList(List<Tool> in) {
        if (query.isEmpty()) return in;
        List<Tool> out = new ArrayList<>();
        for (Tool t : in) {
            if (t.name(this).toLowerCase().contains(query)
                    || t.desc(this).toLowerCase().contains(query)
                    || t.id.contains(query)) out.add(t);
        }
        return out;
    }

    private List<Tool> resolve(List<String> ids) {
        List<Tool> out = new ArrayList<>();
        for (String id : ids) {
            Tool t = Tools.find(id);
            if (t != null) out.add(t);
        }
        return out;
    }

    private void open(Tool t) {
        Store.touch(this, t.id);
        saveScroll();
        Intent i = new Intent(this, ToolActivity.class);
        i.putExtra("id", t.id);
        i.putExtra("fgh_lang", languageCode());
        startActivity(i);
    }

    private String languageCode() {
        int i = LocaleHelper.langIndex(this);
        return i == 2 ? "en" : i == 1 ? "zh-TW" : "zh-CN";
    }

    /** 底栏三个小图标：时钟 / 球阵 / 星。 */
    static class NavIcon extends View {
        private final int kind;
        private boolean active;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Palette p;

        NavIcon(android.content.Context c, int kind) {
            super(c);
            this.kind = kind;
            this.p = Palette.of(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setActive(boolean on) {
            active = on;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) * 0.36f;
            paint.setColor(active ? p.primary : p.textSub);
            paint.setStrokeWidth(Math.max(1.4f, w * 0.075f));
            Path path = new Path();
            if (kind == 0) {
                path.addCircle(cx, cy, r, Path.Direction.CW);
                c.drawPath(path, paint);
                path.reset();
                path.moveTo(cx, cy - r * 0.55f);
                path.lineTo(cx, cy);
                path.lineTo(cx + r * 0.5f, cy + r * 0.18f);
                c.drawPath(path, paint);
            } else if (kind == 1) {
                paint.setStyle(Paint.Style.FILL);
                float d = r * 0.34f;
                for (int i = -1; i <= 1; i++) {
                    for (int j = -1; j <= 1; j++) {
                        c.drawCircle(cx + i * r * 0.72f, cy + j * r * 0.72f, d, paint);
                    }
                }
                paint.setStyle(Paint.Style.STROKE);
            } else {
                path.moveTo(cx, cy - r);
                path.lineTo(cx + r * 0.28f, cy - r * 0.3f);
                path.lineTo(cx + r, cy - r * 0.22f);
                path.lineTo(cx + r * 0.42f, cy + r * 0.26f);
                path.lineTo(cx + r * 0.58f, cy + r);
                path.lineTo(cx, cy + r * 0.58f);
                path.lineTo(cx - r * 0.58f, cy + r);
                path.lineTo(cx - r * 0.42f, cy + r * 0.26f);
                path.lineTo(cx - r, cy - r * 0.22f);
                path.lineTo(cx - r * 0.28f, cy - r * 0.3f);
                path.close();
                c.drawPath(path, paint);
            }
        }
    }
}
