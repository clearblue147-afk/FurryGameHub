package com.inkshelf.reader;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.URL;
import javax.net.ssl.SSLException;
import java.util.ArrayList;
import java.util.List;

/** 实时拉取 index.json，ETag/Last-Modified 缓存；失败保留上次内容并给出可操作错误。 */
public final class RepoClient {
    public interface Callback { void done(Store.Repo repo, String error, boolean offline); }

    public static void fetch(final Context c, final String url, final Callback cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String error = null;
            boolean offline = false;
            Store.Repo repo = Store.repo(c, url);
            final Store.Repo cached = repo;
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(12000); conn.setReadTimeout(18000);
                conn.setRequestProperty("User-Agent", "InkShelf/1.0");
                String etag = Store.sp(c).getString("etag:" + url, null);
                String last = Store.sp(c).getString("lastmod:" + url, null);
                if (etag != null) conn.setRequestProperty("If-None-Match", etag);
                if (last != null) conn.setRequestProperty("If-Modified-Since", last);
                int code = conn.getResponseCode();
                if (code == 304) {
                    if (cached != null) { h.post(() -> cb.done(cached, null, true)); return; }
                    error = "服务器返回 304，但没有本地缓存";
                } else if (code != 200) {
                    error = httpError(code);
                } else {
                    String body = read(conn.getInputStream());
                    String et = conn.getHeaderField("ETag");
                    String lm = conn.getHeaderField("Last-Modified");
                    if (et != null) Store.sp(c).edit().putString("etag:" + url, et).apply();
                    if (lm != null) Store.sp(c).edit().putString("lastmod:" + url, lm).apply();
                    Store.sp(c).edit().putString("cache:" + url, body).apply();
                    repo = parse(url, body);
                    Store.saveRepo(c, repo);
                }
            } catch (Throwable t) {
                error = networkError(t);
                if (repo == null) {
                    String cache = Store.sp(c).getString("cache:" + url, null);
                    if (cache != null) try { repo = parse(url, cache); offline = true; } catch (Throwable ignored) {}
                } else offline = true;
            }
            final Store.Repo out = repo;
            final String err = error;
            final boolean off = offline;
            h.post(() -> cb.done(out, err, off));
        }, "repo-fetch").start();
    }


    private static String httpError(int code) {
        if (code == 404) return "HTTP 404：仓库地址不存在，检查 index.json 路径";
        if (code == 401 || code == 403) return "HTTP " + code + "：服务器拒绝访问，可能需要令牌或换镜像";
        if (code >= 500) return "HTTP " + code + "：服务器暂时异常，稍后重试";
        return "HTTP " + code + "：请求被拒绝，检查地址";
    }

    private static String networkError(Throwable t) {
        Throwable c = t;
        for (int i = 0; i < 4 && c != null; i++) {
            if (c instanceof SSLException) return "证书校验失败：HTTPS 证书无效或过期，换可信地址";
            if (c instanceof UnknownHostException) return "域名解析失败：检查网络或仓库域名";
            if (c instanceof SocketTimeoutException) return "连接超时：网络慢或服务器无响应，可重试";
            c = c.getCause();
        }
        String msg = t.getMessage();
        return "网络失败：" + (msg == null || msg.length() == 0 ? t.getClass().getSimpleName() : msg);
    }

    private static String read(InputStream in) throws Exception {
        StringBuilder b = new StringBuilder(); BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String s; while ((s = r.readLine()) != null) b.append(s).append('\n'); r.close(); return b.toString();
    }

    private static Store.Repo parse(String url, String body) throws Exception {
        JSONObject root = null;
        JSONArray arr = null;
        try {
            Object o = new org.json.JSONTokener(body).nextValue();
            if (o instanceof JSONArray) arr = (JSONArray) o;
            else root = (JSONObject) o;
        } catch (Throwable t) { throw new Exception("JSON 解析失败"); }
        Store.Repo r = new Store.Repo();
        r.url = url;
        r.name = root == null ? host(url) : root.optString("name", host(url));
        // 同时兼容旧版 index.json（fingerprint/apk）与 Keiyoushi 官方格式（signingKey/resources.apkUrl）。
        r.fingerprint = root == null ? "" : first(root, "signingKey", "fingerprint", "sha256", "signature");
        JSONArray exts = null;
        if (root != null) exts = root.optJSONArray("extensions");
        if (exts == null && root != null && root.optJSONObject("extensionList") != null)
            exts = root.optJSONObject("extensionList").optJSONArray("extensions");
        if (exts == null && arr != null) exts = arr;
        if (exts == null && root != null) exts = root.optJSONArray("sources");
        if (exts == null) exts = new JSONArray();
        for (int i = 0; i < exts.length(); i++) {
            JSONObject o = exts.optJSONObject(i);
            if (o == null) continue;
            Store.Ext e = new Store.Ext();
            e.name = o.optString("name", "未命名扩展");
            e.pkg = o.optString("pkg", o.optString("packageName"));
            e.version = o.optString("version", o.optString("versionName"));
            String codeText = o.optString("code", o.optString("versionCode", "0"));
            try { e.code = Integer.parseInt(codeText.trim()); } catch (Throwable ignored) { e.code = 0; }
            String lang = o.optString("lang", "");
            if (lang.length() == 0 && e.pkg.contains(".extension.")) {
                String rest = e.pkg.substring(e.pkg.indexOf(".extension.") + 11);
                lang = rest.contains(".") ? rest.substring(0, rest.indexOf('.')) : rest;
            }
            e.lang = lang.length() == 0 ? "all" : lang;
            String warning = o.optString("contentWarning", "");
            e.nsfw = o.optInt("nsfw", warning.contains("NSFW") || warning.contains("ADULT") ? 1 : 0);
            e.size = o.optLong("size", 0);
            e.fingerprint = first(o, "fingerprint", "sha256", "signature");
            if (e.fingerprint.length() == 0) e.fingerprint = r.fingerprint;
            JSONObject res = o.optJSONObject("resources");
            String apk = o.optString("apk", res == null ? "" : res.optString("apkUrl"));
            e.apk = apk.startsWith("http") ? apk : resolve(url, apk);
            String icon = o.optString("icon", res == null ? "" : res.optString("iconUrl"));
            e.icon = icon.startsWith("http") ? icon : (icon.length() == 0 ? "" : resolve(url, icon));
            JSONArray src = o.optJSONArray("sources");
            if (src != null) for (int j = 0; j < src.length(); j++) {
                JSONObject s = src.optJSONObject(j);
                e.sources.add(s == null ? src.optString(j) : s.optString("name", s.optString("id", "图源")));
            }
            if (e.pkg.length() == 0 || e.apk.length() == 0) continue;
            r.exts.add(e);
        }
        if (r.fingerprint.length() == 0) {
            for (Store.Ext e : r.exts) if (e.fingerprint.length() > 0) { r.fingerprint = e.fingerprint; break; }
        }
        r.synced = System.currentTimeMillis();
        return r;
    }

    private static String first(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "");
            if (v != null && v.length() > 0) return v;
        }
        return "";
    }

    private static String resolve(String base, String rel) {
        try { return new URL(new URL(base), rel).toString(); } catch (Throwable t) { return rel; }
    }

    private static String host(String url) {
        try { return new URL(url).getHost(); } catch (Throwable t) { return url; }
    }
}
