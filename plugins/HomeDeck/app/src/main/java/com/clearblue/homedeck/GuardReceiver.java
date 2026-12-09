package com.clearblue.homedeck;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 跑在 :guard 进程里，进程被杀后靠闹钟把这里拉起来，继续尝试恢复桌面。 */
public class GuardReceiver extends BroadcastReceiver {
    static final String ACTION_RETRY = "com.clearblue.homedeck.RETRY";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        if (ACTION_RETRY.equals(intent.getAction())) {
            CrashGuard.handleRetry(context.getApplicationContext());
        }
    }
}
