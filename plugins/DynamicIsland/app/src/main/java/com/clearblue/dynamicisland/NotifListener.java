package com.clearblue.dynamicisland;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

/**
 * 读取「通知」与「当前播放的音乐」用的监听服务。
 * 只有在系统设置里给本插件打开「通知使用权」之后才会收到回调；
 * 没授权时灵动岛照样能用，只是没有通知与音乐这两条实时活动。
 */
public class NotifListener extends NotificationListenerService {

    private static NotifListener alive;
    private static String lastTitle = "";
    private static String lastText = "";
    private static String lastKey = "";
    private static String lastPkg = "";
    private static boolean lastMedia = false;
    private static PendingIntent lastIntent;
    private static long lastAt = 0L;
    /** 同一个应用连发几条：岛上合并成「应用 · N 条」。 */
    private static final java.util.HashMap<String, Integer> COUNTS =
            new java.util.HashMap<String, Integer>();

    @Override
    public void onListenerConnected() {
        alive = this;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg != null && (pkg.equals(getPackageName())
                || pkg.equals("android")
                || pkg.equals("com.android.systemui"))) return;
        Notification n = sbn.getNotification();
        if (n == null) return;
        boolean media = isMedia(n);
        String fTitle = text(n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_TITLE));
        String fText = text(n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_TEXT));
        // 通知过滤只挡非媒体通知，音乐与通话永远不被误伤
        if (!media && Prefs.notifBlocked(this, pkg, fTitle + " " + fText)) return;
        lastMedia = media;
        lastTitle = fTitle;
        lastText = fText;
        if (lastTitle.length() == 0) lastTitle = pkg == null ? "" : pkg;
        lastPkg = pkg == null ? "" : pkg;
        lastKey = sbn.getKey();
        lastIntent = n.contentIntent;
        lastActions = n.actions;
        lastAt = System.currentTimeMillis();
        int c = 1;
        if (pkg != null) {
            Integer old = COUNTS.get(pkg);
            c = old == null ? 1 : old + 1;
            COUNTS.put(pkg, c);
        }
        lastCount = c;

        // 先自己接住：把系统通知栏那条撤掉，只留岛上的卡片；
        // 没有权限/系统不允许撤的时候这里会抛异常，那就什么都不做，等于放行。
        // 媒体类通知不能拦：拦掉会让某些播放器丢前台服务，音乐会话直接断
        if (!media && Prefs.interceptNotif(this)) {
            try {
                cancelNotification(sbn.getKey());
            } catch (Throwable ignored) {
            }
        }
    }

    private String text(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    private static boolean isMedia(Notification n) {
        if (n == null) return false;
        try {
            if (n.category != null && Notification.CATEGORY_TRANSPORT.equals(n.category.toString())) {
                return true;
            }
            if (n.extras != null && n.extras.getParcelable("android.mediaSession") != null) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 当前最新一条通知是不是媒体通知。只有媒体通知才允许被当成音乐兜底。 */
    public static boolean lastIsMedia() {
        return lastMedia;
    }

    /** 这条通知看起来是不是一通正在进行的语音/视频通话。 */
    private static boolean looksLikeCall(Notification n) {
        if (n == null) return false;
        try {
            if (n.category != null && Notification.CATEGORY_CALL.equals(n.category.toString())) {
                return true;
            }
            String title = n.extras == null ? "" : textOf(n.extras.getCharSequence(Notification.EXTRA_TITLE));
            String body = n.extras == null ? "" : textOf(n.extras.getCharSequence(Notification.EXTRA_TEXT));
            String all = (title + " " + body).toLowerCase(java.util.Locale.ROOT);
            if (all.contains("已结束") || all.contains("未接") || all.contains("已取消")
                    || all.contains("ended") || all.contains("missed")) return false;
            String[] words = {"语音通话", "视频通话", "通话中", "来电", "正在呼叫",
                    "calling", "in call", "voice call", "video call", "ringing", "call from"};
            for (String w : words) {
                if (all.contains(w)) return true;
            }
            if (n.actions != null) {
                for (Notification.Action a : n.actions) {
                    if (a == null || a.title == null) continue;
                    String t = a.title.toString().toLowerCase(java.util.Locale.ROOT);
                    if (t.contains("接听") || t.contains("挂断") || t.contains("拒绝")
                            || t.contains("answer") || t.contains("hang up")
                            || t.contains("decline")) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 系统通知栏里是否有正在进行的通话（含第三方语音/视频通话）。 */
    public static boolean hasActiveCall(Context c) {
        if (alive == null) return false;
        try {
            StatusBarNotification[] arr = alive.getActiveNotifications();
            if (arr == null) return false;
            for (StatusBarNotification sbn : arr) {
                if (sbn == null) continue;
                if (looksLikeCall(sbn.getNotification())) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 这个应用现在有没有一条真正的媒体通知；用来把加速器、通话这类假媒体会话挡掉。 */
    public static boolean hasMediaNotificationFor(Context c, String pkg) {
        if (alive == null || pkg == null) return false;
        try {
            StatusBarNotification[] arr = alive.getActiveNotifications();
            if (arr == null) return false;
            for (StatusBarNotification sbn : arr) {
                if (sbn == null || !pkg.equals(sbn.getPackageName())) continue;
                if (isMedia(sbn.getNotification())) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static String textOf(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null && sbn.getKey().equals(lastKey)) lastAt = 0L;
    }

    private static int lastCount = 1;
    private static Notification.Action[] lastActions;

    public static int count(String pkg) {
        Integer c = pkg == null ? null : COUNTS.get(pkg);
        return c == null ? 0 : c;
    }

    public static boolean sendActionLike(Context c, String... keys) {
        if (lastActions == null) return false;
        for (Notification.Action a : lastActions) {
            if (a == null || a.title == null) continue;
            String t = a.title.toString().toLowerCase();
            for (String k : keys) {
                if (t.contains(k)) {
                    try {
                        if (a.actionIntent != null) {
                            a.actionIntent.send();
                            return true;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return false;
    }

    public static int currentCount() {
        return lastCount;
    }

    public static void resetCount() {
        COUNTS.clear();
        lastCount = 0;
    }

    // ---------- 给灵动岛用的读取接口 ----------

    public static boolean granted(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 27) {
                String flat = Settings.Secure.getString(c.getContentResolver(),
                        "enabled_notification_listeners");
                if (TextUtils.isEmpty(flat)) return false;
                ComponentName me = new ComponentName(c, NotifListener.class);
                return flat.contains(me.flattenToString());
            }
            String flat = Settings.Secure.getString(c.getContentResolver(),
                    "enabled_notification_listeners");
            return flat != null && flat.contains(c.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasFresh(Context c) {
        return granted(c) && System.currentTimeMillis() - lastAt < 8000;
    }

    /** 通知来自哪个应用，用来取它真正的图标。 */
    public static String pkg() {
        return lastPkg;
    }

    /** 通知来源应用的显示名，用在弹窗标题「来自 XX」。 */
    public static String appLabel(Context c) {
        if (lastPkg.length() == 0) return "";
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            android.content.pm.ApplicationInfo ai =
                    pm.getApplicationInfo(lastPkg, 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Throwable t) {
            return lastPkg;
        }
    }

    public static android.graphics.drawable.Drawable icon(Context c) {
        if (lastPkg.length() == 0) return null;
        try {
            return c.getPackageManager().getApplicationIcon(lastPkg);
        } catch (Throwable t) {
            return null;
        }
    }

    public static String title(Context c) {
        return lastTitle;
    }

    public static String text(Context c) {
        return lastText;
    }

    public static String shortText(Context c) {
        String s = lastTitle;
        return s.length() > 8 ? s.substring(0, 8) + "…" : s;
    }

    public static void openLatest(Context c) {
        try {
            if (lastIntent != null) lastIntent.send();
        } catch (Throwable ignored) {
        }
    }

    public static void dismissLatest(Context c) {
        try {
            if (alive != null && lastKey.length() > 0) alive.cancelNotification(lastKey);
        } catch (Throwable ignored) {
        }
        lastAt = 0L;
    }

    /** 跳到系统的「通知使用权」页面。 */
    public static void openSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) {
        }
    }
}
