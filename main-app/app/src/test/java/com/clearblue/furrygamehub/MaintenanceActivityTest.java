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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class MaintenanceActivityTest {

    @Test public void glassMaintenancePageOpens() {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE).edit()
                .putString("ui_style", "glass").putString("theme", "light").apply();
        MaintenanceActivity a = Robolectric.buildActivity(MaintenanceActivity.class).setup().get();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        assertNotNull(a.getWindow().getDecorView());
    }

    @Test public void safeModeDoesNotUseGlass() {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE).edit()
                .putString("ui_style", "glass").apply();
        app.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).edit()
                .putBoolean("safe_mode", true).apply();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        assertFalse(GlassStyle.on(a));
    }
}
