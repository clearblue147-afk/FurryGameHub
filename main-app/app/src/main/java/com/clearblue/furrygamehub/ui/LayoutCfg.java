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
import android.content.res.Configuration;

/**
 * 排版配置：自动按窗口宽度判定，也可由用户在设置中强制指定。
 *
 * 自动判定只给三种结果：普通手机、二折叠/中小平板（600–839dp）、平板/三折叠（≥840dp）。
 * 「大屏手机」不再由自动判定给出——此前 480dp 宽度的普通手机被误判为大屏手机，现改为仅可手动指定。
 */
public class LayoutCfg {

    public static final String AUTO = "auto";
    public static final String PHONE = "phone";
    public static final String LARGE_PHONE = "large_phone";
    public static final String TABLET = "tablet";
    public static final String FOLD2 = "fold2";
    public static final String FOLD3 = "fold3";

    public String mode = PHONE;
    public boolean rail;
    /** 导航栏是否靠屏幕右侧（左撇子/右撇子可切换）。 */
    public boolean railRight;
    /** 当前是否横屏：横屏时底部导航条改为侧边导航。 */
    public boolean landscape;
    public int columns;
    public boolean twoPane;
    public int maxW;
    public int pad;
    /** 按当前窗口宽度算出的侧栏宽度；不是固定 112dp，窄屏/折叠/平板各自适配。 */
    public int railWidthDp = 112;
    /** 各排版比例下的字号缩放：大屏上略放大，避免与手机同字号显得过小。 */
    public float textScale = 1f;

    public static LayoutCfg compute(Context c) {
        return compute(c, c.getResources().getConfiguration());
    }

    /**
     * 转屏时用系统回调带来的配置决定排版：不依赖资源里的旧配置，
     * 因此横竖屏是**持续**生效的，而不是只在打开软件那一刻判一次。
     */
    public static LayoutCfg compute(Context c, Configuration conf) {
        LayoutCfg g = new LayoutCfg();
        int widthDp = conf == null
                ? c.getResources().getConfiguration().screenWidthDp : conf.screenWidthDp;

        String m = LocaleHelper.layout(c);
        if (AUTO.equals(m) || m == null || m.length() == 0) m = autoFor(widthDp);
        g.apply(m);

        g.landscape = conf != null && conf.orientation == Configuration.ORIENTATION_LANDSCAPE;
        /* 横屏：底部导航条移到屏幕侧边，纵向排布更顺手，也能把横向空间让给内容 */
        if (g.landscape) g.rail = true;
        /* 侧边导航栏靠哪一侧由设置决定（默认右侧），手机横屏、平板与折叠屏一并生效 */
        g.railRight = LocaleHelper.navSideIsRight(c);
        int heightDp = conf == null
                ? c.getResources().getConfiguration().screenHeightDp : conf.screenHeightDp;
        int shortSide = Math.max(1, Math.min(widthDp, heightDp));
        /* 侧栏随屏幕短边和长边一起伸缩：窄手机不挤掉内容，平板/折叠屏不显得太窄。 */
        int byWidth = Math.round(Math.max(widthDp, heightDp) * 0.15f);
        int byShort = Math.round(shortSide * 0.22f);
        g.railWidthDp = Math.max(88, Math.min(136, Math.max(byWidth, byShort)));
        if ((g.railWidthDp & 1) != 0) g.railWidthDp++;
        /* 用户选的字号档最后乘上去，全站一次生效 */
        g.textScale *= densityFactor(c);
        return g;
    }

    public void apply(String m) {
        mode = m;
        if (TABLET.equals(m)) {
            rail = true;
            columns = 3;
            twoPane = true;
            maxW = 1120;
            pad = 20;
            textScale = 1.12f;
        } else if (FOLD3.equals(m)) {
            rail = true;
            columns = 3;
            twoPane = true;
            maxW = 1200;
            pad = 24;
            textScale = 1.16f;
        } else if (FOLD2.equals(m)) {
            rail = true;
            columns = 2;
            twoPane = false;
            maxW = 780;
            pad = 20;
            textScale = 1.05f;
        } else if (LARGE_PHONE.equals(m)) {
            rail = false;
            columns = 1;
            twoPane = false;
            maxW = 560;
            pad = 16;
            textScale = 1.02f;
        } else {
            rail = false;
            columns = 1;
            twoPane = false;
            maxW = 0;
            pad = 16;
            textScale = 1f;
        }
    }

    /** 用户选的字号/密度档：0 紧凑、1 标准、2 宽松；按窗口算完再乘上去。 */
    public static float densityFactor(android.content.Context c) {
        int mode = c.getSharedPreferences("fgh_ui", android.content.Context.MODE_PRIVATE)
                .getInt("density", 1);
        if (mode == 0) return 0.94f;
        if (mode == 2) return 1.07f;
        return 1f;
    }

    public static void setDensity(android.content.Context c, int mode) {
        c.getSharedPreferences("fgh_ui", android.content.Context.MODE_PRIVATE).edit()
                .putInt("density", Math.max(0, Math.min(2, mode))).apply();
    }

    /** 横屏页边距档位：0 紧凑 8dp、1 标准 18dp、2 宽松 30dp。 */
    public static int landMarginIdx(android.content.Context c) {
        return c.getSharedPreferences("fgh_ui", android.content.Context.MODE_PRIVATE)
                .getInt("landPad", 1);
    }

    public static void setLandMarginIdx(android.content.Context c, int mode) {
        c.getSharedPreferences("fgh_ui", android.content.Context.MODE_PRIVATE).edit()
                .putInt("landPad", Math.max(0, Math.min(2, mode))).apply();
    }

    /** 横屏时正文左右各让出的宽度（px）。侧栏占了屏幕一侧，正文不能再贴着边缘。 */
    public static int landMarginPx(android.content.Context c) {
        int idx = landMarginIdx(c);
        float d = idx == 0 ? 8f : (idx == 2 ? 30f : 18f);
        return Ui.dp(c, d);
    }

    public static int density(android.content.Context c) {
        return c.getSharedPreferences("fgh_ui", android.content.Context.MODE_PRIVATE)
                .getInt("density", 1);
    }

    /** 侧边导航栏宽度（dp）。按窗口短边/长边动态算出，不再写死。 */
    public int railWidthDp() {
        return railWidthDp;
    }

    /** 以可用宽度为准（不依赖屏幕方向）：<600 普通手机，600–839 二折叠/中小平板，≥840 平板/三折叠。 */
    public static String auto(Context c) {
        return autoFor(c.getResources().getConfiguration().screenWidthDp);
    }

    /** 判定规则单独拆出，便于逐机型核对：普通手机一律判为 phone，不再落到「大屏手机」。 */
    public static String autoFor(int widthDp) {
        if (widthDp >= 840) return TABLET;
        if (widthDp >= 600) return FOLD2;
        return PHONE;
    }

    public static int labelRes(String mode) {
        if (TABLET.equals(mode)) return R.string.layout_tablet;
        if (FOLD2.equals(mode)) return R.string.layout_fold2;
        if (FOLD3.equals(mode)) return R.string.layout_fold3;
        if (LARGE_PHONE.equals(mode)) return R.string.layout_large_phone;
        if (AUTO.equals(mode)) return R.string.layout_auto;
        return R.string.layout_phone;
    }
}