package com.clearblue.translator;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;

/** TXT 导入/导出：优先按原始路径写回同一个文件夹。 */
public final class TxtIo {

    public static String read(Context c, Uri uri) {
        try {
            InputStream in = c.getContentResolver().openInputStream(uri);
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            br.close();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    public static long size(Context c, Uri uri) {
        try {
            android.database.Cursor cur = c.getContentResolver().query(uri, null, null, null, null);
            if (cur != null) {
                int idx = cur.getColumnIndex(android.provider.OpenableColumns.SIZE);
                if (cur.moveToFirst() && idx >= 0) {
                    long n = cur.getLong(idx);
                    cur.close();
                    return n;
                }
                cur.close();
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    public static String name(Context c, Uri uri) {
        try {
            Cursor cur = c.getContentResolver().query(uri, null, null, null, null);
            if (cur != null) {
                int idx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (cur.moveToFirst() && idx >= 0) {
                    String n = cur.getString(idx);
                    cur.close();
                    return n;
                }
                cur.close();
            }
        } catch (Throwable ignored) {
        }
        String p = uri.getPath();
        return p == null ? "import.txt" : new File(p).getName();
    }

    /** 从 content:// 反推真实路径；外部存储 provider 的 documentId 形如 primary:Download/a.txt。 */
    public static String path(Context c, Uri uri) {
        try {
            if ("file".equals(uri.getScheme())) return uri.getPath();
            Cursor cur = c.getContentResolver().query(uri, null, null, null, null);
            if (cur != null) {
                int idx = cur.getColumnIndex("_data");
                if (cur.moveToFirst() && idx >= 0) {
                    String p = cur.getString(idx);
                    cur.close();
                    if (p != null) return p;
                }
                cur.close();
            }
            String id = android.provider.DocumentsContract.getDocumentId(uri);
            if (id != null && id.startsWith("primary:")) {
                return "/storage/emulated/0/" + id.substring("primary:".length());
            }
            if (id != null && id.contains(":")) {
                String vol = id.substring(0, id.indexOf(':'));
                String rel = id.substring(id.indexOf(':') + 1);
                if ("primary".equals(vol)) return "/storage/emulated/0/" + rel;
                return "/storage/" + vol + "/" + rel;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static File sibling(String originalPath, String suffix) {
        File src = new File(originalPath);
        String n = src.getName();
        if (n.toLowerCase().endsWith(".txt")) n = n.substring(0, n.length() - 4);
        File out = new File(src.getParentFile(), n + suffix + ".txt");
        return out;
    }

    public static boolean write(File f, String text) {
        try {
            FileOutputStream out = new FileOutputStream(f);
            out.write(text.getBytes("UTF-8"));
            out.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 主软件的公共目录：存储根下的 FurryGameHub，路径完全一致。 */
    public static File publicDir() {
        File d = new File(android.os.Environment.getExternalStorageDirectory(), "FurryGameHub");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** 先写原目录；原目录不可写就写公共目录 FurryGameHub，不覆盖已有文件。 */
    public static File save(Context c, String originalPath, String baseName, String text) {
        return saveExt(c, originalPath, baseName + ".txt", text);
    }

    /** 保留原扩展名（字幕），仍然先原目录、再公共目录，重名加序号不覆盖。 */
    public static File saveExt(Context c, String originalPath, String fileName, String text) {
        File target = null;
        if (originalPath != null) {
            File src = new File(originalPath);
            File parent = src.getParentFile();
            if (parent != null && parent.isDirectory() && parent.canWrite()) {
                target = new File(parent, fileName);
            }
        }
        if (target == null) target = new File(publicDir(), fileName);
        String base = fileName;
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) { base = fileName.substring(0, dot); ext = fileName.substring(dot); }
        int n = 1;
        while (target.exists()) {
            target = new File(target.getParentFile(), base + " (" + (++n) + ")" + ext);
        }
        return write(target, text) ? target : null;
    }

    public static File fallbackDir(Context c) {
        File d = publicDir();
        if (d != null && d.isDirectory()) return d;
        d = c.getExternalFilesDir("翻译结果");
        if (d == null) d = new File(c.getFilesDir(), "翻译结果");
        if (!d.exists()) d.mkdirs();
        return d;
    }
}
