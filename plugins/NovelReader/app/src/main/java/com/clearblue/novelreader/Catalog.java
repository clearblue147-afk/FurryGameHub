package com.clearblue.novelreader;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;

/**
 * 在线书库：只从远端 CDN 拉取目录，不在 APK 内放书籍目录。
 * 目录结构：{"v":3,"sources":[{id,name,count,...}],"books":[[source,bookId,title,author,lang],...]}。
 * 书名、作者、语言严格使用在线库原条目，不做本地改名。
 */
public final class Catalog {
    public static final String URL = "https://aka.doubaocdn.com/s/UeNh8raYDU";
    public static final String CN_BASE = "https://huggingface.co/datasets/RyokoAI/CNNovel125K/resolve/main/";
    public static final String CN_MIRROR = "https://hf-mirror.com/datasets/RyokoAI/CNNovel125K/resolve/main/";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile List<Meta> books;
    private static volatile List<Source> sources = new ArrayList<>();
    private static volatile String state = "idle";

    private Catalog() { }

    public interface Callback { void done(boolean ok, String message); }

    public static final class Source {
        public final String id;
        public final String name;
        public final int count;
        public final String lang;
        public final String note;
        Source(String id, String name, int count, String lang, String note) {
            this.id = id; this.name = name; this.count = count; this.lang = lang; this.note = note;
        }
    }

    public static final class Meta {
        public final String sourceId;
        public final String sourceName;
        public final String bookId;
        public final String title;
        public final String author;
        public final String lang;
        public final String shard;
        public final long start;
        public final int length;

        Meta(String sourceId, String sourceName, String bookId, String title, String author, String lang,
             String shard, long start, int length) {
            this.sourceId = sourceId; this.sourceName = sourceName; this.bookId = bookId;
            this.title = title; this.author = author; this.lang = lang;
            this.shard = shard; this.start = start; this.length = length;
        }

        public String onlineId() { return sourceId + ":" + bookId; }

        /** Project Gutenberg 老式镜像目录：数字逐位分目录，末位保留完整编号。 */
        private String legacyPath() {
            int id;
            try { id = Integer.parseInt(bookId); } catch (Throwable t) { return ""; }
            String s = Integer.toString(id);
            if (s.length() == 1) return "0/" + s;
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < s.length() - 1; i++) {
                if (i > 0) b.append('/');
                b.append(s.charAt(i));
            }
            b.append('/').append(s);
            return b.toString();
        }

        public boolean isCkg() { return "ckg".equals(sourceId); }
        public boolean isDzg() { return sourceId.startsWith("dzg_"); }
        public boolean isCn() { return "cn125k".equals(sourceId); }
        public String cnUrl() { return CN_BASE + shard; }
        public String cnUrlMirror() { return CN_MIRROR + shard; }

        public String[] textUrls() {
            if ("pg".equals(sourceId)) {
                String p = legacyPath();
                if (p.length() == 0) return new String[0];
                String base = "http://www.gutenberg.lib.md.us/" + p + "/" + bookId;
                return new String[]{
                        base + "-0.txt",
                        base + ".txt",
                        base + "-8.txt",
                        "https://gutenberg.pglaf.org/cache/epub/" + bookId + "/pg" + bookId + ".txt",
                        "https://www.gutenberg.org/cache/epub/" + bookId + "/pg" + bookId + ".txt"
                };
            }
            if (isDzg()) {
                return new String[]{"https://daizhige.org" + Uri.encode(bookId, "/")};
            }
            if (isCn()) return new String[]{cnUrl()};
            return new String[0];
        }

        public String coverUrl() {
            if ("pg".equals(sourceId)) return "https://gutenberg.pglaf.org/cache/epub/" + bookId + "/pg" + bookId + ".cover.medium.jpg";
            return "";
        }

