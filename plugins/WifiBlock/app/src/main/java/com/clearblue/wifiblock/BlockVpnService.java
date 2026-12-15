package com.clearblue.wifiblock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import java.io.FileInputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用本地 VPN 的“允许名单”实现按应用断网：
 * 未选中的应用走正常网络；被选中的应用流量进入本 VPN 后被丢弃，WiFi/流量都无法联网。
 * 不修改系统 WiFi 开关，因此不会影响其他应用。
 */
public class BlockVpnService extends VpnService {
    public static final String ACTION_START = "com.clearblue.wifiblock.START";
    public static final String ACTION_STOP = "com.clearblue.wifiblock.STOP";
    public static final String ACTION_RELOAD = "com.clearblue.wifiblock.RELOAD";
    private static final String CH = "wifi_block";
    private static final int NID = 77;

    private ParcelFileDescriptor tun;
    private Thread pump;
    /** 只有 establish() 真的返回了 tun，才算断网生效；开关键不能只信 prefs。 */
    private static volatile boolean established;

    public static boolean isEstablished() { return established; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String act = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(act)) {
            closeTunnel();
            BlockStore.setRunning(this, false);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        startForegroundCompat();
        if (ACTION_RELOAD.equals(act)) closeTunnel();
        if (tun != null) return START_STICKY;
        try {
            tun = buildTunnel();
            if (tun == null) { established = false; stopSelf(); return START_NOT_STICKY; }
            established = true;
            BlockStore.setRunning(this, true);
            pump = new Thread(this::pump, "vpn-block");
            pump.start();
        } catch (Throwable t) {
            stopSelf();
        }
        return START_STICKY;
    }

    private ParcelFileDescriptor buildTunnel() {
        Set<String> blocked = BlockStore.blocked(this);
        Builder b = new Builder();
        b.setSession("FGH 按应用断网");
        b.addAddress("10.10.0.2", 24);
        b.addRoute("0.0.0.0", 0);
        try {
            b.addAddress("fd00:1:2:3::2", 64);
            b.addRoute("::", 0);
        } catch (Throwable ignored) {}
        b.setBlocking(true);
        int added = 0;
        for (String pkg : blocked) {
            if (pkg == null || pkg.length() == 0) continue;
            if (pkg.equals(getPackageName())) continue;
            try {
                b.addAllowedApplication(pkg);
                added++;
            } catch (Throwable ignored) {}
        }
        // 只有把“被勾选应用”加入允许名单，它们的流量才会进入本地 VPN 并被丢弃；
        // 未勾选应用不在名单里，直接走系统网络，不会被误伤。
        if (added == 0) return null;
        return b.establish();
    }

    private void pump() {
        try {
            FileInputStream in = new FileInputStream(tun.getFileDescriptor());
            byte[] buf = new byte[16384];
            while (!Thread.currentThread().isInterrupted()) {
                int n = in.read(buf);
                if (n < 0) break;
                // 被阻断应用的数据包到这里直接丢弃；允许名单内的应用不会进入这条通道。
            }
        } catch (Throwable ignored) {}
    }

    private void closeTunnel() {
        established = false;
        try { if (tun != null) tun.close(); } catch (Throwable ignored) {}
        tun = null;
        if (pump != null) pump.interrupt();
        pump = null;
    }

    private void startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "按应用断网",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Intent stop = new Intent(this, BlockVpnService.class).setAction(ACTION_STOP);
        PendingIntent pi = PendingIntent.getService(this, 3, stop,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_menu_close_clear_cancel)
                .setContentTitle("已开启按应用断网")
                .setContentText("被勾选的应用无法使用 WiFi / 移动数据；点此停止")
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止", pi);
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NID, n);
        }
    }

    @Override public void onRevoke() {
        closeTunnel();
        BlockStore.setRunning(this, false);
        stopSelf();
        super.onRevoke();
    }

    @Override public void onDestroy() {
        closeTunnel();
        BlockStore.setRunning(this, false);
        super.onDestroy();
    }
}
