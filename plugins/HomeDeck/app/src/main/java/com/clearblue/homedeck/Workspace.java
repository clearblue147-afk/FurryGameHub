package com.clearblue.homedeck;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Scroller;

import java.util.ArrayList;
import java.util.List;

/**
 * Launcher3 风格 Workspace：横向页面容器，负责页间位移、缩放、淡出与滚动进度分发。
 * 只承担工作区滚动，不持有桌面数据。
 */
final class Workspace extends ViewGroup {

    interface Listener {
        void onPageScrolled(int index, float frac);

        void onPageSelected(int index);

        void onLayoutSwipe(int direction);
    }

    private final Scroller scroller;
    private final int touchSlop;
    private final int minFling;

    private VelocityTracker tracker;
    private float downX, downY;
    private int lastX;
    private boolean dragging;

    private int scrollPx;
    private int pageW;
    private boolean locked;
    private boolean layoutSwipeEnabled;
    private boolean layoutActive;
    private float layoutDx;

    private Listener listener;
    private int selected;
    private boolean depth = true;
    private int mode = 1;

    private final List<View> pages = new ArrayList<>();

    Workspace(Context c) {
        super(c);
        setWillNotDraw(false);
        scroller = new Scroller(c);
        ViewConfiguration vc = ViewConfiguration.get(c);
        touchSlop = vc.getScaledTouchSlop();
        minFling = vc.getScaledMinimumFlingVelocity() * 2;
    }

    void setListener(Listener l) {
        listener = l;
    }

    void setDepth(boolean depth) {
        this.depth = depth;
        this.mode = depth ? 0 : 1;
        updatePositions();
    }

    void setLayoutSwipeEnabled(boolean on) {
        layoutSwipeEnabled = on;
    }

    void setLocked(boolean locked) {
        this.locked = locked;
    }

    boolean isLocked() {
        return locked;
    }

    void bind(List<View> pageViews, int current) {
        removeAllViews();
        pages.clear();
        for (View v : pageViews) {
            pages.add(v);
            addView(v);
        }
        selected = Math.max(0, Math.min(current, pages.size() - 1));
        scrollPx = selected * pageW;
        requestLayout();
        post(new Runnable() {
            @Override
            public void run() {
                scrollPx = selected * pageW;
                updatePositions();
            }
        });
    }

    List<View> pageViews() {
        return pages;
    }

    int pageCount() {
        return pages.size();
    }

    int currentPage() {
        return selected;
    }

    float progress() {
        if (pageW <= 0) return 0f;
        int index = Math.min(scrollPx / pageW, pages.size() - 1);
        return (scrollPx - index * pageW) / (float) pageW;
    }

    int indexOfScroll() {
        if (pageW <= 0) return 0;
        int i = scrollPx / pageW;
        return Math.max(0, Math.min(i, pages.size() - 1));
    }

