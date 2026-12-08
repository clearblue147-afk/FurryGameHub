package com.clearblue.svgstudio;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * 矢量点位轨道：显示已放置的点、两端加号、可拖动滑块。
 * 拖滑块只移动十字预览；拖轨道空白会在对应线段上插入一个新点。
 */
public class VectorTrackView extends View {

    public interface Listener {
        void onTrackScrub(float x, float y);
        void onTrackInsert(int index, float x, float y);
        void onTrackAddStart();
        void onTrackAddEnd();
    }

    private static final int MODE_NONE = 0;
    private static final int MODE_SCRUB = 1;
    private static final int MODE_INSERT = 2;

    private final Paint rail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plus = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF knobRect = new RectF();

    private VectorShape shape;
    private float docW = 1000f, docH = 1000f;
    private float crossX, crossY, knobFrac = 0f;
    private float railLeft, railRight, railY;
    private float knobX, knobY;
    private int selected = -1;
    private int mode = MODE_NONE;
    private int pendingIndex = 0;
    private float pendingX, pendingY;
    private Listener listener;
    private int color = 0xFF2E8B74;

    public VectorTrackView(Context c, int color) {
        super(c);
        this.color = color;
        rail.setStrokeWidth(dp(2));
        rail.setStyle(Paint.Style.STROKE);
        rail.setColor(0xFFB9DED3);
        dot.setStyle(Paint.Style.FILL);
        plus.setStyle(Paint.Style.STROKE);
        plus.setStrokeWidth(dp(1.4f));
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
        knob.setStyle(Paint.Style.FILL);
        setBackgroundColor(0xFFF4FBF8);
    }

    public void setListener(Listener l) { listener = l; }
    public void setShape(VectorShape s) { shape = s; invalidate(); }
    public void setDocSize(float w, float h) {
        docW = Math.max(1f, w);
        docH = Math.max(1f, h);
        invalidate();
    }
    public void setSelected(int index) { selected = index; invalidate(); }
    public void setCrosshair(float x, float y) {
        crossX = x;
        crossY = y;
        knobFrac = nearestFrac(x, y);
        invalidate();
    }
    public void setVectorColor(int c) { color = c; invalidate(); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        railLeft = dp(34);
        railRight = Math.max(railLeft + 1, w - dp(34));
        railY = h * 0.54f;
    }

    private android.graphics.PointF posAtFrac(float frac) {
        int n = shape == null ? 0 : shape.size();
        if (n == 0) {
            return new android.graphics.PointF(docW * frac, docH * 0.5f);
        }
        if (n == 1) {
            VectorShape.Pt p = shape.get(0);
            return new android.graphics.PointF(p.x, p.y);
        }
        float total = 0f;
        int segs = n >= 3 ? n : n - 1;
        for (int i = 0; i < segs; i++) {
            VectorShape.Pt a = shape.get(i);
            VectorShape.Pt b = shape.get((i + 1) % n);
            total += (float) Math.hypot(b.x - a.x, b.y - a.y);
        }
        if (total < 1f) {
            VectorShape.Pt p = shape.get(0);
            return new android.graphics.PointF(p.x, p.y);
        }
        float target = Math.max(0f, Math.min(1f, frac)) * total;
        float acc = 0f;
        for (int i = 0; i < segs; i++) {
            VectorShape.Pt a = shape.get(i);
            VectorShape.Pt b = shape.get((i + 1) % n);
            float len = (float) Math.hypot(b.x - a.x, b.y - a.y);
            if (acc + len >= target || i == segs - 1) {
                float t = len < 0.001f ? 0f : (target - acc) / len;
                t = Math.max(0f, Math.min(1f, t));
                return new android.graphics.PointF(a.x + (b.x - a.x) * t,
                        a.y + (b.y - a.y) * t);
            }
            acc += len;
        }
        VectorShape.Pt p = shape.get(n - 1);
        return new android.graphics.PointF(p.x, p.y);
    }

