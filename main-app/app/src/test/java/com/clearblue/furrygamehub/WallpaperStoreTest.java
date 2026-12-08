package com.clearblue.furrygamehub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class WallpaperStoreTest {

    @Test
    public void onlineWallpaperPersistsResolvesAndClears() {
        Context c = RuntimeEnvironment.getApplication();
        for (WallpaperStore.Online o : WallpaperStore.online(c)) {
            WallpaperStore.removeOnline(c, Collections.singleton(o.key));
        }

        Bitmap bmp = Bitmap.createBitmap(90, 160, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(Color.rgb(40, 120, 200));
        assertTrue(WallpaperStore.saveOnline(c, "test-1", "Tester",
                "https://picsum.photos/id/test-1", bmp));
        assertEquals(1, WallpaperStore.onlineCount(c));

        WallpaperStore.Online item = WallpaperStore.onlineItem(c, WallpaperStore.onlineKey("test-1"));
        assertNotNull(item);
        assertTrue(item.file.isFile());
        assertTrue(item.file.length() > 0);
        assertEquals(item.file, WallpaperStore.resolve(c, item.key).file);

        LocaleHelper.setWallpaper(c, item.key);
        assertEquals(item.key, WallpaperStore.key(c));

        assertEquals(1, WallpaperStore.removeOnline(c, Collections.singleton(item.key)));
        assertEquals(0, WallpaperStore.onlineCount(c));
    }
}
