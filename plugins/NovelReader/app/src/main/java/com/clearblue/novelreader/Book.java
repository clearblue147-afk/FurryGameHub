package com.clearblue.novelreader;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/** 一本书；type=zip（每章独立 txt）或 text（单个正文文件）。 */
public final class Book {
    public String id = "";
    public String title = "";
    public String author = "佚名";
    public String lang = "zh";
    public String type = "zip";
    public String path = "";
    public String cover = "";
    public String source = "本地";
    public String onlineId = "";
    public String textUrl = "";
    public String description = "";
    public JSONArray chapters = new JSONArray();
    public int progressChapter = 0;
    public int progressPercent = 0;
    public int progressOffset = 0;
    public JSONArray bookmarks = new JSONArray();
    public long readSeconds = 0;
    public long created = 0;
    public long lastRead = 0;
    public boolean favorite = false;

    public int count() { return chapters == null ? 0 : chapters.length(); }

    public String chapterTitle(int i) {
        if (chapters == null || i < 0 || i >= chapters.length()) return "第 " + (i + 1) + " 章";
        JSONObject o = chapters.optJSONObject(i);
        if (o == null) return "第 " + (i + 1) + " 章";
        String t = o.optString("t", "");
        return t.length() == 0 ? "第 " + (i + 1) + " 章" : t;
    }

    public String readChapter(Context c, int i) {
        if (i < 0 || i >= count()) return "";
        JSONObject o = chapters.optJSONObject(i);
        if (o == null) return "";
        if ("zip".equals(type)) {
            String entry = o.optString("e");
            try (ZipFile z = new ZipFile(path)) {
                java.util.zip.ZipEntry e = z.getEntry(entry);
                if (e == null) return "";
                try (InputStream in = z.getInputStream(e)) {
                    return formattedChapter(Txt.displayText(Txt.decode(Txt.readAll(in))));
                }
            } catch (Throwable t) { return "（本章读取失败：" + t.getMessage() + "）"; }
        }
        int start = o.optInt("s", 0);
        int end = o.optInt("e", 0);
        if (end <= start) return "";
        try (RandomAccessFile f = new RandomAccessFile(path, "r")) {
            int len = end - start;
            byte[] b = new byte[len];
            f.seek(start); f.readFully(b);
            return formattedChapter(Txt.displayText(Txt.decode(b)));
        } catch (Throwable t) {
            try (FileInputStream in = new FileInputStream(path)) {
                byte[] b = Txt.readAll(in);
                String all = Txt.decode(b);
                int s = Math.min(all.length(), start), e2 = Math.min(all.length(), end);
                return formattedChapter(Txt.displayText(all.substring(s, e2)));
            } catch (Throwable t2) { return "（本章读取失败）"; }
        }
    }

    /** 打开章节时再整理一次段落，已下载的旧书也会按新规则重排，不必重新下载。 */
    private String formattedChapter(String text) {
        return Txt.normalizeParagraphs(text, lang);
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id); o.put("title", title); o.put("author", author);
            o.put("lang", lang); o.put("type", type); o.put("path", path);
            o.put("cover", cover); o.put("source", source); o.put("onlineId", onlineId);
            o.put("textUrl", textUrl); o.put("description", description);
            o.put("chapters", chapters); o.put("pc", progressChapter); o.put("pp", progressPercent); o.put("po", progressOffset);
            o.put("bookmarks", bookmarks); o.put("readSeconds", readSeconds);
            o.put("created", created); o.put("lastRead", lastRead); o.put("favorite", favorite);
        } catch (Throwable ignored) { }
        return o;
    }

    public static Book fromJson(JSONObject o) {
        Book b = new Book();
        b.id = o.optString("id"); b.title = o.optString("title"); b.author = o.optString("author", "佚名");
        b.lang = o.optString("lang", "zh"); b.type = o.optString("type", "zip"); b.path = o.optString("path");
        b.cover = o.optString("cover"); b.source = o.optString("source", "本地");
        b.onlineId = o.optString("onlineId"); b.textUrl = o.optString("textUrl");
        b.description = o.optString("description");
        JSONArray a = o.optJSONArray("chapters"); if (a != null) b.chapters = a;
        b.progressChapter = o.optInt("pc", 0); b.progressPercent = o.optInt("pp", 0);
        b.progressOffset = o.optInt("po", 0);
        JSONArray bm = o.optJSONArray("bookmarks"); if (bm != null) b.bookmarks = bm;
        b.readSeconds = o.optLong("readSeconds", 0); b.created = o.optLong("created", 0);
        b.lastRead = o.optLong("lastRead", 0); b.favorite = o.optBoolean("favorite", false);
        return b;
    }

    public static String langName(String code) {
        if (code == null) return "未知";
        switch (code) {
            case "zh": return "中文";
            case "en": return "English";
            case "fr": return "Français";
            case "de": return "Deutsch";
            case "es": return "Español";
            case "it": return "Italiano";
            case "pt": return "Português";
            case "ru": return "Русский";
            case "ja": return "日本語";
            case "ko": return "한국어";
            case "fi": return "Suomi";
            case "hu": return "Magyar";
            case "nl": return "Nederlands";
            case "ca": return "Català";
            case "da": return "Dansk";
            case "sv": return "Svenska";
            case "la": return "Latina";
            default: return code;
        }
    }
}
