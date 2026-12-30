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
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** 网页离线快照：打开网页时手动存一份 HTML，断网时优先显示这一份。 */
public final class Snapshots {
    private static final String PREF = "fgh_snapshots";
    private static final String KEY = "index";
    private static final int MAX = 2 * 1024 * 1024;

    public static class Item {
        public String url;
        public long time;
    }

    private Snapshots() {}

    public static void save(Context c, String url, String html) {
        if (url == null || html == null || html.length() > MAX) return;
        try {
            File dir = new File(Storage.root(c), "离线快照");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, hash(url) + ".html");
            FileOutputStream fo = new FileOutputStream(f, false);
            fo.write(html.getBytes("UTF-8"));
            fo.close();
            List<Item> list = list(c);
            for (int i = 0; i < list.size(); i++) {
                if (url.equals(list.get(i).url)) list.remove(i);
            }
            Item it = new Item();
            it.url = url;
            it.time = System.currentTimeMillis();
            list.add(0, it);
            write(c, list);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Snapshots"); }
    }

    public static String load(Context c, String url) {
        try {
            File f = new File(new File(Storage.root(c), "离线快照"), hash(url) + ".html");
            if (!f.isFile()) return null;
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n <= 0) break;
                off += n;
            }
            in.close();
            return new String(b, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<Item> list(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.url = o.optString("url");
                it.time = o.optLong("time");
                if (it.url.length() > 0) out.add(it);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Snapshots"); }
        return out;
    }

    public static void remove(Context c, String url) {
        List<Item> list = list(c);
        for (int i = 0; i < list.size(); i++) {
            if (url.equals(list.get(i).url)) {
                list.remove(i);
                break;
            }
        }
        write(c, list);
    }

    private static void write(Context c, List<Item> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Item it : list) {
                JSONObject o = new JSONObject();
                o.put("url", it.url);
                o.put("time", it.time);
                arr.put(o);
            }
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                    .putString(KEY, arr.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Snapshots"); }
    }

    private static String hash(String s) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 16; i++) b.append(String.format(java.util.Locale.US, "%02x", d[i]));
            return b.toString();
        } catch (Throwable t) {
            return String.valueOf(s.hashCode());
        }
    }
}
