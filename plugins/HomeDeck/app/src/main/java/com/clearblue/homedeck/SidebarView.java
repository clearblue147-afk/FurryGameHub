package com.clearblue.homedeck;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.OverScroller;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 新侧栏容器：独立于桌面代码，只负责滚动、聚焦、点按、长按和重排。
 * 竖屏贴右侧，横屏贴底部；中线固定方框，离中线越远越淡。
 * 原来的 RailView 不再参与运行。
 */
final class SidebarView extends ViewGroup {

    interface Listener {
        void onRailFocus(String pkg);
        void onRailLongPress(String pkg);
        void onRailTap(String pkg);
        void onRailReorder(String from, String to);
    }

    private final List<Entry> entries = new ArrayList<>();
    private List<DeskConfig.Flat> data = new ArrayList<>();
    private Listener listener;
    private boolean horizontal;
    private int pitch;
    private int iconSize;
    private float offset;
    private String focused;
    private int focusedIndex = -1;

    private final OverScroller scroller;
    private final VelocityTracker velocity;
    private final int slop;
    private float downPos;
    private float lastPos;
    private boolean moved;
    private int activePointer = -1;
    private boolean dragging;
    private boolean dragMoved;
    private int dragFrom = -1;
    private int dragHover = -1;
    private Entry dragEntry;

    private int accent = 0xFF6E9BFF;
    private int panelColor = 0xF01A2029;
    private int outlineColor = 0x33FFFFFF;

    SidebarView(Context c) {
        super(c);
        scroller = new OverScroller(c);
        velocity = VelocityTracker.obtain();
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setClipChildren(true);
        setClickable(true);
        setBackgroundColor(0x00000000);
    }

    void setListener(Listener l) {
        listener = l;
    }

    void setHorizontal(boolean on) {
        if (horizontal == on) return;
        horizontal = on;
        for (Entry e : entries) e.setHorizontal(on);
        requestLayout();
        post(new Runnable() {
            @Override
            public void run() {
                settle(indexOf(focused), false);
            }
        });
    }

    boolean isHorizontal() {
        return horizontal;
    }

    void setColors(int accentColor, int panel, int outline, int emptyText) {
        accent = accentColor;
        panelColor = panel;
        outlineColor = outline;
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(panel);
        bg.setStroke(dp(1), outline);
        setBackground(bg);
        invalidate();
    }

    void bind(List<DeskConfig.Flat> flats, String focus) {
        data = flats == null ? new ArrayList<DeskConfig.Flat>() : flats;
        focused = focus;
        removeAllViews();
        entries.clear();
        focusedIndex = -1;
        for (DeskConfig.Flat f : data) {
            Entry e = new Entry(getContext(), f.pkg);
            e.setHorizontal(horizontal);
            addView(e);
            entries.add(e);
        }
        requestLayout();
        post(new Runnable() {
            @Override
            public void run() {
                int idx = indexOf(focused);
                if (idx < 0 && !data.isEmpty()) idx = 0;
                settle(idx, false);
                notifyFocus();
            }
        });
    }

    void refreshFocus(String pkg) {
        focused = pkg;
        post(new Runnable() {
            @Override
            public void run() {
                settle(indexOf(pkg), true);
            }
        });
    }

    private int indexOf(String pkg) {
        if (pkg == null) return data.isEmpty() ? -1 : 0;
        for (int i = 0; i < data.size(); i++) {
            if (pkg.equals(data.get(i).pkg)) return i;
        }
        return data.isEmpty() ? -1 : 0;
    }

    private int viewport() {
        return horizontal ? getWidth() : getHeight();
    }

    private int maxOffset() {
        int v = viewport();
        int content = data.size() * pitch + Math.max(0, v - pitch);
        return Math.max(0, content - v);
    }

    private int centerIndex() {
        if (data.isEmpty()) return -1;
        int i = Math.round(offset / pitch);
        return Math.max(0, Math.min(i, data.size() - 1));
    }

    private int indexAt(float pos) {
        if (data.isEmpty()) return -1;
        int v = viewport();
        float start = (v - pitch) / 2f;
        int i = Math.round((pos - start + offset) / pitch);
        return Math.max(0, Math.min(i, data.size() - 1));
    }

    private void settle(int index, boolean animate) {
        if (data.isEmpty()) {
            offset = 0;
            return;
        }
        int i = Math.max(0, Math.min(index, data.size() - 1));
        int target = i * pitch;
        scroller.forceFinished(true);
        if (horizontal) {
            scroller.startScroll((int) offset, 0, target - (int) offset, 0, animate ? 280 : 0);
        } else {
            scroller.startScroll(0, (int) offset, 0, target - (int) offset, animate ? 280 : 0);
        }
        invalidate();
    }

