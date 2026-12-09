package com.clearblue.homedeck;

import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 通知角标：只统计在用通知，按包名聚合；用户需在系统"通知使用权"里授权。
 */
public class BadgeService extends NotificationListenerService {

    private static final Map<String, Set<String>> ids = new HashMap<>();
    static Runnable listener;

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        try {
            StatusBarNotification[] active = getActiveNotifications();
            ids.clear();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    if (!acceptable(sbn)) continue;
                    add(sbn);
                }
            }
        } catch (Throwable ignored) {
        }
        notifyChanged();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!acceptable(sbn)) return;
        add(sbn);
        notifyChanged();
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        ids.clear();
        notifyChanged();
    }

    /** 权限被关或监听断掉时清掉旧计数，避免角标停在以前的数字。 */
    static void prune(Context c) {
        if (!enabled(c)) {
            ids.clear();
            notifyChanged();
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        Set<String> set = ids.get(sbn.getPackageName());
        if (set == null) return;
        set.remove(key(sbn));
        if (set.isEmpty()) ids.remove(sbn.getPackageName());
        notifyChanged();
    }

    private boolean acceptable(StatusBarNotification sbn) {
        if (sbn == null) return false;
        if ((sbn.getNotification().flags & android.app.Notification.FLAG_ONGOING_EVENT) != 0) {
            // 常驻通知（播放器、下载）不计入角标
            return false;
        }
        return true;
    }

    private void add(StatusBarNotification sbn) {
        Set<String> set = ids.get(sbn.getPackageName());
        if (set == null) {
            set = new HashSet<>();
            ids.put(sbn.getPackageName(), set);
        }
        set.add(key(sbn));
    }

    private String key(StatusBarNotification sbn) {
        return String.valueOf(sbn.getId()) + "/" + (sbn.getTag() == null ? "" : sbn.getTag());
    }

    private static void notifyChanged() {
        final Runnable r = listener;
        if (r != null) r.run();
    }

    static int count(String pkg) {
        Set<String> set = ids.get(pkg);
        return set == null ? 0 : set.size();
    }

    /** 系统里是否已勾选本应用的通知使用权。 */
    static boolean enabled(Context c) {
        try {
            String flat = Settings.Secure.getString(c.getContentResolver(),
                    "enabled_notification_listeners");
            if (TextUtils.isEmpty(flat)) return false;
            return flat.contains(c.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    static void openSettings(Context c) {
        try {
            c.startActivity(new android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            try {
                c.startActivity(new android.content.Intent(Settings.ACTION_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable ignored) {
            }
        }
    }
}
