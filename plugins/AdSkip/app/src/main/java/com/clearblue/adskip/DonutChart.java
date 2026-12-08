package com.clearblue.adskip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import java.util.Locale;

/** 拦截率环形图，第一次出现时从 0 扫到目标值。 */
public class DonutChart extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();
    private int accent = 0xFF16B98C;
    private int track = 0xFFDDECE7;
    private int textColor = 0xFF0B1A16;
    private int subColor = 0xFF5A6B66;
    private static boolean introDone;
    private long blocked, total, lastBlocked = -1, lastTotal = -1;
    private float progress = 1f;
    private ValueAnimator anim;

    public DonutChart(Context c) { this(c, null); }
    public DonutChart(Context c, AttributeSet a) { super(c, a); }

    public void setColors(int accent, int track, int textColor, int subColor) {
        this.accent = accent; this.track = track; this.textColor = textColor; this.subColor = subColor;
        invalidate();
    }

    public void setData(long blocked, long total) {
        this.blocked = Math.max(0, blocked);
        this.total = Math.max(this.blocked, total);
        if (this.blocked == lastBlocked && this.total == lastTotal) return;
        lastBlocked = this.blocked; lastTotal = this.total;
        if (anim != null) { anim.cancel(); anim = null; }
        if (!introDone) {
            introDone = true;
            progress = 0f;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(760);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        } else {
            progress = 1f;
            invalidate();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float size = Math.min(w, h);
        float stroke = size * 0.13f;
        float pad = stroke / 2f + size * 0.035f;
        arc.set(pad, pad, size - pad, size - pad);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setColor(track);
        canvas.drawArc(arc, -90, 360, false, p);

        float ratio = total <= 0 ? 0f : (float) blocked / (float) total;
        if (ratio > 0.001f) {
            p.setColor(accent);
            canvas.drawArc(arc, -90, 360 * ratio * progress, false, p);
        }

        t.setTextAlign(Paint.Align.CENTER);
        t.setColor(textColor);
        t.setFakeBoldText(true);
        t.setTextSize(size * 0.24f);
        String big = total <= 0 ? "—" : String.format(Locale.CHINA, "%.0f%%", ratio * 100f);
        canvas.drawText(big, size / 2f, size * 0.53f, t);

        t.setColor(subColor);
        t.setFakeBoldText(false);
        t.setTextSize(size * 0.095f);
        canvas.drawText("已拦截", size / 2f, size * 0.63f, t);
    }
}
