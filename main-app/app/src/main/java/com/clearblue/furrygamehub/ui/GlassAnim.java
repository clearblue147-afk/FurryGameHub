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
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.AbsListView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;

/**
 * 液态玻璃专用动画引擎。
 * 与薄荷的 Anim 完全分开：这里的时长、位移、缩放、缓动、弹簧参数只服务液态玻璃，
 * 不读取也不修改薄荷的动画实现。
 */
public final class GlassAnim {
    private static final String TAG_REVEALED = "fgh.glass.revealed";

    private GlassAnim() {}

    /** iOS 阻尼弹簧：起步快，接近目标时收住，只有轻微过冲。 */
    public static Interpolator spring() {
        return new Interpolator() {
            @Override public float getInterpolation(float t) {
                if (t <= 0f) return 0f;
                if (t >= 1f) return 1f;
                return 1f - (float) (Math.exp(-6.4 * t) * Math.cos(7.2 * t));
            }
        };
    }

    /** iOS 标准 ease-out；用于位移、高度、透明度这类不该回弹的过程。 */
    public static Interpolator ease() {
        return new PathInterpolator(0.22f, 0.08f, 0.20f, 1f);
    }




    /** 页面/列表首次出现：轻微放大 + 上浮，不用薄荷的 32dp 直滑。 */
    public static void reveal(View v, int step, float factor) {
        if (v == null) return;
        if (factor <= 0f) {
            v.setAlpha(1f);
            v.setTranslationY(0f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.setAlpha(0.94f);
        v.setTranslationY(Ui.dp(v.getContext(), 22));
        v.setScaleX(0.982f);
        v.setScaleY(0.982f);
        v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay((long) (Math.min(step, 3) * 20 * factor))
                .setDuration((long) (520 * factor))
                .setInterpolator(spring())
                .start();
    }

    public static boolean revealed(View v) {
        return v != null && TAG_REVEALED.equals(v.getTag());
    }

    public static void appearOnScroll(final ViewGroup content, final float factor) {
        if (content == null) return;
        final View scroller = findScroller(content);
        if (factor <= 0f || scroller == null) {
            for (int i = 0; i < content.getChildCount(); i++) {
                View v = content.getChildAt(i);
                v.setAlpha(1f); v.setTranslationY(0f); v.setScaleX(1f); v.setScaleY(1f);
            }
            return;
        }
        /* 全部露完后摘掉监听：之后的滚动不再逐帧扫子 View */
        final android.view.ViewTreeObserver.OnScrollChangedListener scroll =
                new android.view.ViewTreeObserver.OnScrollChangedListener() {
                    @Override public void onScrollChanged() {
                        if (revealVisibleNow(content)) {
                            try { scroller.getViewTreeObserver().removeOnScrollChangedListener(this); }
                            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassAnim"); }
                        }
                    }
                };
        scroller.getViewTreeObserver().addOnScrollChangedListener(scroll);
        scroller.post(new Runnable() {
            @Override public void run() {
                if (revealVisibleNow(content)) {
                    try { scroller.getViewTreeObserver().removeOnScrollChangedListener(scroll); }
                    catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassAnim"); }
                }
            }
        });
    }

    public static boolean revealVisibleNow(ViewGroup content) {
        if (content == null) return true;
        View scroller = findScroller(content);
        if (scroller == null) return true;
        float factor = LocaleHelper.animFactor(content.getContext());
        if (factor <= 0f) return true;
        int top = scroller.getScrollY();
        int bottom = top + Math.max(1, scroller.getHeight());
        int played = 0;
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (revealed(child)) { played++; continue; }
            if (child.getBottom() > top && child.getTop() < bottom) {
                child.setTag(TAG_REVEALED);
                reveal(child, played, factor);
                played++;
            }
        }
        return played >= content.getChildCount();
    }

    public static void revealListNow(ListView list) {
        if (list == null) return;
        float factor = LocaleHelper.animFactor(list.getContext());
        if (factor <= 0f) return;
        int first = list.getFirstVisiblePosition();
        int last = list.getLastVisiblePosition();
        for (int i = first; i <= last && i < list.getChildCount() + first; i++) {
            View row = list.getChildAt(i - first);
            if (row == null || revealed(row)) continue;
            row.setTag(TAG_REVEALED);
            reveal(row, i - first, factor);
        }
    }

    public static void resetReveal(View v) { if (v != null) v.setTag(null); }

    private static View findScroller(View v) {
        ViewParent p = v.getParent();
        while (p != null) {
            if (p instanceof ScrollView) return (View) p;
            if (!(p instanceof View)) return null;
            p = ((View) p).getParent();
        }
        return null;
    }

    public static void enterPage(View page, float factor) {
        if (page == null) return;
        if (factor <= 0f) {
            page.setAlpha(1f); page.setScaleX(1f); page.setScaleY(1f); page.setTranslationY(0f);
            return;
        }
        page.setAlpha(0.92f);
        page.setScaleX(0.965f);
        page.setScaleY(0.965f);
        page.setTranslationY(Ui.dp(page.getContext(), 14));
        page.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration((long) (520 * factor))
                .setInterpolator(spring()).start();
    }

    public static void revealBackdrop(View v, int color, float factor) {
        if (v == null) return;
        final ColorDrawable bg = new ColorDrawable(color);
        if (factor <= 0f) { v.setBackground(bg); return; }
        bg.setAlpha(0);
        v.setBackground(bg);
        ValueAnimator a = ValueAnimator.ofInt(0, 255);
        a.setDuration((long) (480 * factor));
        a.setStartDelay((long) (60 * factor));
        a.setInterpolator(ease());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator animation) {
                Object o = animation.getAnimatedValue();
                if (o instanceof Integer) bg.setAlpha((Integer) o);
            }
        });
        a.start();
    }

    /** 高度展开/收起：给关于页、筛选面板等玻璃专属展开用。 */
    public static ValueAnimator height(final View content, final LinearLayout.LayoutParams lp,
                                        int from, int to, float factor, final Runnable end) {
        ValueAnimator a = ValueAnimator.ofInt(from, to);
        a.setDuration((long) (Math.max(1, Math.abs(to - from)) < Ui.dp(content.getContext(), 80)
                ? 360 * factor : 480 * factor));
        a.setInterpolator(ease());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator animation) {
                lp.height = (Integer) animation.getAnimatedValue();
                content.requestLayout();
            }
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (end != null) end.run();
            }
        });
        a.start();
        return a;
    }
}
