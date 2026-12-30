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

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 液态玻璃专用弹层：底部贴边、拖拽条、弹簧上浮；不经过薄荷 Sheet 的居中布局。 */
public final class GlassSheet {
    private GlassSheet() {}

    public static LinearLayout body(Context c, Palette p) {
        LinearLayout col = Ui.col(c);
        col.setBackground(GlassStyle.panel(c, 30));
        col.setPadding(Ui.dp(c, 20), Ui.dp(c, 10), Ui.dp(c, 20), Ui.dp(c, 16));

        LinearLayout gripRow = Ui.row(c);
        gripRow.setGravity(Gravity.CENTER);
        View grip = new View(c);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(GlassStyle.dark(c) ? 0x66FFFFFF : 0x33000000);
        gb.setCornerRadius(Ui.dp(c, 3));
        grip.setBackground(gb);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(c, 38), Ui.dp(c, 5));
        glp.bottomMargin = Ui.dp(c, 14);
        gripRow.addView(grip, glp);
        col.addView(gripRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return col;
    }

    public static TextView title(Context c, Palette p, CharSequence text) {
        TextView t = Ui.tv(c, text, 20, p.text, true);
        t.setLetterSpacing(-0.02f);
        t.setPadding(0, 0, 0, Ui.dp(c, 10));
        return t;
    }

