package com.clearblue.minitools;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 扩展工具第三批：开发格式、网络、健康、生活。 */
final class Extra3 {

    static void addAll() {
        dev();
        net();
        health();
        life();
    }

    private static Tool.In I(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.I(zh, tw, en, hz, htw, hen);
    }

    private static Tool.In M(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.M(zh, tw, en, hz, htw, hen);
    }

    private static String T(Context c, String zh, String tw, String en) { return L.t(c, zh, tw, en); }

    // ======================= 开发与格式 =======================
    private static void dev() {
        Tools.add(Tools.t("dev.jsonvalid", "dev", "JSON 校验", "JSON 校驗", "Validate JSON",
                "看看这段 JSON 能不能解析，能的话给个类型和条目数",
                "看看這段 JSON 能不能解析，能的話給個類型和條目數",
                "Check whether the JSON parses, and what it contains.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = in[0].trim();
                    if (s.isEmpty()) throw new IllegalArgumentException("empty");
                    try {
                        if (s.startsWith("{")) {
                            org.json.JSONObject o = new org.json.JSONObject(s);
                            return T(c, "有效，是一个对象，", "有效，是一個物件，", "Valid object with ")
                                    + o.length() + T(c, " 个键。", " 個鍵。", " keys.");
                        }
                        org.json.JSONArray a = new org.json.JSONArray(s);
                        return T(c, "有效，是一个数组，", "有效，是一個陣列，", "Valid array with ")
                                + a.length() + T(c, " 项。", " 項。", " items.");
                    } catch (Exception e) {
                        throw new IllegalArgumentException("json:" + e.getMessage());
                    }
                }));

        Tools.add(Tools.tLong("dev.json2csv", "dev", "JSON 转 CSV", "JSON 轉 CSV", "JSON to CSV",
                "对象数组转成表格，第一行是表头", "物件陣列轉成表格，第一行是表頭", "Array of objects to a table with a header row.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    org.json.JSONArray arr = new org.json.JSONArray(in[0].trim());
                    if (arr.length() == 0) throw new IllegalArgumentException("json:empty");
                    List<String> keys = new ArrayList<>();
                    org.json.JSONObject first = arr.getJSONObject(0);
                    java.util.Iterator<String> it = first.keys();
                    while (it.hasNext()) keys.add(it.next());
                    StringBuilder sb = new StringBuilder(Kit.join(keys, ",")).append('\n');
                    for (int i = 0; i < arr.length(); i++) {
                        org.json.JSONObject o = arr.getJSONObject(i);
                        List<String> row = new ArrayList<>();
                        for (String k : keys) {
                            String v = o.optString(k, "");
                            if (v.contains(",") || v.contains("\"")) v = "\"" + v.replace("\"", "\"\"") + "\"";
                            row.add(v);
                        }
                        sb.append(Kit.join(row, ",")).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.xmlpretty", "dev", "XML 美化", "XML 美化", "Pretty XML",
                "按标签层级缩进，属性多的节点也能看", "依標籤層級縮排，屬性多的節點也能看", "Indent an XML document by tag depth.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = in[0].trim().replaceAll(">\\s*<", "><");
                    StringBuilder out = new StringBuilder();
                    int depth = 0;
                    for (String tok : s.split("(?=<)|(?<=>)")) {
                        if (tok.isEmpty()) continue;
                        if (tok.startsWith("</")) {
                            depth = Math.max(0, depth - 1);
                            out.append(rep("  ", depth)).append(tok).append('\n');
                        } else if (tok.startsWith("<?") || tok.startsWith("<!")) {
                            out.append(rep("  ", depth)).append(tok).append('\n');
                        } else if (tok.startsWith("<") && tok.endsWith("/>")) {
                            out.append(rep("  ", depth)).append(tok).append('\n');
                        } else if (tok.startsWith("<")) {
                            out.append(rep("  ", depth)).append(tok).append('\n');
                            depth++;
                        } else {
                            out.append(rep("  ", depth)).append(tok).append('\n');
                        }
                    }
                    return out.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.htmltext", "dev", "HTML 取纯文本", "HTML 取純文字", "HTML to text",
                "去掉标签、脚本和样式，保留文字", "去掉標籤、腳本和樣式，保留文字", "Strip tags, scripts and styles.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = in[0]
                            .replaceAll("(?is)<script.*?</script>", "")
                            .replaceAll("(?is)<style.*?</style>", "")
                            .replaceAll("(?i)<br\\s*/?>", "\n")
                            .replaceAll("(?i)</p>", "\n")
                            .replaceAll("<[^>]+>", "");
                    return unescape(s).replaceAll("\n{3,}", "\n\n").trim();
                }));

        Tools.add(Tools.tLong("dev.mdtable", "dev", "Markdown 表格", "Markdown 表格", "Markdown table",
                "每行用逗号或竖线分开，第一行当表头", "每行用逗號或直線分開，第一行當表頭", "Comma or pipe separated rows become a table.",
                new Tool.In[]{M("内容", "內容", "Rows", "名称,数量\n苹果,3", "名稱,數量\n蘋果,3", "name,count\napple,3")},
                (c, in) -> {
                    List<String> rows = new ArrayList<>();
                    for (String line : Kit.splitLines(in[0])) if (!line.trim().isEmpty()) rows.add(line.trim());
                    if (rows.isEmpty()) throw new IllegalArgumentException("empty");
                    List<List<String>> cells = new ArrayList<>();
                    int cols = 0;
                    for (String r : rows) {
                        String[] parts = r.contains("|") ? r.split("\\|") : r.split(",");
                        List<String> l = new ArrayList<>();
                        for (String p : parts) l.add(p.trim());
                        cols = Math.max(cols, l.size());
                        cells.add(l);
                    }
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < cells.size(); i++) {
                        sb.append("|");
                        for (int j = 0; j < cols; j++) {
                            sb.append(' ').append(j < cells.get(i).size() ? cells.get(i).get(j) : "").append(" |");
                        }
                        sb.append('\n');
                        if (i == 0) {
                            sb.append("|");
                            for (int j = 0; j < cols; j++) sb.append("---|");
                            sb.append('\n');
                        }
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.sqlin", "dev", "SQL IN 列表", "SQL IN 列表", "SQL IN list",
                "一行一个值，转成 'a', 'b' 这种写法", "一行一個值，轉成 'a', 'b' 這種寫法", "One value per line becomes 'a', 'b'.",
                new Tool.In[]{M("值列表", "值列表", "Values", "一行一个", "一行一個", "one per line")},
                (c, in) -> {
                    List<String> out = new ArrayList<>();
                    for (String line : Kit.splitLines(in[0])) {
                        String s = line.trim();
                        if (!s.isEmpty()) out.add("'" + s.replace("'", "''") + "'");
                    }
                    if (out.isEmpty()) throw new IllegalArgumentException("empty");
                    return "(" + Kit.join(out, ", ") + ")";
                }));

        Tools.add(Tools.tLong("dev.quote", "dev", "批量加引号", "批量加引號", "Add quotes",
                "每行前后加英文双引号，用逗号连起来", "每行前後加英文雙引號，用逗號連起來", "Wrap every line in quotes and join with commas.",
                new Tool.In[]{M("每行一个", "每行一個", "One per line", "一行一个", "一行一個", "one per line")},
                (c, in) -> {
                    List<String> out = new ArrayList<>();
                    for (String line : Kit.splitLines(in[0])) {
                        String s = line.trim();
                        if (!s.isEmpty()) out.add("\"" + s.replace("\"", "\\\"") + "\"");
                    }
                    if (out.isEmpty()) throw new IllegalArgumentException("empty");
                    return Kit.join(out, ", ");
                }));

        Tools.add(Tools.tLong("dev.comma", "dev", "换行转逗号", "換行轉逗號", "Lines to commas",
                "多行并成一行，或者反过来拆行", "多行併成一行，或者反過來拆行", "Join lines with commas or split them back.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    String s = in[0];
                    if (s.contains("\n")) {
                        List<String> out = new ArrayList<>();
                        for (String line : Kit.splitLines(s)) {
                            String x = line.trim();
                            if (!x.isEmpty()) out.add(x);
                        }
                        return Kit.join(out, ", ");
                    }
                    List<String> out = new ArrayList<>();
                    for (String x : s.split("[,，;；]")) if (!x.trim().isEmpty()) out.add(x.trim());
                    return Kit.join(out, "\n");
                }));

