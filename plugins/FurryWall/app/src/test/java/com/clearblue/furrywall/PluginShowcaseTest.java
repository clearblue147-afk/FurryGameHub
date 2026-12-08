package com.clearblue.furrywall;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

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
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class PluginShowcaseTest {
    private final int[] A = {0xFF0B3B32, 0xFF123A5A, 0xFF5A2D20, 0xFF3D2452, 0xFF234D2A, 0xFF4A3A12};
    private final int[] B = {0xFF31D6B0, 0xFF8EC5FF, 0xFFFFB36B, 0xFFC9A0FF, 0xFF9FE08A, 0xFFFFD76B};
    private final String[] T = {"森林公路", "深空星云", "橙沙海岸", "紫夜山谷", "苔原晨雾", "金色草甸"};

    @Test public void discoverDefault() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("furrywall", 0).edit().clear()
                .putBoolean("debug_no_load", true).commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        List<WallpaperItem> list = new ArrayList<WallpaperItem>();
        for (int i = 0; i < 10; i++) list.add(local(i));
        Method m = MainActivity.class.getDeclaredMethod("appendItems", List.class);
        m.setAccessible(true);
        m.invoke(a, list);
        ShadowLooper.idleMainLooper();
        Thread.sleep(700);
        shot(a, "mock/fw_discover_default.png");
    }

    @Test public void discoverEnglish() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("furrywall", 0).edit().clear()
                .putBoolean("debug_no_load", true).putString("lang", "en").commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        List<WallpaperItem> list = new ArrayList<WallpaperItem>();
        for (int i = 0; i < 10; i++) list.add(local(i));
        Method m = MainActivity.class.getDeclaredMethod("appendItems", List.class);
        m.setAccessible(true);
        m.invoke(a, list);
        ShadowLooper.idleMainLooper();
        Thread.sleep(700);
        shot(a, "mock/fw_discover_en.png");
    }

    @Test public void discoverLive() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("furrywall", 0).edit().clear().commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Thread.sleep(14000);
        ShadowLooper.idleMainLooper();
        shot(a, "mock/fw_discover_live.png");
    }

    @Test public void discoverDynamic() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("furrywall", 0).edit().clear()
                .putBoolean("debug_no_load", true).commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Method m = MainActivity.class.getDeclaredMethod("setMode", boolean.class);
        m.setAccessible(true);
        m.invoke(a, true);
        List<WallpaperItem> list = new ArrayList<WallpaperItem>();
        for (int i = 0; i < 10; i++) {
            WallpaperItem w = local(i);
            w.kind = WallpaperItem.VIDEO;
            w.motion = false;
            w.tags.add("dynamic"); w.tags.add("video");
            list.add(w);
        }
        Method add = MainActivity.class.getDeclaredMethod("appendItems", List.class);
        add.setAccessible(true);
        add.invoke(a, list);
        ShadowLooper.idleMainLooper();
        Thread.sleep(700);
        shot(a, "mock/fw_discover_dynamic.png");
    }

    @Test public void discoverGrid() throws Exception {
        RuntimeEnvironment.getApplication().getSharedPreferences("furrywall", 0).edit()
                .putString("sources", "[\"picsum\"]").putString("lang", "zh").commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        List<WallpaperItem> list = new ArrayList<WallpaperItem>();
        for (int i = 0; i < 10; i++) list.add(local(i));
        Method m = MainActivity.class.getDeclaredMethod("appendItems", List.class);
        m.setAccessible(true);
        m.invoke(a, list);
        ShadowLooper.idleMainLooper();
        shot(a, "mock/fw_discover.png");
    }

    @Test public void viewerWithImage() throws Exception {
        WallpaperItem it = local(1);
        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), ViewerActivity.class);
        i.putExtra("item", it.toJson().toString());
        Activity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        Thread.sleep(900);
        ShadowLooper.idleMainLooper();
        shot(a, "mock/fw_viewer_real.png");
    }

    private WallpaperItem local(int i) {
        WallpaperItem w = new WallpaperItem();
        String[] animeTitles = {"Hatsune Miku · Vocaloid", "Merel · Reverse:1999",
                "Aikatsu!", "Hoshimachi Suisei · Hololive",
                "Hoshimachi Suisei · Hololive", "Hanakaji · Anime"};
        w.key = "safebooru:show" + i; w.sourceId = "safebooru"; w.sourceName = "Safebooru 动漫";
        w.title = i < animeTitles.length ? animeTitles[i] : "Anime · 独立样张 " + i;
        w.kind = WallpaperItem.IMAGE; w.width = 1080; w.height = 1920;
        w.tags.add("portrait"); w.tags.add("anime"); w.tags.add("3d"); w.depth = true;
        File real = new File("app/mock/anime" + (i % 6) + ".jpg");
        if (!real.exists()) real = new File("mock/anime" + (i % 6) + ".jpg");
        if (real.exists()) { w.localPath = real.getAbsolutePath(); return w; }
        w.localPath = new File("mock/show" + i + ".png").getAbsolutePath();
        File f = new File(w.localPath); f.getParentFile().mkdirs();
        Bitmap b = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 540, 960, A[i], B[i], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 540, 960, p);
        p.setShader(null); p.setColor(0xCCFFFFFF); p.setTextSize(42); p.setFakeBoldText(true);
        c.drawText(T[i], 36, 120, p);
        p.setColor(0x88FFFFFF); p.setTextSize(18);
        c.drawText("1080 × 1920 · 3D", 36, 160, p);
        try { FileOutputStream o = new FileOutputStream(f); b.compress(Bitmap.CompressFormat.PNG, 100, o); o.close(); } catch (Throwable ignored) {}
        return w;
    }

    private void settle(View v) {
        if (v == null) return;
        v.setAlpha(1f); v.setTranslationX(0f); v.setTranslationY(0f);
        v.setScaleX(1f); v.setScaleY(1f);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) settle(g.getChildAt(i));
        }
    }

    private void shot(Activity a, String path) {
        View root = a.findViewById(android.R.id.content);
        settle(root);
        int w = 1080, h = 2280;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File out = new File(path); out.getParentFile().mkdirs();
        try { FileOutputStream fos = new FileOutputStream(out); b.compress(Bitmap.CompressFormat.PNG, 100, fos); fos.close(); } catch (Throwable ignored) {}
    }
}
