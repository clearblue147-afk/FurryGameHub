package com.clearblue.furrygamehub.data;

import android.content.Context;

import com.clearblue.furrygamehub.L10n;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 时间显示统一入口：一律带年月日。
 *
 * 以前有四处只写 "HH:mm" 或 "MM-dd HH:mm"，跨天以后完全分不清先后：
 * 昨天 01:00 和今天 00:00 摆在一起，看起来像前者更晚，用户会据此删掉错的那份。
 * 真正的先后比较一直走 long 时间戳（epoch），问题只在显示，但显示错了同样会让人做错判断。
 */
public final class When {

    private When() {}

    private static final SimpleDateFormat FULL =
            new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);

    private static final SimpleDateFormat SEC =
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

    /** 2026-12-28 00:05：日常展示都用这个，年月日时分齐全。 */
    public static String stamp(long at) {
        if (at <= 0L) return "";
        synchronized (FULL) {
            return FULL.format(new Date(at));
        }
    }

    public static String stampSec(long at) {
        if (at <= 0L) return "";
        synchronized (SEC) {
            return SEC.format(new Date(at));
        }
    }

    /**
     * 相对时间 + 绝对时间：一天内说"3 小时前"，超过一天把年月日一起写出来，
     * 免得"昨天 01:00"和"今天 00:00"只靠相对量去猜。
     */
    public static String ago(Context c, long at) {
        if (at <= 0L) return "";
        long gap = System.currentTimeMillis() - at;
        if (gap < 0) gap = 0;
        String rel;
        if (gap < 60 * 1000L) {
            rel = L10n.tr(c, "刚刚", "剛剛", "just now");
        } else if (gap < 3600 * 1000L) {
            rel = L10n.tr(c, (gap / 60000) + " 分钟前", (gap / 60000) + " 分鐘前", (gap / 60000) + " min ago");
        } else if (gap < 24 * 3600 * 1000L) {
            rel = L10n.tr(c, (gap / 3600000) + " 小时前", (gap / 3600000) + " 小時前", (gap / 3600000) + " h ago");
        } else {
            rel = L10n.tr(c, (gap / 86400000L) + " 天前", (gap / 86400000L) + " 天前", (gap / 86400000L) + " d ago");
        }
        return rel + " · " + stamp(at);
    }
}
