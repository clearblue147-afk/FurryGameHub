package com.winlator.execompat;

import android.app.Application;

public class CrashApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        RuntimeArch.init(this);
        CrashStore.install(this);
        NativeCrashTrap.install(this);
        AnrWatchdog.start(this);
        // 如果主进程在崩溃页拉起前就被系统回收，下次启动直接把上次日志推到崩溃页。
        if (CrashStore.hasPending(this) && !CrashStore.processName(this).endsWith(":crash")) {
            CrashStore.showCrashPage(this);
        }
    }
}
