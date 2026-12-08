package com.clearblue.adskip;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 全部日志与统计都放在应用私有 SQLite 里，只在本插件界面展示，不导出成文件。
 * q 表按分钟聚合总查询数；hit 表只存被拦截的域名，用于排行、最近拦截和完整日志。
 */
public final class AdLogDB extends SQLiteOpenHelper {
    private static final String NAME = "adskip_logs.db";
    private static final int VERSION = 1;
    private static final Object LOCK = new Object();
    private static AdLogDB helper;
    private static final HashMap<Long, Integer> qPending = new HashMap<>();
    private static final ArrayList<Hit> hitPending = new ArrayList<>();
    private static long lastFlush;

    private AdLogDB(Context c) { super(c.getApplicationContext(), NAME, null, VERSION); }

    public static AdLogDB get(Context c) {
        if (helper == null) helper = new AdLogDB(c);
        return helper;
    }

    public static void record(Context c, String domain, String pkg, String label, boolean blocked) {
        synchronized (LOCK) {
            long minute = System.currentTimeMillis() / 60000L;
            Integer n = qPending.get(minute);
            qPending.put(minute, n == null ? 1 : n + 1);
            if (blocked) {
                hitPending.add(new Hit(System.currentTimeMillis(), domain, pkg, label));
            }
            if (System.currentTimeMillis() - lastFlush > 2000 || hitPending.size() >= 40) flush(c);
        }
    }

    public static void flush(Context c) {
        synchronized (LOCK) {
            lastFlush = System.currentTimeMillis();
            if (qPending.isEmpty() && hitPending.isEmpty()) return;
            try {
                SQLiteDatabase db = get(c).getWritableDatabase();
                db.beginTransaction();
                for (Map.Entry<Long, Integer> e : qPending.entrySet()) {
                    db.execSQL("INSERT OR IGNORE INTO q(minute,n) VALUES(?,0)", new Object[]{e.getKey()});
                    db.execSQL("UPDATE q SET n=n+? WHERE minute=?", new Object[]{e.getValue(), e.getKey()});
                }
                for (Hit h : hitPending) {
                    ContentValues v = new ContentValues();
                    v.put("ts", h.ts); v.put("domain", h.domain); v.put("pkg", h.pkg); v.put("label", h.label);
                    db.insert("hit", null, v);
                }
                db.setTransactionSuccessful();
                db.endTransaction();
            } catch (Throwable ignored) {
            } finally {
                qPending.clear();
                hitPending.clear();
            }
        }
    }

    public static void event(Context c, String type, String msg, String pkg) {
        try {
            ContentValues v = new ContentValues();
            v.put("ts", System.currentTimeMillis()); v.put("type", type);
            v.put("msg", msg); v.put("pkg", pkg == null ? "" : pkg);
            get(c).getWritableDatabase().insert("event", null, v);
        } catch (Throwable ignored) {}
    }

    public static long startSession(Context c) {
        flush(c);
        try {
            ContentValues v = new ContentValues();
            long now = System.currentTimeMillis();
            v.put("start", now); v.put("end", 0L);
            long id = get(c).getWritableDatabase().insert("session", null, v);
            Prefs.setSession(c, id, now);
            event(c, "VPN", "开始本次运行", "");
            return id;
        } catch (Throwable t) { return -1; }
    }

    public static void endSession(Context c) {
        flush(c);
        long id = Prefs.sessionId(c); long start = Prefs.sessionStart(c);
        if (id > 0) {
            try {
                get(c).getWritableDatabase().execSQL(
                        "UPDATE session SET end=? WHERE id=? AND end=0",
                        new Object[]{System.currentTimeMillis(), id});
            } catch (Throwable ignored) {}
        }
        Prefs.clearSession(c);
        event(c, "VPN", "本次运行结束", "");
    }

    public static Stats stats(Context c, long from, long to) {
        flush(c);
        Stats s = new Stats();
        s.from = from; s.to = to;
        try {
            SQLiteDatabase db = get(c).getReadableDatabase();
            s.queries = scalar(db, "SELECT COALESCE(SUM(n),0) FROM q WHERE minute>=? AND minute<=?",
                    new String[]{String.valueOf(from / 60000L), String.valueOf(to / 60000L)});
            s.blocked = scalar(db, "SELECT COUNT(*) FROM hit WHERE ts>=? AND ts<?",
                    new String[]{String.valueOf(from), String.valueOf(to)});
            s.threats = scalar(db, "SELECT COUNT(DISTINCT domain) FROM hit WHERE ts>=? AND ts<?",
                    new String[]{String.valueOf(from), String.valueOf(to)});
            s.rate = s.queries <= 0 ? 0f : (s.blocked * 100f / s.queries);
            s.savedBytes = s.blocked * 45000L; // 估算：每次拦截约 45KB 素材/请求
        } catch (Throwable ignored) {}
        long sessionStart = Prefs.sessionStart(c);
        s.sessionMs = Prefs.vpnRunning(c) && sessionStart > 0
                ? Math.max(0, System.currentTimeMillis() - sessionStart) : 0;
        s.totalMs = totalRuntime(c);
        return s;
    }

