package com.clearblue.translator;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Map;

/** 语言表：ISO 语言 + 地区变体 + 中国方言 + 文言文。 */
public final class Langs {
    public static final class L {
        public final String code;
        public final String zh;
        public final String en;
        public final String order; // SVO / SOV / VSO / VOS
        public final boolean dialect;
        L(String c, String z, String e, String o, boolean d) {
            code = c; zh = z; en = e; order = o; dialect = d;
        }
    }

    private static List<L> all;

    /**
     * 在线/离线翻译实际支持的常用目标语言。列表仍保留全球 ISO 全量，
     * 但目标选择默认只展示这一批，避免选到手语/极小语种后一直空转。
     */
    private static final Set<String> ONLINE = new HashSet<>(Arrays.asList(
            "af","sq","am","ar","hy","az","eu","be","bn","bs","bg","ca","ceb","ny","zh",
            "co","hr","cs","da","nl","en","eo","et","tl","fil","fi","fr","fy","gl","ka",
            "de","el","gu","ht","ha","haw","he","iw","hi","hmn","hu","is","ig","id","ga",
            "it","ja","jv","kn","kk","km","ko","ku","ky","lo","la","lv","lt","lb","mk",
            "mg","ms","ml","mt","mi","mr","mn","my","ne","no","nn","or","ps","fa","pl",
            "pt","pa","ro","ru","sm","gd","sr","st","sn","sd","si","sk","sl","so","es",
            "su","sw","sv","tg","ta","te","th","tr","uk","ur","ug","uz","vi","cy","xh",
            "yi","yo","zu","lzh","yue","nan","hak","wuu","hsn","gan","cjy","czh","cdo",
            "mnp","cpx","ckb","ku","sr-latn","sr-cyrl","zh-cn","zh-tw","zh-hk",
            "en-us","en-gb","es-es","es-mx","pt-br","pt-pt","fr-ca","ar-eg","ar-sa",
            "fa-ir","ckb"
    ));

    /** 目标选择器只显示这个判断为真的语言。 */
    public static boolean translatable(String code) {
        if (code == null || code.length() == 0) return false;
        String c = code.toLowerCase(Locale.ROOT);
        if ("auto".equals(c)) return false;
        if (c.equals("lzh") || c.equals("yue") || c.equals("zh-hk")) return true;
        if (c.startsWith("zh-")) return true;
        if (c.length() > 2 && c.contains("-")) c = c.substring(0, c.indexOf('-'));
        return ONLINE.contains(c);
    }

