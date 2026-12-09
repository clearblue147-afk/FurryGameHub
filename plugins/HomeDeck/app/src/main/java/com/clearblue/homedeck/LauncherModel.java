package com.clearblue.homedeck;

import android.content.Context;

import java.util.List;

/** 桌面数据入口：界面只从这里拿配置，避免 Activity 直接承担持久化与加载。 */
final class LauncherModel {
    private final Context context;
    private DeskConfig config;

    private LauncherModel(Context context, DeskConfig config) {
        this.context = context.getApplicationContext();
        this.config = config;
    }

    static LauncherModel load(Context context) {
        return new LauncherModel(context, DeskConfig.load(context));
    }

    DeskConfig config() {
        return config;
    }

    void reload() {
        config = DeskConfig.load(context);
    }

    void save() {
        config.save(context);
    }

    void loadApps(LoaderTask.Callback callback) {
        LoaderTask.load(context, callback);
    }
}
