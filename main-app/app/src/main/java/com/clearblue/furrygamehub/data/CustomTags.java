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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户自建标签。
 *
 * 随包的 apps.db 是只读的（8 万条打包进去，不允许运行时改），所以自建标签单独存在
 * 一个可写的小库里：tag_app(tag, app_id)。筛选时把该标签下的 id 集合拼进 SQL 的
 * id IN (...)，这样分页、计数、排序都还是走同一条查询，不需要在内存里二次过滤。
 */
public final class CustomTags extends SQLiteOpenHelper {

    public static final String PREFIX = "custom:";
    private static final String DB = "custom_tags.db";

    private static CustomTags instance;

    public static synchronized CustomTags get(Context c) {
        if (instance == null) instance = new CustomTags(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;

    private CustomTags(Context c) {
        super(c, DB, null, 1);
        ctx = c;
    }

    private android.content.SharedPreferences prefs() {
        return ctx.getSharedPreferences("fgh_custom_tags", Context.MODE_PRIVATE);
    }

    /** 新建一个空标签（还没往里面放条目时也要能在面板里看到）。 */
    public void create(String name) {
        if (name == null) return;
        String n = name.trim();
        if (n.length() == 0) return;
        String all = prefs().getString("names", "");
        for (String x : all.split("\n")) if (x.equals(n)) return;
        prefs().edit().putString("names", all.length() == 0 ? n : all + "\n" + n).apply();
    }

    /** 已声明过的标签名（含 0 条的）。 */
    public List<String> declared() {
        List<String> out = new ArrayList<String>();
        for (String x : prefs().getString("names", "").split("\n")) {
            String n = x.trim();
            if (n.length() > 0 && !out.contains(n)) out.add(n);
        }
        return out;
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS tag_app(tag TEXT NOT NULL, app_id INTEGER NOT NULL,"
                + " added_at INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(tag, app_id))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tag ON tag_app(tag)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) { }

    /** 标签名 -> 条目数，按创建时间先后排；标签页直接用它出计数。 */
    public List<String> tags() {
        LinkedHashMap<String, Integer> map = counts();
        return new ArrayList<String>(map.keySet());
    }

    public LinkedHashMap<String, Integer> counts() {
        LinkedHashMap<String, Integer> out = new LinkedHashMap<String, Integer>();
        for (String n : declared()) out.put(n, 0);
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(
                    "SELECT tag, COUNT(*) FROM tag_app GROUP BY tag ORDER BY MIN(added_at) ASC", null);
            while (c.moveToNext()) out.put(c.getString(0), c.getInt(1));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CustomTags"); } finally { if (c != null) c.close(); }
        return out;
    }

    public int count(String tag) {
        if (tag == null || tag.length() == 0) return 0;
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM tag_app WHERE tag=?",
                    new String[]{tag});
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Throwable ignored) {
            return 0;
        } finally { if (c != null) c.close(); }
    }

    /** 该标签下的条目 id；筛选时拼进 SQL。 */
    public List<Long> ids(String tag) {
        List<Long> out = new ArrayList<Long>();
        if (tag == null || tag.length() == 0) return out;
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT app_id FROM tag_app WHERE tag=?",
                    new String[]{tag});
            while (c.moveToNext()) out.add(c.getLong(0));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CustomTags"); } finally { if (c != null) c.close(); }
        return out;
    }

    public List<String> tagsOf(long appId) {
        List<String> out = new ArrayList<String>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT tag FROM tag_app WHERE app_id=? ORDER BY tag", new String[]{String.valueOf(appId)});
            while (c.moveToNext()) out.add(c.getString(0));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CustomTags"); } finally { if (c != null) c.close(); }
        return out;
    }

    public boolean has(String tag, long appId) {
        if (tag == null || tag.length() == 0) return false;
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT 1 FROM tag_app WHERE tag=? AND app_id=? LIMIT 1",
                    new String[]{tag, String.valueOf(appId)});
            return c.moveToFirst();
        } catch (Throwable ignored) {
            return false;
        } finally { if (c != null) c.close(); }
    }

    public void add(String tag, long appId) {
        if (tag == null || tag.trim().length() == 0 || appId <= 0) return;
        try {
            ContentValues v = new ContentValues();
            v.put("tag", tag.trim());
            v.put("app_id", appId);
            v.put("added_at", System.currentTimeMillis());
            getWritableDatabase().insertWithOnConflict("tag_app", null, v,
                    SQLiteDatabase.CONFLICT_IGNORE);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CustomTags"); }
    }

    public void remove(String tag, long appId) {
        try {
            getWritableDatabase().delete("tag_app", "tag=? AND app_id=?",
                    new String[]{tag, String.valueOf(appId)});
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CustomTags"); }
    }

    /** 删除整个标签（连同归属关系）。 */
    public void drop(String tag) {
        try {
            getWritableDatabase().delete("tag_app", "tag=?", new String[]{tag});
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CustomTags"); }
        StringBuilder b = new StringBuilder();
        for (String n : declared()) {
            if (n.equals(tag)) continue;
            if (b.length() > 0) b.append("\n");
            b.append(n);
        }
        prefs().edit().putString("names", b.toString()).apply();
    }

    /** 给状态面板用：全部自建标签与归属数。 */
    public Map<String, Integer> snapshot() { return counts(); }
}
