package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 全量备份：一个 zip，里面是
 * - prefs.txt：所有 SharedPreferences，值的类型与 Base64 都在，行内用 \u0001 分隔
 * - profile/**：头像、背景、精选图片这些图片文件（以前漏掉，换机后全丢）
 *
 * 带密码时只加密 prefs.txt，图片本身已经是压缩格式，原样存。
 * 也认老版本那个 .txt 备份，恢复时先找 zip 再找 txt。
 */
public final class BackupAll {
    private BackupAll() {}

    public static final String ZIP = "FurryGameHub-全量备份.zip";
    public static final String OLD = "FurryGameHub-全量备份.txt";
    private static final String ENTRY_PREFS = "prefs.txt";
    private static final String PROFILE_DIR = "profile/";

    public static File export(Context c) throws Exception {
        return export(c, "");
    }

    public static File export(Context c, String password) throws Exception {
        File dir = new File(Storage.root(c), "备份");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建备份目录");
        File out = new File(dir, ZIP);
        File tmp = new File(dir, ZIP + ".part");

        String text = dumpPrefs(c);
        byte[] prefs;
        if (password != null && password.length() > 0) {
            byte[] raw = text.getBytes("UTF-8");
            String encoded = "#FGHENC1\n"
                    + android.util.Base64.encodeToString(xor(raw, password), android.util.Base64.NO_WRAP);
            prefs = encoded.getBytes("UTF-8");
        } else {
            prefs = text.getBytes("UTF-8");
        }

        ZipOutputStream zo = new ZipOutputStream(new FileOutputStream(tmp, false));
        try {
            zo.putNextEntry(new ZipEntry(ENTRY_PREFS));
            zo.write(prefs);
            zo.closeEntry();

            File root = c.getFilesDir();
            File photos = new File(root, "profile");
            addTree(zo, photos, PROFILE_DIR);
        } finally {
            try { zo.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
        }
        if (out.exists()) out.delete();
        if (!tmp.renameTo(out)) {
            /* 改名失败就直接写目标文件 */
            copy(tmp, out);
            tmp.delete();
        }
        return out;
    }

    private static void addTree(ZipOutputStream zo, File dir, String prefix) throws Exception {
        File[] list = dir == null ? null : dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            String name = prefix + f.getName() + (f.isDirectory() ? "/" : "");
            if (f.isDirectory()) {
                zo.putNextEntry(new ZipEntry(name));
                zo.closeEntry();
                addTree(zo, f, name);
            } else if (f.length() > 0) {
                zo.putNextEntry(new ZipEntry(name));
                FileInputStream in = new FileInputStream(f);
                try {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) zo.write(buf, 0, n);
                } finally {
                    in.close();
                }
                zo.closeEntry();
            }
        }
    }

    private static void copy(File from, File to) throws Exception {
        FileInputStream in = new FileInputStream(from);
        FileOutputStream fos = new FileOutputStream(to, false);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
            try { fos.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
        }
    }

    public static int restore(Context c) throws Exception {
        return restore(c, "");
    }

    public static int restore(Context c, String password) throws Exception {
        File dir = new File(Storage.root(c), "备份");
        File zip = new File(dir, ZIP);
        if (zip.isFile()) return restoreZip(c, zip, password);
        File old = new File(dir, OLD);
        if (old.isFile()) return restoreText(c, readAll(old), password);
        throw new Exception("还没有全量备份");
    }

    private static int restoreZip(Context c, File zip, String password) throws Exception {
        int n = 0;
        boolean prefsDone = false;
        ZipInputStream zi = new ZipInputStream(new FileInputStream(zip));
        try {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                String name = e.getName();
                if (!e.isDirectory()) {
                    if (ENTRY_PREFS.equals(name)) {
                        String text = readStream(zi);
                        n += restoreText(c, text, password);
                        prefsDone = true;
                    } else if (name.startsWith(PROFILE_DIR)) {
                        String rel = name.substring(PROFILE_DIR.length());
                        if (rel.length() == 0 || rel.contains("..")) continue;
                        File dst = new File(new File(c.getFilesDir(), "profile"), rel);
                        File parent = dst.getParentFile();
                        if (parent != null && !parent.exists()) parent.mkdirs();
                        FileOutputStream fo = new FileOutputStream(dst, false);
                        try {
                            byte[] buf = new byte[8192];
                            int r;
                            while ((r = zi.read(buf)) > 0) fo.write(buf, 0, r);
                        } finally {
                            try { fo.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
                        }
                    }
                }
                zi.closeEntry();
            }
        } finally {
            try { zi.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
        }
        if (!prefsDone) throw new Exception("备份里没有配置数据");
        return n;
    }

    /** 只备偏好设置（不含图片），一个 zip 里就一份 prefs.txt。 */
    public static final String PREFS_ZIP = "FurryGameHub-偏好备份.zip";

    public static File exportPrefsOnly(Context c) throws Exception {
        File dir = new File(Storage.root(c), "备份");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建备份目录");
        File out = new File(dir, PREFS_ZIP);
        File tmp = new File(dir, PREFS_ZIP + ".part");
        ZipOutputStream zo = new ZipOutputStream(new FileOutputStream(tmp, false));
        try {
            zo.putNextEntry(new ZipEntry(ENTRY_PREFS));
            zo.write(dumpPrefs(c).getBytes("UTF-8"));
            zo.closeEntry();
        } finally {
            try { zo.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
        }
        if (out.exists()) out.delete();
        if (!tmp.renameTo(out)) {
            copy(tmp, out);
            tmp.delete();
        }
        return out;
    }

    /** 自动偏好备份：超过七天没备就悄悄备一份，只留最近 4 份。 */
    public static void autoBackupPrefs(final Context c) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    android.content.SharedPreferences sp =
                            c.getSharedPreferences("fgh_state", Context.MODE_PRIVATE);
                    long last = sp.getLong("auto_prefs_at", 0L);
                    if (System.currentTimeMillis() - last < 7L * 24L * 3600L * 1000L) return;
                    java.io.File dir = new java.io.File(new java.io.File(Storage.root(c), "备份"), "自动");
                    if (!dir.exists() && !dir.mkdirs()) return;
                    String stamp = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                            .format(new java.util.Date());
                    java.io.File out = new java.io.File(dir, "FGH-偏好-" + stamp + ".zip");
                    ZipOutputStream zo = new ZipOutputStream(new java.io.FileOutputStream(out, false));
                    try {
                        zo.putNextEntry(new ZipEntry(ENTRY_PREFS));
                        zo.write(dumpPrefs(c).getBytes("UTF-8"));
                        zo.closeEntry();
                    } finally {
                        try { zo.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
                    }
                    sp.edit().putLong("auto_prefs_at", System.currentTimeMillis()).apply();
                    /* 只留最近 4 份，别越攒越多 */
                    java.io.File[] all = dir.listFiles();
                    if (all != null && all.length > 4) {
                        java.util.Arrays.sort(all, new java.util.Comparator<java.io.File>() {
                            @Override public int compare(java.io.File a, java.io.File b) {
                                return a.lastModified() < b.lastModified() ? 1
                                        : (a.lastModified() == b.lastModified() ? 0 : -1);
                            }
                        });
                        for (int i = 4; i < all.length; i++) {
                            try { all[i].delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
                        }
                    }
                    try {
                        com.clearblue.furrygamehub.core.AppLog.add("BAK",
                                "自动偏好备份：FGH-偏好-" + stamp + ".zip");
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
            }
        }, "fgh-auto-backup").start();
    }

    public static int restorePrefsOnly(Context c) throws Exception {
        File zip = new File(new File(Storage.root(c), "备份"), PREFS_ZIP);
        if (!zip.isFile()) throw new Exception("还没有偏好备份");
        int n = 0;
        ZipInputStream zi = new ZipInputStream(new FileInputStream(zip));
        try {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                if (!e.isDirectory() && ENTRY_PREFS.equals(e.getName())) {
                    n += restoreText(c, readStream(zi), "");
                }
            }
        } finally {
            try { zi.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
        }
        if (n == 0) throw new Exception("备份里没有配置数据");
        return n;
    }

    private static int restoreText(Context c, String raw, String password) throws Exception {
        if (raw.startsWith("#FGHENC1\n")) {
            if (password == null || password.length() == 0) throw new Exception("这份备份有密码，请先输入密码");
            byte[] enc = android.util.Base64.decode(raw.substring(9), android.util.Base64.NO_WRAP);
            raw = new String(xor(enc, password), "UTF-8");
        }
        BufferedReader br = new BufferedReader(new java.io.StringReader(raw));
        int n = 0;
        String line;
        while ((line = br.readLine()) != null) {
            if (line.startsWith("#") || line.length() == 0) continue;
            String[] p = line.split("\u0001", 4);
            if (p.length != 4) continue;
            String val = new String(android.util.Base64.decode(p[3], android.util.Base64.NO_WRAP), "UTF-8");
            SharedPreferences.Editor ed = c.getSharedPreferences(p[0], Context.MODE_PRIVATE).edit();
            if ("b".equals(p[2])) ed.putBoolean(p[1], "true".equalsIgnoreCase(val));
            else if ("i".equals(p[2])) ed.putInt(p[1], Integer.parseInt(val));
            else if ("l".equals(p[2])) ed.putLong(p[1], Long.parseLong(val));
            else if ("f".equals(p[2])) ed.putFloat(p[1], Float.parseFloat(val));
            else ed.putString(p[1], val);
            ed.apply();
            n++;
        }
        br.close();
        return n;
    }

    /** 备份里带了多少张图（给界面显示「包含 N 张图片」）。 */
    public static int imageCount(Context c) {
        int n = 0;
        File dir = new File(c.getFilesDir(), "profile");
        n += countFiles(new File(dir, "photos"));
        if (new File(dir, "avatar.png").isFile()) n++;
        if (new File(dir, "banner.png").isFile()) n++;
        if (new File(dir, "banner.jpg").isFile()) n++;
        return n;
    }

    private static int countFiles(File d) {
        File[] list = d == null ? null : d.listFiles();
        if (list == null) return 0;
        int n = 0;
        for (File f : list) {
            if (f.isDirectory()) n += countFiles(f);
            else if (f.length() > 0) n++;
        }
        return n;
    }

    private static String dumpPrefs(Context c) throws Exception {
        StringBuilder b = new StringBuilder();
        b.append("# FurryGameHub 全量备份 v1 ").append(new java.util.Date()).append('\n');
        for (String name : prefNames(c)) {
            SharedPreferences sp = c.getSharedPreferences(name, Context.MODE_PRIVATE);
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                Object v = e.getValue();
                String type = v instanceof Boolean ? "b" : (v instanceof Integer ? "i"
                        : (v instanceof Long ? "l" : (v instanceof Float ? "f" : "s")));
                b.append(name).append('\u0001')
                        .append(e.getKey()).append('\u0001')
                        .append(type).append('\u0001')
                        .append(android.util.Base64.encodeToString(
                                String.valueOf(v).getBytes("UTF-8"), android.util.Base64.NO_WRAP))
                        .append('\n');
            }
        }
        return b.toString();
    }

    private static String readAll(File f) throws Exception {
        FileInputStream in = new FileInputStream(f);
        try {
            return readStream(in);
        } finally {
            try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BackupAll"); }
        }
    }

    private static String readStream(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), "UTF-8");
    }

    private static byte[] xor(byte[] data, String password) throws Exception {
        byte[] key = java.security.MessageDigest.getInstance("SHA-256")
                .digest(password.getBytes("UTF-8"));
        byte[] out = new byte[data.length];
        for (int i = 0; i < data.length; i++) out[i] = (byte) (data[i] ^ key[i % key.length]);
        return out;
    }

    private static List<String> prefNames(Context c) throws Exception {
        List<String> names = new ArrayList<>();
        File dir = new File(c.getApplicationInfo().dataDir, "shared_prefs");
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                if (n.endsWith(".xml")) names.add(n.substring(0, n.length() - 4));
            }
        }
        if (names.isEmpty()) {
            names.add("fgh_state");
            names.add("fgh_recent");
            names.add("download_center");
        }
        return names;
    }
}
