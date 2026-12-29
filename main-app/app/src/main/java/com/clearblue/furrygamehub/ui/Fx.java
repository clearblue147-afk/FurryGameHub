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
        /* 新春风格的翻页/展开本身是独立的一套，不能再叠薄荷的滚动入场。 */
        if (SpringStyle.on(content.getContext())) return;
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
        if (SpringStyle.on(list.getContext())) {
            settleRows(list);
            return;
        }
        if (glass(list.getContext())) GlassAnim.revealListNow(list);
        else Anim.revealOnScroll(list, factor);
    }

    public static void revealListNow(ListView list) {
        if (list == null) return;
        if (SpringStyle.on(list.getContext())) {
            settleRows(list);
            return;
        }
        if (glass(list.getContext())) GlassAnim.revealListNow(list);
        else Anim.revealListNow(list);
    }

    private static void settleRows(ListView list) {
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (row == null) continue;
            row.setAlpha(1f);
            row.setTranslationX(0f);
            row.setTranslationY(0f);
            row.setScaleX(1f);
            row.setScaleY(1f);
        }
    }

    public static void resetReveal(View v) {
        if (v == null) return;
        if (glass(v.getContext())) GlassAnim.resetReveal(v);
        else Anim.resetReveal(v);
    }
}
