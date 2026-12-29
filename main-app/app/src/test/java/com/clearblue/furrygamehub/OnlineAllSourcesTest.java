package com.clearblue.furrygamehub;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class OnlineAllSourcesTest {
    @Test public void everyCategoryLoadsPageOne() {
        for (OnlineWallpapers.Category c : OnlineWallpapers.CATEGORIES) {
            assertTrue(c.id + " empty", OnlineWallpapers.loadPage(c, 1).size() > 0);
        }
    }
}
