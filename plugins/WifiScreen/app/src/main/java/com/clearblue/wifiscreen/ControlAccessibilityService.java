package com.clearblue.wifiscreen;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Build;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/** 只在房间主持人授权后，执行观看者发来的点击/滑动。 */
public class ControlAccessibilityService extends AccessibilityService {
    private static volatile ControlAccessibilityService instance;

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    public static boolean ready() {
        return instance != null;
    }

    public static boolean back() {
        ControlAccessibilityService s = instance;
        if (s == null) return false;
        try { return s.performGlobalAction(GLOBAL_ACTION_BACK); }
        catch (Throwable t) { return false; }
    }

    public static boolean tap(float nx, float ny) {
        return gesture(nx, ny, nx, ny, 60);
    }

    public static boolean swipe(float x1, float y1, float x2, float y2) {
        return gesture(x1, y1, x2, y2, 320);
    }

    private static boolean gesture(float x1, float y1, float x2, float y2, long duration) {
        ControlAccessibilityService s = instance;
        if (s == null || Build.VERSION.SDK_INT < 24) return false;
        try {
            WindowManager wm = (WindowManager) s.getSystemService(WINDOW_SERVICE);
            if (wm == null) return false;
            android.util.DisplayMetrics m = new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(m);
            float sx1 = Math.max(0, Math.min(1, x1)) * m.widthPixels;
            float sy1 = Math.max(0, Math.min(1, y1)) * m.heightPixels;
            float sx2 = Math.max(0, Math.min(1, x2)) * m.widthPixels;
            float sy2 = Math.max(0, Math.min(1, y2)) * m.heightPixels;
            Path p = new Path();
            p.moveTo(sx1, sy1);
            if (Math.abs(sx2 - sx1) > 1 || Math.abs(sy2 - sy1) > 1) p.lineTo(sx2, sy2);
            else p.lineTo(sx1, sy1 + 1);
            GestureDescription.StrokeDescription stroke =
                    new GestureDescription.StrokeDescription(p, 0, Math.max(40, duration));
            GestureDescription gd = new GestureDescription.Builder().addStroke(stroke).build();
            return s.dispatchGesture(gd, null, null);
        } catch (Throwable t) {
            return false;
        }
    }
}
