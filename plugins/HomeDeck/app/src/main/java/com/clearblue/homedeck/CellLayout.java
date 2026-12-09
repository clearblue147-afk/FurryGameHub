package com.clearblue.homedeck;

import android.content.Context;
import android.graphics.RectF;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * Launcher3 风格的 CellLayout：只负责一页的时钟、格子、滚动、焦点和拖拽落点高亮。
 * 配置、启动、文件夹、菜单和跨页翻页全部通过 Host 回调，不直接依赖 Activity 内部字段。
 */
final class CellLayout extends FrameLayout {

    interface Host {
        DeskConfig cfg();
        int dp(float v);
        boolean locked();
        void openSearch();
        void openDrawer();
        void openPanel();
        void showFolder(DeskConfig.DeskItem folder, String focus);
        void launchApp(String pkg);
        void folderMenu(DeskConfig.DeskItem folder);
        void beginDrag(String pkg, int pageIndex, View source);
        void appMenu(String pkg);
        void toast(String msg);
        void attachWidget(FrameLayout box, int page);
        void scrollToPage(int page, boolean smooth);
        int pageCount();
        void rebuildAllPages(int page);
        void onPageDrop(CellLayout page, float x, float y);
        int dur(int ms);
    }

    final int index;
    final ScrollView scroll;
    final LinearLayout col;
    final LinearLayout clockBox;
    final FrameLayout widgetBox;
    final TextView time;
    final TextView date;
    final LinearLayout grid;
    final List<Cell> cells = new ArrayList<>();
    private final List<DeskConfig.DeskItem> displayItems = new ArrayList<>();
    private final Host host;
    private View highlighted;
    private String focus;
    private int layoutStyle;
    private DeskConfig.Page dataPage;
    private Runnable flipTask;
    private int flipTarget = -1;

