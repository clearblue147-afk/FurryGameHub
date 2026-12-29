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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.Interpolator;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/**
 * 玻璃卡片的触摸层：
 *
 * 1. 柔和径向光斑不是瞬间出现，而是从触点像小灯一样亮起、由小散开；
 *    手指滑动时灯芯跟随；松手 / 移出卡片后用 320ms 扩开并淡出。
 * 2. 卡片本身做最多 4° 的 3D 倾斜（与背景同一上限），并朝手指方向
 *    轻移 2.4dp；手指移出、抬起或取消时弹回。
 * 3. 不消费触摸事件，点击 / 列表点击 / 滚动仍然交给原来的控件。
 *
 * 多层玻璃嵌套（面板里还有快捷卡）时，只让手指下最深的那一层响应，
 * 避免父子同时倾斜、光斑叠两团。
 */
public final class GlassTouch {
    private static final int TAG_ID = R.id.tag_glass_touch;
    private static final float MAX_TILT = 4f;

    private GlassTouch() {}

    public static void install(final View v) {
        if (!GlassStyle.on(v.getContext())) return;
        if (v.getTag(TAG_ID) != null) return;
        /* 输入框、开关、滑杆、网页和滚动容器需要自己拿完整手势，不能被玻璃触摸层截走。
           尤其 WebView：一旦在这里消费 DOWN，里面的网页就无法滚动、点按和输入。 */
        if (v instanceof EditText || v instanceof Switch || v instanceof CheckBox
                || v instanceof SeekBar || v instanceof android.webkit.WebView
                || v instanceof android.widget.ScrollView
                || v instanceof android.widget.HorizontalScrollView
                || v instanceof android.widget.AbsListView) return;
        /* ListView / GridView 的条目如果本身不可点，点击归 AdapterView；
           这里不能消费 DOWN，否则列表的 onItemClick 收不到。 */
        if (!v.isClickable() && v.getParent() instanceof AdapterView) return;
        v.setTag(TAG_ID, Boolean.TRUE);
        if (v.getBackground() instanceof GradientDrawable
                || v.getBackground() instanceof GlassOpticsDrawable) {
            v.setClipToOutline(true);
        }

        final GlassHighlight highlight = new GlassHighlight(v.getContext());
        if (v.getBackground() instanceof GlassOpticsDrawable) {
            highlight.setCorner(((GlassOpticsDrawable) v.getBackground()).radiusPx());
        }
        if (Build.VERSION.SDK_INT >= 18) {
            v.getOverlay().add(highlight);
        }
        v.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View view, int l, int t, int r, int b,
                                                 int ol, int ot, int or, int ob) {
                int w = Math.max(0, r - l), h = Math.max(0, b - t);
                highlight.setBounds(0, 0, w, h);
                highlight.setCardSize(w, h);
                prepare(view);
            }
        });
        v.post(new Runnable() {
            @Override public void run() {
                int w = Math.max(0, v.getWidth()), h = Math.max(0, v.getHeight());
                highlight.setBounds(0, 0, w, h);
                highlight.setCardSize(w, h);
                prepare(v);
            }
        });

        final boolean[] pressed = new boolean[1];
        v.setOnTouchListener(new View.OnTouchListener() {
            private boolean down;
            private boolean inside;
            private boolean moved;
            private float downX, downY;
            private final int slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();

            @Override public boolean onTouch(View view, MotionEvent e) {
                float factor = LocaleHelper.animFactor(view.getContext());
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (deepest(view, e.getRawX(), e.getRawY()) != view) return false;
                        /* 卡片里真正可点的子控件（箭头/按钮/开关）自己处理，避免整张卡抢走。 */
                        if (clickableChildAt(view, e.getX(), e.getY()) != null) return false;
                        down = true;
                        pressed[0] = true;
                        inside = true;
                        moved = false;
                        downX = e.getX();
                        downY = e.getY();
                        prepare(view);
                        highlight.show(e.getX(), e.getY());
                        pressDownTilt(view, e.getX(), e.getY(), factor);
                        /* 必须消费 DOWN，否则不可点的玻璃面板只收到 DOWN，
                           后面的 MOVE / UP / CANCEL 全被父容器接走，光圈就留在原地不灭。 */
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!down) return false;
                        if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) {
                            moved = true;
                        }
                        boolean now = e.getX() >= 0 && e.getY() >= 0
                                && e.getX() <= view.getWidth() && e.getY() <= view.getHeight();
                        if (now != inside) {
                            inside = now;
                            if (inside) {
                                highlight.show(e.getX(), e.getY());
                                followTilt(view, e.getX(), e.getY());
                            } else {
                                highlight.hide();
                                release(view, factor);
                            }
                        } else if (inside) {
                            highlight.follow(e.getX(), e.getY());
                            followTilt(view, e.getX(), e.getY());
                        }
                        return true;
                            case MotionEvent.ACTION_UP:
                        if (down) {
                            boolean click = inside && !moved && view.isClickable();
                            down = false;
                            pressed[0] = false;
                            inside = false;
                            moved = false;
                            highlight.hide();
                            release(view, factor);
                            /* 因为 DOWN 被我们消费，View 自己的 onTouchEvent 不会再触发点击；
                               未滑动、仍在卡片内时手动补一次 performClick。 */
                            if (click) view.performClick();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (down) {
                            down = false;
                            pressed[0] = false;
                            inside = false;
                            moved = false;
                            highlight.hide();
                            release(view, factor);
                        }
                        return true;
                    default:
                        return down;
                }
            }
        });
        /* 滚动容器一旦开始滚动，按住的卡片必须立刻收束倾斜/透明度；
           否则页面滚走时卡片还留在 0.955 缩放和 2.4dp 位移，里面的按钮看起来像被拖歪了。 */
        v.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            @Override public void onScrollChanged() {
                if (!pressed[0]) return;
                pressed[0] = false;
                highlight.hide();
                release(v, LocaleHelper.animFactor(v.getContext()));
            }
        });
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { highlight.hideNow(); }
        });
    }

    /** 把某个控件从玻璃按压层彻底摘掉：交给外层滚动容器拿手势。 */
    public static void detach(View v) {
        if (v == null || v.getTag(TAG_ID) == null) return;
        v.setOnTouchListener(null);
        v.setTag(TAG_ID, null);
        v.animate().cancel();
        v.setRotationX(0f);
        v.setRotationY(0f);
        v.setRotation(0f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.getOverlay().clear();
    }

    /** 页面建好后遍历一遍，把静态可点玻璃卡片一次挂上。 */
    public static void installTree(View root) {
        if (!GlassStyle.on(root.getContext())) return;
        install(root);
        if (!(root instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) root;
        for (int i = 0; i < g.getChildCount(); i++) installTree(g.getChildAt(i));
    }

    /** 只有可点击的玻璃卡片才需要；避免整页面板也跟着动。 */
    public static void installClickableTree(View root) {
        if (!GlassStyle.on(root.getContext())) return;
        if (root.getTag(R.id.tag_glass_skip_touch) != null) return;
        if (root.isClickable()) install(root);
        if (!(root instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) root;
        for (int i = 0; i < g.getChildCount(); i++) installClickableTree(g.getChildAt(i));
    }

    /**
     * 任何带光学玻璃背景的卡片都挂上触摸层，即使它本身不可点击（例如首页说明卡）。
     * 嵌套时由 deepest() 决定真正响应的一层，父面板不会跟着倾斜。
     */
    public static void installSurfaces(View root) {
        if (!GlassStyle.on(root.getContext())) return;
        if (root.getTag(R.id.tag_glass_skip_touch) != null) return;
        if (root.getBackground() instanceof GlassOpticsDrawable) {
            /* 小徽标/纯文字标签只是玻璃底，不该拦截整张卡的点击；
               可点的按钮/筛选片仍会通过 installClickableTree 或 Ui.glassPress 挂上。 */
            if (!(root instanceof TextView) || root.isClickable()) install(root);
        }
        if (!(root instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) root;
        for (int i = 0; i < g.getChildCount(); i++) installSurfaces(g.getChildAt(i));
    }

    private static void prepare(View v) {
        if (v == null) return;
        int w = Math.max(1, v.getWidth()), h = Math.max(1, v.getHeight());
        v.setPivotX(w * 0.5f);
        v.setPivotY(h * 0.5f);
        if (Build.VERSION.SDK_INT >= 12) {
            v.setCameraDistance(v.getResources().getDisplayMetrics().density * 2400f);
        }
    }

    /** 按下是“缩小 + 压暗 + 朝手指倾斜 + 轻移”；抬起用同一个属性动画收回，不打架。 */
    private static void pressDownTilt(View v, float x, float y, float factor) {
        if (v == null) return;
        int w = Math.max(1, v.getWidth()), h = Math.max(1, v.getHeight());
        float nx = clamp((x - w * 0.5f) / (w * 0.5f), -1f, 1f);
        float ny = clamp((y - h * 0.5f) / (h * 0.5f), -1f, 1f);
        float max = Ui.dp(v.getContext(), 2.4f);
        v.animate().cancel();
        v.animate()
                .rotationY(nx * MAX_TILT)
                .rotationX(-ny * MAX_TILT)
                .translationX(nx * max)
                .translationY(ny * max)
                .scaleX(0.955f)
                .scaleY(0.955f)
                .alpha(0.90f)
                .setDuration((long) (110 * Math.max(0.15f, factor)))
                .setInterpolator(GlassAnim.ease())
                .start();
    }

    /** 拖动时不做 180ms 插值，直接贴住手指；否则手指一直在动、动画一直在重启，会拖影。 */
    private static void followTilt(View v, float x, float y) {
        if (v == null) return;
        int w = Math.max(1, v.getWidth()), h = Math.max(1, v.getHeight());
        float nx = clamp((x - w * 0.5f) / (w * 0.5f), -1f, 1f);
        float ny = clamp((y - h * 0.5f) / (h * 0.5f), -1f, 1f);
        float max = Ui.dp(v.getContext(), 2.4f);
        v.animate().cancel();
        v.setRotationY(nx * MAX_TILT);
        v.setRotationX(-ny * MAX_TILT);
        v.setTranslationX(nx * max);
        v.setTranslationY(ny * max);
        v.setScaleX(0.955f);
        v.setScaleY(0.955f);
        v.setAlpha(0.90f);
    }

    private static void release(View v, float factor) {
        if (v == null) return;
        v.animate().cancel();
        v.animate().rotationX(0f).rotationY(0f)
                .translationX(0f).translationY(0f)
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration((long) (420 * Math.max(0.15f, factor)))
                .setInterpolator(GlassAnim.spring())
                .start();
    }

    /**
     * 命中测试：同一层里可能有父子两块玻璃。取包含触点的面积最小、且挂了触摸层的 View。
     * 这样面板和里面的快捷卡只会动一块，不会叠成两倍倾斜。
     */
    /** 触点下有没有卡片内的可点子控件；有就让给它，避免抢走开关/箭头/按钮的点击。 */
    private static View clickableChildAt(View root, float x, float y) {
        if (!(root instanceof ViewGroup)) return null;
        ViewGroup g = (ViewGroup) root;
        for (int i = g.getChildCount() - 1; i >= 0; i--) {
            View child = g.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            float cx = x - child.getLeft(), cy = y - child.getTop();
            if (cx < 0 || cy < 0 || cx > child.getWidth() || cy > child.getHeight()) continue;
            if (child.isClickable()) return child;
            View deep = clickableChildAt(child, cx, cy);
            if (deep != null) return deep;
        }
        return null;
    }

    private static View deepest(View root, float screenX, float screenY) {
        View best = null;
        double bestArea = Double.MAX_VALUE;
        int[] loc = new int[2];
        View[] stack = new View[128];
        int top = 0;
        stack[top++] = root;
        while (top > 0) {
            View v = stack[--top];
            if (v.getVisibility() != View.VISIBLE) continue;
            v.getLocationOnScreen(loc);
            int w = v.getWidth(), h = v.getHeight();
            boolean in = screenX >= loc[0] && screenY >= loc[1]
                    && screenX <= loc[0] + w && screenY <= loc[1] + h;
            if (in && v.getTag(TAG_ID) != null) {
                double area = (double) w * h;
                if (area < bestArea) { bestArea = area; best = v; }
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    if (top >= stack.length) break;
                    stack[top++] = g.getChildAt(i);
                }
            }
        }
        return best == null ? root : best;
    }

    private static float clamp(float v, float a, float b) {
        return v < a ? a : (v > b ? b : v);
    }

    /**
     * 一层跟手的灯：中心暖白亮芯 + 柔和外晕 + 一圈很细的镜面反射。
     * 亮起/熄灭都走同一组属性，不靠 setAlpha 硬切。
     */
    static final class GlassHighlight extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Path clip = new Path();
        private final RectF rect = new RectF();
        private final float density;
        private float baseRadius;
        private float radiusScale = 1f;
        private float cx = -1000f, cy = -1000f;
        private float intensity;
        private boolean visible;
        private ValueAnimator anim;
        private float corner;

        GlassHighlight(Context c) {
            density = c.getResources().getDisplayMetrics().density;
            baseRadius = 68f * density;
            corner = 18f * density;
            paint.setStyle(Paint.Style.FILL);
        }

        void setCorner(float px) {
            if (px > 0f) corner = px;
        }

        void setCardSize(int w, int h) {
            baseRadius = Math.min(90f * density,
                    Math.max(50f * density, Math.min(w, h) * 0.42f));
        }

        void show(float x, float y) {
            cx = x; cy = y;
            if (!visible) {
                visible = true;
                intensity = 0f;
                radiusScale = 0.55f;
                animate(1f, 1f, 240, GlassAnim.ease(), false);
            } else if (intensity < 0.35f) {
                animate(1f, 1f, 180, GlassAnim.ease(), false);
            }
            invalidateSelf();
        }

        void follow(float x, float y) {
            cx = x; cy = y;
            if (!visible) show(x, y);
            invalidateSelf();
        }

        void hide() {
            if (!visible) return;
            animate(0f, 1.18f, 320, GlassAnim.ease(), true);
        }

        void hideNow() {
            if (anim != null) anim.cancel();
            visible = false;
            intensity = 0f;
            radiusScale = 1f;
            invalidateSelf();
        }

        private void animate(float toI, float toS, long duration,
                             Interpolator ip, boolean hideAtEnd) {
            final float fromI = intensity;
            final float fromS = radiusScale;
            if (anim != null) anim.cancel();
            if (toI > 0f) visible = true;
            final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            anim = a;
            a.setDuration(Math.max(1, duration));
            a.setInterpolator(ip);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator anim) {
                    float f = anim.getAnimatedFraction();
                    intensity = fromI + (toI - fromI) * f;
                    radiusScale = fromS + (toS - fromS) * f;
                    invalidateSelf();
                }
            });
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (animation != anim) return;
                    if (hideAtEnd) {
                        visible = false;
                        intensity = 0f;
                        radiusScale = 1f;
                    }
                    invalidateSelf();
                }
            });
            a.start();
        }

        @Override public void draw(Canvas canvas) {
            if (!visible || intensity <= 0.01f) return;
            rect.set(getBounds());
            if (rect.isEmpty()) return;
            clip.reset();
            clip.addRoundRect(rect, corner, corner, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);

            float radius = baseRadius * radiusScale;
            int center = Color.argb((int) (180 * intensity), 255, 255, 255);
            int mid = Color.argb((int) (66 * intensity), 244, 252, 255);
            int edge = Color.argb(0, 255, 255, 255);
            paint.setShader(new RadialGradient(cx, cy, Math.max(1f, radius),
                    new int[]{center, mid, edge},
                    new float[]{0f, 0.34f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius, paint);
            paint.setShader(null);

            /* 外晕：灯散开的那一层 */
            paint.setShader(new RadialGradient(cx, cy, Math.max(1f, radius * 1.55f),
                    new int[]{Color.argb((int) (40 * intensity), 255, 255, 255),
                            Color.argb(0, 255, 255, 255)},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius * 1.55f, paint);
            paint.setShader(null);

            /* 很细的镜面圈，只让玻璃表面有一点“被照亮”的边界 */
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, 1.1f * density));
            paint.setColor(Color.argb((int) (22 * intensity), 255, 255, 255));
            canvas.drawCircle(cx, cy, radius * 0.34f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
