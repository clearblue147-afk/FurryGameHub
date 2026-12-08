package com.clearblue.videowatermark;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * 自研“三层锁”水印 + 双频摩尔纹。
 *
 * 水印不是市面上常见的“居中一行字”：
 * 1) 主水印阵列：每个格子的偏移、角度、透明度由素材指纹推导，不是机械重复；
 * 2) 边缘微文：四边细字，裁掉中间仍然保留来源信息；
 * 3) 指纹点阵：低透明度随机点阵，作为每份素材的唯一指纹。
 * 摩尔纹用两组不同频率的波状细线交叉，再由用户控制粗细、密度和叠加方式。
 */
public final class OverlayRenderer {

    private OverlayRenderer() {}

    public static void draw(Canvas canvas, int w, int h, ProtectSettings s) {
        if (w <= 0 || h <= 0 || s == null) return;
        float base = Math.min(w, h) / 1080f;
        // 文字/自研层与图片层完全分开，互不控制显隐。
        if (s.textEnabled || s.selfEnabled) drawWatermark(canvas, w, h, s, base);
        if (s.imageEnabled) drawImage(canvas, w, h, s, base);
        if (s.moireEnabled) drawMoire(canvas, w, h, s, base);
    }

    public static PorterDuff.Mode blendMode(int v, ProtectSettings s) {
        if (s != null && s.previewMode) return PorterDuff.Mode.SRC_OVER;
        switch (v) {
            case 1: return PorterDuff.Mode.MULTIPLY;
            case 2: return PorterDuff.Mode.SCREEN;
            case 3: return PorterDuff.Mode.OVERLAY;
            default: return PorterDuff.Mode.SRC_OVER;
        }
    }

    private static long seed(ProtectSettings s) {
        String key = (s.text == null ? "" : s.text) + "|" + (s.fingerprint == null ? "" : s.fingerprint);
        long h = 1125899906842597L;
        for (int i = 0; i < key.length(); i++) h = 31 * h + key.charAt(i);
        return h == 0 ? 1 : h;
    }

    /** 导出预合成：只画文字/自研层，不画图片和摩尔纹。 */
    public static void drawTextLayer(Canvas c, int w, int h, ProtectSettings s) {
        float base = Math.min(w, h) / 1080f;
        drawWatermark(c, w, h, s, base);
    }

    /** 导出预合成：只画图片层。 */
    public static void drawImageLayer(Canvas c, int w, int h, ProtectSettings s) {
        float base = Math.min(w, h) / 1080f;
        drawImage(c, w, h, s, base);
    }

    /** 导出预合成：只画摩尔纹层。 */
    public static void drawMoireLayer(Canvas c, int w, int h, ProtectSettings s) {
        float base = Math.min(w, h) / 1080f;
        drawMoire(c, w, h, s, base);
    }

