package com.clearblue.videoaudioextractor;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.TextView;

/**
 * 记录用户的点击操作：按下与抬起落在同一处（没有明显滑动）才算一次点击，
 * 落点处最深可见控件（或其上方最近的文字）作为这次操作的内容。
 */
public final class ClickTracer {

    private static float downX;
    private static float downY;

    private ClickTracer() {
    }

    /** 在 Activity 的 dispatchTouchEvent 里调用。 */
    public static void touch(Activity a, String page, MotionEvent ev) {
        try {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getRawX();
                    downY = ev.getRawY();
                    break;
                case MotionEvent.ACTION_UP: {
                    int slop = ViewConfiguration.get(a).getScaledTouchSlop();
                    if (Math.abs(ev.getRawX() - downX) <= slop
                            && Math.abs(ev.getRawY() - downY) <= slop) {
                        record(a, page, ev.getRawX(), ev.getRawY());
                    }
                    break;
                }
                default:
                    break;
            }
        } catch (Throwable ignored) {
            /* 记日志本身不能影响正常操作 */
        }
    }

    /** 记下这一次点击：页面、落点处控件上的文字、控件类型。 */
    public static void record(Activity a, String page, float x, float y) {
        try {
            View decor = a.getWindow().getDecorView();
            View hit = deepest(decor, x, y);
            OperationLog.record(a, page, labelOf(hit), hit == null ? "" : hit.getClass().getSimpleName());
        } catch (Throwable ignored) {
        }
    }

    /** 递归找落点处最深的可见控件，坐标为当前容器的坐标系。 */
    private static View deepest(View v, float x, float y) {
        if (!(v instanceof ViewGroup)) return v;
        ViewGroup g = (ViewGroup) v;
        for (int i = g.getChildCount() - 1; i >= 0; i--) {
            View c = g.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            float cx = x + g.getScrollX() - c.getLeft();
            float cy = y + g.getScrollY() - c.getTop();
            if (cx >= 0 && cy >= 0 && cx < c.getWidth() && cy < c.getHeight()) {
                return deepest(c, cx, cy);
            }
        }
        return v;
    }

    /** 落点处控件自身、或往上最近的文字；都没有则记为「点击」。 */
    private static String labelOf(View v) {
        View cur = v;
        while (cur != null) {
            if (cur instanceof TextView) {
                CharSequence t = ((TextView) cur).getText();
                if (t != null && t.toString().trim().length() > 0) return t.toString().trim();
            }
            ViewParent parent = cur.getParent();
            cur = (parent instanceof View) ? (View) parent : null;
        }
        return "点击";
    }
}