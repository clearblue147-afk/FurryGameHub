package com.clearblue.furrygamehub;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.widget.ListView;

/** 风格动画分派：只负责选引擎，不共享两套动画参数。 */
public final class Fx {
    private Fx() {}

    public static boolean glass(Context c) { return GlassStyle.on(c); }

    public static Interpolator ease(Context c) {
        return glass(c) ? GlassAnim.ease() : Anim.ease(c);
    }

    public static void appearOnScroll(ViewGroup content, float factor) {
        if (content == null) return;
        if (glass(content.getContext())) GlassAnim.appearOnScroll(content, factor);
        else Anim.appearOnScroll(content, factor);
    }

    public static void enterPage(View page, float factor) {
        if (page == null) return;
        if (glass(page.getContext())) GlassAnim.enterPage(page, factor);
        else Anim.enterPage(page, factor);
    }

    public static void revealOnScroll(ListView list, float factor) {
        if (list == null) return;
        if (glass(list.getContext())) GlassAnim.revealListNow(list);
        else Anim.revealOnScroll(list, factor);
    }

    public static void revealListNow(ListView list) {
        if (list == null) return;
        if (glass(list.getContext())) GlassAnim.revealListNow(list);
        else Anim.revealListNow(list);
    }

    public static void resetReveal(View v) {
        if (v == null) return;
        if (glass(v.getContext())) GlassAnim.resetReveal(v);
        else Anim.resetReveal(v);
    }
}
