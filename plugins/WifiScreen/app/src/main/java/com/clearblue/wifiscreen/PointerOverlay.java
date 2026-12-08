package com.clearblue.wifiscreen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;

/** 在共享端屏幕上画出每个观看者的点击位置；不拦截触摸。 */
public final class PointerOverlay {
    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Dot> dots = new ArrayList<>();
    private final java.util.Map<String, Cursor> cursors = new java.util.HashMap<>();
    private WindowManager wm;
    private View view;
    private boolean added;

    private static final class Dot {
        float x, y;
        int color;
        String label;
        long born;
    }

    private static final class Cursor {
        float x, y;
        int color;
        String label;
        long seen;
    }

    public PointerOverlay(Context c) {
        context = c.getApplicationContext();
        try {
            wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            view = new View(context) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas) {
                    super.onDraw(canvas);
                    long now = System.currentTimeMillis();
                    dots.removeIf(d -> now - d.born > 900);
                    for (Dot d : dots) {
                        paint.setColor(0xCC000000);
                        canvas.drawCircle(d.x, d.y, 20, paint);
                        paint.setColor(d.color);
                        canvas.drawCircle(d.x, d.y, 15, paint);
                        paint.setColor(Color.WHITE);
                        paint.setStrokeWidth(3);
                        canvas.drawCircle(d.x, d.y, 15, paint);
                        paint.setTextSize(26);
                        paint.setColor(Color.WHITE);
                        canvas.drawText(d.label == null ? "" : d.label, d.x + 20, d.y - 18, paint);
                    }
                    // 电脑端使用带颜色的鼠标箭头，而不是圆球。
                    java.util.Iterator<java.util.Map.Entry<String, Cursor>> it = cursors.entrySet().iterator();
                    while (it.hasNext()) {
                        Cursor c = it.next().getValue();
                        if (now - c.seen > 5000) { it.remove(); continue; }
                        drawMouse(canvas, c.x, c.y, c.color, c.label);
                    }
                    if (!dots.isEmpty() || !cursors.isEmpty()) {
                        handler.postDelayed(() -> { if (view != null) view.invalidate(); }, 120);
                    }
                }
            };
            view.setBackgroundColor(Color.TRANSPARENT);
            view.setWillNotDraw(false);
        } catch (Throwable ignored) {
        }
    }

    public boolean attach() {
        if (added || wm == null || view == null) return added;
        try {
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    (android.os.Build.VERSION.SDK_INT >= 26
                            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : WindowManager.LayoutParams.TYPE_PHONE),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            wm.addView(view, lp);
            added = true;
        } catch (Throwable ignored) {
        }
        return added;
    }

    public void show(float nx, float ny, String label, int color) {
        final float fx = Math.max(0, Math.min(1, nx));
        final float fy = Math.max(0, Math.min(1, ny));
        handler.post(() -> {
            if (!attach() || view == null) return;
            Dot d = new Dot();
            d.x = fx * (view.getWidth() > 0 ? view.getWidth() : context.getResources().getDisplayMetrics().widthPixels);
            d.y = fy * (view.getHeight() > 0 ? view.getHeight() : context.getResources().getDisplayMetrics().heightPixels);
            d.color = color;
            d.label = label;
            d.born = System.currentTimeMillis();
            dots.add(d);
            view.invalidate();
        });
    }

    /** 电脑端鼠标：持续显示彩色箭头光标。 */
    public void showCursor(String id, float nx, float ny, String label, int color) {
        final float fx = Math.max(0, Math.min(1, nx));
        final float fy = Math.max(0, Math.min(1, ny));
        final String key = id == null || id.isEmpty() ? "pc" : id;
        handler.post(() -> {
            if (!attach() || view == null) return;
            Cursor c = cursors.get(key);
            if (c == null) {
                c = new Cursor();
                cursors.put(key, c);
            }
            c.x = fx * (view.getWidth() > 0 ? view.getWidth() : context.getResources().getDisplayMetrics().widthPixels);
            c.y = fy * (view.getHeight() > 0 ? view.getHeight() : context.getResources().getDisplayMetrics().heightPixels);
            c.color = color;
            c.label = label;
            c.seen = System.currentTimeMillis();
            view.invalidate();
        });
    }

    private void drawMouse(Canvas canvas, float x, float y, int color, String label) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        // 箭头轮廓，不是圆球
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(x, y);
        path.lineTo(x + 22, y + 7);
        path.lineTo(x + 13, y + 10);
        path.lineTo(x + 19, y + 27);
        path.lineTo(x + 10, y + 31);
        path.lineTo(x + 4, y + 14);
        path.lineTo(x - 3, y + 20);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xCC000000);
        canvas.save();
        canvas.translate(2, 3);
        canvas.drawPath(path, paint);
        canvas.restore();
        paint.setColor(color);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.WHITE);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(24);
        paint.setColor(Color.WHITE);
        canvas.drawText(label == null ? "" : label, x + 30, y + 34, paint);
    }

    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        dots.clear();
        cursors.clear();
        if (added && wm != null && view != null) {
            try { wm.removeView(view); } catch (Throwable ignored) {}
        }
        added = false;
        view = null;
    }
}
