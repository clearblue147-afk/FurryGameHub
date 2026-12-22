package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.graphics.Matrix;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.View;

/**
 * 背景的轻微 3D 反馈：设备前后左右晃动时，壁纸只旋转极小的角度。
 * 不再拿「平放时的重力方向」当基准——改用陀螺仪/旋转向量，手机竖着、斜着、
 * 平放，只要轻轻转动都能得到反馈；松手/停住后回到 0°，再往回转会得到反向角度。
 * 角度上限 4 度，页面前景不跟着转，避免文字发虚和眩晕。
 */
public final class GlassParallax implements SensorEventListener {
    private static final float MAX_DEG = 4f;
    /** 陀螺仪角速度到视觉角度的换算：轻微晃动约 0.35 rad/s 就到 4°。 */
    private static final float RATE_TO_DEG = MAX_DEG / 0.35f;
    private static final float SMOOTH = 0.24f;
    private static final long MOVING_WINDOW_MS = 420;

    private static volatile float rx, ry;
    private static volatile float screenW = 1080f, screenH = 1920f;
    private static long lastMotionAt;

    private final SensorManager sm;
    private final Sensor sensor;
    private final View target;
    private final float density;
    private boolean running;
    private int mode;
    private long lastAt;
    private float baseX, baseY;
    private float[] lastQ;

    private static final int MODE_GYRO = 0;
    private static final int MODE_ROTATION = 1;
    private static final int MODE_ACCEL = 2;

