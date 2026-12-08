package com.clearblue.sparkguard;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class TaskStore {
    private TaskStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("spark_tasks", Context.MODE_PRIVATE);
    }

    public static List<TaskItem> all(Context c) {
        List<TaskItem> out = new ArrayList<TaskItem>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString("items", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(TaskItem.from(arr.getJSONObject(i)));
        } catch (Throwable ignored) {}
        return out;
    }

    public static void save(Context c, List<TaskItem> tasks) {
        JSONArray arr = new JSONArray();
        for (TaskItem t : tasks) arr.put(t.toJson());
        sp(c).edit().putString("items", arr.toString()).apply();
    }

    public static void add(Context c, TaskItem t) {
        List<TaskItem> all = all(c); all.add(t); save(c, all);
    }

    public static void delete(Context c, String id) {
        List<TaskItem> all = all(c);
        for (int i = all.size() - 1; i >= 0; i--) if (id.equals(all.get(i).id)) all.remove(i);
        save(c, all);
    }

    public static TaskItem find(Context c, String id) {
        for (TaskItem t : all(c)) if (id.equals(t.id)) return t;
        return null;
    }

    public static void setResult(Context c, String id, String result) {
        List<TaskItem> all = all(c);
        for (TaskItem t : all) if (id.equals(t.id)) {
            t.lastResult = result;
            break;
        }
        save(c, all);
    }
}
