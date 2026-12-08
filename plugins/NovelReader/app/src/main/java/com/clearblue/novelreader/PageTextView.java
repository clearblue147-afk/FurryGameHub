package com.clearblue.novelreader;

import android.content.Context;
import android.graphics.Paint;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.BackgroundColorSpan;
import android.view.MotionEvent;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 逐页阅读：用单个 TextView 显示当前页，按真实宽高在句子/换行处切页，避免双栏或错位。 */
public final class PageTextView extends TextView {
    public interface Listener {
        void onPageChanged(int page, int total);
        void onChapterEdge(int dir);
        void onTapCenter();
    }

    private final List<Page> pages = new ArrayList<>();
    private CharSequence bookText = "";
    private Listener listener;
    private int page;
    private float lineMult = 1.7f;
    private int pendingPct = -1, pendingOffset = -1;
    private int highlightStart = -1, highlightEnd = -1;
    private int highlightColor = 0x99FFD180;

    private static final class Page {
        final int start, end;
        Page(int s, int e) { start = s; end = e; }
    }

    public PageTextView(Context c) {
        super(c);
        setIncludeFontPadding(false);
        setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        setTextIsSelectable(true);
        setClickable(true);
        setFocusable(false);
        setPadding(Ui.dp(c, 22), Ui.dp(c, 18), Ui.dp(c, 22), Ui.dp(c, 22));
    }

    public void setListener(Listener l) { listener = l; }

    public void setType(float sp, float mult) {
        int anchor = pageStart();
        lineMult = mult;
        setTextSize(sp);
        setLineSpacing(0, mult);
        rebuild(anchor);
    }

    public void setColors(int paper, int inkColor) {
        setTextColor(inkColor);
        setBackgroundColor(paper);
    }

    public void setBookText(CharSequence s) {
        bookText = s == null ? "" : s;
        highlightStart = -1;
        highlightEnd = -1;
        page = 0;
        pendingPct = -1;
        pendingOffset = -1;
        rebuild(0);
        post(() -> {
            if (getWidth() > 0 && getHeight() > 0) rebuild(pageStart());
        });
    }

    public int getPage() { return page; }
    public int getPageCount() { return Math.max(1, pages.size()); }

    /** 当前页在整章正文中的起始字符位置。 */
    public int getOffset() { return pageStart(); }

    /** 朗读时高亮正在读的句子；传 -1 清除。 */
    public void setHighlight(int start, int end) {
        highlightStart = Math.max(0, start);
        highlightEnd = Math.max(highlightStart, end);
        int idx = page;
        if (!pages.isEmpty()) {
            for (int i = 0; i < pages.size(); i++) {
                Page pg = pages.get(i);
                if (highlightStart >= pg.start && highlightStart < pg.end) { idx = i; break; }
            }
        }
        setPage(idx, false);
    }

    public void clearHighlight() {
        highlightStart = -1;
        highlightEnd = -1;
        if (!pages.isEmpty()) setPage(page, false);
    }

    public int getPercent() {
        int n = pages.size();
        if (n <= 1) return 0;
        return Math.max(0, Math.min(100, Math.round(page * 100f / (n - 1))));
    }

    public void gotoPercent(int pct) {
        pendingOffset = -1;
        if (pages.isEmpty()) { pendingPct = Math.max(0, Math.min(100, pct)); return; }
        int n = pages.size();
        setPage(n <= 1 ? 0 : Math.round(Math.max(0, Math.min(100, pct)) * (n - 1) / 100f), false);
    }

    public void gotoOffset(int offset) {
        pendingPct = -1;
        if (pages.isEmpty()) { pendingOffset = Math.max(0, offset); return; }
        int lo = 0, hi = pages.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (pages.get(mid).end <= offset) lo = mid + 1; else hi = mid;
        }
        setPage(lo, false);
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

    private int pageStart() {
        if (pages.isEmpty()) return 0;
        return pages.get(Math.max(0, Math.min(page, pages.size() - 1))).start;
    }

    private void setPage(int idx, boolean animate) {
        if (pages.isEmpty()) return;
        int old = page;
        page = Math.max(0, Math.min(pages.size() - 1, idx));
        Page pg = pages.get(page);
        renderPage(pg);
        if (animate && page != old) {
            float from = page > old ? Ui.dp(getContext(), 20) : -Ui.dp(getContext(), 20);
            setTranslationX(from);
            animate().translationX(0f).setDuration(160).start();
        }
        if (listener != null) listener.onPageChanged(page, pages.size());
    }

