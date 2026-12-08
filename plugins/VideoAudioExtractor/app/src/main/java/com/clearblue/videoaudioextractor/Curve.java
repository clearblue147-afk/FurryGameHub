package com.clearblue.videoaudioextractor;

/** 关键帧之间的增益曲线：内置多种，也可用四个控制点自定义三次贝塞尔。 */
public final class Curve {

    public static final int LINEAR = 0;
    public static final int EASE_IN = 1;
    public static final int EASE_OUT = 2;
    public static final int EASE_IN_OUT = 3;
    public static final int EXP = 4;
    public static final int SMOOTH = 5;
    public static final int CUSTOM = 6;

    public final int type;
    public final float c1x;
    public final float c1y;
    public final float c2x;
    public final float c2y;

    private Curve(int type, float c1x, float c1y, float c2x, float c2y) {
        this.type = type;
        this.c1x = c1x;
        this.c1y = c1y;
        this.c2x = c2x;
        this.c2y = c2y;
    }

    public static Curve of(int type) {
        return new Curve(type, 0.42f, 0f, 0.58f, 1f);
    }

    public static Curve custom(float c1x, float c1y, float c2x, float c2y) {
        return new Curve(CUSTOM, clamp01(c1x), clamp01(c1y), clamp01(c2x), clamp01(c2y));
    }

    /** 把进度 t（0-1）映射成增益系数（0-1）。 */
    public float at(float t) {
        float x = clamp01(t);
        switch (type) {
            case EASE_IN:
                return x * x;
            case EASE_OUT:
                return 1f - (1f - x) * (1f - x);
            case EASE_IN_OUT:
                return x < 0.5f ? 2f * x * x : 1f - 2f * (1f - x) * (1f - x);
            case EXP:
                return (float) ((Math.exp(3f * x) - 1f) / (Math.exp(3f) - 1f));
            case SMOOTH:
                return x * x * (3f - 2f * x);
            case CUSTOM:
                return bezier(x, c1x, c1y, c2x, c2y);
            default:
                return x;
        }
    }

    /** 三次贝塞尔：先按 x 反解参数 t，再取 y。 */
    private static float bezier(float x, float c1x, float c1y, float c2x, float c2y) {
        float low = 0f;
        float high = 1f;
        float t = x;
        for (int i = 0; i < 24; i++) {
            t = (low + high) / 2f;
            float bx = bezierAxis(t, c1x, c2x);
            if (Math.abs(bx - x) < 0.0005f) break;
            if (bx < x) low = t;
            else high = t;
        }
        return bezierAxis(t, c1y, c2y);
    }

    private static float bezierAxis(float t, float p1, float p2) {
        float u = 1f - t;
        return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t;
    }

    private static float clamp01(float v) {
        if (v < 0f) return 0f;
        return v > 1f ? 1f : v;
    }

    /** 用于界面显示与偏好保存（不含分隔符，便于与关键帧一起存一条记录）。 */
    public String id() {
        if (type == CUSTOM) return "c" + c1x + "," + c1y + "," + c2x + "," + c2y;
        return "t" + type;
    }

    public static Curve fromId(String id) {
        if (id != null && id.startsWith("c")) {
            String[] parts = id.substring(1).split(",");
            if (parts.length == 4) {
                try {
                    return custom(Float.parseFloat(parts[0]), Float.parseFloat(parts[1]),
                            Float.parseFloat(parts[2]), Float.parseFloat(parts[3]));
                } catch (Throwable ignored) {
                }
            }
            return of(CUSTOM);
        }
        try {
            return of(Integer.parseInt(id == null ? "0" : id.replace("t", "")));
        } catch (Throwable t) {
            return of(LINEAR);
        }
    }
}
