package com.clearblue.novelreader;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
public class SpeechSplitTest {
    @Test public void splitsEverySentenceAndKeepsOffsets() throws Exception {
        ReaderActivity a = Robolectric.buildActivity(ReaderActivity.class).get();
        Method m = ReaderActivity.class.getDeclaredMethod("splitSpeech", String.class);
        m.setAccessible(true);
        String text = "第一句话。第二句话！第三句话？\n第四段没有句号";
        @SuppressWarnings("unchecked")
        List<Object> chunks = (List<Object>) m.invoke(a, text);
        assertEquals(4, chunks.size());
        for (Object c : chunks) {
            java.lang.reflect.Field f1 = c.getClass().getDeclaredField("start");
            java.lang.reflect.Field f2 = c.getClass().getDeclaredField("end");
            f1.setAccessible(true); f2.setAccessible(true);
            int s = (Integer) f1.get(c), e = (Integer) f2.get(c);
            assertTrue("start<end", s < e);
            assertTrue("within text", e <= text.length());
            String piece = text.substring(s, e);
            assertFalse("no giant block", piece.length() > 1300);
        }
    }
}
