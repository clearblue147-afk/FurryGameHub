package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

/**
 * 称号的外观：一枚圆角色块（称号文字）＋头像右下角的小圆标＋头像外框那一圈。
 *
 * <p>四样颜色各自可调，只有管理层能改：色块底、文字色、右下角圆标的颜色、头像框那一圈。
 * 这四个值跟着称号一起走——管理层发称号时写进 fgh/ti 那条保留消息，对方设备收到后
 * 存进自己的表，再从名片和目录里带出去，于是所有人看到的都是同一套花色。</p>
 */
public final class TitleLook {

    /** 一层色块底的预设（深墨、朱砂、靛蓝、松绿、紫、鎏金、石墨、宣纸）。 */
    public static final int[] BG = {
            0xFF2A211C, 0xFFB23A2E, 0xFF2E4A7D, 0xFF2F6B52,
            0xFF6B4A7D, 0xFF9E7B32, 0xFF444A4B, 0xFFE7DFD2
    };

    /** 文字色预设。 */
    public static final int[] FG = {
            0xFFFFFFFF, 0xFFF0D08A, 0xFF2A211C, 0xFFFFD9D2,
            0xFFCFE8FF, 0xFFD8F5E4, 0xFFF1E6FF, 0xFFE8B24A
    };

    /** 右下角小圆标的颜色预设。 */
    public static final int[] ICON = {
            0xFFE8B24A, 0xFFC0392B, 0xFF2F7FA8, 0xFF3E9C6D,
            0xFF8A5FB0, 0xFF6B7476, 0xFFB2767A, 0xFF2A211C
    };

    /** 圆标里那个勾的颜色；0 表示按圆标底色自动取黑或白。 */
    public static final int[] TICK = {
            0, 0xFFFFFFFF, 0xFF1B1512, 0xFFE8B24A,
            0xFFC0392B, 0xFF2F7FA8, 0xFF3E9C6D, 0xFF8A5FB0
    };

    /** 头像外框那一圈的颜色预设；第一个是「不描框」。 */
    public static final int[] RING = {
            0, 0xFFE8B24A, 0xFFC0392B, 0xFF2F7FA8,
            0xFF3E9C6D, 0xFF8A5FB0, 0xFFF2EDE4, 0xFF6B7476
    };

    private TitleLook() {
    }

    /** 没称号的人：只有一圈中性细框，没有色块也没有圆标。 */
    public static int[] plain() {
        return new int[]{0, 0xFFF0D08A, 0xFFE8B24A, 0xFF8A9296, 0};
    }

    /** 没设过就是这套：墨底、鎏金字、鎏金圆标、鎏金一圈框。 */
    public static int[] defaults() {
        return new int[]{0xFF2A211C, 0xFFF0D08A, 0xFFE8B24A, 0xFFE8B24A, 0};
    }

