package com.clearblue.translator;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 本机小仓库：翻译记忆、历史、术语表、离线模型记录。 */
public final class Store {
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("translator", Context.MODE_PRIVATE);
    }

    // ---- 翻译记忆：同一句同一语言不重复请求 ----
    public static String tmGet(Context c, String src, String dst, String text) {
        String key = "tm_" + hash(src + "|" + dst + "|" + text);
        return sp(c).getString(key, null);
    }

    public static void tmPut(Context c, String src, String dst, String text, String out) {
        if (!validTranslation(out)) return;
        sp(c).edit().putString("tm_" + hash(src + "|" + dst + "|" + text), out).apply();
    }

    public static boolean validTranslation(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.length() == 0 || t.equalsIgnoreCase("null")) return false;
        String u = t.toUpperCase(Locale.ROOT);
        return !(u.contains("INVALID SOURCE LANGUAGE") || u.contains("INVALID TARGET LANGUAGE")
                || u.contains("MYMEMORY WARNING") || u.contains("QUERY LENGTH LIMIT"));
    }

    public static int memoryCount(Context c) {
        int n = 0;
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("tm_")) n++;
        return n;
    }

    public static void clearMemory(Context c) {
        android.content.SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("tm_")) e.remove(k);
        e.apply();
    }

    private static String hash(String s) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] b = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(String.format(Locale.ROOT, "%02x", b[i]));
            return sb.toString();
        } catch (Throwable t) {
            return Integer.toHexString(s.hashCode());
        }
    }

    // ---- 历史 ----
    public static void addHistory(Context c, String src, String dst, String from, String to) {
        try {
            JSONArray arr = new JSONArray(sp(c).getString("history", "[]"));
            JSONObject o = new JSONObject();
            o.put("s", src);
            o.put("d", dst);
            o.put("a", from);
            o.put("b", to);
            o.put("t", System.currentTimeMillis());
            arr.put(o);
            while (arr.length() > 100) arr.remove(0);
            sp(c).edit().putString("history", arr.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    public static List<JSONObject> history(Context c) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString("history", "[]"));
            for (int i = arr.length() - 1; i >= 0; i--) out.add(arr.getJSONObject(i));
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static boolean favorite(Context c, String src, String dst, String from, String to) {
        try {
            JSONArray arr = new JSONArray(sp(c).getString("favs", "[]"));
            JSONObject o = new JSONObject();
            o.put("s", src); o.put("d", dst); o.put("a", from); o.put("b", to);
            arr.put(o);
            sp(c).edit().putString("favs", arr.toString()).apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static List<JSONObject> favorites(Context c) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString("favs", "[]"));
            for (int i = arr.length() - 1; i >= 0; i--) out.add(arr.getJSONObject(i));
        } catch (Throwable ignored) {
        }
        return out;
    }

    // ---- 术语表：原词=固定译法 ----
    public static Map<String, String> glossary(Context c) {
        Map<String, String> m = new LinkedHashMap<>();
        String raw = sp(c).getString("glossary", "");
        if (raw == null) return m;
        for (String line : raw.split("\n")) {
            int i = line.indexOf('=');
            if (i <= 0) continue;
            String a = line.substring(0, i).trim();
            String b = line.substring(i + 1).trim();
            if (a.length() > 0 && b.length() > 0) m.put(a, b);
        }
        return m;
    }

    public static String glossaryRaw(Context c) {
        return sp(c).getString("glossary", "");
    }

    public static void setGlossary(Context c, String raw) {
        sp(c).edit().putString("glossary", raw == null ? "" : raw).apply();
    }

    public static String applyGlossary(Context c, String text) {
        String out = text == null ? "" : text;
        for (Map.Entry<String, String> e : glossary(c).entrySet()) {
            out = out.replace(e.getKey(), e.getValue());
        }
        return out;
    }

    // ---- 已下载过的离线语言对 ----
    public static void markModel(Context c, String pair) {
        sp(c).edit().putString("model_" + pair, "1").apply();
    }

    // ---- 屏幕翻译目标语言 ----
    public static String screenTarget(Context c) {
        return sp(c).getString("screen_target", "zh-CN");
    }

    public static void setScreenTarget(Context c, String code) {
        sp(c).edit().putString("screen_target", code == null ? "zh-CN" : code).apply();
    }

    /** 屏幕译文显示方式：beside = 显示在原文旁边，replace = 直接覆盖原文。 */
    public static String screenOverlayMode(Context c) {
        return sp(c).getString("screen_overlay_mode", "beside");
    }

    public static void setScreenOverlayMode(Context c, String mode) {
        sp(c).edit().putString("screen_overlay_mode",
                "replace".equals(mode) ? "replace" : "beside").apply();
    }

    public static List<String> models(Context c) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
            if (e.getKey().startsWith("model_") && String.valueOf(e.getValue()).equals("1")) {
                out.add(e.getKey().substring("model_".length()));
            }
        }
        return out;
    }
}
