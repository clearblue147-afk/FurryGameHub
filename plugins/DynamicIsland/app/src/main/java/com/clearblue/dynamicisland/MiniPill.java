package com.clearblue.dynamicisland;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 第二个状态的小胶囊：和主岛同时挂在屏幕上，独立出现、独立消失。
 * 主岛显示音乐时它显示倒计时，主岛显示计时时它显示正在播放的歌，
 * 两者互不影响——谁的状态结束了，谁自己收回去。
 */
public class MiniPill extends LinearLayout {

    private final GlyphView glyph;
    private final TextView label;

    public MiniPill(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int ph = Ui.dp(c, 9);
        setPadding(ph, 0, Ui.dp(c, 12), 0);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF2101413);
        bg.setCornerRadius(Ui.dp(c, 40));
        setBackground(bg);
        setElevation(Ui.dp(c, 10));

        glyph = new GlyphView(c);
        glyph.setTint(0xFF9FE9CF);
        addView(glyph, new LayoutParams(Ui.dp(c, 16), Ui.dp(c, 16)));

        label = Ui.tv(c, "", 12, 0xFFE9F6F1, true);
        label.setMaxLines(1);
        label.setSingleLine(true);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(c, 6);
        addView(label, lp);
    }

    public void bind(int glyphId, String text) {
        glyph.setGlyph(glyphId);
        label.setText(text);
    }

    public void showAnimated() {
        if (getVisibility() == View.VISIBLE) return;
        setVisibility(View.VISIBLE);
        setAlpha(0f);
        setScaleX(0.7f);
        setScaleY(0.7f);
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
                .start();
        // 动画被系统卡掉时兜底：400ms 后强制回到实心可见，别留一块透明的东西在屏幕上
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (getVisibility() == VISIBLE) {
                    setAlpha(1f);
                    setScaleX(1f);
                    setScaleY(1f);
                }
            }
        }, 400);
    }

    public void hideAnimated() {
        if (getVisibility() != View.VISIBLE) return;
        animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(180)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        setVisibility(View.GONE);
                    }
                }).start();
    }
}
