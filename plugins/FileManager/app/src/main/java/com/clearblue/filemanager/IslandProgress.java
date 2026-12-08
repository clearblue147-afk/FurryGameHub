package com.clearblue.filemanager;

import android.content.Context;
import android.content.Intent;

/**
 * 把压缩/解压的进度丢给灵动岛：只在装了灵动岛时有用，没装就没人接，不影响功能。
 * percent 传 -1 表示这条任务结束。
 */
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
