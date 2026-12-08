package com.clearblue.furrygamehub;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class OnlineRenderTest {
    @Test public void firstPageRendersRows() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        OnlineWallpaperPicker.show(a, Palette.of(a), null);
        Dialog d = ShadowDialog.getLatestDialog();
        Thread.sleep(8000);
        ShadowLooper.shadowMainLooper().idle();
        LinearLayout list = findList(d.getWindow().getDecorView());
        assertTrue(list != null && list.getChildCount() > 0);
    }

    private static LinearLayout findList(View v) {
        if (v instanceof ScrollView && ((ViewGroup) v).getChildCount() > 0) {
            View child = ((ViewGroup) v).getChildAt(0);
            if (child instanceof LinearLayout) return (LinearLayout) child;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                LinearLayout t = findList(g.getChildAt(i));
                if (t != null) return t;
            }
        }
        return null;
    }
}
