package com.clearblue.dynamicisland;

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
    public static final int BATTERY = 22;
    public static final int BELL = 23;
    public static final int MUSIC = 24;
    public static final int CLOCK = 25;
    public static final int PHONE = 26;
    public static final int BOLT = 27;
    public static final int PERSON = 28;
    public static final int PAUSE = 31;
    public static final int PLAY = 29;
    public static final int CLOSE = 30;
    public static final int WIFI = 32;
    public static final int BLUETOOTH = 33;
    public static final int MOBILE = 34;
    public static final int AIRPLANE = 35;
    public static final int LOCATION = 36;
    public static final int ROTATE = 37;
    public static final int SUN = 38;
    public static final int VOLUME = 39;
    public static final int MOON = 42;
    public static final int CAST = 43;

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
            case BATTERY:
                canvas.drawRoundRect(new RectF(5f, 7.5f, 17.5f, 16.5f), 2.4f, 2.4f, paint);
                canvas.drawLine(19f, 10.2f, 19f, 13.8f, paint);
                canvas.drawRect(new RectF(7f, 9.4f, 12.6f, 14.6f), paint);
                break;
            case BELL:
                path.reset();
                path.moveTo(7f, 15.5f);
                path.lineTo(7f, 11f);
                path.quadTo(7f, 6.2f, 12f, 6.2f);
                path.quadTo(17f, 6.2f, 17f, 11f);
                path.lineTo(17f, 15.5f);
                path.lineTo(18.6f, 17.2f);
                path.lineTo(5.4f, 17.2f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(12f, 4.2f, 12f, 6.2f, paint);
                canvas.drawLine(10.2f, 19.6f, 13.8f, 19.6f, paint);
                break;
            case MUSIC:
                canvas.drawCircle(9.2f, 16.4f, 2.4f, paint);
                path.reset();
                path.moveTo(11.6f, 16.4f);
                path.lineTo(11.6f, 6.4f);
                path.quadTo(14f, 7.2f, 16.6f, 8.4f);
                canvas.drawPath(path, paint);
                canvas.drawCircle(14.2f, 15.2f, 2.4f, paint);
                path.reset();
                path.moveTo(16.6f, 15.2f);
                path.lineTo(16.6f, 8.4f);
                canvas.drawPath(path, paint);
                break;
            case CLOCK:
                canvas.drawCircle(12f, 12f, 7.4f, paint);
                canvas.drawLine(12f, 12f, 12f, 7.6f, paint);
                canvas.drawLine(12f, 12f, 16f, 14.2f, paint);
                break;
            case PHONE:
                path.reset();
                path.moveTo(6.4f, 4.8f);
                path.quadTo(9.4f, 5.2f, 10.2f, 7.6f);
                path.lineTo(10.8f, 9.4f);
                path.quadTo(11f, 10.4f, 10.2f, 11.4f);
                path.lineTo(9.4f, 12.2f);
                path.quadTo(11.2f, 16.2f, 13.8f, 17.6f);
                path.lineTo(15f, 16.6f);
                path.quadTo(16f, 15.8f, 17.2f, 16.2f);
                path.lineTo(19f, 17.2f);
                path.quadTo(20f, 18f, 19.6f, 19.2f);
                path.lineTo(18.6f, 20f);
                path.quadTo(6f, 19f, 4.8f, 8.6f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case PERSON:
                // 系统默认联系人头像：圆头 + 肩线
                canvas.drawCircle(12f, 8.4f, 4.2f, paint);
                path.reset();
                path.moveTo(3.6f, 21f);
                path.quadTo(4.2f, 14.4f, 12f, 14.4f);
                path.quadTo(19.8f, 14.4f, 20.4f, 21f);
                path.lineTo(3.6f, 21f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case BOLT:
                path.reset();
                path.moveTo(13.4f, 3.6f);
                path.lineTo(7.6f, 13.4f);
                path.lineTo(11.6f, 13.4f);
                path.lineTo(10.4f, 20.4f);
                path.lineTo(16.6f, 10.4f);
                path.lineTo(12.4f, 10.4f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case PAUSE:
                canvas.drawRoundRect(new RectF(8.4f, 6f, 11f, 18f), 1f, 1f, paint);
                canvas.drawRoundRect(new RectF(13f, 6f, 15.6f, 18f), 1f, 1f, paint);
                break;
            case PLAY:
                path.reset();
                path.moveTo(8.4f, 5.6f);
                path.lineTo(18.4f, 12f);
                path.lineTo(8.4f, 18.4f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case CLOSE:
                canvas.drawLine(7.4f, 7.4f, 16.6f, 16.6f, paint);
                canvas.drawLine(16.6f, 7.4f, 7.4f, 16.6f, paint);
                break;
            case WIFI: {
                // 三段同心弧 + 底部圆点
                for (int i = 0; i < 3; i++) {
                    float r = 3.6f + i * 4.2f;
                    path.reset();
                    path.addArc(new RectF(12 - r, 14.6f - r, 12 + r, 14.6f + r),
                            -145, 110);
                    canvas.drawPath(path, paint);
                }
                canvas.drawCircle(12f, 17.6f, 1.5f, paint);
                break;
            }
            case BLUETOOTH: {
                path.reset();
                path.moveTo(12f, 3.6f);
                path.lineTo(12f, 20.4f);
                path.moveTo(12f, 3.6f);
                path.lineTo(17.8f, 8.4f);
                path.lineTo(6.2f, 16.6f);
                path.moveTo(12f, 20.4f);
                path.lineTo(17.8f, 15.6f);
                path.lineTo(6.2f, 7.4f);
                canvas.drawPath(path, paint);
                break;
            }
            case MOBILE: {
                // 信号柱
                canvas.drawLine(6.4f, 18.6f, 6.4f, 15.4f, paint);
                canvas.drawLine(10.2f, 18.6f, 10.2f, 12.4f, paint);
                canvas.drawLine(14f, 18.6f, 14f, 9.4f, paint);
                canvas.drawLine(17.8f, 18.6f, 17.8f, 6.4f, paint);
                break;
            }
            case AIRPLANE: {
                path.reset();
                path.moveTo(12f, 3.2f);
                path.lineTo(13.9f, 8.6f);
                path.lineTo(20.4f, 11.3f);
                path.lineTo(20.4f, 13.2f);
                path.lineTo(13.9f, 12.4f);
                path.lineTo(13.6f, 16.6f);
                path.lineTo(16.2f, 18.2f);
                path.lineTo(16.2f, 19.6f);
                path.lineTo(12f, 18.6f);
                path.lineTo(7.8f, 19.6f);
                path.lineTo(7.8f, 18.2f);
                path.lineTo(10.4f, 16.6f);
                path.lineTo(10.1f, 12.4f);
                path.lineTo(3.6f, 13.2f);
                path.lineTo(3.6f, 11.3f);
                path.lineTo(10.1f, 8.6f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            }
            case LOCATION: {
                path.reset();
                path.moveTo(12f, 20.4f);
                path.quadTo(6f, 12.6f, 6f, 9.4f);
                path.quadTo(6f, 3.6f, 12f, 3.6f);
                path.quadTo(18f, 3.6f, 18f, 9.4f);
                path.quadTo(18f, 12.6f, 12f, 20.4f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawCircle(12f, 9.2f, 2.2f, paint);
                break;
            }
            case ROTATE: {
                path.reset();
                path.addArc(new RectF(5f, 5f, 19f, 19f), -40, 290);
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(15.8f, 3.4f);
                path.lineTo(19.6f, 6.6f);
                path.lineTo(15.2f, 9.2f);
                canvas.drawPath(path, paint);
                break;
            }
            case SUN: {
                canvas.drawCircle(12f, 12f, 4.2f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4;
                    float x1 = 12f + (float) Math.cos(a) * 6.6f;
                    float y1 = 12f + (float) Math.sin(a) * 6.6f;
                    float x2 = 12f + (float) Math.cos(a) * 8.8f;
                    float y2 = 12f + (float) Math.sin(a) * 8.8f;
                    canvas.drawLine(x1, y1, x2, y2, paint);
                }
                break;
            }
            case VOLUME: {
                path.reset();
                path.moveTo(4.6f, 9.6f);
                path.lineTo(8f, 9.6f);
                path.lineTo(12.4f, 5.6f);
                path.lineTo(12.4f, 18.4f);
                path.lineTo(8f, 14.4f);
                path.lineTo(4.6f, 14.4f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.addArc(new RectF(10.4f, 7.2f, 17.2f, 16.8f), -60, 120);
                canvas.drawPath(path, paint);
                path.reset();
                path.addArc(new RectF(9.4f, 4.4f, 20.8f, 19.6f), -55, 110);
                canvas.drawPath(path, paint);
                break;
            }
            case FOLDER:
            case MOON: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.6f);
                canvas.drawArc(new RectF(5.4f, 4.2f, 18.6f, 19.8f), 300f, 250f, false, paint);
                path.reset();
                path.moveTo(15.2f, 4.6f);
                path.quadTo(11.4f, 8.4f, 15.2f, 12.2f);
                canvas.drawPath(path, paint);
                break;
            }
            case CAST: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f);
                path.reset();
                path.moveTo(5f, 9f);
                path.lineTo(5f, 6.4f);
                path.lineTo(19f, 6.4f);
                path.lineTo(19f, 17.6f);
                path.lineTo(13f, 17.6f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(6.6f, 17f, 1.3f, paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(new RectF(4.2f, 12.4f, 12.4f, 20.6f), 180f, 90f, false, paint);
                break;
            }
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
