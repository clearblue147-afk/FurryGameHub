package com.clearblue.homedeck;

import android.graphics.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * 语义化配色：每套主题只填 8 个色位，界面所有颜色都从这里取，
 * 不再有写死的强调色。默认主题也不是薄荷绿。
 *
 * 色位：0 背景上 1 背景下 2 面板 3 主文字 4 次文字 5 强调 6 强调上文字 7 描边
 */
final class Palette {

    static final int N = 8;
    private static final List<int[]> CUSTOM = new ArrayList<>();

    static final int[][] SETS = {
            // 夜阑：深蓝墨 + 暖沙色（默认）
            {0xFF0E1218, 0xFF05070B, 0xFF141A22, 0xFFEEF1F5, 0xFF98A4B2, 0xFFE3B27C, 0xFF1A1206, 0x33FFFFFF},
            // 雾白：浅色主题
            {0xFFF6F7F9, 0xFFE7EAEF, 0xFFFFFFFF, 0xFF12161C, 0xFF5E6773, 0xFF2C6BE0, 0xFFFFFFFF, 0x22000000},
            // 砚黑：纯灰阶
            {0xFF17181A, 0xFF0A0B0C, 0xFF202124, 0xFFF0F1F2, 0xFF9AA0A6, 0xFFD9DBDE, 0xFF1A1A1A, 0x33FFFFFF},
            // 靛青
            {0xFF0F1930, 0xFF060B16, 0xFF131E36, 0xFFE9EEF8, 0xFF93A3BE, 0xFF6FA2FF, 0xFF071022, 0x337EA6FF},
            // 赭石
            {0xFF2A1B13, 0xFF130C08, 0xFF33221A, 0xFFF7EFE7, 0xFFBFA491, 0xFFF08A4B, 0xFF1C0E06, 0x33FFC08A},
            // 苔青
            {0xFF101A13, 0xFF071009, 0xFF16231A, 0xFFEAF2EC, 0xFF94AE9C, 0xFF9CC06E, 0xFF0E1708, 0x339CC06E},
            // 樱灰
            {0xFF281A21, 0xFF140C11, 0xFF32222A, 0xFFF6ECF1, 0xFFBCA3AE, 0xFFF0A7C0, 0xFF20101A, 0x33F0A7C0},
            // 海盐
            {0xFF0C1B20, 0xFF050D10, 0xFF12232A, 0xFFE8F2F4, 0xFF90A7AE, 0xFF5FC8DA, 0xFF041A1E, 0x335FC8DA}
    };

    private Palette() {
    }

    static int count() {
        return SETS.length + CUSTOM.size();
    }

    static void setCustoms(List<int[]> list) {
        CUSTOM.clear();
        if (list == null) return;
        for (int[] p : list) {
            if (p != null && p.length >= N) CUSTOM.add(p);
        }
    }

    static int addCustom(int[] p) {
        CUSTOM.add(p);
        return SETS.length + CUSTOM.size() - 1;
    }

    static int[] of(int index) {
        if (index < 0) index = 0;
        if (index < SETS.length) return SETS[index];
        int i = index - SETS.length;
        return i >= 0 && i < CUSTOM.size() ? CUSTOM.get(i) : SETS[0];
    }

    /** 两个颜色生成一套完整语义色：背景色 + 强调色。 */
    static int[] build(int bg, int accent) {
        boolean light = luminance(bg) > 0.55f;
        int panel = blend(bg, light ? 0xFFFFFFFF : 0xFF000000, light ? 0.55f : 0.16f);
        int top = blend(bg, light ? 0xFFFFFFFF : 0xFF000000, light ? 0.35f : 0.06f);
        int text = light ? 0xFF12161C : 0xFFF2F5F7;
        int sub = blend(text, bg, 0.38f);
        int outline = light ? 0x22000000 : 0x33FFFFFF;
        return new int[]{bg, top, panel, text, sub, accent, onAccent(accent), outline};
    }

    static int c(int index, int slot) {
        return of(index)[slot];
    }

    static boolean isLight(int index) {
        return luminance(of(index)[0]) > 0.55f;
    }

    /** 强调色上到底用黑字还是白字，按亮度自动选。 */
    static int onAccent(int accent) {
        return luminance(accent) > 0.55f ? 0xFF12161C : 0xFFFFFFFF;
    }

    static float luminance(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        r = r <= 0.03928 ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
        g = g <= 0.03928 ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
        b = b <= 0.03928 ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
        return (float) (0.2126 * r + 0.7152 * g + 0.0722 * b);
    }

    /** 两个色按比例混合，用于翻页时两页主题交叉淡入。 */
    static int blend(int a, int b, float f) {
        float t = f < 0 ? 0 : (f > 1 ? 1 : f);
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a), aa = Color.alpha(a);
        int br = Color.red(b), bg = Color.green(b), bb = Color.blue(b), ba = Color.alpha(b);
        return Color.argb(
                (int) (aa + (ba - aa) * t),
                (int) (ar + (br - ar) * t),
                (int) (ag + (bg - ag) * t),
                (int) (ab + (bb - ab) * t));
    }

    /** 把混合后的文字色做得够读：对比度低于 4.5 时往深/浅推。 */
    static int readable(int text, int background) {
        float lt = luminance(text);
        float lb = luminance(background);
        float ratio = (Math.max(lt, lb) + 0.05f) / (Math.min(lt, lb) + 0.05f);
        if (ratio >= 4.5f) return text;
        return lb > 0.5f ? 0xFF101418 : 0xFFF2F5F7;
    }
}
