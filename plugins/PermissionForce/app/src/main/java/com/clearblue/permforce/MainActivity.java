package com.clearblue.permforce;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import rikka.shizuku.Shizuku;

/**
 * 强制赋予权限：Shizuku + AppOps。列出全部应用、全部已申请权限、AppOps 状态和拒绝时间，
 * 点进去可以强制允许 / 拒绝，并区分系统应用与普通应用。
 */
public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 4001;

    private Palette p;
    private final List<App> all = new ArrayList<>();
    private final List<App> visible = new ArrayList<>();
    private ListView list;
    private EditText search;
    private TextView status, count;
    private String filter = "all";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean loading;
    private Shizuku.OnRequestPermissionResultListener permListener;

    static final class App {
        String pkg, label;
        boolean system;
        int uid;
        Drawable icon;
        int permCount;
        PackageInfo info;
    }

    static final class Perm {
        String name, label, op, meta;
        boolean granted, ignored, errored;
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

        root.addView(Ui.tv(this, "强制赋予权限", 25, p.text, true));
        root.addView(Ui.tv(this, "Shizuku + AppOps · 全部应用 · 全部权限 · 忽略/拒绝记录", 12, p.textSub));
        status = Ui.tv(this, "", 12, p.textSub);
        status.setPadding(0, dp(8), 0, dp(6));
        root.addView(status);

        LinearLayout hero = Ui.row(this);
        hero.setPadding(dp(14), dp(14), dp(14), dp(14));
        hero.setBackground(Ui.bg(this, p.surface, 18));
        TextView badge = Ui.tv(this, "S", 20, p.onPrimary, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.bg(this, p.primary, 12));
        hero.addView(badge, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout heroText = Ui.col(this);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.leftMargin = dp(12);
        heroText.addView(Ui.tv(this, "Shizuku 权限工作台", 14, p.text, true));
        heroText.addView(Ui.tv(this, "查看全部权限 · 强制允许/拒绝 · AppOps 忽略与拒绝", 11.5f, p.textSub));
        hero.addView(heroText, hlp);
        root.addView(hero);
        root.addView(Ui.spacer(this, 10));

        LinearLayout auth = Ui.row(this);
        TextView sh = chip("连接 Shizuku", p.primary, p.onPrimary);
        sh.setOnClickListener(v -> ensureShizuku());
        auth.addView(sh);
        auth.addView(Ui.hspacer(this, 8));
        TextView help = chip("使用说明", p.surfaceAlt, p.text);
        help.setOnClickListener(v -> showHelp());
        auth.addView(help);
        root.addView(auth);
        root.addView(Ui.spacer(this, 10));

        search = new TrEditText(this);
        search.setHint("搜索应用名 / 包名");
        search.setSingleLine(true);
        search.setTextColor(p.text);
        search.setHintTextColor(p.textSub);
        search.setTextSize(14);
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { filterList(); }
        });
        root.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        root.addView(Ui.spacer(this, 8));

        LinearLayout tabs = Ui.row(this);
        String[][] ts = {{"all", "全部"}, {"user", "普通应用"}, {"system", "系统应用"}};
        for (String[] t : ts) {
            TextView c = chip(t[1], t[0].equals(filter) ? p.primary : p.surfaceAlt,
                    t[0].equals(filter) ? p.onPrimary : p.text);
            c.setOnClickListener(v -> { filter = t[0]; refreshTabs(tabs); filterList(); });
            c.setTag(t[0]);
            tabs.addView(c);
            tabs.addView(Ui.hspacer(this, 8));
        }
        root.addView(tabs);
        count = Ui.tv(this, "", 12, p.textSub);
        count.setPadding(0, dp(8), 0, dp(4));
        root.addView(count);

        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(dp(8));
        list.setAdapter(new Adapter());
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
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
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        t.setBackground(Ui.bg(this, bg, 14));
        Ui.clickable(this, t, p, 14);
        return t;
    }

    private void ensureShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                status.setText("Shizuku 未运行。请先安装并启动 Shizuku，再回来连接。");
                toast("Shizuku 服务未运行");
                openShizuku();
                return;
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                status.setText("Shizuku 已授权 · 可以强制修改权限");
                toast("Shizuku 已授权");
                return;
            }
            if (permListener == null) {
                permListener = (requestCode, grantResult) -> {
                    if (requestCode == REQ_SHIZUKU
                            && grantResult == PackageManager.PERMISSION_GRANTED) {
                        status.setText("Shizuku 已授权 · 可以强制修改权限");
                        toast("Shizuku 已授权");
                    } else {
                        status.setText("Shizuku 授权被拒绝；只能查看，不能修改");
                        toast("没有拿到 Shizuku 授权");
                    }
                };
                Shizuku.addRequestPermissionResultListener(permListener);
            }
            status.setText("正在请求 Shizuku 授权…");
            Shizuku.requestPermission(REQ_SHIZUKU);
        } catch (Throwable t) {
            status.setText("Shizuku 调用失败：" + t.getClass().getSimpleName());
            toast("先启动 Shizuku 服务");
            openShizuku();
        }
    }

    private void openShizuku() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
        } catch (Throwable ignored) {}
    }

    private void loadApps() {
        if (loading) return;
        loading = true;
        status.setText("读取应用列表…");
        new Thread(() -> {
            final List<App> got = new ArrayList<>();
            try {
                PackageManager pm = getPackageManager();
                List<PackageInfo> ps = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
                for (PackageInfo pi : ps) {
                    if (pi == null || pi.applicationInfo == null) continue;
                    App a = new App();
                    a.pkg = pi.packageName;
                    a.info = pi;
                    a.uid = pi.applicationInfo.uid;
                    a.system = (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            || (pi.applicationInfo.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                    try { a.label = pm.getApplicationLabel(pi.applicationInfo).toString(); }
                    catch (Throwable t) { a.label = pi.packageName; }
                    try { a.icon = pm.getApplicationIcon(pi.applicationInfo); } catch (Throwable ignored) {}
                    a.permCount = pi.requestedPermissions == null ? 0 : pi.requestedPermissions.length;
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
                status.setText(ShizukuReady() ? "Shizuku 已授权 · 可以强制修改权限"
                        : "未连接 Shizuku · 只能查看，修改前先点上方按钮");
                filterList();
            });
        }, "apps").start();
    }

    private boolean ShizukuReady() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    private void filterList() {
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for (App a : all) {
            if ("user".equals(filter) && a.system) continue;
            if ("system".equals(filter) && !a.system) continue;
            if (q.length() > 0 && !(a.label.toLowerCase(Locale.ROOT).contains(q)
                    || a.pkg.toLowerCase(Locale.ROOT).contains(q))) continue;
            visible.add(a);
        }
        if (count != null) count.setText("显示 " + visible.size() + " / " + all.size() + " 个应用");
        if (list != null && list.getAdapter() != null) ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return visible.size(); }
        @Override public Object getItem(int i) { return visible.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int pos, View convert, ViewGroup parent) {
            App a = visible.get(pos);
            LinearLayout row = Ui.row(MainActivity.this);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            row.setBackground(Ui.bg(MainActivity.this, p.surface, 14));
            ImageView icon = new ImageView(MainActivity.this);
            if (a.icon != null) icon.setImageDrawable(a.icon);
            row.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout mid = Ui.col(MainActivity.this);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            mlp.leftMargin = dp(12);
            TextView name = Ui.tv(MainActivity.this, a.label, 14.5f, p.text, true);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            mid.addView(name);
            TextView sub = Ui.tv(MainActivity.this, a.pkg + " · " + a.permCount + " 项权限", 11, p.textSub);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            mid.addView(sub);
            row.addView(mid, mlp);
            TextView tag = Ui.tv(MainActivity.this, a.system ? "系统" : "普通", 11,
                    a.system ? p.danger : p.primary, true);
            tag.setPadding(dp(8), dp(4), dp(8), dp(4));
            tag.setBackground(Ui.bg(MainActivity.this, p.surfaceAlt, 10));
            row.addView(tag);
            row.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, AppDetailActivity.class)
                    .putExtra(AppDetailActivity.EXTRA_PKG, a.pkg)));
            return row;
        }
    }

    private void showDetail(App a) {
        if (!ShizukuReady()) {
            status.setText("未连接 Shizuku：可查看权限，但不能强制修改");
        }
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, a.label));
        box.addView(Sheet.note(this, p, a.pkg + (a.system ? " · 系统应用" : " · 普通应用")
                + "\n应用 UID " + a.uid));
        List<Perm> perms = collect(a);
        LinearLayout content = Ui.col(this);
        content.addView(Ui.tv(this, "共 " + perms.size() + " 项权限 / AppOps", 12, p.textSub));
        for (Perm x : perms) {
            content.addView(permRow(a, x));
        }
        box.addView(Sheet.scroll(this, content, Sheet.heightDp(this, 0.58f)));
        TextView close = Ui.tv(this, "关闭", 14, p.primary, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(0, dp(12), 0, dp(6));
        AlertDialog[] hold = new AlertDialog[1];
        close.setOnClickListener(v -> { if (hold[0] != null) hold[0].dismiss(); });
        box.addView(close);
        hold[0] = Sheet.show(this, p, box);
    }

    private View permRow(App app, Perm x) {
        LinearLayout row = Ui.col(this);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));
        row.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        LinearLayout head = Ui.row(this);
        TextView name = Ui.tv(this, x.label, 13.5f, p.text, true);
        name.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        head.addView(name, lp);
        String st = x.ignored ? "已忽略" : x.errored ? "系统拒绝"
                : x.granted ? "已允许" : "未授予";
        TextView badge = Ui.tv(this, st, 11, x.ignored || x.errored ? p.danger : p.primary, true);
        badge.setPadding(dp(7), dp(3), dp(7), dp(3));
        badge.setBackground(Ui.bg(this, p.surface, 8));
        head.addView(badge);
        row.addView(head);
        TextView tech = Ui.tv(this, x.name, 10.5f, p.textSub);
        tech.setSingleLine(true);
        tech.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(tech);
        if (x.meta != null && x.meta.trim().length() > 0) {
            TextView m = Ui.tv(this, x.meta, 10.5f, x.ignored ? p.danger : p.textSub);
            m.setPadding(0, dp(3), 0, 0);
            row.addView(m);
        }
        LinearLayout ops = Ui.row(this);
        ops.setPadding(0, dp(5), 0, 0);
        TextView allow = small("强制允许", p.primary);
        allow.setOnClickListener(v -> execPerm(app, x, true));
        ops.addView(allow);
        ops.addView(Ui.hspacer(this, 8));
        TextView deny = small("拒绝", p.danger);
        deny.setOnClickListener(v -> execPerm(app, x, false));
        ops.addView(deny);
        row.addView(ops);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(8);
        row.setLayoutParams(rlp);
        return row;
    }

    private TextView small(String text, int color) {
        TextView t = Ui.tv(this, text, 12, color, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setBackground(Ui.bg(this, p.surface, 10));
        Ui.clickable(this, t, p, 10);
        return t;
    }

    private List<Perm> collect(App a) {
        List<Perm> out = new ArrayList<>();
        PackageManager pm = getPackageManager();
        String[] req = a.info.requestedPermissions;
        if (req == null) return out;
        int[] rf = a.info.requestedPermissionsFlags;
        // 用 Shizuku 的 shell 读 appops get，能拿到真实模式、申请时间和拒绝时间；
        // AppOpsManager.getOpsForPackage 是系统 API，普通应用直接调用会拿不到数据。
        String rawOps = ShizukuReady() ? sh("appops get " + q(a.pkg)) : null;
        java.util.Map<String, String> ops = new java.util.LinkedHashMap<>();
        if (rawOps != null) {
            java.util.regex.Pattern pat = java.util.regex.Pattern.compile(
                    "^\\s*([\\w:]+):\\s*(allow|ignore|deny|default|errored|ask)(.*)$",
                    java.util.regex.Pattern.CASE_INSENSITIVE);
            for (String line : rawOps.split("\n")) {
                java.util.regex.Matcher m = pat.matcher(line.trim());
                if (m.matches()) ops.put(m.group(1), line.trim());
            }
        }
        for (int i = 0; i < req.length; i++) {
            Perm x = new Perm();
            x.name = req[i];
            x.label = x.name;
            try {
                PermissionInfo pi = pm.getPermissionInfo(x.name, 0);
                x.label = pi.loadLabel(pm).toString();
            } catch (Throwable ignored) {}
            try {
                x.granted = pm.checkPermission(x.name, a.pkg) == PackageManager.PERMISSION_GRANTED;
            } catch (Throwable ignored) {}
            if (rf != null && i < rf.length) {
                x.granted = (rf[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
            }
            try { x.op = AppOpsManager.permissionToOp(x.name); } catch (Throwable ignored) {}
            if (x.op != null && ops.containsKey(x.op)) {
                x.meta = ops.remove(x.op);
                String lo = x.meta.toLowerCase(Locale.ROOT);
                x.ignored = lo.contains("ignore");
                x.errored = lo.contains("deny") || lo.contains("errored");
            }
            out.add(x);
        }
        // manifest 里没有对应权限、但 appops 明确被忽略/拒绝的操作也列出来
        for (java.util.Map.Entry<String, String> e : ops.entrySet()) {
            String lo = e.getValue().toLowerCase(Locale.ROOT);
            if (!lo.contains("ignore") && !lo.contains("deny") && !lo.contains("errored")) continue;
            Perm x = new Perm();
            x.name = e.getKey();
            x.label = "AppOps · " + e.getKey();
            x.op = e.getKey();
            x.meta = e.getValue();
            x.ignored = lo.contains("ignore");
            x.errored = lo.contains("deny") || lo.contains("errored");
            out.add(x);
        }
        return out;
    }

    private void execPerm(App app, Perm x, boolean allow) {
        if (!ShizukuReady()) { ensureShizuku(); toast("先给 Shizuku 授权"); return; }
        final String cmd;
        if (x.op != null) {
            cmd = "appops set " + q(app.pkg) + " " + q(x.op) + " "
                    + (allow ? "allow" : "ignore") + "; "
                    + (allow ? "pm grant " : "pm revoke ") + q(app.pkg) + " " + q(x.name);
        } else {
            cmd = (allow ? "pm grant " : "pm revoke ") + q(app.pkg) + " " + q(x.name);
        }
        toast("正在执行：" + (allow ? "强制允许" : "拒绝"));
        new Thread(() -> {
            String out = sh(cmd);
            final boolean ok = verify(app.pkg, x.name, x.op, allow);
            ui.post(() -> {
                toast(ok ? "已核验：当前状态为" + (allow ? "允许" : "拒绝") : "系统拒绝或没有变化");
                showDetail(app);
            });
        }, "perm-exec").start();
    }

    private boolean verify(String pkg, String perm, String op, boolean allow) {
        String out;
        if (op != null) out = sh("appops get " + q(pkg) + " " + q(op));
        else out = sh("pm check-permission " + q(pkg) + " " + q(perm));
        if (out == null) return false;
        String s = out.toLowerCase(Locale.ROOT);
        if (allow) {
            if (op != null) return s.contains("allow") && !s.contains("ignore");
            return s.contains("granted") && !s.contains("denied");
        }
        if (op != null) return s.contains("ignore") || s.contains("deny");
        return s.contains("denied");
    }

    private String sh(String cmd) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Object proc = m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            if (proc == null) return null;
            InputStream in = (InputStream) proc.getClass().getMethod("getInputStream").invoke(proc);
            InputStream err = (InputStream) proc.getClass().getMethod("getErrorStream").invoke(proc);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            while ((n = err.read(buf)) > 0) bos.write(buf, 0, n);
            proc.getClass().getMethod("waitFor").invoke(proc);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return "执行失败：" + t.getClass().getSimpleName();
        }
    }

    private String q(String s) { return "'" + s.replace("'", "'\\''") + "'"; }

    private String fmt(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(ms));
    }

    private int dp(int v) { return Ui.dp(this, v); }

    private void toast(String s) {
        Tr.toast(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void showHelp() {
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, "使用说明"));
        box.addView(Sheet.note(this, p,
                "1. 安装并启动 Shizuku（需 root 或无线调试授权）。\n"
                + "2. 回到本插件点「连接 Shizuku」，在弹窗里允许。\n"
                + "3. 搜索或筛选应用，点应用进入权限详情。\n"
                + "4. 「强制允许」执行 pm grant + appops allow；「拒绝」执行 pm revoke + appops ignore。\n"
                + "5. 系统签名级权限无法由 shell 强授，会显示系统返回的原因。\n\n"
                + "显示内容包括：全部已申请权限、AppOps 当前模式、忽略/拒绝状态、申请与拒绝时间、权限标记。"));
        TextView close = Ui.tv(this, "关闭", 14, p.primary, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(0, dp(12), 0, dp(6));
        AlertDialog[] hold = new AlertDialog[1];
        close.setOnClickListener(v -> { if (hold[0] != null) hold[0].dismiss(); });
        box.addView(close);
        hold[0] = Sheet.show(this, p, box);
    }
}
