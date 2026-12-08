package com.clearblue.translator;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;

/** 只用无障碍做“临时截一张图”，不持续录屏、不建立 MediaProjection。 */
public class ShotAccessibilityService extends AccessibilityService {
    private static volatile ShotAccessibilityService instance;
    private final Handler main = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onShot(Bitmap bitmap);
        void onFail(String message);
    }

    public static boolean ready() {
        return instance != null;
    }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    public static void capture(final Callback cb) {
        final ShotAccessibilityService s = instance;
        if (s == null) { cb.onFail("无障碍截屏服务未开启"); return; }
        if (Build.VERSION.SDK_INT < 30) { cb.onFail("系统版本过低，无法临时截屏"); return; }
        try {
            s.takeScreenshot(Display.DEFAULT_DISPLAY, s.main::post,
                    new TakeScreenshotCallback() {
                        @Override public void onSuccess(ScreenshotResult result) {
                            HardwareBuffer buffer = null;
                            try {
                                buffer = result.getHardwareBuffer();
                                Bitmap bmp = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                                if (bmp == null) { cb.onFail("截屏结果为空"); return; }
                                Bitmap copy = bmp.copy(Bitmap.Config.ARGB_8888, false);
                                cb.onShot(copy);
                            } catch (Throwable t) {
                                cb.onFail("截屏解析失败：" + t.getClass().getSimpleName());
                            } finally {
                                if (buffer != null) try { buffer.close(); } catch (Throwable ignored) {}
                            }
                        }

                        @Override public void onFailure(int errorCode) {
                            String m = "截屏失败（" + errorCode + "）";
                            if (errorCode == ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS) {
                                m = "无障碍截屏权限未开启";
                            } else if (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                                m = "截屏太频繁，稍后再试";
                            } else if (errorCode == ERROR_TAKE_SCREENSHOT_SECURE_WINDOW) {
                                m = "当前页面禁止截屏";
                            }
                            cb.onFail(m);
                        }
                    });
        } catch (Throwable t) {
            cb.onFail("截屏失败：" + t.getClass().getSimpleName());
        }
    }
}
