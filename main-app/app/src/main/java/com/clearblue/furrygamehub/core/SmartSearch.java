package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 统一搜索：先连续命中，再按“隔开但顺序对得上”命中。
 * 例如输入 go：goi（g-o 连续）排在 gio（g…o 中间隔一个 i）前面。
 * 中文同理：输入“汉字”，“汉字”优先，“汉…字”其次。
 */
public final class SmartSearch {
    private SmartSearch() {
    }

    /** 去音调、统一小写；ü 视作 v，ɡ 视作 g，兼容输入法与拼音数据。 */
    public static String norm(String s) {
        if (s == null) return "";
        String pre = s.replace('ü', 'v').replace('ǖ', 'v').replace('ǘ', 'v')
                .replace('ǚ', 'v').replace('ǜ', 'v').replace('ɡ', 'g');
        String n = Normalizer.normalize(pre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
        return n.trim();
    }

    /**
     * 命中分：0 表示没对上。
     * 完全相等 > 开头连续 > 中间连续 > 顺序隔开；隔开越少、越靠前分越高。
     */
    public static int score(String query, String text) {
        String q = norm(query);
        String s = norm(text);
        if (q.length() == 0 || s.length() == 0) return 0;
        if (s.equals(q)) return 1000000;
        if (s.startsWith(q)) return 800000 - Math.min(9999, (s.length() - q.length()) * 80);
        int at = s.indexOf(q);
        if (at >= 0) return 600000 - Math.min(9999, at * 120 + (s.length() - q.length()) * 40);

        int best = 0;
        for (int start = 0; start < s.length(); start++) {
            if (s.charAt(start) != q.charAt(0)) continue;
            int si = start, qi = 0, gaps = 0;
            while (si < s.length() && qi < q.length()) {
                if (s.charAt(si) == q.charAt(qi)) {
                    qi++;
                } else if (qi > 0) {
                    gaps++;
                }
                si++;
            }
            if (qi == q.length()) {
                int span = si - start;
                int value = 300000 - Math.min(9999,
                        start * 150 + gaps * 120 + (span - q.length()) * 60
                                + (s.length() - q.length()) * 20);
                if (value > best) best = value;
            }
        }
        return best;
    }

    public static boolean matches(String query, String text) {
        return score(query, text) > 0;
    }

    /** 把对上的字/字母染成强调色；连续命中整段染色，隔开命中只染对上的位置。 */
    public static CharSequence highlight(CharSequence text, String query, int color, boolean bold) {
        if (text == null) return "";
        String raw = text.toString();
        String q = query == null ? "" : query.trim();
        if (q.length() == 0) return raw;
        String lower = raw.toLowerCase(Locale.ROOT);
        String ql = q.toLowerCase(Locale.ROOT);
        SpannableString sp = new SpannableString(raw);

        int at = lower.indexOf(ql);
        if (at >= 0 && at + ql.length() <= raw.length()) {
            sp.setSpan(new ForegroundColorSpan(color), at, at + ql.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (bold) sp.setSpan(new StyleSpan(Typeface.BOLD), at, at + ql.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            return sp;
        }

        // 隔开命中：按顺序找每个字符的位置，逐个染色。
        int si = 0;
        for (int qi = 0; qi < ql.length(); qi++) {
            char want = ql.charAt(qi);
            int found = -1;
            for (int k = si; k < lower.length(); k++) {
                if (lower.charAt(k) == want) {
                    found = k;
                    break;
                }
            }
            if (found < 0) {
                // 音调/变音差异导致直接对不上，但归一化后能对上：整段轻染。
                if (norm(raw).contains(norm(q))) {
                    sp.setSpan(new ForegroundColorSpan(color), 0, raw.length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                return sp;
            }
            sp.setSpan(new ForegroundColorSpan(color), found, found + 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (bold) sp.setSpan(new StyleSpan(Typeface.BOLD), found, found + 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            si = found + 1;
        }
        return sp;
    }
}
