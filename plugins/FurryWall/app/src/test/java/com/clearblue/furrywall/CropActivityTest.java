package com.clearblue.furrywall;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CropActivityTest {
    @Test public void cropActivityOpensWithLocalImage() throws Exception {
        File f = File.createTempFile("fw-crop", ".png");
        Bitmap b = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888);
        b.eraseColor(0xFF335544);
        FileOutputStream os = new FileOutputStream(f);
        b.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();

        WallpaperItem item = new WallpaperItem();
        item.key = "test:crop";
        item.kind = WallpaperItem.IMAGE;
        item.localPath = f.getAbsolutePath();
        item.width = 540; item.height = 960;

        Intent i = new Intent(RuntimeEnvironment.getApplication(), CropActivity.class);
        i.putExtra("item", item.toJson().toString());
        ActivityController<CropActivity> c = Robolectric.buildActivity(CropActivity.class, i).setup();
        assertNotNull(c.get());
        c.pause().stop().destroy();
    }
}
