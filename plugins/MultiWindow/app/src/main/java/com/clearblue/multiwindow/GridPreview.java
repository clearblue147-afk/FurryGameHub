package com.clearblue.multiwindow;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** 蓝图式分屏画布：格子可点，分割线可在“调比例”模式里直接拖。 */
public final class GridPreview extends View {
    public interface Listener {
        void onPick(int index);

        void onClear(int index);

        void onCutsChanged(float[] colCuts, float[] rowCuts);
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plus = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint name = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tiny = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final GestureDetector gestures;
    private final List<GridCell> cells = new ArrayList<>();
    private int rows = 1, cols = 1;
    private int pressed = -1;
    private Palette p;
    private Listener listener;
    private float[] colCuts = new float[0];
    private float[] rowCuts = new float[0];
    private boolean cutMode;
    private int dragAxis = -1;
    private int dragIndex = -1;

    public GridPreview(Context c, Palette palette) {
        super(c);
        p = palette;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setWillNotDraw(false);
        setClickable(true);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setColor(Color.WHITE);
        tiny.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tiny.setColor(0xAA8FE6CC);
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (cutMode) return;
                int i = indexAt(e.getX(), e.getY());
                if (i >= 0 && listener != null) {
                    pressed = -1;
                    invalidate();
                    listener.onClear(i);
                }
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (cutMode) return false;
                int i = indexAt(e.getX(), e.getY());
                if (i >= 0 && listener != null) {
                    listener.onPick(i);
                    return true;
                }
                return false;
            }
        });
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setCutMode(boolean on) {
        cutMode = on;
        dragAxis = -1;
        dragIndex = -1;
        invalidate();
    }

    public boolean cutMode() {
        return cutMode;
    }

    public void setGrid(int rows, int cols, List<GridCell> list, float[] colCuts, float[] rowCuts) {
        this.rows = Math.max(1, rows);
        this.cols = Math.max(1, cols);
        this.colCuts = normalize(colCuts, this.cols);
        this.rowCuts = normalize(rowCuts, this.rows);
        cells.clear();
        if (list != null) cells.addAll(list);
        requestLayout();
        invalidate();
    }

    private float[] normalize(float[] cuts, int count) {
        int n = Math.max(0, count - 1);
        float[] out = new float[n];
        if (n == 0) return out;
        if (cuts == null || cuts.length != n) {
            for (int i = 0; i < n; i++) out[i] = (i + 1f) / count;
            return out;
        }
        float prev = 0;
        for (int i = 0; i < n; i++) {
            float v = Math.max(0.12f, Math.min(0.88f, cuts[i]));
            if (v <= prev + 0.08f) v = prev + 0.08f;
            if (v > 0.92f) v = 0.92f;
            out[i] = v;
            prev = v;
        }
        if (n > 0 && out[n - 1] > 0.9f) {
            for (int i = 0; i < n; i++) out[i] = (i + 1f) / count;
        }
        return out;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = Ui.dp(getContext(), 226);
        if (getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            h = Ui.dp(getContext(), 158);
        }
        setMeasuredDimension(w, h);
    }

    private float left() {
        return Ui.dp(getContext(), 24);
    }

    private float top() {
        return Ui.dp(getContext(), 24);
    }

    private float right() {
        return getWidth() - Ui.dp(getContext(), 8);
    }

    private float bottom() {
        return getHeight() - Ui.dp(getContext(), 8);
    }

    private float[] xs() {
        float l = left(), r = right();
        float[] out = new float[cols + 1];
        out[0] = l;
        out[cols] = r;
        for (int i = 0; i < cols - 1; i++) out[i + 1] = l + (r - l) * colCuts[i];
        return out;
    }

    private float[] ys() {
        float t = top(), b = bottom();
        float[] out = new float[rows + 1];
        out[0] = t;
        out[rows] = b;
        for (int i = 0; i < rows - 1; i++) out[i + 1] = t + (b - t) * rowCuts[i];
        return out;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float r = Ui.dp(getContext(), 20);
        fill.setColor(p.canvas);
        canvas.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), r, r, fill);

        float[] xs = xs();
        float[] ys = ys();
        float gap = Ui.dp(getContext(), 3);

        tiny.setTextSize(sp(7.5f));
        for (int c = 0; c < cols; c++) {
            String s = "C" + (c + 1);
            canvas.drawText(s, xs[c] + Ui.dp(getContext(), 3),
                    top() - Ui.dp(getContext(), 8), tiny);
        }
        for (int row = 0; row < rows; row++) {
            String s = "R" + (row + 1);
            canvas.drawText(s, Ui.dp(getContext(), 6),
                    ys[row] + Ui.dp(getContext(), 13), tiny);
        }

        dash.setColor(p.canvasLine);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(Ui.dp(getContext(), 1));
        dash.setPathEffect(new DashPathEffect(new float[]{Ui.dp(getContext(), 4),
                Ui.dp(getContext(), 4)}, 0));
        Path guide = new Path();
        for (int c = 1; c < cols; c++) {
            guide.moveTo(xs[c], top() - Ui.dp(getContext(), 2));
            guide.lineTo(xs[c], bottom() + Ui.dp(getContext(), 2));
        }
        for (int row = 1; row < rows; row++) {
            guide.moveTo(left() - Ui.dp(getContext(), 2), ys[row]);
            guide.lineTo(right() + Ui.dp(getContext(), 2), ys[row]);
        }
        canvas.drawPath(guide, dash);

        if (cutMode) {
            fill.setColor(0xFF57DFB8);
            for (int c = 1; c < cols; c++) {
                canvas.drawCircle(xs[c], top() - Ui.dp(getContext(), 1),
                        Ui.dp(getContext(), 5), fill);
                canvas.drawCircle(xs[c], bottom() + Ui.dp(getContext(), 1),
                        Ui.dp(getContext(), 5), fill);
            }
            for (int row = 1; row < rows; row++) {
                canvas.drawCircle(left() - Ui.dp(getContext(), 1), ys[row],
                        Ui.dp(getContext(), 5), fill);
                canvas.drawCircle(right() + Ui.dp(getContext(), 1), ys[row],
                        Ui.dp(getContext(), 5), fill);
            }
        }

        name.setTextSize(sp(10.5f));
        for (int row = 0; row < rows; row++) {
            for (int c = 0; c < cols; c++) {
                int i = row * cols + c;
                box.set(xs[c] + gap / 2, ys[row] + gap / 2,
                        xs[c + 1] - gap / 2, ys[row + 1] - gap / 2);
                GridCell cell = i < cells.size() ? cells.get(i) : null;
                boolean on = cell != null && cell.filled();
                boolean hot = i == pressed && !cutMode;

                fill.setColor(on ? (hot ? 0x4457DFB8 : 0x2A57DFB8) : p.canvasCell);
                canvas.drawRoundRect(box, Ui.dp(getContext(), 9), Ui.dp(getContext(), 9), fill);
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setStrokeWidth(Ui.dp(getContext(), on ? 1.2f : 0.7f));
                stroke.setColor(on ? (hot ? 0xFF8FE6CC : 0x9957DFB8) : 0x2E8FE6CC);
                canvas.drawRoundRect(box, Ui.dp(getContext(), 9), Ui.dp(getContext(), 9), stroke);

                if (on) {
                    Drawable icon = cell.icon();
                    int is = Ui.dp(getContext(), 15);
                    icon.setBounds((int) box.left + Ui.dp(getContext(), 6),
                            (int) box.top + Ui.dp(getContext(), 6),
                            (int) box.left + Ui.dp(getContext(), 6) + is,
                            (int) box.top + Ui.dp(getContext(), 6) + is);
                    icon.draw(canvas);
                    tiny.setColor(0x668FE6CC);
                    tiny.setTextSize(sp(7));
                    canvas.drawText(String.format("%02d", i + 1), box.right - Ui.dp(getContext(), 13),
                            box.top + Ui.dp(getContext(), 11), tiny);

                    String label = TextUtils.ellipsize(cell.label(), name,
                            box.width() - Ui.dp(getContext(), 10), TextUtils.TruncateAt.END).toString();
                    float ty = box.centerY() + Ui.dp(getContext(), 5);
                    canvas.drawText(label, box.left + Ui.dp(getContext(), 5), ty, name);
                } else {
                    plus.setStyle(Paint.Style.STROKE);
                    plus.setStrokeWidth(Ui.dp(getContext(), 1.2f));
                    plus.setColor(0x668FE6CC);
                    float cx = box.centerX(), cy = box.centerY() - Ui.dp(getContext(), 3);
                    float arm = Ui.dp(getContext(), 6);
                    canvas.drawLine(cx - arm, cy, cx + arm, cy, plus);
                    canvas.drawLine(cx, cy - arm, cx, cy + arm, plus);
                    tiny.setColor(0x668FE6CC);
                    tiny.setTextSize(sp(7));
                    String s = getContext().getString(R.string.canvas_empty).replace("+ ", "");
                    float tw = tiny.measureText(s);
                    canvas.drawText(s, box.centerX() - tw / 2f,
                            box.centerY() + Ui.dp(getContext(), 15), tiny);
                }
            }
        }

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Ui.dp(getContext(), 1));
        stroke.setColor(0x6657DFB8);
        float t = Ui.dp(getContext(), 6);
        canvas.drawLine(0, 0, t, 0, stroke);
        canvas.drawLine(0, 0, 0, t, stroke);
        canvas.drawLine(getWidth(), getHeight(), getWidth() - t, getHeight(), stroke);
        canvas.drawLine(getWidth(), getHeight(), getWidth(), getHeight() - t, stroke);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (cutMode) return handleCutTouch(e, action);
        if (action == MotionEvent.ACTION_DOWN) {
            pressed = indexAt(e.getX(), e.getY());
            invalidate();
        }
        boolean handled = gestures.onTouchEvent(e);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            pressed = -1;
            invalidate();
            if (action == MotionEvent.ACTION_UP) performClick();
        }
        return handled || super.onTouchEvent(e);
    }

    private boolean handleCutTouch(MotionEvent e, int action) {
        if (action == MotionEvent.ACTION_DOWN) {
            float threshold = Ui.dp(getContext(), 18);
            float[] xs = xs();
            float[] ys = ys();
            float best = threshold;
            dragAxis = -1;
            for (int c = 1; c < cols; c++) {
                float d = Math.abs(e.getX() - xs[c]);
                if (d < best) {
                    best = d;
                    dragAxis = 0;
                    dragIndex = c - 1;
                }
            }
            for (int row = 1; row < rows; row++) {
                float d = Math.abs(e.getY() - ys[row]);
                if (d < best) {
                    best = d;
                    dragAxis = 1;
                    dragIndex = row - 1;
                }
            }
            return dragAxis >= 0;
        }
        if (action == MotionEvent.ACTION_MOVE && dragAxis >= 0) {
            if (dragAxis == 0) {
                float f = (e.getX() - left()) / (right() - left());
                setCut(true, dragIndex, f);
            } else {
                float f = (e.getY() - top()) / (bottom() - top());
                setCut(false, dragIndex, f);
            }
            invalidate();
            if (listener != null) listener.onCutsChanged(colCuts, rowCuts);
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragAxis = -1;
            dragIndex = -1;
            if (listener != null) listener.onCutsChanged(colCuts, rowCuts);
            return true;
        }
        return dragAxis >= 0;
    }

    private void setCut(boolean col, int index, float f) {
        float[] arr = col ? colCuts : rowCuts;
        int n = arr.length;
        float minStep = col
                ? Ui.dp(getContext(), 56) / Math.max(1, right() - left())
                : Ui.dp(getContext(), 56) / Math.max(1, bottom() - top());
        float lo = index == 0 ? minStep : arr[index - 1] + minStep;
        float hi = index == n - 1 ? 1f - minStep : arr[index + 1] - minStep;
        if (hi < lo) hi = lo;
        arr[index] = Math.max(lo, Math.min(hi, f));
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private int indexAt(float x, float y) {
        float[] xs = xs();
        float[] ys = ys();
        if (x < xs[0] || x > xs[cols] || y < ys[0] || y > ys[rows]) return -1;
        int c = -1, r = -1;
        for (int i = 0; i < cols; i++) if (x >= xs[i] && x <= xs[i + 1]) c = i;
        for (int i = 0; i < rows; i++) if (y >= ys[i] && y <= ys[i + 1]) r = i;
        if (c < 0 || r < 0) return -1;
        return r * cols + c;
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                getResources().getDisplayMetrics());
    }
}
