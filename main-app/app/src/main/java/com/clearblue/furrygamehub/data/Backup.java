package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Map;

/**
 * 本机备份与恢复：把本机偏好里的东西整包成一个 JSON，能存下来、也能整包放回去。
 *
 * 只备份「本机数据」：设置、资料、收藏、合集、留言账本、审计、下载记录等。
 * 管理层激活信息（fgh_mgmt）不备份也不恢复——那是设备自己的授权，跟着手机走，
 * 从别人那里恢复过来等于换了个主人，容易出事。
 */
public final class Backup {

    /** 备份时跳过这些文件（授权、缓存类）。 */
    private static final String[] SKIP = {"fgh_mgmt", "fgh_colpub", "fgh_cache"};

    private Backup() {}

    private static boolean skip(String name) {
        for (int i = 0; i < SKIP.length; i++) {
            if (SKIP[i].equals(name) || name.startsWith(SKIP[i])) return true;
        }
        return false;
    }

    /** 打包成一个 JSON 字符串。 */
    public static String exportJson(Context c) {
        JSONObject root = new JSONObject();
        try {
            root.put("fgh", "backup");
            root.put("v", 1);
            root.put("at", System.currentTimeMillis());
            JSONObject files = new JSONObject();
            File dir = new File(c.getFilesDir().getParent() + "/shared_prefs");
            File[] all = dir == null ? null : dir.listFiles();
            int n = 0;
            if (all != null) {
                for (int i = 0; i < all.length; i++) {
                    String fn = all[i].getName();
                    if (!fn.endsWith(".xml")) continue;
                    String name = fn.substring(0, fn.length() - 4);
                    if (skip(name)) continue;
                    SharedPreferences sp = c.getSharedPreferences(name, Context.MODE_PRIVATE);
                    Map<String, ?> map = sp.getAll();
                    if (map.isEmpty()) continue;
                    JSONObject one = new JSONObject();
                    for (Map.Entry<String, ?> e : map.entrySet()) {
                        Object v = e.getValue();
                        JSONObject item = new JSONObject();
                        if (v instanceof String) { item.put("t", "s"); item.put("v", v); }
                        else if (v instanceof Boolean) { item.put("t", "b"); item.put("v", v); }
                        else if (v instanceof Integer) { item.put("t", "i"); item.put("v", v); }
                        else if (v instanceof Long) { item.put("t", "l"); item.put("v", v); }
                        else if (v instanceof Float) { item.put("t", "f"); item.put("v", v); }
                        else if (v instanceof java.util.Set) {
                            item.put("t", "set");
                            JSONArray a = new JSONArray();
                            for (Object o : (java.util.Set<?>) v) a.put(String.valueOf(o));
                            item.put("v", a);
                        } else continue;
                        one.put(e.getKey(), item);
                    }
                    files.put(name, one);
                    n++;
                }
            }
            root.put("files", files);
            root.put("count", n);
        } catch (Throwable t) { com.clearblue.furrygamehub.core.Err.silent(t, "Backup"); }
        return root.toString();
    }

    public interface OnDone {
        void done(boolean ok, String msg);
    }

    /** 写成一个文件，返回文件路径（失败返回空串）。 */
    public static String write(Context c, String json) {
        try {
            File dir = c.getExternalFilesDir(null);
            if (dir == null) dir = c.getFilesDir();
            if (!dir.exists()) dir.mkdirs();
            String name = "FGH-备份-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                    .format(new java.util.Date()) + ".json";
            File f = new File(dir, name);
            java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
            try {
                fo.write(json.getBytes("UTF-8"));
            } finally {
                fo.close();
            }
            return f.getAbsolutePath();
        } catch (Throwable t) {
            return "";
        }
    }

    /** 整包放回去：先清同名文件再写入，返回写入的键数；-1 表示文件不对。 */
    public static int restore(Context c, String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (!"backup".equals(root.optString("fgh", ""))) return -1;
            JSONObject files = root.optJSONObject("files");
            if (files == null) return -1;
            int n = 0;
            java.util.Iterator<String> it = files.keys();
            while (it.hasNext()) {
                String name = it.next();
                if (skip(name)) continue;
                JSONObject one = files.optJSONObject(name);
                if (one == null) continue;
                SharedPreferences.Editor ed = c.getSharedPreferences(name, Context.MODE_PRIVATE).edit();
                ed.clear();
                java.util.Iterator<String> ks = one.keys();
                while (ks.hasNext()) {
                    String k = ks.next();
                    JSONObject item = one.optJSONObject(k);
                    if (item == null) continue;
                    String t = item.optString("t", "s");
                    if ("b".equals(t)) ed.putBoolean(k, item.optBoolean("v", false));
                    else if ("i".equals(t)) ed.putInt(k, item.optInt("v", 0));
                    else if ("l".equals(t)) ed.putLong(k, item.optLong("v", 0L));
                    else if ("f".equals(t)) ed.putFloat(k, (float) item.optDouble("v", 0d));
                    else if ("set".equals(t)) {
                        JSONArray a = item.optJSONArray("v");
                        java.util.HashSet<String> set = new java.util.HashSet<String>();
                        if (a != null) for (int i = 0; i < a.length(); i++) set.add(a.optString(i, ""));
                        ed.putStringSet(k, set);
                    } else ed.putString(k, item.optString("v", ""));
                    n++;
                }
                ed.apply();
            }
            return n;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 读一个备份文件的内容（外部存储里的路径）。 */
    public static String read(String path) {
        try {
            File f = new File(path);
            if (!f.exists() || f.length() > 8L * 1024 * 1024) return "";
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try {
                byte[] buf = new byte[(int) f.length()];
                int off = 0;
                while (off < buf.length) {
                    int r = in.read(buf, off, buf.length - off);
                    if (r <= 0) break;
                    off += r;
                }
                return new String(buf, 0, off, "UTF-8");
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return "";
        }
    }
}
