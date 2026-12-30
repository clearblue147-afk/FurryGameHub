package com.clearblue.furrygamehub.data;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.StatFs;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 应用库的「外置数据包」：主软件不再随包携带 500MB 级的 SQLite，改成独立压缩包（.fghlib，
 * 内容为 xz 流，解开就是 core.db），由用户下载后导入到私有目录。
 *
 * 设计要点：
 * 1）导入先写 *.new，校验通过才原子替换，避免半个库把原有数据顶掉；
 * 2）校验分四层：文件长度、SQLite 文件头、能否只读打开、stats.total 是否像一份真库；
 * 3）空间预检按压缩包的 2.2 倍加 200MB 余量算，宁可不导入也不写入失败留个空文件；
 * 4）进度按已读取的压缩字节算，xz 解压后体积约为压缩包的 2 倍，百分比与最终写入量基本同步。
 */
public final class LibraryPack {

    /** 应用库下载地址（浏览器打开后保存，再回软件里「从本地导入」）。 */
    public static final String REPO_URL = "https://aka.doubaocdn.com/s/hV2iZWeRtV";

    /** 低于这个体积一定不是真库，直接判损坏。 */
    private static final long MIN_LIB_BYTES = 50L * 1024 * 1024;

    public interface Progress {
        /** pct 为 -1 表示无法估算进度，只能显示已写入字节。 */
        void on(int pct, long done, long total);
    }

    private LibraryPack() {}

    public static File target(Context c) {
        return c.getDatabasePath("apps.db");
    }

    /** 私有目录里是否已经有一份可用的库。 */
    public static boolean present(Context c) {
        File f = target(c);
        return f.exists() && f.length() > MIN_LIB_BYTES / 2;
    }

