package com.clearblue.minitools;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** 汇率数据：优先用联网拿到的最新值，拿不到就退回随包内置的参考值。 */
public final class Rates {

    /** 1 CNY 能换多少目标货币；内置值为参考快照，联网后会被覆盖。 */
    private static final String FALLBACK =
            "USD=0.1403;EUR=0.1201;JPY=21.42;GBP=0.1048;HKD=1.0912;TWD=4.4810;KRW=194.6;AUD=0.2140;CAD=0.1948;"
            + "SGD=0.1852;THB=4.62;MYR=0.5970;RUB=11.28;INR=12.60;CHF=0.1147;NZD=0.2390;VND=3595;PHP=8.12;"
            + "IDR=2294;AED=0.5153;TRY=5.62;BRL=0.8210;MXN=2.892;ZAR=2.615;SEK=1.352;NOK=1.505;DKK=0.8960;"
            + "PLN=0.5510;SAR=0.5262;ILS=0.5210;EGP=6.92;PKR=39.1;BDT=17.2;KZT=68.4;CZK=3.22;HUF=50.1;"
            + "RON=0.6410;BGN=0.2349;ISK=19.3;UAH=5.61;ARS=131.5;CLP=131.0;COP=552.0;PEN=0.5230;NGN=210.0;"
            + "KES=18.1;MAD=1.402;TND=0.4420;QAR=0.5106;KWD=0.0432;BHD=0.0528;OMR=0.0540;JOD=0.0995;"
            + "LKR=42.0;MMK=294.0;KHR=572.0;LAK=3020;MNT=482.0;NPR=20.2;MOP=1.124;";

    public static final String[] MAJOR = {"CNY", "USD", "EUR", "JPY", "GBP", "HKD", "TWD", "KRW", "AUD",
            "CAD", "SGD", "THB", "MYR", "RUB", "INR", "CHF", "NZD", "VND", "PHP", "IDR", "AED", "TRY",
            "BRL", "MXN", "ZAR", "SEK", "NOK", "DKK", "PLN", "SAR",
            "ILS", "EGP", "CZK", "HUF", "RON", "UAH", "KZT", "QAR", "KWD", "MAD"};

    private static final String[] NAME_ZH = {"人民币", "美元", "欧元", "日元", "英镑", "港币", "新台币", "韩元",
            "澳元", "加元", "新加坡元", "泰铢", "马币", "卢布", "印度卢比", "瑞士法郎", "新西兰元", "越南盾",
            "菲律宾比索", "印尼盾", "迪拉姆", "土耳其里拉", "雷亚尔", "墨西哥比索", "南非兰特", "瑞典克朗",
            "挪威克朗", "丹麦克朗", "兹罗提", "沙特里亚尔",
            "以色列谢克尔", "埃及镑", "捷克克朗", "匈牙利福林", "罗马尼亚列伊", "乌克兰格里夫纳",
            "哈萨克斯坦坚戈", "卡塔尔里亚尔", "科威特第纳尔", "摩洛哥迪拉姆"};
    private static final String[] NAME_TW = {"人民幣", "美元", "歐元", "日圓", "英鎊", "港幣", "新台幣", "韓元",
            "澳幣", "加幣", "新加坡幣", "泰銖", "馬幣", "盧布", "印度盧比", "瑞士法郎", "紐西蘭幣", "越南盾",
            "菲律賓披索", "印尼盾", "迪拉姆", "土耳其里拉", "雷亞爾", "墨西哥披索", "南非蘭特", "瑞典克朗",
            "挪威克朗", "丹麥克朗", "茲羅提", "沙烏地里亞爾",
            "以色列謝克爾", "埃及鎊", "捷克克朗", "匈牙利福林", "羅馬尼亞列伊", "烏克蘭格里夫納",
            "哈薩克堅戈", "卡達里亞爾", "科威特第納爾", "摩洛哥迪拉姆"};
    private static final String[] NAME_EN = {"Chinese yuan", "US dollar", "Euro", "Japanese yen", "Pound sterling",
            "Hong Kong dollar", "New Taiwan dollar", "Korean won", "Australian dollar", "Canadian dollar",
            "Singapore dollar", "Thai baht", "Malaysian ringgit", "Russian rouble", "Indian rupee",
            "Swiss franc", "New Zealand dollar", "Vietnamese dong", "Philippine peso", "Indonesian rupiah",
            "UAE dirham", "Turkish lira", "Brazilian real", "Mexican peso", "South African rand",
            "Swedish krona", "Norwegian krone", "Danish krone", "Polish zloty", "Saudi riyal",
            "Israeli shekel", "Egyptian pound", "Czech koruna", "Hungarian forint", "Romanian leu",
            "Ukrainian hryvnia", "Kazakh tenge", "Qatari riyal", "Kuwaiti dinar", "Moroccan dirham"};