    // ------------------------------------------------------------ 测量与摆放

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        int oldPageW = pageW;
        pageW = w;
        // 首次测量也要对齐当前页；否则 selected 指向第 2 页时，第 1 页仍显示、当前页被藏在屏外。
        if (oldPageW <= 0 || oldPageW != w) scrollPx = selected * pageW;
        setMeasuredDimension(w, h);
        int cw = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(cw, ch);
        }
        if (scrollPx > (pages.size() - 1) * pageW) scrollPx = Math.max(0, (pages.size() - 1) * pageW);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = pageW > 0 ? pageW : (r - l);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.layout(i * w, 0, i * w + w, b - t);
        }
        updatePositions();
    }

    private void updatePositions() {
        if (pageW <= 0) return;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.setTranslationX(-scrollPx);
            float signed = (i * pageW - scrollPx) / (float) pageW;
            float clamped = Math.min(1f, Math.abs(signed));
            child.setPivotX(pageW / 2f);
            child.setPivotY(getHeight() / 2f);
            child.setRotationY(0f);
            child.setScaleX(1f);
            child.setScaleY(1f);
            child.setAlpha(1f - 0.25f * clamped);
            child.setTranslationY(0f);
            switch (mode) {
                case 0:
                    child.setScaleX(1f - 0.07f * clamped);
                    child.setScaleY(1f - 0.07f * clamped);
                    child.setAlpha(1f - 0.45f * clamped);
                    child.setTranslationY(clamped * dp(10));
                    break;
                case 1:
                    break;
                default:
                    break;
            }
            child.setVisibility(clamped >= 1f ? View.INVISIBLE : View.VISIBLE);
        }
    }

    // ------------------------------------------------------------ 滚动

    private void scrollToPx(int px) {
        int max = Math.max(0, (pages.size() - 1) * pageW);
        int v = px < 0 ? 0 : (px > max ? max : px);
        if (v == scrollPx) return;
        scrollPx = v;
        updatePositions();
        dispatchScroll();
    }

    private void dispatchScroll() {
        if (pageW <= 0 || pages.isEmpty()) return;
        int index = indexOfScroll();
        float frac = (scrollPx - index * pageW) / (float) pageW;
        if (frac < 0) frac = 0;
        if (frac > 1) frac = 1;
        if (listener != null) listener.onPageScrolled(index, frac);
    }

    private void settle(int velocity) {
        if (pageW <= 0) return;
        int target;
        float raw = scrollPx / (float) pageW;
        if (Math.abs(velocity) > minFling) {
            target = velocity > 0 ? (int) Math.ceil(raw) : (int) Math.floor(raw);
        } else {
            target = Math.round(raw);
        }
        target = Math.max(0, Math.min(target, pages.size() - 1));
        int dx = target * pageW - scrollPx;
        scroller.forceFinished(true);
        scroller.startScroll(scrollPx, 0, dx, 0,
                Math.min(600, Math.max(220, Math.abs(dx) * 2)));
        invalidate();
        if (target != selected) {
            selected = target;
            if (listener != null) listener.onPageSelected(target);
        }
    }

    void scrollToPage(int index, boolean animate) {
        int t = Math.max(0, Math.min(index, pages.size() - 1));
        if (!animate) {
            scroller.forceFinished(true);
            scrollPx = t * pageW;
            selected = t;
            updatePositions();
            dispatchScroll();
            if (listener != null) listener.onPageSelected(t);
            return;
        }
        settleFrom(scrollPx, t);
    }

    private void settleFrom(int from, int target) {
        scroller.forceFinished(true);
        scroller.startScroll(from, 0, target * pageW - from, 0, 320);
        invalidate();
        selected = target;
        if (listener != null) listener.onPageSelected(target);
    }

    /** 拖拽到边缘时用：按像素微调滚动，不触发翻页结算。 */
    void nudgeScroll(int dx) {
        scrollToPx(scrollPx + dx);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollToPx(scroller.getCurrX());
            invalidate();
        }
    }

    // ------------------------------------------------------------ 手势

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (locked) return false;
        if (pages.size() <= 1 && !layoutSwipeEnabled) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                lastX = (int) ev.getX();
                dragging = false;
                scroller.forceFinished(true);
                if (tracker == null) tracker = VelocityTracker.obtain();
                tracker.clear();
                tracker.addMovement(ev);
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (tracker != null) tracker.addMovement(ev);
                // 明显是横向、且比纵向大，才抢过来做翻页；否则交给页面里的纵向滚动
                if (dx > touchSlop * 1.2f && dx > dy) {
                    if (layoutSwipeEnabled) {
                        layoutActive = true;
                        layoutDx = 0f;
                        lastX = (int) ev.getX();
                        return true;
                    }
                    dragging = true;
                    lastX = (int) ev.getX();
                    return true;
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (locked) return false;
        if (pages.size() <= 1 && !layoutSwipeEnabled) return false;
        if (tracker == null) tracker = VelocityTracker.obtain();
        tracker.addMovement(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                lastX = (int) ev.getX();
                layoutDx = 0f;
                scroller.forceFinished(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                int x = (int) ev.getX();
                int dx = lastX - x;
                lastX = x;
                if (layoutSwipeEnabled) {
                    layoutDx -= dx;
                    float limit = pageW * 0.34f;
                    layoutDx = Math.max(-limit, Math.min(limit, layoutDx));
                    View child = getChildAt(selected);
                    if (child != null) {
                        child.setTranslationX(layoutDx);
                        child.setAlpha(1f - Math.min(0.16f, Math.abs(layoutDx) / Math.max(1f, pageW) * 0.4f));
                    }
                    return true;
                }
                scrollToPx(scrollPx + dx);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                int vx = 0;
                if (tracker != null) {
                    tracker.computeCurrentVelocity(1000);
                    vx = (int) tracker.getXVelocity();
                }
                if (layoutSwipeEnabled) {
                    View child = getChildAt(selected);
                    if (child != null) {
                        child.animate().translationX(0f).alpha(1f).setDuration(180).start();
                    }
                    if (Math.abs(layoutDx) > pageW * 0.16f || Math.abs(vx) > minFling) {
                        if (listener != null) listener.onLayoutSwipe(layoutDx < 0f ? 1 : -1);
                    }
                    layoutDx = 0f;
                    layoutActive = false;
                    if (tracker != null) {
                        tracker.recycle();
                        tracker = null;
                    }
                    dragging = false;
                    return true;
                }
                settle(Math.abs(vx) > 0 ? -vx : 0);
                if (tracker != null) {
                    tracker.recycle();
                    tracker = null;
                }
                dragging = false;
                return true;
            }
        }
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (tracker != null) {
            tracker.recycle();
            tracker = null;
        }
        scroller.forceFinished(true);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
