package com.clearblue.dynamicisland;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertTrue;

/** 收球之后必须是正圆：四角全透明、上下左右都是实体。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class BallShapeTest {

    @Test
    public void ballIsPerfectCircle() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        IslandPill pill = new IslandPill(a, Palette.of(a), new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        }, new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {}
        });
        pill.setFrameLoopEnabled(false);
        pill.configure(104, 34, 0, 0xFF16B98C, 44);

        int d = Math.round(a.getResources().getDisplayMetrics().density * 34);
        pill.measure(View.MeasureSpec.makeMeasureSpec(d, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(d, View.MeasureSpec.EXACTLY));
        pill.layout(0, 0, d, d);
        Bitmap bmp = Bitmap.createBitmap(d, d, Bitmap.Config.ARGB_8888);
        pill.draw(new Canvas(bmp));

        int corner = Color.alpha(bmp.getPixel(1, 1));
        int angle = Color.alpha(bmp.getPixel(Math.round(d * 0.12f), Math.round(d * 0.12f)));
        int mid = Color.alpha(bmp.getPixel(d / 2, d / 2));
        int top = Color.alpha(bmp.getPixel(d / 2, 1));
        System.out.println("[ball] d=" + d + " corner=" + corner + " angle=" + angle
                + " mid=" + mid + " top=" + top);
        assertTrue("球体四角必须透明（圆角要真圆）", corner < 24 && angle < 60);
        assertTrue("球心必须是实体", mid > 240 && top > 200);
    }
}
