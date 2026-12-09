package com.clearblue.homedeck;

/** C++ 核心：只承载几何命中、插值与夹取，不持有界面状态。 */
final class NativeCore {
    private static boolean loaded;

    static {
        try {
            System.loadLibrary("homedeckcore");
            loaded = true;
        } catch (Throwable ignored) {
            loaded = false;
        }
    }

    private NativeCore() {
    }

    static boolean available() {
        return loaded;
    }

    static float easeOutCubic(float t) {
        return loaded ? nativeEase(t) : (1f - (1f - t) * (1f - t) * (1f - t));
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    static int nearestIndex(float x, float y, float[] xs, float[] ys) {
        if (!loaded || xs == null || ys == null || xs.length == 0) return -1;
        return nativeNearest(x, y, xs, ys);
    }

    static int strictIndex(float x, float y, float[] lefts, float[] tops, float[] widths, float[] heights) {
        if (!loaded || lefts == null || lefts.length == 0) return -1;
        return nativeStrict(x, y, lefts, tops, widths, heights);
    }

    private static native float nativeEase(float t);

    private static native int nativeNearest(float x, float y, float[] xs, float[] ys);

    private static native int nativeStrict(float x, float y, float[] lefts, float[] tops,
                                           float[] widths, float[] heights);
}
