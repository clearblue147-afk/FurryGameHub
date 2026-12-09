package com.clearblue.homedeck;

import android.app.Application;

/** 只做一件事：把崩溃守护装上，必须比任何界面都早。 */
public class HomeDeckApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashGuard.install(this);
        CrashGuard.ensureChannel(this);
    }
}
