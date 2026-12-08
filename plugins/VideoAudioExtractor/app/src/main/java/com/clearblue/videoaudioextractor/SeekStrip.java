package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * 播放进度条：整段时长上的一条可拖动滑尺，拖动即可精确跳到任意位置。
 * 放大波形以后配合它，就能在同一小段上反复比对、反复调整。
 */
public final class SeekStrip extends View {

    /** 用户拖动回调。 */
    public interface OnSeek {
        void onSeek(int ms);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private Palette palette;
    private OnSeek listener;
    private int durationMs = 1;
    private int positionMs;

    public SeekStrip(Context c) {
        super(c);
    }

    public void setPalette(Palette p) {
        this.palette = p;
        invalidate();
    }

    public void setDuration(int ms) {
        this.durationMs = Math.max(1, ms);
        if (positionMs > durationMs) positionMs = durationMs;
        invalidate();
    }

    public void setPosition(int ms) {
        this.positionMs = Math.max(0, Math.min(durationMs, ms));
        invalidate();
    }

    public int positionMs() {
        return positionMs;
    }

    public void setListener(OnSeek l) {
        this.listener = l;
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

    /** 横坐标换算成毫秒。 */
    public int msAt(float x) {
        float l = left();
        float r = right();
        float k = (x - l) / Math.max(1f, r - l);
        if (k < 0f) k = 0f;
        if (k > 1f) k = 1f;
        return Math.round(k * durationMs);
    }

    /** 毫秒换算成横坐标。 */
    public float xAt(int ms) {
        float l = left();
        float r = right();
        float k = ms / (float) Math.max(1, durationMs);
        if (k < 0f) k = 0f;
        if (k > 1f) k = 1f;
        return l + k * (r - l);
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        Palette p = palette != null ? palette : Palette.of(getContext());
        float mid = getHeight() / 2f;
        float trackH = Math.max(3f, Ui.dp(getContext(), 4));

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(p.divider);
        rect.set(left(), mid - trackH / 2f, right(), mid + trackH / 2f);
        cv.drawRoundRect(rect, trackH / 2f, trackH / 2f, paint);

        float px = xAt(positionMs);
        paint.setColor(p.primary);
        rect.set(left(), mid - trackH / 2f, px, mid + trackH / 2f);
        cv.drawRoundRect(rect, trackH / 2f, trackH / 2f, paint);

        float r = Ui.dp(getContext(), 7);
        cv.drawCircle(px, mid, r, paint);
        paint.setColor(p.onPrimary);
        cv.drawCircle(px, mid, r * 0.42f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                move(ev.getX());
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    private void move(float x) {
        int ms = msAt(x);
        setPosition(ms);
        if (listener != null) listener.onSeek(ms);
    }
}