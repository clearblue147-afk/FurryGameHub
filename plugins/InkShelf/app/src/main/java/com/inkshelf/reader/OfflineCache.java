package com.inkshelf.reader;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 把本地章节复制到应用私有目录，文件夹权限失效后仍可离线阅读。 */
public final class OfflineCache {
    private static final ExecutorService EX = Executors.newSingleThreadExecutor();
    private OfflineCache() {}

    public interface Callback {
        void onProgress(int done, int total, String message);
        void onDone(boolean ok, String message);
    }

    public static String page(Context c, Store.Manga m, int chapter, int index) {
        String original = m.chapters.get(chapter).pages.get(index);
        File f = pageFile(c, m, chapter, index);
        return f.exists() ? Uri.fromFile(f).toString() : original;
    }

    public static boolean chapterCached(Context c, Store.Manga m, int chapter) {
        File dir = chapterDir(c, m, chapter);
        if (!dir.isDirectory()) return false;
        String[] files = dir.list();
        return files != null && files.length >= m.chapters.get(chapter).pages.size()
                && m.chapters.get(chapter).pages.size() > 0;
    }

    public static void cache(Activity a, Store.Manga m, int chapter, Callback cb) {
        if (chapterCached(a, m, chapter)) { cb.onDone(true, "本章已缓存"); return; }
        EX.execute(() -> {
            try {
                copyChapter(a, m, chapter, cb);
                a.runOnUiThread(() -> cb.onDone(true, "已缓存 " + m.chapters.get(chapter).pages.size() + " 页，断网也能看"));
            } catch (Throwable t) {
                a.runOnUiThread(() -> cb.onDone(false, "缓存失败：" + t.getMessage()));
            }
        });
    }

    public static boolean cacheForService(Context c, Store.Manga m, int chapter) throws Exception {
        return cacheForService(c, m, chapter, new Callback() {
            @Override public void onProgress(int done, int total, String message) {}
            @Override public void onDone(boolean ok, String message) {}
        });
    }

    public static boolean cacheForService(Context c, Store.Manga m, int chapter, Callback cb) throws Exception {
        if (chapterCached(c, m, chapter)) return false;
        if (m.chapters.get(chapter).pages.isEmpty()) return false;
        copyChapter(c, m, chapter, cb);
        return true;
    }

    public static void cacheAll(Activity a, Store.Manga m, Callback cb) {
        EX.execute(() -> {
            int total = 0;
            for (Store.Chapter ch : m.chapters) total += ch.pages.size();
            int done = 0;
            try {
                for (int ci = 0; ci < m.chapters.size(); ci++) {
                    int pages = m.chapters.get(ci).pages.size();
                    if (!chapterCached(a, m, ci)) {
                        copyChapter(a, m, ci, new Callback() {
                            @Override public void onProgress(int d, int t, String message) {}
                            @Override public void onDone(boolean ok, String message) {}
                        });
                    }
                    final int progress = done + pages;
                    final int totalAll = total;
                    final int chapterNo = ci + 1;
                    a.runOnUiThread(() -> cb.onProgress(progress, totalAll, "正在缓存第 " + chapterNo + " / " + m.chapters.size() + " 章"));
                    done += pages;
                }
                final int totalFinal = total;
                a.runOnUiThread(() -> cb.onDone(true, "已缓存 " + m.chapters.size() + " 章，共 " + totalFinal + " 页"));
            } catch (Throwable t) {
                a.runOnUiThread(() -> cb.onDone(false, "批量缓存失败：" + t.getMessage()));
            }
        });
    }

    private static void copyChapter(Context a, Store.Manga m, int chapter, Callback cb) throws Exception {
        File dir = chapterDir(a, m, chapter);
        File tmp = new File(dir.getParentFile(), dir.getName() + ".tmp");
        if (!tmp.isDirectory() && !tmp.mkdirs()) throw new Exception("无法创建缓存目录");
        int total = m.chapters.get(chapter).pages.size();
        for (int i = 0; i < total; i++) {
            String src = m.chapters.get(chapter).pages.get(i);
            File out = new File(tmp, String.format("%04d.img", i));
            if (out.isFile() && out.length() > 0) {
                int d = i + 1;
                if (a instanceof Activity) {
                    ((Activity) a).runOnUiThread(() -> cb.onProgress(d, total, "已缓存 " + d + " / " + total));
                } else {
                    cb.onProgress(d, total, "已缓存 " + d + " / " + total);
                }
                continue; // 续传：上次中断后已落盘的页不重复下载
            }
            InputStream in = open(a, src);
            if (in == null) throw new Exception("无法读取第 " + (i + 1) + " 页");
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            in.close(); fos.close();
            int d = i + 1;
            if (a instanceof Activity) {
                ((Activity) a).runOnUiThread(() -> cb.onProgress(d, total, "正在缓存 " + d + " / " + total));
            } else {
                cb.onProgress(d, total, "正在缓存 " + d + " / " + total);
            }
        }
        deleteRec(dir);
        if (!tmp.renameTo(dir)) throw new Exception("缓存目录重命名失败");
    }

    private static InputStream open(Context c, String src) throws Exception {
        if (src != null && src.startsWith("http")) {
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(src).openConnection();
            conn.setConnectTimeout(15000); conn.setReadTimeout(25000);
            conn.setRequestProperty("User-Agent", "InkShelf/1.0");
            return conn.getInputStream();
        }
        return c.getContentResolver().openInputStream(Uri.parse(src));
    }

    public static int count(Context c) {
        File root = new File(c.getFilesDir(), "offline");
        int n = 0;
        File[] mangas = root.listFiles();
        if (mangas != null) for (File m : mangas) {
            File[] chapters = m.listFiles();
            if (chapters != null) for (File ch : chapters) if (ch.isDirectory()) n++;
        }
        return n;
    }

    public static long size(Context c) {
        return sizeRec(new File(c.getFilesDir(), "offline"));
    }

    public static void clear(Context c) { deleteRec(new File(c.getFilesDir(), "offline")); }

    private static long sizeRec(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0; File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) n += sizeRec(k);
        return n;
    }

    private static File chapterDir(Context c, Store.Manga m, int chapter) {
        return new File(new File(new File(c.getFilesDir(), "offline"), safe(m.id)), safe(m.chapters.get(chapter).id));
    }

    private static File pageFile(Context c, Store.Manga m, int chapter, int index) {
        return new File(chapterDir(c, m, chapter), String.format("%04d.img", index));
    }

    private static String safe(String s) {
        return s == null ? "x" : s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRec(k);
        }
        f.delete();
    }
}
