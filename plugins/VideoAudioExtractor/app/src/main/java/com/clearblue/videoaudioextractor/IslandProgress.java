package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.content.Intent;

/** 把导出进度丢给灵动岛；没装灵动岛时没人接收，不影响导出。percent = -1 表示结束。 */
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
