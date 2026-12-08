package com.clearblue.perfboost;

import android.content.pm.PackageManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;

/** 所有系统级动作都从这里走：优先 Shizuku，其次本机 root，两者都没有就返回失败。 */
public final class Shell {

    public static final class Result {
        public final boolean ok;
        public final String out;
        public final String err;
        Result(boolean ok, String out, String err) {
            this.ok = ok;
            this.out = out == null ? "" : out;
            this.err = err == null ? "" : err;
        }
        public String text() {
            String s = (out + "\n" + err).trim();
            return s.length() == 0 ? "命令没有返回内容" : s;
        }
    }

    private Shell() {
    }

    public static boolean hasService() {
        try {
            return rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            return hasService() && rikka.shizuku.Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean ready() {
        return hasPermission();
    }

    public static boolean canRun() {
        return ready() || rootAvailable();
    }

    public static boolean rootAvailable() {
        return new File("/system/bin/su").exists()
                || new File("/system/xbin/su").exists()
                || new File("/sbin/su").exists();
    }

    public static void request(android.app.Activity a, int code) {
        try {
            rikka.shizuku.Shizuku.requestPermission(code);
        } catch (Throwable ignored) {
        }
    }

    public static Result run(String cmd) {
        if (hasPermission()) {
            Result r = shizuku(cmd);
            if (r != null) return r;
        }
        if (rootAvailable()) {
            Result r = root(cmd);
            if (r != null) return r;
        }
        return new Result(false, "", "没有可用的执行权限");
    }

    private static Result shizuku(String cmd) {
        try {
            Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Object proc = m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            if (proc == null) return new Result(false, "", "Shizuku 进程没有启动");
            return read(proc);
        } catch (Throwable t) {
            return new Result(false, "", "Shizuku 执行失败：" + t.getClass().getSimpleName());
        }
    }

    private static Result root(String cmd) {
        try {
            ProcessBuilder pb = new ProcessBuilder("su", "-c", cmd);
            pb.redirectErrorStream(false);
            Process p = pb.start();
            return read(p);
        } catch (Throwable t) {
            return new Result(false, "", "root 执行失败：" + t.getMessage());
        }
    }

    private static Result read(Object proc) throws Exception {
        InputStream in = (InputStream) proc.getClass().getMethod("getInputStream").invoke(proc);
        InputStream er = (InputStream) proc.getClass().getMethod("getErrorStream").invoke(proc);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        while ((n = er.read(b)) > 0) err.write(b, 0, n);
        int code = (Integer) proc.getClass().getMethod("waitFor").invoke(proc);
        return new Result(code == 0, out.toString("UTF-8"), err.toString("UTF-8"));
    }

    public static String q(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
}
