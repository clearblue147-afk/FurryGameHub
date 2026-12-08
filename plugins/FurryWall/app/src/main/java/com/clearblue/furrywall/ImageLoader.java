package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 封面内存 + 磁盘缓存；只在列表可见时下载缩略图。 */
public final class ImageLoader {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "fw-image"); t.setDaemon(true); return t;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(28 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b == null ? 0 : b.getByteCount(); }
    };

    private ImageLoader() {}

    public static void load(final Context c, final WallpaperItem item, final ImageView view, final int maxSide) {
        if (view == null || item == null) return;
        final String tag = item.isLocal() && item.localPath != null ? item.localPath
                : (item.thumbUrl != null && item.thumbUrl.length() > 0 ? item.thumbUrl : item.fullUrl);
        view.setTag(tag);
        Bitmap b = CACHE.get(tag);
        if (b != null && !b.isRecycled()) { view.setImageBitmap(b); return; }
        view.setImageDrawable(null);
        view.setBackgroundColor(MintPalette.SURFACE_ALT);
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bitmap = get(c, item, maxSide);
                if (bitmap == null) return;
                CACHE.put(tag, bitmap);
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (tag.equals(view.getTag()) && view.isAttachedToWindow()) view.setImageBitmap(bitmap);
                    }
                });
            }
        });
    }

    public static Bitmap get(Context c, WallpaperItem item, int maxSide) {
        if (item == null) return null;
        if (item.isLocal() && item.localPath != null) {
            Bitmap b = decodeFile(item.localPath, maxSide);
            if (b != null) return b;
        }
        String[] urls = new String[]{item.thumbUrl, item.previewUrl, item.fullUrl};
        for (String u : urls) {
            if (u == null || u.length() == 0) continue;
            Bitmap b = fromDisk(c, u, maxSide);
            if (b != null) return b;
            b = Net.bitmap(u, 12000, maxSide);
            if (b != null) { saveDisk(c, u, b); return b; }
        }
        return null;
    }

    public static Bitmap full(Context c, WallpaperItem item, int maxSide) {
        if (item == null) return null;
        if (item.isLocal() && item.localPath != null) {
            Bitmap b = decodeFile(item.localPath, maxSide);
            if (b != null) return b;
        }
        // 壁纸引擎/静态壁纸传入 0：直接读原图，不走缩略图磁盘缓存，也不再压成 JPEG。
        if (maxSide <= 0) {
            String full = item.fullUrl;
            if (full != null && full.length() > 0) {
                Bitmap b = Net.bitmap(full, 20000, 0);
                if (b != null) return b;
            }
            String preview = item.previewUrl;
            if (preview != null && preview.length() > 0 && !preview.equals(full)) {
                return Net.bitmap(preview, 20000, 0);
            }
            return null;
        }
        String[] urls = new String[]{item.fullUrl, item.previewUrl, item.thumbUrl};
        for (String u : urls) {
            if (u == null || u.length() == 0) continue;
            Bitmap b = fromDisk(c, u, maxSide);
            if (b != null) return b;
            b = Net.bitmap(u, 20000, maxSide);
            if (b != null) { saveDisk(c, u, b); return b; }
        }
        return null;
    }

    /** 只取原图/原视频封面，不把缩略图当壁纸；静态壁纸写入用这个。 */
    public static Bitmap original(Context c, WallpaperItem item) {
        return full(c, item, 0);
    }

    private static Bitmap decodeFile(String path, int maxSide) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            while (maxSide > 0 && Math.max(o.outWidth, o.outHeight) / sample > maxSide * 2) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, o);
        } catch (Throwable t) { return null; }
    }

    private static Bitmap fromDisk(Context c, String url, int maxSide) {
        try {
            File f = file(c, url);
            if (!f.exists() || f.length() == 0) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int sample = 1;
            while (maxSide > 0 && Math.max(o.outWidth, o.outHeight) / sample > maxSide * 2) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) { return null; }
    }

    private static void saveDisk(Context c, String url, Bitmap b) {
        FileOutputStream out = null;
        try {
            File f = file(c, url);
            f.getParentFile().mkdirs();
            out = new FileOutputStream(f);
            b.compress(Bitmap.CompressFormat.JPEG, 86, out);
        } catch (Throwable ignored) {
        } finally { try { if (out != null) out.close(); } catch (Throwable ignored) {} }
    }

    private static File file(Context c, String url) {
        String n = md5(url);
        return new File(new File(c.getCacheDir(), "thumbs"), n.substring(0, 2) + "/" + n + ".jpg");
    }

    public static void clear(Context c) {
        CACHE.evictAll();
        delete(new File(c.getCacheDir(), "thumbs"));
    }

    private static void delete(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) delete(k);
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    private static String md5(String s) {
        try {
            MessageDigest d = MessageDigest.getInstance("MD5");
            byte[] b = d.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Throwable t) { return String.valueOf(s.hashCode()); }
    }
}
