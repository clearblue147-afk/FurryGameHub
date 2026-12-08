package com.clearblue.dynamicisland;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** 没有联系人头像时用的灰白人物头像（和系统电话界面同一种观感）。 */
public class PersonAvatar extends View {

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path shoulders = new Path();

    public PersonAvatar(Context c) {
        super(c);
        bg.setColor(0xFFE7EBEE);
        fg.setColor(0xFF9AA5AC);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float d = Math.min(w, h);
        float cx = w / 2f;
        float cy = h / 2f;
        box.set(cx - d / 2f, cy - d / 2f, cx + d / 2f, cy + d / 2f);
        canvas.save();
        // 整个人像必须裁在圆里，否则肩部会从圆底凸出一块方块
        Path clip = new Path();
        clip.addCircle(cx, cy, d / 2f, Path.Direction.CW);
        canvas.clipPath(clip);
        canvas.drawCircle(cx, cy, d / 2f, bg);
        // 头
        canvas.drawCircle(cx, cy - d * 0.16f, d * 0.18f, fg);
        // 肩
        shoulders.reset();
        shoulders.addRoundRect(new RectF(cx - d * 0.30f, cy + d * 0.06f,
                cx + d * 0.30f, cy + d * 0.66f), d * 0.30f, d * 0.30f, Path.Direction.CW);
        canvas.drawPath(shoulders, fg);
        canvas.restore();
    }
}
