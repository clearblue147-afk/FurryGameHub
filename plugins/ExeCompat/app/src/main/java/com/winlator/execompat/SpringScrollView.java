package com.winlator.execompat;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.ScrollView;

/** ScrollView with damped rubber-band pull at both ends and a spring release. */
public class SpringScrollView extends ScrollView {
    private float lastY;
    private float pull;
    private float maxPull;
    private boolean tracking;

    public SpringScrollView(Context context) { this(context, null); }
    public SpringScrollView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public SpringScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        maxPull = ExeUi.dp(context, 54);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipToPadding(false);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastY = event.getY();
                pull = 0;
                tracking = true;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dy = lastY - event.getY();
                lastY = event.getY();
                super.onTouchEvent(event);
                if (!tracking) break;
                boolean atTop = getScrollY() <= 0;
                boolean atBottom = getChildAt(0) != null
                        && getScrollY() >= getChildAt(0).getMeasuredHeight() - getHeight();
                if (atTop && dy < 0) pull = Math.min(maxPull, pull - dy * 0.52f);
                else if (atBottom && dy > 0) pull = Math.max(-maxPull, pull - dy * 0.52f);
                else pull = 0;
                applyPull();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                super.onTouchEvent(event);
                tracking = false;
                release();
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void applyPull() {
        View child = getChildAt(0);
        if (child == null) return;
        child.setTranslationY(pull);
        child.setAlpha(1f - Math.min(0.16f, Math.abs(pull) / Math.max(1f, maxPull) * 0.16f));
    }

    private void release() {
        if (Math.abs(pull) < 1f) { pull = 0; applyPull(); return; }
        final float from = pull;
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(from, 0f);
        animator.setDuration(360);
        animator.setInterpolator(new OvershootInterpolator(1.25f));
        animator.addUpdateListener(a -> { pull = (float) a.getAnimatedValue(); applyPull(); });
        animator.start();
    }

    public void smoothReset() {
        smoothScrollTo(0, 0);
    }
}