    private float nearestFrac(float x, float y) {
        int n = shape == null ? 0 : shape.size();
        if (n == 0) return Math.max(0f, Math.min(1f, x / Math.max(1f, docW)));
        if (n == 1) return 0.5f;
        float total = 0f;
        float bestDist = Float.MAX_VALUE, bestAlong = 0f;
        int segs = n >= 3 ? n : n - 1;
        for (int i = 0; i < segs; i++) {
            VectorShape.Pt a = shape.get(i);
            VectorShape.Pt b = shape.get((i + 1) % n);
            float dx = b.x - a.x, dy = b.y - a.y;
            float len2 = dx * dx + dy * dy;
            float len = (float) Math.sqrt(len2);
            if (len < 0.001f) {
                total += 0f;
                continue;
            }
            float t = ((x - a.x) * dx + (y - a.y) * dy) / len2;
            t = Math.max(0f, Math.min(1f, t));
            float qx = a.x + dx * t, qy = a.y + dy * t;
            float dist = (float) Math.hypot(qx - x, qy - y);
            if (dist < bestDist) {
                bestDist = dist;
                bestAlong = total + len * t;
            }
            total += len;
        }
        return total < 1f ? 0f : Math.max(0f, Math.min(1f, bestAlong / total));
    }

    private android.graphics.PointF railToDoc(float x) {
        float f = (x - railLeft) / Math.max(1f, railRight - railLeft);
        f = Math.max(0f, Math.min(1f, f));
        return posAtFrac(f);
    }

