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
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 新春风格（2027）：宣纸、松烟墨、朱砂、鎏金与青绿山水。
 *
 * <p>这套风格不依赖任何位图：纸纹、窗棂、宫灯、云纹、远山、印章全部由 Canvas
 * 路径绘制，任意屏幕密度、横竖屏、平板与折叠屏下都保持同一套比例。插件侧只需要
 * 调用 {@link #install(Activity)}，就会得到独立绘制背景、纹样蒙层、配色映射、
 * 入场动效和可切换的弹窗动效；不会改动插件原有排版。</p>
 */
public final class SpringStyle {

    public static final String SPRING = "spring";
    public static final String MOTION_SCROLL = "scroll";
    public static final String MOTION_LANTERN = "lantern";
    public static final String MOTION_CLOUD = "cloud";
    public static final String MOTION_INK = "ink";
    public static final String MOTION_BAMBOO = "bamboo";
    public static final String MOTION_FAN = "fan";
    public static final String MOTION_SEAL = "seal";
    public static final String MOTION_RIPPLE = "ripple";
    public static final String MOTION_SMOKE = "smoke";
    public static final String MOTION_STAR = "star";
    public static final String MOTION_PETAL = "petal";
    public static final String MOTION_GATE = "gate";

    /** 新春专属动效清单：设置页按这个顺序全部展开，不写死三项。 */
    /** 只保留实际调好的七套；旧偏好里的宫灯/云纹/墨晕/印章/星斗会自动回落到卷轴。 */
    public static final String[] MOTIONS = {
            MOTION_SCROLL, MOTION_BAMBOO, MOTION_FAN, MOTION_RIPPLE,
            MOTION_SMOKE, MOTION_PETAL, MOTION_GATE
    };

    public static boolean isMotion(String v) {
        for (String m : MOTIONS) if (m.equals(v)) return true;
        return false;
    }

    public static String motionLabel(Context c, String v) {
        if (MOTION_LANTERN.equals(v)) return L10n.tr(c, "宫灯", "宮燈", "Lantern");
        if (MOTION_CLOUD.equals(v)) return L10n.tr(c, "云纹", "雲紋", "Cloud");
        if (MOTION_INK.equals(v)) return L10n.tr(c, "墨晕", "墨暈", "Ink bloom");
        if (MOTION_BAMBOO.equals(v)) return L10n.tr(c, "竹简", "竹簡", "Bamboo slip");
        if (MOTION_FAN.equals(v)) return L10n.tr(c, "折扇", "折扇", "Folding fan");
        if (MOTION_SEAL.equals(v)) return L10n.tr(c, "印章", "印章", "Seal stamp");
        if (MOTION_RIPPLE.equals(v)) return L10n.tr(c, "水波", "水波", "Ripple");
        if (MOTION_SMOKE.equals(v)) return L10n.tr(c, "烟岚", "煙嵐", "Mist");
        if (MOTION_STAR.equals(v)) return L10n.tr(c, "星斗", "星斗", "Stars");
        if (MOTION_PETAL.equals(v)) return L10n.tr(c, "落英", "落英", "Petals");
        if (MOTION_GATE.equals(v)) return L10n.tr(c, "朱门", "朱門", "Red gate");
        return L10n.tr(c, "卷轴", "卷軸", "Scroll");
    }

    private static final String OWN = "fgh_spring";
    private static final String MAIN = "fgh_prefs";
    private static final String KEY_ON = "enabled";
    private static final String KEY_MOTION = "motion";
    private static final String TAG_BG = "fgh_spring_backdrop";
    private static final String TAG_PATTERN = "fgh_spring_pattern";
    private static final String TAG_SEAL = "fgh_spring_seal";
    private static final String TAG_HOME = "fgh_spring_home";

    private SpringStyle() {
    }

    private static boolean pageTurnRunning = false;

    public static void setPageTurnRunning(boolean running) {
        pageTurnRunning = running;
    }

    public static boolean isPageTurnRunning() {
        return pageTurnRunning;
    }

    public static boolean on(Context c) {
        if (c == null) return false;
        try {
            if ("spring".equals(c.getSharedPreferences(MAIN, Context.MODE_PRIVATE)
                    .getString("ui_style", "mint"))) return true;
            return c.getSharedPreferences(OWN, Context.MODE_PRIVATE)
                    .getBoolean(KEY_ON, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void setOn(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        if (c == null) return;
        c.getSharedPreferences(OWN, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ON, on).apply();
        /* 主软件的界面风格偏好也在 fgh_prefs.ui_style；插件写不到这里也无妨。 */
        try {
            SharedPreferences main = c.getSharedPreferences(MAIN, Context.MODE_PRIVATE);
            if ("spring".equals(main.getString("ui_style", "")) || on) {
                main.edit().putString("ui_style", on ? SPRING : "mint").apply();
            }
        } catch (Throwable ignored) {
        }
    }

    public static String motion(Context c) {
        String v = c == null ? "" : c.getSharedPreferences(OWN, Context.MODE_PRIVATE)
                .getString(KEY_MOTION, MOTION_SCROLL);
        if (isMotion(v)) return v;
        return MOTION_SCROLL;
    }

    public static void setMotion(Context c, String v) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.THEME);
        if (c == null) return;
        if (!isMotion(v)) v = MOTION_SCROLL;
        c.getSharedPreferences(OWN, Context.MODE_PRIVATE).edit()
                .putString(KEY_MOTION, v).apply();
    }

    public static boolean dark(Context c) {
        return c != null && (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int paper(Context c) {
        return dark(c) ? 0xFF111819 : 0xFFF7EFE2;
    }

    public static int paperTop(Context c) {
        return dark(c) ? 0xFF1A2426 : 0xFFFCF6EA;
    }

    public static int surface(Context c) {
        return dark(c) ? 0xFF1E282A : 0xFFFCF6EA;
    }

    public static int surfaceAlt(Context c) {
        return dark(c) ? 0xFF263233 : 0xFFF1E2CB;
    }

    public static int ink(Context c) {
        return dark(c) ? 0xFFF4EBDD : 0xFF2A211C;
    }

    public static int subInk(Context c) {
        return dark(c) ? 0xFFC8B9A6 : 0xFF6D5A4B;
    }

    public static int divider(Context c) {
        return dark(c) ? 0xFF3D4A4B : 0xFFD8C3A5;
    }

    public static int gold(Context c) {
        return dark(c) ? 0xFFD8B26A : 0xFFA97832;
    }

    public static int goldSoft(Context c) {
        return dark(c) ? 0x66D8B26A : 0x55A97832;
    }

    public static int jade(Context c) {
        return dark(c) ? 0xFF5D8C80 : 0xFF3E7064;
    }

    public static int accent(Context c) {
        return dark(c) ? 0xFFD6604F : 0xFFB23A2E;
    }

    public static int accentDeep(Context c) {
        return dark(c) ? 0xFF9E3E35 : 0xFF85291F;
    }

    public static int onAccent(Context c) {
        return 0xFFFFF8EC;
    }

    public static int chip(Context c) {
        return dark(c) ? 0xFF2C3738 : 0xFFF1DFC6;
    }

    public static int chipText(Context c) {
        return dark(c) ? 0xFFE8C89A : 0xFF7A2E24;
    }

    public static int scrim(Context c) {
        return dark(c) ? 0xCC050A0B : 0xB31A120E;
    }

    /** 新春风格下的整页底色：宣纸自上而下的微渐变。不是新春返回 false，调用方照旧用纯色。 */
    public static boolean paintPaper(Context c, android.view.View v) {
        if (!on(c) || v == null) return false;
        try {
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{paperTop(c), paper(c)});
            d.setCornerRadius(0f);
            v.setBackground(d);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 主软件页头用的浓色面板：朱砂压暗，不用薄荷绿。 */
    public static int heroPanel(Context c) {
        return dark(c) ? 0xFF232E2F : 0xFFE7D6BC;
    }

    /** 主软件导航底板：宣纸半透 + 金色细线。 */
    public static int navPanel(Context c) {
        return dark(c) ? 0xF21B2527 : 0xF7FBF4E7;
    }

    public static Typeface typeface(Context c, boolean bold) {
        Typeface serif = Typeface.create("serif", bold ? Typeface.BOLD : Typeface.NORMAL);
        return serif;
    }

    public static GradientDrawable panel(Context c, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{paperTop(c), surface(c)});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(c, radiusDp));
        d.setStroke(Math.max(1, dp(c, 0.8f)), goldSoft(c));
        return d;
    }

    public static GradientDrawable fill(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        if (Color.alpha(color) > 220 && radiusDp >= 3f) {
            d.setStroke(Math.max(1, dp(c, 0.65f)), goldSoft(c));
        }
        return d;
    }

    public static GradientDrawable selection(Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x33B23A2E, 0x1FB23A2E});
        d.setCornerRadius(dp(c, 14));
        d.setStroke(Math.max(1, dp(c, 0.9f)), 0x88A97832);
        return d;
    }

    public static int dp(Context c, float v) {
        return Math.max(1, Math.round(v * c.getResources().getDisplayMetrics().density));
    }

    /* ------------------------------------------------------------------ */
    /* 插件自动接入                                                       */
    /* ------------------------------------------------------------------ */

    /**
     * 插件唯一入口：不改布局，只给当前 Activity 套上新春皮肤、纹样与动效。
     * 若插件是 MainActivity，右上角会多一枚极小的“春”印章，点一下即可在新春 /
     * 原薄荷之间切换；切换写入独立偏好，重启后保持。
     */
    public static void install(final Activity a) {
        if (a == null) return;
        final FrameLayout content;
        try {
            content = a.findViewById(android.R.id.content);
        } catch (Throwable t) {
            return;
        }
        if (content == null) return;
        content.post(new Runnable() {
            @Override public void run() {
                try {
                    boolean isMain = "MainActivity".equals(a.getClass().getSimpleName());
                    if (on(a)) applyBackdrop(a, content);
                    if (isMain) installSeal(a, content);
                    if (on(a)) {
                        installMotion(a, content);
                        hasteRecolor(content, a);
                    }
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private static void applyBackdrop(Activity a, FrameLayout content) {
        if (content.findViewWithTag(TAG_BG) != null) return;
        Backdrop bg = new Backdrop(a);
        bg.setTag(TAG_BG);
        content.addView(bg, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Pattern pattern = new Pattern(a);
        pattern.setTag(TAG_PATTERN);
        pattern.setClickable(false);
        pattern.setFocusable(false);
        pattern.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(pattern, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.setBackgroundColor(0x00000000);
    }

    private static void installMotion(final Activity a, FrameLayout content) {
        if (content.findViewWithTag(TAG_HOME) != null) return;
        View home = null;
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View v = content.getChildAt(i);
            if (v.getTag() == null) { home = v; break; }
        }
        if (home == null) return;
        home.setTag(TAG_HOME);
        enterPage(home, a, 1f);
    }

    private static void installSeal(final Activity a, FrameLayout content) {
        if (content.findViewWithTag(TAG_SEAL) != null) return;
        final TextView seal = new TextView(a);
        seal.setTag(TAG_SEAL);
        seal.setText("春");
        seal.setTextSize(13);
        seal.setTypeface(typeface(a, true));
        seal.setGravity(Gravity.CENTER);
        seal.setTextColor(on(a) ? 0xFFFFF5E4 : 0xFF7A2E24);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(a, 8));
        bg.setColor(on(a) ? 0xD9B23A2E : 0xE6FCF6EA);
        bg.setStroke(Math.max(1, dp(a, 0.9f)), on(a) ? 0xFFD8B26A : 0x88A97832);
        seal.setBackground(bg);
        seal.setElevation(dp(a, 4));
        seal.setAlpha(0.9f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(a, 34), dp(a, 34));
        lp.gravity = Gravity.TOP | Gravity.RIGHT;
        lp.topMargin = statusTop(a) + dp(a, 6);
        lp.rightMargin = dp(a, 7);
        seal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !on(a);
                setOn(a, now);
                Toast.makeText(a, now ? "新春风格已开启" : "已切回原风格", Toast.LENGTH_SHORT).show();
                try { a.recreate(); } catch (Throwable ignored) {}
            }
        });
        content.addView(seal, lp);
    }

    private static int statusTop(Context c) {
        try {
            int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
            return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(c, 24);
        } catch (Throwable t) {
            return dp(c, 24);
        }
    }

    /** 颜色映射保留原透明度；这里只做基础语义色替换，不改变排版。 */
    public static int map(int color, Context c) {
        int a = Color.alpha(color);
        if (a == 0) return color;
        int rgb = color & 0xFFFFFF;
        if (rgb == 0x000000) return (a << 24) | (ink(c) & 0xFFFFFF);
        if (rgb == 0x0B1C16 || rgb == 0x102A32) return (a << 24) | (ink(c) & 0xFFFFFF);
        if (rgb == 0x050A0B || rgb == 0x1A120E) return (a << 24) | (scrim(c) & 0xFFFFFF);
        if (rgb == 0x0B0D0E || rgb == 0x0F1416) return (a << 24) | (paper(c) & 0xFFFFFF);
        if (rgb == 0x0B98C6 || rgb == 0x0E9FCF) return (a << 24) | (accent(c) & 0xFFFFFF);
        return color;
    }

    private static void hasteRecolor(FrameLayout content, Activity a) {
        recolorTree(content, a, true);
    }

    private static void recolorTree(View v, Context c, boolean deep) {
        if (v == null) return;
        Object tag = v.getTag();
        if (TAG_BG.equals(tag) || TAG_PATTERN.equals(tag) || TAG_SEAL.equals(tag)) return;
        try {
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                tv.setTextColor(map(tv.getCurrentTextColor(), c));
                if (tv.getTypeface() != null && tv.getTypeface().isBold()) {
                    tv.setTypeface(typeface(c, true));
                }
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) recolorTree(g.getChildAt(i), c, deep);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 弹窗入场：十二套各自独立的起手，不共用一套位移模板。 */
    public static void animateDialog(Dialog d) {
        if (d == null) return;
        final Context c = d.getContext();
        if (c == null || !on(c)) return;
        final View decor;
        try { decor = d.getWindow().getDecorView(); } catch (Throwable t) { return; }
        if (decor == null) return;
        recolorTree(decor, c, true);
        final String motion = motion(c);
        decor.setAlpha(0f);
        decor.post(new Runnable() {
            @Override public void run() {
                float w = decor.getWidth(), h = decor.getHeight();
                decor.setAlpha(1f);
                decor.setTranslationX(0f);
                decor.setTranslationY(0f);
                decor.setScaleX(1f);
                decor.setScaleY(1f);
                decor.setRotation(0f);
                decor.setPivotX(w / 2f);
                decor.setPivotY(h / 2f);

                long dur = 380;
                android.view.animation.Interpolator ip =
                        new android.view.animation.DecelerateInterpolator(1.6f);
                if (MOTION_SCROLL.equals(motion)) {
                    decor.setPivotY(0f); decor.setScaleY(0.12f); decor.setAlpha(0.25f);
                    dur = 420;
                } else if (MOTION_LANTERN.equals(motion)) {
                    decor.setAlpha(0.1f); decor.setTranslationY(-26 * density(c));
                    decor.setScaleX(0.94f); decor.setScaleY(0.94f);
                    ip = new android.view.animation.OvershootInterpolator(0.7f);
                    dur = 440;
                } else if (MOTION_CLOUD.equals(motion)) {
                    decor.setAlpha(0.15f); decor.setTranslationX(-22 * density(c));
                    dur = 400;
                } else if (MOTION_INK.equals(motion)) {
                    decor.setAlpha(0.2f); decor.setScaleX(0.9f); decor.setScaleY(0.9f);
                    decor.setRotation(1.4f);
                    dur = 480;
                } else if (MOTION_BAMBOO.equals(motion)) {
                    decor.setAlpha(0.1f); decor.setScaleX(0.84f); decor.setPivotX(w * 0.18f);
                    dur = 460;
                } else if (MOTION_FAN.equals(motion)) {
                    decor.setAlpha(0.2f); decor.setPivotX(0f); decor.setPivotY(h);
                    decor.setRotation(-6.5f);
                    dur = 440;
                } else if (MOTION_SEAL.equals(motion)) {
                    decor.setAlpha(0.15f); decor.setScaleX(1.24f); decor.setScaleY(1.24f);
                    ip = new android.view.animation.OvershootInterpolator(1.2f);
                    dur = 340;
                } else if (MOTION_RIPPLE.equals(motion)) {
                    decor.setAlpha(0.1f); decor.setScaleX(0.84f); decor.setScaleY(0.84f);
                    dur = 500;
                } else if (MOTION_SMOKE.equals(motion)) {
                    decor.setAlpha(0.05f); decor.setTranslationY(26 * density(c));
                    decor.setScaleX(0.97f); decor.setScaleY(0.97f);
                    dur = 520;
                } else if (MOTION_STAR.equals(motion)) {
                    decor.setAlpha(0f); decor.setScaleX(1.03f); decor.setScaleY(1.03f);
                    dur = 420;
                } else if (MOTION_PETAL.equals(motion)) {
                    decor.setAlpha(0.08f); decor.setTranslationY(-36 * density(c));
                    decor.setRotation(2.8f); decor.setPivotX(w * 0.7f);
                    dur = 520;
                } else if (MOTION_GATE.equals(motion)) {
                    decor.setAlpha(0.55f); decor.setScaleX(0.06f); decor.setPivotX(w / 2f);
                    dur = 480;
                }
                decor.animate().alpha(1f).translationX(0f).translationY(0f)
                        .scaleX(1f).scaleY(1f).rotation(0f)
                        .setDuration(dur).setInterpolator(ip).start();
            }
        });
    }

    private static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    /** 页面首次出现：也按十二套动效各自的起手，不共用一套上浮。 */
    public static void enterPage(View v, Context c, float factor) {
        if (v == null || !on(c) || pageTurnRunning) return;
        final String motion = motion(c);
        float d = density(c);
        v.setAlpha(0f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setRotation(0f);
        v.setPivotX(v.getWidth() > 0 ? v.getWidth() / 2f : 1f);
        v.setPivotY(v.getHeight() > 0 ? v.getHeight() / 2f : 1f);
        long dur = (long) (430 * Math.max(0.5f, factor));
        if (MOTION_SCROLL.equals(motion)) {
            v.setTranslationY(10 * d); v.setScaleY(0.94f); v.setPivotY(0f);
        } else if (MOTION_LANTERN.equals(motion)) {
            v.setTranslationY(-18 * d); v.setScaleX(0.95f); v.setScaleY(0.95f);
        } else if (MOTION_CLOUD.equals(motion)) {
            v.setTranslationX(-20 * d);
        } else if (MOTION_INK.equals(motion)) {
            v.setScaleX(0.93f); v.setScaleY(0.93f); v.setRotation(0.8f);
        } else if (MOTION_BAMBOO.equals(motion)) {
            v.setTranslationY(12 * d); v.setScaleY(0.92f); v.setPivotY(1f * (v.getHeight()));
        } else if (MOTION_FAN.equals(motion)) {
            v.setRotation(3.2f); v.setPivotX(0f); v.setPivotY(v.getHeight());
        } else if (MOTION_SEAL.equals(motion)) {
            v.setScaleX(1.12f); v.setScaleY(1.12f);
        } else if (MOTION_RIPPLE.equals(motion)) {
            v.setScaleX(0.9f); v.setScaleY(0.9f);
        } else if (MOTION_SMOKE.equals(motion)) {
            v.setTranslationY(16 * d);
        } else if (MOTION_STAR.equals(motion)) {
            v.setScaleX(1.015f); v.setScaleY(1.015f);
        } else if (MOTION_PETAL.equals(motion)) {
            v.setTranslationY(-22 * d); v.setRotation(-2f);
        } else if (MOTION_GATE.equals(motion)) {
            v.setScaleX(0.95f); v.setScaleY(0.95f);
        }
        v.animate().alpha(1f).translationX(0f).translationY(0f)
                .scaleX(1f).scaleY(1f).rotation(0f)
                .setDuration(dur)
                .setInterpolator(MOTION_SEAL.equals(motion)
                        ? new android.view.animation.OvershootInterpolator(1.1f)
                        : new android.view.animation.DecelerateInterpolator(1.6f))
                .start();
    }

    /** 宣纸底：纸纹、远山、云带、窗棂、宫灯、落英、朱印，全部 Canvas 绘制。 */
    public static final class Backdrop extends View {
        /* 云带、落英本来就走得很慢，24fps 和 10fps 肉眼分不出来；
           但这是整屏常驻重绘（软件层全屏画 100 多行），24fps 会让老机器一直占着主线程。
           所以统一压到 FRAME_MS=100（10fps），并且窗口不可见时立刻停摆。 */
        private static final int FRAME_MS = 100;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final boolean night;
        private float phase;
        private boolean running;
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!running) return;
                if (!isShown()) { start(false); return; }
                phase = (phase + 0.0032f) % 1f;
                invalidate();
                postDelayed(this, FRAME_MS);
            }
        };

        public Backdrop(Context c) {
            super(c);
            night = SpringStyle.dark(c);
            setTag(TAG_BG);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        /** 统一的开停入口：先清掉所有排队中的 tick，避免两处都 post 变成双倍帧率。 */
        private void start(boolean go) {
            running = go;
            removeCallbacks(tick);
            if (go && isShown()) postDelayed(tick, FRAME_MS);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            start(true);
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            start(visibility == View.VISIBLE);
        }

        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility);
            if (changed == this) start(visibility == View.VISIBLE);
        }

        @Override protected void onDetachedFromWindow() {
            start(false);
            super.onDetachedFromWindow();
        }

        /** 纸色渐变的缓存：只跟高度和明暗有关。 */
        private LinearGradient paperShader;
        private int paperH = -1;
        private boolean paperNight;

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            /* 整页竖着的那层纸色渐变只跟「高度 + 明暗」有关，缓存起来；
               以前每帧新建一个 LinearGradient，10fps 连着看就是每秒十个 native 对象。 */
            if (paperShader == null || paperH != h || paperNight != night) {
                paperShader = new LinearGradient(0, 0, 0, h,
                        night ? new int[]{0xFF0E1516, 0xFF131C1D, 0xFF0B1112}
                              : new int[]{0xFFFDF8ED, 0xFFF6ECD9, 0xFFEFE2CB},
                        null, Shader.TileMode.CLAMP);
                paperH = h;
                paperNight = night;
            }
            paint.setShader(paperShader);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);

            /* 纸纤维：短线不透明到 12%，斜向铺开。 */
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.7f * d));
            paint.setColor(night ? 0x33C8B9A6 : 0x2AA97832);
            long seed = 20270101L;
            for (int i = 0; i < 90; i++) {
                seed = seed * 1103515245L + 12345L;
                float x = (float) ((seed >>> 16) % 1000) / 1000f * w;
                seed = seed * 1103515245L + 12345L;
                float y = (float) ((seed >>> 16) % 1000) / 1000f * h;
                canvas.drawLine(x, y, x + (6 + (i % 9)) * d, y + (3 + (i % 5)) * d, paint);
            }

            /* 远山：三层淡墨，越远越淡。 */
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 3; i++) {
                path.reset();
                float base = h * (0.78f + i * 0.055f);
                path.moveTo(0, base);
                for (int k = 0; k <= 6; k++) {
                    float x = w * k / 6f;
                    float top = base - h * (0.06f + 0.035f * i)
                            - (k % 2 == 0 ? h * 0.02f : 0f)
                            - (float) Math.sin((phase + k * 0.17f + i) * Math.PI * 2) * h * 0.005f;
                    path.lineTo(x, top);
                }
                path.lineTo(w, h); path.lineTo(0, h); path.close();
                paint.setColor(night ? (0x22384A45 + i * 0x08000000)
                        : (0x223E5B45 + i * 0x08000000));
                canvas.drawPath(path, paint);
            }

            /* 云带：三条极淡的横向曲线缓慢横移。 */
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 1.1f * d));
            paint.setColor(night ? 0x33D8B26A : 0x2FA97832);
            for (int i = 0; i < 3; i++) {
                path.reset();
                float y = h * (0.16f + i * 0.09f);
                path.moveTo(-w * 0.1f, y);
                for (int k = 0; k < 4; k++) {
                    float x = -w * 0.1f + k * w * 0.3f + phase * w * 0.06f;
                    path.cubicTo(x + 24 * d, y - 12 * d, x + 56 * d, y + 12 * d, x + 90 * d, y);
                }
                canvas.drawPath(path, paint);
            }

            /* 右上窗棂：四格，只在角落出现。 */
            float gx = w - 16 * d, gy = 12 * d, gw = 74 * d, gh = 54 * d;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.9f * d));
            paint.setColor(night ? 0x44D8B26A : 0x3AA97832);
            canvas.drawRect(gx - gw, gy, gx, gy + gh, paint);
            for (int i = 1; i < 2; i++) {
                canvas.drawLine(gx - gw, gy + gh * i / 2f, gx, gy + gh * i / 2f, paint);
                canvas.drawLine(gx - gw + gw * i / 2f, gy, gx - gw + gw * i / 2f, gy + gh, paint);
            }

            /* 左上宫灯：挂绳、灯体、灯芯、流苏。 */
            float lx = 34 * d;
            float top = 10 * d;
            float lw = 30 * d;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 1f * d));
            paint.setColor(night ? 0x66D8B26A : 0x55A97832);
            canvas.drawLine(lx, 0, lx, top, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(night ? 0xCC8E3226 : 0xD9B23A2E);
            rect.set(lx - lw * 0.5f, top, lx + lw * 0.5f, top + lw * 0.82f);
            canvas.drawRoundRect(rect, 6 * d, 6 * d, paint);
            paint.setColor(night ? 0x55FFD98A : 0x55FFF1C4);
            canvas.drawCircle(lx, top + lw * 0.41f, lw * 0.27f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.8f * d));
            paint.setColor(night ? 0x88D8B26A : 0x77A97832);
            canvas.drawRoundRect(rect, 6 * d, 6 * d, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(night ? 0x99D8B26A : 0x88A97832);
            canvas.drawRect(lx - 1 * d, top + lw * 0.82f, lx + 1 * d, top + lw * 0.98f, paint);

            /* 落英：几片慢速飘落的小花瓣。 */
            paint.setColor(night ? 0x33D6604F : 0x2AD6604F);
            for (int i = 0; i < 8; i++) {
                float x = w * ((i * 0.13f + phase * 0.18f) % 1f);
                float y = h * ((i * 0.19f + phase * 0.45f) % 1f);
                canvas.save();
                canvas.rotate(20 + i * 33, x, y);
                rect.set(x - 3.5f * d, y - 8 * d, x + 3.5f * d, y + 8 * d);
                canvas.drawOval(rect, paint);
                canvas.restore();
            }

            /* 右下朱印。 */
            float s = 26 * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(night ? 0xCCB23A2E : 0xE6B23A2E);
            rect.set(w - 15 * d - s, h - 15 * d - s, w - 15 * d, h - 15 * d);
            canvas.drawRoundRect(rect, 5 * d, 5 * d, paint);
            paint.setColor(0xFFFFF5E4);
            paint.setTextSize(13 * d);
            paint.setTypeface(typeface(getContext(), true));
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("春", w - 15 * d - s * 0.5f, h - 15 * d - s * 0.34f, paint);
        }
    }

    public static final class TurnOverlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final String motion;
        private final float dir;
        private float progress;

        public TurnOverlay(Context c, String motion) { this(c, motion, 1f); }

        public TurnOverlay(Context c, String motion, float dir) {
            super(c);
            this.motion = motion;
            this.dir = dir;
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        public void setProgress(float p) {
            progress = Math.max(0f, Math.min(1f, p));
            invalidate();
        }

        private float hash(int i) {
            float v = (float) Math.sin(i * 12.9898f + 78.233f) * 43758.5453f;
            return v - (float) Math.floor(v);
        }

        /** 纸面纤维：短、细、疏密不均，避免出现均匀噪点那种电子味。 */
        private void grain(Canvas c, float l, float t, float r, float b, int color, int n, float d) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(0.7f * d);
            paint.setColor(color);
            for (int i = 0; i < n; i++) {
                float x = l + hash(i * 3 + 1) * (r - l);
                float y = t + hash(i * 5 + 2) * (b - t);
                float len = (3f + hash(i * 7 + 3) * 13f) * d;
                float slope = (hash(i * 11 + 4) - 0.5f) * 2.2f * d;
                c.drawLine(x, y, x + len, y + slope, paint);
            }
        }

        private void paperWash(Canvas c, float l, float t, float r, float b) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(l, t, r, b,
                    new int[]{0x00FFF8E8, 0x33FFF8E8, 0x00FFF8E8},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(l, t, r, b, paint);
            paint.setShader(null);
        }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            final float d = getResources().getDisplayMetrics().density;
            float fade = (float) Math.sin(Math.PI * progress);
            if (MOTION_BAMBOO.equals(motion) || MOTION_GATE.equals(motion)
                    || MOTION_LANTERN.equals(motion)) fade = 1f;
            if (fade <= 0.01f) return;
            paint.setShader(null);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);

            if (MOTION_SCROLL.equals(motion)) {
                /* 纸卷从上方压下来：轴杆有木纹与高光，纸沿有纤维，底下压一条阴影。 */
                float y = h * progress;
                paint.setShader(new LinearGradient(0, y, 0, y + 34 * d,
                        0x00000000, 0x66000000, Shader.TileMode.CLAMP));
                canvas.drawRect(0, y, w, y + 34 * d, paint);
                paint.setShader(null);
                paint.setColor(SpringStyle.paper(getContext()));
                canvas.drawRect(0, 0, w, y, paint);
                grain(canvas, 0, Math.max(0, y - 90 * d), w, y, 0x22A97832, 70, d);
                paint.setColor(0xFFFFFBEE);
                paint.setAlpha((int) (0.92f * fade * 255));
                canvas.drawRect(0, y - 2.5f * d, w, y + 1.5f * d, paint);
                paint.setAlpha(255);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(0, y - 8 * d, 0, y + 10 * d,
                        new int[]{0xFF6B4A2F, 0xFFE3C07A, 0xFF7D5736},
                        new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(0, y - 7 * d, w, y + 8 * d, 5 * d, 5 * d, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.8f * d);
                paint.setColor(0x66FFF8E8);
                for (int i = 0; i < 7; i++) {
                    float gy = y - 4 * d + i * 1.8f * d;
                    canvas.drawLine(0, gy, w, gy + (hash(i) - 0.5f) * d, paint);
                }
                paint.setColor(0x99D8B26A);
                canvas.drawLine(0, y - 2.2f * d, w, y - 2.2f * d, paint);
                paint.setColor(0xFF6B4A2F);
                canvas.drawCircle(6 * d, y + 0.5f * d, 5.4f * d, paint);
                canvas.drawCircle(w - 6 * d, y + 0.5f * d, 5.4f * d, paint);
            } else if (MOTION_LANTERN.equals(motion)) {
                /* 宫灯：两侧纸幕向后退开，中央灯体带暖光、竹骨、金口与随动流苏。 */
                float half = w * 0.5f * progress;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(SpringStyle.paper(getContext()));
                canvas.drawRect(0, 0, Math.max(0, w * 0.5f - half), h, paint);
                canvas.drawRect(Math.min(w, w * 0.5f + half), 0, w, h, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.0f * d);
                paint.setColor(0x88A97832);
                canvas.drawLine(w * 0.5f - half, 0, w * 0.5f - half, h, paint);
                canvas.drawLine(w * 0.5f + half, 0, w * 0.5f + half, h, paint);
                float lw = Math.min(w, h) * 0.20f, lh = lw * 1.18f;
                float lcx = w * 0.5f, lcy = h * 0.20f;
                paint.setShader(new RadialGradient(lcx, lcy, lw * 1.35f,
                        new int[]{0x55FFB45A, 0x22FF8A3C, 0x00FF8A3C},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawCircle(lcx, lcy, lw * 1.35f, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.8f * d);
                paint.setColor(0xFF8A4A22);
                canvas.drawLine(lcx, 0, lcx, lh * 0.15f, paint);
                rect.set(lcx - lw * 0.5f, lcy - lh * 0.5f, lcx + lw * 0.5f, lcy + lh * 0.5f);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                        new int[]{0xFF8E2C22, 0xFFD8693E, 0xFF8E2C22},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, lw * 0.42f, lw * 0.42f, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(0x66FFE6B0);
                for (int i = -3; i <= 3; i++) {
                    float bx = lcx + i * lw * 0.13f;
                    canvas.drawLine(bx, rect.top + lh * 0.10f, bx, rect.bottom - lh * 0.10f, paint);
                }
                paint.setStrokeWidth(2.2f * d);
                paint.setColor(0xFFD8B26A);
                canvas.drawLine(rect.left + 3 * d, rect.top + 2 * d,
                        rect.right - 3 * d, rect.top + 2 * d, paint);
                canvas.drawLine(rect.left + 3 * d, rect.bottom - 2 * d,
                        rect.right - 3 * d, rect.bottom - 2 * d, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFD8B26A);
                canvas.drawRoundRect(rect.left - 4 * d, rect.top - 3 * d,
                        rect.right + 4 * d, rect.top + 3 * d, 2 * d, 2 * d, paint);
                canvas.drawRoundRect(rect.left - 4 * d, rect.bottom - 3 * d,
                        rect.right + 4 * d, rect.bottom + 3 * d, 2 * d, 2 * d, paint);
                /* 流苏随进度摆动，而不是笔直垂着 */
                float sway = (float) Math.sin(progress * Math.PI * 3.2f) * lw * 0.08f;
                paint.setColor(0xFFB23A2E);
                for (int i = -3; i <= 3; i++) {
                    float tx = lcx + i * lw * 0.055f;
                    path.reset();
                    path.moveTo(tx, rect.bottom + 3 * d);
                    path.cubicTo(tx + sway * 0.8f, rect.bottom + lh * 0.28f,
                            tx + sway, rect.bottom + lh * 0.55f,
                            tx + sway * 1.4f, rect.bottom + lh * 0.78f);
                    paint.setStrokeWidth(1.4f * d);
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawPath(path, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFD8B26A);
                canvas.drawCircle(lcx + sway, rect.bottom + lh * 0.78f, 3.2f * d, paint);
                paperWash(canvas, 0, 0, w, h);
            } else if (MOTION_CLOUD.equals(motion)) {
                /* 云纹：三层云头从侧边漫进来，后面垫薄雾，前面带云丝。 */
                float x = w * (1f - progress);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(x, 0, w, 0,
                        0x00FFF8E8, 0x88FFF8E8, Shader.TileMode.CLAMP));
                canvas.drawRect(Math.max(0, x), 0, w, h, paint);
                paint.setShader(null);
                for (int layer = 0; layer < 3; layer++) {
                    float ox = x - layer * 24 * d;
                    paint.setColor(layer == 0 ? 0x66A97832 : layer == 1 ? 0x44D8B26A : 0x33B23A2E);
                    for (int i = 0; i < 5; i++) {
                        float cy = h * (0.14f + i * 0.19f) + (float) Math.sin(progress * 6 + i) * 8 * d;
                        float cr = (16 + 9 * (i % 3)) * d;
                        canvas.drawCircle(ox - cr * 0.4f, cy, cr * 0.82f, paint);
                        canvas.drawCircle(ox + cr * 0.5f, cy + cr * 0.2f, cr * 0.62f, paint);
                        canvas.drawCircle(ox - cr * 1.2f, cy + cr * 0.4f, cr * 0.45f, paint);
                    }
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.1f * d);
                paint.setColor(0x77FFF8E8);
                for (int i = 0; i < 9; i++) {
                    float y = h * (0.08f + i * 0.105f);
                    path.reset();
                    path.moveTo(x + 8 * d, y);
                    path.cubicTo(x - 12 * d, y - 9 * d, x - 30 * d, y + 9 * d, x - 46 * d, y + 24 * d);
                    canvas.drawPath(path, paint);
                }
            } else if (MOTION_INK.equals(motion)) {
                /* 墨晕：不规则墨团 + 外沿水环 + 飞白和墨丝，避免规整圆。 */
                float cx = w * 0.50f, cy = h * 0.52f;
                float R = Math.min(w, h) * (0.06f + 0.58f * progress);
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                for (int i = 0; i <= 48; i++) {
                    float a = (float) (Math.PI * 2 * i / 48f);
                    float rr = R * (0.74f + 0.26f * hash(i * 5 + 7));
                    float px = cx + (float) Math.cos(a) * rr * 1.06f;
                    float py = cy + (float) Math.sin(a) * rr * 0.86f;
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                path.close();
                paint.setShader(new RadialGradient(cx, cy, Math.max(1, R),
                        new int[]{0xAA101415, 0x66101415, 0x00101415},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawPath(path, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * d);
                paint.setColor(0x66A97832);
                path.reset();
                for (int i = 0; i <= 40; i++) {
                    float a = (float) (Math.PI * 2 * i / 40f);
                    float rr = R * 1.08f * (0.96f + 0.04f * (float) Math.sin(a * 5 + progress * 4));
                    float px = cx + (float) Math.cos(a) * rr * 1.1f;
                    float py = cy + (float) Math.sin(a) * rr * 0.9f;
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                path.close();
                canvas.drawPath(path, paint);
                paint.setStrokeWidth(1.0f * d);
                for (int i = 0; i < 22; i++) {
                    float a = (float) (Math.PI * 2 * hash(i * 9 + 2));
                    float r0 = R * (0.55f + 0.3f * hash(i * 11 + 5));
                    float r1 = r0 + (8 + 22 * hash(i * 13 + 6)) * d;
                    paint.setColor(i % 3 == 0 ? 0x55101415 : 0x33A97832);
                    canvas.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0 * 0.88f,
                            cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1 * 0.88f, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 26; i++) {
                    float a = (float) (Math.PI * 2 * hash(i * 17 + 3));
                    float rr = R * (0.9f + 0.28f * hash(i * 19 + 8));
                    paint.setColor(0x33101415);
                    canvas.drawCircle(cx + (float) Math.cos(a) * rr,
                            cy + (float) Math.sin(a) * rr * 0.9f,
                            (1.2f + 2.4f * hash(i * 23 + 9)) * d, paint);
                }
            } else if (MOTION_BAMBOO.equals(motion)) {
                int cols = 7;
                float cw = w / (float) cols;
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < cols; i++) {
                    float cp = Math.max(0f, Math.min(1f, progress * 2.4f - i * 0.12f));
                    float top = h * cp;
                    if (top >= h) continue;
                    paint.setColor(SpringStyle.paper(getContext()));
                    canvas.drawRect(i * cw, top, (i + 1) * cw + 1, h, paint);
                    paint.setColor(i % 2 == 0 ? 0x334E6B4A : 0x226B4A2F);
                    canvas.drawRect(i * cw + 2 * d, top, (i + 1) * cw - 2 * d, top + 3 * d, paint);
                    paint.setColor(0x88D8B26A);
                    canvas.drawRect(i * cw + 3 * d, top + 17 * d,
                            (i + 1) * cw - 3 * d, top + 20 * d, paint);
                    paint.setColor(0x44A97832);
                    canvas.drawRect(i * cw, top, i * cw + 1.4f * d, h, paint);
                }
            } else if (MOTION_FAN.equals(motion)) {
                /* 折扇：径向扇面 + 13 根粗细交替扇骨 + 骨节金点 + 包边。 */
                float cx = dir >= 0 ? 0f : w, cy = h * 1.03f;
                float R = h * 0.78f;
                float base = dir >= 0 ? 0f : (float) Math.PI;
                float sweep = (float) Math.PI * 0.82f * Math.min(1f, progress * 1.35f);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new RadialGradient(cx, cy, R,
                        new int[]{0x88FFF8E8, 0x66F1DFC0, 0x33B23A2E},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawArc(cx - R, cy - R, cx + R, cy + R,
                        (float) Math.toDegrees(dir >= 0 ? base : base - sweep),
                        (float) Math.toDegrees(sweep), true, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                for (int i = 0; i <= 12; i++) {
                    float ang = base + (dir >= 0 ? 1f : -1f) * sweep * i / 12f;
                    paint.setStrokeWidth((i % 2 == 0 ? 1.7f : 1.1f) * d);
                    paint.setColor(i % 3 == 0 ? 0xFF8A4A22 : 0xAA6B4A2F);
                    canvas.drawLine(cx, cy, cx + (float) Math.cos(ang) * R,
                            cy + (float) Math.sin(ang) * R, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0x99D8B26A);
                    float rx = cx + (float) Math.cos(ang) * R * 0.88f;
                    float ry = cy + (float) Math.sin(ang) * R * 0.88f;
                    canvas.drawCircle(rx, ry, 1.7f * d, paint);
                    paint.setStyle(Paint.Style.STROKE);
                }
                paint.setStrokeWidth(2.2f * d);
                paint.setColor(0xCCD8B26A);
                canvas.drawArc(cx - R, cy - R, cx + R, cy + R,
                        (float) Math.toDegrees(dir >= 0 ? base : base - sweep),
                        (float) Math.toDegrees(sweep), false, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF6B4A2F);
                canvas.drawCircle(cx, cy, 9 * d, paint);
                paint.setColor(0xFFD8B26A);
                canvas.drawCircle(cx, cy, 4.2f * d, paint);
            } else if (MOTION_SEAL.equals(motion)) {
                /* 印章：纸面压痕 + 三层错位印泥边 + 刻线“春”，没有白方块。 */
                float s = Math.min(w, h) * 0.24f * (0.2f + 0.95f * progress);
                float cx = w * 0.5f, cy = h * 0.45f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x22000000);
                canvas.drawRect(cx - s + 3 * d, cy - s + 4 * d, cx + s + 3 * d, cy + s + 4 * d, paint);
                for (int k = 2; k >= 0; k--) {
                    float off = k * 1.8f * d;
                    paint.setColor(k == 0 ? 0xFFB23A2E : (k == 1 ? 0x99A83227 : 0x55B23A2E));
                    canvas.drawRect(cx - s + off, cy - s + off, cx + s - off, cy + s - off, paint);
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.2f * d);
                paint.setColor(0xFF7E2419);
                canvas.drawRect(cx - s + 4 * d, cy - s + 4 * d,
                        cx + s - 4 * d, cy + s - 4 * d, paint);
                paint.setStrokeWidth(2.4f * d);
                paint.setColor(0xFFFFE3C8);
                float u = s * 0.62f;
                /* 横三、竖三、撇捺，组成一个带刀味的“春” */
                canvas.drawLine(cx - u * 0.62f, cy - u * 0.35f, cx + u * 0.62f, cy - u * 0.35f, paint);
                canvas.drawLine(cx - u * 0.50f, cy - u * 0.02f, cx + u * 0.50f, cy - u * 0.02f, paint);
                canvas.drawLine(cx - u * 0.62f, cy + u * 0.32f, cx + u * 0.62f, cy + u * 0.32f, paint);
                canvas.drawLine(cx, cy - u * 0.62f, cx, cy + u * 0.62f, paint);
                canvas.drawLine(cx - u * 0.34f, cy + u * 0.32f, cx - u * 0.05f, cy + u * 0.66f, paint);
                canvas.drawLine(cx + u * 0.34f, cy + u * 0.32f, cx + u * 0.05f, cy + u * 0.66f, paint);
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 42; i++) {
                    float a = (float) (Math.PI * 2 * hash(i * 7 + 4));
                    float rr = s * (0.4f + 0.62f * hash(i * 9 + 5));
                    paint.setColor(0x33FFF8E8);
                    canvas.drawCircle(cx + (float) Math.cos(a) * rr,
                            cy + (float) Math.sin(a) * rr * 0.9f,
                            (0.6f + 2.0f * hash(i * 11 + 6)) * d, paint);
                }
            } else if (MOTION_RIPPLE.equals(motion)) {
                /* 水波：椭圆水纹带正弦扰动 + 迎光高光 + 中心水光 + 水珠。 */
                float cx = w * 0.5f, cy = h * 0.52f;
                float maxR = Math.min(w, h);
                paint.setStyle(Paint.Style.STROKE);
                for (int i = 0; i < 8; i++) {
                    float baseR = maxR * (0.04f + i * 0.055f + progress * 0.34f);
                    paint.setStrokeWidth((0.9f + i * 0.20f) * d);
                    paint.setColor(i % 2 == 0 ? 0x55D8B26A : 0x33B23A2E);
                    path.reset();
                    for (int k = 0; k <= 60; k++) {
                        float a = (float) (Math.PI * 2 * k / 60f);
                        float rr = baseR * (1f + 0.035f * (float) Math.sin(a * 7 + i * 1.4f + progress * 5));
                        float px = cx + (float) Math.cos(a) * rr * 1.10f;
                        float py = cy + (float) Math.sin(a) * rr * 0.84f;
                        if (k == 0) path.moveTo(px, py); else path.lineTo(px, py);
                    }
                    canvas.drawPath(path, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new RadialGradient(cx, cy, maxR * 0.22f,
                        new int[]{0x66FFF8E8, 0x22D8B26A, 0x00D8B26A},
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, maxR * 0.22f, paint);
                paint.setShader(null);
                paint.setColor(0x88FFF8E8);
                canvas.drawArc(cx - maxR * 0.3f, cy - maxR * 0.24f,
                        cx + maxR * 0.3f, cy + maxR * 0.24f, 205, 70, false, paint);
                for (int i = 0; i < 9; i++) {
                    float a = (float) (Math.PI * 2 * hash(i * 5 + 1));
                    float rr = maxR * (0.16f + 0.30f * hash(i * 7 + 2));
                    paint.setColor(0x44FFF8E8);
                    canvas.drawCircle(cx + (float) Math.cos(a) * rr,
                            cy + (float) Math.sin(a) * rr * 0.8f,
                            (1.4f + 2.4f * hash(i * 9 + 3)) * d, paint);
                }
            } else if (MOTION_SMOKE.equals(motion)) {
                /* 烟岚：五层不同速度/宽度的烟带 + 细烟丝，像墨在水里散开。 */
                for (int layer = 0; layer < 5; layer++) {
                    float speed = 0.10f + layer * 0.055f;
                    float yy = h * (0.12f + layer * 0.17f);
                    int alpha = (int) ((0.10f + layer * 0.035f) * fade * 255);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setShader(new LinearGradient(0, yy - h * 0.09f, 0, yy + h * 0.09f,
                            new int[]{0x00C8B9A6, (alpha << 24) | 0x00C8B9A6, 0x00C8B9A6},
                            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                    path.reset();
                    path.moveTo(-w * 0.1f, yy);
                    for (int k = 0; k <= 6; k++) {
                        float x = -w * 0.1f + k * (w * 1.2f / 6f) + progress * w * speed;
                        float lift = (float) Math.sin(k * 1.7f + layer) * h * 0.025f;
                        path.cubicTo(x + 20 * d, yy - h * 0.08f + lift,
                                x + 60 * d, yy + h * 0.08f - lift, x + 90 * d, yy);
                    }
                    path.lineTo(-w * 0.1f, h);
                    path.close();
                    canvas.drawPath(path, paint);
                    paint.setShader(null);
                }
                paint.setStyle(Paint.Style.STROKE);
                for (int i = 0; i < 12; i++) {
                    float y = h * (0.12f + i * 0.065f);
                    paint.setStrokeWidth((0.7f + 0.45f * hash(i)) * d);
                    paint.setColor(i % 4 == 0 ? 0x33B23A2E : 0x33C8B9A6);
                    path.reset();
                    path.moveTo(-w * 0.1f + progress * w * 0.12f, y);
                    for (int k = 0; k < 5; k++) {
                        float x = -w * 0.1f + k * w * 0.24f + progress * w * 0.16f;
                        path.cubicTo(x + 14 * d, y - 14 * d, x + 52 * d, y + 14 * d, x + 86 * d, y);
                    }
                    canvas.drawPath(path, paint);
                }
            } else if (MOTION_STAR.equals(motion)) {
                /* 星斗：夜气渐变 + 北斗连线 + 带十字芒的星子。 */
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.4f, Math.max(w, h) * 0.75f,
                        new int[]{0xAA0C1A2A, 0x660C1A2A, 0x000C1A2A},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
                float[] sx = {0.18f, 0.30f, 0.42f, 0.52f, 0.65f, 0.74f, 0.86f};
                float[] sy = {0.26f, 0.22f, 0.28f, 0.40f, 0.44f, 0.35f, 0.30f};
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.9f * d);
                paint.setColor(0x55D8B26A);
                for (int i = 0; i < sx.length - 1; i++) {
                    canvas.drawLine(w * sx[i], h * sy[i], w * sx[i + 1], h * sy[i + 1], paint);
                }
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < sx.length; i++) {
                    float x = w * sx[i], y = h * sy[i];
                    float tw = 3.2f + 2.8f * (float) Math.abs(Math.sin(progress * 5 + i * 1.3));
                    paint.setColor(0x33FFE6A8);
                    canvas.drawCircle(x, y, tw * 2.6f, paint);
                    paint.setColor(0xEEFFF3CE);
                    canvas.drawCircle(x, y, tw, paint);
                    paint.setStrokeWidth(0.8f * d);
                    paint.setColor(0x99FFE6A8);
                    canvas.drawLine(x - tw * 2.2f, y, x + tw * 2.2f, y, paint);
                    canvas.drawLine(x, y - tw * 2.2f, x, y + tw * 2.2f, paint);
                }
                for (int i = 0; i < 34; i++) {
                    paint.setColor(0x55FFE6A8);
                    canvas.drawCircle(w * hash(i * 3 + 1), h * hash(i * 5 + 2),
                            (0.6f + 1.6f * hash(i * 7 + 3)) * d, paint);
                }
            } else if (MOTION_PETAL.equals(motion)) {
                /* 落英：每片花瓣带缺口、独立投影、不同大小与转速。 */
                for (int i = 0; i < 16; i++) {
                    float x = w * ((i * 0.13f + progress * (0.34f + 0.06f * (i % 3))) % 1f);
                    float y = h * ((i * 0.17f + progress * (0.62f + 0.05f * (i % 2))) % 1f);
                    float r = (4.5f + 3.5f * hash(i * 5 + 2)) * d;
                    float rot = 20 + i * 29 + progress * (55 + 25 * (i % 4));
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0x33000000);
                    canvas.save();
                    canvas.rotate(rot, x, y);
                    rect.set(x - r, y - r * 1.9f + 2 * d, x + r, y + r * 1.9f + 2 * d);
                    canvas.drawOval(rect, paint);
                    canvas.restore();
                    paint.setColor(i % 3 == 0 ? 0xCCB23A2E : (i % 3 == 1 ? 0xCCD6604F : 0x99E08A6A));
                    canvas.save();
                    canvas.rotate(rot, x, y);
                    path.reset();
                    path.moveTo(x, y - r * 1.9f);
                    path.cubicTo(x + r * 1.3f, y - r * 0.7f, x + r * 0.9f, y + r * 1.1f, x, y + r * 1.9f);
                    path.cubicTo(x - r * 0.9f, y + r * 1.1f, x - r * 1.3f, y - r * 0.7f, x, y - r * 1.9f);
                    path.close();
                    canvas.drawPath(path, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(0.7f * d);
                    paint.setColor(0x77FFF8E8);
                    canvas.drawLine(x, y - r * 1.5f, x, y + r * 1.2f, paint);
                    canvas.restore();
                }
            } else if (MOTION_GATE.equals(motion)) {
                /* 朱门：门缝透光、木纹、门钉投影、铺首衔环，门板有明暗。 */
                float open = Math.max(0f, Math.min(1f, progress * 1.18f));
                float angle = open * 88f;
                android.graphics.Camera cam = new android.graphics.Camera();
                android.graphics.Matrix mat = new android.graphics.Matrix();
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(0, 0, 0, h,
                        new int[]{0xFFFFE7B0, 0xFFE8A85A},
                        new float[]{0f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawRect(w * 0.49f, 0, w * 0.51f, h, paint);
                paint.setShader(null);
                for (int side = 0; side < 2; side++) {
                    float pivot = side == 0 ? 0f : w;
                    cam.save();
                    cam.rotateY(side == 0 ? angle : -angle);
                    cam.getMatrix(mat);
                    mat.preTranslate(-pivot, 0);
                    mat.postTranslate(pivot, 0);
                    canvas.save();
                    canvas.concat(mat);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setShader(new LinearGradient(side == 0 ? 0 : w * 0.5f, 0,
                            side == 0 ? w * 0.5f : w, 0,
                            new int[]{0xFF5E1B14, 0xFF8A3325, 0xFF6E241C},
                            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                    if (side == 0) canvas.drawRect(-2 * d, -2 * d, w * 0.5f, h + 2 * d, paint);
                    else canvas.drawRect(w * 0.5f, -2 * d, w + 2 * d, h + 2 * d, paint);
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(0.7f * d);
                    paint.setColor(0x33FFD79A);
                    for (int i = 0; i < 5; i++) {
                        float yy = h * (0.18f + i * 0.15f);
                        canvas.drawLine(side == 0 ? 4 * d : w * 0.5f + 4 * d, yy,
                                side == 0 ? w * 0.5f - 4 * d : w - 4 * d,
                                yy + (float) Math.sin(i * 2 + progress * 6) * 4 * d, paint);
                    }
                    for (int r = 0; r < 4; r++) {
                        for (int c = 0; c < 2; c++) {
                            float x = side == 0 ? w * 0.18f + c * w * 0.14f
                                    : w * 0.68f + c * w * 0.14f;
                            float y = h * 0.18f + r * h * 0.18f;
                            paint.setStyle(Paint.Style.FILL);
                            paint.setColor(0x55000000);
                            canvas.drawCircle(x + 1.4f * d, y + 1.8f * d, 5.4f * d, paint);
                            paint.setColor(0xFFB98B44);
                            canvas.drawCircle(x, y, 4.6f * d, paint);
                            paint.setColor(0x99FFE3A8);
                            canvas.drawCircle(x - 1.2f * d, y - 1.4f * d, 1.8f * d, paint);
                        }
                    }
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(2.6f * d);
                    paint.setColor(0xFFD8B26A);
                    if (side == 0) canvas.drawRect(7 * d, 7 * d, w * 0.5f - 5 * d, h - 7 * d, paint);
                    else canvas.drawRect(w * 0.5f + 5 * d, 7 * d, w - 7 * d, h - 7 * d, paint);
                    paint.setStyle(Paint.Style.FILL);
                    float hx = side == 0 ? w * 0.42f : w * 0.58f;
                    canvas.drawCircle(hx, h * 0.52f, 10 * d, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(2.2f * d);
                    canvas.drawCircle(hx, h * 0.52f, 15 * d, paint);
                    paint.setColor(0x553A1E16);
                    canvas.drawCircle(hx + 1 * d, h * 0.52f + 1.4f * d, 15 * d, paint);
                    canvas.restore();
                    cam.restore();
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xCC3A1E16);
                canvas.drawRect(w * 0.5f - 1 * d, 0, w * 0.5f + 1 * d, h, paint);
            }
        }
    }

    /** 透明纹样蒙层：只画边角，保证中间内容不受影响。 */
    public static final class Pattern extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final boolean night;

        Pattern(Context c) {
            super(c);
            night = SpringStyle.dark(c);
            setTag(TAG_PATTERN);
        }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.8f * d));
            paint.setColor(night ? 0x3DD8B26A : 0x33A97832);
            float inset = 9 * d;
            path.reset();
            path.moveTo(inset, h * 0.2f); path.lineTo(inset, inset + 22 * d);
            path.lineTo(inset + 28 * d, inset);
            path.lineTo(w * 0.34f, inset);
            path.moveTo(w - inset - 28 * d, h - inset);
            path.lineTo(w - inset, h - inset - 22 * d);
            path.lineTo(w - inset, h * 0.7f);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
