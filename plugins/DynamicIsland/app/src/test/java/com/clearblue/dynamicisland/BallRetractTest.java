package com.clearblue.dynamicisland;

import android.app.Activity;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.time.Duration;

import static org.junit.Assert.assertTrue;

/** 收球必须是正圆（不能残留水滴拉伸），并且最终整颗滑出屏幕。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class BallRetractTest {

    private final int[] size = new int[]{300, 120};

    @Test
    public void ballIsRoundAndSlidesOut() throws Exception {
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
        pill.configure(104, 34, 0, 0xFF16B98C, 40);
        IslandPill.Item it = new IslandPill.Item();
        it.kind = IslandPill.Item.KIND_BATTERY;
        it.compact = "88%";
        it.title = "正在充电";
        it.subtitle = "已充到 88%";
        it.progress = 0.88f;
        pill.setItem(it);
        pill.setExpanded(true, false);

        pill.sleepAway();
        // 测试环境帧循环是关的，手动把收球动画收尾，检查收球这一刻的形状
        Field sa = IslandPill.class.getDeclaredField("sizeAnim");
        sa.setAccessible(true);
        android.animation.Animator anim = (android.animation.Animator) sa.get(pill);
        if (anim != null) anim.end();

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        System.out.println("[ball] w=" + size[0] + " h=" + size[1]
                + " sx=" + pill.getScaleX() + " sy=" + pill.getScaleY());
        assertTrue("收球窗口必须是正方形", size[0] == size[1]);
        assertTrue("收球不能残留纵向拉伸", Math.abs(pill.getScaleX() - 1f) < 0.02f
                && Math.abs(pill.getScaleY() - 1f) < 0.02f);

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
        Field sl = IslandPill.class.getDeclaredField("slide");
        sl.setAccessible(true);
        float slide = sl.getFloat(pill);
        System.out.println("[ball] final slide=" + slide + " h=" + size[1]);
        assertTrue("最后整个岛要滑到屏幕外", slide < -size[1]);
    }
}
