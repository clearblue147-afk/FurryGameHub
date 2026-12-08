package com.winlator.execompat;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import androidx.documentfile.provider.DocumentFile;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;

/** SAF 公共目录：用户选一棵树，插件在树根下按 App 名字建目录。 */
public final class PublicStore {
    private static final String PREF_TREE = "public_tree_uri";

    private PublicStore() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("execompat", Context.MODE_PRIVATE);
    }

    public static Uri treeUri(Context c) {
        String s = prefs(c).getString(PREF_TREE, "");
        if (s == null || s.isEmpty()) return null;
        try { return Uri.parse(s); } catch (Exception e) { return null; }
    }

    public static void setTreeUri(Context c, Uri uri) {
        prefs(c).edit().putString(PREF_TREE, uri == null ? "" : uri.toString()).apply();
    }

    public static DocumentFile tree(Context c) {
        Uri uri = treeUri(c);
        if (uri == null) return null;
        try { return DocumentFile.fromTreeUri(c, uri); } catch (Exception e) { return null; }
    }

    public static DocumentFile findAppDir(Context c, String treeUri, String dirName) {
        if (treeUri == null || treeUri.isEmpty() || dirName == null || dirName.isEmpty()) return null;
        try {
            DocumentFile root = DocumentFile.fromTreeUri(c, Uri.parse(treeUri));
            return root == null ? null : root.findFile(dirName);
        } catch (Exception e) { return null; }
    }

    public static DocumentFile createAppDir(Context c, DocumentFile root, String name) {
        if (root == null) return null;
        String base = safeName(name);
        DocumentFile dir = root.findFile(base);
        if (dir != null && dir.isDirectory()) {
            int n = 2;
            while (n < 100) {
                String alt = base + "-" + n++;
                DocumentFile d = root.findFile(alt);
                if (d == null) return root.createDirectory(alt);
            }
            return null;
        }
        if (dir != null) dir.delete();
        dir = root.createDirectory(base);
        if (dir != null) return dir;
        int n = 2;
        while (n < 100) {
            String alt = base + "-" + n++;
            DocumentFile d = root.findFile(alt);
            if (d == null) return root.createDirectory(alt);
        }
        return null;
    }

    public static DocumentFile moveToPublic(Context c, File src, String displayName,
                                            PackageImporter.Progress p) throws Exception {
        DocumentFile root = tree(c);
        if (root == null || !root.canWrite()) throw new Exception(ExeText.t(
                "公共目录不可写，请在设置里重新选择。", "公共目錄不可寫，請在設定裡重新選擇。", "Public folder is not writable; choose it again in Settings."));
        DocumentFile dir = createAppDir(c, root, displayName);
        if (dir == null) throw new Exception(ExeText.t("无法创建公共子目录", "無法建立公共子目錄", "Cannot create public sub-folder"));
        try {
            copyDirToDoc(c, src, dir, p);
        }
        catch (Exception ex) {
            delete(dir);
            throw ex;
        }
        PackageImporter.deleteRecursive(src);
        return dir;
    }

    public static void restoreToLocal(Context c, String treeUri, String dirName, File dest,
                                      PackageImporter.Progress p) throws Exception {
        DocumentFile dir = findAppDir(c, treeUri, dirName);
        if (dir == null) throw new Exception(ExeText.t("公共目录里的副本不见了", "公共目錄裡的副本不見了", "The public copy is missing"));
        File tmp = new File(dest.getAbsolutePath() + ".restore-tmp");
        File backup = new File(dest.getAbsolutePath() + ".restore-backup");
        PackageImporter.deleteRecursive(tmp);
        PackageImporter.deleteRecursive(backup);
        long need = docSize(dir);
        PackageImporter.requireSpace(dest, need);
        try {
            copyDocToDir(c, dir, tmp, p);
            boolean hadDest = dest.exists();
            if (hadDest && !dest.renameTo(backup)) {
                throw new Exception(ExeText.t("无法备份本地目录，已停止恢复",
                        "無法備份本機目錄，已停止恢復",
                        "Cannot back up the local folder; restore stopped"));
            }
            try {
                PackageImporter.copyDir(tmp, dest, p);
                PackageImporter.deleteRecursive(backup);
            } catch (Exception ex) {
                PackageImporter.deleteRecursive(dest);
                if (hadDest && backup.exists()) backup.renameTo(dest);
                throw ex;
            }
        } catch (Exception ex) {
            PackageImporter.deleteRecursive(tmp);
            throw ex;
        } finally {
            PackageImporter.deleteRecursive(tmp);
        }
    }

    public static void delete(Context c, String treeUri, String dirName) {
        try {
            DocumentFile dir = findAppDir(c, treeUri, dirName);
            if (dir != null) delete(dir);
        } catch (Exception ignoredException0) { Logs.ignore(ignoredException0); }
    }

    public static void delete(DocumentFile f) {
        if (f == null) return;
        try {
            if (f.isDirectory()) {
                DocumentFile[] cs = f.listFiles();
                if (cs != null) for (DocumentFile c : cs) delete(c);
            }
            f.delete();
        } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
    }

    private static void copyDirToDoc(Context c, File src, DocumentFile dest,
                                     PackageImporter.Progress p) throws Exception {
        if (src == null || !src.exists()) throw new Exception("源目录不存在");
        long total = Math.max(1, PackageImporter.dirSize(src));
        long[] done = new long[]{0};
        copyDirToDocInner(c, src, dest, total, done, p);
    }

    private static void copyDirToDocInner(Context c, File src, DocumentFile dest,
                                          long total, long[] done, PackageImporter.Progress p) throws Exception {
        if (src.isDirectory()) {
            File[] cs = src.listFiles();
            if (cs != null) for (File f : cs) {
                DocumentFile child = dest.findFile(f.getName());
                if (child == null) child = f.isDirectory() ? dest.createDirectory(f.getName())
                        : dest.createFile("application/octet-stream", f.getName());
                if (child == null) throw new Exception("无法创建：" + f.getName());
                copyDirToDocInner(c, f, child, total, done, p);
            }
        }
        else {
            DocumentFile existing = dest.findFile(src.getName());
            if (existing != null) existing.delete();
            DocumentFile file = dest.createFile("application/octet-stream", src.getName());
            if (file == null) throw new Exception("无法创建文件：" + src.getName());
            try (InputStream in = new java.io.FileInputStream(src);
                 OutputStream out = c.getContentResolver().openOutputStream(file.getUri(), "wt")) {
                if (out == null) throw new Exception("无法写入：" + src.getName());
                byte[] buf = new byte[128 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (p != null && p.isCancelled()) throw new PackageImporter.CancelledException();
                    out.write(buf, 0, n);
                    done[0] += n;
                    if (p != null) p.on((int)Math.min(100, done[0] * 100 / total),
                            ExeText.t("正在复制到公共目录… " + (done[0] / 1024 / 1024) + " MB",
                                    "正在複製到公共目錄… " + (done[0] / 1024 / 1024) + " MB",
                                    "Copying to public folder… " + (done[0] / 1024 / 1024) + " MB"));
                }
            }
        }
    }

    private static void copyDocToDir(Context c, DocumentFile src, File dest,
                                     PackageImporter.Progress p) throws Exception {
        long total = Math.max(1, docSize(src));
        long[] done = new long[]{0};
        copyDocToDirInner(c, src, dest, total, done, p);
    }

    private static void copyDocToDirInner(Context c, DocumentFile src, File dest,
                                          long total, long[] done, PackageImporter.Progress p) throws Exception {
        if (src.isDirectory()) {
            if (!dest.isDirectory() && !dest.mkdirs()) throw new Exception("无法创建：" + dest);
            DocumentFile[] cs = src.listFiles();
            if (cs != null) for (DocumentFile f : cs) {
                copyDocToDirInner(c, f, new File(dest, safeName(f.getName())), total, done, p);
            }
        }
        else {
            File parent = dest.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            try (InputStream in = c.getContentResolver().openInputStream(src.getUri());
                 OutputStream out = new java.io.FileOutputStream(dest)) {
                if (in == null) throw new Exception("无法读取公共副本：" + src.getName());
                byte[] buf = new byte[128 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (p != null && p.isCancelled()) throw new PackageImporter.CancelledException();
                    out.write(buf, 0, n);
                    done[0] += n;
                    if (p != null) p.on((int)Math.min(100, done[0] * 100 / total),
                            ExeText.t("正在恢复公共副本… " + (done[0] / 1024 / 1024) + " MB",
                                    "正在恢復公共副本… " + (done[0] / 1024 / 1024) + " MB",
                                    "Restoring public copy… " + (done[0] / 1024 / 1024) + " MB"));
                }
            }
        }
    }

    private static long docSize(DocumentFile f) {
        if (f == null) return 0;
        if (f.isDirectory()) {
            long n = 1;
            DocumentFile[] cs = f.listFiles();
            if (cs != null) for (DocumentFile c : cs) n += docSize(c);
            return n;
        }
        return Math.max(1, f.length());
    }

    private static String safeName(String s) {
        if (s == null || s.isEmpty()) return "App";
        String n = s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (n.isEmpty()) return "App";
        return n.length() > 48 ? n.substring(0, 48) : n;
    }
}
