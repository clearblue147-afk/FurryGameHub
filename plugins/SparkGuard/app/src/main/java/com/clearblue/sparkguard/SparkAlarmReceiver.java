package com.clearblue.sparkguard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SparkAlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String id = i == null ? null : i.getStringExtra("task_id");
        if (id == null) return;
        TaskItem t = TaskStore.find(c, id);
        if (t == null || !t.enabled) return;
        if (!Prefs.enabled(c)) return;
        SparkRunnerService.start(c, t);
        // 一次性闹钟，跑完排下一天。
        SparkScheduler.schedule(c, t);
    }
}
