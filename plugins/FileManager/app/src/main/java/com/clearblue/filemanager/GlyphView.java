package com.clearblue.filemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * 自绘字形：不依赖图片资源，所有图标都用 24×24 的逻辑坐标画出来，按控件尺寸等比缩放。
 * 线条风格与主软件一致——细笔画、圆角、单一主色，只在选中态换色。
 */
public class GlyphView extends View {

    public static final int FOLDER = 0;
    public static final int FILE = 1;
    public static final int IMAGE = 2;
    public static final int VIDEO = 3;
    public static final int AUDIO = 4;
    public static final int DOC = 5;
    public static final int APK = 6;
    public static final int ZIP = 7;
    public static final int SEARCH = 8;
    public static final int SORT = 9;
    public static final int PLUS = 10;
    public static final int UP = 11;
    public static final int STAR = 12;
    public static final int SHARE = 13;
    public static final int TRASH = 14;
    public static final int COPY = 15;
    public static final int MOVE = 16;
    public static final int RENAME = 17;
    public static final int INFO = 18;
    public static final int HOME = 19;
    public static final int STORAGE = 20;
    public static final int REFRESH = 21;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int glyph = FOLDER;
    private int tint = 0xFF16B98C;

    public GlyphView(Context c) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setGlyph(int glyph) {
        this.glyph = glyph;
        invalidate();
    }

    public void setTint(int color) {
        this.tint = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float s = Math.min(w, h) / 24f;
        canvas.save();
        canvas.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f);
        canvas.scale(s, s);

        paint.setColor(tint);
        paint.setStrokeWidth(1.8f);
        paint.setStyle(Paint.Style.STROKE);
        path.reset();

