package com.clearblue.furrygamehub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.view.View;

/** 一条真正的虚线分隔，不用整块卡片包住列表项。 */
public class DashedLineView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DashedLineView(Context c, int color) {
        super(c);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setPathEffect(new DashPathEffect(new float[]{4f, 4f}, 0f));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float y = getHeight() / 2f;
        canvas.drawLine(0, y, getWidth(), y, paint);
    }
}
