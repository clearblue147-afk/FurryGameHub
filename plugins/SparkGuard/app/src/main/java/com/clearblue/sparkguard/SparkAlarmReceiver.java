package com.clearblue.sparkguard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SparkAlarmReceiver extends BroadcastReceiver {
    private boolean lowBattery(Context c) {
        try {
            android.os.BatteryManager bm = (android.os.BatteryManager)
                    c.getSystemService(Context.BATTERY_SERVICE);
            int pct = bm == null ? 100 : bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            return pct >= 0 && pct < 15;
        } catch (Throwable e) {
            return false;
        }
    }

    private boolean isCharging(Context c) {
        try {
            android.content.Intent i = c.registerReceiver(null,
                    new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            int st = i == null ? -1 : i.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
            return st == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                    || st == android.os.BatteryManager.BATTERY_STATUS_FULL;
        } catch (Throwable e) {
            return false;
        }
    }

    private boolean networkUp(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null || cm.getActiveNetworkInfo() == null) return false;
            return cm.getActiveNetworkInfo().isConnected();
        } catch (Throwable e) {
            return true;
        }
    }
    @Override public void onReceive(Context c, Intent i) {
        String id = i == null ? null : i.getStringExtra("task_id");
        if (id == null) return;
        TaskItem t = TaskStore.find(c, id);
        if (t == null || !t.enabled) return;
        if (!Prefs.enabled(c)) return;
        if (lowBattery(c) && !isCharging(c)) {
            Prefs.setStatus(c, "电量低于 15% 且未充电，跳过这次续火花；下次定时会照常尝试");
            SparkScheduler.schedule(c, t);
            return;
        }
        if (!networkUp(c)) {
            Prefs.setStatus(c, "当前没有可用网络，跳过这次续火花，避免打开 App 后停在离线页");
            SparkScheduler.schedule(c, t);
            return;
        }
        SparkRunnerService.start(c, t);
        // 一次性闹钟，跑完排下一天。
        SparkScheduler.schedule(c, t);
    }
}
