package com.clearblue.dynamicisland;

import android.graphics.Canvas;
import android.media.AudioManager;
import android.graphics.Paint;
import android.view.View;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 灵动岛的常驻服务：在屏幕顶部放一颗悬浮的小胶囊，跟着电量、计时器、音乐、通知、来电变形。
 * 位置、尺寸、颜色全听用户在设置页里的选择——设置页那一行「上下位置」就是给刘海 / 挖孔让路的。
 */
public class IslandService extends Service implements IslandPill.Host {

    public static final String ACTION_SHOW = "com.clearblue.dynamicisland.SHOW";
    public static final String ACTION_HIDE = "com.clearblue.dynamicisland.HIDE";
    public static final String ACTION_RELOAD = "com.clearblue.dynamicisland.RELOAD";
    public static final String ACTION_TIMER = "com.clearblue.dynamicisland.TIMER";
    public static final String ACTION_TIMER_EDIT = "com.clearblue.dynamicisland.TIMER_EDIT";
    /** 从弹窗回传的操作：cmd = music_toggle / music_next / notif_open。 */
    public static final String ACTION_CMD = "com.clearblue.dynamicisland.CMD";
    /** 打开弹窗：岛点一下时触发。 */
    public static final String ACTION_POPUP = "com.clearblue.dynamicisland.POPUP";
    /** 插件进度上报（文件管理压缩、提取器转码都用这一条）。 */
    public static final String ACTION_PROGRESS = "com.clearblue.dynamicisland.PROGRESS";
    public static final String ACTION_VOLUME_SHOW = "com.clearblue.dynamicisland.VOLUME_SHOW";
    public static final String ACTION_TASK = "com.clearblue.dynamicisland.TASK_REFRESH";

    private static final int NOTIFY_ID = 4211;
    private static final String CHANNEL = "island";

    private WindowManager wm;
    private IslandPill pill;
    private WindowManager.LayoutParams lp;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private int pendingW;
    private int pendingH;
    private int pendingY;
    private boolean layoutPending;
    private long lastLayoutAt;

    private void applyPending() {
        if (lp == null || wm == null || pill == null) return;
        lp.width = pendingW;
        lp.height = pendingH;
        lp.y = pendingY;
        int sw = centerW > 0 ? centerW : getResources().getDisplayMetrics().widthPixels;
        lp.x = Math.max(0, (sw - pendingW) / 2);
        try {
            wm.updateViewLayout(pill, lp);
        } catch (Throwable ignored) {
        }
        layoutMini();
    }

    /** 多条目时的排布：全部条目等宽等高、各自一块、整组居中。 */
    private void layoutMini() {
        if (wm == null) return;
        int h = dp(Prefs.pillHeight(this));
        java.util.List<MiniPill> shown = new java.util.ArrayList<MiniPill>();
        java.util.List<WindowManager.LayoutParams> shownLp =
                new java.util.ArrayList<WindowManager.LayoutParams>();
        for (int i = 0; i < minis.size(); i++) {
            MiniPill v = minis.get(i);
            if (v.getVisibility() != android.view.View.VISIBLE) continue;
            shown.add(v);
            shownLp.add(miniLps.get(i));
        }
        if (shown.isEmpty()) return;
        int[] widths = new int[shown.size()];
        int total = 0;
        for (int i = 0; i < shown.size(); i++) {
            MiniPill v = shown.get(i);
            if (v.getMeasuredWidth() == 0) {
                v.measure(android.view.View.MeasureSpec.makeMeasureSpec(0,
                                android.view.View.MeasureSpec.UNSPECIFIED),
                        android.view.View.MeasureSpec.makeMeasureSpec(h,
                                android.view.View.MeasureSpec.EXACTLY));
            }
            widths[i] = v.getMeasuredWidth();
            total += widths[i];
            if (i > 0) total += dp(6);
        }
        int sw = centerW > 0 ? centerW : getResources().getDisplayMetrics().widthPixels;
        int x = Math.max(dp(4), (sw - total) / 2);
        for (int i = 0; i < shown.size(); i++) {
            MiniPill v = shown.get(i);
            WindowManager.LayoutParams p = shownLp.get(i);
            int wantX = x;
            int y = pendingY + Math.max(0, (h - h) / 2);
            Object tag = v.getTag();
            int oldX = tag instanceof Integer ? (Integer) tag : wantX;
            if (oldX != wantX) animateX(p, oldX, wantX, y);
            else {
                p.x = wantX;
                p.y = y;
                updateMini(v, p);
            }
            v.setTag(wantX);
            x += widths[i] + dp(6);
        }
    }

