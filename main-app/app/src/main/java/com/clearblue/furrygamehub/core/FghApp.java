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
        try {
            DataStore.preload(this);
        } catch (Throwable ignored) {
            /* 预读失败时仍由页面按需加载 */
        }
    }
}
