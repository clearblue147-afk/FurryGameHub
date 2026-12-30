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

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewGroup;

import java.io.File;
import java.io.InputStream;

/**
 * 液态玻璃背景层：照片按 CENTER_CROP 等比裁切，绝不拉伸；没有照片时用光斑兜底。
 * 预览只替换这一层，不重建活动；取消时恢复已保存的壁纸。
 */
public final class GlassWallpaperView extends View {
    private static final String TAG_WALL = "fgh.glass.wallpaper";
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final boolean dark;
    private final Matrix matrix = new Matrix();
    private Bitmap bitmap;

    public GlassWallpaperView(Context c, WallpaperStore.Resolved resolved) {
        super(c);
        dark = GlassStyle.dark(c);
        setTag(TAG_WALL);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setResolved(resolved);
    }

    public void setResolved(WallpaperStore.Resolved resolved) {
        bitmap = decode(getContext(), resolved, keyOf(resolved));
        requestLayout();
        if (getWidth() > 0 && getHeight() > 0) {
            updateMatrix(getWidth(), getHeight());
            syncBackdrop(getWidth(), getHeight());
        }
        /* 换壁纸时不再 recycle 旧图：解码结果现在进程内共享（缓存），
           回收会让同时开着的另一页「用已回收的位图」直接崩。丢掉引用交给 GC 就行。 */
        invalidate();
    }

    private int washColor() {
        return dark ? 0x24000000 : 0x33FFFFFF;
    }

    private void syncBackdrop(int w, int h) {
        if (bitmap != null && !bitmap.isRecycled() && w > 0 && h > 0) {
            GlassBackdrop.update(bitmap, matrix, w, h, washColor());
        }
    }

