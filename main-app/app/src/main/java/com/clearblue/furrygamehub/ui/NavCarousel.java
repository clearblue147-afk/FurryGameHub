package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 小屏手机用的底栏：一屏正好 5 格，左右都能一直滑、滑到头绕回另一端。
 *
 * 用的是「窗口」做法而不是把整条摆三份：任何时刻只画 7 格（正中 1 格 + 左右各 3 格），
 * 格子里的栏目按取模从 8 栏里循环取。滑到哪一格就把窗口整体挪一格再重画，
 * 所以永远碰不到头，也不会出现「同一栏在两个副本里同时被点亮」。
 *
 * 选中（正中）那一格才显示文字：图标往上顶一点、文字从下面淡入，约 0.15 秒缓出。
 */
public class NavCarousel extends ViewGroup {

    public interface OnPick { void onPick(int tab); }

    private static final int VISIBLE = 5;
    private static final int SIDE = 3;             /* 正中左右各留 3 格，拖动时不露白 */
    private static final int CELLS = SIDE * 2 + 1;
    private static final long MS = 150;

    private final int[] tabs;
    private final String[] titles;
    private final int[] icons;
    private final int[] iconsOn;
    private final int primary;
    private final int textSub;
    private final Drawable pill;
    private final float factor;

    private final List<Cell> cells = new ArrayList<Cell>();
    private int cellW;
    private int centerPos;      /* 正中那一格在 tabs 里的下标 */
    private float offset;       /* 拖动中的偏移，单位是「格」 */
    private OnPick onPick;
    private boolean dragging;
    private boolean sliding;   /* 程序滑动（传送带）过程中不点亮任何一格，避免格子一路闪 */
    private float downX;

    private static final class Cell {
        FrameLayout box;
        View pill;
        ImageView icon;
        TextView label;
        int tab;
        boolean on;
    }

