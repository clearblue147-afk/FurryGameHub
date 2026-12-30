package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;

/**
 * 系统栏（顶部时间电量、底部手势条/导航键）的明暗与页面铺满方式。
 *
 * 之前整个工程只设了 LAYOUT_* 两个标志，从来没告诉系统"这一屏是浅色还是深色"，
 * 于是系统按自己的默认值画笔色：浅底画深色字还算看得见，深底也画深色字就完全糊在一起，
 * 只能凭位置盲点。这里按当前主题的底色算亮度，浅底要深色图标，深底要浅色图标。
 *
 * 从 Android 11（API 30）起改走 WindowInsetsController：setSystemUiVisibility 与
 * LAYOUT_HIDE_NAVIGATION 这类标志在 API 35/36 上逐步失效，边到边也会变成不可退出，
 * 所以这里把"铺满"和"图标明暗"拆成两件事，各走对应版本的通道。
 */
public final class Bars {

    private Bars() {}

    /**
     * 让页面铺到系统栏后面。API 30 起用 setDecorFitsSystemWindows(false)，
     * 低版本才用 LAYOUT_* 标志；页面自己的 insets 监听不受影响。
     */
    public static void edgeToEdge(Window w) {
        if (w == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                w.setDecorFitsSystemWindows(false);
                return;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }
        }
        try {
            View d = w.getDecorView();
            if (d == null) return;
            d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }
    }

    /** 按当前主题同步图标明暗；Activity 建好后调一次，切主题重建时会自动再调。 */
    public static void sync(Activity a) {
        if (a == null) return;
        Window w = a.getWindow();
        if (w == null) return;
        View d = w.getDecorView();
        if (d == null) return;
        Palette p;
        try {
            p = Palette.of(a);
        } catch (Throwable t) {
            return;
        }
        boolean lightBg = luminance(p.bg) > 0.58;

        if (Build.VERSION.SDK_INT >= 30) {
            /* 新通道：直接告诉系统"两条栏用亮色还是暗色图标"，不再靠位运算的标志位 */
            try {
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(lightBg ? mask : 0, mask);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }
            /* API 29 起系统栏可设成全透明，让页面自己画的内容透过去 */
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    w.setStatusBarColor(Color.TRANSPARENT);
                    w.setNavigationBarColor(Color.TRANSPARENT);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }
            return;
        }

        int vis = d.getSystemUiVisibility();
        /* 只改这两位的明暗，别把页面自己设的 LAYOUT_* 清掉 */
        if (Build.VERSION.SDK_INT >= 23) {
            if (lightBg) vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            if (lightBg) vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        try { d.setSystemUiVisibility(vis); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }

        /* Android 5.x 没有"深色图标"这个开关：浅底时给两条栏压一层半透明黑，
           让白色的系统字能看清；深底保持全透明，页面自己画的东西透出来。 */
        if (Build.VERSION.SDK_INT < 23) {
            try { w.setStatusBarColor(lightBg ? 0x66000000 : Color.TRANSPARENT); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }
        }
        if (Build.VERSION.SDK_INT < 26) {
            try { w.setNavigationBarColor(lightBg ? 0x66000000 : Color.TRANSPARENT); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Bars"); }
        }
    }

    /** 相对亮度：0 黑、1 白，按 sRGB 权重，够判断该配深字还是浅字。 */
    public static double luminance(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }
}
