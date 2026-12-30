package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 液态玻璃分段选择：选中胶囊像底部导航一样滑过去，
 * 长按后可以沿分段横向拖动，松手落到最近一项；直接点击也会先播放移动动画再回调。
 */
public final class GlassSegment extends android.widget.FrameLayout {
    public interface OnSelect { void onSelect(String key); }

    private final Activity a;
    private final Palette p;
    private final LinearLayout row;
    private final View glow;
    private final View touch;
    private OnSelect listener;
    private String[] keys = new String[0];
    private String[] labels = new String[0];
    private String[] counts = new String[0];
    private String selected = "";
    private int target;
    private boolean dragging;
    private boolean downOnTarget;
    private boolean moved;
    private float downX;
    private float dragAnchorX;
    private float dragStartX;
    private Runnable longPress;
    private final int slop;

    public GlassSegment(Activity a, Palette p) {
        super(a);
        this.a = a;
        this.p = p;
        this.slop = ViewConfiguration.get(a).getScaledTouchSlop();
        setClipChildren(false);
        setClipToPadding(false);
        /* 整个分段控件跳过通用按压倾斜层，否则它的触摸层会被 GlassTouch 抢走。 */
        setTag(R.id.tag_glass_skip_touch, Boolean.TRUE);

        glow = new View(a);
        glow.setBackground(GlassStyle.on(a) ? GlassStyle.selection(a, 18)
                : Ui.bg(a, (p.primary & 0x00FFFFFF) | 0x24000000, 18));
        addView(glow, new LayoutParams(0, 0));

        row = Ui.row(a);
        row.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
        addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        touch = new View(a);
        touch.setBackgroundColor(Color.TRANSPARENT);
        touch.setClickable(true);
        addView(touch, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        touch.setOnTouchListener(new OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                return handle(e);
            }
        });
    }

    public void setOnSelect(OnSelect l) { listener = l; }

    public void setItems(String[] keys, String[] labels, String[] counts, String selected) {
        this.keys = keys;
        this.labels = labels;
        this.counts = counts;
        this.selected = selected;
        row.removeAllViews();
        for (int i = 0; i < keys.length; i++) {
            LinearLayout cell = Ui.col(a);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 3));
            TextView title = Ui.tv(a, labels[i], labels[i].length() >= 4 ? 12f : 13f, p.text, true);
            title.setGravity(Gravity.CENTER);
            TextView count = Ui.tv(a, counts[i], 10.5f, p.textSub, false);
            count.setGravity(Gravity.CENTER);
            count.setSingleLine(true);
            count.setEllipsize(android.text.TextUtils.TruncateAt.END);
            count.setAlpha(0.82f);
            cell.addView(title);
            cell.addView(count);
            row.addView(cell, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        post(new Runnable() {
            @Override public void run() { moveGlow(indexOf(selected), false, null); }
        });
    }

    private int indexOf(String key) {
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(key)) return i;
        return 0;
    }

    private int nearest(float rawX) {
        if (row.getChildCount() == 0) return 0;
        int[] loc = new int[2];
        row.getLocationOnScreen(loc);
        float x = rawX - loc[0] - row.getPaddingLeft();
        float width = Math.max(1, row.getWidth() - row.getPaddingLeft() - row.getPaddingRight());
        float cell = width / row.getChildCount();
        int i = (int) (x / cell);
        return Math.max(0, Math.min(row.getChildCount() - 1, i));
    }

    private void moveGlow(int index, boolean animate, final Runnable end) {
        if (row.getChildCount() == 0) return;
        target = Math.max(0, Math.min(row.getChildCount() - 1, index));
        View cell = row.getChildAt(target);
        if (cell.getWidth() <= 0) {
            post(new Runnable() {
                @Override public void run() { moveGlow(target, false, end); }
            });
            return;
        }
        final float toX = cell.getX() + Ui.dp(a, 2);
        final float toY = Ui.dp(a, 3);
        final float toW = Math.max(1, cell.getWidth() - Ui.dp(a, 4));
        final float toH = Math.max(1, getHeight() - Ui.dp(a, 6));
        LayoutParams lp = (LayoutParams) glow.getLayoutParams();
        if (lp.width != (int) toW || lp.height != (int) toH) {
            lp.width = (int) toW;
            lp.height = (int) toH;
            glow.setLayoutParams(lp);
        }
        glow.animate().cancel();
        glow.setAlpha(1f);
        glow.setPivotX(toW / 2f);
        glow.setPivotY(toH / 2f);
        if (!animate || LocaleHelper.animFactor(a) <= 0f) {
            glow.setTranslationX(toX);
            glow.setTranslationY(toY);
            glow.setScaleX(1f);
            glow.setScaleY(1f);
            if (end != null) end.run();
            return;
        }
        glow.animate().translationX(toX).translationY(toY).scaleX(1f).scaleY(1f)
                .setDuration(240).setInterpolator(GlassAnim.spring())
                .withEndAction(end == null ? null : new Runnable() {
                    @Override public void run() { end.run(); }
                }).start();
    }

    /**
     * 长按后的自由拖动：胶囊不再按格吸附，而是按手指的 rawX 连续移动。
     * 宽度保持一格，滑到哪儿就停到哪儿；松手才用 spring 落到最近一项。
     */
    private void freeMove(float rawX) {
        if (row.getChildCount() == 0) return;
        int idx = nearest(rawX);
        View cell = row.getChildAt(idx);
        if (cell.getWidth() <= 0) return;
        final float w = Math.max(1, cell.getWidth() - Ui.dp(a, 4));
        final float h = Math.max(1, getHeight() - Ui.dp(a, 6));
        LayoutParams lp = (LayoutParams) glow.getLayoutParams();
        if (lp.width != (int) w || lp.height != (int) h) {
            lp.width = (int) w;
            lp.height = (int) h;
            glow.setLayoutParams(lp);
        }
        glow.animate().cancel();
        glow.setAlpha(1f);
        glow.setPivotX(w / 2f);
        glow.setPivotY(h / 2f);
        glow.setScaleX(1f);
        glow.setScaleY(1f);
        float x = dragStartX + (rawX - dragAnchorX);
        float minX = Ui.dp(a, 2);
        float maxX = Math.max(minX, row.getWidth() - Ui.dp(a, 2) - w);
        glow.setTranslationX(Math.max(minX, Math.min(maxX, x)));
        glow.setTranslationY(Ui.dp(a, 3));
    }

    private void select(int index, boolean animate) {
        if (index < 0 || index >= keys.length) return;
        selected = keys[index];
        moveGlow(index, animate, new Runnable() {
            @Override public void run() {
                if (listener != null) listener.onSelect(selected);
            }
        });
    }

    private boolean handle(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX();
                dragAnchorX = downX;
                dragStartX = glow.getTranslationX();
                moved = false;
                dragging = false;
                downOnTarget = nearest(downX) == indexOf(selected);
                target = nearest(downX);
                if (longPress != null) removeCallbacks(longPress);
                longPress = new Runnable() {
                    @Override public void run() {
                        if (!isAttachedToWindow()) return;
                        dragging = true;
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS,
                                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                        freeMove(downX);
                    }
                };
                postDelayed(longPress, 300);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(e.getRawX() - downX);
                if (!dragging && dx > slop) {
                    moved = true;
                    if (longPress != null) removeCallbacks(longPress);
                    dragging = true;
                }
                if (dragging) freeMove(e.getRawX());
                return true;
            case MotionEvent.ACTION_UP:
                if (longPress != null) removeCallbacks(longPress);
                if (dragging || moved) {
                    select(nearest(e.getRawX()), true);
                } else {
                    /* 直接点击也先把胶囊滑过去，再切换内容，不再瞬间跳过去。 */
                    select(nearest(e.getRawX()), true);
                }
                dragging = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (longPress != null) removeCallbacks(longPress);
                dragging = false;
                moveGlow(indexOf(selected), false, null);
                return true;
            default:
                return true;
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!dragging) moveGlow(indexOf(selected), false, null);
    }
}
