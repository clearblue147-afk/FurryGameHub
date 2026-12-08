package com.clearblue.furrygamehub;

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
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class MemProbeTool {
    @Test
    public void homeBack() throws Exception {
        CardBoard.resetMemory();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(150, TimeUnit.MILLISECONDS);
        ViewGroup nav = nav(a);
        nav.getChildAt(6).performClick();          // 设置
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        System.out.println("AFTER_SET pages=" + pageCount(a));
        nav.getChildAt(0).performClick();          // 回主页
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        CardBoard b = (CardBoard) find(a.findViewById(android.R.id.content), CardBoard.class);
        System.out.println("HOME active=" + (b == null ? -1 : b.activeIndex()) + " pages=" + pageCount(a)
                + " children=" + (b == null ? 0 : b.getChildCount()));
        shot(a, "mem_home.png");
    }

    @Test
    public void navFast() throws Exception {
        CardBoard.resetMemory();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(150, TimeUnit.MILLISECONDS);
        ViewGroup nav = nav(a);
        nav.getChildAt(3).performClick();
        ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS);
        nav.getChildAt(1).performClick();
        ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS);
        nav.getChildAt(4).performClick();
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a, "nav_fast.png");
    }

    private ViewGroup nav(MainActivity a) throws Exception {
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("nav");
        f.setAccessible(true);
        return (ViewGroup) f.get(a);
    }

    private int pageCount(MainActivity a) throws Exception {
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("content");
        f.setAccessible(true);
        ViewGroup c = (ViewGroup) f.get(a);
        return c == null ? -1 : ((ViewGroup) c.getChildAt(0)).getChildCount();
    }

    private void shot(MainActivity a, String name) throws Exception {
        View root = a.findViewById(android.R.id.content);
        View shell = ((ViewGroup) root).getChildAt(0);
        Bitmap bmp = Bitmap.createBitmap(shell.getWidth(), shell.getHeight(), Bitmap.Config.ARGB_8888);
        shell.draw(new Canvas(bmp));
        File dir = new File("../mock");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
    }

    private View find(View v, Class<?> cls) {
        if (cls.isInstance(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }
}
