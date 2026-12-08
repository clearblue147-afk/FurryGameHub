package com.clearblue.furrywall;

import android.app.Activity;
import android.content.Context;
import android.view.View;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CoreTest {
    @Test public void capsNeverOfferHigherThanSource() {
        WallpaperItem w = new WallpaperItem();
        w.width = 1080; w.height = 1920;
        List<Caps.Option> r = Caps.saveRes(w, 0);
        assertEquals("原始", r.get(0).label);
        for (Caps.Option o : r) assertTrue(o.value == 0 || o.value < 1080);
        assertFalse(r.contains(new Caps.Option(2160, "4K")));
        w.width = 720; w.height = 1280;
        r = Caps.saveRes(w, 0);
        assertEquals("原始", r.get(0).label);
        for (Caps.Option o : r) assertTrue(o.value == 0 || o.value < 720);
    }

    @Test public void singleAndDualWallpaperConfig() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("furrywall", 0).edit().clear().commit();
        FwPrefs.setInt(c, FwPrefs.KEY_WALL_MODE, WallpaperConfig.MODE_DUAL);
        FwPrefs.set(c, FwPrefs.KEY_WALL_PORTRAIT, item("p").toJson().toString());
        FwPrefs.set(c, FwPrefs.KEY_WALL_LANDSCAPE, item("l").toJson().toString());
        WallpaperConfig d = WallpaperConfig.read(c);
        assertEquals("l", d.current(true).key);
        assertEquals("p", d.current(false).key);
        FwPrefs.setInt(c, FwPrefs.KEY_WALL_MODE, WallpaperConfig.MODE_SINGLE);
        FwPrefs.set(c, FwPrefs.KEY_WALL_PORTRAIT, item("s").toJson().toString());
        WallpaperConfig s = WallpaperConfig.read(c);
        assertEquals("s", s.current(false).key);
    }

    @Test public void registryHasDozensAndFreeTier() {
        assertTrue(SourceRegistry.ALL.size() >= 30);
        int free = 0;
        for (SourceDef d : SourceRegistry.ALL) if (!d.needsKey) free++;
        assertTrue(free >= 18);
        Context c = RuntimeEnvironment.getApplication();
        assertTrue(SourceRegistry.readyCount(c) >= 20);
    }


    @Test public void namingUsesCharacterAndSeries() {
        String miku = "1girl absurdres hatsune_miku neverland_(vocaloid) vocaloid solo";
        assertEquals("Hatsune Miku · Vocaloid", Naming.fromSafebooru(miku, "7350685"));
        String merel = "1girl merel_(reverse:1999) reverse:1999 solo";
        assertEquals("Merel · Reverse:1999", Naming.fromSafebooru(merel, "7350673"));
        String aikatsu = "1girl aikatsu!_(series) idol";
        assertEquals("Aikatsu!", Naming.fromSafebooru(aikatsu, "7350667"));
    }

    @Test public void motionStaysOutOfStatic() {
        Context c = RuntimeEnvironment.getApplication();
        WallpaperItem m = item("motion");
        m.motion = true; m.tags.add("dynamic"); m.tags.add("motion");
        assertTrue(m.toJson().optBoolean("motion"));
        assertFalse(Catalog.visibleForTest(m, "dynamic"));
        assertFalse(Catalog.visibleForTest(m, "motion"));
        assertFalse(Catalog.visibleForTest(m, "anime"));
        WallpaperItem still = item("still");
        assertTrue(Catalog.visibleForTest(still, "anime"));
        assertFalse(Catalog.visibleForTest(still, "dynamic"));
    }

    @Test public void gifAndVideoDoNotLeakIntoStatic() {
        WallpaperItem gif = item("gif");
        gif.kind = WallpaperItem.GIF;
        assertFalse(Catalog.visibleForTest(gif, "anime"));
        assertTrue(Catalog.visibleForTest(gif, "dynamic"));
        WallpaperItem video = item("video");
        video.kind = WallpaperItem.VIDEO;
        assertFalse(Catalog.visibleForTest(video, "anime"));
        assertTrue(Catalog.visibleForTest(video, "dynamic"));
    }

    @Test public void sameImageUrlHasSameIdentity() {
        WallpaperItem a = item("a");
        a.fullUrl = "https://img.example/a.jpg?w=1080";
        WallpaperItem b = item("b");
        b.fullUrl = "https://img.example/a.jpg?w=480";
        assertEquals(a.identity(), b.identity());
        WallpaperItem local = item("local");
        local.localPath = "/tmp/a.png";
        assertEquals("local:/tmp/a.png", local.identity());
    }

    @Test public void originalImageIsNotDownsampled() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        WallpaperItem w = new WallpaperItem();
        w.kind = WallpaperItem.IMAGE;
        java.io.File f = new java.io.File(c.getCacheDir(), "fw-original-test.png");
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(1080, 1920, android.graphics.Bitmap.Config.ARGB_8888);
        new android.graphics.Canvas(b).drawColor(0xFF16B98C);
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        w.localPath = f.getAbsolutePath();
        android.graphics.Bitmap got = ImageLoader.full(c, w, 0);
        assertNotNull(got);
        assertEquals(1080, got.getWidth());
        assertEquals(1920, got.getHeight());
    }

    @Test public void threeDAlwaysCapped() {
        assertEquals(5f, ShakeParallax.MAX_DEG, 0.0001f);
        assertEquals(5f, ShakeParallax.capDeg(99f), 0.0001f);
        assertEquals(-5f, ShakeParallax.capDeg(-99f), 0.0001f);
    }

    @Test public void englishRuntimeDictionary() {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("furrywall", 0).edit().putString("lang", "en").commit();
        assertEquals("Settings", L.tr(c, "设置"));
        assertEquals("My favorites", L.tr(c, "我的收藏"));
        assertEquals("Portrait", L.tr(c, "竖屏"));
    }

    @Test public void pageJumpBypassesStaleLoad() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("furrywall", 0).edit().clear()
                .putBoolean("debug_no_load", true).putString("sources", "[\"safebooru\"]").commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        java.lang.reflect.Field load = MainActivity.class.getDeclaredField("loading");
        load.setAccessible(true);
        load.setBoolean(a, true);
        java.lang.reflect.Method go = MainActivity.class.getDeclaredMethod("goToPage", int.class, int.class);
        go.setAccessible(true);
        go.invoke(a, 3, 1);
        java.lang.reflect.Field page = MainActivity.class.getDeclaredField("page");
        page.setAccessible(true);
        assertEquals(3, page.getInt(a));
        go.invoke(a, 4, 1);
        assertEquals(4, page.getInt(a));
    }

    @Test public void tabsCanSwitch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("furrywall", 0).edit().putString("sources", "[\"unsplash\"]").commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Method m = MainActivity.class.getDeclaredMethod("selectTab", int.class, boolean.class);
        m.setAccessible(true);
        for (int i = 1; i < 3; i++) {
            m.invoke(a, i, false);
            assertNotNull(a.findViewById(android.R.id.content));
        }
    }

    private WallpaperItem item(String key) {
        WallpaperItem w = new WallpaperItem();
        w.key = key; w.sourceId = "test"; w.sourceName = "Test";
        w.title = key; w.fullUrl = "https://example.com/a.jpg";
        w.kind = WallpaperItem.IMAGE; w.width = 1080; w.height = 1920;
        w.tags.add("anime");
        return w;
    }
}
