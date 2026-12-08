package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * 波形面板：灰色画原始波形、主色画处理后的波形，两者的差别就是「改没改」的直接证据。
 *
 * 支持横向放大（只把横向拉长，纵向幅度不变）：放大后只显示一段窗口，配合扩展进度条平移视角，
 * 就可以在很小的一段上反复细调。拖动可以拉出选区，点一下取消选区并把播放头挪到该处。
 */
public final class WaveView extends View {

    /** 选区变化回调：startMs / endMs 为 -1 表示已取消选择。 */
    public interface SelectionListener {
        void onSelectionChanged(int startMs, int endMs);
    }

    /** 每一列最多采样多少个点：长音频只抽样，保证绘制不等卡。 */
    private static final int MAX_COL_SAMPLES = 512;
    /** 横向放大倍数上限。 */
    public static final float MAX_ZOOM = 64f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Editor editor;
    private Palette palette;
    private SelectionListener listener;

    private int playheadMs;
    /** 横向放大倍数（1 表示整段显示）。 */
    private float zoom = 1f;
    /** 当前显示窗口左端对应的毫秒位置。 */
    private int viewStartMs;

    private float downX;
    private int dragAnchorMs;
    private boolean dragging;

    public WaveView(Context c) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setPalette(Palette p) {
        this.palette = p;
        invalidate();
    }

    public void setEditor(Editor e) {
        this.editor = e;
        clampView();
        invalidate();
    }

    public Editor editor() {
        return editor;
    }

    public void setSelectionListener(SelectionListener l) {
        this.listener = l;
    }

    public void setPlayhead(int ms) {
        this.playheadMs = Math.max(0, ms);
        invalidate();
    }

    public int playheadMs() {
        return playheadMs;
    }

    // ---------- 横向放大与显示窗口 ----------

    public void setZoom(float z) {
        this.zoom = Math.max(1f, Math.min(MAX_ZOOM, z));
        clampView();
        invalidate();
    }

    public float zoom() {
        return zoom;
    }

    public void setViewStartMs(int ms) {
        this.viewStartMs = ms;
        clampView();
        invalidate();
    }

    public int viewStartMs() {
        return viewStartMs;
    }

    public int durationMs() {
        return editor == null ? 0 : editor.durationMs();
    }

    /** 当前显示窗口的毫秒长度。 */
    public int windowMs() {
        int dur = durationMs();
        if (dur <= 0) return 1;
        return Math.max(1, Math.round(dur / zoom));
    }

    /** 把显示窗口的中心对准给定位置（播放跟随时用）。 */
    public void centerOn(int ms) {
        setViewStartMs(ms - windowMs() / 2);
    }

    /** 窗口中心对应的毫秒位置。 */
    public int centerMs() {
        return viewStartMs + windowMs() / 2;
    }

