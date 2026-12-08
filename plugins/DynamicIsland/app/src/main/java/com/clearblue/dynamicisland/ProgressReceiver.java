package com.clearblue.dynamicisland;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 给另外两个插件（文件管理、视频音频提取）用的进度上报口：
 * sendBroadcast(new Intent("com.clearblue.dynamicisland.PROGRESS")
 *     .setPackage("com.clearblue.dynamicisland")
 *     .putExtra("label", "压缩中").putExtra("percent", 42));
 * percent 传 -1 表示这条任务结束，岛上的那条会消失。
 */
public class ProgressReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null) return;
        try {
            int pct = i.getIntExtra("percent", -1);
            String label = i.getStringExtra("label");
            if (pct >= 0 && label != null && label.length() > 0) {
                org.json.JSONObject page = new org.json.JSONObject();
                page.put("page", "progress");
                page.put("pkg", "__legacy__");
                page.put("app", label);
                page.put("title", label);
                page.put("pct", pct);
                page.put("updated", System.currentTimeMillis());
                org.json.JSONObject old = IslandPageStore.get(c);
                if (old == null || IslandPageStore.priority(old.optString("page")) <= 50) {
                    IslandPageStore.set(c, page);
                }
            } else if (pct < 0) {
                org.json.JSONObject old = IslandPageStore.get(c);
                if (old != null && "__legacy__".equals(old.optString("pkg"))) IslandPageStore.set(c, null);
            }
            Intent s = new Intent(c, IslandService.class);
            s.setAction(IslandService.ACTION_PROGRESS);
            s.putExtra("label", i.getStringExtra("label"));
            s.putExtra("percent", i.getIntExtra("percent", -1));
            if (android.os.Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
            else c.startService(s);
        } catch (Throwable ignored) {
        }
    }
}
