package com.clearblue.furrywall;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 直连公开源；没有作者服务器，也没有代理中转。 */
public final class Net {
    private static final String UA = "Clearwild/1.0 (Android; public wallpaper index)";

    private Net() {}

    public static String get(String url, int timeoutMs) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "*/*");
            c.setInstanceFollowRedirects(true);
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) return "";
            InputStream in = new BufferedInputStream(c.getInputStream());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static String get(String url, int timeoutMs, String header, String value) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", UA);
            if (header != null && value != null) c.setRequestProperty(header, value);
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) return "";
            InputStream in = new BufferedInputStream(c.getInputStream());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) { return ""; }
        finally { if (c != null) c.disconnect(); }
    }

    public static JSONObject json(String url, int timeoutMs, String header, String value) {
        try {
            String s = get(url, timeoutMs, header, value);
            return s.length() == 0 ? null : new JSONObject(s);
        } catch (Throwable t) { return null; }
    }

    public static JSONObject json(String url, int timeoutMs) {
        try {
            String s = get(url, timeoutMs);
            return s.length() == 0 ? null : new JSONObject(s);
        } catch (Throwable t) { return null; }
    }

    public static JSONArray array(String url, int timeoutMs) {
        try {
            String s = get(url, timeoutMs);
            return s.length() == 0 ? null : new JSONArray(s);
        } catch (Throwable t) { return null; }
    }

    public static Bitmap bitmap(String url, int timeoutMs, int maxSide) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", UA);
            c.setInstanceFollowRedirects(true);
            if (c.getResponseCode() < 200 || c.getResponseCode() >= 300) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = c.getInputStream();
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int sample = 1;
            int side = Math.max(o.outWidth, o.outHeight);
            while (maxSide > 0 && side / sample > maxSide * 2) sample *= 2;
            c.disconnect();
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", UA);
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            in = new BufferedInputStream(c.getInputStream());
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            in.close();
            return b;
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static String https(String u) {
        if (u == null) return "";
        if (u.startsWith("//")) return "https:" + u;
        if (u.startsWith("http://")) return "https://" + u.substring(7);
        return u;
    }

    public static String enc(String s) {
        try { return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (Throwable t) { return ""; }
    }
}
