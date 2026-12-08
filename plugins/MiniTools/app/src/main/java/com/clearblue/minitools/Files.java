package com.clearblue.minitools;

import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;

/** 文件读写：导入用 content://，导出写到缓存目录再经 FghProvider 分享。 */
public final class Files {

    public static final String OUT_DIR = "out";
    /** 结果里出现这一行，工具页就会显示「保存 / 分享文件」。 */
    public static final String MARK = "\u27E6F\u27E7";

    private Files() {}

    public static InputStream open(Context c, String ref) throws Exception {
        if (ref == null || ref.trim().isEmpty()) throw new IllegalArgumentException("no file");
        String s = ref.trim();
        if (s.startsWith("content://")) return c.getContentResolver().openInputStream(Uri.parse(s));
        if (s.startsWith("file://")) s = Uri.parse(s).getPath();
        return new FileInputStream(new File(s));
    }

    /** 判断这一栏是「真的文件引用」还是用户直接敲进来的内容。 */
    public static boolean isRef(String ref) {
        if (ref == null) return false;
        String s = ref.trim();
        if (s.isEmpty()) return false;
        if (s.startsWith("content://") || s.startsWith("file://")) return true;
        if (s.length() > 4096) return false;
        try {
            return new File(s).isFile();
        } catch (Exception e) {
            return false;
        }
    }

    public static byte[] bytes(Context c, String ref) throws Exception {
        if (!isRef(ref)) return ref == null ? new byte[0] : ref.getBytes(Charset.forName("UTF-8"));
        InputStream in = open(c, ref);
        if (in == null) throw new IllegalArgumentException("no file");
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            try { in.close(); } catch (Exception ignored) {}
        }
    }

    public static String name(Context c, String ref) {
        if (ref == null) return "";
        if (!isRef(ref)) return "输入内容";
        try {
            Uri u = Uri.parse(ref);
            if ("content".equals(u.getScheme())) {
                Cursor cur = c.getContentResolver().query(u, null, null, null, null);
                if (cur != null) {
                    try {
                        int idx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (cur.moveToFirst() && idx >= 0) return cur.getString(idx);
                    } finally { cur.close(); }
                }
            }
            String p = u.getPath();
            if (p != null) {
                int i = p.lastIndexOf('/');
                return i >= 0 ? p.substring(i + 1) : p;
            }
        } catch (Exception ignored) {}
        return ref;
    }

    public static long size(Context c, String ref) {
        try {
            if (ref.startsWith("content://")) {
                AssetFileDescriptor f = c.getContentResolver().openAssetFileDescriptor(Uri.parse(ref), "r");
                if (f != null) { long n = f.getLength(); f.close(); return n; }
            }
            return bytes(c, ref).length;
        } catch (Exception e) {
            return -1;
        }
    }

    /** 读文本：先看 BOM，再按 UTF-8 严格解码，失败退回 GBK。 */
    public static String text(Context c, String ref) throws Exception {
        if (!isRef(ref)) return ref == null ? "" : ref;
        byte[] b = bytes(c, ref);
        if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF) {
            return new String(b, 3, b.length - 3, Charset.forName("UTF-8"));
        }
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) {
            return new String(b, 2, b.length - 2, Charset.forName("UTF-16LE"));
        }
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) {
            return new String(b, 2, b.length - 2, Charset.forName("UTF-16BE"));
        }
        try {
            java.nio.charset.CharsetDecoder d = Charset.forName("UTF-8").newDecoder();
            d.onMalformedInput(java.nio.charset.CodingErrorAction.REPORT);
            d.onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT);
            return d.decode(java.nio.ByteBuffer.wrap(b)).toString();
        } catch (Exception e) {
            return new String(b, Charset.forName("GBK"));
        }
    }

    /** 把结果写进缓存目录，返回绝对路径。 */
    public static String save(Context c, String filename, byte[] data) throws Exception {
        File dir = new File(c.getCacheDir(), OUT_DIR);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cache");
        File f = new File(dir, safe(filename));
        FileOutputStream out = new FileOutputStream(f);
        try { out.write(data); } finally { out.close(); }
        return f.getAbsolutePath();
    }

    public static String saveText(Context c, String filename, String text) throws Exception {
        return save(c, filename, text.getBytes(Charset.forName("UTF-8")));
    }

    public static String safe(String name) {
        StringBuilder sb = new StringBuilder();
        for (char ch : name.toCharArray()) {
            if ("/\\:*?\"<>|".indexOf(ch) >= 0) sb.append('_');
            else if (ch < 0x20) sb.append('_');
            else sb.append(ch);
        }
        String s = sb.toString().trim();
        if (s.isEmpty()) s = "output.bin";
        return s.length() > 96 ? s.substring(0, 96) : s;
    }

    public static String base(String name) {
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(0, i) : name;
    }

    public static String ext(String name) {
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(i + 1).toLowerCase(java.util.Locale.US) : "";
    }

    /** 生成「路径 + 摘要」的结果标记。 */
    public static String out(String path, String summary) {
        return MARK + path + "\n" + summary;
    }

    public static boolean isOut(String result) {
        return result != null && result.startsWith(MARK);
    }

    public static String outPath(String result) {
        int nl = result.indexOf('\n');
        String head = nl < 0 ? result.substring(MARK.length()) : result.substring(MARK.length(), nl);
        return head.trim();
    }

    public static String outBody(String result) {
        int nl = result.indexOf('\n');
        return nl < 0 ? "" : result.substring(nl + 1);
    }

    /** 分享缓存里的结果文件。 */
    public static void share(Context c, String path, String title) {
        try {
            Uri u = Uri.parse("content://" + FghProvider.AUTHORITY + "/" + Uri.encode(new File(path).getName()));
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/octet-stream");
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(i, title);
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(chooser);
        } catch (Exception e) {
            android.widget.Toast.makeText(c, "无法分享：" + e.getMessage(), android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
