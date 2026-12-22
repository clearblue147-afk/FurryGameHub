package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * 应用库的存储层：所有条目放在随包发布的 SQLite（assets/data/library/core.db）里，
 * 首启时整库拷到私有目录，之后只做索引查询与分页，不再把几万条 JSON 全量解析进内存。
 *
 * 设计要点：
 * 1）搜索、筛选、排序都下推到 SQL，界面一次只拿一页（50 条）；
 * 2）标签、平台等筛选值以 ",tag," 形式存储，命中判断用 LIKE，避免额外关联表；
 * 3）标签计数、分类计数、总条数在打包时预计算，启动直接读 stats 表，不做全表扫描。
 */
public final class AppDb {

    /** 打包时写进库里的聚合数字，界面直接读，不再遍历全库。 */
    public static final class Stats {
        public int total;
        public int reviewed;
        public int pending;
        public int vpn;
        public String latestBatch = "";
        public final HashMap<String, Integer> tags = new HashMap<String, Integer>();
        public final HashMap<String, Integer> cats = new HashMap<String, Integer>();

        public int tag(String key) {
            Integer n = tags.get(key);
            return n == null ? 0 : n;
        }

        public int cat(String key) {
            Integer n = cats.get(key);
            return n == null ? 0 : n;
        }
    }

    /** 一次查询的全部条件；字段名与 PageApps 的静态筛选状态一一对应。 */
    public static final class Filter {
        public String q = "";
        public String audit = "all";
        public String cat = "all";
        public String platform = "all";
        public String kind = "all";
        public String rating = "all";
        public String sort = "default";
        /** 当前“新增”批次（addedAt）。 */
        public String batch = "";
        public final List<String> tags = new ArrayList<String>();
        public final List<String> hidden = new ArrayList<String>();
    }

    /** 标签字典：库里的 apps.tagset 指向 tagsets 表，7 千条组合一次载入，读行时直接展开。 */
    private final HashMap<Integer, String[]> tagsetCache = new HashMap<Integer, String[]>();

    private String[] tagsetOf(int id) {
        if (id <= 0) return null;
        String[] hit = tagsetCache.get(id);
        if (hit != null) return hit;
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT tags FROM tagsets WHERE id=?", new String[]{String.valueOf(id)});
            if (cur.moveToFirst()) {
                String t = cur.getString(0);
                hit = t == null ? new String[0] : t.split(",");
                tagsetCache.put(id, hit);
            }
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        return hit;
    }

    /** 启动时把整张标签字典灌进内存，避免分页时逐行查库。 */
    private void loadTagsets() {
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT id, tags FROM tagsets", null);
            while (cur.moveToNext()) {
                String t = cur.getString(1);
                tagsetCache.put(cur.getInt(0), t == null ? new String[0] : t.split(","));
            }
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
    }

    private static AppDb instance;

    /** 首启准备进度（0-100），-1 表示不需要准备；界面用它画一次性的解压进度。 */
    private static volatile int prepPct = -1;
    /** 首启解压/打开库失败的原因码；界面据此给出明确提示，而不是静默显示 0 条。 */
    private static volatile String prepError;

    /** 库是否已经就绪；未就绪时页面先画准备页，避免主线程被 70MB 解压卡住。 */
    public static boolean prepared() { return instance != null; }

    public static int prepPct() { return prepPct; }

    public static String prepError() { return prepError; }

    private final Context ctx;
    private final SQLiteDatabase db;
    private final Stats stats = new Stats();

    public static synchronized AppDb get(Context c) {
        if (instance == null) instance = new AppDb(c.getApplicationContext());
        return instance;
    }

    public static synchronized void reset() {
        if (instance != null) {
            try { instance.db.close(); } catch (Throwable ignored) {}
            instance = null;
        }
    }

