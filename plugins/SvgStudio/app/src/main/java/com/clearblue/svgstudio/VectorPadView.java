package com.clearblue.svgstudio;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * 矢量模式的底部移动板：拖动十字准心移动落点；
 * 选中某个点后，再拖动十字准心就是编辑这个点的位置。
 */
public final class VectorPadView extends View {
    public interface Listener {
        void onPadMove(float docX, float docY);
        void onPadSelect(int index);
        void onPadHandle(int index, int which);
    }

    private int docW = 1000, docH = 1000;
    private VectorShape shape;
    private float crossX, crossY;
    private int selected = -1;
    private Listener listener;
    private float downX, downY, downCrossX, downCrossY;
    private boolean downOnPoint;
    private int downHandle = 0;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF frame = new RectF();
    private float scale = 1f, offX = 0, offY = 0;

    public VectorPadView(Context c, int color) {
        super(c);
        bgPaint.setColor(Color.WHITE);
        gridPaint.setColor(0x16000000);
        gridPaint.setStrokeWidth(dp(1));
        framePaint.setStyle(Paint.Style.STROKE);
        framePaint.setStrokeWidth(dp(1.2f));
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(2));
        handlePaint.setStyle(Paint.Style.FILL);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setStyle(Paint.Style.FILL);
        crossPaint.setStyle(Paint.Style.STROKE);
        crossPaint.setStrokeWidth(dp(1.1f));
        crossPaint.setPathEffect(new DashPathEffect(new float[]{dp(7), dp(6)}, 0));
        pointPaint.setStyle(Paint.Style.FILL);
        setVectorColor(color);
    }

    public void setVectorColor(int color) {
        strokePaint.setColor(color);
        fillPaint.setColor(color);
        crossPaint.setColor(color);
        pointPaint.setColor(color);
        framePaint.setColor((color & 0x00FFFFFF) | 0x33000000);
        invalidate();
    }

    public void setDocSize(int w, int h) {
        docW = Math.max(1, w);
        docH = Math.max(1, h);
        invalidate();
    }

    public void setShape(VectorShape s) {
        shape = s;
        invalidate();
    }

    public void setCrosshair(float x, float y) {
        crossX = x;
        crossY = y;
        invalidate();
    }

    public void setSelected(int index) {
        selected = index;
        invalidate();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFFF4FBF8);
        float pad = dp(8);
        float availW = Math.max(1, getWidth() - pad * 2);
        float availH = Math.max(1, getHeight() - pad * 2);
        scale = Math.min(availW / docW, availH / docH);
        float fw = docW * scale, fh = docH * scale;
        offX = (getWidth() - fw) / 2f;
        offY = (getHeight() - fh) / 2f;
        frame.set(offX, offY, offX + fw, offY + fh);
        framePaint.setStrokeWidth(dp(1));
        canvas.drawRect(frame, framePaint);

        gridPaint.setStrokeWidth(dp(1));
        for (int i = 1; i < 4; i++) {
            float x = offX + fw * i / 4f;
            float y = offY + fh * i / 4f;
            canvas.drawLine(x, offY, x, offY + fh, gridPaint);
            canvas.drawLine(offX, y, offX + fw, y, gridPaint);
        }

        if (shape != null && !shape.isEmpty()) {
            shape.buildPath(path);
            canvas.save();
            canvas.clipRect(frame);
            canvas.translate(offX, offY);
            canvas.scale(scale, scale);
            if (shape.points.size() >= 3 && shape.filled) {
                fillPaint.setStyle(Paint.Style.FILL);
                fillPaint.setAlpha(150);
                canvas.drawPath(path, fillPaint);
            }
            strokePaint.setStyle(Paint.Style.STROKE);
            canvas.drawPath(path, strokePaint);
            canvas.restore();

            for (int i = 0; i < shape.size(); i++) {
                VectorShape.Pt p = shape.get(i);
                float sx = offX + p.x * scale, sy = offY + p.y * scale;
                pointPaint.setStyle(Paint.Style.FILL);
                pointPaint.setAlpha(255);
                pointPaint.setColor(i == selected ? 0xFF1D6B57 : strokePaint.getColor());
                canvas.drawCircle(sx, sy, dp(i == selected ? 5.2f : 3.6f), pointPaint);
            }

            if (selected >= 0 && selected < shape.size()) {
                VectorShape.Pt p = shape.get(selected);
                if (p.curve) {
                    float px = offX + p.x * scale, py = offY + p.y * scale;
                    float ix = offX + p.inX() * scale, iy = offY + p.inY() * scale;
                    float ox = offX + p.outX() * scale, oy = offY + p.outY() * scale;
                    handlePaint.setStyle(Paint.Style.STROKE);
                    handlePaint.setStrokeWidth(dp(1));
                    handlePaint.setColor(0xAA1D6B57);
                    canvas.drawLine(px, py, ix, iy, handlePaint);
                    canvas.drawLine(px, py, ox, oy, handlePaint);
                    handlePaint.setStyle(Paint.Style.FILL);
                    handlePaint.setColor(0xFF2E8B74);
                    canvas.drawCircle(ix, iy, dp(4.2f), handlePaint);
                    canvas.drawCircle(ox, oy, dp(4.2f), handlePaint);
                    handlePaint.setColor(0xFFF2FFF9);
                    canvas.drawCircle(ix, iy, dp(1.8f), handlePaint);
                    canvas.drawCircle(ox, oy, dp(1.8f), handlePaint);
                }
            }
        }

        float cx = offX + crossX * scale;
        float cy = offY + crossY * scale;
        crossPaint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(5)}, 0));
        canvas.drawLine(offX - dp(5), cy, offX + fw + dp(5), cy, crossPaint);
        canvas.drawLine(cx, offY - dp(5), cx, offY + fh + dp(5), crossPaint);
        pointPaint.setStyle(Paint.Style.STROKE);
        pointPaint.setColor(0xFF1D6B57);
        pointPaint.setStrokeWidth(dp(1.2f));
        canvas.drawCircle(cx, cy, dp(5), pointPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                downCrossX = crossX;
                downCrossY = crossY;
                downOnPoint = false;
                downHandle = 0;
                if (shape != null) {
                    // 已选中的曲线点，两端控制点优先命中，便于在下方移动板直接拖控制点。
                    if (selected >= 0 && selected < shape.size()) {
                        VectorShape.Pt sp = shape.get(selected);
                        if (sp.curve) {
                            float r = dp(18);
                            float ix = offX + sp.inX() * scale, iy = offY + sp.inY() * scale;
                            float ox = offX + sp.outX() * scale, oy = offY + sp.outY() * scale;
                            if (Math.hypot(ix - e.getX(), iy - e.getY()) <= r) {
                                downHandle = 1;
                                downCrossX = sp.inX();
                                downCrossY = sp.inY();
                                if (listener != null) listener.onPadHandle(selected, 1);
                                invalidate();
                                return true;
                            }
                            if (Math.hypot(ox - e.getX(), oy - e.getY()) <= r) {
                                downHandle = 2;
                                downCrossX = sp.outX();
                                downCrossY = sp.outY();
                                if (listener != null) listener.onPadHandle(selected, 2);
                                invalidate();
                                return true;
                            }
                        }
                    }
                    float r = dp(20);
                    for (int i = 0; i < shape.size(); i++) {
                        VectorShape.Pt p = shape.get(i);
                        float sx = offX + p.x * scale;
                        float sy = offY + p.y * scale;
                        if (Math.hypot(sx - e.getX(), sy - e.getY()) <= r) {
                            downOnPoint = true;
                            downCrossX = p.x;
                            downCrossY = p.y;
                            if (listener != null) listener.onPadSelect(i);
                            invalidate();
                            break;
                        }
                    }
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                // 相对拖动：无论手指按在移动板哪个位置，都从十字当前位置开始，
                // 按滑动方向小幅移动，不再“点一下就瞬移到手指位置”。
                float dx = (e.getX() - downX) / Math.max(0.001f, scale) * 0.30f;
                float dy = (e.getY() - downY) / Math.max(0.001f, scale) * 0.30f;
                float nx = Math.max(0, Math.min(docW, downCrossX + dx));
                float ny = Math.max(0, Math.min(docH, downCrossY + dy));
                crossX = nx;
                crossY = ny;
                if (listener != null) listener.onPadMove(nx, ny);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                downOnPoint = false;
                downHandle = 0;
                return true;
        }
        return super.onTouchEvent(e);
    }
}
