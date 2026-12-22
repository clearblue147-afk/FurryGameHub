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
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.widget.FrameLayout;

/**
 * 页面视口的固定上下渐隐：遮罩画在整个 content 上，不挂在 ScrollView 内容里，
 * 所以翻页、回弹、上下滚动都不会把渐变带走。
 */
public class EdgeFadeLayout extends FrameLayout {
    private Paint mask;
    private int maskH;

    public EdgeFadeLayout(Context c) { super(c); }

    @Override protected void dispatchDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) { super.dispatchDraw(canvas); return; }
        int layer = canvas.saveLayer(0, 0, w, h, null, Canvas.ALL_SAVE_FLAG);
        super.dispatchDraw(canvas);
        if (mask == null || maskH != h) {
            float top = Math.min(Ui.dp(getContext(), 42), h * 0.18f);
            float bottom = Math.min(Ui.dp(getContext(), 26), h * 0.12f);
            float[] stops = new float[]{0f, top / h, 1f - bottom / h, 1f};
            int[] colors = new int[]{0x00000000, 0xFF000000, 0xFF000000, 0x00000000};
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0, 0, 0, h, colors, stops, Shader.TileMode.CLAMP));
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            mask = p;
            maskH = h;
        }
        canvas.drawRect(0, 0, w, h, mask);
        canvas.restoreToCount(layer);
    }
}
