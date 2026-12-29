package com.clearblue.furrygamehub;

import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;

/** 页面里无法用资源文件覆盖的短文案，按当前语言返回。 */
public final class L10n {
    private L10n() {}

    public static String tr(Context c, String zh, String tw, String en) {
        int lang = LocaleHelper.langIndex(c);
        return lang == 2 ? en : lang == 1 ? tw : zh;
    }

    public static String newBadge(Context c) {
        return tr(c, "新", "新", "NEW");
    }

    /** AI 站点 fields 的中文键名，按语言显示。 */
    public static String fieldLabel(Context c, String key) {
        if ("官网".equals(key)) return tr(c, "官网", "官網", "Official site");
        if ("网页在线聊".equals(key)) return tr(c, "网页在线聊", "網頁線上聊", "Web chat");
        if ("官方下载页".equals(key)) return tr(c, "官方下载页", "官方下載頁", "Official download");
        if ("GitHub".equalsIgnoreCase(key)) return "GitHub";
        return key;
    }
}
