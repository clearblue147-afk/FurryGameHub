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
import android.graphics.drawable.GradientDrawable;

/**
 * 液态玻璃视觉令牌（iOS 26 方向）：
 * 半透明材质、白色高光边、顶部偏亮的镜面渐变、较大的连续圆角。
 * 不是只换颜色：卡片、弹窗、导航、按钮、标签和按压反馈都走这里。
 */
public final class GlassStyle {
    public static final String MINT = "mint";
    public static final String GLASS = "glass";

    private GlassStyle() {}

    public static boolean on(Context c) {
        /* 上次崩溃后用户选择“精简模式”时，玻璃的实时截图/AGSL 全部关掉，
           退回普通主题；否则同一台机器可能下次打开又在同一个点闪退。 */
        try {
            if (c.getSharedPreferences("fgh_state", Context.MODE_PRIVATE)
                    .getBoolean("safe_mode", false)) return false;
        } catch (Throwable ignored) {
        }
        return GLASS.equals(LocaleHelper.style(c));
    }

    public static boolean isGlass(Context c) {
        return on(c);
    }

    public static boolean dark(Context c) {
        String t = LocaleHelper.theme(c);
        if ("dark".equals(t)) return true;
        if ("light".equals(t)) return false;
        return Palette.systemDark(c);
    }

    /** 只把中性底色（白/近白/深灰）转成玻璃材质，主色、文字色、遮罩仍保持原样。 */
    public static boolean neutral(int color) {
        int a = (color >>> 24) & 0xFF;
        if (a < 0xE0) return false;
        int r = (color >>> 16) & 0xFF, g = (color >>> 8) & 0xFF, b = color & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        int avg = (r + g + b) / 3;
        return (avg >= 214 && max - min <= 34) || (avg <= 58 && max - min <= 22);
    }

    /**
     * 半透明中性面的自适应：调用方写死的是「浅色 7% 黑」还是「白色 12%」都不重要，
     * 玻璃态下一律换成当前明暗对应的玻璃面，深色下不会再留一块固定的浅色框。
     * 只接管中性色（白/黑/灰），主色、警示色仍然原样画。
     */
    public static GradientDrawable adaptive(Context c, int color, float radiusDp) {
        if (!on(c) || radiusDp < 9f) return null;
        int a = (color >>> 24) & 0xFF;
        if (a < 0x10 || a >= 0xE0) return null;
        int r = (color >>> 16) & 0xFF, g = (color >>> 8) & 0xFF, b = color & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        boolean neutralish = (max - min) <= 44;
        if (!neutralish) return null;
        boolean dark = dark(c);
        GradientDrawable d = new GlassOpticsDrawable(c, GlassOpticsDrawable.KIND_ROW,
                Math.round(radiusDp));
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(Ui.dp(c, radiusDp));
        d.setColors(new int[]{
                dark ? 0x247BE7FF : 0x247BE7FF,
                dark ? 0x1EFFFFFF : 0x2EFFFFFF,
                dark ? 0x8C101820 : 0x8CFFFFFF,
                dark ? 0x08FFFFFF : 0x08FFFFFF
        });
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setStroke(Ui.dp(c, 1), dark ? 0x8CB9E8FF : 0x66345E6A);
        return d;
    }

    public static boolean shouldGlass(Context c, int color, float radiusDp) {
        return on(c) && radiusDp >= 9f && neutral(color);
    }

    /**
     * 主材质：透明光学玻璃。底色只到半透明，背景保持清晰；边缘用冷白高光，
     * 填色从冷青一点点过渡到暖粉，模拟极轻的透镜色散，不铺磨砂、不做高斯模糊。
     */
    public static GradientDrawable fill(Context c, int color, float radiusDp) {
        boolean dark = dark(c);
        int r = Math.max(14, Math.round(radiusDp + 8f));
        GradientDrawable d = new GlassOpticsDrawable(c, GlassOpticsDrawable.KIND_FILL, r);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(Ui.dp(c, r));
        int base = dark ? 0x8C101820 : 0x8CFFFFFF;
        int tint = color & 0x00FFFFFF;
        int mid = blend(base, tint, dark ? 0.10f : 0.06f);
        d.setColors(new int[]{
                dark ? 0x2A7BE7FF : 0x267BE7FF,
                dark ? 0x1EFFFFFF : 0x2EFFFFFF,
                mid,
                dark ? 0x1AFF8FCB : 0x16FF8FCB
        });
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setStroke(Ui.dp(c, 1), dark ? 0x99B9E8FF : 0x5C3F7480);
        return d;
    }

