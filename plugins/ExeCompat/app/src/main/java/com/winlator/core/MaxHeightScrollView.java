package com.winlator.core;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ScrollView;

/** ScrollView whose height follows content but never exceeds a readable cap. */
public class MaxHeightScrollView extends ScrollView {
    private int maxHeight;

    public MaxHeightScrollView(Context context) { this(context, null); }
    public MaxHeightScrollView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public MaxHeightScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        maxHeight = Math.round(210 * getResources().getDisplayMetrics().density);
    }

    public void setMaxHeight(int px) { maxHeight = px; requestLayout(); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int cap = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST);
        super.onMeasure(widthSpec, cap);
    }
}
