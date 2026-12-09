package com.clearblue.homedeck;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 全部应用抽屉：网格、搜索、点按打开、长按进入多选，可批量添加到当前页。
 */
public class DrawerActivity extends Activity {

    static final String EXTRA_PAGE = "page";
    static final String EXTRA_FOCUS = "focus";
    static final String EXTRA_SYSTEM = "system_only";
    static final String TOOL_PKG = "__desk_tools";

    private DeskConfig cfg;
    private int pageIndex;
    private LinearLayout grid;
    private EditText search;
    private TextView action;
    private LinearLayout bottomBar;
    private TextView countView;

    private final List<Entry> all = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private final Map<String, View> cells = new HashMap<>();
    private boolean selecting;
    private boolean systemOnly;

    private static final class Entry {
        String pkg;
        String label;
        boolean defaultIcon;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = DeskConfig.load(this);
        systemOnly = getIntent().getBooleanExtra(EXTRA_SYSTEM, false) || cfg.appScope == 1;
        pageIndex = DeskConfig.clamp(getIntent().getIntExtra(EXTRA_PAGE, 0), 0, cfg.pageCount() - 1);
        int pal = cfg.page(pageIndex).palette;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.c(pal, 1));
        setContentView(root);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(18), dp(18), dp(18), dp(8));
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(systemOnly ? "系统应用" : getString(R.string.drawer_title));
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Palette.readable(Palette.c(pal, 3), Palette.c(pal, 1)));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        action = new TextView(this);
        action.setText(R.string.drawer_done);
        styleAction(action, pal);
        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        titleRow.addView(action);
        head.addView(titleRow);

        TextView hint = new TextView(this);
        hint.setText(R.string.drawer_hint);
        hint.setTextSize(11);
        hint.setTextColor(Palette.c(pal, 4));
        hint.setPadding(0, dp(4), 0, 0);
        head.addView(hint);

        search = new EditText(this);
        search.setHint(R.string.search_hint);
        search.setTextSize(12);
        search.setSingleLine(true);
        search.setTextColor(Palette.c(pal, 3));
        search.setHintTextColor(Palette.c(pal, 4));
        head.addView(search, new LinearLayout.LayoutParams(-1, -2));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), 0, dp(12), dp(90));
        sv.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(14), dp(8), dp(14), dp(12));
        bottomBar.setBackgroundColor(Palette.c(pal, 0));
        bottomBar.setVisibility(View.GONE);
        root.addView(bottomBar, new LinearLayout.LayoutParams(-1, -2));
        buildBottomBar();

        loadAsync();

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter(s.toString());
            }
        });
    }

    private void loadAsync() {
        LoaderTask.Callback cb = new LoaderTask.Callback() {
            @Override
            public void onLoaded(List<AppInfo> apps) {
                all.clear();
                if (!systemOnly) {
                    Entry tool = new Entry();
                    tool.pkg = TOOL_PKG;
                    tool.label = "桌面功能";
                    all.add(tool);
                }
                for (AppInfo a : apps) {
                    Entry e = new Entry();
                    e.pkg = a.pkg;
                    e.label = a.label;
                    e.defaultIcon = a.noIcon;
                    all.add(e);
                }
                filter("");
            }
        };
        if (systemOnly) LoaderTask.loadSystem(this, cb);
        else LoaderTask.load(this, cb);
    }

    private void filter(String q) {
        shown.clear();
        String query = q == null ? "" : q.trim().toLowerCase(Locale.getDefault());
        for (Entry e : all) {
            if (query.isEmpty() || e.label.toLowerCase(Locale.getDefault()).contains(query)
                    || e.pkg.toLowerCase(Locale.getDefault()).contains(query)) {
                shown.add(e);
            }
        }
        rebuildGrid();
    }

    private void rebuildGrid() {
        grid.removeAllViews();
        cells.clear();
        if (shown.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.drawer_empty);
            empty.setTextSize(12);
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(Palette.c(cfg.page(pageIndex).palette, 4));
            empty.setPadding(0, dp(50), 0, 0);
            grid.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        int cols = 5;
        int pal = cfg.page(pageIndex).palette;

        List<Entry> pinned = new ArrayList<>();
        List<Entry> normal = new ArrayList<>();
        for (Entry e : shown) {
            if (e.pkg != null && e.pkg.startsWith("__")) pinned.add(e);
            else normal.add(e);
        }
        if (!pinned.isEmpty()) {
            addHeader("置顶", pal);
            LinearLayout prows = new LinearLayout(this);
            prows.setOrientation(LinearLayout.HORIZONTAL);
            grid.addView(prows, new LinearLayout.LayoutParams(-1, -2));
            for (Entry e : pinned) prows.addView(makeCell(e), new LinearLayout.LayoutParams(0, -2, 1f));
            fillRow(prows, pinned.size(), cols);
        }

        Collections.sort(normal, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                int ra = sectionRank(a.label);
                int rb = sectionRank(b.label);
                if (ra != rb) return ra < rb ? -1 : 1;
                int c = Pinyin.key(a.label).compareTo(Pinyin.key(b.label));
                if (c != 0) return c;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        String section = null;
        LinearLayout row = null;
        int inRow = 0;
        for (Entry e : normal) {
            String key = sectionOf(e.label);
            if (!key.equals(section)) {
                if (row != null) fillRow(row, inRow, cols);
                section = key;
                row = null;
                inRow = cols;
                addHeader(key, pal);
            }
            if (row == null || inRow >= cols) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
                inRow = 0;
            }
            row.addView(makeCell(e), new LinearLayout.LayoutParams(0, -2, 1f));
            inRow++;
        }
        if (row != null) fillRow(row, inRow, cols);
    }

    private void fillRow(LinearLayout row, int inRow, int cols) {
        int remain = cols - inRow;
        if (remain <= 0) return;
        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, -2, remain));
    }

    private void addHeader(String key, int pal) {
        TextView head = new TextView(this);
        head.setText(key);
        head.setTextSize(13);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(Palette.c(pal, 4));
        head.setPadding(dp(6), dp(12), dp(6), dp(2));
        grid.addView(head, new LinearLayout.LayoutParams(-1, -2));
    }

    private String sectionOf(String label) {
        return Pinyin.section(label);
    }

    private static int sectionRank(String label) {
        return Pinyin.rank(label);
    }

    private View makeCell(final Entry e) {
        int pal = cfg.page(pageIndex).palette;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(2), dp(6), dp(2), dp(6));

        FrameLayout iconBox = new FrameLayout(this);
        LinearLayout.LayoutParams ibLp = new LinearLayout.LayoutParams(-1, dp(56));
        box.addView(iconBox, ibLp);
        FrameLayout iconWrap = new FrameLayout(this);
        FrameLayout.LayoutParams iwLp = new FrameLayout.LayoutParams(dp(48), dp(48));
        iwLp.gravity = Gravity.CENTER;
        iconBox.addView(iconWrap, iwLp);

        ImageView icon = new ImageView(this);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(48), dp(48));
        ilp.gravity = Gravity.CENTER;
        iconWrap.addView(icon, ilp);
        if (TOOL_PKG.equals(e.pkg)) {
            icon.setImageResource(R.mipmap.ic_launcher);
        } else if (e.defaultIcon) {
            icon.setTag(e.pkg);
            icon.setImageResource(android.R.drawable.sym_def_app_icon);
        } else {
            IconCache.load(this, icon, e.pkg);
        }

        TextView dot = new TextView(this);
        int count = cfg.badgeEnabled ? BadgeService.count(e.pkg) : 0;
        if (count > 0) {
            dot.setText(count > 99 ? "99+" : String.valueOf(count));
            dot.setTextSize(8);
            dot.setTextColor(0xFFFFFFFF);
            dot.setPadding(dp(4), 0, dp(4), 0);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(7));
            gd.setColor(0xFFE05B5B);
            dot.setBackground(gd);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2);
            dlp.gravity = Gravity.TOP | Gravity.END;
            iconWrap.addView(dot, dlp);
        }

        TextView label = new TextView(this);
        label.setText(e.label);
        label.setTextSize(10);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextColor(Palette.readable(Palette.c(pal, 3), Palette.c(pal, 1)));
        box.addView(label, new LinearLayout.LayoutParams(-1, -2));

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (TOOL_PKG.equals(e.pkg)) {
                    startActivity(new Intent(DrawerActivity.this, DeskToolsActivity.class)
                            .putExtra(DeskToolsActivity.EXTRA_SIDE, "left"));
                    return;
                }
                if (selecting) {
                    toggle(e.pkg, v);
                } else {
                    final Intent i = getPackageManager().getLaunchIntentForPackage(e.pkg);
                    if (i == null) {
                        toast(getString(R.string.no_launch));
                        return;
                    }
                    new HdDialog.Builder(DrawerActivity.this)
                            .setTitle("打开应用")
                            .setMessage("确定打开「" + e.label + "」？")
                            .setPositiveButton(android.R.string.ok, new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int which) {
                                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    try { startActivity(i); } catch (Throwable t) { toast(e.pkg); }
                                }
                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                }
            }
        });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (TOOL_PKG.equals(e.pkg)) {
                    return true;
                }
                if (!selecting) {
                    selecting = true;
                    bottomBar.setVisibility(View.VISIBLE);
                }
                toggle(e.pkg, v);
                return true;
            }
        });
        cells.put(e.pkg, box);
        paintCell(e.pkg, box);
        return box;
    }

    private void toggle(String pkg, View cell) {
        if (selected.contains(pkg)) selected.remove(pkg);
        else selected.add(pkg);
        paintCell(pkg, cell);
        updateCount();
    }

    private void paintCell(String pkg, View cell) {
        int pal = cfg.page(pageIndex).palette;
        if (selected.contains(pkg)) {
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(14));
            gd.setColor(withAlpha(Palette.c(pal, 5), 0x33));
            gd.setStroke(dp(2), Palette.c(pal, 5));
            cell.setBackground(gd);
        } else {
            cell.setBackgroundColor(0);
        }
    }

    private void updateCount() {
        countView.setText(getString(R.string.drawer_selected, selected.size()));
        action.setText(selecting ? getString(R.string.drawer_add, selected.size())
                : getString(R.string.drawer_done));
        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!selecting) {
                    finish();
                    return;
                }
                int added = 0;
                for (String pkg : selected) {
                    if (cfg.addApp(pageIndex, pkg)) added++;
                }
                cfg.save(DrawerActivity.this);
                HdToast.show(DrawerActivity.this, getString(R.string.drawer_added, added));
                finish();
            }
        });
    }

    private void buildBottomBar() {
        int pal = cfg.page(pageIndex).palette;
        countView = new TextView(this);
        countView.setTextSize(11);
        countView.setTextColor(Palette.c(pal, 5));
        bottomBar.addView(countView, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView cancel = new TextView(this);
        cancel.setText(R.string.drawer_cancel);
        cancel.setTextSize(11);
        cancel.setTextColor(Palette.c(pal, 4));
        cancel.setPadding(dp(12), dp(6), dp(12), dp(6));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selecting = false;
                selected.clear();
                bottomBar.setVisibility(View.GONE);
                for (Map.Entry<String, View> en : cells.entrySet()) paintCell(en.getKey(), en.getValue());
                action.setText(R.string.drawer_done);
                action.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        finish();
                    }
                });
            }
        });
        bottomBar.addView(cancel);

        TextView selectAll = new TextView(this);
        selectAll.setText(R.string.drawer_select_all);
        selectAll.setTextSize(11);
        selectAll.setTextColor(Palette.c(pal, 5));
        selectAll.setPadding(dp(12), dp(6), dp(12), dp(6));
        selectAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (Entry e : shown) selected.add(e.pkg);
                for (Map.Entry<String, View> en : cells.entrySet()) paintCell(en.getKey(), en.getValue());
                updateCount();
            }
        });
        bottomBar.addView(selectAll);
    }

    private void styleAction(TextView t, int pal) {
        t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Palette.onAccent(Palette.c(pal, 5)));
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(14));
        gd.setColor(Palette.c(pal, 5));
        t.setBackground(gd);
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        HdToast.show(this, s);
    }
}
