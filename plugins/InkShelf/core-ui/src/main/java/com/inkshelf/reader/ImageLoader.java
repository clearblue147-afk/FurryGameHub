package com.inkshelf.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 很小的本地/网络封面加载器，避免为一张封面引入整套图片库。 */
public final class ImageLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(32 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private static final Handler H = new Handler(Looper.getMainLooper());
    private ImageLoader() {}

    public static void load(final Context c, final ImageView iv, final String src, final int placeholder) {
        iv.setBackgroundColor(placeholder);
        if (src == null || src.length() == 0) return;
        Bitmap hit = CACHE.get(src);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        new Thread(() -> {
            Bitmap b = null;
            try {
                InputStream in;
                if (src.startsWith("http")) {
                    HttpURLConnection conn = (HttpURLConnection) new URL(src).openConnection();
                    conn.setConnectTimeout(8000); conn.setReadTimeout(12000);
                    conn.setRequestProperty("User-Agent", "InkShelf/1.0");
                    in = conn.getInputStream();
                } else {
                    in = c.getContentResolver().openInputStream(Uri.parse(src));
                }
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true; BitmapFactory.decodeStream(in, null, o); in.close();
                int scale = 1;
                while (o.outWidth / scale > 600 || o.outHeight / scale > 900) scale *= 2;
                in = src.startsWith("http") ? ((HttpURLConnection) new URL(src).openConnection()).getInputStream()
                        : c.getContentResolver().openInputStream(Uri.parse(src));
                BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = scale;
                b = BitmapFactory.decodeStream(in, null, o2); in.close();
                if (b != null) CACHE.put(src, b);
            } catch (Throwable ignored) {}
            final Bitmap out = b;
            if (out != null) H.post(() -> iv.setImageBitmap(out));
        }, "cover-load").start();
    }

    public interface SizeCallback { void onReady(int width, int height); }

    public static void trimMemory() { CACHE.evictAll(); }

    /** 阅读器整页图：按屏幕上限采样，不套用封面的 600x900 缩略尺寸。 */
    public static void loadPage(final Context c, final ImageView iv, final String src, final int bg) {
        loadPage(c, iv, src, bg, false);
    }

    /** 解码完成后回传真实宽高，供阅读器按“满宽 + 原始比例”排版，避免整页图被压成窄条。 */
    public static void loadPageFit(final Context c, final ImageView iv, final String src,
                                   final int bg, final boolean crop, final SizeCallback cb) {
        iv.setBackgroundColor(bg);
        if (src == null || src.length() == 0) return;
        String key = src + (crop ? "#crop" : "");
        Bitmap hit = CACHE.get(key);
        if (hit != null) {
            iv.setImageBitmap(hit);
            if (cb != null) cb.onReady(hit.getWidth(), hit.getHeight());
            return;
        }
        new Thread(() -> {
            Bitmap b = null;
            try { b = decodePage(c, src, crop); if (b != null) CACHE.put(key, b); }
            catch (Throwable ignored) {}
            final Bitmap out = b;
            if (out != null) H.post(() -> {
                iv.setImageBitmap(out);
                if (cb != null) cb.onReady(out.getWidth(), out.getHeight());
            });
        }, "page-load").start();
    }

    private static final java.util.Set<String> LOADING =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    /** 提前把相邻页解码进内存缓存；滑动时直接命中，不再等网络。 */
    public static void preloadPage(final Context c, final String src, final boolean crop) {
        if (src == null || src.length() == 0) return;
        final String key = src + (crop ? "#crop" : "");
        if (CACHE.get(key) != null) return;
        if (!LOADING.add(key)) return;
        new Thread(() -> {
            try {
                Bitmap b = decodePage(c, src, crop);
                if (b != null) CACHE.put(key, b);
            } catch (Throwable ignored) {}
            finally { LOADING.remove(key); }
        }, "page-preload").start();
    }

    public static void loadPage(final Context c, final ImageView iv, final String src, final int bg, final boolean crop) {
        iv.setBackgroundColor(bg);
        if (src == null || src.length() == 0) return;
        String key = src + (crop ? "#crop" : "");
        Bitmap hit = CACHE.get(key);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        new Thread(() -> {
            Bitmap b = null;
            try { b = decodePage(c, src, crop); if (b != null) CACHE.put(key, b); }
            catch (Throwable ignored) {}
            finally { LOADING.remove(key); }
            final Bitmap out = b;
            if (out != null) H.post(() -> iv.setImageBitmap(out));
        }, "page-load").start();
    }

    private static Bitmap decodePage(final Context c, final String src, final boolean crop) throws Exception {
        Bitmap b;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = open(c, src)) { BitmapFactory.decodeStream(in, null, bounds); }
        int scale = 1;
        while (bounds.outWidth / scale > 2048 || bounds.outHeight / scale > 3072) scale *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = scale;
        opts.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
        try (InputStream in = open(c, src)) { b = BitmapFactory.decodeStream(in, null, opts); }
        if (b != null && crop) b = trimWhite(b);
        return b;
    }

    /** 简单白边裁剪：只处理接近纯白的页边，最多裁掉 20%，避免误裁正文。 */
    private static Bitmap trimWhite(Bitmap b) {
        try {
            int w = b.getWidth(), h = b.getHeight();
            if (w < 20 || h < 20) return b;
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            int left = w, top = h, right = -1, bottom = -1;
            for (int y = 0; y < h; y++) {
                int row = y * w;
                for (int x = 0; x < w; x++) {
                    int p = px[row + x];
                    int a = (p >>> 24) & 0xff;
                    int r = (p >>> 16) & 0xff, g = (p >>> 8) & 0xff, bl = p & 0xff;
                    if (a > 20 && (r < 244 || g < 244 || bl < 244)) {
                        if (x < left) left = x; if (x > right) right = x;
                        if (y < top) top = y; if (y > bottom) bottom = y;
                    }
                }
            }
            if (right < left || bottom < top) return b;
            int l = left, t = top, r = right, bo = bottom;
            if (l < w * 0.2f && t < h * 0.2f && (w - r - 1) < w * 0.2f && (h - bo - 1) < h * 0.2f) {
                if (l == 0 && t == 0 && r == w - 1 && bo == h - 1) return b;
                return Bitmap.createBitmap(b, l, t, r - l + 1, bo - t + 1);
            }
        } catch (Throwable ignored) {}
        return b;
    }

    private static InputStream open(Context c, String src) throws Exception {
        if (src.startsWith("file:")) return new java.io.FileInputStream(android.net.Uri.parse(src).getPath());
        if (src.startsWith("http")) {
            HttpURLConnection conn = (HttpURLConnection) new URL(src).openConnection();
            conn.setConnectTimeout(10000); conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) InkShelf/1.0");
            conn.setRequestProperty("Accept", "image/avif,image/webp,image/jpeg,image/png,*/*");
            if (src.contains("mangadex.org")) conn.setRequestProperty("Referer", "https://mangadex.org/");
            return conn.getInputStream();
        }
        return c.getContentResolver().openInputStream(Uri.parse(src));
    }
}
