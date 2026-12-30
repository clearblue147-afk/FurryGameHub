package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.FileInputStream;

/**
 * 个人资料图片瘦身：头像、背景图、精选图存久了会变成几 MB 的大图，
 * 上传云端和画界面都吃力。这里只做一件事——超过阈值的图缩到长边 1600 再按原格式重压，
 * 压完比原来小才替换，绝不把图弄糊还更占地方。
 *
 * <p>格式按文件头判断（扩展名一律是 .png，但内容可能是 JPEG），
 * PNG 还按 PNG 存，不会把透明底压成黑底。</p>
 */
public final class ImageSlim {

    /** 低于这个大小不碰。 */
    private static final long MIN_BYTES = 300L * 1024L;
    /** 长边上限。 */
    private static final int MAX_SIDE = 1600;

    private ImageSlim() {
    }

    /** @return {处理张数, 省下的字节} */
    public static long[] slim(Context c) {
        long count = 0;
        long saved = 0;
        File dir = new File(c.getFilesDir(), "profile");
        java.util.List<File> todo = new java.util.ArrayList<File>();
        File[] top = dir.listFiles();
        if (top != null) {
            for (File f : top) {
                if (!f.isFile()) continue;
                String n = f.getName().toLowerCase(java.util.Locale.US);
                if (n.contains("avatar") || n.contains("banner")) todo.add(f);
            }
        }
        File photos = new File(dir, "photos");
        File[] ph = photos.listFiles();
        if (ph != null) {
            for (File f : ph) if (f.isFile()) todo.add(f);
        }
        for (File f : todo) {
            long before = f.length();
            if (before < MIN_BYTES) continue;
            long after = one(f);
            if (after > 0 && after < before) {
                count++;
                saved += before - after;
            }
        }
        return new long[]{count, saved};
    }

    /** 压一张，成功且更小返回新大小，否则返回 -1。 */
    private static long one(File f) {
        File tmp = null;
        try {
            boolean png = isPng(f);
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), b);
            if (b.outWidth <= 0 || b.outHeight <= 0) return -1;
            int sample = 1;
            while (Math.max(b.outWidth, b.outHeight) / sample > MAX_SIDE * 2) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (bmp == null) return -1;
            int w = bmp.getWidth(), h = bmp.getHeight();
            int max = Math.max(w, h);
            if (max > MAX_SIDE) {
                float k = MAX_SIDE / (float) max;
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, Math.max(1, (int) (w * k)),
                        Math.max(1, (int) (h * k)), true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            tmp = new File(f.getParentFile(), f.getName() + ".slim");
            FileOutputStream fo = new FileOutputStream(tmp, false);
            boolean ok = bmp.compress(png ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG,
                    png ? 100 : 85, fo);
            fo.flush();
            fo.close();
            bmp.recycle();
            if (!ok || !tmp.isFile() || tmp.length() == 0) {
                if (tmp != null) tmp.delete();
                return -1;
            }
            if (tmp.length() >= f.length()) {
                tmp.delete();
                return -1;
            }
            if (!tmp.renameTo(f)) {
                /* 有些机型 rename 覆盖不了已有文件：先删再换，失败就把临时文件清掉 */
                if (!f.delete() || !tmp.renameTo(f)) {
                    tmp.delete();
                    return -1;
                }
            }
            return f.length();
        } catch (Throwable t) {
            try { if (tmp != null) tmp.delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ImageSlim"); }
            return -1;
        }
    }

    private static boolean isPng(File f) {
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] h = new byte[8];
            int n = in.read(h);
            return n == 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ImageSlim"); }
        }
    }
}