    public NavCarousel(Context c, int[] tabs, String[] titles, int[] icons, int[] iconsOn,
                       int primary, int textSub, Drawable pill, float factor) {
        super(c);
        /* 自绘的底栏对读屏是一块空白：至少给个名字，TalkBack 能念出来 */
        try {
            StringBuilder names = new StringBuilder();
            for (String t : titles) {
                if (names.length() > 0) names.append(" ");
                names.append(t);
            }
            setContentDescription(names.toString());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "NavCarousel"); }
        this.tabs = tabs;
        this.titles = titles;
        this.icons = icons;
        this.iconsOn = iconsOn;
        this.primary = primary;
        this.textSub = textSub;
        this.pill = pill;
        this.factor = Math.max(0f, factor);
        setClipChildren(false);
        setClipToPadding(false);
        rebuild();
    }

    public void setOnPick(OnPick l) { onPick = l; }

    private int tabAt(int pos) {
        int n = tabs.length;
        if (n <= 0) return -1;
        return tabs[((pos % n) + n) % n];
    }

    private int posOf(int tab) {
        for (int i = 0; i < tabs.length; i++) if (tabs[i] == tab) return i;
        return -1;
    }

    /** 重建这一窗 7 格：位置从 centerPos-SIDE 到 centerPos+SIDE。 */
    private void rebuild() {
        removeAllViews();
        cells.clear();
        for (int i = 0; i < CELLS; i++) {
            int pos = centerPos + i - SIDE;
            int tab = tabAt(pos);
            if (tab < 0) continue;
            Cell cell = makeCell(tab);
            cells.add(cell);
            addView(cell.box);
        }
        paint(false);
        requestLayout();
        invalidate();
    }

    private Cell makeCell(final int tab) {
        Cell cell = new Cell();
        cell.tab = tab;

        FrameLayout box = new FrameLayout(getContext());
        box.setClipChildren(false);
        box.setClickable(true);
        box.setFocusable(true);
        box.setContentDescription(titles[tab]);

        View pillView = new View(getContext());
        if (pill != null) {
            Drawable d = pill.getConstantState() != null ? pill.getConstantState().newDrawable() : pill;
            pillView.setBackground(d);
        }
        pillView.setAlpha(0f);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        int m = Ui.dp(getContext(), 4);
        plp.setMargins(m, Ui.dp(getContext(), 6), m, Ui.dp(getContext(), 6));
        box.addView(pillView, plp);

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(0, Ui.dp(getContext(), 8), 0, Ui.dp(getContext(), 6));
        content.setClipChildren(false);
        content.setClickable(false);

        ImageView icon = new ImageView(getContext());
        icon.setImageResource(icons[tab]);
        content.addView(icon, new LinearLayout.LayoutParams(
                Ui.dp(getContext(), 23), Ui.dp(getContext(), 23)));

        TextView label = new TextView(getContext());
        label.setText(titles[tab]);
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9.5f);
        label.setTextColor(textSub);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setPadding(0, Ui.dp(getContext(), 3), 0, 0);
        label.setVisibility(View.INVISIBLE);
        label.setAlpha(0f);
        content.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        box.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        box.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (dragging || onPick == null) return;
                onPick.onPick(tab);
            }
        });

        cell.box = box;
        cell.pill = pillView;
        cell.icon = icon;
        cell.label = label;
        return cell;
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = MeasureSpec.getSize(hSpec);
        cellW = Math.max(1, w / VISIBLE);
        int childH = Math.max(1, h - Ui.dp(getContext(), 2));
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            ch.measure(MeasureSpec.makeMeasureSpec(cellW, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(childH, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(w, h);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        if (w <= 0 || cellW <= 0) return;
        int baseX = (w - cellW) / 2;
        int top = Ui.dp(getContext(), 1);
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            int slot = i - SIDE;                       /* 相对正中的格数 */
            int x = Math.round(baseX + (slot + offset) * cellW);
            c.box.layout(x, top, x + cellW, h - Ui.dp(getContext(), 1));
        }
    }

    private void paint(boolean animate) {
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            boolean on = i == SIDE && !sliding;        /* 只有正中那一格是选中；滑动途中先都不点亮 */
            if (on == c.on && !animate) continue;
            c.on = on;
            c.icon.setImageResource(on ? iconsOn[c.tab] : icons[c.tab]);
            c.label.setTextColor(on ? primary : textSub);
            if (animate && factor > 0f) {
                c.icon.animate().cancel();
                c.label.animate().cancel();
                c.pill.animate().cancel();
                c.icon.animate().translationY(on ? -Ui.dp(getContext(), 2) : 0f)
                        .setDuration((long) (MS * factor))
                        .setInterpolator(new DecelerateInterpolator(2f)).start();
                if (on) {
                    c.label.setVisibility(View.VISIBLE);
                    c.label.setAlpha(0f);
                    c.label.setTranslationY(Ui.dp(getContext(), 7));
                    c.label.animate().alpha(1f).translationY(0f)
                            .setDuration((long) (MS * factor))
                            .setInterpolator(new DecelerateInterpolator(2f)).start();
                } else {
                    c.label.animate().alpha(0f).translationY(Ui.dp(getContext(), 7))
                            .setDuration((long) (MS * factor))
                            .setInterpolator(new DecelerateInterpolator(2f))
                            .withEndAction(new Runnable() {
                                @Override public void run() { c.label.setVisibility(View.INVISIBLE); }
                            }).start();
                }
                c.pill.animate().alpha(on ? 1f : 0f).setDuration((long) (MS * factor)).start();
            } else {
                c.icon.setTranslationY(on ? -Ui.dp(getContext(), 2) : 0f);
                c.label.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
                c.label.setAlpha(on ? 1f : 0f);
                c.label.setTranslationY(0f);
                c.pill.setAlpha(on ? 1f : 0f);
            }
        }
    }

    private android.animation.ValueAnimator slideAnim;

    /**
     * 外部换页时调用：色块像传送带一样从当前这一栏「走过去」，隔几格就走几格。
     * 以前这里只按一格平移，选「个人」之后点「主页」，窗口内容瞬间换成开头那几栏，
     * 看起来就是一下子瞬移到最前面；现在是按真实距离连续滚过去，一直循环，不会跳。
     */
    public void setSelected(int tab, boolean animate) {
        int pos = posOf(tab);
        if (pos < 0) return;
        if (slideAnim != null) {
            android.animation.ValueAnimator old = slideAnim;
            slideAnim = null;
            old.cancel();
            sliding = false;
        }
        if (cells.isEmpty() || cellW <= 0) {
            /* 还没量出宽度（界面刚重建时就是这样）：窗口必须围绕真正选中的那一栏重建。
               以前只改 centerPos 不重建，格子还停在「主页」居中那一窗，
               于是页面是「我的」、底栏却亮着主页，再点「我的」也没反应。 */
            centerPos = pos;
            offset = 0f;
            rebuild();
            return;
        }
        if (pos == centerPos && Math.abs(offset) < 0.001f) {
            paint(animate);
            requestLayout();
            return;
        }
        int n = tabs.length;
        /* 选「个人」再点「主页」时按栏目顺序一路循环过去（6 格），而不是回头走 2 格。 */
        int dist = pos - centerPos;
        if (dist > n / 2) dist -= n;
        if (dist < -n / 2) dist += n;
        if (!animate || factor <= 0f || dist == 0) {
            centerPos = pos;
            offset = 0f;
            rebuild();
            paint(false);
            return;
        }
        final int start = centerPos;
        final int total = dist;
        sliding = true;          /* 需要走过的格数，正数表示往后走 */
        final int duration = (int) (Math.min(560, 180 + Math.abs(total) * 60) * factor);
        android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f);
        slideAnim = anim;
        anim.setDuration(duration);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            private int lastSteps = 0;
            @Override public void onAnimationUpdate(android.animation.ValueAnimator a) {
                float p = ((Number) a.getAnimatedValue()).floatValue();
                float o = -total * p;                 /* 内容整体位移，单位格 */
                int steps = Math.round(o);
                if (steps != lastSteps) {
                    lastSteps = steps;
                    int nn = tabs.length;
                    centerPos = ((start - steps) % nn + nn) % nn;
                    rebuild();
                    paint(false);
                }
                offset = o - steps;
                requestLayout();
            }
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (slideAnim != anim) return;
                slideAnim = null;
                sliding = false;
                int nn = tabs.length;
                centerPos = ((start + total) % nn + nn) % nn;   /* 落点必须是点的那一栏，别取反 */
                offset = 0f;
                rebuild();
                paint(true);
            }
        });
        anim.start();
    }

    /** 无障碍：TalkBack 只认 performClick，覆写了 onTouchEvent 的类必须补上这一条，行为不变。 */
    @Override public boolean performClick() {
        return super.performClick();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                dragging = false;
                downX = e.getX();
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                if (!dragging && Math.abs(dx) < Ui.dp(getContext(), 4)) return true;
                dragging = true;
                downX = e.getX();
                offset -= dx / (float) cellW;
                if (offset > 1.2f) offset = 1.2f;
                if (offset < -1.2f) offset = -1.2f;
                requestLayout();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (!dragging) return true;
                int k = Math.round(offset);
                offset = 0f;
                int n = tabs.length;
                centerPos = ((centerPos - k) % n + n) % n;
                rebuild();
                paint(true);
                dragging = false;
                if (onPick != null) onPick.onPick(tabs[centerPos]);
                return true;
            }
            default:
                return super.onTouchEvent(e);
        }
    }
}
