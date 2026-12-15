package com.inkshelf.reader;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 把墨阁真正需要的权限逐项写清楚，并提供能直接跳转的授权入口。 */
public class PermissionsActivity extends Activity {
    private Palette p;
    private LinearLayout content;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        render();
    }

    private void render() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        root.setPadding(0, statusHeight(), 0, 0);
        ScrollView sv = new ScrollView(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 30));

        LinearLayout top = Ui.row(this);
        TextView back = Ui.tv(this, "‹", 27, p.primary, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 42)));
        top.addView(Ui.tv(this, "权限说明与授权", 19, p.text, true));
        content.addView(top);
        content.addView(Ui.tv(this, "下面不是装饰：不授权对应权限，相关功能就无法工作。", 11, p.textSub));

        boolean install = canInstall();
        permission("安装未知应用", install,
                "安装 Keiyoushi 扩展 APK。没有它，点击安装只会报“无法启动安装器”。",
                "去授权", () -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Throwable t) { openAppSettings(); }
                });

        boolean notify = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        permission("通知", notify,
                "后台缓存漫画时显示进度通知；拒绝后仍可下载，但通知栏不显示。",
                "去授权", () -> {
                    if (Build.VERSION.SDK_INT >= 33) {
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2001);
                    } else openNotificationSettings();
                });

        permission("网络与网络状态", true,
                "搜索 MangaDex、加载章节图片、下载扩展。安装时已自动授予。", null, null);
        permission("前台服务（数据同步）", true,
                "锁屏或切到后台时继续缓存整部漫画；Android 8+ 必须声明。", null, null);
        permission("查询已安装应用", true,
                "识别某个扩展是否已安装、版本是否可更新；只查询扩展包名。", null, null);

        content.addView(Ui.tv(this, "本地导入", 15, p.text, true));
        content.addView(Ui.tv(this, "导入本地漫画文件夹使用系统文件选择器（SAF），墨阁不会申请“所有文件访问”权限，也不会扫描你的整个存储。", 11.5f, p.textSub));

        content.addView(Ui.tv(this, "说明", 15, p.text, true));
        content.addView(Ui.tv(this, "扩展是独立 APK；系统安装确认由 Android 安装器负责，墨阁无法跳过，也不能代替你点“安装”。批量安装时会逐个等待确认。", 11.5f, p.textSub));

        sv.addView(content);
        root.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private void permission(String name, boolean granted, String why, String action, Runnable onClick) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bg(this, p.surface, 16));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        LinearLayout head = Ui.row(this);
        head.addView(Ui.tv(this, name, 14, p.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.tv(this, granted ? "已授权" : "未授权", 10.5f, granted ? p.primary : p.danger, true));
        card.addView(head);
        card.addView(Ui.tv(this, why, 11, p.textSub));
        if (action != null && !granted) {
            TextView btn = Ui.button(this, p, action, p.primary, p.onPrimary, 10);
            btn.setOnClickListener(v -> onClick.run());
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
            blp.topMargin = Ui.dp(this, 10);
            card.addView(btn, blp);
        }
        content.addView(card, lp);
    }

    private boolean canInstall() {
        if (Build.VERSION.SDK_INT < 26) return true;
        try { return getPackageManager().canRequestPackageInstalls(); } catch (Throwable t) { return false; }
    }

    private void openAppSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable ignored) {}
    }

    private void openNotificationSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (Throwable t) { openAppSettings(); }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        if (content != null) render();
    }

    private int statusHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Ui.dp(this, 24);
    }
}
