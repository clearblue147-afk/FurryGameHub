package com.clearblue.furrygamehub;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "zh-rCN-w360dp-h760dp-xxhdpi")
public class GlassShotTool {

    private MainActivity boot() { return boot("light"); }

    private MainActivity boot(String theme) {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE).edit()
                .putString("ui_style", "glass").putString("glass_wallpaper", "w6")
                .putString("theme", theme).apply();
        app.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).edit()
                .putBoolean("terms_ok", true).putString("terms_version", TermsGate.TERMS_VERSION).apply();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        a.glassCaptureNow();
        return a;
    }

    @Test public void home() throws Exception {
        MainActivity a = boot();
        shot(a.getWindow().getDecorView(), "glass_home.png");
    }

    @Test public void startupNoticeBlur() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).edit()
                .remove("notice_version").apply();
        MainActivity a = boot();
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        org.junit.Assert.assertTrue("启动公告应仍然显示", Sheet.hasVisible(a));
        shot(a.getWindow().getDecorView(), "glass_update_notice.png");
        Dialog d = Sheet.lastShown();
        org.junit.Assert.assertNotNull(d);
        d.dismiss();
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        org.junit.Assert.assertFalse("公告关闭后不应再有弹窗", Sheet.hasVisible(a));
    }

    @Test public void settings() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_SETTINGS);
        ShadowLooper.idleMainLooper(1000, TimeUnit.MILLISECONDS);
        dump(a.getWindow().getDecorView(), 0);
        shot(a.getWindow().getDecorView(), "glass_settings.png");
    }

    @Test public void transition() throws Exception {
        MainActivity a = boot();
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("setTab", int.class);
        m.setAccessible(true);
        m.invoke(a, Pages.TAB_APPS);
        ShadowLooper.idleMainLooper(110, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_transition.png");
        ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
    }

    @Test
    @Config(sdk = 33, qualifiers = "zh-rCN-w760dp-h360dp-land-xxhdpi")
    public void landscapeSafeArea() throws Exception {
        MainActivity a = boot();
        a.applySystemBarInsets(0, 0, 0, 72);
        ShadowLooper.idleMainLooper(1000, TimeUnit.MILLISECONDS);
        show(a, Pages.TAB_APPS);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_apps_land_inset.png");
        show(a, Pages.TAB_SETTINGS);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_settings_land_inset.png");
    }

    @Test public void appsFilterSheet() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_APPS);
        ShadowLooper.idleMainLooper(800, TimeUnit.MILLISECONDS);
        java.lang.reflect.Field pf = MainActivity.class.getDeclaredField("content");
        pf.setAccessible(true);
        View content = (View) pf.get(a);
        PageApps apps = find(content, PageApps.class);
        java.lang.reflect.Method open = PageApps.class.getDeclaredMethod("openSheet");
        open.setAccessible(true);
        open.invoke(apps);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_apps_filter.png");
        java.lang.reflect.Method close = PageApps.class.getDeclaredMethod("closeSheet");
        close.setAccessible(true);
        close.invoke(apps);
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_apps_filter_closed.png");
    }

    @Test public void apps() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_APPS);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_apps.png");
    }

    @Test public void furry() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_FURRY);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_furry.png");
    }

    @Test public void plugins() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_PLUGINS);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_plugins.png");
    }

    @Test public void about() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_ABOUT);
        ShadowLooper.idleMainLooper(1000, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_about.png");
    }

    @Test public void wallpaperPicker() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_SETTINGS);
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        WallpaperPicker.show(a, Palette.of(a), new Runnable() {
            @Override public void run() {}
        });
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        Dialog d = Sheet.lastShown();
        shot(d.getWindow().getDecorView(), "glass_wallpaper_picker.png");
    }

    @Test
    @Config(sdk = 33, qualifiers = "zh-rCN-w760dp-h360dp-land-xxhdpi")
    public void wallpaperPickerLandscape() throws Exception {
        MainActivity a = boot();
        show(a, Pages.TAB_SETTINGS);
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        WallpaperPicker.show(a, Palette.of(a), new Runnable() {
            @Override public void run() {}
        });
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        shot(Sheet.lastShown().getWindow().getDecorView(), "glass_wallpaper_picker_land.png");
    }


    @Test public void darkHome() throws Exception {
        MainActivity a = boot("dark");
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_home_dark.png");
    }

    @Test public void touchFeedback() throws Exception {
        MainActivity a = boot();
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        View card = findTouchCard(a.getWindow().getDecorView());
        if (card == null) throw new IllegalStateException("no glass touch card");
        int[] loc = new int[2];
        card.getLocationOnScreen(loc);
        float x = loc[0] + card.getWidth() * 0.72f;
        float y = loc[1] + card.getHeight() * 0.55f;
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        card.dispatchTouchEvent(down);
        down.recycle();
        ShadowLooper.idleMainLooper(190, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_touch_home.png");
        MotionEvent up = MotionEvent.obtain(now, now + 220, MotionEvent.ACTION_UP, x, y, 0);
        card.dispatchTouchEvent(up);
        up.recycle();
    }

    @Test public void touchDragAndRelease() throws Exception {
        MainActivity a = boot();
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        View card = findTouchCard(a.getWindow().getDecorView());
        if (card == null) throw new IllegalStateException("no glass touch card");
        int[] loc = new int[2];
        card.getLocationOnScreen(loc);
        float x0 = loc[0] + card.getWidth() * 0.2f;
        float y0 = loc[1] + card.getHeight() * 0.4f;
        float x1 = loc[0] + card.getWidth() * 0.78f;
        float y1 = loc[1] + card.getHeight() * 0.62f;
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x0, y0, 0);
        card.dispatchTouchEvent(down);
        down.recycle();
        ShadowLooper.idleMainLooper(160, TimeUnit.MILLISECONDS);
        MotionEvent move = MotionEvent.obtain(now, now + 160, MotionEvent.ACTION_MOVE, x1, y1, 0);
        card.dispatchTouchEvent(move);
        move.recycle();
        ShadowLooper.idleMainLooper(80, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_touch_drag.png");
        MotionEvent up = MotionEvent.obtain(now, now + 260, MotionEvent.ACTION_UP, x1, y1, 0);
        card.dispatchTouchEvent(up);
        up.recycle();
        ShadowLooper.idleMainLooper(520, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_touch_release.png");
    }

    private <T extends View> T find(View v, Class<T> cls) {
        if (cls.isInstance(v)) return cls.cast(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                T r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }

    private View findTouchCard(View v) {
        if (v.getTag(R.id.tag_glass_touch) != null && v.getWidth() > 400 && v.getHeight() > 120) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findTouchCard(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void dump(View v, int depth) {
        String pad = new String(new char[depth]).replace("\0", " ");
        String txt = v instanceof android.widget.TextView
                ? ((android.widget.TextView) v).getText().toString().replace("\n", " ") : "";
        System.out.println("VIEW " + pad + v.getClass().getSimpleName()
                + " " + v.getWidth() + "x" + v.getHeight()
                + " vis=" + v.getVisibility() + " a=" + v.getAlpha() + " " + txt);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dump(g.getChildAt(i), depth + 1);
        }
    }

    @Test public void navDrag() throws Exception {
        MainActivity a = boot();
        java.lang.reflect.Field nf = MainActivity.class.getDeclaredField("navItems");
        nf.setAccessible(true);
        View[] items = (View[]) nf.get(a);
        View item = items[0];
        int[] loc = new int[2];
        item.getLocationOnScreen(loc);
        float x0 = loc[0] + item.getWidth() / 2f;
        float y0 = loc[1] + item.getHeight() / 2f;
        long t = android.os.SystemClock.uptimeMillis();
        item.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x0, y0, 0));
        ShadowLooper.idleMainLooper(380, TimeUnit.MILLISECONDS);
        View last = items[4];
        int[] l2 = new int[2];
        last.getLocationOnScreen(l2);
        float x1 = l2[0] + last.getWidth() / 2f;
        item.dispatchTouchEvent(MotionEvent.obtain(t, t + 420, MotionEvent.ACTION_MOVE, x1, y0, 0));
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        shot(a.getWindow().getDecorView(), "glass_nav_drag.png");
        item.dispatchTouchEvent(MotionEvent.obtain(t, t + 520, MotionEvent.ACTION_CANCEL, x1, y0, 0));
    }

    @Test
    @Config(sdk = 33, qualifiers = "zh-rCN-w760dp-h360dp-land-xxhdpi")
    public void landscapeRailDrag() throws Exception {
        MainActivity a = boot();
        a.applySystemBarInsets(0, 0, 0, 72);
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        java.lang.reflect.Field nf = MainActivity.class.getDeclaredField("navItems");
        nf.setAccessible(true);
        View[] items = (View[]) nf.get(a);
        java.lang.reflect.Field gf = MainActivity.class.getDeclaredField("navGlow");
        gf.setAccessible(true);
        View glow = (View) gf.get(a);
        java.lang.reflect.Method begin = MainActivity.class.getDeclaredMethod("beginNavDrag", View.class, int.class);
        begin.setAccessible(true);
        begin.invoke(a, items[0], 0);
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        org.junit.Assert.assertEquals("侧栏胶囊应与导航项同宽", items[0].getWidth() - Ui.dp(a, 6), glow.getWidth());
        View last = items[5];
        int[] loc = new int[2];
        last.getLocationOnScreen(loc);
        java.lang.reflect.Method move = MainActivity.class.getDeclaredMethod("moveNavDrag", float.class, float.class);
        move.setAccessible(true);
        move.invoke(a, loc[0] + last.getWidth() / 2f, loc[1] + last.getHeight() / 2f);
        ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS);
        java.lang.reflect.Field tf = MainActivity.class.getDeclaredField("navDragTarget");
        tf.setAccessible(true);
        org.junit.Assert.assertEquals("纵向拖到最下方应映射到第 6 项", 5, tf.getInt(a));
        shot(a.getWindow().getDecorView(), "glass_rail_drag.png");
    }

    @Test public void rapidSwitchLeavesOnePage() throws Exception {
        MainActivity a = boot();
        java.lang.reflect.Method setTab = MainActivity.class.getDeclaredMethod("setTab", int.class);
        setTab.setAccessible(true);
        setTab.invoke(a, Pages.TAB_APPS);
        ShadowLooper.idleMainLooper(70, TimeUnit.MILLISECONDS);
        setTab.invoke(a, Pages.TAB_FURRY);
        ShadowLooper.idleMainLooper(70, TimeUnit.MILLISECONDS);
        setTab.invoke(a, Pages.TAB_SETTINGS);
        ShadowLooper.idleMainLooper(1200, TimeUnit.MILLISECONDS);
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("content");
        f.setAccessible(true);
        android.widget.FrameLayout content = (android.widget.FrameLayout) f.get(a);
        org.junit.Assert.assertEquals("快速切页后 content 只应剩一张页面", 1, content.getChildCount());
        java.lang.reflect.Field cur = MainActivity.class.getDeclaredField("current");
        cur.setAccessible(true);
        org.junit.Assert.assertEquals(Pages.TAB_SETTINGS, cur.getInt(a));
    }

    private void show(MainActivity a, int tab) throws Exception {
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("current");
        f.setAccessible(true);
        f.setInt(a, tab);
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("renderPage");
        m.setAccessible(true);
        m.invoke(a);
        a.glassCaptureNow();
        java.lang.reflect.Method n = MainActivity.class.getDeclaredMethod("updateNavSelection", boolean.class);
        n.setAccessible(true);
        n.invoke(a, false);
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
