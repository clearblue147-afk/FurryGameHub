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

    private Paint edgeMask;
    private int edgeMaskH;

    private float startY;
    private boolean dragging;
    private int overDir;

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
    }

    private void requestGlass() {
        View page = GlassPageCapture.findRoot(this);
        if (page != null) GlassPageCapture.requestScroll(page);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        View v = content();
        if (v == null) return super.onTouchEvent(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startY = ev.getY();
                dragging = true;
                overDir = 0;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) break;
                float dy = ev.getY() - startY;
                if (dy > 0 && getScrollY() <= 0) {
                    overDir = -1;
                    v.setTranslationY(Math.min(dy * DAMPING, maxOverPx()));
                    requestGlass();
                } else if (dy < 0 && getScrollY() >= maxScroll()) {
                    overDir = 1;
                    v.setTranslationY(Math.max(dy * DAMPING, -maxOverPx()));
                    requestGlass();
                } else if (overDir != 0) {
                    v.setTranslationY(0f);
                    overDir = 0;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (overDir != 0) {
                    overDir = 0;
                    float factor = LocaleHelper.animFactor(getContext());
                    if (factor <= 0f) {
                        v.setTranslationY(0f);
                    } else {
                        final View page = GlassPageCapture.findRoot(this);
                        v.animate().translationY(0f)
                                .setDuration((long) (200 * factor))
                                .setInterpolator(Fx.ease(getContext()))
                                .withEndAction(new Runnable() {
                                    @Override public void run() {
                                        if (page != null) GlassPageCapture.request(page);
                                    }
                                })
                                .start();
                    }
                    return true;
                }
                break;
            default:
                break;
        }
        return super.onTouchEvent(ev);
    }
}