    public static long totalRuntime(Context c) {
        long total = 0;
        try {
            Cursor cur = get(c).getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(end-start),0) FROM session WHERE end>start", null);
            if (cur.moveToFirst()) total = cur.getLong(0);
            cur.close();
        } catch (Throwable ignored) {}
        long sessionStart = Prefs.sessionStart(c);
        if (Prefs.vpnRunning(c) && sessionStart > 0) total += Math.max(0, System.currentTimeMillis() - sessionStart);
        return total;
    }

    public static List<LogEntry> top(Context c, long from, long to, int limit) {
        flush(c);
        List<LogEntry> out = new ArrayList<>();
        try {
            Cursor cur = get(c).getReadableDatabase().rawQuery(
                    "SELECT domain,COUNT(*) c,MAX(pkg),MAX(label) FROM hit WHERE ts>=? AND ts<? "
                            + "GROUP BY domain ORDER BY c DESC LIMIT " + limit,
                    new String[]{String.valueOf(from), String.valueOf(to)});
            while (cur.moveToNext()) {
                out.add(new LogEntry(0, cur.getString(0), cur.getInt(1), cur.getString(2), cur.getString(3)));
            }
            cur.close();
        } catch (Throwable ignored) {}
        return out;
    }

    public static List<LogEntry> recent(Context c, long from, long to, int limit) {
        flush(c);
        List<LogEntry> out = new ArrayList<>();
        try {
            Cursor cur = get(c).getReadableDatabase().rawQuery(
                    "SELECT ts,domain,pkg,label FROM hit WHERE ts>=? AND ts<? ORDER BY ts DESC LIMIT " + limit,
                    new String[]{String.valueOf(from), String.valueOf(to)});
            while (cur.moveToNext()) out.add(new LogEntry(cur.getLong(0), cur.getString(1), 1,
                    cur.getString(2), cur.getString(3)));
            cur.close();
        } catch (Throwable ignored) {}
        return out;
    }

    /** 按时间等分聚合拦截次数，供概览折线图使用。 */
    public static int[] hitSeries(Context c, long from, long to, int buckets) {
        int n = Math.max(2, buckets);
        int[] out = new int[n];
        if (to <= from) return out;
        flush(c);
        long span = (to - from) / n;
        try {
            Cursor cur = get(c).getReadableDatabase().rawQuery(
                    "SELECT ts FROM hit WHERE ts>=? AND ts<?", new String[]{String.valueOf(from), String.valueOf(to)});
            while (cur.moveToNext()) {
                int idx = (int) ((cur.getLong(0) - from) / Math.max(1L, span));
                if (idx >= 0 && idx < n) out[idx]++;
            }
            cur.close();
        } catch (Throwable ignored) {}
        return out;
    }

    public static List<String> events(Context c, int limit) {
        List<String> out = new ArrayList<>();
        try {
            Cursor cur = get(c).getReadableDatabase().rawQuery(
                    "SELECT ts,type,msg,pkg FROM event ORDER BY ts DESC LIMIT " + limit, null);
            while (cur.moveToNext()) {
                String t = new java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.CHINA)
                        .format(new java.util.Date(cur.getLong(0)));
                out.add(t + "  " + cur.getString(1) + "  " + cur.getString(2)
                        + (cur.getString(3) == null || cur.getString(3).length() == 0 ? "" : " · " + cur.getString(3)));
            }
            cur.close();
        } catch (Throwable ignored) {}
        return out;
    }

    public static void cleanup(Context c) {
        try {
            long cutoff = System.currentTimeMillis() - 31L * 24 * 3600 * 1000;
            get(c).getWritableDatabase().delete("hit", "ts<?", new String[]{String.valueOf(cutoff)});
            get(c).getWritableDatabase().delete("event", "ts<?", new String[]{String.valueOf(cutoff)});
            get(c).getWritableDatabase().delete("q", "minute<?", new String[]{String.valueOf(cutoff / 60000L)});
        } catch (Throwable ignored) {}
    }

    public static void clearLogs(Context c) {
        try {
            get(c).getWritableDatabase().delete("hit", null, null);
            get(c).getWritableDatabase().delete("event", null, null);
            get(c).getWritableDatabase().delete("q", null, null);
            get(c).getWritableDatabase().delete("session", null, null);
        } catch (Throwable ignored) {}
        Prefs.clearSession(c);
        synchronized (LOCK) { qPending.clear(); hitPending.clear(); }
    }

    private static long scalar(SQLiteDatabase db, String sql, String[] args) {
        Cursor cur = null;
        try {
            cur = db.rawQuery(sql, args);
            return cur.moveToFirst() ? cur.getLong(0) : 0;
        } catch (Throwable t) { return 0; }
        finally { if (cur != null) cur.close(); }
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE q(minute INTEGER PRIMARY KEY, n INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE hit(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, domain TEXT, pkg TEXT, label TEXT)");
        db.execSQL("CREATE INDEX hit_ts ON hit(ts)");
        db.execSQL("CREATE INDEX hit_domain ON hit(domain)");
        db.execSQL("CREATE TABLE event(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, type TEXT, msg TEXT, pkg TEXT)");
        db.execSQL("CREATE TABLE session(id INTEGER PRIMARY KEY AUTOINCREMENT, start INTEGER, end INTEGER)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {}

    public static final class Hit {
        public final long ts; public final String domain, pkg, label;
        public Hit(long ts, String domain, String pkg, String label) {
            this.ts = ts; this.domain = domain; this.pkg = pkg; this.label = label;
        }
    }

    public static final class LogEntry {
        public final long ts; public final String domain, pkg, label; public final int count;
        public LogEntry(long ts, String domain, int count, String pkg, String label) {
            this.ts = ts; this.domain = domain; this.count = count; this.pkg = pkg; this.label = label;
        }
    }

    public static final class Stats {
        public long from, to, queries, blocked, threats, savedBytes, sessionMs, totalMs;
        public float rate;
    }
}
