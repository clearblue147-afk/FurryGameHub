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

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;

import java.util.WeakHashMap;

/**
 * 只在「弹窗 / 底部抽屉」出现时，对下面的页面做轻微失焦，让层与层能分开。
 * 卡片、页面、导航本身永远不模糊；这是液态玻璃里唯一使用模糊的地方。
 * Android 12 以下不强行做截图模糊，退回系统压暗，避免把背景弄脏。
 */
public final class GlassBlur {
    private static final WeakHashMap<Activity, Integer> DEPTH = new WeakHashMap<Activity, Integer>();
    private static final float RADIUS_DP = 4.5f;

    private GlassBlur() {}

    public static Activity activityOf(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    /** 弹窗压住 Activity 时使用；可叠加，最后一个弹窗关闭才恢复。 */
    public static void push(Activity a) {
        if (a == null || Build.VERSION.SDK_INT < 31) return;
        Integer n = DEPTH.get(a);
        int depth = n == null ? 0 : n;
        DEPTH.put(a, depth + 1);
        if (depth == 0) apply(a.getWindow().getDecorView(), a);
    }

    public static void pop(Activity a) {
        if (a == null || Build.VERSION.SDK_INT < 31) return;
        Integer n = DEPTH.get(a);
        if (n == null || n <= 1) {
            DEPTH.remove(a);
            clearTree(a.getWindow().getDecorView());
        } else {
            DEPTH.put(a, n - 1);
        }
    }

    /** 页面内自绘的底部抽屉：只模糊抽屉之外的直属内容，抽屉和遮罩保持清晰。 */
    public static void blurBehind(ViewGroup root, View... keep) {
        if (root == null || Build.VERSION.SDK_INT < 31) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (isKept(child, keep)) continue;
            apply(child, root.getContext());
        }
    }

    public static void clearBehind(ViewGroup root) {
        if (root == null || Build.VERSION.SDK_INT < 31) return;
        for (int i = 0; i < root.getChildCount(); i++) clearTree(root.getChildAt(i));
    }

    private static boolean isKept(View child, View[] keep) {
        for (View v : keep) if (v == child) return true;
        return false;
    }

    /** 页面/弹窗栈异常时兜底清掉所有模糊，避免关闭后整页一直糊到重启。 */
    public static void reset(Activity a) {
        if (a == null) return;
        DEPTH.remove(a);
        if (Build.VERSION.SDK_INT >= 31) clearTree(a.getWindow().getDecorView());
    }

    /** 模糊可能挂在 decor 的任意子层（页面内抽屉只模糊直属内容），必须整棵清掉。 */
    private static void clearTree(View v) {
        if (v == null) return;
        if (Build.VERSION.SDK_INT >= 31) Api31.clear(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) clearTree(g.getChildAt(i));
        }
    }

    private static void apply(View v, Context c) {
        if (v == null || Build.VERSION.SDK_INT < 31) return;
        float radius = RADIUS_DP * c.getResources().getDisplayMetrics().density;
        radius = Math.max(8f, radius);
        Api31.apply(v, radius);
    }

    /**
     * API 31 的类隔离。部分厂商 ROM/旧版 ART 会在加载主类时校验 RenderEffect 引用，
     * 即使调用前已经判断 SDK 版本也可能抛 NoClassDefFoundError；把新 API 放进独立类，
     * 只有 API 31+ 才加载。
     */
    @android.annotation.TargetApi(31)
    private static final class Api31 {
        static void apply(View v, float radius) {
            v.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        }

        static void clear(View v) {
            v.setRenderEffect(null);
            v.invalidate();
        }
    }
}
