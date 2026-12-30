package com.clearblue.furrygamehub.data;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * 名片离线副本：打开过的名片在本机留一份，断网或两条通道都取不到时还能看。
 *
 * 只存名片 JSON 本身（文字、四栏、称号配色），不含原始图片；
 * 每份带 __cached_at 时间戳，界面上必须连年月日一起写出来，
 * 免得把上周的旧名片当成今天的。
 */
public final class CardCache {

    /** 快照最多留几天：太久的名片连称号都可能已经被撤销了。 */
    private static final long KEEP = 30L * 24 * 3600 * 1000;

    private CardCache() {
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "cardcache");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** 文件名只用 ID 里的安全字符，避免路径穿越。 */
    private static File file(Context c, String id) {
        StringBuilder sb = new StringBuilder();
        String clean = id == null ? "" : id.trim();
        for (int i = 0; i < clean.length() && sb.length() < 48; i++) {
            char ch = clean.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '-' || ch == '_') {
                sb.append(ch);
            }
        }
        if (sb.length() == 0) return null;
        return new File(dir(c), sb.toString() + ".json");
    }

    public static void put(Context c, String id, JSONObject card) {
        if (card == null) return;
        File f = file(c, id);
        if (f == null) return;
        File tmp = new File(f.getAbsolutePath() + ".tmp");
        FileOutputStream out = null;
        try {
            JSONObject copy = new JSONObject(card.toString());
            /* 有的通道返回的 JSON 不带 id，副本里补上：离线时可复制 ID、可重新连 */
            if (copy.optString("id", "").length() == 0 && id != null) copy.put("id", id);
            copy.put("__cached_at", System.currentTimeMillis());
            out = new FileOutputStream(tmp);
            out.write(copy.toString().getBytes("UTF-8"));
            out.flush();
            out.close();
            out = null;
            if (f.exists() && !f.delete()) return;
            if (!tmp.renameTo(f)) {
                /* 个别机型 rename 会失败（跨挂载点），退回直接写 */
                FileOutputStream direct = new FileOutputStream(f);
                direct.write(copy.toString().getBytes("UTF-8"));
                direct.close();
                tmp.delete();
            }
        } catch (Throwable ignored) {
            try { tmp.delete(); } catch (Throwable ignored2) { com.clearblue.furrygamehub.core.Err.silent(ignored2, "CardCache"); }
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CardCache"); }
        }
    }

    /** 读这份副本；过期或没存过返回 null。 */
    public static JSONObject get(Context c, String id) {
        File f = file(c, id);
        if (f == null || !f.isFile() || f.length() == 0) return null;
        FileInputStream in = null;
        try {
            if (System.currentTimeMillis() - f.lastModified() > KEEP) return null;
            in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONObject o = new JSONObject(bo.toString("UTF-8"));
            if (o.optLong("__cached_at", 0) <= 0) o.put("__cached_at", f.lastModified());
            return o;
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CardCache"); }
        }
    }

    public static long at(Context c, String id) {
        JSONObject o = get(c, id);
        return o == null ? 0L : o.optLong("__cached_at", 0L);
    }

    /** 清掉过期的副本，启动或进名片页时顺手调一次。 */
    public static void trim(Context c) {
        try {
            File[] all = dir(c).listFiles();
            if (all == null) return;
            long now = System.currentTimeMillis();
            for (File f : all) {
                if (f == null) continue;
                if (f.getName().endsWith(".tmp")) { f.delete(); continue; }
                if (now - f.lastModified() > KEEP) f.delete();
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CardCache"); }
    }

    public static int count(Context c) {
        try {
            File[] all = dir(c).listFiles();
            return all == null ? 0 : all.length;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void clear(Context c) {
        try {
            File[] all = dir(c).listFiles();
            if (all == null) return;
            for (File f : all) if (f != null) f.delete();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CardCache"); }
    }
}
