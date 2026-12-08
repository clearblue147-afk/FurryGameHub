package com.clearblue.filemanager;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class TrilingualTest {
    @Test public void translatesSimplifiedToEnglishAndTraditional() {
        Context c = RuntimeEnvironment.getApplication();
        LocaleHelper.setLanguage(c, "en");
        assertEquals("File Manager", Tr.s(c, "文件管理"));
        LocaleHelper.setLanguage(c, "zh-TW");
        assertEquals("檔案管理", Tr.s(c, "文件管理"));
        LocaleHelper.setLanguage(c, "zh-CN");
        assertEquals("文件管理", Tr.s(c, "文件管理"));
    }
}