    CellLayout(Context c, int idx, Host host) {
        super(c);
        this.index = idx;
        this.host = host;
        setClipChildren(false);

        scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        // 不再额外留白；内容直接铺到安全区底部，背景照常显示。
        addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(10), dp(16), dp(8));
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));

        widgetBox = new FrameLayout(c);
        col.addView(widgetBox, new LinearLayout.LayoutParams(-1, -2));

        clockBox = new LinearLayout(c);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setPadding(dp(4), dp(12), dp(4), dp(8));
        col.addView(clockBox, new LinearLayout.LayoutParams(-1, -2));

        time = new TextView(c);
        time.setTextSize(34);
        time.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        time.setIncludeFontPadding(false);
        clockBox.addView(time);

        date = new TextView(c);
        date.setTextSize(11);
        date.setPadding(0, dp(3), 0, 0);
        clockBox.addView(date);

        grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        col.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        scroll.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                host.openPanel();
                return true;
            }
        });
        setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View v, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return true;
                    case DragEvent.ACTION_DRAG_ENTERED:
                    case DragEvent.ACTION_DRAG_LOCATION:
                        highlight(indexAt(event.getX(), event.getY()));
                        autoScrollDuringDrag(event.getY());
                        return true;
                    case DragEvent.ACTION_DROP:
                        host.onPageDrop(CellLayout.this, event.getX(), event.getY());
                        return true;
                    case DragEvent.ACTION_DRAG_ENDED:
                        clearHighlight();
                        cancelEdgeFlip();
                        return true;
                }
                return false;
            }
        });
    }

    void bind() {
        DeskConfig.Page p = page();
        clockBox.setVisibility(p.clock ? View.VISIBLE : View.GONE);
        paintClock();
        applyStyle();
        rebuildGrid();
        host.attachWidget(widgetBox, index);
    }

    void setDataPage(DeskConfig.Page p) {
        this.dataPage = p;
        rebuildGrid();
    }

    void setLayoutStyle(int style) {
        this.layoutStyle = Math.max(0, Math.min(3, style));
        rebuildGrid();
    }

    void setTopInset(int inset) {
        col.setPadding(dp(16), inset + dp(10), dp(16), dp(8));
    }

    void paintClock() {
        DeskConfig.Page p = page();
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        String pattern = h24 ? "HH:mm" : "h:mm";
        time.setText(new SimpleDateFormat(pattern, Locale.getDefault()).format(now));
        String best = DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMdEEE");
        try {
            date.setText(new SimpleDateFormat(best, Locale.getDefault()).format(now));
        } catch (Throwable t) {
            date.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now));
        }
        clockBox.setVisibility(p.clock ? View.VISIBLE : View.GONE);
    }

    void applyStyle() {
        DeskConfig.Page p = page();
        int text = Palette.readable(Palette.c(p.palette, 3), Palette.c(p.palette, 0));
        time.setTextColor(text);
        date.setTextColor(Palette.c(p.palette, 4));
        for (Cell cell : cells) cell.apply(p, text);
    }

    private DeskConfig.Page page() {
        return dataPage != null ? dataPage : host.cfg().page(index);
    }

    void rebuildGrid() {
        grid.removeAllViews();
        cells.clear();
        displayItems.clear();
        DeskConfig.Page p = page();
        if (p.items.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(R.string.empty_tip);
            empty.setTextSize(12);
            empty.setTextColor(Palette.c(p.palette, 4));
            empty.setGravity(Gravity.CENTER);
            empty.setLineSpacing(dp(5), 1f);
            empty.setPadding(dp(20), dp(22), dp(20), dp(22));
            empty.setBackground(round(withAlpha(Palette.c(p.palette, 2), 0xB3), 18,
                    Palette.c(p.palette, 7), 1));
            grid.addView(empty, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        List<DeskConfig.DeskItem> display = new ArrayList<>(p.items);
        Collections.sort(display, new Comparator<DeskConfig.DeskItem>() {
            @Override
            public int compare(DeskConfig.DeskItem a, DeskConfig.DeskItem b) {
                String na = nameOf(a);
                String nb = nameOf(b);
                int ra = Pinyin.rank(na);
                int rb = Pinyin.rank(nb);
                if (ra != rb) return ra < rb ? -1 : 1;
                int c = Pinyin.key(na).compareTo(Pinyin.key(nb));
                if (c != 0) return c;
                return na.compareToIgnoreCase(nb);
            }
        });
        displayItems.addAll(display);

        int cols = layoutCols(p);
        String section = null;
        LinearLayout row = null;
        int inRow = cols;
        for (int i = 0; i < display.size(); i++) {
            DeskConfig.DeskItem it = display.get(i);
            String name = nameOf(it);
            String key = Pinyin.section(name);
            if (!key.equals(section)) {
                if (row != null) fillRow(row, inRow, cols);
                section = key;
                row = null;
                inRow = cols;
                TextView head = new TextView(getContext());
                head.setText(key);
                head.setTextSize(13);
                head.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                head.setTextColor(Palette.c(p.palette, 4));
                head.setPadding(dp(6), dp(10), dp(6), dp(2));
                grid.addView(head, new LinearLayout.LayoutParams(-1, -2));
            }
            if (row == null || inRow >= cols) {
                row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.TOP);
                grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
                inRow = 0;
            }
            Cell cell = new Cell(it, i);
            cells.add(cell);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.bottomMargin = dp(13);
            row.addView(cell, lp);
            inRow++;
        }
        if (row != null) fillRow(row, inRow, cols);
        applyStyle();
        setFocus(focus);
    }

    private int layoutCols(DeskConfig.Page p) {
        switch (layoutStyle) {
            case 1: return 6;
            case 2: return 4;
            case 3: return 3;
            default: return 5;
        }
    }

    private int iconSide() {
        switch (layoutStyle) {
            case 1: return 44;
            case 2: return 56;
            case 3: return 66;
            default: return 52;
        }
    }

    private void fillRow(LinearLayout row, int inRow, int cols) {
        int remain = cols - inRow;
        if (remain <= 0) return;
        View spacer = new View(getContext());
        spacer.setFocusable(false);
        spacer.setClickable(false);
        row.addView(spacer, new LinearLayout.LayoutParams(0, -2, remain));
    }

    private String nameOf(DeskConfig.DeskItem it) {
        if (it == null) return "";
        if (it.isFolder()) {
            if (it.name != null && !it.name.isEmpty()) return it.name;
            return getContext().getString(R.string.folder_default);
        }
        return displayName(it);
    }

    void revealApp(String pkg) {
        for (final Cell c : cells) {
            if (!c.item.contains(pkg)) continue;
            int[] cellLoc = new int[2];
            int[] scrollLoc = new int[2];
            c.getLocationInWindow(cellLoc);
            scroll.getLocationInWindow(scrollLoc);
            int delta = (cellLoc[1] - scrollLoc[1])
                    - (scroll.getHeight() - c.getHeight()) / 2;
            if (Math.abs(delta) > dp(4)) {
                scroll.smoothScrollBy(0, delta);
            }
            c.setFocused(true);
            c.animate().scaleX(1.12f).scaleY(1.12f).setDuration(160)
                    .withEndAction(new Runnable() {
                        @Override public void run() {
                            c.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
                        }
                    }).start();
            return;
        }
    }

    DeskConfig.DeskItem itemAt(float x, float y) {
        int i = strictIndexAt(x, y);
        if (i < 0 || i >= cells.size()) return null;
        return cells.get(i).item;
    }

    int configIndexAt(float x, float y) {
        int i = indexAt(x, y);
        if (i >= cells.size()) return page().items.size();
        if (i < 0) i = 0;
        DeskConfig.DeskItem it = cells.get(i).item;
        int ci = page().items.indexOf(it);
        return ci < 0 ? i : ci;
    }

    int indexAt(float x, float y) {
        int n = cells.size();
        if (n == 0) return 0;
        int[] my = new int[2];
        getLocationInWindow(my);
        for (int i = 0; i < n; i++) {
            Cell cell = cells.get(i);
            int[] loc = new int[2];
            cell.getLocationInWindow(loc);
            float cx = loc[0] - my[0] + cell.getWidth() / 2f;
            float cy = loc[1] - my[1] + cell.getHeight() / 2f;
            if (Math.abs(y - cy) < cell.getHeight() * 0.62f
                    && Math.abs(x - cx) < cell.getWidth() * 0.92f) {
                return i;
            }
        }
        if (n > 0) {
            Cell last = cells.get(n - 1);
            int[] loc = new int[2];
            last.getLocationInWindow(loc);
            int ly = loc[1] - my[1] + last.getHeight();
            if (y > ly) return n;
        }
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            Cell cell = cells.get(i);
            int[] loc = new int[2];
            cell.getLocationInWindow(loc);
            xs[i] = loc[0] - my[0] + cell.getWidth() / 2f;
            ys[i] = loc[1] - my[1] + cell.getHeight() / 2f;
        }
        int nativeIdx = NativeCore.nearestIndex(x, y, xs, ys);
        if (nativeIdx >= 0 && nativeIdx < n) return nativeIdx;
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            float d = (xs[i] - x) * (xs[i] - x) + (ys[i] - y) * (ys[i] - y);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    int strictIndexAt(float x, float y) {
        int[] my = new int[2];
        getLocationInWindow(my);
        int n = cells.size();
        float[] lefts = new float[n];
        float[] tops = new float[n];
        float[] widths = new float[n];
        float[] heights = new float[n];
        for (int i = 0; i < n; i++) {
            Cell cell = cells.get(i);
            int[] loc = new int[2];
            cell.getLocationInWindow(loc);
            lefts[i] = loc[0] - my[0];
            tops[i] = loc[1] - my[1];
            widths[i] = cell.getWidth();
            heights[i] = cell.getHeight();
        }
        if (NativeCore.available()) {
            return NativeCore.strictIndex(x, y, lefts, tops, widths, heights);
        }
        for (int i = 0; i < n; i++) {
            float left = lefts[i];
            float top = tops[i];
            float w = widths[i];
            float h = heights[i];
            if (w <= 0 || h <= 0) continue;
            if (x > left + w * 0.2f && x < left + w * 0.8f
                    && y > top + h * 0.2f && y < top + h * 0.8f) {
                return i;
            }
        }
        return -1;
    }

    void highlight(int i) {
        clearHighlight();
        if (i >= 0 && i < cells.size()) {
            highlighted = cells.get(i);
            highlighted.setBackground(round(0x00000000, 14, 0x66FFFFFF, 1));
        }
    }

    void clearHighlight() {
        if (highlighted != null) {
            highlighted.setBackgroundColor(0);
            highlighted = null;
        }
    }

    void cancelEdgeFlip() {
        if (flipTask != null) removeCallbacks(flipTask);
        flipTask = null;
        flipTarget = -1;
    }

    void edgeFlip(float x) {
        int target = -1;
        if (x < dp(40) && index > 0) target = index - 1;
        else if (x > getWidth() - dp(40) && index < host.pageCount() - 1) target = index + 1;
        if (target == flipTarget) return;
        cancelEdgeFlip();
        flipTarget = target;
        if (target < 0) return;
        final int page = target;
        flipTask = new Runnable() {
            @Override
            public void run() {
                host.scrollToPage(page, false);
            }
        };
        postDelayed(flipTask, 650);
    }

    void autoScrollDuringDrag(float y) {
        int h = getHeight();
        if (y > h - dp(110)) scroll.scrollBy(0, dp(14));
        else if (y < dp(96)) scroll.scrollBy(0, -dp(14));
    }

    void hideCells() {
        for (Cell c : cells) c.setAlpha(0f);
    }

    Cell cellFor(DeskConfig.DeskItem it) {
        for (Cell c : cells) if (c.item == it) return c;
        return null;
    }

    java.util.Map<String, RectF> captureRects() {
        java.util.Map<String, RectF> out = new HashMap<>();
        int[] pageLoc = new int[2];
        getLocationInWindow(pageLoc);
        for (Cell c : cells) {
            int[] loc = new int[2];
            c.getLocationInWindow(loc);
            out.put(itemKey(c.item), new RectF(loc[0] - pageLoc[0], loc[1] - pageLoc[1],
                    loc[0] - pageLoc[0] + c.getWidth(), loc[1] - pageLoc[1] + c.getHeight()));
        }
        return out;
    }

    void animateFrom(java.util.Map<String, RectF> old) {
        if (old == null) return;
        for (Cell c : cells) {
            RectF r = old.get(itemKey(c.item));
            if (r == null && c.item.isFolder() && !c.item.apps().isEmpty()) {
                r = old.get("A:" + c.item.apps().get(0));
            }
            if (r == null) {
                c.setAlpha(0f);
                c.animate().alpha(1f).setDuration(180).start();
                continue;
            }
            int[] pageLoc = new int[2];
            getLocationInWindow(pageLoc);
            int[] loc = new int[2];
            c.getLocationInWindow(loc);
            float dx = r.left - (loc[0] - pageLoc[0]);
            float dy = r.top - (loc[1] - pageLoc[1]);
            if (Math.abs(dx) < 1 && Math.abs(dy) < 1) continue;
            c.setTranslationX(dx);
            c.setTranslationY(dy);
            c.animate().translationX(0f).translationY(0f)
                    .setDuration(host.dur(300))
                    .setInterpolator(new android.animation.TimeInterpolator() {
                        @Override
                        public float getInterpolation(float t) {
                            return NativeCore.easeOutCubic(t);
                        }
                    })
                    .start();
        }
    }

    void setFocus(String pkg) {
        focus = pkg;
        for (Cell c : cells) c.setFocused(pkg != null && c.item.contains(pkg));
    }

    private String displayName(DeskConfig.DeskItem it) {
        if (it.label != null && !it.label.isEmpty()) return it.label;
        return IconCache.label(getContext().getPackageManager(), it.pkg);
    }

    private String itemKey(DeskConfig.DeskItem it) {
        if (it.isFolder()) return "F:" + it.id;
        return "A:" + it.pkg;
    }

    private int dp(float v) {
        return host.dp(v);
    }

    private int dur(int ms) {
        return host.dur(ms);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private static android.graphics.drawable.GradientDrawable round(int color, int radius, int stroke, int strokeW) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(radius);
        if (strokeW > 0) gd.setStroke(strokeW, stroke);
        return gd;
    }

    final class Cell extends LinearLayout {
        final DeskConfig.DeskItem item;
        final int pos;
        ImageView icon;
        FrameLayout iconBox;
        final TextView label;
        final List<ImageView> minis = new ArrayList<>();

        Cell(DeskConfig.DeskItem it, int indexPos) {
            super(CellLayout.this.getContext());
            item = it;
            pos = indexPos;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(dp(2), dp(2), dp(2), dp(2));
            String desc = it.isFolder() ? (it.name == null ? getContext().getString(R.string.folder_default) : it.name)
                    : displayName(it);
            setContentDescription(desc);

            if (it.isFolder()) {
                buildFolderIcon();
                label = new TextView(getContext());
            } else {
                iconBox = new FrameLayout(getContext());
                icon = new ImageView(getContext());
                icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                int side = iconSide();
                iconBox.addView(icon, new FrameLayout.LayoutParams(dp(side), dp(side)));
                IconCache.load(getContext(), icon, it.pkg);
                addView(iconBox, new LinearLayout.LayoutParams(dp(side), dp(side)));
                label = new TextView(getContext());
                if (host.cfg().badgeEnabled) {
                    int count = BadgeService.count(it.pkg);
                    if (count > 0) {
                        TextView dot = new TextView(getContext());
                        dot.setText(count > 99 ? "99+" : String.valueOf(count));
                        dot.setTextSize(8);
                        dot.setTextColor(0xFFFFFFFF);
                        dot.setPadding(dp(4), 0, dp(4), 0);
                        dot.setBackground(round(0xFFE05B5B, 7, 0, 0));
                        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2);
                        dlp.gravity = Gravity.TOP | Gravity.END;
                        iconBox.addView(dot, dlp);
                    }
                }
            }

            label.setTextSize(11);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            label.setPadding(dp(2), dp(5), dp(2), 0);
            label.setText(it.isFolder()
                    ? (it.name == null || it.name.isEmpty() ? getContext().getString(R.string.folder_default) : it.name)
                    : displayName(it));
            addView(label, new LinearLayout.LayoutParams(-1, -2));

            setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (item.isFolder()) {
                        host.showFolder(item, null);
                    } else {
                        host.launchApp(item.pkg);
                    }
                }
            });
            setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    if (host.locked()) {
                        host.toast(getContext().getString(R.string.desk_locked));
                        return true;
                    }
                    if (item.isFolder()) {
                        host.folderMenu(item);
                        return true;
                    }
                    // 长按直接弹应用菜单，不再进入拖拽。
                    host.appMenu(item.pkg);
                    return true;
                }
            });
        }

        private void buildFolderIcon() {
            FrameLayout frame = new FrameLayout(getContext());
            LinearLayout box = new LinearLayout(getContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(4), dp(4), dp(4), dp(4));
            int mini = dp(18);
            List<String> preview = item.apps();
            for (int r = 0; r < 2; r++) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 2; c++) {
                    int i = r * 2 + c;
                    ImageView iv = new ImageView(getContext());
                    iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(mini, mini);
                    lp.rightMargin = dp(3);
                    lp.bottomMargin = dp(3);
                    row.addView(iv, lp);
                    if (i < preview.size()) {
                        IconCache.load(getContext(), iv, preview.get(i));
                    }
                    minis.add(iv);
                }
                box.addView(row, new LinearLayout.LayoutParams(-2, -2));
            }
            frame.addView(box, new FrameLayout.LayoutParams(dp(52), dp(52)));
            if (preview.size() > 4) {
                TextView more = new TextView(getContext());
                more.setText("+" + (preview.size() - 4));
                more.setTextSize(9);
                more.setTextColor(0xFFFFFFFF);
                more.setPadding(dp(4), 0, dp(4), 0);
                more.setBackground(round(0xCC20242B, 7, 0, 0));
                FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(-2, -2);
                mlp.gravity = Gravity.TOP | Gravity.END;
                frame.addView(more, mlp);
            }
            addView(frame, new LinearLayout.LayoutParams(dp(52), dp(52)));
        }

        void apply(DeskConfig.Page p, int textColor) {
            boolean landscape = getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            if (!item.isFolder()) {
                LinearLayout.LayoutParams ilp = (LinearLayout.LayoutParams) iconBox.getLayoutParams();
                ilp.width = dp(p.iconDp);
                ilp.height = dp(p.iconDp);
                iconBox.setLayoutParams(ilp);
                FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) icon.getLayoutParams();
                flp.width = dp(p.iconDp);
                flp.height = dp(p.iconDp);
                icon.setLayoutParams(flp);
                icon.setBackgroundColor(0);
                icon.setRotation(landscape ? 90f : 0f);
            } else {
                ViewGroup.LayoutParams lp = getChildAt(0).getLayoutParams();
                lp.width = dp(p.iconDp);
                lp.height = dp(p.iconDp);
                getChildAt(0).setLayoutParams(lp);
                getChildAt(0).setRotation(landscape ? 90f : 0f);
            }
            label.setTextSize(p.labelSp);
            label.setTextColor(textColor);
            label.setVisibility(p.hideLabels ? View.GONE : View.VISIBLE);
        }

        void setFocused(boolean on) {
            setBackground(on ? round(0x00000000, 16, 0x66FFFFFF, 2) : null);
        }
    }
}
