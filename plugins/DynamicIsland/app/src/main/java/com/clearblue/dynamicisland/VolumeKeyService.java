package com.clearblue.dynamicisland;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * 音量键联动：按音量键时在屏幕侧边弹出一条临时音量条，1.2 秒后自己消失。
 * 需要用户手动在「无障碍」里开启，只监听音量键，不读任何窗口内容。
 */
public class VolumeKeyService extends AccessibilityService {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private View bar;
    private BarDraw draw;

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showBar();
                    }
                }, 60);
            }
        }
        return false; // 不拦截，系统照常调音量
    }

    private void showBar() {
        if (wm == null) return;
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int now = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (bar == null) {
            draw = new BarDraw(this);
            bar = draw;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
            lp.width = dp(44);
            lp.height = dp(180);
            lp.format = PixelFormat.TRANSLUCENT;
            lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            lp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
            lp.x = dp(8);
            try {
                wm.addView(bar, lp);
            } catch (Throwable e) {
                bar = null;
                return;
            }
        }
        draw.set(now / (float) max);
        bar.setAlpha(0f);
        bar.animate().alpha(1f).setDuration(120).start();
        ui.removeCallbacks(hide);
        ui.postDelayed(hide, 1400);
    }

    private final Runnable hide = new Runnable() {
        @Override
        public void run() {
            if (bar == null) return;
            bar.animate().alpha(0f).setDuration(200).start();
        }
    };

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        if (wm != null && bar != null) {
            try {
                wm.removeView(bar);
            } catch (Throwable ignored) {
            }
        }
        bar = null;
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 一条竖着的音量槽，底部填充随音量涨落。 */
    static class BarDraw extends View {
        private float pct = 0.3f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BarDraw(Context c) { super(c); setBackground(null); }

        void set(float p) { pct = Math.max(0f, Math.min(1f, p)); invalidate(); }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f;
            float top = dp(6), bottom = h - dp(6);
            float bw = dp(10);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x99000000);
            canvas.drawRoundRect(cx - bw / 2f - dp(7), top - dp(7),
                    cx + bw / 2f + dp(7), bottom + dp(7), dp(14), dp(14), paint);
            paint.setColor(0x33FFFFFF);
            canvas.drawRoundRect(cx - bw / 2f, top, cx + bw / 2f, bottom, bw / 2, bw / 2, paint);
            float fill = (bottom - top) * pct;
            paint.setColor(0xFF16E0A6);
            canvas.drawRoundRect(cx - bw / 2f, bottom - fill, cx + bw / 2f, bottom,
                    bw / 2, bw / 2, paint);
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }
    }
}
