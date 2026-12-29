package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AbsListView;
import android.widget.ListView;
import android.widget.ScrollView;

/**
 * 每个页面滚到哪儿都记着：切到别的页面再回来，还停在原来的位置。
 * 用静态数组按 tab 存，页面重建后恢复——主页、应用、设置等所有页面共用。
 */
public class PageMemory {

    private static final int TABS = 8;
    private static final int[] SCROLL_Y = new int[TABS];
    private static final int[] LIST_POS = new int[TABS];
    private static final int[] LIST_TOP = new int[TABS];

    static {
        for (int i = 0; i < TABS; i++) {
            SCROLL_Y[i] = 0;
            LIST_POS[i] = 0;
            LIST_TOP[i] = 0;
        }
    }

    /** 页面造好后挂上：先恢复上次的位置，再持续记录新的位置。 */
    public static void attach(final View root, final int tab) {
        if (tab < 0 || tab >= TABS) return;
        root.post(new Runnable() {
            @Override
            public void run() {
                bind(root, tab);
            }
        });
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                bind(root, tab);
            }
        }, 120);
    }

    private static void bind(View root, final int tab) {
        final ScrollView sv = (ScrollView) find(root, ScrollView.class);
        if (sv != null) {
            if (SCROLL_Y[tab] > 0) {
                sv.scrollTo(0, SCROLL_Y[tab]);
                sv.post(new Runnable() {
                    @Override
                    public void run() {
                        if (SCROLL_Y[tab] > 0) sv.scrollTo(0, SCROLL_Y[tab]);
                    }
                });
            }
            /* 内容高度量出来之后再补最后一次：布局前 scrollTo 会被夹回 0，这是切回来「从头开始」的原因 */
            final boolean[] done = new boolean[]{false};
            sv.getViewTreeObserver().addOnGlobalLayoutListener(
                    new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            if (done[0]) return;
                            if (SCROLL_Y[tab] <= 0) {
                                done[0] = true;
                                return;
                            }
                            if (sv.getChildCount() == 0) return;
                            if (sv.getChildAt(0).getHeight() >= SCROLL_Y[tab] + sv.getHeight()) {
                                sv.scrollTo(0, SCROLL_Y[tab]);
                                done[0] = true;
                            }
                        }
                    });
            sv.getViewTreeObserver().addOnScrollChangedListener(
                    new ViewTreeObserver.OnScrollChangedListener() {
                        @Override
                        public void onScrollChanged() {
                            SCROLL_Y[tab] = sv.getScrollY();
                        }
                    });
        }

        final ListView lv = (ListView) find(root, ListView.class);
        if (lv != null) {
            final int pos = LIST_POS[tab];
            final int top = LIST_TOP[tab];
            if (pos > 0) {
                lv.setSelectionFromTop(pos, top);
                lv.post(new Runnable() {
                    @Override
                    public void run() {
                        if (lv.getAdapter() != null && pos < lv.getAdapter().getCount()) {
                            lv.setSelectionFromTop(pos, top);
                        }
                    }
                });
            }
            /* 不在这里 setOnScrollListener：那条监听已经被逐行渐入动画占着，
               抢过来就没有滑入效果了。列表位置改为离开页面时由 MainActivity 主动 capture()。 */
        }
    }

    /** 离开某个页面前把当前位置捞出来（列表用这个，不去抢逐行渐入动画的滚动监听）。 */
    public static void capture(int tab, View root) {
        if (tab < 0 || tab >= TABS || root == null) return;
        ListView lv = (ListView) find(root, ListView.class);
        if (lv != null) {
            int first = lv.getFirstVisiblePosition();
            View child = lv.getChildCount() == 0 ? null : lv.getChildAt(0);
            int top = child == null ? 0 : child.getTop();
            LIST_POS[tab] = first;
            LIST_TOP[tab] = top;
            return;
        }
        ScrollView sv = (ScrollView) find(root, ScrollView.class);
        if (sv != null) SCROLL_Y[tab] = sv.getScrollY();
    }

    /** 某个页面记住的滚动位置（调试与测试用）。 */
    static int scrollOf(int tab) {
        return tab >= 0 && tab < TABS ? SCROLL_Y[tab] : 0;
    }

    static int listPosOf(int tab) {
        return tab >= 0 && tab < TABS ? LIST_POS[tab] : 0;
    }

    private static View find(View v, Class<?> cls) {
        if (cls.isInstance(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }
}
