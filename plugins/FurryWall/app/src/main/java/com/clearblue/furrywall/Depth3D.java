package com.clearblue.furrywall;

import android.graphics.Bitmap;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;

/**
 * 预览页和桌面壁纸共用的 3D 变换。
 * 画面中心固定在屏幕中心，只做很小幅度的顺倾斜方向位移，再按每层角度做反向/正向旋转。
 * 角度硬上限 5°。
 */
public final class Depth3D {
    public static final float MAX_DEG = 5f;
    /** 壁纸比屏幕多铺一圈，给 5° 晃动留安全边，避免底部/边缘露出黑底。 */
    public static final float SAFE_OVERSCAN = 1.12f;

    private Depth3D() {}

    public static void draw(Canvas c, Bitmap b, float dx, float dy,
                            float angleX, float angleY, float layerAngle, float alpha) {
        draw(c, b, dx, dy, angleX, angleY, layerAngle, alpha, false);
    }

    /**
     * rotate90=true：竖图顺时针转 90°，原图下边贴手机左边，旋转后宽度铺满屏幕左右两边；
     * 预览页“横屏”卡片、桌面服务和静态合成共用。
     */
    public static void draw(Canvas c, Bitmap b, float dx, float dy,
                            float angleX, float angleY, float layerAngle, float alpha,
                            boolean rotate90) {
        if (c == null || b == null || b.isRecycled()) return;
        int w = c.getWidth(), h = c.getHeight();
        if (w <= 0 || h <= 0) return;
        float scale = Math.min((float) w / b.getWidth(), (float) h / b.getHeight()) * SAFE_OVERSCAN;
        float cx = w / 2f + dx * w * 0.004f;
        float cy = h / 2f + dy * h * 0.004f;
        float max = Math.max(-MAX_DEG, Math.min(MAX_DEG, layerAngle));
        // 传感器角度本身已按 5° 归一；每层乘以自己的最大角度，负值就是反向。
        float rx = clamp(angleX) * (max / MAX_DEG);
        float ry = clamp(angleY) * (max / MAX_DEG);
        // 两个轴同时倾斜时，合成角度也不能超过 5°。
        float mag = (float) Math.sqrt(rx * rx + ry * ry);
        if (mag > MAX_DEG && mag > 0f) {
            float k = MAX_DEG / mag;
            rx *= k; ry *= k;
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        p.setAlpha((int) (255 * Math.max(0f, Math.min(1f, alpha))));
        if (rotate90) {
            c.save();
            c.translate(cx, cy);
            c.rotate(90f);
            float s = w / (float) b.getHeight() * SAFE_OVERSCAN;
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(-b.getWidth() * s / 2f, -b.getHeight() * s / 2f);
            applyCamera(m, rx, ry, c);
            c.drawBitmap(b, m, p);
            c.restore();
            return;
        }
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(-b.getWidth() * scale / 2f, -b.getHeight() * scale / 2f);
        applyCamera(m, rx, ry, c);
        m.postTranslate(cx, cy);
        c.drawBitmap(b, m, p);
    }

    private static void applyCamera(Matrix m, float rx, float ry, Canvas c) {
        if (Math.abs(rx) <= 0.01f && Math.abs(ry) <= 0.01f) return;
        Camera cam = new Camera();
        cam.save();
        float density = c.getDensity() > 0 ? c.getDensity() : 1f;
        cam.setLocation(0, 0, -2400f * density);
        cam.rotate(rx, ry, 0);
        Matrix rot = new Matrix();
        cam.getMatrix(rot);
        m.postConcat(rot);
        cam.restore();
    }

    private static float clamp(float v) {
        return Math.max(-MAX_DEG, Math.min(MAX_DEG, v));
    }
}
