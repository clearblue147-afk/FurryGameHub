package com.clearblue.furrygamehub;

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

    private Palette(boolean dark, String textOverride, boolean glass) {
        this.dark = dark;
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

    public static Palette of(Context c) {
        String t = LocaleHelper.theme(c);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = systemDark(c);
        return new Palette(dark, LocaleHelper.textColor(c), GlassStyle.on(c));
    }

    public int raised() {
        return dark ? 0xFF1F2B27 : 0xFFFFFFFF;
    }

    /** 半透明卡片底色：压在图片背景上时保证文字仍然清楚。 */
    public int veil() {
        return (surface & 0x00FFFFFF) | 0xE6000000;
    }

    /** 压在图片背景上的薄纱色：浅色主题用浅纱，深色主题用深纱。 */
    public int backdropScrim() {
        return dark ? 0xB305100D : 0xB3F2FBF8;
    }
}