package com.inkshelf.reader;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 单机数据：不登录、不上传。书目/仓库/历史/统计都在 SharedPreferences 的 JSON 里。 */
public final class Store {
    private Store() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("inkshelf", Context.MODE_PRIVATE);
    }

    public static final class Manga {
        public String id, title, author, source, path, cover, category, volume, desc;
        public String extPkg;        public long extSourceId;
        public int total, unread, year;
        public int anilistId, trackScore, trackProgress;
        public String trackStatus = "";
        public long updated, readingMs;
        public boolean favorite;
        public int chapterIndex, pageIndex;
        public List<String> pages = new ArrayList<>();
        public List<Chapter> chapters = new ArrayList<>();
    }

    public static final class Chapter {
        public String id, title, remoteId;
        public int pageCount;
        public List<String> pages = new ArrayList<>();
        public boolean read;
    }

    public static final class Ext {
        public String name, pkg, apk, version, lang, fingerprint, icon;
        public int code, nsfw;
        public long size;
        public List<String> sources = new ArrayList<>();
        public String installState = "";
    }

    public static final class Repo {
        public String url, name, fingerprint;
        public long synced;
        public boolean enabled = true;
        public int priority;
        public List<Ext> exts = new ArrayList<>();
    }

    public static List<Manga> library(Context c) {
        List<Manga> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("library", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(manga(a.getJSONObject(i)));
        } catch (Throwable ignored) {}
        return out;
    }

    public static Manga manga(String id, Context c) {
        for (Manga m : library(c)) if (id.equals(m.id)) return m;
        return null;
    }

    private static Manga manga(JSONObject o) {
        Manga m = new Manga();
        m.id = o.optString("id"); m.title = o.optString("title"); m.author = o.optString("author");
        m.source = o.optString("source", "本地"); m.path = o.optString("path");
        m.cover = o.optString("cover"); m.category = o.optString("category", "默认"); m.desc = o.optString("desc");
        m.volume = o.optString("volume"); m.year = o.optInt("year");
        m.extPkg = o.optString("extPkg"); m.extSourceId = o.optLong("extSourceId");
        m.anilistId = o.optInt("anilistId"); m.trackStatus = o.optString("trackStatus");
        m.trackScore = o.optInt("trackScore"); m.trackProgress = o.optInt("trackProgress");
        m.total = o.optInt("total"); m.unread = o.optInt("unread");
        m.updated = o.optLong("updated"); m.readingMs = o.optLong("readingMs");
        m.favorite = o.optBoolean("favorite", true);
        m.chapterIndex = o.optInt("chapterIndex", 0);
        m.pageIndex = o.optInt("pageIndex", 0);
        JSONArray pages = o.optJSONArray("pages");
        if (pages != null) for (int i = 0; i < pages.length(); i++) m.pages.add(pages.optString(i));
        JSONArray chapters = o.optJSONArray("chapters");
        if (chapters != null) for (int i = 0; i < chapters.length(); i++) {
            JSONObject c = chapters.optJSONObject(i);
            if (c == null) continue;
            Chapter ch = new Chapter();
            ch.id = c.optString("id"); ch.title = c.optString("title"); ch.remoteId = c.optString("remoteId");
            ch.read = c.optBoolean("read"); ch.pageCount = c.optInt("pageCount", 0);
            JSONArray cp = c.optJSONArray("pages");
            if (cp != null) for (int j = 0; j < cp.length(); j++) ch.pages.add(cp.optString(j));
            m.chapters.add(ch);
        }
        if (m.chapters.isEmpty() && !m.pages.isEmpty()) {
            Chapter ch = new Chapter();
            ch.id = m.id + "-c1"; ch.title = "全本"; ch.pages.addAll(m.pages);
            m.chapters.add(ch);
        }
        return m;
    }

    public static void save(Context c, Manga m) {
        try {
            List<Manga> all = library(c);
            boolean found = false;
            for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(m.id)) { all.set(i, m); found = true; }
            if (!found) all.add(m);
            JSONArray a = new JSONArray();
            for (Manga x : all) a.put(json(x));
            sp(c).edit().putString("library", a.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void remove(Context c, String id) {
        try {
            List<Manga> all = library(c);
            JSONArray a = new JSONArray();
            for (Manga x : all) if (!x.id.equals(id)) a.put(json(x));
            sp(c).edit().putString("library", a.toString()).apply();
        } catch (Throwable ignored) {}
    }

    private static JSONObject json(Manga m) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", m.id); o.put("title", m.title); o.put("author", m.author);
        o.put("source", m.source); o.put("path", m.path); o.put("cover", m.cover);
        o.put("category", m.category); o.put("volume", m.volume); o.put("year", m.year); o.put("desc", m.desc);
        o.put("extPkg", m.extPkg); o.put("extSourceId", m.extSourceId);
        o.put("anilistId", m.anilistId); o.put("trackStatus", m.trackStatus);
        o.put("trackScore", m.trackScore); o.put("trackProgress", m.trackProgress);
        o.put("total", m.total); o.put("unread", m.unread);
        o.put("updated", m.updated); o.put("readingMs", m.readingMs); o.put("favorite", m.favorite);
        o.put("chapterIndex", m.chapterIndex); o.put("pageIndex", m.pageIndex);
        JSONArray pages = new JSONArray(); for (String p : m.pages) pages.put(p); o.put("pages", pages);
        JSONArray chapters = new JSONArray();
        for (Chapter ch : m.chapters) {
            JSONObject c = new JSONObject();
            c.put("id", ch.id); c.put("title", ch.title); c.put("remoteId", ch.remoteId);
            c.put("pageCount", ch.pageCount); c.put("read", ch.read);
            JSONArray cp = new JSONArray(); for (String p : ch.pages) cp.put(p); c.put("pages", cp);
            chapters.put(c);
        }
        o.put("chapters", chapters);
        return o;
    }

    public static List<String> categories(Context c) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("categories", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.optString(i));
        } catch (Throwable ignored) {}
        if (out.isEmpty()) out.add("默认");
        return out;
    }

    public static void hideCategory(Context c, String cat) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("hidden_categories", "[]"));
            boolean found = false;
            for (int i = 0; i < a.length(); i++) if (cat.equals(a.optString(i))) found = true;
            if (!found) a.put(cat);
            sp(c).edit().putString("hidden_categories", a.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static List<String> visibleCategories(Context c) {
        List<String> all = categories(c);
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("hidden_categories", "[]"));
            for (String s : all) {
                boolean hidden = false;
                for (int i = 0; i < a.length(); i++) if (s.equals(a.optString(i))) hidden = true;
                if (!hidden) out.add(s);
            }
        } catch (Throwable ignored) { return all; }
        if (out.isEmpty()) out.add("默认");
        return out;
    }

    public static void unhideCategories(Context c) {
        sp(c).edit().remove("hidden_categories").apply();
    }

    /** 全局分级：关闭后仓库详情与批量安装都跳过 18+ 扩展。 */
    public static boolean allowNsfw(Context c) {
        return sp(c).getBoolean("allow_nsfw", true);
    }

    public static void setAllowNsfw(Context c, boolean allow) {
        sp(c).edit().putBoolean("allow_nsfw", allow).apply();
    }

    /** 自动检查间隔（小时）；0 表示关闭。 */
    public static int autoUpdateHours(Context c) {
        return sp(c).getInt("auto_update_hours", 12);
    }

    public static void setAutoUpdateHours(Context c, int hours) {
        sp(c).edit().putInt("auto_update_hours", hours).apply();
    }

    public static long lastUpdateCheck(Context c) {
        return sp(c).getLong("last_update_check", 0);
    }

    public static void setLastUpdateCheck(Context c, long at) {
        sp(c).edit().putLong("last_update_check", at).apply();
    }

    /** 未读章节数；书架角标用它，不把未读页数混成章节数。 */
    public static int unreadChapters(Manga m) {
        int n = 0;
        for (Chapter ch : m.chapters) if (!ch.read) n++;
        return n;
    }

    public static int readChapters(Manga m) {
        int n = 0;
        for (Chapter ch : m.chapters) if (ch.read) n++;
        return n;
    }

    public static String defaultCategory(Context c) {
        String s = sp(c).getString("default_category", "");
        return s == null || s.length() == 0 ? categories(c).get(0) : s;
    }

    public static void setDefaultCategory(Context c, String s) {
        sp(c).edit().putString("default_category", s).apply();
    }

    public static void setCategories(Context c, List<String> list) {
        JSONArray a = new JSONArray(); for (String s : list) a.put(s);
        sp(c).edit().putString("categories", a.toString()).apply();
    }

    public static List<Repo> repos(Context c) {
        List<Repo> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("repos", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(repo(a.getJSONObject(i)));
        } catch (Throwable ignored) {}
        return out;
    }

    public static Repo repo(Context c, String url) {
        for (Repo r : repos(c)) if (r.url.equals(url)) return r;
        return null;
    }

    public static void saveRepo(Context c, Repo r) {
        List<Repo> all = repos(c);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) if (all.get(i).url.equals(r.url)) { all.set(i, r); found = true; }
        if (!found) all.add(r);
        JSONArray a = new JSONArray();
        for (Repo x : all) a.put(repoJson(x));
        sp(c).edit().putString("repos", a.toString()).apply();
    }

    /** 备份用：仓库列表序列化；恢复时按 url 合并，不覆盖已有更新的同步结果。 */
    public static String reposJson(Context c) {
        JSONArray a = new JSONArray();
        for (Repo r : repos(c)) a.put(repoJson(r));
        return a.toString();
    }

    public static void mergeRepos(Context c, JSONArray a) {
        if (a == null) return;
        List<Repo> all = repos(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Repo r = repo(o);
            if (r.url.length() == 0) continue;
            boolean found = false;
            for (int j = 0; j < all.size(); j++) if (all.get(j).url.equals(r.url)) { all.set(j, r); found = true; break; }
            if (!found) all.add(r);
        }
        JSONArray out = new JSONArray(); for (Repo r : all) out.put(repoJson(r));
        sp(c).edit().putString("repos", out.toString()).apply();
    }

    public static void removeRepo(Context c, String url) {
        List<Repo> all = repos(c);
        JSONArray a = new JSONArray();
        for (Repo r : all) if (!r.url.equals(url)) a.put(repoJson(r));
        sp(c).edit().putString("repos", a.toString()).apply();
    }

    private static Repo repo(JSONObject o) {
        Repo r = new Repo();
        r.url = o.optString("url"); r.name = o.optString("name", r.url);
        r.fingerprint = o.optString("fingerprint"); r.synced = o.optLong("synced");
        r.enabled = o.optBoolean("enabled", true); r.priority = o.optInt("priority", 0);
        JSONArray exts = o.optJSONArray("exts");
        if (exts != null) for (int i = 0; i < exts.length(); i++) {
            JSONObject e = exts.optJSONObject(i);
            if (e == null) continue;
            Ext x = new Ext();
            x.name = e.optString("name"); x.pkg = e.optString("pkg"); x.apk = e.optString("apk");
            x.version = e.optString("version"); x.code = e.optInt("code"); x.lang = e.optString("lang");
            x.nsfw = e.optInt("nsfw"); x.fingerprint = e.optString("fingerprint");
            x.icon = e.optString("icon"); x.size = e.optLong("size");
            JSONArray src = e.optJSONArray("sources");
            if (src != null) for (int j = 0; j < src.length(); j++) {
                JSONObject s = src.optJSONObject(j);
                x.sources.add(s == null ? src.optString(j) : s.optString("name", src.optString(j)));
            }
            r.exts.add(x);
        }
        return r;
    }

    private static JSONObject repoJson(Repo r) {
        JSONObject o = new JSONObject();
        try {
            o.put("url", r.url); o.put("name", r.name); o.put("fingerprint", r.fingerprint); o.put("synced", r.synced);
            o.put("enabled", r.enabled); o.put("priority", r.priority);
            JSONArray exts = new JSONArray();
            for (Ext x : r.exts) {
                JSONObject e = new JSONObject();
                e.put("name", x.name); e.put("pkg", x.pkg); e.put("apk", x.apk); e.put("version", x.version);
                e.put("code", x.code); e.put("lang", x.lang); e.put("nsfw", x.nsfw); e.put("fingerprint", x.fingerprint);
                e.put("icon", x.icon); e.put("size", x.size);
                JSONArray src = new JSONArray(); for (String s : x.sources) src.put(s); e.put("sources", src);
                exts.put(e);
            }
            o.put("exts", exts);
        } catch (Throwable ignored) {}
        return o;
    }

    public static void addBookmark(Context c, Manga m, int chapter, int page) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("bookmarks", "[]"));
            JSONObject o = new JSONObject();
            o.put("id", m.id); o.put("title", m.title); o.put("chapter", chapter); o.put("page", page);
            o.put("chapterTitle", chapter >= 0 && chapter < m.chapters.size() ? m.chapters.get(chapter).title : "");
            o.put("at", System.currentTimeMillis());
            a.put(o);
            while (a.length() > 100) a.remove(0);
            sp(c).edit().putString("bookmarks", a.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void removeBookmark(Context c, long at) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("bookmarks", "[]"));
            JSONArray out = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optLong("at") != at) out.put(o);
            }
            sp(c).edit().putString("bookmarks", out.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void clearBookmarks(Context c) { sp(c).edit().putString("bookmarks", "[]").apply(); }

    public static List<JSONObject> bookmarks(Context c) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("bookmarks", "[]"));
            for (int i = a.length() - 1; i >= 0; i--) out.add(a.getJSONObject(i));
        } catch (Throwable ignored) {}
        return out;
    }

    public static void markRead(Context c, Manga m) {
        if (m.chapterIndex >= 0 && m.chapterIndex < m.chapters.size()) {
            m.chapters.get(m.chapterIndex).read = true;
            save(c, m);
        }
    }

    public static void recordRead(Context c, Manga m, long ms) {
        try {
            m.readingMs += ms;
            m.updated = System.currentTimeMillis();
            save(c, m);
            JSONArray h = new JSONArray(sp(c).getString("history", "[]"));
            JSONObject o = new JSONObject(); o.put("id", m.id); o.put("title", m.title);
            o.put("cover", m.cover); o.put("at", System.currentTimeMillis());
            h.put(o);
            while (h.length() > 100) h.remove(0);
            String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA)
                    .format(new java.util.Date());
            long dayMs = sp(c).getLong("daily_ms_" + day, 0) + ms;
            sp(c).edit().putString("history", h.toString())
                    .putLong("stat_ms", sp(c).getLong("stat_ms", 0) + ms)
                    .putInt("stat_chapters", sp(c).getInt("stat_chapters", 0) + 1)
                    .putLong("daily_ms_" + day, dayMs).apply();
        } catch (Throwable ignored) {}
    }

    public static long statMs(Context c) { return sp(c).getLong("stat_ms", 0); }
    public static int statChapters(Context c) { return sp(c).getInt("stat_chapters", 0); }

    public static long dailyMs(Context c, String ymd) { return sp(c).getLong("daily_ms_" + ymd, 0); }

    public static final class HistoryEntry {
        public String id, title, cover; public long at;
    }

    public static List<HistoryEntry> history(Context c) {
        List<HistoryEntry> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("history", "[]"));
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject o = a.getJSONObject(i);
                HistoryEntry h = new HistoryEntry();
                h.id = o.optString("id"); h.title = o.optString("title");
                h.cover = o.optString("cover"); h.at = o.optLong("at");
                out.add(h);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static void clearHistory(Context c) { sp(c).edit().putString("history", "[]").apply(); }

    public static void resetStats(Context c) {
        SharedPreferences.Editor ed = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("daily_ms_")) ed.remove(k);
        ed.putLong("stat_ms", 0).putInt("stat_chapters", 0).apply();
    }
}
