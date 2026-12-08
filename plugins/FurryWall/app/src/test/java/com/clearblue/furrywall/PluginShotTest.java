package com.clearblue.furrywall;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class PluginShotTest {
    @Test public void mainAndSettings() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("furrywall", 0).edit()
                .putString("sources", "[\"picsum\"]").putString("lang", "zh").commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        shot(a, "mock/fw_main.png");
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("selectTab", int.class, boolean.class);
        m.setAccessible(true);
        m.invoke(a, 2, false);
        ShadowLooper.idleMainLooper();
        java.lang.reflect.Field pf = MainActivity.class.getDeclaredField("settingsPage");
        pf.setAccessible(true);
        View settings = (View) pf.get(a);
        System.out.println("SETTINGS page h=" + settings.getHeight() + " vis=" + settings.getVisibility());
        if (settings instanceof ViewGroup) {
            View content = ((ViewGroup) settings).getChildAt(0);
            System.out.println("SETTINGS content h=" + content.getHeight() + " lp=" + content.getLayoutParams().height);
            if (content instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) content).getChildCount(); i++) {
                View c = ((ViewGroup) content).getChildAt(i);
                System.out.println("  child " + i + " " + c.getClass().getSimpleName() + " h=" + c.getHeight() + " lp=" + c.getLayoutParams().height);
            }
        }
        shot(a, "mock/fw_settings.png");
        m.invoke(a, 1, false);
        shot(a, "mock/fw_favorites.png");
    }

    @Test public void viewerAndSourcePanel() throws Exception {
        WallpaperItem it = new WallpaperItem();
        it.key = "local:shot"; it.sourceId = "local"; it.sourceName = "我的上传";
        it.title = "3D 视差测试"; it.kind = WallpaperItem.IMAGE;
        it.width = 1080; it.height = 1920; it.tags.add("portrait"); it.depth = true;
        it.localPath = new File("mock/wall.png").getAbsolutePath();
        Bitmap bm = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(0xFF0B2A24);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 8; i++) {
            p.setColor(0xFF000000 | (0x22 << 24) | (i * 20) << 8 | (255 - i * 20));
            c.drawCircle(540 + i * 60, 900, 300 - i * 20, p);
        }
        File f = new File(it.localPath); f.getParentFile().mkdirs();
        FileOutputStream o = new FileOutputStream(f); bm.compress(Bitmap.CompressFormat.PNG, 100, o); o.close();
        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), ViewerActivity.class);
        i.putExtra("item", it.toJson().toString());
        Activity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        shot(a, "mock/fw_viewer.png");

        Activity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openSourceSheet");
        m.setAccessible(true);
        m.invoke(main);
        ShadowLooper.idleMainLooper();
        android.app.Dialog d = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        if (d != null && d.getWindow() != null) shot(d.getWindow().getDecorView(), "mock/fw_sources.png");
    }

    private void shot(Activity a, String path) {
        shot(a.findViewById(android.R.id.content), path);
    }

    private void shot(View root, String path) {
        int w = 1080, h = 2280;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File out = new File(path); out.getParentFile().mkdirs();
        try { FileOutputStream fos = new FileOutputStream(out); b.compress(Bitmap.CompressFormat.PNG, 100, fos); fos.close(); }
        catch (Throwable ignored) {}
    }
}
