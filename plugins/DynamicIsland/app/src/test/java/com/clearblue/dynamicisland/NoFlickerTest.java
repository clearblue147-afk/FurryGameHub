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

import static org.junit.Assert.assertEquals;

/** 服务每隔几秒重推一次状态；同样的内容重推时画面必须一帧都不变，不能闪烁。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class NoFlickerTest {

    private final int[] size = new int[]{0, 0};

    @Test
    public void repeatedPushDoesNotRepaint() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        IslandPill pill = new IslandPill(a, Palette.of(a), new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        }, new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {
                size[0] = w;
                size[1] = h;
            }
        });
        pill.setFrameLoopEnabled(false);
        pill.configure(104, 34, 0, 0xFF16B98C, 44);
        pill.setItem(item(1f));
        Bitmap first = render(pill);

        // 服务再推一次完全相同的内容（电池广播、媒体回调都会这样）
        pill.setItem(item(1f));
        Bitmap second = render(pill);
        assertEquals("同一内容重推不能改画面", true, first.sameAs(second));

        // 展开态：只换副标题（计时器每秒刷新）不能改尺寸、不能重放内容动画
        pill.setExpanded(true, false);
        pill.setItem(item(1f));
        Bitmap third = render(pill);
        pill.setItem(item(1f));
        Bitmap fourth = render(pill);
        assertEquals("展开态同一内容重推不能改画面", true, third.sameAs(fourth));
    }

    private IslandPill.Item item(float progress) {
        IslandPill.Item it = new IslandPill.Item();
        it.kind = 1;
        it.glyph = GlyphView.BOLT;
        it.compact = "91%";
        it.title = "正在充电";
        it.subtitle = "已充到 91%，继续插着就好";
        it.leftAction = "暂停";
        it.rightAction = "+1 分钟";
        it.progress = progress;
        return it;
    }

    private Bitmap render(IslandPill pill) {
        int w = Math.max(1, size[0]);
        int h = Math.max(1, size[1]);
        pill.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        pill.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pill.draw(new Canvas(bmp));
        return bmp;
    }
}
