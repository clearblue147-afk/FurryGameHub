package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.util.LruCache;

import java.io.File;

/**
 * 统一的图片解码口：先量尺寸再按需采样，别把整张图直接塞进内存。
 * 精选图限制的是文件大小（1 MB），不是像素——4000×3000 压到 1 MB 解出来照样几十兆。
 */
public final class Img {

    private Img() {
    }

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(12) {
        @Override protected int sizeOf(String k, Bitmap b) {
            return b == null ? 0 : b.getByteCount();
        }
    };

    public static Bitmap decodeSampled(File f, int reqW) {
        if (f == null || !f.isFile()) return null;
        String key = f.getAbsolutePath() + "@" + f.lastModified() + "@" + reqW;
        Bitmap hit = CACHE.get(key);
        if (hit != null && !hit.isRecycled()) return hit;
        try {
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), b);
            int scale = 1;
            int want = Math.max(64, reqW);
            while (b.outWidth / (scale * 2) >= want) scale *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = scale;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap out = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (out != null) CACHE.put(key, out);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    public static Bitmap decodeBase64(String b64, int reqW) {
        if (b64 == null || b64.length() == 0) return null;
        try {
            byte[] raw = Base64.decode(b64, Base64.DEFAULT);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(raw, 0, raw.length, bounds);
            int scale = 1;
            while (bounds.outWidth / (scale * 2) >= Math.max(64, reqW)) scale *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = scale;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 头像这种小圆图：按 512 取样足够，别整张读。 */
    public static Bitmap avatar(Context c, File f) {
        int px = 512;
        return decodeSampled(f, px);
    }

    public static void clear(Context c) {
        CACHE.evictAll();
    }
}