    private AppDb(Context c) {
        ctx = c;
        int assetVer = 0;
        try { assetVer = Integer.parseInt(readText(c, "data/library/version.txt").trim()); } catch (Throwable ignored) {}
        /* 单元测试里每个用例都会重建 Application，如果还往私有目录拷 60MB 会直接把测试进程拖死；
           测试环境改成整个 JVM 共用一份临时库。 */
        boolean robo = "robolectric".equals(android.os.Build.FINGERPRINT);
        File f = robo
                ? new File(System.getProperty("java.io.tmpdir", "/tmp"), "fgh_apps_" + assetVer + ".db")
                : c.getDatabasePath("apps.db");
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        SharedPreferences sp = c.getSharedPreferences("fgh_db", Context.MODE_PRIVATE);
        boolean needCopy = !f.exists() || f.length() < 1024 || (!robo && sp.getInt("ver", -1) != assetVer);
        if (needCopy && assetVer > 0) {
            prepPct = 0;
            File tmp = new File(f.getPath() + ".tmp");
            try {
                unpackAsset(c, tmp);
                if (f.exists() && !f.delete()) { /* 覆盖失败时继续尝试直接打开新文件 */ }
                if (!tmp.renameTo(f)) {
                    unpackAsset(c, f);
                    tmp.delete();
                }
                sp.edit().putInt("ver", assetVer).apply();
            } catch (Throwable t) {
                prepError = t.getClass().getSimpleName();
                try { AppLog.add("DB", "unpack failed " + t.getClass().getSimpleName()); } catch (Throwable ignored) {}
            }
            prepPct = -1;
        }
        SQLiteDatabase opened;
        try {
            opened = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        } catch (Throwable t) {
            /* 极端情况（存储满、拷贝被打断）下不让整页崩掉：退回一个空库，
               同时记下原因，由首启页给出可见的提示，而不是让用户看到 0 条。 */
            prepError = t.getClass().getSimpleName();
            try { AppLog.add("DB", "open failed " + t.getClass().getSimpleName()); } catch (Throwable ignored) {}
            opened = SQLiteDatabase.create(null);
            try {
                opened.execSQL("CREATE TABLE IF NOT EXISTS apps(id INTEGER PRIMARY KEY, name TEXT, name_key TEXT,"
                        + " name_tw TEXT, name_en TEXT, pkg TEXT, version TEXT, code TEXT, size TEXT, category TEXT,"
                        + " cat_key TEXT, link TEXT, backup_link TEXT, backup_label TEXT, desc_zh TEXT, desc_tw TEXT,"
                        + " desc_en TEXT, icon TEXT, tags TEXT, platforms TEXT, reviewed INTEGER, rating_note TEXT,"
                        + " evidence TEXT, links_json TEXT, added_rank INTEGER, added_at TEXT, audit_vpn INTEGER)");
                opened.execSQL("CREATE TABLE IF NOT EXISTS stats(k TEXT PRIMARY KEY, v TEXT)");
                opened.execSQL("CREATE TABLE IF NOT EXISTS tag_count(tag TEXT PRIMARY KEY, n INTEGER)");
                opened.execSQL("CREATE TABLE IF NOT EXISTS cat_count(cat TEXT PRIMARY KEY, n INTEGER)");
            } catch (Throwable ignored) {}
        }
        db = opened;
        loadStats();
        loadTagsets();
    }

    /**
     * 把随包数据落到私有目录：优先读 core.db.xz（xz -9，比 deflate 再省 6MB+），
     * 解压过程按已写字节回报进度；没有 xz 资源时退回直接拷贝 core.db。
     */
    private static void unpackAsset(Context c, File out) throws Exception {
        InputStream raw = null;
        boolean packed = false;
        try {
            raw = c.getAssets().open("data/library/core.db.xz");
            packed = true;
        } catch (Throwable e) {
            raw = c.getAssets().open("data/library/core.db");
        }
        long expect = 0;
        if (packed) {
            try {
                expect = Long.parseLong(readText(c, "data/library/size.txt").trim());
            } catch (Throwable ignored) {}
        } else {
            expect = raw.available();
        }
        InputStream is = packed ? new org.tukaani.xz.XZInputStream(raw) : raw;
        FileOutputStream os = new FileOutputStream(out);
        byte[] buf = new byte[1 << 16];
        long done = 0;
        int lastPct = -1;
        try {
            int n;
            while ((n = is.read(buf)) > 0) {
                os.write(buf, 0, n);
                done += n;
                if (expect > 0) {
                    int pct = (int) (done * 100 / expect);
                    if (pct != lastPct && pct <= 100) { lastPct = pct; prepPct = pct; }
                }
            }
            os.flush();
        } finally {
            try { os.close(); } catch (Throwable ignored) {}
            try { is.close(); } catch (Throwable ignored) {}
        }
    }

    private static void copyAsset(Context c, String name, File out) throws Exception {
        InputStream is = c.getAssets().open(name);
        FileOutputStream os = new FileOutputStream(out);
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
        os.flush();
        os.close();
        is.close();
    }

    private static String readText(Context c, String name) throws Exception {
        InputStream is = c.getAssets().open(name);
        byte[] buf = new byte[256];
        int n = is.read(buf);
        is.close();
        return n <= 0 ? "" : new String(buf, 0, n, "UTF-8");
    }

