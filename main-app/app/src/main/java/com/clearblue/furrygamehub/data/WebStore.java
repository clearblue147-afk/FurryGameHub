package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本机网页收藏与最近打开；不联网同步。 */
public final class WebStore {
    private static final String PREF = "fgh_web";
    private static final String HISTORY = "history";
    private static final String FAV = "favorites";

    public static class Item {
        public String title;
        public String url;
        public long time;
    }

    private WebStore() {}

    public static void history(Context c, String url) {
        if (url == null || !url.startsWith("http")) return;
        List<Item> list = read(c, HISTORY);
        for (int i = list.size() - 1; i >= 0; i--) if (url.equals(list.get(i).url)) list.remove(i);
        Item it = new Item();
        it.title = titleOf(url);
        it.url = url;
        it.time = System.currentTimeMillis();
        list.add(0, it);
        while (list.size() > 60) list.remove(list.size() - 1);
        write(c, HISTORY, list);
    }

    public static List<Item> history(Context c) {
        return read(c, HISTORY);
    }

    public static boolean isFav(Context c, String url) {
        for (Item it : read(c, FAV)) if (url.equals(it.url)) return true;
        return false;
    }

    public static boolean toggleFav(Context c, String url) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.WEB);
        List<Item> list = read(c, FAV);
        for (int i = 0; i < list.size(); i++) {
            if (url.equals(list.get(i).url)) {
                list.remove(i);
                write(c, FAV, list);
                return false;
            }
        }
        Item it = new Item();
        it.title = titleOf(url);
        it.url = url;
        it.time = System.currentTimeMillis();
        list.add(0, it);
        write(c, FAV, list);
        return true;
    }

    public static void removeFav(Context c, String url) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.WEB);
        List<Item> list = read(c, FAV);
        for (int i = 0; i < list.size(); i++) {
            if (url.equals(list.get(i).url)) {
                list.remove(i);
                break;
            }
        }
        write(c, FAV, list);
    }

    public static List<Item> favorites(Context c) {
        return read(c, FAV);
    }

    public static void clearFavorites(Context c) {
        write(c, FAV, new ArrayList<Item>());
    }

    public static void clearHistory(Context c) {
        Scope.sp(c, PREF).edit().remove(HISTORY).apply();
    }

    private static String titleOf(String url) {
        try {
            java.net.URI u = java.net.URI.create(url);
            String host = u.getHost();
            return host == null ? url : host;
        } catch (Throwable t) {
            return url;
        }
    }

    private static List<Item> read(Context c, String key) {
        List<Item> out = new ArrayList<>();
        try {
            String raw = Scope.sp(c, PREF).getString(key, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.title = o.optString("t");
                it.url = o.optString("u");
                it.time = o.optLong("n");
                if (it.url.length() > 0) out.add(it);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WebStore"); }
        return out;
    }

    private static void write(Context c, String key, List<Item> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Item it : list) {
                JSONObject o = new JSONObject();
                o.put("t", it.title);
                o.put("u", it.url);
                o.put("n", it.time);
                arr.put(o);
            }
            Scope.sp(c, PREF).edit()
                    .putString(key, arr.toString()).apply();
            /* 网页收藏立刻同步；浏览记录太频繁，五分钟合并一次 */
            if (FAV.equals(key)) CloudCard.autoSync(c);
            else if (HISTORY.equals(key)) CloudCard.autoSyncHistory(c);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WebStore"); }
    }
}