    public static TextView note(Context c, Palette p, CharSequence text) {
        TextView t = Ui.tv(c, text, 13, p.textSub);
        t.setPadding(0, 0, 0, Ui.dp(c, 12));
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    public static LinearLayout row(Context c, Palette p, CharSequence label, CharSequence sub, int labelColor) {
        LinearLayout r = Ui.col(c);
        r.setPadding(Ui.dp(c, 13), Ui.dp(c, 12), Ui.dp(c, 13), Ui.dp(c, 12));
        r.setMinimumHeight(Ui.dp(c, 52));
        r.setBackground(GlassStyle.row(c, p.primary));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 7);
        r.setLayoutParams(lp);
        TextView t = Ui.tv(c, label, 15, labelColor, true);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.tv(c, sub, 12, p.textSub);
            s.setMaxLines(2);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            s.setPadding(0, Ui.dp(c, 3), 0, 0);
            r.addView(s);
        }
        Ui.clickable(c, r, p, 15);
        return r;
    }

    public static LinearLayout choice(Context c, Palette p, CharSequence label, boolean selected) {
        LinearLayout r = Ui.row(c);
        r.setPadding(Ui.dp(c, 13), Ui.dp(c, 12), Ui.dp(c, 13), Ui.dp(c, 12));
        r.setMinimumHeight(Ui.dp(c, 52));
        r.setBackground(GlassStyle.row(c, p.primary));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 7);
        r.setLayoutParams(lp);

        View dot = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(selected ? p.primary : (GlassStyle.dark(c) ? 0x55FFFFFF : 0x29000000));
        dot.setBackground(g);
        r.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 12), Ui.dp(c, 12)));
        r.addView(Ui.hspacer(c, 12));
        r.addView(Ui.tv(c, label, 15, selected ? p.primary : p.text, selected),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Ui.clickable(c, r, p, 15);
        return r;
    }

    public static ScrollView scroll(Context c, View content, int heightDp) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(false);
        sv.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, heightDp)));
        return sv;
    }

    public static int heightDp(Context c, float fraction) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        return Math.max(120, Math.round(m.heightPixels / m.density * fraction));
    }

    public static Dialog show(Context c, Palette p, View body, int fixedHeightDp, boolean tracked) {
        Dialog d = create(c, body, fixedHeightDp);
        if (tracked) Sheet.markLast(d);
        if (GlassStyle.on(c)) {
            installDrag(body, d);
            float factor = LocaleHelper.animFactor(c);
            if (factor > 0f) {
                body.setTranslationY(Ui.dp(c, 72));
                body.setAlpha(0.94f);
                body.setRotationX(4f);
                body.setScaleX(0.96f);
                body.setScaleY(0.96f);
                body.animate().translationY(0f).alpha(1f).rotationX(0f)
                        .scaleX(1f).scaleY(1f)
                        .setDuration((long) (560 * factor))
                        .setInterpolator(GlassAnim.spring())
                        .start();
            }
        }
        return d;
    }

    /** 玻璃抽屉的追手：拖顶部握条时整块跟手，倾角封顶 4°，松手弹回或向下关闭。 */
    private static void installDrag(final View body, final Dialog dialog) {
        if (!(body instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) body;
        if (group.getChildCount() == 0) return;
        final View grip = group.getChildAt(0);
        final float[] down = new float[2];
        final boolean[] dragging = new boolean[1];
        grip.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        body.animate().cancel();
                        down[0] = e.getRawX();
                        down[1] = e.getRawY();
                        dragging[0] = false;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - down[0];
                        float dy = e.getRawY() - down[1];
                        if (Math.abs(dy) > android.view.ViewConfiguration.get(v.getContext()).getScaledTouchSlop()) {
                            dragging[0] = true;
                        }
                        if (!dragging[0]) return true;
                        body.setTranslationY(Math.max(0f, dy));
                        body.setRotationX(clamp(-dy / Math.max(1f, body.getHeight()) * 4f, -4f, 4f));
                        body.setRotation(clamp(dx / Math.max(1f, body.getWidth()) * 4f, -4f, 4f));
                        body.setPivotX(body.getWidth() / 2f);
                        body.setPivotY(body.getHeight() / 2f);
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL: {
                        float dy = body.getTranslationY();
                        if (dragging[0] && e.getActionMasked() == android.view.MotionEvent.ACTION_UP
                                && dy > Ui.dp(v.getContext(), 92)) {
                            dialog.dismiss();
                        } else {
                            body.animate().translationY(0f).rotationX(0f).rotation(0f)
                                    .setDuration(360).setInterpolator(GlassAnim.spring()).start();
                        }
                        dragging[0] = false;
                        return true;
                    }
                    default: return true;
                }
            }
        });
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static Dialog create(Context c, View body, int fixedHeightDp) {
        float screenW = c.getResources().getDisplayMetrics().widthPixels;
        int width = Math.round(screenW) - Ui.dp(c, 16);
        int maxW = Ui.dp(c, 620);
        if (width > maxW) width = maxW;
        /* 地板线按「屏宽的七成」跟 320dp 取小：横屏时屏宽以像素算很大，
           只认 280dp 会把面板压成一条窄缝，字被挤成竖的。 */
        int floorW = Math.min(Ui.dp(c, 320), Math.round(screenW * 0.72f));
        if (width < floorW) width = floorW;

        /* 只有这一层模态背景允许轻微失焦；抽屉玻璃本身不模糊，避免整屏糊成一片。 */
        FrameLayout dialogRoot = new FrameLayout(c);

        LinearLayout shell = Ui.col(c);
        shell.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 8), Ui.dp(c, 8));
        shell.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                fixedHeightDp > 0 ? Ui.dp(c, fixedHeightDp) : ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        dialogRoot.addView(shell, sheetLp);

        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(dialogRoot);
        d.setCanceledOnTouchOutside(true);
        if (!Sheet.canShow(c)) return d;
        final android.app.Activity behind = GlassBlur.activityOf(c);
        if (behind != null) {
            GlassPageCapture.ensure(behind);
            GlassBlur.push(behind);
            /* 不把清理挂在 Dialog.setOnDismissListener 上：调用方（网页弹窗、退出确认等）
               会覆盖这个 listener，模糊就永远留在了页面上。窗口根视图一旦 detach，
               不管从哪个按钮/返回键关闭，都一定会走到这里。 */
            final boolean[] blurPopped = new boolean[1];
            dialogRoot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {}
                @Override public void onViewDetachedFromWindow(View v) {
                    if (blurPopped[0]) return;
                    blurPopped[0] = true;
                    GlassBlur.pop(behind);
                }
            });
            GlassTouch.installClickableTree(dialogRoot);
            GlassTouch.installSurfaces(dialogRoot);
        }
        Window win = d.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            android.view.WindowManager.LayoutParams attrs = win.getAttributes();
            attrs.gravity = Gravity.BOTTOM;
            attrs.dimAmount = 0.12f;
            win.setAttributes(attrs);
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            /* 同上：玻璃弹层是全屏窗口，必须自己要求键盘顶上来，否则底部输入框被遮。 */
            win.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED);
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        try {
            d.show();
        } catch (Throwable t) {
            /* Activity 正在退出时窗口 token 已失效；别再抛 BadToken 把进程带崩。 */
            if (behind != null) GlassBlur.pop(behind);
            try { d.dismiss(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassSheet"); }
            return d;
        }
        Window shown = d.getWindow();
        if (shown != null) {
            shown.setBackgroundDrawable(new ColorDrawable(0x00000000));
            android.view.WindowManager.LayoutParams attrs = shown.getAttributes();
            attrs.gravity = Gravity.BOTTOM;
            attrs.dimAmount = 0.12f;
            shown.setAttributes(attrs);
            shown.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
        return d;
    }
}
