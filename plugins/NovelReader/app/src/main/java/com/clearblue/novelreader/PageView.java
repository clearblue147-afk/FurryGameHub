package com.clearblue.novelreader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** 逐页排版视图：按可用高度把一章切成页，左右滑动或点左右区域翻页。 */
public final class PageView extends View {
    public interface Listener {
        void onPageChanged(int page, int total);
        void onChapterEdge(int dir);
        void onTapCenter();
    }

    private static final int MAX_CHARS_PER_PAGE = 8000;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final List<Page> pages = new ArrayList<>();
    private CharSequence text = "";
    private Listener listener;
    private int page;
    private float textSizeSp = 18f;
    private float lineMult = 1.7f;
    private int ink = 0xFF2B2721;
    private int padH, padV;
    private float downX, downY;
    private long downAt;
    private boolean sizeReady;
    private int pendingPct = -1;

    private static final class Page {
        final int start, end;
        StaticLayout layout;
        Page(int s, int e) { start = s; end = e; }
    }

    public PageView(Context c) {
        super(c);
        paint.setColor(ink);
        paint.setTextSize(textSizeSp * c.getResources().getDisplayMetrics().scaledDensity);
        padH = Ui.dp(c, 22);
        padV = Ui.dp(c, 18);
        setClickable(true);
    }

    public void setListener(Listener l) { listener = l; }

    public void setType(float sp, float mult) {
        int anchor = pageStart();
        textSizeSp = sp;
        lineMult = mult;
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        rebuild(anchor);
    }

    public void setColors(int paper, int inkColor) {
        ink = inkColor;
        paint.setColor(inkColor);
        setBackgroundColor(paper);
        invalidate();
    }

    public void setText(CharSequence s) {
        text = s == null ? "" : s;
        page = 0;
        pendingPct = -1;
        rebuild(0);
    }

    public int getPage() { return page; }
    public int getPageCount() { return Math.max(1, pages.size()); }

    public int getPercent() {
        int n = pages.size();
        if (n <= 1) return 0;
        return Math.max(0, Math.min(100, Math.round(page * 100f / (n - 1))));
    }

    public void gotoPercent(int pct) {
        if (pages.isEmpty()) { pendingPct = Math.max(0, Math.min(100, pct)); return; }
        int n = pages.size();
        int idx = Math.round(Math.max(0, Math.min(100, pct)) * (n - 1) / 100f);
        setPage(idx, false);
    }

    public void gotoOffset(int offset) {
        if (pages.isEmpty()) return;
        int lo = 0, hi = pages.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (pages.get(mid).end <= offset) lo = mid + 1; else hi = mid;
        }
        setPage(lo, false);
    }

    public int pageOfOffset(int offset) {
        if (pages.isEmpty()) return 0;
        int lo = 0, hi = pages.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (pages.get(mid).end <= offset) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    public boolean nextPage() {
        if (page + 1 < pages.size()) { setPage(page + 1, true); return true; }
        if (listener != null) listener.onChapterEdge(1);
        return false;
    }

    public boolean prevPage() {
        if (page > 0) { setPage(page - 1, true); return true; }
        if (listener != null) listener.onChapterEdge(-1);
        return false;
    }

    private void setPage(int idx, boolean animate) {
        if (pages.isEmpty()) return;
        int old = page;
        page = Math.max(0, Math.min(pages.size() - 1, idx));
        if (animate && page != old) {
            float from = page > old ? Ui.dp(getContext(), 26) : -Ui.dp(getContext(), 26);
            setTranslationX(from);
            animate().translationX(0f).setDuration(170).start();
        }
        invalidate();
        if (listener != null) listener.onPageChanged(page, pages.size());
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        sizeReady = w > 0 && h > 0;
        rebuild(pageStart());
    }

    private int pageStart() {
        if (pages.isEmpty()) return 0;
        return pages.get(Math.max(0, Math.min(page, pages.size() - 1))).start;
    }

    private void rebuild(int anchor) {
        pages.clear();
        int w = getWidth() - padH * 2;
        int h = getHeight() - padV * 2;
        if (!sizeReady || w <= 0 || h <= 0 || text.length() == 0) {
            if (text.length() > 0) pages.add(new Page(0, text.length()));
            invalidate();
            return;
        }
        int len = text.length();
        int start = 0;
        while (start < len && pages.size() < 40000) {
            int end = fitEnd(start, len, w, h);
            if (end <= start) end = Math.min(len, start + 1);
            pages.add(new Page(start, end));
            start = end;
        }
        if (text.length() == 0) pages.add(new Page(0, 0));
        if (pendingPct >= 0) {
            int n = pages.size();
            page = n <= 1 ? 0 : Math.round(pendingPct * (n - 1) / 100f);
            pendingPct = -1;
        } else {
            page = pageOfOffset(anchor);
        }
        invalidate();
        if (listener != null) listener.onPageChanged(page, pages.size());
    }

    private int fitEnd(int start, int len, int width, int height) {
        int hi = Math.min(len, start + MAX_CHARS_PER_PAGE);
        int lo = start + 1;
        int best = Math.min(len, start + 1);
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            StaticLayout l = layout(start, mid, width);
            if (l.getHeight() <= height) { best = mid; lo = mid + 1; }
            else hi = mid - 1;
        }
        StaticLayout l = layout(start, best, width);
        int end = l.getLineCount() == 0 ? best : l.getLineEnd(l.getLineCount() - 1);
        return Math.max(start + 1, Math.min(len, end));
    }

    private StaticLayout layout(int start, int end, int width) {
        return StaticLayout.Builder.obtain(text, start, end, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, lineMult)
                .setIncludePad(false)
                .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .build();
    }

    private StaticLayout pageLayout(Page pg, int width) {
        if (pg.layout == null) pg.layout = layout(pg.start, pg.end, width);
        return pg.layout;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (pages.isEmpty()) return;
        Page pg = pages.get(Math.max(0, Math.min(page, pages.size() - 1)));
        int width = Math.max(1, getWidth() - padH * 2);
        canvas.save();
        canvas.translate(padH, padV);
        pageLayout(pg, width).draw(canvas);
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); downAt = System.currentTimeMillis();
                return true;
            case MotionEvent.ACTION_UP:
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                float min = Ui.dp(getContext(), 34);
                if (Math.abs(dx) > min && Math.abs(dx) > Math.abs(dy)) {
                    if (dx < 0) nextPage(); else prevPage();
                } else if (Math.abs(dx) < Ui.dp(getContext(), 12) && Math.abs(dy) < Ui.dp(getContext(), 12)
                        && System.currentTimeMillis() - downAt < 600) {
                    float x = e.getX();
                    if (x < getWidth() * 0.28f) prevPage();
                    else if (x > getWidth() * 0.72f) nextPage();
                    else if (listener != null) listener.onTapCenter();
                }
                performClick();
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() { super.performClick(); return true; }
}
