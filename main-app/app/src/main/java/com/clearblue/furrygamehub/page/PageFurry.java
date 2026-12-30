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
import android.app.Dialog;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * furry 网站页：国内 / 外国两部分；外国部分每次启动后首次进入先弹访问提醒（关闭按钮 2 秒后出现）。
 * 条目点击进入该站点自己的详情页，简介、访问入口与复制链接都在详情页内。
 */
public class PageFurry extends FrameLayout {

    private final Activity a;
    private final Palette p;
    private final DataStore d;

    private final List<DataStore.FurrySite> current = new ArrayList<DataStore.FurrySite>();
    /** 每个站点在整库里的全局序号：过滤/分段之后仍然按它定位，不靠列表位置。 */
    private final java.util.IdentityHashMap<DataStore.FurrySite, Integer> idxOf =
            new java.util.IdentityHashMap<DataStore.FurrySite, Integer>();
    /** 当前已经放到列表里的条数：146/85 条一次全建太浪费，按段往后追加。 */
    /** 一页 30 条，固定分页条钉在搜索框下面：不再靠"滑到底自动追加"，页码看得见、也随时能跳。 */
    private static final int PAGE = 30;
    private int pageNo = 0;
    private TextView pagerPrev;
    private TextView pagerNext;
    private TextView pagerTotal;
    private EditText pagerInput;
    private String query = "";

    private static int section = 0;
    private static int scrollPos = 0;

    static void resetMemory() {
        section = 0;
        scrollPos = 0;
    }

    private LinearLayout tabs;
    private ListView list;
    private EmptyStateView empty;
    private Adapter adapter;
    private SearchEditText search;

