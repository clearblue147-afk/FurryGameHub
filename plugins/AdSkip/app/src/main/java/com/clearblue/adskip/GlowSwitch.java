package com.clearblue.adskip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** 带辉光的开关：关闭为灰色，开启为薄荷绿；位移、轨道和辉光一起动画。 */
public class GlowSwitch extends View {
    public interface OnCheckedChangeListener { void onCheckedChanged(GlowSwitch v, boolean checked); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private boolean checked;
    private float progress;
    private int accent = 0xFF16B98C;
    private int offTrack = 0xFFC7D4CF;
    private int thumbColor = 0xFFFFFFFF;
    private OnCheckedChangeListener listener;
    private ValueAnimator anim;

    public GlowSwitch(Context c) { this(c, null); }
    public GlowSwitch(Context c, AttributeSet a) {
        super(c, a);
        setClickable(true);
        setFocusable(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setColors(int accent, int offTrack, int thumb) {
        this.accent = accent; this.offTrack = offTrack; this.thumbColor = thumb;
        invalidate();
    }

    public boolean isChecked() { return checked; }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) { listener = l; }

    public void setChecked(boolean on) { setChecked(on, true); }

    public void setChecked(boolean on, boolean animate) {
        if (checked == on && (!animate || progress == (on ? 1f : 0f))) return;
        checked = on;
        if (anim != null) anim.cancel();
        if (!animate) {
            progress = on ? 1f : 0f;
            invalidate();
            return;
        }
        anim = ValueAnimator.ofFloat(progress, on ? 1f : 0f);
        anim.setDuration(240);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    @Override protected void onMeasure(int w, int h) {
        int width = Ui.dp(getContext(), 58);
        int height = Ui.dp(getContext(), 34);
        setMeasuredDimension(resolveSize(width, w), resolveSize(height, h));
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float trackH = Math.min(h * 0.78f, Ui.dp(getContext(), 30));
        float trackW = Math.min(w * 0.92f, Ui.dp(getContext(), 54));
        float left = (w - trackW) / 2f, top = (h - trackH) / 2f;
        float r = trackH / 2f;
        rect.set(left, top, left + trackW, top + trackH);

        int trackColor = blend(offTrack, accent, progress);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(trackColor);
        canvas.drawRoundRect(rect, r, r, paint);

        float glow = progress;
        // 关闭时也有一圈很淡的灰色辉光，开启后换成绿色，不是普通 Switch 的硬切。
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 1.2f));
        int glowColor = blend(0xFFAEBDB8, accent, glow);
        for (int i = 1; i <= 3; i++) {
            int alpha = (int) ((18 + 22 * glow) * (4 - i) / 3f);
            paint.setColor((glowColor & 0x00FFFFFF) | (alpha << 24));
            float expand = Ui.dp(getContext(), 2.2f * i + 1f);
            rect.set(left - expand, top - expand, left + trackW + expand, top + trackH + expand);
            canvas.drawRoundRect(rect, r + expand, r + expand, paint);
        }
        rect.set(left, top, left + trackW, top + trackH);

        float thumbR = trackH * 0.80f / 2f;
        float cx = left + r + (trackW - trackH) * progress;
        float cy = top + trackH / 2f;

        paint.setStyle(Paint.Style.FILL);
        if (progress > 0.01f) {
            paint.setColor((accent & 0x00FFFFFF) | ((int) (90 * progress) << 24));
            paint.setShadowLayer(Ui.dp(getContext(), 7) * progress, 0, 0, accent);
        } else {
            paint.clearShadowLayer();
        }
        paint.setColor(thumbColor);
        canvas.drawCircle(cx, cy, thumbR + Ui.dp(getContext(), 1.2f), paint);
        paint.clearShadowLayer();

        paint.setColor(blend(0xFFE6ECE9, accent, progress));
        canvas.drawCircle(cx, cy, Ui.dp(getContext(), 2.1f), paint);
    }

    private int blend(int a, int b, float t) {
        int aa = (a >>> 24) & 0xff, ar = (a >>> 16) & 0xff, ag = (a >>> 8) & 0xff, ab = a & 0xff;
        int ba = (b >>> 24) & 0xff, br = (b >>> 16) & 0xff, bg = (b >>> 8) & 0xff, bb = b & 0xff;
        int a2 = (int) (aa + (ba - aa) * t), r2 = (int) (ar + (br - ar) * t);
        int g2 = (int) (ag + (bg - ag) * t), b2 = (int) (ab + (bb - ab) * t);
        return (a2 << 24) | (r2 << 16) | (g2 << 8) | b2;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            setAlpha(0.82f);
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            setAlpha(1f);
            if (isEnabled()) {
                setChecked(!checked);
                if (listener != null) listener.onCheckedChanged(this, checked);
            }
            performClick();
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_CANCEL) setAlpha(1f);
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() { super.performClick(); return true; }
}
