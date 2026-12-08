package com.clearblue.furrywall;

import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** 薄荷动画：短、软、带一点回弹；不使用液态玻璃的透视/折射动画。 */
public final class MintAnim {
    private MintAnim() {}

    public static void pageIn(View v) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setTranslationY(MintUi.dp(v.getContext(), 18));
        v.animate().alpha(1f).translationY(0f).setDuration(420)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    /** 翻页：按方向从右侧/左侧滑入，配合卡片错峰。 */
    public static void pageTurn(View v, int dir) {
        if (v == null) return;
        int w = MintUi.dp(v.getContext(), 64);
        v.animate().cancel();
        v.setAlpha(0.35f);
        v.setTranslationX(dir >= 0 ? w : -w);
        v.animate().alpha(1f).translationX(0f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    public static void pop(View v) {
        if (v == null) return;
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(380)
                .setInterpolator(new OvershootInterpolator(1.3f)).start();
    }

    /** 新卡片入场：轻浮起 + 微缩放，错峰出现；滚动时不重复播放。 */
    public static void cardIn(View v, int delay) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setTranslationY(MintUi.dp(v.getContext(), 14));
        v.setScaleX(0.97f);
        v.setScaleY(0.97f);
        v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(Math.max(0, Math.min(delay, 180)))
                .setDuration(360).setInterpolator(new DecelerateInterpolator(1.5f)).start();
    }

    public static void fade(View v, boolean in) {
        if (v == null) return;
        v.animate().alpha(in ? 1f : 0f).setDuration(220).start();
    }
}