    private void notifyFocus() {
        int idx = centerIndex();
        String pkg = idx >= 0 && idx < data.size() ? data.get(idx).pkg : null;
        if (idx == focusedIndex && (pkg == null ? focused == null : pkg.equals(focused))) return;
        focusedIndex = idx;
        focused = pkg;
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (listener != null) listener.onRailFocus(pkg);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        int thickness = horizontal ? h : w;
        iconSize = Math.min(dp(44), Math.max(dp(30), thickness - dp(22)));
        pitch = iconSize + dp(18);
        int cross = horizontal ? h : w;
        int exact = MeasureSpec.makeMeasureSpec(pitch, MeasureSpec.EXACTLY);
        int across = MeasureSpec.makeMeasureSpec(cross, MeasureSpec.EXACTLY);
        for (Entry e : entries) e.measure(exact, across);
        clamp();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        int v = horizontal ? w : h;
        float start = (v - pitch) / 2f;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            float pos = start + i * pitch - offset;
            if (horizontal) {
                int top = (h - pitch) / 2;
                e.layout(Math.round(pos), top, Math.round(pos) + pitch, top + pitch);
            } else {
                int left = (w - pitch) / 2;
                e.layout(left, Math.round(pos), left + pitch, Math.round(pos) + pitch);
            }
            float distance = Math.abs(i * pitch - offset) / Math.max(1f, pitch);
            e.setAlpha(1f - Math.min(0.62f, distance * 0.11f));
            e.setFocus(Math.abs(i * pitch - offset) < pitch * 0.55f);
        }
        invalidate();
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            offset = horizontal ? scroller.getCurrX() : scroller.getCurrY();
            clamp();
            requestLayout();
            notifyFocus();
            invalidate();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (data.isEmpty()) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0x66FFFFFF);
            p.setTextSize(dp(11));
            p.setTextAlign(Paint.Align.CENTER);
            String msg = getContext().getString(R.string.rail_empty);
            float cy = getHeight() / 2f - (p.descent() + p.ascent()) / 2f;
            if (horizontal) {
                canvas.save();
                canvas.rotate(-90, getWidth() / 2f, cy);
                canvas.drawText(msg, getWidth() / 2f, cy, p);
                canvas.restore();
            } else {
                canvas.drawText(msg, getWidth() / 2f, cy, p);
            }
            return;
        }
        if (dragging && dragHover >= 0) drawDropSlot(canvas);
    }

    private void drawCenterBox(Canvas canvas) {
        int v = viewport();
        float c = v / 2f;
        float size = iconSize + dp(12);
        RectF box = horizontal
                ? new RectF(c - size / 2f, (getHeight() - size) / 2f,
                c + size / 2f, (getHeight() + size) / 2f)
                : new RectF((getWidth() - size) / 2f, c - size / 2f,
                (getWidth() + size) / 2f, c + size / 2f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2));
        p.setColor(accent);
        canvas.drawRoundRect(box, dp(15), dp(15), p);
    }

    private void drawDropSlot(Canvas canvas) {
        int v = viewport();
        float start = (v - pitch) / 2f;
        float pos = start + dragHover * pitch - offset;
        RectF slot = horizontal
                ? new RectF(pos, (getHeight() - pitch) / 2f, pos + pitch, (getHeight() + pitch) / 2f)
                : new RectF((getWidth() - pitch) / 2f, pos, (getWidth() + pitch) / 2f, pos + pitch);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor((accent & 0x00FFFFFF) | 0x22000000);
        canvas.drawRoundRect(slot, dp(13), dp(13), fill);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                activePointer = ev.getPointerId(0);
                downPos = horizontal ? ev.getX() : ev.getY();
                lastPos = downPos;
                moved = false;
                scroller.forceFinished(true);
                velocity.clear();
                velocity.addMovement(ev);
                removeCallbacks(longPress);
                postDelayed(longPress, 460);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int pi = ev.findPointerIndex(activePointer);
                if (pi < 0) return true;
                float pos = horizontal ? ev.getX(pi) : ev.getY(pi);
                if (dragging) {
                    dragMoved = Math.abs(pos - downPos) > slop;
                    autoScroll(pos);
                    float base = (viewport() - pitch) / 2f + dragFrom * pitch - offset;
                    float d = pos - (base + pitch / 2f);
                    if (horizontal) dragEntry.setTranslationX(d);
                    else dragEntry.setTranslationY(d);
                    dragHover = indexAt(pos);
                    velocity.addMovement(ev);
                    invalidate();
                    return true;
                }
                float delta = lastPos - pos;
                if (Math.abs(pos - downPos) > slop) {
                    moved = true;
                    removeCallbacks(longPress);
                }
                offset += delta;
                lastPos = pos;
                clamp();
                velocity.addMovement(ev);
                requestLayout();
                notifyFocus();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                removeCallbacks(longPress);
                velocity.addMovement(ev);
                if (dragging) {
                    finishDrag(ev);
                    return true;
                }
                if (!moved && ev.getActionMasked() == MotionEvent.ACTION_UP) {
                    float pos = horizontal ? ev.getX() : ev.getY();
                    int i = indexAt(pos);
                    int v = viewport();
                    float start = (v - pitch) / 2f;
                    float itemStart = start + i * pitch - offset;
                    if (i >= 0 && i < data.size() && pos >= itemStart && pos <= itemStart + pitch
                            && listener != null) {
                        listener.onRailTap(data.get(i).pkg);
                    }
                    settle(centerIndex(), true);
                    return true;
                }
                velocity.computeCurrentVelocity(1000);
                float v = horizontal ? velocity.getXVelocity(activePointer) : velocity.getYVelocity(activePointer);
                if (Math.abs(v) > dp(120)) {
                    int max = maxOffset();
                    if (horizontal) scroller.fling((int) offset, 0, (int) -v, 0, 0, max, 0, 0);
                    else scroller.fling(0, (int) offset, 0, (int) -v, 0, 0, 0, max);
                    invalidate();
                } else {
                    settle(centerIndex(), true);
                }
                return true;
            }
        }
        return true;
    }

    private void finishDrag(MotionEvent ev) {
        int hover = dragHover >= 0 ? dragHover : indexAt(horizontal ? ev.getX() : ev.getY());
        String from = dragFrom >= 0 && dragFrom < data.size() ? data.get(dragFrom).pkg : null;
        String to = hover >= 0 && hover < data.size() ? data.get(hover).pkg : null;
        boolean reorder = dragMoved && from != null && to != null && !from.equals(to);
        resetDrag();
        dragging = false;
        dragMoved = false;
        final String ff = from;
        final String tt = to;
        if (reorder) {
            post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onRailReorder(ff, tt);
                }
            });
        } else if (from != null) {
            post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onRailLongPress(from);
                }
            });
        }
        settle(centerIndex(), true);
    }

    private void autoScroll(float pos) {
        int v = viewport();
        float edge = dp(52);
        if (pos < edge && offset > 0) {
            offset = Math.max(0, offset - dp(8));
            requestLayout();
        } else if (pos > v - edge && offset < maxOffset()) {
            offset = Math.min(maxOffset(), offset + dp(8));
            requestLayout();
        }
    }

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (moved || data.isEmpty()) return;
            int i = indexAt(downPos);
            if (i < 0 || i >= data.size()) return;
            dragging = true;
            dragMoved = false;
            dragFrom = i;
            dragHover = i;
            dragEntry = entries.get(i);
            dragEntry.setScaleX(1.06f);
            dragEntry.setScaleY(1.06f);
            dragEntry.setElevation(dp(8));
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    };

    private void resetDrag() {
        if (dragEntry != null) {
            dragEntry.setScaleX(1f);
            dragEntry.setScaleY(1f);
            dragEntry.setElevation(0f);
            dragEntry.setTranslationX(0f);
            dragEntry.setTranslationY(0f);
        }
        dragEntry = null;
        dragFrom = -1;
        dragHover = -1;
        invalidate();
    }

    private void clamp() {
        offset = Math.max(0, Math.min(offset, maxOffset()));
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return true;
    }

    private final class Entry extends LinearLayout {
        private final ImageView icon;
        private final TextView label;

        Entry(Context c, String pkg) {
            super(c);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setPadding(dp(3), dp(3), dp(3), dp(3));
            icon = new ImageView(c);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if ("__desk_tools".equals(pkg)) {
                icon.setImageResource(R.mipmap.ic_launcher);
            } else {
                IconCache.load(c, icon, pkg);
            }
            addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
            label = new TextView(c);
            label.setText("__desk_tools".equals(pkg) ? "桌面功能"
                    : IconCache.label(c.getPackageManager(), pkg));
            label.setTextSize(9.5f);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setTextColor(0xFFE6ECF2);
            addView(label, new LinearLayout.LayoutParams(-1, -2));
            setContentDescription(label.getText());
        }

        void setHorizontal(boolean on) {
            icon.setRotation(on ? 90 : 0);
        }

        void setFocus(boolean on) {
            // 去掉选中图标四周的白边，只保留侧栏中线的定位框。
            setBackground(null);
        }
    }
}
