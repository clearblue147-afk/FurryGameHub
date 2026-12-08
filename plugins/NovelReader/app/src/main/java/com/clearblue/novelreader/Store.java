package com.clearblue.novelreader;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本地书库与阅读进度。全部存 SharedPreferences，不联网、不需要账号。 */
public final class Store {
    private static final String PREF = "novel_books";
    private static final String KEY = "books_json";
    private static final Object LOCK = new Object();

    private Store() { }

    public static List<Book> all(Context c) {
        synchronized (LOCK) {
            List<Book> out = new ArrayList<>();
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            try {
                JSONArray a = new JSONArray(sp.getString(KEY, "[]"));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null) out.add(Book.fromJson(o));
                }
            } catch (Throwable ignored) { }
            return out;
        }
    }

    public static Book find(Context c, String id) {
        if (id == null) return null;
        for (Book b : all(c)) if (id.equals(b.id)) return b;
        return null;
    }

    public static Book findByOnline(Context c, String onlineId) {
        if (onlineId == null) return null;
        for (Book b : all(c)) if (onlineId.equals(b.onlineId)) return b;
        return null;
    }

    public static void save(Context c, Book b) {
        if (b == null) return;
        synchronized (LOCK) {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray out = new JSONArray();
            boolean replaced = false;
            for (Book x : all(c)) {
                if (x.id.equals(b.id)) { out.put(b.toJson()); replaced = true; }
                else out.put(x.toJson());
            }
            if (!replaced) out.put(b.toJson());
            sp.edit().putString(KEY, out.toString()).apply();
        }
    }

    public static void remove(Context c, Book b) {
        if (b == null) return;
        synchronized (LOCK) {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray out = new JSONArray();
            for (Book x : all(c)) if (!x.id.equals(b.id)) out.put(x.toJson());
            sp.edit().putString(KEY, out.toString()).apply();
        }
        try { Storage.deleteTree(Storage.bookDir(c, b.id)); } catch (Throwable ignored) { }
    }

    public static void touch(Context c, Book b, int chapter, int percent) {
        touch(c, b, chapter, percent, -1);
    }

    public static void touch(Context c, Book b, int chapter, int percent, int offset) {
        if (b == null) return;
        b.progressChapter = Math.max(0, chapter);
        b.progressPercent = Math.max(0, Math.min(100, percent));
        b.progressOffset = Math.max(0, offset);
        b.lastRead = System.currentTimeMillis();
        save(c, b);
    }
}
