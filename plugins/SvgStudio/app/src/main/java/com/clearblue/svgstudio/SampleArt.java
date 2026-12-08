package com.clearblue.svgstudio;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** 首次启动的示例底图：薄荷色爪印，完全本地绘制，不依赖网络。 */
public final class SampleArt {
    private SampleArt() {}

    public static Bitmap make() {
        int s = 1200;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        p.setShader(new LinearGradient(0, 0, s, s,
                new int[]{0xFFEFFFFA, 0xFFC9F4E6, 0xFF9BE8D3}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, p);
        p.setShader(new RadialGradient(s * 0.52f, s * 0.40f, s * 0.52f,
                new int[]{0x66FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawCircle(s * 0.52f, s * 0.40f, s * 0.52f, p);
        p.setShader(null);

        // 细网纹，让底图有内容，方便演示吸管取色。
        p.setColor(0x22107A62);
        p.setStrokeWidth(1.2f);
        for (int i = -s; i < s * 2; i += 46) {
            c.drawLine(i, 0, i + s, s, p);
            c.drawLine(i, s, i + s, 0, p);
        }

        // 爪印主体
        int deep = 0xFF0B7A5E;
        p.setColor(deep);
        c.save();
        c.rotate(-8, s * 0.5f, s * 0.58f);
        c.drawOval(s * 0.30f, s * 0.48f, s * 0.70f, s * 0.78f, p);
        c.drawCircle(s * 0.27f, s * 0.43f, s * 0.085f, p);
        c.drawCircle(s * 0.40f, s * 0.34f, s * 0.090f, p);
        c.drawCircle(s * 0.55f, s * 0.32f, s * 0.090f, p);
        c.drawCircle(s * 0.69f, s * 0.39f, s * 0.082f, p);
        c.restore();

        // 高光
        p.setColor(0x55FFFFFF);
        c.save();
        c.rotate(-8, s * 0.5f, s * 0.58f);
        c.drawOval(s * 0.36f, s * 0.53f, s * 0.48f, s * 0.65f, p);
        c.restore();

        // 小圆点装饰
        p.setColor(0x6616B98C);
        c.drawCircle(s * 0.16f, s * 0.19f, 22, p);
        c.drawCircle(s * 0.84f, s * 0.14f, 14, p);
        c.drawCircle(s * 0.88f, s * 0.72f, 30, p);
        c.drawCircle(s * 0.12f, s * 0.82f, 18, p);

        return b;
    }
}
