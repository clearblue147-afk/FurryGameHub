package com.clearblue.novelreader;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 小型封面缓存；只缓存用户正在看的封面，不建长期图片库。 */
public final class ImageLoader {
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    private ImageLoader() { }

    public interface Callback { void done(Bitmap b); }

    public static void load(String url, Callback cb) {
        if (url == null || url.length() == 0) { cb.done(null); return; }
        Bitmap hit = CACHE.get(url);
        if (hit != null) { cb.done(hit); return; }
        IO.execute(() -> {
            Bitmap b = null;
            try {
                byte[] data = Net.getBytes(url, 6L * 1024 * 1024);
                b = BitmapFactory.decodeByteArray(data, 0, data.length);
            } catch (Throwable ignored) { }
            final Bitmap fb = b;
            if (fb != null) CACHE.put(url, fb);
            UI.post(() -> cb.done(fb));
        });
    }
}
