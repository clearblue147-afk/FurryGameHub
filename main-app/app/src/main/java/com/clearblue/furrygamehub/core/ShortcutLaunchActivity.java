package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** 桌面长按图标后的快捷方式入口；不在主页面里直接展示这些入口。 */
public class ShortcutLaunchActivity extends Activity {
    public static final String EXTRA_PKG = "pkg";
    public static final String EXTRA_ACT = "act";
    public static final String EXTRA_ACTION = "action";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            String action = getIntent().getStringExtra(EXTRA_ACTION);
            if ("download".equals(action)) {
                Intent i = new Intent(this, DownloadActivity.class);
                startActivity(i);
            } else if ("doctor".equals(action)) {
                Intent i = new Intent(this, MainActivity.class);
                i.putExtra("open_doctor", true);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(i);
            } else if ("scan".equals(action)) {
                Intent i = new Intent(this, com.clearblue.furrygamehub.ui.QrScanActivity.class);
                startActivity(i);
            } else if ("card".equals(action)) {
                /* 本机还没注册的话，这一页自己会提示「先完成注册」，不在这里拦 */
                CardQrActivity.open(this, null, null);
            } else if ("wifi".equals(action)) {
                PluginWare.Item item = PluginWare.byKey("wifiscreen");
                if (item.isInstalled(this)) {
                    if (!item.open(this)) Toast.makeText(this, "插件启动失败，请到主软件自检", Toast.LENGTH_LONG).show();
                } else {
                    Intent i = new Intent(this, DetailActivity.class);
                    i.putExtra(DetailActivity.EXTRA_TYPE, DetailActivity.TYPE_PLUGIN);
                    i.putExtra(DetailActivity.EXTRA_INDEX, PluginWare.all().indexOf(item));
                    i.putExtra(DetailActivity.EXTRA_TITLE, item.name(this));
                    startActivity(i);
                }
            } else {
                String pkg = getIntent().getStringExtra(EXTRA_PKG);
                String act = getIntent().getStringExtra(EXTRA_ACT);
                /* 本组件对桌面快捷方式开放；只允许启动主软件登记过的插件入口，
                   不能被其他应用塞任意包名/组件名当成通用启动器。 */
                if (pkg != null && act != null && knownPlugin(pkg, act)) {
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.setComponent(new ComponentName(pkg, act));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ShortcutLaunchActivity"); }
        finish();
    }

    /** 只认 PluginWare 里登记过的插件入口，且插件必须已经安装。 */
    private boolean knownPlugin(String pkg, String act) {
        for (PluginWare.Item item : PluginWare.all()) {
            if (item.pkgForDevice().equals(pkg) && item.activity.equals(act) && item.isInstalled(this)) {
                return true;
            }
        }
        return false;
    }
}
