package com.clearblue.mcskin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 直角、硬边、1px 分割线：故意不用圆角卡片，避免和主软件/其它插件的卡面同款。 */
final class Ui {
    private Ui() {}

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    static Paint stroke(int color, float w) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        return p;
    }

    static Path rect(float l, float t, float r, float b) {
        Path p = new Path();
        p.addRect(l, t, r, b, Path.Direction.CW);
        return p;
    }

    static TextView label(Context c, String text, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** 方块按钮：直角、1px 描边、按下只换底色，没有阴影没有渐变。 */
    static TextView chip(Context c, String text, int bg, int fg, float size) {
        TextView t = label(c, text, size, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        t.setBackground(new BlockBg(bg, Palette.LINE, 1));
        t.setClickable(true);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static View vline(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        return v;
    }

    static View hline(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        return v;
    }

    static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    /** 纯色方块背景，带 1px 描边。 */
    static final class BlockBg extends android.graphics.drawable.Drawable {
        private final Paint f;
        private final Paint s;
        private final float r;
        private final float rad;

        BlockBg(int fillColor, int strokeColor, float radiusDp) {
            f = fill(fillColor);
            s = stroke(strokeColor, 1f);
            r = radiusDp;
            rad = 0;
        }

        @Override public void draw(Canvas canvas) {
            RectF b = new RectF(getBounds());
            canvas.drawRect(b, f);
            if (s.getColor() != 0) {
                b.inset(0.5f, 0.5f);
                canvas.drawRect(b, s);
            }
        }

        @Override public void setAlpha(int alpha) { f.setAlpha(alpha); }

        @Override public void setColorFilter(android.graphics.ColorFilter cf) { f.setColorFilter(cf); }

        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }
}
