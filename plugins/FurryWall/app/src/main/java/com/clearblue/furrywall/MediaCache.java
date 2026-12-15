package com.clearblue.furrywall;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** 动态壁纸/预览页先把远端视频落到本机缓存，避免直链 403、断流和 MediaPlayer 不认 URL。 */
public final class MediaCache {
    private static final long MAX = 80L * 1024L * 1024L;

    private MediaCache() {}

    /** 清掉已下载的视频缓存，返回释放的字节数。 */
    public static long clearVideo(Context c) {
        long freed = 0;
        try {
            File dir = new File(c.getCacheDir(), "fwvideo");
            File[] fs = dir.listFiles();
            if (fs != null) for (File f : fs) {
                long n = f.length();
                if (f.delete()) freed += n;
            }
            dir.delete();
        } catch (Throwable ignored) {}
        return freed;
    }

    public static File video(Context c, String url) {
        if (c == null || url == null || url.length() == 0 || !url.startsWith("http")) return null;
        File dir = new File(c.getCacheDir(), "fwvideo");
        if (!dir.exists() && !dir.mkdirs()) return null;
        String ext = url.toLowerCase().contains(".webm") ? ".webm" : ".mp4";
        File out = new File(dir, md5(url) + ext);
        if (out.exists() && out.length() > 1024) return out;
        HttpURLConnection conn = null;
        File tmp = new File(dir, out.getName() + ".part");
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Clearwild/1.0");
            if (url.contains("mixkit.co")) {
                conn.setRequestProperty("Referer", "https://mixkit.co/");
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;
            InputStream in = conn.getInputStream();
            FileOutputStream fos = new FileOutputStream(tmp);
            byte[] b = new byte[16384];
            long total = 0; int n;
            while ((n = in.read(b)) > 0) {
                total += n;
                if (total > MAX) { fos.close(); in.close(); tmp.delete(); return null; }
                fos.write(b, 0, n);
            }
            fos.close(); in.close();
            if (tmp.length() <= 1024) { tmp.delete(); return null; }
            if (out.exists()) out.delete();
            if (!tmp.renameTo(out)) { tmp.delete(); return null; }
            return out;
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String md5(String s) {
        try {
            MessageDigest d = MessageDigest.getInstance("MD5");
            byte[] bytes = d.digest(s.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : bytes) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Throwable t) {
            return String.valueOf(s.hashCode());
        }
    }
}
