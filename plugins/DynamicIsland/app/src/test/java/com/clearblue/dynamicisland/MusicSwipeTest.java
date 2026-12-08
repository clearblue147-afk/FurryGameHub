package com.clearblue.dynamicisland;

import android.content.Context;
import android.graphics.Rect;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;

import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class MusicSwipeTest {

    @Test
    public void swipeLeftOpensPlayerPage() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        FloatingSheet sheet = FloatingSheet.showDetail(c, Palette.of(c),
                new FloatingSheet.Host() {
                    public void onAction(String cmd) {}
                    public void onClosed() {}
                }, new Rect(100, 40, 300, 100),
                "music", "我要这响彻天地的自由", "阿贝贝", "汽水音乐");
        ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS);

        Field f = FloatingSheet.class.getDeclaredField("root");
        f.setAccessible(true);
        View root = (View) f.get(sheet);
        assertNotNull(root);

        long t = android.os.SystemClock.uptimeMillis();
        float y = 400, x0 = 900, x1 = 120;
        root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x0, y, 0));
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_MOVE, 700, y, 0));
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 80, MotionEvent.ACTION_MOVE, 400, y, 0));
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 120, MotionEvent.ACTION_UP, x1, y, 0));
        ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS);

        View page = root.findViewWithTag("playerPage");
        assertNotNull("横滑之后应当出现播放页", page);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1612, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1612);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(1080, 1612,
                android.graphics.Bitmap.Config.ARGB_8888);
        root.draw(new android.graphics.Canvas(bmp));
        java.io.File dir = new java.io.File("../../shots");
        if (!dir.exists()) dir.mkdirs();
        java.io.FileOutputStream o = new java.io.FileOutputStream(
                new java.io.File(dir, "music_player.png"));
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SWIPE ok " + page.getWidth() + "x" + page.getHeight());
    }
}
