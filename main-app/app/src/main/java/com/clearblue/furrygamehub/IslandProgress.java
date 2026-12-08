package com.clearblue.furrygamehub;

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
        } catch (Throwable ignored) {
        }
    }
}
