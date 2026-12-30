package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Application;

/**
 * 进程级入口：把崩溃捕获装在所有 Activity / 页面构建之前。
 *
 * 之前是在 MainActivity.onCreate 里安装，若异常发生在 super.onCreate、主题加载或
 * Application 初始化阶段，就来不及落盘，表现就是“点开图标闪一下就没了、下次也不一定能打开”。
 * 放到 Application 里可以把这段窗口尽量缩小，并且只做很轻的初始化，不在主线程扫描目录。
 */
public class FghApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        try { Boot.begin(); } catch (Throwable ignored) { }
        try {
            CrashLog.install(this);
        } catch (Throwable ignored) {
            /* 崩溃捕获自身不能阻止应用启动 */
        }
        try {
            AppLog.init(this);
        } catch (Throwable ignored) {
            /* 日志初始化失败时仍允许正常进入主界面 */
        }
        /* 界面卡死看门狗：卡住时把主线程栈写进日志，方便下次直接定位 */
        /* 性能自保：帧时间跟不上就自动关流光、降玻璃档位，别把主线程吃满导致无响应 */
        try {
            Perf.install();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
        try {
            UiWatch.install();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
        try {
            DataStore.preload(this);
        } catch (Throwable ignored) {
            /* 预读失败时仍由页面按需加载 */
        }
        /* 每个 Activity 建好后统一把系统栏图标调成跟底色相反的明暗，不用逐个页面去写 */
        try {
            registerActivityLifecycleCallbacks(new android.app.Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityCreated(android.app.Activity a, android.os.Bundle b) {
                    final android.app.Activity act = a;
                    act.getWindow().getDecorView().post(new Runnable() {
                        @Override public void run() { Bars.sync(act); }
                    });
                    /* 全局防连点：整页按钮 620ms 内只放行一次，连点会回一句「已经收到了」 */
                    try { com.clearblue.furrygamehub.ui.Clicks.install(act); }
                    catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                }

                @Override public void onActivityStarted(android.app.Activity a) { }

                @Override public void onActivityResumed(android.app.Activity a) {
                    /* 从系统设置里改完深浅色再回来，也重新算一次 */
                    try { Bars.sync(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                    /* 回到前台时再扫一遍视图树：这期间新建的控件也要加闸门 */
                    try { com.clearblue.furrygamehub.ui.Clicks.install(a); }
                    catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                    /* 帧时间自保只在「真的有页面在画」时挂上：静止的页面、退到后台都不再被逐帧叫醒 */
                    try { com.clearblue.furrygamehub.ui.Perf.attach(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                    /* 界面卡死看门狗同步改成前台才转 */
                    try { com.clearblue.furrygamehub.data.UiWatch.setForeground(true); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                }

                @Override public void onActivityPaused(android.app.Activity a) {
                    try { com.clearblue.furrygamehub.ui.Perf.detach(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                    try { com.clearblue.furrygamehub.data.UiWatch.setForeground(false); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FghApp"); }
                }

                @Override public void onActivityStopped(android.app.Activity a) { }

                @Override public void onActivitySaveInstanceState(android.app.Activity a, android.os.Bundle b) { }

                @Override public void onActivityDestroyed(android.app.Activity a) { }
            });
        } catch (Throwable ignored) {
            /* 注册失败时退回系统默认画法，不影响启动 */
        }
    }
}
