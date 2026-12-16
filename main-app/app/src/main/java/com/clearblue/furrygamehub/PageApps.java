package com.clearblue.furrygamehub;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.IdentityHashMap;

/**
 * 应用库（重做版）。
 *
 * 与旧版区别：
 * 1）首屏不再只有一个「筛选」小按钮，顶部直接给出已审/未审分段、搜索、排序和筛选入口；
 * 2）侧栏不再是右上角拉出的 330dp 窄面板，改成从底部升起的全宽筛选与标签，带页签和标签搜索；
 * 3）列表里的标签是带图案的小标签片，不再是纯文字 # 串；
 * 4）排序支持名称、随机、默认三种，随机使用固定种子，翻页不会乱跳。
 */
public class PageApps extends FrameLayout {

    private final Activity a;
    private final Palette p;
    private final LayoutCfg cfg;
    private final List<DataStore.Software> all = new ArrayList<DataStore.Software>();
    private final List<DataStore.Software> shown = new ArrayList<DataStore.Software>();

    private static String query = "";
    private static String cat = "all";
    private static String audit = "all";
    private static String platform = "all";
    private static String kind = "all";
    private static String rating = "all";
    private static String sort = "new";
    private static final LinkedHashSet<String> selectedTags = new LinkedHashSet<String>();
    private static int scrollPos = 0;
    private static int sheetTab = 1;
    private static final long RANDOM_SEED = 20261121L;

    /** 左侧栏全站搜索跳进来时用：只设关键词并清掉筛选，保证搜到的条目一定出现。 */
    static void setSearch(String q) {
        resetMemory();
        query = q == null ? "" : q;
    }

    static void resetMemory() {
        query = ""; cat = "all"; audit = "all"; platform = "all"; kind = "all";
        rating = "all"; sort = "new"; selectedTags.clear(); sheetTab = 1;
        pageNo = 0; scrollPos = 0;
    }

    private ListView list;
    private SearchEditText searchBox;
    private FrameLayout listBox;
    private EmptyStateView empty;
    private Adapter adapter;
    private TextView countLine;
    private TextView sortBtn;
    private TextView filterBtn;
    private FrameLayout scrim;
    private LinearLayout sheet;
    private ScrollView sheetScroll;
    private LinearLayout sheetContent;
    private LinearLayout tabRow;
    private GlassSegment auditBar;
    private HorizontalScrollView selectedScroll;
    private LinearLayout selectedBar;
    private SearchEditText tagSearch;
    private int sheetHeight;
    private android.view.GestureDetector auditGesture;
    private boolean animateSheetOpen;
    private static final int PAGE_SIZE = 50;
    private static int pageNo = 0;
    private LinearLayout pagerBar;
    private HorizontalScrollView pagerScroller;
    private TextView pagerPrev;
    private TextView pagerNext;
    private TextView pagerTotal;
    private EditText pagerInput;
    private int reviewedCache = -1;
    private final IdentityHashMap<DataStore.Software, String> searchHayCache =
            new IdentityHashMap<DataStore.Software, String>();
    /** 应用卡片的健康点按 URL 缓存，避免每次 bind 都去 SQLite 查一遍。 */
    private final java.util.HashMap<String, String> healthCache = new java.util.HashMap<String, String>();
    /** 标签数量在本次页面生命周期内不变，缓存后避免每开一次筛选面板就全表重扫 18k 条。 */
    private final java.util.HashMap<String, Integer> tagCountCache =
            new java.util.HashMap<String, Integer>();
    private Runnable pendingFilter;

