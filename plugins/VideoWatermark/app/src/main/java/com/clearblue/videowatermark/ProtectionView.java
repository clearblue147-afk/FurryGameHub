package com.clearblue.videowatermark;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;

/** 透明保护层：预览和导出都调用同一套 OverlayRenderer；只覆盖真实画面区域，不画到黑边上。 */
public class ProtectionView extends View {
    public ProtectSettings settings;
    private int srcW, srcH;

    public ProtectionView(Context c, ProtectSettings s) {
        super(c);
        settings = s;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setSource(int w, int h) { srcW = w; srcH = h; invalidate(); }
    public int sourceWidth() { return srcW; }
    public int sourceHeight() { return srcH; }

    /** 画面在预览框里的真实内容区域：等比居中，黑边不参与水印。 */
    private RectF contentRect() {
        float w = getWidth(), h = getHeight();
        if (srcW <= 0 || srcH <= 0) return new RectF(0, 0, w, h);
        float scale = Math.min(w / srcW, h / srcH);
        float cw = srcW * scale, ch = srcH * scale;
        float left = (w - cw) / 2f, top = (h - ch) / 2f;
        return new RectF(left, top, left + cw, top + ch);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (settings == null || srcW <= 0 || srcH <= 0 || getWidth() <= 0 || getHeight() <= 0) return;
        RectF r = contentRect();
        int cw = Math.max(1, Math.round(r.width()));
        int ch = Math.max(1, Math.round(r.height()));
        canvas.save();
        canvas.translate(r.left, r.top);
        canvas.clipRect(0, 0, cw, ch);
        settings.previewMode = true;
        OverlayRenderer.draw(canvas, cw, ch, settings);
        settings.previewMode = false;
        OverlayRenderer.border(canvas, cw, ch, 0x3327BFA0);
        canvas.restore();
    }
}
