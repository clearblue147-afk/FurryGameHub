package com.clearblue.homedeck;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import java.util.List;

/**
 * 桌面崩溃守护。
 *
 * 桌面一旦崩了：立刻记下崩溃、把自己强行停掉（kill 本进程），
 * 并发一个 10 秒后的闹钟；闹钟在 :guard 进程里醒来，尝试重新拉起桌面。
 * 重试次数超过 10 次就把自己的 HOME 组件禁用掉，让系统自动退回手机自带桌面，
 * 同时发一条通知说明情况；用户再点桌面图标时由 ShortcutActivity 重新启用。
 */
final class CrashGuard {

    private static final String TAG = "HomeDeckGuard";
    private static final String PREF = "guard";
    private static final int MAX_RETRY = 10;
    private static final long RETRY_GAP = 10_000L;
    private static final int REQ_RETRY = 1001;
    private static final String CHANNEL = "desk_guard";

    private CrashGuard() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------ 安装

    static void install(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    onCrash(app, e);
                } catch (Throwable ignored) {
                }
                if (prev != null) {
                    prev.uncaughtException(t, e);
                } else {
                    Process.killProcess(Process.myPid());
                    System.exit(10);
                }
            }
        });
    }

    /** 崩溃现场：记录 + 安排 10 秒后重试 + 把自己强行停掉。 */
    private static void onCrash(Context app, Throwable e) {
        Log.e(TAG, "desktop crashed", e);
        sp(app).edit()
                .putBoolean("pending", true)
                .putLong("lastCrash", System.currentTimeMillis())
                .apply();
        schedule(app, RETRY_GAP);
        // 主动结束本进程，等价于"强行停止"，避免半死状态卡住系统
        Process.killProcess(Process.myPid());
    }

    private static void schedule(Context c, long delayMs) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, GuardReceiver.class);
        i.setAction(GuardReceiver.ACTION_RETRY);
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_RETRY, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long at = System.currentTimeMillis() + delayMs;
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (Throwable t) {
            try {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            } catch (Throwable ignored) {
            }
        }
    }

    static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_RETRY,
                new Intent(c, GuardReceiver.class).setAction(GuardReceiver.ACTION_RETRY),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    /** 闹钟醒来后的一次恢复尝试：先计数，超了就退回系统桌面。 */
    static void handleRetry(Context c) {
        SharedPreferences p = sp(c);
        if (p.getBoolean("safe", false)) return;
        int attempts = p.getInt("attempts", 0) + 1;
        p.edit().putInt("attempts", attempts).apply();
        if (attempts > MAX_RETRY) {
            Log.e(TAG, "retry limit reached, falling back to system launcher");
            escalate(c, attempts);
            return;
        }
        Intent i = new Intent(c, DesktopActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            c.startActivity(i);
        } catch (Throwable t) {
            // 后台启动被拦时，用一条通知让用户点一下就能回去
            notifyUser(c, c.getString(R.string.guard_notify_retry));
        }
        schedule(c, RETRY_GAP);
    }

    /** 连续 10 次都没救回来：禁用自己的 HOME 组件，让系统自己退回原桌面。 */
    private static void escalate(Context c, int attempts) {
        sp(c).edit()
                .putBoolean("safe", true)
                .putBoolean("pending", false)
                .putInt("attempts", 0)
                .putInt("safeAt", attempts)
                .apply();
        disableHome(c);
        startSystemLauncher(c);
        notifyUser(c, c.getString(R.string.guard_notify_fallback));
    }

    /** 桌面正常跑起来一段时间后调用：清零重试计数并撤销闹钟。 */
    static void markHealthy(Context c) {
        sp(c).edit().putInt("attempts", 0).putBoolean("pending", false).apply();
        cancel(c);
    }

    static boolean safeMode(Context c) {
        return sp(c).getBoolean("safe", false);
    }

    static void clearSafe(Context c) {
        sp(c).edit().putBoolean("safe", false).putInt("attempts", 0).putBoolean("pending", false).apply();
        enableHome(c);
    }

    static int attempts(Context c) {
        return sp(c).getInt("attempts", 0);
    }

    /** 进入安全模式时的重试次数，给提示文案用。 */
    static int lastAttempts(Context c) {
        return sp(c).getInt("safeAt", MAX_RETRY + 1);
    }

    // ------------------------------------------------------------ 组件开关

    private static ComponentName homeComponent(Context c) {
        return new ComponentName(c.getPackageName(), DesktopActivity.class.getName());
    }

    private static void disableHome(Context c) {
        try {
            c.getPackageManager().setComponentEnabledSetting(homeComponent(c),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        } catch (Throwable t) {
            Log.e(TAG, "disable home failed", t);
        }
    }

    static void enableHome(Context c) {
        try {
            c.getPackageManager().setComponentEnabledSetting(homeComponent(c),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        } catch (Throwable t) {
            Log.e(TAG, "enable home failed", t);
        }
    }

    // ------------------------------------------------------------ 退回系统桌面

    /** 找出系统里除自己之外的桌面并打开，让用户立刻有桌面可用。 */
    static boolean startSystemLauncher(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        List<ResolveInfo> list = pm.queryIntentActivities(home, 0);
        ResolveInfo best = null;
        for (ResolveInfo ri : list) {
            if (ri.activityInfo == null) continue;
            if (c.getPackageName().equals(ri.activityInfo.packageName)) continue;
            String pkg = ri.activityInfo.packageName.toLowerCase();
            if (best == null) best = ri;
            if (pkg.contains("launcher") || pkg.contains("home") || pkg.contains("desktop")) {
                best = ri;
                break;
            }
        }
        if (best == null) return false;
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_HOME);
        i.setComponent(new ComponentName(best.activityInfo.packageName, best.activityInfo.name));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "start system launcher failed", t);
            return false;
        }
    }

    // ------------------------------------------------------------ 通知

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL,
                    c.getString(R.string.guard_channel), NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription(c.getString(R.string.guard_channel_desc));
            nm.createNotificationChannel(ch);
        }
    }

    static void notifyUser(Context c, String text) {
        try {
            ensureChannel(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent i = new Intent(c, ShortcutActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 1002, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CHANNEL)
                    : new Notification.Builder(c);
            b.setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(c.getString(R.string.app_name))
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setAutoCancel(true);
            nm.notify(1003, b.build());
        } catch (Throwable t) {
            Log.e(TAG, "notify failed", t);
        }
    }

    @SuppressWarnings("unused")
    private static boolean isRunning(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return false;
        List<ActivityManager.RunningAppProcessInfo> ps = am.getRunningAppProcesses();
        if (ps == null) return false;
        for (ActivityManager.RunningAppProcessInfo p : ps) {
            if (p.processName != null && p.processName.startsWith(c.getPackageName())) return true;
        }
        return false;
    }
}
