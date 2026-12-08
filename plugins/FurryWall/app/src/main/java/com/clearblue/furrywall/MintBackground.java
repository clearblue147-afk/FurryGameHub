package com.clearblue.furrywall;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** 薄荷风格的呼吸背景：比液态玻璃更轻，不采样、不模糊。 */
public final class MintBackground extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase;
    private ValueAnimator anim;

    public MintBackground(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        blob.setStyle(Paint.Style.FILL);
    }

    public void start() {
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(12000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                phase = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    public void stop() {
        if (anim != null) { anim.cancel(); anim = null; }
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        paint.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xFFF7FDFB, 0xFFEAF9F3, 0xFFF2FBF8},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        float bx = (float) (Math.sin(phase * Math.PI * 2f) * 0.5f + 0.5f);
        float by = (float) (Math.cos(phase * Math.PI * 2f + 0.7f) * 0.5f + 0.5f);
        radial(canvas, w * (0.12f + bx * 0.16f), h * (0.10f + by * 0.18f),
                Math.max(w, h) * 0.46f, 0x3016B98C);
        radial(canvas, w * (0.88f - by * 0.18f), h * (0.68f + bx * 0.16f),
                Math.max(w, h) * 0.42f, 0x24FFB45C);
        radial(canvas, w * (0.46f + by * 0.12f), h * (0.92f - bx * 0.10f),
                Math.max(w, h) * 0.34f, 0x260E8F6D);
    }

    private void radial(Canvas c, float x, float y, float r, int color) {
        blob.setShader(new RadialGradient(x, y, r,
                new int[]{color, Color.TRANSPARENT}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, blob);
    }
}
