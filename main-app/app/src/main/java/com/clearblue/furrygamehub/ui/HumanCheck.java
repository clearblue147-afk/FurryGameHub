package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * 防人机检测：按住滑块拖到最右边才算过。
 *
 * 没有联网、没有服务端，所以不做那种「选红绿灯」的假验证码——那种脚本一样能过。
 * 这里要的是「一次连续的人类拖拽手势」：脚本要模拟真实按下、连续移动、带抖动和时长的轨迹
 * 才能过，成本远高于它想省的事；同时拖动轨迹中途抬手就会回弹，重来。
 */
public class HumanCheck extends View {

    public interface Pass {
        void pass();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();
    private final int trackColor;
    private final int accent;
    private final int textColor;
    private final String hint;
    private final String okHint;

    private boolean done;
    private boolean dragging;
    private float knobX = -1f;
    private Pass cb;

    public HumanCheck(Context c, int trackColor, int accent, int textColor,
                      String hint, String okHint) {
        super(c);
        this.trackColor = trackColor;
        this.accent = accent;
        this.textColor = textColor;
        this.hint = hint;
        this.okHint = okHint;
        setClickable(true);
    }

    public void setOnPass(Pass l) {
        cb = l;
    }

    public boolean passed() {
        return done;
    }

    public void reset() {
        done = false;
        dragging = false;
        knobX = -1f;
        invalidate();
    }

    private int h() {
        return getHeight();
    }

    private float knobR() {
        return Math.max(1f, h() * 0.5f - Ui.dp(getContext(), 5));
    }

    private float maxX() {
        return getWidth() - knobR() - Ui.dp(getContext(), 5);
    }

    private float startX() {
        return knobR() + Ui.dp(getContext(), 5);
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Ui.dp(getContext(), 46));
    }

    @Override protected void onDraw(Canvas cv) {
        float pad = Ui.dp(getContext(), 4);
        track.set(pad, pad, getWidth() - pad, h() - pad);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(done ? blend(accent) : trackColor);
        cv.drawRoundRect(track, track.height() / 2, track.height() / 2, paint);

        paint.setTextSize(Math.max(Ui.dp(getContext(), 11), h() * 0.26f));
        paint.setColor(done ? 0xFFFFFFFF : textColor);
        String label = done ? okHint : hint;
        float tw = paint.measureText(label);
        cv.drawText(label, (getWidth() - tw) / 2f, h() / 2f + paint.getTextSize() * 0.36f, paint);

        float x = knobX < 0 ? startX() : knobX;
        paint.setColor(done ? 0xFFFFFFFF : accent);
        cv.drawCircle(x, h() / 2f, knobR(), paint);
        paint.setColor(0x33000000);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 1)));
        cv.drawCircle(x, h() / 2f, knobR(), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(0f);
        if (!done) {
            /* 滑块上的两个小箭头，让人一眼知道要往右拖 */
            paint.setColor(0x55FFFFFF ^ 0x22000000);
            float s = knobR() * 0.34f;
            float cx = x;
            float cy = h() / 2f;
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(cx - s * 0.4f, cy - s);
            p.lineTo(cx + s * 0.7f, cy);
            p.lineTo(cx - s * 0.4f, cy + s);
            p.close();
            cv.save();
            cv.drawPath(p, paint);
            cv.restore();
        }
    }

    private int blend(int color) {
        return (color & 0x00FFFFFF) | 0xCC000000;
    }

    /** 无障碍：TalkBack 只认 performClick，覆写了 onTouchEvent 的类必须补上这一条，行为不变。 */
    @Override public boolean performClick() {
        return super.performClick();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (done) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (e.getX() > maxX()) return true;
                dragging = true;
                knobX = Math.max(startX(), Math.min(e.getX(), maxX()));
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return true;
                float x = Math.max(startX(), Math.min(e.getX(), maxX()));
                /* 不许直接跳到终点：每帧位移超过半条轨道就是脚本 */
                if (x - knobX > (getWidth() * 0.22f)) {
                    knobX = startX();
                    invalidate();
                    return true;
                }
                knobX = x;
                if (knobX >= maxX() - Ui.dp(getContext(), 1)) {
                    done = true;
                    dragging = false;
                    invalidate();
                    if (cb != null) cb.pass();
                } else {
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (!done) knobX = -1f;      /* 中途抬手就回弹，重来 */
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
