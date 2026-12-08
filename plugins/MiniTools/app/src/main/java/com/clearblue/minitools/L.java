package com.clearblue.minitools;

import android.content.Context;

/** 三语小工具：所有界面文案都从这里取，避免中英混排。 */
public final class L {
    private L() {}

    public static int lang(Context c) {
        return LocaleHelper.langIndex(c);
    }

    public static String t(Context c, String zh, String tw, String en) {
        int i = lang(c);
        return i == 2 ? en : i == 1 ? tw : zh;
    }
}
