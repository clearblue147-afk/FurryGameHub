package com.clearblue.dynamicisland;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/**
 * 会「带模糊地淡入淡出、并且上下位移」的文字。
 *
 * progress = 1 是完全显示，0 是完全隐藏：
 *  - 进入（direction=1）：从下往上走到中间，alpha 0→1，模糊 由大到无；
 *  - 退出（direction=-1）：从中间往上走出去，alpha 1→0，模糊 由无到大。
 * 位移上限按自身高度算并夹在控件内，所以文字永远不会跑出灵动岛的背景边框。
 */
public class BlurText extends View {

    private String text = "";
    private float sizeSp = 13f;
    private int color = 0xFFFFFFFF;
    private boolean bold = false;
    private boolean singleLine = true;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = 1f;
    private int direction = 1;

    private Bitmap cache;
    private Canvas cacheCanvas;
    private int[] buf = new int[0];
    private int[] tmp = new int[0];
    /** 已算好的模糊图与对应的模糊半径 / 文字 / 尺寸。 */
    private Bitmap blurCache;
    private int blurR = -1;
    private String blurKey = "";
    private final Paint blitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BlurText(Context c) {
        super(c);
        paint.setTypeface(Typeface.DEFAULT);
    }

    /** 描边：给文字加一圈淡阴影，深色壁纸上更清楚。 */
    public void setStroke(boolean on) {
        if (on) {
            paint.setShadowLayer(getResources().getDisplayMetrics().density * 2.2f,
                    0, 0, 0xB3000000);
            blitPaint.setShadowLayer(getResources().getDisplayMetrics().density * 2.2f,
                    0, 0, 0xB3000000);
        } else {
            paint.clearShadowLayer();
            blitPaint.clearShadowLayer();
        }
        invalidate();
    }

    public void setText(String s) {
        String t = s == null ? "" : s;
        if (t.equals(text)) return;
        text = t;
        requestLayout();
        invalidate();
    }

    public String getText() {
        return text;
    }

    public void setTextSize(float sp) {
        sizeSp = sp;
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        requestLayout();
        invalidate();
    }

    public void setTextColor(int c) {
        color = c;
        invalidate();
    }