        switch (glyph) {
            case FILE:
                fileBody(canvas, false);
                break;
            case IMAGE:
                fileBody(canvas, false);
                canvas.drawCircle(11f, 11f, 1.4f, paint);
                path.reset();
                path.moveTo(6.5f, 17.5f);
                path.lineTo(10.5f, 13f);
                path.lineTo(13.5f, 16f);
                path.lineTo(15.5f, 13.8f);
                path.lineTo(18f, 17.5f);
                canvas.drawPath(path, paint);
                break;
            case VIDEO:
                fileBody(canvas, false);
                path.reset();
                path.moveTo(10f, 9.5f);
                path.lineTo(15.5f, 12.5f);
                path.lineTo(10f, 15.5f);
                path.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case AUDIO:
                fileBody(canvas, false);
                canvas.drawCircle(9.5f, 16.5f, 2.2f, paint);
                path.reset();
                path.moveTo(11.7f, 16.5f);
                path.lineTo(11.7f, 8.5f);
                path.lineTo(16f, 9.8f);
                canvas.drawPath(path, paint);
                break;
            case DOC:
                fileBody(canvas, false);
                for (int i = 0; i < 3; i++) {
                    canvas.drawLine(9f, 12f + i * 2.6f, 16f, 12f + i * 2.6f, paint);
                }
                break;
            case APK:
                fileBody(canvas, false);
                canvas.drawRect(new RectF(9f, 12f, 15f, 17f), paint);
                canvas.drawLine(9f, 14.5f, 15f, 14.5f, paint);
                break;
            case ZIP:
                fileBody(canvas, false);
                for (int i = 0; i < 4; i++) {
                    float y = 9f + i * 2.2f;
                    canvas.drawLine(11.4f, y, 12.6f, y, paint);
                }
                break;
            case SEARCH:
                canvas.drawCircle(11f, 11f, 4.6f, paint);
                path.reset();
                path.moveTo(14.5f, 14.5f);
                path.lineTo(18.5f, 18.5f);
                canvas.drawPath(path, paint);
                break;
            case SORT:
                canvas.drawLine(5f, 8f, 15f, 8f, paint);
                canvas.drawLine(5f, 12f, 12f, 12f, paint);
                canvas.drawLine(5f, 16f, 9f, 16f, paint);
                path.reset();
                path.moveTo(17f, 8.5f);
                path.lineTo(17f, 17f);
                path.moveTo(14.6f, 14.8f);
                path.lineTo(17f, 17.4f);
                path.lineTo(19.4f, 14.8f);
                canvas.drawPath(path, paint);
                break;
            case PLUS:
                canvas.drawLine(5f, 12f, 19f, 12f, paint);
                canvas.drawLine(12f, 5f, 12f, 19f, paint);
                break;
            case UP:
                path.reset();
                path.moveTo(12f, 18f);
                path.lineTo(12f, 7f);
                path.moveTo(7.5f, 11.5f);
                path.lineTo(12f, 6.6f);
                path.lineTo(16.5f, 11.5f);
                canvas.drawPath(path, paint);
                canvas.drawLine(6f, 18.4f, 18f, 18.4f, paint);
                break;
            case STAR:
                star(canvas, 12f, 12.5f, 7f, 3.1f);
                break;
            case SHARE:
                canvas.drawCircle(7f, 12f, 2.4f, paint);
                canvas.drawCircle(17f, 7.5f, 2.4f, paint);
                canvas.drawCircle(17f, 16.5f, 2.4f, paint);
                canvas.drawLine(9.1f, 10.9f, 15f, 8.4f, paint);
                canvas.drawLine(9.1f, 13.1f, 15f, 15.6f, paint);
                break;
            case TRASH:
                canvas.drawRect(new RectF(7f, 8.5f, 17f, 19f), paint);
                canvas.drawLine(5.5f, 8.5f, 18.5f, 8.5f, paint);
                canvas.drawLine(9.8f, 8.5f, 10.4f, 5.8f, paint);
                canvas.drawLine(14.2f, 8.5f, 13.6f, 5.8f, paint);
                canvas.drawLine(10.6f, 11.5f, 10.6f, 16f, paint);
                canvas.drawLine(13.4f, 11.5f, 13.4f, 16f, paint);
                break;
            case COPY:
                canvas.drawRect(new RectF(5f, 8f, 14f, 19f), paint);
                canvas.drawRect(new RectF(10f, 5f, 19f, 16f), paint);
                break;
            case MOVE:
                canvas.drawRect(new RectF(4f, 9f, 12f, 17f), paint);
                path.reset();
                path.moveTo(14f, 13f);
                path.lineTo(20f, 13f);
                path.moveTo(17.6f, 10.4f);
                path.lineTo(20.4f, 13f);
                path.lineTo(17.6f, 15.6f);
                canvas.drawPath(path, paint);
                break;
            case RENAME:
                path.reset();
                path.moveTo(5.5f, 17.5f);
                path.lineTo(6.4f, 14.4f);
                path.lineTo(15.8f, 5f);
                path.lineTo(19f, 8.2f);
                path.lineTo(9.6f, 17.5f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case INFO:
                canvas.drawCircle(12f, 12f, 7f, paint);
                canvas.drawLine(12f, 10.6f, 12f, 16f, paint);
                canvas.drawCircle(12f, 8.4f, 0.9f, paint);
                break;
            case HOME:
                path.reset();
                path.moveTo(4.5f, 11.5f);
                path.lineTo(12f, 5f);
                path.lineTo(19.5f, 11.5f);
                canvas.drawPath(path, paint);
                canvas.drawRect(new RectF(7f, 11.5f, 17f, 19f), paint);
                break;
            case STORAGE:
                canvas.drawRoundRect(new RectF(5f, 5f, 19f, 19f), 3f, 3f, paint);
                canvas.drawLine(5f, 10.5f, 19f, 10.5f, paint);
                canvas.drawCircle(8.4f, 7.8f, 0.9f, paint);
                break;
            case REFRESH:
                path.reset();
                path.addArc(new RectF(6f, 6f, 18f, 18f), 40f, 280f);
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(16.6f, 5.2f);
                path.lineTo(18.4f, 9.4f);
                path.lineTo(14f, 9.6f);
                canvas.drawPath(path, paint);
                break;
            case FOLDER:
            default:
                path.reset();
                path.moveTo(4f, 18.5f);
                path.lineTo(4f, 7f);
                path.lineTo(10f, 7f);
                path.lineTo(11.7f, 9.2f);
                path.lineTo(20f, 9.2f);
                path.lineTo(20f, 18.5f);
                path.close();
                canvas.drawPath(path, paint);
                break;
        }
        canvas.restore();
    }

    /** 文件外形：圆角矩形 + 右上折角。 */
    private void fileBody(Canvas canvas, boolean filled) {
        path.reset();
        path.moveTo(6.5f, 4.5f);
        path.lineTo(14f, 4.5f);
        path.lineTo(18.5f, 9f);
        path.lineTo(18.5f, 20f);
        path.lineTo(6.5f, 20f);
        path.close();
        canvas.drawPath(path, paint);
        canvas.drawLine(14f, 4.5f, 14f, 9f, paint);
        canvas.drawLine(14f, 9f, 18.5f, 9f, paint);
    }

    private void star(Canvas canvas, float cx, float cy, float outer, float inner) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float r = (i % 2 == 0) ? outer : inner;
            float x = cx + (float) (Math.cos(a) * r);
            float y = cy - (float) (Math.sin(a) * r);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        canvas.drawPath(path, paint);
    }
}
