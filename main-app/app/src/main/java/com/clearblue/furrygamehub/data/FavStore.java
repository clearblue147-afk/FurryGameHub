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

/** 应用、AI 官网、Furry 站点的本机收藏；按类型+序号定位，不依赖网址是否失效。 */
public final class FavStore {
    private static final String PREF = "fgh_favorites";

    public static class Item {
        public String type;
        public int index;
        public String title;
        public long time;
    }

    private FavStore() {}

    public static boolean isFav(Context c, String type, int index) {
        for (Item it : list(c)) if (type.equals(it.type) && it.index == index) return true;
        return false;
    }

    public static boolean toggle(Context c, String type, int index, String title) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.FAV);
        List<Item> list = list(c);
        for (int i = 0; i < list.size(); i++) {
            Item it = list.get(i);
            if (type.equals(it.type) && it.index == index) {
                list.remove(i);
                write(c, list);
                return false;
            }
        }
        Item it = new Item();
        it.type = type;
        it.index = index;
        it.title = title;
        it.time = System.currentTimeMillis();
        list.add(0, it);
        write(c, list);
        return true;
    }

    /** 整表清空，收藏页的“清空收藏”用。 */
    public static void clear(Context c) {
        write(c, new ArrayList<Item>());
    }

    public static void remove(Context c, String type, int index) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.FAV);
        List<Item> list = list(c);
        for (int i = 0; i < list.size(); i++) {
            if (type.equals(list.get(i).type) && list.get(i).index == index) {
                list.remove(i);
                break;
            }
        }
        write(c, list);
    }

    public static List<Item> list(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            String raw = Scope.sp(c, PREF).getString("items", "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.type = o.optString("type");
                it.index = o.optInt("index", -1);
                it.title = o.optString("title");
                it.time = o.optLong("time");
                if (it.type.length() > 0 && it.index >= 0) out.add(it);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FavStore"); }
        return out;
    }

    private static void write(Context c, List<Item> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Item it : list) {
                JSONObject o = new JSONObject();
                o.put("type", it.type);
                o.put("index", it.index);
                o.put("title", it.title);
                o.put("time", it.time);
                arr.put(o);
            }
            Scope.sp(c, PREF).edit()
                    .putString("items", arr.toString()).apply();
            /* 收藏一改，云名片那份「收藏」栏就该跟着换，不用等用户再去动简介 */
            CloudCard.autoSync(c);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FavStore"); }
    }
}
