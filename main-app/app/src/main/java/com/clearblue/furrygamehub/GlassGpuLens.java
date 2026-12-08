package com.clearblue.furrygamehub;

import android.graphics.Canvas;
import android.os.Build;

/**
 * AGSL 镜头入口。真正的 RuntimeShader 代码在 GlassGpuLens31，只有 API 33+ 才加载。
 * 部分旧版 ART / 厂商 ROM 会在类校验阶段因 RuntimeShader 引用直接崩溃，因此必须把
 * 新 API 类型和调用点隔离开，不能只在 draw() 里写一个 SDK 判断。
 */
final class GlassGpuLens {
    private GlassGpuLens() {}

    static boolean draw(Canvas canvas, int w, int h, float radius, float originX, float originY,
                        boolean dark, float density, GlassBackdrop.Snapshot bg, int kind, int quality) {
        if (Build.VERSION.SDK_INT < 33 || canvas == null || !canvas.isHardwareAccelerated()) return false;
        return GlassGpuLens31.draw(canvas, w, h, radius, originX, originY, dark, density, bg, kind, quality);
    }
}
