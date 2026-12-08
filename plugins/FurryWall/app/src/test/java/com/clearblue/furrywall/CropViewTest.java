package com.clearblue.furrywall;

import android.graphics.Bitmap;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CropViewTest {
    @Test public void cropRatioCanFlipBetweenPortraitAndLandscape() {
        CropView v = new CropView(RuntimeEnvironment.getApplication());
        v.layout(0, 0, 300, 600);
        Bitmap src = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888);
        src.eraseColor(0xFF336655);
        v.setAspectRatio(0.5f);
        v.setBitmap(src);

        Bitmap portrait = v.getCropBitmap();
        assertNotNull(portrait);
        assertTrue(Math.abs((portrait.getWidth() / (float) portrait.getHeight()) - 0.5f) < 0.03f);

        v.setAspectRatio(2f);
        Bitmap landscape = v.getCropBitmap();
        assertNotNull(landscape);
        assertTrue(Math.abs((landscape.getWidth() / (float) landscape.getHeight()) - 2f) < 0.06f);
        assertTrue(landscape.getWidth() > landscape.getHeight());
    }
}
