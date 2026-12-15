package com.clearblue.wifiblock;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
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
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 每个扫描到的应用都有自己的页面：应用简介 + 断网开关，开关在详情页和列表页都能用。 */
public class AppDetailActivity extends Activity {
    public static final String EXTRA_PKG = "pkg";
    private Palette p;
    private PackageManager pm;
    private PackageInfo info;
    private String pkg;
    private Switch master;
    private TextView state;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        pm = getPackageManager();
        pkg = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PKG);
        if (pkg == null || pkg.length() == 0) { finish(); return; }
        try { info = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS); }
        catch (Throwable t) { finish(); return; }
        setContentView(build());
        refreshState();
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
        names.addView(Ui.tv(this, pkg, 11, p.textSub));
        LinearLayout meta = Ui.row(this);
        meta.setPadding(0, dp(4), 0, 0);
        TextView type = Ui.tv(this, system(ai) ? "系统应用" : "普通应用", 10.5f,
                system(ai) ? p.danger : p.primary, true);
        type.setPadding(dp(7), dp(3), dp(7), dp(3));
        type.setBackground(Ui.bg(this, p.surfaceAlt, 8));
        meta.addView(type);
        meta.addView(Ui.hspacer(this, 6));
        TextView net = Ui.tv(this, hasInternet() ? "申请了网络权限" : "未申请网络权限", 10.5f, p.textSub);
        meta.addView(net);
        names.addView(meta);
        head.addView(names, nlp);
        root.addView(head);
        root.addView(Ui.spacer(this, 14));

        root.addView(card("应用简介", intro(label, ai)));
        root.addView(Ui.spacer(this, 12));

        LinearLayout control = Ui.col(this);
        control.setPadding(dp(14), dp(14), dp(14), dp(14));
        control.setBackground(Ui.bg(this, p.surface, 16));
        LinearLayout row = Ui.row(this);
        row.addView(Ui.tv(this, "网络开关", 14, p.text, true));
        row.addView(Ui.hspacer(this, 8));
        state = Ui.tv(this, "", 11.5f, p.textSub);
        row.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        master = new TrSwitch(this);
        row.addView(master);
        control.addView(row);
        control.addView(Ui.tv(this, "打开后：该应用的 WiFi / 移动数据都会被本地 VPN 丢弃；关闭后恢复。列表页的开关与此处同步。",
                11.5f, p.textSub));
        root.addView(control);
        root.addView(Ui.spacer(this, 12));

        root.addView(card("说明", "这个页面是该应用自己的简介和断网控制页。你在列表页点整行会进入这里；列表右侧的开关仍然可以直接开关，不需要进详情页。\n\n"
                + (hasInternet() ? "它申请了 INTERNET 权限，所以断网开关会实际影响它的联网。"
                : "它没有申请 INTERNET 权限，本身可能不需要联网；开关仍会记录，但可能看不到明显效果。")));

        master.setOnCheckedChangeListener((btn, on) -> {
            BlockStore.setBlocked(this, pkg, on);
            BlockVpn.sync(this);
            refreshState();
            toast(on ? "已加入断网名单" : "已恢复该应用联网");
        });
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
                .append("它和其他应用一样有自己的包名、版本和权限；这个页面把它的基本信息与断网状态放在一起。\n\n");
        s.append("包名：").append(pkg).append("\n");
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

    private void refreshState() {
        if (master == null) return;
        boolean on = BlockStore.isBlocked(this, pkg);
        master.setOnCheckedChangeListener(null);
        master.setChecked(on);
        master.setOnCheckedChangeListener((btn, v) -> {
            BlockStore.setBlocked(this, pkg, v);
            BlockVpn.sync(this);
            refreshState();
            toast(v ? "已加入断网名单" : "已恢复该应用联网");
        });
        if (state != null) state.setText(on ? "断网中" : "正常联网");
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == BlockVpn.REQ_VPN) {
            if (res == RESULT_OK) BlockVpn.start(this);
            else toast("没有授予 VPN 权限，断网没有启动");
            refreshState();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshState();
    }

    private boolean hasInternet() {
        try { return pm.checkPermission(android.Manifest.permission.INTERNET, pkg)
                == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }
    private boolean system(ApplicationInfo ai) {
        return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
    }
    private String label(ApplicationInfo ai) {
        try { return pm.getApplicationLabel(ai).toString(); }
        catch (Throwable t) { return pkg; }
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
