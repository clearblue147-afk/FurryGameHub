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
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.animation.TimeInterpolator;
import android.widget.AbsListView;
import android.widget.ListAdapter;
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
import android.widget.Toast;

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
    private List<DataStore.Software> shown = new ArrayList<DataStore.Software>();
    /** 当前条件下命中的总条数（分页总数）。 */
    private int matchCount = 0;
    /** 每次筛选/换窗自增；后台线程回包时令牌过期就整包丢弃，避免连续切换时并发改写列表。 */
    private int filterToken = 0;
    /** 当前查询条件；翻页时复用，避免每次重新拼条件。 */
    private AppDb.Filter filter = new AppDb.Filter();
    /** 搜索模式下的全部候选（已打分排序），分页直接从里面切片；非搜索时为 null。 */
    private List<DataStore.Software> searchMatches = null;

    private static String query = "";
    private static String cat = "all";
    private static String audit = "all";
    private static String platform = "all";
    private static String kind = "all";
    private static String rating = "all";
    private static String sort = "default";
    private static final LinkedHashSet<String> selectedTags = new LinkedHashSet<String>();
    private static int scrollPos = 0;
    private static int sheetTab = 1;
    private static final long RANDOM_SEED = 20261121L;

    /** 左侧栏全站搜索跳进来时用：只设关键词并清掉筛选，保证搜到的条目一定出现。 */
    public static void setSearch(String q) {
        resetMemory();
        query = q == null ? "" : q;
    }

    static void resetMemory() {
        query = ""; cat = "all"; audit = "all"; platform = "all"; kind = "all";
        rating = "all"; sort = "new"; selectedTags.clear(); sheetTab = 1;
        pageNo = 0; scrollPos = 0;
    }

    /* 上次用的筛选组合：退出再进不用重新点一遍。 */
    private static final String PF = "apps_filter";
    /** 搜索范围：name 名称 / desc 简介 / tag 标签 / all 全部。用户自己选，记在本机。 */
    private String qScope = "name";
    private void saveFilters() {
        try {
            a.getSharedPreferences(PF, 0).edit()
                    .putString("audit", audit).putString("cat", cat)
                    .putString("platform", platform).putString("kind", kind)
                    .putString("rating", rating).putString("sort", sort).putString("qscope", qScope)
                    .putString("tags", TextUtils.join(",", selectedTags))
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private void restoreFilters() {
        try {
            android.content.SharedPreferences sp = a.getSharedPreferences(PF, 0);
            if (!sp.contains("sort")) return;
            if (query != null && query.length() > 0) return;   /* 从搜索进来时不恢复，免得搜不到 */
            audit = sp.getString("audit", "all");
            cat = sp.getString("cat", "all");
            platform = sp.getString("platform", "all");
            kind = sp.getString("kind", "all");
            rating = sp.getString("rating", "all");
            sort = sp.getString("sort", "default");
            qScope = sp.getString("qscope", "name");
            if (!"name".equals(qScope) && !"desc".equals(qScope)
                    && !"tag".equals(qScope) && !"all".equals(qScope)) qScope = "name";
            selectedTags.clear();
            String t = sp.getString("tags", "");
            if (t != null && t.length() > 0) {
                for (String k : t.split(",")) if (k.trim().length() > 0) selectedTags.add(k.trim());
            }
        } catch (Throwable ignored) {
        }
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
    /** 标签/分类面板一页最多画 50 个胶囊；翻页再画下一批，避免一次建几百个 View 卡住。 */
    private static final int SHEET_PAGE_SIZE = 50;
    private int sheetPage = 0;
    /** 本页签下第几个胶囊（含前几页的），用来算页数。 */
    private int chipSeen = 0;
    /** 本页已经画了几个。 */
    private int chipOnPage = 0;
    /** 还没落地的分组标题：只有该组真有胶囊落在本页时才画出来，避免空标题。 */
    private String pendingSection = null;
    private int sheetHeight;
    /** 横屏右侧抽屉的宽度，竖屏为 0。 */
    private int sheetWidth;
    /** 横屏走右侧抽屉，竖屏走底部抽屉。 */
    private boolean sheetRail;
    private android.view.GestureDetector auditGesture;
    private boolean animateSheetOpen;
    /** 一页 50 条；内存里最多留一个 5000 条的窗口，翻出窗口就整块换掉，防止数量堆到崩溃。 */
    private static final int PAGE_SIZE = 50;
    private static final int WINDOW = 5000;
    private LoadingGate gate;
    /** 当前常驻的窗口数据；换到别的窗口时先清空再装，任何时刻只保留一份。 */
    private final List<DataStore.Software> windowItems = new ArrayList<DataStore.Software>();
    private int windowStart = -1;
    private boolean loadingWindow = false;
    private LoadingGate sheetGate;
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
    /** 题材型分类的实时计数缓存，按分类名存，避免每次打开面板都全表扫一遍。 */
    private static final java.util.HashMap<String, Integer> liveCatCache = new java.util.HashMap<String, Integer>();

    public PageApps(Activity a, Palette p, LayoutCfg cfg, Pages.Host host) {
        super(a);
        this.a = a;
        this.p = p;
        this.cfg = cfg;
        restoreFilters();
        /* 库没导入就只在这一页给导入入口：软件其它部分照常可用，不把整台软件拦在门外。 */
        if (!com.clearblue.furrygamehub.data.LibraryPack.present(a)) {
            addView(buildNeedLibrary());
            return;
        }
        /* 条目不再整包解析进内存：这里只记总数，真正取数据在 applyFilter 里按页查 SQLite。 */
        matchCount = DataStore.get(a).appTotal();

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
                "分类与分级可能有误，仅供参考；VPN 按免费/广告/付费分类，并标注中国大陆应用商店或官网能否直接获取。如发现错误，可在「反馈」中提交。",
                "分類與分級可能有誤，僅供參考；VPN 依免費/廣告/付費分類，並標註中國大陸應用商店或官網能否直接取得。如發現錯誤，可在「回饋」中提交。",
                "Categories and ratings may be inaccurate. VPNs are grouped by free/ad/paid and marked for direct availability in mainland app stores or official sites. Please report errors via Feedback."),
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
        search.setHint(hintForScope());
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

        tools.addView(Ui.hspacer(a, 6));
        final TextView scopeBtn = squareButton(scopeLabel());
        scopeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { scopeSheet(scopeBtn); }
        });
        tools.addView(scopeBtn);

        tools.addView(Ui.hspacer(a, 8));
        sortBtn = squareButton(L10n.tr(a, "名称", "名稱", "Name"));
        sortBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sort = "name".equals(sort) ? "random"
                        : ("random".equals(sort) ? "default"
                        : ("default".equals(sort) ? "new" : "name"));
                /* 排序切换不允许把界面带崩：出错就记日志、退回默认排序并重来一次。 */
                try {
                    applyFilter();
                } catch (Throwable t) {
                    AppLog.add("SORT", "switch to " + sort + " failed: " + t);
                    sort = "default";
                    try { applyFilter(); } catch (Throwable t2) { AppLog.add("SORT", "fallback failed: " + t2); }
                }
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

    /** 应用库页的「还没导入」状态：一句说明加一个按钮，其余别无他物。 */
    private View buildNeedLibrary() {
        ScrollView sv = Ui.scroll(a);
        LinearLayout col = Ui.col(a);
        col.setPadding(Ui.dp(a, cfg.pad) + SystemBars.left(),
                Ui.dp(a, cfg.pad * 0.8f) + SystemBars.top(),
                Ui.dp(a, cfg.pad) + (cfg.rail ? 0 : SystemBars.right()),
                Ui.dp(a, 28));
        col.addView(Ui.tv(a, a.getString(R.string.apps_title), 23, p.text, true));
        col.addView(Ui.spacer(a, 14));

        LinearLayout card = Ui.col(a);
        card.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        card.setBackground(Ui.bg(a, p.surface, 18));

        card.addView(Ui.tv(a, L10n.tr(a, "应用库还没有导入", "應用庫還沒有匯入", "No library imported yet"),
                16, p.text, true));
        TextView desc = Ui.tv(a, L10n.tr(a,
                        "条目与图标现在放在独立库包里，主软件不再随包携带。导入一次即可长期使用，之后加条目只需换库包。",
                        "條目與圖示現在放在獨立庫包裡，主軟體不再隨包攜帶。匯入一次即可長期使用，之後加條目只需換庫包。",
                        "Entries and icons now live in a separate package. Import once and keep using it; later additions only replace the package."),
                13, p.textSub);
        desc.setLineSpacing(Ui.dp(a, 3), 1f);
        desc.setPadding(0, Ui.dp(a, 8), 0, 0);
        card.addView(desc);

        TextView go = Ui.tv(a, L10n.tr(a, "去导入应用库", "去匯入應用庫", "Import the library"),
                14.5f, p.onPrimary, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(Ui.dp(a, 20), Ui.dp(a, 12), Ui.dp(a, 20), Ui.dp(a, 12));
        go.setBackground(Ui.bg(a, p.primary, 14));
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    a.startActivity(new android.content.Intent(a,
                            com.clearblue.furrygamehub.page.LibraryImportActivity.class));
                } catch (Throwable ignored) {}
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = Ui.dp(a, 14);
        card.addView(go, glp);

        TextView tip = Ui.tv(a, L10n.tr(a,
                        "库包约 267MB，导入时先校验收解，需要约 2GB 空间。",
                        "庫包約 267MB，匯入時先校驗解壓，需要約 2GB 空間。",
                        "The package is about 267MB and needs roughly 2GB free to unpack."),
                11.5f, p.textSub);
        tip.setPadding(0, Ui.dp(a, 10), 0, 0);
        card.addView(tip);

        col.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(col);
        return sv;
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

    private String[] auditKeys() { return new String[] {"all", "reviewed", "pending", "vpn"}; }
    private String[] auditLabels() {
        return new String[] {
                L10n.tr(a, "全部", "全部", "All"),
                L10n.tr(a, "已审", "已審", "Reviewed"),
                L10n.tr(a, "未审", "未審", "Unreviewed"),
                "VPN"};
    }
    private String[] auditCounts() {
        return new String[] {String.valueOf(DataStore.get(a).appTotal()), String.valueOf(countAudit(true)),
                String.valueOf(countAudit(false)), String.valueOf(countVpn())};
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
                audit = key;
                if ("vpn".equals(key)) {
                    cat = "all"; selectedTags.clear();
                } else {
                    if (cat.startsWith("vpn-cat-")) cat = "all";
                    selectedTags.remove("vpn-free"); selectedTags.remove("vpn-ads");
                    selectedTags.remove("vpn-paid"); selectedTags.remove("cn-yes"); selectedTags.remove("cn-no");
                }
                applyFilter(); rebuildAuditSegments();
                animateListRefresh();
            }
        });
        cell.setTag("audit-cell");
        return cell;
    }

    private int countVpnTag(String tag) {
        return DB().tag(Pages.canonicalTag(tag));
    }

    private void rebuildAuditSegments() {
        if (this.auditBar == null) {
            return;
        }
        this.auditBar.setItems(this.auditKeys(), this.auditLabels(), this.auditCounts(), audit);
    }

    private HorizontalScrollView quickRow() {
        LinearLayout row = Ui.row((Context)this.a);
        row.setPadding(0, Ui.dp((Context)this.a, 9.0f), 0, 0);
        this.addQuick(row, L10n.tr((Context)this.a, "\u5168\u90e8", "\u5168\u90e8", "All"), "all", "rating");
        this.addQuick(row, "Furry", "furry", "kind");
        this.addQuick(row, L10n.tr((Context)this.a, "\u5168\u5e74\u9f84", "\u5168\u5e74\u9f61", "All ages"), "all-ages", "rating");
        this.addQuick(row, L10n.tr((Context)this.a, "\u542b\u6210\u4eba\u5185\u5bb9", "\u542b\u6210\u4eba\u5167\u5bb9", "Adult content"), "adult-contains", "rating");
        this.addQuick(row, "Steam", "source-steam", "tag");
        this.addQuick(row, "Android", "platform-android", "platform");
        HorizontalScrollView hs = new HorizontalScrollView((Context)this.a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView((View)row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp((Context)this.a, 2.0f);
        hs.setLayoutParams((ViewGroup.LayoutParams)lp);
        return hs;
    }

    private void addQuick(LinearLayout row, CharSequence label, final String key, final String group) {
        boolean on = "kind".equals(group) ? key.equals(kind) : ("rating".equals(group) ? key.equals(rating) : ("platform".equals(group) ? key.equals(platform) : selectedTags.contains(key)));
        LinearLayout c = Pages.tagChip(this.a, this.p, key, label, -1, on, true);
        c.setOnClickListener(new View.OnClickListener(){

            public void onClick(View v) {
                if ("kind".equals(group)) {
                    kind = key.equals(kind) ? "all" : key;
                } else if ("rating".equals(group)) {
                    rating = key.equals(rating) ? "all" : key;
                } else if ("platform".equals(group)) {
                    platform = key.equals(platform) ? "all" : key;
                } else if (selectedTags.contains(key)) {
                    selectedTags.remove(key);
                } else {
                    selectedTags.add(key);
                }
                PageApps.this.applyFilter();
                PageApps.this.refreshSheetCounts();
                PageApps.this.animateListRefresh();
            }
        });
        row.addView((View)c);
        row.addView(Ui.hspacer((Context)this.a, 8.0f));
    }

    private void buildSelectedBar(LinearLayout root) {
        this.selectedBar = Ui.row((Context)this.a);
        this.selectedScroll = new HorizontalScrollView((Context)this.a);
        this.selectedScroll.setHorizontalScrollBarEnabled(false);
        this.selectedScroll.setVisibility(View.GONE);
        this.selectedScroll.addView((View)this.selectedBar);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp((Context)this.a, 6.0f);
        root.addView((View)this.selectedScroll, (ViewGroup.LayoutParams)lp);
    }

    private void refreshSelectedBar() {
        if (this.selectedBar == null || this.selectedScroll == null) {
            return;
        }
        this.selectedBar.removeAllViews();
        boolean any = !"all".equals(audit) || !"all".equals(kind) || !"all".equals(rating) || !"all".equals(platform) || !"all".equals(cat) || !selectedTags.isEmpty();
        this.selectedScroll.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) {
            return;
        }
        if (!"all".equals(audit)) {
            this.addSelectedChip(audit, this.auditChipLabel(audit), "audit");
        }
        if (!"all".equals(kind)) {
            this.addSelectedChip(kind, Pages.tagLabel(this.a, kind), "kind");
        }
        if (!"all".equals(rating)) {
            this.addSelectedChip(rating, Pages.tagLabel(this.a, rating), "rating");
        }
        if (!"all".equals(platform)) {
            this.addSelectedChip(platform, Pages.tagLabel(this.a, platform), "platform");
        }
        if (!"all".equals(cat)) {
            this.addSelectedChip(cat, Pages.catLabel(this.a, cat), "cat");
        }
        for (String t : new ArrayList<String>(selectedTags)) {
            this.addSelectedChip(t, Pages.tagLabel(this.a, t), "tag");
        }
        TextView clear = Ui.tv((Context)this.a, L10n.tr((Context)this.a, "\u6e05\u9664", "\u6e05\u9664", "Clear"), 12.0f, this.p.textSub, true);
        clear.setPadding(Ui.dp((Context)this.a, 4.0f), Ui.dp((Context)this.a, 6.0f), Ui.dp((Context)this.a, 2.0f), Ui.dp((Context)this.a, 6.0f));
        clear.setOnClickListener(new View.OnClickListener(){

            public void onClick(View v) {
                audit = "all";
                kind = "all";
                rating = "all";
                platform = "all";
                cat = "all";
                selectedTags.clear();
                PageApps.this.applyFilter();
                PageApps.this.rebuildAuditSegments();
            }
        });
        this.selectedBar.addView((View)clear);
    }

    private void addSelectedChip(final String key, CharSequence label, final String group) {
        LinearLayout chip = Pages.tagChip(this.a, this.p, key, label, -1, true, true);
        chip.setOnClickListener(new View.OnClickListener(){

            public void onClick(View v) {
                if ("audit".equals(group)) {
                    audit = "all";
                } else if ("kind".equals(group)) {
                    kind = "all";
                } else if ("rating".equals(group)) {
                    rating = "all";
                } else if ("platform".equals(group)) {
                    platform = "all";
                } else if ("cat".equals(group)) {
                    cat = "all";
                } else {
                    selectedTags.remove(key);
                }
                PageApps.this.applyFilter();
                PageApps.this.rebuildAuditSegments();
            }
        });
        this.selectedBar.addView((View)chip);
        this.selectedBar.addView(Ui.hspacer((Context)this.a, 6.0f));
    }

    private CharSequence auditChipLabel(String key) {
        if ("vpn".equals(key)) {
            return "VPN";
        }
        if ("reviewed".equals(key)) {
            return Pages.tagLabel(this.a, "audit-reviewed");
        }
        return Pages.tagLabel(this.a, "audit-pending");
    }

    private void buildListArea(LinearLayout root) {
        this.list = new ListView((Context)this.a);
        this.list.setDivider(null);
        this.list.setDividerHeight(0);
        this.list.setCacheColorHint(0);
        this.list.setBackgroundColor(0);
        this.list.setVerticalScrollBarEnabled(false);
        this.list.setItemsCanFocus(false);
        if (GlassStyle.on((Context)this.a)) {
            this.list.setSelector((Drawable)new ColorDrawable(0));
        } else {
            this.list.setSelector(Ui.pressRipple((Context)this.a, this.p, 14.0f));
        }
        this.adapter = new Adapter();
        this.list.setAdapter((ListAdapter)this.adapter);
        this.list.setSelection(0);
        this.auditGesture = new GestureDetector((Context)this.a, (GestureDetector.OnGestureListener)new GestureDetector.SimpleOnGestureListener(){

            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) {
                    return false;
                }
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > (float)Ui.dp((Context)PageApps.this.a, 64.0f) && Math.abs(vx) > Math.abs(vy)) {
                    PageApps.this.switchAudit(dx < 0.0f ? 1 : -1);
                    return true;
                }
                return false;
            }
        });
        this.list.setOnTouchListener(new View.OnTouchListener(){

            public boolean onTouch(View v, MotionEvent event) {
                if (PageApps.this.auditGesture != null) {
                    PageApps.this.auditGesture.onTouchEvent(event);
                }
                return false;
            }
        });
        this.list.setOnScrollListener(new AbsListView.OnScrollListener(){

            public void onScrollStateChanged(AbsListView v, int st) {
            }

            public void onScroll(AbsListView v, int first, int visible, int total) {
                scrollPos = pageNo * PAGE_SIZE + first;
                Fx.revealListNow(PageApps.this.list);
            }
        });
        this.list.post(new Runnable(){

            @Override
            public void run() {
                Fx.revealListNow(PageApps.this.list);
            }
        });
        this.list.setOnItemClickListener(new AdapterView.OnItemClickListener(){

            public void onItemClick(AdapterView<?> parent, View v, int pos, long id2) {
                if (PageApps.this.shown.isEmpty() || pos < 0 || pos >= PageApps.this.shown.size()) {
                    return;
                }
                DataStore.Software s = (DataStore.Software)PageApps.this.shown.get(pos);
                /* 详情页改用数据库主键定位，翻到第几页都不会错位。 */
                DetailActivity.open(PageApps.this.a, DetailActivity.TYPE_APP, (int) s.id, s.id, s.name);
            }
        });
        this.listBox = new FrameLayout((Context)this.a);
        LinePullRefresh refresh = new LinePullRefresh((Context)this.a, this.p, (View)this.list);
        this.listBox.addView((View)refresh, (ViewGroup.LayoutParams)new FrameLayout.LayoutParams(-1, -1));
        this.empty = new EmptyStateView((Context)this.a, this.p);
        this.empty.setVisibility(View.GONE);
        this.listBox.addView((View)this.empty, (ViewGroup.LayoutParams)new FrameLayout.LayoutParams(-1, -1));
        gate = new LoadingGate(this.a, this.p, this.listBox);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1.0f);
        lp.topMargin = Ui.dp((Context)this.a, 4.0f);
        root.addView((View)this.listBox, (ViewGroup.LayoutParams)lp);
    }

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
        return Math.max(1, (matchCount + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private void syncPager() {
        if (pagerBar == null) return;
        int pagerVisibility = matchCount <= 0 ? View.GONE : View.VISIBLE;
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
        if (list != null && list.getVisibility() == View.VISIBLE && matchCount > 0) {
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

    /** 翻页=换一批：先出浮层写"正在加载第 N 批"，数据回来再做左右滑入。 */
    /**
     * 翻页：一页 50 条。目标页还在当前 5000 条窗口里就直接切片，不读库；
     * 跨到别的窗口才弹浮层并整块换窗（旧窗口随即丢弃，避免内存越堆越大而崩）。
     */
    private void goPage(final int targetIn, boolean animate) {
        if (shown.isEmpty() && matchCount <= 0) return;
        final int total = pageCount();
        final int target = Math.max(0, Math.min(total - 1, targetIn));
        if (target == pageNo) { syncPager(); return; }
        final int dir = target > pageNo ? 1 : -1;
        if (target == pageNo + dir && windowStart >= 0 && windowStart <= target * PAGE_SIZE
                && target * PAGE_SIZE + PAGE_SIZE <= windowStart + windowItems.size()) {
            /* 就在同一窗口里：立刻切片，给一个轻量滑动，不弹加载。 */
            pageNo = target;
            scrollPos = target * PAGE_SIZE;
            slicePage(target);
            if (adapter != null) adapter.notifyDataSetChanged();
            if (list != null) list.setSelection(0);
            syncPager();
            return;
        }
        if (windowStart >= 0 && windowStartOf(target) == windowStart && windowItems.size() > target * PAGE_SIZE - windowStart) {
            pageNo = target;
            scrollPos = target * PAGE_SIZE;
            slicePage(target);
            if (adapter != null) adapter.notifyDataSetChanged();
            if (list != null) list.setSelection(0);
            syncPager();
            return;
        }
        switchWindow(target, animate);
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
            @Override public void onClick(View v) {
                /* 点空白处等于确认：把这次选的标签直接拿去筛。 */
                applyFilter(); rebuildAuditSegments(); animateListRefresh(); closeSheet();
            }
        });
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        sheetRail = cfg.rail;
        boolean glass = GlassStyle.on(a);
        sheet = Ui.col(a);
        sheet.setBackground(glass ? GlassStyle.panel(a, 30) : Ui.bg(a, p.surface, 14));
        sheet.setPadding(Ui.dp(a, glass ? 20 : 16), Ui.dp(a, glass ? 10 : 8),
                Ui.dp(a, glass ? 20 : 16), Ui.dp(a, glass ? 16 : 12));
        sheet.setVisibility(View.GONE);
        /* 抽屉尺寸不再写死：露出多大就真的布局多大，滚动区跟着一起变，
           滚到底就是真的底；默认停在五分之二，可以往上拉满，也可以拖回去关掉。 */
        applyDrawerFrame();

        if (!sheetRail) {
            /* 竖屏才要顶部小横条：底部抽屉能拖着看出来。右侧抽屉是整块立着的，画横条反而怪。 */
            LinearLayout grab = Ui.row(a);
            grab.setGravity(Gravity.CENTER);
            View handle = new View(a);
            handle.setBackground(Ui.bg(a, p.textSub, 3));
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 5));
            grab.addView(handle, hp);
            grab.setOnTouchListener(new DrawerDrag());
            sheet.addView(grab);
        }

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
        head.setOnTouchListener(new DrawerDrag());
        sheet.addView(head);

        tagSearch = new SearchEditText(a);
        tagSearch.setSingleLine(true);
        tagSearch.setHint(L10n.tr(a, "搜索分类或标签", "搜尋分類或標籤", "Search groups or tags"));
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
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { openGroups.clear(); fillSheet(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        /* 页签取消：改成五个折叠分类，默认只露分类名。 */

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
            @Override public void onClick(View v) {
                applyFilter(); rebuildAuditSegments(); animateListRefresh(); closeSheet();
            }
        });
        foot.addView(done);
        sheet.addView(foot);

        /* 挂上去之后再对齐一次尺寸：这时底栏高度已经量好，抽屉就贴在实际底栏上方。 */
        addView(sheet);
        applyDrawerFrame();
        setDrawerSize(0);
        if (sheetGate == null) sheetGate = new LoadingGate(a, p, this);
        fillSheet();
    }

    // ---------------- 抽屉的尺寸、位移与拖动 ----------------

    /** 屏幕宽高，避开各种取法的差异。 */
    private int[] screenSize() {
        return new int[]{getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels};
    }

    /**
     * 抽屉底部要让出多少：优先用主界面量出来的悬浮底栏实际高度，
     * 量不到时才退回系统导航栏高度 + 一点余量，不再写死一个临界值。
     */
    private int drawerBottomGap() {
        int sb = SystemBars.bottom();
        if (sheetRail) return sb + Ui.dp(a, 10);
        int bar = MainActivity.bottomBarInset();
        if (bar > 0) return Math.max(sb + Ui.dp(a, 6), bar + Ui.dp(a, 6));
        return sb + Ui.dp(a, 84);
    }

    /** 抽屉拉满时的尺寸：竖屏算高度，横屏算宽度。 */
    private int drawerFullSize() {
        int[] wh = screenSize();
        if (sheetRail) {
            return Math.max(Ui.dp(a, 260),
                    wh[0] - SystemBars.right() - Ui.dp(a, 10) - SystemBars.left() / 2);
        }
        return Math.max(Ui.dp(a, 240),
                wh[1] - SystemBars.top() - drawerBottomGap() - Ui.dp(a, 6));
    }

    /** 刚打开时露出的高度／宽度：屏幕五分之二，屏幕小的时候保底 220dp。 */
    private int drawerPeekSize() {
        int[] wh = screenSize();
        int base = (sheetRail ? wh[0] : wh[1]) * 2 / 5;
        return Math.min(drawerFullSize(), Math.max(Ui.dp(a, 220), base));
    }

    /** 把位置与尺寸重新对齐当前设备状态（底栏高低、系统栏、转屏）。 */
    private void applyDrawerFrame() {
        if (sheet == null) return;
        int full = drawerFullSize();
        if (sheetRail) {
            sheetWidth = full;
            LayoutParams lp = new LayoutParams(full, ViewGroup.LayoutParams.MATCH_PARENT);
            lp.gravity = Gravity.END | Gravity.TOP;
            lp.topMargin = SystemBars.top() + Ui.dp(a, 10);
            lp.bottomMargin = SystemBars.bottom() + Ui.dp(a, 10);
            lp.rightMargin = Ui.dp(a, 10);
            sheet.setLayoutParams(lp);
            sheetWidth = full;
        } else {
            sheetHeight = full;
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, full);
            lp.gravity = Gravity.BOTTOM;
            lp.bottomMargin = drawerBottomGap();
            sheet.setLayoutParams(lp);
        }
    }

    /** 抽屉当前露出的尺寸：竖屏是高度，横屏是宽度。 */
    private int drawerSize() {
        if (sheet == null) return 0;
        ViewGroup.LayoutParams lp = sheet.getLayoutParams();
        if (lp == null) return 0;
        return sheetRail ? lp.width : lp.height;
    }

    /** 直接改布局尺寸（不是位移）——这样内容区永远贴合可见范围，滚到底就是真的底。 */
    private void setDrawerSize(int size) {
        if (sheet == null) return;
        int full = drawerFullSize();
        int v = Math.max(0, Math.min(full, size));
        ViewGroup.LayoutParams lp = sheet.getLayoutParams();
        if (lp == null) return;
        if (sheetRail) {
            if (lp.width == v) return;
            lp.width = v;
        } else {
            if (lp.height == v) return;
            lp.height = v;
        }
        sheet.setLayoutParams(lp);
    }

    private void animateDrawerTo(int target, int dur) {
        if (sheet == null) return;
        final int from = drawerSize();
        int to = Math.max(0, Math.min(drawerFullSize(), target));
        if (from == to) return;
        android.animation.ValueAnimator va = android.animation.ValueAnimator.ofInt(from, to);
        va.setDuration(dur);
        va.setInterpolator(Fx.ease(getContext()));
        va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator an) {
                setDrawerSize((Integer) an.getAnimatedValue());
            }
        });
        va.start();
    }

    /** 松手后落到最近的档：拉满、默认五分之二、或者关掉。 */
    private void settleDrawer(float velocity) {
        int full = drawerFullSize();
        int peek = drawerPeekSize();
        int cur = drawerSize();
        int target;
        /* 竖屏往上拉、横屏往左拉时速度是负的：都算“继续拉大”。 */
        if (velocity > 1100) target = 0;
        else if (velocity < -1100) target = full;
        else {
            int dClose = Math.abs(cur);
            int dPeek = Math.abs(cur - peek);
            int dFull = Math.abs(cur - full);
            if (dFull <= dPeek && dFull <= dClose) target = full;
            else if (dPeek <= dClose) target = peek;
            else target = 0;
        }
        if (target <= 0) {
            closeSheet();
            return;
        }
        animateDrawerTo(target, 200);
    }

    /** 抽屉的拖动：手指按在标题条上就能把整块拉高、压低或推回关闭。 */
    private final class DrawerDrag implements View.OnTouchListener {
        private float startAxis;
        private float startOff;
        private boolean moved;
        private long lastT;
        private float lastAxis;
        private float velocity;

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startAxis = sheetRail ? e.getRawX() : e.getRawY();
                    lastAxis = startAxis;
                    /* 记的是“尺寸”，不是位移：手指往上（往左）走，抽屉就变高（变宽）。 */
                    startOff = drawerSize();
                    moved = false;
                    lastT = e.getEventTime();
                    velocity = 0f;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float axis = sheetRail ? e.getRawX() : e.getRawY();
                    float d = axis - startAxis;
                    if (Math.abs(d) > Ui.dp(a, 3)) moved = true;
                    if (moved) {
                        long t = e.getEventTime();
                        if (t > lastT) velocity = (axis - lastAxis) * 1000f / (t - lastT);
                        lastAxis = axis;
                        lastT = t;
                        int full = drawerFullSize();
                        int size = (int) (startOff - d);
                        /* 拉过头给一点阻尼，松手会弹回去，不会越界把内容拉没。 */
                        if (size > full) size = full + (size - full) / 3;
                        if (size < 0) size = size / 3;
                        setDrawerSize(Math.max(-Ui.dp(a, 24), Math.min(full + Ui.dp(a, 24), size)));
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (moved) settleDrawer(velocity);
                    moved = false;
                    return true;
                default:
                    return true;
            }
        }
    }

    private void buildTabs() {
        tabRow.removeAllViews();
        if ("vpn".equals(audit)) {
            // VPN 是独立分类：只保留分类 / 标签 / 平台 / 来源，标签页只装 VPN 自己的标签。
            if (sheetTab == 1) sheetTab = 0;
            tab(tabRow, L10n.tr(a, "分类", "分類", "Category"), 0);
            tab(tabRow, L10n.tr(a, "标签", "標籤", "Tags"), 3);
            tab(tabRow, L10n.tr(a, "平台", "平台", "Platform"), 2);
            tab(tabRow, L10n.tr(a, "来源", "來源", "Source"), 4);
            return;
        }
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
        boolean spring = SpringStyle.on(a);
        TextView t = Ui.tv(a, label, 13,
                on ? (spring ? SpringStyle.onAccent(a) : p.onPrimary) : p.textSub, on);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(a, 13), Ui.dp(a, 8), Ui.dp(a, 13), Ui.dp(a, 7));
        cell.addView(t);
        if (GlassStyle.on(a)) {
            cell.setBackground(on ? GlassStyle.selection(a, 16) : GlassStyle.row(a, p.primary));
            cell.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
        } else {
            /* 选中页签用整块底色，不再塞一条 MATCH_PARENT 下划线：
               那条线在横向 LinearLayout 里会把每个页签量成整行宽，后面的页签被挤到屏幕外。 */
            cell.setPadding(Ui.dp(a, 1), Ui.dp(a, 1), Ui.dp(a, 1), Ui.dp(a, 1));
            if (spring) {
                cell.setBackground(SpringStyle.fill(a, on ? SpringStyle.accent(a) : Color.TRANSPARENT, 2));
            } else {
                cell.setBackground(Ui.bg(a, on ? p.primary : Color.TRANSPARENT, 9));
            }
        }
        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sheetTab = idx; sheetPage = 0; if (tagSearch != null) tagSearch.setText(""); buildTabs(); fillSheet();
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
        /* 每次打开都按当前设备状态重新对齐：底栏换位置、转屏、系统栏变化都跟得上。 */
        applyDrawerFrame();
        sheet.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        boolean glass = GlassStyle.on(getContext());
        setDrawerSize(0);
        animateDrawerTo(drawerPeekSize(), glass ? 420 : 240);
        scrim.animate().alpha(1f).setDuration(glass ? 360 : 260).start();
    }

    private void closeSheet() {
        if (sheet == null || sheet.getVisibility() != View.VISIBLE) return;
        boolean glass = GlassStyle.on(getContext());
        /* 立刻清模糊，而不是等动画结束；动画被打断时也不会把模糊永久留在页面。 */
        if (glass) GlassBlur.clearBehind(this);
        animateDrawerTo(0, glass ? 280 : 200);
        postDelayed(new Runnable() {
            @Override public void run() {
                if (drawerSize() > 0) return;
                sheet.setVisibility(View.GONE);
                if (GlassStyle.on(getContext())) GlassBlur.clearBehind(PageApps.this);
            }
        }, glass ? 300 : 220);
        scrim.animate().alpha(0f).setDuration(glass ? 300 : 220).withEndAction(new Runnable() {
            @Override public void run() { scrim.setVisibility(View.GONE); }
        }).start();
    }

    /**
     * 标签/分类面板：先亮浮层，再把面板画出来。
     * 面板里每个标签都要查一次计数，八万条库下不再同步硬画，避免点开瞬间卡一下。
     */
    private void fillSheet() {
        if (sheetContent == null) return;
        if (sheetGate != null) {
            sheetGate.progress(L10n.tr(a, "正在加载标签与分类", "正在載入標籤與分類", "Loading tags and categories"),
                    0, Math.max(1, DataStore.get(a).appTotal()));
        }
        post(new Runnable() {
            @Override public void run() {
                fillSheetNow();
                if (sheetGate != null) sheetGate.hide();
            }
        });
    }

    private static final java.util.LinkedHashSet<String> openGroups = new java.util.LinkedHashSet<String>();

    private static final String[] OS_ORDER = {"platform-windows", "platform-android", "platform-ios",
            "platform-macos", "platform-linux", "platform-harmony", "platform-web", "platform-other"};
    private static final String[] THEME_ORDER = {"furry", "theme-anime", "theme-doujin", "theme-fanwork",
            "fantasy", "theme-scifi", "theme-school", "theme-mystery", "theme-supernatural",
            "theme-slice-of-life", "theme-historical", "theme-comedy", "theme-lgbt", "nonfurry"};
    private static final String[] GENRE_ORDER = {"rpg", "action", "puzzle", "adventure", "sim", "vn",
            "horror", "casual", "strategy", "platformer", "music", "sandbox", "multiplayer", "romance",
            "shooter", "racing", "fighting", "sports", "card", "tower-defense", "roguelike", "rhythm",
            "idle", "mmo", "survival", "pixel-art", "voice-work", "3d-model", "asset-pack",
            "tycoon", "dating-sim", "escape-room", "hidden-object", "bullet-hell", "gacha",
            "open-world", "farming", "crafting", "stealth", "battle-royale", "type-general"};
    private static final String[] RATING_ORDER = {"all-ages", "adult", "adult-contains", "adult-optional",
            "adult-low", "adult-unknown"};
    private static final String[] AI_ORDER = {"ai-yes", "ai-no", "ai-other"};
    private static final String[] KIND_ORDER = {"kind-game", "kind-app", "kind-tool", "kind-other"};
    private static final String[] FMT_ORDER = {"fmt-web", "fmt-pc", "fmt-android", "fmt-ios", "fmt-asset",
            "fmt-audio", "fmt-book", "fmt-3d", "fmt-other"};

    /**
     * 筛选面板六个总分类：平台、系统、内容（游戏/应用/工具）、类型、成年性、AI。
     * 默认全部收起，只显示分类名；点开才铺标签，点完按“完成”或点空白处才真正筛选。
     */
    private void fillSheetNow() {
        if (sheetContent == null) return;
        /* 关键修复：面板每次重画都是全新一屏，胶囊编号必须归零。
           以前这两个计数只在翻页时清，收拢任意一组重画后，计数停在 50，
           后面的标签全被“这一页已满”挡掉，于是整面板像被抽空、只能重启才好。 */
        chipSeen = 0;
        chipOnPage = 0;
        sheetPage = 0;
        int oldY = sheetScroll == null ? 0 : sheetScroll.getScrollY();
        sheetContent.removeAllViews();
        String q = tagSearch == null || tagSearch.getText() == null ? ""
                : tagSearch.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);

        LinearLayout summary = Ui.row(a);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        summary.setPadding(Ui.dp(a, 12), Ui.dp(a, 9), Ui.dp(a, 12), Ui.dp(a, 9));
        summary.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 8, p.divider, 1));
        summary.addView(Ui.tv(a, L10n.tr(a, "当前 ", "目前 ", "Current ") + matchCount
                        + L10n.tr(a, " 款", " 款", " apps"), 12.5f, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView reset = Ui.tv(a, L10n.tr(a, "重置", "重設", "Reset"), 12, p.primary, true);
        reset.setPadding(Ui.dp(a, 6), Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4));
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selectedTags.clear(); openGroups.clear();
                applyFilter(); rebuildAuditSegments(); fillSheetNow();
                animateListRefresh();
            }
        });
        summary.addView(reset);
        sheetContent.addView(summary);
        TextView caveat = Ui.tv(a, L10n.tr(a,
                "选好标签后点「完成」，或直接点空白处即可筛选；同一组内多选为「或」，不同组之间为「与」。",
                "選好標籤後點「完成」，或直接點空白處即可篩選；同一組內多選為「或」，不同組之間為「與」。",
                "Tap Done, or tap the empty area, to apply. Tags inside one group are OR-ed; groups are AND-ed."),
                11, p.textSub);
        caveat.setPadding(Ui.dp(a, 3), Ui.dp(a, 6), 0, Ui.dp(a, 2));
        sheetContent.addView(caveat);

        sourceGroup(q);
        fixedGroup("os", L10n.tr(a, "系统 · 装在哪台设备上", "系統 · 裝在哪台裝置上", "System · what it runs on"), OS_ORDER, q);
        fixedGroup("content", L10n.tr(a, "内容 · 游戏还是应用", "內容 · 遊戲還是應用", "Content · game or app"),
                KIND_ORDER, q);
        typeGroup(q);
        fixedGroup("format", L10n.tr(a, "形式 · 拿到的到底是什么", "形式 · 拿到的到底是什麼", "Form · what you actually get"),
                FMT_ORDER, q);
        fixedGroup("rating", L10n.tr(a, "成年性内容", "成年性內容", "Adult content"), RATING_ORDER, q);
        fixedGroup("ai", L10n.tr(a, "是不是 AI 作品", "是不是 AI 作品", "AI-made or not"), AI_ORDER, q);

        sheetContent.setAlpha(0.82f);
        sheetContent.animate().alpha(1f).setDuration(120)
                .setInterpolator(Fx.ease(getContext())).start();
        if (animateSheetOpen) {
            for (int i = 0; i < sheetContent.getChildCount(); i++) {
                View v = sheetContent.getChildAt(i);
                v.setAlpha(0f);
                v.setTranslationY(Ui.dp(a, 7));
                v.animate().alpha(1f).translationY(0f)
                        .setStartDelay(70L + i * 18L)
                        .setDuration(160)
                        .setInterpolator(Fx.ease(getContext()))
                        .start();
            }
        }
        sheetScroll.post(new Runnable() {
            @Override public void run() { sheetScroll.scrollTo(0, oldY); }
        });
    }

    /** 平台组：来源站点，按条目数从多到少。 */
    private void sourceGroup(String q) {
        java.util.List<String> keys = new java.util.ArrayList<String>();
        for (String k : DB().tags.keySet()) {
            if (!k.startsWith("source-")) continue;
            if (DB().tag(k) <= 0) continue;
            keys.add(k);
        }
        java.util.Collections.sort(keys, new java.util.Comparator<String>() {
            @Override public int compare(String x, String y) { return DB().tag(y) - DB().tag(x); }
        });
        groupBody("source", L10n.tr(a, "平台 · 条目来自哪个站点", "平台 · 條目來自哪個站點", "Platform · where it comes from"),
                keys, q);
    }

    /** 类型组：上半是题材（furry、二次元、同人等），下半是玩法。 */
    private void typeGroup(String q) {
        groupHead("type", L10n.tr(a, "类型 · 题材与玩法", "類型 · 題材與玩法", "Type · theme and genre"));
        if (!openGroups.contains("type")) return;
        com.clearblue.furrygamehub.ui.FlowLayout row = flow();
        for (String k : THEME_ORDER) {
            if (DB().tag(k) <= 0) continue;
            if (!matchQ(k, q)) continue;
            addSheetTag(row, k, DB().tag(k), "");
        }
        if (row.getChildCount() > 0) sheetContent.addView(row);
        com.clearblue.furrygamehub.ui.FlowLayout row2 = flow();
        for (String k : GENRE_ORDER) {
            if (DB().tag(k) <= 0) continue;
            if (!matchQ(k, q)) continue;
            addSheetTag(row2, k, DB().tag(k), "");
        }
        if (row2.getChildCount() > 0) sheetContent.addView(row2);
    }

    private void fixedGroup(final String gkey, String title, String[] order, String q) {
        java.util.List<String> keys = new java.util.ArrayList<String>();
        for (String k : order) if (DB().tag(k) > 0 && matchQ(k, q)) keys.add(k);
        groupBody(gkey, title, keys, q);
    }

    private void groupBody(final String gkey, String title, java.util.List<String> keys, String q) {
        if (keys.isEmpty() && q.length() > 0) return;
        groupHead(gkey, title);
        if (!openGroups.contains(gkey)) return;
        com.clearblue.furrygamehub.ui.FlowLayout row = flow();
        for (String k : keys) addSheetTag(row, k, DB().tag(k), "");
        if (row.getChildCount() > 0) sheetContent.addView(row);
    }

    /** 一条可点的分类标题：左边名字，右边已选数量和展开箭头；默认收起。 */
    private void groupHead(final String gkey, String title) {
        boolean open = openGroups.contains(gkey);
        int sel = 0;
        for (String t : selectedTags) if (gkey.equals(AppDb.tagGroup(t))) sel++;
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 6));
        View bar = new View(a);
        bar.setBackground(Ui.bg(a, p.primary, 2));
        row.addView(bar, new LinearLayout.LayoutParams(Ui.dp(a, 3), Ui.dp(a, 13)));
        row.addView(Ui.hspacer(a, 7));
        row.addView(Ui.tv(a, title, 13.5f, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (sel > 0) {
            TextView badge = Ui.tv(a, L10n.tr(a, "已选 ", "已選 ", "") + sel
                    + L10n.tr(a, " 个", " 個", ""), 11, p.primary, true);
            row.addView(badge);
        }
        row.addView(Ui.hspacer(a, 6));
        row.addView(Ui.tv(a, open ? "▾" : "▸", 14, p.textSub, true));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!openGroups.remove(gkey)) openGroups.add(gkey);
                fillSheetNow();
            }
        });
        sheetContent.addView(row);
        if (!GlassStyle.on(a)) {
            View line = new View(a);
            line.setBackground(Ui.bg(a, p.divider, 0));
            sheetContent.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
        }
    }

    private boolean matchQ(String key, String q) {
        if (q == null || q.length() == 0) return true;
        String label = Pages.tagLabel(a, key).toString().toLowerCase(java.util.Locale.ROOT);
        return key.toLowerCase(java.util.Locale.ROOT).contains(q) || label.contains(q);
    }

    private void addTagGroup(String prefix, String title, String q) {
        List<String> keys = new ArrayList<String>();
        /* 标签清单来自打包时算好的 tag_count 表，不再全表扫 8 万条。 */
        for (String k : DB().tags.keySet()) {
            if (!k.startsWith(prefix)) continue;
            if (DB().tag(k) <= 0) continue;
            keys.add(k);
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
            int n = "vpn".equals(audit) ? countVpnTag(k) : countTag(k);
            if (n == 0) continue;
            addSheetTag(row, k, n, q);
        }
        addChipRow(row);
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
        addChipRow(row);
    }

    private void section(String title) {
        pendingSection = title;
    }

    /** 把挂起的标题真正放进面板；同一页里没胶囊跟上的标题直接丢掉。 */
    private void commitSection() {
        if (pendingSection == null) return;
        String title = pendingSection;
        pendingSection = null;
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

    /**
     * 面板已改为折叠分组 + 自动换行，不再分页。
     * 这里一律放行，只做计数，避免再出现“超过 50 个标签后面的全不显示”。
     */
    private boolean takeChipSlot() {
        chipSeen++;
        chipOnPage++;
        return true;
    }

    /** 一行胶囊只有真装进东西才加进面板，空行不留间距。 */
    private void addChipRow(LinearLayout row) {
        if (row.getChildCount() == 0) return;
        commitSection();
        sheetContent.addView(hscroll(row));
    }

    /** 标签容器：宽度有多少用多少，装不下就换行，不要横向滚动条。 */
    private com.clearblue.furrygamehub.ui.FlowLayout flow() {
        com.clearblue.furrygamehub.ui.FlowLayout f =
                new com.clearblue.furrygamehub.ui.FlowLayout(a, Ui.dp(a, 7), Ui.dp(a, 7));
        return f;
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
        if (!takeChipSlot()) return;
        boolean on;
        if ("audit".equals(group)) on = key.equals(audit);
        else if ("kind".equals(group)) on = key.equals(kind);
        else if ("rating".equals(group)) on = key.equals(rating);
        else if ("platform".equals(group)) on = key.equals(platform);
        else if ("tag".equals(group)) on = !"all".equals(key) && selectedTags.contains(key);
        else on = key.equals(cat);
        LinearLayout c = Pages.tagChip(a, p, key, label, count, on, true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("audit".equals(group)) audit = key;
                else if ("kind".equals(group)) kind = key;
                else if ("rating".equals(group)) rating = key;
                else if ("platform".equals(group)) platform = key;
                else if ("tag".equals(group)) {
                    if ("all".equals(key)) selectedTags.clear();
                    else if (selectedTags.contains(key)) selectedTags.remove(key);
                    else selectedTags.add(key);
                }
                else cat = key;
                applyFilter(); rebuildAuditSegments(); fillSheet();
                animateListRefresh();
            }
        });
        row.addView(c);
        row.addView(Ui.hspacer(a, 7));
    }

    private void addSheetTag(ViewGroup row, final String key, int count, String q) {
        if (q.length() > 0 && !key.toLowerCase(java.util.Locale.ROOT).contains(q)
                && !Pages.tagLabel(a, key).toString().toLowerCase(java.util.Locale.ROOT).contains(q)) return;
        boolean on = selectedTags.contains(key);
        LinearLayout c = Pages.tagChip(a, p, key, Pages.tagLabel(a, key), count, on, true);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* 只改选择，不立刻查询；等“完成”或点空白处再统一筛，避免每点一个标签就重扫全库。 */
                if (selectedTags.contains(key)) selectedTags.remove(key); else selectedTags.add(key);
                fillSheetNow();
            }
        });
        c.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                boolean now = HiddenTags.toggle(a, key);
                Toast.makeText(a, now
                        ? L10n.tr(a, "已隐藏标签：", "已隱藏標籤：", "Hidden tag: ") + Pages.tagLabel(a, key)
                        : L10n.tr(a, "已恢复标签：", "已恢復標籤：", "Restored tag: ") + Pages.tagLabel(a, key),
                        Toast.LENGTH_SHORT).show();
                applyFilter(); fillSheet();
                return true;
            }
        });
        row.addView(c);
        if (!(row instanceof com.clearblue.furrygamehub.ui.FlowLayout)) row.addView(Ui.hspacer(a, 7));
    }

    private void refreshSheetCounts() {
        if (sheet != null && sheet.getVisibility() == View.VISIBLE) fillSheet();
    }

    /** 切换筛选时让列表轻微上浮淡入，不再「啪」地瞬间换一屏。 */
    /** 顶部审核范围跟随页面左右滑动：左滑下一段，右滑上一段。 */
    private void switchAudit(int direction) {
        String[] order = {"all", "reviewed", "pending", "vpn"};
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
    private int vpnCache = -1;

    private int countVpn() {
        return DB().vpn;
    }

    private AppDb.Stats DB() { return DataStore.get(a).db().stats(); }

    private int countAudit(boolean reviewed) {
        return reviewed ? DB().reviewed : DB().pending;
    }

    /** 搜索词和条目内容不变时没必要反复拼标签、反复转小写。 */
    private String searchHay(DataStore.Software s) {
        String key = qScope;
        String cached = searchHayCache.get(s);
        if (cached != null && cached.startsWith(key + "\u0001")) return cached.substring(key.length() + 1);
        /* 搜索范围由用户自己挑：名称 / 简介 / 标签 / 全部。默认只搜名称，
           搜「简介」就只翻简介，别一搜带出一大片不相关的条目。 */
        StringBuilder b = new StringBuilder();
        if ("name".equals(key) || "all".equals(key)) b.append(s.name == null ? "" : s.name).append(' ');
        if ("desc".equals(key) || "all".equals(key)) b.append(s.desc == null ? "" : s.desc).append(' ');
        if ("tag".equals(key) || "all".equals(key)) {
            for (String t : s.tags) if (t != null) b.append(t).append(' ');
            if (s.category != null) b.append(s.category).append(' ');
        }
        String value = b.toString().toLowerCase(Locale.ROOT);
        searchHayCache.put(s, key + "\u0001" + value);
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
        return DB().tag(Pages.canonicalTag(tag));
    }

    private int countCat(String key) {
        /* 空库或纯标签型分类才走实查；普通分类继续用库里预置好的计数，点开面板不卡。 */
        if ("anime".equals(key) || "doujin".equals(key) || "fanwork".equals(key)
                || "other".equals(key) || "none".equals(key)) {
            return countLiveCat(key);
        }
        return DB().cat(key);
    }

    private int countLiveCat(String key) {
        Integer hit = liveCatCache.get(key);
        if (hit != null) return hit;
        try {
            AppDb.Filter f = new AppDb.Filter();
            f.cat = key;
            if ("vpn".equals(audit)) f.audit = "vpn";
            int n = DataStore.get(a).db().count(f);
            liveCatCache.put(key, n);
            return n;
        } catch (Throwable t) {
            AppLog.add("CAT", "count " + key + " failed: " + t);
            return 0;
        }
    }

    private int countKind(String key) {
        if (!"nonfurry".equals(key)) return countTag(key);
        try {
            AppDb.Filter f = new AppDb.Filter();
            f.kind = key;
            if ("vpn".equals(audit)) f.audit = "vpn";
            return DataStore.get(a).db().count(f);
        } catch (Throwable t) {
            AppLog.add("CAT", "count kind " + key + " failed: " + t);
            return 0;
        }
    }

    private boolean filtersOn() {
        return !"all".equals(audit) || !"all".equals(platform) || !"all".equals(cat)
                || !"all".equals(kind) || !"all".equals(rating)
                || !selectedTags.isEmpty();
    }

    /** 把当前筛选/搜索条件翻译成一次 SQLite 条件对象。 */
    private AppDb.Filter buildFilter() {
        AppDb.Filter f = new AppDb.Filter();
        f.q = query == null ? "" : query.trim();
        f.audit = audit;
        f.cat = cat;
        f.platform = platform;
        f.kind = kind;
        f.rating = rating;
        f.sort = sort;
        f.batch = DataStore.get(a).latestBatch();
        f.tags.addAll(selectedTags);
        f.hidden.addAll(HiddenTags.list(a));
        return f;
    }

    /** 页号 -> 它落在哪个 5000 条窗口里。 */
    private int windowStartOf(int page) {
        return (page * PAGE_SIZE / WINDOW) * WINDOW;
    }

    /** 后台取一个窗口（最多 5000 条）；搜索模式从打分结果里切片，普通模式查 SQL。 */
    private List<DataStore.Software> fetchWindow(int from) {
        List<DataStore.Software> out = new ArrayList<DataStore.Software>();
        List<DataStore.Software> src = searchMatches;
        if (src != null) {
            int to = Math.min(from + WINDOW, src.size());
            for (int i = Math.max(0, from); i < to; i++) out.add(src.get(i));
        } else {
            out.addAll(DataStore.get(a).db().page(filter, from, WINDOW));
        }
        return out;
    }

    /** 当前页的 50 条，从窗口里切；窗口不覆盖这一页时由调用方先换窗。 */
    private void slicePage(int page) {
        /* 先在新表里装好 50 条，再整体替换引用：列表在滚动中不会读到“已清空未填充”的中间态。 */
        List<DataStore.Software> next = new ArrayList<DataStore.Software>(PAGE_SIZE);
        int from = page * PAGE_SIZE - windowStart;
        int to = Math.min(from + PAGE_SIZE, windowItems.size());
        for (int i = Math.max(0, from); i < to && next.size() < PAGE_SIZE; i++) {
            if (i >= 0) next.add(windowItems.get(i));
        }
        shown = next;
    }

    /** 换窗：旧窗口整块丢掉，再装新的，任何时刻内存里只有一份 5000 条。 */
    private void switchWindow(final int page, final boolean animate) {
        if (loadingWindow) return;
        loadingWindow = true;
        final int start = windowStartOf(page);
        final int token = filterToken;
        if (gate != null) {
            /* 这里只说“第几页、每页 50 条”，不再把整批 5000 条的条数当进度显示，
               否则很容易被看成“一页装了 5000 条”。 */
            gate.show(L10n.tr(a, "正在加载第 " + (page + 1) + " 页 · 每页 50 条",
                    "正在載入第 " + (page + 1) + " 頁 · 每頁 50 條", "Loading page " + (page + 1) + " · 50 per page"));
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final List<DataStore.Software> data = fetchWindow(start);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        loadingWindow = false;
                        if (token != filterToken) return;
                        windowItems.clear();
                        windowItems.addAll(data);
                        windowStart = start;
                        slicePage(page);
                        pageNo = page;
                        if (gate != null) gate.hide();
                        if (!animate || list == null) {
                            if (adapter != null) adapter.notifyDataSetChanged();
                            syncPager();
                            return;
                        }
                        list.animate().cancel();
                        list.setAlpha(0f);
                        list.animate().alpha(1f).setDuration(180)
                                .setInterpolator(Fx.ease(getContext())).start();
                        if (adapter != null) adapter.notifyDataSetChanged();
                        list.setSelection(0);
                        syncPager();
                    }
                });
            }
        }, "furry-window").start();
    }

    /** 筛选/切换：先出"正在加载"浮层，后台算命中数并取第一批，回来再铺列表。 */
    private void applyFilter() {
        final String q = query == null ? "" : query.trim();
        /* “新增”是批次视图；一旦搜索或点了分类/审核/平台/标签，必须回到全库，
           否则已审条目会被 addedRank 过滤掉，看起来像内容被删了。 */
        if ("new".equals(sort) && (filtersOn() || q.length() > 0)) sort = "default";
        filter = buildFilter();
        saveFilters();
        final AppDb.Filter f = filter;
        final int token = ++filterToken;
        pageNo = 0;
        scrollPos = 0;
        windowStart = -1;
        windowItems.clear();
        if (gate != null) {
            gate.show(L10n.tr(a, "正在筛选应用库 · 每页 50 条", "正在篩選應用庫 · 每頁 50 條",
                    "Filtering library · 50 per page"));
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                int count;
                List<DataStore.Software> keep = null;
                if (q.length() > 0) {
                    /* 搜索：SQL 先粗筛（最多 1200 条），再用模糊打分排序，兼顾相关度和规模。 */
                    List<DataStore.Software> cand = DataStore.get(a).db().searchCandidates(f, 1200);
                    final IdentityHashMap<DataStore.Software, Integer> scores =
                            new IdentityHashMap<DataStore.Software, Integer>();
                    keep = new ArrayList<DataStore.Software>();
                    for (DataStore.Software sw : cand) {
                        int rank = SmartSearch.score(q, searchHay(sw));
                        if (rank <= 0) continue;
                        scores.put(sw, rank);
                        keep.add(sw);
                    }
                    final Collator col = Collator.getInstance(Locale.CHINA);
                    final IdentityHashMap<DataStore.Software, Integer> sc = scores;
                    Collections.sort(keep, new Comparator<DataStore.Software>() {
                        @Override public int compare(DataStore.Software x, DataStore.Software y) {
                            int sx = sc.containsKey(x) ? sc.get(x) : 0;
                            int sy = sc.containsKey(y) ? sc.get(y) : 0;
                            if (sx != sy) return sy - sx;
                            return col.compare(x.name == null ? "" : x.name, y.name == null ? "" : y.name);
                        }
                    });
                    count = keep.size();
                } else {
                    count = DataStore.get(a).db().count(f);
                }
                final int total = count;
                final List<DataStore.Software> keepList = keep;
                final List<DataStore.Software> first = new ArrayList<DataStore.Software>();
                if (keepList != null) {
                    int to = Math.min(WINDOW, keepList.size());
                    for (int i = 0; i < to; i++) first.add(keepList.get(i));
                } else {
                    first.addAll(DataStore.get(a).db().page(f, 0, WINDOW));
                }
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (token != filterToken) return;
                        try {
                            applyFilterUi(total, first, keepList, q);
                        } catch (Throwable t) {
                            AppLog.add("UI", "apply filter ui failed: " + t);
                        }
                    }
                });
                } catch (Throwable t) {
                    AppLog.add("FILTER", "query failed: " + t);
                }
            }
        }, "furry-filter").start();
    }

    /** 数据回来后的界面部分：填列表、写计数、恢复浮层。 */
    private void applyFilterUi(int total, List<DataStore.Software> first,
                               List<DataStore.Software> keep, String q) {
        searchMatches = keep;
        matchCount = total;
        shown.clear();
        healthCache.clear();
        windowItems.clear();
        windowItems.addAll(first);
        windowStart = 0;
        slicePage(0);
        pageNo = 0;
        if (empty != null) {
            empty.setText(filtersOn() ? R.string.apps_empty : R.string.apps_empty);
            empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
            if (shown.isEmpty() && q != null && q.length() > 0) {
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
        final int all = DataStore.get(a).appTotal();
        if (countLine != null && "vpn".equals(audit)) {
            countLine.setText(L10n.tr(a,
                    "VPN " + countVpn() + " 款 · 免费 " + countVpnTag("vpn-free") + " / 广告 " + countVpnTag("vpn-ads")
                            + " / 付费 " + countVpnTag("vpn-paid") + " · 国内可下 " + countVpnTag("cn-yes")
                            + " / 不可下 " + countVpnTag("cn-no") + " · 当前 " + matchCount,
                    "VPN " + countVpn() + " 款 · 免費 " + countVpnTag("vpn-free") + " / 廣告 " + countVpnTag("vpn-ads")
                            + " / 付費 " + countVpnTag("vpn-paid") + " · 國內可下 " + countVpnTag("cn-yes")
                            + " / 不可下 " + countVpnTag("cn-no") + " · 目前 " + matchCount,
                    countVpn() + " VPNs · free " + countVpnTag("vpn-free") + " / ads " + countVpnTag("vpn-ads")
                            + " / paid " + countVpnTag("vpn-paid") + " · CN available " + countVpnTag("cn-yes")
                            + " / unavailable " + countVpnTag("cn-no") + " · " + matchCount() + " shown"));
        } else if (countLine != null) {
            /* 计数行说清楚“总共有多少款、按每页 50 条一共分成多少页”，
               避免把 5000 条的预取窗口误读成一页的容量。 */
            int pages = Math.max(1, (matchCount + PAGE_SIZE - 1) / PAGE_SIZE);
            countLine.setText(L10n.tr(a,
                    "共 " + all + " 款 · 当前 " + matchCount() + " 款 · 共 " + pages + " 页（每页 50 条）"
                            + " · 人工复核 " + countAudit(true) + " · 自动收录 " + countAudit(false),
                    "共 " + all + " 款 · 目前 " + matchCount() + " 款 · 共 " + pages + " 頁（每頁 50 條）"
                            + " · 人工複核 " + countAudit(true) + " · 自動收錄 " + countAudit(false),
                    all + " apps · " + matchCount() + " shown · " + pages + " pages (50 per page)"
                            + " · manually checked " + countAudit(true) + " · auto-collected " + countAudit(false)));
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
        if (adapter != null) adapter.notifyDataSetChanged();
        if (list != null && !shown.isEmpty()) list.setSelection(0);
        syncPager();
        refreshSelectedBar();
        if (gate != null) gate.hide();
    }

    private int matchCount() { return matchCount; }

    /** 分类 key 直接对应显示名，避免再走一遍中文名称猜测。 */
    private String catLabelKey(String key) {
        if ("game".equals(key)) return a.getString(R.string.cat_game);
        if ("tool".equals(key)) return a.getString(R.string.cat_tool);
        if ("special".equals(key)) return a.getString(R.string.cat_special);
        if ("social".equals(key)) return a.getString(R.string.cat_social);
        if ("trade".equals(key)) return a.getString(R.string.cat_trade);
        if ("resource".equals(key)) return a.getString(R.string.cat_resource);
        if ("other".equals(key)) return a.getString(R.string.cat_other);
        return a.getString(R.string.cat_none);
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) {
            return position >= 0 && position < shown.size() ? shown.get(position) : null;
        }
        @Override public long getItemId(int position) {
            DataStore.Software s = position >= 0 && position < shown.size() ? shown.get(position) : null;
            return s == null ? 0 : s.id;
        }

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

            if (position < 0 || position >= shown.size()) {
                /* 滚动与换页交错时可能拿到已失效的位置：给一个 1dp 占位行，绝不让它抛出去。 */
                View pad = new View(a);
                pad.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
                return pad;
            }
            DataStore.Software s = shown.get(position);
            if (h.lastItem != s) {
                Fx.resetReveal(convertView);
                h.lastItem = s;
            }
            /* 取不到官方图标时统一落默认图标占位：不冒充官方图，也不把这一格隐藏，
               否则新批次里个别没图的条目会让整列行高参差。 */
            Ui.icon(h.icon, s.iconRes == null ? "" : s.iconRes);
            h.icon.setVisibility(View.VISIBLE);
            h.iconSpace.setVisibility(View.VISIBLE);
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
            if (s.desc != null && s.desc.length() > 0) { h.desc.setText(s.desc); h.desc.setVisibility(View.VISIBLE); }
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
            h.badge.setVisibility(SeenStore.isSeen(a, DetailActivity.TYPE_APP, s.id) ? View.GONE : View.VISIBLE);
            final DataStore.Software item = s;
            View.OnClickListener open = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    DetailActivity.open(a, DetailActivity.TYPE_APP, (int) item.id, item.id, item.name);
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

    /* ── 搜索范围：名称 / 简介 / 标签 / 全部，用户点一下就能换 ── */

    private String hintForScope() {
        if ("desc".equals(qScope)) return L10n.tr(a, "搜索应用简介", "搜尋應用簡介", "Search descriptions");
        if ("tag".equals(qScope)) return L10n.tr(a, "搜索标签或分类", "搜尋標籤或分類", "Search tags or category");
        if ("all".equals(qScope)) return L10n.tr(a, "名称、简介、标签一起搜", "名稱、簡介、標籤一起搜", "Search everything");
        return L10n.tr(a, "搜索应用名称", "搜尋應用名稱", "Search app name");
    }

    private String scopeLabel() {
        if ("desc".equals(qScope)) return L10n.tr(a, "简介", "簡介", "Desc");
        if ("tag".equals(qScope)) return L10n.tr(a, "标签", "標籤", "Tag");
        if ("all".equals(qScope)) return L10n.tr(a, "全部", "全部", "All");
        return L10n.tr(a, "名称", "名稱", "Name");
    }

    private void scopeSheet(final TextView scopeBtn) {
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "这张搜索搜哪里", "這個搜尋搜哪裡", "Where should the search look")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "选好之后输入关键词，只在这个范围里找，不会一搜带出一大片。",
                "選好之後輸入關鍵詞，只在這個範圍裡找，不會一搜帶出一大片。",
                "Pick a field, then type; only that field is searched.")));
        final String[] keys = {"name", "desc", "tag", "all"};
        final String[] labels = {
                L10n.tr(a, "应用名称", "應用名稱", "App name"),
                L10n.tr(a, "简介内容", "簡介內容", "Description"),
                L10n.tr(a, "标签与分类", "標籤與分類", "Tags and category"),
                L10n.tr(a, "全部（名字、简介、标签一起）", "全部（名字、簡介、標籤一起）", "Everything")
        };
        final String[] subs = {
                L10n.tr(a, "找具体某个游戏、工具的名字", "找具體某個遊戲、工具的名字", "Find a specific title"),
                L10n.tr(a, "只在简介里写的词，比如某种玩法", "只在簡介裡寫的詞，比如某種玩法", "Words that only appear in descriptions"),
                L10n.tr(a, "按类型、平台、内容分级找", "按類型、平台、內容分級找", "Search by type, platform or rating"),
                L10n.tr(a, "不确定在哪就选这个，命中会多一些", "不確定在哪就選這個，命中會多一些", "When unsure; matches more")
        };
        for (int i = 0; i < keys.length; i++) {
            final String k = keys[i];
            LinearLayout row = Sheet.choice(a, p, labels[i], k.equals(qScope));
            TextView sub = Ui.tv(a, subs[i], 11f, p.textSub);
            sub.setPadding(Ui.dp(a, 26), 0, 0, Ui.dp(a, 8));
            body.addView(row);
            body.addView(sub);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    qScope = k;
                    searchHayCache.clear();
                    if (scopeBtn != null) scopeBtn.setText(scopeLabel());
                    if (searchBox != null) searchBox.setHint(hintForScope());
                    saveFilters();
                    Sheet.dismissTop(a);
                    applyFilter();
                }
            });
        }
        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "取消", "取消", "Cancel"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(a); }
        });
        body.addView(close);
        Sheet.show(a, p, body);
    }

}
