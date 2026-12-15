package com.clearblue.loudalarm;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AlarmStore {
    private static final String PREF = "loud_alarms";
    private static final String KEY = "list";

    private AlarmStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static synchronized List<Alarm> all(Context c) {
        List<Alarm> out = new ArrayList<>();
        try {
            String raw = sp(c).getString(KEY, "[]");
            JSONArray arr = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < arr.length(); i++) out.add(Alarm.fromJson(arr.getJSONObject(i)));
        } catch (Throwable ignored) {
        }
        Collections.sort(out, (a, b) -> {
            int x = a.hour * 60 + a.minute;
            int y = b.hour * 60 + b.minute;
            return Integer.compare(x, y);
        });
        return out;
    }

    public static synchronized void save(Context c, List<Alarm> list) {
        JSONArray arr = new JSONArray();
        for (Alarm a : list) arr.put(a.toJson());
        sp(c).edit().putString(KEY, arr.toString()).apply();
    }

    public static synchronized Alarm find(Context c, int id) {
        for (Alarm a : all(c)) if (a.id == id) return a;
        return null;
    }

    public static synchronized void put(Context c, Alarm a) {
        List<Alarm> list = all(c);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == a.id) {
                list.set(i, a);
                found = true;
                break;
            }
        }
        if (!found) list.add(a);
        save(c, list);
    }

    public static synchronized void delete(Context c, int id) {
        List<Alarm> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id == id) list.remove(i);
        }
        save(c, list);
    }

    /** 导出全部闹钟为 JSON 文本，用于本机备份。 */
    public static synchronized String dump(Context c) {
        JSONArray arr = new JSONArray();
        for (Alarm a : all(c)) arr.put(a.toJson());
        return arr.toString();
    }

    /** 用备份文本替换当前列表；返回导入条数，解析失败返回 -1。 */
    public static synchronized int restore(Context c, String raw) {
        try {
            JSONArray arr = new JSONArray(raw == null ? "" : raw);
            List<Alarm> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) list.add(Alarm.fromJson(arr.getJSONObject(i)));
            save(c, list);
            return list.size();
        } catch (Throwable e) {
            return -1;
        }
    }

    public static synchronized int nextId(Context c) {
        int max = 0;
        for (Alarm a : all(c)) max = Math.max(max, a.id);
        return max + 1;
    }
}
