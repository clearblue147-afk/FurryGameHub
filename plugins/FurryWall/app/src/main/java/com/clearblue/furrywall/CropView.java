package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** 图片可拖动/缩放，裁剪框固定；裁剪框比例可在竖屏/横屏之间切换。 */
public final class CropView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint dim = new Paint();
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF crop = new RectF();
    private final ScaleGestureDetector scaleDetector;
    private Bitmap bitmap;
    private float ratio = 0.5f;
    private float scale = 1f, minScale = 1f, maxScale = 4f;
    private float tx, ty;
    private float lastX, lastY;

    public CropView(Context c) {
        super(c);
        setBackgroundColor(Color.BLACK);
        dim.setColor(0x99000000);
        border.setColor(0xFFFFFFFF);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(dp(1));
        grid.setColor(0x55FFFFFF);
        grid.setStrokeWidth(dp(0.7f));
        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                if (bitmap == null) return false;
                float old = scale;
                scale = Math.max(minScale, Math.min(maxScale, scale * d.getScaleFactor()));
                tx = d.getFocusX() - (d.getFocusX() - tx) * (scale / old);
                ty = d.getFocusY() - (d.getFocusY() - ty) * (scale / old);
                constrain();
                invalidate();
                return true;
            }
        });
    }

    public void setAspectRatio(float r) {
        ratio = Math.max(0.1f, Math.min(10f, r));
        layoutCrop();
        if (bitmap != null) fit();
        invalidate();
    }

    public void setBitmap(Bitmap b) {
        bitmap = b;
        layoutCrop();
        fit();
        invalidate();
    }

    public boolean hasBitmap() { return bitmap != null && !bitmap.isRecycled(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        layoutCrop();
        if (bitmap != null) fit();
    }

    private void layoutCrop() {
        float margin = dp(8);
        float maxW = Math.max(1f, getWidth() - margin * 2f);
        float maxH = Math.max(1f, getHeight() - margin * 2f);
        float cw, ch;
        if (ratio >= 1f) {
            cw = maxW;
            ch = cw / ratio;
            if (ch > maxH) { ch = maxH; cw = ch * ratio; }
        } else {
            ch = maxH;
            cw = ch * ratio;
            if (cw > maxW) { cw = maxW; ch = cw / ratio; }
        }
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        crop.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f);
    }

    private void fit() {
        if (bitmap == null || crop.width() <= 0f || crop.height() <= 0f) return;
        minScale = Math.max(crop.width() / bitmap.getWidth(), crop.height() / bitmap.getHeight());
        scale = Math.max(minScale, Math.max(getWidth() / (float) bitmap.getWidth(), getHeight() / (float) bitmap.getHeight()));
        maxScale = Math.max(scale, minScale * 8f);
        tx = crop.centerX() - bitmap.getWidth() * scale / 2f;
        ty = crop.centerY() - bitmap.getHeight() * scale / 2f;
        constrain();
    }

    private void constrain() {
        if (bitmap == null || crop.isEmpty()) return;
        float bw = bitmap.getWidth() * scale, bh = bitmap.getHeight() * scale;
        float minTx = crop.right - bw, maxTx = crop.left;
        float minTy = crop.bottom - bh, maxTy = crop.top;
        tx = Math.max(minTx, Math.min(maxTx, tx));
        ty = Math.max(minTy, Math.min(maxTy, ty));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (bitmap == null) return false;
        scaleDetector.onTouchEvent(e);
        if (e.getPointerCount() == 1 && !scaleDetector.isInProgress()) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getX(); lastY = e.getY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    tx += e.getX() - lastX;
                    ty += e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY();
                    constrain();
                    invalidate();
                    return true;
            }
        }
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (bitmap == null || bitmap.isRecycled()) return;
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(tx, ty);
        c.drawBitmap(bitmap, m, paint);
        c.drawRect(0, 0, getWidth(), crop.top, dim);
        c.drawRect(0, crop.bottom, getWidth(), getHeight(), dim);
        c.drawRect(0, crop.top, crop.left, crop.bottom, dim);
        c.drawRect(crop.right, crop.top, getWidth(), crop.bottom, dim);
        c.drawRect(crop, border);
        for (int i = 1; i < 3; i++) {
            float x = crop.left + crop.width() * i / 3f;
            float y = crop.top + crop.height() * i / 3f;
            c.drawLine(x, crop.top, x, crop.bottom, grid);
            c.drawLine(crop.left, y, crop.right, y, grid);
        }
    }

    public Bitmap getCropBitmap() {
        if (bitmap == null || bitmap.isRecycled() || crop.isEmpty()) return null;
        try {
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(tx, ty);
            Matrix inv = new Matrix();
            if (!m.invert(inv)) return null;
            float[] pts = new float[]{crop.left, crop.top, crop.right, crop.bottom};
            inv.mapPoints(pts);
            int sx = Math.max(0, (int) Math.floor(Math.min(pts[0], pts[2])));
            int sy = Math.max(0, (int) Math.floor(Math.min(pts[1], pts[3])));
            int ex = Math.min(bitmap.getWidth(), (int) Math.ceil(Math.max(pts[0], pts[2])));
            int ey = Math.min(bitmap.getHeight(), (int) Math.ceil(Math.max(pts[1], pts[3])));
            int sw = ex - sx, sh = ey - sy;
            if (sw <= 0 || sh <= 0) return null;
            Bitmap out = Bitmap.createBitmap(bitmap, sx, sy, sw, sh);
            int maxSide = 2160;
            int longSide = Math.max(out.getWidth(), out.getHeight());
            if (longSide > maxSide) {
                float k = maxSide / (float) longSide;
                Bitmap scaled = Bitmap.createScaledBitmap(out,
                        Math.max(1, (int) (out.getWidth() * k)),
                        Math.max(1, (int) (out.getHeight() * k)), true);
                if (scaled != out) out.recycle();
                out = scaled;
            }
            return out;
        } catch (Throwable t) { return null; }
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
}
