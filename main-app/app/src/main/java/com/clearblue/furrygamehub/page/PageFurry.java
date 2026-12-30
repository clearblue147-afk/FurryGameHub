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
                if (pos < 0 || pos >= current.size()) return;
                DataStore.FurrySite s = current.get(pos);
                int index = section == 0 ? pos : PageFurry.this.d.domestic.size() + pos;
                DetailActivity.open(PageFurry.this.a, DetailActivity.TYPE_FURRY, index, s.name);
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
        current.clear();
        current.addAll(idx == 0 ? d.domestic : d.foreign);
        adapter.notifyDataSetChanged();
        Fx.revealOnScroll(list, LocaleHelper.animFactor(a));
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
            return current.size();
        }

        @Override
        public Object getItem(int position) {
            return current.get(position);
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

            DataStore.FurrySite s = current.get(position);
            h.name.setText(s.name);
            h.sub.setText(nz(s.desc).length() > 0 ? s.desc : s.en);
            if (Pages.isUrl(s.link)) {
                h.url.setText(s.link);
                h.url.setVisibility(View.VISIBLE);
            } else {
                h.url.setVisibility(View.GONE);
            }

            int globalIndex = section == 0 ? position : d.domestic.size() + position;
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