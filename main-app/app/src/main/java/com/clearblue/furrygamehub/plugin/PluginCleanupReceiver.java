package com.clearblue.furrygamehub.plugin;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** 系统确认插件安装/更新完成后，清理对应的下载 APK 和旧版本安装包。 */
public class PluginCleanupReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_PACKAGE_ADDED.equals(action)
                && !Intent.ACTION_PACKAGE_REPLACED.equals(action)) return;
        Uri data = intent.getData();
        if (data == null) return;
        String pkg = data.getSchemeSpecificPart();
        PluginWare.cleanupForPackage(c.getApplicationContext(), pkg);
        for (PluginWare.Item item : PluginWare.all()) {
            if (item.pkgForDevice().equals(pkg)) {
                AppLog.init(c.getApplicationContext());
                AppLog.add("INSTALL", "插件安装/更新完成 " + pkg);
                Notifier.done(c, "安装完成", item.name(c) + " 已安装，可回主软件打开");
                try {
                    android.widget.Toast.makeText(c.getApplicationContext(),
                            item.name(c.getApplicationContext()) + " 已安装，可回主软件打开",
                            android.widget.Toast.LENGTH_LONG).show();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PluginCleanupReceiver"); }
                break;
            }
        }
    }
}
