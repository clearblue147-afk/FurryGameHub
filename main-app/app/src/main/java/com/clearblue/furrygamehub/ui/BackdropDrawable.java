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

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * 整页图片背景：把一张图按「铺满并居中裁切」的方式画满整块区域，
 * 用于把 AI 站点的拟人立绘直接当页面背景（而不是当作简介里的插图）。
 */
public final class BackdropDrawable extends Drawable {

    /** 图片资源 id，便于自检与排查。 */
    public final int resId;

    private final Bitmap bitmap;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect src = new Rect();

    public BackdropDrawable(Resources res, int resId, int alpha) {
        this(res, resId, alpha, 0);
    }

    /**
     * @param maxWidthPx 期望的最大解码宽度：立绘原图往往远大于屏幕，按需降采样解码，
     *                   既省内存也减轻打开页面时首帧的压力；传 0 表示按原尺寸解码。
     */
    public BackdropDrawable(Resources res, int resId, int alpha, int maxWidthPx) {
        this.resId = resId;
        try {
            this.bitmap = decode(res, resId, maxWidthPx);
        } catch (Throwable t) {
            throw new IllegalStateException("无法解码背景图片", t);
        }
        paint.setAlpha(Math.max(0, Math.min(255, alpha)));
    }

    /** 解码后的实际尺寸，便于自检确认降采样生效。 */
    public int bitmapWidth() {
        return bitmap == null ? 0 : bitmap.getWidth();
    }

    public int bitmapHeight() {
        return bitmap == null ? 0 : bitmap.getHeight();
    }

    private static Bitmap decode(Resources res, int resId, int maxWidthPx) {
        if (maxWidthPx <= 0) return BitmapFactory.decodeResource(res, resId);

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(res, resId, bounds);

        int sample = 1;
        while (bounds.outWidth > 0 && bounds.outWidth / (sample * 2) >= maxWidthPx) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        return BitmapFactory.decodeResource(res, resId, opts);
    }

    @Override
    public void draw(Canvas canvas) {
        if (bitmap == null || bitmap.getWidth() <= 0 || bitmap.getHeight() <= 0) return;
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;

        float scale = Math.max((float) b.width() / bitmap.getWidth(),
                (float) b.height() / bitmap.getHeight());
        int w = Math.round(bitmap.getWidth() * scale);
        int h = Math.round(bitmap.getHeight() * scale);
        int left = b.left + (b.width() - w) / 2;
        int top = b.top + (b.height() - h) / 2;

        src.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
        canvas.save();
        canvas.clipRect(b);
        canvas.drawBitmap(bitmap, src, new Rect(left, top, left + w, top + h), paint);
        canvas.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(Math.max(0, Math.min(255, alpha)));
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}