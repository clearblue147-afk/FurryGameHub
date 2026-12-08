package com.clearblue.wifiscreen;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * App 观看端小窗：悬浮在任意页面，退出应用/划掉后台后由前台服务继续显示。
 * 画面按共享端横竖屏比例自动适配，右下角可拖动缩放。
 */
public class OverlayViewerService extends Service {
    public static final String ACTION_STOP = "com.clearblue.wifiscreen.OVERLAY_STOP";
    private static final String CHANNEL = "wifi_screen_overlay";
    private static final int NOTIFY_ID = 0x5702;

    private WindowManager wm;
    private FrameLayout root;
    private MjpegView video;
    private View topBar, resize;
    private WindowManager.LayoutParams lp;
    private String streamUrl;
    private boolean secure;
    private int screenW, screenH;
    private float downX, downY;
    private int startW, startH, startX, startY;
    private boolean added;
    private float aspect = 9f / 16f; // width / height

    public static void start(Context c, String base, String token, boolean secure, String room) {
        Intent i = new Intent(c, OverlayViewerService.class);
        i.putExtra("url", base + "/stream?token=" + token);
        i.putExtra("secure", secure);
        i.putExtra("room", room == null ? "" : room);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    private void makeChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "共享屏幕小窗", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private Notification notification() {
        Intent open = new Intent(this, ViewerActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 3, open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent stop = new Intent(this, OverlayViewerService.class).setAction(ACTION_STOP);
        PendingIntent sp = PendingIntent.getService(this, 4, stop,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("WIFI 共享屏幕小窗")
                .setContentText("小窗正在显示，点按可回到观看页")
                .setOngoing(true)
                .setContentIntent(pi)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel, "关闭小窗", sp).build());
        return b.build();
    }

    @Override public void onCreate() {
        super.onCreate();
        makeChannel();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFY_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFY_ID, notification());
            }
        } catch (Throwable ignored) { }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        streamUrl = intent.getStringExtra("url");
        secure = intent.getBooleanExtra("secure", false);
        String room = intent.getStringExtra("room");
        if (streamUrl == null || streamUrl.isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Tr.toast(this, "请先授予悬浮窗权限", Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        show(room);
        return START_STICKY;
    }

    private void show(String room) {
        if (added) return;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm == null) { stopSelf(); return; }
        screenW = getResources().getDisplayMetrics().widthPixels;
        screenH = getResources().getDisplayMetrics().heightPixels;
        int w = Math.round(Math.min(screenW, screenH) * 0.66f);
        int h = Math.round(w * 16f / 9f);
        if (h > screenH * 0.55f) { h = Math.round(screenH * 0.55f); w = Math.round(h * aspect); }
        startW = w; startH = h;

        root = new FrameLayout(this);
        root.setBackground(round(0xF5FFFFFF, 14));
        root.setClipToOutline(true);

        video = new MjpegView(this);
        FrameLayout.LayoutParams vp = new FrameLayout.LayoutParams(-1, -1);
        vp.topMargin = dp(30);
        root.addView(video, vp);
        video.setOnFrameSizeListener((fw, fh) -> {
            if (fw <= 0 || fh <= 0) return;
            aspect = fw / (float) fh;
            applyAspect();
        });
        video.start(streamUrl);

        topBar = new View(this);
        topBar.setBackgroundColor(0xF2FFFFFF);
        root.addView(topBar, new FrameLayout.LayoutParams(-1, dp(30), Gravity.TOP));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(dp(10), 0, dp(4), 0);
        TextView title = new TrTextView(this);
        title.setText("共享屏 " + (room == null ? "" : "· " + room));
        title.setTextColor(0xFF0B1A16);
        title.setTextSize(11);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        TextView close = new TrTextView(this);
        close.setText("×");
        close.setTextColor(0xFF0B1A16);
        close.setTextSize(20);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(10), 0, dp(10), 0);
        close.setOnClickListener(v -> stopSelf());
        titleRow.addView(close, new LinearLayout.LayoutParams(dp(42), -1));
        root.addView(titleRow, new FrameLayout.LayoutParams(-1, dp(30), Gravity.TOP));

        resize = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xCC16B98C);
        g.setCornerRadius(dp(6));
        resize.setBackground(g);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM | Gravity.RIGHT);
        rp.rightMargin = dp(6); rp.bottomMargin = dp(6);
        root.addView(resize, rp);
        resize.setOnTouchListener(this::onResize);

        lp = new WindowManager.LayoutParams(w, h,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = Math.max(0, (screenW - w) / 2);
        lp.y = Math.max(dp(30), (screenH - h) / 3);
        if (secure) lp.flags |= WindowManager.LayoutParams.FLAG_SECURE;
        try {
            wm.addView(root, lp);
            added = true;
        } catch (Throwable t) {
            Tr.toast(this, "小窗创建失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
            stopSelf();
        }
        topBar.setOnTouchListener(this::onDrag);
    }

    private void applyAspect() {
        if (!added || root == null || lp == null) return;
        int w = lp.width;
        int h = Math.round(w / Math.max(0.2f, Math.min(3f, aspect)));
        int maxH = Math.round(screenH * 0.72f);
        if (h > maxH) { h = maxH; w = Math.round(h * aspect); }
        if (h < dp(100)) h = dp(100);
        lp.width = Math.max(dp(120), w);
        lp.height = h;
        try { wm.updateViewLayout(root, lp); } catch (Throwable ignored) {}
    }

    private boolean onDrag(View v, MotionEvent e) {
        if (lp == null) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX(); downY = e.getRawY();
                startX = lp.x; startY = lp.y;
                return true;
            case MotionEvent.ACTION_MOVE:
                lp.x = startX + Math.round(e.getRawX() - downX);
                lp.y = startY + Math.round(e.getRawY() - downY);
                clamp();
                try { wm.updateViewLayout(root, lp); } catch (Throwable ignored) {}
                return true;
        }
        return false;
    }

    private boolean onResize(View v, MotionEvent e) {
        if (lp == null) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX(); downY = e.getRawY();
                startW = lp.width; startH = lp.height;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getRawX() - downX;
                float dy = e.getRawY() - downY;
                int w = Math.max(dp(120), startW + Math.round(dx));
                int h = Math.max(dp(80), startH + Math.round(dy));
                if (Math.abs(dx) > Math.abs(dy)) h = Math.round(w / Math.max(0.2f, aspect));
                else w = Math.round(h * aspect);
                lp.width = Math.min(w, screenW);
                lp.height = Math.min(h, screenH);
                clamp();
                try { wm.updateViewLayout(root, lp); } catch (Throwable ignored) {}
                return true;
        }
        return false;
    }

    private void clamp() {
        if (lp.x < 0) lp.x = 0;
        if (lp.y < 0) lp.y = 0;
        if (lp.x + lp.width > screenW) lp.x = Math.max(0, screenW - lp.width);
        if (lp.y + lp.height > screenH) lp.y = Math.max(0, screenH - lp.height);
    }

    private int dp(float v) { return Ui.dp(this, v); }
    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    @Override public void onDestroy() {
        if (video != null) video.stop();
        if (added && wm != null && root != null) {
            try { wm.removeView(root); } catch (Throwable ignored) {}
        }
        added = false;
        try { stopForeground(true); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