    /** 剩余存储空间；拿不到时返回 -1。 */
    public static long freeBytes(Context c) {
        try {
            File d = target(c).getParentFile();
            if (d == null) return -1;
            if (!d.exists()) d.mkdirs();
            StatFs s = new StatFs(d.getAbsolutePath());
            return s.getAvailableBytes();
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 已导入库的条目数；没有库时返回 0。 */
    public static int total(Context c) {
        File f = target(c);
        if (!f.exists()) return 0;
        SQLiteDatabase d = null;
        Cursor cur = null;
        try {
            d = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            cur = d.rawQuery("SELECT v FROM stats WHERE k='total'", null);
            if (cur.moveToFirst()) return parseInt(cur.getString(0));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            if (d != null) try { d.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        }
        return 0;
    }

    public static String importUri(Context c, Uri uri, long knownPacked, Progress p) {
        ContentResolver cr = c.getContentResolver();
        InputStream in = null;
        try {
            in = cr.openInputStream(uri);
            if (in == null) return "io";
            return importStream(c, in, knownPacked, p);
        } catch (Throwable t) {
            return "io";
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        }
    }



    /**
     * 真正干活：解压到 *.new → 校验 → 原子替换。
     *
     * @return null 表示成功；否则返回错误码，界面据此给三语文案。
     */
    public static String importStream(Context c, InputStream raw0, long packedLen, Progress p) {
        File dst = target(c);
        File dir = dst.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        File tmp = new File(dst.getPath() + ".new");
        if (tmp.exists()) tmp.delete();
        /* 上次替换中途失败会留下一份 .old（整库那么大），先用这次的空间检查把它算进去 */
        dropLeftover(dst);

        long free = freeBytes(c);
        if (packedLen > 0) {
            /* 解压后大约是本包的 1.55 倍（1.22GB 的库压成 785MB 的包）；替换旧库时新旧两份会同时存在。
               以前一刀切按 2.2 倍 + 200MB 要空间，明明装得下也被挡回去了。 */
            long need = packedLen * 17 / 10 + 150L * 1024 * 1024;
            if (dst.isFile()) need += dst.length();
            if (free > 0 && free < need) {
                try { tmp.delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
                return "space";
            }
        } else if (free > 0 && free < 1300L * 1024 * 1024) {
            /* 拿不到下载长度时按最小可用空间兜底（要放下一份解压后的完整库）。 */
            try { tmp.delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            return "space";
        }

        BufferedInputStream bin = new BufferedInputStream(raw0, 1 << 16);
        boolean xz = false;
        try {
            bin.mark(8);
            byte[] magic = new byte[6];
            int got = 0;
            while (got < 6) {
                int n = bin.read(magic, got, 6 - got);
                if (n <= 0) break;
                got += n;
            }
            bin.reset();
            xz = got == 6 && (magic[0] & 0xFF) == 0xFD && magic[1] == '7' && magic[2] == 'z'
                    && magic[3] == 'X' && magic[4] == 'Z' && magic[5] == 0x00;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }

        CountingInputStream counter = new CountingInputStream(bin);
        InputStream in = counter;
        FileOutputStream out = null;
        long done = 0;
        int last = -2;
        try {
            if (xz) in = new org.tukaani.xz.XZInputStream(counter);
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (p != null) {
                    int pct = packedLen > 0
                            ? (int) Math.min(99L, counter.count() * 100L / packedLen) : -1;
                    if (pct != last) {
                        last = pct;
                        p.on(pct, done, packedLen);
                    }
                }
            }
            out.flush();
            try { out.getFD().sync(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        } catch (Throwable t) {
            try { tmp.delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            return "io";
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        }

        if (tmp.length() < MIN_LIB_BYTES) { tmp.delete(); return "short"; }
        if (!isSqlite(tmp)) { tmp.delete(); return "format"; }
        int total = totalOf(tmp);
        if (total < 1000) { tmp.delete(); return "empty"; }
        /* 再数一遍真实的条目行数：跟 stats 里写的差太多说明这份包本身不完整（解压截断、
           或者在传输路上把尾巴吃掉了），宁可报错让人重下，也别让用户以为导进来了。 */
        int rows = countOf(tmp);
        if (rows > 0 && total > 0 && rows < (int) (total * 0.9)) {
            tmp.delete();
            return "partial";
        }

        if (dst.exists() && !dst.delete()) {
            /* 删不掉旧库时先把它挪开，再放新库，避免直接覆盖写坏。 */
            File old = new File(dst.getPath() + ".old");
            try { old.delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            if (!dst.renameTo(old)) { tmp.delete(); return "replace"; }
        }
        if (!tmp.renameTo(dst)) { tmp.delete(); return "io"; }
        /* 新库已经就位，旧的备份没用了：不删的话白占一个整库的空间 */
        dropLeftover(dst);
        SharedPreferences sp = c.getSharedPreferences("fgh_db", Context.MODE_PRIVATE);
        sp.edit().putInt("ver", 0).apply();
        return null;
    }

    /**
     * 清掉库位置旁边的 .old / .new 残留。
     *
     * 只有当正式库还在的时候才删 .old——那是旧备份，留着白占一个整库的空间；
     * 万一正式库不在而 .old 在（上次「换库换到一半被杀」），就把它挪回原位，别让用户丢库。
     */
    public static void dropLeftover(File dst) {
        if (dst == null) return;
        try {
            File nw = new File(dst.getPath() + ".new");
            if (nw.isFile()) nw.delete();
            File old = new File(dst.getPath() + ".old");
            if (!old.isFile()) return;
            if (dst.isFile() && dst.length() > 0) {
                old.delete();
            } else {
                old.renameTo(dst);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
    }

    private static boolean isSqlite(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] head = new byte[16];
            int got = 0;
            while (got < 16) {
                int n = in.read(head, got, 16 - got);
                if (n <= 0) break;
                got += n;
            }
            if (got < 16) return false;
            return new String(head, "UTF-8").startsWith("SQLite format 3");
        } catch (Throwable t) {
            return false;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        }
    }

    /** 数表里真实的条目行数；表结构不对或者数不出来就返回 0（不当作错误）。 */
    private static int countOf(File f) {
        SQLiteDatabase d = null;
        Cursor cur = null;
        try {
            d = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            cur = d.rawQuery("SELECT COUNT(*) FROM apps", null);
            if (cur.moveToFirst()) return cur.getInt(0);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            if (d != null) try { d.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        }
        return 0;
    }

    private static int totalOf(File f) {
        SQLiteDatabase d = null;
        Cursor cur = null;
        try {
            d = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            cur = d.rawQuery("SELECT v FROM stats WHERE k='total'", null);
            if (cur.moveToFirst()) return parseInt(cur.getString(0));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
            if (d != null) try { d.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LibraryPack"); }
        }
        return 0;
    }

    private static int parseInt(String v) {
        try { return Integer.parseInt(v.trim()); } catch (Throwable t) { return 0; }
    }

    /** 记录读了多少压缩字节，用来估算导入进度。 */
    private static final class CountingInputStream extends FilterInputStream {
        private long n;
        CountingInputStream(InputStream in) { super(in); }
        long count() { return n; }
        @Override public int read() throws IOException {
            int b = super.read();
            if (b >= 0) n++;
            return b;
        }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            int r = super.read(b, off, len);
            if (r > 0) n += r;
            return r;
        }
        @Override public long skip(long k) throws IOException {
            long r = super.skip(k);
            if (r > 0) n += r;
            return r;
        }
    }
}
