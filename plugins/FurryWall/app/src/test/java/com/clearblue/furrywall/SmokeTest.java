package com.clearblue.furrywall;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class SmokeTest {
    @Test public void mainScreenRenders() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("furrywall", 0).edit().putString("sources", "[\"unsplash\"]").commit();
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View root = a.findViewById(android.R.id.content);
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File out = new File("mock/plugin_main.png");
        out.getParentFile().mkdirs();
        FileOutputStream fos = new FileOutputStream(out);
        b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        assertNotNull(out);
    }

    @Test public void viewerRenders() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        WallpaperItem it = new WallpaperItem();
        it.key = "local:test";
        it.sourceId = "local";
        it.sourceName = "我的上传";
        it.title = "测试壁纸";
        it.kind = WallpaperItem.IMAGE;
        it.width = 1080; it.height = 1920;
        it.tags.add("portrait");
        it.localPath = new File("mock/test_wall.png").getAbsolutePath();
        android.graphics.Bitmap bm = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm); cv.drawColor(0xFF16B98C);
        FileOutputStream fos = new FileOutputStream(it.localPath); bm.compress(Bitmap.CompressFormat.PNG, 100, fos); fos.close();
        android.content.Intent i = new android.content.Intent(app, ViewerActivity.class);
        i.putExtra("item", it.toJson().toString());
        Activity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        View root = a.findViewById(android.R.id.content);
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File out = new File("mock/plugin_viewer.png");
        FileOutputStream fos2 = new FileOutputStream(out); b.compress(Bitmap.CompressFormat.PNG, 100, fos2); fos2.close();
        assertNotNull(out);
    }
}
