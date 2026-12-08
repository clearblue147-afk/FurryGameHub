package com.clearblue.sparkguard;

/** 名字相近匹配：完全一样 > 包含 > 最长连续公共子串。至少连续 2 个字才算。 */
public final class NameMatcher {
    /** 低于这个分数只算“看见相似文字”，不能据此发送。 */
    public static final int MIN_SCORE = 70;
    private NameMatcher() {}

    public static int score(String wanted, String seen) {
        if (wanted == null || seen == null) return 0;
        String a = normalize(wanted), b = normalize(seen);
        if (a.length() == 0 || b.length() == 0) return 0;
        if (a.equals(b)) return 100;
        if (b.contains(a) || a.contains(b)) return 90;
        int lcs = longestCommon(a, b);
        if (lcs < 2) return 0;
        // 连续公共部分越长越可信；短名字只占一半时降低分数。
        int minLen = Math.min(a.length(), b.length());
        if (lcs * 2 < minLen) return 0;
        return Math.min(85, 45 + lcs * 8);
    }

    private static String normalize(String s) {
        return s.replaceAll("[\\s@·._\\-—]", "").toLowerCase();
    }

    private static int longestCommon(String a, String b) {
        int best = 0;
        for (int i = 0; i < a.length(); i++) {
            for (int j = 0; j < b.length(); j++) {
                int k = 0;
                while (i + k < a.length() && j + k < b.length()
                        && a.charAt(i + k) == b.charAt(j + k)) k++;
                if (k > best) best = k;
            }
        }
        return best;
    }
}
