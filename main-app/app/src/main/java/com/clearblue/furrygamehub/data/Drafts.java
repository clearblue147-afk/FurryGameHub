package com.clearblue.furrygamehub.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * 离线草稿队列：上传没成功的那份名片按账号排队存在手机上。
 *
 * 以前只存一份，改两下就把前一份盖掉；现在按账号保留，同一账号只留最新那份
 * （内容是全量快照，旧的本来就没意义），最多五份，按时间从旧到新补发，
 * 最后落地的自然是最新那版。
 */
public final class Drafts {

    private Drafts() { }

    /** 队列里的一格：谁的、什么时候存的、那份 JSON。 */
    public static final class Item {
        public final String id;
        public final long at;
        public final String payload;

        Item(String id, long at, String payload) {
            this.id = id;
            this.at = at;
            this.payload = payload;
        }
    }

    public static final int MAX = 5;

    private static File file(Context c) {
        return new File(c.getFilesDir(), "cloud_drafts.json");
    }

    private static JSONArray read(Context c) {
        try {
            File f = file(c);
            if (!f.isFile() || f.length() == 0) return new JSONArray();
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = in.read(buf);
            in.close();
            if (n <= 0) return new JSONArray();
            return new JSONArray(new String(buf, 0, n, "UTF-8"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    private static void write(Context c, JSONArray arr) {
        try {
            FileOutputStream out = new FileOutputStream(file(c));
            out.write(arr.toString().getBytes("UTF-8"));
            out.flush();
            out.close();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Drafts"); }
    }

    /** 存一份草稿：同账号的旧草稿直接换掉，超过五份丢最旧的。 */
    public static void enqueue(Context c, String id, String payload) {
        if (payload == null || payload.length() == 0) return;
        JSONArray arr = read(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (id != null && id.equals(o.optString("id"))) continue;
            out.put(o);
        }
        try {
            JSONObject one = new JSONObject();
            one.put("id", id == null ? "" : id);
            one.put("at", System.currentTimeMillis());
            one.put("p", payload);
            out.put(one);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Drafts"); }
        while (out.length() > MAX) out.remove(0);
        write(c, out);
    }

    public static int size(Context c) {
        return read(c).length();
    }

    /** 取最旧的那份（先补旧的，最后落地的是最新一版）。 */
    public static Item peek(Context c) {
        JSONArray arr = read(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String p = o.optString("p", "");
            if (p.length() == 0) continue;
            return new Item(o.optString("id", ""), o.optLong("at", 0L), p);
        }
        return null;
    }

    /** 补发成功后按「账号 + 时间」删掉那一格，期间又存了新草稿也不会误删。 */
    public static void remove(Context c, String id, long at) {
        JSONArray arr = read(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (o.optLong("at", -1L) == at && id.equals(o.optString("id", ""))) continue;
            out.put(o);
        }
        write(c, out);
    }

    public static void clear(Context c) {
        try {
            File f = file(c);
            if (f.isFile()) f.delete();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Drafts"); }
    }

    /** 队列里排着的是哪些账号（给界面写「这几个号的内容还没发出去」）。 */
    public static java.util.List<String> pendingIds(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        JSONArray arr = read(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            if (id.length() > 0 && !out.contains(id)) out.add(id);
        }
        return out;
    }
}
