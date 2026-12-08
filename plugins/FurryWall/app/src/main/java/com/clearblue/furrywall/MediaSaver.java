package com.clearblue.furrywall;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 保存到系统图片/视频目录；Q+ 用 MediaStore，不申请全盘权限。 */
public final class MediaSaver {
    public interface Callback { void done(boolean ok, String message); }

    private MediaSaver() {}

    public static void save(final Context c, final WallpaperItem item, final int shortTarget,
                            final int fpsTarget, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                String msg = "保存失败";
                boolean ok = false;
                try {
                    if (item == null) throw new IllegalArgumentException("empty");
                    if (item.isGif()) {
                        File f = ensureLocal(c, item);
                        if (f != null) ok = insert(c, f, "image/gif", "image", safeName(item) + ".gif", "GIF");
                    } else if (item.isVideo()) {
                        File src = ensureLocal(c, item);
                        if (src != null) {
                            int[] size = Caps.targetSize(item, shortTarget);
                            int fps = fpsTarget;
                            File out = new File(c.getCacheDir(), "save-" + System.currentTimeMillis() + ".mp4");
                            boolean need = shortTarget > 0 || fps > 0;
                            File finalFile = src;
                            if (need && size[0] > 0 && size[1] > 0) {
                                ok = VideoTranscoder.transcode(src, out, size[0], size[1], fps);
                                if (ok) finalFile = out;
                            } else {
                                ok = true;
                            }
                            if (ok) ok = insert(c, finalFile, "video/mp4", "video", safeName(item) + ".mp4", "视频");
                        }
                    } else {
                        Bitmap b = item.hasLayers() ? LayerRenderer.composite(c, item, 0)
                            : ImageLoader.full(c, item, shortTarget > 0 ? Math.max(shortTarget * 2, 2160) : 0);
                        if (b != null) {
                            int[] size = Caps.targetSize(item, shortTarget);
                            if (shortTarget > 0 && size[0] > 0 && (b.getWidth() != size[0] || b.getHeight() != size[1])) {
                                b = Bitmap.createScaledBitmap(b, size[0], size[1], true);
                            }
                            ok = insertBitmap(c, b, safeName(item) + ".png");
                        }
                    }
                    msg = ok ? "已保存到相册" : "保存失败：无法写出文件";
                } catch (Throwable t) {
                    msg = "保存失败：" + t.getClass().getSimpleName();
                }
                final boolean done = ok;
                final String m = msg;
                main.post(new Runnable() { @Override public void run() { if (cb != null) cb.done(done, m); } });
            }
        }, "fw-save").start();
    }

    private static File ensureLocal(Context c, WallpaperItem item) {
        try {
            if (item.isLocal() && item.localPath != null) return new File(item.localPath);
            String url = item.fullUrl;
            if (url == null || url.length() == 0) url = item.previewUrl;
            if (url == null || url.length() == 0) return null;
            File f = new File(c.getCacheDir(), "dl-" + System.currentTimeMillis()
                    + (item.isVideo() ? ".mp4" : item.isGif() ? ".gif" : ".img"));
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(20000); conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "Clearwild/1.0");
            if (conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) return null;
            InputStream in = conn.getInputStream();
            FileOutputStream out = new FileOutputStream(f);
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close(); out.close(); conn.disconnect();
            return f.length() > 0 ? f : null;
        } catch (Throwable t) { return null; }
    }

    private static boolean insertBitmap(Context c, Bitmap b, String name) {
        try {
            File tmp = new File(c.getCacheDir(), "img-" + System.currentTimeMillis() + ".png");
            FileOutputStream out = new FileOutputStream(tmp);
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            return insert(c, tmp, "image/png", "image", name, "图片");
        } catch (Throwable t) { return false; }
    }

    private static boolean insert(Context c, File f, String mime, String kind, String name, String label) {
        try {
            ContentResolver r = c.getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            if (Build.VERSION.SDK_INT >= 29) {
                v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                        "image".equals(kind) ? Environment.DIRECTORY_PICTURES + "/Clearwild"
                                : Environment.DIRECTORY_MOVIES + "/Clearwild");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        "image".equals(kind) ? Environment.DIRECTORY_PICTURES : Environment.DIRECTORY_MOVIES), "Clearwild");
                dir.mkdirs();
                File dst = new File(dir, name);
                copy(f, dst);
                MediaScannerConnection.scanFile(c, new String[]{dst.getAbsolutePath()}, new String[]{mime}, null);
                return dst.length() > 0;
            }
            Uri uri = r.insert("image".equals(kind)
                    ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    : MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) return false;
            OutputStream out = r.openOutputStream(uri);
            InputStream in = new FileInputStream(f);
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close(); out.close();
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                r.update(uri, done, null, null);
            }
            return true;
        } catch (Throwable t) { return false; }
    }

    private static void copy(File a, File b) throws Exception {
        InputStream in = new FileInputStream(a);
        OutputStream out = new FileOutputStream(b);
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close(); out.close();
    }

    private static String safeName(WallpaperItem w) {
        String s = w.title == null ? "clearwild" : w.title;
        s = s.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (s.length() > 46) s = s.substring(0, 46);
        return "Clearwild_" + s;
    }
}
