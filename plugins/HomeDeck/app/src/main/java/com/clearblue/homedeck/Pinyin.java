package com.clearblue.homedeck;

import android.icu.text.Transliterator;

import java.util.Locale;

/** 应用名首字母：中文用 ICU Han-Latin 转拼音，拉丁字母直接取首字母。 */
final class Pinyin {

    private static Transliterator TR;

    private Pinyin() { }

    static String key(String label) {
        String t = label == null ? "" : label.trim();
        if (t.isEmpty()) return "";
        char first = t.charAt(0);
        if ((first >= 'a' && first <= 'z') || (first >= 'A' && first <= 'Z')) {
            return String.valueOf(Character.toLowerCase(first));
        }
        try {
            if (TR == null) TR = Transliterator.getInstance("Han-Latin");
            String latin = TR.transliterate(t).toLowerCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < latin.length(); i++) {
                char c = latin.charAt(i);
                if (c >= 'a' && c <= 'z') sb.append(c);
            }
            if (sb.length() > 0) return sb.toString();
        } catch (Throwable ignored) {
        }
        return t.toLowerCase(Locale.ROOT);
    }

    static int rank(String label) {
        String key = key(label);
        if (key.isEmpty()) return 27;
        char c = key.charAt(0);
        if (c >= 'a' && c <= 'z') c = (char) (c - 'a' + 'A');
        if (c >= 'A' && c <= 'Z') return c - 'A' + 1;
        return 27;
    }

    static String section(String label) {
        int rank = rank(label);
        if (rank >= 1 && rank <= 26) return String.valueOf((char) ('A' + rank - 1));
        return "#";
    }
}
