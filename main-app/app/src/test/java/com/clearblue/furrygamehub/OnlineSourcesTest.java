package com.clearblue.furrygamehub;

import static org.junit.Assert.assertFalse;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class OnlineSourcesTest {
    @Test public void featuredPageHasItems() {
        assertFalse(OnlineWallpapers.loadPage(OnlineWallpapers.defaultCategory(), 1).isEmpty());
    }
}