    private static void drawWatermark(Canvas c, int w, int h, ProtectSettings s, float base) {
        String text = s.text == null ? "" : s.text.trim();
        boolean hasText = s.textEnabled && text.length() > 0 && s.textAlpha > 0;
        long seed = seed(s);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(s.textColor);
        p.setAlpha(Math.round(s.textAlpha * 255f / 100f));
        p.setTextSize(Math.max(10f, s.textSize * base));
        p.setTypeface(Typeface.create("sans-serif", s.bold ? Typeface.BOLD : Typeface.NORMAL));
        if (s.italic) p.setTextSkewX(-0.22f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setXfermode(new PorterDuffXfermode(blendMode(s.textBlend, s)));

        if (hasText) {
            drawLayout(c, p, text, w, h, s, seed);
        }
        if (s.selfEnabled) {
            drawFingerprint(c, p, w, h, s, base, seed);
            if (hasText && (s.algorithm == 0 || s.algorithm == 2)) {
                drawEdgeMicro(c, p, text, w, h, s, base);
            }
        }
    }

    private static void drawLayout(Canvas c, Paint p, String text, int w, int h,
                                   ProtectSettings s, long seed) {
        switch (s.textLayout) {
            case 1: drawSingleAt(c, p, text, w, h, 1, s.textRotation); break;
            case 2: drawSingleAt(c, p, text, w, h, 2, s.textRotation); break;
            case 3: drawSingleAt(c, p, text, w, h, 3, s.textRotation); break;
            case 4: drawVertical(c, p, text, w, h, s); break;
            case 5: drawDiagonalBand(c, p, text, w, h, s); break;
            case 6: drawBottomBand(c, p, text, w, h, s); break;
            case 7: drawCornerPair(c, p, text, w, h, s); break;
            default: drawArray(c, p, text, w, h, s, seed); break;
        }
    }

    private static void drawSingleAt(Canvas c, Paint p, String text, int w, int h,
                                     int pos, float rotation) {
        float x = w * 0.5f, y = h * 0.5f;
        if (pos == 2) { x = w * 0.25f; y = h * 0.22f; }
        if (pos == 3) { x = w * 0.75f; y = h * 0.78f; }
        float th = p.descent() - p.ascent();
        c.save();
        c.rotate(rotation, x, y);
        c.drawText(text, x, y - th / 2f + p.descent(), p);
        c.restore();
    }

    private static void drawVertical(Canvas c, Paint p, String text, int w, int h, ProtectSettings s) {
        String[] chars = text.split("");
        if (chars.length == 0) return;
        float line = p.getTextSize() * 1.12f;
        float total = line * chars.length;
        float x = w * 0.86f;
        float y = Math.max(w * 0.08f, (h - total) / 2f);
        c.save();
        c.rotate(90f, x, h * 0.5f);
        for (String ch : chars) {
            if (ch.trim().length() == 0) continue;
            c.drawText(ch, x, y + line, p);
            y += line;
        }
        c.restore();
    }

    private static void drawDiagonalBand(Canvas c, Paint p, String text, int w, int h,
                                         ProtectSettings s) {
        c.save();
        c.rotate(s.textRotation - 8f, w * 0.5f, h * 0.5f);
        int n = 3;
        for (int i = 0; i < n; i++) {
            float x = w * (0.15f + i * 0.35f);
            float y = h * (0.28f + i * 0.22f);
            c.drawText(text, x, y, p);
        }
        c.restore();
    }

    private static void drawBottomBand(Canvas c, Paint p, String text, int w, int h,
                                       ProtectSettings s) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0x66000000);
        float th = p.descent() - p.ascent();
        float band = th * 2.1f;
        c.drawRect(0, h - band, w, h, bg);
        c.drawText(text, w * 0.5f, h - band / 2f - th / 2f + p.descent(), p);
    }

    private static void drawCornerPair(Canvas c, Paint p, String text, int w, int h,
                                       ProtectSettings s) {
        float th = p.descent() - p.ascent();
        c.drawText(text, w * 0.22f, h * 0.18f, p);
        c.drawText(text, w * 0.78f, h * 0.82f - th + p.descent(), p);
    }

    private static void drawImage(Canvas c, int w, int h, ProtectSettings s, float base) {
        Bitmap bm = s.watermarkBitmap;
        if (bm == null || bm.isRecycled() || s.watermarkAlpha <= 0) return;
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        // 图片层只受自己的透明度控制；低透明度保留一个可见下限，避免滑到 1% 直接看不见。
        int alpha = s.watermarkAlpha <= 0 ? 0
                : Math.max(10, Math.round(s.watermarkAlpha * 255f / 100f));
        ip.setAlpha(alpha);
        ip.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
        float tw = w * Math.max(0.08f, Math.min(1f, s.watermarkSize / 100f));
        float th = tw * bm.getHeight() / (float) Math.max(1, bm.getWidth());
        if (th > h * 0.9f) { th = h * 0.9f; tw = th * bm.getWidth() / (float) Math.max(1, bm.getHeight()); }
        float gap = Math.max(4f, 12f * base);
        if (s.watermarkPos == 3) {
            for (float y = gap; y < h; y += th + gap) {
                for (float x = gap; x < w; x += tw + gap) {
                    drawOne(c, bm, x, y, tw, th, s.watermarkRotation, ip, x + tw / 2f, y + th / 2f);
                }
            }
        } else {
            float x = (w - tw) / 2f, y = (h - th) / 2f;
            if (s.watermarkPos == 0) { x = gap; y = gap; }
            if (s.watermarkPos == 2) { x = w - tw - gap; y = h - th - gap; }
            drawOne(c, bm, x, y, tw, th, s.watermarkRotation, ip, x + tw / 2f, y + th / 2f);
        }
    }

    private static void drawOne(Canvas c, Bitmap bm, float x, float y, float tw, float th,
                                float rotation, Paint p, float cx, float cy) {
        c.save();
        c.rotate(rotation, cx, cy);
        c.drawBitmap(bm, null, new RectF(x, y, x + tw, y + th), p);
        c.restore();
    }

    private static void drawSingle(Canvas c, Paint p, String text, int w, int h, ProtectSettings s) {
        float x = w * 0.5f;
        float y = h * 0.5f;
        if (s.textPos == 2) { x = w * 0.14f; y = h * 0.16f; }
        if (s.textPos == 3) { x = w * 0.86f; y = h * 0.84f; }
        float th = p.descent() - p.ascent();
        c.save();
        c.rotate(s.textRotation, x, y);
        c.drawText(text, x, y - th / 2f + p.descent(), p);
        c.restore();
    }

    /** 主水印阵列：格子偏移和角度由指纹决定，避免一眼看出是通用模板。 */
    private static void drawArray(Canvas c, Paint p, String text, int w, int h,
                                  ProtectSettings s, long seed) {
        int count = Math.max(1, Math.min(12, s.textCount));
        int cols = count;
        int rows = Math.max(1, (count + 1) / 2);
        float tw = p.measureText(text);
        float th = p.descent() - p.ascent();
        float cw = (w + tw) / cols;
        float ch = (h + th) / rows;
        int baseAlpha = p.getAlpha();
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < cols; col++) {
                long cell = seed + r * 131L + col * 977L;
                float jx = ((cell % 23) - 11) / 11f * cw * 0.12f;
                float jy = (((cell >> 5) % 23) - 11) / 11f * ch * 0.12f;
                float rot = s.textRotation + (((cell >> 11) % 9) - 4) * 2.2f;
                int alpha = Math.max(45, Math.min(100,
                        (int) Math.round(s.textAlpha * (0.72f + (Math.abs(cell) % 29) / 100f))));
                p.setAlpha(Math.round(alpha * 255f / 100f));
                float x = cw * (col + 0.5f) + jx;
                float y = ch * (r + 0.5f) + jy;
                c.save();
                c.rotate(rot, x, y);
                c.drawText(text, x, y - th / 2f + p.descent(), p);
                c.restore();
            }
        }
        p.setAlpha(baseAlpha);
    }

    /** 指纹点阵：每个素材一套低透明度点阵，裁切后仍能保留可识别的纹理。 */
    private static void drawFingerprint(Canvas c, Paint p, int w, int h, ProtectSettings s,
                                        float base, long seed) {
        int cols = 9;
        int rows = 6;
        float stepX = w / (float) (cols + 1);
        float stepY = h / (float) (rows + 1);
        int oldAlpha = p.getAlpha();
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(Math.round(s.textAlpha * 255f / 100f * 0.22f));
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < cols; col++) {
                long hsh = seed + r * 733L + col * 1877L;
                float jx = ((hsh % 31) - 15) / 15f * stepX * 0.35f;
                float jy = (((hsh >> 7) % 31) - 15) / 15f * stepY * 0.35f;
                float rad = Math.max(1.2f, (float) (1.5 + (Math.abs(hsh) % 5)) * base);
                c.drawCircle(stepX * (col + 1) + jx, stepY * (r + 1) + jy, rad, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(oldAlpha);
    }

    /** 四边微文：很像印刷品边缘的防伪微字，裁掉中间也去不掉。 */
    private static void drawEdgeMicro(Canvas c, Paint p, String text, int w, int h,
                                      ProtectSettings s, float base) {
        int oldAlpha = p.getAlpha();
        float oldSize = p.getTextSize();
        p.setTextSize(Math.max(7f, s.textSize * base * 0.32f));
        p.setAlpha(Math.round(s.textAlpha * 255f / 100f * 0.55f));
        float y = Math.max(12f, s.textSize * base * 0.8f);
        c.drawText(text, w * 0.5f, y, p);
        c.drawText(text, w * 0.5f, h - y * 0.4f, p);
        c.save();
        c.rotate(90, 0, 0);
        c.drawText(text, h * 0.5f, -w + y, p);
        c.restore();
        c.save();
        c.rotate(-90, w, h);
        c.drawText(text, h * 0.5f, -y, p);
        c.restore();
        p.setTextSize(oldSize);
        p.setAlpha(oldAlpha);
    }

    /** 真摩尔纹：按像素生成两组/三组高频光栅的干涉图样，再作为 BitmapShader 铺满画面。 */
    private static void drawMoire(Canvas c, int w, int h, ProtectSettings s, float base) {
        if (s.moireAlpha <= 0) return;
        Bitmap pattern = pattern(w, h, s);
        if (pattern == null) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader shader = new BitmapShader(pattern, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
        Matrix m = new Matrix();
        float scale = 1.15f / Math.max(0.35f, s.moireScale);
        m.postRotate(24f + (s.moireSeed % 7), pattern.getWidth() / 2f, pattern.getHeight() / 2f);
        m.postScale(scale, scale, pattern.getWidth() / 2f, pattern.getHeight() / 2f);
        shader.setLocalMatrix(m);
        p.setShader(shader);
        p.setAlpha(Math.round(s.moireAlpha * 255f / 100f));
        p.setXfermode(new PorterDuffXfermode(blendMode(s.moireBlend, s)));
        c.save();
        switch (s.moireCover) {
            case 1: c.clipRect(0, 0, w, h * 0.42f); break;
            case 2: c.clipRect(w * 0.46f, h * 0.46f, w, h); break;
            case 3: c.clipRect(w * 0.12f, h * 0.18f, w * 0.88f, h * 0.82f); break;
            default: break;
        }
        c.drawRect(0, 0, w, h, p);
        c.restore();
    }

    private static Bitmap patternBitmap;
    private static String patternKey;

    private static Bitmap pattern(int w, int h, ProtectSettings s) {
        int size = Math.max(512, Math.min(1024, Math.max(w, h)));
        String key = s.moireStyle + ":" + s.moireSeed + ":" + s.moireThickness
                + ":" + s.moireColor + ":" + size;
        if (patternBitmap != null && key.equals(patternKey)) return patternBitmap;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] px = new int[size * size];
        int cr = Color.red(s.moireColor), cg = Color.green(s.moireColor), cb = Color.blue(s.moireColor);
        double seed = s.moireSeed;
        double p1 = (seed % 1000) / 1000.0 * Math.PI * 2;
        double p2 = ((seed / 1000) % 1000) / 1000.0 * Math.PI * 2;
        double p3 = ((seed / 100000) % 1000) / 1000.0 * Math.PI * 2;
        double f = 34.0 + (seed % 9);
        double thick = Math.max(1, s.moireThickness);
        double nx = size, ny = size;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double v;
                if (s.moireStyle == 1) {
                    // 交叉网纹：两组夹角很小的细线，相交处产生摩尔条带
                    double a1 = 0.72, a2 = 0.84;
                    double u1 = x * Math.cos(a1) + y * Math.sin(a1);
                    double u2 = x * Math.cos(a2) + y * Math.sin(a2);
                    v = band(Math.abs(Math.sin(u1 / nx * f * Math.PI * 2 + p1)), thick)
                            + band(Math.abs(Math.sin(u2 / nx * (f + 1.7) * Math.PI * 2 + p2)), thick);
                    v = Math.min(1.0, v * 0.9);
                } else if (s.moireStyle == 2) {
                    // 径向干涉：两个稍微错开的点波源
                    double r1 = Math.hypot(x - nx * 0.42, y - ny * 0.46);
                    double r2 = Math.hypot(x - nx * 0.57, y - ny * 0.53);
                    v = 0.55 * Math.abs(Math.sin(r1 / nx * f * Math.PI * 2 + p1))
                            + 0.45 * Math.abs(Math.sin(r2 / nx * (f + 1.3) * Math.PI * 2 + p2));
                    v = Math.min(1.0, v);
                } else if (s.moireStyle == 3) {
                    // 波纹干涉：两个不同频率的斜波
                    double u1 = x * 0.62 + y * 0.38;
                    double u2 = x * 0.55 + y * 0.45;
                    v = 0.5 + 0.5 * Math.sin(u1 / nx * f * Math.PI * 2 + p1
                            + Math.sin(u2 / ny * (f * 0.7) * Math.PI * 2 + p2) * 1.8);
                } else {
                    // 织物斜纹：两组频率/角度都只差一点的细光栅，叠加出真实莫尔条带；
                    // 再用低频相位扰动把条带弯成布料/屏幕摩尔纹那种弧形。
                    double a1 = 0.72, a2 = 0.745;
                    double f1 = 70.0 + (seed % 5), f2 = 72.5 + (seed % 7);
                    double u1 = x * Math.cos(a1) + y * Math.sin(a1);
                    double u2 = x * Math.cos(a2) + y * Math.sin(a2);
                    double rr = Math.hypot(x - nx * 0.45, y - ny * 0.5);
                    double warp = Math.sin((x * 0.78 + y * 0.22) / nx * Math.PI * 2 * 2.2 + p3) * 3.4
                            + Math.sin((x * 0.21 - y * 0.71) / ny * Math.PI * 2 * 1.7 + p1) * 2.1
                            + Math.sin(rr / nx * Math.PI * 2 * 2.0 + p2) * 2.6;
                    double s1 = Math.sin(u1 / nx * Math.PI * 2 * f1 + p1 + warp);
                    double s2 = Math.sin(u2 / nx * Math.PI * 2 * f2 + p2 + warp * 1.08);
                    double carrier = Math.pow(Math.abs((s1 + s2) * 0.5), 5.0);
                    double env = 0.5 + 0.5 * Math.cos((u1 / nx * f1 - u2 / nx * f2)
                            * Math.PI * 2 + p1 - p2 + warp * 1.6);
                    v = carrier * (0.55 + 0.45 * env);
                }
                int a = (int) Math.round(255 * Math.max(0.0, Math.min(1.0, v)));
                px[y * size + x] = Color.argb(a, cr, cg, cb);
            }
        }
        bm.setPixels(px, 0, size, 0, 0, size, size);
        if (patternBitmap != null) patternBitmap.recycle();
        patternBitmap = bm;
        patternKey = key;
        return bm;
    }

    /** 把一条正弦细线压成“线”的强度，thickness 越大线越粗。 */
    private static double band(double raw, double thickness) {
        double p = Math.max(2.0, 18.0 - thickness * 1.2);
        return Math.pow(Math.max(0, Math.min(1, raw)), p);
    }

    /** 预览边框，提示这里是保护层。 */
    public static void border(Canvas c, int w, int h, int color) {
        Paint p = new Paint();
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        c.drawRoundRect(new RectF(1, 1, w - 1, h - 1), 6, 6, p);
    }
}
