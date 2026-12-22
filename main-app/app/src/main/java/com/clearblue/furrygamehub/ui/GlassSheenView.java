package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * 液态玻璃背景上的单向流光：一条很淡的斜向高光从屏幕右侧外进入，匀速向左移动，
 * 完全离开左边后瞬间回到右侧外，再重新进入。不做左右往返，也不在屏幕中间折返。
 * 只画低透明度光带，不模糊、不遮挡内容、不接收触摸。
 */
public final class GlassSheenView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator anim;
    private float phase;

    public GlassSheenView(Context c) {
        super(c);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(7000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setRepeatMode(ValueAnimator.RESTART);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                phase = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (anim != null) { anim.cancel(); anim = null; }
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        boolean dark = GlassStyle.dark(getContext());
        int core = dark ? 0x1CFFFFFF : 0x24FFFFFF;
        int soft = dark ? 0x0AFFFFFF : 0x0EFFFFFF;
        float span = w * 0.24f;
        /* 0 在右侧屏幕外，1 已经完全越过左侧屏幕外。 */
        float cx = w + span * 1.25f - phase * (w + span * 2.5f);

        paint.setShader(new LinearGradient(cx - span, 0, cx + span, h,
                new int[]{0x00FFFFFF, soft, core, soft, 0x00FFFFFF},
                new float[]{0f, 0.20f, 0.50f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        canvas.save();
        canvas.rotate(-18f, w / 2f, h / 2f);
        canvas.drawRect(cx - span, -h * 1.2f, cx + span, h * 2.2f, paint);
        canvas.restore();
        paint.setShader(null);
    }
}