    /** 详情页等透明 Activity 会把自己的壁纸尺寸写进全局快照；回到主页时按主页尺寸重建。 */
    void resyncBackdrop() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        updateMatrix(w, h);
        syncBackdrop(w, h);
        invalidate();
    }

    public static void resync(Activity a) {
        GlassWallpaperView v = a == null ? null : find(a.getWindow().getDecorView());
        if (v != null) v.resyncBackdrop();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        updateMatrix(w, h);
        syncBackdrop(w, h);
    }

    private void updateMatrix(int w, int h) {
        if (bitmap == null || w <= 0 || h <= 0) return;
        float scale = Math.max(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
        matrix.reset();
        matrix.setScale(scale, scale);
        matrix.postTranslate((w - bitmap.getWidth() * scale) / 2f,
                (h - bitmap.getHeight() * scale) / 2f);
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (bitmap != null) {
            /* 照片就是原色：不降饱和，也不盖白纱；玻璃只做在卡片和面板上。 */
            updateMatrix(w, h);
            paint.setColorFilter(null);
            paint.setAlpha(255);
            canvas.drawBitmap(bitmap, matrix, paint);
            int wash = washColor();
            if ((wash >>> 24) > 0) {
                paint.setShader(null);
                paint.setColor(wash);
                canvas.drawRect(0, 0, w, h, paint);
            }
            return;
        }

        canvas.drawColor(dark ? 0xFF07080C : 0xFFF6F7FB);
        /* 四个光斑 + 一层薄纱的 shader 现在按「宽高 + 明暗」缓存：
           它们的形状只跟画布尺寸、颜色只跟明暗有关，以前每帧都重新 new 四个
           RadialGradient 和一个 LinearGradient——滚动时就是每秒几百个 native 对象，
           GC 一抖就掉帧，重的机型直接表现为卡住。同一尺寸只建一次，视觉完全一样。 */
        ensureShaders(w, h, dark);
        float[] bx = {w * 0.82f, w * 0.12f, w * 0.55f, w * 0.90f};
        float[] by = {h * 0.10f, h * 0.30f, h * 0.66f, h * 0.92f};
        float[] br = {w * 0.72f, w * 0.68f, w * 0.78f, w * 0.55f};
        for (int i = 0; i < blobs.length; i++) {
            paint.setShader(blobs[i]);
            canvas.drawCircle(bx[i], by[i], br[i], paint);
        }
        paint.setShader(veil);
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    /** 四个光斑的 RadialGradient 与那层薄纱，尺寸或明暗变了才重建。 */
    private RadialGradient[] blobs;
    private LinearGradient veil;
    private int shW = -1, shH = -1;
    private boolean shDark;

    private void ensureShaders(int w, int h, boolean dark) {
        if (blobs != null && veil != null && shW == w && shH == h && shDark == dark) return;
        float[] cxs = {w * 0.82f, w * 0.12f, w * 0.55f, w * 0.90f};
        float[] cys = {h * 0.10f, h * 0.30f, h * 0.66f, h * 0.92f};
        float[] rs = {w * 0.72f, w * 0.68f, w * 0.78f, w * 0.55f};
        int[][] cols = dark
                ? new int[][]{
                    {0x553B82F6, 0x223B82F6, 0x003B82F6},
                    {0x44BF5AF2, 0x22BF5AF2, 0x00BF5AF2},
                    {0x4430D158, 0x2230D158, 0x0030D158},
                    {0x33FF9F0A, 0x18FF9F0A, 0x00FF9F0A}}
                : new int[][]{
                    {0x668FD8FF, 0x338FD8FF, 0x008FD8FF},
                    {0x55FFD1E6, 0x33FFD1E6, 0x00FFD1E6},
                    {0x55B9F5DE, 0x33B9F5DE, 0x00B9F5DE},
                    {0x4DFFE8B8, 0x26FFE8B8, 0x00FFE8B8}};
        blobs = new RadialGradient[4];
        for (int i = 0; i < 4; i++) {
            blobs[i] = new RadialGradient(cxs[i], cys[i], Math.max(1f, rs[i]), cols[i],
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        }
        veil = new LinearGradient(0, 0, w, h,
                dark ? new int[]{0x00000000, 0x22000000, 0x00000000}
                        : new int[]{0x00FFFFFF, 0x1AFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP);
        shW = w;
        shH = h;
        shDark = dark;
    }

    /** 临时预览：只在当前页面的背景层换图，不保存、不重建。 */
    public static void preview(Activity a, WallpaperStore.Resolved resolved) {
        GlassWallpaperView v = find(a.getWindow().getDecorView());
        if (v != null) v.setResolved(resolved);
    }

    public static void cancelPreview(Activity a) {
        preview(a, WallpaperStore.resolve(a));
    }

    private static GlassWallpaperView find(View v) {
        if (v instanceof GlassWallpaperView) return (GlassWallpaperView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                GlassWallpaperView r = find(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 进程内最多留两张解码结果：壁纸是全局同一张，各页重复解码纯属浪费（每次 2~4MB 在主线程）。 */
    private static final java.util.LinkedHashMap<String, Bitmap> CACHE =
            new java.util.LinkedHashMap<String, Bitmap>(4, 0.75f, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Bitmap> e) {
                    /* 淘汰只丢引用：还挂着的页面自己拿着强引用，位图不会被回收 */
                    return size() > 2;
                }
            };

    private static String keyOf(WallpaperStore.Resolved r) {
        if (r == null) return "";
        return r.resId != 0 ? ("res:" + r.resId) : ("file:" + (r.file == null ? "" : r.file.getAbsolutePath()));
    }

    private static Bitmap decode(Context c, WallpaperStore.Resolved r, String key) {
        if (r == null) return null;
        synchronized (CACHE) {
            Bitmap hit = CACHE.get(key);
            if (hit != null && !hit.isRecycled()) return hit;
        }
        Bitmap made = decodeRaw(c, r);
        if (made != null && key != null && key.length() > 0) {
            synchronized (CACHE) { CACHE.put(key, made); }
        }
        return made;
    }

    private static Bitmap decodeRaw(Context c, WallpaperStore.Resolved r) {
        try {
            /* 壁纸只用来铺底，不需要全屏原图：最长边限制到 1600，并用 RGB_565，
               1080p/2K 屏上一张从 ~10MB 降到 ~2~4MB，显著降低启动 OOM 概率。 */
            int max = 1600;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream in;
            if (r.resId != 0) {
                in = c.getResources().openRawResource(r.resId);
                BitmapFactory.decodeStream(in, null, bounds);
                in.close();
            } else if (r.file != null && r.file.isFile()) {
                in = new java.io.FileInputStream(r.file);
                BitmapFactory.decodeStream(in, null, bounds);
                in.close();
            } else return null;
            int sample = 1;
            while (bounds.outWidth / sample > max || bounds.outHeight / sample > max) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            if (r.resId != 0) {
                in = c.getResources().openRawResource(r.resId);
                Bitmap b = BitmapFactory.decodeStream(in, null, opts);
                in.close();
                return b;
            }
            in = new java.io.FileInputStream(r.file);
            Bitmap b = BitmapFactory.decodeStream(in, null, opts);
            in.close();
            return b;
        } catch (Throwable t) {
            return null;
        }
    }
}
