package com.winlator.execompat;

import android.content.Context;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import com.winlator.container.Container;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** 从 Wine 前缀反向导出字体到公共目录，供主软件/其他应用使用。 */
public final class PrefixFonts {
    private PrefixFonts() {}

    /** 旧入口：直接写 raw 公共目录；仅在没有 SAF 树的兼容路径使用。 */
    public static int export(Container c, File dest) throws Exception {
        if (c == null) return 0;
        File src = new File(c.getRootDir(), ".wine/drive_c/windows/Fonts");
        if (!src.isDirectory()) return 0;
        if (!dest.isDirectory() && !dest.mkdirs()) throw new Exception("无法创建字体目录");
        File[] fs = src.listFiles();
        if (fs == null) return 0;
        int n = 0;
        for (File f : fs) {
            if (!isFont(f)) continue;
            try {
                copy(f, new File(dest, f.getName()));
                n++;
            } catch (Exception e) { Logs.warn("font " + f.getName(), e); }
        }
        return n;
    }

    /** SAF 入口：写入用户选的公共树，不再依赖 MANAGE_EXTERNAL_STORAGE。 */
    public static int export(Context context, Container c, Uri treeUri) throws Exception {
        if (c == null || treeUri == null) return 0;
        File src = new File(c.getRootDir(), ".wine/drive_c/windows/Fonts");
        if (!src.isDirectory()) return 0;
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.canWrite()) throw new Exception(ExeText.t(
                "公共目录不可写，请在设置里重新选择。", "公共目錄不可寫，請在設定裡重新選擇。", "Public folder is not writable; choose it again in Settings."));
        DocumentFile fonts = findOrCreate(root, "Fonts");
        DocumentFile dir = findOrCreate(fonts, safeName(c.getName()));
        File[] fs = src.listFiles();
        if (fs == null) return 0;
        int n = 0;
        for (File f : fs) {
            if (!isFont(f)) continue;
            DocumentFile old = dir.findFile(f.getName());
            if (old != null) old.delete();
            DocumentFile out = dir.createFile("application/octet-stream", f.getName());
            if (out == null) continue;
            try (InputStream in = new FileInputStream(f);
                 OutputStream os = context.getContentResolver().openOutputStream(out.getUri(), "wt")) {
                if (os == null) throw new Exception("无法写入：" + f.getName());
                byte[] b = new byte[64 * 1024];
                int len;
                while ((len = in.read(b)) > 0) os.write(b, 0, len);
                n++;
            } catch (Exception e) {
                Logs.warn("SAF font " + f.getName(), e);
                try { out.delete(); } catch (Exception de) { Logs.ignore(de); }
            }
        }
        return n;
    }

    private static DocumentFile findOrCreate(DocumentFile parent, String name) throws Exception {
        DocumentFile old = parent.findFile(name);
        if (old != null && old.isDirectory()) return old;
        if (old != null) old.delete();
        DocumentFile dir = parent.createDirectory(name);
        if (dir == null) throw new Exception("无法创建公共子目录：" + name);
        return dir;
    }

    private static boolean isFont(File f) {
        if (f == null || !f.isFile()) return false;
        String low = f.getName().toLowerCase(java.util.Locale.ENGLISH);
        return low.endsWith(".ttf") || low.endsWith(".otf") || low.endsWith(".ttc") || low.endsWith(".fon");
    }

    private static String safeName(String s) {
        if (s == null || s.isEmpty()) return "Container";
        String n = s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return n.isEmpty() ? "Container" : (n.length() > 48 ? n.substring(0, 48) : n);
    }

    private static void copy(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] b = new byte[64 * 1024];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        }
    }
}
