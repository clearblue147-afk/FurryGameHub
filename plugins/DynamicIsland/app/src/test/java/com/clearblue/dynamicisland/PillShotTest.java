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

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class PillShotTest {

    @Test
    public void rendersPillStates() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Palette p = Palette.of(a);
        IslandPill.Host host = new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        };
        IslandPill.LayoutApplier ap = new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {}
        };
        File dir = new File("../../shots");
        if (!dir.exists()) dir.mkdirs();

        shot(a, p, host, ap, 104, 34, 0, "pill_collapsed.png", 0, "");
        shot(a, p, host, ap, 300, 120, 0, "pill_music.png", 3, "");
        shot(a, p, host, ap, 300, 120, 0, "pill_call.png", 4, "");
        shot(a, p, host, ap, 300, 120, 0, "pill_charging.png", 1, "");
    }

    private void shot(Activity a, Palette p, IslandPill.Host host, IslandPill.LayoutApplier ap,
                      int wDp, int hDp, int radius, String name, int kind, String extra)
            throws Exception {
        final int[] size = new int[]{Math.round(a.getResources().getDisplayMetrics().density * 104),
                Math.round(a.getResources().getDisplayMetrics().density * 34)};
        IslandPill.LayoutApplier recorder = new IslandPill.LayoutApplier() {
            public void apply(int w, int h, int r, int y) {
                size[0] = w;
                size[1] = h;
            }
        };
        IslandPill pill = new IslandPill(a, p, host, recorder);
        pill.setFrameLoopEnabled(false);
        pill.configure(104, 34, 0, p.primary, 0);
        IslandPill.Item it = new IslandPill.Item();
        it.kind = kind;
        if (kind == 0) {
            it.glyph = GlyphView.BOLT;
            it.compact = "78%";
            it.title = "正在充电";
            it.subtitle = "已充到 78%";
        } else if (kind == 3) {
            it.glyph = GlyphView.MUSIC;
            it.compact = "起风了";
            it.title = "起风了";
            it.subtitle = "买辣椒也用券";
            it.leftAction = "暂停";
            it.rightAction = "下一首";
            it.playing = true;
        } else if (kind == 4) {
            it.glyph = GlyphView.PHONE;
            it.compact = "来电";
            it.title = "来电";
            it.subtitle = "在岛上轻点可回到通话界面";
        }
        pill.setItem(it);
        pill.setExpanded(kind != 0, false);

        int wp = Math.max(1, size[0]);
        int hp = Math.max(1, size[1]);
        pill.measure(View.MeasureSpec.makeMeasureSpec(wp, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(hp, View.MeasureSpec.EXACTLY));
        pill.layout(0, 0, wp, hp);
        Bitmap bmp = Bitmap.createBitmap(wp + 24, hp + 24, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF0E1513);
        canvas.translate(12, 12);
        pill.draw(canvas);
        FileOutputStream o = new FileOutputStream(new File("../../shots", name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        org.junit.Assert.assertTrue(pill.getMeasuredWidth() > 0);
    }
}
