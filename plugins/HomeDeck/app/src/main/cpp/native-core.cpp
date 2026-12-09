#include <jni.h>
#include <math.h>
#include <stdlib.h>

extern "C" JNIEXPORT jfloat JNICALL
Java_com_clearblue_homedeck_NativeCore_nativeEase(JNIEnv *, jclass, jfloat t) {
    if (t <= 0.f) return 0.f;
    if (t >= 1.f) return 1.f;
    float f = 1.f - t;
    return 1.f - f * f * f;
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_clearblue_homedeck_NativeCore_unusedClamp(JNIEnv *, jclass, jfloat v) {
    return v < 0.f ? 0.f : (v > 1.f ? 1.f : v);
}

/** 返回距离 (x,y) 最近的中心下标；数组为空时返回 -1。 */
extern "C" JNIEXPORT jint JNICALL
Java_com_clearblue_homedeck_NativeCore_nativeNearest(JNIEnv *env, jclass,
        jfloat x, jfloat y, jfloatArray xs, jfloatArray ys) {
    if (xs == nullptr || ys == nullptr) return -1;
    jsize n = env->GetArrayLength(xs);
    if (n <= 0 || env->GetArrayLength(ys) < n) return -1;
    jfloat *px = env->GetFloatArrayElements(xs, nullptr);
    jfloat *py = env->GetFloatArrayElements(ys, nullptr);
    if (px == nullptr || py == nullptr) {
        if (px) env->ReleaseFloatArrayElements(xs, px, JNI_ABORT);
        if (py) env->ReleaseFloatArrayElements(ys, py, JNI_ABORT);
        return -1;
    }
    int best = 0;
    float bestD = 1e30f;
    for (int i = 0; i < n; i++) {
        float dx = px[i] - x;
        float dy = py[i] - y;
        float d = dx * dx + dy * dy;
        if (d < bestD) {
            bestD = d;
            best = i;
        }
    }
    env->ReleaseFloatArrayElements(xs, px, JNI_ABORT);
    env->ReleaseFloatArrayElements(ys, py, JNI_ABORT);
    return best;
}

/** 判断点是否落在某个格子中心区域，返回下标或 -1。 */
extern "C" JNIEXPORT jint JNICALL
Java_com_clearblue_homedeck_NativeCore_nativeStrict(JNIEnv *env, jclass,
        jfloat x, jfloat y, jfloatArray lefts, jfloatArray tops,
        jfloatArray widths, jfloatArray heights) {
    if (lefts == nullptr || tops == nullptr || widths == nullptr || heights == nullptr) return -1;
    jsize n = env->GetArrayLength(lefts);
    if (n <= 0 || env->GetArrayLength(tops) < n || env->GetArrayLength(widths) < n
            || env->GetArrayLength(heights) < n) return -1;
    jfloat *l = env->GetFloatArrayElements(lefts, nullptr);
    jfloat *t = env->GetFloatArrayElements(tops, nullptr);
    jfloat *w = env->GetFloatArrayElements(widths, nullptr);
    jfloat *h = env->GetFloatArrayElements(heights, nullptr);
    int found = -1;
    if (l && t && w && h) {
        for (int i = 0; i < n; i++) {
            if (w[i] <= 0 || h[i] <= 0) continue;
            if (x > l[i] + w[i] * 0.2f && x < l[i] + w[i] * 0.8f
                    && y > t[i] + h[i] * 0.2f && y < t[i] + h[i] * 0.8f) {
                found = i;
                break;
            }
        }
    }
    if (l) env->ReleaseFloatArrayElements(lefts, l, JNI_ABORT);
    if (t) env->ReleaseFloatArrayElements(tops, t, JNI_ABORT);
    if (w) env->ReleaseFloatArrayElements(widths, w, JNI_ABORT);
    if (h) env->ReleaseFloatArrayElements(heights, h, JNI_ABORT);
    return found;
}
