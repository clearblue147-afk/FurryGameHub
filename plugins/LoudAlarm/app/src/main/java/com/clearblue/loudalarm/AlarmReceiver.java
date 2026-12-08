package com.clearblue.loudalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    public static final String ACTION_ALARM = "com.clearblue.loudalarm.ALARM";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_ALARM.equals(intent.getAction())) return;
        int id = intent.getIntExtra("id", -1);
        Alarm alarm = AlarmStore.find(context, id);
        if (alarm == null || !alarm.enabled) return;

        if (alarm.repeatMask == 0) {
            alarm.enabled = false;
            AlarmStore.put(context, alarm);
        } else {
            AlarmScheduler.schedule(context, alarm);
        }

        Intent svc = new Intent(context, AlarmService.class);
        svc.setAction(AlarmService.ACTION_START);
        svc.putExtra("id", id);
        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc);
        else context.startService(svc);
    }
}
