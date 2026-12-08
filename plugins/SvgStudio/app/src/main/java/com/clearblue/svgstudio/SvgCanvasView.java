package com.clearblue.svgstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.caverock.androidsvg.SVG;

/** 底图 + SVG 叠加预览，支持双指缩放、拖动和按底图像素取色。 */
public class SvgCanvasView extends View {
    public interface OnColorPick { void onPick(int color, float x, float y); }

    public interface OnVector {
        void onAddPoint(float x, float y);
        void onSelectPoint(int index);
        void onMovePoint(int index, float x, float y);
        void onSelectHandle(int index, int which);
        void onMoveHandle(int index, int which, float x, float y);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint checker = new Paint();
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Matrix inverse = new Matrix();
    private final RectF docRect = new RectF();
    private final Path vectorPath = new Path();

    private Bitmap base;
    private SVG svg;
    private int docW = 1, docH = 1;
    private float fit = 1f, zoom = 1f, panX = 0f, panY = 0f;
    private float lastFocusX, lastFocusY;
    private boolean pickMode;
    private String emptyText = "导入图片";
    private OnColorPick pickListener;

    private boolean vectorMode;
    private VectorShape vectorShape;
    private VectorScene vectorScene;
    private float crossX, crossY;
    private int vectorSelected = -1;
    private int vectorHandle = 0;
    private int vectorColor = 0xFF16B98C;
    private OnVector vectorListener;
    private int draggingPoint = -1;
    private int draggingHandlePoint = -1;
    private int draggingHandleWhich = 0;
    private boolean suppressTap;

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    public SvgCanvasView(Context c) {
        super(c);
        setWillNotDraw(false);
        checker.setColor(0xFFE5EAE8);
        border.setColor(0x22000000);
        border.setStrokeWidth(dp(1));
        vectorPaint.setStrokeJoin(Paint.Join.ROUND);
        vectorPaint.setStrokeCap(Paint.Cap.ROUND);
        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScaleBegin(ScaleGestureDetector d) {
                lastFocusX = d.getFocusX();
                lastFocusY = d.getFocusY();
                buildMatrix();
                return true;
            }
            @Override public boolean onScale(ScaleGestureDetector d) {
                float next = clamp(zoom * d.getScaleFactor(), 0.45f, 9f);
                if (Math.abs(next - zoom) < 0.001f) return true;
                buildMatrix();
                float[] p = {d.getFocusX(), d.getFocusY()};
                inverse.mapPoints(p);
                zoom = next;
                buildMatrix();
                float[] q = {0f, 0f};
                matrix.mapPoints(q, p);
                panX += d.getFocusX() - q[0];
                panY += d.getFocusY() - q[1];
                clampPan();
                buildMatrix();
                invalidate();
                return true;
            }
        });
        gestureDetector = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (e2.getPointerCount() > 1) return false;
                if (vectorMode && (draggingPoint >= 0 || draggingHandlePoint >= 0)) return true;
                panX -= dx;
                panY -= dy;
                clampPan();
                invalidate();
                return true;
            }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                if (vectorMode) {
                    if (suppressTap || base == null) return false;
                    float[] p = {e.getX(), e.getY()};
                    buildMatrix();
                    inverse.mapPoints(p);
                    float x = clamp(p[0], 0f, docW);
                    float y = clamp(p[1], 0f, docH);
                    crossX = x;
                    crossY = y;
                    if (vectorListener != null) vectorListener.onAddPoint(x, y);
                    invalidate();
                    return true;
                }
                if (!pickMode) return false;
                pickAt(e.getX(), e.getY());
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (!pickMode && !vectorMode) {
                    resetView();
                    return true;
                }
                return false;
            }
        });
    }

    public void setEmptyText(String s) { emptyText = s; invalidate(); }
    public void setPickMode(boolean on) { pickMode = on; invalidate(); }
    public boolean isPickMode() { return pickMode; }
    public void setOnColorPick(OnColorPick l) { pickListener = l; }

    public void setVectorMode(boolean on) {
        vectorMode = on;
        suppressTap = false;
        draggingPoint = -1;
        draggingHandlePoint = -1;
        invalidate();
    }
    public boolean isVectorMode() { return vectorMode; }
    public void setVectorListener(OnVector l) { vectorListener = l; }
    public void setVectorShape(VectorShape s) { vectorShape = s; invalidate(); }
    public void setVectorScene(VectorScene scene) { vectorScene = scene; invalidate(); }
    public void setVectorColor(int color) { vectorColor = color; invalidate(); }
    public void setVectorSelection(int point, int handle) {
        vectorSelected = point;
        vectorHandle = handle;
        invalidate();
    }
    public void setCrosshair(float x, float y) {
        crossX = x;
        crossY = y;
        invalidate();
    }
    public float crosshairX() { return crossX; }
    public float crosshairY() { return crossY; }

    public void setContent(Bitmap bmp, String code) {
        base = bmp;
        docW = bmp == null ? 1 : bmp.getWidth();
        docH = bmp == null ? 1 : bmp.getHeight();
        docRect.set(0, 0, docW, docH);
        svg = null;
        if (code != null) {
            try { svg = SvgUtil.parse(code, docW, docH); } catch (Throwable ignored) {}
        }
        resetView();
    }

    public boolean setSvg(String code) {
        try {
            SVG next = SvgUtil.parse(code, docW, docH);
            svg = next;
            invalidate();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public void resetView() {
        if (getWidth() == 0 || getHeight() == 0) { invalidate(); return; }
        float pad = dp(12);
        fit = Math.min((getWidth() - pad * 2) / (float) Math.max(1, docW),
                (getHeight() - pad * 2) / (float) Math.max(1, docH));
        if (fit <= 0) fit = 0.1f;
        zoom = 1f;
        panX = 0f;
        panY = 0f;
        invalidate();
    }

    public void zoomBy(float factor) {
        zoom = clamp(zoom * factor, 0.45f, 9f);
        clampPan();
        invalidate();
    }

    public int zoomPercent() {
        return Math.round(zoom * 100);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private float viewCenterX() { return getWidth() / 2f; }
    private float viewCenterY() { return getHeight() / 2f; }

    private void clampPan() {
        float shownW = docW * fit * zoom;
        float shownH = docH * fit * zoom;
        float maxX = Math.max(0, (shownW - getWidth()) / 2f + dp(24));
        float maxY = Math.max(0, (shownH - getHeight()) / 2f + dp(24));
        panX = clamp(panX, -maxX, maxX);
        panY = clamp(panY, -maxY, maxY);
    }

    private void buildMatrix() {
        // 直接写入最终矩阵：图片中心始终落在预览区中心，再叠加缩放与拖动。
        // 不依赖 postTranslate 的复合顺序，避免不同 ROM 上出现“中心跑到右下角”。
        float scale = fit * zoom;
        float tx = (getWidth() - docW * scale) / 2f + panX;
        float ty = (getHeight() - docH * scale) / 2f + panY;
        matrix.setValues(new float[]{
                scale, 0f, tx,
                0f, scale, ty,
                0f, 0f, 1f
        });
        inverse.reset();
        matrix.invert(inverse);
    }

    private void pickAt(float sx, float sy) {
        if (base == null) return;
        buildMatrix();
        float[] p = {sx, sy};
        inverse.mapPoints(p);
        int x = Math.round(p[0]);
        int y = Math.round(p[1]);
        if (x < 0 || y < 0 || x >= base.getWidth() || y >= base.getHeight()) return;
        int color = base.getPixel(x, y);
        if (pickListener != null) pickListener.onPick(color, x, y);
    }

    private int hitPoint(float sx, float sy) {
        if (vectorShape == null) return -1;
        buildMatrix();
        float r = dp(26);
        for (int i = 0; i < vectorShape.size(); i++) {
            VectorShape.Pt p = vectorShape.get(i);
            float[] q = {p.x, p.y};
            matrix.mapPoints(q);
            if (Math.hypot(q[0] - sx, q[1] - sy) <= r) return i;
        }
        return -1;
    }

    private int hitHandle(float sx, float sy) {
        if (vectorShape == null || vectorSelected < 0 || vectorSelected >= vectorShape.size()) return 0;
        VectorShape.Pt p = vectorShape.get(vectorSelected);
        if (!p.curve) return 0;
        buildMatrix();
        float r = dp(16);
        float[] q = {p.inX(), p.inY()};
        matrix.mapPoints(q);
        if (Math.hypot(q[0] - sx, q[1] - sy) <= r) return 1;
        q[0] = p.outX(); q[1] = p.outY();
        matrix.mapPoints(q);
        if (Math.hypot(q[0] - sx, q[1] - sy) <= r) return 2;
        return 0;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        resetView();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        lastFocusX = e.getX();
        lastFocusY = e.getY();
        if (pickMode) {
            gestureDetector.onTouchEvent(e);
            invalidate();
            return true;
        }
        if (vectorMode) {
            scaleDetector.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    suppressTap = false;
                    draggingPoint = -1;
                    draggingHandlePoint = -1;
                    int hp = hitPoint(e.getX(), e.getY());
                    if (hp >= 0) {
                        vectorSelected = hp;
                        vectorHandle = 0;
                        draggingPoint = hp;
                        suppressTap = true;
                        if (vectorListener != null) vectorListener.onSelectPoint(hp);
                        invalidate();
                        return true;
                    }
                    int hh = hitHandle(e.getX(), e.getY());
                    if (hh != 0) {
                        vectorHandle = hh;
                        draggingHandlePoint = vectorSelected;
                        draggingHandleWhich = hh;
                        suppressTap = true;
                        if (vectorListener != null) vectorListener.onSelectHandle(vectorSelected, hh);
                        invalidate();
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (draggingHandlePoint >= 0) {
                        float[] p = {e.getX(), e.getY()};
                        inverse.mapPoints(p);
                        if (vectorListener != null) {
                            vectorListener.onMoveHandle(draggingHandlePoint, draggingHandleWhich, p[0], p[1]);
                        }
                        invalidate();
                        return true;
                    }
                    if (draggingPoint >= 0) {
                        float[] p = {e.getX(), e.getY()};
                        inverse.mapPoints(p);
                        float nx = clamp(p[0], 0f, docW);
                        float ny = clamp(p[1], 0f, docH);
                        crossX = nx; crossY = ny;
                        if (vectorListener != null) vectorListener.onMovePoint(draggingPoint, nx, ny);
                        invalidate();
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    draggingPoint = -1;
                    draggingHandlePoint = -1;
                    break;
            }
            gestureDetector.onTouchEvent(e);
            invalidate();
            return true;
        }
        scaleDetector.onTouchEvent(e);
        gestureDetector.onTouchEvent(e);
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        canvas.drawColor(0xFFF4F6F5);
        int cell = dp(12);
        checker.setColor(0xFFE5EAE8);
        for (int y = 0; y < h; y += cell) {
            for (int x = 0; x < w; x += cell) {
                if (((x / cell) + (y / cell)) % 2 == 0) canvas.drawRect(x, y, x + cell, y + cell, checker);
            }
        }
        if (base == null) {
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
            t.setColor(0xFF5A6B66);
            t.setTextSize(dp(14));
            t.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(emptyText, w / 2f, h / 2f, t);
            return;
        }
        buildMatrix();
        canvas.save();
        canvas.concat(matrix);
        canvas.clipRect(docRect);
        paint.setFilterBitmap(true);
        canvas.drawBitmap(base, null, docRect, paint);
        if (!(vectorMode && vectorShape != null && !vectorShape.isEmpty()) && svg != null) {
            try { svg.renderToCanvas(canvas, docRect); } catch (Throwable ignored) {}
        }
        if (vectorMode && vectorScene != null && vectorScene.layers != null) {
            vectorScene.ensure();
            for (int i = 0; i < vectorScene.layers.size(); i++) {
                VectorShape layer = vectorScene.layers.get(i);
                if (layer == null || layer.isEmpty()) continue;
                boolean active = i == vectorScene.active;
                int lc = layerColor(layer);
                layer.buildPath(vectorPath);
                if (layer.size() >= 3 && layer.filled) {
                    vectorPaint.setStyle(Paint.Style.FILL);
                    vectorPaint.setColor((lc & 0x00FFFFFF) | (active ? 0xB3000000 : 0x55000000));
                    canvas.drawPath(vectorPath, vectorPaint);
                }
                vectorPaint.setStyle(Paint.Style.STROKE);
                vectorPaint.setColor((lc & 0x00FFFFFF) | (active ? 0xFF000000 : 0x99000000));
                vectorPaint.setStrokeWidth(active ? Math.max(dp(2), dp(2.2f))
                        : Math.max(dp(1), dp(1.4f)));
                canvas.drawPath(vectorPath, vectorPaint);
            }
        } else if (vectorMode && vectorShape != null && !vectorShape.isEmpty()) {
            vectorShape.buildPath(vectorPath);
            if (vectorShape.size() >= 3 && vectorShape.filled) {
                vectorPaint.setStyle(Paint.Style.FILL);
                vectorPaint.setColor((vectorColor & 0x00FFFFFF) | 0xB3000000);
                canvas.drawPath(vectorPath, vectorPaint);
            }
            vectorPaint.setStyle(Paint.Style.STROKE);
            vectorPaint.setColor(vectorColor);
            vectorPaint.setStrokeWidth(Math.max(dp(2), dp(2.2f)));
            canvas.drawPath(vectorPath, vectorPaint);
        }
        canvas.restore();

        // 画布边界，让用户知道导出范围
        float[] pts = {0, 0, docW, docH};
        matrix.mapPoints(pts);
        canvas.drawRect(Math.min(pts[0], pts[2]), Math.min(pts[1], pts[3]),
                Math.max(pts[0], pts[2]), Math.max(pts[1], pts[3]), border);

        if (pickMode) {
            Paint cross = new Paint(Paint.ANTI_ALIAS_FLAG);
            cross.setColor(0xCC0C8A67);
            cross.setStrokeWidth(dp(1.5f));
            canvas.drawCircle(lastFocusX, lastFocusY, dp(14), cross);
            canvas.drawLine(lastFocusX - dp(18), lastFocusY, lastFocusX + dp(18), lastFocusY, cross);
            canvas.drawLine(lastFocusX, lastFocusY - dp(18), lastFocusX, lastFocusY + dp(18), cross);
        }

        if (vectorMode) drawVectorOverlay(canvas);
    }

    private int layerColor(VectorShape layer) {
        String hex = layer == null ? "" : layer.color;
        if (hex != null && hex.matches("#[0-9a-fA-F]{6}")) {
            try { return Color.parseColor(hex); } catch (Throwable ignored) {}
        }
        return vectorColor;
    }

    private void drawVectorOverlay(Canvas canvas) {
        if (vectorShape != null) {
            for (int i = 0; i < vectorShape.size(); i++) {
                VectorShape.Pt p = vectorShape.get(i);
                float[] q = {p.x, p.y};
                matrix.mapPoints(q);
                boolean sel = i == vectorSelected;
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setStyle(Paint.Style.FILL);
                dot.setColor(sel ? 0xFF0C8A67 : 0xFF16B98C);
                canvas.drawCircle(q[0], q[1], dp(sel ? 6.2f : 4.4f), dot);
                dot.setStyle(Paint.Style.STROKE);
                dot.setStrokeWidth(dp(1.8f));
                dot.setColor(0xFFF4FFFB);
                canvas.drawCircle(q[0], q[1], dp(sel ? 6.2f : 4.4f), dot);
                if (sel && p.curve) {
                    float[] in = {p.inX(), p.inY()};
                    float[] out = {p.outX(), p.outY()};
                    matrix.mapPoints(in);
                    matrix.mapPoints(out);
                    Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
                    line.setStyle(Paint.Style.STROKE);
                    line.setColor(0xCC0C8A67);
                    line.setStrokeWidth(dp(1));
                    line.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(4)}, 0));
                    canvas.drawLine(q[0], q[1], in[0], in[1], line);
                    canvas.drawLine(q[0], q[1], out[0], out[1], line);
                    line.setPathEffect(null);
                    line.setStyle(Paint.Style.FILL);
                    line.setColor(vectorHandle == 1 ? 0xFFF0A93B : 0xFF0C8A67);
                    canvas.drawCircle(in[0], in[1], dp(vectorHandle == 1 ? 6 : 4.4f), line);
                    line.setColor(vectorHandle == 2 ? 0xFFF0A93B : 0xFF0C8A67);
                    canvas.drawCircle(out[0], out[1], dp(vectorHandle == 2 ? 6 : 4.4f), line);
                    line.setStyle(Paint.Style.STROKE);
                    line.setStrokeWidth(dp(1.5f));
                    line.setColor(0xFFF4FFFB);
                    canvas.drawCircle(in[0], in[1], dp(vectorHandle == 1 ? 6 : 4.4f), line);
                    canvas.drawCircle(out[0], out[1], dp(vectorHandle == 2 ? 6 : 4.4f), line);
                }
            }
        }

        float[] c = {crossX, crossY};
        matrix.mapPoints(c);
        Paint cross = new Paint(Paint.ANTI_ALIAS_FLAG);
        cross.setStyle(Paint.Style.STROKE);
        cross.setColor(0xCC0C8A67);
        cross.setStrokeWidth(dp(1.2f));
        cross.setPathEffect(new DashPathEffect(new float[]{dp(9), dp(7)}, 0));
        // 准心一直延伸到屏幕边缘外，作为落点参考线。
        canvas.drawLine(0, c[1], getWidth(), c[1], cross);
        canvas.drawLine(c[0], 0, c[0], getHeight(), cross);
        cross.setPathEffect(null);
        cross.setColor(0xFF0C8A67);
        canvas.drawCircle(c[0], c[1], dp(7), cross);
        canvas.drawLine(c[0] - dp(11), c[1], c[0] + dp(11), c[1], cross);
        canvas.drawLine(c[0], c[1] - dp(11), c[0], c[1] + dp(11), cross);
    }

    private static float clamp(float v, float a, float b) {
        return v < a ? a : (v > b ? b : v);
    }
}
