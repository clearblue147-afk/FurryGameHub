package com.clearblue.furrygamehub;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class LegalShotTool {

    @Test
    public void legalList() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        Palette p = Palette.of(a);
        Legal.showList(a, p);
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        Dialog dlg = Sheet.lastShown();
        shot(dlg.getWindow().getDecorView(), "legal_1.png");
    }



    @Test
    public void legalDoc() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        Palette p = Palette.of(a);
        Legal.showList(a, p);
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        Dialog list = Sheet.lastShown();
        View row = findRowByText(list.getWindow().getDecorView(), "用户服务与使用协议");
        if (row != null) row.performClick();
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        Dialog doc = Sheet.lastShown();
        shot(doc.getWindow().getDecorView(), "legal_2.png");
    }

    private View findRowByText(View v, String text) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                View hit = findRowByText(c, text);
                if (hit != null) return hit;
            }
            return null;
        }
        if (v instanceof android.widget.TextView
                && text.contentEquals(((android.widget.TextView) v).getText())) {
            ViewParent up = v.getParent();
            return up instanceof View ? (View) up : null;
        }
        return null;
    }

    private void shot(View v, String name) throws Exception {
        if (v.getWidth() == 0) {
            v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1612, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        }
        Bitmap bmp = Bitmap.createBitmap(Math.max(1, v.getWidth()), Math.max(1, v.getHeight()),
                Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        File dir = new File("../mock");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT " + name + " " + v.getWidth() + "x" + v.getHeight());
    }
}
