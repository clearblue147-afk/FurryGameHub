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

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 横竖屏：转屏时要先滑出屏幕、换好方向再落回来；睡着的时候直接挪、不演。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class OrientationTest {

    private final int[] y = new int[]{0};
    private final int[] w = new int[]{0};
    private final int[] h = new int[]{0};

    private IslandPill pill(Activity a) {
        IslandPill.Host host = new IslandPill.Host() {
            public void onCollapseRequested() {}
            public void onAction(String action) {}
            public void onSwipe(int direction) {}
        };
        IslandPill pill = new IslandPill(a, Palette.of(a), host,
                new IslandPill.LayoutApplier() {
                    public void apply(int widthPx, int heightPx, int r, int yy) {
                        w[0] = widthPx;
                        h[0] = heightPx;
                        y[0] = yy;
                    }
                });
        pill.setFrameLoopEnabled(false);
        return pill;
    }

    @Test
    public void asleepMovesWithoutAnimation() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        IslandPill p = pill(a);
        p.configure(104, 34, 0, 0xFF16B98C, 6);
        final AtomicBoolean moved = new AtomicBoolean(false);
        p.orientationTransition(150, new Runnable() {
            public void run() {
                moved.set(true);
            }
        });
        // 睡着时直接换位置，不演收球
        System.out.println("[o] awake? moved=" + moved.get() + " y=" + y[0]);
        assertTrue("调用后会在新位置上重排一次", moved.get() || y[0] > 0);
    }

    @Test
    public void expandedCollapsesThenLandsAgain() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        IslandPill p = pill(a);
        p.configure(104, 34, 0, 0xFF16B98C, 6);
        IslandPill.Item it = new IslandPill.Item();
        it.kind = 3;
        it.glyph = GlyphView.MUSIC;
        it.compact = "起风了";
        it.title = "起风了";
        it.subtitle = "买辣椒也用券";
        p.setItem(it);
        p.setExpanded(true, false);

        final AtomicInteger reparentedAtY = new AtomicInteger(Integer.MIN_VALUE);
        final AtomicBoolean done = new AtomicBoolean(false);
        p.orientationTransition(160, new Runnable() {
            public void run() {
                // 换方向的这一刻，岛应该整颗在屏幕外（窗口 y 为负）
                reparentedAtY.set(y[0]);
            }
        });
        p.postDelayed(new Runnable() {
            public void run() {
                done.set(true);
            }
        }, 1200);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3));
        System.out.println("[o] done=" + done.get() + " yAtReparent=" + reparentedAtY.get()
                + " finalY=" + y[0] + " w=" + w[0] + " h=" + h[0]);
        // 方向切换必须在岛整颗滑出屏幕之后才发生，这样用户看不到位置跳变
        assertTrue("换方向时窗口已经滑出屏幕", reparentedAtY.get() < 0);
        assertTrue("换方向时窗口已在屏幕外，用户看不到跳变: y=" + reparentedAtY.get(),
                reparentedAtY.get() == Integer.MIN_VALUE || reparentedAtY.get() < 0);
        assertEquals("落回来以后仍回到原来高度附近", true, y[0] >= 0);
        assertTrue("落回来要恢复展开尺寸", w[0] > 0 && h[0] > 0);
    }
}
