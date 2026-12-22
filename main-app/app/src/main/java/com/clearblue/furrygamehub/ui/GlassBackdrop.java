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
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;

/**
 * 玻璃的底层背景快照（Background）。
 *
 * 对应设计稿第 01 层：先把壁纸按屏幕裁好并生成多级 LOD，玻璃层只读这份快照，
 * 不从最终画面回采、不拿截图做假模糊。快照在壁纸层绘制前生成，玻璃卡片按
 * 自己在窗口里的位置去采样，所以同一张壁纸切页时不会跟着动。
 */
public final class GlassBackdrop {
    private static volatile Snapshot current;

    private GlassBackdrop() {}

    static final class Snapshot {
        final int width;
        final int height;
        final int[] level0;
        final int[] level1;
        final int[] level2;
        final int[] level3;
        final int l1w, l1h, l2w, l2h, l3w, l3h;
        final int version;
        /** 这张快照在屏幕坐标系里的左上角；壁纸快照是 0,0，页面内反射是内容区原点。 */
        final int originX, originY;
        private Bitmap bitmap0;

        Snapshot(int w, int h, int[] p0, int[] p1, int[] p2, int[] p3,
                 int a1w, int a1h, int a2w, int a2h, int a3w, int a3h, int ver) {
            this(w, h, p0, p1, p2, p3, a1w, a1h, a2w, a2h, a3w, a3h, ver, 0, 0);
        }

        Snapshot(int w, int h, int[] p0, int[] p1, int[] p2, int[] p3,
                 int a1w, int a1h, int a2w, int a2h, int a3w, int a3h, int ver,
                 int ox, int oy) {
            width = w;
            height = h;
            level0 = p0;
            level1 = p1;
            level2 = p2;
            level3 = p3;
            l1w = a1w; l1h = a1h;
            l2w = a2w; l2h = a2h;
            l3w = a3w; l3h = a3h;
            version = ver;
            originX = ox;
            originY = oy;
        }

        /** 供 AGSL 镜头使用的整屏位图；同一版本只建一次，切换壁纸后随快照回收。 */
        synchronized Bitmap bitmap() {
            if (bitmap0 == null || bitmap0.isRecycled()) {
                try {
                    bitmap0 = Bitmap.createBitmap(level0, width, height, Bitmap.Config.ARGB_8888);
                    /* BitmapShader 会按位图 density 再缩放一次；快照本身就是屏幕像素，
                       必须清掉 density，否则玻璃里只采到一小块并被拉成竖条。 */
                    bitmap0.setDensity(Bitmap.DENSITY_NONE);
                } catch (Throwable ignored) {
                    bitmap0 = null;
                }
            }
            return bitmap0;
        }

        int sample(int level, float x, float y) {
            int[] p;
            int w, h;
            if (level <= 0) { p = level0; w = width; h = height; }
            else if (level == 1) { p = level1; w = l1w; h = l1h; }
            else if (level == 2) { p = level2; w = l2w; h = l2h; }
            else { p = level3; w = l3w; h = l3h; }
            if (p == null || w <= 0 || h <= 0) return 0x00000000;
            float sx = (x - originX) * w / (float) Math.max(1, width);
            float sy = (y - originY) * h / (float) Math.max(1, height);
            return bilinear(p, w, h, sx, sy);
        }

        int sampleSplit(int level, float x, float y, float dx, float dy, float amount) {
            int r = sample(level, x + dx * amount, y + dy * amount);
            int g = sample(level, x, y);
            int b = sample(level, x - dx * amount, y - dy * amount);
            return (0xFF000000 & g)
                    | (((r >>> 16) & 0xFF) << 16)
                    | (((g >>> 8) & 0xFF) << 8)
                    | (b & 0xFF);
        }

        private static int bilinear(int[] p, int w, int h, float x, float y) {
            float fx = Math.max(0f, Math.min(w - 1.001f, x));
            float fy = Math.max(0f, Math.min(h - 1.001f, y));
            int x0 = (int) fx, y0 = (int) fy;
            int x1 = Math.min(w - 1, x0 + 1), y1 = Math.min(h - 1, y0 + 1);
            float tx = fx - x0, ty = fy - y0;
            int c00 = p[y0 * w + x0], c10 = p[y0 * w + x1];
            int c01 = p[y1 * w + x0], c11 = p[y1 * w + x1];
            int a = mix(mix(c00 >>> 24, c10 >>> 24, tx), mix(c01 >>> 24, c11 >>> 24, tx), ty);
            int r = mix(mix((c00 >>> 16) & 0xFF, (c10 >>> 16) & 0xFF, tx),
                    mix((c01 >>> 16) & 0xFF, (c11 >>> 16) & 0xFF, tx), ty);
            int g = mix(mix((c00 >>> 8) & 0xFF, (c10 >>> 8) & 0xFF, tx),
                    mix((c01 >>> 8) & 0xFF, (c11 >>> 8) & 0xFF, tx), ty);
            int b = mix(mix(c00 & 0xFF, c10 & 0xFF, tx), mix(c01 & 0xFF, c11 & 0xFF, tx), ty);
            return (a << 24) | (r << 16) | (g << 8) | b;
        }

