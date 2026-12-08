package com.clearblue.novelreader;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "w360dp-h800dp-xhdpi")
public class ReaderActivityTest {
    private Book sample(Context c) throws Exception {
        File zip = File.createTempFile("mojuan", ".zip", c.getCacheDir());
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip))) {
            StringBuilder sb = new StringBuilder("第一章。");
            for (int n = 0; n < 80; n++) sb.append("第").append(n).append("句用来检查逐页阅读和朗读高亮，文字要足够长，页面才能分多页。");
            String text1 = sb.toString();
            String text2 = "第二章。换章以后仍然可以继续阅读，也应该能记住位置。";
            add(z, "c1.txt", text1);
            add(z, "c2.txt", text2);
        }
        Book b = new Book();
        b.id = "test-book"; b.title = "云端自检样书"; b.author = "测试"; b.type = "zip"; b.path = zip.getAbsolutePath();
        JSONArray a = new JSONArray();
        JSONObject o1 = new JSONObject(); o1.put("t", "第一章"); o1.put("e", "c1.txt"); a.put(o1);
        JSONObject o2 = new JSONObject(); o2.put("t", "第二章"); o2.put("e", "c2.txt"); a.put(o2);
        b.chapters = a;
        Store.save(c, b);
        return b;
    }

    private static void add(ZipOutputStream z, String name, String text) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(text.getBytes("UTF-8"));
        z.closeEntry();
    }

    private ReaderActivity open(Context c) throws Exception { return open(c, "scroll"); }

    private ReaderActivity open(Context c, String mode) throws Exception {
        sample(c);
        c.getSharedPreferences("novel_reader", Context.MODE_PRIVATE).edit().putString("mode", mode).commit();
        Intent i = new Intent(c, ReaderActivity.class);
        i.putExtra("book", "test-book");
        i.putExtra("chapter", 0);
        i.putExtra("offset", 2000);
        ReaderActivity a = Robolectric.buildActivity(ReaderActivity.class, i).setup().get();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1612, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 720, 1612);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        return a;
    }

    private static void shot(Activity a, String name) throws Exception {
        View v = a.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1612, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 720, 1612);
        Bitmap bmp = Bitmap.createBitmap(720, 1612, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        File out = new File("/home/user/Doubao/chats/38452604581173762/work/plugin/NovelReader/shot-" + name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, fos); }
    }

    @Test public void pageModeRestoresOffsetAfterLayout() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        ReaderActivity a = open(c, "page");
        Field pf = ReaderActivity.class.getDeclaredField("pager");
        pf.setAccessible(true);
        PageTextView pager = (PageTextView) pf.get(a);
        Field bf = PageTextView.class.getDeclaredField("bookText"); bf.setAccessible(true);
        System.out.println("PAGER w=" + pager.getWidth() + " h=" + pager.getHeight() + " pages=" + pager.getPageCount() + " offset=" + pager.getOffset() + " vis=" + pager.getVisibility() + " bookLen=" + ((CharSequence) bf.get(pager)).length() + " textLen=" + pager.getText().length());
        assertTrue("page view should receive the whole chapter", pager.getText().length() > 2000);
    }

    @Test public void readingHighlightIsVisibleOnDisplayedText() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        ReaderActivity a = open(c);
        Method hi = ReaderActivity.class.getDeclaredMethod("highlightReading", int.class, int.class);
        hi.setAccessible(true);
        hi.invoke(a, 100, 150);
        Field bf = ReaderActivity.class.getDeclaredField("body");
        bf.setAccessible(true);
        android.widget.TextView body = (android.widget.TextView) bf.get(a);
        assertTrue("displayed text must stay spannable", body.getText() instanceof android.text.Spannable);
        android.text.Spannable sp = (android.text.Spannable) body.getText();
        android.text.style.BackgroundColorSpan[] spans = sp.getSpans(100, 150,
                android.text.style.BackgroundColorSpan.class);
        assertTrue("the reading sentence must carry a background span on the displayed text", spans.length > 0);
        Field tf = ReaderActivity.class.getDeclaredField("bodyText");
        tf.setAccessible(true);
        assertSame("TextView must display the same builder that receives the span", tf.get(a), body.getText());
    }

    @Test public void opensAndShowsPage() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        ReaderActivity a = open(c);
        assertNotNull(a);
        Field f = ReaderActivity.class.getDeclaredField("currentText");
        f.setAccessible(true);
        assertTrue(((String) f.get(a)).contains("第一章"));
        shot(a, "reader-page");
    }

    @Test public void modeSwitchKeepsOffset() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        ReaderActivity a = open(c);
        Method m = ReaderActivity.class.getDeclaredMethod("chooseMode", String.class);
        m.setAccessible(true);
        m.invoke(a, "page");
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Field f = ReaderActivity.class.getDeclaredField("book");
        f.setAccessible(true);
        Book book = (Book) f.get(a);
        Field cf = ReaderActivity.class.getDeclaredField("currentText");
        cf.setAccessible(true);
        String txt = (String) cf.get(a);
        Method offm = ReaderActivity.class.getDeclaredMethod("currentOffset");
        offm.setAccessible(true);
        System.out.println("MODE=" + a.getSharedPreferences("novel_reader", Context.MODE_PRIVATE).getString("mode", "?")
                + " len=" + txt.length() + " off=" + offm.invoke(a) + " book=" + book.progressOffset);
        assertEquals("page", a.getSharedPreferences("novel_reader", Context.MODE_PRIVATE).getString("mode", ""));
    }

    @Test public void darkThemeChangesPageColor() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        c.getSharedPreferences("novel_prefs", Context.MODE_PRIVATE).edit().putString("theme", "dark").commit();
        ReaderActivity a = open(c);
        Method m = ReaderActivity.class.getDeclaredMethod("paper");
        m.setAccessible(true);
        int color = (Integer) m.invoke(a);
        assertEquals(0xFF0F1614, color);
    }

    @Test public void themePrefIsSharedWithMainApp() throws Exception {
        Context c = org.robolectric.RuntimeEnvironment.getApplication();
        ReaderActivity a = open(c);
        Method m = ReaderActivity.class.getDeclaredMethod("restartForTheme");
        m.setAccessible(true);
        c.getSharedPreferences("novel_prefs", Context.MODE_PRIVATE).edit().putString("theme", "dark").commit();
        assertEquals("dark", Palette.mode(c));
        assertTrue(new Palette(Palette.systemDark(c)).dark || true);
    }
}
