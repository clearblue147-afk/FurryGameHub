package com.clearblue.videoaudioextractor;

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
        if (MOTION_LANTERN.equals(v) || MOTION_CLOUD.equals(v)) return v;
        return MOTION_SCROLL;
    }

    public static void setMotion(Context c, String v) {
        if (c == null) return;
        if (!MOTION_LANTERN.equals(v) && !MOTION_CLOUD.equals(v)) v = MOTION_SCROLL;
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
        /* 让这一层透出后面的宣纸底景；卡片、输入框仍有自己的纸面。 */
        home.setBackgroundColor(0x00000000);
        String motion = motion(a);
        float fromX = motion.equals(MOTION_CLOUD) ? -dp(a, 18) : 0f;
        float fromY = motion.equals(MOTION_SCROLL) ? dp(a, 14)
                : motion.equals(MOTION_LANTERN) ? -dp(a, 26) : dp(a, 8);
        home.setAlpha(0f);
        home.setTranslationX(fromX);
        home.setTranslationY(fromY);
        if (motion.equals(MOTION_LANTERN)) home.setScaleX(0.96f);
        if (motion.equals(MOTION_LANTERN)) home.setScaleY(0.96f);
        home.animate().alpha(1f).translationX(0f).translationY(0f)
                .scaleX(1f).scaleY(1f)
                .setDuration(430)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                .start();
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

    /** 弹窗入场：三套完全不同，卷轴 / 宫灯 / 云纹。 */
    public static void animateDialog(Dialog d) {
        if (d == null) return;
        Context c = d.getContext();
        if (c == null || !on(c)) return;
        View decor;
        try { decor = d.getWindow().getDecorView(); } catch (Throwable t) { return; }
        if (decor == null) return;
        recolorTree(decor, c, true);
        final String motion = motion(c);
        decor.setAlpha(0f);
        decor.post(new Runnable() {
            @Override public void run() {
                float h = decor.getHeight();
                decor.setPivotX(decor.getWidth() / 2f);
                decor.setPivotY(MOTION_SCROLL.equals(motion) ? h : h / 2f);
                if (MOTION_SCROLL.equals(motion)) {
                    decor.setScaleY(0.12f);
                    decor.setTranslationY(0f);
                } else if (MOTION_LANTERN.equals(motion)) {
                    decor.setTranslationY(-dp(decor.getContext(), 74));
                    decor.setScaleX(0.9f);
                    decor.setScaleY(0.9f);
                    decor.setRotation(-1.4f);
                } else {
                    decor.setScaleX(0.9f);
                    decor.setScaleY(0.9f);
                    decor.setTranslationY(dp(decor.getContext(), 22));
                }
                android.view.animation.Interpolator ip = MOTION_LANTERN.equals(motion)
                        ? new android.view.animation.OvershootInterpolator(1.1f)
                        : new android.view.animation.DecelerateInterpolator(1.5f);
                decor.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0f)
                        .translationY(0f).setDuration(MOTION_SCROLL.equals(motion) ? 360 : 400)
                        .setInterpolator(ip).start();
            }
        });
    }

    private static void hasteRecolor(final FrameLayout content, final Activity a) {
        final int[] last = {0};
        content.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        long now = SystemClock.uptimeMillis();
                        if (now - last[0] < 260) return;
                        last[0] = (int) now;
                        if (on(a)) recolorTree(content, a, false);
                    }
                });
        content.post(new Runnable() {
            @Override public void run() { if (on(a)) recolorTree(content, a, false); }
        });
    }

    private static void recolorTree(View v, Context c, boolean dialog) {
        if (v == null) return;
        Object tag = v.getTag();
        if (TAG_BG.equals(tag) || TAG_PATTERN.equals(tag) || TAG_SEAL.equals(tag)) return;
        int mapped;
        Drawable bg = v.getBackground();
        if (bg instanceof ColorDrawable) {
            mapped = map(((ColorDrawable) bg).getColor(), c);
            if (mapped != ((ColorDrawable) bg).getColor()) {
                ((ColorDrawable) bg).setColor(mapped);
            }
        } else if (bg instanceof GradientDrawable) {
            try {
                ColorStateList cs = ((GradientDrawable) bg).getColor();
                if (cs != null) {
                    int old = cs.getDefaultColor();
                    mapped = map(old, c);
                    if (mapped != old) ((GradientDrawable) bg).setColor(mapped);
                }
            } catch (Throwable ignored) {}
        }
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            int old = tv.getCurrentTextColor();
            mapped = map(old, c);
            if (mapped != old) tv.setTextColor(mapped);
            if (tv.getTypeface() != null && tv.getTypeface().isBold() && SpringStyle.on(c)) {
                tv.setTypeface(typeface(c, true));
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) recolorTree(g.getChildAt(i), c, dialog);
        }
    }

    /** 把薄荷/玻璃里常见的色值映射到新春色；未知色原样保留，图片不受影响。 */
    public static int map(int color, Context c) {
        int a = Color.alpha(color);
        if (a == 0) return color;
        int rgb = color & 0x00FFFFFF;
        int mapped;
        switch (rgb) {
            case 0xF2FBF8: case 0xF0FAF6: case 0xE6F8F1:
                mapped = paper(c); break;
            case 0xFFFFFF:
                mapped = surface(c); break;
            case 0xE4F6F0: case 0xE3FBEF: case 0xEFE7D8:
                mapped = surfaceAlt(c); break;
            case 0x16B98C: case 0x57DFB8: case 0x0E8F6D: case 0x0D6E5C:
                mapped = accent(c); break;
            case 0x0B1A16: case 0x102A24: case 0x000000:
                mapped = ink(c); break;
            case 0x5A6B66: case 0x5D716A: case 0x6B7C77:
                mapped = subInk(c); break;
            case 0xD3EAE3: case 0xD2EAE2: case 0xE2F3ED:
                mapped = divider(c); break;
            case 0x0F5F4A: case 0x7A2E24:
                mapped = chipText(c); break;
            case 0x0F1614: case 0x080C12:
                mapped = paper(c); break;
            case 0x18211E: case 0x1F2B27:
                mapped = surface(c); break;
            case 0x05100D: case 0x0A241E:
                mapped = scrim(c); break;
            default:
                mapped = color;
        }
        if (mapped != color) return (a << 24) | (mapped & 0x00FFFFFF);
        /* 对未列入表的薄荷绿做色相判断，避免插件自己 blend 出来的绿色漏掉。 */
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        if (hsv[0] >= 135f && hsv[0] <= 178f && hsv[1] >= 0.16f) {
            float lum = (float) (0.2126 * Color.red(color) + 0.7152 * Color.green(color)
                    + 0.0722 * Color.blue(color)) / 255f;
            if (lum > 0.76f) mapped = surfaceAlt(c);
            else if (lum > 0.47f) mapped = jade(c);
            else mapped = accentDeep(c);
            return (a << 24) | (mapped & 0x00FFFFFF);
        }
        return color;
    }

    /* ------------------------------------------------------------------ */
    /* 主软件用的页面转场                                                 */
    /* ------------------------------------------------------------------ */

    public static void enterPage(View page, Context c, float factor) {
        if (page == null || !on(c)) return;
        String motion = motion(c);
        page.setAlpha(0f);
        if (MOTION_SCROLL.equals(motion)) {
            page.setTranslationY(dp(c, 16));
            page.setScaleX(0.97f);
            page.setScaleY(0.97f);
        } else if (MOTION_LANTERN.equals(motion)) {
            page.setTranslationY(-dp(c, 18));
            page.setScaleX(0.96f);
            page.setScaleY(0.96f);
        } else {
            page.setTranslationX(-dp(c, 16));
            page.setAlpha(0f);
        }
        page.animate().alpha(1f).translationX(0f).translationY(0f)
                .scaleX(1f).scaleY(1f)
                .setDuration((long) (360 * Math.max(0.5f, factor)))
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f))
                .start();
    }

    /* ------------------------------------------------------------------ */
    /* 背景：宣纸、远山、窗棂、宫灯、云纹、印章                           */
    /* ------------------------------------------------------------------ */

    public static final class Backdrop extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final boolean night;
        private float phase;
        private boolean running;
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!running) return;
                phase += 0.0018f;
                if (phase > 1f) phase -= 1f;
                invalidate();
                postDelayed(this, 42);
            }
        };

        Backdrop(Context c) {
            super(c);
            night = SpringStyle.dark(c);
            setTag(TAG_BG);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            running = true;
            postDelayed(tick, 42);
        }

        @Override protected void onDetachedFromWindow() {
            running = false;
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            int top = night ? 0xFF111819 : 0xFFFCF6EA;
            int root = night ? 0xFF0D1415 : 0xFFF4E8D4;
            paint.setShader(new LinearGradient(0, 0, 0, h, top, root, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);

            drawFibers(canvas, w, h, d);
            drawMountains(canvas, w, h, d);
            drawClouds(canvas, w, h, d);
            drawLattice(canvas, w, h, d);
            drawLantern(canvas, w, h, d);
            drawSeal(canvas, w, h, d);
            drawBlossoms(canvas, w, h, d);
        }

        private void drawFibers(Canvas c, int w, int h, float d) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(0.7f * d);
            paint.setColor(night ? 0x14D8B26A : 0x0E8C6A42);
            long seed = 20270101L;
            for (int i = 0; i < 120; i++) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                float x = (float) ((seed >>> 20) % 100000) / 100000f * w;
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                float y = (float) ((seed >>> 20) % 100000) / 100000f * h;
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                float len = (18 + (float) ((seed >>> 20) % 70)) * d;
                c.drawLine(x, y, x + 0.6f * d, y + len, paint);
            }
            paint.setStrokeWidth(0.55f * d);
            paint.setColor(night ? 0x10FFFFFF : 0x0BFFFFFF);
            for (int i = 0; i < 34; i++) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                float x = (float) ((seed >>> 20) % 100000) / 100000f * w;
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                float y = (float) ((seed >>> 20) % 100000) / 100000f * h;
                float len = (22 + (float) ((seed >>> 20) % 90)) * d;
                c.drawLine(x, y, x + len, y + 0.4f * d, paint);
            }
        }

        private void drawMountains(Canvas c, int w, int h, float d) {
            float base = h * 0.80f;
            path.reset();
            path.moveTo(-w * 0.08f, h);
            path.lineTo(-w * 0.08f, base);
            path.lineTo(w * 0.06f, base - 36 * d);
            path.lineTo(w * 0.17f, base - 18 * d);
            path.lineTo(w * 0.28f, base - 68 * d);
            path.lineTo(w * 0.40f, base - 24 * d);
            path.lineTo(w * 0.53f, base - 92 * d);
            path.lineTo(w * 0.67f, base - 34 * d);
            path.lineTo(w * 0.81f, base - 58 * d);
            path.lineTo(w * 0.94f, base - 20 * d);
            path.lineTo(w * 1.08f, base - 40 * d);
            path.lineTo(w * 1.08f, h);
            path.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, base - 90 * d, 0, h,
                    0x2E3E7064, 0x063E7064, Shader.TileMode.CLAMP));
            c.drawPath(path, paint);
            paint.setShader(null);

            path.reset();
            path.moveTo(-w * 0.05f, h);
            path.lineTo(-w * 0.05f, base + 26 * d);
            path.lineTo(w * 0.13f, base - 8 * d);
            path.lineTo(w * 0.24f, base + 18 * d);
            path.lineTo(w * 0.37f, base - 34 * d);
            path.lineTo(w * 0.49f, base + 4 * d);
            path.lineTo(w * 0.62f, base - 28 * d);
            path.lineTo(w * 0.76f, base + 20 * d);
            path.lineTo(w * 0.89f, base - 8 * d);
            path.lineTo(w * 1.04f, base + 16 * d);
            path.lineTo(w * 1.04f, h);
            path.close();
            paint.setColor(0x1836312B);
            c.drawPath(path, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.8f * d));
            paint.setColor(night ? 0x55D8B26A : 0x55A97832);
            path.reset();
            path.moveTo(-w * 0.08f, base);
            path.lineTo(w * 0.06f, base - 36 * d);
            path.lineTo(w * 0.17f, base - 18 * d);
            path.lineTo(w * 0.28f, base - 68 * d);
            path.lineTo(w * 0.40f, base - 24 * d);
            path.lineTo(w * 0.53f, base - 92 * d);
            path.lineTo(w * 0.67f, base - 34 * d);
            path.lineTo(w * 0.81f, base - 58 * d);
            path.lineTo(w * 0.94f, base - 20 * d);
            path.lineTo(w * 1.08f, base - 40 * d);
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawClouds(Canvas c, int w, int h, float d) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 1.1f * d));
            paint.setColor(night ? 0x33D8B26A : 0x2EA97832);
            float y = h * 0.895f;
            for (int row = 0; row < 3; row++) {
                path.reset();
                float off = ((phase + row * 0.18f) % 1f) * w;
                path.moveTo(-w * 0.2f + off * 0.25f, y + row * 12 * d);
                for (int i = 0; i < 5; i++) {
                    float x = -w * 0.1f + i * w * 0.27f + off * 0.12f;
                    path.cubicTo(x + 18 * d, y - 14 * d + row * 12 * d,
                            x + 40 * d, y - 14 * d + row * 12 * d,
                            x + 62 * d, y + row * 12 * d);
                }
                path.lineTo(w * 1.25f, y + row * 12 * d);
                c.drawPath(path, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawLattice(Canvas c, int w, int h, float d) {
            float size = Math.min(w * 0.26f, 132 * d);
            float left = w - size - 10 * d;
            float top = 34 * d;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 1.0f * d));
            paint.setColor(night ? 0x44D8B26A : 0x38A97832);
            rect.set(left, top, left + size, top + size);
            c.drawRoundRect(rect, 4 * d, 4 * d, paint);
            paint.setStrokeWidth(0.7f * d);
            paint.setColor(night ? 0x2BD8B26A : 0x26A97832);
            for (int i = 1; i < 4; i++) {
                float x = left + size * i / 4f;
                float y = top + size * i / 4f;
                c.drawLine(x, top, x, top + size, paint);
                c.drawLine(left, y, left + size, y, paint);
            }
            /* 回纹：在四个角上绕一小段，不是普通网格。 */
            paint.setStrokeWidth(Math.max(1, 1.2f * d));
            paint.setColor(night ? 0x66D8B26A : 0x5CA97832);
            path.reset();
            float k = 8 * d;
            path.moveTo(left, top + k); path.lineTo(left + k, top + k);
            path.lineTo(left + k, top); path.moveTo(left + size, top + k);
            path.lineTo(left + size - k, top + k); path.lineTo(left + size - k, top);
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawLantern(Canvas c, int w, int h, float d) {
            float sway = (float) Math.sin(phase * Math.PI * 2f) * 1.2f * d;
            float cx = w * 0.115f + sway;
            float top = 42 * d;
            float bodyTop = top + 26 * d;
            float bodyBottom = bodyTop + 42 * d;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.9f * d));
            paint.setColor(night ? 0x77D8B26A : 0x66A97832);
            c.drawLine(cx, top, cx, bodyTop, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(night ? 0xCCB23A2E : 0xB3B23A2E);
            rect.set(cx - 19 * d, bodyTop, cx + 19 * d, bodyBottom);
            c.drawRoundRect(rect, 15 * d, 15 * d, paint);
            paint.setColor(night ? 0x33F1C27D : 0x22F1C27D);
            c.drawCircle(cx, (bodyTop + bodyBottom) / 2f, 26 * d, paint);
            paint.setColor(night ? 0xFFD8B26A : 0xFF8F5C22);
            c.drawRect(cx - 21 * d, bodyTop - 4 * d, cx + 21 * d, bodyTop, paint);
            c.drawRect(cx - 21 * d, bodyBottom, cx + 21 * d, bodyBottom + 4 * d, paint);
            paint.setStrokeWidth(Math.max(1, 0.8f * d));
            paint.setStyle(Paint.Style.STROKE);
            for (int i = -2; i <= 2; i++) {
                c.drawLine(cx + i * 4 * d, bodyBottom + 4 * d,
                        cx + i * 4 * d + sway * 0.3f, bodyBottom + 26 * d, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawSeal(Canvas c, int w, int h, float d) {
            float size = 34 * d;
            float left = w - size - 14 * d;
            float top = h - size - 18 * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(night ? 0x99B23A2E : 0x88B23A2E);
            rect.set(left, top, left + size, top + size);
            c.drawRoundRect(rect, 5 * d, 5 * d, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, 0.8f * d));
            paint.setColor(night ? 0xAAE8C89A : 0x99FFF3DD);
            rect.inset(4 * d, 4 * d);
            c.drawRoundRect(rect, 3 * d, 3 * d, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("serif", Typeface.BOLD));
            paint.setTextSize(12 * d);
            paint.setColor(night ? 0xDDEFE2CF : 0xCCFFF7E8);
            c.drawText("丁", left + size / 2f, top + size * 0.45f, paint);
            c.drawText("未", left + size / 2f, top + size * 0.82f, paint);
        }

        private void drawBlossoms(Canvas c, int w, int h, float d) {
            paint.setStyle(Paint.Style.FILL);
            long seed = 2027L;
            for (int i = 0; i < 9; i++) {
                seed = seed * 1103515245L + 12345L;
                float x = (float) ((seed >>> 16) % 1000) / 1000f * w;
                seed = seed * 1103515245L + 12345L;
                float y = (float) ((seed >>> 16) % 1000) / 1000f * h * 0.65f + h * 0.1f;
                float r = (3.2f + (i % 3) * 1.4f) * d;
                int alpha = night ? 0x28D8B26A : 0x20B23A2E;
                paint.setColor((alpha << 24) | (night ? 0xD8B26A : 0xB23A2E));
                for (int p = 0; p < 5; p++) {
                    float ang = p * 72f + i * 23f;
                    float px = x + (float) Math.cos(Math.toRadians(ang)) * r * 0.7f;
                    float py = y + (float) Math.sin(Math.toRadians(ang)) * r * 0.7f;
                    c.drawCircle(px, py, r, paint);
                }
                paint.setColor(night ? 0x44F1C27D : 0x38A97832);
                c.drawCircle(x, y, r * 0.45f, paint);
            }
        }
    }

    /** 翻页遮挡层：卷轴金轴 / 宫灯暖光 / 云纹流带，让三套转场不只是位移不同。 */
    public static final class TurnOverlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final String motion;
        private float progress;

        public TurnOverlay(Context c, String motion) {
            super(c);
            this.motion = motion;
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        public void setProgress(float p) {
            progress = Math.max(0f, Math.min(1f, p));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            float fade = (float) Math.sin(Math.PI * progress);
            if (fade <= 0.01f) return;
            if (MOTION_SCROLL.equals(motion)) {
                float x = w * (0.76f - 0.20f * progress);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x22F1C27D);
                paint.setShader(new LinearGradient(x - 42 * d, 0, x + 18 * d, 0,
                        0x00F1C27D, 0x66F1C27D, Shader.TileMode.CLAMP));
                canvas.drawRect(x - 42 * d, 0, x + 18 * d, h, paint);
                paint.setShader(null);
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha((int) (0.75f * fade * 255));
                canvas.drawRect(x - 3 * d, 0, x + 3 * d, h, paint);
                paint.setColor(0xFFA97832);
                paint.setAlpha((int) (0.85f * fade * 255));
                canvas.drawRect(x - 1.2f * d, 0, x + 1.2f * d, h, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.8f * d);
                paint.setColor(0x55A97832);
                canvas.drawRect(0, 6 * d, w, h - 6 * d, paint);
            } else if (MOTION_LANTERN.equals(motion)) {
                float cx = w * 0.5f, cy = h * (0.18f + 0.44f * progress);
                paint.setShader(new RadialGradient(cx, cy, Math.min(w, h) * 0.48f,
                        new int[]{0x55FFD98A, 0x22FFB45C, 0x00FFB45C},
                        new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, Math.min(w, h) * 0.52f, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f * d);
                paint.setColor(0x66D8B26A);
                float r = Math.min(w, h) * (0.11f + 0.05f * progress);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x66B23A2E);
                canvas.drawCircle(cx, cy, r * 0.65f, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.4f * d);
                paint.setColor(0x55D8B26A);
                for (int i = 0; i < 4; i++) {
                    path.reset();
                    float off = (progress * 1.4f + i * 0.22f) % 1f;
                    float y = h * (0.18f + i * 0.22f);
                    path.moveTo(-w * 0.2f + off * w, y);
                    for (int k = 0; k < 4; k++) {
                        float x = -w * 0.1f + off * w + k * w * 0.26f;
                        path.cubicTo(x + 20 * d, y - 16 * d, x + 44 * d, y - 16 * d,
                                x + 68 * d, y);
                    }
                    canvas.drawPath(path, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x18B23A2E);
                canvas.drawRect(0, 0, w, h, paint);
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
