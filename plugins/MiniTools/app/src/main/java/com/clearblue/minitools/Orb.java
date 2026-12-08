package com.clearblue.minitools;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;

/**
 * 圆球：分类色实心球 + 一圈细边 + 左上高光 + 中间的功能字形（字形来自 Icon）。
 * 直径由调用方给，首页 40px，工具页 30dp，画法一致。
 */
public final class Orb {

    private Orb() {}

    private static final TextPaint TEXT = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static void draw(Canvas c, float cx, float cy, float r, Tool t, Palette p) {
        if (t == null) return;
        PAINT.setStyle(Paint.Style.FILL);
        PAINT.setColor(Icon.color(t, p));
        c.drawCircle(cx, cy, r, PAINT);

        PAINT.setStyle(Paint.Style.STROKE);
        PAINT.setStrokeWidth(Math.max(1f, r * 0.06f));
        PAINT.setColor(p.dark ? 0x40000000 : 0x140B1A16);
        c.drawCircle(cx, cy, r - PAINT.getStrokeWidth() * 0.5f, PAINT);

        String g = Icon.glyph(t);
        TEXT.setColor(0xF2FFFFFF);
        TEXT.setFakeBoldText(true);
        TEXT.setTextAlign(Paint.Align.CENTER);
        float size = r * (g.length() >= 3 ? 0.78f : g.length() == 2 ? 1.02f : 1.18f);
        TEXT.setTextSize(size);
        Paint.FontMetrics fm = TEXT.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f;
        c.drawText(g, cx, baseline, TEXT);

        PAINT.setStyle(Paint.Style.FILL);
        PAINT.setColor(0x55FFFFFF);
        c.drawCircle(cx - r * 0.32f, cy - r * 0.36f, Math.max(1f, r * 0.14f), PAINT);
    }
}
