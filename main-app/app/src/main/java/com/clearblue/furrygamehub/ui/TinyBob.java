package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 「等一下子」的小动画：一颗小小的圆角条里面一行字，慢慢上下浮 3dp，0.15s 一个来回。
 *
 * 用它来代替「为了放东西先空出一块地方」的做法：留空会把面板挤得更难受，
 * 而这里只是盖在原处浮一下，加载完就消失，版面尺寸自始至终不变。
 */
public class TinyBob extends LinearLayout {

    private final TextView label;
    private Animation bob;

    public TinyBob(Context c, Palette p) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setPadding(Ui.dp(c, 12), Ui.dp(c, 7), Ui.dp(c, 12), Ui.dp(c, 7));
        /* 三种风格各自一套底：薄荷用半透明深底、新春用宣纸卡、液态玻璃直接用玻璃行 */
        if (SpringStyle.on(c)) {
            setBackground(SpringStyle.fill(c, SpringStyle.surfaceAlt(c), 14));
            label = Ui.tv(c, "载入中…", 12, SpringStyle.subInk(c), true);
            label.setTypeface(SpringStyle.typeface(c, false));
        } else if (GlassStyle.on(c)) {
            setBackground(GlassStyle.row(c, p.primary));
            label = Ui.tv(c, "载入中…", 12, p.textSub, true);
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(p.dark ? 0x33FFFFFF : 0x22000000);
            bg.setCornerRadius(Ui.dp(c, 14));
            setBackground(bg);
            label = Ui.tv(c, "载入中…", 12, p.textSub, true);
        }
        addView(label);
        setVisibility(View.GONE);
    }

    public void setText(CharSequence t) {
        label.setText(t);
    }

    /** 开始（或继续）上下浮；已经在浮就不重启动画，免得每帧重建动画对象。 */
    public void start() {
        setVisibility(View.VISIBLE);
        if (bob != null) return;
        bob = new TranslateAnimation(0, 0, -Ui.dp(getContext(), 2.5f), Ui.dp(getContext(), 2.5f));
        bob.setDuration(150);
        bob.setInterpolator(new LinearInterpolator());
        bob.setRepeatMode(Animation.REVERSE);
        bob.setRepeatCount(Animation.INFINITE);
        label.startAnimation(bob);
    }

    /** 从窗口上摘下来时把动画停掉：挂着一个无限循环的位移动画，看不见也照样每帧重画。 */
    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    public void stop() {
        if (bob != null) {
            bob.cancel();
            label.clearAnimation();
            bob = null;
        }
        setVisibility(View.GONE);
    }
}
