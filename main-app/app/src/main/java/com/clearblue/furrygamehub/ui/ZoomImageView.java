package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/**
 * 能捏合放大、双击回正的大图；缩到最小时左右一划就翻页。
 *
 * 只在图片容器里吃手势，不往上层漏：弹层靠下滑关闭，这里只在图片区域内拦。
 */
public class ZoomImageView extends ImageView {

    public interface Pager {
        /** 右划 = 上一张，左划 = 下一张。 */
        void onPage(int delta);
    }

    private final Matrix base = new Matrix();
    private final Matrix cur = new Matrix();
    private final float[] tmp = new float[9];
    private final RectF bounds = new RectF();
    private float scale = 1f;
    private float minScale = 1f;
    private float maxScale = 4f;
    private float lastX, lastY;
    private int active = -1;
    private Pager pager;

    private GestureDetector tap;
    private ScaleGestureDetector pinch;

    public ZoomImageView(Context c) {
        super(c);
        setScaleType(ScaleType.MATRIX);
        tap = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (scale > minScale * 1.2f) reset();
                else zoomTo(e.getX(), e.getY(), minScale * 2.4f);
                return true;
            }

            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (scale > minScale * 1.05f || pager == null || a == null || b == null) return false;
                float dx = b.getX() - a.getX();
                if (Math.abs(dx) < Ui.dp(getContext(), 46)) return false;
                pager.onPage(dx > 0 ? -1 : 1);
                return true;
            }
        });
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float next = scale * d.getScaleFactor();
                next = Math.max(minScale, Math.min(maxScale, next));
                float k = next / scale;
                scale = next;
                cur.postScale(k, k, d.getFocusX(), d.getFocusY());
                clamp();
                setImageMatrix(cur);
                return true;
            }
        });
        setOnTouchListener(null);
    }

    public void setPager(Pager p) {
        this.pager = p;
    }

    @Override public void setImageDrawable(Drawable d) {
        super.setImageDrawable(d);
        reset();
    }

    @Override public void setImageBitmap(android.graphics.Bitmap b) {
        super.setImageBitmap(b);
        reset();
    }

    /** 换图后回正：把图片按 FIT_CENTER 摆进容器。 */
    public void reset() {
        Drawable d = getDrawable();
        int w = getWidth(), h = getHeight();
        if (d == null || w <= 0 || h <= 0) return;
        float iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) return;
        float k = Math.min(w / iw, h / ih);
        base.reset();
        base.postScale(k, k);
        base.postTranslate((w - iw * k) / 2f, (h - ih * k) / 2f);
        cur.set(base);
        scale = 1f;
        minScale = 1f;
        setImageMatrix(cur);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        reset();
    }

    /** 无障碍：TalkBack 只认 performClick，覆写了 onTouchEvent 的类必须补上这一条，行为不变。 */
    @Override public boolean performClick() {
        return super.performClick();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        tap.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX();
                lastY = e.getY();
                active = e.getPointerId(0);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (scale > minScale * 1.01f && active >= 0) {
                    int idx = e.findPointerIndex(active);
                    if (idx >= 0) {
                        float dx = e.getX(idx) - lastX;
                        float dy = e.getY(idx) - lastY;
                        cur.postTranslate(dx, dy);
                        clamp();
                        setImageMatrix(cur);
                        lastX = e.getX(idx);
                        lastY = e.getY(idx);
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                active = -1;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return true;
    }

    /** 放大后别把图拖出画面：留一点边不空着。 */
    private void clamp() {
        Drawable d = getDrawable();
        if (d == null) return;
        cur.getValues(tmp);
        bounds.set(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        cur.mapRect(bounds);
        int w = getWidth(), h = getHeight();
        float dx = 0, dy = 0;
        if (bounds.width() <= w) dx = (w - bounds.width()) / 2f - bounds.left;
        else if (bounds.left > 0) dx = -bounds.left;
        else if (bounds.right < w) dx = w - bounds.right;
        if (bounds.height() <= h) dy = (h - bounds.height()) / 2f - bounds.top;
        else if (bounds.top > 0) dy = -bounds.top;
        else if (bounds.bottom < h) dy = h - bounds.bottom;
        if (dx != 0 || dy != 0) cur.postTranslate(dx, dy);
    }

    private void zoomTo(float x, float y, float target) {
        float k = target / scale;
        scale = target;
        cur.postScale(k, k, x, y);
        clamp();
        setImageMatrix(cur);
    }
}