    public void setBold(boolean b) {
        bold = b;
        paint.setTypeface(b ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        requestLayout();
        invalidate();
    }

    public void setSingleLine(boolean b) {
        singleLine = b;
        requestLayout();
    }

    /** 0 完全隐藏（模糊 + 位移），1 完全显示。 */
    public void setProgress(float v) {
        float np = Math.max(0f, Math.min(1f, v));
        if (Math.abs(np - progress) < 0.002f) return;
        progress = np;
        invalidate();
    }

    public float getProgress() {
        return progress;
    }

    /** 1 = 淡入（自下向中），-1 = 淡出（自中向上）。 */
    public void setDirection(int dir) {
        direction = dir >= 0 ? 1 : -1;
        invalidate();
    }

    /** 复位成「已显示」。 */
    public void snapVisible() {
        progress = 1f;
        direction = 1;
        invalidate();
    }

    /** 复位成「已隐藏」。 */
    public void snapHidden() {
        progress = 0f;
        invalidate();
    }

    private float maxShift() {
        float th = textHeight();
        float room = (getHeight() - th) / 2f;
        float cap = dp(7);
        return Math.max(0f, Math.min(cap, room));
    }

    private float textHeight() {
        Paint.FontMetrics fm = paint.getFontMetrics();
        return fm.descent - fm.ascent;
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = (int) Math.ceil(paint.measureText(text)) + (int) dp(2);
        float th = textHeight();
        int h = (int) Math.ceil(th) + (int) dp(2);
        int wMode = MeasureSpec.getMode(widthSpec);
        int hMode = MeasureSpec.getMode(heightSpec);
        if (wMode == MeasureSpec.EXACTLY) w = MeasureSpec.getSize(widthSpec);
        if (wMode == MeasureSpec.AT_MOST) w = Math.min(w, MeasureSpec.getSize(widthSpec));
        if (hMode == MeasureSpec.EXACTLY) h = MeasureSpec.getSize(heightSpec);
        if (hMode == MeasureSpec.AT_MOST) h = Math.min(h, MeasureSpec.getSize(heightSpec));
        setMeasuredDimension(Math.max(0, w), Math.max(1, h));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (text.length() == 0 || progress <= 0.01f) return;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        paint.setTextSize(sizeSp * getResources().getDisplayMetrics().scaledDensity);
        paint.setColor(color);
        paint.setAlpha((int) (255 * Math.min(1f, progress * 1.15f)));

        float shift = maxShift() * direction * (1f - progress);
        float baseline = h / 2f - (paint.getFontMetrics().ascent + paint.getFontMetrics().descent) / 2f;
        float blur = Math.max(0f, (1f - progress) * dp(3.4f));

        if (singleLine) {
            float x = Math.max(0f, (w - paint.measureText(text)) / 2f);
            // 单行文字在内容块里左对齐，居中交给外层容器
            x = 0f;
            drawText(canvas, text, x, baseline + shift, blur, w, h);
        } else {
            drawText(canvas, text, 0, baseline + shift, blur, w, h);
        }
    }

    private void drawText(Canvas canvas, String s, float x, float y, float blur,
                          float w, float h) {
        if (blur < 0.6f) {
            canvas.drawText(s, x, y, paint);
            return;
        }
        int iw = Math.max(1, (int) w);
        int ih = Math.max(1, (int) h);
        int r = Math.max(1, Math.round(blur));
        String key = s + "|" + iw + "x" + ih + "|" + (int) paint.getTextSize();
        if (blurCache == null || blurR != r || !key.equals(blurKey)
                || blurCache.getWidth() != iw || blurCache.getHeight() != ih) {
            if (cache == null || cache.getWidth() != iw || cache.getHeight() != ih) {
                cache = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888);
                cacheCanvas = new Canvas(cache);
                buf = new int[iw * ih];
                tmp = new int[iw * ih];
            }
            cache.eraseColor(0);
            paint.setAlpha(255);
            cacheCanvas.drawText(s, x, y, paint);
            cache.getPixels(buf, 0, iw, 0, 0, iw, ih);
            blurPass(buf, tmp, iw, ih, r, true);
            blurPass(tmp, buf, iw, ih, r, false);
            if (blurCache == null || blurCache.getWidth() != iw
                    || blurCache.getHeight() != ih) {
                blurCache = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888);
            }
            blurCache.setPixels(buf, 0, iw, 0, 0, iw, ih);
            blurR = r;
            blurKey = key;
        }
        blitPaint.setAlpha(Math.min(255, Math.max(0, (int) (255 * Math.min(1f, progress * 1.15f)))));
        canvas.drawBitmap(blurCache, 0, 0, blitPaint);
    }

    /** 两遍可分离盒式模糊，只处理小尺寸文字位图，代价很低。 */
    private static void boxBlur(int[] pix, int w, int h, int r) {
        if (r < 1) return;
        int[] tmp = new int[pix.length];
        blurPass(pix, tmp, w, h, r, true);
        blurPass(tmp, pix, w, h, r, false);
    }

    private static void blurPass(int[] src, int[] dst, int w, int h, int r, boolean horizontal) {
        int len = horizontal ? w : h;
        int lines = horizontal ? h : w;
        int div = r * 2 + 1;
        for (int line = 0; line < lines; line++) {
            int base = horizontal ? line * w : line;
            int step = horizontal ? 1 : w;
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int k = -r; k <= r; k++) {
                int idx = base + clamp(k, 0, len - 1) * step;
                int c = src[idx];
                a += (c >>> 24) & 0xFF;
                rr += (c >> 16) & 0xFF;
                gg += (c >> 8) & 0xFF;
                bb += c & 0xFF;
            }
            for (int i = 0; i < len; i++) {
                dst[base + i * step] = ((a / div) << 24) | ((rr / div) << 16)
                        | ((gg / div) << 8) | (bb / div);
                int out = base + clamp(i - r, 0, len - 1) * step;
                int in = base + clamp(i + r + 1, 0, len - 1) * step;
                int co = src[out];
                int ci = src[in];
                a += ((ci >>> 24) & 0xFF) - ((co >>> 24) & 0xFF);
                rr += ((ci >> 16) & 0xFF) - ((co >> 16) & 0xFF);
                gg += ((ci >> 8) & 0xFF) - ((co >> 8) & 0xFF);
                bb += (ci & 0xFF) - (co & 0xFF);
            }
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
