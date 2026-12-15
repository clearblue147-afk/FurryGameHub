package com.clearblue.permforce;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

/** 扫描到的每一个应用都有自己的页面：应用简介 + 权限列表 + 原地更新状态。 */
public class AppDetailActivity extends Activity {
    public static final String EXTRA_PKG = "pkg";

    private Palette p;
    private PackageManager pm;
    private PackageInfo info;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private static final class Item {
        String name, label, op, meta;
        boolean granted, ignored, errored, failed;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        pm = getPackageManager();
        String pkg = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PKG);
        if (pkg == null || pkg.length() == 0) { finish(); return; }
        try { info = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS); }
        catch (Throwable t) { finish(); return; }
        setContentView(build());
    }

    private View build() {
        ScrollView scroll = Ui.scroll(this);
        scroll.setBackgroundColor(p.bg);
        LinearLayout root = Ui.col(this);
        root.setPadding(dp(16), dp(12), dp(16), dp(28));

        TextView back = Ui.tv(this, "‹ 返回应用列表", 13.5f, p.primary, true);
        back.setPadding(0, dp(4), 0, dp(10));
        Ui.clickable(this, back, p, 10);
        back.setOnClickListener(v -> finish());
        root.addView(back);

        ApplicationInfo ai = info.applicationInfo;
        String label = label(ai);
        LinearLayout head = Ui.row(this);
        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(pm.getApplicationIcon(ai)); } catch (Throwable ignored) {}
        head.addView(icon, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout names = Ui.col(this);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = dp(12);
        names.addView(Ui.tv(this, label, 20, p.text, true));
        names.addView(Ui.tv(this, info.packageName, 11, p.textSub));
        LinearLayout meta = Ui.row(this);
        meta.setPadding(0, dp(4), 0, 0);
        TextView type = Ui.tv(this, system(ai) ? "系统应用" : "普通应用", 10.5f,
                system(ai) ? p.danger : p.primary, true);
        type.setPadding(dp(7), dp(3), dp(7), dp(3));
        type.setBackground(Ui.bg(this, p.surfaceAlt, 8));
        meta.addView(type);
        meta.addView(Ui.hspacer(this, 6));
        TextView count = Ui.tv(this, (info.requestedPermissions == null ? 0 : info.requestedPermissions.length) + " 项权限",
                10.5f, p.textSub);
        meta.addView(count);
        names.addView(meta);
        head.addView(names, nlp);
        root.addView(head);
        root.addView(Ui.spacer(this, 14));

        root.addView(card("应用简介", intro(label, ai)));
        root.addView(Ui.spacer(this, 12));

        List<Item> items = collect();
        LinearLayout titleRow = Ui.row(this);
        titleRow.addView(Ui.tv(this, "权限与 AppOps", 15, p.text, true));
        titleRow.addView(Ui.hspacer(this, 8));
        titleRow.addView(Ui.tv(this, "共 " + items.size() + " 项", 11.5f, p.textSub));
        root.addView(titleRow);
        root.addView(Ui.tv(this, "操作后在此页原位更新状态，不会再弹出新窗口。", 11.5f, p.textSub));
        root.addView(Ui.spacer(this, 8));

        for (Item x : items) root.addView(permRow(x));

        root.addView(Ui.spacer(this, 10));
        root.addView(Ui.tv(this, "提示：签名级权限、系统专属权限无法由 shell 强授时，会在此处直接显示“失败”，不会假装成功。",
                11.5f, p.textSub));
        scroll.addView(root);
        return scroll;
    }

    private View card(String title, String body) {
        LinearLayout c = Ui.col(this);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setBackground(Ui.bg(this, p.surface, 16));
        c.addView(Ui.tv(this, title, 13.5f, p.text, true));
        TextView t = Ui.tv(this, body, 12, p.textSub);
        t.setPadding(0, dp(6), 0, 0);
        t.setLineSpacing(dp(3), 1f);
        c.addView(t);
        return c;
    }

    private String intro(String label, ApplicationInfo ai) {
        StringBuilder s = new StringBuilder();
        s.append("这是什么：").append(label).append(system(ai) ? " 是一个系统应用。" : " 是一个普通应用。")
                .append("下面的权限列表来自它的 Manifest 和 AppOps 实际状态。\n\n");
        s.append("包名：").append(info.packageName).append("\n");
        s.append("版本：").append(info.versionName == null ? "未知" : info.versionName)
                .append("（versionCode ").append(info.getLongVersionCode()).append("）\n");
        s.append("UID：").append(ai.uid).append("\n");
        s.append("首次安装：").append(time(info.firstInstallTime)).append("\n");
        s.append("最近更新：").append(time(info.lastUpdateTime)).append("\n");
        s.append("目标 SDK：").append(ai.targetSdkVersion).append("\n");
        try {
            CharSequence d = ai.loadDescription(pm);
            if (!TextUtils.isEmpty(d)) s.append("\n应用自述：").append(d);
        } catch (Throwable ignored) {}
        return s.toString();
    }

    private LinearLayout permRow(Item x) {
        LinearLayout row = Ui.col(this);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(Ui.bg(this, p.surface, 14));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(8);
        row.setLayoutParams(rlp);

        LinearLayout head = Ui.row(this);
        TextView name = Ui.tv(this, x.label, 13.5f, p.text, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = Ui.tv(this, "", 10.5f, p.primary, true);
        badge.setPadding(dp(7), dp(3), dp(7), dp(3));
        head.addView(badge);
        paintBadge(badge, x);
        row.addView(head);

        TextView tech = Ui.tv(this, x.name, 10.5f, p.textSub);
        tech.setSingleLine(true);
        tech.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(tech);
        if (x.meta != null && x.meta.length() > 0) {
            TextView m = Ui.tv(this, x.meta, 10.5f, x.ignored || x.errored ? p.danger : p.textSub);
            m.setPadding(0, dp(2), 0, 0);
            row.addView(m);
        }

        LinearLayout ops = Ui.row(this);
        ops.setPadding(0, dp(5), 0, 0);
        TextView allow = small("强制允许", p.primary);
        allow.setOnClickListener(v -> exec(x, true, badge));
        ops.addView(allow);
        ops.addView(Ui.hspacer(this, 8));
        TextView deny = small("拒绝", p.danger);
        deny.setOnClickListener(v -> exec(x, false, badge));
        ops.addView(deny);
        row.addView(ops);
        return row;
    }

    private TextView small(String text, int color) {
        TextView t = Ui.tv(this, text, 12, color, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setBackground(Ui.bg(this, p.surfaceAlt, 10));
        Ui.clickable(this, t, p, 10);
        return t;
    }

    private void paintBadge(TextView b, Item x) {
        String st = x.failed ? "失败" : x.ignored ? "已忽略" : x.errored ? "系统拒绝"
                : x.granted ? "已允许" : "未授予";
        b.setText(st);
        b.setTextColor(x.failed || x.ignored || x.errored ? p.danger : p.primary);
        b.setBackground(Ui.bg(this, p.surfaceAlt, 8));
    }

    private List<Item> collect() {
        List<Item> out = new ArrayList<>();
        String[] req = info.requestedPermissions;
        if (req == null) req = new String[0];
        int[] rf = info.requestedPermissionsFlags;
        String raw = ready() ? sh("appops get " + q(info.packageName)) : null;
        Map<String, String> ops = new LinkedHashMap<>();
        if (raw != null) {
            Pattern pat = Pattern.compile("^\\s*([\\w:]+):\\s*(allow|ignore|deny|default|errored|ask)(.*)$",
                    Pattern.CASE_INSENSITIVE);
            for (String line : raw.split("\n")) {
                Matcher m = pat.matcher(line.trim());
                if (m.matches()) ops.put(m.group(1), line.trim());
            }
        }
        for (int i = 0; i < req.length; i++) {
            Item x = new Item();
            x.name = req[i];
            x.label = req[i];
            try {
                PermissionInfo pi = pm.getPermissionInfo(x.name, 0);
                x.label = pi.loadLabel(pm).toString();
            } catch (Throwable ignored) {}
            if (rf != null && i < rf.length)
                x.granted = (rf[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
            try { x.op = AppOpsManager.permissionToOp(x.name); } catch (Throwable ignored) {}
            if (x.op != null && ops.containsKey(x.op)) {
                x.meta = ops.remove(x.op);
                String lo = x.meta.toLowerCase(Locale.ROOT);
                x.ignored = lo.contains("ignore");
                x.errored = lo.contains("deny") || lo.contains("errored");
            }
            out.add(x);
        }
        for (Map.Entry<String, String> e : ops.entrySet()) {
            String lo = e.getValue().toLowerCase(Locale.ROOT);
            if (!lo.contains("ignore") && !lo.contains("deny") && !lo.contains("errored")) continue;
            Item x = new Item();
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

    private void exec(Item x, boolean allow, TextView badge) {
        if (!ready()) {
            toast("先连接并授权 Shizuku");
            return;
        }
        final String cmd;
        if (x.op != null) {
            cmd = "appops set " + q(info.packageName) + " " + q(x.op) + " "
                    + (allow ? "allow" : "ignore") + "; "
                    + (allow ? "pm grant " : "pm revoke ") + q(info.packageName) + " " + q(x.name);
        } else {
            cmd = (allow ? "pm grant " : "pm revoke ") + q(info.packageName) + " " + q(x.name);
        }
        toast("执行中：" + (allow ? "强制允许" : "拒绝"));
        new Thread(() -> {
            String out = sh(cmd);
            final boolean ok = verify(info.packageName, x.name, x.op, allow);
            final boolean bad = !ok;
            ui.post(() -> {
                x.failed = bad;
                if (!bad) {
                    x.granted = allow;
                    x.ignored = !allow;
                    x.errored = false;
                    x.meta = null;
                }
                paintBadge(badge, x);
                toast(ok ? "已核验：当前状态为" + (allow ? "允许" : "拒绝") : "系统拒绝或没有变化");
            });
        }, "perm-detail").start();
    }

    private boolean isError(String out) {
        if (out == null) return true;
        String s = out.toLowerCase(Locale.ROOT);
        return s.contains("error") || s.contains("failure") || s.contains("exception")
                || s.contains("not found");
    }

    /** 以系统真实状态为准：命令没有输出“成功”也算成功，只要核验结果为允许/拒绝。 */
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

    private boolean ready() {
        if (rootReady()) return true;
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    /** 没有 Shizuku 时退回 root；只探测 su 能不能真的执行 id。 */
    private boolean rootReady() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            java.io.InputStream in = p.getInputStream();
            byte[] buf = new byte[256];
            int n = in.read(buf);
            p.waitFor();
            return n > 0 && new String(buf, 0, n).contains("uid=0");
        } catch (Throwable e) {
            return false;
        }
    }

    private String sh(String cmd) {
        if (rootReady()) {
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                java.io.InputStream in = p.getInputStream();
                java.io.InputStream err = p.getErrorStream();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                while ((n = err.read(buf)) > 0) bos.write(buf, 0, n);
                p.waitFor();
                return bos.toString("UTF-8");
            } catch (Throwable t) {
                return "执行失败：" + t.getClass().getSimpleName();
            }
        }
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
    private boolean system(ApplicationInfo ai) {
        return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
    }
    private String label(ApplicationInfo ai) {
        try { return pm.getApplicationLabel(ai).toString(); }
        catch (Throwable t) { return info.packageName; }
    }
    private String time(long ms) {
        if (ms <= 0) return "未知";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date(ms));
    }
    private void toast(String s) {
        Tr.toast(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }
    private int dp(int v) { return Ui.dp(this, v); }
}
