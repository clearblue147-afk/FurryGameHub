package com.clearblue.fakecall;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 假来电记录只写本机；不申请通讯录、不写系统通话记录。 */
public final class CallLog {
    private CallLog() {}

    public static void add(Context c, String number, String name, int seconds, boolean missed) {
        String safe = (number + "|" + name + "|" + seconds + "|" + (missed ? "未接" : "已接"))
                .replace('\n', ' ').replace('\r', ' ');
        String time = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date());
        SharedPreferences sp = c.getSharedPreferences("fakecall", Context.MODE_PRIVATE);
        String old = sp.getString("log", "");
        String line = time + "|" + safe;
        String all = line + (old.length() > 0 ? "\n" + old : "");
        String[] rows = all.split("\n");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < rows.length && i < 12; i++) {
            if (i > 0) b.append('\n');
            b.append(rows[i]);
        }
        sp.edit().putString("log", b.toString()).apply();
    }

    public static String[] recent(Context c, int max) {
        String all = c.getSharedPreferences("fakecall", Context.MODE_PRIVATE).getString("log", "");
        if (all.length() == 0) return new String[0];
        String[] rows = all.split("\n");
        int n = Math.min(rows.length, max);
        String[] out = new String[n];
        System.arraycopy(rows, 0, out, 0, n);
        return out;
    }

    public static void clear(Context c) {
        c.getSharedPreferences("fakecall", Context.MODE_PRIVATE).edit().remove("log").apply();
    }
}
