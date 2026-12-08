package com.clearblue.dynamicisland;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

/** 岛的四个角在任何时刻都必须是空的（胶囊），不能随时间被“呼吸”撑成方角。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class CapsuleShapeTest {

    @Test
    public void cornersStayEmptyForever() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        IslandPill pill = new IslandPill(a, Palette.of(a), new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        }, new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {}
        });
        pill.setFrameLoopEnabled(false);
        pill.configure(104, 34, 0, 0xFF16B98C, 6);

        Field f = IslandPill.class.getDeclaredField("breath");
        f.setAccessible(true);

        // 模拟开机后跑了 1 秒 / 10 分钟 / 5 小时
        for (float breath : new float[]{0f, 2f, 60f, 3000f, 20000f}) {
            f.setFloat(pill, breath);
            int w = Math.round(104 * a.getResources().getDisplayMetrics().density);
            int h = Math.round(34 * a.getResources().getDisplayMetrics().density);
            pill.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            pill.layout(0, 0, w, h);
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            pill.draw(new Canvas(bmp));

            assertEquals("breath=" + breath + " 左上角必须是空的（胶囊）",
                    0, android.graphics.Color.alpha(bmp.getPixel(1, 1)));
            assertEquals("breath=" + breath + " 右上角必须是空的",
                    0, android.graphics.Color.alpha(bmp.getPixel(w - 2, 1)));
            assertEquals("breath=" + breath + " 左下角必须是空的",
                    0, android.graphics.Color.alpha(bmp.getPixel(1, h - 2)));
            assertEquals("breath=" + breath + " 右下角必须是空的",
                    0, android.graphics.Color.alpha(bmp.getPixel(w - 2, h - 2)));
            // 中间那一行要有明显的一份岛本体，不能被裁没
            int bodyCount = 0;
            for (int x = 0; x < w; x++) {
                if (android.graphics.Color.alpha(bmp.getPixel(x, h / 2)) > 200) bodyCount++;
            }
            assertNotEquals("breath=" + breath + " 岛本体应该还在", 0, bodyCount);
        }
    }
}
