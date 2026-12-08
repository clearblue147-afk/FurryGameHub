package com.clearblue.zihai;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

/** 繁简字形对照：搜索时把两边都压成简体，简体输入也能搜到繁体正文。 */
public final class Variants {
    private static final Map<Character, Character> T2S = new HashMap<>();
    private static boolean loaded;

    private Variants() {}

    public static synchronized void init(Context c) {
        if (loaded || c == null) return;
        loaded = true;
        AssetManager am = c.getAssets();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(am.open("variants.tsv"), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() < 3 || line.charAt(1) != '\t') continue;
                T2S.put(line.charAt(0), line.charAt(2));
            }
        } catch (Throwable ignored) {
        }
    }

    public static String simplify(String s) {
        if (s == null || s.length() == 0 || T2S.isEmpty()) return s == null ? "" : s;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            Character v = T2S.get(s.charAt(i));
            b.append(v == null ? s.charAt(i) : v.charValue());
        }
        return b.toString();
    }
}
