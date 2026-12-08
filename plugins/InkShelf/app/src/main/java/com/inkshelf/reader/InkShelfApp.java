package com.inkshelf.reader;

import android.app.Application;

/** 进程入口：只安装本地崩溃日志，不初始化网络或内容。 */
public class InkShelfApp extends Application {
    /** Keiyoushi 官方仓库：1,700+ 扩展、两万余图源；首次启动只登记地址，不自动下载。 */
    public static final String KEIYOUSHI_INDEX =
            "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json";

    @Override public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
        seedOfficialRepo();
    }

    private void seedOfficialRepo() {
        try {
            if (Store.sp(this).getBoolean("keiyoushi_repo_seeded", false)) return;
            if (Store.repo(this, KEIYOUSHI_INDEX) == null) {
                Store.Repo r = new Store.Repo();
                r.url = KEIYOUSHI_INDEX;
                r.name = "Keiyoushi 官方仓库";
                r.enabled = true;
                r.priority = 10;
                Store.saveRepo(this, r);
            }
            Store.sp(this).edit().putBoolean("keiyoushi_repo_seeded", true).apply();
        } catch (Throwable ignored) {}
    }
}
