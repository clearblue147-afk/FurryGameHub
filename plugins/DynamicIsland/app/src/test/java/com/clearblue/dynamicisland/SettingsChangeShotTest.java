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

import java.io.File;
import java.io.FileOutputStream;

/** 改设置（尺寸 / 上下位置）之后岛的形状与内容是否还完整。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class SettingsChangeShotTest {

    private int[] size = new int[]{0, 0};

    @Test
    public void settingsChangeKeepsCapsule() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Palette p = Palette.of(a);
        IslandPill.Host host = new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        };
        IslandPill.LayoutApplier rec = new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {
                size[0] = w;
                size[1] = h;
            }
        };
        IslandPill pill = new IslandPill(a, p, host, rec);
        pill.setFrameLoopEnabled(false);
        pill.configure(104, 34, 0, p.primary, 92);
        pill.setItem(charging());
        pill.setExpanded(true, false);
        shot(a, pill, "cfg_1_expanded.png");

        pill.configure(160, 40, 0, p.primary, 92);
        shot(a, pill, "cfg_2_width.png");

        pill.configure(160, 40, 0, p.primary, 160);
        shot(a, pill, "cfg_3_offset.png");

        pill.configure(60, 34, 0, p.primary, 6);
        shot(a, pill, "cfg_4_narrow.png");
    }

    private IslandPill.Item charging() {
        IslandPill.Item it = new IslandPill.Item();
        it.kind = 1;
        it.glyph = GlyphView.BOLT;
        it.compact = "96%";
        it.title = "正在充电";
        it.subtitle = "已充到 96%，继续插着就好";
        it.leftAction = "暂停";
        it.rightAction = "+1 分钟";
        it.progress = 0.96f;
        return it;
    }

    private void shot(Activity a, IslandPill pill, String name) throws Exception {
        int w = Math.max(1, size[0]);
        int h = Math.max(1, size[1]);
        pill.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        pill.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w + 24, h + 24, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFF0E1513);
        c.translate(12, 12);
        pill.draw(c);
        File dir = new File("../../shots");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("[shot] " + name + " size=" + w + "x" + h);
    }
}