        private static int mix(int a, int b, float t) {
            return (int) (a + (b - a) * t);
        }
    }

    /**
     * 从一张已绘制的页面位图建立可采样的快照。origin 是位图左上角在屏幕上的位置。
     * 页面层（LayerBackdrop 的 Java 等价）用它记录真实卡片/文字，而不是只记壁纸。
     */
    static Snapshot fromBitmap(Bitmap bitmap, int ox, int oy, int version) {
        if (bitmap == null || bitmap.isRecycled()) return null;
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (w <= 0 || h <= 0) return null;
        try {
            int[] p0 = pixels(bitmap, w, h);
            int w1 = Math.max(1, w / 2), h1 = Math.max(1, h / 2);
            Bitmap b1 = Bitmap.createScaledBitmap(bitmap, w1, h1, true);
            int[] p1 = pixels(b1, w1, h1);
            int w2 = Math.max(1, w1 / 2), h2 = Math.max(1, h1 / 2);
            Bitmap b2 = Bitmap.createScaledBitmap(b1, w2, h2, true);
            int[] p2 = pixels(b2, w2, h2);
            int w3 = Math.max(1, w2 / 2), h3 = Math.max(1, h2 / 2);
            Bitmap b3 = Bitmap.createScaledBitmap(b2, w3, h3, true);
            int[] p3 = pixels(b3, w3, h3);
            b1.recycle();
            b2.recycle();
            b3.recycle();
            return new Snapshot(w, h, p0, p1, p2, p3, w1, h1, w2, h2, w3, h3, version, ox, oy);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static Snapshot get() { return current; }

    static int version() {
        Snapshot s = current;
        return s == null ? 0 : s.version;
    }

    /**
     * 由壁纸层在尺寸/图片变化后调用。matrix 是壁纸 CENTER_CROP 的当前矩阵。
     * 会把屏幕区域先画成一张快照，再逐级减半做 LOD；只保留像素数组，不保留临时位图。
     */
    static void update(Bitmap wallpaper, Matrix matrix, int width, int height, int wash) {
        if (wallpaper == null || wallpaper.isRecycled() || width <= 0 || height <= 0) {
            current = null;
            return;
        }
        Snapshot old = current;
        if (old != null && old.width == width && old.height == height
                && old.version == _lastKey && _lastBitmap == wallpaper) {
            return;
        }
        _lastBitmap = wallpaper;
        try {
            Bitmap screen = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(screen);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(wallpaper, matrix, paint);
            if ((wash >>> 24) > 0) {
                paint.setShader(null);
                paint.setColor(wash);
                canvas.drawRect(0, 0, width, height, paint);
            }

            int[] p0 = pixels(screen, width, height);
            int w1 = Math.max(1, width / 2), h1 = Math.max(1, height / 2);
            Bitmap b1 = Bitmap.createScaledBitmap(screen, w1, h1, true);
            int[] p1 = pixels(b1, w1, h1);
            int w2 = Math.max(1, w1 / 2), h2 = Math.max(1, h1 / 2);
            Bitmap b2 = Bitmap.createScaledBitmap(screen, w2, h2, true);
            int[] p2 = pixels(b2, w2, h2);
            int w3 = Math.max(1, w2 / 2), h3 = Math.max(1, h2 / 2);
            Bitmap b3 = Bitmap.createScaledBitmap(screen, w3, h3, true);
            int[] p3 = pixels(b3, w3, h3);

            b1.recycle();
            b2.recycle();
            b3.recycle();
            screen.recycle();
            _lastKey = _seq++;
            current = new Snapshot(width, height, p0, p1, p2, p3, w1, h1, w2, h2, w3, h3, _lastKey);
            GlassPageCapture.clear();
        } catch (Throwable ignored) {
            current = null;
        }
    }

    private static Bitmap _lastBitmap;
    private static int _lastKey = -1;
    private static int _seq = 1;

    private static int[] pixels(Bitmap b, int w, int h) {
        int[] out = new int[w * h];
        b.getPixels(out, 0, w, 0, 0, w, h);
        return out;
    }
}
