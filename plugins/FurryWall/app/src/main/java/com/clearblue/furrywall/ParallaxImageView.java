package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Bitmap;
import android.widget.ImageView;

/** 图片的 3D 位移层：先放大 6%，再做位移/轻微旋转，边缘不会露黑。 */
public final class ParallaxImageView extends ImageView {
    private float amount;
    private float maxShiftPx;

    public ParallaxImageView(Context c) {
        super(c);
        setScaleType(ScaleType.CENTER_CROP);
        setScaleX(1.16f);
        setScaleY(1.16f);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            setCameraDistance(getResources().getDisplayMetrics().density * 1200);
        }
    }

    public void setBitmapSafe(Bitmap b) {
        setImageBitmap(b);
    }

    public void setAmount(float a) { amount = a; }

    private float clampDeg(float v) {
        return Math.max(-ShakeParallax.MAX_DEG, Math.min(ShakeParallax.MAX_DEG, v));
    }

    public void apply(float dx, float dy, float angleX, float angleY) {
        if (maxShiftPx <= 0) maxShiftPx = getResources().getDisplayMetrics().widthPixels * 0.025f;
        setTranslationX(dx * maxShiftPx * 2.0f);
        setTranslationY(dy * maxShiftPx * 2.0f);
        setRotationX(clampDeg(angleX * 0.55f));
        setRotationY(clampDeg(angleY * 0.55f));
    }
}
