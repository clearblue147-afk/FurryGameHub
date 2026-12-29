package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

/**
 * 等级的颜色与色块：1 级绿，100 级紫，中间按色相从绿经青蓝过渡到紫。
 *
 * 只用在个人页名字后面那一段，不参与头像、对号、头像框这些地方。
 */
public final class LevelLook {

    /** 1 级的绿：色相 145°。 */
    private static final float HUE_FROM = 145f;
    /** 100 级的紫：色相 272°。 */
    private static final float HUE_TO = 272f;

    private LevelLook() {}

    /** 按等级取色：1..100 之间线性过渡，越界按端点算。 */
    public static int color(int level) {
        int lv = Math.max(1, Math.min(100, level));
        float f = (lv - 1) / 99f;
        float hue = HUE_FROM + (HUE_TO - HUE_FROM) * f;
        float sat = 0.74f - 0.18f * f;   /* 越往后稍微淡一点，紫色显得更亮 */
        float val = 0.78f + 0.16f * f;
        return android.graphics.Color.HSVToColor(new float[]{hue, sat, val});
    }

    /** 「12 级」这样的文字，三语各自说法。 */
    public static String label(Context c, int level) {
        int lv = Math.max(1, level);
        return com.clearblue.furrygamehub.L10n.tr(c, lv + " 级", lv + " 級", "Lv " + lv);
    }

    /**
     * 等级色块：形状、字号、圆角都与称号色块一致，只是颜色按等级算。
     * 白字压在等级色上，深浅两套主题都能看清。
     */
    public static TextView chip(Context c, int level) {
        TextView t = new TextView(c);
        t.setText(label(c, level));
        t.setTextSize(10.5f);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        int h = Math.max(Ui.dp(c, 2), Math.round(Ui.dp(c, 7)));
        t.setPadding(Ui.dp(c, 7), h, Ui.dp(c, 7), h);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(c, 7));
        g.setColor(color(level));
        t.setBackground(g);
        return t;
    }
}
