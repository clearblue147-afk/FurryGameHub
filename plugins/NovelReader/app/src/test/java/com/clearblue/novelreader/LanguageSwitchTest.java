package com.clearblue.novelreader;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "w360dp-h800dp-xhdpi")
public class LanguageSwitchTest {
    @Test public void cycleLanguageReallyChangesPref() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        LocaleHelper.setLanguage(c, "zh-CN");
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Method m = MainActivity.class.getDeclaredMethod("cycleLanguage");
        m.setAccessible(true);
        m.invoke(a);
        assertEquals("zh-TW", LocaleHelper.language(c));
        assertFalse(a.getIntent().hasExtra("fgh_lang"));
    }

    @Test public void inheritedLanguageIsAppliedAndNotLeftToOverrideUserChoice() {
        Context c = RuntimeEnvironment.getApplication();
        LocaleHelper.setLanguage(c, "zh-CN");
        Intent i = new Intent(c, MainActivity.class).putExtra("fgh_lang", "en");
        assertTrue(LocaleHelper.applyIntent(c, i));
        assertEquals("en", LocaleHelper.language(c));
        assertFalse(i.hasExtra("fgh_lang"));
        assertFalse("second apply must not loop", LocaleHelper.applyIntent(c, i));
    }
}
