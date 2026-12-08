package com.clearblue.closeapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 重启后如果还有保护中的应用，恢复看门狗。 */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        if (!Protect.all(context).isEmpty()) Protect.start(context);
    }
}
