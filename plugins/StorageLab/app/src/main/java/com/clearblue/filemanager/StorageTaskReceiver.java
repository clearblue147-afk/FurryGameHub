package com.clearblue.storagelab;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 真实执行存储计划任务；不伪造成功，TRIM 无 root 时写失败日志。 */
public class StorageTaskReceiver extends BroadcastReceiver {
    public static final String ACTION = "FGH_STORAGE_TASK";

    @Override public void onReceive(final Context c, final Intent i) {
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try { handle(c, i); } catch (Throwable ignored) { } finally { pending.finish(); }
        }, "fgh-storage-task").start();
    }

    private void handle(Context c, Intent i) {
        String action = i == null ? null : i.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) { reschedule(c); return; }
        if (!ACTION.equals(action)) return;
        String task = c.getSharedPreferences("storage_manager", Context.MODE_PRIVATE).getString("schedule_task", "health");
        StringBuilder log = new StringBuilder();
        log.append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append("  ").append(task).append("\n");
        if ("trim".equals(task)) {
            StorageProbe.RootResult r = StorageProbe.rootTimed("fstrim -v /data 2>&1", 180);
            log.append(r.ok ? "TRIM 完成\n" : "TRIM 失败（需要 root）\n").append(r.output).append("\n");
        } else if ("cache".equals(task)) {
            long n = wipe(c.getCacheDir());
            log.append("已清理应用缓存：").append(StorageProbe.fmtBytes(n)).append("\n");
        } else {
            for (StorageProbe.Volume v : StorageProbe.volumes(c)) {
                log.append(v.label).append("  ").append(v.fs).append("  ").append(StorageProbe.fmtBytes(v.total))
                        .append("  可用 ").append(StorageProbe.fmtBytes(v.free)).append("\n");
            }
            for (File d : new File("/sys/block").listFiles() == null ? new File[0] : new File("/sys/block").listFiles()) {
                for (String k : new String[]{"device/life_time", "device/pre_eol_info", "device/percentage_used"}) {
                    String v = read(new File(d, k));
                    if (!v.isEmpty()) log.append(d.getName()).append(" ").append(k).append("  ").append(v).append("\n");
                }
            }
        }
        try {
            File dir = c.getExternalFilesDir(null);
            if (dir == null) dir = c.getFilesDir();
            File f = new File(dir, "storage-task.log");
            try (FileOutputStream os = new FileOutputStream(f, true)) { os.write(log.toString().getBytes("UTF-8")); }
        } catch (Throwable ignored) {}
        reschedule(c);
    }

    private void reschedule(Context c) {
        int hours = c.getSharedPreferences("storage_manager", Context.MODE_PRIVATE).getInt("schedule_hours", 0);
        if (hours <= 0) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, StorageTaskReceiver.class).setAction(ACTION);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long ms = hours * 3600000L;
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, ms, pi);
    }

    private static long wipe(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) { long n = f.length(); f.delete(); return n; }
        long n = 0; File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) n += wipe(x);
        return n;
    }

    private static String read(File f) {
        try { return new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8").trim(); } catch (Throwable e) { return ""; }
    }
}
