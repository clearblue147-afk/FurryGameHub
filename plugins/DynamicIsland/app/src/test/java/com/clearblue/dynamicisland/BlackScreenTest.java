package com.clearblue.dynamicisland;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.time.Duration;

import static org.junit.Assert.assertTrue;

/** 来电/通知结束后回到电量：连续收放、动画互相打断之后，岛上必须还有内容，不能只剩黑底。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class BlackScreenTest {

    private final int[] size = new int[]{0, 0};

    @Test
    public void survivesInterruptedTransitions() throws Exception {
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

        // 来电：弹出
        pill.setItem(item(4, "来电", "在岛上轻点可回到通话界面", true));
        pill.setExpanded(true, false);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // 来电结束 → 收起 + 立刻回到电量，中间还插一次展开（模拟服务 tick 的抢占）
        pill.setItem(item(1, "91%", "已充到 91%", false));
        pill.setExpanded(false, true);
        pill.setExpanded(true, true);
        pill.setItem(item(4, "来电", "在通话中", true));
        pill.setItem(item(1, "91%", "已充到 91%", false));
        pill.setExpanded(false, true);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));

        Bitmap bmp = render(pill);
        int body = 0xFF08090A;
        int content = 0;
        for (int x = 0; x < bmp.getWidth(); x++) {
            for (int y = 0; y < bmp.getHeight(); y++) {
                int px = bmp.getPixel(x, y);
                if (Color.alpha(px) > 80 && px != body) content++;
            }
        }
        System.out.println("[black] size=" + bmp.getWidth() + "x" + bmp.getHeight()
                + " contentPx=" + content);
        assertTrue("岛上必须还有内容（图标/文字），不能只剩黑底: " + content, content > 200);
    }

    private IslandPill.Item item(int kind, String compact, String sub, boolean alert) {
        IslandPill.Item it = new IslandPill.Item();
        it.kind = kind;
        it.alert = alert;
        it.glyph = kind == 4 ? GlyphView.PHONE : GlyphView.BOLT;
        it.compact = compact;
        it.title = kind == 4 ? "来电" : "正在充电";
        it.subtitle = sub;
        it.progress = kind == 1 ? 0.9f : -1f;
        it.leftAction = kind == 4 ? "回到通话" : "暂停";
        it.rightAction = kind == 1 ? "+1 分钟" : null;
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
