package com.clearblue.wifiblock;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.GridView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** 按应用断网：勾选的应用无法通过 WiFi/移动数据联网，其他应用不受影响。 */
public class MainActivity extends Activity {
    private Palette p;
    private final List<App> all = new ArrayList<>();
    private final List<App> visible = new ArrayList<>();
    private GridView grid;
    private Switch master;
    private boolean syncing;
    private LinearLayout tabsBar;
    private EditText search;
    private TextView status, count;
    private String filter = "all";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean loading;

    static final class App {
        String pkg, label;
        boolean system;
        Drawable icon;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
if (LocaleHelper.applyIntent(this, getIntent())) { recreate(); return; }
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(build());
        loadApps();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        root.setPadding(dp(16), dp(14), dp(16), 0);
        root.addView(Ui.tv(this, "关闭 WIFI 权限", 25, p.text, true));
        root.addView(Ui.tv(this, "把指定应用单独拎出来断网，其他应用照常上网", 12, p.textSub));

        LinearLayout hero = Ui.col(this);
        hero.setPadding(dp(16), dp(15), dp(16), dp(15));
        hero.setBackground(Ui.bg(this, p.surface, 20));
        LinearLayout top = Ui.row(this);
        LinearLayout left = Ui.col(this);
        left.addView(Ui.tv(this, "断网中心", 15, p.text, true));
        TextView hint = Ui.tv(this, "只把勾选应用的流量丢进本地 VPN", 11.5f, p.textSub);
        hint.setPadding(0, dp(3), 0, 0);
        left.addView(hint);
        top.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        master = new TrSwitch(this);
        top.addView(master);
        hero.addView(top);
        status = Ui.tv(this, "", 12, p.textSub);
        status.setPadding(0, dp(10), 0, 0);
        hero.addView(status);
        master.setOnCheckedChangeListener((btn, on) -> {
            if (syncing) return;
            if (on && BlockStore.blocked(this).isEmpty()) {
                toast("先在下面勾选至少一个应用");
                syncing = true; master.setChecked(false); syncing = false;
                return;
            }
            if (on) {
                BlockVpn.sync(this);
                status.setText("正在启动断网…");
            } else {
                BlockVpn.stop(this);
                status.setText("正在停止断网…");
                ui.postDelayed(this::afterStop, 700);
            }
        });
        root.addView(hero);
        root.addView(Ui.spacer(this, 10));

        LinearLayout tools = Ui.row(this);
        TextView recover = chip("全部恢复联网", p.surfaceAlt, p.text);
        recover.setOnClickListener(v -> {
            BlockStore.clear(this);
            BlockVpn.stop(this);
            ui.postDelayed(this::afterStop, 700);
            toast("已清除所有勾选，全部应用恢复联网");
        });
        tools.addView(recover);
        tools.addView(Ui.hspacer(this, 8));
        TextView all = chip("查看已断网", p.surfaceAlt, p.text);
        all.setOnClickListener(v -> {
            filter = "blocked";
            refreshTabs(tabsBar);
            filterList();
        });
        tools.addView(all);
        root.addView(tools);
        root.addView(Ui.spacer(this, 10));

