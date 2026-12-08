package com.clearblue.furrywall;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

import java.util.Locale;

/** 简体 / 繁体 / 英文；默认跟随系统，设置里可固定。 */
public final class LocaleHelper {
    public static final String SYSTEM = "system";
    public static final String ZH = "zh";
    public static final String TW = "tw";
    public static final String EN = "en";

    private LocaleHelper() {}

    public static String lang(Context c) {
        return FwPrefs.str(c, FwPrefs.KEY_LANG, SYSTEM);
    }

    public static int index(Context c) {
        String v = lang(c);
        if (TW.equals(v)) return 1;
        if (EN.equals(v)) return 2;
        if (ZH.equals(v)) return 0;
        String sys = Locale.getDefault().getLanguage();
        if ("zh".equals(sys)) {
            String country = Locale.getDefault().getCountry();
            return ("TW".equals(country) || "HK".equals(country) || "MO".equals(country)) ? 1 : 0;
        }
        return "zh".equals(sys) ? 0 : 2;
    }

    public static Context wrap(Context c) {
        String v = lang(c);
        if (SYSTEM.equals(v)) return c;
        Locale locale = new Locale("tw".equals(v) ? "zh" : v, "tw".equals(v) ? "TW" : "");
        Locale.setDefault(locale);
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(locale);
        cfg.setLayoutDirection(locale);
        return Build.VERSION.SDK_INT >= 17 ? c.createConfigurationContext(cfg) : c;
    }

    public static String pick(Context c, String zh, String tw, String en) {
        int i = index(c);
        return i == 2 ? en : i == 1 ? tw : zh;
    }
}
