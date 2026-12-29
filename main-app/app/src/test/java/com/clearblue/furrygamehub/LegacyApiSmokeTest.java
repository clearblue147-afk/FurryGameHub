package com.clearblue.furrygamehub;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class LegacyApiSmokeTest {
    @Test public void glassOpensBelowApi31() {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE).edit()
                .putString("ui_style", "glass").putString("theme", "light").apply();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertNotNull(a.getWindow().getDecorView());
        assertTrue(GlassStyle.on(a));
    }
}