    public PageApps(Activity a, Palette p, LayoutCfg cfg, Pages.Host host) {
        super(a);
        this.a = a;
        this.p = p;
        this.cfg = cfg;
        DataStore store = DataStore.get(a);
        all.addAll(store.software);
        all.addAll(store.pending);

        boolean glass = GlassStyle.on(a);
        boolean spring = SpringStyle.on(a);
        LinearLayout root = Ui.col(a);
        /* 横屏侧栏模式没有底部 Dock，不再把 104dp 底部留给导航；列表直接从屏幕下沿开始。 */
        int bottomPad = glass ? (cfg.rail ? 16 : 104) : 0;
        root.setPadding(Ui.dp(a, glass ? 18 : spring ? Math.max(16, cfg.pad * 0.86f) : cfg.pad)
                        + (cfg.rail ? 0 : SystemBars.left()),
                Ui.dp(a, glass ? 14 : spring ? 8 : cfg.pad * 0.8f) + SystemBars.top(),
                Ui.dp(a, glass ? 18 : spring ? 16 : cfg.pad) + (cfg.rail ? 0 : SystemBars.right()),
                Ui.dp(a, bottomPad));

        /* 横屏应用页单独走左右分栏：左边是页头/筛选/搜索，右边是列表。
           不再把所有控件和整张列表压在同一条纵向轴上。 */
        boolean split = cfg.landscape;
        LinearLayout page = root;
        if (split) page = Ui.col(a);

        // 页头：标题 + 总数 + 已审/未审分段。玻璃用 iOS 大标题，薄荷保留原来的紧凑行。
        if (spring) {
            LinearLayout head = Ui.col(a);
            head.setPadding(0, 0, 0, Ui.dp(a, 8));
            TextView title = Ui.tv(a, a.getString(R.string.apps_title), split ? 25 : 28,
                    SpringStyle.ink(a), true);
            title.setTypeface(SpringStyle.typeface(a, true));
            title.setLetterSpacing(0.08f);
            head.addView(title);
            countLine = Ui.tv(a, "", 11, SpringStyle.subInk(a));
            countLine.setTypeface(SpringStyle.typeface(a, false));
            countLine.setPadding(0, Ui.dp(a, 6), 0, 0);
            head.addView(countLine);
            page.addView(head);
            View rule = new View(a);
            rule.setBackgroundColor(SpringStyle.goldSoft(a));
            page.addView(rule, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
            page.addView(Ui.spacer(a, 8));
        } else if (glass) {
            TextView eyebrow = Ui.tv(a, "FURRY GAME HUB", 10.5f, p.primary, true);
            eyebrow.setLetterSpacing(0.14f);
            page.addView(eyebrow);
            TextView title = Ui.tv(a, a.getString(R.string.apps_title), split ? 25 : 31, p.text, true);
            title.setLetterSpacing(-0.035f);
            title.setPadding(0, Ui.dp(a, 7), 0, 0);
            page.addView(title);
            countLine = Ui.tv(a, "", 13.5f, p.text, true);
            countLine.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, split ? 9 : 14));
            GlassPages.legible(a, p, countLine);
            page.addView(countLine);
        } else {
            LinearLayout head = Ui.row(a);
            LinearLayout titleBox = Ui.col(a);
            titleBox.addView(Ui.tv(a, a.getString(R.string.apps_title), 23, p.text, true));
            countLine = Ui.tv(a, "", 12.5f, p.textSub);
            titleBox.addView(countLine);
            head.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            page.addView(head);
            page.addView(Ui.spacer(a, 10));
        }
        auditBar = auditSegment();
        /* 顶栏最右一栏：收藏总页入口。分段控件让位，胶囊固定宽度不挤压文字。 */
        LinearLayout auditRow = Ui.row(a);
        auditRow.setGravity(Gravity.CENTER_VERTICAL);
        auditBar.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f));
        auditRow.addView(auditBar);
        TextView favChip = FavSheet.chip(a, p);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 42));
        flp.leftMargin = Ui.dp(a, 8);
        auditRow.addView(favChip, flp);
        page.addView(auditRow);
        LinearLayout healthLine = Ui.row(a);
        healthLine.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(a, 7);
        healthLine.addView(LinkHealth.badge(a, p), hlp);
        page.addView(healthLine);
        /* 翻页条放在「全部 / 已审 / 未审」下面，不再沉到列表底部；高度固定 44dp，
           横屏左栏变窄时改为紧凑文案，并允许横向滚动，避免文字被压坏。 */
        buildPager(page);

        // 分类免责：不假装 100% 准确，发现错误给用户一个出口。
        TextView caveat = Ui.tv(a, L10n.tr(a,
                "分类与分级可能有误，仅供参考；如发现错误，可在「反馈」中提交。",
                "分類與分級可能有誤，僅供參考；如發現錯誤，可在「回饋」中提交。",
                "Categories and ratings may be inaccurate and are for reference only. If you find an error, please report it."),
                11.5f, p.textSub);
        if (glass) {
            caveat.setPadding(Ui.dp(a, 11), Ui.dp(a, 8), Ui.dp(a, 11), Ui.dp(a, 8));
            caveat.setBackground(GlassStyle.row(a, p.primary));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(a, 7);
            page.addView(caveat, clp);
        } else {
            caveat.setPadding(0, Ui.dp(a, spring ? 6 : 7), 0, 0);
            caveat.setAlpha(0.9f);
            if (spring) caveat.setTypeface(SpringStyle.typeface(a, false));
            page.addView(caveat);
        }

        // 工具条：搜索 + 排序 + 筛选。三者同一行，搜索占满剩余宽度。
        LinearLayout tools = Ui.row(a);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        SearchEditText search = new SearchEditText(a);
        searchBox = search;
        search.setSingleLine(true);
        search.setHint(L10n.tr(a, "搜索应用名称", "搜尋應用名稱", "Search app name"));
        search.setTextSize(13.5f);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        if (spring) {
            search.setBackground(SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 0));
            search.setTypeface(SpringStyle.typeface(a, false));
        } else {
            search.setBackground(glass ? GlassStyle.row(a, p.primary)
                    : Ui.bgStroke(a, p.surfaceAlt, 9, p.divider, 1));
        }
        search.setPadding(Ui.dp(a, 13), Ui.dp(a, 9), Ui.dp(a, 10), Ui.dp(a, 9));
        tools.addView(search, new LinearLayout.LayoutParams(0, Ui.dp(a, 44), 1f));
        SearchBox.fix(a, search);
        if (query.length() > 0) { search.setText(query); search.setSelection(query.length()); }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                query = s == null ? "" : s.toString();
                scheduleFilter();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        tools.addView(Ui.hspacer(a, 8));
        sortBtn = squareButton(L10n.tr(a, "名称", "名稱", "Name"));
        sortBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sort = "name".equals(sort) ? "random"
                        : ("random".equals(sort) ? "default"
                        : ("default".equals(sort) ? "new" : "name"));
                applyFilter();
            }
        });
        tools.addView(sortBtn);

        tools.addView(Ui.hspacer(a, 8));
        filterBtn = squareButton(L10n.tr(a, "标签", "標籤", "Tags"));
        filterBtn.setTextColor(p.primary);
        filterBtn.setBackground(spring ? SpringStyle.fill(a, SpringStyle.accent(a), 0)
                : glass ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 8, p.divider, 1));
        if (spring) filterBtn.setTextColor(SpringStyle.onAccent(a));
        filterBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSheet(); }
        });
        tools.addView(filterBtn);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(a, 10);
        page.addView(tools, tp);

        buildSelectedBar(page);
        if (split) {
            LinearLayout content = Ui.row(a);
            content.setClipChildren(false);
            int sideW = Math.min(Ui.dp(a, 320),
                    Math.round(getResources().getDisplayMetrics().widthPixels * 0.38f));
            page.setPadding(page.getPaddingLeft(), page.getPaddingTop(), Ui.dp(a, 14), 0);
            content.addView(page, new LinearLayout.LayoutParams(sideW, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout listPage = Ui.col(a);
            content.addView(listPage, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            root.addView(content, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            buildListArea(listPage);
        } else {
            buildListArea(root);
        }
        addView(root, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildSheet();
        applyFilter();
    }

    private TextView squareButton(CharSequence text) {
        TextView t = Ui.tv(a, text, 12.5f, p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Ui.dp(a, 54));
        t.setPadding(Ui.dp(a, 11), Ui.dp(a, 9), Ui.dp(a, 11), Ui.dp(a, 9));
        if (SpringStyle.on(a)) {
            t.setBackground(SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 0));
            t.setTypeface(SpringStyle.typeface(a, true));
            t.setTextColor(SpringStyle.ink(a));
        } else {
            t.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                    : Ui.bgStroke(a, p.surfaceAlt, 8, p.divider, 1));
        }
        t.setClickable(true);
        return t;
    }

    /** 已审/未审分段控件：长按可拖，点击时选中胶囊先滑过去再切换内容。 */
    private GlassSegment auditSegment() {
        GlassSegment seg = new GlassSegment(a, p);
        seg.setOnSelect(new GlassSegment.OnSelect() {
            @Override public void onSelect(String key) {
                audit = key;
                applyFilter();
                animateListRefresh();
            }
        });
        seg.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 42)));
        seg.setItems(auditKeys(), auditLabels(), auditCounts(), audit);
        return seg;
    }

    private String[] auditKeys() { return new String[] {"all", "reviewed", "pending"}; }
    private String[] auditLabels() {
        return new String[] {
                L10n.tr(a, "全部应用", "全部應用", "All apps"),
                L10n.tr(a, "已审", "已審", "Reviewed"),
                L10n.tr(a, "未审", "未審", "Unreviewed")};
    }
    private String[] auditCounts() {
        return new String[] {String.valueOf(all.size()), String.valueOf(countAudit(true)),
                String.valueOf(countAudit(false))};
    }

    private View auditCell(CharSequence label, final String key, int n) {
        boolean on = key.equals(audit);
        LinearLayout cell = Ui.col(a);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(0, Ui.dp(a, 5), 0, 0);
        TextView t = Ui.tv(a, label, 13, on ? p.text : p.textSub, on);
        t.setGravity(Gravity.CENTER);
        TextView c = Ui.tv(a, String.valueOf(n), 10.5f, on ? p.textSub : p.textSub);
        c.setGravity(Gravity.CENTER);
        c.setAlpha(on ? 0.9f : 0.7f);
        cell.addView(t); cell.addView(c);
        if (GlassStyle.on(a)) {
            if (on) cell.setBackground(GlassStyle.selection(a, 18));
            cell.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 3));
        } else {
            View line = new View(a);
            line.setBackground(Ui.bg(a, on ? p.primary : Color.TRANSPARENT, 1));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 2));
            lineLp.topMargin = Ui.dp(a, 6);
            cell.addView(line, lineLp);
        }
        if (GlassStyle.on(a)) Ui.glassPress(a, cell);
        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                audit = key; applyFilter(); rebuildAuditSegments();
                animateListRefresh();
            }
        });
        cell.setTag("audit-cell");
        return cell;
    }

    private void rebuildAuditSegments() {
        if (auditBar == null) return;
        auditBar.setItems(auditKeys(), auditLabels(), auditCounts(), audit);
    }

    /** 首屏快捷入口：不是完整筛选器，只放最常用的四类，点一下就能看。 */
    private HorizontalScrollView quickRow() {
        LinearLayout row = Ui.row(a);
        row.setPadding(0, Ui.dp(a, 9), 0, 0);
        addQuick(row, L10n.tr(a, "全部", "全部", "All"), "all", "rating");
        addQuick(row, "Furry", "furry", "kind");
        addQuick(row, L10n.tr(a, "全年龄", "全年齡", "All ages"), "all-ages", "rating");
        addQuick(row, L10n.tr(a, "含成人内容", "含成人內容", "Adult content"), "adult-contains", "rating");
        addQuick(row, "Steam", "source-steam", "tag");
        addQuick(row, "Android", "platform-android", "platform");
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(a, 2);
        hs.setLayoutParams(lp);
        return hs;
    }

    private void addQuick(LinearLayout row, CharSequence label, final String key, final String group) {
        boolean on;
        if ("kind".equals(group)) on = key.equals(kind);
        else if ("rating".equals(group)) on = key.equals(rating);
        else if ("platform".equals(group)) on = key.equals(platform);
        else on = selectedTags.contains(key);
        LinearLayout c = Pages.tagChip(a, p, key, label, -1, on, true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("kind".equals(group)) kind = key.equals(kind) ? "all" : key;
                else if ("rating".equals(group)) rating = key.equals(rating) ? "all" : key;
                else if ("platform".equals(group)) platform = key.equals(platform) ? "all" : key;
                else {
                    if (selectedTags.contains(key)) selectedTags.remove(key); else selectedTags.add(key);
                }
                applyFilter(); refreshSheetCounts();
                animateListRefresh();
            }
        });
        row.addView(c);
        row.addView(Ui.hspacer(a, 8));
    }

    /** 初始不显示任何已选标签；只有用户手动选过，才出现这一行，并可逐个移除。 */
    private void buildSelectedBar(LinearLayout root) {
        selectedBar = Ui.row(a);
        selectedScroll = new HorizontalScrollView(a);
        selectedScroll.setHorizontalScrollBarEnabled(false);
        selectedScroll.setVisibility(View.GONE);
        selectedScroll.addView(selectedBar);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(a, 6);
        root.addView(selectedScroll, lp);
    }

    private void refreshSelectedBar() {
        if (selectedBar == null || selectedScroll == null) return;
        selectedBar.removeAllViews();
        boolean any = !"all".equals(audit) || !"all".equals(kind) || !"all".equals(rating)
                || !"all".equals(platform) || !"all".equals(cat) || !selectedTags.isEmpty();
        selectedScroll.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) return;

        if (!"all".equals(audit)) addSelectedChip(audit, Pages.tagLabel(a, "reviewed".equals(audit) ? "audit-reviewed" : "audit-pending"), "audit");
        if (!"all".equals(kind)) addSelectedChip(kind, Pages.tagLabel(a, kind), "kind");
        if (!"all".equals(rating)) addSelectedChip(rating, Pages.tagLabel(a, rating), "rating");
        if (!"all".equals(platform)) addSelectedChip(platform, Pages.tagLabel(a, platform), "platform");
        if (!"all".equals(cat)) addSelectedChip(cat, Pages.catLabel(a, cat), "cat");
        for (String t : new java.util.ArrayList<String>(selectedTags)) addSelectedChip(t, Pages.tagLabel(a, t), "tag");

        TextView clear = Ui.tv(a, L10n.tr(a, "清除", "清除", "Clear"), 12, p.textSub, true);
        clear.setPadding(Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6));
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                audit = "all"; kind = "all"; rating = "all"; platform = "all"; cat = "all";
                selectedTags.clear();
                applyFilter(); rebuildAuditSegments();
            }
        });
        selectedBar.addView(clear);
    }

    private void addSelectedChip(final String key, CharSequence label, final String group) {
        LinearLayout chip = Pages.tagChip(a, p, key, label, -1, true, true);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("audit".equals(group)) audit = "all";
                else if ("kind".equals(group)) kind = "all";
                else if ("rating".equals(group)) rating = "all";
                else if ("platform".equals(group)) platform = "all";
                else if ("cat".equals(group)) cat = "all";
                else selectedTags.remove(key);
                applyFilter(); rebuildAuditSegments();
            }
        });
        selectedBar.addView(chip);
        selectedBar.addView(Ui.hspacer(a, 6));
    }

    private void buildListArea(LinearLayout root) {
        list = new ListView(a);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setBackgroundColor(Color.TRANSPARENT);
        list.setVerticalScrollBarEnabled(false);
        list.setItemsCanFocus(false);
        if (GlassStyle.on(a)) list.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        else list.setSelector(Ui.pressRipple(a, p, 14));
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setSelection(0);
        auditGesture = new android.view.GestureDetector(a, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2,
                                             float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > Ui.dp(a, 64)
                        && Math.abs(vx) > Math.abs(vy)) {
                    switchAudit(dx < 0 ? 1 : -1);
                    return true;
                }
                return false;
            }
        });
        list.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent event) {
                if (auditGesture != null) auditGesture.onTouchEvent(event);
                return false;
            }
        });
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int st) {}
            @Override public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                scrollPos = pageNo * PAGE_SIZE + first;
                Fx.revealListNow(list);
            }
        });
        list.post(new Runnable() {
            @Override public void run() { Fx.revealListNow(list); }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int pos, long id) {
                int real = pageNo * PAGE_SIZE + pos;
                if (shown.isEmpty() || pos < 0 || real >= shown.size()) return;
                DataStore.Software s = shown.get(real);
                DetailActivity.open(a, DetailActivity.TYPE_APP, all.indexOf(s), s.name);
            }
        });

        listBox = new FrameLayout(a);
        LinePullRefresh refresh = new LinePullRefresh(a, p, list);
        listBox.addView(refresh, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        empty = new EmptyStateView(a, p);
        empty.setVisibility(View.GONE);
        listBox.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = Ui.dp(a, 4);
        root.addView(listBox, lp);
    }

    /** 顶部翻页条：每页只装 50 行，手动输入页码也能直接跳。 */
    private void buildPager(LinearLayout root) {
        boolean compact = cfg.landscape;
        pagerBar = Ui.row(a);
        pagerBar.setGravity(Gravity.CENTER);
        pagerBar.setPadding(0, 0, 0, 0);

        pagerPrev = pagerButton(compact ? "‹" : L10n.tr(a, "上一页", "上一頁", "Prev"));
        pagerPrev.setContentDescription(L10n.tr(a, "上一页", "上一頁", "Previous page"));
        pagerPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goPage(pageNo - 1, true); }
        });
        pagerBar.addView(pagerPrev);

        pagerInput = new EditText(a);
        pagerInput.setSingleLine(true);
        pagerInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        pagerInput.setGravity(Gravity.CENTER);
        pagerInput.setTextSize(13);
        pagerInput.setTextColor(p.text);
        pagerInput.setHintTextColor(p.textSub);
        pagerInput.setSelectAllOnFocus(true);
        pagerInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        pagerInput.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 7, p.divider, 1));
        pagerInput.setPadding(Ui.dp(a, 3), 0, Ui.dp(a, 3), 0);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                Ui.dp(a, compact ? 44 : 52), Ui.dp(a, 34));
        ip.leftMargin = Ui.dp(a, compact ? 4 : 6); ip.rightMargin = Ui.dp(a, 4);
        pagerBar.addView(pagerInput, ip);
        pagerInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    jumpToPage(); return true;
                }
                return false;
            }
        });

        pagerTotal = Ui.tv(a, "", 12, p.textSub, false);
        pagerTotal.setGravity(Gravity.CENTER);
        pagerTotal.setSingleLine(true);
        pagerBar.addView(pagerTotal, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34)));

        pagerNext = pagerButton(compact ? "›" : L10n.tr(a, "下一页", "下一頁", "Next"));
        pagerNext.setContentDescription(L10n.tr(a, "下一页", "下一頁", "Next page"));
        pagerNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goPage(pageNo + 1, true); }
        });
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34));
        np.leftMargin = Ui.dp(a, compact ? 4 : 6);
        pagerBar.addView(pagerNext, np);

        TextView jump = pagerButton(compact ? "跳" : L10n.tr(a, "跳转", "跳轉", "Go"));
        jump.setContentDescription(L10n.tr(a, "跳到输入的页码", "跳到輸入的頁碼", "Go to page"));
        jump.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { jumpToPage(); }
        });
        LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34));
        jp.leftMargin = Ui.dp(a, compact ? 4 : 6);
        pagerBar.addView(jump, jp);

        pagerScroller = new HorizontalScrollView(a);
        pagerScroller.setHorizontalScrollBarEnabled(false);
        pagerScroller.setFillViewport(true);
        pagerScroller.setOverScrollMode(View.OVER_SCROLL_NEVER);
        pagerScroller.addView(pagerBar, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34)));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 44));
        sp.topMargin = Ui.dp(a, 3);
        sp.bottomMargin = Ui.dp(a, 1);
        root.addView(pagerScroller, sp);
    }

    private TextView pagerButton(CharSequence text) {
        TextView t = Ui.tv(a, text, 12.5f, p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(Ui.dp(a, cfg.landscape ? 8 : 10), 0, Ui.dp(a, cfg.landscape ? 8 : 10), 0);
        t.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 7, p.divider, 1));
        t.setClickable(true);
        return t;
    }

    private int pageCount() {
        return Math.max(1, (shown.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private void syncPager() {
        if (pagerBar == null) return;
        int pagerVisibility = shown.isEmpty() ? View.GONE : View.VISIBLE;
        if (pagerScroller != null) pagerScroller.setVisibility(pagerVisibility);
        pagerBar.setVisibility(pagerVisibility);
        int total = pageCount();
        if (pageNo >= total) pageNo = total - 1;
        if (pageNo < 0) pageNo = 0;
        pagerPrev.setEnabled(pageNo > 0);
        pagerPrev.setAlpha(pageNo > 0 ? 1f : 0.35f);
        pagerNext.setEnabled(pageNo + 1 < total);
        pagerNext.setAlpha(pageNo + 1 < total ? 1f : 0.35f);
        pagerTotal.setText(cfg.landscape
                ? " / " + total
                : " / " + total + L10n.tr(a, " 页", " 頁", " p"));
        if (pagerInput != null) {
            pagerInput.setText(String.valueOf(pageNo + 1));
            pagerInput.setSelection(pagerInput.length());
        }
        if (list != null && list.getVisibility() == View.VISIBLE && !shown.isEmpty()) {
            list.setContentDescription(L10n.tr(a,
                    "第 " + (pageNo + 1) + " 页，共 " + total + " 页",
                    "第 " + (pageNo + 1) + " 頁，共 " + total + " 頁",
                    "Page " + (pageNo + 1) + " of " + total));
        }
    }

    private void jumpToPage() {
        if (pagerInput == null) return;
        String raw = pagerInput.getText().toString().trim();
        if (raw.length() == 0) { syncPager(); return; }
        int n;
        try { n = Integer.parseInt(raw); } catch (Exception e) { syncPager(); return; }
        goPage(n - 1, true);
        pagerInput.clearFocus();
        InputMethodManager imm = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(pagerInput.getWindowToken(), 0);
    }

    /** 翻页不是瞬间换数据：旧页先向左/右淡出，新页从反方向滑回。 */
    private void goPage(int target, boolean animate) {
        if (shown.isEmpty()) return;
        int total = pageCount();
        target = Math.max(0, Math.min(total - 1, target));
        if (target == pageNo) { syncPager(); return; }
        final int dir = target > pageNo ? 1 : -1;
        pageNo = target;
        scrollPos = target * PAGE_SIZE;
        if (list == null || !animate) {
            if (adapter != null) adapter.notifyDataSetChanged();
            if (list != null) list.setSelection(0);
            syncPager();
            return;
        }
        list.animate().cancel();
        final float out = Ui.dp(a, 26) * dir;
        list.animate().alpha(0f).translationX(-out).setDuration(130)
                .setInterpolator(Fx.ease(getContext()))
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (adapter != null) adapter.notifyDataSetChanged();
                        list.setSelection(0);
                        list.setTranslationX(out);
                        list.setAlpha(0f);
                        list.animate().alpha(1f).translationX(0f).setDuration(220)
                                .setInterpolator(Fx.ease(getContext())).start();
                        syncPager();
                    }
                }).start();
    }

    // ---------------- 底部筛选与标签 ----------------

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (GlassStyle.on(getContext())) GlassBlur.clearBehind(this);
    }

    private void buildSheet() {
        scrim = new FrameLayout(a);
        scrim.setBackgroundColor(GlassStyle.on(a) ? (p.dark ? 0x66000000 : 0x400A241E) : p.scrim);
        scrim.setVisibility(View.GONE);
        scrim.setClickable(true);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSheet(); }
        });
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int reserve = Ui.dp(a, cfg.rail ? 10 : 84);
        int availH = getResources().getDisplayMetrics().heightPixels
                - SystemBars.top() - SystemBars.bottom() - reserve - Ui.dp(a, 8);
        int h = Math.min(getResources().getDisplayMetrics().heightPixels * 82 / 100, Ui.dp(a, 680));
        h = Math.max(Ui.dp(a, 320), Math.min(h, Math.max(Ui.dp(a, 320), availH)));
        sheetHeight = h;
        boolean glass = GlassStyle.on(a);
        sheet = Ui.col(a);
        sheet.setBackground(glass ? GlassStyle.panel(a, 30) : Ui.bg(a, p.surface, 14));
        sheet.setPadding(Ui.dp(a, glass ? 20 : 16), Ui.dp(a, glass ? 10 : 8),
                Ui.dp(a, glass ? 20 : 16), Ui.dp(a, glass ? 16 : 12));
        sheet.setTranslationY(h);
        sheet.setVisibility(View.GONE);

        LinearLayout grab = Ui.row(a);
        grab.setGravity(Gravity.CENTER);
        View handle = new View(a);
        handle.setBackground(Ui.bg(a, p.textSub, 3));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 5));
        grab.addView(handle, hp);
        sheet.addView(grab);

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(a, L10n.tr(a, "筛选与标签", "篩選與標籤", "Filters & tags"), 20, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.tv(a, "✕", 18, p.textSub, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(Ui.dp(a, 8), Ui.dp(a, 3), Ui.dp(a, 8), Ui.dp(a, 3));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSheet(); }
        });
        head.addView(close);
        sheet.addView(head);

        tagSearch = new SearchEditText(a);
        tagSearch.setSingleLine(true);
        tagSearch.setHint(L10n.tr(a, "在本页签内搜索标签", "在本頁籤內搜尋標籤", "Search tags in this tab"));
        tagSearch.setTextSize(13);
        tagSearch.setTextColor(p.text);
        tagSearch.setHintTextColor(p.textSub);
        tagSearch.setBackground(glass ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 8, p.divider, 1));
        tagSearch.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 40));
        sp.topMargin = Ui.dp(a, 8);
        sheet.addView(tagSearch, sp);
        SearchBox.fix(a, tagSearch);
        tagSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { fillSheet(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        tabRow = Ui.row(a);
        tabRow.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 4));
        sheet.addView(tabRow);
        buildTabs();

        sheetScroll = new ScrollView(a);
        sheetScroll.setFillViewport(false);
        sheetScroll.setVerticalScrollBarEnabled(false);
        sheetContent = Ui.col(a);
        sheetContent.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 10));
        sheetScroll.addView(sheetContent, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheet.addView(sheetScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout foot = Ui.row(a);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        TextView clear = Ui.tv(a, L10n.tr(a, "全部清除", "全部清除", "Reset all"), 13, p.textSub, true);
        clear.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        clear.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10));
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                audit = "all"; platform = "all"; cat = "all"; kind = "all"; rating = "all";
                selectedTags.clear(); tagSearch.setText("");
                applyFilter(); rebuildAuditSegments(); fillSheet();
                animateListRefresh();
            }
        });
        foot.addView(clear, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView done = Ui.tv(a, L10n.tr(a, "完成", "完成", "Done"), 14, p.text, true);
        done.setId(android.R.id.button1);
        done.setGravity(Gravity.CENTER);
        done.setMinWidth(Ui.dp(a, 96));
        done.setPadding(Ui.dp(a, 20), Ui.dp(a, 11), Ui.dp(a, 20), Ui.dp(a, 11));
        done.setBackground(glass ? GlassStyle.button(a, p.primary, true) : Ui.bg(a, p.primary, 8));
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSheet(); }
        });
        foot.addView(done);
        sheet.addView(foot);

        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h);
        lp.gravity = Gravity.BOTTOM;
        /* 竖屏底部 Dock 浮在页面上，筛选抽屉必须整体抬到 Dock 上方；
           横屏侧栏模式没有 Dock，只让出系统手势条。 */
        lp.bottomMargin = SystemBars.bottom() + Ui.dp(a, cfg.rail ? 10 : 84);
        addView(sheet, lp);
        fillSheet();
    }

    private void buildTabs() {
        tabRow.removeAllViews();
        tab(tabRow, L10n.tr(a, "分类", "分類", "Category"), 0);
        tab(tabRow, L10n.tr(a, "分级", "分級", "Rating"), 1);
        tab(tabRow, L10n.tr(a, "平台", "平台", "Platform"), 2);
        tab(tabRow, L10n.tr(a, "标签", "標籤", "Tags"), 3);
        tab(tabRow, L10n.tr(a, "来源", "來源", "Source"), 4);
    }

    private void tab(LinearLayout row, CharSequence label, final int idx) {
        boolean on = idx == sheetTab;
        LinearLayout cell = Ui.col(a);
        cell.setPadding(Ui.dp(a, 0), 0, Ui.dp(a, 0), 0);
        TextView t = Ui.tv(a, label, 13, on ? p.text : p.textSub, on);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 6));
        cell.addView(t);
        if (GlassStyle.on(a)) {
            cell.setBackground(on ? GlassStyle.selection(a, 16) : GlassStyle.row(a, p.primary));
            cell.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
        } else {
            View line = new View(a);
            line.setBackground(Ui.bg(a, on ? p.primary : Color.TRANSPARENT, 1));
            cell.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 2)));
        }
        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sheetTab = idx; if (tagSearch != null) tagSearch.setText(""); buildTabs(); fillSheet();
            }
        });
        row.addView(cell, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(Ui.hspacer(a, 12));
    }

    private void openSheet() {
        if (sheet == null) return;
        if (GlassStyle.on(getContext())) {
            GlassBlur.clearBehind(this);
            GlassBlur.blurBehind(this, scrim, sheet);
            GlassPageCapture.request(this);
        }
        animateSheetOpen = true;
        fillSheet();
        animateSheetOpen = false;
        sheet.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        sheet.setTranslationY(sheetHeight);
        boolean glass = GlassStyle.on(getContext());
        sheet.setScaleX(glass ? 0.985f : 1f);
        sheet.setScaleY(glass ? 0.985f : 1f);
        sheet.animate().translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(glass ? 460 : 200)
                .setInterpolator(Fx.ease(getContext()))
                .start();
        scrim.animate().alpha(1f).setDuration(glass ? 360 : 260).start();
    }

    private void closeSheet() {
        if (sheet == null || sheet.getVisibility() != View.VISIBLE) return;
        boolean glass = GlassStyle.on(getContext());
        /* 立刻清模糊，而不是等动画结束；动画被打断时也不会把模糊永久留在页面。 */
        if (glass) GlassBlur.clearBehind(this);
        sheet.animate().translationY(sheetHeight).setDuration(glass ? 280 : 180)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        sheet.setVisibility(View.GONE);
                        if (GlassStyle.on(getContext())) GlassBlur.clearBehind(PageApps.this);
                    }
                }).start();
        scrim.animate().alpha(0f).setDuration(glass ? 300 : 220).withEndAction(new Runnable() {
            @Override public void run() { scrim.setVisibility(View.GONE); }
        }).start();
    }

    private void fillSheet() {
        if (sheetContent == null) return;
        int oldY = sheetScroll == null ? 0 : sheetScroll.getScrollY();
        sheetContent.removeAllViews();
        String q = tagSearch == null || tagSearch.getText() == null ? ""
                : tagSearch.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);

        // 顶部固定显示当前结果与已选数量，让用户随时知道自己在筛什么。
        LinearLayout summary = Ui.row(a);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        summary.setPadding(Ui.dp(a, 12), Ui.dp(a, 9), Ui.dp(a, 12), Ui.dp(a, 9));
        summary.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 8, p.divider, 1));
        summary.addView(Ui.tv(a, L10n.tr(a, "当前 ", "目前 ", "Current ") + shown.size()
                + L10n.tr(a, " 款", " 款", " apps"), 12.5f, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView reset = Ui.tv(a, L10n.tr(a, "重置", "重設", "Reset"), 12, p.primary, true);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                audit = "all"; platform = "all"; cat = "all"; kind = "all"; rating = "all";
                selectedTags.clear(); applyFilter(); rebuildAuditSegments(); fillSheet();
            }
        });
        summary.addView(reset);
        sheetContent.addView(summary);
        TextView caveat = Ui.tv(a, L10n.tr(a,
                "标签与分级可能有误，仅供参考。",
                "標籤與分級可能有誤，僅供參考。",
                "Tags and ratings may be inaccurate; for reference only."), 11, p.textSub);
        caveat.setPadding(Ui.dp(a, 3), Ui.dp(a, 5), 0, 0);
        sheetContent.addView(caveat);

        // 审核状态在每个页签都保留，避免切页签后失去一级标签上下文。
        section(L10n.tr(a, "一级标签 · 审核", "一級標籤 · 審核", "Level 1 · Audit"));
        LinearLayout row = Ui.row(a);
        addSheetFilter(row, "all", L10n.tr(a, "全部", "全部", "All"), all.size(), "audit");
        addSheetFilter(row, "reviewed", Pages.tagLabel(a, "audit-reviewed"), countAudit(true), "audit");
        addSheetFilter(row, "pending", Pages.tagLabel(a, "audit-pending"), countAudit(false), "audit");
        sheetContent.addView(hscroll(row));

        if (sheetTab == 0) {
            section(L10n.tr(a, "二级标签 · 题材", "二級標籤 · 題材", "Level 2 · Theme"));
            row = Ui.row(a);
            addSheetFilter(row, "all", L10n.tr(a, "全部", "全部", "All"), all.size(), "kind");
            addSheetFilter(row, "furry", "Furry", countTag("furry"), "kind");
            addSheetFilter(row, "nonfurry", L10n.tr(a, "其他题材", "其他題材", "Other theme"), countTag("nonfurry"), "kind");
            sheetContent.addView(hscroll(row));

            section(L10n.tr(a, "二级标签 · 分类", "二級標籤 · 分類", "Level 2 · Category"));
            row = Ui.row(a);
            addSheetFilter(row, "all", L10n.tr(a, "全部", "全部", "All"), all.size(), "cat");
            LinkedHashMap<String, String> cats = new LinkedHashMap<String, String>();
            for (DataStore.Software s : all) cats.put(Pages.catKey(s.category), Pages.catLabel(a, s.category).toString());
            for (String k : cats.keySet()) addSheetFilter(row, k, cats.get(k), countCat(k), "cat");
            sheetContent.addView(hscroll(row));

        } else if (sheetTab == 1) {
            section(L10n.tr(a, "三级标签 · 成人分级", "三級標籤 · 成人分級", "Level 3 · Adult rating"));
            row = Ui.row(a);
            addSheetFilter(row, "all", L10n.tr(a, "全部分级", "全部分級", "All ratings"), all.size(), "rating");
            for (String k : new String[]{"all-ages", "adult", "adult-contains", "adult-optional",
                    "adult-low", "adult-unknown"}) {
                addSheetFilter(row, k, Pages.tagLabel(a, k), countTag(k), "rating");
            }
            sheetContent.addView(hscroll(row));
            TextView note = Ui.tv(a, L10n.tr(a,
                    "说明：成人向 18+ 指明确以成人性内容为核心；含成人内容指有裸露/性描写但不是核心；"
                            + "成人内容可选指可开关；低概率触发指只有个别场景；待核指资料不足。",
                    "說明：成人向 18+ 指明確以成人性內容為核心；含成人內容指有裸露/性描寫但不是核心；"
                            + "成人內容可選指可開關；低機率觸發指只有個別場景；待核指資料不足。",
                    "Adult 18+ means explicit adult content is central; Contains adult means nudity/sex scenes but not the core; "
                            + "Optional means it can be toggled; Low-probability means only isolated scenes; Pending means insufficient evidence."),
                    11.5f, p.textSub);
            note.setPadding(0, Ui.dp(a, 10), 0, 0);
            sheetContent.addView(note);
        } else if (sheetTab == 2) {
            section(L10n.tr(a, "三级标签 · 平台", "三級標籤 · 平台", "Level 3 · Platform"));
            row = Ui.row(a);
            addSheetFilter(row, "all", L10n.tr(a, "全部", "全部", "All"), all.size(), "platform");
            for (String k : new String[]{"platform-android", "platform-ios", "platform-windows",
                    "platform-macos", "platform-linux", "platform-harmony", "platform-web", "platform-other"}) {
                if (countTag(k) > 0) addSheetFilter(row, k, Pages.tagLabel(a, k), countTag(k), "platform");
            }
            sheetContent.addView(hscroll(row));
            TextView note = Ui.tv(a, L10n.tr(a,
                    "同一应用同时支持 Android 与 iOS 时，两个平台标签都会保留，不做二选一。",
                    "同一應用同時支援 Android 與 iOS 時，兩個平台標籤都會保留，不做二選一。",
                    "When an app supports both Android and iOS, both platform tags are kept."), 11.5f, p.textSub);
            note.setPadding(0, Ui.dp(a, 10), 0, 0);
            sheetContent.addView(note);
        } else if (sheetTab == 3) {
            addTagGroup("species-", L10n.tr(a, "三级标签 · 物种", "三級標籤 · 物種", "Level 3 · Species"), q);
            addTagGroup("tone-", L10n.tr(a, "三级标签 · 题材与语气", "三級標籤 · 題材與語氣", "Level 3 · Tone"), q);
            addTagGroup("content-", L10n.tr(a, "三级标签 · 内容形态", "三級標籤 · 內容形態", "Level 3 · Content type"), q);
            addTagGroup("feature-", L10n.tr(a, "三级标签 · 功能", "三級標籤 · 功能", "Level 3 · Features"), q);
            addTagGroup("style-", L10n.tr(a, "三级标签 · 画风", "三級標籤 · 畫風", "Level 3 · Style"), q);
            addTagGroup("theme-", L10n.tr(a, "三级标签 · 题材", "三級標籤 · 題材", "Level 3 · Theme"), q);
            addTagGroup("type-", L10n.tr(a, "三级标签 · 类型", "三級標籤 · 類型", "Level 3 · Type"), q);
            addTagGroup("engine-", L10n.tr(a, "三级标签 · 引擎", "三級標籤 · 引擎", "Level 3 · Engine"), q);
            addFixedTagGroup(L10n.tr(a, "二级标签 · 玩法", "二級標籤 · 玩法", "Level 2 · Genre"),
                    new String[]{"action", "rpg", "puzzle", "vn", "sim", "romance", "horror",
                            "sandbox", "music", "multiplayer", "platformer", "strategy", "adventure", "casual"}, q);
            addFixedTagGroup(L10n.tr(a, "二级标签 · 内容与社区", "二級標籤 · 內容與社群", "Level 2 · Content"),
                    new String[]{"community", "download", "file", "browser", "translation", "screen", "ai"}, q);
        } else {
            addTagGroup("source-", L10n.tr(a, "三级标签 · 来源", "三級標籤 · 來源", "Level 3 · Source"), q);
            addTagGroup("license-", L10n.tr(a, "三级标签 · 许可", "三級標籤 · 許可", "Level 3 · License"), q);
            addTagGroup("platform-", L10n.tr(a, "三级标签 · 平台", "三級標籤 · 平台", "Level 3 · Platform"), q);
            addTagGroup("lang-", L10n.tr(a, "三级标签 · 语言", "三級標籤 · 語言", "Level 3 · Language"), q);
            addTagGroup("access-", L10n.tr(a, "三级标签 · 获取方式", "三級標籤 · 取得方式", "Level 3 · Access"), q);
        }
        sheetContent.setAlpha(0.82f);
        sheetContent.animate().alpha(1f).setDuration(120)
                .setInterpolator(Fx.ease(getContext())).start();
        if (animateSheetOpen) {
            for (int i = 0; i < sheetContent.getChildCount(); i++) {
                View v = sheetContent.getChildAt(i);
                v.setAlpha(0f);
                v.setTranslationY(Ui.dp(a, 7));
                v.animate().alpha(1f).translationY(0f)
                        .setStartDelay(100L + i * 22L)
                        .setDuration(170)
                        .setInterpolator(Fx.ease(getContext()))
                        .start();
            }
        }
        sheetScroll.post(new Runnable() {
            @Override public void run() { sheetScroll.scrollTo(0, oldY); }
        });
    }

    private void addTagGroup(String prefix, String title, String q) {
        List<String> keys = new ArrayList<String>();
        for (DataStore.Software s : all) for (String t : s.tags) {
            String k = Pages.canonicalTag(t);
            if (k.startsWith(prefix) && !keys.contains(k)) keys.add(k);
        }
        Collections.sort(keys);
        List<String> filtered = new ArrayList<String>();
        for (String k : keys) {
            String label = Pages.tagLabel(a, k).toString();
            if (q.length() == 0 || k.toLowerCase(java.util.Locale.ROOT).contains(q) || label.toLowerCase(java.util.Locale.ROOT).contains(q)) filtered.add(k);
        }
        if (filtered.isEmpty()) return;
        section(title);
        LinearLayout row = Ui.row(a);
        for (String k : filtered) {
            int n = countTag(k);
            if (n == 0) continue;
            addSheetTag(row, k, n, q);
        }
        sheetContent.addView(hscroll(row));
    }

    private void addFixedTagGroup(String title, String[] keys, String q) {
        boolean any = false;
        for (String k : keys) if (countTag(k) > 0) { any = true; break; }
        if (!any) return;
        section(title);
        LinearLayout row = Ui.row(a);
        for (String k : keys) {
            int n = countTag(k);
            if (n > 0) addSheetTag(row, k, n, q);
        }
        sheetContent.addView(hscroll(row));
    }

    private void section(String title) {
        TextView t = Ui.tv(a, title, 12, p.textSub, true);
        t.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 5));
        sheetContent.addView(t);
        if (!GlassStyle.on(a)) {
            View line = new View(a);
            line.setBackground(Ui.bg(a, p.divider, 0));
            sheetContent.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
        }
    }

    private View hscroll(LinearLayout row) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFillViewport(false);
        hs.addView(row);
        return hs;
    }

    private void addSheetFilter(LinearLayout row, final String key, CharSequence label, int count,
                                final String group) {
        boolean on;
        if ("audit".equals(group)) on = key.equals(audit);
        else if ("kind".equals(group)) on = key.equals(kind);
        else if ("rating".equals(group)) on = key.equals(rating);
        else if ("platform".equals(group)) on = key.equals(platform);
        else on = key.equals(cat);
        LinearLayout c = Pages.tagChip(a, p, key, label, count, on, true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("audit".equals(group)) audit = key;
                else if ("kind".equals(group)) kind = key;
                else if ("rating".equals(group)) rating = key;
                else if ("platform".equals(group)) platform = key;
                else cat = key;
                applyFilter(); rebuildAuditSegments(); fillSheet();
                animateListRefresh();
            }
        });
        row.addView(c);
        row.addView(Ui.hspacer(a, 7));
    }

    private void addSheetTag(LinearLayout row, final String key, int count, String q) {
        if (q.length() > 0 && !key.toLowerCase(java.util.Locale.ROOT).contains(q)
                && !Pages.tagLabel(a, key).toString().toLowerCase(java.util.Locale.ROOT).contains(q)) return;
        boolean on = selectedTags.contains(key);
        LinearLayout c = Pages.tagChip(a, p, key, Pages.tagLabel(a, key), count, on, true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (selectedTags.contains(key)) selectedTags.remove(key); else selectedTags.add(key);
                applyFilter(); fillSheet();
            }
        });
        row.addView(c);
        row.addView(Ui.hspacer(a, 7));
    }

    private void refreshSheetCounts() {
        if (sheet != null && sheet.getVisibility() == View.VISIBLE) fillSheet();
    }

    /** 切换筛选时让列表轻微上浮淡入，不再「啪」地瞬间换一屏。 */
    /** 顶部审核范围跟随页面左右滑动：左滑下一段，右滑上一段。 */
    private void switchAudit(int direction) {
        String[] order = {"all", "reviewed", "pending"};
        int idx = 0;
        for (int i = 0; i < order.length; i++) if (order[i].equals(audit)) { idx = i; break; }
        idx += direction;
        if (idx < 0 || idx >= order.length) return;
        audit = order[idx];
        applyFilter();
        rebuildAuditSegments();
        if (list != null) {
            list.setTranslationX(Ui.dp(a, direction > 0 ? 34 : -34));
            list.animate().translationX(0f).setDuration(180)
                    .setInterpolator(Fx.ease(getContext())).start();
        }
    }

    private void animateListRefresh() {
        if (list == null) return;
        list.animate().cancel();
        list.setAlpha(0.82f);
        list.animate().alpha(1f).setDuration(140)
                .setInterpolator(Fx.ease(getContext())).start();
    }

    /** 审核数量只跟全量清单有关，缓存一次，避免每次搜索都重复遍历 9000 多条。 */
    private int countAudit(boolean reviewed) {
        if (reviewedCache < 0) {
            int n = 0;
            for (DataStore.Software s : all) if (s.reviewed) n++;
            reviewedCache = n;
        }
        return reviewed ? reviewedCache : all.size() - reviewedCache;
    }

    /** 搜索词和条目内容不变时没必要反复拼标签、反复转小写。 */
    private String searchHay(DataStore.Software s) {
        String cached = searchHayCache.get(s);
        if (cached != null) return cached;
        // 只按名称搜索。简介、分类、标签、包名、版本都不参与，避免搜一个词带出一大片无关条目。
        String value = s.name == null ? "" : s.name.toLowerCase(Locale.ROOT);
        searchHayCache.put(s, value);
        return value;
    }

    private void scheduleFilter() {
        if (pendingFilter != null) removeCallbacks(pendingFilter);
        pendingFilter = new Runnable() {
            @Override public void run() {
                pendingFilter = null;
                applyFilter();
            }
        };
        postDelayed(pendingFilter, 320L);
    }

    private int countTag(String tag) {
        Integer cached = tagCountCache.get(tag);
        if (cached != null) return cached;
        int n = 0;
        for (DataStore.Software s : all) if (Pages.hasTag(s, tag)) n++;
        tagCountCache.put(tag, n);
        return n;
    }

    private int countCat(String key) {
        int n = 0;
        for (DataStore.Software s : all) if (Pages.catKey(s.category).equals(key)) n++;
        return n;
    }

    private boolean filtersOn() {
        return !"all".equals(audit) || !"all".equals(platform) || !"all".equals(cat)
                || !"all".equals(kind) || !"all".equals(rating) || !selectedTags.isEmpty();
    }

    private void applyFilter() {
        shown.clear();
        healthCache.clear();
        final String q = query == null ? "" : query.trim();
        /* “新增”是启动时的批次视图；一旦搜索或点了分类/审核/平台/标签，必须回到全库，
           否则 84 条已审和 9,076 条旧条目会被 addedRank 过滤掉，看起来像内容被删了。 */
        if ("new".equals(sort) && (filtersOn() || q.length() > 0)) sort = "default";
        final String newBatch = DataStore.get(a).latestBatch();
        final IdentityHashMap<DataStore.Software, Integer> scores =
                new IdentityHashMap<DataStore.Software, Integer>();
        for (DataStore.Software s : all) {
            if ("reviewed".equals(audit) && !s.reviewed) continue;
            if ("pending".equals(audit) && s.reviewed) continue;
            if (!"all".equals(platform) && !Pages.hasTag(s, platform)) continue;
            if (!"all".equals(cat) && !Pages.catKey(s.category).equals(cat)) continue;
            if (!"all".equals(kind) && !Pages.hasTag(s, kind)) continue;
            if (!"all".equals(rating) && !Pages.hasTag(s, rating)) continue;
            /* “新增”显示当前这一批：批次号由数据里的 addedAt 决定，旧条目自动转为普通列表，
               仍然留在库里，不删也不隐藏。 */
            if ("new".equals(sort)) {
                if (newBatch.length() > 0) {
                    if (!newBatch.equals(s.addedAt)) continue;
                } else if (s.addedRank <= 0) continue;
            }
            boolean ok = true;
            for (String t : selectedTags) if (!Pages.hasTag(s, t)) { ok = false; break; }
            if (!ok) continue;
            int rank = q.length() == 0 ? 0 : SmartSearch.score(q, searchHay(s));
            if (q.length() > 0 && rank <= 0) continue;
            if (q.length() > 0) scores.put(s, rank);
            shown.add(s);
        }
        final Collator col = Collator.getInstance(Locale.CHINA);
        if (q.length() > 0) {
            // 搜索时排序让位给命中质量：连续 > 隔开，再按名称稳定排列。
            Collections.sort(shown, new Comparator<DataStore.Software>() {
                @Override public int compare(DataStore.Software x, DataStore.Software y) {
                    int sx = scores.containsKey(x) ? scores.get(x) : 0;
                    int sy = scores.containsKey(y) ? scores.get(y) : 0;
                    if (sx != sy) return sy - sx;
                    return col.compare(x.name, y.name);
                }
            });
        } else if ("name".equals(sort)) {
            Collections.sort(shown, new Comparator<DataStore.Software>() {
                @Override public int compare(DataStore.Software x, DataStore.Software y) {
                    return col.compare(x.name, y.name);
                }
            });
        } else if ("random".equals(sort)) {
            Collections.sort(shown, new Comparator<DataStore.Software>() {
                @Override public int compare(DataStore.Software x, DataStore.Software y) {
                    long hx = (long) x.name.hashCode() * 1103515245L + RANDOM_SEED;
                    long hy = (long) y.name.hashCode() * 1103515245L + RANDOM_SEED;
                    return Long.compare(hx & 0x7fffffffL, hy & 0x7fffffffL);
                }
            });
        } else if ("new".equals(sort)) {
            Collections.sort(shown, new Comparator<DataStore.Software>() {
                @Override public int compare(DataStore.Software x, DataStore.Software y) {
                    if (x.addedRank != y.addedRank) return y.addedRank - x.addedRank;
                    return col.compare(x.name, y.name);
                }
            });
        }
        if (empty != null) {
            empty.setText(filtersOn() ? R.string.apps_empty : R.string.apps_empty);
            empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
            if (shown.isEmpty() && query != null && query.length() > 0) {
                empty.setAction(L10n.tr(a, "清空搜索", "清除搜尋", "Clear search"), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        query = ""; if (searchBox != null) searchBox.setText("");
                        applyFilter(); empty.hideAction();
                    }
                });
            } else if (shown.isEmpty()) {
                empty.setAction(L10n.tr(a, "清除筛选", "清除篩選", "Clear filters"), new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        audit = "all"; platform = "all"; cat = "all"; kind = "all"; rating = "all";
                        selectedTags.clear(); applyFilter(); rebuildAuditSegments(); empty.hideAction();
                    }
                });
            } else empty.hideAction();
        }
        if (countLine != null) {
            countLine.setText(L10n.tr(a,
                    "共 " + all.size() + " 款 · 已审 " + countAudit(true) + " · 未审 " + countAudit(false)
                            + (filtersOn() || q.length() > 0 || "new".equals(sort) ? " · 当前 " + shown.size() : ""),
                    "共 " + all.size() + " 款 · 已審 " + countAudit(true) + " · 未審 " + countAudit(false)
                            + (filtersOn() || q.length() > 0 || "new".equals(sort) ? " · 目前 " + shown.size() : ""),
                    all.size() + " apps · reviewed " + countAudit(true) + " · unreviewed " + countAudit(false)
                            + (filtersOn() || q.length() > 0 || "new".equals(sort) ? " · " + shown.size() + " shown" : "")));
        }
        if (sortBtn != null) sortBtn.setText("name".equals(sort) ? L10n.tr(a, "名称", "名稱", "Name")
                : ("random".equals(sort) ? L10n.tr(a, "随机", "隨機", "Random")
                : ("default".equals(sort) ? L10n.tr(a, "默认", "預設", "Default")
                : L10n.tr(a, "新增", "新增", "New"))));
        if (filterBtn != null) {
            filterBtn.setText(filtersOn() || !selectedTags.isEmpty()
                    ? L10n.tr(a, "标签·" + (selectedTags.size() + (filtersOn() ? 1 : 0)), "標籤·" + (selectedTags.size() + (filtersOn() ? 1 : 0)), "Tags")
                    : L10n.tr(a, "标签", "標籤", "Tags"));
        }
        pageNo = 0;
        scrollPos = 0;
        if (adapter != null) adapter.notifyDataSetChanged();
        if (list != null && !shown.isEmpty()) list.setSelection(0);
        syncPager();
        refreshSelectedBar();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() {
            return Math.min(PAGE_SIZE, Math.max(0, shown.size() - pageNo * PAGE_SIZE));
        }
        @Override public Object getItem(int position) { return shown.get(pageNo * PAGE_SIZE + position); }
        @Override public long getItemId(int position) { return pageNo * PAGE_SIZE + position; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            RowHolder h;
            if (convertView == null) {
                h = new RowHolder();
                boolean glassRow = GlassStyle.on(a);
                boolean springRow = SpringStyle.on(a);
                h.wrap = Ui.col(a);
                h.wrap.setPadding(0, 0, 0, Ui.dp(a, glassRow ? 10 : 0));
                h.card = Ui.col(a);
                if (springRow) {
                    h.card.setBackground(null);
                    h.card.setPadding(Ui.dp(a, 6), Ui.dp(a, 14), Ui.dp(a, 6), Ui.dp(a, 14));
                } else if (glassRow) {
                    h.card.setBackground(GlassStyle.panel(a, 24));
                    h.card.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
                    h.card.setElevation(Ui.dp(a, 2));
                    h.card.setClipToOutline(true);
                } else {
                    h.card.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 12));
                }

                LinearLayout top = Ui.row(a);
                top.setGravity(Gravity.CENTER_VERTICAL);
                h.icon = new ImageView(a);
                top.addView(h.icon, new LinearLayout.LayoutParams(
                        Ui.dp(a, springRow ? 42 : 52), Ui.dp(a, springRow ? 42 : 52)));
                h.iconSpace = Ui.hspacer(a, springRow ? 13 : 11);
                top.addView(h.iconSpace);
                LinearLayout text = Ui.col(a);
                h.name = Ui.tv(a, "", springRow ? 15.5f : 16,
                        springRow ? SpringStyle.ink(a) : p.text, true);
                if (springRow) h.name.setTypeface(SpringStyle.typeface(a, true));
                h.meta = Ui.tv(a, "", springRow ? 10.5f : 11,
                        springRow ? SpringStyle.subInk(a) : p.textSub);
                h.meta.setMaxLines(1);
                h.meta.setEllipsize(TextUtils.TruncateAt.END);
                text.addView(h.name); text.addView(h.meta);
                top.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                h.health = Ui.tv(a, "●", 11, p.textSub, true);
                h.health.setPadding(Ui.dp(a, 3), 0, Ui.dp(a, 5), 0);
                h.health.setVisibility(View.GONE);
                top.addView(h.health);
                h.badge = Ui.tv(a, L10n.newBadge(a), 10, p.primary, true);
                h.badge.setPadding(Ui.dp(a, 7), Ui.dp(a, 3), Ui.dp(a, 7), Ui.dp(a, 3));
                if (springRow) {
                    h.badge.setBackground(SpringStyle.fill(a, SpringStyle.accent(a), 1));
                    h.badge.setTextColor(SpringStyle.onAccent(a));
                    h.badge.setTypeface(SpringStyle.typeface(a, true));
                } else {
                    h.badge.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                            : Ui.bg(a, p.surfaceAlt, 5));
                }
                top.addView(h.badge);
                h.go = Ui.tv(a, springRow ? "→" : "›", springRow ? 13 : 20,
                        springRow ? SpringStyle.gold(a) : p.textSub, true);
                h.go.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 2), 0);
                top.addView(h.go);
                h.go.setClickable(true);
                h.card.addView(top);
                h.card.setClickable(true);
                GlassTouch.install(h.card);

                h.desc = Ui.tv(a, "", springRow ? 11.5f : 12,
                        springRow ? SpringStyle.subInk(a) : p.textSub);
                h.desc.setMaxLines(2);
                h.desc.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dp.topMargin = Ui.dp(a, 7);
                h.card.addView(h.desc, dp);

                h.tagRow = Ui.row(a);
                h.tagRow.setPadding(0, Ui.dp(a, 8), 0, 0);
                h.card.addView(h.tagRow);

                h.wrap.addView(h.card, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (springRow) {
                    View line = new View(a);
                    line.setBackgroundColor(SpringStyle.divider(a));
                    h.wrap.addView(line, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
                } else if (!GlassStyle.on(a)) {
                    DashedLineView dash = new DashedLineView(a, p.divider);
                    h.wrap.addView(dash, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
                }
                h.wrap.setTag(R.id.tag_row_holder, h);
                convertView = h.wrap;
            } else h = (RowHolder) convertView.getTag(R.id.tag_row_holder);

            DataStore.Software s = shown.get(pageNo * PAGE_SIZE + position);
            if (h.lastItem != s) {
                Fx.resetReveal(convertView);
                h.lastItem = s;
            }
            int ic = Ui.drawable(a, s.iconRes);
            if (ic != 0) {
                h.icon.setImageResource(ic);
                h.icon.setVisibility(View.VISIBLE);
                h.iconSpace.setVisibility(View.VISIBLE);
            } else {
                // 没有应用图标就不占位、不拿底图冒充
                h.icon.setVisibility(View.GONE);
                h.iconSpace.setVisibility(View.GONE);
            }
            String hq = query == null ? "" : query.trim();
            h.name.setText(hq.length() > 0
                    ? SmartSearch.highlight(s.name, hq, p.primary, true)
                    : s.name);
            StringBuilder meta = new StringBuilder(Pages.catLabel(a, s.category));
            if (s.version != null && s.version.length() > 0) meta.append("  ·  ").append(s.version);
            if (s.size != null && s.size.length() > 0) meta.append("  ·  ").append(s.size);
            h.meta.setText(meta);
            String hs = null;
            if (s.link != null && s.link.length() > 0) {
                hs = healthCache.get(s.link);
                if (hs == null) {
                    LinkHealth.Result hr = LinkStore.get(a).get(s.link);
                    hs = hr == null ? LinkHealth.UNKNOWN : hr.status;
                    healthCache.put(s.link, hs);
                }
            }
            if (hs == null || LinkHealth.UNKNOWN.equals(hs)) {
                h.health.setVisibility(View.GONE);
            } else {
                h.health.setVisibility(View.VISIBLE);
                h.health.setTextColor(LinkHealth.DEAD.equals(hs) ? 0xFFC62828
                        : LinkHealth.isIssue(hs) ? 0xFFD98200 : 0xFF16A34A);
            }
            if (s.desc.length() > 0) { h.desc.setText(s.desc); h.desc.setVisibility(View.VISIBLE); }
            else h.desc.setVisibility(View.GONE);
            h.tagRow.removeAllViews();
            java.util.List<String> visible = new java.util.ArrayList<String>();
            for (String t : s.tags) {
                if ("game".equals(t) || "tool".equals(t) || "social".equals(t) || "resource".equals(t)
                        || "special".equals(t) || "trade".equals(t) || "other".equals(t)) continue;
                visible.add(t);
            }
            int cap = visible.size() > 3 ? 2 : visible.size();
            for (int i = 0; i < cap; i++) {
                String t = visible.get(i);
                h.tagRow.addView(Pages.tagInline(a, p, t, Pages.tagLabel(a, t)));
                h.tagRow.addView(Ui.hspacer(a, 12));
            }
            if (visible.size() > 3) {
                h.tagRow.addView(Pages.tagInline(a, p, "more", "+" + (visible.size() - 2)));
            }
            h.badge.setVisibility(SeenStore.isSeen(a, DetailActivity.TYPE_APP, all.indexOf(s)) ? View.GONE : View.VISIBLE);
            final DataStore.Software item = s;
            View.OnClickListener open = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int idx = all.indexOf(item);
                    if (idx >= 0) DetailActivity.open(a, DetailActivity.TYPE_APP, idx, item.name);
                    else DetailActivity.open(a, DetailActivity.TYPE_APP, -1, item.name);
                }
            };
            h.card.setOnClickListener(open);
            h.go.setOnClickListener(open);
            return convertView;
        }
    }

    private static final class RowHolder {
        LinearLayout wrap, card, tagRow;
        ImageView icon;
        View iconSpace;
        TextView name, meta, desc, badge, health, go;
        Object lastItem;
    }
}
