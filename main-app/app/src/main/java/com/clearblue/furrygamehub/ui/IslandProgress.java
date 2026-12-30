package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.content.Intent;

/** 下载插件包时把进度丢给灵动岛；没装岛就没人接，不影响下载。 */
public final class IslandProgress {
    private IslandProgress() {}

    public static void send(Context c, String label, int percent) {
        try {
            Intent i = new Intent("com.clearblue.dynamicisland.PROGRESS");
            i.setPackage("com.clearblue.dynamicisland");
            i.putExtra("label", label);
            i.putExtra("percent", percent);
            c.sendBroadcast(i);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "IslandProgress"); }
    }
}
