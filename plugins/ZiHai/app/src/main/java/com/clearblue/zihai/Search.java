package com.clearblue.zihai;

import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** 连续优先、隔开其次；命中的字/字母用珊瑚色标出来。 */
public final class Search {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private Search() {}

    public static String norm(String s) {
        if (s == null) return "";
        String pre = Variants.simplify(s)
                .replace('ü', 'v').replace('ǖ', 'v').replace('ǘ', 'v')
                .replace('ǚ', 'v').replace('ǜ', 'v').replace('ɡ', 'g');
        String nfd = Normalizer.normalize(pre, Normalizer.Form.NFD);
        nfd = MARKS.matcher(nfd).replaceAll("");
        return WHITESPACE.matcher(nfd.toLowerCase(Locale.ROOT)).replaceAll("").trim();
    }

    /** 加载阶段用：归一化失败也不让整批数据报废。 */
    public static String safeNorm(String s) {
        try {
            return norm(s);
        } catch (Throwable t) {
            return s == null ? "" : s.toLowerCase(Locale.ROOT);
        }
    }

    public static int score(String query, String text) {
        return scoreNorm(norm(query), norm(text));
    }

    /** 已经归一化过的文本直接评分，避免搜索时反复做 NFD 和繁简转换。 */
    public static int scoreNorm(String q, String s) {
        if (q == null || s == null || q.length() == 0 || s.length() == 0) return 0;
        if (s.equals(q)) return 1000000;
        if (s.startsWith(q)) return 800000 - Math.min(9999, (s.length() - q.length()) * 80);
        int at = s.indexOf(q);
        if (at >= 0) return 600000 - Math.min(9999, at * 120 + (s.length() - q.length()) * 40);
        int best = 0;
        for (int start = 0; start < s.length(); start++) {
            if (s.charAt(start) != q.charAt(0)) continue;
            int si = start, qi = 0, gaps = 0;
            while (si < s.length() && qi < q.length()) {
                if (s.charAt(si) == q.charAt(qi)) qi++;
                else if (qi > 0) gaps++;
                si++;
            }
            if (qi == q.length()) {
                int span = si - start;
                int v = 300000 - Math.min(9999,
                        start * 150 + gaps * 120 + (span - q.length()) * 60
                                + (s.length() - q.length()) * 20);
                if (v > best) best = v;
            }
        }
        return best;
    }

    public static CharSequence highlight(CharSequence text, String query, int color, boolean bold) {
        if (text == null) return "";
        String raw = text.toString();
        String q = query == null ? "" : query.trim();
        if (q.length() == 0) return raw;
        String lower = raw.toLowerCase(Locale.ROOT), ql = q.toLowerCase(Locale.ROOT);
        SpannableString sp = new SpannableString(raw);
        int at = lower.indexOf(ql);
        if (at >= 0 && at + ql.length() <= raw.length()) {
            sp.setSpan(new ForegroundColorSpan(color), at, at + ql.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (bold) sp.setSpan(new StyleSpan(Typeface.BOLD), at, at + ql.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            return sp;
        }
        int si = 0;
        for (int qi = 0; qi < ql.length(); qi++) {
            char want = ql.charAt(qi); int found = -1;
            for (int k = si; k < lower.length(); k++) if (lower.charAt(k) == want) { found = k; break; }
            if (found < 0) {
                if (norm(raw).contains(norm(q))) sp.setSpan(new ForegroundColorSpan(color), 0, raw.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                return sp;
            }
            sp.setSpan(new ForegroundColorSpan(color), found, found + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (bold) sp.setSpan(new StyleSpan(Typeface.BOLD), found, found + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            si = found + 1;
        }
        return sp;
    }
}
