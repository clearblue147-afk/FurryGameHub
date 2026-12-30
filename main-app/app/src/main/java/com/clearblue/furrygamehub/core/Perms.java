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

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

/** 运行时权限只在这里申请一次，避免下载页和链接体检页各自弹一遍。 */
public final class Perms {
    public static final int REQ_NOTIFICATIONS = 901;

    private Perms() {}

    public static void askNotifications(Activity a) {
        if (a == null || Build.VERSION.SDK_INT < 33) return;
        try {
            if (a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED) return;
            SharedPreferences sp = a.getSharedPreferences("fgh_perms", Context.MODE_PRIVATE);
            if (sp.getBoolean("notifications_asked", false)) return;
            sp.edit().putBoolean("notifications_asked", true).apply();
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Perms"); }
    }
}
