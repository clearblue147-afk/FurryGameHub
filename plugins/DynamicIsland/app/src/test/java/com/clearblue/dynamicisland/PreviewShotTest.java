package com.clearblue.dynamicisland;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class PreviewShotTest {

    @Test
    public void settingsPageLooksRight() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        shot(root, "settings_page.png");
    }

    private void shot(View root, String name) throws Exception {
        int w = Math.max(1, root.getWidth());
        int h = Math.max(1, root.getHeight());
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        root.draw(c);
        File dir = new File("../../shots");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("[shot] " + name + " " + w + "x" + h);
    }
}
