package com.inkshelf.reader;

import androidx.activity.ComponentActivity;
import android.os.Bundle;
import android.view.View;

/** 关于页：正文已迁到 feature-about 的 Compose 页面，Java 只负责窗口与版本号。 */
public class AboutActivity extends ComponentActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Palette p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        String version = "1.4.0034";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable ignored) {}
        setContentView(com.inkshelf.feature.about.AboutViewFactory.create(this, version, p.dark));
    }
}
