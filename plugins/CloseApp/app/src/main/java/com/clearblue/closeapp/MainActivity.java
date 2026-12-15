package com.clearblue.closeapp;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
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
import android.widget.ProgressBar;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import rikka.shizuku.Shizuku;

/**
 * 关闭应用：Shizuku 壳层执行 pm disable-user，暂停目标应用的全部活动、启动与运行行为。
 * 恢复时执行 pm enable，应用回到正常状态。
 */
public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 5001;
    private static final int FILTER_ALL = 0;
    private static final int FILTER_USER = 1;
    private static final int FILTER_SYSTEM = 2;
    private static final int STATUS_ALL = 0;
    private static final int STATUS_DISABLED = 1;
    private static final int STATUS_ACTIVE = 2;

    private Palette p;
    private final List<App> all = new ArrayList<>();
    private final List<App> visible = new ArrayList<>();
    private ListView list;
    private EditText search;
    private TextView status, count;
    private int filter = FILTER_ALL;
    private int statusFilter = STATUS_ALL;
    private ProgressBar scanBar;
    private final TextView[] catChips = new TextView[3];
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Shizuku.OnRequestPermissionResultListener permListener;
    private boolean loading;

    static final class App {
        String pkg, label;
        boolean system;
        boolean enabled;
        boolean suspended;
        boolean stopped;
        int state;
        boolean quick;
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
        load();
    }

    @Override protected void onResume() {
                super.onResume();
        if (((android.view.ViewGroup) findViewById(android.R.id.content)).getChildCount() == 0) return;
        if (!loading) {
            updateStatus();
            if (!all.isEmpty()) load();
        }
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        LinearLayout head = Ui.col(this);
        Ui.pad(head, this, 22, 18, 22, 10);
        LinearLayout titleRow = Ui.row(this);
        titleRow.addView(Ui.tv(this, "关闭应用", 26, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView connect = Ui.tv(this, "连接 Shizuku", 12.5f, p.primary, true);
        Ui.pad(connect, this, 12, 7, 12, 7);
        connect.setBackground(Ui.bgStroke(this, p.surface, 20, p.primary, 1));
        connect.setOnClickListener(v -> ensureShizuku());
        titleRow.addView(connect);
        head.addView(titleRow);
        TextView sub = Ui.tv(this, "暂停目标应用的全部活动、启动行为和依赖它的权限行为", 12.5f, p.textSub);
        sub.setPadding(0, Ui.dp(this, 6), 0, 0);
        head.addView(sub);
        LinearLayout scanRow = Ui.row(this);
        scanRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        scanBar = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        scanBar.setIndeterminate(true);
        scanBar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.primary));
        scanBar.setVisibility(View.VISIBLE);
        scanRow.addView(scanBar, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        scanRow.addView(Ui.hspacer(this, 8));
        status = Ui.tv(this, "正在扫描应用…", 12, p.textSub);
        scanRow.addView(status, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(scanRow);
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout tools = Ui.col(this);
        Ui.pad(tools, this, 18, 4, 18, 8);
        search = new TrEditText(this);
        search.setHint("搜索应用名称或包名");
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        Ui.pad(search, this, 14, 8, 14, 8);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        tools.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        LinearLayout chips = Ui.row(this);
        String[] names = {"全部", "用户应用", "系统应用"};
        int[] values = {FILTER_ALL, FILTER_USER, FILTER_SYSTEM};
        for (int i = 0; i < names.length; i++) {
            final int f = values[i];
            TextView chip = Ui.tv(this, names[i], 12.5f,
                    f == filter ? p.onPrimary : p.chipText, true);
            chip.setBackground(Ui.bg(this, f == filter ? p.primary : p.chipBg, 20));
            Ui.pad(chip, this, 14, 7, 14, 7);
            chip.setGravity(Gravity.CENTER);
            chip.setOnClickListener(v -> { filter = f; updateChips(); refresh(); });
            catChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            chips.addView(chip, lp);
        }
        tools.addView(chips, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout statusChips = Ui.row(this);
        String[] statusNames = {"全部状态", "已停用", "未停用"};
        int[] statusValues = {STATUS_ALL, STATUS_DISABLED, STATUS_ACTIVE};
        for (int i = 0; i < statusNames.length; i++) {
            final int f = statusValues[i];
            TextView chip = Ui.tv(this, statusNames[i], 12.5f,
                    f == statusFilter ? p.onPrimary : p.chipText, true);
            Ui.pad(chip, this, 14, 7, 14, 7);
            chip.setBackground(Ui.bg(this, f == statusFilter ? p.primary : p.chipBg, 20));
            chip.setGravity(Gravity.CENTER);
            chip.setOnClickListener(v -> { statusFilter = f; refresh(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            statusChips.addView(chip, lp);
        }
        statusChips.setPadding(0, Ui.dp(this, 8), 0, 0);
        tools.addView(statusChips, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        count = Ui.tv(this, "", 12, p.textSub);
        count.setPadding(0, Ui.dp(this, 8), 0, 0);
        tools.addView(count);
        root.addView(tools);

        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setBackgroundColor(p.bg);
        list.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 20));
        list.setClipToPadding(false);
        list.setAdapter(new Adapter());
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= visible.size()) return;
            App a = visible.get(position);
            Intent it = new Intent(this, AppDetailActivity.class);
            it.putExtra("pkg", a.pkg);
            startActivity(it);
        });
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        permListener = (requestCode, grantResult) -> {
            if (requestCode == REQ_SHIZUKU && grantResult == PackageManager.PERMISSION_GRANTED) {
                toast("Shizuku 已授权");
                updateStatus();
                load();
            }
        };
        try { Shizuku.addRequestPermissionResultListener(permListener); } catch (Throwable ignored) {}
        updateChips();
        return root;
    }

    private void load() {
        if (loading) return;
        loading = true;
        setLoading(true);
        new Thread(() -> {
            List<App> got = new ArrayList<>();
            try {
                PackageManager pm = getPackageManager();
                List<PackageInfo> infos = pm.getInstalledPackages(
                        android.os.Build.VERSION.SDK_INT >= 24
                                ? PackageManager.MATCH_DISABLED_COMPONENTS : 0);
                for (PackageInfo pi : infos) {
                    ApplicationInfo ai = pi.applicationInfo;
                    if (ai == null || ai.packageName == null) continue;
                    if (ai.packageName.equals(getPackageName())) continue;
                    App a = new App();
                    a.pkg = ai.packageName;
                    a.label = String.valueOf(ai.loadLabel(pm));
                    a.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                    a.quick = Rules.isQuick(a.pkg, a.label);
                    a.state = enabledState(pm, a.pkg);
                    a.enabled = a.state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                            && a.state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
                    a.suspended = isSuspended(pm, a.pkg);
                    a.stopped = a.state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                            || a.suspended;
                    a.icon = ai.loadIcon(pm);
                    got.add(a);
                }
            } catch (Throwable ignored) {}
            Collections.sort(got, new Comparator<App>() {
                @Override public int compare(App a, App b) {
                    boolean as = a.stopped;
                    boolean bs = b.stopped;
                    if (as != bs) return as ? -1 : 1;
                    int c = a.label.compareToIgnoreCase(b.label);
                    return c != 0 ? c : a.pkg.compareTo(b.pkg);
                }
            });
            ui.post(() -> {
                all.clear();
                all.addAll(got);
                loading = false;
                setLoading(false);
                refresh();
                updateStatus();
            });
        }, "closeapp-load").start();
    }

    private int enabledState(PackageManager pm, String pkg) {
        try { return pm.getApplicationEnabledSetting(pkg); }
        catch (Throwable t) { return PackageManager.COMPONENT_ENABLED_STATE_DEFAULT; }
    }

    private boolean isSuspended(PackageManager pm, String pkg) {
        try { return pm.isPackageSuspended(pkg); }
        catch (Throwable t) { return false; }
    }

    private void refresh() {
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for (App a : all) {
            if (filter == FILTER_USER && a.system) continue;
            if (filter == FILTER_SYSTEM && !a.system) continue;
            if (statusFilter == STATUS_DISABLED && !a.stopped) continue;
            if (statusFilter == STATUS_ACTIVE && a.stopped) continue;
            if (q.length() > 0 && !(a.label + " " + a.pkg).toLowerCase(Locale.ROOT).contains(q)) continue;
            visible.add(a);
        }
        if (count != null) count.setText(visible.size() + " 个应用 · "
                + (statusFilter == STATUS_DISABLED ? "已停用"
                : statusFilter == STATUS_ACTIVE ? "未停用" : "全部状态")
                + " · " + (filter == FILTER_SYSTEM ? "系统应用"
                : filter == FILTER_USER ? "用户应用" : "全部"));
        if (list != null && list.getAdapter() != null) ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
    }

    private void setLoading(boolean active) {
        if (scanBar != null) scanBar.setVisibility(active ? View.VISIBLE : View.GONE);
        if (status != null && active) {
            status.setText("正在扫描应用，请稍候…");
            status.setTextColor(p.textSub);
        }
    }

    private void updateChips() {
        for (int i = 0; i < catChips.length; i++) {
            if (catChips[i] == null) continue;
            boolean on = i == (filter == FILTER_ALL ? 0 : filter == FILTER_USER ? 1 : 2);
            catChips[i].setTextColor(on ? p.onPrimary : p.chipText);
            catChips[i].setBackground(Ui.bg(this, on ? p.primary : p.chipBg, 20));
        }
    }

    private void updateStatus() {
        if (status == null || loading) return;
        String ver = versionName();
        if (!shizukuReady()) {
            status.setText("未连接 Shizuku · v" + ver + "：先连接并授权，才能暂停或恢复应用");
            status.setTextColor(p.textSub);
        } else {
            status.setText("Shizuku 已连接 · v" + ver + " · 可以暂停应用的全部行为");
            status.setTextColor(p.primary);
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    private void ensureShizuku() {
        if (Shizuku.pingBinder()) {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                toast("Shizuku 已连接");
                updateStatus();
            } else {
                try { Shizuku.requestPermission(REQ_SHIZUKU); } catch (Throwable t) { toast("申请授权失败"); }
            }
        } else {
            toast("先在系统里启动 Shizuku，再回来连接");
            try { startActivity(new Intent("rikka.shizuku.SHIZUKU")); } catch (Throwable ignored) {}
        }
    }

    private boolean shizukuReady() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    private void toast(String s) {
        runOnUiThread(() -> Tr.toast(this, s, android.widget.Toast.LENGTH_SHORT).show());
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return visible.size(); }
        @Override public Object getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convert, ViewGroup parent) {
            App a = visible.get(position);
            LinearLayout row = Ui.row(MainActivity.this);
            row.setBackground(Ui.ripple(MainActivity.this, Ui.bg(MainActivity.this, p.surface, 16), p.chipBg));
            Ui.pad(row, MainActivity.this, 12, 12, 12, 12);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = Ui.dp(MainActivity.this, 8);
            row.setLayoutParams(rlp);
            if (a.icon != null) {
                ImageView iv = new ImageView(MainActivity.this);
                iv.setImageDrawable(a.icon);
                row.addView(iv, new LinearLayout.LayoutParams(Ui.dp(MainActivity.this, 42), Ui.dp(MainActivity.this, 42)));
                row.addView(Ui.hspacer(MainActivity.this, 12));
            }
            LinearLayout col = Ui.col(MainActivity.this);
            col.addView(Ui.tv(MainActivity.this, a.label, 15, p.text, true),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView meta = Ui.tv(MainActivity.this, (a.system ? "系统应用 · " : "")
                    + (a.quick ? "快应用 · " : "") + a.pkg, 11.5f, p.textSub);
            meta.setSingleLine(true);
            meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(meta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            boolean protect = Protect.has(MainActivity.this, a.pkg);
            String stateText = protect ? "保护中"
                    : a.suspended ? "已挂起"
                    : a.state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ? "已停用"
                    : a.state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ? "系统禁用"
                    : "未停用";
            int badgeColor = (protect || a.stopped) ? p.danger : p.primary;
            TextView badge = Ui.tv(MainActivity.this,
                    protect ? "保护中" : stateText,
                    12, badgeColor, true);
            Ui.pad(badge, MainActivity.this, 10, 5, 10, 5);
            badge.setBackground(Ui.bgStroke(MainActivity.this, p.surface, 20, badgeColor, 1));
            row.addView(badge);
            return row;
        }
    }
}
