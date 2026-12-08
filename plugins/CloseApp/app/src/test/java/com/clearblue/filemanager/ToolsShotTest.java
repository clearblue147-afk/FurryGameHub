package com.clearblue.filemanager;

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

/** 把工具页真实绘制成 PNG，用来核对排版有没有塌。 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-port-xxhdpi")
public class ToolsShotTest {

    private void shot(Activity a, String name) throws Exception {
        View page = a.getWindow().getDecorView();
        page.measure(View.MeasureSpec.makeMeasureSpec(
                android.view.View.MeasureSpec.getSize(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)),
                View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, 1080, 2160);
        Bitmap bmp = Bitmap.createBitmap(1080, 2160, Bitmap.Config.ARGB_8888);
        page.draw(new Canvas(bmp));
        File dir = new File("../../shots");
        dir.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    @Test
    public void toolsPageRenders() throws Exception {
        ToolsActivity a = Robolectric.buildActivity(ToolsActivity.class).create().start().resume().get();
        shot(a, "fm-tools.png");
        AnalyzerActivity b = Robolectric.buildActivity(AnalyzerActivity.class).create().start().resume().get();
        Thread.sleep(1200);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        b.runOnUiThread(new Runnable() {
            @Override
            public void run() {
            }
        });
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        shot(b, "fm-analyzer.png");
        AppsActivity c = Robolectric.buildActivity(AppsActivity.class).create().start().resume().get();
        shot(c, "fm-apps.png");
    }
}
