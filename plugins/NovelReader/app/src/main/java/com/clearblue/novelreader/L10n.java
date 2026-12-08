package com.clearblue.novelreader;

import android.content.Context;

/** 插件内的三语表：不依赖系统资源，切换后立即生效。 */
public final class L10n {
    private L10n() {}

    public static String t(Context c, String zh, String tw, String en) {
        String lang = LocaleHelper.language(c);
        if (lang == null || lang.length() == 0) lang = LocaleHelper.systemLanguage(c);
        if (LocaleHelper.EN.equals(lang)) return en;
        if (LocaleHelper.ZH_TW.equals(lang)) return tw;
        return zh;
    }
}
