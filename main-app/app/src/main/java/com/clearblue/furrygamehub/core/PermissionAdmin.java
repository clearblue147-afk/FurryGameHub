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

import android.content.Context;
import android.content.pm.PackageInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 权限管理：列出本软件申请到的权限，以及附属插件申请的权限。 */
public final class PermissionAdmin {

    /** 一条权限记录。 */
    public static final class Item {
        public final String permission;
        public final String label;
        public final String group;

        Item(String permission, String label, String group) {
            this.permission = permission;
            this.label = label;
            this.group = group;
        }
    }

    private PermissionAdmin() {
    }

    /** 常用权限的中文说明；没收录的原样显示系统名。 */
    private static final Map<String, String> LABELS = new LinkedHashMap<String, String>();

    static {
        LABELS.put("android.permission.INTERNET", "联网访问（打开网页 / 更新内容）");
        LABELS.put("android.permission.ACCESS_NETWORK_STATE", "读取网络连接状态");
        LABELS.put("android.permission.READ_EXTERNAL_STORAGE", "读取存储中的文件");
        LABELS.put("android.permission.WRITE_EXTERNAL_STORAGE", "写入存储（旧系统使用）");
        LABELS.put("android.permission.MANAGE_EXTERNAL_STORAGE", "访问存储上的文件（写日志与安装包）");
        LABELS.put("android.permission.REQUEST_INSTALL_PACKAGES", "安装应用（用于安装附属插件）");
        LABELS.put("android.permission.POST_NOTIFICATIONS", "发送通知");
        LABELS.put("android.permission.READ_MEDIA_AUDIO", "读取音频文件");
        LABELS.put("android.permission.READ_MEDIA_VIDEO", "读取视频文件");
        LABELS.put("android.permission.RECORD_AUDIO", "录音");
        LABELS.put("android.permission.MANAGE_EXTERNAL_STORAGE", "访问存储上的全部文件（浏览与整理文件）");
        LABELS.put("android.permission.READ_MEDIA_IMAGES", "读取图片文件");
        LABELS.put("android.permission.QUERY_ALL_PACKAGES", "读取已安装应用列表");
    }

    public static String labelOf(String permission) {
        String label = LABELS.get(permission);
        return label == null ? permission : label;
    }

    /** 本软件自己的权限。 */
    public static List<Item> own(Context c) {
        return collect(c, c.getPackageName());
    }

    /** 某个附属插件的权限（已安装读已装版本，未装但本地有安装包就读安装包）。 */
    public static List<Item> plugin(Context c, PluginWare.Item ware) {
        PackageInfo info = ware.info(c);
        List<Item> out = new ArrayList<Item>();
        if (info == null || info.requestedPermissions == null) return out;
        for (String p : info.requestedPermissions) {
            out.add(new Item(p, labelOf(p), ware.key));
        }
        return out;
    }

    /** 第一个插件（视频音频提取器）的权限，给历史调用点用。 */
    public static List<Item> plugin(Context c) {
        return plugin(c, PluginWare.VIDEO_AUDIO);
    }

    private static List<Item> collect(Context c, String pkg) {
        List<Item> out = new ArrayList<Item>();
        try {
            PackageInfo info = c.getPackageManager().getPackageInfo(pkg,
                    android.content.pm.PackageManager.GET_PERMISSIONS);
            if (info.requestedPermissions != null) {
                for (String p : info.requestedPermissions) {
                    out.add(new Item(p, labelOf(p), "own"));
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PermissionAdmin"); }
        return out;
    }
}