    /** 相对亮度（WCAG 2.x）：用来判断「浅底白字」这类看不清的组合。 */
    public static double luminance(int color) {
        double r = ((color >> 16) & 0xFF) / 255.0;
        double g = ((color >> 8) & 0xFF) / 255.0;
        double b = (color & 0xFF) / 255.0;
        r = r <= 0.03928 ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
        g = g <= 0.03928 ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
        b = b <= 0.03928 ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    /** 两色对比度，1:1 到 21:1；称号底色与字色低于 3:1 就该提示。 */
    public static double contrast(int fg, int bg) {
        double a = luminance(fg), b = luminance(bg);
        double hi = Math.max(a, b), lo = Math.min(a, b);
        return (hi + 0.05) / (lo + 0.05);
    }

    /** 底色算不算亮：亮底配深字，暗底配白字。 */
    public static boolean lightBg(int bg) {
        return luminance(bg) > 0.45;
    }

    /** 存进偏好/云端的紧凑写法：四段十六进制，逗号隔开。 */    public static String pack(int[] s) {
        int[] v = s == null || s.length < 4 ? defaults() : s;
        int tick = v.length > 4 ? v[4] : 0;
        return String.format(java.util.Locale.US, "%08x,%08x,%08x,%08x,%08x",
                v[0], v[1], v[2], v[3], tick);
    }

    public static int[] unpack(String text) {
        int[] out = defaults();
        if (text == null) return out;
        String[] parts = text.split(",");
        if (parts.length < 4) return out;
        for (int i = 0; i < 4; i++) {
            try {
                out[i] = (int) Long.parseLong(parts[i].trim(), 16);
            } catch (Throwable ignored) {
            }
        }
        if (parts.length > 4) {
            try {
                out[4] = (int) Long.parseLong(parts[4].trim(), 16);
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 称号色块：圆角、按设定配色，字号小一号，跟在名字后面当徽记用。 */
    public static TextView chip(Context c, Palette p, String text, int[] style) {
        int[] s = style == null || style.length < 4 ? defaults() : style;
        TextView t = new TextView(c);
        t.setText(text == null ? "" : text);
        t.setTextSize(10.5f);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextColor(s[1]);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        int h = Math.max(Ui.dp(c, 2), Math.round(Ui.dp(c, 7)));
        t.setPadding(Ui.dp(c, 7), h, Ui.dp(c, 7), h);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(c, 7));
        g.setColor(s[0]);
        t.setBackground(g);
        return t;
    }

    /**
     * 头像：一整圈外框（颜色可调，0 表示不描）＋圆形头像＋右下角称号小圆标。
     */
    public static Bitmap avatar(Bitmap src, int px, int[] style, boolean badge) {
        int[] s = style == null || style.length < 4 ? defaults() : style;
        int size = Math.max(24, px);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int ring = Math.max(1, Math.round(size * 0.026f));
        boolean hasRing = s[3] != 0 && Color.alpha(s[3]) > 0;
        float inner = size / 2f - (hasRing ? ring * 1.4f : 0f);
        if (hasRing) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(ring);
            paint.setColor(s[3]);
            c.drawCircle(size / 2f, size / 2f, size / 2f - ring / 2f - 0.5f, paint);
        }
        if (src != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            android.graphics.BitmapShader shader = new android.graphics.BitmapShader(
                    src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
            float scale = (inner * 2f) / Math.min(src.getWidth(), src.getHeight());
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.postScale(scale, scale);
            m.postTranslate(size / 2f - src.getWidth() * scale / 2f,
                    size / 2f - src.getHeight() * scale / 2f);
            shader.setLocalMatrix(m);
            paint.setShader(shader);
            c.drawCircle(size / 2f, size / 2f, inner, paint);
            paint.setShader(null);
        }
        if (badge) {
            /* 圆标：按现在的直径（0.11 头像）当新半径再放大半个直径，也就是半径 0.165，
               直径约占头像的三分之一；落在右下 45 度那条弧上，让框从底下露出来一圈 */
            int br = Math.max(4, Math.round(size * 0.165f));
            float bx = size * 0.5f + size * 0.30f;
            float by = size * 0.5f + size * 0.30f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(s[2]);
            c.drawCircle(bx, by, br, paint);
            /* 一圈实心白边：既把圆标从头像里分离出来，也跟同色的金框分开 */
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, size * 0.012f));
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(bx, by, br, paint);
            paint.setStyle(Paint.Style.FILL);
            int tickColor = s.length > 4 && s[4] != 0 ? s[4] : readableOn(s[2]);
            paint.setColor(tickColor);
            drawTick(c, paint, bx, by, br);
        }
        return out;
    }

    /** 小圆标里那个对勾：按圆标大小的比例画，任意尺寸都不糊。 */
    private static void drawTick(Canvas c, Paint paint, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.4f, r * 0.26f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        Path path = new Path();
        path.moveTo(cx - r * 0.38f, cy + r * 0.03f);
        path.lineTo(cx - r * 0.09f, cy + r * 0.31f);
        path.lineTo(cx + r * 0.40f, cy - r * 0.30f);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** 深底配白勾、浅底配墨勾。 */
    private static int readableOn(int color) {
        double lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
        return lum > 160 ? 0xFF1B1512 : 0xFFFFFFFF;
    }

    /** 让一排色点里的选中项看得出来：外圈那圈白/黑是选中的标记，返回一个圆点 View。 */
    public static TextView dot(Context c, Palette p, int color, boolean selected) {
        TextView v = new TextView(c);
        v.setText("");
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color == 0 ? 0x00000000 : color);
        g.setStroke(Ui.dp(c, selected ? 2.5f : 1f),
                selected ? (p.dark ? 0xFFFFFFFF : 0xFF1B1512) : (p.dark ? 0x44FFFFFF : 0x33000000));
        v.setBackground(g);
        int size = Ui.dp(c, selected ? 26 : 22);
        v.setLayoutParams(new android.widget.LinearLayout.LayoutParams(size, size));
        return v;
    }

    /** 方形描边预览框，给「头像框」这类看不清的项用。 */
    public static GradientDrawable ringPreview(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(Ui.dp(c, 4));
        g.setColor(0x00000000);
        g.setStroke(Ui.dp(c, 2.4f), color == 0 ? (0x33FFFFFF) : color);
        RectF ignored = new RectF();
        return g;
    }
}