        Tools.add(Tools.t("dev.vercmp", "dev", "版本号比较", "版本號比較", "Compare versions",
                "1.4.0419 和 1.4.0420 谁更新", "1.4.0419 和 1.4.0420 誰更新", "Which version is newer.",
                new Tool.In[]{I("版本 A", "版本 A", "Version A", "1.4.0419", "1.4.0419", "1.4.0419"),
                        I("版本 B", "版本 B", "Version B", "1.4.0420", "1.4.0420", "1.4.0420")},
                (c, in) -> {
                    int x = compare(in[0], in[1]);
                    return x == 0 ? T(c, "两者相同。", "兩者相同。", "They are the same.")
                            : x > 0 ? T(c, "A 更新。", "A 更新。", "A is newer.") : T(c, "B 更新。", "B 更新。", "B is newer.");
                }));

        Tools.add(Tools.tLong("dev.cnyupper", "dev", "人民币大写", "人民幣大寫", "Amount in words",
                "金额转成财务用的大写写法", "金額轉成財務用的大寫寫法", "Amount written out in financial Chinese.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> cnyUpper(Extra.n(in, 0))));

        Tools.add(Tools.t("dev.cnnum", "dev", "中文数字转阿拉伯", "中文數字轉阿拉伯", "Chinese numerals",
                "把「三千零五」这种写法转成 3005", "把「三千零五」這種寫法轉成 3005", "Turn 三千零五 into 3005.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> String.valueOf(cnNumber(in[0]))));
    }

    private static String rep(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }

    static String unescape(String s) {
        return s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&amp;", "&");
    }

    static int compare(String a, String b) {
        String[] x = a.trim().replaceAll("[^0-9.]", "").split("\\.");
        String[] y = b.trim().replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length && !x[i].isEmpty() ? Integer.parseInt(x[i]) : 0;
            int q = i < y.length && !y[i].isEmpty() ? Integer.parseInt(y[i]) : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    static String cnyUpper(double v) {
        if (v < 0) return "负" + cnyUpper(-v);
        long cents = Math.round(v * 100);
        long yuan = cents / 100, fen = cents % 100;
        String[] d = {"零", "壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖"};
        String[] unit = {"", "拾", "佰", "仟"};
        String out = "";
        String y = String.valueOf(yuan);
        int len = y.length();
        boolean zero = false;
        String[] big = {"", "万", "亿", "万亿"};
        for (int i = 0; i < len; i++) {
            int digit = y.charAt(i) - '0';
            int pos = len - 1 - i;
            int section = pos / 4;
            int idx = pos % 4;
            if (digit == 0) {
                zero = true;
            } else {
                if (zero && !out.isEmpty()) out += "零";
                zero = false;
                out += d[digit] + unit[idx];
            }
            if (idx == 0 && section > 0 && !out.isEmpty()) {
                String chunk = y.substring(Math.max(0, len - (section + 1) * 4), len - section * 4);
                if (!chunk.matches("0+")) out += big[section];
            }
        }
        if (yuan == 0) out = "零";
        int f10 = (int) (fen / 10), f1 = (int) (fen % 10);
        String tail = fen == 0 ? "整" : (f10 == 0 ? "零" + d[f1] + "分"
                : d[f10] + "角" + (f1 == 0 ? "" : d[f1] + "分"));
        return out + "元" + tail;
    }

    static long cnNumber(String raw) {
        String s = raw.trim();
        String zh = "零一二三四五六七八九";
        String zh2 = "〇壹贰叁肆伍陆柒捌玖两";
        long total = 0, section = 0, num = 0;
        for (char ch : s.toCharArray()) {
            int d = zh.indexOf(ch);
            if (d < 0) d = zh2.indexOf(ch);
            if (d == 1 && ch == '两') d = 2;
            if (d >= 0) {
                num = d;
                continue;
            }
            switch (ch) {
                case '十': section += (num == 0 ? 1 : num) * 10; num = 0; break;
                case '百': section += (num == 0 ? 1 : num) * 100; num = 0; break;
                case '千': section += (num == 0 ? 1 : num) * 1000; num = 0; break;
                case '万': total += (section + num) * 10000; section = 0; num = 0; break;
                case '亿': total = (total + section + num) * 100000000; section = 0; num = 0; break;
                default:
                    try { return Long.parseLong(s); } catch (Exception e) { throw new IllegalArgumentException("number"); }
            }
        }
        return total + section + num;
    }

    // ======================= 网络 =======================
    private static void net() {
        Tools.add(Tools.t("net.ip2int", "net", "IP 转整数", "IP 轉整數", "IP to integer",
                "点分十进制转成 32 位整数", "點分十進位轉成 32 位整數", "Dotted IPv4 to a 32-bit integer.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String[] p = in[0].trim().split("\\.");
                    if (p.length != 4) throw new IllegalArgumentException("ip");
                    long v = 0;
                    for (String s : p) {
                        int x = Integer.parseInt(s);
                        if (x < 0 || x > 255) throw new IllegalArgumentException("ip");
                        v = (v << 8) | x;
                    }
                    return String.valueOf(v) + "\n0x" + String.format(Locale.US, "%08X", v);
                }));

        Tools.add(Tools.t("net.int2ip", "net", "整数转 IP", "整數轉 IP", "Integer to IP",
                "32 位整数还原成点分十进制", "32 位整數還原成點分十進位", "32-bit value back to dotted IPv4.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    long v = Long.parseLong(in[0].trim().replace("0x", ""), in[0].contains("0x") ? 16 : 10);
                    return ((v >> 24) & 255) + "." + ((v >> 16) & 255) + "." + ((v >> 8) & 255) + "." + (v & 255);
                }));

        Tools.add(Tools.tLong("net.subnet", "net", "子网计算", "子網計算", "Subnet",
                "输入 192.168.1.10/24，给出掩码、网络号和广播地址",
                "輸入 192.168.1.10/24，給出遮罩、網路號和廣播位址",
                "Mask, network and broadcast for ip/prefix.",
                new Tool.In[]{I("IP/前缀", "IP/前綴", "IP/prefix", "192.168.1.10/24", "192.168.1.10/24", "192.168.1.10/24")},
                (c, in) -> {
                    String s = in[0].trim();
                    String ip = s.contains("/") ? s.substring(0, s.indexOf('/')) : s;
                    int prefix = s.contains("/") ? Integer.parseInt(s.substring(s.indexOf('/') + 1)) : 24;
                    if (prefix < 0 || prefix > 32) throw new IllegalArgumentException("ip");
                    long addr = ipToLong(ip);
                    long mask = prefix == 0 ? 0 : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
                    long net = addr & mask, bc = net | (~mask & 0xFFFFFFFFL);
                    long hosts = prefix >= 31 ? (prefix == 32 ? 1 : 2) : (bc - net - 1);
                    return T(c, "掩码：", "遮罩：", "Mask: ") + longToIp(mask) + "  /" + prefix
                            + "\n" + T(c, "网络号：", "網路號：", "Network: ") + longToIp(net)
                            + "\n" + T(c, "广播：", "廣播：", "Broadcast: ") + longToIp(bc)
                            + "\n" + T(c, "可用主机：", "可用主機：", "Usable hosts: ") + hosts
                            + "\n" + T(c, "地址范围：", "位址範圍：", "Range: ") + longToIp(net + (prefix >= 31 ? 0 : 1)) + " - " + longToIp(bc - (prefix >= 31 ? 0 : 1));
                }));

        Tools.add(Tools.t("net.cidr", "net", "掩码转前缀", "遮罩轉前綴", "Mask to prefix",
                "255.255.255.0 是 /24", "255.255.255.0 是 /24", "255.255.255.0 is /24.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    long mask = ipToLong(in[0].trim());
                    int bits = 0;
                    for (int i = 31; i >= 0; i--) if (((mask >> i) & 1) == 1) bits++;
                    return "/" + bits;
                }));

        Tools.add(Tools.t("net.mac", "net", "MAC 格式化", "MAC 格式化", "Format MAC",
                "去掉乱七八糟的分隔符，统一成冒号或短横线", "去掉亂七八糟的分隔符，統一成冒號或短橫線", "Normalise a MAC address.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String h = in[0].replaceAll("[^0-9a-fA-F]", "").toUpperCase(Locale.US);
                    if (h.length() != 12) throw new IllegalArgumentException("mac");
                    StringBuilder colon = new StringBuilder(), dash = new StringBuilder();
                    for (int i = 0; i < 12; i += 2) {
                        if (i > 0) { colon.append(':'); dash.append('-'); }
                        colon.append(h, i, i + 2);
                        dash.append(h, i, i + 2);
                    }
                    return colon + "\n" + dash + "\n" + h;
                }));

        Tools.add(Tools.tLong("net.speed", "net", "网速换算", "網速換算", "Bandwidth",
                "Mbps 和 MB/s 互相换算，顺便算下载一个文件要多久",
                "Mbps 和 MB/s 互相換算，順便算下載一個檔案要多久",
                "Mbps to MB/s, plus download time for a file size.",
                new Tool.In[]{I("带宽 Mbps", "頻寬 Mbps", "Mbps", "例如 100", "例如 100", "e.g. 100"),
                        I("文件大小 MB（可留空）", "檔案大小 MB（可留空）", "File MB (optional)", "例如 2048", "例如 2048", "e.g. 2048")},
                (c, in) -> {
                    double mbps = Extra.n(in, 0);
                    double mbs = mbps / 8;
                    String out = mbps + " Mbps = " + Kit.fmt(mbs, 3) + " MB/s";
                    if (in.length > 1 && !in[1].trim().isEmpty()) {
                        double size = Extra.n(in, 1);
                        double sec = size / mbs;
                        out += "\n" + T(c, "下载 ", "下載 ", "Download ") + Kit.fmt(size, 0) + " MB ≈ " + Extra2.human(sec, c);
                    }
                    return out;
                }));

        Tools.add(Tools.tLong("net.ipv6", "net", "IPv6 展开", "IPv6 展開", "Expand IPv6",
                "把 :: 缩写补全成完整八组", "把 :: 縮寫補全成完整八組", "Expand :: into eight groups.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim().toLowerCase(Locale.US);
                    if (!s.contains(":")) throw new IllegalArgumentException("ip");
                    String[] left, right;
                    if (s.contains("::")) {
                        String[] halves = s.split("::", -1);
                        left = halves[0].isEmpty() ? new String[0] : halves[0].split(":");
                        right = halves.length < 2 || halves[1].isEmpty() ? new String[0] : halves[1].split(":");
                        int fill = 8 - left.length - right.length;
                        if (fill < 0) throw new IllegalArgumentException("ip");
                        StringBuilder sb = new StringBuilder();
                        for (String x : left) sb.append(pad4(x)).append(':');
                        for (int i = 0; i < fill; i++) sb.append("0000:");
                        for (String x : right) sb.append(pad4(x)).append(':');
                        return sb.substring(0, sb.length() - 1);
                    }
                    String[] p = s.split(":");
                    if (p.length != 8) throw new IllegalArgumentException("ip");
                    StringBuilder sb = new StringBuilder();
                    for (String x : p) sb.append(pad4(x)).append(':');
                    return sb.substring(0, sb.length() - 1);
                }));

