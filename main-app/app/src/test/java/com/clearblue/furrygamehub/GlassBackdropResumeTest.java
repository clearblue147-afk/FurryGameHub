package com.clearblue.furrygamehub;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class GlassBackdropResumeTest {

    @Test public void resumeRestoresMainWallpaperGeometry() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE).edit()
                .putString("ui_style", "glass").putString("glass_wallpaper", "w6")
                .putString("theme", "light").apply();
        app.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).edit()
                .putBoolean("terms_ok", true)
                .putString("terms_version", TermsGate.TERMS_VERSION).apply();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        GlassWallpaperView main = find(a.getWindow().getDecorView());
        assertNotNull(main);
        int mw = main.getWidth(), mh = main.getHeight();
        assertTrue(mw > 0 && mh > 0);

        // 模拟详情页半透明窗口：自己的壁纸层高度更矮，写进全局快照
        int dh = Math.max(1, mh - 100);
        GlassWallpaperView detail = new GlassWallpaperView(a, WallpaperStore.resolve(a));
        detail.measure(View.MeasureSpec.makeMeasureSpec(mw, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dh, View.MeasureSpec.EXACTLY));
        detail.layout(0, 0, mw, dh);
        assertEquals(dh, current().height);

        GlassWallpaperView.resync(a);
        assertEquals(mh, current().height);
    }

    private static GlassBackdrop.Snapshot current() throws Exception {
        Field f = GlassBackdrop.class.getDeclaredField("current");
        f.setAccessible(true);
        return (GlassBackdrop.Snapshot) f.get(null);
    }

    private static GlassWallpaperView find(View v) {
        if (v instanceof GlassWallpaperView) return (GlassWallpaperView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                GlassWallpaperView r = find(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }
}
