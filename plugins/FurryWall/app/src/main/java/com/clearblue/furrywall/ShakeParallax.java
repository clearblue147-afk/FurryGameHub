package com.clearblue.furrywall;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;

/**
 * 3D 背景反馈，直接沿用主软件液态玻璃背景的 GlassParallax 逻辑：
 * 陀螺仪角速度优先，旋转向量做无基准的角速度差，加速度计做高通兜底；
 * 不拿平放重力方向当零点，所以手机竖着/斜着/平放，只要轻轻往任一方向偏一点就有反馈，
 * 停住后回 0°，反向偏转立即得到反向角度。角度硬上限 5°。
 */
public final class ShakeParallax implements SensorEventListener {
    public static final float MAX_DEG = 5f;
    /** 轻微转动约 0.35 rad/s 就到满角度，和主软件 GlassParallax 同一换算。 */
    private static final float RATE_TO_DEG = MAX_DEG / 0.35f;
    private static final float SMOOTH = 0.24f;
    private static final long MOVING_WINDOW_MS = 420;

    public interface Listener {
        void onParallax(float dx, float dy, float angleX, float angleY);
    }

    private static final int MODE_GYRO = 0;
    private static final int MODE_ROTATION = 1;
    private static final int MODE_ACCEL = 2;

    private final SensorManager sm;
    private final Listener listener;
    private Sensor sensor;
    private int mode;
    private boolean running;
    private long lastAt;
    private long lastMotionAt;
    private float baseX, baseY;
    private float[] lastQ;
    private float rx, ry;
    private float gain = 1f;

    public ShakeParallax(Context c, Listener l) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        listener = l;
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
    }

    /** 兼容旧设置：0 关闭；1 轻 / 2 标准 / 3 强，只改幅度，不改“轻微偏转就有反馈”的灵敏度。 */
    public void setEffect(int effect) {
        gain = effect <= 0 ? 0f : effect == 1 ? 0.72f : effect == 3 ? 1.25f : 1f;
    }

    public void start() {
        if (sm == null || sensor == null || running || gain <= 0f) return;
        running = true;
        lastAt = 0L;
        lastMotionAt = 0L;
        lastQ = null;
        baseX = baseY = 0f;
        rx = ry = 0f;
        sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    }

    public void stop() {
        running = false;
        if (sm != null) sm.unregisterListener(this);
        lastQ = null;
        rx = ry = 0f;
        lastMotionAt = 0L;
    }

    public boolean isMoving() {
        return SystemClock.uptimeMillis() - lastMotionAt < MOVING_WINDOW_MS;
    }

    @Override public void onSensorChanged(SensorEvent e) {
        if (!running || e == null || e.values == null || e.values.length < 2) return;
        long now = SystemClock.uptimeMillis();
        float dt = lastAt == 0L ? 0f : Math.max(0.004f, (now - lastAt) / 1000f);
        lastAt = now;

        float wantX = 0f, wantY = 0f;
        if (mode == MODE_GYRO && e.values.length >= 3) {
            /* 与主软件一致：x 角速度对应左右转，y 角速度对应上下转。 */
            wantX = clamp(-e.values[1] * RATE_TO_DEG, -MAX_DEG, MAX_DEG);
            wantY = clamp(e.values[0] * RATE_TO_DEG, -MAX_DEG, MAX_DEG);
            if (Math.abs(e.values[0]) + Math.abs(e.values[1]) > 0.012f) lastMotionAt = now;
        } else if (mode == MODE_ROTATION && e.values.length >= 4) {
            float[] q = new float[4];
            SensorManager.getQuaternionFromVector(q, e.values);
            if (lastQ != null) {
                float[] dq = mul(conj(lastQ), q);
                if (dq[0] < 0f) for (int i = 0; i < 4; i++) dq[i] = -dq[i];
                float[] axis = norm(new float[]{dq[1], dq[2], dq[3]});
                float angle = (float) (2.0 * Math.acos(Math.min(1f, Math.max(-1f, dq[0]))));
                float rate = angle / (dt <= 0f ? 1f / 60f : dt);
                wantX = clamp(-axis[0] * rate * 57.2958f * RATE_TO_DEG / 3f, -MAX_DEG, MAX_DEG);
                wantY = clamp(axis[1] * rate * 57.2958f * RATE_TO_DEG / 3f, -MAX_DEG, MAX_DEG);
                if (rate > 0.012f) lastMotionAt = now;
            }
            lastQ = q;
        } else {
            /* 加速度计兜底：基线自适应任意握持角，只放大变化量。 */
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

        /* 低通跟手，但速度回零目标也回零，停住后自动回正。 */
        rx += (wantX - rx) * SMOOTH;
        ry += (wantY - ry) * SMOOTH;
        if (Math.abs(rx) + Math.abs(ry) < 0.02f) {
            rx = 0f;
            ry = 0f;
        }
        float ax = capDeg(rx * gain);
        float ay = capDeg(ry * gain);
        float dx = (ry / MAX_DEG) * gain;
        float dy = (-rx / MAX_DEG) * gain;
        if (listener != null) listener.onParallax(dx, dy, ax, ay);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    public static float capDeg(float v) {
        return Math.max(-MAX_DEG, Math.min(MAX_DEG, v));
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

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
}
