package com.clearblue.homedeck;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * 页码点：当前页拉长成一枚胶囊，翻页过程中胶囊宽度随滚动连续变化，
 * 不是"跳一下换一张图"。
 */
final class PageDots extends View {

    private int count = 1;
    private int current = 0;
    private float frac = 0f;
    private int accent = 0xFFE3B27C;
    private int dim = 0x55FFFFFF;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    PageDots(Context c) {
        super(c);
        setWillNotDraw(false);
    }

    void setData(int count, int current, float frac) {
        this.count = Math.max(1, count);
        this.current = Math.max(0, Math.min(current, this.count - 1));
        this.frac = frac;
        invalidate();
    }

    void setColors(int accent, int dim) {
        this.accent = accent;
        this.dim = dim;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(resolveSize(200, widthSpec), resolveSize((int) dp(16), heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int h = getHeight();
        float cy = h / 2f;
        float dot = dp(4);
        float gap = dp(7);
        float capW = dp(12);
        float total = (count - 1) * (dot + gap) + capW;
        float x = (getWidth() - total) / 2f;

        // 当前页与下一页各占一半，连续过渡
        for (int i = 0; i < count; i++) {
            float w;
            float a;
            if (i <= current) a = 1f - Math.min(1f, frac);
            else if (i == current + 1) a = Math.min(1f, frac);
            else a = 0f;
            w = dot + (capW - dot) * a;
            paint.setColor(a > 0.5f ? accent : dim);
            paint.setAlpha((int) (255 * (0.35f + 0.65f * a)));
            rect.set(x, cy - dot / 2f, x + w, cy + dot / 2f);
            float r = dot / 2f;
            canvas.drawRoundRect(rect, r, r, paint);
            x += w + gap;
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
