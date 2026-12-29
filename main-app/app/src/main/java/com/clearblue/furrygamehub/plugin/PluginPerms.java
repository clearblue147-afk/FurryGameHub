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

import android.content.Context;

/**
 * 插件权限总览：这里只列「插件自己声明的权限」，用于让用户一眼看清装了什么、
 * 要了什么；不替用户授权，也不引导开启任何权限。
 */
public final class PluginPerms {

    private PluginPerms() {
    }

    /** 每个插件声明的权限类别；未知插件返回空数组，界面不会缺行。 */
    public static int[] codes(String key) {
        if (key == null) return new int[0];
        switch (key) {
            case "adskip": return new int[]{0,1,2,3,8,10,11};
            case "closeapp": return new int[]{1,2,3,8,13,25};
            case "execompat": return new int[]{0,1,2,4,5,7,12,19,20};
            case "fakecall": return new int[]{1,16,19,26};
            case "files": return new int[]{0,5,25};
            case "furrywall": return new int[]{0,5,22};
            case "inkshelf": return new int[]{0,1,2,8,9};
            case "island": return new int[]{0,1,2,3,4,6,7,12,14,16,17,18,24};
            case "loudalarm": return new int[]{1,2,7,13,15,19,20,21,26};
            case "mcskin": return new int[]{5};
            case "metal": return new int[]{19};
            case "minitools": return new int[]{0,19};
            case "multiwindow": return new int[]{4,8,25};
            case "novelreader": return new int[]{0};
            case "perf": return new int[]{0,1,2,4,8,12,23,25};
            case "permforce": return new int[]{8,25};
            case "spark": return new int[]{1,2,3,4,13,15,20,21};
            case "svgstudio": return new int[]{};
            case "translator": return new int[]{0,1,2,3,4,5,21};
            case "video_audio": return new int[]{0,5};
            case "video_watermark": return new int[]{5};
            case "wifiblock": return new int[]{1,2,8,11};
            case "wifiscreen": return new int[]{0,1,2,3,4,6,12,19,20,21};
            case "zihai": return new int[]{};
            default: return new int[0];
        }
    }

    public static String label(Context c, int code) {
        switch (code) {
            case 0: return L10n.tr(c, "网络", "網路", "Network");
            case 1: return L10n.tr(c, "通知", "通知", "Notifications");
            case 2: return L10n.tr(c, "前台服务", "前景服務", "Foreground service");
            case 3: return L10n.tr(c, "无障碍", "無障礙", "Accessibility");
            case 4: return L10n.tr(c, "悬浮窗", "懸浮視窗", "Overlay");
            case 5: return L10n.tr(c, "存储/文件", "儲存/檔案", "Storage");
            case 6: return L10n.tr(c, "相机", "相機", "Camera");
            case 7: return L10n.tr(c, "麦克风/音频", "麥克風/音訊", "Mic/audio");
            case 8: return L10n.tr(c, "读取已装应用", "讀取已安裝應用", "List installed apps");
            case 9: return L10n.tr(c, "安装应用", "安裝應用", "Install apps");
            case 10: return L10n.tr(c, "使用情况", "使用情形", "Usage access");
            case 11: return L10n.tr(c, "VPN", "VPN", "VPN");
            case 12: return L10n.tr(c, "WIFI", "WIFI", "Wi-Fi");
            case 13: return L10n.tr(c, "开机自启", "開機自啟", "Start on boot");
            case 14: return L10n.tr(c, "通知读取", "通知讀取", "Notification access");
            case 15: return L10n.tr(c, "精确闹钟", "精確鬧鐘", "Exact alarms");
            case 16: return L10n.tr(c, "联系人/通话", "聯絡人/通話", "Contacts/calls");
            case 17: return L10n.tr(c, "位置", "位置", "Location");
            case 18: return L10n.tr(c, "蓝牙", "藍牙", "Bluetooth");
            case 19: return L10n.tr(c, "振动", "震動", "Vibration");
            case 20: return L10n.tr(c, "保持唤醒", "保持喚醒", "Wake lock");
            case 21: return L10n.tr(c, "电池优化豁免", "電池優化豁免", "Battery exemption");
            case 22: return L10n.tr(c, "设置壁纸", "設定桌布", "Wallpaper");
            case 23: return L10n.tr(c, "结束后台进程", "結束背景程序", "Kill background apps");
            case 24: return L10n.tr(c, "修改系统设置", "修改系統設定", "Write system settings");
            case 25: return L10n.tr(c, "跨用户操作", "跨使用者操作", "Cross-user");
            case 26: return L10n.tr(c, "全屏通知", "全螢幕通知", "Full-screen intent");
            case 27: return L10n.tr(c, "设备管理", "裝置管理", "Device admin");
            default: return L10n.tr(c, "其他", "其他", "Other");
        }
    }

    /** 一行摘要，例如「悬浮窗、无障碍、通知」；没有声明权限时返回“无需额外权限”。 */
    public static String summary(Context c, String key) {
        int[] codes = codes(key);
        if (codes.length == 0) return L10n.tr(c, "无需额外权限", "無需額外權限", "No extra permissions");
        StringBuilder sb = new StringBuilder();
        for (int code : codes) {
            if (sb.length() > 0) sb.append("、");
            sb.append(label(c, code));
        }
        return sb.toString();
    }
}