    private void loadStats() {
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT k, v FROM stats", null);
            while (cur.moveToNext()) {
                String k = cur.getString(0);
                String v = cur.getString(1);
                if ("total".equals(k)) stats.total = parseInt(v);
                else if ("reviewed".equals(k)) stats.reviewed = parseInt(v);
                else if ("pending".equals(k)) stats.pending = parseInt(v);
                else if ("vpn".equals(k)) stats.vpn = parseInt(v);
                else if ("latest_batch".equals(k)) stats.latestBatch = v == null ? "" : v;
            }
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        cur = null;
        try {
            cur = db.rawQuery("SELECT tag, n FROM tag_count", null);
            while (cur.moveToNext()) stats.tags.put(cur.getString(0), cur.getInt(1));
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        cur = null;
        try {
            cur = db.rawQuery("SELECT cat, n FROM cat_count", null);
            while (cur.moveToNext()) stats.cats.put(cur.getString(0), cur.getInt(1));
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
    }

    private static int parseInt(String v) {
        try { return Integer.parseInt(v.trim()); } catch (Throwable t) { return 0; }
    }

    public Stats stats() { return stats; }

    public void close() {
        try { db.close(); } catch (Throwable ignored) {}
    }

    // ---------------- 查询 ----------------

    private static String like(String tag) {
        return "%," + tag + ",%";
    }

    /** 从「其他」里拆出来的三个题材型分类。 */
    private static final String[] THEME_TAGS = {"theme-anime", "theme-doujin", "theme-fanwork"};

    private static String themeOfCat(String cat) {
        if ("anime".equals(cat)) return "theme-anime";
        if ("doujin".equals(cat)) return "theme-doujin";
        if ("fanwork".equals(cat)) return "theme-fanwork";
        return null;
    }

    /**
     * 标签命中条件。tagsets.tags 是逗号串（首尾不带逗号），旧写法 "%,tag,%"
     * 会漏掉排在第一位和最后一位的标签，这里补上首尾逗号再比，命中才完整。
     * 前缀加 "!" 表示「不含这个标签」。
     */
    private static String themeClause(String spec, List<String> args) {
        boolean not = spec != null && spec.startsWith("!");
        String tag = not ? spec.substring(1) : spec;
        args.add(like(tag));
        return "tagset " + (not ? "NOT IN" : "IN")
                + " (SELECT id FROM tagsets WHERE (','||tags||',') LIKE ?)";
    }

    /** 按筛选条件拼 WHERE；参数按顺序写入 args。 */
    private String where(Filter f, List<String> args) {
        StringBuilder w = new StringBuilder("1=1");
        if ("reviewed".equals(f.audit)) w.append(" AND reviewed=1");
        else if ("pending".equals(f.audit)) w.append(" AND reviewed=0");
        else if ("vpn".equals(f.audit)) w.append(" AND audit_vpn=1");
        if (f.cat != null && !"all".equals(f.cat) && f.cat.length() > 0) {
            /* 二次元 / 同人 / 二创 是从「其他」里拆出来的题材型分类：
               cat_key 仍然是 game 之类，真正判据是 tagset 里的 theme-*，所以这里改走标签子查询。 */
            String theme = themeOfCat(f.cat);
            if (theme != null) {
                w.append(" AND ").append(themeClause(theme, args));
            } else if ("other".equals(f.cat) || "none".equals(f.cat)) {
                w.append(" AND cat_key=?");
                args.add(f.cat);
                for (String t : THEME_TAGS) w.append(" AND ").append(themeClause("!" + t, args));
            } else {
                w.append(" AND cat_key=?");
                args.add(f.cat);
            }
        }
        String[][] tagFilters = {
                {"platform", f.platform}, {"kind", f.kind}, {"rating", f.rating}
        };
        for (String[] pair : tagFilters) {
            String key = Pages.canonicalTag(pair[1]);
            if (key == null || key.length() == 0 || "all".equals(key)) continue;
            if ("nonfurry".equals(key)) {
                /* 其他题材 = 既不是 Furry，也没被拆进二次元 / 同人 / 二创 的那部分。 */
                w.append(" AND ").append(themeClause("!furry", args));
                for (String t : THEME_TAGS) w.append(" AND ").append(themeClause("!" + t, args));
                continue;
            }
            w.append(" AND ").append(themeClause(key, args));
        }
        for (String t : f.tags) {
            if (t != null && t.startsWith(CustomTags.PREFIX)) {
                /* 自建标签存在可写的小库里，这里把归属 id 拼成 IN (...)，分页与计数还是同一条 SQL。 */
                java.util.List<Long> ids = CustomTags.get(ctx).ids(t.substring(CustomTags.PREFIX.length()));
                if (ids.isEmpty()) { w.append(" AND 1=0"); continue; }
                w.append(" AND id IN (");
                for (int i = 0; i < ids.size(); i++) {
                    if (i > 0) w.append(',');
                    w.append(ids.get(i));
                }
                w.append(')');
                continue;
            }
            String key = Pages.canonicalTag(t);
            if (key == null || key.length() == 0) continue;
            w.append(" AND ").append(themeClause(key, args));
        }
        for (String t : f.hidden) {
            String key = Pages.canonicalTag(t);
            if (key == null || key.length() == 0) continue;
            w.append(" AND ").append(themeClause("!" + key, args));
        }
        /* “新增”= 最新入库：按自增主键倒序，后进库的条目天然排在最前。
           旧实现按 added_at=batch 过滤，可八万条新条目没有批次标记，反而只剩几条老记录。 */
        if ("new".equals(f.sort)) {
            w.append(" AND 1=1");
        }
        String q = f.q == null ? "" : f.q.trim().toLowerCase(Locale.ROOT);
        if (q.length() > 0) {
            /* FTS 表已从随包库移除：名称命中走 name_key 索引列，简介与标签各补一次 LIKE，
               这样“恋爱”“冒险”这类只在简介里出现的中文词仍然搜得到。 */
            w.append(" AND (name_key LIKE ? OR desc_zh LIKE ? OR tagset IN (SELECT id FROM tagsets WHERE tags LIKE ?))");
            String hit = "%" + q + "%";
            args.add(hit);
            args.add(hit);
            args.add(hit);
        }
        return w.toString();
    }

    /** 名称 + 简介 + 标签的全文检索；库没有 FTS 表时返回 null 让调用方走 LIKE。 */
    private List<DataStore.Software> searchFts(Filter f, int cap) {
        if (!ftsReady()) return null;
        String q = f.q == null ? "" : f.q.trim();
        String expr = ftsQuery(q);
        if (expr.length() == 0) return null;
        List<DataStore.Software> out = new ArrayList<DataStore.Software>();
        Cursor cur = null;
        try {
            List<String> args = new ArrayList<String>();
            args.add(expr);
            args.add(String.valueOf(cap));
            cur = db.rawQuery("SELECT " + COLUMNS + " FROM apps WHERE id IN "
                    + "(SELECT rowid FROM apps_fts WHERE apps_fts MATCH ?) LIMIT ?",
                    args.toArray(new String[0]));
            while (cur.moveToNext()) out.add(read(cur));
        } catch (Throwable t) {
            try { AppLog.add("DB", "fts failed " + t.getClass().getSimpleName()); } catch (Throwable ignored) {}
            return null;
        } finally { if (cur != null) cur.close(); }
        return out;
    }

    private String orderBy(Filter f) {
        if ("name".equals(f.sort)) return " ORDER BY name_key ASC";
        if ("random".equals(f.sort)) {
            return rndReady() ? " ORDER BY rnd ASC, id ASC"
                    : " ORDER BY (id*2654435761) % 1000003 ASC, id ASC";
        }
        if ("new".equals(f.sort)) return " ORDER BY id DESC";
        return " ORDER BY id ASC";
    }

    public int count(Filter f) {
        List<String> args = new ArrayList<String>();
        String w = where(f, args);
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT COUNT(*) FROM apps WHERE " + w, args.toArray(new String[0]));
            return cur.moveToFirst() ? cur.getInt(0) : 0;
        } catch (Throwable t) {
            return 0;
        } finally { if (cur != null) cur.close(); }
    }

    public List<DataStore.Software> page(Filter f, int offset, int limit) {
        List<DataStore.Software> out = new ArrayList<DataStore.Software>();
        List<String> args = new ArrayList<String>();
        String w = where(f, args);
        args.add(String.valueOf(limit));
        args.add(String.valueOf(Math.max(0, offset)));
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT " + COLUMNS + " FROM apps WHERE " + w + orderBy(f)
                    + " LIMIT ? OFFSET ?", args.toArray(new String[0]));
            while (cur.moveToNext()) out.add(read(cur));
        } catch (Throwable t) {
            try { AppLog.add("DB", "page failed " + t.getClass().getSimpleName()); } catch (Throwable ignored) {}
        } finally { if (cur != null) cur.close(); }
        return out;
    }

    /** 搜索候选：SQL 先粗筛，界面再用 SmartSearch 打分排序，保证相关度高的排前面。 */
    public List<DataStore.Software> searchCandidates(Filter f, int cap) {
        List<DataStore.Software> fast = searchFts(f, cap);
        if (fast != null) return fast;
        List<String> args = new ArrayList<String>();
        String w = where(f, args);
        args.add(String.valueOf(cap));
        List<DataStore.Software> out = new ArrayList<DataStore.Software>();
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT " + COLUMNS + " FROM apps WHERE " + w + " LIMIT ?",
                    args.toArray(new String[0]));
            while (cur.moveToNext()) out.add(read(cur));
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        return out;
    }

    public DataStore.Software byId(long id) {
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT " + COLUMNS + " FROM apps WHERE id=?",
                    new String[]{String.valueOf(id)});
            if (cur.moveToNext()) return read(cur);
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        return null;
    }

    /** 图标 BLOB 缓存：库里存 20×20 WebP，避免 6.8 万个小文件把 APK 的 zip 条目顶破 65535 上限。 */
    private final android.util.LruCache<Long, byte[]> iconBytes = new android.util.LruCache<Long, byte[]>(400);

    public byte[] iconData(long id) {
        byte[] b = iconBytes.get(id);
        if (b != null) return b;
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT data FROM icons WHERE id=?", new String[]{String.valueOf(id)});
            if (cur.moveToNext()) b = cur.getBlob(0);
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        if (b != null) iconBytes.put(id, b);
        return b;
    }

    public DataStore.Software byName(String name) {
        if (name == null || name.length() == 0) return null;
        Cursor cur = null;
        try {
            cur = db.rawQuery("SELECT " + COLUMNS + " FROM apps WHERE name=? LIMIT 1", new String[]{name});
            if (cur.moveToNext()) return read(cur);
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        return null;
    }

    /** 左栏全站搜索：只取前 N 条，不把全库拉进内存。 */
    public List<DataStore.Software> quick(String q, int limit) {
        Filter f = new Filter();
        f.q = q;
        List<DataStore.Software> list = searchCandidates(f, Math.max(limit * 6, 60));
        List<DataStore.Software> out = new ArrayList<DataStore.Software>();
        for (DataStore.Software s : list) {
            if (s.name != null && s.name.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) {
                out.add(s);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    /** 链接自检用：游标流式遍历，避免一次性建 8 万条对象。 */
    public interface RowVisitor { void visit(DataStore.Software s); }

    public void each(RowVisitor v) {
        each(v, null);
    }

    /** 带进度的全库遍历：每 500 条回调一次，链接体检那种长任务据此写"已加载 N / 总数"。 */
    public void each(RowVisitor v, Progress p) {
        Cursor cur = null;
        int n = 0;
        try {
            cur = db.rawQuery("SELECT " + COLUMNS + " FROM apps ORDER BY id ASC", null);
            final int total = cur.getCount();
            if (p != null) p.onProgress(0, total);
            while (cur.moveToNext()) {
                try { v.visit(read(cur)); } catch (Throwable ignored) {}
                n++;
                if (p != null && (n % 500) == 0) p.onProgress(n, total);
            }
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        if (p != null) p.onProgress(n, n);
    }

    /** 进度回调：done 已处理条数，total 本批总量。 */
    public interface Progress { void onProgress(int done, int total); }

    // ---------------- 行 -> 对象 ----------------

    private static final String COLUMNS =
            "id,name,name_key,name_tw,name_en,pkg,version,code,size,category,cat_key,link,backup_link,"
                    + "backup_label,desc_zh,desc_tw,desc_en,icon,tagset,platforms,reviewed,rating_note,"
                    + "evidence,links_json,added_rank,added_at";

    /** 库是随包数据，允许新旧两种结构：有 FTS / rnd 就用，没有就退回原查询。 */
    private int hasFts = -1;
    private int hasRnd = -1;

    private boolean ftsReady() {
        if (hasFts < 0) {
            Cursor c = null;
            try {
                c = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='apps_fts'", null);
                hasFts = c != null && c.moveToFirst() ? 1 : 0;
            } catch (Throwable t) {
                hasFts = 0;
            } finally { if (c != null) c.close(); }
        }
        return hasFts == 1;
    }

    private boolean rndReady() {
        if (hasRnd < 0) {
            Cursor c = null;
            try {
                c = db.rawQuery("SELECT rnd FROM apps LIMIT 0", null);
                hasRnd = 1;
            } catch (Throwable t) {
                hasRnd = 0;
            } finally { if (c != null) c.close(); }
        }
        return hasRnd == 1;
    }

    /** FTS5 查询串：去掉特殊符号，词尾补 *，多词默认 AND。 */
    private static String ftsQuery(String raw) {
        StringBuilder sb = new StringBuilder();
        for (String w : raw.toLowerCase(Locale.ROOT).split("[\\s]+")) {
            StringBuilder clean = new StringBuilder();
            for (int i = 0; i < w.length(); i++) {
                char ch = w.charAt(i);
                if (Character.isLetterOrDigit(ch) || ch > 0x2E80) clean.append(ch);
            }
            if (clean.length() == 0) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append('"').append(clean).append('"').append('*');
        }
        return sb.toString();
    }

    private DataStore.Software read(Cursor c) {
        DataStore.Software s = new DataStore.Software();
        s.id = c.getLong(0);
        String zh = str(c, 1);
        String tw = str(c, 3);
        String en = str(c, 4);
        int lang = LocaleHelper.langIndex(ctx);
        s.name = lang == 2 ? first(en, zh) : lang == 1 ? first(tw, zh) : zh;
        s.pkg = str(c, 5);
        s.version = str(c, 6);
        s.code = str(c, 7);
        s.size = str(c, 8);
        s.category = str(c, 9);
        s.link = str(c, 11);
        s.backupLink = str(c, 12);
        s.backupLabel = str(c, 13);
        String dzh = str(c, 14);
        String dtw = str(c, 15);
        String den = str(c, 16);
        s.desc = lang == 2 ? first(den, dzh) : lang == 1 ? first(dtw, dzh) : dzh;
        s.iconRes = str(c, 17);
        /* 标签已字典化：库里只存 tagset id，标签原文在 tagsets 表里，一次载入内存。 */
        int tsid = c.getInt(18);
        String[] raw = tagsetOf(tsid);
        if (raw != null) {
            for (String one : raw) if (one.length() > 0) s.tags.add(one);
        }
        if (s.tags.isEmpty()) s.tags.add("other");
        addCsv(s.platforms, str(c, 19));
        if (s.platforms.isEmpty()) s.platforms.add("other");
        s.reviewed = c.getInt(20) != 0;
        s.ratingNote = str(c, 21);
        addCsv(s.evidence, str(c, 22));
        String links = str(c, 23);
        if (links != null && links.length() > 0) {
            try {
                JSONArray arr = new JSONArray(links);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String url = o.optString("url", "");
                    if (url.length() == 0) continue;
                    DataStore.Link l = new DataStore.Link();
                    l.url = url;
                    l.label = o.optString("label", "");
                    s.links.add(l);
                }
            } catch (Throwable ignored) {}
        }
        /* 数据库里空字段以 NULL 存在；列表与详情都直接读这些字段，
           统一在这里补成空串，避免任何一处 .length() 撞上 null。 */
        if (s.name == null) s.name = "";
        if (s.desc == null) s.desc = "";
        if (s.category == null) s.category = "";
        if (s.pkg == null) s.pkg = "";
        if (s.version == null) s.version = "";
        if (s.size == null) s.size = "";
        if (s.iconRes == null) s.iconRes = "";
        if (s.ratingNote == null) s.ratingNote = "";
        if (s.link == null) s.link = "";
        if (s.backupLink == null) s.backupLink = "";
        if (s.backupLabel == null) s.backupLabel = "";
        if (s.links.isEmpty() && s.link != null && s.link.length() > 0) {
            DataStore.Link l = new DataStore.Link();
            l.url = s.link;
            l.label = "";
            s.links.add(l);
        }
        s.addedRank = c.getInt(24);
        s.addedAt = nz(c, 25);
        return s;
    }

    private static String str(Cursor c, int i) {
        if (c.isNull(i)) return null;
        String v = c.getString(i);
        return v == null || v.length() == 0 ? null : v;
    }

    private static String nz(Cursor c, int i) {
        String v = str(c, i);
        return v == null ? "" : v;
    }

    private static String first(String a, String b) {
        return a != null && a.length() > 0 ? a : b;
    }

    private static void addCsv(List<String> out, String csv) {
        if (csv == null || csv.length() == 0) return;
        String[] parts = csv.split(",");
        for (String p : parts) {
            String v = p.trim();
            if (v.length() > 0 && !out.contains(v)) out.add(v);
        }
    }
}
