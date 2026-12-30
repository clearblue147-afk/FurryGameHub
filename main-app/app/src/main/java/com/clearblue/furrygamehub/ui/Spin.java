package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 统一的等待转圈：一圈淡底 + 一段高亮弧，0.9 秒转一圈。
 *
 * 以前"正在加载"只有一行字，屏幕安静得跟卡死一样，分不出是在算还是在等。
 * 这里自己画，不用 ProgressBar —— 各家 ROM 会把 indeterminate 进度条改成
 * 各种颜色和速度，甚至在某些定制系统上不转，自己画才能保证三套风格都看得到。
 */
public final class Spin extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float stroke;
    private float angle;
    private ValueAnimator anim;

    public Spin(Context c) {
        this(c, 0xFF16B98C, 2.4f);
    }

    public Spin(Context c, int color, float strokeDp) {
        super(c);
        stroke = Math.max(1f, Ui.dp(c, strokeDp));
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(stroke);
        track.setColor(color);
        track.setAlpha(0x33);
        head.setStyle(Paint.Style.STROKE);
        head.setStrokeWidth(stroke);
        head.setColor(color);
        head.setStrokeCap(Paint.Cap.ROUND);
        setWillNotDraw(false);
    }

    /** 只在真的看得见时转：看不见的圈（GONE / INVISIBLE）停掉，省电也省帧。 */
    private void startSpin() {
        if (anim != null) return;
        if (getVisibility() != VISIBLE) return;
        if (!isAttachedToWindow()) return;
        anim = ValueAnimator.ofFloat(0f, 360f);
        anim.setDuration(900);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new android.view.animation.LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                angle = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    private void stopSpin() {
        if (anim != null) {
            try { anim.cancel(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Spin"); }
            anim = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startSpin();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopSpin();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) startSpin();
        else stopSpin();
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) / 2f - stroke;
        if (r <= 0) return;
        box.set(cx - r, cy - r, cx + r, cy + r);
        cv.drawCircle(cx, cy, r, track);
        /* 100° 的弧头随角度转，视觉上就是一个在追自己的圈 */
        cv.drawArc(box, angle, 100f, false, head);
    }

    /** 浮层收起时把动画停下，别在看不见的地方一直 invalidate 耗电。 */
    public void pause() {
        if (anim != null) {
            try { anim.pause(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Spin"); }
        }
    }

    public void resume() {
        if (anim != null) {
            try { anim.resume(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Spin"); }
        } else {
            onAttachedToWindow();
        }
    }

    /** 按风格取色：新春用朱砂金，其余用主题主色。 */
    public static int colorOf(Activity a, Palette p) {
        return com.clearblue.furrygamehub.ui.SpringStyle.on(a)
                ? com.clearblue.furrygamehub.ui.SpringStyle.gold(a) : p.primary;
    }

    /** 一行「转圈 + 说明文字」，各处等待态统一用这个，别各写各的。 */
    public static LinearLayout row(Activity a, Palette p, CharSequence text, float sp, int color) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        Spin s = new Spin(a, color, 2.4f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 18), Ui.dp(a, 18));
        r.addView(s, lp);
        TextView t = Ui.tv(a, text, sp, p.textSub);
        t.setPadding(Ui.dp(a, 10), 0, 0, 0);
        if (com.clearblue.furrygamehub.ui.GlassStyle.on(a)) GlassPages.legible(a, p, t);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    /** 只加一个转圈，返回它本身，方便调用方自己排版。 */
    public static Spin of(Activity a, Palette p, int sizeDp, int color) {
        Spin s = new Spin(a, color, 2.4f);
        s.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, sizeDp), Ui.dp(a, sizeDp)));
        return s;
    }
}