    public PageFurry(Activity a, Palette p, LayoutCfg cfg, Pages.Host host) {
        super(a);
        this.a = a;
        this.p = p;
        this.d = DataStore.get(a);

        boolean glass = GlassStyle.on(a);
        boolean spring = SpringStyle.on(a);
        LinearLayout root = Ui.col(a);
        root.setPadding(Ui.dp(a, glass ? 18 : spring ? Math.max(16, cfg.pad * 0.86f) : cfg.pad)
                        + (cfg.rail ? 0 : SystemBars.left()),
                Ui.dp(a, glass ? 14 : spring ? 8 : cfg.pad * 0.8f) + SystemBars.top(),
                Ui.dp(a, glass ? 18 : spring ? 16 : cfg.pad) + (cfg.rail ? 0 : SystemBars.right()),
                Ui.dp(a, glass ? 104 : 0));
        if (spring) {
            SpringPages.header(a, p, root,
                    a.getString(R.string.furry_title), a.getString(R.string.furry_subtitle));
        } else if (glass) {
            GlassPages.header(a, p, root,
                    a.getString(R.string.furry_title), a.getString(R.string.furry_subtitle));
        } else {
            root.addView(Ui.tv(a, a.getString(R.string.furry_title), 27, p.text, true));
            root.addView(Ui.tv(a, a.getString(R.string.furry_subtitle), 13, p.textSub));
        }

        tabs = Ui.row(a);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(a, 12);
        root.addView(tabs, tp);
        root.addView(Ui.spacer(a, 10));

        /* 搜索框：站点多的时候按名称/简介/链接找，比一路滑到底快得多。
           横屏窄高时搜索框被挤成一条 —— 这里给最小宽度，不允许被压到看不见字。 */
        search = new SearchEditText(a);
        search.setSingleLine(true);
        search.setTextSize(13.5f);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setHint(L10n.tr(a, "搜索站点：名称 / 简介 / 链接", "搜尋站點：名稱 / 簡介 / 連結",
                "Search sites: name, intro, link"));
        search.setBackground(glass ? GlassStyle.row(a, p.primary)
                : spring ? SpringStyle.fill(a, SpringStyle.surfaceAlt(a), 0)
                : Ui.bgStroke(a, p.surfaceAlt, 9, p.divider, 1));
        search.setPadding(Ui.dp(a, 13), Ui.dp(a, 9), Ui.dp(a, 10), Ui.dp(a, 9));
        search.setMinWidth(Ui.dp(a, 120));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 42));
        sp.topMargin = Ui.dp(a, 2);
        root.addView(search, sp);
        root.addView(Ui.spacer(a, 8));
        SearchBox.fix(a, search);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int st, int cnt, int af) {}
            @Override public void onTextChanged(CharSequence c, int st, int b, int cnt) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                setQuery(e == null ? "" : e.toString().trim());
            }
        });

        buildPager(root);

        list = new ListView(a);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setBackgroundColor(Color.TRANSPARENT);
        list.setVerticalScrollBarEnabled(false);
        list.setItemsCanFocus(false);
        /* 行的底色由行自己画，按压反馈交给列表 selector，行本身保持不可点 */
        list.setSelector(Ui.pressRipple(a, p, 12));
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setSelection(scrollPos);
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int st) {}
            @Override public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                scrollPos = first;
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View v, int pos, long id) {
                int real = pageNo * PAGE + pos;
                if (real < 0 || real >= current.size()) return;
                DataStore.FurrySite s = current.get(real);
                Integer gi = idxOf.get(s);
                DetailActivity.open(PageFurry.this.a, DetailActivity.TYPE_FURRY,
                        gi == null ? 0 : gi.intValue(), s.name);
            }
        });

        FrameLayout listBox = new FrameLayout(a);
        LinePullRefresh refresh = new LinePullRefresh(a, p, list);
        listBox.addView(refresh, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        empty = new EmptyStateView(a, p);
        empty.setText(R.string.furry_empty);
        empty.setVisibility(View.GONE);
        listBox.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(listBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        addView(root, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildTabs();
        setSection(section);
    }

    /**
     * 固定分页条：钉在搜索框下面，页数、当前页与「上一页 / 下一页 / 跳」始终在视野里。
     * 原先滑到底自动追加，一超出屏幕就看不出还有多少内容，也翻不到下一页。
     */
    private void buildPager(LinearLayout root) {
        LinearLayout bar = Ui.row(a);
        bar.setGravity(Gravity.CENTER);
        pagerPrev = pagerButton("‹");
        pagerPrev.setContentDescription(L10n.tr(a, "上一页", "上一頁", "Previous page"));
        pagerPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goPage(pageNo - 1); }
        });
        bar.addView(pagerPrev);

        pagerInput = new EditText(a);
        pagerInput.setSingleLine(true);
        pagerInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        pagerInput.setGravity(Gravity.CENTER);
        pagerInput.setTextSize(13);
        pagerInput.setTextColor(p.text);
        pagerInput.setHintTextColor(p.textSub);
        pagerInput.setSelectAllOnFocus(true);
        pagerInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        pagerInput.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 7, p.divider, 1));
        pagerInput.setPadding(Ui.dp(a, 3), 0, Ui.dp(a, 3), 0);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 34));
        ip.leftMargin = Ui.dp(a, 6);
        ip.rightMargin = Ui.dp(a, 4);
        bar.addView(pagerInput, ip);
        pagerInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    jumpToPage();
                    return true;
                }
                return false;
            }
        });

        pagerTotal = Ui.tv(a, "", 12, p.textSub, false);
        pagerTotal.setGravity(Gravity.CENTER);
        pagerTotal.setSingleLine(true);
        pagerTotal.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(pagerTotal, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34)));

        pagerNext = pagerButton("›");
        pagerNext.setContentDescription(L10n.tr(a, "下一页", "下一頁", "Next page"));
        pagerNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goPage(pageNo + 1); }
        });
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34));
        np.leftMargin = Ui.dp(a, 4);
        bar.addView(pagerNext, np);

        TextView jump = pagerButton(L10n.tr(a, "跳", "跳", "Go"));
        jump.setContentDescription(L10n.tr(a, "跳到输入的页码", "跳到輸入的頁碼", "Go to page"));
        jump.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { jumpToPage(); }
        });
        LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34));
        jp.leftMargin = Ui.dp(a, 4);
        bar.addView(jump, jp);

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFillViewport(true);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        hs.addView(bar, new android.widget.HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 34)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 40));
        bp.topMargin = Ui.dp(a, 6);
        root.addView(hs, bp);
        syncPager();
    }

    private TextView pagerButton(CharSequence text) {
        TextView t = Ui.tv(a, text, 13, p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0);
        t.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bgStroke(a, p.surfaceAlt, 7, p.divider, 1));
        t.setClickable(true);
        return t;
    }

    private int pageCount() {
        return Math.max(1, (current.size() + PAGE - 1) / PAGE);
    }

    private void syncPager() {
        if (pagerPrev == null || pagerNext == null || pagerTotal == null) return;
        int total = pageCount();
        if (pageNo >= total) pageNo = total - 1;
        if (pageNo < 0) pageNo = 0;
        boolean any = !current.isEmpty();
        pagerPrev.setEnabled(any && pageNo > 0);
        pagerPrev.setAlpha(any && pageNo > 0 ? 1f : 0.35f);
        pagerNext.setEnabled(any && pageNo + 1 < total);
        pagerNext.setAlpha(any && pageNo + 1 < total ? 1f : 0.35f);
        pagerTotal.setText(" / " + total + L10n.tr(a, " 页", " 頁", " p"));
        if (pagerInput != null) {
            pagerInput.setText(String.valueOf(pageNo + 1));
            pagerInput.setSelection(pagerInput.length());
        }
    }

    private void jumpToPage() {
        if (pagerInput == null) return;
        String raw = pagerInput.getText().toString().trim();
        if (raw.length() == 0) { syncPager(); return; }
        int n;
        try { n = Integer.parseInt(raw); } catch (Exception e) { syncPager(); return; }
        goPage(n - 1);
        pagerInput.clearFocus();
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(pagerInput.getWindowToken(), 0);
    }

    private void goPage(int target) {
        int total = pageCount();
        int t = Math.max(0, Math.min(total - 1, target));
        if (t == pageNo) { syncPager(); return; }
        pageNo = t;
        scrollPos = 0;
        if (adapter != null) adapter.notifyDataSetChanged();
        if (list != null) {
            list.setSelection(0);
            Fx.revealOnScroll(list, LocaleHelper.animFactor(a));
        }
        syncPager();
    }

    private void buildTabs() {
        tabs.removeAllViews();
        String[] labels = {a.getString(R.string.tab_domestic), a.getString(R.string.tab_foreign)};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout c = Pages.chip(a, p, labels[i], i == section);
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setSection(idx);
                }
            });
            tabs.addView(c);
            tabs.addView(Ui.hspacer(a, 8));
        }
    }

    private void setSection(int idx) {
        section = idx;
        buildTabs();
        /* 全局序号表：过滤和分段都会打乱列表位置，详情页要的还是整库里的那一条 */
        idxOf.clear();
        int base = idx == 0 ? 0 : d.domestic.size();
        List<DataStore.FurrySite> src = idx == 0 ? d.domestic : d.foreign;
        for (int i = 0; i < src.size(); i++) idxOf.put(src.get(i), Integer.valueOf(base + i));
        applyQuery(src);
        Fx.revealOnScroll(list, LocaleHelper.animFactor(a));
        if (current.isEmpty()) {
            empty.setText(query.length() == 0 ? a.getString(R.string.furry_empty)
                    : L10n.tr(a, "没搜到「" + query + "」相关的站点", "沒搜到「" + query + "」相關的站點",
                    "No sites match \"" + query + "\""));
        }
        empty.setVisibility(current.isEmpty() ? View.VISIBLE : View.GONE);
        if (current.isEmpty()) {
            empty.randomize();
            empty.setAction(idx == 0 ? L10n.tr(a, "切换到外国站点", "切換到國外站點", "Switch to overseas sites") : L10n.tr(a, "切换到国内站点", "切換到國內站點", "Switch to domestic sites"), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    setSection(1 - section);
                }
            });
        } else {
            empty.hideAction();
        }
        if (idx == 1 && !MainActivity.foreignWarned) {
            MainActivity.foreignWarned = true;
            warningDialog();
        }
    }

    /** 按当前关键字过滤本段站点，并回到第一段。 */
    private void applyQuery(List<DataStore.FurrySite> src) {
        current.clear();
        String q = query == null ? "" : query.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < src.size(); i++) {
            DataStore.FurrySite s = src.get(i);
            if (q.length() == 0) {
                current.add(s);
                continue;
            }
            String hay = (nz(s.name) + " " + nz(s.desc) + " " + nz(s.en) + " " + nz(s.link))
                    .toLowerCase(java.util.Locale.ROOT);
            if (hay.contains(q)) current.add(s);
        }
        pageNo = 0;
        scrollPos = 0;
        adapter.notifyDataSetChanged();
        syncPager();
        if (list != null && q.length() > 0) list.setSelection(0);
    }

    /** 搜索框改一个字就重排一次；空字符串等于恢复整段。 */
    private void setQuery(String q) {
        String v = q == null ? "" : q.trim();
        if (v.equals(query)) return;
        query = v;
        List<DataStore.FurrySite> src = section == 0 ? d.domestic : d.foreign;
        applyQuery(src);
        empty.setText(query.length() == 0 ? getContext().getString(R.string.furry_empty)
                : L10n.tr(a, "没搜到「" + query + "」相关的站点", "沒搜到「" + query + "」相關的站點",
                "No sites match \"" + query + "\""));
        empty.setVisibility(current.isEmpty() ? View.VISIBLE : View.GONE);
        empty.hideAction();
    }

    private void warningDialog() {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, a.getString(R.string.furry_warning_title)));

        LinearLayout warn = Ui.col(a);
        for (String key : d.warnings.keySet()) {
            List<String> lines = d.warnings.get(key);
            if (lines == null) continue;
            for (String line : lines) {
                if (line == null || line.trim().length() == 0) continue;
                TextView t = Ui.tv(a, line.trim(), 13, p.text);
                t.setPadding(0, 0, 0, Ui.dp(a, 10));
                warn.addView(t);
            }
        }
        body.addView(Sheet.scroll(a, warn, Sheet.heightDp(a, 0.42f)));

        final TextView close = Ui.tv(a, a.getString(R.string.furry_warning_wait), 15, p.textSub, true);
        close.setGravity(Gravity.CENTER);
        close.setMinimumHeight(Ui.dp(a, 48));
        close.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 14));
        close.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                : Ui.bg(a, p.surfaceAlt, 12));
        body.addView(close);

        final Dialog dlg = Sheet.show(a, p, body);
        dlg.setCanceledOnTouchOutside(false);

        /* 关闭按钮在弹出 2 秒后才可用；返回键可随时关掉这个提醒 */
        close.postDelayed(new Runnable() {
            @Override
            public void run() {
                close.setText(R.string.furry_warning_close);
                /* 薄荷底上必须用对比色，否则绿字压在绿底上等于看不见；玻璃模式仍走玻璃按钮。 */
                close.setTextColor(GlassStyle.on(a) ? p.text : p.onPrimary);
                close.setBackground(GlassStyle.on(a) ? GlassStyle.button(a, p.primary, true)
                        : Ui.ripple(a, Ui.bg(a, p.primary, 12), 0x40FFFFFF));
                if (GlassStyle.on(a)) Ui.glassPress(a, close);
                close.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                    }
                });
            }
        }, 2000);
    }

    private class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            /* 一页只画 30 条：整段一次全建会一顿一顿的，页与页之间靠固定分页条切换 */
            int left = current.size() - pageNo * PAGE;
            return Math.max(0, Math.min(PAGE, left));
        }

        @Override
        public Object getItem(int position) {
            return current.get(pageNo * PAGE + position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            RowHolder h;
            if (convertView == null) {
                /* 行结构固定下来并复用：146/85 条的长列表滚动时不再反复新建整棵视图树 */
                h = new RowHolder();
                h.wrap = Ui.col(a);
                h.wrap.setPadding(Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 2), Ui.dp(a, 4));

                h.row = Ui.col(a);
                boolean glass = GlassStyle.on(a);
                boolean spring = SpringStyle.on(a);
                h.row.setPadding(Ui.dp(a, spring ? 8 : 14), Ui.dp(a, spring ? 12 : 12),
                        Ui.dp(a, spring ? 8 : 14), Ui.dp(a, spring ? 12 : 12));
                h.row.setMinimumHeight(Ui.dp(a, glass ? 78 : spring ? 0 : 68));
                if (spring) {
                    h.row.setBackground(null);
                    h.line = new View(a);
                    h.line.setBackgroundColor(SpringStyle.divider(a));
                    h.wrap.addView(h.line, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, SpringStyle.dp(a, 0.8f)));
                } else {
                    h.row.setBackground(glass ? GlassStyle.row(a, p.primary) : Ui.bg(a, p.surface, 12));
                }
                if (glass) h.row.setClickable(true);
                GlassTouch.install(h.row);

                h.name = Ui.tv(a, "", spring ? 15.5f : 15, p.text, true);
                if (spring) h.name.setTypeface(SpringStyle.typeface(a, true));
                h.name.setMaxLines(2);
                h.sub = Ui.tv(a, "", spring ? 11.5f : 12.5f, p.textSub);
                if (spring) h.sub.setTypeface(SpringStyle.typeface(a, false));
                h.sub.setMaxLines(2);
                h.sub.setEllipsize(TextUtils.TruncateAt.END);
                h.url = Ui.tv(a, "", spring ? 10.5f : 11.5f,
                        spring ? SpringStyle.gold(a) : p.primary);
                h.url.setMaxLines(1);
                h.url.setEllipsize(TextUtils.TruncateAt.END);

                h.row.addView(h.name);
                h.row.addView(h.sub);
                h.row.addView(h.url);
                h.badge = Ui.tv(a, L10n.newBadge(a), spring ? 9 : 10.5f,
                        spring ? SpringStyle.onAccent(a) : p.primary, true);
                h.badge.setPadding(Ui.dp(a, 7), Ui.dp(a, 3), Ui.dp(a, 7), Ui.dp(a, 3));
                if (spring) {
                    h.badge.setBackground(SpringStyle.fill(a, SpringStyle.accent(a), 1));
                    h.badge.setTypeface(SpringStyle.typeface(a, true));
                } else {
                    h.badge.setBackground(GlassStyle.on(a) ? GlassStyle.row(a, p.primary)
                            : Ui.bg(a, p.surfaceAlt, 8));
                }
                h.row.addView(h.badge, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                h.wrap.addView(h.row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                h.wrap.setTag(R.id.tag_row_holder, h);
                convertView = h.wrap;
            } else {
                h = (RowHolder) convertView.getTag(R.id.tag_row_holder);
            }

            int real = pageNo * PAGE + position;
            if (real < 0 || real >= current.size()) return convertView;
            DataStore.FurrySite s = current.get(real);
            h.name.setText(s.name);
            h.sub.setText(nz(s.desc).length() > 0 ? s.desc : s.en);
            if (Pages.isUrl(s.link)) {
                h.url.setText(s.link);
                h.url.setVisibility(View.VISIBLE);
            } else {
                h.url.setVisibility(View.GONE);
            }

            Integer giBox = idxOf.get(s);
            int globalIndex = giBox == null ? 0 : giBox.intValue();
            h.badge.setVisibility(SeenStore.isSeen(a, DetailActivity.TYPE_FURRY, globalIndex)
                    ? View.GONE : View.VISIBLE);
            if (GlassStyle.on(a)) {
                final DataStore.FurrySite site = s;
                final int index = globalIndex;
                h.row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        DetailActivity.open(PageFurry.this.a, DetailActivity.TYPE_FURRY, index, site.name);
                    }
                });
            }
            /* 复用来的行改成新条目了，清掉「已入场」标记让它按新条目重新入场 */
            convertView.setTag(null);
            return convertView;
        }
    }

    /** 行内控件引用：配合 convertView 复用时避免反复新建。 */
    private static final class RowHolder {
        LinearLayout wrap;
        LinearLayout row;
        TextView name;
        TextView sub;
        TextView url;
        TextView badge;
        View line;
    }

    /** 库里的空字段是 NULL，任何字符串判断先过这里，避免 .length() 撞 null。 */
    private static String nz(String v) { return v == null ? "" : v; }
}