package com.clearblue.multiwindow;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** 主视觉：三个格子 + 一个被拖出来的悬浮窗。 */
public final class HeroGlyph extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public HeroGlyph(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float u = Math.min(w, h) / 10f;
        float rad = u * 1.2f;
        fill.setColor(0x3316B98C);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(u * 0.16f);
        line.setColor(0xCC8FE6CC);

        r.set(u, u, u * 4.4f, u * 4.0f);
        canvas.drawRoundRect(r, rad, rad, fill);
        canvas.drawRoundRect(r, rad, rad, line);
        r.set(u * 5.4f, u, w - u, u * 4.0f);
        canvas.drawRoundRect(r, rad, rad, fill);
        canvas.drawRoundRect(r, rad, rad, line);
        r.set(u, u * 5.0f, u * 4.4f, h - u);
        canvas.drawRoundRect(r, rad, rad, fill);
        canvas.drawRoundRect(r, rad, rad, line);

        // 脱离格子的悬浮窗
        fill.setColor(0xCC57DFB8);
        line.setColor(0xFFF2FBF8);
        r.set(u * 5.0f, u * 4.6f, w - u * 0.6f, h - u * 0.8f);
        canvas.drawRoundRect(r, rad * 1.3f, rad * 1.3f, fill);
        canvas.drawRoundRect(r, rad * 1.3f, rad * 1.3f, line);

        line.setStrokeWidth(u * 0.1f);
        line.setColor(0x660C3B30);
        canvas.drawLine(r.left + u * 0.6f, r.top + u * 0.9f, r.left + u * 1.9f, r.top + u * 0.9f, line);
        canvas.drawLine(r.left + u * 0.6f, r.top + u * 1.55f, r.left + u * 2.4f, r.top + u * 1.55f, line);
    }
}
