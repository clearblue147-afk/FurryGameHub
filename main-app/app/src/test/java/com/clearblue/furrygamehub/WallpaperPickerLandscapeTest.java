package com.clearblue.furrygamehub;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w960dp-h540dp-land")
public class WallpaperPickerLandscapeTest {

    @Test public void landscapeGridCanScrollWithDownloadedWallpapers() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();

        // 造 20 张本机“已下载”壁纸，让网格超过一屏；不是虚拟图源，只是测试文件。
        for (int i = 0; i < 20; i++) {
            Bitmap bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
            bmp.eraseColor(0xFF336699);
            WallpaperStore.saveOnline(a, "land-test-" + i, "Test", "local", bmp);
        }

        WallpaperPicker.show(a, Palette.of(a), new Runnable() {
            @Override public void run() { }
        });
        Dialog d = ShadowDialog.getLatestDialog();
        View root = d.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);

        ScrollView sv = findScroll(root);
        assertTrue(sv != null);
        assertTrue("网格内容必须超过可视高度", sv.getChildAt(0).getMeasuredHeight() > sv.getHeight());
        assertTrue("横屏必须还能继续往下滑", sv.canScrollVertically(1));

        // 清掉测试文件，避免影响其它用例。
        File dir = WallpaperStore.onlineDir(a);
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView s = findScroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }
}