    public static String zhName(String code) {
        int i = indexOf(code);
        return i < 0 ? code : NAME_ZH[i];
    }

    public static String twName(String code) {
        int i = indexOf(code);
        return i < 0 ? code : NAME_TW[i];
    }

    public static String enName(String code) {
        int i = indexOf(code);
        return i < 0 ? code : NAME_EN[i];
    }

    private static int indexOf(String code) {
        for (int i = 0; i < MAJOR.length; i++) if (MAJOR[i].equals(code)) return i;
        return -1;
    }

    public static String name(Context c, String code) {
        return L.t(c, zhName(code), twName(code), enName(code));
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("fx", Context.MODE_PRIVATE);
    }

    /** 当前可用的汇率表：联网成功后的缓存优先，否则用内置参考值。 */
    public static Map<String, Double> table(Context c) {
        Map<String, Double> map = parse(FALLBACK);
        String cached = prefs(c).getString("rates", "");
        int bar = cached.indexOf('|');
        if (bar > 0) map.putAll(parse(cached.substring(bar + 1)));
        return map;
    }

    /** 数据时间；0 表示仍在用内置参考值。 */
    public static long updatedAt(Context c) {
        String cached = prefs(c).getString("rates", "");
        if (cached.isEmpty()) return 0;
        int bar = cached.indexOf('|');
        if (bar <= 0) return 0;
        try { return Long.parseLong(cached.substring(0, bar)); } catch (Exception e) { return 0; }
    }

    public static String stamp(Context c) {
        long t = updatedAt(c);
        if (t == 0) return L.t(c, "内置参考汇率", "內建參考匯率", "Built-in reference rates");
        return L.t(c, "汇率更新于 ", "匯率更新於 ", "Rates updated ") + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(t));
    }

    /** 联网拉一次最新汇率；失败抛异常，由界面提示。 */
    public static void refresh(Context c) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://open.er-api.com/v6/latest/CNY");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", "MiniTools/1.4");
            if (conn.getResponseCode() != 200) throw new RuntimeException("http " + conn.getResponseCode());
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            String body = sb.toString();
            if (!body.contains("\"result\":\"success\"")) throw new RuntimeException("api");
            Map<String, Double> map = new LinkedHashMap<>();
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"([A-Z]{3})\":([0-9.]+)").matcher(body);
            while (m.find()) {
                try { map.put(m.group(1), Double.parseDouble(m.group(2))); } catch (Exception ignored) {}
            }
            if (map.size() < 20) throw new RuntimeException("api");
            StringBuilder packed = new StringBuilder();
            for (Map.Entry<String, Double> e : map.entrySet())
                packed.append(e.getKey()).append('=').append(e.getValue()).append(';');
            prefs(c).edit().putString("rates", System.currentTimeMillis() + "|" + packed).apply();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Map<String, Double> parse(String raw) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (String p : raw.split(";")) {
            int eq = p.indexOf('=');
            if (eq <= 0) continue;
            try { map.put(p.substring(0, eq).trim(), Double.parseDouble(p.substring(eq + 1).trim())); }
            catch (Exception ignored) {}
        }
        return map;
    }

    /** 换算；from/to 为空时默认 CNY。 */
    public static double convert(Context c, double amount, String from, String to) {
        String f = norm(from), t = norm(to);
        Map<String, Double> map = table(c);
        double inCny = f.equals("CNY") ? amount : amount / need(map, f);
        return t.equals("CNY") ? inCny : inCny * need(map, t);
    }

    private static double need(Map<String, Double> map, String code) {
        Double d = map.get(code);
        if (d == null) throw new IllegalArgumentException("currency:" + code);
        return d;
    }

    /** 接受 CNY / rmb / 人民币 / 美元 / US dollar 这些写法。 */
    static String norm(String code) {
        String raw = code == null ? "" : code.trim();
        if (raw.isEmpty()) return "CNY";
        for (int i = 0; i < MAJOR.length; i++) {
            if (raw.equals(NAME_ZH[i]) || raw.equals(NAME_TW[i]) || raw.equalsIgnoreCase(NAME_EN[i])) return MAJOR[i];
        }
        String s = raw.toUpperCase(Locale.US).replace(" ", "");
        if (s.equals("RMB") || s.equals("CNH") || s.equals("人民币") || s.equals("人民幣")) return "CNY";
        if (s.startsWith("美元") || s.startsWith("美金")) return "USD";
        if (s.length() >= 3) return s.substring(0, 3);
        return s;
    }

    private Rates() {}
}
