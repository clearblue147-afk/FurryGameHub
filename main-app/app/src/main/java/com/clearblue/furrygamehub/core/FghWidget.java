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

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** 桌面 2x1 小组件：只做入口，不往主页面加卡片。 */
public class FghWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_fgh);
            int target = c.getSharedPreferences("fgh_widget", Context.MODE_PRIVATE)
                    .getInt("target", 0);
            Intent open = new Intent(c, target == 1 ? DownloadActivity.class : MainActivity.class);
            if (target == 2) open.putExtra("open_maintenance", true);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.widget_open, pi);
            v.setOnClickPendingIntent(R.id.widget_title, pi);
            mgr.updateAppWidget(id, v);
        }
    }
}
