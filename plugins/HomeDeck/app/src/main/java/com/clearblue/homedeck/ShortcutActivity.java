package com.clearblue.homedeck;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * 桌面入口：清掉"安全模式"、重新启用 HOME 组件，然后进入桌面本体。
 * 是否设为默认主屏幕交给桌面里的顶部提示和设置面板处理，避免入口页卡在系统确认页。
 */
public class ShortcutActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (CrashGuard.safeMode(this)) {
            CrashGuard.clearSafe(this);
        }
        // 安全模式退出后也必须重新启用 HOME 组件，否则系统选择器里看不到它。
        CrashGuard.enableHome(this);
        go();
    }

    private void go() {
        Intent i = new Intent(this, DesktopActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(i);
        finish();
    }
}
