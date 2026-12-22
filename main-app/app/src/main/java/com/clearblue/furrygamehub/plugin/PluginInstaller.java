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

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;

import java.io.File;

/**
 * 附属插件「视频音频提取器」的快捷入口（历史入口，保留同名方法）。
 * 两个插件真正的实现都在 {@link PluginWare} 里：这里只是把老调用点转到第一个插件，
 * 免得别处的代码和自检要跟着改一遍。
 */
public final class PluginInstaller {

    /** 第一个插件的包名与入口组件。 */
    public static final String PKG = PluginWare.VIDEO_AUDIO.pkg;
    public static final String ACTIVITY = PluginWare.VIDEO_AUDIO.activity;

    /** 第一个插件的下载地址（独立分发，不在主 APK 内）。 */
    public static final String APK_URL = PluginWare.VIDEO_AUDIO.apkUrl;
    /** 下载到本地后用的文件名。 */
    public static final String APK_NAME = PluginWare.VIDEO_AUDIO.apkName;
    /** 安装包存放目录（两个插件共用）。 */
    public static final String APK_DIR = "插件安装包";

    private PluginInstaller() {
    }

    public static File apkDir(Context c) {
        return PluginWare.VIDEO_AUDIO.apkDir(c);
    }

    public static File apkFile(Context c) {
        return PluginWare.VIDEO_AUDIO.apkFile(c);
    }

    public static boolean hasDownloaded(Context c) {
        return PluginWare.VIDEO_AUDIO.hasDownloaded(c);
    }

    public static File download(Context c) {
        return PluginWare.VIDEO_AUDIO.download(c);
    }

    public static PackageInfo info(Context c) {
        return PluginWare.VIDEO_AUDIO.info(c);
    }

    public static boolean isInstalled(Context c) {
        return PluginWare.VIDEO_AUDIO.isInstalled(c);
    }

    public static boolean open(Context c) {
        return PluginWare.VIDEO_AUDIO.open(c);
    }

    public static boolean uninstall(Context c) {
        return PluginWare.VIDEO_AUDIO.uninstall(c);
    }

    public static boolean installViaSystem(Context c) {
        return PluginWare.VIDEO_AUDIO.installViaSystem(c);
    }

    public static Intent systemInstallIntent(Context c) {
        return PluginWare.VIDEO_AUDIO.installIntent(c);
    }

    public static void downloadThenInstall(Activity a) {
        PluginWare.VIDEO_AUDIO.downloadThenInstall(a);
    }
}
