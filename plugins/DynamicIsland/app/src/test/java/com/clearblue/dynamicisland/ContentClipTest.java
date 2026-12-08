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

import static org.junit.Assert.assertEquals;

/** 文字/按钮只能画在岛体内，不能溢到圆角外的空白处（否则看起来像压在壁纸上）。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class ContentClipTest {

    @Test
    public void contentNeverLeaksOutsideCapsule() throws Exception {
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
        IslandPill.Item it = new IslandPill.Item();
        it.kind = 1;
        it.glyph = GlyphView.BOLT;
        it.compact = "91%";
        it.title = "正在充电";
        it.subtitle = "已充到 91%，继续插着就好";
        it.leftAction = "暂停";
        it.rightAction = "+1 分钟";
        it.progress = 0.9f;
        pill.setItem(it);
        pill.setExpanded(true, false);

        // 故意给一个比内容更小的窗口：内容必须被形状裁掉，而不是画到外面
        int w = Math.round(80 * a.getResources().getDisplayMetrics().density);
        int h = Math.round(28 * a.getResources().getDisplayMetrics().density);
        pill.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        pill.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pill.draw(new Canvas(bmp));

        assertEquals("左上角不能有内容", 0, Color.alpha(bmp.getPixel(1, 1)));
        assertEquals("右上角不能有内容", 0, Color.alpha(bmp.getPixel(w - 2, 1)));
        assertEquals("左下角不能有内容", 0, Color.alpha(bmp.getPixel(1, h - 2)));
        assertEquals("右下角不能有内容", 0, Color.alpha(bmp.getPixel(w - 2, h - 2)));
    }
}
