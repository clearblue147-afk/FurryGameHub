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
public class PluginGlassShotTool {
    @Test public void glassPluginsPage() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        LocaleHelper.setStyle(a, GlassStyle.GLASS);
        a.recreate();
        MainActivity b = Robolectric.buildActivity(MainActivity.class).setup().get();
        LocaleHelper.setStyle(b, GlassStyle.GLASS);
        ShadowLooper.idleMainLooper(150, TimeUnit.MILLISECONDS);
        ViewGroup nav = nav(b);
        nav.getChildAt(Pages.TAB_PLUGINS).performClick();
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        View root = b.findViewById(android.R.id.content);
        View shell = ((ViewGroup) root).getChildAt(0);
        Bitmap bmp = Bitmap.createBitmap(shell.getWidth(), shell.getHeight(), Bitmap.Config.ARGB_8888);
        shell.draw(new Canvas(bmp));
        File dir = new File("../mock");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(dir, "plugins_glass.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT glass size=" + shell.getWidth() + "x" + shell.getHeight());
    }
    private ViewGroup nav(MainActivity a) throws Exception {
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("nav");
        f.setAccessible(true);
        return (ViewGroup) f.get(a);
    }
}
