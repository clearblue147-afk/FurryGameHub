package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 联网转码：本机没有编码器的格式（例如 MP3）把 WAV 上传到用户配置的云端转码地址，
 * 再把返回的字节存成目标格式。
 *
 * 约定：POST 请求体就是 WAV 字节，请求头 X-Target-Format 给出目标扩展名，
 * 响应体（HTTP 200）即为转码后的文件内容。
 */
public final class CloudEncoder {

    private CloudEncoder() {
    }

    /** 当前是否有网：探测本身不抛异常，取不到就当没有网。 */
    public static boolean isOnline(Context c) {
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo info = cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 把 WAV 送去云端转码。成功返回写出的文件，任何失败都返回 null（不抛异常）。
     */
    public static File convert(File wav, String endpoint, String targetExt, File out) {
        if (wav == null || !wav.isFile() || endpoint == null || endpoint.trim().length() == 0) {
            return null;
        }
        HttpURLConnection conn = null;
        InputStream in = null;
        OutputStream os = null;
        try {
            URL url = new URL(endpoint.trim());
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(120000);
            conn.setRequestProperty("Content-Type", "audio/wav");
            conn.setRequestProperty("X-Target-Format",
                    targetExt == null ? "mp3" : targetExt);
            long len = wav.length();
            if (len > 0 && len <= Integer.MAX_VALUE) {
                conn.setFixedLengthStreamingMode((int) len);
            }

            in = new FileInputStream(wav);
            os = conn.getOutputStream();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.flush();
            close(os);
            os = null;
            close(in);
            in = null;

            if (conn.getResponseCode() != 200) return null;

            in = conn.getInputStream();
            os = new FileOutputStream(out, false);
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.flush();
            return out;
        } catch (Throwable t) {
            return null;
        } finally {
            close(os);
            close(in);
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void close(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Throwable ignored) {
        }
    }
}