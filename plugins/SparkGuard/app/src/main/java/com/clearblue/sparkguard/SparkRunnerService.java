package com.clearblue.sparkguard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;

public class SparkRunnerService extends Service {
    public static final String ACTION_STOP = "com.clearblue.sparkguard.STOP_TASK";
    private static final String CH = "spark_run";
    private static final int NID = 91;
    public static SparkRunnerService current;
    private PowerManager.WakeLock wake;
    private AppProfile running;
    private final Handler h = new Handler();

    public static void start(Context c, TaskItem t) {
        start(c, t, t == null ? 1 : Math.max(1, t.runTimes));
    }

    public static void start(Context c, TaskItem t, int times) {
        Intent i = new Intent(c, SparkRunnerService.class);
        i.putExtra("task_id", t.id);
        i.putExtra("times", Math.max(1, times));
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    /** 系统桌面挡住时，重新拉起当前目标 App。 */
    public static void relaunch() {
        SparkRunnerService s = current;
        if (s == null || s.running == null) return;
        if (!Prefs.enabled(s)) return;
        if (!SparkAccessibilityService.hasActive()) return;
        s.launch(s.running);
    }

    /** 立即停止当前任务，不改变总开关。 */
    public static void stopCurrent() {
        SparkAccessibilityService.cancelActive("已手动停止当前任务");
        if (current != null) current.stopSelf();
    }

    /** 关闭总开关时调用：停任务、停服务、停自动发送，不留下任何后台重试。 */
    public static void stopAll(Context c) {
        Prefs.setEnabled(c, false);
        Prefs.setAuto(c, false);
        SparkAccessibilityService.cancelActive("总开关已关闭，所有识别和自动发送已暂停");
        if (current != null) current.stopSelf();
    }

    public static void finish() {
        if (current != null) current.stopSelf();
    }

    @Override public void onCreate() {
        super.onCreate();
        current = this;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "火花续期任务", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            startForeground(NID, notification("已停止"));
            stopCurrent();
            return START_NOT_STICKY;
        }
        if (!Prefs.enabled(this)) {
            startForeground(NID, notification("总开关已关闭，任务未执行"));
            stopSelf();
            return START_NOT_STICKY;
        }
        String id = intent == null ? null : intent.getStringExtra("task_id");
        TaskItem t = id == null ? null : TaskStore.find(this, id);
        if (t == null) { stopSelf(); return START_NOT_STICKY; }
        int times = intent.getIntExtra("times", Math.max(1, t.runTimes));
        running = t.profile();
        startForeground(NID, notification("正在为 " + t.contact + " 续火花"));
        if (SparkAccessibilityService.instance == null) {
            fail(t, "无障碍服务没开，无法操作界面");
            stopSelf(); return START_NOT_STICKY;
        }
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            wake = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                    | PowerManager.ACQUIRE_CAUSES_WAKEUP, "sparkguard:run");
            wake.acquire(180000);
        } catch (Throwable ignored) {}
        launch(t.profile());
        h.postDelayed(() -> {
            if (t.lastResult == null || t.lastResult.length() == 0) {
                fail(t, "超时：没有走完搜索→聊天→发送流程");
            }
            stopSelf();
        }, 180000);
        SparkAccessibilityService.begin(t, times);
        return START_NOT_STICKY;
    }

    private Notification notification(String text) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_menu_send)
                .setContentTitle("火花续期")
                .setContentText(text)
                .setOngoing(true);
        Intent stop = new Intent(this, SparkRunnerService.class).setAction(ACTION_STOP);
        android.app.PendingIntent pi = android.app.PendingIntent.getService(this, 77, stop,
                android.os.Build.VERSION.SDK_INT >= 23
                        ? android.app.PendingIntent.FLAG_IMMUTABLE
                        : 0);
        b.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel, "停止", pi).build());
        return b.build();
    }

    private void launch(AppProfile p) {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(p.pkg);
            if (i == null) { fail(null, "没有安装 " + p.name); stopSelf(); return; }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Throwable e) {
            Prefs.setStatus(this, "拉起 " + p.name + " 失败：" + e.getClass().getSimpleName()
                    + "；请确认已授予悬浮窗/后台弹出界面权限");
        }
    }

    private void fail(TaskItem t, String msg) {
        Prefs.setStatus(this, msg);
        if (t != null) TaskStore.setResult(this, t.id, msg);
    }

    @Override public void onDestroy() {
        current = null;
        running = null;
        h.removeCallbacksAndMessages(null);
        if (wake != null && wake.isHeld()) wake.release();
        SparkAccessibilityService.cancelActive("任务已结束");
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
