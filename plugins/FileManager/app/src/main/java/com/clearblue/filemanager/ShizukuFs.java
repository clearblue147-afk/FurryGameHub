package com.clearblue.filemanager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 通过 Shizuku 的 shell 把 Android/data 做成文件管理器能直接列出来的目录。 */
public final class ShizukuFs {

    /** 普通 File 读不到 Android/data，这个子类只借用路径，目录/大小标记由 shell 回填。 */
    public static final class Entry extends File {
        public final boolean directory;
        public final long size;
        public final long modified;

        Entry(String path, boolean directory, long size, long modified) {
            super(path);
            this.directory = directory;
            this.size = size;
            this.modified = modified;
        }

        @Override public boolean isDirectory() { return directory; }
        @Override public boolean isFile() { return !directory; }
        @Override public boolean exists() { return true; }
        @Override public long length() { return size; }
        @Override public long lastModified() { return modified; }
        @Override public boolean canRead() { return true; }
        @Override public File getParentFile() {
            return new File(getAbsolutePath()).getParentFile();
        }
    }

    public static boolean ready() {
        try {
            return rikka.shizuku.Shizuku.pingBinder()
                    && rikka.shizuku.Shizuku.checkSelfPermission()
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Android/data 及它下面的子目录才走 shell，其它路径仍然用普通 File。 */
    public static boolean inside(File f) {
        if (f == null) return false;
        String root = Files.root() == null ? "/storage/emulated/0" : Files.root().getAbsolutePath();
        return f.getAbsolutePath().startsWith(root + "/Android/data");
    }

    public static List<File> list(File dir) {
        List<File> out = new ArrayList<>();
        String path = dir.getAbsolutePath();
        String cmd = "cd " + q(path) + " 2>/dev/null && for n in *; do "
                + "if [ -d \"$n\" ]; then echo \"D|0|0|$n\"; "
                + "else echo \"F|$(stat -c %s \"$n\" 2>/dev/null)|$(stat -c %Y \"$n\" 2>/dev/null)|$n\"; fi; done";
        String s = sh(cmd);
        if (s == null) return out;
        for (String line : s.split("\n")) {
            if (line.length() < 2) continue;
            String[] p = line.split("\\|", 4);
            if (p.length < 4) continue;
            try {
                boolean d = "D".equals(p[0]);
                long size = Long.parseLong(p[1]);
                long time = Long.parseLong(p[2]) * 1000L;
                out.add(new Entry(path + "/" + p[3], d, size, time));
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 用 shell 读出字节，写到本应用缓存，交给编辑/播放/解压页面正常打开。 */
    public static boolean copyTo(File src, File dst) {
        try {
            java.lang.reflect.Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            String[] argv = {"sh", "-c", "cat " + q(src.getAbsolutePath())};
            Object proc = m.invoke(null, argv, null, null);
            if (proc == null) return false;
            InputStream in = (InputStream) proc.getClass().getMethod("getInputStream").invoke(proc);
            FileOutputStream out = new FileOutputStream(dst);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            proc.getClass().getMethod("waitFor").invoke(proc);
            return dst.length() > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String sh(String cmd) {
        try {
            java.lang.reflect.Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            String[] argv = {"sh", "-c", cmd};
            Object proc = m.invoke(null, argv, null, null);
            if (proc == null) return null;
            InputStream in = (InputStream) proc.getClass()
                    .getMethod("getInputStream").invoke(proc);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            proc.getClass().getMethod("waitFor").invoke(proc);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    public static String q(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
}
