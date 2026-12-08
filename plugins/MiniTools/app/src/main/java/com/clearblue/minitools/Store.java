package com.clearblue.minitools;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 收藏和最近使用，只存工具 id，不存任何输入内容。 */
public final class Store {

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("minitools", Context.MODE_PRIVATE);
    }

    public static boolean fav(Context c, String id) {
        String s = p(c).getString("fav", "");
        for (String x : s.split(",")) if (x.equals(id)) return true;
        return false;
    }

    public static void toggleFav(Context c, String id) {
        String s = p(c).getString("fav", "");
        List<String> list = new ArrayList<>();
        for (String x : s.split(",")) if (!x.isEmpty()) list.add(x);
        if (list.contains(id)) list.remove(id); else list.add(0, id);
        p(c).edit().putString("fav", Kit.join(list, ",")).apply();
    }

    public static List<String> favs(Context c) {
        List<String> out = new ArrayList<>();
        String s = p(c).getString("fav", "");
        for (String x : s.split(",")) if (!x.isEmpty()) out.add(x);
        return out;
    }

    public static void touch(Context c, String id) {
        List<String> list = recent(c);
        list.remove(id);
        list.add(0, id);
        while (list.size() > 8) list.remove(list.size() - 1);
        p(c).edit().putString("recent", Kit.join(list, ",")).apply();
    }

    public static List<String> recent(Context c) {
        List<String> out = new ArrayList<>();
        String s = p(c).getString("recent", "");
        for (String x : s.split(",")) if (!x.isEmpty()) out.add(x);
        return out;
    }

    private Store() {}
}