    private void renderPage(Page pg) {
        SpannableStringBuilder sb = new SpannableStringBuilder(bookText, pg.start, Math.max(pg.start, pg.end));
        if (highlightStart >= 0 && highlightEnd > highlightStart) {
            int from = Math.max(pg.start, highlightStart);
            int to = Math.min(pg.end, highlightEnd);
            if (from < to) sb.setSpan(new BackgroundColorSpan(highlightColor),
                    from - pg.start, to - pg.start, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        super.setText(sb);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w > 0 && h > 0) rebuild(pageStart());
    }

    private void rebuild(int anchor) {
        pages.clear();
        int len = bookText.length();
        int w = getWidth() - getPaddingLeft() - getPaddingRight();
        int h = getHeight() - getPaddingTop() - getPaddingBottom();

        if (len == 0) {
            pages.add(new Page(0, 0));
            super.setText("");
            return;
        }
        if (w <= 0 || h <= 0) {
            pages.add(new Page(0, len));
            return;
        }
        TextPaint paint = getPaint();
        paint.setTextSize(getTextSize());
        paint.setColor(getCurrentTextColor());
        int start = 0;
        while (start < len && pages.size() < 40000) {
            int end = fitEnd(start, len, w, h, paint);
            if (end <= start) end = Math.min(len, start + 1);
            pages.add(new Page(start, end));

            start = end;
        }
        if (pages.isEmpty()) pages.add(new Page(0, Math.min(len, 1)));
        int target;
        if (pendingOffset >= 0) {
            int off = pendingOffset;
            pendingOffset = -1;
            int lo = 0, hi = pages.size() - 1;
            while (lo < hi) {
                int mid = (lo + hi) / 2;
                if (pages.get(mid).end <= off) lo = mid + 1; else hi = mid;
            }
            target = lo;
        } else if (pendingPct >= 0) {
            int n = pages.size();
            target = n <= 1 ? 0 : Math.round(pendingPct * (n - 1) / 100f);
            pendingPct = -1;
        } else {
            target = 0;
            for (int i = 0; i < pages.size(); i++) {
                if (pages.get(i).end <= anchor) target = i + 1;
                else break;
            }
            target = Math.max(0, Math.min(pages.size() - 1, target));
        }
        page = target;
        Page pg = pages.get(page);
        renderPage(pg);
        if (listener != null) listener.onPageChanged(page, pages.size());
    }

    private int fitEnd(int start, int len, int width, int height, TextPaint paint) {
        int hi = Math.min(len, start + 12000);
        int lo = start + 1;
        int best = Math.min(len, start + 1);
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (makeLayout(start, mid, width, paint).getHeight() <= height) {
                best = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        StaticLayout l = makeLayout(start, best, width, paint);
        int line = Math.max(0, l.getLineCount() - 1);
        int end = l.getLineCount() == 0 ? best : l.getLineEnd(line);
        return Math.max(start + 1, Math.min(len, end));
    }

    private StaticLayout makeLayout(int start, int end, int width, TextPaint paint) {
        return StaticLayout.Builder.obtain(bookText, start, end, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, lineMult)
                .setIncludePad(false)
                .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .build();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); downAt = System.currentTimeMillis();
                super.onTouchEvent(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(e.getX() - downX) > Ui.dp(getContext(), 10)
                        || Math.abs(e.getY() - downY) > Ui.dp(getContext(), 10)) {
                    super.onTouchEvent(e);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (hasSelection() || System.currentTimeMillis() - downAt > 600) {
                    return super.onTouchEvent(e);
                }
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                float min = Ui.dp(getContext(), 34);
                if (Math.abs(dx) > min && Math.abs(dx) > Math.abs(dy)) {
                    if (dx < 0) nextPage(); else prevPage();
                } else if (Math.abs(dx) < Ui.dp(getContext(), 12) && Math.abs(dy) < Ui.dp(getContext(), 12)) {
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


    private float downX, downY;
    private long downAt;

    @Override public boolean performClick() { super.performClick(); return true; }
}
