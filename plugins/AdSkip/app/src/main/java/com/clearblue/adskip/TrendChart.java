package com.clearblue.adskip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import java.util.Locale;

/** 拦截趋势折线图：只画真实聚合数据，第一次显示时从左到右扫开。 */
public class TrendChart extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int accent = 0xFF16B98C, gridColor = 0xFFDDECE7, textColor = 0xFF5A6B66;
    private static boolean introDone;
    private float[] values = new float[0];
    private float progress = 1f;
    private ValueAnimator anim;

    public TrendChart(Context c) { this(c, null); }
    public TrendChart(Context c, AttributeSet a) { super(c, a); }

    public void setColors(int accent, int grid, int text) {
        this.accent = accent; this.gridColor = grid; this.textColor = text;
        invalidate();
    }

    public void setData(float[] v) {
        v = v == null ? new float[0] : v;
        if (same(values, v)) return;
        values = v;
        if (anim != null) { anim.cancel(); anim = null; }
        if (!introDone) {
            introDone = true;
            progress = 0f;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(620);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        } else {
            progress = 1f;
            invalidate();
        }
    }

    private boolean same(float[] a, float[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float padL = Ui.dp(getContext(), 10), padR = Ui.dp(getContext(), 10);
        float top = Ui.dp(getContext(), 16), bottom = h - Ui.dp(getContext(), 22);
        float plotW = w - padL - padR, plotH = bottom - top;

        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Ui.dp(getContext(), 0.8f));
        grid.setColor(gridColor);
        for (int i = 0; i <= 3; i++) {
            float y = top + plotH * i / 3f;
            canvas.drawLine(padL, y, w - padR, y, grid);
        }

        if (values.length < 2) {
            txt.setColor(textColor); txt.setTextSize(Ui.dp(getContext(), 12)); txt.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("还没有拦截数据", w / 2f, h / 2f, txt);
            return;
        }

        float max = 1f;
        for (float v : values) max = Math.max(max, v);
        path.reset();
        // 真正的折线：相邻点直接相连；旧版每个点先画回底部再画竖线，会变成锯齿/竖条。
        for (int i = 0; i < values.length; i++) {
            float x = padL + plotW * i / (values.length - 1f);
            float y = bottom - plotH * (values[i] / max) * progress;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        // 折线下方浅色面积
        fill.setStyle(Paint.Style.FILL);
        fill.setColor((accent & 0x00FFFFFF) | 0x22000000);
        Path area = new Path(path);
        area.lineTo(padL + plotW, bottom);
        area.lineTo(padL, bottom);
        canvas.drawPath(area, fill);

        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(getContext(), 2.1f));
        line.setColor(accent);
        canvas.drawPath(path, line);

        txt.setColor(textColor);
        txt.setTextSize(Ui.dp(getContext(), 9.5f));
        txt.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("较早", padL, h - Ui.dp(getContext(), 5), txt);
        txt.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("现在 · 峰值 " + String.format(Locale.CHINA, "%.0f", max), w - padR, h - Ui.dp(getContext(), 5), txt);
    }
}