    public GlassParallax(Context c, View target) {
        this.target = target;
        this.sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        Sensor gyro = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        Sensor rotation = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if (rotation == null && sm != null) rotation = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (gyro != null) {
            sensor = gyro;
            mode = MODE_GYRO;
        } else if (rotation != null) {
            sensor = rotation;
            mode = MODE_ROTATION;
        } else {
            sensor = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            mode = MODE_ACCEL;
        }
        this.density = c.getResources().getDisplayMetrics().density;
        target.setCameraDistance(density * 2400f);
        target.setScaleX(1.04f);
        target.setScaleY(1.04f);
        centerPivot();
        target.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                 int ol, int ot, int or, int ob) {
                centerPivot();
            }
        });
    }

    /** 旋转轴固定在屏幕正中，而不是 View 左上角。 */
    private void centerPivot() {
        if (target == null) return;
        target.setPivotX(target.getWidth() * 0.5f);
        target.setPivotY(target.getHeight() * 0.5f);
        if (target.getWidth() > 0) screenW = target.getWidth();
        if (target.getHeight() > 0) screenH = target.getHeight();
    }

    public void start() {
        if (running || sensor == null || sm == null) return;
        running = true;
        lastAt = 0;
        lastQ = null;
        baseX = baseY = 0f;
        rx = ry = 0f;
        if (target != null) {
            target.setRotationX(0f);
            target.setRotationY(0f);
            target.setTranslationX(0f);
            target.setTranslationY(0f);
        }
        sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    }

    public void stop() {
        if (sm == null) return;
        if (running) sm.unregisterListener(this);
        running = false;
        lastQ = null;
        rx = ry = 0f;
        lastMotionAt = 0L;
        if (target != null) {
            target.setRotationX(0f);
            target.setRotationY(0f);
            target.setTranslationX(0f);
            target.setTranslationY(0f);
        }
    }

    static boolean isMoving() {
        return SystemClock.uptimeMillis() - lastMotionAt < MOVING_WINDOW_MS;
    }

    static float rotationX() { return rx; }
    static float rotationY() { return ry; }

    /**
     * 玻璃内部采样偏移必须全屏统一：所有卡片、导航、弹窗都按同一个屏幕方向平移，
     * 不能按各自卡片宽度算，否则每块玻璃动的幅度/方向都不一样。
     */
    static float sampleShiftX() {
        return (ry / MAX_DEG) * screenW * 0.0035f;
    }

    static float sampleShiftY() {
        return (-rx / MAX_DEG) * screenH * 0.0035f;
    }

    /** 供 CPU 玻璃缓存判断是否需要重画；角度每 0.2° 变化一次。 */
    static int visualKey() {
        int x = Math.round(rx * 5f);
        int y = Math.round(ry * 5f);
        return (x & 0xFFFF) | ((y & 0xFFFF) << 16);
    }

    /**
     * 页面快照里的壁纸底不再绕屏幕中心做透视旋转：那会让左上角的卡和右下角的卡
     * 分别向相反方向动。这里改成全屏同一个方向的位移，所有玻璃内的背景方向一致。
     */
    static Matrix wallpaperMatrix(float width, float height, float density) {
        Matrix m = new Matrix();
        if (width <= 0f || height <= 0f) return m;
        float nx = clamp(ry / MAX_DEG, -1f, 1f);
        float ny = clamp(-rx / MAX_DEG, -1f, 1f);
        m.postTranslate(nx * width * 0.002f, ny * height * 0.002f);
        return m;
    }

    @Override public void onSensorChanged(SensorEvent e) {
        if (e == null || e.values.length < 2 || target == null
                || target.getWidth() <= 0 || target.getHeight() <= 0) return;
        long now = SystemClock.uptimeMillis();
        float dt = lastAt == 0L ? 0f : Math.max(0.004f, (now - lastAt) / 1000f);
        lastAt = now;

        float wantX = 0f, wantY = 0f;
        if (mode == MODE_GYRO && e.values.length >= 2) {
            /* 陀螺仪角速度：x 对应上下转，y 对应左右转。 */
            wantX = clamp(-e.values[1] * RATE_TO_DEG, -MAX_DEG, MAX_DEG);
            wantY = clamp(e.values[0] * RATE_TO_DEG, -MAX_DEG, MAX_DEG);
            if (Math.abs(e.values[0]) + Math.abs(e.values[1]) > 0.012f) lastMotionAt = now;
        } else if (mode == MODE_ROTATION && e.values.length >= 4) {
            float[] q = new float[4];
            SensorManager.getQuaternionFromVector(q, e.values);
            if (lastQ != null) {
                float[] dq = mul(conj(lastQ), q);
                if (dq[0] < 0f) for (int i = 0; i < 4; i++) dq[i] = -dq[i];
                float[] v = new float[] {dq[1], dq[2], dq[3]};
                float[] axis = norm(v);
                float angle = (float) (2.0 * Math.acos(Math.min(1f, Math.max(-1f, dq[0]))));
                float rate = angle / (dt <= 0f ? 1f / 60f : dt);
                wantX = clamp(-axis[0] * rate * 57.2958f * RATE_TO_DEG / 3f,
                        -MAX_DEG, MAX_DEG);
                wantY = clamp(axis[1] * rate * 57.2958f * RATE_TO_DEG / 3f,
                        -MAX_DEG, MAX_DEG);
                if (rate > 0.012f) lastMotionAt = now;
            }
            lastQ = q;
        } else {
            /* 无陀螺仪时退回加速度计：慢速基线自动适应任意握持角度，只放大「变化量」。 */
            if (baseX == 0f && baseY == 0f) {
                baseX = e.values[0];
                baseY = e.values[1];
            } else {
                baseX += (e.values[0] - baseX) * 0.06f;
                baseY += (e.values[1] - baseY) * 0.06f;
            }
            float dx = e.values[0] - baseX;
            float dy = e.values[1] - baseY;
            wantX = clamp(dy * 2.2f, -MAX_DEG, MAX_DEG);
            wantY = clamp(-dx * 2.2f, -MAX_DEG, MAX_DEG);
            if (Math.abs(dx) + Math.abs(dy) > 0.08f) lastMotionAt = now;
        }

        /* 低通跟手但不果冻；速度回零时目标也回零，背景自动回正。 */
        rx += (wantX - rx) * SMOOTH;
        ry += (wantY - ry) * SMOOTH;
        if (Math.abs(rx) + Math.abs(ry) < 0.02f) {
            rx = 0f;
            ry = 0f;
        }
        target.setRotationX(rx);
        target.setRotationY(ry);
        /* 给整层背景一个与玻璃采样同方向的整体位移，避免左右两边的玻璃看起来各自为政。 */
        target.setTranslationX((ry / MAX_DEG) * screenW * 0.004f);
        target.setTranslationY((-rx / MAX_DEG) * screenH * 0.004f);
        /* 背景层已经在转，玻璃卡里的页面快照也要按同一角度重拍。 */
        GlassPageCapture.requestParallax();
    }

    @Override public void onAccuracyChanged(Sensor s, int accuracy) {}

    private static float[] conj(float[] q) {
        return new float[] {q[0], -q[1], -q[2], -q[3]};
    }

    private static float[] mul(float[] a, float[] b) {
        return new float[] {
                a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3],
                a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
                a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1],
                a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0]};
    }

    private static float[] norm(float[] v) {
        float len = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (len < 1e-6f) return new float[] {0f, 0f, 0f};
        return new float[] {v[0] / len, v[1] / len, v[2] / len};
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
