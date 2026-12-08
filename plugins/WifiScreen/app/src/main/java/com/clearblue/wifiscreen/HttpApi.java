package com.clearblue.wifiscreen;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public final class HttpApi {
    private HttpApi() {}

    public static JSONObject join(String base, String name, String password, boolean app) throws Exception {
        return post(base + "/join", "name=" + enc(name) + "&pw=" + enc(password) + "&app=" + (app ? "1" : "0") + "&type=" + (app ? "app" : "web"));
    }

    public static JSONObject join(String base, String name, String password, boolean app, String type) throws Exception {
        return post(base + "/join", "name=" + enc(name) + "&pw=" + enc(password) + "&app=" + (app ? "1" : "0") + "&type=" + enc(type));
    }

    public static JSONObject post(String url, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(8000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
        OutputStream out = c.getOutputStream();
        out.write(body.getBytes("UTF-8"));
        out.close();
        int code = c.getResponseCode();
        String text = read(code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream());
        c.disconnect();
        return new JSONObject(text);
    }

    public static JSONObject get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(8000);
        int code = c.getResponseCode();
        String text = read(code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream());
        c.disconnect();
        return new JSONObject(text);
    }

    public static String base(String input) {
        String s = input == null ? "" : input.trim();
        s = s.replaceAll("[?#].*$", "");
        if (s.startsWith("http://") || s.startsWith("https://")) return s.replaceAll("/+$", "");
        return "http://" + s.replaceAll("/+$", "");
    }

    public static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (Throwable t) { return ""; }
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "{}";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int n;
        while ((n = in.read(b)) != -1) out.write(b, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }
}