    private void clampView() {
        int dur = durationMs();
        int win = windowMs();
        if (dur <= 0 || win >= dur) {
            viewStartMs = 0;
            return;
        }
        if (viewStartMs > dur - win) viewStartMs = Math.max(0, dur - win);
        if (viewStartMs < 0) viewStartMs = 0;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : Ui.dp(getContext(), 120);
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h);
    }

    // ---------- 坐标换算 ----------

    private float padPx() {
        return Ui.dp(getContext(), 8);
    }

    /** 让所有波形绘制都落在面板内部（避免越界裁切）。 */
    private float usableLeft() {
        return padPx() + 1.5f;
    }

    private float usableRight() {
        return Math.max(usableLeft() + 1f, getWidth() - padPx() - 1.5f);
    }

    /** 横坐标换算成毫秒（按当前显示窗口，面板外的点会被夹到两端）。 */
    public int msAt(float x) {
        if (editor == null || durationMs() <= 0) return 0;
        float l = usableLeft();
        float r = usableRight();
        float k = (x - l) / Math.max(1f, r - l);
        if (k < 0f) k = 0f;
        if (k > 1f) k = 1f;
        return viewStartMs + Math.round(k * windowMs());
    }

    /** 毫秒换算成横坐标。 */
    public float xAt(int ms) {
        float l = usableLeft();
        float r = usableRight();
        int win = windowMs();
        float k = (ms - viewStartMs) / (float) Math.max(1, win);
        if (k < 0f) k = 0f;
        if (k > 1f) k = 1f;
        return l + k * (r - l);
    }

    /** 该时间点是否落在当前显示窗口内。 */
    private boolean inWindow(int ms) {
        return ms >= viewStartMs && ms <= viewStartMs + windowMs();
    }

    // ---------- 绘制 ----------

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        Palette p = palette != null ? palette : Palette.of(getContext());

        float mid = h / 2f;
        float inset = Ui.dp(getContext(), 10);
        float half = Math.max(6f, (h - inset * 2f) / 2f);
        float l = usableLeft();
        float r = usableRight();

        paint.setStrokeWidth(1f);
        paint.setColor(p.divider);
        cv.drawLine(l, mid, r, mid, paint);
        drawTicks(cv, p, l, r, inset);

        if (editor == null || editor.frameCount() == 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(p.textSub);
            paint.setTextSize(Ui.dp(getContext(), 13));
            paint.setTextAlign(Paint.Align.CENTER);
            cv.drawText(getContext().getString(R.string.wave_empty),
                    (l + r) / 2f, mid + Ui.dp(getContext(), 5), paint);
            paint.setTextAlign(Paint.Align.LEFT);
            return;
        }

        int cols = Math.max(1, Math.round(r - l));
        int dur = Math.max(1, durationMs());
        int win = windowMs();

        /* 窗口内的帧区间 */
        int totalFrames = editor.frameCount();
        int from = (int) ((long) viewStartMs * totalFrames / dur);
        int to = (int) ((long) (viewStartMs + win) * totalFrames / dur);
        if (to <= from) to = Math.min(totalFrames, from + 1);
        if (from < 0) from = 0;
        if (to > totalFrames) to = totalFrames;

        /* 原始波形：灰色（半透明），作为对照的底 */
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 1.4f)));
        paint.setColor(ghost(p));
        drawWave(cv, editor.originalRef(), from, to, cols, l, mid, half);

        /* 处理结果：主色，压在灰波形上——幅度一变，差别立刻看得见 */
        paint.setStrokeWidth(Math.max(1.5f, Ui.dp(getContext(), 2f)));
        paint.setColor(p.primary);
        drawWave(cv, editor.workingRef(), from, to, cols, l, mid, half);

        /* 选区：半透明主色底 + 两侧竖线（只画落在窗口里的部分） */
        if (editor.hasSelection() && editor.selEndMs() >= viewStartMs
                && editor.selStartMs() <= viewStartMs + win) {
            float xs = xAt(editor.selStartMs());
            float xe = xAt(editor.selEndMs());
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((p.primary & 0x00FFFFFF) | 0x33000000);
            cv.drawRect(xs, inset / 2f, xe, h - inset / 2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 3));
            paint.setColor(p.primary);
            if (inWindow(editor.selStartMs())) {
                cv.drawLine(xs, inset / 2f, xs, h - inset / 2f, paint);
            }
            if (inWindow(editor.selEndMs())) {
                cv.drawLine(xe, inset / 2f, xe, h - inset / 2f, paint);
            }
        }

        /* 播放头：放大后它就是「当前正在听的那一毫秒」 */
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, Ui.dp(getContext(), 2)));
        paint.setColor(p.danger);
        float px = xAt(playheadMs);
        cv.drawLine(px, inset / 4f, px, h - inset / 4f, paint);
    }

    /** 放大到一定程度后画细刻度，方便在同一小块上来回比对。 */
    private void drawTicks(Canvas cv, Palette p, float l, float r, float inset) {
        int win = windowMs();
        if (editor == null || win > 20000) return;
        int step = win <= 2000 ? 250 : win <= 6000 ? 1000 : 2500;
        int dur = Math.max(1, durationMs());
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(p.divider);
        int first = (viewStartMs / step + 1) * step;
        for (int ms = first; ms <= viewStartMs + win && ms < dur; ms += step) {
            float x = xAt(ms);
            if (x < l || x > r) continue;
            cv.drawLine(x, inset / 2f, x, getHeight() - inset / 2f, paint);
        }
    }

    private int ghost(Palette p) {
        return (p.textSub & 0x00FFFFFF) | 0x55000000;
    }

    private void drawWave(Canvas cv, short[] data, int fromFrame, int toFrame, int cols,
                          float l, float mid, float half) {
        if (data == null || data.length == 0) return;
        int ch = Math.max(1, editor.channels);
        int frames = data.length / ch;
        if (frames <= 0) return;
        int a = Math.max(0, Math.min(fromFrame, frames - 1));
        int b = Math.max(a + 1, Math.min(toFrame, frames));
        int span = b - a;
        for (int x = 0; x < cols; x++) {
            int f0 = a + (int) ((long) x * span / cols);
            int f1 = a + (int) ((long) (x + 1) * span / cols);
            if (f1 <= f0) f1 = f0 + 1;
            if (f0 >= frames) break;
            if (f1 > frames) f1 = frames;
            int inner = f1 - f0;
            int step = Math.max(1, inner / MAX_COL_SAMPLES);
            int lo = 0;
            int hi = 0;
            for (int i = 0; i < inner; i += step) {
                short v = data[(f0 + i) * ch];
                if (v < lo) lo = v;
                if (v > hi) hi = v;
            }
            float fx = l + x + 0.5f;
            float yTop = mid - hi / 32767f * half;
            float yBot = mid - lo / 32767f * half;
            if (yBot - yTop < 1f) yBot = yTop + 1f;
            cv.drawLine(fx, yTop, fx, yBot, paint);
        }
    }

    // ---------- 交互 ----------

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (editor == null || editor.frameCount() == 0) return false;
        float slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                dragAnchorMs = msAt(downX);
                dragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && Math.abs(ev.getX() - downX) > slop) {
                    editor.setSelection(dragAnchorMs, msAt(ev.getX()));
                    notifySelection();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging && Math.abs(ev.getX() - downX) > slop) {
                    editor.setSelection(dragAnchorMs, msAt(ev.getX()));
                    invalidate();
                } else {
                    editor.clearSelection();
                    setPlayhead(msAt(ev.getX()));
                }
                dragging = false;
                notifySelection();
                invalidate();
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    private void notifySelection() {
        if (listener == null) return;
        if (editor.hasSelection()) {
            listener.onSelectionChanged(editor.selStartMs(), editor.selEndMs());
        } else {
            listener.onSelectionChanged(-1, -1);
        }
    }
}