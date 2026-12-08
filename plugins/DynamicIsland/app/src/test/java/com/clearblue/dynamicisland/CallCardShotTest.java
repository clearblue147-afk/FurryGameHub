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

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertTrue;

/** 来电大卡片：头像 + 名称 + 来电 + 时间 + 接听/挂断，且展开后不能是空的。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class CallCardShotTest {

    private final int[] size = new int[]{400, 300};

    @Test
    public void rendersCallCard() throws Exception {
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

        IslandPill.Item it = new IslandPill.Item();
        it.kind = IslandPill.Item.KIND_CALL;
        it.alert = true;
        it.glyph = GlyphView.PHONE;
        it.compact = "来电";
        it.title = "来电";
        it.subtitle = "来电";
        it.caller = "中国电信";
        it.callWhen = "16:26";
        it.leftAction = "接听";
        it.rightAction = "挂断";
        it.progress = -1f;
        pill.setItem(it);
        pill.setExpanded(true, false);

        int w = size[0];
        int h = size[1];
        pill.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        pill.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pill.draw(new Canvas(bmp));

        File dir = new File("../../shots");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(dir, "call_card.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();

        int bright = 0, red = 0;
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int px = bmp.getPixel(x, y);
                if (Color.alpha(px) > 120 && Color.luminance(px) > 0.5f) bright++;
                if (Color.red(px) > 170 && Color.green(px) < 110) red++;
            }
        }
        System.out.println("[call] size=" + w + "x" + h + " bright=" + bright + " red=" + red);
        assertTrue("来电卡片要有文字", bright > 300);
        assertTrue("要有红色挂断按钮", red > 300);
    }
}
