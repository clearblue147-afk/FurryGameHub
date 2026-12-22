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

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 最近打开：软件、AI、Furry 站点、插件、网页、页面入口；本地保存，最多 10 条，不上传。 */
public final class Recent {

    private static final String PREF = "fgh_recent";
    private static final String KEY = "items";
    public static final int MAX = 10;

    private Recent() {
    }

    public static final class Entry {
        public String label;
        public String type; // app / ai / furry / plugin / web / tab
        public int index;
        public String extra = ""; // 网页地址等打开时还要用的数据
        public long time;
    }

    public static void add(Context c, String label, String type, int index) {
        add(c, label, type, index, "");
    }

    public static synchronized void add(Context c, String label, String type, int index, String extra) {
        if (c == null || label == null || label.length() == 0) return;
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "");
        List<Entry> list = parse(raw);
        String safeLabel = clean(label);
        String safeExtra = extra == null ? "" : extra.replace('\n', ' ').replace('\t', ' ');
        for (int i = list.size() - 1; i >= 0; i--) {
            Entry old = list.get(i);
            if (safeLabel.equals(old.label) && type.equals(old.type)
                    && (safeExtra.length() == 0 || safeExtra.equals(old.extra))) list.remove(i);
        }
        Entry e = new Entry();
        e.label = safeLabel;
        e.type = type;
        e.index = index;
        e.extra = safeExtra;
        e.time = System.currentTimeMillis();
        list.add(0, e);
        while (list.size() > MAX) list.remove(list.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (Entry x : list) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(x.time).append('\t').append(x.type).append('\t')
                    .append(x.index).append('\t').append(clean(x.label));
            if (x.extra != null && x.extra.length() > 0) sb.append('\t').append(x.extra);
        }
        sp.edit().putString(KEY, sb.toString()).apply();
        bump(sp, type + ":" + safeLabel);
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\n', ' ').replace('\t', ' ');
    }

    private static void bump(SharedPreferences sp, String key) {
        String raw = sp.getString("counts", "");
        String[] lines = raw.length() == 0 ? new String[0] : raw.split("\n");
        boolean hit = false;
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String[] p = line.split("\t", 2);
            if (p.length < 2) continue;
            int n = 1;
            try { n = Integer.parseInt(p[1]); } catch (Throwable ignored) {}
            if (key.equals(p[0]) && !hit) {
                n++;
                hit = true;
            }
            if (sb.length() > 0) sb.append('\n');
            sb.append(p[0]).append('\t').append(n);
        }
        if (!hit) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(key).append('\t').append(1);
        }
        sp.edit().putString("counts", sb.toString()).apply();
    }

    /** 名称 -> 打开次数；只统计本机，不上传。 */
    public static synchronized java.util.Map<String, Integer> stats(Context c) {
        java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
        String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("counts", "");
        for (String line : raw.split("\n")) {
            String[] p = line.split("\t", 2);
            if (p.length < 2) continue;
            try { out.put(p[0].replace(':', ' '), Integer.parseInt(p[1])); } catch (Throwable ignored) {}
        }
        return out;
    }

    /** 固定在顶部的条目类型+名称；只存在本机，用于把常用入口排到前面。 */
    private static final String PIN = "pins";

    private static String pinKey(Entry e) {
        return (e.type == null ? "" : e.type) + "\t" + (e.label == null ? "" : e.label);
    }

    private static boolean inPins(String raw, Entry e) {
        if (raw == null || raw.length() == 0) return false;
        String key = pinKey(e);
        for (String line : raw.split("\n")) if (line.equals(key)) return true;
        return false;
    }

    public static synchronized boolean isPinned(Context c, Entry e) {
        return inPins(c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(PIN, ""), e);
    }

    public static synchronized void togglePin(Context c, Entry e) {
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(PIN, "");
        String key = pinKey(e);
        StringBuilder sb = new StringBuilder();
        boolean removed = false;
        if (raw.length() > 0) {
            for (String line : raw.split("\n")) {
                if (line.length() == 0) continue;
                if (line.equals(key)) { removed = true; continue; }
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
        }
        if (!removed) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(key);
        }
        sp.edit().putString(PIN, sb.toString()).apply();
    }

    /** 只删这一条最近记录，不影响固定标记之外的其他条目。 */
    public static synchronized void remove(Context c, Entry target) {
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "");
        StringBuilder sb = new StringBuilder();
        for (String line : raw.split("\n")) {
            if (line.length() == 0) continue;
            String[] p = line.split("\t", 5);
            if (p.length >= 4 && p[0].equals(String.valueOf(target.time))
                    && p[1].equals(target.type) && p[3].equals(target.label)) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
        }
        sp.edit().putString(KEY, sb.toString()).apply();
    }

    public static synchronized List<Entry> list(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        List<Entry> all = parse(sp.getString(KEY, ""));
        String pins = sp.getString(PIN, "");
        List<Entry> top = new ArrayList<Entry>();
        List<Entry> rest = new ArrayList<Entry>();
        for (Entry e : all) {
            if (inPins(pins, e)) top.add(e); else rest.add(e);
        }
        List<Entry> out = new ArrayList<Entry>(top);
        out.addAll(rest);
        if (out.size() > MAX) return new ArrayList<Entry>(out.subList(0, MAX));
        return out;
    }

    private static List<Entry> parse(String raw) {
        List<Entry> out = new ArrayList<Entry>();
        if (raw == null || raw.length() == 0) return out;
        for (String line : raw.split("\n")) {
            String[] p = line.split("\t", 5);
            if (p.length < 4) continue;
            try {
                Entry e = new Entry();
                e.time = Long.parseLong(p[0]);
                e.type = p[1];
                e.index = Integer.parseInt(p[2]);
                e.label = p[3];
                e.extra = p.length > 4 ? p[4] : "";
                out.add(e);
            } catch (Throwable ignored) {
            }
        }
        Collections.sort(out, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) { return Long.compare(b.time, a.time); }
        });
        return out;
    }

    /** 从“最近打开”里点回来：软件 / AI / Furry 条目进详情，插件进插件详情，网页重新打开。 */
    public static void open(Activity a, Entry e) {
        if (a == null || e == null) return;
        if (DetailActivity.TYPE_APP.equals(e.type) || DetailActivity.TYPE_AI.equals(e.type)
                || DetailActivity.TYPE_FURRY.equals(e.type)) {
            DetailActivity.open(a, e.type, e.index, e.label);
            return;
        }
        if (DetailActivity.TYPE_PLUGIN.equals(e.type) || "plugin".equals(e.type)) {
            List<PluginWare.Item> all = PluginWare.all();
            int index = -1;
            if (e.index >= 0 && e.index < all.size() && e.label.equals(all.get(e.index).name(a))) {
                index = e.index;
            } else {
                for (int i = 0; i < all.size(); i++) {
                    if (e.label.equals(all.get(i).name(a))) { index = i; break; }
                }
            }
            if (index >= 0) DetailActivity.open(a, DetailActivity.TYPE_PLUGIN, index, e.label);
            return;
        }
        if ("web".equals(e.type) && e.extra != null && e.extra.startsWith("http")) {
            BrowserActivity.open(a, e.extra);
            return;
        }
        if ("tab".equals(e.type) && a instanceof Pages.Host) {
            ((Pages.Host) a).openTab(e.index);
            return;
        }
        if ("download".equals(e.type)) Downloads.open(a);
    }
}
