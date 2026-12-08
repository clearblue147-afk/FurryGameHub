package com.clearblue.fakecall;

import android.content.Context;
import android.text.TextUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

/**
 * 官方机构号码名称索引。
 * 数据来自用户提供的《全国机构电话号码总表（简约版）》。
 *
 * 只用于判断“这个号码是不是官方机构号码”，并在名称留空时给出官方名称。
 * 插件不存放、也不伪造任何官方图标；图标是否显示，仍由系统电话的号码识别库决定。
 * 普通个人号码不在此表，名称留空时系统只会显示号码。
 */
public final class OfficialCaller {

    private static final Map<String, String> NAMES = new HashMap<String, String>();
    private static boolean loaded = false;
    private static int count = 0;

    private OfficialCaller() {}

    public static String name(Context c, String rawNumber) {
        load(c);
        String key = normalize(rawNumber);
        if (!key.isEmpty()) {
            String n = NAMES.get(key);
            if (!TextUtils.isEmpty(n)) return n;
        }
        return "";
    }

    public static int count(Context c) {
        load(c);
        return count;
    }

    public static String normalize(String raw) {
        if (raw == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(ch);
        }
        String s = b.toString();
        if (s.startsWith("0086")) s = s.substring(4);
        else if (s.startsWith("86") && s.length() > 11) s = s.substring(2);
        if (s.startsWith("0") && s.length() > 5) {
            // 固话号码同时登记带区号和不带区号两种写法，便于系统回传的号码匹配。
            s = s;
        }
        return s;
    }

    private static synchronized void load(Context c) {
        if (loaded) return;
        loaded = true;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(
                    c.getAssets().open("official_numbers.txt"), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String num = normalize(line.substring(0, tab));
                String nm = line.substring(tab + 1).trim();
                if (num.isEmpty() || nm.isEmpty()) continue;
                if (!NAMES.containsKey(num)) {
                    NAMES.put(num, nm);
                    count++;
                }
                // 固话加 0 区号时，额外登记去掉首位 0 的写法。
                if (num.startsWith("0") && num.length() > 5 && !NAMES.containsKey(num.substring(1))) {
                    NAMES.put(num.substring(1), nm);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) {}
        }
    }
}
