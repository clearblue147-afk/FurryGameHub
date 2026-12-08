package com.clearblue.furrywall;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/** 静态壁纸直接写；动态壁纸只能拉起系统选择器，不能静默替换。 */
public final class WallpaperSetter {
    private WallpaperSetter() {}

    public static void setStatic(final Context c, final WallpaperItem item) {
        final Handler h = new Handler(Looper.getMainLooper());
        Toast.makeText(c, "正在写入静态壁纸…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap b = item.hasLayers() ? LayerRenderer.composite(c, item, 0) : ImageLoader.original(c, item);
                boolean ok = false;
                if (b != null) {
                    try {
                        WallpaperManager wm = WallpaperManager.getInstance(c);
                        if (!wm.isWallpaperSupported()) throw new IllegalStateException("unsupported");
                        wm.setBitmap(b);
                        ok = true;
                    } catch (Throwable t) { ok = false; }
                }
                final boolean good = ok;
                h.post(new Runnable() {
                    @Override public void run() {
                        if (good) UsageLog.record(c, item);
                        Toast.makeText(c, good ? "已设为静态壁纸" : "设置失败：系统不允许或图片加载失败",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }, "fw-static-wallpaper").start();
    }

    public static void launchLive(Activity a) {
        try {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(a, FurryWallpaperService.class));
            a.startActivity(i);
        } catch (Throwable t) {
            openLiveChooser(a);
        }
    }

    public static void openLiveChooser(Activity a) {
        try {
            a.startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
        } catch (Throwable t) {
            Toast.makeText(a, "系统没有动态壁纸选择器", Toast.LENGTH_LONG).show();
        }
    }
}
