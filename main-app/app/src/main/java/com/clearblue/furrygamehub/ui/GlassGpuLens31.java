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

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;

/**
 * Android 13+ 的 AGSL 镜头快路径。
 *
 * 这段 SDF 折射来自 Kyant0/AndroidLiquidGlass 的 backdrop 库，按 Apache-2.0 使用；
 * 这里只取它的圆角 SDF + circleMap 边缘位移 + 色散，不搬它的 blur/vibrancy。
 * 低版本、Robolectric 或着色器编译失败时返回 false，仍由 CPU 六步光学兜底。
 */
@android.annotation.TargetApi(33)
public final class GlassGpuLens31 {
    private static final String SHADER =
            "uniform shader content;\n" +
            "uniform float2 size;\n" +
            "uniform float2 offset;\n" +
            "uniform float4 cornerRadii;\n" +
            "uniform float refractionHeight;\n" +
            "uniform float refractionAmount;\n" +
            "uniform float depthEffect;\n" +
            "uniform float chromaticAberration;\n" +
            "float radiusAt(float2 centeredCoord, float4 radii) {\n" +
            "  if (centeredCoord.x >= 0.0) {\n" +
            "    if (centeredCoord.y <= 0.0) return radii.y;\n" +
            "    else return radii.z;\n" +
            "  } else {\n" +
            "    if (centeredCoord.y <= 0.0) return radii.x;\n" +
            "    else return radii.w;\n" +
            "  }\n" +
            "}\n" +
            "float sdRoundedRect(float2 coord, float2 halfSize, float radius) {\n" +
            "  float2 cornerCoord = abs(coord) - (halfSize - float2(radius));\n" +
            "  float outside = length(max(cornerCoord, 0.0)) - radius;\n" +
            "  float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);\n" +
            "  return outside + inside;\n" +
            "}\n" +
            "float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {\n" +
            "  float2 cornerCoord = abs(coord) - (halfSize - float2(radius));\n" +
            "  if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {\n" +
            "    return sign(coord) * normalize(max(cornerCoord, 0.0));\n" +
            "  } else {\n" +
            "    float gradX = step(cornerCoord.y, cornerCoord.x);\n" +
            "    return sign(coord) * float2(gradX, 1.0 - gradX);\n" +
            "  }\n" +
            "}\n" +
            "float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }\n" +
            "half4 main(float2 coord) {\n" +
            "  float2 halfSize = size * 0.5;\n" +
            "  float2 centeredCoord = coord - halfSize;\n" +
            "  float radius = radiusAt(centeredCoord, cornerRadii);\n" +
            "  float sd = sdRoundedRect(centeredCoord, halfSize, radius);\n" +
            "  if (-sd >= refractionHeight) return content.eval(coord + offset);\n" +
            "  sd = min(sd, 0.0);\n" +
            "  float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;\n" +
            "  float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));\n" +
            "  float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));\n" +
            "  float2 refractedCoord = coord + d * grad;\n" +
            "  float dispersion = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y));\n" +
            "  float2 dispersedCoord = d * grad * dispersion;\n" +
            "  half4 color = half4(0.0);\n" +
            "  half4 red = content.eval(refractedCoord + dispersedCoord + offset);\n" +
            "  color.r += red.r / 3.5; color.a += red.a / 7.0;\n" +
            "  half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0) + offset);\n" +
            "  color.r += orange.r / 3.5; color.g += orange.g / 7.0; color.a += orange.a / 7.0;\n" +
            "  half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0) + offset);\n" +
            "  color.r += yellow.r / 3.5; color.g += yellow.g / 3.5; color.a += yellow.a / 7.0;\n" +
            "  half4 green = content.eval(refractedCoord + offset);\n" +
            "  color.g += green.g / 3.5; color.a += green.a / 7.0;\n" +
            "  half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0) + offset);\n" +
            "  color.g += cyan.g / 3.5; color.b += cyan.b / 3.0; color.a += cyan.a / 7.0;\n" +
            "  half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0) + offset);\n" +
            "  color.b += blue.b / 3.0; color.a += blue.a / 7.0;\n" +
            "  half4 purple = content.eval(refractedCoord - dispersedCoord + offset);\n" +
            "  color.r += purple.r / 7.0; color.b += purple.b / 3.0; color.a += purple.a / 7.0;\n" +
            "  return color;\n" +
            "}\n";

