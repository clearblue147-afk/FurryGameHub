package com.clearblue.storagelab;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class StorageWidgetProvider extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(c));
    }

    static RemoteViews build(Context c) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_storage);
        long total = 0, free = 0;
        for (StorageProbe.Volume v : StorageProbe.volumes(c)) { total += v.total; free += v.free; }
        int pct = total <= 0 ? 0 : (int)(free * 100 / total);
        rv.setTextViewText(R.id.widget_title, "存储健康");
        rv.setTextViewText(R.id.widget_value, pct + "% 可用");
        rv.setTextViewText(R.id.widget_sub, StorageProbe.fmtBytes(free) + " / " + StorageProbe.fmtBytes(total));
        Intent i = new Intent(c, DiskLabActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        return rv;
    }
}
