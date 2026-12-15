package com.clearblue.filemanager;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 文件操作的纯 Java 部分：列目录、排序、按扩展名归类、递归搜索、复制 / 移动 / 删除，
 * 以及存储容量的读取。UI 只管调用，不直接碰 File API，方便单元测试覆盖。
 */
public final class Files {

    /** 分类常量：与分类条一一对应。 */
    public static final int CAT_ALL = 0;
    public static final int CAT_IMAGE = 1;
    public static final int CAT_VIDEO = 2;
    public static final int CAT_AUDIO = 3;
    public static final int CAT_DOC = 4;
    public static final int CAT_APK = 5;
    public static final int CAT_ZIP = 6;
    public static final int CAT_FAV = 7;

    /** 排序常量。 */
    public static final int SORT_NAME = 0;
    public static final int SORT_SIZE = 1;
    public static final int SORT_TIME = 2;
    public static final int SORT_TYPE = 3;

    private static final String[] IMAGE = {"jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "tif", "tiff"};
    private static final String[] VIDEO = {"mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "m4v", "ts", "mpg", "mpeg"};
    private static final String[] AUDIO = {"mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr", "mid", "midi", "ape"};
    private static final String[] DOC = {"txt", "md", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "json", "xml", "html", "htm", "log", "epub"};
    private static final String[] ZIP = {"zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz"};

    private Files() {
    }

    /** 存储根：优先用公共主目录（Android 10 起就是设备存储根）。 */
    public static File root() {
        File ext = Environment.getExternalStorageDirectory();
        if (ext != null && ext.isDirectory()) return ext;
        return new File("/");
    }

    /** 扩展名（小写，不带点）；没有扩展名时返回空串。 */
    public static String ext(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** 按扩展名归类；目录按「文件夹」处理（返回 -1）。 */
    public static int categoryOf(File f) {
        if (f == null || f.isDirectory()) return -1;
        return categoryByExt(ext(f.getName()));
    }

    public static int categoryByExt(String e) {
        if (e == null) return CAT_ALL;
        if (contains(IMAGE, e)) return CAT_IMAGE;
        if (contains(VIDEO, e)) return CAT_VIDEO;
        if (contains(AUDIO, e)) return CAT_AUDIO;
        if (contains(DOC, e)) return CAT_DOC;
        if ("apk".equals(e) || "aab".equals(e) || "xapk".equals(e)) return CAT_APK;
        if (contains(ZIP, e)) return CAT_ZIP;
        return CAT_ALL;
    }

    private static boolean contains(String[] arr, String v) {
        for (String s : arr) if (s.equals(v)) return true;
        return false;
    }

    /** 列目录：隐藏文件按开关过滤，目录始终排在文件前面，随后按当前排序规则排。 */
    public static List<File> list(File dir, boolean showHidden, int sort) {
        List<File> out = new ArrayList<File>();
        if (dir == null || !dir.isDirectory()) return out;
        File[] all = dir.listFiles();
        if (all == null) return out;
        for (File f : all) {
            if (!showHidden && f.getName().startsWith(".")) continue;
            out.add(f);
        }
        sort(out, sort, true);
        return out;
    }

    public static void sort(final List<File> list, final int sort, final boolean asc) {
        Collections.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                boolean da = a.isDirectory();
                boolean db = b.isDirectory();
                if (da != db) return da ? -1 : 1;
                int r;
                switch (sort) {
                    case SORT_SIZE:
                        r = Long.compare(sizeOf(a), sizeOf(b));
                        break;
                    case SORT_TIME:
                        r = Long.compare(a.lastModified(), b.lastModified());
                        break;
                    case SORT_TYPE:
                        r = ext(a.getName()).compareToIgnoreCase(ext(b.getName()));
                        break;
                    default:
                        r = a.getName().compareToIgnoreCase(b.getName());
                        break;
                }
                if (r == 0) r = a.getName().compareToIgnoreCase(b.getName());
                return asc ? r : -r;
            }
        });
    }

    /** 目录算它自己的一层大小（不急递归，避免刷新时卡住）。 */
    public static long sizeOf(File f) {
        if (f == null) return 0;
        try {
            if (f.isFile()) return f.length();
            File[] kids = f.listFiles();
            if (kids == null) return 0;
            long total = 0;
            for (File k : kids) if (k.isFile()) total += k.length();
            return total;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 递归求一个目录的完整体积（有深度上限，防止被超深目录拖死）。 */
    public static long deepSize(File f, int depth) {
        if (f == null) return 0;
        if (f.isFile()) return f.length();
        if (depth <= 0) return 0;
        File[] kids = f.listFiles();
        if (kids == null) return 0;
        long total = 0;
        for (File k : kids) total += k.isFile() ? k.length() : deepSize(k, depth - 1);
        return total;
    }

    /** 人类可读的大小。 */
    /** 算文件 SHA-256，按流读，不整块进内存。 */
    public static String sha256(File f) {
        java.io.InputStream in = null;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            in = new java.io.BufferedInputStream(new java.io.FileInputStream(f));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            close(null, in);
        }
    }

    public static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double v = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int i = -1;
        do {
            v /= 1024d;
            i++;
        } while (v >= 1024 && i < units.length - 1);
        if (v >= 100) return String.format(Locale.ROOT, "%.0f %s", v, units[i]);
        return String.format(Locale.ROOT, "%.1f %s", v, units[i]);
    }

    /** 修改时间：今年内只显示月日时分，往年带上年份。 */
    public static String humanTime(long ms) {
        if (ms <= 0) return "—";
        String pattern = new SimpleDateFormat("yyyy", Locale.ROOT).format(new Date()) 
                .equals(new SimpleDateFormat("yyyy", Locale.ROOT).format(new Date(ms)))
                ? "MM-dd HH:mm" : "yyyy-MM-dd";
        return new SimpleDateFormat(pattern, Locale.ROOT).format(new Date(ms));
    }