    private void animateX(final WindowManager.LayoutParams p, int from, final int to, final int y) {
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofInt(from, to);
        a.setDuration(240);
        a.setInterpolator(new android.view.animation.DecelerateInterpolator(1.3f));
        a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator anim) {
                p.x = (Integer) anim.getAnimatedValue();
                p.y = y;
                for (int i = 0; i < miniLps.size(); i++) {
                    if (miniLps.get(i) == p && i < minis.size()) updateMini(minis.get(i), p);
                }
            }
        });
        a.start();
    }

    private void updateMini(MiniPill v, WindowManager.LayoutParams p) {
        try {
            wm.updateViewLayout(v, p);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 岛上有几项就并排几块：每块独立胶囊、独立图标与文字。
     * 收起态两项及以上时主岛让位，全部条目平等排列；只剩一项时回到主岛。
     */
    private void syncMini() {
        if (wm == null || pill == null) return;
        boolean expanded = pill.isExpanded();
        boolean multi = !expanded && items.size() > 1;
        if (!multi) {
            for (MiniPill v : minis) v.hideAnimated();
            if (pill.getVisibility() != android.view.View.VISIBLE) {
                pill.setVisibility(android.view.View.VISIBLE);
            }
            return;
        }
        for (; minis.size() < items.size(); ) {
            final int slot = minis.size();
            MiniPill v = new MiniPill(this);
            WindowManager.LayoutParams p = new WindowManager.LayoutParams();
            p.width = WindowManager.LayoutParams.WRAP_CONTENT;
            p.height = dp(Prefs.pillHeight(this));
            p.format = PixelFormat.TRANSLUCENT;
            p.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            p.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            p.y = dp(Prefs.offsetY(this));
            try {
                wm.addView(v, p);
            } catch (Throwable e) {
                return;
            }
            v.setOnClickListener(new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View view) {
                    openItem(slot);
                }
            });
            minis.add(v);
            miniLps.add(p);
        }
        int ready = 0;
        boolean pulseNeighbors = false;
        for (int i = 0; i < minis.size(); i++) {
            MiniPill v = minis.get(i);
            if (i < items.size()) {
                IslandPill.Item it = items.get(i);
                v.setContentDescription(it.title == null ? "" : it.title);
                int glyph = it.kind == IslandPill.Item.KIND_TIMER ? GlyphView.CLOCK
                        : it.kind == IslandPill.Item.KIND_MUSIC ? GlyphView.MUSIC
                        : it.kind == IslandPill.Item.KIND_CALL ? GlyphView.PHONE
                        : it.kind == IslandPill.Item.KIND_BATTERY ? GlyphView.BOLT
                        : GlyphView.BELL;
                String text = it.compact == null ? "" : it.compact;
                v.bind(glyph, text);
                v.showAnimated();
                if (v.getParent() != null) ready++;
            } else {
                v.hideAnimated();
                pulseNeighbors = true;
            }
        }
        if (pulseNeighbors) {
            for (MiniPill v : minis) {
                if (v.getParent() != null && v.getVisibility() == android.view.View.VISIBLE) {
                    v.animate().cancel();
                    v.setScaleX(1.06f);
                    v.setScaleY(1.06f);
                    v.animate().scaleX(1f).scaleY(1f).setDuration(260)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(2f))
                            .start();
                }
            }
        }
        // 只有所有条目都真的挂上窗口了，才让主岛退场；
        // 任何一块没加成功（悬浮窗权限抖动、ROM 限流）就先保留主岛，绝不让屏幕上空着。
        if (ready >= items.size()) {
            if (pill.getVisibility() != android.view.View.GONE) {
                pill.setVisibility(android.view.View.GONE);
            }
        } else if (pill.getVisibility() != android.view.View.VISIBLE) {
            pill.setVisibility(android.view.View.VISIBLE);
        }
        layoutMini();
        // 兜底看门狗：500ms 后如果一块都没显示出来，把主岛请回来
        ui.removeCallbacks(miniWatchdog);
        ui.postDelayed(miniWatchdog, 500);
    }

    /** 点多条目里的某一块：切到那一项并展开。 */
    private void openItem(int slot) {
        if (slot < 0 || slot >= items.size()) return;
        index = slot;
        pill.setItem(items.get(slot));
        pill.setVisibility(android.view.View.VISIBLE);
        syncMini();
        pill.setExpanded(true, true);
    }

    private int watchdogTries = 0;
    private final Runnable miniWatchdog = new Runnable() {
        @Override
        public void run() {
            if (pill == null) return;
            boolean any = false;
            for (MiniPill v : minis) {
                if (v.getParent() != null && v.getVisibility() == android.view.View.VISIBLE) {
                    any = true;
                    break;
                }
            }
            if (!any && items.size() > 1 && !pill.isExpanded()) {
                pill.setVisibility(android.view.View.VISIBLE);
                pill.invalidate();
                appendLog("看门狗：条目块未挂上，恢复主岛");
            }
        }
    };

    private String mmss(int sec) {
        int m = sec / 60;
        int s = sec % 60;
        return m + ":" + (s < 10 ? "0" + s : "" + s);
    }
    /** 用于手动水平居中的屏宽：改方向时才刷新，避免旋转瞬间被系统重算位置。 */
    private int centerW;
    private Palette palette;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final List<IslandPill.Item> items = new ArrayList<IslandPill.Item>();
    private int index = 0;
    private boolean shown = false;

    private int batteryLevel = -1;
    private boolean charging = false;
    private int chargeMinutes = -1;
    private long chargeSampleMs;
    private int chargeSampleLevel = -1;
    /** 不充电时测到的整机耗电电流（µA），用来从充电电流里扣掉边充边用的损耗。 */
    private long idleDrawUa = -1;
    /** 预估的锚点：算出一个值后每秒往下减，不用等电量涨一格才动。 */
    private long etaAnchorMs;
    private int etaAnchorMinutes;
    private String lastSig = "";

    /** 一枚计时；可以同时有很多枚，各跑各的。 */
    private static class Tm {
        int id;
        int total;
        long endAt;
        int left;
        boolean running;
        String label;
    }

    private final java.util.List<Tm> timers = new java.util.ArrayList<Tm>();
    private int timerSeq = 1;

    private String musicTitle = "";
    private String musicArtist = "";
    private boolean musicPlaying = false;
    private android.graphics.Bitmap musicArt;
    private long musicPos, musicDur;
    private MediaController controller;

    /** 这些应用主要用途是聊天/通话；它们的媒体会话如果没有时长，基本就是通话而不是歌。 */
    private static final java.util.HashSet<String> CALL_CAPABLE = new java.util.HashSet<>(
            java.util.Arrays.asList(
                    "com.tencent.mm", "com.tencent.mobileqq", "com.tencent.tim",
                    "com.ss.android.ugc.aweme", "com.xingin.xhs",
                    "com.whatsapp", "com.whatsapp.w4b",
                    "org.telegram.messenger", "org.telegram.plus",
                    "com.facebook.orca", "com.facebook.katana", "com.instagram.android",
                    "com.discord", "com.slack", "com.microsoft.teams",
                    "com.zoom.videomeetings", "com.skype.raider", "com.google.android.apps.tachyon",
                    "jp.naver.line.android", "com.kakao.talk", "com.viber.voip",
                    "com.imo.android.imoim", "org.thoughtcrime.securesms",
                    "com.linkedin.android", "com.twitter.android"));

    private int callState = TelephonyManager.CALL_STATE_IDLE;
    /** 来电号码/名称，用于大卡片第一行。 */
    private String callNumber = "";
    /** 当前在放歌的应用名，弹窗里显示「哪个软件在放」。 */
    private String musicSource = "";
    private FloatingSheet sheet;
    private final java.util.List<MiniPill> minis = new java.util.ArrayList<MiniPill>();
    private final java.util.List<WindowManager.LayoutParams> miniLps =
            new java.util.ArrayList<WindowManager.LayoutParams>();
    private String callWhen = "";
    private long lastPullAt = 0L;
    private long lastDlAt = 0L;
    private int downloadPct = -1;
    private String downloadName = "";
    private int pluginPct = -1;
    private String pluginLabel = "";
    /** 来电计时起点，挂断清零。 */
    private long callStartAt = 0L;
    private View volumeBar;
    private WindowManager.LayoutParams volumeLp;
    private int btPct = -1;
    private String btName = "";
    private BroadcastReceiver volumeReceiver;

    private BroadcastReceiver batteryReceiver;
    private PhoneStateListener phoneListener;
    private Runnable ticker;

    @Override
    public void onCreate() {
        super.onCreate();
        palette = Palette.of(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        loadTimers();
        createChannel();
        registerBattery();
        registerPhone();
        registerVolumeBar();
        registerBtBattery();
        startTicker();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_HIDE.equals(action) || !Prefs.enabled(this)) {
            // 用户关掉开关后，任何外部任务/进度/通知都不允许把岛重新拉起来。
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_CMD.equals(action) && intent != null) {
            onAction(intent.getStringExtra("cmd"));
        }
        if (ACTION_POPUP.equals(action)) {
            openPopup();
        }
        if (ACTION_PROGRESS.equals(action) && intent != null) {
            pluginPct = intent.getIntExtra("percent", -1);
            pluginLabel = intent.getStringExtra("label");
            render();
        }
        if (ACTION_TASK.equals(action)) {
            render();
        }
        if (ACTION_TIMER_EDIT.equals(action)) {
            loadTimers();
            render();
        }
        if (ACTION_TIMER.equals(action) && intent != null) {
            int minutes = intent.getIntExtra("minutes", 5);
            addTimer(minutes * 60, intent.getStringExtra("label"));
        }
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            Tr.toast(this, R.string.need_overlay, Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        ensureForeground();
        if (!shown) {
            showPill();
            render();
            // 刚开岛那一刻先让主岛单独占屏，等窗口稳下来再切多条目，
            // 否则“主岛已隐藏、小窗还没挂上”会出现一帧整条消失。
            ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    syncMini();
                }
            }, 420);
        } else {
            reloadStyle();
            render();
        }
        return START_STICKY;
    }

    // ---------- 悬浮窗 ----------

    private void showPill() {
        if (pill != null || wm == null) return;
        pill = new IslandPill(this, palette, this, new IslandPill.LayoutApplier() {
            @Override
            public void apply(int widthPx, int heightPx, int radiusPx, int offsetYPx) {
                if (lp == null || wm == null || pill == null) return;
                pendingW = widthPx;
                pendingH = heightPx;
                pendingY = offsetYPx;
                // 每帧都 relayout 会让动画发顿：合并到 ~33ms 一次，末尾再补一次最终值
                long now = android.os.SystemClock.uptimeMillis();
                if (now - lastLayoutAt >= 30) {
                    lastLayoutAt = now;
                    applyPending();
                } else if (!layoutPending) {
                    layoutPending = true;
                    ui.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            layoutPending = false;
                            lastLayoutAt = android.os.SystemClock.uptimeMillis();
                            applyPending();
                        }
                    }, 32);
                }
            }
        });
        lp = new WindowManager.LayoutParams();
        lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        // 不吃系统的居中重力：旋转时系统会把窗口瞬间挪到新方向的中间（用户看到的就是“瞬移”）
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        centerW = getResources().getDisplayMetrics().widthPixels;
        lp.format = PixelFormat.TRANSLUCENT;
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        if (Build.VERSION.SDK_INT >= 26) {
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            lp.type = WindowManager.LayoutParams.TYPE_PHONE;
        }
        if (Build.VERSION.SDK_INT >= 28) {
            lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_ATTACHED_IN_DECOR;
        }
        lp.y = dp(Prefs.offsetY(this));
        pill.setElevation(dp(14));
        applyStyle();
        try {
            wm.addView(pill, lp);
            shown = true;
        } catch (Throwable t) {
            shown = false;
            Tr.toast(this, R.string.need_overlay, Toast.LENGTH_LONG).show();
        }
    }

    private void applyStyle() {
        if (pill == null) return;
        int radius = Prefs.radius(this);
        int theme = Prefs.shapeTheme(this);
        if (theme == 1) radius = 15;
        else if (theme == 2) radius = 8;
        int color = Prefs.color(this);
        String custom = Prefs.customColor(this);
        if (custom.length() > 0) {
            try {
                color = android.graphics.Color.parseColor(
                        custom.startsWith("#") ? custom : "#" + custom);
            } catch (Throwable ignored) {
            }
        }
        if (Prefs.artColor(this) && musicArt != null) {
            color = artColor(musicArt, color);
        }
        pill.configure(Prefs.pillWidth(this), Prefs.pillHeight(this), radius,
                color, dp(Prefs.offsetY(this)), true);
        pill.setSignature(Prefs.signature(this));
        pill.setTextStroke(Prefs.fontStroke(this));
    }

    /** 取封面主色，压暗到适合白字。 */
    private int artColor(android.graphics.Bitmap b, int fallback) {
        try {
            int w = Math.max(1, b.getWidth() / 12);
            int h = Math.max(1, b.getHeight() / 12);
            long r = 0, g = 0, bl = 0, n = 0;
            for (int y = 0; y < 12; y++) {
                for (int x = 0; x < 12; x++) {
                    int c = b.getPixel(Math.min(b.getWidth() - 1, x * w),
                            Math.min(b.getHeight() - 1, y * h));
                    r += (c >> 16) & 0xFF;
                    g += (c >> 8) & 0xFF;
                    bl += c & 0xFF;
                    n++;
                }
            }
            if (n == 0) return fallback;
            int rr = (int) (r / n), gg = (int) (g / n), bb = (int) (bl / n);
            float[] hsv = new float[3];
            android.graphics.Color.RGBToHSV(rr, gg, bb, hsv);
            hsv[1] = Math.min(0.55f, hsv[1] * 0.8f);
            hsv[2] = Math.max(0.12f, Math.min(0.3f, hsv[2] * 0.45f));
            return android.graphics.Color.HSVToColor(new float[]{hsv[0], hsv[1], hsv[2]});
        } catch (Throwable e) {
            return fallback;
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (pill == null) {
            centerW = getResources().getDisplayMetrics().widthPixels;
            return;
        }
        final int width;
        if (android.os.Build.VERSION.SDK_INT >= 30 && wm != null) {
            android.graphics.Rect b = wm.getCurrentWindowMetrics().getBounds();
            width = b.width() > 0 ? b.width() : getResources().getDisplayMetrics().widthPixels;
        } else {
            width = getResources().getDisplayMetrics().widthPixels;
        }
        // 交给岛自己演：原地收球 → 滑出屏幕 → 屏幕外把窗口挪到新方向的顶部中间 → 落回来
        pill.orientationTransition(Prefs.offsetY(this), new Runnable() {
            @Override
            public void run() {
                centerW = width;
                if (lp == null || wm == null || pill == null) return;
                lp.y = dp(Prefs.offsetY(IslandService.this));
                // 光改 y 不改 x，横屏时窗口还停在竖屏的左边距，看着就不在中间
                lp.x = Math.max(0, (width - lp.width) / 2);
                try {
                    wm.updateViewLayout(pill, lp);
                } catch (Throwable ignored) {
                }
                layoutMini();
            }
        });
    }

    /** 用户在设置页改了尺寸 / 位置 / 颜色：原地重排一次。 */
    private void reloadStyle() {
        if (pill == null) return;
        // 纵向位置只由岛自己算（baseOffsetY + slide）经 applyPending 单点写回。
        // 这里再写一次 lp.y 就会和岛的滑出/落回动画打架，看起来就是“窜一下再掉下来”。
        applyStyle();
    }

    private void hidePill() {
        if (pill == null) return;
        pill.release();
        try {
            wm.removeView(pill);
        } catch (Throwable ignored) {
        }
        pill = null;
        shown = false;
    }

    // ---------- 前台通知 ----------

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL,
                getString(R.string.app_name), NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    /** 岛当前在屏幕上的矩形，弹层从这块区域长出来。 */
    private android.graphics.Rect pillRect() {
        if (pill == null) return new android.graphics.Rect(0, dp(Prefs.offsetY(this)),
                dp(Prefs.pillWidth(this)), dp(Prefs.pillHeight(this)));
        int[] loc = new int[2];
        pill.getLocationOnScreen(loc);
        return new android.graphics.Rect(loc[0], loc[1],
                loc[0] + Math.max(1, pill.getWidth()), loc[1] + Math.max(1, pill.getHeight()));
    }

    private FloatingSheet.Host sheetHost() {
        return new FloatingSheet.Host() {
            @Override
            public void onAction(String cmd) {
                IslandService.this.onAction(cmd);
            }

            @Override
            public void onClosed() {
                sheet = null;
                if (pill != null) {
                    pill.setVisibility(android.view.View.VISIBLE);
                    pill.wake();
                }
            }
        };
    }

    private void hidePillForSheet() {
        if (pill != null) {
            pill.setExpanded(false, false);
            pill.setVisibility(android.view.View.GONE);
        }
    }

    /** 点岛：同屏悬浮弹层里显示音乐页 / 消息（不是跳软件页面）。 */
    private void openPopup() {
        if (items.isEmpty()) return;
        IslandPill.Item it = items.get(Math.min(index, items.size() - 1));
        String kind;
        String title;
        String sub;
        String source;
        if (it.kind == IslandPill.Item.KIND_MUSIC) {
            kind = "music";
            title = musicTitle;
            sub = musicArtist;
            source = getString(R.string.popup_music_from, musicSource);
        } else if (it.kind == IslandPill.Item.KIND_NOTIF) {
            kind = "notif";
            title = NotifListener.title(this);
            sub = NotifListener.text(this);
            source = getString(R.string.popup_notif_from, NotifListener.appLabel(this));
        } else {
            return;
        }
        try {
            android.graphics.Rect from = pillRect();
            hidePillForSheet();
            FloatingSheet.art = musicArt;
            FloatingSheet.pos = musicPos;
            FloatingSheet.dur = musicDur;
            FloatingSheet.mTitle = musicTitle;
            FloatingSheet.mArtist = musicArtist;
            FloatingSheet.mSource = musicSource;
            FloatingSheet.mLyrics = readLyrics();
            FloatingSheet.mPlaying = musicPlaying;
            if (Prefs.artColor(this)) applyStyle();
            sheet = FloatingSheet.showDetail(this, palette, sheetHost(), from,
                    kind, title, sub, source);
        } catch (Throwable ignored) {
        }
    }

    /** 再点一次（已经展开）：同一块悬浮窗原地放大成快捷面板。 */
    private void openQuick() {
        FloatingSheet.art = musicArt;
        FloatingSheet.pos = musicPos;
        FloatingSheet.dur = musicDur;
        FloatingSheet.mTitle = musicTitle;
        FloatingSheet.mArtist = musicArtist;
        FloatingSheet.mSource = musicSource;
        FloatingSheet.mLyrics = readLyrics();
        FloatingSheet.mPlaying = musicPlaying;
        try {
            android.graphics.Rect from = pillRect();
            hidePillForSheet();
            sheet = FloatingSheet.showPanel(this, palette, sheetHost(), from);
        } catch (Throwable ignored) {
        }
    }

    /** 计时关闭后刷新前台通知与岛的状态。 */
    private void updateNotif() {
        ensureForeground();
        render();
    }

    private void ensureForeground() {
        try {
            Intent open = new Intent(this, MainActivity.class);
            PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | pendingFlag());
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL)
                    : new Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(getString(R.string.notify_running_title))
                    .setContentText(getString(R.string.notify_running_text))
                    .setOngoing(true)
                    .setContentIntent(pi);
            startForeground(NOTIFY_ID, b.build());
        } catch (Throwable t) {
            /* 个别 ROM 限制前台服务；灵动岛照样显示，只是没有常驻通知 */
        }
    }

    private int pendingFlag() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    // ---------- 数据源 ----------

    private String lastNotifKey() {
        return NotifListener.granted(this) ? (NotifListener.title(this) + NotifListener.text(this)) : "";
    }

    /** 只保留最近 200 行，避免日志文件无限长。 */
    void appendLog(String line) {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "diag_log.txt");
            java.util.List<String> lines = new java.util.ArrayList<String>();
            if (f.exists()) {
                java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.InputStreamReader(new java.io.FileInputStream(f)));
                String l;
                while ((l = r.readLine()) != null) lines.add(l);
                r.close();
            }
            lines.add(new java.text.SimpleDateFormat("MM-dd HH:mm:ss",
                    java.util.Locale.getDefault()).format(new java.util.Date())
                    + "  " + line);
            while (lines.size() > 200) lines.remove(0);
            java.io.BufferedWriter w = new java.io.BufferedWriter(
                    new java.io.OutputStreamWriter(new java.io.FileOutputStream(f)));
            for (String l : lines) {
                w.write(l);
                w.newLine();
            }
            w.close();
        } catch (Throwable ignored) {
        }
    }

    private void writeDiag(int sessions, String state) {
        appendLog(state);
        getSharedPreferences("diag", MODE_PRIVATE).edit()
                .putInt("sessions", sessions)
                .putString("state", state)
                .putLong("at", System.currentTimeMillis())
                .apply();
        appendLog(state + " / 会话 " + sessions);
    }

    private void registerBattery() {
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                int level = i.getIntExtra("level", -1);
                int scale = i.getIntExtra("scale", 100);
                int status = i.getIntExtra("status", 0);
                boolean charge = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                        || status == android.os.BatteryManager.BATTERY_STATUS_FULL;
                boolean changed = level != batteryLevel || charge != charging;
                batteryLevel = scale > 0 ? (int) (level * 100f / scale) : level;
                charging = charge;
                recordIdleDraw();
                updateChargeEstimate();
                if (pill != null) {
                    try { pill.setKeepAwake(charging && Prefs.showBattery(IslandService.this)); }
                    catch (Throwable ignored) { }
                }
                if (changed) render();
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent sticky = registerReceiver(batteryReceiver, f);
        if (sticky != null) {
            int level = sticky.getIntExtra("level", -1);
            int scale = sticky.getIntExtra("scale", 100);
            batteryLevel = scale > 0 ? (int) (level * 100f / scale) : level;
            int status = sticky.getIntExtra("status", 0);
            charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                    || status == android.os.BatteryManager.BATTERY_STATUS_FULL;
            recordIdleDraw();
            updateChargeEstimate();
            if (pill != null && charging && Prefs.showBattery(this)) {
                try { pill.setKeepAwake(true); } catch (Throwable ignored) { }
            }
        }
    }

    /**
     * 充电剩余时间：优先用两次电量采样的真实速度算，越充越准；
     * 刚插上还没有采样的话，退回系统电荷计数器，保证一插上就有数字。
     */
    private void updateChargeEstimate() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (!charging || batteryLevel < 0) {
            chargeMinutes = -1;
            chargeSampleMs = 0;
            chargeSampleLevel = -1;
            etaAnchorMs = 0;
            return;
        }
        if (chargeSampleMs == 0 || batteryLevel < chargeSampleLevel) {
            chargeSampleMs = now;
            chargeSampleLevel = batteryLevel;
        }
        int remainPct = Math.max(0, 100 - batteryLevel);

        // 首选：按充电器实际进电速度算。剩余容量(mAh) / 电流(mA) = 小时。
        int byCapacity = capacityMinutes();
        if (byCapacity > 0 && byCapacity >= remainPct * 0.3) {
            chargeMinutes = byCapacity;
            anchorEta();
            return;
        }

        // 次选：两次电量采样得到的百分比速度
        double rate = -1;
        long span = now - chargeSampleMs;
        int gained = batteryLevel - chargeSampleLevel;
        if (span >= 3 * 60 * 1000L && gained >= 2) {
            rate = gained / (span / 60000.0);
            chargeSampleMs = now;
            chargeSampleLevel = batteryLevel;
        } else if (span >= 8 * 60 * 1000L && gained > 0) {
            rate = gained / (span / 60000.0);
        }
        if (rate >= 0.08 && rate <= 3.0) {
            chargeMinutes = (int) Math.round(remainPct / rate);
        } else {
            // 都不可信时按经验值：一般手机整块电池约 90 分钟
            chargeMinutes = (int) Math.round(remainPct * 1.1 + 3);
        }
        if (chargeMinutes < 2 && remainPct > 5) chargeMinutes = (int) Math.round(remainPct * 0.8);
        if (chargeMinutes < 1) chargeMinutes = 1;
        if (chargeMinutes > 600) chargeMinutes = 600;
        anchorEta();
    }

    /** 新值和当前倒计时差 2 分钟以上才重设，否则让它自己往下走。 */
    private void anchorEta() {
        long nowTick = android.os.SystemClock.elapsedRealtime();
        if (etaAnchorMs == 0 || Math.abs(chargeMinutes - etaAnchorMinutes) > 5) {
            etaAnchorMs = nowTick;
            etaAnchorMinutes = chargeMinutes;
        }
    }

    /** 当前该显示几分钟：锚点值减去已经过去的时间，每秒都在变。 */
    private int etaDisplayMinutes() {
        if (etaAnchorMs <= 0) return chargeMinutes;
        long passed = (android.os.SystemClock.elapsedRealtime() - etaAnchorMs) / 60000L;
        int v = etaAnchorMinutes - (int) passed;
        return v > 1 ? v : 1;
    }

    private String etaClock(int minutes) {
        if (minutes <= 0) return "";
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm",
                java.util.Locale.CHINA);
        return f.format(new java.util.Date(System.currentTimeMillis() + minutes * 60000L));
    }

    /**
     * 按充电器实际进电速度算剩下要多久：
     * 满电容量 ≈ 当前电量(mAh) / 当前百分比，剩余容量 = 满电 - 已充，
     * 再除以 CURRENT_NOW 的电流就得到小时数。
     */
    private int capacityMinutes() {
        try {
            if (Build.VERSION.SDK_INT < 28) return -1;
            android.os.BatteryManager bm =
                    (android.os.BatteryManager) getSystemService(BATTERY_SERVICE);
            long charge = bm.getLongProperty(
                    android.os.BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER); // µAh
            long current = bm.getLongProperty(
                    android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);      // µA
            if (charge <= 0 || batteryLevel <= 0) return -1;
            if (current < 0) current = -current;   // 有的机型放电记负值
            if (current < 1000 || current > 8000000) return -1;
            double full = charge / (batteryLevel / 100.0);
            double remain = Math.max(0, full - charge);
            // 边充边用时，充电电流里有一部分是被屏幕/处理器吃掉的；
            // 用不充电时测到的整机耗电扣掉，再按 95% 的转换效率折一次。
            double load = idleDrawUa > 0 ? idleDrawUa : 200000;  // 没测到时按 200 mA 估
            double usable = current - load;
            if (usable < current * 0.35) usable = current * 0.85; // 负载估过头时别把时间拉爆
            double minutes = (remain / usable) * 60.0 / 0.95;
            if (minutes < 1 || minutes > 600) return -1;
            return (int) Math.round(minutes);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** 不充电时读整机耗电，平滑一下，作为“边充边用”要扣掉的损耗。 */
    private void recordIdleDraw() {
        if (charging) return;
        try {
            if (Build.VERSION.SDK_INT < 28) return;
            android.os.BatteryManager bm =
                    (android.os.BatteryManager) getSystemService(BATTERY_SERVICE);
            long now = bm.getLongProperty(
                    android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (now < 0) now = -now;
            if (now < 20000 || now > 3000000) return;
            idleDrawUa = idleDrawUa <= 0 ? now : (idleDrawUa * 5 + now * 3) / 8;
        } catch (Throwable ignored) {
        }
    }

    private int fallbackMinutes() {
        try {
            if (Build.VERSION.SDK_INT < 28) return -1;
            android.os.BatteryManager bm =
                    (android.os.BatteryManager) getSystemService(BATTERY_SERVICE);
            long charge = bm.getLongProperty(
                    android.os.BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER); // µAh
            long now = bm.getLongProperty(
                    android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);      // µA
            if (now <= 0 || charge <= 0) return -1;
            // 电流是瞬时值，按 90% 效率折一下，避免偏乐观
            double minutes = (charge / (double) now) * 60.0 / 0.9;
            if (minutes < 1 || minutes > 600) return -1;
            return (int) Math.round(minutes);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private void registerVolumeBar() {
        volumeReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                showVolumeBar();
            }
        };
        IntentFilter f = new IntentFilter(ACTION_VOLUME_SHOW);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(volumeReceiver, f, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(volumeReceiver, f);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 蓝牙耳机/音箱电量：系统广播能给的机型就显示，给不了就安静地不显示。 */
    private void registerBtBattery() {
        if (Build.VERSION.SDK_INT >= 31
                && checkSelfPermission("android.permission.BLUETOOTH_CONNECT")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                try {
                    int pct = i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1);
                    if (pct < 0) return;
                    btPct = pct;
                    android.bluetooth.BluetoothDevice d =
                            (android.bluetooth.BluetoothDevice) i.getParcelableExtra(
                                    android.bluetooth.BluetoothDevice.EXTRA_DEVICE);
                    btName = d == null ? "" : (d.getName() == null ? "" : d.getName());
                    render();
                } catch (Throwable ignored) {
                }
            }
        };
        try {
            IntentFilter filter = new IntentFilter(
                    "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED");
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(r, filter);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 音量条：按一下音量键才出现，1.6 秒后自己收起来。 */
    private void showVolumeBar() {
        if (wm == null) return;
        try {
            final AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (volumeBar == null) {
                volumeBar = new VolBar(this);
                volumeLp = new WindowManager.LayoutParams();
                volumeLp.width = dp(210);
                volumeLp.height = dp(64);
                volumeLp.format = PixelFormat.TRANSLUCENT;
                volumeLp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
                volumeLp.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
                volumeLp.y = dp(Prefs.offsetY(this)) + dp(70);
                wm.addView(volumeBar, volumeLp);
            }
            ((VolBar) volumeBar).set(cur, max);
            ui.removeCallbacks(hideVolume);
            ui.postDelayed(hideVolume, 1600);
        } catch (Throwable ignored) {
        }
    }

    private final Runnable hideVolume = new Runnable() {
        @Override
        public void run() {
            if (volumeBar == null || wm == null) return;
            final View v = volumeBar;
            volumeBar = null;
            v.animate().alpha(0f).translationY(-dp(12)).setDuration(180)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                wm.removeView(v);
                            } catch (Throwable ignored) {
                            }
                        }
                    }).start();
        }
    };

    /** 音量条本体：胶囊底 + 图标 + 百分比 + 一条薄荷色进度。 */
    class VolBar extends View {
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int cur, max = 1;
        private final GlyphView glyph;

        VolBar(Context c) {
            super(c);
            glyph = new GlyphView(c);
            glyph.setGlyph(GlyphView.VOLUME);
            glyph.setTint(0xFF0E2C24);
            text.setColor(0xFF0E2C24);
            text.setTextSize(dp(12));
            text.setFakeBoldText(true);
        }

        void set(int cur, int max) {
            this.cur = cur;
            this.max = Math.max(1, max);
            setAlpha(1f);
            setTranslationY(0f);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            bg.setColor(0xFFEAFBF5);
            canvas.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, bg);
            int s = (int) dp(18);
            glyph.measure(MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY));
            canvas.save();
            canvas.translate(dp(16), (h - s) / 2f);
            glyph.draw(canvas);
            canvas.restore();
            canvas.drawText(cur * 100 / max + "%", dp(44),
                    h / 2f + dp(4), text);
            float left = dp(78), right = w - dp(16);
            float cy = h / 2f;
            fg.setColor(0xFFCFE9DF);
            canvas.drawRoundRect(new android.graphics.RectF(left, cy - dp(3),
                    right, cy + dp(3)), dp(3), dp(3), fg);
            fg.setColor(0xFF16E0A6);
            float to = left + (right - left) * (cur * 1f / max);
            canvas.drawRoundRect(new android.graphics.RectF(left, cy - dp(3),
                    Math.max(left + dp(6), to), cy + dp(3)), dp(3), dp(3), fg);
        }
    }

    private void registerPhone() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (tm == null) return;
            if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)
                    != PackageManager.PERMISSION_GRANTED) return;
            phoneListener = new PhoneStateListener() {
                @Override
                public void onCallStateChanged(int state, String number) {
                    int before = callState;
                    callState = state;
                    if (state == TelephonyManager.CALL_STATE_RINGING) {
                        callNumber = resolveCaller(number);
                        callWhen = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                .format(new java.util.Date());
                    }
                    render();
                    if (state == TelephonyManager.CALL_STATE_RINGING) {
                        callStartAt = System.currentTimeMillis();
                    }
                    if (state == TelephonyManager.CALL_STATE_IDLE) {
                        callStartAt = 0L;
                    }
                    if (state == TelephonyManager.CALL_STATE_RINGING
                            && before != TelephonyManager.CALL_STATE_RINGING
                            && pill != null) {
                        index = 0;
                        pill.setExpanded(true, true);
                    }
                    if (state == TelephonyManager.CALL_STATE_IDLE
                            && before == TelephonyManager.CALL_STATE_RINGING
                            && pill != null) {
                        pill.setExpanded(false, true);
                    }
                }
            };
            tm.listen(phoneListener, PhoneStateListener.LISTEN_CALL_STATE);
        } catch (Throwable ignored) {
        }
    }

    private void startTicker() {
        ticker = new Runnable() {
            int tickCount = 0;
            @Override
            public void run() {
                boolean finishedAny = false;
                for (java.util.Iterator<Tm> iter = timers.iterator(); iter.hasNext(); ) {
                    Tm t = iter.next();
                    if (!t.running || t.endAt <= 0) continue;
                    if (t.total == 0) {
                        // 秒表：往上数，不会结束
                        t.left = (int) ((System.currentTimeMillis() - t.endAt) / 1000);
                        continue;
                    }
                    int left = (int) Math.ceil((t.endAt - System.currentTimeMillis()) / 1000.0);
                    if (left < 0) left = 0;
                    t.left = left;
                    if (left <= 0) {
                        iter.remove();
                        finishedAny = true;
                        Tr.toast(IslandService.this, R.string.timer_done, Toast.LENGTH_LONG).show();
                    }
                }
                if (finishedAny) {
                    saveTimers();
                    if (pill != null) pill.wake();
                    try {
                        android.os.Vibrator vb = (android.os.Vibrator)
                                getSystemService(VIBRATOR_SERVICE);
                        if (vb != null) vb.vibrate(220);
                    } catch (Throwable ignored) {
                    }
                }
                if (charging) {
                    updateChargeEstimate();
                    render();   // 充电时每秒把“还剩多久 / 几点充满”重新算一遍
                }
                // 不再每秒全量重绘：只有状态真的变了才 render，
                // 媒体会话 5 秒复核一次（回调里也会触发）
                // 自适应：播放中 5 秒复核，暂停 15 秒，无会话 30 秒
                long nowMs = System.currentTimeMillis();
                int interval = musicPlaying ? 5000 : (musicTitle != null ? 15000 : 30000);
                if (nowMs - lastPullAt >= interval) {
                    lastPullAt = nowMs;
                    pullMusic();
                }
                if (nowMs - lastDlAt >= 15000) {
                    lastDlAt = nowMs;
                    pullDownloads();
                }
                String sig = timersSig() + "|" + musicTitle + "|" + musicPlaying + "|"
                        + callState + "|" + lastNotifKey() + "|" + batteryLevel + "|"
                        + charging + "|" + NotifListener.currentCount() + "|"
                        + (pill != null && pill.isExpanded());
                if (!sig.equals(lastSig)) {
                    lastSig = sig;
                    render();
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(ticker, 1000);
    }

    private int idOf(String action) {
        int i = action.indexOf(':');
        if (i < 0) return -1;
        try {
            return Integer.parseInt(action.substring(i + 1));
        } catch (Throwable e) {
            return -1;
        }
    }

    private Tm findTimer(int id) {
        if (timers.isEmpty()) return null;
        if (id <= 0) return timers.get(0);
        for (Tm t : timers) if (t.id == id) return t;
        return null;
    }

    private boolean anyTimerUrgent() {
        for (Tm t : timers) {
            if (t.running && t.left > 0 && t.left <= 10) return true;
        }
        return false;
    }

    private String timersSig() {
        StringBuilder b = new StringBuilder();
        for (Tm t : timers) b.append(t.id).append(':').append(t.left)
                .append(':').append(t.running ? 1 : 0).append(';');
        return b.toString();
    }

    /** 秒表：total=0 作为标记，按“开始时间”往上数。 */
    private void addStopwatch() {
        if (timers.size() >= 4) return;
        Tm t = new Tm();
        t.id = timerSeq++;
        t.total = 0;
        t.left = 0;
        t.running = true;
        t.endAt = System.currentTimeMillis();
        t.label = "秒表";
        timers.add(t);
        saveTimers();
    }

    private void addTimer(int seconds, String label) {
        if (timers.size() >= 4 || seconds <= 0) return;
        Tm t = new Tm();
        t.id = timerSeq++;
        t.total = seconds;
        t.left = seconds;
        t.running = true;
        t.endAt = System.currentTimeMillis() + seconds * 1000L;
        t.label = label == null ? "" : label;
        timers.add(t);
        saveTimers();
    }

    private void saveTimers() {
        StringBuilder b = new StringBuilder();
        for (Tm t : timers) {
            b.append(t.id).append(',').append(t.total).append(',').append(t.endAt)
                    .append(',').append(t.left).append(',').append(t.running ? 1 : 0)
                    .append(',').append((t.label == null ? "" : t.label)
                            .replace(",", " ").replace(";", " "))
                    .append(';');
        }
        getSharedPreferences("timers", MODE_PRIVATE).edit()
                .putString("list", b.toString()).putInt("seq", timerSeq).apply();
    }

    private void loadTimers() {
        timers.clear();
        try {
            String raw = getSharedPreferences("timers", MODE_PRIVATE)
                    .getString("list", "");
            timerSeq = getSharedPreferences("timers", MODE_PRIVATE).getInt("seq", 1);
            if (raw != null && raw.length() > 0) {
                for (String part : raw.split(";")) {
                    if (part.trim().length() == 0) continue;
                    String[] f = part.split(",", -1);
                    if (f.length < 6) continue;
                    Tm t = new Tm();
                    t.id = Integer.parseInt(f[0]);
                    t.total = Integer.parseInt(f[1]);
                    t.endAt = Long.parseLong(f[2]);
                    t.left = Integer.parseInt(f[3]);
                    t.running = "1".equals(f[4]);
                    t.label = f[5];
                    if (t.running && t.endAt > 0) {
                        t.left = (int) Math.ceil((t.endAt - System.currentTimeMillis()) / 1000.0);
                        if (t.left <= 0) continue;
                    }
                    timers.add(t);
                }
            }
        } catch (Throwable ignored) {
        }
        // 兼容旧版单个计时
        if (timers.isEmpty()) {
            long end = Prefs.timerEnd(this);
            int total = Prefs.timerSeconds(this);
            if (total > 0) {
                Tm t = new Tm();
                t.id = timerSeq++;
                t.total = total;
                t.label = "";
                if (end > System.currentTimeMillis()) {
                    t.running = true;
                    t.endAt = end;
                    t.left = (int) Math.ceil((end - System.currentTimeMillis()) / 1000.0);
                } else {
                    t.left = Prefs.timerLeftSaved(this);
                    if (t.left <= 0) t.left = total;
                }
                timers.add(t);
            }
        }
        for (Tm t : timers) if (t.id >= timerSeq) timerSeq = t.id + 1;
        saveTimers();
    }

    /** 读当前在放的歌（需要「通知使用权」，没授权就走通知兜底）。 */
    /** 系统下载管理器里正在跑的任务，进度直接上岛。 */
    private void pullDownloads() {
        int pct = -1;
        String name = "";
        try {
            android.app.DownloadManager dm = (android.app.DownloadManager)
                    getSystemService(DOWNLOAD_SERVICE);
            if (dm != null) {
                android.app.DownloadManager.Query q = new android.app.DownloadManager.Query();
                q.setFilterByStatus(android.app.DownloadManager.STATUS_RUNNING);
                android.database.Cursor c = dm.query(q);
                if (c != null) {
                    try {
                        while (c.moveToNext()) {
                            long done = c.getLong(c.getColumnIndexOrThrow(
                                    android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                            long total = c.getLong(c.getColumnIndexOrThrow(
                                    android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                            String t = c.getString(c.getColumnIndexOrThrow(
                                    android.app.DownloadManager.COLUMN_TITLE));
                            if (total > 0) {
                                pct = (int) (done * 100 / total);
                                name = t == null ? "" : t;
                                break;
                            }
                        }
                    } finally {
                        c.close();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (pct != downloadPct || !name.equals(downloadName)) {
            downloadPct = pct;
            downloadName = name;
            String sig = lastSig;
            render();
            lastSig = sig;
        }
    }

    /** 从媒体元数据里尽力找歌词，找不到就返回空。 */
    private String readLyrics() {
        try {
            if (controller == null) return "";
            android.media.MediaMetadata md = controller.getMetadata();
            if (md == null) return "";
            android.media.MediaDescription desc = md.getDescription();
            android.os.Bundle b = desc == null ? null : desc.getExtras();
            if (b == null) return "";
            for (String key : b.keySet()) {
                if (key == null) continue;
                if (key.toLowerCase(java.util.Locale.ROOT).contains("lyric")) {
                    Object v = b.get(key);
                    if (v instanceof String) {
                        String t = ((String) v).trim();
                        if (t.length() > 0) return t;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        // 有些播放器不写媒体元数据，只把当前一句歌词塞在通知正文里
        try {
            String t = NotifListener.text(this);
            if (t != null) {
                t = t.trim();
                if (t.length() > 0 && t.length() < 80
                        && !t.equals(NotifListener.title(this))) return t;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    /** 系统是否正处在通话/语音通话/视频通话里。第三方 VoIP 一般把 AudioManager 切到 MODE_IN_COMMUNICATION。 */
    private boolean callAudioActive() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null) {
                int mode = am.getMode();
                if (mode == AudioManager.MODE_IN_CALL
                        || mode == AudioManager.MODE_IN_COMMUNICATION) return true;
            }
        } catch (Throwable ignored) {
        }
        if (callState == TelephonyManager.CALL_STATE_RINGING
                || callState == TelephonyManager.CALL_STATE_OFFHOOK) return true;
        // 有些第三方通话不会切换 AudioManager 模式，但会在通知栏挂一条 CATEGORY_CALL
        return NotifListener.hasActiveCall(this);
    }

    /** 只认真正的播放器会话：要有标题，并且处于播放/暂停/缓冲，不能用“随便取第一个”。 */
    private boolean playableSession(MediaController c) {
        if (c == null) return false;
        try {
            PlaybackState st = c.getPlaybackState();
            if (st == null) return false;
            int state = st.getState();
            if (state != PlaybackState.STATE_PLAYING
                    && state != PlaybackState.STATE_PAUSED
                    && state != PlaybackState.STATE_BUFFERING) return false;
            MediaMetadata md = c.getMetadata();
            if (md == null || md.getDescription() == null) return false;
            CharSequence title = md.getDescription().getTitle();
            if (title == null || title.toString().trim().length() == 0) return false;
            String pkg = c.getPackageName();
            // 通知使用权已开时，只信真的挂了媒体通知的会话：加速器、通话界面常常只有 MediaSession，没有媒体通知
            if (NotifListener.granted(this) && !NotifListener.hasMediaNotificationFor(this, pkg)) {
                return false;
            }
            // 聊天/通话类应用如果连时长都没有，别把“通话中”当成一首歌
            if (CALL_CAPABLE.contains(pkg)
                    && md.getLong(MediaMetadata.METADATA_KEY_DURATION) <= 0) {
                return false;
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 通话、来电或播放器真的没了：把音乐卡片彻底收掉，避免挂断后还挂在岛上。 */
    private void clearMusicState() {
        boolean had = musicTitle != null && musicTitle.length() > 0;
        controller = null;
        musicTitle = "";
        musicArtist = "";
        musicPlaying = false;
        musicArt = null;
        musicPos = 0;
        musicDur = 0;
        musicSource = "";
        FloatingSheet.mTitle = "";
        FloatingSheet.mArtist = "";
        FloatingSheet.mSource = "";
        FloatingSheet.mLyrics = "";
        FloatingSheet.mPlaying = false;
        FloatingSheet.art = null;
        FloatingSheet.pos = 0;
        FloatingSheet.dur = 0;
        if (sheet != null) sheet.onMusicEnded();
        if (had && pill != null) {
            index = 0;
            pill.wake();
            render();
        }
    }

    private void pullMusic() {
        if (!Prefs.showMusic(this)) return;
        // 通话期间不要把通话界面/通话通知当成音乐；挂断后下一次刷新自然恢复
        if (callAudioActive()) {
            clearMusicState();
            return;
        }
        boolean got = false;
        try {
            MediaSessionManager msm =
                    (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            if (msm != null) {
                // 每次都重新取一次活动会话：换播放器（汽水、网易云、QQ 音乐）时才能跟着换
                // 必须带上自己的通知监听组件，否则很多机型（含汽水音乐所在的 ROM）
                // 直接返回空列表，看起来就像“抓不到播放”
                android.content.ComponentName cn = new android.content.ComponentName(this, NotifListener.class);
                List<MediaController> sessions;
                try {
                    sessions = msm.getActiveSessions(cn);
                } catch (Throwable e) {
                    sessions = msm.getActiveSessions(null);
                }
                writeDiag(sessions.size(), "音乐 " + musicTitle
                        + (musicPlaying ? " 播放中" : " 暂停")
                        + " / 通知 " + NotifListener.currentCount()
                        + " / 计时 " + timers.size());

                MediaController best = null;
                // 优先正在播放的；没有就取暂停/缓冲中的，绝不直接拿列表第一个
                for (MediaController c : sessions) {
                    if (!playableSession(c)) continue;
                    PlaybackState st = c.getPlaybackState();
                    if (st != null && st.getState() == PlaybackState.STATE_PLAYING) {
                        best = c;
                        break;
                    }
                }
                if (best == null) {
                    for (MediaController c : sessions) {
                        if (playableSession(c)) {
                            best = c;
                            break;
                        }
                    }
                }

                if (best != null) {
                    if (controller == null
                            || !controller.getPackageName().equals(best.getPackageName())) {
                        controller = best;
                        controller.registerCallback(new MediaController.Callback() {
                            @Override
                            public void onMetadataChanged(MediaMetadata md) {
                                render();
                            }

                            @Override
                            public void onPlaybackStateChanged(PlaybackState st) {
                                render();
                            }
                        });
                    }
                    MediaMetadata md = controller.getMetadata();
                    PlaybackState st = controller.getPlaybackState();
                    String t = md == null || md.getDescription() == null
                            || md.getDescription().getTitle() == null
                            ? "" : md.getDescription().getTitle().toString();
                    if (t.length() > 0) {
                        musicTitle = t;
                        musicArtist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                        if (musicArtist == null) musicArtist = "";
                        musicPlaying = st != null && st.getState() == PlaybackState.STATE_PLAYING;
                        if (st != null) {
                            musicPos = Math.max(0, st.getPosition());
                            musicDur = md.getLong(MediaMetadata.METADATA_KEY_DURATION);
                        }
                        android.graphics.Bitmap art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                        musicArt = art;
                        // 换播放器时来源也要换，不能沿用上一次的应用名
                        try {
                            musicSource = getPackageManager().getApplicationLabel(
                                    getPackageManager().getApplicationInfo(
                                            controller.getPackageName(), 0)).toString();
                        } catch (Throwable t2) {
                            musicSource = controller.getPackageName();
                        }
                        got = true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        // 有些播放器（比如汽水音乐的某些版本）不注册 MediaSession，只能从通知里读；
        // 但只有确认是媒体通知才读，普通消息和通话通知不再冒充音乐
        if (!got) got = notifMusicFallback();
        if (!got) {
            clearMusicState();
            return;
        }
        FloatingSheet.mTitle = musicTitle;
        FloatingSheet.mArtist = musicArtist;
        FloatingSheet.mSource = musicSource;
        FloatingSheet.mLyrics = readLyrics();
        FloatingSheet.mPlaying = musicPlaying;
        FloatingSheet.art = musicArt;
        FloatingSheet.pos = musicPos;
        FloatingSheet.dur = musicDur;
        if (sheet != null) sheet.refreshMusic();
    }

    /** 通知兜底：只接受媒体类通知，读出来当成“有这首歌”，不冒充正在播放。 */
    private boolean notifMusicFallback() {
        if (!NotifListener.hasFresh(this) || !NotifListener.lastIsMedia()) return false;
        String pkg = NotifListener.pkg();
        if (pkg.length() == 0) return false;
        String title = NotifListener.title(this);
        if (title.length() == 0) return false;
        musicTitle = title;
        musicArtist = NotifListener.text(this);
        musicPlaying = false;
        musicSource = NotifListener.appLabel(this);
        controller = null;
        return true;
    }

    private void render() {
        if (charging) updateChargeEstimate();
        if (pill == null) return;
        items.clear();
        // 收集完再按“谁更急”排序：来电 > 计时最后 10 秒 > 音乐 > 消息 > 电量


        if (btPct >= 0) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_PLAIN;
            it.glyph = GlyphView.BLUETOOTH;
            it.compact = "耳机 " + btPct + "%";
            it.title = btName.length() > 0 ? btName : "蓝牙设备";
            it.subtitle = "电量 " + btPct + "%";
            it.progress = btPct / 100f;
            it.quiet = true;
            items.add(it);
        }
        if (pluginPct >= 0) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_PLAIN;
            it.glyph = GlyphView.FOLDER;
            it.compact = (pluginLabel == null ? "处理中" : pluginLabel)
                    + " " + pluginPct + "%";
            it.title = pluginLabel == null ? "处理中" : pluginLabel;
            it.subtitle = "来自插件";
            it.progress = pluginPct / 100f;
            it.quiet = true;
            items.add(it);
        }
        if (downloadPct >= 0) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_PLAIN;
            it.glyph = GlyphView.ZIP;
            it.compact = "下载 " + downloadPct + "%";
            it.title = "正在下载";
            it.subtitle = downloadName.length() > 0 ? downloadName : "系统下载";
            it.progress = downloadPct / 100f;
            it.quiet = true;
            it.leftAction = "去查看";
            it.leftGlyphAction = "download_open";
            items.add(it);
        }
        if (Prefs.showCall(this) && callState == TelephonyManager.CALL_STATE_RINGING) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_CALL;
            it.alert = true;
            it.glyph = GlyphView.PHONE;
            it.compact = getString(R.string.compact_call);
            it.title = getString(R.string.title_call);
            long dur = callStartAt > 0 ? (System.currentTimeMillis() - callStartAt) / 1000 : 0;
            it.subtitle = getString(R.string.sub_call)
                    + (dur > 0 ? " · " + format((int) dur) : "");
            it.caller = callNumber.length() > 0 ? callNumber : getString(R.string.title_call);
            it.callWhen = callWhen.length() > 0 ? callWhen : new java.text.SimpleDateFormat(
                    "HH:mm", java.util.Locale.getDefault()).format(new java.util.Date());
            it.leftAction = getString(R.string.call_answer);
            it.leftGlyphAction = "call_answer";
            it.rightAction = getString(R.string.call_hangup);
            it.rightGlyphAction = "call_end";
            it.progress = -1f;
            items.add(it);
        }

        if (Prefs.showTimer(this)) {
            // 每枚计时各自一条，互不顶替；最多四条，再多就折叠成一条汇总
            int shown = Math.min(timers.size(), 4);
            for (int i = 0; i < shown; i++) {
                Tm t = timers.get(i);
                IslandPill.Item it = new IslandPill.Item();
                it.kind = IslandPill.Item.KIND_TIMER;
                it.glyph = GlyphView.CLOCK;
                it.compact = t.total == 0 ? "秒表 " + format(t.left) : format(t.left);
                it.title = (t.label == null || t.label.length() == 0
                        ? (t.total == 0 ? "秒表" : "计时") : t.label)
                        + (timers.size() > 1 ? " · " + (i + 1) : "");
                it.subtitle = getString(R.string.sub_timer, format(t.left));
                it.progress = t.total > 0 ? (float) (t.total - t.left) / t.total : -1f;
                it.leftAction = getString(t.running ? R.string.act_pause : R.string.act_resume);
                it.leftGlyphAction = "timer_toggle:" + t.id;
                it.rightAction = getString(R.string.act_add_min);
                it.rightGlyphAction = "timer_add:" + t.id;
                it.altAction = getString(R.string.act_cancel_timer);
                it.altGlyphAction = "timer_cancel:" + t.id;
                items.add(it);
            }
        }

        if (Prefs.showMusic(this) && musicTitle.length() > 0) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_MUSIC;
            it.glyph = GlyphView.MUSIC;
            it.compact = shorten(musicTitle, 8);
            it.title = musicTitle;
            it.subtitle = musicArtist;
            it.progress = -1f;
            it.playing = musicPlaying;
            it.leftAction = getString(musicPlaying ? R.string.act_pause : R.string.act_play);
            it.leftGlyphAction = "music_toggle";
            it.rightAction = getString(R.string.act_next);
            it.rightGlyphAction = "music_next";
            items.add(it);
        }

        if (Prefs.showNotif(this) && NotifListener.hasFresh(this)) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_NOTIF;
            it.alert = true;
            it.glyph = GlyphView.BELL;
            it.callIcon = NotifListener.icon(this);
            int nc = NotifListener.currentCount();
            it.compact = nc > 1
                    ? NotifListener.appLabel(this) + " · " + nc + " 条"
                    : NotifListener.shortText(this);
            it.title = NotifListener.title(this);
            it.subtitle = NotifListener.text(this);
            it.progress = -1f;
            it.leftAction = getString(R.string.act_open);
            it.leftGlyphAction = "notif_open";
            it.rightAction = getString(R.string.act_dismiss);
            it.rightGlyphAction = "notif_dismiss";
            items.add(it);
        }

        if (Prefs.showBattery(this) && charging) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_BATTERY;
            it.glyph = GlyphView.BOLT;
            it.compact = batteryLevel + "%";
            it.title = getString(R.string.title_charging);
            it.subtitle = getString(R.string.sub_charging, batteryLevel)
                    + (chargeMinutes > 0 ? " · "
                    + (etaDisplayMinutes() >= 60
                    ? "约 " + (etaDisplayMinutes() / 60) + " 小时 " + (etaDisplayMinutes() % 60) + " 分"
                    : "约 " + etaDisplayMinutes() + " 分钟")
                    + "充满 · " + etaClock(etaDisplayMinutes()) : "");
            it.progress = batteryLevel >= 0 ? batteryLevel / 100f : -1f;
            items.add(it);
        }

        if (items.isEmpty()) {
            IslandPill.Item it = new IslandPill.Item();
            it.kind = IslandPill.Item.KIND_PLAIN;
            it.glyph = GlyphView.BATTERY;
            it.quiet = true;
            it.compact = batteryLevel >= 0 ? batteryLevel + "%" : getString(R.string.compact_idle);
            it.title = getString(R.string.title_idle);
            it.subtitle = getString(R.string.sub_idle, batteryLevel >= 0 ? batteryLevel : 0);
            it.progress = batteryLevel >= 0 ? batteryLevel / 100f : -1f;
            items.add(it);
        }

        // 来电永远压在最上面：只要在响铃，就强制显示来电卡片，不被通知/音乐顶下去
        if (callState == TelephonyManager.CALL_STATE_RINGING && Prefs.showCall(this)
                && items.size() > 0 && items.get(0).kind == IslandPill.Item.KIND_CALL) {
            index = 0;
        }
        // 左右图标位互换：设置里打开后，每条把左右两个动作对调
        if (Prefs.swapActions(this)) {
            for (IslandPill.Item it : items) {
                String la = it.leftAction, ra = it.rightAction;
                String lg = it.leftGlyphAction, rg = it.rightGlyphAction;
                it.leftAction = ra;
                it.rightAction = la;
                it.leftGlyphAction = rg;
                it.rightGlyphAction = lg;
            }
        }
        // 状态优先级排序：来电 > 计时最后 10 秒 > 音乐 > 消息 > 电量
        java.util.Collections.sort(items, new java.util.Comparator<IslandPill.Item>() {
            @Override
            public int compare(IslandPill.Item a, IslandPill.Item b) {
                return rank(a) - rank(b);
            }

            private int rank(IslandPill.Item it) {
                if (it == null) return 9;
                switch (it.kind) {
                    case IslandPill.Item.KIND_CALL:
                        return 0;
                    case IslandPill.Item.KIND_TIMER:
                        return anyTimerUrgent() ? 1 : 3;
                    case IslandPill.Item.KIND_MUSIC:
                        return 2;
                    case IslandPill.Item.KIND_NOTIF:
                        return 4;
                    case IslandPill.Item.KIND_BATTERY:
                        return 5;
                    default:
                        return 6;
                }
            }
        });
        // 排序会打乱下标，原来选中的那一项按 kind 找回来
        if (index >= items.size()) index = 0;
        pill.setItem(items.get(index));
        if (pill.isExpanded()) pill.remeasureExpand();
        syncMini();
    }

    private String format(int seconds) {
        int m = Math.max(0, seconds) / 60;
        int s = Math.max(0, seconds) % 60;
        return (m < 10 ? "0" : "") + m + ":" + (s < 10 ? "0" : "") + s;
    }

    private String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private String resolveCaller(String number) {
        if (number == null || number.length() == 0) return "";
        String name = null;
        try {
            android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI.toString();
            name = null;
        } catch (Throwable ignored) {
        }
        return name != null && name.length() > 0 ? name : number;
    }

    /** 接听：把系统通话界面拉到前台（真正接起仍需系统电话界面确认）。 */
    private void answerCall() {
        try {
            Intent call = new Intent(Intent.ACTION_MAIN);
            call.addCategory("android.intent.category.CALL");
            call.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(call);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent dial = new Intent(Intent.ACTION_DIAL);
            dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(dial);
        } catch (Throwable ignored) {
        }
    }

    /** 挂断：真的结束这通电话。 */
    private void endCall() {
        if (checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS)
                != PackageManager.PERMISSION_GRANTED) {
            Tr.toast(this, R.string.call_end_no_perm, Toast.LENGTH_LONG).show();
            try {
                Intent it = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                it.setData(android.net.Uri.parse("package:" + getPackageName()));
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(it);
            } catch (Throwable ignored) {
            }
            return;
        }
        boolean ok = false;
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            try {
                android.telecom.TelecomManager tm = (android.telecom.TelecomManager)
                        getSystemService(TELECOM_SERVICE);
                if (tm != null) {
                    tm.endCall();
                    ok = true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (!ok) {
            // 老系统走隐藏 API，失败就提示去系统界面挂断
            try {
                TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
                java.lang.reflect.Method m = TelephonyManager.class.getDeclaredMethod("endCall");
                m.setAccessible(true);
                m.invoke(tm);
                ok = true;
            } catch (Throwable ignored) {
            }
        }
        Tr.toast(this, ok ? R.string.call_hangup_done : R.string.call_end_no_perm,
                Toast.LENGTH_SHORT).show();
    }

    // ---------- IslandPill.Host ----------

    @Override
    public void onCollapseRequested() {
        int ms = Prefs.autoCollapseMs(this);
        if (ms > 0) handler.postDelayed(collapseRunnable, ms);
    }

    private final Runnable collapseRunnable = new Runnable() {
        @Override
        public void run() {
            if (pill != null && pill.isExpanded()) pill.setExpanded(false, true);
        }
    };

    @Override
    public void onAction(String action) {
        if (action == null) return;
        try {
            if ("stopwatch_start".equals(action)) {
                addStopwatch();
                saveTimers();
                render();
                updateNotif();
                return;
            }
            if ("timer_clear_all".equals(action)) {
                timers.clear();
                saveTimers();
                render();
                updateNotif();
                return;
            }
            if ("panel".equals(action)) {
                openQuick();
                return;
            }
            if ("popup".equals(action)) {
                openPopup();
                return;
            }
            if ("quick".equals(action)) {
                openQuick();
                return;
            }

            if ("popup_closed".equals(action)) {
                if (pill != null) {
                    pill.setVisibility(android.view.View.VISIBLE);
                    pill.wake();
                }
                return;
            }
            if (action.startsWith("timer_toggle")) {
                Tm t = findTimer(idOf(action));
                if (t != null) {
                    t.running = !t.running;
                    if (t.running) {
                        t.endAt = t.total == 0 ? System.currentTimeMillis() - t.left * 1000L
                                : System.currentTimeMillis() + t.left * 1000L;
                    } else {
                        t.left = t.total == 0
                                ? (int) ((System.currentTimeMillis() - t.endAt) / 1000)
                                : Math.max(0, (int) Math.ceil(
                                (t.endAt - System.currentTimeMillis()) / 1000.0));
                        t.endAt = 0L;
                    }
                    saveTimers();
                    render();
                }
            } else if (action.startsWith("timer_cancel")) {
                Tm t = findTimer(idOf(action));
                if (t != null) timers.remove(t);
                if (timers.isEmpty() && pill != null) pill.setExpanded(false, true);
                saveTimers();
                render();
                updateNotif();
            } else if (action.startsWith("timer_add")) {
                Tm t = findTimer(idOf(action));
                if (t != null) {
                    t.total += 60;
                    t.left += 60;
                    t.running = true;
                    t.endAt = System.currentTimeMillis() + t.left * 1000L;
                    saveTimers();
                    render();
                }
            } else if ("music_toggle".equals(action) && controller != null) {
                if (musicPlaying) controller.getTransportControls().pause();
                else controller.getTransportControls().play();
            } else if ("music_next".equals(action) && controller != null) {
                controller.getTransportControls().skipToNext();
            } else if ("music_prev".equals(action) && controller != null) {
                controller.getTransportControls().skipToPrevious();
            } else if ("music_seek".equals(action) && controller != null) {
                long to = FloatingSheet.seekToMs;
                if (to > 0) controller.getTransportControls().seekTo(to);
            } else if ("music_like".equals(action)) {
                boolean ok = NotifListener.sendActionLike(this);
                if (!ok) {
                    Tr.toast(this, "这个播放器没有向系统开放点赞接口，点了也没地方落",
                            Toast.LENGTH_SHORT).show();
                }
            } else if ("call_answer".equals(action)) {
                answerCall();
            } else if ("call_end".equals(action)) {
                endCall();
            } else if ("call_open".equals(action)) {
                Intent dial = new Intent(Intent.ACTION_DIAL);
                dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(dial);
            } else if ("notif_open".equals(action)) {
                NotifListener.openLatest(this);
            } else if ("notif_dismiss".equals(action)) {
                NotifListener.dismissLatest(this);
            }
        } catch (Throwable ignored) {
        }
        render();
    }

    @Override
    public void onSwipe(int direction) {
        if (items.isEmpty()) return;
        index = (index + (direction > 0 ? 1 : -1) + items.size()) % items.size();
        if (pill != null) {
            pill.setItem(items.get(index));
            if (pill.isExpanded()) pill.remeasureExpand();
        }
    }

    // ---------- 生命周期 ----------

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        hidePill();
        if (batteryReceiver != null) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Throwable ignored) {
            }
        }
        try {
            if (phoneListener != null) {
                TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
                if (tm != null) tm.listen(phoneListener, PhoneStateListener.LISTEN_NONE);
            }
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ---------- 从设置页调用 ----------

    public static void start(Context c) {
        Intent i = new Intent(c, IslandService.class);
        i.setAction(ACTION_SHOW);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void stop(Context c) {
        Intent i = new Intent(c, IslandService.class);
        i.setAction(ACTION_HIDE);
        try {
            c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void reload(Context c) {
        Intent i = new Intent(c, IslandService.class);
        i.setAction(ACTION_RELOAD);
        try {
            c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    /** 从设置页发一条命令给正在跑的服务。 */
    public static void cmd(Context c, String what) {
        Intent i = new Intent(c, IslandService.class);
        i.setAction(ACTION_CMD);
        i.putExtra("cmd", what);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void timer(Context c, int minutes) {
        Intent i = new Intent(c, IslandService.class);
        i.setAction(ACTION_TIMER);
        i.putExtra("minutes", minutes);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }
}
