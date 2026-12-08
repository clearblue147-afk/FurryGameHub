package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * 小图标：用 Path 直接画出来，不依赖字体与矢量资源文件，
 * 因此在任何机型（含没有图标字体的设备）上都能稳定显示。
 */
public final class GlyphView extends View {

    public static final int EXTRACT = 1;
    public static final int EDIT = 2;
    public static final int EXPORT = 3;
    public static final int PLAY = 4;
    public static final int STOP = 5;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private int glyph = EDIT;
    private int tint = 0xFFFFFFFF;

    public GlyphView(Context c) {
        super(c);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setGlyph(int g) {
        this.glyph = g;
        invalidate();
    }

    public void setTint(int color) {
        this.tint = color;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        if (MeasureSpec.getMode(heightSpec) != MeasureSpec.EXACTLY) h = w;
        if (MeasureSpec.getMode(widthSpec) != MeasureSpec.EXACTLY) w = h;
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float size = Math.min(w, h);
        float pad = size * 0.16f;
        float ox = (w - size) / 2f + pad;
        float oy = (h - size) / 2f + pad;
        float s = size - pad * 2f;
        float cx = ox + s / 2f;

        paint.setColor(tint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, s * 0.14f));

        switch (glyph) {
            case EXTRACT:
                tray(cv, ox, oy, s);
                arrow(cv, cx, oy + s * 0.04f, oy + s * 0.66f, false);
                break;
            case EXPORT:
                tray(cv, ox, oy, s);
                arrow(cv, cx, oy + s * 0.66f, oy + s * 0.04f, true);
                break;
            case PLAY:
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(ox + s * 0.18f, oy + s * 0.04f);
                path.lineTo(ox + s * 0.98f, oy + s * 0.5f);
                path.lineTo(ox + s * 0.18f, oy + s * 0.96f);
                path.close();
                cv.drawPath(path, paint);
                break;
            case STOP:
                paint.setStyle(Paint.Style.FILL);
                rect.set(ox + s * 0.1f, oy + s * 0.1f, ox + s * 0.9f, oy + s * 0.9f);
                cv.drawRoundRect(rect, s * 0.14f, s * 0.14f, paint);
                break;
            case EDIT:
            default:
                float[] heights = {0.36f, 0.72f, 0.5f, 0.9f};
                float barW = s * 0.16f;
                float gap = (s - barW * heights.length) / (heights.length - 1);
                for (int i = 0; i < heights.length; i++) {
                    float bx = ox + i * (barW + gap);
                    float top = oy + (1f - heights[i]) * s / 2f;
                    float bot = oy + s - (1f - heights[i]) * s / 2f;
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(barW);
                    cv.drawLine(bx + barW / 2f, top, bx + barW / 2f, bot, paint);
                }
                break;
        }
    }

    /** 托盘（下半部分的「U」）。 */
    private void tray(Canvas cv, float ox, float oy, float s) {
        paint.setStyle(Paint.Style.STROKE);
        path.reset();
        path.moveTo(ox, oy + s * 0.6f);
        path.lineTo(ox, oy + s);
        path.lineTo(ox + s, oy + s);
        path.lineTo(ox + s, oy + s * 0.6f);
        cv.drawPath(path, paint);
    }

    /** 箭头：fromY 到 toY，up 表示箭头朝上。 */
    private void arrow(Canvas cv, float cx, float fromY, float toY, boolean up) {
        paint.setStyle(Paint.Style.STROKE);
        cv.drawLine(cx, fromY, cx, toY, paint);
        float head = Math.abs(toY - fromY) * 0.42f;
        float sign = up ? 1f : -1f;
        cv.drawLine(cx, toY, cx - head, toY - head * sign, paint);
        cv.drawLine(cx, toY, cx + head, toY - head * sign, paint);
    }
}