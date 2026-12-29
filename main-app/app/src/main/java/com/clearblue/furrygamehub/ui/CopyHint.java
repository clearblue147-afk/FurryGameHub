package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.L10n;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 长按复制（不弹整屏对话框）：原地给文字套一个方框、底边加粗，再在文字上方（名称）
 * 或下方（ID）浮出一颗「复制」。点它就复制，点别处或复制完自动收回。
 *
 * 用 PopupWindow 而不是往布局里塞视图：浮出的按钮不会把周围内容顶开，
 * 长按前后页面完全不动，只有框和按钮出现/消失。
 */
public final class CopyHint {

    private CopyHint() {}

    /** 给一段文字挂长按复制；chipAbove=true 时「复制」浮在文字上方，否则在下方。 */
    public static void attach(final Activity a, final Palette p, final TextView tv, final boolean chipAbove) {
        if (a == null || tv == null) return;
        tv.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                show(a, p, tv, chipAbove);
                return true;
            }
        });
    }

    private static void show(final Activity a, final Palette p, final TextView tv, boolean chipAbove) {
        final CharSequence text = tv.getText();
        if (TextUtils.isEmpty(text)) return;

        final Drawable original = tv.getBackground();
        final Drawable box = new BoxedBg(p, Ui.dp(a, 6), Ui.dp(a, 2));
        /* 背景换成方框时要保住原来的内边距，否则文字会贴着框线。 */
        tv.setBackground(box);
        tv.setPadding(tv.getPaddingLeft() + Ui.dp(a, 3), tv.getPaddingTop() + Ui.dp(a, 1),
                tv.getPaddingRight() + Ui.dp(a, 3), tv.getPaddingBottom() + Ui.dp(a, 2));

        final TextView chip = Ui.tv(a, L10n.tr(a, "复制", "複製", "Copy"), 12f,
                p.dark ? 0xFF10221C : 0xFFFFFFFF, true);
        chip.setGravity(Gravity.CENTER);
        chip.setSingleLine(true);
        chip.setPadding(Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 6));
        chip.setBackground(Ui.bg(a, p.primary, 14));

        final PopupWindow pw = new PopupWindow(chip, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, false);
        pw.setBackgroundDrawable(new ColorDrawable(0));
        pw.setOutsideTouchable(true);
        pw.setFocusable(true);

        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("fgh", text));
                Toast.makeText(a, L10n.tr(a, "已复制", "已複製", "Copied"), Toast.LENGTH_SHORT).show();
                pw.dismiss();
            }
        });
        pw.setOnDismissListener(new PopupWindow.OnDismissListener() {
            @Override public void onDismiss() {
                tv.setPadding(tv.getPaddingLeft() - Ui.dp(a, 3), tv.getPaddingTop() - Ui.dp(a, 1),
                        tv.getPaddingRight() - Ui.dp(a, 3), tv.getPaddingBottom() - Ui.dp(a, 2));
                tv.setBackground(original);
            }
        });

        int[] loc = new int[2];
        tv.getLocationOnScreen(loc);
        chip.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int cw = chip.getMeasuredWidth();
        int ch = chip.getMeasuredHeight();
        int screenW = a.getResources().getDisplayMetrics().widthPixels;
        int x = Math.max(Ui.dp(a, 6), Math.min(loc[0], screenW - cw - Ui.dp(a, 6)));
        int y = chipAbove ? loc[1] - ch - Ui.dp(a, 6) : loc[1] + tv.getHeight() + Ui.dp(a, 6);
        if (y < 0) y = loc[1] + tv.getHeight() + Ui.dp(a, 6);
        pw.showAtLocation(tv, Gravity.NO_GRAVITY, x, y);
    }

    /** 长按后套在文字外面的框：淡底 + 圆角，底边一条更粗更深的主色线。 */
    private static class BoxedBg extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius;
        private final float barH;
        private final RectF r = new RectF();

        BoxedBg(Palette p, float radius, float barH) {
            this.radius = radius;
            this.barH = barH;
            fill.setColor(p.primary);
            fill.setAlpha(30);
            line.setColor(p.primary);
            line.setAlpha(210);
        }

        @Override public void draw(Canvas c) {
            r.set(getBounds());
            r.inset(0.5f, 0.5f);
            c.drawRoundRect(r, radius, radius, fill);
            float bottom = r.bottom;
            r.bottom = bottom;
            c.drawRoundRect(new RectF(r.left, bottom - barH, r.right, bottom), radius, radius, line);
        }

        @Override public void setAlpha(int alpha) {}

        @Override public void setColorFilter(android.graphics.ColorFilter cf) {}

        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
