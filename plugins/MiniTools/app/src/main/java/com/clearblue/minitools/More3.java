package com.clearblue.minitools;

import android.util.Base64;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONObject;

/** 文本补充 50 个、开发补充 50 个，共 100 个。 */
final class More3 {

    private More3() {}

    private static void t(String id, String zh, String tw, String en,
                          String dzh, String dtw, String den, Tool.Fn fn) {
        Tools.add(new Tool("t3." + id, "text", zh, tw, en, dzh, dtw, den, new Tool.In[]{Gen.txt()}, fn, false));
    }

    private static void t2(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                           Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("t3." + id, "text", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    private static void dev(String id, String zh, String tw, String en,
                            String dzh, String dtw, String den, Tool.Fn fn) {
        Tools.add(new Tool("d3." + id, "dev", zh, tw, en, dzh, dtw, den, new Tool.In[]{Gen.txt()}, fn, false));
    }

    private static void dev2(String id, String zh, String tw, String en, String dzh, String dtw, String den,
                             Tool.In[] ins, Tool.Fn fn) {
        Tools.add(new Tool("d3." + id, "dev", zh, tw, en, dzh, dtw, den, ins, fn, false));
    }

    static void addAll() {
        text();
        devs();
    }

    private static String[] lines(String s) {
        return s.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
    }

    private static void text() {
        t2("num.lines", "行首加序号", "行首加序號", "Number the lines",
                "每行前面加 1. 2. 3.，方便引用。", "每行前面加 1. 2. 3.，方便引用。", "Prefix each line with 1. 2. 3.",
                new Tool.In[]{Gen.txt(), new Tool.In("格式", "格式", "Format", "1. / 1) / ①", "1. / 1) / ①", "1. / 1) / ①", false)},
                (c, in) -> {
                    String f = Gen.s(in, 1).trim();
                    String[] ls = lines(Gen.s(in, 0));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < ls.length; i++) {
                        if (i > 0) sb.append('\n');
                        if (f.startsWith("1)")) sb.append(i + 1).append(") ");
                        else if (f.startsWith("①")) sb.append("①②③④⑤⑥⑦⑧⑨⑩".charAt(Math.min(9, i))).append(' ');
                        else sb.append(i + 1).append(". ");
                        sb.append(ls[i]);
                    }
                    return sb.toString();
                });
        t("dash.lines", "行首加短横", "行首加短橫", "Bullet the lines",
                "每行前面加「- 」，直接变成清单。", "每行前面加「- 」，直接變成清單。", "Turn every line into a dash bullet.", (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (String x : lines(Gen.s(in, 0))) {
                        if (x.trim().isEmpty()) continue;
                        if (sb.length() > 0) sb.append('\n');
                        sb.append("- ").append(x);
                    }
                    if (sb.length() == 0) throw new IllegalArgumentException("empty");
                    return sb.toString();
                });
        t("drop.blank", "删掉空行", "刪掉空行", "Remove blank lines",
                "去掉所有内容为空白或只有空格的行。", "去掉所有內容為空白或只有空格的行。", "Drop lines that are empty or whitespace only.", (c, in) -> {
            List<String> out = new ArrayList<>();
            for (String l : lines(Gen.s(in, 0))) if (!l.trim().isEmpty()) out.add(l);
            return Kit.join(out, "\n");
        });
        t("join.lines", "多行合成一行", "多行合成一行", "Join lines",
                "用空格把所有行合成一段。", "用空格把所有行合成一段。", "Join every line into one paragraph with spaces.", (c, in) -> {
            List<String> out = new ArrayList<>();
            for (String l : lines(Gen.s(in, 0))) if (!l.trim().isEmpty()) out.add(l.trim());
            return Kit.join(out, " ");
        });
        t2("split.to", "按分隔符拆行", "按分隔符拆行", "Split into lines",
                "按逗号、分号等拆成多行。", "按逗號、分號等拆成多行。", "Split on a delimiter into lines.",
                new Tool.In[]{Gen.txt(), new Tool.In("分隔符", "分隔符", "Delimiter", "例如 , 或 |", "例如 , 或 |", "e.g. , or |", false)},
                (c, in) -> {
                    String d = Gen.d(in, 1);
                    String[] parts = Gen.s(in, 0).split(java.util.regex.Pattern.quote(d));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < parts.length; i++) {
                        if (i > 0) sb.append('\n');
                        sb.append(parts[i].trim());
                    }
                    return sb.toString();
                });
        t("uniq.lines", "行去重", "列去重", "Unique lines",
                "保留第一次出现的顺序，去掉重复行。", "保留第一次出現的順序，去掉重複列。", "Keep first occurrences, drop duplicate lines.", (c, in) -> {
            List<String> out = new ArrayList<>();
            java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
            for (String l : lines(Gen.s(in, 0))) if (seen.add(l)) out.add(l);
            return Kit.join(out, "\n");
        });
        t("rev.lines", "行逆序", "列反轉", "Reverse lines",
                "把最后一行放到最前。", "把最後一行放到最前。", "Put the last line first.", (c, in) -> {
            List<String> l = new ArrayList<>(Arrays.asList(lines(Gen.s(in, 0))));
            Collections.reverse(l);
            return Kit.join(l, "\n");
        });
        t("sort.lines", "行排序", "列排序", "Sort lines",
                "按字典序排，中文按编码顺序。", "按字典序排，中文按編碼順序。", "Sort lines lexicographically.", (c, in) -> {
            List<String> l = new ArrayList<>(Arrays.asList(lines(Gen.s(in, 0))));
            Collections.sort(l);
            return Kit.join(l, "\n");
        });
        t("sort.len", "按长度排行", "按長度排行", "Sort by length",
                "短行在前，长行在后。", "短列在前，長列在後。", "Shortest line first.", (c, in) -> {
            List<String> l = new ArrayList<>(Arrays.asList(lines(Gen.s(in, 0))));
            Collections.sort(l, (a, b) -> a.length() - b.length());
            return Kit.join(l, "\n");
        });
        t("shuffle.lines", "打乱行顺序", "打亂列順序", "Shuffle lines",
                "随机打乱，抽签或点名时用。", "隨機打亂，抽籤或點名時用。", "Shuffle lines randomly for draws.", (c, in) -> {
            List<String> l = new ArrayList<>(Arrays.asList(lines(Gen.s(in, 0))));
            Collections.shuffle(l, new java.util.Random());
            return Kit.join(l, "\n");
        });
        t("trim.lines", "每行去首尾空格", "每列去首尾空白", "Trim each line",
                "只去掉每行两端的空白，不影响行内。", "只去掉每列兩端的空白，不影響行內。", "Trim both ends of every line.", (c, in) -> {
            String[] ls = lines(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ls.length; i++) {
                if (i > 0) sb.append('\n');
                sb.append(ls[i].trim());
            }
            return sb.toString();
        });
        t("indent", "整段缩进", "整段縮排", "Indent all lines",
                "每行前面加两个全角空格。", "每列前面加兩個全形空格。", "Add two ideographic spaces to every line.", (c, in) -> {
            String[] ls = lines(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ls.length; i++) {
                if (i > 0) sb.append('\n');
                sb.append("　　").append(ls[i]);
            }
            return sb.toString();
        });
        t("tab2sp", "制表符转空格", "定位字元轉空格", "Tabs to spaces",
                "一个 Tab 换成四个空格。", "一個 Tab 換成四個空格。", "Turn each tab into four spaces.", (c, in) -> Gen.s(in, 0).replace("\t", "    "));
        t("squeeze", "压缩连续空格", "壓縮連續空白", "Squeeze spaces",
                "多个空格或 Tab 压成一个。", "多個空白或 Tab 壓成一個。", "Collapse runs of spaces and tabs into one.", (c, in) ->
                Gen.s(in, 0).replaceAll("[ \\t]{2,}", " "));
        t("full2half", "全角转半角", "全形轉半形", "Full-width to half-width",
                "把全角字母数字和标点换成半角。", "把全形字母數字和標點換成半形。", "Turn full-width characters into half-width.", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (char ch : Gen.s(in, 0).toCharArray()) {
                if (ch >= 0xFF01 && ch <= 0xFF5E) sb.append((char) (ch - 0xFEE0));
                else if (ch == 0x3000) sb.append(' ');
                else sb.append(ch);
            }
            return sb.toString();
        });
        t("half2full", "半角转全角", "半形轉全形", "Half-width to full-width",
                "把英文字母和数字换成全角，排版对齐时用。", "把英文字母和數字換成全形，排版對齊時用。", "Turn ASCII letters and digits into full-width.", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (char ch : Gen.s(in, 0).toCharArray()) {
                if (ch >= 0x21 && ch <= 0x7E) sb.append((char) (ch + 0xFEE0));
                else if (ch == ' ') sb.append((char) 0x3000);
                else sb.append(ch);
            }
            return sb.toString();
        });
        t("punc2half", "中文标点转英文", "中文標點轉英文", "Chinese punctuation to ASCII",
                "把，。！？：；（）换成 , . ! ? : ; ( )。", "把，。！？：；（）換成 , . ! ? : ; ( )。", "Swap Chinese punctuation for ASCII punctuation.", (c, in) -> {
            String s = Gen.s(in, 0);
            String[][] map = {{"，", ","}, {"。", "."}, {"！", "!"}, {"？", "?"}, {"：", ":"}, {"；", ";"},
                    {"（", "("}, {"）", ")"}, {"“", "\""}, {"”", "\""}, {"‘", "'"}, {"’", "'"}, {"、", ","}};
            for (String[] m : map) s = s.replace(m[0], m[1]);
            return s;
        });
        t("get.nums", "提取所有数字", "提取所有數字", "Extract numbers",
                "把文本里的数字一个个拎出来，每行一个。", "把文字裡的數字一個個拎出來，每列一個。", "Pull every number out, one per line.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("-?\\d+(\\.\\d+)?").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group());
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("get.mail", "提取邮箱地址", "提取電子郵件", "Extract emails",
                "从一段文字里找出所有邮箱。", "從一段文字裡找出所有電子郵件。", "Find every email address in the text.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group());
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("get.url", "提取网址", "提取網址", "Extract URLs",
                "抓出文本里的 http 或 https 链接。", "抓出文字裡的 http 或 https 連結。", "Pull out http and https links.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group());
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("get.phone", "提取手机号", "提取手機號", "Extract phone numbers",
                "抓出大陆 11 位手机号。", "抓出大陸 11 位手機號。", "Find mainland 11-digit mobile numbers.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("1[3-9]\\d{9}").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group());
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("get.hash", "提取话题标签", "提取話題標籤", "Extract hashtags",
                "抓出 #后面的话题词。", "抓出 #後面的話題詞。", "Pull out hashtag words.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("#([\\p{L}\\p{N}_]+)").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group(1));
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("get.at", "提取 @ 提及", "提取 @ 提及", "Extract mentions",
                "抓出 @后面的名字。", "抓出 @後面的名字。", "Pull out @mentions.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("@([\\w\\u4e00-\\u9fa5]+)").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group(1));
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("get.brackets", "提取括号内容", "提取括號內容", "Text in brackets",
                "把圆括号里的内容逐个取出。", "把圓括號裡的內容逐個取出。", "Take out everything inside round brackets.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("[（(]([^（()）]*)[)）]").matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group(1));
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("brackets.check", "括号配对检查", "括號配對檢查", "Bracket balance",
                "检查圆括号、方括号、花括号是否成对，给出第一个出错位置。", "檢查圓括號、方括號、花括號是否成對，給出第一個出錯位置。",
                "Check that brackets pair up and report the first bad position.", (c, in) -> {
            String s = Gen.s(in, 0);
            java.util.ArrayDeque<Character> st = new java.util.ArrayDeque<>();
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch == '(' || ch == '[' || ch == '{') st.push(ch);
                else if (ch == ')' || ch == ']' || ch == '}') {
                    char want = ch == ')' ? '(' : ch == ']' ? '[' : '{';
                    if (st.isEmpty() || st.pop() != want) throw new IllegalArgumentException("index:" + (i + 1));
                }
            }
            if (!st.isEmpty()) throw new IllegalArgumentException("index:end");
            return L.t(c, "括号全部配对", "括號全部配對", "All brackets are balanced");
        });
        t("quote.fix", "统一引号", "統一引號", "Normalise quotes",
                "把各种直引号统一成中文引号“”。", "把各種直引號統一成中文引號“”。", "Turn straight quotes into Chinese quotes.", (c, in) -> {
            String s = Gen.s(in, 0);
            StringBuilder sb = new StringBuilder();
            boolean open = true;
            for (char ch : s.toCharArray()) {
                if (ch == '"') {
                    sb.append(open ? '“' : '”');
                    open = !open;
                } else sb.append(ch);
            }
            return sb.toString();
        });
        t("cjk.space", "中英之间加空格", "中英之間加空格", "Space between CJK and Latin",
                "排版时中英文之间留一个空格，看起来更松。", "排版時中英文之間留一個空格，看起來更鬆。", "Insert a space between Chinese characters and Latin words.", (c, in) ->
                Gen.s(in, 0).replaceAll("([\\u4e00-\\u9fa5])([A-Za-z0-9])", "$1 $2")
                        .replaceAll("([A-Za-z0-9])([\\u4e00-\\u9fa5])", "$1 $2"));
        t("zero.width", "清除零宽字符", "清除零寬字元", "Strip zero-width characters",
                "去掉从网页复制时带进来的不可见字符。", "去掉從網頁複製時帶進來的不可見字元。", "Remove invisible characters copied from web pages.", (c, in) ->
                Gen.s(in, 0).replaceAll("[\\u200B-\\u200F\\uFEFF\\u2060]", ""));
        t2("freq.char", "字符出现次数", "字元出現次數", "Character frequency",
                "统计每个字符出现几次，从多到少。", "統計每個字元出現幾次，從多到少。", "Count each character, most frequent first.",
                new Tool.In[]{Gen.txt(), new Tool.In("只要前几名", "只要前幾名", "Top N", "例如 10", "例如 10", "e.g. 10", false)},
                (c, in) -> {
                    Map<Character, Integer> m = new HashMap<>();
                    for (char ch : Gen.s(in, 0).toCharArray()) {
                        if (ch == '\n' || ch == '\r') continue;
                        m.put(ch, m.containsKey(ch) ? m.get(ch) + 1 : 1);
                    }
                    List<Map.Entry<Character, Integer>> l = new ArrayList<>(m.entrySet());
                    l.sort((a, b) -> b.getValue() - a.getValue());
                    int top = in.length > 1 && !Gen.s(in, 1).trim().isEmpty() ? (int) Gen.n(in, 1) : 10;
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < Math.min(top, l.size()); i++) {
                        sb.append(i > 0 ? "\n" : "").append(l.get(i).getKey()).append(" × ").append(l.get(i).getValue());
                    }
                    return sb.toString();
                });
        t("freq.word", "词频统计", "詞頻統計", "Word frequency",
                "按空格和标点分词，统计出现最多的词。", "按空格和標點分詞，統計出現最多的詞。", "Split on spaces and punctuation, count the top words.", (c, in) -> {
            String[] w = Gen.s(in, 0).toLowerCase(Locale.ROOT).split("[\\s\\p{Punct}，。！？、；：“”‘’（）]+");
            Map<String, Integer> m = new HashMap<>();
            for (String x : w) if (!x.isEmpty()) m.put(x, m.containsKey(x) ? m.get(x) + 1 : 1);
            List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
            l.sort((a, b) -> b.getValue() - a.getValue());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(20, l.size()); i++) {
                sb.append(i > 0 ? "\n" : "").append(l.get(i).getKey()).append(" × ").append(l.get(i).getValue());
            }
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        t("camel", "驼峰转下划线", "駝峰轉底線", "camelCase to snake_case",
                "myVarName → my_var_name。", "myVarName → my_var_name。", "myVarName to my_var_name.", (c, in) ->
                Gen.d(in, 0).replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT));
        t("snake", "下划线转驼峰", "底線轉駝峰", "snake_case to camelCase",
                "my_var_name → myVarName。", "my_var_name → myVarName。", "my_var_name to myVarName.", (c, in) -> {
            String[] p = Gen.d(in, 0).toLowerCase(Locale.ROOT).split("[_\\-\\s]+");
            StringBuilder sb = new StringBuilder(p[0]);
            for (int i = 1; i < p.length; i++) {
                if (p[i].isEmpty()) continue;
                sb.append(Character.toUpperCase(p[i].charAt(0))).append(p[i].substring(1));
            }
            return sb.toString();
        });
        t("kebab", "驼峰转连字符", "駝峰轉連字號", "camelCase to kebab-case",
                "myVarName → my-var-name，适合 URL。", "myVarName → my-var-name，適合 URL。", "myVarName to my-var-name, good for URLs.", (c, in) ->
                Gen.d(in, 0).replaceAll("([a-z0-9])([A-Z])", "$1-$2").replace('_', '-').toLowerCase(Locale.ROOT));
        t("pascal", "下划线转帕斯卡", "底線轉帕斯卡", "snake_case to PascalCase",
                "my_var_name → MyVarName，类名常用。", "my_var_name → MyVarName，類名常用。", "my_var_name to MyVarName, the usual class naming.", (c, in) -> {
            String[] p = Gen.d(in, 0).toLowerCase(Locale.ROOT).split("[_\\-\\s]+");
            StringBuilder sb = new StringBuilder();
            for (String x : p) if (!x.isEmpty()) sb.append(Character.toUpperCase(x.charAt(0))).append(x.substring(1));
            return sb.toString();
        });
        t("byte.len", "按字节算长度", "按位元組算長度", "Length in bytes",
                "UTF-8 编码后占多少字节，数据库字段够不够用看这个。", "UTF-8 編碼後佔多少位元組，資料庫欄位夠不夠用看這個。",
                "How many bytes the text takes in UTF-8.", (c, in) -> {
                    byte[] raw = Gen.s(in, 0).getBytes(java.nio.charset.Charset.forName("UTF-8"));
                    return raw.length + " B";
                });
        t2("ellipsis", "中间省略", "中間省略", "Ellipsis in the middle",
                "长文本只保留开头和结尾，中间用省略号。", "長文字只保留開頭和結尾，中間用省略號。",
                "Keep the head and tail, put an ellipsis in between.",
                new Tool.In[]{Gen.txt(), new Tool.In("保留首尾字数", "保留首尾字數", "Chars at each end", "例如 10", "例如 10", "e.g. 10", false)},
                (c, in) -> {
                    String s = Gen.s(in, 0);
                    int k = (int) Gen.n(in, 1);
                    if (k < 0) throw new IllegalArgumentException("range");
                    if (s.length() <= k * 2) return s;
                    return s.substring(0, k) + "…" + s.substring(s.length() - k);
                });
        t2("chunk", "按字数分块", "按字數分塊", "Chunk by length",
                "每 N 个字切成一段，发长消息时用。", "每 N 個字切成一段，發長訊息時用。", "Split into chunks of N characters.",
                new Tool.In[]{Gen.txt(), new Tool.In("每块字数", "每塊字數", "Chunk size", "例如 20", "例如 20", "e.g. 20", false)},
                (c, in) -> {
                    String s = Gen.s(in, 0);
                    int n = (int) Gen.n(in, 1);
                    if (n <= 0) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < s.length(); i += n) {
                        if (i > 0) sb.append("\n\n");
                        sb.append(s, i, Math.min(s.length(), i + n));
                    }
                    return sb.toString();
                });
        t2("pad", "补位到指定宽度", "補位到指定寬度", "Pad to width",
                "用空格或指定字符把文本补到固定长度。", "用空白或指定字元把文字補到固定長度。", "Pad text to a fixed width.",
                new Tool.In[]{Gen.txt(), new Tool.In("宽度", "寬度", "Width", "例如 10", "例如 10", "e.g. 10", false),
                        new Tool.In("填充字符", "填充字元", "Fill", "例如 0", "例如 0", "e.g. 0", false)},
                (c, in) -> {
                    String s = Gen.s(in, 0);
                    int w = (int) Gen.n(in, 1);
                    String f = Gen.s(in, 2).isEmpty() ? " " : Gen.s(in, 2);
                    StringBuilder sb = new StringBuilder(s);
                    while (sb.length() < w) sb.append(f);
                    return sb.toString();
                });
        t2("repeat", "重复文本", "重複文字", "Repeat text",
                "把一段话复制 N 遍。", "把一段話複製 N 遍。", "Repeat the text N times.",
                new Tool.In[]{Gen.txt(), new Tool.In("次数", "次數", "Times", "例如 3", "例如 3", "e.g. 3", false)},
                (c, in) -> {
                    int n = (int) Gen.n(in, 1);
                    if (n < 1 || n > 200) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < n; i++) sb.append(Gen.s(in, 0));
                    return sb.toString();
                });
        t2("wrap", "前后加包裹", "前後加包裹", "Wrap text",
                "在文本前后各加一段，比如加引号或标签。", "在文字前後各加一段，例如加引號或標籤。", "Put something before and after the text.",
                new Tool.In[]{Gen.txt(), new Tool.In("前面加", "前面加", "Before", "例如 「", "例如 「", "e.g. \"", false),
                        new Tool.In("后面加", "後面加", "After", "例如 」", "例如 」", "e.g. \"", false)},
                (c, in) -> Gen.s(in, 1) + Gen.s(in, 0) + Gen.s(in, 2));
        t2("replace", "查找替换", "尋找取代", "Find and replace",
                "把文本里的所有 A 换成 B。", "把文字裡的所有 A 換成 B。", "Replace every A with B.",
                new Tool.In[]{Gen.txt(), new Tool.In("查找", "尋找", "Find", "要替换的内容", "要取代的內容", "What to find", false),
                        new Tool.In("替换为", "取代為", "Replace with", "留空表示删除", "留空表示刪除", "Empty deletes it", false)},
                (c, in) -> Gen.s(in, 0).replace(Gen.d(in, 1), Gen.s(in, 2)));
        t2("strip", "删掉指定字符", "刪掉指定字元", "Remove characters",
                "把文本里出现的这些字符全部去掉。", "把文字裡出現的這些字元全部去掉。", "Delete every occurrence of these characters.",
                new Tool.In[]{Gen.txt(), new Tool.In("要删的字符", "要刪的字元", "Characters", "例如 ,.", "例如 ,.", "e.g. ,.", false)},
                (c, in) -> {
                    String kill = Gen.d(in, 1);
                    StringBuilder sb = new StringBuilder();
                    for (char ch : Gen.s(in, 0).toCharArray()) if (kill.indexOf(ch) < 0) sb.append(ch);
                    return sb.toString();
                });
        t("reverse", "字符反转", "字元反轉", "Reverse characters",
                "把整段文字倒着写。", "把整段文字倒著寫。", "Write the whole text backwards.", (c, in) ->
                new StringBuilder(Gen.s(in, 0)).reverse().toString());
        t("rev.words", "词序反转", "詞序反轉", "Reverse word order",
                "词序倒过来，但每个词本身不倒。", "詞序倒過來，但每個詞本身不倒。", "Reverse the order of words, keeping each word intact.", (c, in) -> {
            String[] w = Gen.s(in, 0).trim().split("\\s+");
            List<String> l = new ArrayList<>(Arrays.asList(w));
            Collections.reverse(l);
            return Kit.join(l, " ");
        });
        t("first.sentence", "取第一句", "取第一句", "First sentence",
                "按句号问号感叹号切，只留第一句。", "按句號問號驚嘆號切，只留第一句。", "Keep only the first sentence.", (c, in) -> {
            String s = Gen.s(in, 0).trim();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^[^。！？.!?]*[。！？.!?]?").matcher(s);
            if (!m.find()) throw new IllegalArgumentException("none");
            String out = m.group().trim();
            if (out.isEmpty()) throw new IllegalArgumentException("none");
            return out;
        });
        t2("extract", "取指定区间", "取指定區間", "Slice",
                "从第几个字取到第几个字。", "從第幾個字取到第幾個字。", "Take characters from index A to B.",
                new Tool.In[]{Gen.txt(), new Tool.In("起始（从 1 开始）", "起始（從 1 開始）", "Start (1-based)", "例如 3", "例如 3", "e.g. 3", false),
                        new Tool.In("结束（含）", "結束（含）", "End (inclusive)", "例如 10", "例如 10", "e.g. 10", false)},
                (c, in) -> {
                    String s = Gen.s(in, 0);
                    int a = (int) Gen.n(in, 1), b = (int) Gen.n(in, 2);
                    if (a < 1 || b < a) throw new IllegalArgumentException("range");
                    if (a > s.length()) return "";
                    return s.substring(a - 1, Math.min(s.length(), b));
                });
        t2("between", "取标记之间", "取標記之間", "Between markers",
                "取出两个标记中间的内容。", "取出兩個標記中間的內容。", "Take what sits between two markers.",
                new Tool.In[]{Gen.txt(), new Tool.In("开始标记", "開始標記", "Start marker", "例如 <title>", "例如 <title>", "e.g. <title>", false),
                        new Tool.In("结束标记", "結束標記", "End marker", "例如 </title>", "例如 </title>", "e.g. </title>", false)},
                (c, in) -> {
                    String s = Gen.s(in, 0), a = Gen.d(in, 1), b = Gen.d(in, 2);
                    int i = s.indexOf(a);
                    if (i < 0) throw new IllegalArgumentException("start");
                    int j = s.indexOf(b, i + a.length());
                    if (j < 0) throw new IllegalArgumentException("end");
                    return s.substring(i + a.length(), j);
                });
        t("dedent", "去掉公共缩进", "去掉共同縮排", "Dedent",
                "把代码块左侧同样的空格去掉。", "把程式碼區塊左側同樣的空格去掉。", "Remove the shared leading indent.", (c, in) -> {
            String[] ls = lines(Gen.s(in, 0));
            int min = Integer.MAX_VALUE;
            for (String l : ls) {
                if (l.trim().isEmpty()) continue;
                int k = 0;
                while (k < l.length() && (l.charAt(k) == ' ' || l.charAt(k) == '\t')) k++;
                min = Math.min(min, k);
            }
            if (min == Integer.MAX_VALUE || min == 0) return Gen.s(in, 0);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ls.length; i++) {
                if (i > 0) sb.append('\n');
                sb.append(ls[i].length() >= min ? ls[i].substring(min) : ls[i].trim());
            }
            return sb.toString();
        });
        t("csv.line", "逗号串转行", "逗號串轉列", "Commas to lines",
                "把 a,b,c 拆成一列一行。", "把 a,b,c 拆成一列一行。", "Turn a,b,c into one per line.", (c, in) ->
                Gen.d(in, 0).replace(",", "\n").replace("，", "\n"));
        t("line.join.comma", "行合成逗号串", "列合成逗號串", "Lines to commas",
                "把多行合并成 a, b, c，写 SQL 时用。", "把多列合併成 a, b, c，寫 SQL 時用。", "Merge lines into a, b, c for SQL.", (c, in) -> {
            List<String> l = new ArrayList<>();
            for (String x : lines(Gen.s(in, 0))) if (!x.trim().isEmpty()) l.add(x.trim());
            return Kit.join(l, ", ");
        });
        t("sql.in", "行转 SQL IN 列表", "列轉 SQL IN 列表", "Lines to SQL IN",
                "多行变成 'a', 'b'，直接贴进 IN (...)。", "多列變成 'a', 'b'，直接貼進 IN (...)。", "Turn lines into 'a', 'b' for an IN list.", (c, in) -> {
            List<String> out = new ArrayList<>();
            for (String x : lines(Gen.s(in, 0))) {
                if (x.trim().isEmpty()) continue;
                out.add("'" + x.trim().replace("'", "''") + "'");
            }
            if (out.isEmpty()) throw new IllegalArgumentException("empty");
            return "(" + Kit.join(out, ", ") + ")";
        });
        t("md.list", "行转 Markdown 列表", "列轉 Markdown 清單", "Lines to Markdown list",
                "每行变成 - 项目。", "每列變成 - 項目。", "Turn each line into a dash item.", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (String x : lines(Gen.s(in, 0))) {
                if (x.trim().isEmpty()) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append("- ").append(x.trim());
            }
            if (sb.length() == 0) throw new IllegalArgumentException("empty");
            return sb.toString();
        });
        t("md.quote", "行转引用块", "列轉引用區塊", "Lines to blockquote",
                "每行前面加 > 。", "每列前面加 > 。", "Prefix every line with > .", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (String x : lines(Gen.s(in, 0))) {
                if (sb.length() > 0) sb.append('\n');
                sb.append("> ").append(x);
            }
            return sb.toString();
        });
        t2("wrap.width", "按宽度折行", "按寬度折行", "Wrap by width",
                "每行最多 N 个字，自动断开。", "每列最多 N 個字，自動斷開。", "Break the text so no line is longer than N characters.",
                new Tool.In[]{Gen.txt(), new Tool.In("每行字数", "每列字數", "Width", "例如 30", "例如 30", "e.g. 30", false)},
                (c, in) -> {
                    String s = Gen.s(in, 0);
                    int n = (int) Gen.n(in, 1);
                    if (n < 2) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    int count = 0;
                    for (char ch : s.toCharArray()) {
                        if (ch == '\n') { sb.append('\n'); count = 0; continue; }
                        if (count >= n) { sb.append('\n'); count = 0; }
                        sb.append(ch);
                        count++;
                    }
                    return sb.toString();
                });
        t("caps.first", "每句首字母大写", "每句首字母大寫", "Capitalise sentences",
                "按句号问号感叹号分段，每段首字母大写。", "按句號問號驚嘆號分段，每段首字母大寫。", "Capitalise the first letter of each sentence.", (c, in) -> {
            String s = Gen.s(in, 0).toLowerCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder();
            boolean up = true;
            for (char ch : s.toCharArray()) {
                if (up && Character.isLetter(ch)) { sb.append(Character.toUpperCase(ch)); up = false; }
                else { sb.append(ch); if (ch == '.' || ch == '!' || ch == '?' || ch == '。' || ch == '！' || ch == '？') up = true; }
            }
            return sb.toString();
        });
        t("cn.count", "中文标点统计", "中文標點統計", "Chinese punctuation count",
                "数一数逗号句号等标点各用了多少。", "數一數逗號句號等標點各用了多少。", "Count each Chinese punctuation mark.", (c, in) -> {
            String s = Gen.s(in, 0);
            String ps = "，。！？；：、（）“”‘’《》…—";
            StringBuilder sb = new StringBuilder();
            for (char ch : ps.toCharArray()) {
                int n = 0;
                for (char x : s.toCharArray()) if (x == ch) n++;
                if (n > 0) sb.append(sb.length() > 0 ? "  " : "").append(ch).append("×").append(n);
            }
            if (sb.length() == 0) return L.t(c, "没有中文标点", "沒有中文標點", "No Chinese punctuation");
            return sb.toString();
        });
        t("read.time", "预计阅读时长", "預計閱讀時長", "Reading time",
                "按每分钟 400 字估算读完要多久。", "按每分鐘 400 字估算讀完要多久。", "Estimate reading time at 400 characters per minute.", (c, in) -> {
            int n = Gen.s(in, 0).replaceAll("\\s", "").length();
            double min = n / 400.0;
            return (min < 1 ? L.t(c, "不到 1 分钟", "不到 1 分鐘", "Under a minute")
                    : Math.round(min) + L.t(c, " 分钟", " 分鐘", " min")) + "（" + n + L.t(c, " 字）", " 字）", " chars)");
        });
        t("bigram", "文本指纹", "文字指紋", "Text fingerprint",
                "取相邻两字组合的前 8 组，用来粗略比对两段文字。", "取相鄰兩字組合的前 8 組，用來粗略比對兩段文字。",
                "Take the first eight character bigrams as a rough fingerprint.", (c, in) -> {
            String s = Gen.s(in, 0).replaceAll("\\s", "");
            if (s.length() < 2) throw new IllegalArgumentException("short");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i + 1 < s.length() && i < 8; i++) {
                if (i > 0) sb.append(' ');
                sb.append(s, i, i + 2);
            }
            return sb.toString();
        });
        t("vowel", "元音统计", "元音統計", "Vowel count",
                "数一数英文里 aeiou 各有多少。", "數一數英文裡 aeiou 各有多少。", "Count a, e, i, o and u in the text.", (c, in) -> {
            String s = Gen.s(in, 0).toLowerCase(Locale.ROOT);
            int[] n = new int[5];
            for (char ch : s.toCharArray()) {
                int i = "aeiou".indexOf(ch);
                if (i >= 0) n[i]++;
            }
            return "a=" + n[0] + "  e=" + n[1] + "  i=" + n[2] + "  o=" + n[3] + "  u=" + n[4];
        });
        t("case.check", "判断大小写风格", "判斷大小寫風格", "Detect case style",
                "看看这段变量名是驼峰、蛇形还是全大写。", "看看這段變數名是駝峰、蛇形還是全大寫。", "Guess whether the identifier is camel, snake or constant.", (c, in) -> {
            String s = Gen.d(in, 0);
            if (s.matches("[A-Z0-9_]+")) return "CONSTANT_CASE";
            if (s.contains("_")) return "snake_case";
            if (s.contains("-")) return "kebab-case";
            if (s.matches("[a-z][A-Za-z0-9]*")) return s.matches(".*[A-Z].*") ? "camelCase" : "lowercase";
            if (s.matches("[A-Z][A-Za-z0-9]*")) return "PascalCase";
            return "mixed";
        });
        t("paren.pairs", "括号内文字移出", "括號內文字移出", "Move bracket text out",
                "把括号内容改成括号后追加，例如「甲（乙）」→「甲乙」。", "把括號內容改成括號後追加，例如「甲（乙）」→「甲乙」。",
                "Append bracket content after the sentence instead of inside.", (c, in) ->
                Gen.s(in, 0).replaceAll("[（(]([^（()）]*)[)）]", "$1"));
        t("space.after", "句号后补空格", "句號後補空格", "Space after period",
                "英文写作时句号后统一留一个空格。", "英文寫作時句號後統一留一個空格。", "Ensure one space after each period.", (c, in) ->
                Gen.s(in, 0).replaceAll("\\.(?!\\s|$)", ". "));
        t("dup.words", "找重复的词", "找重複的詞", "Repeated words",
                "找出出现两次以上的词。", "找出出現兩次以上的詞。", "List words that appear more than once.", (c, in) -> {
            String[] w = Gen.s(in, 0).toLowerCase(Locale.ROOT).split("[\\s\\p{Punct}，。！？、；：]+");
            TreeMap<String, Integer> m = new TreeMap<>();
            for (String x : w) if (!x.isEmpty()) m.put(x, m.containsKey(x) ? m.get(x) + 1 : 1);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Integer> e : m.entrySet()) {
                if (e.getValue() > 1) sb.append(sb.length() > 0 ? "\n" : "").append(e.getKey()).append(" × ").append(e.getValue());
            }
            if (sb.length() == 0) return L.t(c, "没有重复词", "沒有重複詞", "No repeated words");
            return sb.toString();
        });
        t("pad.zero", "数字补零", "數字補零", "Zero pad",
                "把 7 补成 007，固定宽度。", "把 7 補成 007，固定寬度。", "Pad 7 into 007 with a fixed width.", (c, in) -> {
                    String s = Gen.d(in, 0);
                    int w = s.length() < 3 ? 3 : s.length();
                    return String.format(Locale.US, "%0" + w + "d", Long.parseLong(s));
                });
    }

    private static void devs() {
        dev("json.java", "JSON 转 Java 字段", "JSON 轉 Java 欄位", "JSON to Java fields",
                "按 JSON 结构生成 private 字段声明。", "按 JSON 結構產生 private 欄位宣告。", "Generate private Java fields from JSON keys.", (c, in) -> {
            JSONObject o = new JSONObject(Gen.d(in, 0));
            StringBuilder sb = new StringBuilder();
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                Object v = o.get(k);
                String type = v instanceof Integer || v instanceof Long ? "long"
                        : v instanceof Double || v instanceof Float ? "double"
                        : v instanceof Boolean ? "boolean"
                        : v instanceof JSONArray ? "List<Object>"
                        : v instanceof JSONObject ? "Object" : "String";
                sb.append("private ").append(type).append(' ').append(k).append(";\n");
            }
            return sb.toString().trim();
        });
        dev("json.ts", "JSON 转 TypeScript 接口", "JSON 轉 TypeScript 介面", "JSON to TypeScript",
                "生成 interface，嵌套对象顺手展开。", "產生 interface，巢狀物件順手展開。", "Generate a TypeScript interface, nested objects included.", (c, in) -> {
            JSONObject o = new JSONObject(Gen.d(in, 0));
            return "export interface Root {\n" + tsBody(o, "  ") + "}";
        });
        dev("json.go", "JSON 转 Go 结构体", "JSON 轉 Go 結構體", "JSON to Go struct",
                "生成带 json tag 的结构体。", "產生帶 json tag 的結構體。", "Generate a struct with json tags.", (c, in) -> {
            JSONObject o = new JSONObject(Gen.d(in, 0));
            StringBuilder sb = new StringBuilder("type Root struct {\n");
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                Object v = o.get(k);
                String type = v instanceof Integer || v instanceof Long ? "int64"
                        : v instanceof Double || v instanceof Float ? "float64"
                        : v instanceof Boolean ? "bool"
                        : v instanceof JSONArray ? "[]interface{}"
                        : v instanceof JSONObject ? "map[string]interface{}" : "string";
                String name = Character.toUpperCase(k.charAt(0)) + k.substring(1);
                sb.append("\t").append(name).append(" ").append(type).append(" `json:\"").append(k).append("\"`\n");
            }
            return sb.append("}").toString();
        });
        dev("json.yaml", "JSON 转 YAML", "JSON 轉 YAML", "JSON to YAML",
                "缩进两格的简单 YAML，配置够用。", "縮排兩格的簡單 YAML，設定夠用。", "Two-space YAML, enough for configs.", (c, in) ->
                toYaml(new JSONObject(Gen.d(in, 0)), 0).trim());
        dev("json.sort", "JSON 键排序", "JSON 鍵排序", "Sort JSON keys",
                "把对象里的键按字母顺序重排，方便比对。", "把物件裡的鍵按字母順序重排，方便比對。", "Reorder object keys alphabetically for diffing.", (c, in) -> {
                    JSONObject o = new JSONObject(Gen.d(in, 0));
                    Object sorted = sortJson(o);
                    return sorted instanceof JSONObject
                            ? ((JSONObject) sorted).toString(2) : sorted.toString();
                });
        dev("json.keys", "JSON 所有键", "JSON 所有鍵", "All JSON keys",
                "递归列出所有键的路径。", "遞迴列出所有鍵的路徑。", "List every key path recursively.", (c, in) -> {
            List<String> out = new ArrayList<>();
            walkKeys(new JSONObject(Gen.d(in, 0)), "", out);
            if (out.isEmpty()) throw new IllegalArgumentException("empty");
            return Kit.join(out, "\n");
        });
        dev2("json.depth", "JSON 最大深度", "JSON 最大深度", "JSON depth",
                "看看这个 JSON 嵌套了几层。", "看看這個 JSON 巢狀了幾層。", "How deeply the JSON nests.",
                new Tool.In[]{Gen.txt()}, (c, in) -> String.valueOf(depth(new JSONObject(Gen.d(in, 0)))));
        dev("xml.mini", "XML 压缩成一行", "XML 壓成一行", "Minify XML",
                "去掉标签之间的空白和换行。", "去掉標籤之間的空白和換行。", "Strip whitespace between tags.", (c, in) ->
                Gen.d(in, 0).replaceAll(">\\s+<", "><").trim());
        dev("html.text", "HTML 去标签", "HTML 去標籤", "Strip HTML tags",
                "把网页片段变成纯文字，顺手解几个实体。", "把網頁片段變成純文字，順手解幾個實體。", "Turn an HTML snippet into plain text.", (c, in) ->
                Gen.s(in, 0).replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "")
                        .replaceAll("<[^>]+>", "").replace("&nbsp;", " ").replace("&amp;", "&")
                        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                        .replaceAll("\\n{3,}", "\n\n").trim());
        dev("html.links", "列出所有链接", "列出所有連結", "List links",
                "把 href 和 src 都揪出来。", "把 href 和 src 都揪出來。", "Pull every href and src out.", (c, in) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?:href|src)\\s*=\\s*[\"']([^\"']+)[\"']", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(Gen.s(in, 0));
            StringBuilder sb = new StringBuilder();
            while (m.find()) sb.append(sb.length() > 0 ? "\n" : "").append(m.group(1));
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString();
        });
        dev("md.strip", "Markdown 去标记", "Markdown 去標記", "Strip Markdown",
                "去掉 #、*、` 等符号，留下正文。", "去掉 #、*、` 等符號，留下正文。", "Remove Markdown marks, keep the prose.", (c, in) ->
                Gen.s(in, 0).replaceAll("(?m)^#{1,6}\\s*", "").replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "")
                        .replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
                        .replaceAll("[*_`>]", "").replaceAll("(?m)^\\s*[-+]\\s+", "").trim());
        dev("csv.md", "CSV 转 Markdown 表格", "CSV 轉 Markdown 表格", "CSV to Markdown table",
                "第一行当表头，生成 Markdown 表格。", "第一列當表頭，產生 Markdown 表格。", "First row becomes the header of a Markdown table.", (c, in) -> {
            String[] ls = lines(Gen.d(in, 0));
            List<String[]> rows = new ArrayList<>();
            for (String l : ls) if (!l.trim().isEmpty()) rows.add(l.split(",", -1));
            if (rows.isEmpty()) throw new IllegalArgumentException("empty");
            int cols = rows.get(0).length;
            StringBuilder sb = new StringBuilder("| " + Kit.join(Arrays.asList(rows.get(0)), " | ") + " |\n|");
            for (int i = 0; i < cols; i++) sb.append(" --- |");
            for (int r = 1; r < rows.size(); r++) {
                sb.append("\n| ");
                for (int i = 0; i < cols; i++) {
                    if (i > 0) sb.append(" | ");
                    sb.append(i < rows.get(r).length ? rows.get(r)[i] : "");
                }
                sb.append(" |");
            }
            return sb.toString();
        });
        dev("env.props", "环境变量转属性", "環境變數轉屬性", "Env to properties",
                "把 export KEY=VALUE 整理成 key=value。", "把 export KEY=VALUE 整理成 key=value。", "Turn export lines into key=value pairs.", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (String l : lines(Gen.s(in, 0))) {
                String t = l.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                t = t.replaceFirst("^export\\s+", "");
                if (t.indexOf('=') < 0) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(t);
            }
            if (sb.length() == 0) throw new IllegalArgumentException("empty");
            return sb.toString();
        });
        dev2("regex.test", "正则测试", "正則測試", "Regex test",
                "看正则能不能匹配，命中几处，分组是什么。", "看正則能不能匹配，命中幾處，分組是什麼。", "Check matches and capture groups.",
                new Tool.In[]{Gen.txt(), new Tool.In("正则", "正則", "Pattern", "例如 \\d+", "例如 \\d+", "e.g. \\d+", false)},
                (c, in) -> {
                    java.util.regex.Pattern p = java.util.regex.Pattern.compile(Gen.d(in, 1));
                    java.util.regex.Matcher m = p.matcher(Gen.s(in, 0));
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    while (m.find() && n < 50) {
                        n++;
                        sb.append(n).append(": [").append(m.start()).append(", ").append(m.end()).append("] ").append(m.group());
                        for (int g = 1; g <= m.groupCount(); g++) sb.append("\n    $").append(g).append(" = ").append(m.group(g));
                        sb.append('\n');
                    }
                    if (n == 0) return L.t(c, "没有匹配", "沒有匹配", "No match");
                    return n + L.t(c, " 处匹配\n", " 處匹配\n", " matches\n") + sb;
                });
        dev2("regex.repl", "正则替换", "正則取代", "Regex replace",
                "用正则批量替换，支持 $1 引用分组。", "用正則批次取代，支援 $1 引用分組。", "Replace with regex, $1 works for groups.",
                new Tool.In[]{Gen.txt(), new Tool.In("正则", "正則", "Pattern", "例如 (\\d+) 元", "例如 (\\d+) 元", "e.g. (\\d+) yuan", false),
                        new Tool.In("替换为", "取代為", "Replacement", "例如 $1 CNY", "例如 $1 CNY", "e.g. $1 CNY", false)},
                (c, in) -> Gen.s(in, 0).replaceAll(Gen.d(in, 1), Gen.s(in, 2)));
        dev("semver.cmp", "版本号比较", "版本號比較", "Compare versions",
                "两行写两个版本号，告诉你谁更新。", "兩列寫兩個版本號，告訴你誰更新。", "Two versions on separate lines; tells which is newer.", (c, in) -> {
            String[] ls = lines(Gen.d(in, 0));
            if (ls.length < 2) throw new IllegalArgumentException("need2");
            int r = cmpVersion(ls[0].trim(), ls[1].trim());
            return r == 0 ? L.t(c, "两个版本相同", "兩個版本相同", "Same version")
                    : r > 0 ? ls[0].trim() + L.t(c, " 更新", " 較新", " is newer") : ls[1].trim() + L.t(c, " 更新", " 較新", " is newer");
        });
        dev2("semver.bump", "版本号递增", "版本號遞增", "Bump version",
                "按 major、minor、patch 递增，其余位清零。", "按 major、minor、patch 遞增，其餘位清零。", "Increment major, minor or patch and reset the rest.",
                new Tool.In[]{new Tool.In("版本号", "版本號", "Version", "例如 1.4.0423", "例如 1.4.0423", "e.g. 1.4.0423", false),
                        new Tool.In("递增哪一位", "遞增哪一位", "Which part", "major / minor / patch", "major / minor / patch", "major / minor / patch", false)},
                (c, in) -> {
                    String v = Gen.d(in, 0);
                    String part = Gen.d(in, 1).toLowerCase(Locale.ROOT);
                    String[] p = v.split("\\.");
                    if (p.length < 3) throw new IllegalArgumentException("format");
                    int a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]), d = Integer.parseInt(p[2]);
                    if (part.startsWith("maj")) { a++; b = 0; d = 0; }
                    else if (part.startsWith("min")) { b++; d = 0; }
                    else { d++; }
                    return a + "." + b + "." + String.format(Locale.US, "%04d", d);
                });
        dev("uuid", "生成 UUID v4", "產生 UUID v4", "UUID v4",
                "随机生成一个标准 UUID，每次都不一样。", "隨機產生一個標準 UUID，每次都不一樣。", "A random RFC 4122 UUID.", (c, in) ->
                java.util.UUID.randomUUID().toString());
        dev2("shortid", "生成短 ID", "產生短 ID", "Short id",
                "按指定长度生成字母数字混合的短标识。", "按指定長度產生字母數字混合的短標識。", "A short alphanumeric id of the given length.",
                new Tool.In[]{new Tool.In("长度", "長度", "Length", "例如 8", "例如 8", "e.g. 8", false)},
                (c, in) -> {
                    int n = (int) Gen.n(in, 0);
                    if (n < 1 || n > 64) throw new IllegalArgumentException("range");
                    String pool = "abcdefghijkmnpqrstuvwxyz23456789";
                    java.util.Random r = new java.util.Random();
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < n; i++) sb.append(pool.charAt(r.nextInt(pool.length())));
                    return sb.toString();
                });
        dev("jwt", "JWT 解出内容", "JWT 解出內容", "Decode JWT",
                "把 JWT 的头部和载荷解开，签名不校验。", "把 JWT 的頭部和載荷解開，簽章不驗證。", "Decode a JWT header and payload; the signature is not verified.", (c, in) -> {
            String[] parts = Gen.d(in, 0).split("\\.");
            if (parts.length < 2) throw new IllegalArgumentException("format");
            StringBuilder sb = new StringBuilder();
            String[] names = {"header", "payload"};
            for (int i = 0; i < 2; i++) {
                byte[] raw = Base64.decode(parts[i], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
                sb.append(names[i]).append(":\n").append(new JSONObject(new String(raw, java.nio.charset.Charset.forName("UTF-8"))).toString(2)).append('\n');
            }
            return sb.toString().trim();
        });
        dev("basic.auth", "生成 Basic 认证头", "產生 Basic 認證標頭", "Basic auth header",
                "用户名密码编码成 Authorization 的值。", "使用者名稱密碼編碼成 Authorization 的值。", "Encode a username and password for an Authorization header.", (c, in) -> {
                    String[] p = Gen.d(in, 0).split(":", 2);
                    if (p.length < 2) throw new IllegalArgumentException("format");
                    return "Authorization: Basic " + Base64.encodeToString(
                            (p[0] + ":" + p[1]).getBytes(java.nio.charset.Charset.forName("UTF-8")), Base64.NO_WRAP);
                });
        dev("url.query", "URL 参数拆解", "URL 參數拆解", "Parse query string",
                "把 ?a=1&b=2 拆成一行一个。", "把 ?a=1&b=2 拆成一行一個。", "Split a query string into one pair per line.", (c, in) -> {
            String s = Gen.d(in, 0);
            int q = s.indexOf('?');
            String query = q >= 0 ? s.substring(q + 1) : s;
            StringBuilder sb = new StringBuilder();
            for (String kv : query.split("&")) {
                if (kv.isEmpty()) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(kv.replace("=", " = "));
            }
            if (sb.length() == 0) throw new IllegalArgumentException("empty");
            return sb.toString();
        });
        dev("ts.ms", "毫秒时间戳转秒", "毫秒時間戳轉秒", "Millis to seconds",
                "13 位毫秒戳转成 10 位秒戳。", "13 位毫秒戳轉成 10 位秒戳。", "13-digit milliseconds into 10-digit seconds.", (c, in) -> {
                    long v = (long) Gen.n(in, 0);
                    return String.valueOf(v / 1000);
                });
        dev("ts.iso", "时间戳转 ISO 时间", "時間戳轉 ISO 時間", "Unix to ISO 8601",
                "秒或毫秒都认，自动判断位数。", "秒或毫秒都認，自動判斷位數。", "Accepts seconds or milliseconds and prints ISO 8601.", (c, in) -> {
                    long v = (long) Gen.n(in, 0);
                    if (v < 100000000000L) v *= 1000;
                    java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
                    return f.format(new java.util.Date(v));
                });
        dev("http.code", "HTTP 状态码含义", "HTTP 狀態碼含義", "HTTP status meaning",
                "输入 404 这类状态码，给出中文解释。", "輸入 404 這類狀態碼，給出中文解釋。", "Explain an HTTP status code.", (c, in) -> {
            int v = (int) Gen.n(in, 0);
            String m;
            switch (v) {
                case 200: m = L.t(c, "成功", "成功", "OK"); break;
                case 201: m = L.t(c, "已创建", "已建立", "Created"); break;
                case 204: m = L.t(c, "成功但无内容", "成功但無內容", "No content"); break;
                case 301: m = L.t(c, "永久重定向", "永久重新導向", "Moved permanently"); break;
                case 302: m = L.t(c, "临时重定向", "暫時重新導向", "Found"); break;
                case 304: m = L.t(c, "内容未修改，用缓存", "內容未修改，用快取", "Not modified"); break;
                case 400: m = L.t(c, "请求格式有误", "請求格式有誤", "Bad request"); break;
                case 401: m = L.t(c, "未认证，需要登录", "未認證，需要登入", "Unauthorized"); break;
                case 403: m = L.t(c, "已认证但没权限", "已認證但沒有權限", "Forbidden"); break;
                case 404: m = L.t(c, "找不到资源", "找不到資源", "Not found"); break;
                case 405: m = L.t(c, "方法不允许", "方法不允許", "Method not allowed"); break;
                case 408: m = L.t(c, "请求超时", "請求逾時", "Request timeout"); break;
                case 409: m = L.t(c, "状态冲突", "狀態衝突", "Conflict"); break;
                case 418: m = L.t(c, "我是茶壶", "我是茶壺", "I'm a teapot"); break;
                case 429: m = L.t(c, "请求太频繁，被限流", "請求太頻繁，被限流", "Too many requests"); break;
                case 500: m = L.t(c, "服务器内部错误", "伺服器內部錯誤", "Internal server error"); break;
                case 502: m = L.t(c, "网关收到坏响应", "閘道收到壞回應", "Bad gateway"); break;
                case 503: m = L.t(c, "服务不可用", "服務不可用", "Service unavailable"); break;
                case 504: m = L.t(c, "网关超时", "閘道逾時", "Gateway timeout"); break;
                default: m = v / 100 == 2 ? L.t(c, "成功类", "成功類", "Success")
                        : v / 100 == 3 ? L.t(c, "重定向类", "重新導向類", "Redirection")
                        : v / 100 == 4 ? L.t(c, "客户端错误", "用戶端錯誤", "Client error")
                        : v / 100 == 5 ? L.t(c, "服务端错误", "伺服器端錯誤", "Server error") : L.t(c, "未知", "未知", "Unknown");
            }
            return v + " " + m;
        });
        dev("mime", "扩展名猜类型", "副檔名猜類型", "Extension to MIME",
                "输入文件扩展名，给出常见 MIME 类型。", "輸入副檔名，給出常見 MIME 類型。", "Guess the MIME type from a file extension.", (c, in) -> {
            String e = Gen.d(in, 0).toLowerCase(Locale.ROOT).replace(".", "");
            Map<String, String> m = new HashMap<>();
            m.put("txt", "text/plain"); m.put("html", "text/html"); m.put("css", "text/css");
            m.put("js", "text/javascript"); m.put("json", "application/json"); m.put("xml", "application/xml");
            m.put("png", "image/png"); m.put("jpg", "image/jpeg"); m.put("jpeg", "image/jpeg");
            m.put("gif", "image/gif"); m.put("webp", "image/webp"); m.put("svg", "image/svg+xml");
            m.put("mp3", "audio/mpeg"); m.put("wav", "audio/wav"); m.put("ogg", "audio/ogg");
            m.put("mp4", "video/mp4"); m.put("webm", "video/webm"); m.put("pdf", "application/pdf");
            m.put("zip", "application/zip"); m.put("gz", "application/gzip"); m.put("apk", "application/vnd.android.package-archive");
            m.put("woff2", "font/woff2"); m.put("ttf", "font/ttf"); m.put("csv", "text/csv");
            String v = m.get(e);
            return v == null ? L.t(c, "不认识的扩展名", "不認識的副檔名", "Unknown extension") : v;
        });
        dev("port", "常见端口用途", "常見埠用途", "Common ports",
                "看看 8080、443 这些端口一般是干什么的。", "看看 8080、443 這些埠一般是什麼用途。", "What common ports are usually used for.", (c, in) -> {
            int v = (int) Gen.n(in, 0);
            Map<Integer, String> m = new HashMap<>();
            m.put(21, "FTP"); m.put(22, "SSH"); m.put(23, "Telnet"); m.put(25, "SMTP");
            m.put(53, "DNS"); m.put(80, "HTTP"); m.put(110, "POP3"); m.put(143, "IMAP");
            m.put(443, "HTTPS"); m.put(465, "SMTPS"); m.put(587, "SMTP 提交"); m.put(993, "IMAPS");
            m.put(1433, "SQL Server"); m.put(1521, "Oracle"); m.put(3306, "MySQL"); m.put(5432, "PostgreSQL");
            m.put(6379, "Redis"); m.put(27017, "MongoDB"); m.put(8080, "HTTP 替代端口"); m.put(8443, "HTTPS 替代端口");
            m.put(8888, "常见代理/测试端口"); m.put(9080, "应用服务");
            String s = m.get(v);
            return v + " " + (s == null ? L.t(c, "没有收录", "沒有收錄", "not in the list") : s);
        });
        dev("safe.name", "文件名安全化", "檔名安全化", "Safe file name",
                "把空格和特殊字符换成下划线，避免跨平台出错。", "把空格和特殊字元換成底線，避免跨平台出錯。", "Replace spaces and unsafe characters with underscores.", (c, in) ->
                Gen.d(in, 0).replaceAll("[\\\\/:*?\"<>|\\s]+", "_").replaceAll("_+", "_").replaceAll("^_|_$", ""));
        dev("cmd.quote", "命令行参数加引号", "命令列參數加引號", "Quote for shell",
                "带空格的参数加上双引号，粘贴到终端不会断。", "帶空格的參數加上雙引號，貼到終端機不會斷。", "Wrap arguments with spaces in double quotes.", (c, in) -> {
            String[] parts = Gen.d(in, 0).trim().split("\\s+");
            StringBuilder sb = new StringBuilder();
            for (String x : parts) {
                if (sb.length() > 0) sb.append(' ');
                if (x.matches(".*[\\s\"'$`].*")) sb.append('"').append(x.replace("\"", "\\\"")).append('"');
                else sb.append(x);
            }
            return sb.toString();
        });
        dev("hash.path", "路径转哈希名", "路徑轉雜湊名", "Path to hash name",
                "把文件路径转成短哈希，做缓存名。", "把檔案路徑轉成短雜湊，做快取名。", "Turn a path into a short hash for cache names.", (c, in) ->
                Kit.digest("MD5", Gen.d(in, 0)).substring(0, 16));
        dev("json.array.len", "数组元素个数", "陣列元素個數", "Array length",
                "输入一个 JSON 数组，数一数有几项。", "輸入一個 JSON 陣列，數一數有幾項。", "Count the items in a JSON array.", (c, in) -> {
                    JSONArray a = new JSONArray(Gen.d(in, 0));
                    return String.valueOf(a.length());
                });
        dev("csv.cols", "CSV 列数检查", "CSV 欄數檢查", "CSV column check",
                "检查每行列数是否一致，找出不齐的行。", "檢查每列欄數是否一致，找出不齊的列。", "Check that every row has the same column count.", (c, in) -> {
            String[] ls = lines(Gen.d(in, 0));
            int expect = -1;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ls.length; i++) {
                if (ls[i].trim().isEmpty()) continue;
                int n = ls[i].split(",", -1).length;
                if (expect < 0) expect = n;
                else if (n != expect) sb.append(L.t(c, "第 ", "第 ", "Line ")).append(i + 1)
                        .append(L.t(c, " 行有 ", " 列有 ", " has ")).append(n)
                        .append(L.t(c, " 列\n", " 欄\n", " columns\n"));
            }
            return sb.length() == 0 ? L.t(c, "每行列数一致：" + expect + " 列", "每列欄數一致：" + expect + " 欄", "All rows have " + expect + " columns") : sb.toString().trim();
        });
        dev("css.min", "CSS 压缩", "CSS 壓縮", "Minify CSS",
                "去掉注释和多余空白。", "去掉註解和多餘空白。", "Drop comments and extra whitespace.", (c, in) ->
                Gen.d(in, 0).replaceAll("/\\*(?s).*?\\*/", "").replaceAll("\\s+", " ")
                        .replaceAll("\\s*([{}:;,])\\s*", "$1").trim());
        dev("sql.fmt", "SQL 简单格式化", "SQL 簡單格式化", "Format SQL",
                "把关键字换行大写，长语句好读一点。", "把關鍵字換行大寫，長語句好讀一點。", "Break lines at keywords and uppercase them.", (c, in) -> {
                    String s = Gen.d(in, 0).replaceAll("\\s+", " ");
                    String[] kw = {"FROM", "WHERE", "GROUP BY", "ORDER BY", "HAVING", "LIMIT", "LEFT JOIN", "INNER JOIN", "RIGHT JOIN", "JOIN", "VALUES", "SET", "UPDATE", "INSERT INTO", "DELETE FROM"};
                    for (String k : kw) s = s.replaceAll("(?i)\\s+" + k + "\\s", "\n" + k + " ");
                    s = s.replaceAll("(?i)^\\s*select\\s", "SELECT ");
                    return s;
                });
        dev("csv.quote", "CSV 字段加引号", "CSV 欄位加引號", "Quote CSV fields",
                "把每个字段都用双引号包起来，逗号不会串列。", "把每個欄位都用雙引號包起來，逗號不會串欄。", "Wrap every CSV field in double quotes.", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (String l : lines(Gen.d(in, 0))) {
                if (l.trim().isEmpty()) continue;
                if (sb.length() > 0) sb.append('\n');
                String[] f = l.split(",", -1);
                for (int i = 0; i < f.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append('"').append(f[i].replace("\"", "\"\"")).append('"');
                }
            }
            return sb.toString();
        });
        dev("ini", "键值对转 INI", "鍵值對轉 INI", "Key values to INI",
                "把 key=value 整理成分节前的 INI 片段。", "把 key=value 整理成分節前的 INI 片段。", "Turn key=value lines into an INI snippet.", (c, in) -> {
            StringBuilder sb = new StringBuilder("[settings]\n");
            for (String l : lines(Gen.d(in, 0))) {
                String t = l.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                sb.append(t).append('\n');
            }
            return sb.toString().trim();
        });
        dev("git.branch", "分支名规范化", "分支名規範化", "Normalise branch name",
                "中文和空格换成连字符，符合 git 规则。", "中文和空格換成連字號，符合 git 規則。", "Turn titles into a valid git branch name.", (c, in) ->
                Gen.d(in, 0).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u4e00-\\u9fa5]+", "-")
                        .replaceAll("-+", "-").replaceAll("^-|-$", ""));
        dev("ver.tag", "版本号转标签", "版本號轉標籤", "Version to tag",
                "把 1.4.0423 变成 v1.4.0423 这样的标签。", "把 1.4.0423 變成 v1.4.0423 這樣的標籤。", "Turn 1.4.0423 into a v-prefixed tag.", (c, in) -> {
                    String v = Gen.d(in, 0).replaceAll("^[vV]", "");
                    if (!v.matches("\\d+(\\.\\d+)*")) throw new IllegalArgumentException("format");
                    return "v" + v;
                });
        dev("ts.sec", "秒转时可读", "秒轉時可讀", "Seconds to readable",
                "把 3725 秒变成 1 小时 2 分 5 秒。", "把 3725 秒變成 1 小時 2 分 5 秒。", "Turn 3725 seconds into 1 h 2 min 5 s.", (c, in) -> {
                    long s = (long) Gen.n(in, 0);
                    if (s < 0) throw new IllegalArgumentException("neg");
                    long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
                    StringBuilder sb = new StringBuilder();
                    if (h > 0) sb.append(h).append(L.t(c, " 小时 ", " 小時 ", " h "));
                    if (m > 0) sb.append(m).append(L.t(c, " 分 ", " 分 ", " min "));
                    sb.append(sec).append(L.t(c, " 秒", " 秒", " s"));
                    return sb.toString().trim();
                });
        dev("html.attr", "提取 HTML 属性", "提取 HTML 屬性", "Extract attributes",
                "把某个标签里的属性列出来。", "把某個標籤裡的屬性列出來。", "List the attributes of a tag.", (c, in) -> {
            String s = Gen.d(in, 0);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<([a-zA-Z][\\w-]*)([^>]*)>").matcher(s);
            if (!m.find()) throw new IllegalArgumentException("none");
            String attrs = m.group(2).trim();
            java.util.regex.Matcher a = java.util.regex.Pattern.compile("([\\w:-]+)\\s*=\\s*[\"']([^\"']*)[\"']").matcher(attrs);
            StringBuilder sb = new StringBuilder("<" + m.group(1) + ">:");
            int n = 0;
            while (a.find()) {
                n++;
                sb.append("\n  ").append(a.group(1)).append(" = ").append(a.group(2));
            }
            if (n == 0) sb.append(L.t(c, "\n没有属性", "\n沒有屬性", "\nNo attributes"));
            return sb.toString();
        });
        dev("json.mini2", "JSON 去空值", "JSON 去空值", "Drop null values",
                "去掉值为 null 或空字符串的键。", "去掉值為 null 或空字串的鍵。", "Remove keys whose value is null or empty.", (c, in) -> {
            JSONObject o = new JSONObject(Gen.d(in, 0));
            JSONObject out = clean(o);
            return out.toString(2);
        });
        dev("md.table.csv", "Markdown 表格转 CSV", "Markdown 表格轉 CSV", "Markdown table to CSV",
                "把 | a | b | 这样的表格转成逗号分隔。", "把 | a | b | 這樣的表格轉成逗號分隔。", "Turn a piped Markdown table into CSV.", (c, in) -> {
            StringBuilder sb = new StringBuilder();
            for (String l : lines(Gen.d(in, 0))) {
                String t = l.trim();
                if (!t.startsWith("|")) continue;
                if (t.matches("\\|[\\s:|-]+\\|")) continue;
                t = t.replaceAll("^\\|", "").replaceAll("\\|$", "");
                String[] cells = t.split("\\|", -1);
                for (int i = 0; i < cells.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(cells[i].trim());
                }
                sb.append('\n');
            }
            if (sb.length() == 0) throw new IllegalArgumentException("none");
            return sb.toString().trim();
        });
        dev("snippet", "生成代码片段注释", "產生程式碼片段註解", "Comment block",
                "把一段说明变成块注释，随手贴进代码。", "把一段說明變成區塊註解，隨手貼進程式碼。", "Wrap a description into a block comment.", (c, in) -> {
            StringBuilder sb = new StringBuilder("/**\n");
            for (String l : lines(Gen.d(in, 0))) sb.append(" * ").append(l).append('\n');
            return sb.append(" */").toString();
        });
        dev("json.str", "JSON 转转义字符串", "JSON 轉轉義字串", "JSON string literal",
                "把文本变成可以直接嵌进代码的字符串。", "把文字變成可以直接嵌進程式碼的字串。", "Turn text into an embeddable string literal.", (c, in) -> {
            return JSONObject.quote(Gen.s(in, 0));
                });
        dev("byte.suffix", "字节数带单位显示", "位元組數帶單位顯示", "Human byte size",
                "把 123456789 显示成 117.7 MB。", "把 123456789 顯示成 117.7 MB。", "Show 123456789 as 117.7 MB.", (c, in) -> {
                    double v = Gen.n(in, 0);
                    String[] u = {"B", "KB", "MB", "GB", "TB", "PB"};
                    int i = 0;
                    while (v >= 1024 && i < u.length - 1) { v /= 1024; i++; }
                    return String.format(Locale.US, "%.2f %s", v, u[i]);
                });
        dev("cron.next", "Cron 字段个数检查", "Cron 欄位個數檢查", "Cron field check",
                "标准 cron 应该有 5 段，看看你写的对不对。", "標準 cron 應該有 5 段，看看你寫的對不對。", "A standard cron expression has five fields; check yours.", (c, in) -> {
            String[] p = Gen.d(in, 0).trim().split("\\s+");
            if (p.length == 5) return L.t(c, "5 段，标准 cron", "5 段，標準 cron", "Five fields, a standard cron");
                    if (p.length == 6) return L.t(c, "6 段，带秒的扩展 cron", "6 段，帶秒的擴充 cron", "Six fields, an extended cron with seconds");
                    if (p.length == 7) return L.t(c, "7 段，带秒和年份", "7 段，帶秒和年份", "Seven fields, seconds and year");
                    throw new IllegalArgumentException("count");
                });
    }

    private static String tsBody(JSONObject o, String pad) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
            String k = it.next();
            Object v = o.get(k);
            String type;
            if (v instanceof Integer || v instanceof Long || v instanceof Double || v instanceof Float) type = "number";
            else if (v instanceof Boolean) type = "boolean";
            else if (v instanceof JSONArray) type = "any[]";
            else if (v instanceof JSONObject) {
                type = "{\n" + tsBody((JSONObject) v, pad + "  ") + pad + "}";
            } else type = "string";
            sb.append(pad).append(k).append(": ").append(type).append(";\n");
        }
        return sb.toString();
    }

    private static String toYaml(Object v, int indent) throws Exception {
        StringBuilder pad = new StringBuilder();
        for (int i = 0; i < indent; i++) pad.append("  ");
        StringBuilder sb = new StringBuilder();
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                Object x = o.get(k);
                if (x instanceof JSONObject || x instanceof JSONArray) {
                    sb.append(pad).append(k).append(":\n").append(toYaml(x, indent + 1));
                } else sb.append(pad).append(k).append(": ").append(String.valueOf(x)).append('\n');
            }
        } else if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            for (int i = 0; i < a.length(); i++) {
                Object x = a.get(i);
                if (x instanceof JSONObject || x instanceof JSONArray) sb.append(pad).append("-\n").append(toYaml(x, indent + 1));
                else sb.append(pad).append("- ").append(String.valueOf(x)).append('\n');
            }
        }
        return sb.toString();
    }

    private static Object sortJson(Object v) throws Exception {
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            List<String> keys = new ArrayList<>();
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) keys.add(it.next());
            Collections.sort(keys);
            JSONObject out = new JSONObject();
            for (String k : keys) out.put(k, sortJson(o.get(k)));
            return out;
        }
        if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            JSONArray out = new JSONArray();
            for (int i = 0; i < a.length(); i++) out.put(sortJson(a.get(i)));
            return out;
        }
        return v;
    }

    private static void walkKeys(Object v, String path, List<String> out) throws Exception {
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                String p = path.isEmpty() ? k : path + "." + k;
                out.add(p);
                walkKeys(o.get(k), p, out);
            }
        } else if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            for (int i = 0; i < a.length() && i < 20; i++) walkKeys(a.get(i), path + "[" + i + "]", out);
        }
    }

    private static int depth(Object v) throws Exception {
        if (v instanceof JSONObject) {
            int max = 0;
            JSONObject o = (JSONObject) v;
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) max = Math.max(max, depth(o.get(it.next())));
            return max + 1;
        }
        if (v instanceof JSONArray) {
            int max = 0;
            JSONArray a = (JSONArray) v;
            for (int i = 0; i < a.length(); i++) max = Math.max(max, depth(a.get(i)));
            return max + 1;
        }
        return 0;
    }

    private static JSONObject clean(JSONObject o) throws Exception {
        JSONObject out = new JSONObject();
        for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
            String k = it.next();
            Object v = o.get(k);
            if (v == JSONObject.NULL) continue;
            if (v instanceof String && ((String) v).isEmpty()) continue;
            out.put(k, v instanceof JSONObject ? clean((JSONObject) v) : v);
        }
        return out;
    }

    private static int cmpVersion(String a, String b) {
        String[] x = a.replaceAll("[^0-9.]", "").split("\\.");
        String[] y = b.replaceAll("[^0-9.]", "").split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? Integer.parseInt(x[i]) : 0;
            int yi = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }
}