    /** 拖动/点击轨道时，取最近的线段位置，返回插入索引。 */
    private void resolveInsert(float x) {
        float f = (x - railLeft) / Math.max(1f, railRight - railLeft);
        f = Math.max(0f, Math.min(1f, f));
        int n = shape == null ? 0 : shape.size();
        if (n == 0) {
            pendingIndex = 0;
            pendingX = docW * f;
            pendingY = docH * 0.5f;
            return;
        }
        if (n == 1) {
            VectorShape.Pt p = shape.get(0);
            pendingIndex = (docW * f < p.x) ? 0 : 1;
            pendingX = docW * f;
            pendingY = p.y;
            return;
        }
        float total = 0f;
        int segs = n >= 3 ? n : n - 1;
        for (int i = 0; i < segs; i++) {
            VectorShape.Pt a = shape.get(i);
            VectorShape.Pt b = shape.get((i + 1) % n);
            total += (float) Math.hypot(b.x - a.x, b.y - a.y);
        }
        float target = f * total;
        float acc = 0f;
        for (int i = 0; i < segs; i++) {
            VectorShape.Pt a = shape.get(i);
            VectorShape.Pt b = shape.get((i + 1) % n);
            float len = (float) Math.hypot(b.x - a.x, b.y - a.y);
            if (acc + len >= target || i == segs - 1) {
                float t = len < 0.001f ? 0f : (target - acc) / len;
                t = Math.max(0f, Math.min(1f, t));
                pendingX = a.x + (b.x - a.x) * t;
                pendingY = a.y + (b.y - a.y) * t;
                pendingIndex = i + 1;
                return;
            }
            acc += len;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (railRight <= railLeft) onSizeChanged(getWidth(), getHeight(), 0, 0);
        rail.setColor(0xFFB9DED3);
        canvas.drawLine(railLeft, railY, railRight, railY, rail);

        int n = shape == null ? 0 : shape.size();
        // 两端加号
        drawPlus(canvas, railLeft, railY, true);
        drawPlus(canvas, railRight, railY, false);
        if (n > 0) {
            float[] startEnd = firstLastScreen();
            rail.setColor(0xFF7CC3AE);
            canvas.drawLine(startEnd[0], railY, railLeft, railY, rail);
            canvas.drawLine(startEnd[2], railY, railRight, railY, rail);
        }

        // 点位按路径长度分布
        if (n > 0) {
            for (int i = 0; i < n; i++) {
                float f = fracOfPoint(i);
                float sx = railLeft + (railRight - railLeft) * f;
                dot.setColor(i == selected ? 0xFF1D6B57 : color);
                canvas.drawCircle(sx, railY, dp(i == selected ? 6.5f : 4.2f), dot);
                if (i == selected) {
                    dot.setStyle(Paint.Style.STROKE);
                    dot.setStrokeWidth(dp(1.2f));
                    dot.setColor(0xFF1D6B57);
                    canvas.drawCircle(sx, railY, dp(9f), dot);
                    dot.setStyle(Paint.Style.FILL);
                }
            }
        }

        // 十字在路径上的投影滑块
        float kx = railLeft + (railRight - railLeft) * Math.max(0f, Math.min(1f, knobFrac));
        knobX = kx;
        knobY = railY;
        knob.setColor(0xFFF2FFF9);
        knobRect.set(kx - dp(5), railY - dp(15), kx + dp(5), railY + dp(15));
        canvas.drawRoundRect(knobRect, dp(5), dp(5), knob);
        knob.setStyle(Paint.Style.STROKE);
        knob.setStrokeWidth(dp(1.4f));
        knob.setColor(0xFF1D6B57);
        canvas.drawRoundRect(knobRect, dp(5), dp(5), knob);
        knob.setStyle(Paint.Style.FILL);
        knob.setColor(0xFF1D6B57);
        canvas.drawCircle(kx, railY, dp(3.2f), knob);

        text.setColor(0xFF6C8B82);
        text.setTextSize(dp(8));
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(L10n.t(getContext(), "拖滑块预览 · 拖轨道插点", "拖滑桿預覽 · 拖軌道插點",
                "Drag knob to scrub · drag rail to insert"), dp(9), dp(12), text);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(0xFF2E8B74);
        text.setTextSize(dp(9));
        canvas.drawText(n + " " + L10n.t(getContext(), "点", "點", "pts"),
                getWidth() - dp(9), dp(13), text);
    }

    private void drawPlus(Canvas canvas, float x, float y, boolean left) {
        plus.setColor(0xFF2E8B74);
        plus.setStyle(Paint.Style.STROKE);
        plus.setStrokeWidth(dp(1.4f));
        canvas.drawCircle(x, y, dp(13), plus);
        plus.setStyle(Paint.Style.FILL);
        plus.setColor(0xFF2E8B74);
        canvas.drawLine(x - dp(6), y, x + dp(6), y, plus);
        canvas.drawLine(x, y - dp(6), x, y + dp(6), plus);
    }

    private float[] firstLastScreen() {
        float[] out = new float[4];
        int n = shape == null ? 0 : shape.size();
        if (n == 0) return out;
        VectorShape.Pt a = shape.get(0);
        VectorShape.Pt b = shape.get(n - 1);
        out[0] = railLeft + (railRight - railLeft) * fracOfPoint(0);
        out[1] = a.y;
        out[2] = railLeft + (railRight - railLeft) * fracOfPoint(n - 1);
        out[3] = b.y;
        return out;
    }

    private float fracOfPoint(int index) {
        int n = shape == null ? 0 : shape.size();
        if (n == 0) return 0.5f;
        if (n == 1) return 0.5f;
        float total = 0f, before = 0f;
        int segs = n >= 3 ? n : n - 1;
        for (int i = 0; i < segs; i++) {
            VectorShape.Pt a = shape.get(i);
            VectorShape.Pt b = shape.get((i + 1) % n);
            float len = (float) Math.hypot(b.x - a.x, b.y - a.y);
            if (i < index) before += len;
            total += len;
        }
        return total < 1f ? (index / (float) Math.max(1, n - 1))
                : Math.max(0f, Math.min(1f, before / total));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(x - railLeft, y - railY) <= dp(22)) {
                    if (listener != null) listener.onTrackAddStart();
                    return true;
                }
                if (Math.hypot(x - railRight, y - railY) <= dp(22)) {
                    if (listener != null) listener.onTrackAddEnd();
                    return true;
                }
                if (Math.abs(x - knobX) <= dp(18)) {
                    mode = MODE_SCRUB;
                    scrubTo(x);
                    return true;
                }
                mode = MODE_INSERT;
                resolveInsert(x);
                if (listener != null) listener.onTrackScrub(pendingX, pendingY);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (mode == MODE_SCRUB) {
                    scrubTo(x);
                } else if (mode == MODE_INSERT) {
                    resolveInsert(x);
                    if (listener != null) listener.onTrackScrub(pendingX, pendingY);
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode == MODE_INSERT) {
                    resolveInsert(x);
                    if (listener != null) listener.onTrackInsert(pendingIndex, pendingX, pendingY);
                } else if (mode == MODE_SCRUB) {
                    scrubTo(x);
                }
                mode = MODE_NONE;
                return true;
        }
        return true;
    }

    private void scrubTo(float x) {
        android.graphics.PointF p = railToDoc(x);
        if (listener != null) listener.onTrackScrub(p.x, p.y);
    }
}
