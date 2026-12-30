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
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.AbsListView;
import android.widget.ListView;
import android.widget.ScrollView;

/**
 * 入场与过渡动画。速度统一由「设置 → 动画速度」控制：factor 为 0 表示关闭动画（直接显示）。
 *
 * 三条原则：
 * 1. 入场动画只在条目真正进入可见区域时播放——没滑到的条目不预先播放；
 * 2. **内容永远立即可见**：只用位移做过程感，不从透明开始、不把可见性延后；
 * 3. 位移幅度与弹性由强到弱，做出弹簧感，不再是生硬的平移。
 */
public final class Anim {

    /** 条目从下方滑入的初始位移（dp）：幅度要看得出来。 */
    private static final float REVEAL_OFFSET_DP = 32f;
    /** 已经播过入场动画的标记：一个条目只播一次。 */
    private static final String TAG_REVEALED = "fgh.revealed";

    private Anim() {
    }

    /** 该条目是否已经播过入场动画。 */
    public static boolean revealed(View v) {
        return v != null && TAG_REVEALED.equals(v.getTag());
    }

    /**
     * 单个条目入场：从下方较大幅度滑入，弹性由强到弱（回弹一下再落稳）。
     *
     * 仍然守住「内容永远立即可见」：只用位移制造过程感，不从透明开始、也不把可见性延后，
     * 所以滑动时滑到哪儿内容当下就在。
     */
    public static void reveal(View v, int step, float factor) {
        if (v == null) return;
        v.setAlpha(1f);
        if (factor <= 0f) {
            v.setTranslationY(0f);
            return;
        }
        v.setTranslationY(Ui.dp(v.getContext(), REVEAL_OFFSET_DP));
        v.animate()
                .translationY(0f)
                /* 错开时间压得短：哪怕有延迟，内容也已经显示出来了 */
                .setStartDelay((long) (Math.min(step, 3) * 26 * factor))
                .setDuration((long) (330 * factor))
                .setInterpolator(spring())
                .start();
    }

    /** 薄荷风格沿用的弹性插值：先冲过目标再回落。 */
    public static Interpolator spring() {
        return new OvershootInterpolator(1.5f);
    }

    /** 始终是薄荷自己的回弹；液态玻璃不再调用这里。 */
    public static Interpolator spring(Context c) {
        return spring();
    }

    /** 薄荷的减速曲线。液态玻璃使用 GlassAnim.ease。 */
    public static Interpolator ease(Context c) {
        return new DecelerateInterpolator();
    }

