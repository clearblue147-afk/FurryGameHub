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
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;

/**
 * 液态玻璃材质（按六步光学稿重建的 CPU 版本）。
 *
 * 01 Background：只读 {@link GlassBackdrop} 的壁纸快照和 LOD。
 * 02 SDF：圆角矩形用真正的 signed distance field 出轮廓，边缘用像素宽度抗锯齿。
 * 03 Height/Normal：内部按 quintic 倒角生成高度场，再差分求表面法线；中心必须回到平面。
 * 04 Refraction：air → glass → air 两界面折射，内部光程由厚度和实际射线求交，不再用 normal.xy 假偏移。
 * 05 Sampling：Face / Inner / Outer 三路采样，RGB 只在内外缘做色散，Face 中心保持稳定。
 * 06 BRDF：先折射背景，再加柔和阴影/白色染色，最后只在倒角外半段叠 GGX 镜面与 Fresnel。
 *
 * 之所以在 CPU 上做而不是 AGSL：软件 minSdk 21，且 Robolectric 截图需要可重复。
 * 渲染结果按 0.55~0.9 的比例生成一张小图，再由 Canvas 双线性放大，避免每帧逐像素。
 */
public final class GlassOpticsDrawable extends GradientDrawable {
    static final int KIND_FILL = 0;
    static final int KIND_PANEL = 1;
    static final int KIND_SELECTION = 2;
    static final int KIND_BUTTON = 3;
    static final int KIND_ROW = 4;

    private static final float IOR = 1.46f;
    private static final float ROUGHNESS = 0.32f;

    private final Context context;
    private final int kind;
    private final boolean dark;
    private final float density;
    private float radiusPx;
    private Bitmap rendered;
    private int renderW, renderH, renderVersion = -1;
    private int renderParallax = Integer.MIN_VALUE;
    private float renderOriginX = Float.NaN, renderOriginY = Float.NaN;
    private final RectF tmpRect = new RectF();
    private final Path clipPath = new Path();
    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG
            | Paint.DITHER_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF edgeRect = new RectF();
    private boolean failed;

    GlassOpticsDrawable(Context c, int kind, float radiusDp) {
        this.context = c;
        this.kind = kind;
        this.dark = GlassStyle.dark(c);
        this.density = c.getResources().getDisplayMetrics().density;
        this.radiusPx = Ui.dp(c, Math.max(1f, radiusDp));
        setShape(RECTANGLE);
        super.setCornerRadius(radiusPx);
    }

    float radiusPx() { return radiusPx; }

    @Override public void setCornerRadius(float radius) {
        radiusPx = Math.max(0f, radius);
        super.setCornerRadius(radius);
        invalidateSelf();
    }

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        dropCache();
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        View callback = callbackView();
        View pageRoot = callback == null ? null : GlassPageCapture.findRoot(callback);
        boolean capturing = GlassPageCapture.isCapturing();
        /* 只有导航自己的玻璃在 overlay 拍照时退回壁纸，避免递归；
           页面里的普通卡片继续用基础页面层，这样导航透镜折射到的是真实卡片内容。 */
        boolean navGlass = capturing && GlassPageCapture.isNavGlass(callback);
        boolean navGlow = GlassPageCapture.isNavGlow(callback);
        GlassBackdrop.Snapshot bg;
        if (callback == null) {
            bg = null;
        } else if (GlassPageCapture.isAnimating()) {
            /* 动画期间不做页面层复制：所有玻璃只读固定的屏幕壁纸，底部天然和真实背景对齐。 */
            bg = GlassBackdrop.get();
        } else if (!GlassPageCapture.isNavGlass(callback) && callback != null
                && pageRoot == null && GlassPageCapture.latest() != null) {
            /* 独立 Dialog 窗口里的玻璃抽屉：采主页面最新层，避免退回一张壁纸，变成死板玻璃。 */
            bg = GlassPageCapture.latest();
        } else if (navGlow && GlassPageCapture.navSnapshot() != null) {
            /* 选中胶囊盖在图标上方：采导航栏自己的图标层，得到真实的液态玻璃折射，
               而不是把图标直接画在胶囊上面，也不是只剩壁纸。 */
            bg = GlassPageCapture.navSnapshot();
        } else if (GlassPageCapture.isRailMode() && GlassPageCapture.isNavGlass(callback)) {
            /* 侧边栏面板在内容区之外，下面本来就是壁纸；选中胶囊走上面的图标层。 */
            bg = GlassBackdrop.get();
        } else {
            bg = (capturing && navGlass) ? null : GlassPageCapture.snapshotFor(callback);
        }
        /* 页面里的卡片只允许用“自己这一页”的快照。详情页残留的快照 root 不同、origin 也不同，
           不能拿 latest() 兜底，否则从详情返回时会看到整块背景上下错位。 */
        if (bg == null) bg = pageRoot == null && GlassPageCapture.latest() != null
                ? GlassPageCapture.latest() : GlassBackdrop.get();
        if (bg != null && pageRoot != null && bg != GlassBackdrop.get()) {
            int[] rootLoc = new int[2];
            pageRoot.getLocationInWindow(rootLoc);
            if (Math.abs(bg.originX - rootLoc[0]) > 1 || Math.abs(bg.originY - rootLoc[1]) > 1) {
                /* 快照 origin 与页面根当前位置不一致：这张图不能再用，先退回真实壁纸并重拍。 */
                GlassPageCapture.request(callback);
                bg = GlassBackdrop.get();
            }
        }
        if (bg == null || w < 24 || h < 16 || failed) {
            super.draw(canvas);
            return;
        }
        if (!capturing && callback != null) {
            GlassPageCapture.registerGlass(callback);
            GlassPageCapture.request(callback);
        }

