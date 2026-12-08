package com.clearblue.translator;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 语序适配：只处理“很短的一句英文陈述”，把 SVO 拆成目标语言需要的主宾动/主谓宾顺序。
 * 长句、复合句不硬拆，拆坏了比不拆更糟；这类句子交给翻译引擎自己排。
 */
public final class Order {
    private static final Set<String> VERBS = new HashSet<>(Arrays.asList(
            "eat", "eats", "like", "likes", "love", "loves", "have", "has", "make", "makes",
            "see", "sees", "want", "wants", "need", "needs", "buy", "buys", "read", "reads",
            "write", "writes", "play", "plays", "watch", "watches", "take", "takes",
            "give", "gives", "get", "gets", "use", "uses", "find", "finds", "know", "knows",
            "think", "thinks", "say", "says", "speak", "speaks", "learn", "learns",
            "teach", "teaches", "help", "helps", "open", "opens", "close", "closes",
            "fix", "fixes", "build", "builds", "drink", "drinks", "run", "runs",
            "walk", "walks", "drive", "drives", "fly", "flies", "carry", "carries"));

    public static String prepare(String text, String sourceCode, String targetCode) {
        if (text == null) return "";
        String order = Langs.orderOf(targetCode);
        if (!"SOV".equals(order) && !"VSO".equals(order)) return text;
        String src = sourceCode == null ? "" : sourceCode.toLowerCase(Locale.ROOT);
        if (!src.startsWith("en")) return text;
        String t = text.trim();
        if (t.length() == 0 || t.length() > 60) return text;
        if (t.indexOf('.') >= 0 || t.indexOf('!') >= 0 || t.indexOf('?') >= 0
                || t.indexOf(',') >= 0) return text;
        String[] w = t.split(" ");
        if (w.length < 3 || w.length > 9) return text;
        int vi = -1;
        for (int i = 1; i < w.length; i++) {
            if (VERBS.contains(w[i].toLowerCase(Locale.ROOT))) { vi = i; break; }
        }
        if (vi < 1) return text;
        String subj = join(w, 0, vi);
        String verb = w[vi];
        String obj = join(w, vi + 1, w.length);
        if (obj.length() == 0) return text;
        if ("SOV".equals(order)) return subj + " " + obj + " " + verb;
        return verb + " " + subj + " " + obj;
    }

    private static String join(String[] w, int a, int b) {
        StringBuilder sb = new StringBuilder();
        for (int i = a; i < b; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(w[i]);
        }
        return sb.toString();
    }
}
