package com.clearblue.furrygamehub;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class BatchSheetTest {
    @Test public void batchSheetScrollsInMintAndGlass() {
        for (String style : new String[]{GlassStyle.MINT, GlassStyle.GLASS}) {
            Context c = RuntimeEnvironment.getApplication();
            LocaleHelper.setStyle(c, style);
            MaintenanceActivity a = Robolectric.buildActivity(MaintenanceActivity.class).setup().get();
            Maintenance.batch(a, Palette.of(a));
            Dialog d = Sheet.lastShown();
            assertNotNull(style + " dialog", d);
            ScrollView sv = findScroll(d.getWindow().getDecorView());
            assertNotNull(style + " scroll view", sv);
            View content = sv.getChildAt(0);
            assertNotNull(content);
            content.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            sv.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
            sv.layout(0, 0, 720, 1000);
            assertTrue(style + " should scroll", content.getMeasuredHeight() > sv.getHeight());
            d.dismiss();
            a.finish();
        }
    }

    private ScrollView findScroll(View v) {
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
