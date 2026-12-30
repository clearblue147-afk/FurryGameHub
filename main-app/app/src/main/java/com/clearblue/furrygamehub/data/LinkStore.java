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

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 链接结果库。四万条结果如果继续塞 SharedPreferences 的单个 JSON，读写都会整包解析；
 * 这里用 SQLite 分页查询、按状态建索引，检测时逐条写入。
 */
public final class LinkStore extends SQLiteOpenHelper {
    private static final String DB = "link_health.db";
    private static final int VERSION = 3;
    /** 历史轮次上限：超过后只保留最近 10 轮，避免每一轮四万多条无限堆积。 */
    public static final int MAX_ARCHIVE_ROUNDS = 10;
    private static final String SESSION_PREFS = "link_session_state";
    private static volatile LinkStore instance;
    private final Context app;

    private LinkStore(Context c) {
        super(c.getApplicationContext(), DB, null, VERSION);
        app = c.getApplicationContext();
    }

    public static LinkStore get(Context c) {
        if (instance == null) {
            synchronized (LinkStore.class) {
                if (instance == null) instance = new LinkStore(c);
            }
        }
        return instance;
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        // 检测线程写、页面线程读同时发生；WAL 不阻塞读，页面不会因为一批结果写入而卡住。
        try { db.enableWriteAheadLogging(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE links(" +
                "url TEXT PRIMARY KEY," +
                "host TEXT," +
                "status TEXT," +
                "code INTEGER," +
                "checked_at INTEGER," +
                "message TEXT," +
                "retries INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_links_status ON links(status)");
        db.execSQL("CREATE INDEX idx_links_host ON links(host)");
        db.execSQL("CREATE INDEX idx_links_time ON links(checked_at)");
        createArchive(db);
        createTargets(db);
        createRoundMeta(db);
    }

    private void createArchive(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS links_archive(" +
                "round_id INTEGER," +
                "archived_at INTEGER," +
                "url TEXT," +
                "host TEXT," +
                "status TEXT," +
                "code INTEGER," +
                "checked_at INTEGER," +
                "message TEXT," +
                "retries INTEGER DEFAULT 0," +
                "title TEXT," +
                "section TEXT," +
                "page TEXT," +
                "PRIMARY KEY(round_id, url))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_archive_round ON links_archive(round_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_archive_time ON links_archive(archived_at)");
    }

    /** 链接对应的名称/分类/页面单独存，检测结果 REPLACE 时不会把展示信息一起覆盖。 */
    private void createTargets(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS link_targets(" +
                "url TEXT PRIMARY KEY," +
                "title TEXT," +
                "section TEXT," +
                "page TEXT)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_targets_page ON link_targets(page)");
    }

    private void createRoundMeta(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS link_round_meta(" +
                "round_id INTEGER PRIMARY KEY," +
                "archived_at INTEGER," +
                "complete INTEGER DEFAULT 0)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 不能在这里删 links：升级时旧结果正是用户要保留的历史。
        if (oldVersion < 2) createArchive(db);
        if (oldVersion < 3) {
            createArchive(db);
            createTargets(db);
            createRoundMeta(db);
            addColumn(db, "links_archive", "title", "TEXT");
            addColumn(db, "links_archive", "section", "TEXT");
            addColumn(db, "links_archive", "page", "TEXT");
            // v2 没有完整标记；升级时把已有轮次视为旧版完整记录，
            // 不能因为新加了状态字段就把用户以前的结果全标成未完成。
            try {
                db.execSQL("INSERT OR IGNORE INTO link_round_meta(round_id,archived_at,complete) " +
                        "SELECT round_id,MIN(archived_at),1 FROM links_archive GROUP BY round_id");
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        }
    }

    private void addColumn(SQLiteDatabase db, String table, String column, String type) {
        Cursor c = null;
        try {
            c = db.rawQuery("PRAGMA table_info(" + table + ")", null);
            while (c.moveToNext()) {
                if (column.equalsIgnoreCase(c.getString(c.getColumnIndexOrThrow("name")))) return;
            }
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); } finally { if (c != null) c.close(); }
    }

    /** 上一轮是否完整跑完。进程被杀时这个标记仍为 false，下一次归档会标成未完成。 */
    public boolean lastSessionComplete() {
        return app.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                .getBoolean("complete", true);
    }

    public void beginSession(int total, String mode) {
        app.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("complete", false)
                .putInt("total", Math.max(0, total))
                .putString("mode", mode == null ? "" : mode)
                .putLong("started_at", System.currentTimeMillis())
                .apply();
    }

    public void finishSession(int done) {
        app.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("complete", true)
                .putInt("done", Math.max(0, done))
                .putLong("finished_at", System.currentTimeMillis())
                .apply();
    }

    /** 新一轮检测开始前，把上一轮有结果的链接存进独立归档表，然后清空当前表。 */
    public long archiveAndReset(boolean complete) {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            Cursor c = db.rawQuery("SELECT COUNT(*) FROM links WHERE checked_at>0 AND status<>'unknown'", null);
            int checked = 0;
            try {
                if (c.moveToFirst()) checked = c.getInt(0);
            } finally {
                c.close();
            }
            if (checked == 0) {
                db.setTransactionSuccessful();
                return 0;
            }
            long round = 0;
            Cursor rc = db.rawQuery("SELECT IFNULL(MAX(round_id),0)+1 FROM links_archive", null);
            try {
                if (rc.moveToFirst()) round = rc.getLong(0);
            } finally {
                rc.close();
            }
            if (round <= 0) round = now;
            db.execSQL("INSERT INTO links_archive(round_id,archived_at,url,host,status,code,checked_at,message,retries,title,section,page) " +
                    "SELECT ?,?,l.url,l.host,l.status,l.code,l.checked_at,l.message,l.retries," +
                    "COALESCE(t.title,''),COALESCE(t.section,''),COALESCE(t.page,'') " +
                    "FROM links l LEFT JOIN link_targets t ON t.url=l.url " +
                    "WHERE l.checked_at>0 AND l.status<>'unknown'", new Object[]{round, now});
            db.execSQL("INSERT OR REPLACE INTO link_round_meta(round_id,archived_at,complete) VALUES(?,?,?)",
                    new Object[]{round, now, complete ? 1 : 0});
            db.execSQL("UPDATE links SET status='unknown',code=0,checked_at=0,message='',retries=0");
            pruneArchive(db);
            db.setTransactionSuccessful();
            return round;
        } catch (Throwable e) {
            return 0;
        } finally {
            try { db.endTransaction(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        }
    }

    private void pruneArchive(SQLiteDatabase db) {
        db.execSQL("DELETE FROM links_archive WHERE round_id NOT IN (" +
                "SELECT round_id FROM links_archive GROUP BY round_id ORDER BY round_id DESC LIMIT "
                + MAX_ARCHIVE_ROUNDS + ")");
        db.execSQL("DELETE FROM link_round_meta WHERE round_id NOT IN (" +
                "SELECT round_id FROM links_archive GROUP BY round_id)");
    }

    public static final class Round {
        public long id;
        public long archivedAt;
        public int checked;
        public int dead;
        /** false 表示上一轮没有跑完，例如检测中被系统回收。 */
        public boolean complete;
    }

    public List<Round> archiveRounds() {
        List<Round> out = new ArrayList<Round>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(
                    "SELECT a.round_id,a.archived_at,COUNT(*),SUM(CASE WHEN a.status='dead' THEN 1 ELSE 0 END)," +
                            "COALESCE(MAX(m.complete),0) " +
                            "FROM links_archive a LEFT JOIN link_round_meta m ON m.round_id=a.round_id " +
                            "GROUP BY a.round_id ORDER BY a.round_id DESC LIMIT " + MAX_ARCHIVE_ROUNDS, null);
            while (c.moveToNext()) {
                Round r = new Round();
                r.id = c.getLong(0);
                r.archivedAt = c.getLong(1);
                r.checked = c.getInt(2);
                r.dead = c.getInt(3);
                r.complete = c.getInt(4) != 0;
                out.add(r);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return out;
    }


    /** 两轮完整检测的结果差异，只用于页面摘要；明细最多保留 60 条，避免大列表全塞进内存。 */
    public static final class RoundDiff {
        public long olderRound;
        public long newerRound;
        public int olderChecked;
        public int newerChecked;
        public int newDead;
        public int recovered;
        public int newIssue;
        public final List<LinkHealth.Result> deadRows = new ArrayList<LinkHealth.Result>();
        public final List<LinkHealth.Result> recoveredRows = new ArrayList<LinkHealth.Result>();
        public final List<LinkHealth.Result> issueRows = new ArrayList<LinkHealth.Result>();
    }

    /**
     * 对比最近两轮归档。只有“上一轮正常、这一轮确认失效”才算新失效；
     * 超时、被挡、验证码、限流都单独计入“新增异常”，不会混进失效。
     */
    public RoundDiff diffLatestTwo() {
        List<Round> rounds = archiveRounds();
        if (rounds.size() < 2) return null;
        Round newer = rounds.get(0);
        Round older = rounds.get(1);
        if (newer.checked <= 0 || older.checked <= 0) return null;
        final Map<String, String> oldStatus = new HashMap<String, String>();
        forEachArchive(older.id, new RowSink() {
            @Override public void row(LinkHealth.Result r) {
                if (r != null && r.url != null && !LinkHealth.UNKNOWN.equals(r.status))
                    oldStatus.put(r.url, r.status);
            }
        });
        if (oldStatus.isEmpty()) return null;
        final RoundDiff d = new RoundDiff();
        d.olderRound = older.id;
        d.newerRound = newer.id;
        d.olderChecked = older.checked;
        d.newerChecked = newer.checked;
        forEachArchive(newer.id, new RowSink() {
            @Override public void row(LinkHealth.Result r) {
                if (r == null || r.url == null || LinkHealth.UNKNOWN.equals(r.status)) return;
                String before = oldStatus.get(r.url);
                if (LinkHealth.DEAD.equals(r.status) && !LinkHealth.DEAD.equals(before)) {
                    d.newDead++;
                    if (d.deadRows.size() < 60) d.deadRows.add(r);
                }
                if (LinkHealth.DEAD.equals(before) && !LinkHealth.DEAD.equals(r.status)) {
                    d.recovered++;
                    if (d.recoveredRows.size() < 60) d.recoveredRows.add(r);
                }
                if (LinkHealth.isIssue(r.status) && (before == null || LinkHealth.OK.equals(before)
                       )) {
                    // 上一轮正常、这一轮出现任何异常（含超时/被挡）都算新增异常。
                    if (!LinkHealth.DEAD.equals(r.status)) {
                        d.newIssue++;
                        if (d.issueRows.size() < 60) d.issueRows.add(r);
                    }
                }
            }
        });
        return d;
    }

    public void forEachArchive(long round, RowSink sink) {
        if (sink == null) return;
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT * FROM links_archive WHERE round_id=? " +
                    "ORDER BY checked_at DESC", new String[]{String.valueOf(round)});
            while (c.moveToNext()) sink.row(read(c));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
    }

    public void clearArchive() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("links_archive", null, null);
            db.delete("link_round_meta", null, null);
            db.setTransactionSuccessful();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); } finally {
            try { db.endTransaction(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        }
    }

    public void put(LinkHealth.Result r) {
        if (r == null || r.url == null || r.url.length() == 0) return;
        try {
            ContentValues v = values(r);
            getWritableDatabase().insertWithOnConflict("links", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
    }

    public void putAll(List<LinkHealth.Result> list) {
        if (list == null || list.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (LinkHealth.Result r : list) {
                if (r != null && r.url != null && r.url.length() > 0)
                    db.insertWithOnConflict("links", null, values(r), SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); } finally {
            try { db.endTransaction(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        }
    }

    private ContentValues values(LinkHealth.Result r) {
        ContentValues v = new ContentValues();
        v.put("url", r.url);
        v.put("host", hostOf(r.url));
        v.put("status", r.status == null ? LinkHealth.UNKNOWN : r.status);
        v.put("code", r.code);
        v.put("checked_at", r.checkedAt);
        v.put("message", r.message == null ? "" : r.message);
        v.put("retries", r.retries);
        return v;
    }

    public LinkHealth.Result get(String url) {
        Cursor c = null;
        try {
            c = getReadableDatabase().query("links", null, "url=?", new String[]{url}, null, null, null);
            if (c.moveToFirst()) return read(c);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return null;
    }

    public int count(String filter) {
        Cursor c = null;
        try {
            String where = where(filter);
            c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM links" + where, null);
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return 0;
    }



    /** 一次拿到各状态数量，页面刷新时不用为每个分类单独扫一遍。 */
    public java.util.Map<String, Integer> counts() {
        java.util.Map<String, Integer> out = new java.util.HashMap<String, Integer>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT status, COUNT(*) FROM links GROUP BY status", null);
            while (c.moveToNext()) out.put(c.getString(0), c.getInt(1));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return out;
    }

    public List<LinkHealth.Result> page(String filter, int offset, int limit) {
        List<LinkHealth.Result> out = new ArrayList<LinkHealth.Result>();
        Cursor c = null;
        try {
            String where = where(filter);
            String order = " ORDER BY CASE status" +
                    " WHEN '" + LinkHealth.DEAD + "' THEN 0" +
                    " WHEN '" + LinkHealth.SUSPECT + "' THEN 1" +
                    " WHEN '" + LinkHealth.BLOCKED + "' THEN 2" +
                    " WHEN '" + LinkHealth.CAPTCHA + "' THEN 3" +
                    " WHEN '" + LinkHealth.RATE + "' THEN 4" +
                    " WHEN '" + LinkHealth.TIMEOUT + "' THEN 5" +
                    " WHEN '" + LinkHealth.CONNECT + "' THEN 6" +
                    " WHEN '" + LinkHealth.DNS + "' THEN 7" +
                    " WHEN '" + LinkHealth.TLS + "' THEN 8" +
                    " WHEN '" + LinkHealth.SERVER + "' THEN 9" +
                    " WHEN '" + LinkHealth.INVALID + "' THEN 10" +
                    " ELSE 11 END, checked_at DESC";
            c = getReadableDatabase().rawQuery("SELECT * FROM links" + where + order +
                    " LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset), null);
            while (c.moveToNext()) out.add(read(c));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return out;
    }


    /** 按域名聚合的修复视图数据：同一个站点的失效集中处理，不用逐个翻四万条。 */
    public static final class HostStat {
        public String host;
        public int total;
        public int dead;
        public int issue;
    }

    public List<HostStat> hostStats(int limit) {
        List<HostStat> out = new ArrayList<HostStat>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(
                    "SELECT host,COUNT(*),SUM(CASE WHEN status='dead' THEN 1 ELSE 0 END)," +
                            "SUM(CASE WHEN status NOT IN ('ok','unknown','dead') THEN 1 ELSE 0 END) " +
                            "FROM links WHERE host<>'' GROUP BY host " +
                            "ORDER BY 3 DESC,4 DESC,2 DESC LIMIT " + Math.max(1, limit), null);
            while (c.moveToNext()) {
                HostStat h = new HostStat();
                h.host = c.getString(0);
                h.total = c.getInt(1);
                h.dead = c.getInt(2);
                h.issue = c.getInt(3);
                out.add(h);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return out;
    }

    public interface RowSink { void row(LinkHealth.Result r); }

    /** 导出时流式读取，避免一次把四万条结果全塞进内存。 */
    public void forEach(RowSink sink) {
        if (sink == null) return;
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT * FROM links ORDER BY checked_at DESC", null);
            while (c.moveToNext()) sink.row(read(c));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
    }

    public java.util.Map<String, LinkHealth.Result> all() {
        java.util.Map<String, LinkHealth.Result> out = new java.util.HashMap<String, LinkHealth.Result>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT * FROM links", null);
            while (c.moveToNext()) {
                LinkHealth.Result r = read(c);
                out.put(r.url, r);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
        return out;
    }





    /**
     * 给每个真实链接补一条“未检测”记录，已有检测结果不会被覆盖。
     * 这样页面能直接显示软件里的全部链接，而不只是已经查过的那些。
     */
    /** 写入链接清单；给了回调就每两千条报一次，界面才有真实进度。 */
    public void ensureTargets(List<LinkHealth.Target> targets, LinkHealth.LoadProgress lp) {
        if (targets == null || targets.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int total = targets.size();
            int doneCount = 0;
            for (LinkHealth.Target t : targets) {
                if (t == null || t.url == null || t.url.length() == 0) continue;
                ContentValues tv = new ContentValues();
                tv.put("url", t.url);
                tv.put("title", t.title == null ? "" : t.title);
                tv.put("section", t.section == null ? "" : t.section);
                tv.put("page", t.page == null ? "" : t.page);
                db.insertWithOnConflict("link_targets", null, tv, SQLiteDatabase.CONFLICT_REPLACE);
                ContentValues v = new ContentValues();
                v.put("url", t.url);
                v.put("host", hostOf(t.url));
                v.put("status", LinkHealth.UNKNOWN);
                v.put("code", 0);
                v.put("checked_at", 0L);
                v.put("message", "");
                v.put("retries", 0);
                db.insertWithOnConflict("links", null, v, SQLiteDatabase.CONFLICT_IGNORE);
                if (lp != null && (++doneCount % 2000) == 0) lp.onProgress(doneCount, total);
            }
            db.setTransactionSuccessful();
            if (lp != null) lp.onProgress(total, total);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); } finally {
            try { db.endTransaction(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        }
    }

    public void ensureTargets(List<LinkHealth.Target> targets) {
        ensureTargets(targets, null);
    }

    /** 当前条目集合变了才调用；删掉已经不存在的历史结果，计数才不会对不上。 */
    public void prune(Set<String> current) {
        if (current == null || current.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT url FROM links", null);
            List<String> del = new ArrayList<String>();
            while (c.moveToNext()) {
                String u = c.getString(0);
                if (!current.contains(u)) del.add(u);
            }
            if (!del.isEmpty()) {
                db.beginTransaction();
                try {
                    for (String u : del) {
                        db.delete("links", "url=?", new String[]{u});
                        db.delete("link_targets", "url=?", new String[]{u});
                    }
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
        finally { if (c != null) c.close(); }
    }

    public void clear() {
        try { getWritableDatabase().delete("links", null, null); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkStore"); }
    }

    private String where(String filter) {
        if (filter == null || filter.length() == 0 || "all".equals(filter)) return "";
        return " WHERE status='" + filter.replace("'", "") + "'";
    }

    private LinkHealth.Result read(Cursor c) {
        LinkHealth.Result r = new LinkHealth.Result();
        r.url = c.getString(c.getColumnIndexOrThrow("url"));
        r.status = c.getString(c.getColumnIndexOrThrow("status"));
        r.code = c.getInt(c.getColumnIndexOrThrow("code"));
        r.checkedAt = c.getLong(c.getColumnIndexOrThrow("checked_at"));
        r.message = c.getString(c.getColumnIndexOrThrow("message"));
        r.retries = c.getInt(c.getColumnIndexOrThrow("retries"));
        r.title = column(c, "title");
        r.section = column(c, "section");
        r.page = column(c, "page");
        return r;
    }

    private static String column(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        return i < 0 ? "" : (c.getString(i) == null ? "" : c.getString(i));
    }

    private static String hostOf(String url) {
        try {
            return new java.net.URL(url).getHost();
        } catch (Throwable e) { return ""; }
    }
}
