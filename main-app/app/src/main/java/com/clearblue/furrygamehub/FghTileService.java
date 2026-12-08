package com.clearblue.furrygamehub;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;

/** 下拉快捷设置里的入口：直接打开下载中心。 */
@TargetApi(24)
public class FghTileService extends TileService {
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Override public void onClick() {
        super.onClick();
        try {
            Intent i = new Intent(this, DownloadActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 0, i,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
                startActivityAndCollapse(pi);
            } else if (Build.VERSION.SDK_INT >= 24) {
                startActivityAndCollapse(i);
            } else startActivity(i);
        } catch (Throwable ignored) {
        }
    }
}