    /**
     * 简介页的底色：进来时先保持透明（露出正在隐退的上一层列表页），
     * 等简介内容滑到位之后再补上底色，形成「背景与功能隐退、内容随后出现」的层次。
     */
    public static void revealBackdrop(View v, int color, float factor) {
        if (v == null) return;
        final ColorDrawable backdrop = new ColorDrawable(color);
        if (factor <= 0f) {
            v.setBackground(backdrop);
            return;
        }
        backdrop.setAlpha(0);
        v.setBackground(backdrop);

        ValueAnimator fade = ValueAnimator.ofInt(0, 255);
        fade.setDuration((long) (300 * factor));
        fade.setStartDelay((long) (180 * factor));
        fade.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                Object value = animation.getAnimatedValue();
                if (value instanceof Integer) backdrop.setAlpha((Integer) value);
            }
        });
        fade.start();
    }

    /**
     * 长页（关于 / AI / 设置 / 主页 / 详情页）：条目进入可见区域时逐个播放，
     * 未进入可见区域的条目保持原样，滚动到才播。
     */
    public static void appearOnScroll(final ViewGroup content, final float factor) {
        if (content == null) return;
        final View scroller = findScroller(content);
        if (factor <= 0f || scroller == null) {
            /* 关闭动画或找不到滚动容器时，不预播动画也不隐藏内容 */
            for (int i = 0; i < content.getChildCount(); i++) {
                content.getChildAt(i).setAlpha(1f);
                content.getChildAt(i).setTranslationY(0f);
            }
            return;
        }

        /* 全部内容都露出来以后就把监听摘掉：后半程怎么滚都不再逐帧跑一遍子 View */
        final android.view.ViewTreeObserver.OnScrollChangedListener scroll =
                new android.view.ViewTreeObserver.OnScrollChangedListener() {
                    @Override
                    public void onScrollChanged() {
                        if (revealVisibleNow(content)) {
                            try {
                                scroller.getViewTreeObserver().removeOnScrollChangedListener(this);
                            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Anim"); }
                        }
                    }
                };
        scroller.getViewTreeObserver().addOnScrollChangedListener(scroll);
        /* 首屏：等布局完成后再补一次 */
        scroller.post(new Runnable() {
            @Override
            public void run() {
                if (revealVisibleNow(content)) {
                    try {
                        scroller.getViewTreeObserver().removeOnScrollChangedListener(scroll);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Anim"); }
                }
            }
        });
    }

    /** 对此刻已经进入可见区域的条目做一次入场处理；返回 true 表示这一屏已经全部露完。 */
    public static boolean revealVisibleNow(ViewGroup content) {
        if (content == null) return true;
        View scroller = findScroller(content);
        if (scroller == null) return true;
        float factor = LocaleHelper.animFactor(content.getContext());
        if (factor <= 0f) return true;
        return revealVisible(content, scroller, factor);
    }

    /** 列表（应用页 / furry 网站页）：行进入可见区域时才播，回收复用的行重新进入时也按新条目处理。 */
    public static void revealOnScroll(final ListView list, final float factor) {
        if (list == null) return;
        if (factor <= 0f) return;

        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
            }

            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
                revealListChildren(view, factor);
            }
        });
        /* 首屏：等布局完成后补一次 */
        list.post(new Runnable() {
            @Override
            public void run() {
                revealListNow(list);
            }
        });
    }

    /** 列表行被回收复用后清掉入场标记，新条目滑入时才会重新播。 */
    public static void resetReveal(View v) {
        if (v != null) v.setTag(null);
    }

    /** 对此刻已经在屏幕上的行做一次入场处理（列表滚动时内部调用，也是首屏的补播入口）。 */
    public static void revealListNow(ListView list) {
        if (list == null) return;
        float factor = LocaleHelper.animFactor(list.getContext());
        if (factor <= 0f) return;
        revealListChildren(list, factor);
    }

    private static boolean revealVisible(ViewGroup content, View scroller, float factor) {
        int top = scroller.getScrollY();
        int bottom = top + Math.max(1, scroller.getHeight());
        int played = 0;
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (revealed(child)) {
                played++;
                continue;
            }
            if (child.getBottom() > top && child.getTop() < bottom) {
                child.setTag(TAG_REVEALED);
                reveal(child, played, factor);
                played++;
            }
        }
        return played >= content.getChildCount();
    }

    private static void revealListChildren(AbsListView list, float factor) {
        int count = list.getChildCount();
        int height = Math.max(1, list.getHeight());
        for (int i = 0; i < count; i++) {
            View child = list.getChildAt(i);
            if (child == null) continue;
            // 已经滑出屏幕的行清掉标记，下一次从上方或下方重新进入时再播一遍。
            if (child.getBottom() <= 0 || child.getTop() >= height) {
                child.setTag(null);
                continue;
            }
            if (revealed(child)) continue;
            child.setTag(TAG_REVEALED);
            reveal(child, i, factor);
        }
    }

    private static View findScroller(View v) {
        ViewParent p = v.getParent();
        while (p != null) {
            if (p instanceof ScrollView) return (View) p;
            if (!(p instanceof View)) return null;
            p = ((View) p).getParent();
        }
        return null;
    }

    /** 页面切换过渡：内容同样立即可见，只做轻微位移——切栏不再「卡顿一下才出现」。 */
    public static void enterPage(View page, float factor) {
        if (page == null) return;
        page.setAlpha(1f);
        if (factor <= 0f) {
            page.setTranslationY(0f);
            return;
        }
        page.setTranslationY(Ui.dp(page.getContext(), 8));
        page.animate()
                .translationY(0f)
                .setDuration((long) (150 * factor))
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    /** 无动画时说明文字：供设置页显示当前档位。 */
    public static boolean enabled(Context c) {
        return LocaleHelper.animFactor(c) > 0f;
    }
}