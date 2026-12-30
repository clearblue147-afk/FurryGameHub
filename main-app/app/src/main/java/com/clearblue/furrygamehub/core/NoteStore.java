package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

/** 内容条目的本地标签与备注，只存在本机。 */
public final class NoteStore {
    private static final String PREF = "fgh_notes";

    public static class Item {
        public String type;
        public int index;
        public String tag;
        public String note;
    }

    private NoteStore() {}

    public static Item get(Context c, String type, int index) {
        for (Item it : list(c)) if (type.equals(it.type) && it.index == index) return it;
        return null;
    }

    public static void save(Context c, String type, int index, String tag, String note) {
        java.util.List<Item> list = list(c);
        Item target = null;
        for (Item it : list) if (type.equals(it.type) && it.index == index) target = it;
        if (target == null) {
            target = new Item();
            target.type = type;
            target.index = index;
            list.add(target);
        }
        target.tag = tag == null ? "" : tag.trim();
        target.note = note == null ? "" : note.trim();
        write(c, list);
    }

    public static java.util.List<Item> list(Context c) {
        java.util.List<Item> out = new java.util.ArrayList<>();
        try {
            String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("items", "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.type = o.optString("type");
                it.index = o.optInt("index", -1);
                it.tag = o.optString("tag");
                it.note = o.optString("note");
                if (it.type.length() > 0 && it.index >= 0) out.add(it);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "NoteStore"); }
        return out;
    }

    private static void write(Context c, java.util.List<Item> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Item it : list) {
                JSONObject o = new JSONObject();
                o.put("type", it.type);
                o.put("index", it.index);
                o.put("tag", it.tag);
                o.put("note", it.note);
                arr.put(o);
            }
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                    .putString("items", arr.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "NoteStore"); }
    }
}
