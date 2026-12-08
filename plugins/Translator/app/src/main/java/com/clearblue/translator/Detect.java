package com.clearblue.translator;

import java.util.Locale;

/** 输入里可能混着多种语言：按字符脚本和常见词猜每段是什么语言。 */
public final class Detect {

    public static boolean mixed(String text) {
        java.util.HashSet<String> scripts = new java.util.HashSet<>();
        java.util.HashSet<String> langs = new java.util.HashSet<>();
        for (String p : text.split("[\n。！？.!?]")) {
            if (p.trim().length() == 0) continue;
            String sc = scriptOf(p);
            scripts.add(sc);
            if ("latin".equals(sc)) langs.add(latinLang(p));
        }
        if (scripts.size() > 1) return true;
        return langs.size() > 1;
    }

    public static String guess(String text) {
        if (text == null || text.trim().length() == 0) return "en";
        String s = scriptOf(text);
        if ("han".equals(s)) return hasKana(text) ? "ja" : "zh-CN";
        if ("kana".equals(s)) return "ja";
        if ("hangul".equals(s)) return "ko";
        if ("cyrillic".equals(s)) return "ru";
        if ("arabic".equals(s)) return "ar";
        if ("thai".equals(s)) return "th";
        if ("devanagari".equals(s)) return "hi";
        if ("greek".equals(s)) return "el";
        if ("hebrew".equals(s)) return "he";
        if ("latin".equals(s)) return latinLang(text);
        return "en";
    }

    private static String scriptOf(String t) {
        int han = 0, kana = 0, hangul = 0, cyr = 0, ar = 0, th = 0, dev = 0, gr = 0, he = 0, lat = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) han++;
            else if ((c >= 0x3040 && c <= 0x30FF)) kana++;
            else if (c >= 0xAC00 && c <= 0xD7AF) hangul++;
            else if (c >= 0x0400 && c <= 0x04FF) cyr++;
            else if (c >= 0x0600 && c <= 0x06FF) ar++;
            else if (c >= 0x0E00 && c <= 0x0E7F) th++;
            else if (c >= 0x0900 && c <= 0x097F) dev++;
            else if (c >= 0x0370 && c <= 0x03FF) gr++;
            else if (c >= 0x0590 && c <= 0x05FF) he++;
            else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) lat++;
        }
        int max = Math.max(Math.max(han, kana), Math.max(hangul, Math.max(cyr,
                Math.max(ar, Math.max(th, Math.max(dev, Math.max(gr, Math.max(he, lat))))))));
        if (max == 0) return "latin";
        if (max == kana && kana > 0) return "kana";
        if (max == han && han > 0) return "han";
        if (max == hangul && hangul > 0) return "hangul";
        if (max == cyr && cyr > 0) return "cyrillic";
        if (max == ar && ar > 0) return "arabic";
        if (max == th && th > 0) return "thai";
        if (max == dev && dev > 0) return "devanagari";
        if (max == gr && gr > 0) return "greek";
        if (max == he && he > 0) return "hebrew";
        return "latin";
    }

    private static boolean hasKana(String t) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 0x3040 && c <= 0x30FF) return true;
        }
        return false;
    }

    private static String latinLang(String t) {
        String s = " " + t.toLowerCase(Locale.ROOT).replaceAll("[^a-zà-ÿ ]", " ") + " ";
        if (s.contains(" the ") || s.contains(" and ") || s.contains(" you ")) return "en";
        if (s.contains(" el ") || s.contains(" los ") || s.contains(" que ") || s.contains(" gracias ")) return "es";
        if (s.contains(" le ") || s.contains(" les ") || s.contains(" des ") || s.contains(" merci ")) return "fr";
        if (s.contains(" der ") || s.contains(" die ") || s.contains(" und ") || s.contains(" danke ")) return "de";
        if (s.contains(" o ") || s.contains(" os ") || s.contains(" não ") || s.contains(" obrigado ")) return "pt";
        if (s.contains(" il ") || s.contains(" gli ") || s.contains(" grazie ")) return "it";
        if (s.contains(" het ") || s.contains(" een ") || s.contains(" dank ")) return "nl";
        if (s.contains(" ve ") || s.contains(" bir ") || s.contains(" teşekkür ")) return "tr";
        if (s.contains(" yang ") || s.contains(" dan ") || s.contains(" terima ")) return "id";
        if (s.contains(" và ") || s.contains(" của ") || s.contains(" cảm ")) return "vi";
        return "en";
    }
}
