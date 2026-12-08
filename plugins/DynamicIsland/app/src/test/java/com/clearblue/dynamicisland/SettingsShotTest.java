package com.clearblue.dynamicisland;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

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
public class SettingsShotTest {

    @Test
    public void rendersSettingsPage() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View root = a.findViewById(android.R.id.content);
        ViewGroup vg = (ViewGroup) root;
        View page = vg.getChildAt(0);
        page.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.AT_MOST));
        page.layout(0, 0, 1080, Math.max(1, page.getMeasuredHeight()));
        Bitmap bmp = Bitmap.createBitmap(1080, Math.max(1, page.getMeasuredHeight()),
                Bitmap.Config.ARGB_8888);
        page.draw(new Canvas(bmp));

        new File("../../shots").mkdirs();
        FileOutputStream out = new FileOutputStream("../../shots/di-settings.png");
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        org.junit.Assert.assertTrue(page.getMeasuredHeight() > 600);
    }
}
