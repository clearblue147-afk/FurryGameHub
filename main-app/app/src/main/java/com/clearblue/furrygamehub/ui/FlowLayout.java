package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * 会自己换行的横向排列容器：给多少宽度就用多少，装不下就落到下一行。
 * 筛选面板的标签用它，避免标签被横向滚动条藏到屏幕外面。
 */
public class FlowLayout extends ViewGroup {

    private int hGap;
    private int vGap;

    public FlowLayout(Context c) {
        super(c);
    }

    public FlowLayout(Context c, int hGapPx, int vGapPx) {
        super(c);
        this.hGap = hGapPx;
        this.vGap = vGapPx;
    }

    public void setGaps(int hGapPx, int vGapPx) {
        this.hGap = hGapPx;
        this.vGap = vGapPx;
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED) width = Integer.MAX_VALUE / 4;
        int avail = Math.max(0, width - getPaddingLeft() - getPaddingRight());

        int x = 0, y = 0, rowH = 0, maxRight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            if (ch.getVisibility() == GONE) continue;
            measureChild(ch, MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST), heightSpec);
            int cw = Math.min(ch.getMeasuredWidth(), avail);
            int chh = ch.getMeasuredHeight();
            if (x > 0 && x + cw > avail) {
                x = 0;
                y += rowH + vGap;
                rowH = 0;
            }
            x += cw + hGap;
            maxRight = Math.max(maxRight, x - hGap);
            rowH = Math.max(rowH, chh);
        }
        int totalH = getPaddingTop() + y + rowH + getPaddingBottom();
        int wantW = resolveSize(Math.max(maxRight + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth()), widthSpec);
        int wantH = resolveSize(totalH, heightSpec);
        setMeasuredDimension(wantW, wantH);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int avail = Math.max(0, r - l - getPaddingLeft() - getPaddingRight());
        int x = 0, y = getPaddingTop(), rowH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            if (ch.getVisibility() == GONE) continue;
            int cw = Math.min(ch.getMeasuredWidth(), avail);
            int chh = ch.getMeasuredHeight();
            if (x > 0 && x + cw > avail) {
                x = 0;
                y += rowH + vGap;
                rowH = 0;
            }
            ch.layout(getPaddingLeft() + x, y, getPaddingLeft() + x + cw, y + chh);
            x += cw + hGap;
            rowH = Math.max(rowH, chh);
        }
    }
}