    public static synchronized List<L> all() {
        if (all != null) return all;
        Map<String, L> m = new LinkedHashMap<>();
        add(m, "auto", "自动检测", "Auto detect", "SVO", false);
        add(m, "lzh", "文言文", "Literary Chinese", "SVO", false);
        add(m, "zh-CN", "简体中文", "Chinese (Simplified)", "SVO", false);
        add(m, "zh-TW", "繁体中文", "Chinese (Traditional)", "SVO", false);
        add(m, "zh-HK", "粤语书面语", "Chinese (Hong Kong)", "SVO", true);
        add(m, "yue", "粤语", "Cantonese", "SVO", true);
        add(m, "nan", "闽南语", "Min Nan", "SVO", true);
        add(m, "hak", "客家话", "Hakka", "SVO", true);
        add(m, "wuu", "吴语", "Wu Chinese", "SVO", true);
        add(m, "hsn", "湘语", "Xiang Chinese", "SVO", true);
        add(m, "gan", "赣语", "Gan Chinese", "SVO", true);
        add(m, "cjy", "晋语", "Jin Chinese", "SVO", true);
        add(m, "czh", "徽语", "Hui Chinese", "SVO", true);
        add(m, "cdo", "闽东语", "Min Dong", "SVO", true);
        add(m, "mnp", "闽北语", "Min Bei", "SVO", true);
        add(m, "cpx", "莆仙语", "Puxian Min", "SVO", true);
        add(m, "en-US", "英语（美国）", "English (US)", "SVO", false);
        add(m, "en-GB", "英语（英国）", "English (UK)", "SVO", false);
        add(m, "es-ES", "西班牙语（西班牙）", "Spanish (Spain)", "SVO", false);
        add(m, "es-MX", "西班牙语（拉美）", "Spanish (Latin America)", "SVO", false);
        add(m, "pt-BR", "葡萄牙语（巴西）", "Portuguese (Brazil)", "SVO", false);
        add(m, "pt-PT", "葡萄牙语（葡萄牙）", "Portuguese (Portugal)", "SVO", false);
        add(m, "fr-CA", "法语（加拿大）", "French (Canada)", "SVO", false);
        add(m, "ar-EG", "阿拉伯语（埃及）", "Arabic (Egypt)", "VSO", false);
        add(m, "ar-SA", "阿拉伯语（沙特）", "Arabic (Saudi)", "VSO", false);
        add(m, "fa-IR", "波斯语", "Persian", "SOV", false);
        add(m, "sr-Latn", "塞尔维亚语（拉丁）", "Serbian (Latin)", "SVO", false);
        add(m, "sr-Cyrl", "塞尔维亚语（西里尔）", "Serbian (Cyrillic)", "SVO", false);
        add(m, "ckb", "库尔德语（索拉尼）", "Kurdish (Sorani)", "SOV", false);
        add(m, "ku", "库尔德语（库尔曼吉）", "Kurdish (Kurmanji)", "SOV", false);
        add(m, "iw", "希伯来语", "Hebrew", "SVO", false);

        for (String c : Locale.getISOLanguages()) {
            if (c == null || c.length() < 2) continue;
            if (m.containsKey(c)) continue;
            Locale lo = new Locale(c);
            String zh = lo.getDisplayName(Locale.SIMPLIFIED_CHINESE);
            String en = lo.getDisplayName(Locale.ENGLISH);
            if (zh == null || zh.length() == 0) continue;
            add(m, c, zh, en == null ? c : en, orderOf(c), false);
        }
        all = new ArrayList<>(m.values());
        final Collator col = Collator.getInstance(Locale.SIMPLIFIED_CHINESE);
        Collections.sort(all, new Comparator<L>() {
            @Override public int compare(L a, L b) {
                if ("auto".equals(a.code)) return -1;
                if ("auto".equals(b.code)) return 1;
                return col.compare(a.zh, b.zh);
            }
        });
        return all;
    }

    private static void add(Map<String, L> m, String c, String z, String e, String o, boolean d) {
        if (!m.containsKey(c)) m.put(c, new L(c, z, e, o, d));
    }

    public static L byCode(String code) {
        if (code == null) return all().get(0);
        for (L l : all()) if (l.code.equals(code)) return l;
        return all().get(0);
    }

    public static String orderOf(String code) {
        String c = code == null ? "" : code.toLowerCase(Locale.ROOT);
        if (c.startsWith("ja") || c.startsWith("ko")) return "SOV";
        if (c.equals("tr") || c.equals("hi") || c.equals("ur") || c.equals("bn")
                || c.equals("ta") || c.equals("te") || c.equals("kn") || c.equals("ml")
                || c.equals("pa") || c.equals("gu") || c.equals("mr") || c.equals("ne")
                || c.equals("si") || c.equals("my") || c.equals("bo") || c.equals("kk")
                || c.equals("ky") || c.equals("uz") || c.equals("mn") || c.equals("ps")
                || c.equals("ti") || c.equals("am") || c.equals("so") || c.equals("om")
                || c.equals("dv") || c.equals("fa") || c.equals("ckb") || c.equals("ku")
                || c.equals("hy") || c.equals("eu")) return "SOV";
        if (c.startsWith("ar") || c.equals("ga") || c.equals("gd") || c.equals("cy")
                || c.equals("tl") || c.equals("ceb") || c.equals("haw") || c.equals("mi")
                || c.equals("sm") || c.equals("to")) return "VSO";
        if (c.equals("mg") || c.equals("fj")) return "VOS";
        return "SVO";
    }
}
