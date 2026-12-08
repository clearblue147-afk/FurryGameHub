package com.clearblue.furrygamehub;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class PluginTermsCoverageTest {
    @Test public void pluginGroupCoversAllCurrentPlugins() {
        Context c = RuntimeEnvironment.getApplication();
        Legal.Group[] groups = Legal.groups(c);
        Legal.Group pluginGroup = null;
        for (Legal.Group g : groups) {
            if (g.name.contains("插件专项")) { pluginGroup = g; break; }
        }
        assertTrue("plugin terms group missing", pluginGroup != null);
        assertEquals(22, pluginGroup.docs.length);
        assertTrue(pluginGroup.docs[14].title.contains("开屏广告跳过"));
        assertTrue(pluginGroup.docs[15].title.contains("墨阁"));
        assertTrue(pluginGroup.docs[16].title.contains("澄野壁纸"));
    }
}
