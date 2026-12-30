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

    /**
     * 全局开关：性能吃紧时由 {@link Perf} 关掉，所有页面一起停。
     *
     * 以前这一条流光用 ValueAnimator 无限循环，每一帧都 invalidate，
     * 整块背景等于永远 60fps 重绘——一张卡片都要重新合成，手机上就是
     * 「刚点开还正常，过一会儿整页不响应」。现在改成定时器按 ~8fps 走，
     * 而且一旦测出来帧时间吃紧就整体停掉。
     */
    private static volatile boolean globalOn = true;

    public static void setGlobalOn(boolean on) { globalOn = on; }

    /* 这个开关以前全工程没人调，等于白留。现在接上画质档：用户选「流畅」或系统自动降到底档时，
       流光直接不跑——它整屏每 125ms 重绘，是玻璃里最吃帧的东西。 */
    private static boolean allowed(Context c) {
        if (!globalOn) return false;
        try {
            return GlassQuality.effective(c) > GlassQuality.SMOOTH;
        } catch (Throwable t) {
            return true;
        }
    }


    /** 一帧走多少毫秒：8fps，够顺，也不占主线程。 */
    private static final long STEP_MS = 125L;
    /** 一圈走完的时长，和以前的 7 秒保持一致。 */
    private static final long CYCLE_MS = 7000L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /* 一条流光每 125ms 画一次，以前每次都 new LinearGradient——一圈就是几十个着色器对象。
       现在按宽度/高度/明暗做一份，再用 localMatrix 平移，帧与帧之间只改矩阵。 */
    private LinearGradient shader;
    private int shaderW, shaderH;
    private boolean shaderDark;
    private final android.graphics.Matrix shift = new android.graphics.Matrix();
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private float phase;
    private long startedAt;
    private final Runnable step = new Runnable() {
        @Override public void run() {
            if (!isAttachedToWindow() || !isShown() || !allowed(getContext())) {
                /* 停跑时别再每 500ms 醒一次「看看能不能跑」，2 秒一次足够（恢复也在 2 秒内生效） */
                h.postDelayed(this, 2000L);
                return;
            }
            if (startedAt == 0L) startedAt = android.os.SystemClock.uptimeMillis();
            long t = android.os.SystemClock.uptimeMillis() - startedAt;
            phase = (t % CYCLE_MS) / (float) CYCLE_MS;
            invalidate();
            h.postDelayed(this, STEP_MS);
        }
    };

    public GlassSheenView(Context c) {
        super(c);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startedAt = 0L;
        h.removeCallbacks(step);
        h.postDelayed(step, STEP_MS * 2);
    }

    @Override protected void onDetachedFromWindow() {
        h.removeCallbacks(step);
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (!allowed(getContext())) return;
        boolean dark = GlassStyle.dark(getContext());
        int core = dark ? 0x1CFFFFFF : 0x24FFFFFF;
        int soft = dark ? 0x0AFFFFFF : 0x0EFFFFFF;
        float span = w * 0.24f;
        /* 0 在右侧屏幕外，1 已经完全越过左侧屏幕外。 */
        float cx = w + span * 1.25f - phase * (w + span * 2.5f);

        if (shader == null || shaderW != w || shaderH != h || shaderDark != dark) {
            shader = new LinearGradient(0, 0, span * 2, h,
                    new int[]{0x00FFFFFF, soft, core, soft, 0x00FFFFFF},
                    new float[]{0f, 0.20f, 0.50f, 0.80f, 1f}, Shader.TileMode.CLAMP);
            shaderW = w;
            shaderH = h;
            shaderDark = dark;
        }
        shift.setTranslate(cx - span, 0);
        shader.setLocalMatrix(shift);
        paint.setShader(shader);
        canvas.save();
        canvas.rotate(-18f, w / 2f, h / 2f);
        canvas.drawRect(cx - span, -h * 1.2f, cx + span, h * 2.2f, paint);
        canvas.restore();
        paint.setShader(null);
    }
}
