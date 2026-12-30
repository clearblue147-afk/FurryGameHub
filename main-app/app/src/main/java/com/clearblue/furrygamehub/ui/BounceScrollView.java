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
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ScrollView;

/**
 * 带边缘回弹的滚动容器：滑到顶/底之后继续拖动，内容跟随手指做阻尼位移，松手后弹回。
 * 自绘实现，不依赖系统版本，三键导航机型与手势导航机型表现一致；
 * 回弹速度受「设置 → 动画速度」控制，关闭动画时直接归位。
 */
public class BounceScrollView extends ScrollView {

    /** 阻尼系数：手指位移折算到内容位移的比例。 */
    private static final float DAMPING = 0.45f;
    /** 最大拉伸比例（相对容器高度）。 */
    private static final float MAX_OVER = 0.42f;

    private float lastY;
    private float overRaw;
    private boolean dragging;
    private int overDir;

    /** 顶到最上再往下拉、松手时触发；页面自己接这个做真正的刷新。 */
    public interface OnPull {
        void onPull();
    }

    /** 拉过这个距离（dp）才算一次刷新，免得轻轻一碰就重新拉数据。 */
    private static final int PULL_TRIGGER_DP = 48;

    /** 滚动位置回调：给「回到顶部」这类浮钮用，不改变滚动行为。 */
    public interface OnScrollChanged {
        void onScroll(int y);
    }

    private OnScrollChanged scrollCb;

    public void setOnScrollChanged(OnScrollChanged cb) {
        scrollCb = cb;
    }

    private OnPull pull;

    public void setOnPull(OnPull p) {
        pull = p;
    }

    public BounceScrollView(Context c) {
        super(c);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setVerticalScrollBarEnabled(false);
    }

    private View content() {
        return getChildCount() > 0 ? getChildAt(0) : null;
    }

    private int maxOverPx() {
        int h = getHeight() > 0 ? getHeight() : Ui.dp(getContext(), 480);
        return Math.max(1, (int) (h * MAX_OVER));
    }

    private int maxScroll() {
        View v = content();
        if (v == null) return 0;
        return Math.max(0, v.getHeight() - getHeight());
    }

    @Override protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        View page = GlassPageCapture.findRoot(this);
        if (page != null) GlassPageCapture.requestScroll(page);
        if (scrollCb != null) {
            try { scrollCb.onScroll(t); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BounceScrollView"); }
        }
    }

    private void requestGlass() {
        View page = GlassPageCapture.findRoot(this);
        if (page != null) GlassPageCapture.requestScroll(page);
    }

    /** 无障碍：TalkBack 只认 performClick，覆写了 onTouchEvent 的类必须补上这一条，行为不变。 */
    @Override public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        View v = content();
        if (v == null) return super.onTouchEvent(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastY = ev.getY();
                dragging = true;
                overRaw = 0f;
                overDir = 0;
                /* 上一轮如果还在回弹动画里，先按当下位置收住，避免和新手势打架 */
                v.animate().cancel();
                break;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) break;
                float dy = ev.getY() - lastY;
                lastY = ev.getY();

                /*
                 * 关键：只按「每次移动的增量」去累计越界量，不再拿手指相对按下点的总位移去算。
                 * 手指往回走时先把越界量一格一格吃掉，越界量归零后才把事件交回给 ScrollView，
                 * 这样内容不会在某个瞬间从拉伸位置直接跳回原位。
                 */
                if (overDir == -1) {
                    if (dy < 0) {
                        overRaw += dy;
                        if (overRaw <= 0) {
                            overRaw = 0;
                            overDir = 0;
                            v.setTranslationY(0f);
                            LinePullRefresh lp = lineParent();
                            if (lp != null) lp.externalRelease(false);
                        } else {
                            v.setTranslationY(overCurve(overRaw));
                            LinePullRefresh lp = lineParent();
                            if (lp != null) lp.externalPull(Math.abs(overRaw) * DAMPING / Ui.dp(getContext(), PULL_TRIGGER_DP));
                        }
                        requestGlass();
                        return true;
                    }
                    overRaw += dy;
                    v.setTranslationY(overCurve(overRaw));
                    LinePullRefresh lp = lineParent();
                    if (lp != null) lp.externalPull(Math.abs(overRaw) * DAMPING / Ui.dp(getContext(), PULL_TRIGGER_DP));
                    requestGlass();
                    return true;
                } else if (overDir == 1) {
                    if (dy > 0) {
                        overRaw += dy;
                        if (overRaw >= 0) { overRaw = 0; overDir = 0; v.setTranslationY(0f); }
                        else v.setTranslationY(overCurve(overRaw));
                        requestGlass();
                        return true;
                    }
                    overRaw += dy;
                    v.setTranslationY(overCurve(overRaw));
                    requestGlass();
                    return true;
                }