    private static boolean failed;
    private static RuntimeShader shader;
    private static int shaderVersion = -1;
    private static Bitmap shaderBitmap;
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private static final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Matrix matrix = new Matrix();
    private static final RectF rect = new RectF();
    private static final Path clip = new Path();

    private GlassGpuLens31() {}

    /**
     * 只对单个圆角玻璃绘制。originX/originY 是这块玻璃在窗口中的左上角，
     * 用来把整屏壁纸快照映射回玻璃自己的局部坐标。
     */
    static boolean draw(Canvas canvas, int w, int h, float radius, float originX, float originY,
                        boolean dark, float density, GlassBackdrop.Snapshot bg, int kind, int quality) {
        if (failed || Build.VERSION.SDK_INT < 33 || canvas == null || !canvas.isHardwareAccelerated())
            return false;
        if (bg == null || w < 24 || h < 16) return false;
        Bitmap bitmap = bg.bitmap();
        if (bitmap == null || bitmap.isRecycled()) return false;
        try {
            /* 页面层快照每帧都可能换 bitmap，但 shader 本身不变；
               不要因为 version 变化反复编译 RuntimeShader，否则实时反射会掉帧。 */
            if (shader == null) shader = new RuntimeShader(SHADER);
            shaderBitmap = bitmap;
            BitmapShader content = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            /* 采样位图保持屏幕原始坐标；offset 只负责把卡片窗口坐标映射进快照。 */
            matrix.reset();
            matrix.setTranslate(GlassParallax.sampleShiftX(), GlassParallax.sampleShiftY());
            content.setLocalMatrix(matrix);
            shader.setInputShader("content", content);

            // 使用像素单位：卡片越高，倒角越宽，但不超过短边 18%。
            float b = Math.max(12f * density, Math.min(30f * density,
                    Math.min(w, h) * 0.2f));
            float amount = Math.max(14f * density, Math.min((quality >= GlassQuality.ULTRA ? 42f : 32f) * density,
                    b * (quality >= GlassQuality.ULTRA ? 1.2f : 1.05f)));
            if (quality == GlassQuality.SMOOTH) { b *= 0.82f; amount *= 0.82f; }
            if (quality >= GlassQuality.ULTRA) { b *= 1.18f; amount *= 1.22f; }
            shader.setFloatUniform("size", w, h);
            shader.setFloatUniform("offset", originX - bg.originX, originY - bg.originY);
            shader.setFloatUniform("cornerRadii", radius, radius, radius, radius);
            shader.setFloatUniform("refractionHeight", b);
            // 参考库传入负值：边缘向内收，形成透镜压缩。
            shader.setFloatUniform("refractionAmount", -amount);
            shader.setFloatUniform("depthEffect", 1f);
            shader.setFloatUniform("chromaticAberration",
                    quality == GlassQuality.SMOOTH ? 0.65f : quality >= GlassQuality.ULTRA ? 1.35f : 1f);

            paint.setShader(shader);
            rect.set(0, 0, w, h);
            canvas.save();
            clip.reset();
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawRect(rect, paint);
            paint.setShader(null);
            canvas.restore();

            /* 不在卡片上高斯模糊；只补一层很薄的染色和边缘高光，保证文字可读。 */
            tintPaint.setStyle(Paint.Style.FILL);
            tintPaint.setColor(dark ? 0x26070A0C
                    : (kind == GlassOpticsDrawable.KIND_SELECTION ? 0x10000000 : 0x44FFFFFF));
            canvas.save();
            clip.reset();
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawRect(rect, tintPaint);
            canvas.restore();

            edgePaint.setStyle(Paint.Style.STROKE);
            edgePaint.setStrokeWidth(Math.max(1.2f, 1.35f * density));
            edgePaint.setColor(dark ? 0x66FFFFFF : 0x8CFFFFFF);
            canvas.drawRoundRect(rect, radius, radius, edgePaint);
            return true;
        } catch (Throwable t) {
            failed = true;
            shader = null;
            return false;
        }
    }
}