        search = new TrEditText(this);
        search.setHint("搜索应用名 / 包名");
        search.setSingleLine(true);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setTextSize(14);
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.setBackground(Ui.bg(this, p.surface, 14));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { filterList(); }
        });
        root.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        root.addView(Ui.spacer(this, 8));

        LinearLayout tabs = Ui.row(this);
        String[][] ts = {{"all", "全部"}, {"blocked", "已断网"}, {"user", "普通"}, {"system", "系统"}};
        for (String[] t : ts) {
            TextView c = chip(t[1], t[0].equals(filter) ? p.primary : p.surfaceAlt,
                    t[0].equals(filter) ? p.onPrimary : p.text);
            c.setTag(t[0]);
            c.setOnClickListener(v -> { filter = t[0]; refreshTabs(tabs); filterList(); });
            tabs.addView(c);
            tabs.addView(Ui.hspacer(this, 6));
        }
        tabsBar = tabs;
        root.addView(tabs);
        count = Ui.tv(this, "", 12, p.textSub);
        count.setPadding(0, dp(8), 0, dp(4));
        root.addView(count);

        grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(8));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        grid.setAdapter(new Adapter());
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void refreshTabs(LinearLayout tabs) {
        for (int i = 0; i < tabs.getChildCount(); i++) {
            View v = tabs.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            String key = String.valueOf(v.getTag());
            boolean on = key.equals(filter);
            ((TextView) v).setTextColor(on ? p.onPrimary : p.text);
            v.setBackground(Ui.bg(this, on ? p.primary : p.surfaceAlt, 12));
        }
    }

    private TextView chip(String text, int bg, int fg) {
        TextView t = Ui.tv(this, text, 13, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setBackground(Ui.bg(this, bg, 14));
        Ui.clickable(this, t, p, 14);
        return t;
    }

    private void loadApps() {
        if (loading) return;
        loading = true;
        status.setText("读取应用列表…");
        new Thread(() -> {
            List<App> got = new ArrayList<>();
            try {
                PackageManager pm = getPackageManager();
                for (PackageInfo pi : pm.getInstalledPackages(0)) {
                    if (pi == null || pi.applicationInfo == null) continue;
                    App a = new App();
                    a.pkg = pi.packageName;
                    a.system = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            || (pi.applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                    try { a.label = pm.getApplicationLabel(pi.applicationInfo).toString(); }
                    catch (Throwable t) { a.label = pi.packageName; }
                    try { a.icon = pm.getApplicationIcon(pi.applicationInfo); } catch (Throwable ignored) {}
                    got.add(a);
                }
                Collections.sort(got, (a, b) -> {
                    if (a.system != b.system) return a.system ? 1 : -1;
                    int c = a.label.compareToIgnoreCase(b.label);
                    return c != 0 ? c : a.pkg.compareTo(b.pkg);
                });
            } catch (Throwable ignored) {}
            ui.post(() -> {
                all.clear(); all.addAll(got);
                loading = false;
                filterList();
                refreshStatus();
            });
        }, "apps").start();
    }

    private void filterList() {
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for (App a : all) {
            if ("user".equals(filter) && a.system) continue;
            if ("system".equals(filter) && !a.system) continue;
            if ("blocked".equals(filter) && !BlockStore.isBlocked(this, a.pkg)) continue;
            if (q.length() > 0 && !(a.label.toLowerCase(Locale.ROOT).contains(q)
                    || a.pkg.toLowerCase(Locale.ROOT).contains(q))) continue;
            visible.add(a);
        }
        if (count != null) count.setText("显示 " + visible.size() + " / " + all.size()
                + " 个应用 · 已断网 " + BlockStore.blocked(this).size() + " 个");
        if (grid != null && grid.getAdapter() != null) ((BaseAdapter) grid.getAdapter()).notifyDataSetChanged();
    }

    private void afterStop() {
        filterList();
        refreshStatus();
    }

    private void refreshStatus() {
        boolean run = BlockStore.running(this);
        int n = BlockStore.blocked(this).size();
        boolean live = BlockVpnService.isEstablished();
        if (status != null) {
            status.setText((run && live ? "断网运行中" : run ? "断网开关已开，但 VPN 没建立：可能权限被撤销或没有选应用" : "断网未运行")
                    + " · 已选 " + n + " 个应用"
                    + (run ? "\n被勾选应用的流量会被本地 VPN 丢弃；关闭开关即恢复"
                    : "\n打开上面的断网中心开关后生效；首次会请求一次 VPN 授权"));
        }
        if (master != null) {
            syncing = true;
            master.setChecked(run);
            syncing = false;
        }
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return visible.size(); }
        @Override public Object getItem(int i) { return visible.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int pos, View convert, ViewGroup parent) {
            App a = visible.get(pos);
            boolean blocked = BlockStore.isBlocked(MainActivity.this, a.pkg);
            LinearLayout card = Ui.col(MainActivity.this);
            card.setPadding(dp(11), dp(11), dp(11), dp(11));
            card.setBackground(Ui.bg(MainActivity.this, p.surface, 16));
            card.setMinimumHeight(dp(118));

            LinearLayout top = Ui.row(MainActivity.this);
            ImageView icon = new ImageView(MainActivity.this);
            if (a.icon != null) icon.setImageDrawable(a.icon);
            top.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));
            top.addView(Ui.hspacer(MainActivity.this, 6));
            Switch sw = new TrSwitch(MainActivity.this);
            sw.setChecked(blocked);
            top.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(top);

            TextView name = Ui.tv(MainActivity.this, a.label, 13.5f, p.text, true);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setPadding(0, dp(6), 0, 0);
            card.addView(name);
            TextView sub = Ui.tv(MainActivity.this, blocked ? "已断网" : (a.system ? "系统应用 · 正常" : "普通应用 · 正常"),
                    10.5f, blocked ? p.danger : p.textSub);
            sub.setSingleLine(true);
            card.addView(sub);

            sw.setOnCheckedChangeListener((btn, on) -> {
                BlockStore.setBlocked(MainActivity.this, a.pkg, on);
                BlockVpn.sync(MainActivity.this);
                if (on && BlockStore.running(MainActivity.this)) refreshStatus();
                notifyDataSetChanged();
                if ("blocked".equals(filter)) filterList();
            });
            card.setOnClickListener(v -> startActivity(new android.content.Intent(MainActivity.this, AppDetailActivity.class)
                    .putExtra(AppDetailActivity.EXTRA_PKG, a.pkg)));
            return card;
        }
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req == BlockVpn.REQ_VPN) {
            if (res == RESULT_OK) {
                BlockVpn.start(this);
                toast("断网已启动");
                ui.postDelayed(this::refreshStatus, 1200);
            } else {
                toast("没有授予 VPN 权限，断网没有启动");
                refreshStatus();
            }
        }
    }

    private int dp(int v) { return Ui.dp(this, v); }

    private void toast(String s) {
        Tr.toast(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
