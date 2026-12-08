package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * 扩展进度条：把整段音频缩成一条，中间亮起来的那块就是当前放大的显示窗口。
 *
 * 拖方块平移视角，拖两端把窗口收窄（横向放大）或放宽（缩回），点别处直接把窗口挪过去。
 * 它只改变横向显示范围——波形的纵向幅度不变，所以是「拉长」，不是整体放大。
 */
public final class OverviewStrip extends View {

    /** 显示窗口变化回调（用户拖动时触发）。 */
    public interface Listener {
        void onWindowChanged(int viewStartMs, int windowMs);
    }

    private static final int NONE = 0;
    private static final int PAN = 1;
    private static final int EDGE_LEFT = 2;
    private static final int EDGE_RIGHT = 3;

    /** 窗口最短长度（毫秒）：比这更短就没法看清了。 */
    private static final int MIN_WINDOW_MS = 80;
    /** 每一列最多采样多少个点。 */
    private static final int MAX_COL_SAMPLES = 96;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private Editor editor;
    private Palette palette;
    private Listener listener;

    private int viewStartMs;
    private int windowMs = 1;
    private int playheadMs;

    private int mode = NONE;
    private float dragX;
    private int dragStart;
    private int dragWindow;

    public OverviewStrip(Context c) {
        super(c);
    }

    public void setPalette(Palette p) {
        this.palette = p;
        invalidate();
    }

    public void setEditor(Editor e) {
        this.editor = e;
        invalidate();
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setWindow(int startMs, int winMs) {
        this.viewStartMs = startMs;
        this.windowMs = Math.max(MIN_WINDOW_MS, winMs);
        invalidate();
    }

    public void setPlayhead(int ms) {
        this.playheadMs = Math.max(0, ms);
        invalidate();
    }

    public int durationMs() {
        return editor == null ? 0 : editor.durationMs();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : Ui.dp(getContext(), 38);
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h);
    }

    private float left() {
        return Ui.dp(getContext(), 3);
    }

    private float right() {
        return Math.max(left() + 1f, getWidth() - Ui.dp(getContext(), 3));
    }

    /** 横坐标 → 整段里的毫秒位置。 */
    public int msAt(float x) {
        int dur = Math.max(1, durationMs());
        float l = left();
        float r = right();
        float k = (x - l) / Math.max(1f, r - l);
        if (k < 0f) k = 0f;
        if (k > 1f) k = 1f;
        return Math.round(k * dur);
    }

    /** 整段里的毫秒位置 → 横坐标。 */
    public float xAt(int ms) {
        int dur = Math.max(1, durationMs());
        float l = left();
        float r = right();
        float k = ms / (float) dur;
        if (k < 0f) k = 0f;
        if (k > 1f) k = 1f;
        return l + k * (r - l);
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        Palette p = palette != null ? palette : Palette.of(getContext());

        float mid = h / 2f;
        float half = Math.max(5f, h / 2f - Ui.dp(getContext(), 8));
        float l = left();
        float r = right();

        /* 底槽 */
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.surfaceAlt);
        rect.set(l, mid - half - Ui.dp(getContext(), 3), r, mid + half + Ui.dp(getContext(), 3));
        cv.drawRoundRect(rect, Ui.dp(getContext(), 8), Ui.dp(getContext(), 8), paint);

