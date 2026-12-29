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
import android.content.res.Configuration;

/**
 * 配色：浅色为淡青薄荷底 + 薄荷主色 + 黑字；深色为深色底 + 白字（文字随主题同步变色）。
 * 字体颜色还可在设置中额外指定：跟随主题 / 黑色 / 白色 / 薄荷色。
 */
public class Palette {

    public final boolean dark;
    public final int bg;
    public final int surface;
    public final int surfaceAlt;
    public final int text;
    public final int textSub;
    public final int primary;
    public final int onPrimary;
    public final int divider;
    public final int chipBg;
    public final int chipText;
    public final int scrim;
    /** 深墨绿：主页深色卡、页头面板上的强调色。 */
    public final int deep;
    /** 页头薄荷面板底色（比页面底色更浓一点，用来托住大标题）。 */
    public final int mintPanel;
    /** 当前是否为新春风格：自定义文字色、玻璃壁纸等选项在这套风格下不参与。 */
    public final boolean spring;

    private Palette(boolean dark, String textOverride, boolean glass, boolean spring, boolean contrast) {
        this.dark = dark;
        this.spring = spring;
        int bgI;
        int surfaceI;
        int surfaceAltI;
        int textI;
        int textSubI;
        int primaryI;
        int onPrimaryI;
        int dividerI;
        int chipBgI;
        int chipTextI;
        int scrimI;
        int deepI;
        int mintPanelI;

        if (dark) {
            bgI = 0xFF0F1614;
            surfaceI = 0xFF18211E;
            surfaceAltI = 0xFF1F2B27;
            primaryI = 0xFF57DFB8;
            onPrimaryI = 0xFF06201A;
            dividerI = 0xFF2A3733;
            chipBgI = 0xFF1F2B27;
            chipTextI = 0xFF8FE6CC;
            scrimI = 0xCC05100D;
            textI = 0xFFFFFFFF;
            textSubI = 0xB3FFFFFF;
            deepI = 0xFF0B5C4F;
            mintPanelI = 0xFF18251F;
        } else {
            bgI = 0xFFF2FBF8;
            surfaceI = 0xFFFFFFFF;
            surfaceAltI = 0xFFE4F6F0;
            primaryI = 0xFF16B98C;
            onPrimaryI = 0xFFFFFFFF;
            dividerI = 0xFFD3EAE3;
            chipBgI = 0xFFE4F6F0;
            chipTextI = 0xFF0F5F4A;
            scrimI = 0xCC0A241E;
            textI = 0xFF000000;
            textSubI = 0xFF5A6B66;
            deepI = 0xFF0D6E5C;
            mintPanelI = 0xFFE3FBEF;
        }

        if (glass) {
            /* 液态玻璃是独立的一套：冷白/冰蓝强调色、中性文字、透明表面；
               薄荷的绿色 chip、分割线和面板底色不参与玻璃模式。 */
            primaryI = dark ? 0xFF8FD8FF : 0xFF2E9BFF;
            onPrimaryI = dark ? 0xFF041018 : 0xFF041018;
            textSubI = dark ? 0xD9FFFFFF : 0xFF34444E;
            surfaceI = dark ? 0x2410161C : 0x2EFFFFFF;
            surfaceAltI = dark ? 0x1810161C : 0x1FFFFFFF;
            dividerI = 0x00000000;
            chipBgI = dark ? 0x18FFFFFF : 0x22FFFFFF;
            chipTextI = dark ? 0xFFE9F7FF : 0xFF152733;
            scrimI = 0x66000000;
            deepI = dark ? 0xFF123143 : 0xFFE8F5FF;
            mintPanelI = 0x00000000;
            bgI = dark ? 0xFF080C12 : 0xFFF3F7FA;
        }

        if ("black".equals(textOverride)) {
            textI = 0xFF000000;
            textSubI = 0xFF5A6B66;
            deepI = 0xFF0D6E5C;
            mintPanelI = 0xFFE3FBEF;
        } else if ("white".equals(textOverride)) {
            textI = 0xFFFFFFFF;
            textSubI = 0xB8FFFFFF;
        } else if ("mint".equals(textOverride)) {
            textI = dark ? 0xFF57DFB8 : 0xFF0E8F6D;
            textSubI = dark ? 0x99A8F0DC : 0xAA0E8F6D;
        }

        if (spring) {
            /* 新春风格锁定自己的宣纸 / 朱砂 / 鎏金配色，不跟随玻璃或自定义文字色。 */
            if (dark) {
                bgI = 0xFF111819;
                surfaceI = 0xFF1E282A;
                surfaceAltI = 0xFF263233;
                textI = 0xFFF4EBDD;
                textSubI = 0xFFC8B9A6;
                primaryI = 0xFFD6604F;
                onPrimaryI = 0xFFFFF8EC;
                dividerI = 0xFF3D4A4B;
                chipBgI = 0xFF2C3738;
                chipTextI = 0xFFE8C89A;
                scrimI = 0xCC050A0B;
                deepI = 0xFF9E3E35;
                mintPanelI = 0xFF232E2F;
            } else {
                bgI = 0xFFF7EFE2;
                surfaceI = 0xFFFCF6EA;
                surfaceAltI = 0xFFF1E2CB;
                textI = 0xFF2A211C;
                textSubI = 0xFF6D5A4B;
                primaryI = 0xFFB23A2E;
                onPrimaryI = 0xFFFFF8EC;
                dividerI = 0xFFD8C3A5;
                chipBgI = 0xFFF1DFC6;
                chipTextI = 0xFF7A2E24;
                scrimI = 0xB31A120E;
                deepI = 0xFF85291F;
                mintPanelI = 0xFFE7D6BC;
            }
        }

        if (contrast) {
            /* 高对比度：正文纯黑/纯白，次要字从半透明提到接近实色，分割线加深 */
            textI = dark ? 0xFFFFFFFF : 0xFF000000;
            textSubI = dark ? 0xEEFFFFFF : 0xFF243430;
            dividerI = dark ? 0xFF55605C : 0xFF9FB5AE;
            chipTextI = dark ? 0xFFFFFFFF : 0xFF08372B;
        }

        bg = bgI;
        surface = surfaceI;
        surfaceAlt = surfaceAltI;
        text = textI;
        textSub = textSubI;
        primary = primaryI;
        onPrimary = onPrimaryI;
        divider = dividerI;
        chipBg = chipBgI;
        chipText = chipTextI;
        scrim = scrimI;
        deep = deepI;
        mintPanel = mintPanelI;
    }

    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 只用来画预览：不读本机设置，直接按风格造一套。0 薄荷浅 / 1 深色 / 2 液态玻璃 / 3 新春 2027。 */
    public static Palette preview(int kind) {
        if (kind == 1) return new Palette(true, null, false, false, false);
        if (kind == 2) return new Palette(true, null, true, false, false);
        if (kind == 3) return new Palette(false, null, false, true, false);
        return new Palette(false, null, false, false, false);
    }

    public static Palette of(Context c) {
        String t = LocaleHelper.theme(c);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = systemDark(c);
        return new Palette(dark, LocaleHelper.textColor(c), GlassStyle.on(c), SpringStyle.on(c),
                LocaleHelper.contrast(c));
    }

    public int raised() {
        if (spring) return dark ? 0xFF263233 : 0xFFFCF6EA;
        return dark ? 0xFF1F2B27 : 0xFFFFFFFF;
    }

    /** 半透明卡片底色：压在图片背景上时保证文字仍然清楚。 */
    public int veil() {
        return (surface & 0x00FFFFFF) | 0xE6000000;
    }

    /** 压在图片背景上的薄纱色：浅色主题用浅纱，深色主题用深纱。 */
    public int backdropScrim() {
        if (spring) return dark ? 0xB30D1415 : 0xB3F4E8D4;
        return dark ? 0xB305100D : 0xB3F2FBF8;
    }
}