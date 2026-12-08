package com.clearblue.dynamicisland;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.UUID;

/** 灵动岛对外授权的本地账本：包名、证书、可用页面、一次性发放的 token。 */
public final class AuthStore {
    private static final String PREF = "island_grants";
    private static final String KEY = "list";

    public static JSONArray list(Context c) {
        try {
            JSONArray raw = new JSONArray(c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                    .getString(KEY, "[]"));
            // 一个应用只保留最新的一条授权；不同应用各占一条。
            JSONArray out = new JSONArray();
            java.util.HashMap<String, JSONObject> latest = new java.util.HashMap<>();
            for (int i = 0; i < raw.length(); i++) {
                JSONObject o = raw.optJSONObject(i);
                if (o == null) continue;
                String pkg = o.optString("pkg");
                JSONObject old = latest.get(pkg);
                if (old == null || o.optLong("at", 0) >= old.optLong("at", 0)) latest.put(pkg, o);
            }
            for (JSONObject o : latest.values()) out.put(o);
            if (out.length() != raw.length()) {
                c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                        .putString(KEY, out.toString()).commit();
            }
            return out;
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    public static String cert(Context c, String pkg) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(pkg,
                    PackageManager.GET_SIGNING_CERTIFICATES);
            Signature[] ss = pi.signingInfo == null ? null : pi.signingInfo.getApkContentsSigners();
            if (ss == null || ss.length == 0) return "";
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(ss[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Throwable t) {
            return pkg;
        }
    }

    public static String grant(Context c, String pkg, String pages) {
        return grant(c, pkg, pages, 365L * 24 * 3600 * 1000);
    }

    public static synchronized String grant(Context c, String pkg, String pages, long ttlMs) {
        String token = UUID.randomUUID().toString().replace("-", "");
        try {
            JSONArray arr = list(c);
            // 同一个应用重复申请只更新它自己的那条，不同应用各留一条。
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject old = arr.optJSONObject(i);
                if (old != null && !pkg.equals(old.optString("pkg"))) out.put(old);
            }
            JSONObject o = new JSONObject();
            o.put("pkg", pkg);
            o.put("cert", cert(c, pkg));
            o.put("pages", pages == null ? "task" : pages);
            o.put("token", token);
            o.put("at", System.currentTimeMillis());
            o.put("expire", ttlMs <= 0 ? 0 : System.currentTimeMillis() + ttlMs);
            o.put("uses", 0);
            out.put(o);
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                    .putString(KEY, out.toString()).commit();
        } catch (Throwable ignored) {}
        return token;
    }

    public static boolean valid(Context c, String token) {
        return grantFor(c, token) != null;
    }

    public static JSONObject grantFor(Context c, String token) {
        if (token == null || token.length() < 16) return null;
        JSONArray arr = list(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || !token.equals(o.optString("token"))) continue;
            long exp = o.optLong("expire", 0);
            if (exp > 0 && exp < System.currentTimeMillis()) {
                revokeToken(c, token);
                return null;
            }
            String pkg = o.optString("pkg");
            String now = cert(c, pkg);
            if (now.length() > 0 && !now.equals(o.optString("cert"))) {
                revokeToken(c, token);
                return null;
            }
            return o;
        }
        return null;
    }

    public static boolean canUse(Context c, String token, String page) {
        JSONObject o = grantFor(c, token);
        if (o == null) return false;
        String pages = o.optString("pages", "task");
        return pages.contains("all") || pages.contains(page);
    }

    public static void audit(Context c, String token, String page, String text) {
        try {
            JSONObject o = grantFor(c, token);
            if (o == null) return;
            JSONArray arr = c.getSharedPreferences("island_audit", Context.MODE_PRIVATE)
                    .getString("list", "[]") == null ? new JSONArray()
                    : new JSONArray(c.getSharedPreferences("island_audit", Context.MODE_PRIVATE)
                    .getString("list", "[]"));
            JSONObject e = new JSONObject();
            e.put("pkg", o.optString("pkg"));
            e.put("page", page);
            e.put("text", text == null ? "" : (text.length() > 60 ? text.substring(0, 60) : text));
            e.put("at", System.currentTimeMillis());
            arr.put(e);
            while (arr.length() > 50) arr.remove(0);
            c.getSharedPreferences("island_audit", Context.MODE_PRIVATE).edit()
                    .putString("list", arr.toString()).commit();
        } catch (Throwable ignored) {}
    }

    public static boolean rateOk(Context c, String token) {
        long now = System.currentTimeMillis();
        android.content.SharedPreferences sp = c.getSharedPreferences("island_rate", Context.MODE_PRIVATE);
        long last = sp.getLong(token, 0);
        if (now - last < 900) return false;
        sp.edit().putLong(token, now).apply();
        return true;
    }

    public static String pkgForToken(Context c, String token) {
        JSONArray arr = list(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && token.equals(o.optString("token"))) return o.optString("pkg");
        }
        return null;
    }

    public static JSONArray audits(Context c) {
        try {
            return new JSONArray(c.getSharedPreferences("island_audit", Context.MODE_PRIVATE)
                    .getString("list", "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    public static synchronized void revoke(Context c, String pkg) {
        JSONArray arr = list(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && !pkg.equals(o.optString("pkg"))) out.put(o);
        }
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY, out.toString()).commit();
    }

    public static synchronized void revokeToken(Context c, String token) {
        JSONArray arr = list(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && !token.equals(o.optString("token"))) out.put(o);
        }
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY, out.toString()).commit();
    }
}
