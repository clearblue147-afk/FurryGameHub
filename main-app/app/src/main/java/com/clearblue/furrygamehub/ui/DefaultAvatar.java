package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/**
 * 默认头像：微信那种「浅底 + 白色头肩剪影」，不是文字。
 *
 * 底色按个人 ID 取一个稳定的浅色，这样每台设备的默认头像都不一样，
 * 但同一台设备每次进来都是同一个颜色。
 */
public final class DefaultAvatar {

    /** 一组低饱和浅色，配白色剪影都能看清。 */
    private static final int[] TINTS = {
            0xFF6C8EBF, 0xFF7FA88E, 0xFFB98C6E, 0xFF8E7CB0,
            0xFF6FA3A8, 0xFFB2767A, 0xFF7E93B8, 0xFF9C9A6B
    };

    private DefaultAvatar() {
    }

    public static int tintFor(String seed) {
        int h = 0;
        if (seed != null) for (int i = 0; i < seed.length(); i++) h = h * 31 + seed.charAt(i);
        return TINTS[Math.abs(h) % TINTS.length];
    }

    /** 生成指定像素尺寸的圆形头像位图。 */
    public static Bitmap bitmap(int sizePx, int tint) {
        int s = Math.max(48, sizePx);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.TRANSPARENT);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(tint);
        c.drawCircle(s / 2f, s / 2f, s / 2f, p);

        // 头
        p.setColor(0xFFFFFFFF);
        float headR = s * 0.165f;
        c.drawCircle(s / 2f, s * 0.36f, headR, p);

        // 肩：一个上圆下平的形状，底部被圆裁掉
        Path path = new Path();
        float bodyW = s * 0.62f;
        float bodyTop = s * 0.56f;
        RectF oval = new RectF(s / 2f - bodyW / 2f, bodyTop, s / 2f + bodyW / 2f, bodyTop + s * 0.60f);
        path.addRoundRect(oval, bodyW / 2f, bodyW / 2f, Path.Direction.CW);
        c.save();
        c.clipRect(0, 0, s, s);
        c.drawPath(path, p);
        c.restore();
        return bmp;
    }

    public static Drawable drawable(Context c, String seed, int sizePx) {
        return new BitmapDrawable(c.getResources(), bitmap(sizePx, tintFor(seed)));
    }
}
