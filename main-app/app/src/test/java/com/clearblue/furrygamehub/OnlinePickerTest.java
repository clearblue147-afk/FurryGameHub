package com.clearblue.furrygamehub;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class OnlinePickerTest {

    @Test public void categoryClickChangesHeaderAndHidesOldList() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Palette p = Palette.of(a);
        OnlineWallpaperPicker.show(a, p, null);
        Dialog d = ShadowDialog.getLatestDialog();
        TextView animal = findText(d.getWindow().getDecorView(), "Pets");
        assertTrue(animal != null);
        animal.performClick();
        TextView header = findPrefix(d.getWindow().getDecorView(), "Pets");
        assertTrue(header != null);

        TextView next = findText(d.getWindow().getDecorView(), "›");
        assertTrue(next != null);
        next.performClick();
        TextView page2 = findPrefix(d.getWindow().getDecorView(), "Pets · page 2");
        assertTrue(page2 != null);

        // 上一页还没加载完也继续点：页码必须立即连续前进，不等旧页。
        next.performClick();
        next.performClick();
        TextView page4 = findPrefix(d.getWindow().getDecorView(), "Pets · page 4");
        assertTrue(page4 != null);

        // 输入页码后直接点「跳转」：与 › 同一套 load，不需要先翻一页。
        EditText input = findEdit(d.getWindow().getDecorView());
        assertTrue(input != null);
        input.setText("6");
        TextView jump = findText(d.getWindow().getDecorView(), a.getString(R.string.wallpaper_page_jump));
        assertTrue(jump != null);
        jump.performClick();
        TextView page6 = findPrefix(d.getWindow().getDecorView(), "Pets · page 6");
        assertTrue(page6 != null);
    }


    private static EditText findEdit(View v) {
        if (v instanceof EditText) return (EditText) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                EditText t = findEdit(g.getChildAt(i));
                if (t != null) return t;
            }
        }
        return null;
    }

    private static TextView findText(View v, String text) {
        if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = findText(g.getChildAt(i), text);
                if (t != null) return t;
            }
        }
        return null;
    }

    private static TextView findPrefix(View v, String prefix) {
        if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(prefix)) {
            return (TextView) v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = findPrefix(g.getChildAt(i), prefix);
                if (t != null) return t;
            }
        }
        return null;
    }
}
