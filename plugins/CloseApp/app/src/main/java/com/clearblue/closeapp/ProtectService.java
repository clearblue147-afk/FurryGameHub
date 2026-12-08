package com.clearblue.closeapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

/** 保护模式看门狗：无 Root 时反复 force-stop 前台目标；有 Root 时冻结全部进程。 */
public class ProtectService extends Service {
    private static final String CHANNEL = "closeapp_protect";
    private static final int NOTIFICATION_ID = 7101;
    private volatile boolean running = true;
    private Thread worker;
    private Boolean rootChecked;
    private Boolean shizukuChecked;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        try {
            startForeground(NOTIFICATION_ID, notification());
        } catch (Throwable ignored) {
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (Protect.all(this).isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try { startForeground(NOTIFICATION_ID, notification()); } catch (Throwable ignored) {}
        if (worker == null || !worker.isAlive()) {
            worker = new Thread(this::loop, "closeapp-protect");
            worker.start();
        }
        return START_STICKY;
    }

    private void loop() {
        while (running) {
            Set<String> pkgs = Protect.all(this);
            if (pkgs.isEmpty()) break;
            String top = topPackage();
            boolean root = rootReady();
            for (String pkg : pkgs) {
                if (pkg == null || pkg.length() == 0) continue;
                if (root) {
                    freeze(pkg);
                    if (top != null && top.equals(pkg)) {
                        shell("input keyevent 3");
                    }
                } else if (top != null && top.equals(pkg)) {
                    shell("am force-stop " + q(pkg) + "; input keyevent 3");
                }
            }
            SystemClock.sleep(1200);
        }
        stopSelf();
    }

    private void freeze(String pkg) {
        String ps = processList();
        if (ps == null) return;
        for (String line : ps.split("\\n")) {
            line = line.trim();
            if (line.length() == 0 || !line.contains(pkg)) continue;
            String[] cols = line.split("\\s+");
            if (cols.length < 2) continue;
            try {
                Integer.parseInt(cols[0]);
                rootSh("kill -STOP " + cols[0]);
            } catch (Throwable ignored) {}
        }
    }

    private String processList() {
        String ps = rootSh("ps -A -o PID,NAME");
        if (ps == null || ps.trim().length() == 0 || ps.contains("Unknown option") || ps.contains("bad")) {
            ps = rootSh("ps -A");
        }
        return ps;
    }

    private String topPackage() {
        String out = shell("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 3");
        if (out == null) return null;
        Matcher m = Pattern.compile("([A-Za-z0-9_.]+)/").matcher(out);
        while (m.find()) {
            String p = m.group(1);
            if (!p.equals(getPackageName()) && !p.startsWith("android")
                    && !p.startsWith("com.android.systemui")) return p;
        }
        return null;
    }

    private boolean rootReady() {
        if (rootChecked == null) rootChecked = rootSh("id").contains("uid=0");
        return rootChecked;
    }

    private boolean shizukuReady() {
        if (shizukuChecked != null && shizukuChecked) return true;
        try {
            shizukuChecked = Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { shizukuChecked = false; }
        return shizukuChecked;
    }

    private String shell(String cmd) {
        return shizukuReady() ? sh(cmd) : rootSh(cmd);
    }

    private String sh(String cmd) {
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Object proc = m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            if (proc == null) return null;
            InputStream in = (InputStream) proc.getClass().getMethod("getInputStream").invoke(proc);
            InputStream err = (InputStream) proc.getClass().getMethod("getErrorStream").invoke(proc);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            while ((n = err.read(buf)) > 0) bos.write(buf, 0, n);
            proc.getClass().getMethod("waitFor").invoke(proc);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private String rootSh(String cmd) {
        Process proc = null;
        try {
            proc = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            InputStream in = proc.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            proc.waitFor(12, TimeUnit.SECONDS);
            return bos.toString("UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            if (proc != null) try { proc.destroy(); } catch (Throwable ignored) {}
        }
    }

    private String q(String s) { return "'" + s.replace("'", "'\\''") + "'"; }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "关闭应用 · 保护模式",
                NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("拦截被保护应用的后台与启动行为");
        nm.createNotificationChannel(ch);
    }

    private Notification notification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return b.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("关闭应用 · 保护模式")
                .setContentText("正在拦截 " + Protect.all(this).size() + " 个应用")
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }

    @Override public void onDestroy() {
        running = false;
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