    /** 导航条 / 底部弹层：比卡片多一层顶部高光，仍然是透明玻璃，不靠模糊遮背景。 */
    public static GradientDrawable panel(Context c, float radiusDp) {
        boolean dark = dark(c);
        GradientDrawable d = new GlassOpticsDrawable(c, GlassOpticsDrawable.KIND_PANEL, radiusDp);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(Ui.dp(c, radiusDp));
        int base = dark ? 0xA010141C : 0xA0FFFFFF;
        d.setColors(new int[]{
                dark ? 0x337BE7FF : 0x337BE7FF,
                dark ? 0x2EFFFFFF : 0x3DFFFFFF,
                base,
                dark ? 0x1AFF8FCB : 0x1AFF9ECD
        });
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setStroke(Ui.dp(c, 1), dark ? 0xCCB9E8FF : 0x73345E6A);
        return d;
    }

    /** 导航选中透镜 / 胶囊：中心一汪更亮的透明玻璃，贴着图标。 */
    public static GradientDrawable selection(Context c, float radiusDp) {
        boolean dark = dark(c);
        GradientDrawable d = new GlassOpticsDrawable(c, GlassOpticsDrawable.KIND_SELECTION, radiusDp);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(Ui.dp(c, radiusDp));
        d.setColors(new int[]{
                dark ? 0x403BE7FF : 0x473BE7FF,
                dark ? 0x66FFFFFF : 0x80FFFFFF,
                dark ? 0x14FFFFFF : 0x24FFFFFF
        });
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setStroke(Ui.dp(c, 1), dark ? 0xD9FFFFFF : 0xE6FFFFFF);
        return d;
    }

    /** 按钮：填充态是低饱和主色玻璃，轻填充只留一圈细高光。 */
    public static GradientDrawable button(Context c, int primary, boolean filled) {
        boolean dark = dark(c);
        GradientDrawable d = new GlassOpticsDrawable(c, GlassOpticsDrawable.KIND_BUTTON, 22);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(Ui.dp(c, 22));
        int base = filled ? blend(dark ? 0xB31A211F : 0xB8FFFFFF, primary, dark ? 0.34f : 0.18f)
                : (dark ? 0x661A211F : 0x66FFFFFF);
        d.setColors(new int[]{
                dark ? 0x33FFFFFF : 0x47FFFFFF,
                base,
                dark ? 0x0AFFFFFF : 0x0EFFFFFF
        });
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setStroke(Ui.dp(c, 1), filled ? blend(0xB3FFFFFF, primary, 0.28f)
                : (dark ? 0x99FFFFFF : 0xB3FFFFFF));
        return d;
    }

    /** 行 / 输入框：薄玻璃，背景仍能看见，文字不靠磨砂。 */
    public static GradientDrawable row(Context c, int primary) {
        boolean dark = dark(c);
        GradientDrawable d = new GlassOpticsDrawable(c, GlassOpticsDrawable.KIND_ROW, 15);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(Ui.dp(c, 15));
        int base = dark ? 0x9E101820 : 0x9EFFFFFF;
        d.setColors(new int[]{
                dark ? 0x247BE7FF : 0x247BE7FF,
                dark ? 0x1AFFFFFF : 0x2EFFFFFF,
                base,
                dark ? 0x08FFFFFF : 0x08FFFFFF
        });
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setStroke(Ui.dp(c, 1), dark ? 0x8CB9E8FF : 0x66345E6A);
        return d;
    }

    static int blend(int base, int tint, float amount) {
        float k = Math.max(0f, Math.min(1f, amount));
        int a = (base >>> 24) & 0xFF;
        int r = (int) (((base >>> 16) & 0xFF) * (1 - k) + ((tint >>> 16) & 0xFF) * k);
        int g = (int) (((base >>> 8) & 0xFF) * (1 - k) + ((tint >>> 8) & 0xFF) * k);
        int b = (int) ((base & 0xFF) * (1 - k) + (tint & 0xFF) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
