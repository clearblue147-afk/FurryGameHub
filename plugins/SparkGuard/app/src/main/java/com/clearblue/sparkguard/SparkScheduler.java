package com.clearblue.sparkguard;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public final class SparkScheduler {
    public static final String ACTION_RUN = "com.clearblue.sparkguard.RUN_TASK";
    private SparkScheduler() {}

    public static void scheduleAll(Context c) {
        List<TaskItem> tasks = TaskStore.all(c);
        for (TaskItem t : tasks) {
            cancel(c, t.id);
            if (t.enabled) schedule(c, t);
        }
    }

    public static void schedule(Context c, TaskItem t) {
        int h, m;
        try {
            String[] p = t.time.split(":");
            h = Integer.parseInt(p[0]); m = Integer.parseInt(p[1]);
        } catch (Throwable e) { h = 9; m = 0; }
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, h);
        next.set(Calendar.MINUTE, m);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_MONTH, 1);

        Intent i = new Intent(c, SparkAlarmReceiver.class);
        i.setAction(ACTION_RUN);
        i.putExtra("task_id", t.id);
        PendingIntent pi = PendingIntent.getBroadcast(c, t.id.hashCode(), i,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
            }
            Prefs.setStatus(c, String.format(Locale.CHINA,
                    "已排期：%s 每天 %02d:%02d（%s）", t.contact, h, m, t.profile().name));
        } catch (Throwable e) {
            Prefs.setStatus(c, "排期失败：" + e.getClass().getSimpleName());
        }
    }

    public static void cancel(Context c, String id) {
        Intent i = new Intent(c, SparkAlarmReceiver.class);
        i.setAction(ACTION_RUN);
        PendingIntent pi = PendingIntent.getBroadcast(c, id.hashCode(), i,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pi);
    }
}
