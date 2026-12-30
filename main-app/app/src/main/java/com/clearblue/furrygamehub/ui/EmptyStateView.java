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

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

/** 空分类：随机显示一个文字表情，下面再写「暂无软件」；不再画固定图案。 */
public class EmptyStateView extends LinearLayout {

    private static final String[] FACES = {
            "~( ´•︵•` )~",
            "( ꒪⌓꒪)",
            "=͟͟͞͞(꒪⌓꒪*)",
            "ᝯ◂ ᗜ ˰ ᗜ ▾ಎ↝",
            "ʅ（´◔౪◔）ʃ",
            "( º﹃º )",
            "๑•̌.•̑๑",
            "U・ﻌ・U"
    };

    private final Palette pal;
    private final TextView face;
    private final TextView label;
    private TextView action;
    private final Random random = new Random();

    public EmptyStateView(Context c, Palette p) {
        super(c);
        pal = p;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setPadding(Ui.dp(c, 18), Ui.dp(c, 32), Ui.dp(c, 18), Ui.dp(c, 32));
        face = Ui.tv(c, "", 30, p.textSub, false);
        face.setGravity(Gravity.CENTER);
        face.setMaxLines(2);
        face.setLineSpacing(Ui.dp(c, 4), 1f);
        addView(face, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        label = Ui.tv(c, c.getString(R.string.apps_empty), 14, p.textSub);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, Ui.dp(c, 18), 0, 0);
        addView(label, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        randomize();
    }

    /** 每次刷新空态都换一个表情；同一个页面反复落空也不会永远是同一张脸。 */
    public void randomize() {
        face.setText(FACES[random.nextInt(FACES.length)]);
    }

    public void setText(CharSequence s) {
        randomize();
        label.setText(s);
    }

    public void setText(int res) {
        randomize();
        label.setText(res);
    }

    public void setAction(CharSequence text, android.view.View.OnClickListener l) {
        if (action == null) {
            /* 原来写死薄荷绿字 + 淡绿底：新春风格下成了宣纸上一块绿胶囊，玻璃下也不像玻璃。
               现在按当前风格取色：新春朱砂字 + 纸片，玻璃主色字 + 玻璃行。 */
            Context sc = getContext();
            int fg = SpringStyle.on(sc) ? SpringStyle.accent(sc)
                    : GlassStyle.on(sc) ? pal.primary : 0xFF1E8A68;
            action = Ui.tv(sc, "", 13, fg, true);
            action.setGravity(Gravity.CENTER);
            action.setPadding(Ui.dp(sc, 14), Ui.dp(sc, 8), Ui.dp(sc, 14), Ui.dp(sc, 8));
            action.setBackground(SpringStyle.on(sc) ? SpringStyle.fill(sc, SpringStyle.chip(sc), 2)
                    : GlassStyle.on(sc) ? GlassStyle.row(sc, pal.primary)
                    : Ui.bg(sc, 0xFFDDF3E8, 12));
            LinearLayout.LayoutParams lp = new LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(getContext(), 14);
            addView(action, lp);
        }
        action.setText(text);
        action.setOnClickListener(l);
        action.setVisibility(android.view.View.VISIBLE);
    }

    public void hideAction() {
        if (action != null) action.setVisibility(android.view.View.GONE);
    }
}
