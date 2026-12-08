package com.clearblue.fakecall;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** 系统来电与插件界面共用的一份临时会话配置；不写盘。 */
public final class CallSession {
    public static String number = "未知号码";
    public static String name = "";
    public static String script = "";
    public static boolean ring = true, vibrate = true, voice = true, logToSystem = true, writeContacts = true;

    private CallSession() {}

    public static void set(String n, String nm, String s, boolean r, boolean v, boolean vo,
                           boolean log, boolean contacts) {
        number = safe(n, "未知号码");
        name = nm == null ? "" : nm.trim();
        script = s == null ? "" : s; ring = r; vibrate = v; voice = vo;
        logToSystem = log; writeContacts = contacts;
    }

    /** 用户填写的名称优先；否则用官方机构表；都不是就留空，让系统只显示号码。 */
    public static String displayName(Context c) {
        if (name != null && name.length() > 0) return name;
        String official = OfficialCaller.name(c, number);
        return official == null ? "" : official;
    }

    private static String safe(String s, String d) { return s == null || s.length() == 0 ? d : s; }

    public static List<String> lines() {
        List<String> out = new ArrayList<String>();
        for (String s : script.split("[\\n。！？!?]")) {
            String t = s.trim();
            if (t.length() > 0) out.add(t);
        }
        if (out.isEmpty()) {
            out.add("喂，你好，我这边信号不太好。");
            out.add("你现在方便说话吗？");
            out.add("好，那就这样，我先挂了。");
        }
        return out;
    }
}