        float ox = 0f, oy = 0f;
        if (callback != null) {
            int[] loc = new int[2];
            callback.getLocationInWindow(loc);
            ox = loc[0] + b.left;
            oy = loc[1] + b.top;
        }

        float r = Math.min(radiusPx, Math.min(w, h) * 0.5f);
        /* Android 13+ 先走 AGSL 镜头：GPU 上边缘更利落，也不占主线程逐像素。
           低版本 / 软件 Canvas / 编译失败会自动落回下面的 CPU 六步光学。 */
        if (Build.VERSION.SDK_INT >= 33
                && GlassGpuLens.draw(canvas, w, h, r, ox, oy, dark, density, bg, kind,
                GlassQuality.effective(context))) {
            return;
        }

        if (rendered == null || renderW != w || renderH != h
                || renderVersion != bg.version
                || renderParallax != GlassParallax.visualKey()
                || (!Float.isNaN(renderOriginX)
                && (Math.abs(renderOriginX - ox) > 0.75f
                || Math.abs(renderOriginY - oy) > 0.75f))) {
            rebuild(w, h, ox, oy, bg);
        }
        if (rendered != null) {
            canvas.drawBitmap(rendered, null, b, drawPaint);
            drawEdge(canvas, w, h, r);
        } else {
            super.draw(canvas);
        }
    }

    /** 只在最外圈补一条方向性很弱的高光，替掉以前整圈发白的假描边。 */
    private void drawEdge(Canvas canvas, int w, int h, float radius) {
        edgeRect.set(0f, 0f, w, h);
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(Math.max(1.2f, 1.35f * density));
        edgePaint.setShader(new android.graphics.LinearGradient(
                0f, 0f, w, h,
                dark ? new int[]{0x44FFFFFF, 0x18FFFFFF, 0x66FFFFFF}
                        : new int[]{0x8CFFFFFF, 0x24FFFFFF, 0x9CFFFFFF},
                new float[]{0f, 0.52f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        canvas.drawRoundRect(edgeRect, radius, radius, edgePaint);
        edgePaint.setShader(null);
    }

    private View callbackView() {
        Object o = getCallback();
        return o instanceof View ? (View) o : null;
    }

    private void dropCache() {
        if (rendered != null) {
            rendered.recycle();
            rendered = null;
        }
        renderVersion = -1;
        renderOriginX = Float.NaN;
        renderOriginY = Float.NaN;
        failed = false;
    }

    private void rebuild(int w, int h, float originX, float originY, GlassBackdrop.Snapshot bg) {
        int quality = GlassQuality.effective(context);
        float scale = quality == GlassQuality.SMOOTH ? 0.55f
                : quality >= GlassQuality.ULTRA ? 1f : 0.9f;
        if (Math.max(w, h) > 760) scale *= 0.7f;
        if (Math.max(w, h) > 1500) scale *= 0.55f;
        if (quality == GlassQuality.SMOOTH) scale = Math.min(scale, 0.58f);
        if (quality >= GlassQuality.ULTRA) scale = 1f;
        scale = Math.max(0.38f, Math.min(1f, scale));
        int rw = Math.max(12, Math.round(w * scale));
        int rh = Math.max(8, Math.round(h * scale));
        try {
            int[] out = new int[rw * rh];
            float r = Math.min(radiusPx, Math.min(w, h) * 0.5f);
            float bevel = Math.max(7f * density,
                    Math.min((quality >= GlassQuality.ULTRA ? 30f : 24f) * density,
                            Math.min(w, h) * 0.22f));
            if (quality >= GlassQuality.ULTRA) bevel *= 1.18f;
            float thick = bevel * 0.48f;
            float step = Math.max(3f * density, Math.min(12f * density, bevel * 0.13f));
            float rimDisp = Math.max(10f * density, Math.min((quality >= GlassQuality.ULTRA ? 44f : 32f) * density,
                    bevel * (quality == GlassQuality.ULTRA ? 1.55f : 1.32f)));
            if (quality == GlassQuality.SMOOTH) rimDisp *= 0.82f;
            if (quality >= GlassQuality.ULTRA) rimDisp *= 1.22f;
            float bgDist = Math.max(32f * density, bevel * 2.2f);
            float aa = 1.15f;
            float oxCenter = w * 0.5f, oyCenter = h * 0.5f;
            /* 背景 3D 时，卡片里的采样画面也要跟着平移，不能只是外圈高光在动。 */
            float shiftX = GlassParallax.sampleShiftX();
            float shiftY = GlassParallax.sampleShiftY();

            for (int py = 0; py < rh; py++) {
                float ly = (py + 0.5f) / scale;
                int row = py * rw;
                for (int px = 0; px < rw; px++) {
                    float lx = (px + 0.5f) / scale;
                    float sdf = roundedSdf(lx, ly, w, h, r);
                    float mask = clamp(0.5f - sdf / (2f * aa), 0f, 1f);
                    if (mask <= 0f) {
                        out[row + px] = 0;
                        continue;
                    }
                    float interior = Math.max(-sdf, 0f);
                    float height = heightAt(interior, bevel, thick);
                    float gx = (heightAt(sdfAt(lx + step, ly, w, h, r), bevel, thick)
                            - heightAt(sdfAt(lx - step, ly, w, h, r), bevel, thick)) / (2f * step);
                    float gy = (heightAt(sdfAt(lx, ly + step, w, h, r), bevel, thick)
                            - heightAt(sdfAt(lx, ly - step, w, h, r), bevel, thick)) / (2f * step);
                    float nx = -gx, ny = -gy, nz = 1f;
                    float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    nx /= nl; ny /= nl; nz /= nl;

                    // air -> glass
                    float cosi = nz;
                    float eta = 1f / IOR;
                    float k = 1f - eta * eta * (1f - cosi * cosi);
                    float tx, ty, tz;
                    if (k < 0f) {
                        tx = 0f; ty = 0f; tz = -1f;
                    } else {
                        float s = (float) Math.sqrt(k);
                        tx = eta * 0f + (eta * cosi - s) * nx;
                        ty = eta * 0f + (eta * cosi - s) * ny;
                        tz = eta * -1f + (eta * cosi - s) * nz;
                    }
                    float pathLen = height / Math.max(0.025f, -tz);
                    float backX = lx + tx * pathLen;
                    float backY = ly + ty * pathLen;

                    // glass -> air, 背面平面法线 (0,0,1)
                    float coso = Math.max(0.02f, -tz);
                    float k2 = 1f - IOR * IOR * (1f - coso * coso);
                    float ex, ey, ez;
                    if (k2 < 0f) {
                        ex = tx; ey = ty; ez = 1f;
                    } else {
                        float s2 = (float) Math.sqrt(k2);
                        ex = IOR * tx;
                        ey = IOR * ty;
                        ez = IOR * tz + (IOR * coso - s2);
                    }
                    if (ez <= 0.04f) { ez = 1f; ex = tx * 0.4f; ey = ty * 0.4f; }
                    float dist = bgDist / ez;
                    float outX = originX + backX + ex * dist;
                    float outY = originY + backY + ey * dist;

                    float edge = clamp(1f - interior / bevel, 0f, 1f);
                    float rim = smooth(0.06f, 1f, edge);
                    float innerW = rim * 0.44f;
                    float outerW = rim * 0.34f;
                    float faceW = Math.max(0f, 1f - innerW - outerW);

                    float faceX = originX + oxCenter + (outX - (originX + oxCenter)) * 1.035f;
                    float faceY = originY + oyCenter + (outY - (originY + oyCenter)) * 1.035f;
                    float innerX = outX - nx * rimDisp;
                    float innerY = outY - ny * rimDisp;
                    float outerX = outX + nx * rimDisp * 1.28f;
                    float outerY = outY + ny * rimDisp * 1.28f;

                    int face = bg.sample(1, faceX + shiftX, faceY + shiftY);
                    int inner = bg.sampleSplit(0, innerX + shiftX, innerY + shiftY, nx, ny, 1.15f);
                    int outer = bg.sampleSplit(3, outerX + shiftX, outerY + shiftY, nx, ny, 2.10f);
                    int color = blend(face, inner, outer, faceW, innerW, outerW);

                    // 01 先折射背景，02 再叠柔阴影与白色染色
                    float shade = (1f - rim) * 0.018f + rim * 0.026f;
                    color = mul(color, 1f - shade);
                    if (dark) {
                        color = mixDark(color, 0.16f + rim * 0.045f);
                        color = mixWhite(color, rim * 0.12f);
                    } else {
                        float baseTint = kind == KIND_BUTTON ? 0.48f
                                : kind == KIND_SELECTION ? 0.02f
                                : kind == KIND_ROW ? 0.38f : 0.40f;
                        color = mixWhite(color, baseTint + rim * 0.04f);
                        if (kind == KIND_SELECTION) color = mixDark(color, 0.03f + rim * 0.04f);
                    }

                    // 06 只在倒角外半段计算 GGX / Fresnel，中心不冒出凸起高光
                    float bevelSupport = 1f - smooth(0f, bevel * 0.58f, interior);
                    float spec = specular(nx, ny, nz);
                    color = addWhite(color, spec * bevelSupport * 0.92f);
                    /* 内缘亮带：只在倒角最外侧半段，平面中心不出现一圈白框。 */
                    float edgeBand = clamp(1f - interior / Math.max(1f, bevel * 0.52f), 0f, 1f);
                    color = addWhite(color, edgeBand * edgeBand * (dark ? 0.11f : 0.16f));
                    float fres = 0.033f + 0.967f * (float) Math.pow(1f - nz, 5f);
                    color = addWhite(color, fres * bevelSupport * 0.16f);

                    int a = (color >>> 24) & 0xFF;
                    a = (int) (a * mask * (dark ? 0.90f : 0.93f));
                    out[row + px] = (a << 24) | (color & 0x00FFFFFF);
                }
            }
            rendered = Bitmap.createBitmap(out, rw, rh, Bitmap.Config.ARGB_8888);
            renderW = w; renderH = h; renderVersion = bg.version;
            renderParallax = GlassParallax.visualKey();
            renderOriginX = originX; renderOriginY = originY;
        } catch (Throwable t) {
            failed = true;
            rendered = null;
        }
    }

    private static float roundedSdf(float x, float y, int w, int h, float r) {
        float hx = w * 0.5f, hy = h * 0.5f;
        float rr = Math.min(r, Math.min(hx, hy));
        float qx = Math.abs(x - hx) - (hx - rr);
        float qy = Math.abs(y - hy) - (hy - rr);
        float ax = Math.max(qx, 0f), ay = Math.max(qy, 0f);
        float outside = (float) Math.sqrt(ax * ax + ay * ay);
        float inside = Math.min(Math.max(qx, qy), 0f);
        return outside + inside - rr;
    }

    private static float sdfAt(float x, float y, int w, int h, float r) {
        return roundedSdf(x, y, w, h, r);
    }

    private static float heightAt(float interior, float bevel, float thick) {
        float t = clamp(interior / Math.max(1f, bevel), 0f, 1f);
        float q = t * t * t * (t * (t * 6f - 15f) + 10f);
        return thick * q;
    }

    /** 四点相机慢转的柔光阵列 + GGX + Smith + Schlick。 */
    private static float specular(float nx, float ny, float nz) {
        float a = ROUGHNESS * ROUGHNESS;
        float a2 = a * a;
        float f0 = ((IOR - 1f) / (IOR + 1f));
        f0 = f0 * f0;
        float[] ls = {
                0.90f, 0.03f, 0.42f,
                -0.88f, 0.12f, 0.42f,
                0.16f, 0.90f, 0.40f,
                0.12f, -0.92f, 0.38f
        };
        float sum = 0f;
        for (int i = 0; i < 12; i += 3) {
            float lx = ls[i], ly = ls[i + 1], lz = ls[i + 2];
            float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
            lx /= ll; ly /= ll; lz /= ll;
            float hx = lx, hy = ly, hz = lz + 1f;
            float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
            hx /= hl; hy /= hl; hz /= hl;
            float nh = Math.max(0f, nx * hx + ny * hy + nz * hz);
            float nl = Math.max(0.001f, nx * lx + ny * ly + nz * lz);
            float nv = Math.max(0.001f, nz);
            float vh = Math.max(0f, hz);
            float denom = nh * nh * (a2 - 1f) + 1f;
            float d = a2 / (float) (Math.PI * denom * denom);
            float kk = a * 0.5f;
            float g = (nl / (nl * (1f - kk) + kk)) * (nv / (nv * (1f - kk) + kk));
            float f = f0 + (1f - f0) * (float) Math.pow(1f - vh, 5f);
            sum += d * g * f / (4f * nl * nv + 0.0001f);
        }
        return Math.min(1.2f, sum * 0.62f);
    }

    private static int blend(int face, int inner, int outer, float wf, float wi, float wo) {
        int a = (int) (((face >>> 24) & 0xFF) * wf + ((inner >>> 24) & 0xFF) * wi
                + ((outer >>> 24) & 0xFF) * wo);
        int r = (int) (((face >>> 16) & 0xFF) * wf + ((inner >>> 16) & 0xFF) * wi
                + ((outer >>> 16) & 0xFF) * wo);
        int g = (int) (((face >>> 8) & 0xFF) * wf + ((inner >>> 8) & 0xFF) * wi
                + ((outer >>> 8) & 0xFF) * wo);
        int b = (int) ((face & 0xFF) * wf + (inner & 0xFF) * wi + (outer & 0xFF) * wo);
        return (clamp(a, 0, 255) << 24) | (clamp(r, 0, 255) << 16)
                | (clamp(g, 0, 255) << 8) | clamp(b, 0, 255);
    }

    private static int mixWhite(int c, float amount) {
        float k = clamp(amount, 0f, 1f);
        int a = (c >>> 24) & 0xFF;
        int r = clamp((int) (((c >>> 16) & 0xFF) * (1f - k) + 255f * k), 0, 255);
        int g = clamp((int) (((c >>> 8) & 0xFF) * (1f - k) + 255f * k), 0, 255);
        int b = clamp((int) ((c & 0xFF) * (1f - k) + 255f * k), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int mixDark(int c, float amount) {
        float k = clamp(amount, 0f, 1f);
        int a = (c >>> 24) & 0xFF;
        int r = clamp((int) (((c >>> 16) & 0xFF) * (1f - k) + 10f * k), 0, 255);
        int g = clamp((int) (((c >>> 8) & 0xFF) * (1f - k) + 14f * k), 0, 255);
        int b = clamp((int) ((c & 0xFF) * (1f - k) + 20f * k), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int addWhite(int c, float amount) {
        int a = (c >>> 24) & 0xFF;
        int r = clamp((int) (((c >>> 16) & 0xFF) + 255f * amount), 0, 255);
        int g = clamp((int) (((c >>> 8) & 0xFF) + 255f * amount), 0, 255);
        int b = clamp((int) ((c & 0xFF) + 255f * amount), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int mul(int c, float f) {
        int a = (c >>> 24) & 0xFF;
        int r = clamp((int) (((c >>> 16) & 0xFF) * f), 0, 255);
        int g = clamp((int) (((c >>> 8) & 0xFF) * f), 0, 255);
        int b = clamp((int) ((c & 0xFF) * f), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static float smooth(float a, float b, float x) {
        float t = clamp((x - a) / Math.max(0.0001f, b - a), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
