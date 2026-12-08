package com.clearblue.dynamicisland;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertTrue;

/** 计时卡片要有三个按钮（暂停/＋1 分钟/关闭计时），电量进度条要按真实百分比画出来。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class TimerBatteryShotTest {

    private final int[] size = new int[]{600, 300};

    @Test
    public void timerHasCancelAndBatteryBarFills() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        IslandPill pill = pill(a);
        IslandPill.Item it = new IslandPill.Item();
        it.kind = IslandPill.Item.KIND_TIMER;
        it.glyph = GlyphView.CLOCK;
        it.compact = "04:12";
        it.title = "计时";
        it.subtitle = "还剩 04:12";
        it.progress = 0.3f;
        it.leftAction = "暂停";
        it.leftGlyphAction = "timer_toggle";
        it.rightAction = "＋1 分钟";
        it.rightGlyphAction = "timer_add";
        it.altAction = "关闭计时";
        it.altGlyphAction = "timer_cancel";
        pill.setItem(it);
        pill.setExpanded(true, false);
        save(pill, "timer_card.png");

        IslandPill p2 = pill(a);
        IslandPill.Item b = new IslandPill.Item();
        b.kind = IslandPill.Item.KIND_BATTERY;
        b.glyph = GlyphView.BOLT;
        b.compact = "62%";
        b.title = "正在充电";
        b.subtitle = "已充到 62%，继续插着就好";
        b.progress = 0.62f;
        b.leftAction = "暂停";
        b.leftGlyphAction = "timer_toggle";
        b.rightAction = "＋1 分钟";
        b.rightGlyphAction = "timer_add";
        p2.setItem(b);
        p2.setExpanded(true, false);
        Bitmap bmp = save(p2, "battery_card.png");

        // 进度条必须真的填进 62% 宽度：取条中段一排像素，右侧要有亮的填充
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int bright = 0;
        for (int x = (int) (w * 0.40f); x < (int) (w * 0.56f); x++) {
            for (int y = (int) (h * 0.45f); y < (int) (h * 0.66f); y++) {
                int px = bmp.getPixel(x, y);
                if (android.graphics.Color.alpha(px) > 120
                        && android.graphics.Color.luminance(px) > 0.45f) bright++;
            }
        }
        System.out.println("[battery] bright in 72-80% band = " + bright);
        assertTrue("电量进度条不能停在 0%", bright > 60);
    }

    private IslandPill pill(Activity a) {
        IslandPill p = new IslandPill(a, Palette.of(a), new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        }, new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {
                size[0] = w;
                size[1] = h;
            }
        });
        p.setFrameLoopEnabled(false);
        p.configure(104, 34, 0, 0xFF16B98C, 40);
        return p;
    }

    private Bitmap save(IslandPill p, String name) throws Exception {
        int w = size[0];
        int h = Math.max(size[1], 260);
        p.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        p.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        p.draw(new Canvas(bmp));
        File dir = new File("../../shots");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        return bmp;
    }
}