        /* 整段缩略波形 */
        if (editor != null && editor.frameCount() > 0) {
            int cols = Math.max(1, Math.round(r - l));
            int frames = editor.frameCount();
            int ch = Math.max(1, editor.channels);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 1)));
            paint.setColor((p.textSub & 0x00FFFFFF) | 0x66000000);
            for (int x = 0; x < cols; x++) {
                int f0 = (int) ((long) x * frames / cols);
                int f1 = (int) ((long) (x + 1) * frames / cols);
                if (f1 <= f0) f1 = f0 + 1;
                if (f0 >= frames) break;
                if (f1 > frames) f1 = frames;
                int span = f1 - f0;
                int step = Math.max(1, span / MAX_COL_SAMPLES);
                int lo = 0;
                int hi = 0;
                for (int i = 0; i < span; i += step) {
                    short v = editor.workingRef()[(f0 + i) * ch];
                    if (v < lo) lo = v;
                    if (v > hi) hi = v;
                }
                float fx = l + x + 0.5f;
                cv.drawLine(fx, mid - hi / 32767f * half, fx, mid - lo / 32767f * half, paint);
            }
        }

        int dur = Math.max(1, durationMs());
        int win = Math.max(MIN_WINDOW_MS, Math.min(windowMs, dur));
        float xs = xAt(viewStartMs);
        float xe = xAt(viewStartMs + win);

        /* 当前显示窗口 */
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((p.primary & 0x00FFFFFF) | 0x38000000);
        rect.set(xs, mid - half - Ui.dp(getContext(), 3), xe, mid + half + Ui.dp(getContext(), 3));
        cv.drawRoundRect(rect, Ui.dp(getContext(), 6), Ui.dp(getContext(), 6), paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, Ui.dp(getContext(), 2)));
        paint.setColor(p.primary);
        cv.drawRect(rect, paint);

        /* 两端的抓手 */
        float handle = Ui.dp(getContext(), 3.5f);
        paint.setStyle(Paint.Style.FILL);
        rect.set(xs, mid - half - Ui.dp(getContext(), 5), xs + handle, mid + half + Ui.dp(getContext(), 5));
        cv.drawRoundRect(rect, handle / 2f, handle / 2f, paint);
        rect.set(xe - handle, mid - half - Ui.dp(getContext(), 5), xe, mid + half + Ui.dp(getContext(), 5));
        cv.drawRoundRect(rect, handle / 2f, handle / 2f, paint);

        /* 播放头位置也标一下 */
        paint.setStrokeWidth(Math.max(1.2f, Ui.dp(getContext(), 1.6f)));
        paint.setColor(p.danger);
        float px = xAt(playheadMs);
        cv.drawLine(px, mid - half - Ui.dp(getContext(), 3), px, mid + half + Ui.dp(getContext(), 3), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (editor == null || durationMs() <= 0) return false;
        float tol = Ui.dp(getContext(), 18);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragX = ev.getX();
                dragStart = viewStartMs;
                dragWindow = Math.max(MIN_WINDOW_MS, windowMs);
                float xs = xAt(viewStartMs);
                float xe = xAt(viewStartMs + dragWindow);
                if (Math.abs(ev.getX() - xs) <= tol) {
                    mode = EDGE_LEFT;
                } else if (Math.abs(ev.getX() - xe) <= tol) {
                    mode = EDGE_RIGHT;
                } else if (ev.getX() > xs && ev.getX() < xe) {
                    mode = PAN;
                } else {
                    /* 点在窗口外：先把窗口挪到手指下面，再当作平移 */
                    int center = msAt(ev.getX());
                    int start = center - dragWindow / 2;
                    emit(start, dragWindow);
                    mode = PAN;
                    dragStart = viewStartMs;
                    dragX = ev.getX();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                apply(ev.getX());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                apply(ev.getX());
                mode = NONE;
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    private void apply(float x) {
        int dur = Math.max(1, durationMs());
        int win = Math.max(MIN_WINDOW_MS, Math.min(dragWindow, dur));
        if (mode == EDGE_LEFT) {
            int start = msAt(x);
            int maxStart = viewStartMs + win - MIN_WINDOW_MS;
            if (start > maxStart) start = maxStart;
            if (start < 0) start = 0;
            emit(start, viewStartMs + win - start);
        } else if (mode == EDGE_RIGHT) {
            int end = msAt(x);
            if (end < viewStartMs + MIN_WINDOW_MS) end = viewStartMs + MIN_WINDOW_MS;
            if (end > dur) end = dur;
            emit(viewStartMs, end - viewStartMs);
        } else if (mode == PAN) {
            float l = left();
            float r = right();
            int deltaMs = Math.round((x - dragX) / Math.max(1f, r - l) * dur);
            emit(dragStart + deltaMs, win);
        }
    }

    private void emit(int start, int win) {
        int dur = Math.max(1, durationMs());
        int w = Math.max(MIN_WINDOW_MS, Math.min(win, dur));
        int s = start;
        if (s > dur - w) s = Math.max(0, dur - w);
        if (s < 0) s = 0;
        viewStartMs = s;
        windowMs = w;
        invalidate();
        if (listener != null) listener.onWindowChanged(s, w);
    }
}