                if (dy > 0 && getScrollY() == 0 && !canScrollVertically(-1)) {
                    overDir = -1;
                    overRaw = dy;
                    v.setTranslationY(overCurve(overRaw));
                    LinePullRefresh lp = lineParent();
                    if (lp != null) lp.externalPull(Math.abs(overRaw) * DAMPING / Ui.dp(getContext(), PULL_TRIGGER_DP));
                    requestGlass();
                    return true;
                } else if (dy < 0 && getScrollY() >= maxScroll()) {
                    overDir = 1;
                    overRaw = dy;
                    v.setTranslationY(overCurve(overRaw));
                    requestGlass();
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (overDir != 0 || v.getTranslationY() != 0f) {
                    /* 顶部往下拉够一段、并且是松手（不是取消）＝刷新一次 */
                    boolean up = ev.getActionMasked() == MotionEvent.ACTION_UP;
                    boolean atTop = overDir == -1 && Math.abs(overRaw) * DAMPING >= Ui.dp(getContext(), PULL_TRIGGER_DP);
                    overDir = 0;
                    overRaw = 0f;
                    springBack(v);
                    LinePullRefresh lp = lineParent();
                    if (lp != null) {
                        if (atTop && up) {
                            /* 页面自己接了刷新就用它的（用户列表这种只重拉第一页）；
                               没接才让外层彩线走「整页重载」，两条都跑等于刷两次 */
                            lp.externalRelease(false);
                            firePull();
                        } else {
                            lp.externalRelease(false);
                        }
                    } else if (atTop && up) {
                        firePull();
                    }
                    /* 这一下是我们自己吃掉的松手：再给 ScrollView 补一个 CANCEL，
                       否则它内部的「正在拖动」标记会一直挂着，之后这页就滑不动了。 */
                    try {
                        MotionEvent cancel = MotionEvent.obtain(ev);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.onTouchEvent(cancel);
                        cancel.recycle();
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BounceScrollView"); }
                    return true;
                }
                break;
            default:
                break;
        }
        return super.onTouchEvent(ev);
    }

    /** 往外层找那排下拉彩线：找到了就让它画，也由它触发刷新。 */
    private LinePullRefresh lineParent() {
        android.view.ViewParent vp = getParent();
        int guard = 0;
        while (vp != null && guard++ < 6) {
            if (vp instanceof LinePullRefresh) return (LinePullRefresh) vp;
            vp = vp.getParent();
        }
        return null;
    }

    /** 触发刷新：页面接了 listeners 就走它的；没接就把这一页整个重建，别让下拉变成摆设。 */
    private void firePull() {
        if (pull != null) {
            pull.onPull();
            return;
        }
        try {
            if (!(getContext() instanceof android.app.Activity)) return;
            android.app.Activity a = (android.app.Activity) getContext();
            if (a instanceof com.clearblue.furrygamehub.ui.Refreshable) {
                ((com.clearblue.furrygamehub.ui.Refreshable) a).reload();
                return;
            }
            /* 页面挂在主界面上（自己不实现 Refreshable）：让宿主重画当前栏目 */
            if (a instanceof com.clearblue.furrygamehub.core.MainActivity) {
                ((com.clearblue.furrygamehub.core.MainActivity) a).reloadCurrent();
                return;
            }

            a.recreate();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BounceScrollView"); }
    }

    /** 越界位移曲线：越拉越沉，手感接近纸被拉住，也不会把内容扯出半个屏幕。 */
    private float overCurve(float raw) {
        float max = maxOverPx();
        float x = Math.min(Math.abs(raw) * DAMPING, max);
        float eased = max * (1f - (float) Math.exp(-x / (max * 0.72f)));
        return raw < 0 ? -eased : eased;
    }

    private void springBack(final View v) {
        float factor = LocaleHelper.animFactor(getContext());
        if (factor <= 0f) {
            v.setTranslationY(0f);
            return;
        }
        final View page = GlassPageCapture.findRoot(this);
        v.animate().translationY(0f)
                .setDuration((long) (220 * factor))
                .setInterpolator(Fx.ease(getContext()))
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (page != null) GlassPageCapture.request(page);
                    }
                })
                .start();
    }
}