        Tools.add(Tools.tLong("net.b64url", "net", "Base64 URL 安全", "Base64 URL 安全", "Base64 URL-safe",
                "把 + / 换成 - _，去掉补位，适合放在链接里",
                "把 + / 換成 - _，去掉補位，適合放在連結裡",
                "+ / become - _ and padding is dropped.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String enc = android.util.Base64.encodeToString(in[0].getBytes("UTF-8"),
                            android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
                    byte[] back = android.util.Base64.decode(in[0].trim(),
                            android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
                    return enc + "\n" + T(c, "解回：", "解回：", "Decoded: ") + new String(back, "UTF-8");
                }));
    }

    private static String pad4(String s) {
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < 4) sb.insert(0, '0');
        return sb.toString();
    }

    static long ipToLong(String ip) {
        String[] p = ip.trim().split("\\.");
        if (p.length != 4) throw new IllegalArgumentException("ip");
        long v = 0;
        for (String s : p) {
            int x = Integer.parseInt(s);
            if (x < 0 || x > 255) throw new IllegalArgumentException("ip");
            v = (v << 8) | x;
        }
        return v;
    }

    static String longToIp(long v) {
        return ((v >> 24) & 255) + "." + ((v >> 16) & 255) + "." + ((v >> 8) & 255) + "." + (v & 255);
    }

    // ======================= 健康 =======================
    private static void health() {
        Tools.add(Tools.tLong("health.bodyfat", "health", "体脂率估算", "體脂率估算", "Body fat estimate",
                "按 BMI 和年龄估算，不是体脂秤那种精测，只作参考",
                "依 BMI 和年齡估算，不是體脂計那種精測，只作參考",
                "BMI and age based estimate, not a measurement.",
                new Tool.In[]{I("身高 cm", "身高 cm", "Height cm", "例如 175", "例如 175", "e.g. 175"),
                        I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70"),
                        I("年龄", "年齡", "Age", "例如 28", "例如 28", "e.g. 28"),
                        I("性别（男/女）", "性別（男/女）", "Sex (m/f)", "男", "男", "m")},
                (c, in) -> {
                    double h = Extra.n(in, 0) / 100, w = Extra.n(in, 1), age = Extra.n(in, 2);
                    boolean male = !(in[3].contains("女") || in[3].toLowerCase(Locale.US).startsWith("f"));
                    double bmi = w / (h * h);
                    double bf = 1.2 * bmi + 0.23 * age - 10.8 * (male ? 1 : 0) - 5.4;
                    return T(c, "BMI：", "BMI：", "BMI: ") + Kit.fmt(bmi, 1)
                            + "\n" + T(c, "估算体脂率：", "估算體脂率：", "Estimated body fat: ") + Kit.fmt(bf, 1) + "%"
                            + "\n" + (male ? (bf < 10 ? T(c, "偏低", "偏低", "low") : bf < 20 ? T(c, "正常", "正常", "normal") : bf < 25 ? T(c, "偏高", "偏高", "high") : T(c, "偏高较多", "偏高較多", "quite high"))
                            : (bf < 18 ? T(c, "偏低", "偏低", "low") : bf < 28 ? T(c, "正常", "正常", "normal") : bf < 33 ? T(c, "偏高", "偏高", "high") : T(c, "偏高较多", "偏高較多", "quite high")))
                            + "\n" + T(c, "仅作参考，想要准确值请用体脂秤或做体测。", "僅作參考，想要準確值請用體脂計或做體測。", "Reference only; use a proper measurement for accuracy.");
                }));

        Tools.add(Tools.tLong("health.tdee", "health", "每日热量消耗", "每日熱量消耗", "Daily calories",
                "先算基础代谢，再按活动量给每日总消耗",
                "先算基礎代謝，再依活動量給每日總消耗",
                "BMR then total daily expenditure by activity level.",
                new Tool.In[]{I("身高 cm", "身高 cm", "Height cm", "例如 175", "例如 175", "e.g. 175"),
                        I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70"),
                        I("年龄", "年齡", "Age", "例如 28", "例如 28", "e.g. 28"),
                        I("性别/活动量", "性別/活動量", "Sex/activity", "男 1.55（1.2 久坐 1.55 中等 1.9 高强度）", "男 1.55", "m 1.55")},
                (c, in) -> {
                    double h = Extra.n(in, 0), w = Extra.n(in, 1), age = Extra.n(in, 2);
                    String spec = in[3].toLowerCase(Locale.US);
                    boolean male = !(spec.contains("女") || spec.startsWith("f"));
                    double factor = 1.375;
                    Matcher m = Pattern.compile("(1\\.[0-9]|2\\.[0-9])").matcher(spec);
                    if (m.find()) factor = Double.parseDouble(m.group(1));
                    double bmr = 10 * w + 6.25 * h - 5 * age + (male ? 5 : -161);
                    return T(c, "基础代谢 BMR：", "基礎代謝 BMR：", "BMR: ") + Kit.fmt(bmr, 0) + " kcal"
                            + "\n" + T(c, "活动系数：", "活動係數：", "Activity factor: ") + factor
                            + "\n" + T(c, "每日总消耗：", "每日總消耗：", "TDEE: ") + Kit.fmt(bmr * factor, 0) + " kcal"
                            + "\n" + T(c, "减脂可吃：", "減脂可吃：", "Cutting: ") + Kit.fmt(bmr * factor * 0.85, 0) + " kcal"
                            + "\n" + T(c, "增肌可吃：", "增肌可吃：", "Bulking: ") + Kit.fmt(bmr * factor * 1.1, 0) + " kcal";
                }));

        Tools.add(Tools.tLong("health.goal", "health", "减重周期估算", "減重週期估算", "Weight goal",
                "想减几公斤，按每天 500 kcal 缺口算要多久",
                "想減幾公斤，依每天 500 kcal 缺口算要多久",
                "How long a weight change takes at a given deficit.",
                new Tool.In[]{I("要减（负）或增（正）几 kg", "要減（負）或增（正）幾 kg", "Change in kg", "-5", "-5", "-5"),
                        I("每天热量缺口 kcal", "每天熱量缺口 kcal", "Daily deficit", "例如 500", "例如 500", "e.g. 500")},
                (c, in) -> {
                    double kg = Extra.n(in, 0), gap = Math.abs(Extra.n(in, 1));
                    double kg2 = Math.abs(kg);
                    if (gap <= 0) throw new IllegalArgumentException("range");
                    double days = kg2 * 7700 / gap;
                    return T(c, "需要约 ", "需要約 ", "About ") + Kit.fmt(days, 0) + T(c, " 天，", " 天，", " days, i.e. ")
                            + Kit.fmt(days / 7, 1) + T(c, " 周\n", " 週\n", " weeks\n")
                            + T(c, "每周约变化 ", "每週約變化 ", "Weekly change ") + Kit.fmt(gap * 7 / 7700, 2) + " kg"
                            + "\n" + T(c, "太快不健康，每周 0.5–1 kg 比较稳。", "太快不健康，每週 0.5–1 kg 比較穩。", "Aim for 0.5–1 kg per week.");
                }));

        Tools.add(Tools.t("health.maxhr", "health", "最大心率", "最大心率", "Max heart rate",
                "按年龄估算，并给出常见训练区间", "依年齡估算，並給出常見訓練區間", "Age-based estimate with training zones.",
                new Tool.In[]{I("年龄", "年齡", "Age", "例如 28", "例如 28", "e.g. 28")},
                (c, in) -> {
                    double age = Extra.n(in, 0);
                    double max = 208 - 0.7 * age;
                    return T(c, "最大心率约：", "最大心率約：", "Max HR: ") + Kit.fmt(max, 0)
                            + "\n" + T(c, "热身 ", "熱身 ", "Warm-up ") + Kit.fmt(max * 0.6, 0) + "–" + Kit.fmt(max * 0.7, 0)
                            + "\n" + T(c, "有氧 ", "有氧 ", "Aerobic ") + Kit.fmt(max * 0.7, 0) + "–" + Kit.fmt(max * 0.8, 0)
                            + "\n" + T(c, "无氧 ", "無氧 ", "Anaerobic ") + Kit.fmt(max * 0.8, 0) + "–" + Kit.fmt(max * 0.9, 0)
                            + "\n" + T(c, "极限 ", "極限 ", "Max ") + Kit.fmt(max * 0.9, 0) + "+";
                }));

        Tools.add(Tools.t("health.steps", "health", "步数换算距离", "步數換算距離", "Steps to distance",
                "按身高估步幅，步数换成公里和消耗", "依身高估步幅，步數換成公里和消耗", "Steps to kilometres and calories.",
                new Tool.In[]{I("步数", "步數", "Steps", "例如 8000", "例如 8000", "e.g. 8000"),
                        I("身高 cm", "身高 cm", "Height cm", "例如 170", "例如 170", "e.g. 170")},
                (c, in) -> {
                    double steps = Extra.n(in, 0), h = Extra.n(in, 1);
                    double stride = h * 0.415 / 100;
                    double km = steps * stride / 1000;
                    return T(c, "步幅约：", "步幅約：", "Stride: ") + Kit.fmt(stride, 2) + " m"
                            + "\n" + T(c, "距离：", "距離：", "Distance: ") + Kit.fmt(km, 2) + " km"
                            + "\n" + T(c, "约消耗：", "約消耗：", "≈ ") + Kit.fmt(km * 55, 0) + " kcal";
                }));

        Tools.add(Tools.t("health.burn", "health", "运动消耗估算", "運動消耗估算", "Calories burned",
                "按体重、时长和运动类型估算", "依體重、時長和運動類型估算", "Estimate burn from weight, time and activity.",
                new Tool.In[]{I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70"),
                        I("时长 分钟", "時長 分鐘", "Minutes", "例如 40", "例如 40", "e.g. 40"),
                        I("项目", "項目", "Activity", "走路/跑步/骑行/游泳/跳绳/瑜伽/力量", "走路/跑步/騎行/游泳/跳繩/瑜伽/力量", "walk/run/cycle/swim/rope/yoga/gym")},
                (c, in) -> {
                    double w = Extra.n(in, 0), min = Extra.n(in, 1);
                    String a = in[2];
                    double met = 3.5;
                    if (a.contains("跑") || a.toLowerCase(Locale.US).contains("run")) met = 9.8;
                    else if (a.contains("骑") || a.toLowerCase(Locale.US).contains("cycl")) met = 7.5;
                    else if (a.contains("游泳") || a.toLowerCase(Locale.US).contains("swim")) met = 8.0;
                    else if (a.contains("跳绳") || a.toLowerCase(Locale.US).contains("rope")) met = 11.0;
                    else if (a.contains("瑜伽") || a.toLowerCase(Locale.US).contains("yoga")) met = 2.5;
                    else if (a.contains("力量") || a.toLowerCase(Locale.US).contains("gym")) met = 5.0;
                    else if (a.contains("走") || a.toLowerCase(Locale.US).contains("walk")) met = 3.5;
                    double kcal = met * w * min / 60;
                    return T(c, "约消耗：", "約消耗：", "≈ ") + Kit.fmt(kcal, 0) + " kcal"
                            + "\nMET: " + met + "\n" + T(c, "相当于 ", "相當於 ", "About ") + Kit.fmt(kcal / 7700, 3) + " kg 脂肪";
                }));

        Tools.add(Tools.tLong("health.sleepcycle", "health", "睡眠周期", "睡眠週期", "Sleep cycles",
                "按 90 分钟一个周期，给出建议的起床时间", "依 90 分鐘一個週期，給出建議的起床時間", "Wake times based on 90-minute cycles.",
                new Tool.In[]{I("上床时间 HH:mm", "上床時間 HH:mm", "Bedtime HH:mm", "23:00", "23:00", "23:00")},
                (c, in) -> {
                    String[] p = in[0].trim().split(":");
                    if (p.length < 2) throw new IllegalArgumentException("date");
                    int base = Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]) + 15;
                    StringBuilder sb = new StringBuilder(T(c, "含 15 分钟入睡，建议在这些时间醒：\n", "含 15 分鐘入睡，建議在這些時間醒：\n", "Allowing 15 min to fall asleep:\n"));
                    for (int cycles = 6; cycles >= 4; cycles--) {
                        int t = base + cycles * 90;
                        sb.append(String.format(Locale.US, "%02d:%02d", (t / 60) % 24, t % 60))
                                .append("  ").append(cycles).append(T(c, " 个周期（", " 個週期（", " cycles (")).append(cycles * 1.5).append(T(c, " 小时）\n", " 小時）\n", " h)\n"));
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("health.alcohol", "health", "酒精代谢时间", "酒精代謝時間", "Alcohol clearance",
                "估算血液酒精峰值和大致代谢完的时间", "估算血液酒精峰值和大致代謝完的時間", "Rough peak BAC and clearance time.",
                new Tool.In[]{I("饮酒量 ml", "飲酒量 ml", "Volume ml", "例如 500", "例如 500", "e.g. 500"),
                        I("酒精度 %", "酒精度 %", "ABV %", "啤酒约 4.5", "啤酒約 4.5", "beer ≈ 4.5"),
                        I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70")},
                (c, in) -> {
                    double vol = Extra.n(in, 0), abv = Extra.n(in, 1) / 100, w = Extra.n(in, 2);
                    double pure = vol * abv * 0.789;
                    double bac = pure / (w * 0.68) / 10;
                    double hours = pure / 10.0;
                    return T(c, "纯酒精：", "純酒精：", "Pure alcohol: ") + Kit.fmt(pure, 1) + " g"
                            + "\n" + T(c, "估算峰值：", "估算峰值：", "Peak BAC: ") + Kit.fmt(bac, 2) + "‰"
                            + "\n" + T(c, "大致代谢需：", "大致代謝需：", "Clear in ≈ ") + Kit.fmt(hours, 1) + T(c, " 小时", " 小時", " h")
                            + "\n" + T(c, "估算值，别用来判断能不能开车。", "估算值，別用來判斷能不能開車。", "Estimate only — never use it to judge fitness to drive.");
                }));

        Tools.add(Tools.t("health.bp", "health", "血压分级", "血壓分級", "Blood pressure",
                "给出常见分级，仅作科普，不替代医生", "給出常見分級，僅作科普，不替代醫師", "Common categories, educational only.",
                new Tool.In[]{I("收缩压（高压）", "收縮壓（高壓）", "Systolic", "例如 120", "例如 120", "e.g. 120"),
                        I("舒张压（低压）", "舒張壓（低壓）", "Diastolic", "例如 80", "例如 80", "e.g. 80")},
                (c, in) -> {
                    double s = Extra.n(in, 0), d = Extra.n(in, 1);
                    String level;
                    if (s < 90 || d < 60) level = T(c, "偏低", "偏低", "low");
                    else if (s < 120 && d < 80) level = T(c, "正常", "正常", "normal");
                    else if (s < 130 && d < 80) level = T(c, "正常偏高", "正常偏高", "elevated");
                    else if (s < 140 || d < 90) level = T(c, "1 级偏高", "1 級偏高", "stage 1 high");
                    else if (s < 160 || d < 100) level = T(c, "2 级偏高", "2 級偏高", "stage 2 high");
                    else level = T(c, "明显偏高", "明顯偏高", "high");
                    return s + "/" + d + " mmHg\n" + T(c, "分级：", "分級：", "Category: ") + level
                            + "\n" + T(c, "单次测量不作诊断，反复偏高请就医。", "單次測量不作診斷，反覆偏高請就醫。", "One reading is not a diagnosis; see a doctor if it repeats.");
                }));

        Tools.add(Tools.t("health.whr", "health", "腰臀比", "腰臀比", "Waist-hip ratio",
                "腰围除以臀围，看脂肪分布风险", "腰圍除以臀圍，看脂肪分布風險", "Waist over hip, a fat-distribution indicator.",
                new Tool.In[]{I("腰围 cm", "腰圍 cm", "Waist cm", "例如 80", "例如 80", "e.g. 80"),
                        I("臀围 cm", "臀圍 cm", "Hip cm", "例如 95", "例如 95", "e.g. 95"),
                        I("性别（男/女）", "性別（男/女）", "Sex (m/f)", "男", "男", "m")},
                (c, in) -> {
                    double w = Extra.n(in, 0), h = Extra.n(in, 1);
                    if (h <= 0) throw new IllegalArgumentException("zero");
                    boolean male = !(in[2].contains("女") || in[2].toLowerCase(Locale.US).startsWith("f"));
                    double r = w / h;
                    String risk = male ? (r < 0.9 ? T(c, "正常范围", "正常範圍", "normal") : r < 1.0 ? T(c, "偏高", "偏高", "elevated") : T(c, "较高", "較高", "high"))
                            : (r < 0.8 ? T(c, "正常范围", "正常範圍", "normal") : r < 0.85 ? T(c, "偏高", "偏高", "elevated") : T(c, "较高", "較高", "high"));
                    return T(c, "腰臀比：", "腰臀比：", "WHR: ") + Kit.fmt(r, 2) + "\n" + T(c, "评价：", "評價：", "Rating: ") + risk;
                }));
    }

    // ======================= 生活 =======================
    private static void life() {
        Tools.add(Tools.t("life.waterfee", "life", "水费估算", "水費估算", "Water bill",
                "用水量乘以单价，加上污水处理费", "用水量乘以單價，加上污水處理費", "Usage times price, plus sewage fee.",
                new Tool.In[]{I("用水量 吨", "用水量 噸", "Cubic metres", "例如 12", "例如 12", "e.g. 12"),
                        I("水价 元/吨", "水價 元/噸", "Price per m³", "例如 3.5", "例如 3.5", "e.g. 3.5"),
                        I("污水费 元/吨", "污水費 元/噸", "Sewage per m³", "例如 1.2", "例如 1.2", "e.g. 1.2")},
                (c, in) -> {
                    double u = Extra.n(in, 0), p = Extra.n(in, 1);
                    double s = in.length > 2 && !in[2].trim().isEmpty() ? Extra.n(in, 2) : 0;
                    return T(c, "水费：", "水費：", "Water: ") + Kit.money(u * p)
                            + "\n" + T(c, "污水费：", "污水費：", "Sewage: ") + Kit.money(u * s)
                            + "\n" + T(c, "合计：", "合計：", "Total: ") + Kit.money(u * (p + s));
                }));

        Tools.add(Tools.t("life.gasfee", "life", "燃气费估算", "燃氣費估算", "Gas bill",
                "用气量乘以阶梯单价", "用氣量乘以階梯單價", "Usage times the unit price.",
                new Tool.In[]{I("用气量 m³", "用氣量 m³", "Cubic metres", "例如 20", "例如 20", "e.g. 20"),
                        I("单价 元/m³", "單價 元/m³", "Price per m³", "例如 2.6", "例如 2.6", "e.g. 2.6")},
                (c, in) -> T(c, "燃气费：", "燃氣費：", "Bill: ") + Kit.money(Extra.n(in, 0) * Extra.n(in, 1))));

        Tools.add(Tools.tLong("life.volume", "life", "快递体积重", "快遞體積重", "Volumetric weight",
                "长宽高换算体积重，和实重取大者计费", "長寬高換算體積重，和實重取大者計費", "Volumetric vs actual weight, whichever is larger.",
                new Tool.In[]{I("长 cm", "長 cm", "Length", "例如 40", "例如 40", "e.g. 40"),
                        I("宽 cm", "寬 cm", "Width", "例如 30", "例如 30", "e.g. 30"),
                        I("高 cm", "高 cm", "Height", "例如 20", "例如 20", "e.g. 20"),
                        I("实重 kg", "實重 kg", "Actual kg", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    double l = Extra.n(in, 0), w = Extra.n(in, 1), h = Extra.n(in, 2), real = Extra.n(in, 3);
                    double vol = l * w * h / 6000;
                    double bill = Math.max(vol, real);
                    return T(c, "体积重：", "體積重：", "Volumetric: ") + Kit.fmt(vol, 2) + " kg"
                            + "\n" + T(c, "实重：", "實重：", "Actual: ") + Kit.fmt(real, 2) + " kg"
                            + "\n" + T(c, "计费重：", "計費重：", "Charged: ") + Kit.fmt(Math.ceil(bill), 0) + " kg"
                            + "\n" + T(c, "（按 6000 除体积，航空件常见）", "（依 6000 除體積，航空件常見）", "(divisor 6000, typical for air)");
                }));

        Tools.add(Tools.t("life.movie", "life", "电影时长换算", "電影時長換算", "Runtime",
                "分钟换成几小时几分，或者反过来", "分鐘換成幾小時幾分，或者反過來", "Minutes to h:mm, or the reverse.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim();
                    if (s.contains(":")) {
                        int m = delay(s);
                        return m + T(c, " 分钟", " 分鐘", " min");
                    }
                    int m = (int) Extra.n(in, 0);
                    return m / 60 + T(c, " 小时 ", " 小時 ", " h ") + m % 60 + T(c, " 分钟", " 分鐘", " min");
                }));

        Tools.add(Tools.t("life.daysymd", "life", "天数转年月日", "天數轉年月日", "Days to y/m/d",
                "把一大段天数折成年月日，按月 30.44 天近似", "把一大段天數折成年月日，按月 30.44 天近似", "Split days into years, months and days.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    long d = (long) Extra.n(in, 0);
                    if (d < 0) throw new IllegalArgumentException("negative");
                    long y = d / 365, rem = d % 365;
                    long mo = (long) (rem / 30.44);
                    long dd = d - y * 365 - Math.round(mo * 30.44);
                    return y + T(c, " 年 ", " 年 ", " y ") + mo + T(c, " 个月 ", " 個月 ", " mo ") + dd + T(c, " 天", " 天", " d")
                            + "\n" + T(c, "合计 ", "合計 ", "Total ") + (d / 7) + T(c, " 周零 ", " 週零 ", " weeks + ") + (d % 7) + T(c, " 天", " 天", " d");
                }));

        Tools.add(Tools.t("life.heightconv", "life", "身高换算", "身高換算", "Height",
                "厘米和英寸/英尺互相换算", "公分和英寸/英尺互相換算", "Centimetres to feet and inches.",
                new Tool.In[]{I("厘米", "公分", "Centimetres", "例如 175", "例如 175", "e.g. 175")},
                (c, in) -> {
                    double cm = Extra.n(in, 0);
                    double inch = cm / 2.54;
                    return Kit.fmt(cm, 1) + " cm\n" + Kit.fmt(inch, 1) + " in\n"
                            + (int) (inch / 12) + "' " + Kit.fmt(inch % 12, 1) + "\"";
                }));

        Tools.add(Tools.tLong("life.clothes", "life", "衣服尺码对照", "衣服尺碼對照", "Clothing sizes",
                "胸围/腰围推算常见尺码，仅作参考", "胸圍/腰圍推算常見尺碼，僅作參考", "Rough size conversion from measurements.",
                new Tool.In[]{I("身高 cm", "身高 cm", "Height cm", "例如 175", "例如 175", "e.g. 175"),
                        I("体重 kg", "體重 kg", "Weight kg", "例如 70", "例如 70", "e.g. 70")},
                (c, in) -> {
                    double h = Extra.n(in, 0), w = Extra.n(in, 1);
                    String cn;
                    if (h < 160) cn = "S / 160";
                    else if (h < 168) cn = "M / 165";
                    else if (h < 175) cn = "L / 170";
                    else if (h < 182) cn = "XL / 175";
                    else cn = "XXL / 180";
                    String us = w < 55 ? "XS–S" : w < 65 ? "S–M" : w < 78 ? "M–L" : w < 90 ? "L–XL" : "XL–XXL";
                    return T(c, "参考中国码：", "參考中國碼：", "CN: ") + cn
                            + "\n" + T(c, "参考美码：", "參考美碼：", "US: ") + us
                            + "\n" + T(c, "参考欧码：", "參考歐碼：", "EU: ") + (int) (h - 100)
                            + "\n" + T(c, "不同品牌差异大，最好看尺码表。", "不同品牌差異大，最好看尺碼表。", "Brands differ; check their chart.");
                }));

        Tools.add(Tools.tLong("life.paint", "life", "涂料用量", "塗料用量", "Paint needed",
                "按墙面面积和涂布率算要几桶", "依牆面面積和塗布率算要幾桶", "Buckets needed for an area.",
                new Tool.In[]{I("墙面面积 m²", "牆面面積 m²", "Wall m²", "例如 60", "例如 60", "e.g. 60"),
                        I("涂刷遍数", "塗刷遍數", "Coats", "通常 2", "通常 2", "usually 2"),
                        I("每桶可刷 m²（单遍）", "每桶可刷 m²（單遍）", "m² per bucket", "例如 50", "例如 50", "e.g. 50")},
                (c, in) -> {
                    double a = Extra.n(in, 0), coats = Extra.n(in, 1), per = Extra.n(in, 2);
                    if (per <= 0) throw new IllegalArgumentException("zero");
                    double need = a * coats / per;
                    return T(c, "需要 ", "需要 ", "Need ") + Kit.fmt(need, 2) + T(c, " 桶\n建议买 ", " 桶\n建議買 ", " buckets\nBuy ")
                            + (int) Math.ceil(need) + T(c, " 桶，留点余量补漆。", " 桶，留點餘量補漆。", " buckets, keeping some spare.");
                }));

        Tools.add(Tools.tLong("life.tiles", "life", "瓷砖数量", "瓷磚數量", "Tiles needed",
                "按铺贴面积和单块尺寸估算，含 5% 损耗", "依鋪貼面積和單塊尺寸估算，含 5% 損耗", "Tile count with a 5% waste allowance.",
                new Tool.In[]{I("面积 m²", "面積 m²", "Area m²", "例如 20", "例如 20", "e.g. 20"),
                        I("瓷砖长 cm", "瓷磚長 cm", "Tile length cm", "例如 60", "例如 60", "e.g. 60"),
                        I("瓷砖宽 cm", "瓷磚寬 cm", "Tile width cm", "例如 60", "例如 60", "e.g. 60")},
                (c, in) -> {
                    double a = Extra.n(in, 0), l = Extra.n(in, 1) / 100, w = Extra.n(in, 2) / 100;
                    if (l <= 0 || w <= 0) throw new IllegalArgumentException("zero");
                    double one = l * w;
                    double n = a / one;
                    return T(c, "单块面积：", "單塊面積：", "Per tile: ") + Kit.fmt(one, 4) + " m²"
                            + "\n" + T(c, "理论数量：", "理論數量：", "Exact: ") + Kit.fmt(n, 0) + T(c, " 块", " 塊", " tiles")
                            + "\n" + T(c, "含 5% 损耗：", "含 5% 損耗：", "With 5% waste: ") + (int) Math.ceil(n * 1.05) + T(c, " 块", " 塊", " tiles");
                }));

        Tools.add(Tools.tLong("life.rice", "life", "米面分量", "米麵分量", "Rice portions",
                "生米煮成熟饭大概多少，按人头估", "生米煮成熟飯大概多少，依人頭估", "Raw rice to cooked rice, per person.",
                new Tool.In[]{I("人数", "人數", "People", "例如 3", "例如 3", "e.g. 3"),
                        I("每人生米 g", "每人生米 g", "Raw g each", "一般 80–120", "一般 80–120", "80–120")},
                (c, in) -> {
                    double p = Extra.n(in, 0), g = Extra.n(in, 1);
                    double raw = p * g;
                    return T(c, "生米：", "生米：", "Raw: ") + Kit.fmt(raw, 0) + " g"
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.fmt(raw / 130, 2) + T(c, " 杯（电饭锅杯）", " 杯（電子鍋杯）", " cups (rice cooker)")
                            + "\n" + T(c, "熟饭约：", "熟飯約：", "Cooked: ") + Kit.fmt(raw * 2.3, 0) + " g";
                }));

        Tools.add(Tools.t("life.caffeine", "life", "咖啡因摄入", "咖啡因攝入", "Caffeine",
                "按杯数估咖啡因总量，看会不会超", "依杯數估咖啡因總量，看會不會超", "Total caffeine from drinks.",
                new Tool.In[]{I("咖啡 杯", "咖啡 杯", "Coffee cups", "例如 2", "例如 2", "e.g. 2"),
                        I("茶 杯", "茶 杯", "Tea cups", "例如 1", "例如 1", "e.g. 1"),
                        I("可乐/能量饮料 罐", "可樂/能量飲料 罐", "Cola cans", "例如 0", "例如 0", "e.g. 0")},
                (c, in) -> {
                    double coffee = Extra.n(in, 0) * 95, tea = Extra.n(in, 1) * 40;
                    double cola = in.length > 2 && !in[2].trim().isEmpty() ? Extra.n(in, 2) * 45 : 0;
                    double total = coffee + tea + cola;
                    return T(c, "合计约：", "合計約：", "Total: ") + Kit.fmt(total, 0) + " mg"
                            + "\n" + (total > 400 ? T(c, "超过常见建议上限 400 mg，少喝点。", "超過常見建議上限 400 mg，少喝點。", "Above the usual 400 mg guideline.")
                            : T(c, "在常见建议范围（400 mg）内。", "在常見建議範圍（400 mg）內。", "Within the usual 400 mg guideline."))
                            + "\n" + T(c, "睡前 6 小时内尽量别喝。", "睡前 6 小時內盡量別喝。", "Avoid it within 6 h of bedtime.");
                }));

        Tools.add(Tools.t("life.typing", "life", "打字速度", "打字速度", "Typing speed",
                "字数和用时算 WPM 和每分钟字符", "字數和用時算 WPM 和每分鐘字元", "WPM and characters per minute.",
                new Tool.In[]{I("字符数", "字元數", "Characters", "例如 500", "例如 500", "e.g. 500"),
                        I("用时 秒", "用時 秒", "Seconds", "例如 60", "例如 60", "e.g. 60")},
                (c, in) -> {
                    double ch = Extra.n(in, 0), sec = Extra.n(in, 1);
                    if (sec <= 0) throw new IllegalArgumentException("zero");
                    double cpm = ch / sec * 60;
                    return Kit.fmt(cpm, 1) + T(c, " 字符/分钟", " 字元/分鐘", " chars/min")
                            + "\n" + Kit.fmt(cpm / 5, 1) + " WPM"
                            + "\n" + T(c, "（按 5 字符算一个词）", "（依 5 字元算一個詞）", "(5 chars per word)");
                }));

        Tools.add(Tools.t("life.commute", "life", "通勤时间", "通勤時間", "Commute cost",
                "每天通勤多久，一年加起来多少天", "每天通勤多久，一年加起來多少天", "Yearly hours and days spent commuting.",
                new Tool.In[]{I("单程 分钟", "單程 分鐘", "One way", "例如 45", "例如 45", "e.g. 45"),
                        I("每月工作日", "每月工作日", "Workdays/month", "例如 22", "例如 22", "e.g. 22")},
                (c, in) -> {
                    double one = Extra.n(in, 0), days = Extra.n(in, 1);
                    double daily = one * 2;
                    double yearMin = daily * days * 12;
                    return T(c, "每天往返：", "每天往返：", "Daily: ") + Kit.fmt(daily, 0) + T(c, " 分钟", " 分鐘", " min")
                            + "\n" + T(c, "每月：", "每月：", "Monthly: ") + Kit.fmt(yearMin / 12 / 60, 1) + T(c, " 小时", " 小時", " h")
                            + "\n" + T(c, "每年：", "每年：", "Yearly: ") + Kit.fmt(yearMin / 60, 0) + T(c, " 小时 ≈ ", " 小時 ≈ ", " h ≈ ")
                            + Kit.fmt(yearMin / 1440, 1) + T(c, " 天", " 天", " days");
                }));
    }

    private static int delay(String hhmm) {
        String[] p = hhmm.trim().split(":");
        if (p.length < 2) throw new IllegalArgumentException("date");
        return Integer.parseInt(p[0].trim()) * 60 + Integer.parseInt(p[1].trim());
    }

    private Extra3() {}
}