    /** 递归搜索（名称包含，忽略大小写），最多返回 limit 条。 */
    public static List<File> search(File dir, String query, boolean showHidden, int limit) {
        List<File> out = new ArrayList<File>();
        if (dir == null || query == null) return out;
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.length() == 0) return out;
        walk(dir, q, showHidden, out, limit, 0);
        return out;
    }

    private static void walk(File dir, String q, boolean showHidden, List<File> out,
                             int limit, int depth) {
        if (dir == null || depth > 8 || out.size() >= limit) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (out.size() >= limit) return;
            if (!showHidden && k.getName().startsWith(".")) continue;
            if (k.getName().toLowerCase(Locale.ROOT).contains(q)) out.add(k);
            if (k.isDirectory()) walk(k, q, showHidden, out, limit, depth + 1);
        }
    }

    /** 删除（目录递归）；返回成功删掉的顶层条目数。 */
    public static int delete(List<File> items) {
        int ok = 0;
        for (File f : items) if (deleteRecursive(f)) ok++;
        return ok;
    }

    public static boolean deleteRecursive(File f) {
        if (f == null) return false;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) {
                    if (!deleteRecursive(k)) return false;
                }
            }
        }
        try {
            return f.delete();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 复制（目录递归），目标重名时自动加「 (n)」。返回实际写出的文件对象。 */
    public static File copy(File src, File destDir) {
        if (src == null || destDir == null) return null;
        File target = uniqueTarget(destDir, src.getName());
        if (src.isDirectory()) {
            if (!target.mkdirs()) return null;
            File[] kids = src.listFiles();
            if (kids != null) {
                for (File k : kids) {
                    if (copy(k, target) == null) return null;
                }
            }
            return target;
        }
        return copyFile(src, target) ? target : null;
    }

    private static boolean copyFile(File src, File dst) {
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new FileInputStream(src);
            out = new FileOutputStream(dst, false);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            dst.setLastModified(src.lastModified());
            return true;
        } catch (Throwable t) {
            try {
                if (dst.exists()) dst.delete();
            } catch (Throwable ignored) {
            }
            return false;
        } finally {
            close(out, in);
        }
    }

    /**
     * 移动：同一存储卷上先尝试 rename（快且保留属性），失败再退回「复制 + 删除」。
     */
    public static File move(File src, File destDir) {
        if (src == null || destDir == null) return null;
        File target = uniqueTarget(destDir, src.getName());
        if (src.isDirectory() && isInside(src, destDir)) return null;
        try {
            if (src.renameTo(target)) return target;
        } catch (Throwable ignored) {
        }
        File copied = copy(src, destDir);
        if (copied == null) return null;
        return deleteRecursive(src) ? copied : null;
    }

    /** 防止把目录移动到它自己内部。 */
    public static boolean isInside(File dir, File maybeChild) {
        if (dir == null || maybeChild == null) return false;
        File d = dir.getAbsoluteFile();
        File c = maybeChild.getAbsoluteFile();
        while (c != null) {
            if (c.equals(d)) return true;
            c = c.getParentFile();
        }
        return false;
    }

    /** 目标目录里不重名的路径：重名时依次加 (1)、(2)…… */
    public static File uniqueTarget(File dir, String name) {
        File t = new File(dir, name);
        if (!t.exists()) return t;
        String base = name;
        String suffix = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            suffix = name.substring(dot);
        }
        for (int i = 1; i < 1000; i++) {
            File n = new File(dir, base + " (" + i + ")" + suffix);
            if (!n.exists()) return n;
        }
        return t;
    }

    /** 新建文件夹；重名返回 null。 */
    public static File newFolder(File dir, String name) {
        String clean = cleanName(name);
        if (clean.length() == 0 || dir == null) return null;
        File f = new File(dir, clean);
        if (f.exists()) return null;
        return f.mkdirs() ? f : null;
    }

    /** 重命名；非法或重名返回 null。 */
    public static File rename(File f, String name) {
        String clean = cleanName(name);
        if (f == null || clean.length() == 0) return null;
        File target = new File(f.getParentFile(), clean);
        if (target.exists()) return null;
        return f.renameTo(target) ? target : null;
    }

    public static String cleanName(String name) {
        if (name == null) return "";
        String t = name.trim();
        if (t.length() == 0) return "";
        if (t.indexOf('/') >= 0 || t.indexOf('\\') >= 0 || t.indexOf('\0') >= 0) return "";
        if (".".equals(t) || "..".equals(t)) return "";
        return t;
    }

    /** 当前条目能不能写（用于操作前提示，不阻断）。 */
    public static boolean canWrite(File f) {
        try {
            return f != null && f.canWrite();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 总容量 / 可用容量（字节）。 */
    public static long[] space() {
        try {
            StatFs fs = new StatFs(root().getAbsolutePath());
            long total;
            long free;
            if (Build.VERSION.SDK_INT >= 18) {
                total = fs.getTotalBytes();
                free = fs.getAvailableBytes();
            } else {
                total = (long) fs.getBlockCount() * fs.getBlockSize();
                free = (long) fs.getAvailableBlocks() * fs.getBlockSize();
            }
            return new long[]{total, free};
        } catch (Throwable t) {
            return new long[]{0, 0};
        }
    }

    /** 分类统计结果。 */
    public static final class Stats {
        public int count;
        public long bytes;
    }

    /**
     * 扫一遍「常用公共目录」按分类统计。
     * 只扫一层常用的 Pictures/DCIM/Music/Movies/Download/Documents，避免整盘递归把界面拖死。
     */
    public static Stats[] scan(Context c, int limitPerDir) {
        Stats[] out = new Stats[8];
        for (int i = 0; i < out.length; i++) out[i] = new Stats();
        File root = root();
        String[] common = {"DCIM", "Pictures", "Music", "Movies", "Download", "Documents",
                "Tencent", "Android/media", "Pictures/Screenshots"};
        for (String rel : common) {
            scanDir(new File(root, rel), out, limitPerDir, 0);
        }
        return out;
    }

    private static void scanDir(File dir, Stats[] out, int limit, int depth) {
        if (dir == null || !dir.isDirectory() || depth > 4) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        int seen = 0;
        for (File k : kids) {
            if (seen++ > limit) return;
            if (k.isDirectory()) {
                scanDir(k, out, limit, depth + 1);
                continue;
            }
            int cat = categoryOf(k);
            if (cat < 0) continue;
            out[cat].count++;
            out[cat].bytes += k.length();
        }
    }

    // ---------- 文本读写 ----------

    /** 能当文本编辑的扩展名（比 doc 宽，几乎覆盖所有纯文本 / 代码 / 配置）。 */
    private static final String[] TEXTY = {
            "txt", "md", "markdown", "json", "xml", "yml", "yaml", "ini", "conf", "cfg", "properties",
            "csv", "tsv", "log", "html", "htm", "css", "js", "mjs", "ts", "jsx", "tsx", "java", "kt",
            "kts", "gradle", "py", "rb", "go", "rs", "c", "h", "cpp", "hpp", "cs", "php", "sql", "sh",
            "bat", "cmd", "ps1", "toml", "env", "srt", "ass", "vtt", "lrc", "gitignore", "svg", "map"
    };

    public static boolean isTexty(File f) {
        if (f == null || f.isDirectory()) return false;
        String e = ext(f.getName());
        if (e.length() == 0) return true;      // 没扩展名，按文本试
        return contains(TEXTY, e);
    }

    /** 建任意扩展名的空文件：名字里带点就按用户写的来，不带点就补 .txt。 */
    public static File newFile(File dir, String name) {
        if (dir == null || name == null) return null;
        String clean = cleanName(name);
        if (clean.length() == 0) return null;
        if (!clean.contains(".")) clean = clean + ".txt";
        File target = uniqueTarget(dir, clean);
        try {
            if (target.createNewFile()) return target;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 读文本；超过 limit 字节就截断返回，避免把内存吃爆。 */
    public static String readText(File f, int limit) {
        if (f == null || !f.isFile()) return null;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[(int) Math.min(Math.max(0, f.length()), Math.max(1, limit))];
            int n = 0;
            while (n < buf.length) {
                int r = in.read(buf, n, buf.length - n);
                if (r <= 0) break;
                n += r;
            }
            return new String(buf, 0, n, "UTF-8");
        } catch (Throwable t) {
            return null;
        } finally {
            close(null, in);
        }
    }

    /** 原子写文本：先写 .tmp，成功后再顶替原文件，并留一份 .bak。 */
    public static boolean writeText(File f, String text) {
        if (f == null) return false;
        File tmp = new File(f.getAbsolutePath() + ".tmp");
        FileOutputStream out = null;
        try {
            if (f.isFile()) {
                File bak = new File(f.getAbsolutePath() + ".bak");
                copyFile(f, bak);
            }
            out = new FileOutputStream(tmp, false);
            out.write(text.getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            close(out, null);
            out = null;
            if (f.exists() && !f.delete()) return false;
            return tmp.renameTo(f);
        } catch (Throwable t) {
            return false;
        } finally {
            close(out, null);
            if (tmp.exists() && f.exists()) tmp.delete();
        }
    }

    // ---------- 压缩 / 解压（zip 原生支持；tar/gz 只读解压） ----------

    /** 把若干文件 / 文件夹打成一个 zip，返回生成的 zip；失败返回 null。 */
    public static File zip(List<File> items, File destDir, String zipName) {
        if (items == null || items.isEmpty() || destDir == null) return null;
        String base = zipName == null || zipName.trim().length() == 0
                ? items.get(0).getName() + ".zip" : zipName.trim();
        if (!base.toLowerCase(Locale.ROOT).endsWith(".zip")) base = base + ".zip";
        File target = uniqueTarget(destDir, base);
        java.util.zip.ZipOutputStream zos = null;
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(target, false);
            zos = new java.util.zip.ZipOutputStream(fos);
            for (File f : items) addToZip(zos, f, f.getName());
            zos.finish();
            zos.close();
            zos = null;
            return target;
        } catch (Throwable t) {
            if (target.exists()) target.delete();
            return null;
        } finally {
            try {
                if (zos != null) zos.close();
            } catch (Throwable ignored) {
            }
            close(fos, null);
        }
    }

    private static void addToZip(java.util.zip.ZipOutputStream zos, File f, String entry)
            throws java.io.IOException {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            zos.putNextEntry(new java.util.zip.ZipEntry(entry + "/"));
            zos.closeEntry();
            if (kids == null) return;
            for (File k : kids) addToZip(zos, k, entry + "/" + k.getName());
            return;
        }
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            zos.putNextEntry(new java.util.zip.ZipEntry(entry));
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
            zos.closeEntry();
        } finally {
            close(null, in);
        }
    }

    /** 解压 zip 到 destDir，返回解出来的条目数；小于 0 表示失败。 */
    /** 解压落点必须还在目标目录里，挡掉 ../ 和绝对路径。 */
    private static File safeChild(File destDir, String entry) throws java.io.IOException {
        if (entry == null || entry.length() == 0) throw new java.io.IOException("empty");
        File out = new File(destDir, entry);
        String base = destDir.getCanonicalPath();
        String path = out.getCanonicalPath();
        if (!path.startsWith(base + File.separator) && !path.equals(base)) {
            throw new java.io.IOException("zip-slip");
        }
        return out;
    }

    public static int unzip(File zip, File destDir) {
        if (zip == null || !zip.isFile() || destDir == null) return -1;
        java.util.zip.ZipInputStream zin = null;
        int count = 0;
        try {
            if (!destDir.exists() && !destDir.mkdirs()) return -1;
            zin = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zip));
            java.util.zip.ZipEntry e;
            byte[] buf = new byte[16384];
            int totalEntries = 0;
            long totalBytes = 0;
            while ((e = zin.getNextEntry()) != null) {
                if (++totalEntries > 20000) throw new java.io.IOException("too many entries");
                File out = safeChild(destDir, e.getName());
                if (e.isDirectory()) {
                    out.mkdirs();
                } else {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    FileOutputStream fos = new FileOutputStream(out, false);
                    try {
                        int n;
                        while ((n = zin.read(buf)) > 0) {
                            totalBytes += n;
                            if (totalBytes > 2L * 1024 * 1024 * 1024) {
                                throw new java.io.IOException("zip too large");
                            }
                            fos.write(buf, 0, n);
                        }
                        fos.flush();
                    } finally {
                        close(fos, null);
                    }
                    count++;
                }
                zin.closeEntry();
            }
            return count;
        } catch (Throwable t) {
            return -1;
        } finally {
            try {
                if (zin != null) zin.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 移动到明确的文件路径（不当作目录处理），跨盘时退回复制 + 删除。 */
    public static boolean moveTo(File src, File dstFile) {
        if (src == null || dstFile == null || !src.exists()) return false;
        if (src.isDirectory() && isInside(src, dstFile.getParentFile())) return false;
        File parent = dstFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) return false;
        try {
            if (src.renameTo(dstFile)) return true;
        } catch (Throwable ignored) {
        }
        if (!copyTree(src, dstFile)) return false;
        return deleteRecursive(src);
    }

    private static boolean copyTree(File src, File dst) {
        FileInputStream in = null;
        FileOutputStream out = null;
        try {
            if (src.isDirectory()) {
                if (!dst.exists() && !dst.mkdirs()) return false;
                File[] kids = src.listFiles();
                if (kids != null) {
                    for (File k : kids) {
                        if (!copyTree(k, new File(dst, k.getName()))) return false;
                    }
                }
                return true;
            }
            File parent = dst.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) return false;
            in = new FileInputStream(src);
            out = new FileOutputStream(dst, false);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            close(out, in);
        }
    }

    // ---------- 回收站 ----------

    /** 把条目移进回收站目录（不是真删），返回成功条数。 */
    public static int moveToTrash(List<File> items, File trashDir) {
        if (items == null || trashDir == null) return 0;
        if (!trashDir.exists() && !trashDir.mkdirs()) return 0;
        int ok = 0;
        long stamp = System.currentTimeMillis();
        for (int i = 0; i < items.size(); i++) {
            File src = items.get(i);
            if (src == null || !src.exists()) continue;
            File dst = new File(trashDir, (stamp + i) + "__" + src.getName());
            if (moveTo(src, dst)) ok++;
        }
        return ok;
    }

    /** 回收站里的条目：原名与移入时间。 */
    public static String trashOriginalName(File entry) {
        String n = entry.getName();
        int p = n.indexOf("__");
        return p >= 0 ? n.substring(p + 2) : n;
    }

    public static long trashStamp(File entry) {
        String n = entry.getName();
        int p = n.indexOf("__");
        if (p <= 0) return 0L;
        try {
            return Long.parseLong(n.substring(0, p));
        } catch (Throwable t) {
            return 0L;
        }
    }

    /** 清理超过保留天数的回收站条目；返回删除数量。 */
    public static int purgeTrash(File trashDir, int days) {
        if (trashDir == null || !trashDir.isDirectory() || days <= 0) return 0;
        File[] all = trashDir.listFiles();
        if (all == null) return 0;
        long before = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L;
        int n = 0;
        for (File f : all) {
            if (f == null || !f.isFile()) continue;
            long stamp = trashStamp(f);
            if (stamp <= 0) stamp = f.lastModified();
            if (stamp > 0 && stamp < before && f.delete()) n++;
        }
        return n;
    }

    /** 从回收站恢复回原目录；返回恢复后的文件。 */
    public static File restore(File entry, File backTo) {
        if (entry == null || backTo == null) return null;
        File target = uniqueTarget(backTo, trashOriginalName(entry));
        return moveTo(entry, target) ? target : null;
    }


    // ---------- 归档：zip 条目浏览 / tar.gz ----------

    /** zip 里的条目名与大小，不解压也能先看里面有什么。 */
    public static java.util.List<String[]> zipEntries(File zip) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        if (zip == null || !zip.isFile()) return out;
        java.util.zip.ZipInputStream zin = null;
        try {
            zin = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zip));
            java.util.zip.ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                out.add(new String[]{e.getName(), String.valueOf(e.getSize()),
                        e.isDirectory() ? "1" : "0"});
                zin.closeEntry();
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (zin != null) zin.close();
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 从 zip 里只解出某一个条目（按条目名匹配）。 */
    public static boolean unzipEntry(File zip, String entryName, File destDir) {
        if (zip == null || entryName == null) return false;
        java.util.zip.ZipInputStream zin = null;
        try {
            if (!destDir.exists() && !destDir.mkdirs()) return false;
            zin = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zip));
            java.util.zip.ZipEntry e;
            byte[] buf = new byte[16384];
            long totalBytes = 0;
            while ((e = zin.getNextEntry()) != null) {
                if (entryName.equals(e.getName())) {
                    if (e.isDirectory()) {
                        safeChild(destDir, e.getName()).mkdirs();
                        return true;
                    }
                    File out = safeChild(destDir, e.getName());
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    FileOutputStream fos = new FileOutputStream(out, false);
                    try {
                        int n;
                        while ((n = zin.read(buf)) > 0) {
                            totalBytes += n;
                            if (totalBytes > 2L * 1024 * 1024 * 1024) {
                                throw new java.io.IOException("zip too large");
                            }
                            fos.write(buf, 0, n);
                        }
                        fos.flush();
                    } finally {
                        close(fos, null);
                    }
                    return true;
                }
                zin.closeEntry();
            }
            return false;
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (zin != null) zin.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 打包成 .tar.gz（自己写 tar 头，原生就能做到，不依赖第三方库）。 */
    public static File tarGz(List<File> items, File destDir, String baseName) {
        if (items == null || items.isEmpty() || destDir == null) return null;
        String name = baseName == null || baseName.trim().length() == 0
                ? items.get(0).getName() : cleanName(baseName);
        if (!name.toLowerCase(Locale.ROOT).endsWith(".tar.gz")) name = name + ".tar.gz";
        File target = uniqueTarget(destDir, name);
        java.util.zip.GZIPOutputStream gz = null;
        try {
            gz = new java.util.zip.GZIPOutputStream(new FileOutputStream(target, false));
            for (File f : items) writeTar(gz, f, f.getName());
            gz.write(emptyTarBlock());
            gz.flush();
            gz.close();
            gz = null;
            return target;
        } catch (Throwable t) {
            if (target.exists()) target.delete();
            return null;
        } finally {
            try {
                if (gz != null) gz.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static byte[] emptyTarBlock() {
        return new byte[512];
    }

    private static void writeTar(OutputStream out, File f, String entry) throws java.io.IOException {
        if (f.isDirectory()) {
            out.write(tarHeader(entry + "/", 0, true, f.lastModified()));
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) writeTar(out, k, entry + "/" + k.getName());
            }
            return;
        }
        out.write(tarHeader(entry, f.length(), false, f.lastModified()));
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            close(null, in);
        }
    }

    private static byte[] tarHeader(String name, long size, boolean dir, long time)
            throws java.io.IOException {
        if (name.getBytes("UTF-8").length > 99) {
            // 太长就用前缀名，避免写坏 tar 头
            int cut = name.length();
            while (cut > 1 && name.substring(0, cut).getBytes("UTF-8").length > 99) cut--;
            name = name.substring(0, cut);
        }
        byte[] h = new byte[512];
        putBytes(h, 0, 100, name.getBytes("UTF-8"));
        putOctal(h, 100, 8, dir ? 0755 : 0644);
        putOctal(h, 108, 8, 0);
        putOctal(h, 116, 8, 0);
        putOctal(h, 124, 12, size);
        putOctal(h, 136, 12, time / 1000);
        h[156] = (byte) (dir ? '5' : '0');
        putBytes(h, 257, 8, "ustar".getBytes("UTF-8"));
        putBytes(h, 263, 2, "00".getBytes("UTF-8"));
        long sum = 0;
        for (int i = 0; i < 512; i++) sum += (h[i] & 0xFF);
        putOctal(h, 148, 8, sum);
        return h;
    }

    private static void putBytes(byte[] dst, int off, int len, byte[] src) {
        int n = Math.min(len, src.length);
        System.arraycopy(src, 0, dst, off, n);
    }

    private static void putOctal(byte[] dst, int off, int len, long v) {
        String s = Long.toOctalString(v);
        while (s.length() < len - 1) s = "0" + s;
        byte[] b = s.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        System.arraycopy(b, 0, dst, off, Math.min(len - 1, b.length));
    }

    /** 解 .tar / .tar.gz 到目录，返回解出条目数。 */
    public static int untarGz(File archive, File destDir) {
        if (archive == null || !archive.isFile() || destDir == null) return -1;
        if (!destDir.exists() && !destDir.mkdirs()) return -1;
        boolean gz = archive.getName().toLowerCase(Locale.ROOT).endsWith(".gz")
                || archive.getName().toLowerCase(Locale.ROOT).endsWith(".tgz");
        java.io.InputStream in = null;
        int count = 0;
        try {
            in = new java.io.BufferedInputStream(new java.io.FileInputStream(archive));
            if (gz) in = new java.util.zip.GZIPInputStream(in);
            byte[] header = new byte[512];
            while (true) {
                int got = readFully(in, header);
                if (got < 512) break;
                boolean allZero = true;
                for (int i = 0; i < 512; i++) {
                    if (header[i] != 0) {
                        allZero = false;
                        break;
                    }
                }
                if (allZero) break;
                String name = new String(header, 0, 100, "UTF-8").trim();
                int nameEnd = name.indexOf('\u0000');
                if (nameEnd >= 0) name = name.substring(0, nameEnd);
                long size = parseOctal(header, 124, 12);
                boolean isDir = header[156] == '5';
                if (isDir) {
                    new File(destDir, name).mkdirs();
                } else {
                    File out = new File(destDir, name);
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    FileOutputStream fos = new FileOutputStream(out, false);
                    try {
                        long left = size;
                        byte[] buf = new byte[16384];
                        while (left > 0) {
                            int want = (int) Math.min(buf.length, left);
                            int n = in.read(buf, 0, want);
                            if (n <= 0) break;
                            fos.write(buf, 0, n);
                            left -= n;
                        }
                        fos.flush();
                    } finally {
                        close(fos, null);
                    }
                    count++;
                }
                long pad = (512 - (size % 512)) % 512;
                skipFully(in, pad);
            }
            return count;
        } catch (Throwable t) {
            return -1;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static int readFully(java.io.InputStream in, byte[] buf) throws java.io.IOException {
        int n = 0;
        while (n < buf.length) {
            int r = in.read(buf, n, buf.length - n);
            if (r <= 0) break;
            n += r;
        }
        return n;
    }

    private static void skipFully(java.io.InputStream in, long bytes) throws java.io.IOException {
        long left = bytes;
        while (left > 0) {
            long s = in.skip(left);
            if (s <= 0) break;
            left -= s;
        }
    }

    private static long parseOctal(byte[] h, int off, int len) {
        long v = 0;
        for (int i = off; i < off + len; i++) {
            byte b = h[i];
            if (b < '0' || b > '7') continue;
            v = v * 8 + (b - '0');
        }
        return v;
    }

    // ---------- 拆分 / 合并 ----------

    /** 按每份 partBytes 拆开，返回生成的分片文件列表。 */
    public static java.util.List<File> split(File src, File destDir, long partBytes) {
        java.util.List<File> out = new java.util.ArrayList<File>();
        if (src == null || !src.isFile() || destDir == null) return out;
        if (partBytes < 64 * 1024) partBytes = 64 * 1024;
        java.io.FileInputStream in = null;
        try {
            in = new java.io.FileInputStream(src);
            byte[] buf = new byte[16384];
            int index = 0;
            long written = 0;
            FileOutputStream cur = null;
            File curFile = null;
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (cur == null || written >= partBytes) {
                        if (cur != null) {
                            cur.flush();
                            close(cur, null);
                        }
                        index++;
                        curFile = uniqueTarget(destDir, src.getName() + ".part" + index);
                        cur = new FileOutputStream(curFile, false);
                        written = 0;
                        out.add(curFile);
                    }
                    cur.write(buf, 0, n);
                    written += n;
                }
            } finally {
                close(cur, null);
            }
            return out;
        } catch (Throwable t) {
            return out;
        } finally {
            close(null, in);
        }
    }

    /** 把 .part1/.part2… 按序号合并成一个文件。 */
    public static File merge(List<File> parts, File destDir, String name) {
        if (parts == null || parts.isEmpty() || destDir == null) return null;
        java.util.Collections.sort(parts, new java.util.Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareTo(b.getName());
            }
        });
        String base = name == null || name.trim().length() == 0
                ? parts.get(0).getName().replaceFirst("\\.part\\d+$", "") : cleanName(name);
        File target = uniqueTarget(destDir, base);
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(target, false);
            for (File p : parts) {
                java.io.FileInputStream in = null;
                try {
                    in = new java.io.FileInputStream(p);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                } finally {
                    close(null, in);
                }
            }
            out.flush();
            return target;
        } catch (Throwable t) {
            return null;
        } finally {
            close(out, null);
        }
    }

    // ---------- 校验和 ----------

    public static String checksum(File f, String algo) {
        if (f == null || !f.isFile()) return null;
        java.io.FileInputStream in = null;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance(algo);
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            close(null, in);
        }
    }

    // ---------- 分析：占空间的孩子 / 大文件 / 重复 / 空目录 ----------

    /** 目录里每个直接子项占多少（降序），用给「存储分析」。 */
    public static java.util.List<Object[]> childrenSizes(File dir) {
        java.util.List<Object[]> out = new java.util.ArrayList<Object[]>();
        File[] kids = dir == null ? null : dir.listFiles();
        if (kids == null) return out;
        for (File k : kids) {
            out.add(new Object[]{k, Long.valueOf(deepSize(k, 10))});
        }
        java.util.Collections.sort(out, new java.util.Comparator<Object[]>() {
            @Override
            public int compare(Object[] a, Object[] b) {
                return Long.compare((Long) b[1], (Long) a[1]);
            }
        });
        return out;
    }

    /** 递归找大于 minBytes 的文件，最多 limit 条。 */
    public static java.util.List<File> largeFiles(File dir, long minBytes, int limit) {
        java.util.List<File> out = new java.util.ArrayList<File>();
        collectLarge(dir, minBytes, limit, out);
        return out;
    }

    private static void collectLarge(File dir, long min, int limit, java.util.List<File> out) {
        if (dir == null || out.size() >= limit) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (out.size() >= limit) return;
            if (k.isDirectory()) {
                // 隐藏的系统目录别进去
                if (k.getName().startsWith(".")) continue;
                collectLarge(k, min, limit, out);
            } else if (k.length() >= min) {
                out.add(k);
            }
        }
    }

    /** 按大小+名字找重复文件，返回若干组。 */
    public static java.util.List<java.util.List<File>> duplicates(File dir, int limit) {
        java.util.List<java.util.List<File>> out = new java.util.ArrayList<java.util.List<File>>();
        java.util.Map<String, java.util.List<File>> byKey = new java.util.HashMap<String, java.util.List<File>>();
        collectDup(dir, byKey, limit * 200);
        for (java.util.Map.Entry<String, java.util.List<File>> e : byKey.entrySet()) {
            if (e.getValue().size() > 1) out.add(e.getValue());
            if (out.size() >= limit) break;
        }
        return out;
    }

    private static void collectDup(File dir, java.util.Map<String, java.util.List<File>> map, int cap) {
        File[] kids = dir == null ? null : dir.listFiles();
        if (kids == null || map.size() > cap) return;
        for (File k : kids) {
            if (k.isDirectory()) {
                if (k.getName().startsWith(".")) continue;
                collectDup(k, map, cap);
            } else if (k.length() > 0) {
                String key = k.length() + "#" + headHash(k);
                java.util.List<File> list = map.get(key);
                if (list == null) {
                    list = new java.util.ArrayList<File>();
                    map.put(key, list);
                }
                list.add(k);
            }
        }
    }

    /** 取开头 8KB 的摘要，用来快速判重（同名同体积还不够，内容得对上）。 */
    private static String headHash(File f) {
        java.io.FileInputStream in = null;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            in = new java.io.FileInputStream(f);
            byte[] buf = new byte[8192];
            int n = in.read(buf);
            if (n > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Throwable t) {
            return "-";
        } finally {
            close(null, in);
        }
    }

    /** 空文件夹。 */
    public static java.util.List<File> emptyDirs(File dir, int limit) {
        java.util.List<File> out = new java.util.ArrayList<File>();
        collectEmpty(dir, out, limit);
        return out;
    }

    private static void collectEmpty(File dir, java.util.List<File> out, int limit) {
        File[] kids = dir == null ? null : dir.listFiles();
        if (kids == null || out.size() >= limit) return;
        for (File k : kids) {
            if (!k.isDirectory()) continue;
            if (k.getName().startsWith(".")) continue;
            File[] inner = k.listFiles();
            if (inner == null || inner.length == 0) out.add(k);
            else collectEmpty(k, out, limit);
        }
    }

    /** 递归搜索：支持正则、最小体积、扩展名过滤。 */
    public static java.util.List<File> deepSearch(File dir, String query, boolean regex,
                                                  long minSize, String ext, int limit) {
        java.util.List<File> out = new java.util.ArrayList<File>();
        java.util.regex.Pattern pattern = null;
        if (regex && query != null && query.length() > 0) {
            try {
                pattern = java.util.regex.Pattern.compile(query,
                        java.util.regex.Pattern.CASE_INSENSITIVE);
            } catch (Throwable t) {
                pattern = null;
            }
        }
        walkSearch(dir, query, pattern, minSize, ext == null ? "" : ext.toLowerCase(Locale.ROOT),
                0, limit, out);
        return out;
    }

    private static void walkSearch(File dir, String query, java.util.regex.Pattern pattern,
                                   long minSize, String ext, int depth, int limit,
                                   java.util.List<File> out) {
        if (dir == null || out.size() >= limit || depth > 12) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (out.size() >= limit) return;
            if (k.getName().startsWith(".")) continue;
            if (k.isDirectory()) {
                walkSearch(k, query, pattern, minSize, ext, depth + 1, limit, out);
                continue;
            }
            if (k.length() < minSize) continue;
            if (ext.length() > 0 && !ext(k.getName()).equals(ext)) continue;
            if (query == null || query.length() == 0) {
                out.add(k);
            } else if (pattern != null) {
                if (pattern.matcher(k.getName()).find()) out.add(k);
            } else if (k.getName().toLowerCase(Locale.ROOT)
                    .contains(query.toLowerCase(Locale.ROOT))) {
                out.add(k);
            }
        }
    }

    // ---------- AES 加密 / 解密（原生 javax.crypto，真的能用） ----------

    private static final java.util.Random RND = new java.util.Random();

    public static File aesEncrypt(File src, String password) {
        if (src == null || !src.isFile() || password == null || password.length() == 0) return null;
        File target = new File(src.getParentFile(), src.getName() + ".aes");
        target = uniqueTarget(src.getParentFile(), target.getName());
        java.io.FileInputStream in = null;
        java.io.OutputStream out = null;
        try {
            byte[] salt = new byte[16];
            RND.nextBytes(salt);
            javax.crypto.SecretKey key = aesKey(password, salt);
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();

            out = new java.io.BufferedOutputStream(new FileOutputStream(target, false));
            out.write('A');
            out.write('E');
            out.write('S');
            out.write(1);
            out.write(salt);
            out.write(iv);
            in = new java.io.FileInputStream(src);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                byte[] enc = cipher.update(buf, 0, n);
                if (enc != null) out.write(enc);
            }
            byte[] tail = cipher.doFinal();
            if (tail != null) out.write(tail);
            out.flush();
            return target;
        } catch (Throwable t) {
            if (target.exists()) target.delete();
            return null;
        } finally {
            close(out, in);
        }
    }

    public static File aesDecrypt(File src, String password) {
        if (src == null || !src.isFile() || password == null || password.length() == 0) return null;
        String name = src.getName().toLowerCase(Locale.ROOT).endsWith(".aes")
                ? src.getName().substring(0, src.getName().length() - 4) : src.getName() + ".out";
        File target = uniqueTarget(src.getParentFile(), name);
        java.io.InputStream in = null;
        java.io.OutputStream out = null;
        try {
            in = new java.io.BufferedInputStream(new java.io.FileInputStream(src));
            byte[] magic = new byte[4];
            if (readFully(in, magic) < 4) return null;
            if (magic[0] != 'A' || magic[1] != 'E' || magic[2] != 'S' || magic[3] != 1) return null;
            byte[] salt = new byte[16];
            if (readFully(in, salt) < 16) return null;
            byte[] iv = new byte[16];
            if (readFully(in, iv) < 16) return null;
            javax.crypto.SecretKey key = aesKey(password, salt);
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, new javax.crypto.spec.IvParameterSpec(iv));
            out = new java.io.BufferedOutputStream(new FileOutputStream(target, false));
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                byte[] dec = cipher.update(buf, 0, n);
                if (dec != null) out.write(dec);
            }
            byte[] tail = cipher.doFinal();
            if (tail != null) out.write(tail);
            out.flush();
            return target;
        } catch (Throwable t) {
            if (target.exists()) target.delete();
            return null;
        } finally {
            close(out, in);
        }
    }

    private static javax.crypto.SecretKey aesKey(String password, byte[] salt) throws Exception {
        javax.crypto.spec.PBEKeySpec spec =
                new javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 10000, 256);
        javax.crypto.SecretKeyFactory f =
                javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        return new javax.crypto.spec.SecretKeySpec(f.generateSecret(spec).getEncoded(), "AES");
    }


    // ---------- 统一归档：zip / rar / 7z / tar / tar.gz ----------

    public static boolean isHtml(File f) {
        String e = ext(f == null ? "" : f.getName());
        return "html".equals(e) || "htm".equals(e) || "xhtml".equals(e);
    }

    public static boolean isArchive(File f) {
        String e = ext(f == null ? "" : f.getName());
        return "zip".equals(e) || "rar".equals(e) || "7z".equals(e) || "tar".equals(e)
                || "gz".equals(e) || "tgz".equals(e);
    }

    /** 统一读条目：{名称, 字节数, 是否目录}。 */
    public static java.util.List<String[]> archiveEntries(File f) {
        String e = ext(f == null ? "" : f.getName());
        if ("zip".equals(e)) return zipEntries(f);
        if ("tar".equals(e) || "gz".equals(e) || "tgz".equals(e)) return tarEntries(f);
        if ("7z".equals(e)) return sevenzEntries(f);
        if ("rar".equals(e)) return rarEntries(f);
        return new java.util.ArrayList<String[]>();
    }

    /** 统一解压到目录，返回解出的文件数。 */
    public static int extractArchive(File f, File destDir) {
        String e = ext(f == null ? "" : f.getName());
        if ("zip".equals(e)) return unzip(f, destDir);
        if ("tar".equals(e) || "gz".equals(e) || "tgz".equals(e)) return untarGz(f, destDir);
        if ("7z".equals(e)) return unsevenz(f, destDir);
        if ("rar".equals(e)) return unrar(f, destDir);
        return -1;
    }

    /** 只解一条（zip / rar / 7z 支持，其他返回 false）。 */
    public static boolean extractEntry(File archive, String entry, File destDir) {
        String e = ext(archive == null ? "" : archive.getName());
        if ("zip".equals(e)) return unzipEntry(archive, entry, destDir);
        if ("rar".equals(e)) return unrarEntry(archive, entry, destDir);
        if ("7z".equals(e)) return unsevenzEntry(archive, entry, destDir);
        return false;
    }

    // ---- tar / tar.gz 条目（只读头，不落盘） ----

    private static java.util.List<String[]> tarEntries(File f) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        java.io.InputStream in = null;
        try {
            in = new java.io.BufferedInputStream(new java.io.FileInputStream(f));
            if (ext(f.getName()).equals("gz") || ext(f.getName()).equals("tgz")) {
                in = new java.util.zip.GZIPInputStream(in);
            }
            byte[] header = new byte[512];
            while (true) {
                int got = readFully(in, header);
                if (got < 512) break;
                boolean zero = true;
                for (int i = 0; i < 512; i++) {
                    if (header[i] != 0) {
                        zero = false;
                        break;
                    }
                }
                if (zero) break;
                String name = new String(header, 0, 100, "UTF-8");
                int end = name.indexOf('\u0000');
                if (end >= 0) name = name.substring(0, end);
                long size = parseOctal(header, 124, 12);
                boolean dir = header[156] == '5';
                out.add(new String[]{name, String.valueOf(size), dir ? "1" : "0"});
                if (!dir) skipFully(in, size + (512 - size % 512) % 512);
            }
        } catch (Throwable ignored) {
        } finally {
            close(null, in);
        }
        return out;
    }

    // ---- 7z ----

    private static java.util.List<String[]> sevenzEntries(File f) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        org.apache.commons.compress.archivers.sevenz.SevenZFile z = null;
        try {
            z = org.apache.commons.compress.archivers.sevenz.SevenZFile.builder()
                    .setFile(f).get();
            org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry e;
            while ((e = z.getNextEntry()) != null) {
                out.add(new String[]{e.getName(), String.valueOf(e.getSize()),
                        e.isDirectory() ? "1" : "0"});
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (z != null) z.close();
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static int unsevenz(File f, File destDir) {
        org.apache.commons.compress.archivers.sevenz.SevenZFile z = null;
        int count = 0;
        try {
            if (!destDir.exists() && !destDir.mkdirs()) return -1;
            z = org.apache.commons.compress.archivers.sevenz.SevenZFile.builder()
                    .setFile(f).get();
            org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry e;
            byte[] buf = new byte[16384];
            while ((e = z.getNextEntry()) != null) {
                File out = new File(destDir, e.getName());
                if (!isInside(destDir, out)) continue;
                if (e.isDirectory()) {
                    out.mkdirs();
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                FileOutputStream fos = new FileOutputStream(out, false);
                try {
                    int n;
                    while ((n = z.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.flush();
                } finally {
                    close(fos, null);
                }
                count++;
            }
            return count;
        } catch (Throwable t) {
            return -1;
        } finally {
            try {
                if (z != null) z.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean unsevenzEntry(File f, String entry, File destDir) {
        org.apache.commons.compress.archivers.sevenz.SevenZFile z = null;
        try {
            z = org.apache.commons.compress.archivers.sevenz.SevenZFile.builder()
                    .setFile(f).get();
            org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (!e.getName().equals(entry)) continue;
                File out = new File(destDir, e.getName());
                if (!isInside(destDir, out)) return false;
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                FileOutputStream fos = new FileOutputStream(out, false);
                try {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = z.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.flush();
                } finally {
                    close(fos, null);
                }
                return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (z != null) z.close();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---- RAR ----

    private static java.util.List<String[]> rarEntries(File f) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        com.github.junrar.Archive a = null;
        try {
            a = new com.github.junrar.Archive(f);
            for (com.github.junrar.rarfile.FileHeader h : a.getFileHeaders()) {
                out.add(new String[]{h.getFileName(), String.valueOf(h.getFullUnpackSize()),
                        h.isDirectory() ? "1" : "0"});
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (a != null) a.close();
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static int unrar(File f, File destDir) {
        com.github.junrar.Archive a = null;
        int count = 0;
        try {
            if (!destDir.exists() && !destDir.mkdirs()) return -1;
            a = new com.github.junrar.Archive(f);
            for (com.github.junrar.rarfile.FileHeader h : a.getFileHeaders()) {
                File out = new File(destDir, h.getFileName());
                if (!isInside(destDir, out)) continue;
                if (h.isDirectory()) {
                    out.mkdirs();
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                FileOutputStream fos = new FileOutputStream(out, false);
                try {
                    a.extractFile(h, fos);
                    fos.flush();
                } finally {
                    close(fos, null);
                }
                count++;
            }
            return count;
        } catch (Throwable t) {
            return -1;
        } finally {
            try {
                if (a != null) a.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean unrarEntry(File f, String entry, File destDir) {
        com.github.junrar.Archive a = null;
        try {
            a = new com.github.junrar.Archive(f);
            for (com.github.junrar.rarfile.FileHeader h : a.getFileHeaders()) {
                if (!h.getFileName().equals(entry)) continue;
                File out = new File(destDir, h.getFileName());
                if (!isInside(destDir, out)) return false;
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                FileOutputStream fos = new FileOutputStream(out, false);
                try {
                    a.extractFile(h, fos);
                    fos.flush();
                } finally {
                    close(fos, null);
                }
                return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (a != null) a.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void close(OutputStream out, InputStream in) {
        try {
            if (out != null) out.close();
        } catch (Throwable ignored) {
        }
        try {
            if (in != null) in.close();
        } catch (Throwable ignored) {
        }
    }
}
