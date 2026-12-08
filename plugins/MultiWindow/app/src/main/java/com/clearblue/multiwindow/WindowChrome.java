package com.clearblue.multiwindow;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 给自由窗口加两个不挡内容的薄荷控制点：顶部移动，右下缩放。 */
final class WindowChrome {
    private static final int MIN_DP = 220;
    private final Activity activity;
    private final String pkg;
    private final int taskId;
    private final ExecutorService worker;
    private final WindowManager wm;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Object pumpLock = new Object();
    private final Runnable poller = this::poll;
    private View moveView;
    private View resizeView;
    private boolean attached;
    private boolean pumping;
    private Rect pending;
    private Rect bounds = new Rect();
    private Rect screen = new Rect();
    private final Runnable onUserChange;

    WindowChrome(Activity activity, String pkg, int taskId, Rect start, ExecutorService worker,
                 Runnable onDead, Runnable onUserChange) {
        this.activity = activity;
        this.pkg = pkg;
        this.taskId = taskId;
        this.worker = worker;
        this.wm = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        this.bounds.set(start);
        this.onUserChange = onUserChange;
        refreshScreen();
        attach(onDead);
    }

    private void refreshScreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            Rect b = new Rect(wm.getCurrentWindowMetrics().getBounds());
            screen.set(b);
        } else {
            android.graphics.Point p = new android.graphics.Point();
            wm.getDefaultDisplay().getRealSize(p);
            screen.set(0, 0, p.x, p.y);
        }
        if (screen.width() <= 0 || screen.height() <= 0) {
            screen.set(0, 0, 1080, 1920);
        }
    }

    private void attach(Runnable onDead) {
        if (!android.provider.Settings.canDrawOverlays(activity)) return;
        attached = true;
        moveView = handle("✥", 38, 28, 0xFF16B98C, 0.94f);
        resizeView = handle("⤢", 36, 36, 0xFF08392E, 0.92f);
        try {
            wm.addView(moveView, params(38, 28));
            wm.addView(resizeView, params(36, 36));
        } catch (Throwable t) {
            detach();
            return;
        }
        bindMove();
        bindResize();
        layout();
        ui.postDelayed(this::layout, 260);
        ui.postDelayed(poller, 900);
        if (onDead != null) this.onDead = onDead;
    }

    private Runnable onDead;

    private TextView handle(String glyph, int wDp, int hDp, int color, float alpha) {
        TextView t = new TextView(activity);
        t.setText(glyph);
        t.setTextColor(Color.WHITE);
        t.setTextSize(hDp > 30 ? 15f : 13f);
        t.setGravity(Gravity.CENTER);
        t.setAlpha(alpha);
        t.setBackground(Ui.gradient(activity,
                new int[]{color, 0xFF0E6E57}, 13));
        t.setElevation(Ui.dp(activity, 6));
        t.setClickable(true);
        t.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        return t;
    }

    private WindowManager.LayoutParams params(int wDp, int hDp) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                Ui.dp(activity, wDp), Ui.dp(activity, hDp),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return lp;
    }

    private void bindMove() {
        moveView.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            Rect start;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        start = new Rect(bounds);
                        sx = e.getRawX();
                        sy = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (start == null) return false;
                        int dx = Math.round(e.getRawX() - sx);
                        int dy = Math.round(e.getRawY() - sy);
                        if (Math.abs(dx) > 4 || Math.abs(dy) > 4) moved = true;
                        Rect r = new Rect(start);
                        r.offset(dx, dy);
                        clampMove(r);
                        push(r);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        start = null;
                        if (moved && onUserChange != null) onUserChange.run();
                        ui.postDelayed(poller, 300);
                        return true;
                }
                return false;
            }
        });
    }

    private void bindResize() {
        resizeView.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            Rect start;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        start = new Rect(bounds);
                        sx = e.getRawX();
                        sy = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (start == null) return false;
                        int dx = Math.round(e.getRawX() - sx);
                        int dy = Math.round(e.getRawY() - sy);
                        if (Math.abs(dx) > 4 || Math.abs(dy) > 4) moved = true;
                        int min = Ui.dp(activity, MIN_DP);
                        int right = Math.min(screen.right, Math.max(start.left + min, start.right + dx));
                        int bottom = Math.min(screen.bottom, Math.max(start.top + min, start.bottom + dy));
                        push(new Rect(start.left, start.top, right, bottom));
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        start = null;
                        if (moved && onUserChange != null) onUserChange.run();
                        ui.postDelayed(poller, 300);
                        return true;
                }
                return false;
            }
        });
    }

    private void clampMove(Rect r) {
        int w = r.width(), h = r.height();
        int left = Math.max(0, Math.min(screen.width() - w, r.left));
        int top = Math.max(0, Math.min(screen.height() - h, r.top));
        r.offsetTo(left, top);
    }

    private void push(final Rect r) {
        synchronized (pumpLock) {
            pending = new Rect(r);
            if (pumping) return;
            pumping = true;
        }
        worker.execute(() -> {
            for (; ; ) {
                Rect q;
                synchronized (pumpLock) {
                    q = pending;
                    pending = null;
                    if (q == null) {
                        pumping = false;
                        return;
                    }
                }
                Shell.run("am task resizeable " + taskId + " 2");
                Shell.run("am task resize " + taskId + " "
                        + q.left + " " + q.top + " " + q.right + " " + q.bottom);
            }
        });
    }

    private void poll() {
        if (!attached) return;
        worker.execute(() -> {
            String stack = Shell.run("am stack list").text;
            boolean alive = false, visible = false;
            Rect now = null;
            for (String line : stack.split("\n")) {
                if (!line.contains("taskId=" + taskId + ":")) continue;
                if (!line.contains(pkg + "/")) continue;
                alive = true;
                visible = line.contains("visible=true");
                int[] b = boundsOf(line);
                if (b != null) now = new Rect(b[0], b[1], b[2], b[3]);
                break;
            }
            final boolean fAlive = alive, fVisible = visible;
            final Rect fNow = now;
            ui.post(() -> {
                if (!attached) return;
                if (!fAlive) {
                    detach();
                    if (onDead != null) onDead.run();
                    return;
                }
                if (fNow != null && !fNow.isEmpty()) {
                    bounds.set(fNow);
                    layout();
                }
                int v = fVisible ? View.VISIBLE : View.GONE;
                if (moveView != null) moveView.setVisibility(v);
                if (resizeView != null) resizeView.setVisibility(v);
                ui.postDelayed(poller, 1100);
            });
        });
    }

    private int[] boundsOf(String line) {
        try {
            Matcher m = Pattern.compile("bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]")
                    .matcher(line);
            if (m.find()) {
                return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4))};
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void layout() {
        if (!attached || moveView == null) return;
        try {
            WindowManager.LayoutParams mlp = (WindowManager.LayoutParams) moveView.getLayoutParams();
            mlp.x = bounds.centerX() - mlp.width / 2;
            mlp.y = Math.max(0, bounds.top + Ui.dp(activity, 3));
            wm.updateViewLayout(moveView, mlp);

            WindowManager.LayoutParams rlp = (WindowManager.LayoutParams) resizeView.getLayoutParams();
            rlp.x = bounds.right - rlp.width - Ui.dp(activity, 3);
            rlp.y = bounds.bottom - rlp.height - Ui.dp(activity, 6);
            wm.updateViewLayout(resizeView, rlp);
        } catch (Throwable ignored) {
        }
    }

    void detach() {
        if (!attached) return;
        attached = false;
        ui.removeCallbacks(poller);
        try {
            if (moveView != null) wm.removeView(moveView);
        } catch (Throwable ignored) {
        }
        try {
            if (resizeView != null) wm.removeView(resizeView);
        } catch (Throwable ignored) {
        }
        moveView = null;
        resizeView = null;
    }
}