        public String sourceName() { return sourceName == null ? "在线库" : sourceName; }
    }

    public static int allSize() { return books == null ? 0 : books.size(); }
    public static int zhSize() {
        List<Meta> a = books;
        if (a == null) return 0;
        int n = 0;
        for (Meta m : a) if ("zh".equals(m.lang)) n++;
        return n;
    }
    public static int sourceCount() {
        int n = 0;
        for (Source s : sources()) if (!"dzg".equals(s.id)) n++;
        return n;
    }
    public static List<Source> sources() { return sources == null ? new ArrayList<>() : sources; }
    public static String sourceName(String id) {
        for (Source s : sources()) if (s.id.equals(id)) return s.name;
        return "在线库";
    }
    public static Source source(String id) {
        for (Source s : sources()) if (s.id.equals(id)) return s;
        return null;
    }
    public static String state() { return state; }

    public static void load(Context c, Callback cb) {
        if (books != null) { cb.done(true, "在线库已就绪 · " + books.size() + " 本"); return; }
        reload(c, cb);
    }

    public static void reload(Context c, Callback cb) {
        state = "loading";
        IO.execute(() -> {
            List<Meta> got = null; String msg;
            try {
                byte[] raw = Net.getBytes(URL, 32L * 1024 * 1024);
                got = parse(raw);
                msg = "在线书库";
            } catch (Throwable t) {
                msg = "在线书库连接失败：" + (t.getMessage() == null ? "网络不可用" : t.getMessage());
            }
            final List<Meta> f = got; final String fm = msg;
            MAIN.post(() -> {
                if (f == null || f.isEmpty()) { state = "error"; cb.done(false, fm); return; }
                books = f; state = "ready";
                cb.done(true, fm + " · " + f.size() + " 本");
            });
        });
    }

    private static List<Meta> parse(byte[] data) throws Exception {
        if (data == null || data.length < 2) throw new Exception("在线目录为空");
        byte[] plain = data;
        if (data[0] == 0x1f && data[1] == (byte) 0x8b) {
            try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(data));
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                plain = out.toByteArray();
            }
        }
        String s = Txt.decode(plain).trim();
        JSONObject root = new JSONObject(s);
        JSONArray sa = root.optJSONArray("sources");
        List<Source> src = new ArrayList<>();
        if (sa != null) {
            for (int i = 0; i < sa.length(); i++) {
                JSONObject o = sa.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "").trim();
                String name = o.optString("name", "").trim();
                if (id.length() == 0 || name.length() == 0) continue;
                src.add(new Source(id, name, o.optInt("count", 0), o.optString("lang", ""), o.optString("note", "")));
            }
        }
        JSONArray a = root.optJSONArray("books");
        if (a == null) throw new Exception("在线目录格式错误");
        List<Meta> out = new ArrayList<>(a.length());
        for (int i = 0; i < a.length(); i++) {
            JSONArray r = a.optJSONArray(i);
            if (r == null || r.length() < 5) continue;
            String sid = r.optString(0, "").trim();
            String bid = r.optString(1, "").trim();
            String t = r.optString(2, "").trim();
            String au = r.optString(3, "").trim();
            String lg = r.optString(4, "zh").trim();
            if (sid.length() == 0 || bid.length() == 0 || t.length() == 0) continue;
            String sname = "在线库";
            for (Source so : src) if (so.id.equals(sid)) { sname = so.name; break; }
            String shard = r.optString(5, "");
            long off = r.optLong(6, 0);
            int clen = r.optInt(7, 0);
            out.add(new Meta(sid, sname, bid, t, au.length() == 0 ? "未标注" : au, lg.length() == 0 ? "zh" : lg,
                    shard, off, clen));
        }
        sources = src;
        return out;
    }

    public static List<Meta> search(String q, String lang, String sourceId) {
        List<Meta> out = new ArrayList<>();
        List<Meta> a = books;
        if (a == null) return out;
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        boolean other = "other".equals(lang);
        for (Meta o : a) {
            if (sourceId != null && sourceId.length() > 0) {
                if ("dzg".equals(sourceId)) { if (!o.sourceId.startsWith("dzg_")) continue; }
                else if (!sourceId.equals(o.sourceId)) continue;
            }
            if (lang != null && lang.length() > 0 && !other && !lang.equals(o.lang)) continue;
            if (other && isCommon(o.lang)) continue;
            if (query.length() > 0) {
                String title = o.title.toLowerCase(Locale.ROOT);
                String author = o.author.toLowerCase(Locale.ROOT);
                if (!title.contains(query) && !author.contains(query)) continue;
            }
            out.add(o);
        }
        return out;
    }

    private static boolean isCommon(String l) {
        return "zh".equals(l) || "en".equals(l) || "fr".equals(l) || "de".equals(l)
                || "es".equals(l) || "it".equals(l) || "ru".equals(l) || "ja".equals(l)
                || "fi".equals(l) || "hu".equals(l);
    }

    public static Meta find(String id) {
        List<Meta> a = books;
        if (a == null || id == null) return null;
        for (Meta o : a) if (id.equals(o.onlineId())) return o;
        // 兼容 1.3.0002 已下载的旧条目 ID（当时只有 Project Gutenberg 数字编号）。
        if (!id.contains(":")) for (Meta o : a) if ("pg".equals(o.sourceId) && id.equals(o.bookId)) return o;
        return null;
    }

    public interface DownloadCallback { void done(Book book, String error); }
    public interface DownloadProgress { void progress(long done, long total, String unit, long bytes); }

    public static void download(Context c, Meta o, DownloadCallback cb) {
        download(c, o, null, cb);
    }

    public static void download(Context c, Meta o, DownloadProgress progress, DownloadCallback cb) {
        IO.execute(() -> {
            Book b = null; String err = null;
            try {
                Importer.Progress ip = progress == null ? null
                        : (done, total, unit, bytes) -> MAIN.post(() -> progress.progress(done, total, unit, bytes));
                b = Importer.downloadOnline(c, o, ip);
                Store.save(c, b);
            } catch (Throwable t) { err = t.getMessage(); if (err == null) err = "下载失败"; }
            final Book fb = b; final String fe = err;
            MAIN.post(() -> cb.done(fb, fe));
        });
    }

    public static void run(Runnable r) { IO.execute(r); }
    public static void ui(Runnable r) { MAIN.post(r); }
}
