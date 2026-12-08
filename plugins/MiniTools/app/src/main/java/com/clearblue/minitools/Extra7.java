package com.clearblue.minitools;

import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 扩展第七批：文本、编码、计算、数学、金融、时间、随机、颜色、开发、网络、健康、生活。 */
final class Extra7 {

    static void addAll() {
        text();
        code();
        calc();
        math();
        money();
        time();
        rand();
        color();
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

    private static final Random RND = new Random();

    // ================= 文本 =================
    private static void text() {
        Tools.add(Tools.t("text.cut", "text", "截取前几字", "擷取前幾字", "First N chars",
                "只留开头 N 个字符，剩下的告诉你有多少", "只留開頭 N 個字元，剩下的告訴你有多少", "Keep the first N characters.",
                new Tool.In[]{Tools.textIn(), I("保留字数", "保留字數", "Keep", "例如 20", "例如 20", "e.g. 20")},
                (c, in) -> {
                    int n = (int) Extra.n(in, 1);
                    String s = in[0];
                    if (s.length() <= n) return s + "\n" + T(c, "（共 ", "（共 ", "(") + s.length() + T(c, " 字，没有截断）", " 字，沒有截斷）", " chars, nothing cut)");
                    return s.substring(0, Math.max(0, n)) + "\n" + T(c, "（已省略 ", "（已省略 ", "(cut ") + (s.length() - n) + T(c, " 字）", " 字）", " chars)");
                }));

        Tools.add(Tools.t("text.mid", "text", "截取中间一段", "擷取中間一段", "Slice text",
                "从第几个字开始、取多少字", "從第幾個字開始、取多少字", "Start position and length.",
                new Tool.In[]{Tools.textIn(), I("起始位置（从 1 数）", "起始位置（從 1 數）", "Start (1-based)", "例如 3", "例如 3", "e.g. 3"),
                        I("取多少字", "取多少字", "Length", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    int start = Math.max(1, (int) Extra.n(in, 1));
                    int len = Math.max(0, (int) Extra.n(in, 2));
                    String s = in[0];
                    if (start > s.length()) throw new IllegalArgumentException("range");
                    int end = Math.min(s.length(), start - 1 + len);
                    return s.substring(start - 1, end) + "\n" + T(c, "（第 ", "（第 ", "(chars ") + start + "–" + end + T(c, " 字）", " 字）", ")");
                }));

        Tools.add(Tools.tLong("text.between", "text", "取两标记之间", "取兩標記之間", "Between markers",
                "把每对标记中间的内容都拎出来", "把每對標記中間的內容都拎出來", "Extract everything between two markers.",
                new Tool.In[]{Tools.textIn(), I("开始标记", "開始標記", "Start marker", "例如 [", "例如 [", "e.g. ["),
                        I("结束标记", "結束標記", "End marker", "例如 ]", "例如 ]", "e.g. ]")},
                (c, in) -> {
                    String text = in[0], a = in[1], b = in[2];
                    if (a.isEmpty() || b.isEmpty()) throw new IllegalArgumentException("marker");
                    List<String> found = new ArrayList<>();
                    int i = 0;
                    while (true) {
                        int s = text.indexOf(a, i);
                        if (s < 0) break;
                        int e = text.indexOf(b, s + a.length());
                        if (e < 0) break;
                        found.add(text.substring(s + a.length(), e).trim());
                        i = e + b.length();
                        if (found.size() >= 100) break;
                    }
                    if (found.isEmpty()) throw new IllegalArgumentException("none");
                    StringBuilder sb = new StringBuilder();
                    for (int k = 0; k < found.size(); k++) sb.append(k + 1).append(". ").append(found.get(k)).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("text.duplines", "text", "找出重复行", "找出重複行", "Duplicate lines",
                "哪几行出现了不止一次，各几次", "哪幾行出現了不止一次，各幾次", "Which lines repeat, and how often.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    Map<String, Integer> m = new LinkedHashMap<>();
                    for (String line : Kit.splitLines(in[0])) {
                        String k = line.trim();
                        if (k.isEmpty()) continue;
                        m.put(k, m.containsKey(k) ? m.get(k) + 1 : 1);
                    }
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    for (Map.Entry<String, Integer> e : m.entrySet()) {
                        if (e.getValue() > 1) { sb.append(e.getValue()).append(" × ").append(e.getKey()).append('\n'); n++; }
                    }
                    return n == 0 ? T(c, "没有重复行。", "沒有重複行。", "No duplicates.") : sb.toString().trim();
                }));

        Tools.add(Tools.tLong("text.wrap", "text", "按字数折行", "依字數折行", "Wrap lines",
                "长句按每行 N 字断开，中文排版常用", "長句依每行 N 字斷開，中文排版常用", "Break long lines every N characters.",
                new Tool.In[]{Tools.textIn(), I("每行字数", "每行字數", "Per line", "例如 18", "例如 18", "e.g. 18")},
                (c, in) -> {
                    int n = Math.max(1, (int) Extra.n(in, 1));
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) {
                        if (line.isEmpty()) { sb.append('\n'); continue; }
                        for (int i = 0; i < line.length(); i += n) sb.append(line, i, Math.min(line.length(), i + n)).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("text.indent", "text", "整段缩进", "整段縮排", "Indent lines",
                "每行前面补空格，贴代码或引用时用", "每行前面補空格，貼程式碼或引用時用", "Pad every line with spaces.",
                new Tool.In[]{Tools.textIn(), I("缩进空格数", "縮排空格數", "Spaces", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    int n = Math.max(0, (int) Extra.n(in, 1));
                    StringBuilder pad = new StringBuilder();
                    for (int i = 0; i < n; i++) pad.append(' ');
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) {
                        if (line.isEmpty()) sb.append('\n');
                        else sb.append(pad).append(line).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("text.quotes", "text", "引号统一", "引號統一", "Unify quotes",
                "直引号、弯引号混在一起时统一成一种", "直引號、彎引號混在一起時統一成一種", "Normalise quote marks.",
                new Tool.In[]{Tools.textIn(), I("目标（中/英）", "目標（中/英）", "Target (zh/en)", "例如 中", "例如 中", "e.g. zh")},
                (c, in) -> {
                    String s = in[0].replace('\u201c', '"').replace('\u201d', '"')
                            .replace('\u2018', '\'').replace('\u2019', '\'');
                    boolean zh = !in[1].trim().toLowerCase(Locale.US).startsWith("e");
                    if (!zh) return s;
                    StringBuilder sb = new StringBuilder();
                    boolean open = true;
                    for (char ch : s.toCharArray()) {
                        if (ch == '"') { sb.append(open ? '\u201c' : '\u201d'); open = !open; }
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("text.bullets", "text", "加项目符号", "加項目符號", "Add bullets",
                "每行开头加一个圆点，变成清单", "每行開頭加一個圓點，變成清單", "Prefix each line with a bullet.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) {
                        if (line.trim().isEmpty()) sb.append('\n');
                        else sb.append("· ").append(line.trim()).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("text.similarity", "text", "文本相似度", "文字相似度", "Similarity",
                "两段文字有多像，给出 0–100 的分数", "兩段文字有多像，給出 0–100 的分數", "How alike two texts are, 0–100.",
                new Tool.In[]{M("文本 A", "文字 A", "Text A", "第一段", "第一段", "first text"),
                        M("文本 B", "文字 B", "Text B", "第二段", "第二段", "second text")},
                (c, in) -> {
                    String a = in[0].replaceAll("\\s+", ""), b = in[1].replaceAll("\\s+", "");
                    if (a.isEmpty() || b.isEmpty()) throw new IllegalArgumentException("empty");
                    Map<String, Integer> ga = grams(a);
                    Map<String, Integer> gb = grams(b);
                    int inter = 0, total = 0;
                    for (Map.Entry<String, Integer> e : ga.entrySet()) total += e.getValue();
                    for (Map.Entry<String, Integer> e : gb.entrySet()) total += e.getValue();
                    for (Map.Entry<String, Integer> e : ga.entrySet()) {
                        Integer o = gb.get(e.getKey());
                        if (o != null) inter += Math.min(e.getValue(), o);
                    }
                    double dice = total == 0 ? 0 : 2.0 * inter / total;
                    return T(c, "相似度：", "相似度：", "Similarity: ") + Kit.fmt(dice * 100, 1) + "%"
                            + "\n" + (dice > 0.85 ? T(c, "基本可以算同一段文字。", "基本可以算同一段文字。", "Essentially the same text.")
                            : dice > 0.5 ? T(c, "有明显重合，但不是同一段。", "有明顯重合，但不是同一段。", "Clear overlap, not identical.")
                            : T(c, "差别比较大。", "差別比較大。", "Quite different."));
                }));

        Tools.add(Tools.tLong("text.tabs", "text", "空格与制表符", "空格與定位字元", "Spaces and tabs",
                "把行首空格换成制表符，方便贴进编辑器", "把行首空格換成定位字元，方便貼進編輯器", "Turn leading spaces into tabs.",
                new Tool.In[]{Tools.textIn(), I("几个空格算一个 Tab", "幾個空格算一個 Tab", "Spaces per tab", "例如 4", "例如 4", "e.g. 4")},
                (c, in) -> {
                    int n = Math.max(1, (int) Extra.n(in, 1));
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) {
                        int i = 0;
                        while (i < line.length() && line.charAt(i) == ' ') i++;
                        int tabs = i / n;
                        for (int k = 0; k < tabs; k++) sb.append('\t');
                        for (int k = 0; k < i % n; k++) sb.append(' ');
                        sb.append(line.substring(i)).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("text.ellipsis", "text", "中间省略", "中間省略", "Middle ellipsis",
                "太长的文字只留头尾，中间用省略号", "太長的文字只留頭尾，中間用省略號", "Keep head and tail, ellipsis in between.",
                new Tool.In[]{Tools.textIn(), I("总长度上限", "總長度上限", "Max length", "例如 20", "例如 20", "e.g. 20")},
                (c, in) -> {
                    String s = in[0].replace('\n', ' ');
                    int n = Math.max(4, (int) Extra.n(in, 1));
                    if (s.length() <= n) return s;
                    int head = (n - 1) / 2, tail = n - 1 - head;
                    return s.substring(0, head) + "…" + s.substring(s.length() - tail);
                }));

        Tools.add(Tools.tLong("text.breaksent", "text", "中文断句", "中文斷句", "Split sentences",
                "按句号、问号、感叹号把一段话拆成多行", "依句號、問號、驚嘆號把一段話拆成多行", "Split on 。！？ into lines.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    String s = in[0].replaceAll("([。！？!?])", "$1\n").replaceAll("\n+", "\n");
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    for (String line : Kit.splitLines(s)) {
                        String t = line.trim();
                        if (t.isEmpty()) continue;
                        sb.append(++n).append(". ").append(t).append('\n');
                    }
                    return n == 0 ? T(c, "没有句子。", "沒有句子。", "No sentences.") : sb.toString().trim();
                }));

        Tools.add(Tools.t("text.zw", "text", "清理零宽字符", "清理零寬字元", "Strip zero-width",
                "把看不见的零宽空格、BOM 清掉，复制来的文本常带", "把看不見的零寬空格、BOM 清掉，複製來的文字常帶", "Remove zero-width spaces and BOMs.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    String s = in[0];
                    int before = s.length();
                    String out = s.replaceAll("[\\u200B-\\u200F\\u202A-\\u202E\\uFEFF\\u00AD]", "");
                    return out + "\n" + T(c, "（清掉 ", "（清掉 ", "(removed ") + (before - out.length()) + T(c, " 个不可见字符）", " 個不可見字元）", " invisible chars)");
                }));

        Tools.add(Tools.t("text.maskphone", "text", "手机号脱敏", "手機號碼遮罩", "Mask phone",
                "中间四位打星，发截图前用", "中間四位打星，發截圖前用", "Star out the middle digits.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    String s = in[0].replaceAll("[^0-9]", "");
                    if (s.length() != 11) throw new IllegalArgumentException("phone");
                    return s.substring(0, 3) + "****" + s.substring(7);
                }));
    }

    private static Map<String, Integer> grams(String s) {
        Map<String, Integer> m = new LinkedHashMap<>();
        if (s.length() == 1) { m.put(s, 1); return m; }
        for (int i = 0; i + 1 < s.length(); i++) {
            String g = s.substring(i, i + 2);
            m.put(g, m.containsKey(g) ? m.get(g) + 1 : 1);
        }
        return m;
    }

    // ================= 编码 =================
    private static void code() {
        Tools.add(Tools.t("code.crc16", "code", "CRC-16 校验", "CRC-16 校驗", "CRC-16",
                "Modbus 那套 CRC-16，给协议调试用", "Modbus 那套 CRC-16，給協定除錯用", "CRC-16 as used by Modbus.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    int crc = 0xFFFF;
                    for (byte b : in[0].getBytes("UTF-8")) {
                        crc ^= (b & 0xFF);
                        for (int i = 0; i < 8; i++) {
                            if ((crc & 1) != 0) crc = (crc >>> 1) ^ 0xA001;
                            else crc >>>= 1;
                        }
                    }
                    return String.format(Locale.US, "%04X", crc & 0xFFFF)
                            + "\n" + T(c, "低字节在前：", "低位元組在前：", "Low byte first: ")
                            + String.format(Locale.US, "%02X %02X", crc & 0xFF, (crc >> 8) & 0xFF);
                }));

        Tools.add(Tools.t("code.bcc", "code", "BCC 异或校验", "BCC 互斥或校驗", "BCC checksum",
                "逐字节异或，串口和金融报文常用", "逐位元組互斥或，串列埠和金融報文常用", "Byte-wise XOR checksum.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    int x = 0;
                    for (byte b : in[0].getBytes("UTF-8")) x ^= (b & 0xFF);
                    return String.format(Locale.US, "%02X", x) + "\n" + T(c, "十进制：", "十進位：", "Decimal: ") + x;
                }));

        Tools.add(Tools.t("code.bytelen", "code", "字节长度", "位元組長度", "Byte length",
                "按 UTF-8 和 UTF-16 各算多少字节", "依 UTF-8 和 UTF-16 各算多少位元組", "Bytes in UTF-8 and UTF-16.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    int u8 = in[0].getBytes("UTF-8").length;
                    int u16 = in[0].getBytes("UTF-16LE").length;
                    return "UTF-8: " + u8 + " B\nUTF-16: " + u16 + " B\n"
                            + T(c, "字符数：", "字元數：", "Characters: ") + in[0].length();
                }));

        Tools.add(Tools.t("code.atbash", "code", "Atbash 反转字母", "Atbash 反轉字母", "Atbash",
                "a 变 z、b 变 y，古典替换密码", "a 變 z、b 變 y，古典替換密碼", "A to Z, B to Y — classic substitution.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) {
                        if (ch >= 'a' && ch <= 'z') sb.append((char) ('z' - (ch - 'a')));
                        else if (ch >= 'A' && ch <= 'Z') sb.append((char) ('Z' - (ch - 'A')));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("code.hexdump", "code", "十六进制转储", "十六進位轉儲", "Hex dump",
                "像编辑器那样每行 16 字节，右边配可见字符", "像編輯器那樣每行 16 位元組，右邊配可見字元", "16 bytes per line with ASCII.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    byte[] data = in[0].getBytes("UTF-8");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < data.length; i += 16) {
                        sb.append(String.format(Locale.US, "%08X  ", i));
                        StringBuilder asc = new StringBuilder();
                        for (int j = 0; j < 16; j++) {
                            if (i + j < data.length) {
                                int v = data[i + j] & 0xFF;
                                sb.append(String.format(Locale.US, "%02X ", v));
                                asc.append(v >= 32 && v < 127 ? (char) v : '.');
                            } else {
                                sb.append("   ");
                                asc.append(' ');
                            }
                            if (j == 7) sb.append(' ');
                        }
                        sb.append(" |").append(asc).append("|\n");
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("code.bitops", "code", "位运算", "位運算", "Bit operations",
                "两个整数做与、或、异或、左右移", "兩個整數做 AND、OR、XOR、左右移", "AND, OR, XOR and shifts.",
                new Tool.In[]{I("整数 A", "整數 A", "Integer A", "例如 12", "例如 12", "e.g. 12"),
                        I("整数 B", "整數 B", "Integer B", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    long a = (long) Extra.n(in, 0), b = (long) Extra.n(in, 1);
                    if (a != (long) a) throw new IllegalArgumentException("int");
                    return "A & B = " + (a & b) + "\nA | B = " + (a | b) + "\nA ^ B = " + (a ^ b)
                            + "\n~A = " + (~a) + "\nA << 1 = " + (a << 1) + "\nA >> 1 = " + (a >> 1)
                            + "\n" + T(c, "二进制：", "二進位：", "Binary: ") + Long.toBinaryString(a);
                }));

        Tools.add(Tools.t("code.hamming", "code", "汉明距离", "漢明距離", "Hamming distance",
                "两段等长字符串有多少位不同", "兩段等長字串有多少位不同", "How many positions differ.",
                new Tool.In[]{I("字符串 A", "字串 A", "String A", "例如 1011101", "例如 1011101", "e.g. 1011101"),
                        I("字符串 B", "字串 B", "String B", "例如 1001001", "例如 1001001", "e.g. 1001001")},
                (c, in) -> {
                    String a = in[0].trim(), b = in[1].trim();
                    if (a.length() != b.length()) throw new IllegalArgumentException("hamming");
                    int d = 0;
                    for (int i = 0; i < a.length(); i++) if (a.charAt(i) != b.charAt(i)) d++;
                    return T(c, "汉明距离：", "漢明距離：", "Distance: ") + d + " / " + a.length()
                            + "\n" + T(c, "相似度：", "相似度：", "Similarity: ") + Kit.fmt((a.length() - d) * 100.0 / a.length(), 1) + "%";
                }));

        Tools.add(Tools.tLong("code.parity", "code", "奇偶校验位", "奇偶校驗位", "Parity bits",
                "每个字节给出二进制和 1 的个数", "每個位元組給出二進位和 1 的個數", "Each byte with its bit count.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    byte[] data = in[0].getBytes("UTF-8");
                    StringBuilder sb = new StringBuilder();
                    int odd = 0, even = 0;
                    for (int i = 0; i < Math.min(data.length, 32); i++) {
                        int v = data[i] & 0xFF;
                        int ones = Integer.bitCount(v);
                        boolean isOdd = (ones & 1) == 1;
                        if (isOdd) odd++; else even++;
                        sb.append(String.format(Locale.US, "%02X  %8s  %d 位 1 · %s\n", v,
                                Integer.toBinaryString(v), ones,
                                isOdd ? T(c, "奇", "奇", "odd") : T(c, "偶", "偶", "even")));
                    }
                    sb.append(T(c, "奇数个 1：", "奇數個 1：", "Odd parity: ")).append(odd)
                            .append("  ").append(T(c, "偶数个 1：", "偶數個 1：", "Even parity: ")).append(even);
                    return sb.toString();
                }));

        Tools.add(Tools.t("code.rot47", "code", "ROT47", "ROT47", "ROT47",
                "可打印 ASCII 整体位移 47 位，比 ROT13 覆盖面广", "可列印 ASCII 整體位移 47 位，比 ROT13 涵蓋面廣", "Rotate printable ASCII by 47.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) {
                        if (ch >= 33 && ch <= 126) sb.append((char) (33 + (ch - 33 + 47) % 94));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.t("code.leet", "code", "1337 变体字", "1337 變體字", "Leetspeak",
                "把字母换成数字，起网名时玩一下", "把字母換成數字，取暱稱時玩一下", "Swap letters for digits.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    String s = in[0].toLowerCase(Locale.US)
                            .replace('a', '4').replace('e', '3').replace('i', '1')
                            .replace('o', '0').replace('s', '5').replace('t', '7');
                    return s;
                }));
    }

    // ================= 计算 =================
    private static void calc() {
        Tools.add(Tools.t("calc.areaunit", "calc", "面积单位换算", "面積單位換算", "Area units",
                "平方米、亩、公顷、平方英尺互转", "平方公尺、畝、公頃、平方英尺互轉", "Square metres, mu, hectares and more.",
                new Tool.In[]{I("数值", "數值", "Value", "例如 100", "例如 100", "e.g. 100"),
                        I("单位", "單位", "Unit", "例如 平方米", "例如 平方公尺", "e.g. m2")},
                (c, in) -> {
                    double v = Extra.n(in, 0);
                    String u = in[1].trim().toLowerCase(Locale.US);
                    double m2;
                    if (u.contains("亩") || u.contains("畝") || u.equals("mu")) m2 = v * 666.6667;
                    else if (u.contains("公顷") || u.contains("公頃") || u.contains("ha")) m2 = v * 10000;
                    else if (u.contains("平方英尺") || u.contains("ft")) m2 = v * 0.092903;
                    else if (u.contains("平方码") || u.contains("yd")) m2 = v * 0.836127;
                    else if (u.contains("平方公里") || u.contains("km")) m2 = v * 1000000;
                    else m2 = v;
                    return Kit.fmt(m2, 3) + " m²\n" + Kit.fmt(m2 / 666.6667, 4) + " 亩\n"
                            + Kit.fmt(m2 / 10000, 4) + " 公顷\n" + Kit.fmt(m2 / 0.092903, 2) + " ft²\n"
                            + Kit.fmt(m2 / 1000000, 6) + " km²";
                }));

        Tools.add(Tools.t("calc.energy", "calc", "热量单位换算", "熱量單位換算", "Energy units",
                "千焦、千卡、瓦时互转，看食品标签用", "千焦、千卡、瓦時互轉，看食品標籤用", "kJ, kcal and Wh.",
                new Tool.In[]{I("数值", "數值", "Value", "例如 500", "例如 500", "e.g. 500"),
                        I("单位（kJ/kcal/Wh）", "單位（kJ/kcal/Wh）", "Unit", "例如 kJ", "例如 kJ", "e.g. kJ")},
                (c, in) -> {
                    double v = Extra.n(in, 0);
                    String u = in[1].trim().toLowerCase(Locale.US);
                    double kj;
                    if (u.startsWith("kcal") || u.contains("卡")) kj = v * 4.184;
                    else if (u.startsWith("wh")) kj = v * 3.6;
                    else kj = v;
                    return Kit.fmt(kj, 2) + " kJ\n" + Kit.fmt(kj / 4.184, 2) + " kcal\n" + Kit.fmt(kj / 3.6, 3) + " Wh";
                }));

        Tools.add(Tools.t("calc.pressure", "calc", "压力单位换算", "壓力單位換算", "Pressure",
                "帕、千帕、巴、psi、大气压、毫米汞柱", "帕、千帕、巴、psi、大氣壓、毫米汞柱", "Pa, kPa, bar, psi, atm, mmHg.",
                new Tool.In[]{I("数值", "數值", "Value", "例如 1", "例如 1", "e.g. 1"),
                        I("单位（Pa/kPa/bar/psi/atm/mmHg）", "單位（Pa/kPa/bar/psi/atm/mmHg）", "Unit", "例如 bar", "例如 bar", "e.g. bar")},
                (c, in) -> {
                    double v = Extra.n(in, 0);
                    String u = in[1].trim().toLowerCase(Locale.US);
                    double pa;
                    if (u.equals("kpa")) pa = v * 1000;
                    else if (u.equals("bar")) pa = v * 100000;
                    else if (u.equals("psi")) pa = v * 6894.757;
                    else if (u.equals("atm")) pa = v * 101325;
                    else if (u.equals("mmhg")) pa = v * 133.322;
                    else pa = v;
                    return Kit.fmt(pa, 2) + " Pa\n" + Kit.fmt(pa / 1000, 3) + " kPa\n" + Kit.fmt(pa / 100000, 4) + " bar\n"
                            + Kit.fmt(pa / 6894.757, 3) + " psi\n" + Kit.fmt(pa / 101325, 4) + " atm\n" + Kit.fmt(pa / 133.322, 2) + " mmHg";
                }));

        Tools.add(Tools.t("calc.bytesize", "calc", "存储容量换算", "儲存容量換算", "Data size",
                "按 1024 和 1000 两种口径都给，买硬盘不吃亏", "依 1024 和 1000 兩種口徑都給，買硬碟不吃虧", "Both 1024 and 1000 conventions.",
                new Tool.In[]{I("数值", "數值", "Value", "例如 512", "例如 512", "e.g. 512"),
                        I("单位（B/KB/MB/GB/TB）", "單位（B/KB/MB/GB/TB）", "Unit", "例如 GB", "例如 GB", "e.g. GB")},
                (c, in) -> {
                    double v = Extra.n(in, 0);
                    String u = in[1].trim().toUpperCase(Locale.US);
                    int p = u.startsWith("TB") ? 4 : u.startsWith("GB") ? 3 : u.startsWith("MB") ? 2 : u.startsWith("KB") ? 1 : 0;
                    double b1024 = v * Math.pow(1024, p);
                    double b1000 = v * Math.pow(1000, p);
                    return T(c, "按 1024：", "依 1024：", "Binary: ") + Kit.fmt(b1024, 0) + " B ＝ " + Kit.fmt(b1024 / Math.pow(1024, 3), 3) + " GB\n"
                            + T(c, "按 1000：", "依 1000：", "Decimal: ") + Kit.fmt(b1000, 0) + " B ＝ " + Kit.fmt(b1000 / Math.pow(1000, 3), 3) + " GB\n"
                            + T(c, "差 ", "差 ", "Gap ") + Kit.fmt((b1024 - b1000) / b1000 * 100, 2) + "%";
                }));

        Tools.add(Tools.t("calc.duration", "calc", "时间单位换算", "時間單位換算", "Time units",
                "秒、分、时、天、周互换", "秒、分、時、天、週互換", "Seconds to weeks, all directions.",
                new Tool.In[]{I("数值", "數值", "Value", "例如 90", "例如 90", "e.g. 90"),
                        I("单位（s/min/h/day/week）", "單位（s/min/h/day/week）", "Unit", "例如 min", "例如 min", "e.g. min")},
                (c, in) -> {
                    double v = Extra.n(in, 0);
                    String u = in[1].trim().toLowerCase(Locale.US);
                    double s;
                    if (u.startsWith("min") || u.contains("分")) s = v * 60;
                    else if (u.startsWith("h") || u.contains("时") || u.contains("時")) s = v * 3600;
                    else if (u.startsWith("d") || u.contains("天")) s = v * 86400;
                    else if (u.startsWith("w") || u.contains("周") || u.contains("週")) s = v * 604800;
                    else s = v;
                    return Kit.fmt(s, 0) + " s\n" + Kit.fmt(s / 60, 3) + " min\n" + Kit.fmt(s / 3600, 4) + " h\n"
                            + Kit.fmt(s / 86400, 4) + " d\n" + Kit.fmt(s / 604800, 5) + " week";
                }));

        Tools.add(Tools.t("calc.decibel", "calc", "分贝换算", "分貝換算", "Decibels",
                "dB 与功率倍数、电压倍数互换", "dB 與功率倍數、電壓倍數互換", "dB to power and voltage ratios.",
                new Tool.In[]{I("分贝 dB", "分貝 dB", "dB", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    double db = Extra.n(in, 0);
                    return T(c, "功率倍数：", "功率倍數：", "Power ratio: ") + Kit.fmt(Math.pow(10, db / 10), 3) + "×\n"
                            + T(c, "电压倍数：", "電壓倍數：", "Voltage ratio: ") + Kit.fmt(Math.pow(10, db / 20), 3) + "×";
                }));
    }

    // ================= 数学 =================
    private static void math() {
        Tools.add(Tools.t("math.rect", "math", "矩形计算", "矩形計算", "Rectangle",
                "长和宽给出周长、面积、对角线", "長和寬給出周長、面積、對角線", "Perimeter, area and diagonal.",
                new Tool.In[]{I("长", "長", "Length", "例如 5", "例如 5", "e.g. 5"), I("宽", "寬", "Width", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1);
                    if (a <= 0 || b <= 0) throw new IllegalArgumentException("zero");
                    return T(c, "周长：", "周長：", "Perimeter: ") + Kit.fmt(2 * (a + b), 3)
                            + "\n" + T(c, "面积：", "面積：", "Area: ") + Kit.fmt(a * b, 3)
                            + "\n" + T(c, "对角线：", "對角線：", "Diagonal: ") + Kit.fmt(Math.hypot(a, b), 3);
                }));

        Tools.add(Tools.t("math.trapezoid", "math", "梯形面积", "梯形面積", "Trapezoid",
                "上底、下底、高，算面积", "上底、下底、高，算面積", "Area from two bases and height.",
                new Tool.In[]{I("上底", "上底", "Top", "例如 4", "例如 4", "e.g. 4"), I("下底", "下底", "Bottom", "例如 7", "例如 7", "e.g. 7"),
                        I("高", "高", "Height", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1), h = Extra.n(in, 2);
                    return T(c, "面积：", "面積：", "Area: ") + Kit.fmt((a + b) * h / 2, 4)
                            + "\n" + T(c, "中位线：", "中位線：", "Midline: ") + Kit.fmt((a + b) / 2, 4);
                }));

        Tools.add(Tools.t("math.ellipse", "math", "椭圆计算", "橢圓計算", "Ellipse",
                "长短半轴给出面积和周长近似", "長短半軸給出面積和周長近似", "Area and approximate perimeter.",
                new Tool.In[]{I("半长轴 a", "半長軸 a", "Semi-major a", "例如 5", "例如 5", "e.g. 5"),
                        I("半短轴 b", "半短軸 b", "Semi-minor b", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1);
                    double area = Math.PI * a * b;
                    double h = Math.pow(a - b, 2) / Math.pow(a + b, 2);
                    double per = Math.PI * (a + b) * (1 + 3 * h / (10 + Math.sqrt(4 - 3 * h)));
                    return T(c, "面积：", "面積：", "Area: ") + Kit.fmt(area, 3)
                            + "\n" + T(c, "周长约：", "周長約：", "Perimeter ≈ ") + Kit.fmt(per, 3);
                }));

        Tools.add(Tools.t("math.cylinder", "math", "圆柱计算", "圓柱計算", "Cylinder",
                "半径和高，给体积、侧面积、表面积", "半徑和高，給體積、側面積、表面積", "Volume and surface area.",
                new Tool.In[]{I("半径 r", "半徑 r", "Radius", "例如 3", "例如 3", "e.g. 3"), I("高 h", "高 h", "Height", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    double r = Extra.n(in, 0), h = Extra.n(in, 1);
                    return T(c, "体积：", "體積：", "Volume: ") + Kit.fmt(Math.PI * r * r * h, 3)
                            + "\n" + T(c, "底面积：", "底面積：", "Base area: ") + Kit.fmt(Math.PI * r * r, 3)
                            + "\n" + T(c, "侧面积：", "側面積：", "Lateral: ") + Kit.fmt(2 * Math.PI * r * h, 3)
                            + "\n" + T(c, "表面积：", "表面積：", "Surface: ") + Kit.fmt(2 * Math.PI * r * (r + h), 3);
                }));

        Tools.add(Tools.t("math.cone", "math", "圆锥计算", "圓錐計算", "Cone",
                "半径和高，给体积与母线", "半徑和高，給體積與母線", "Volume and slant height.",
                new Tool.In[]{I("半径 r", "半徑 r", "Radius", "例如 3", "例如 3", "e.g. 3"), I("高 h", "高 h", "Height", "例如 4", "例如 4", "e.g. 4")},
                (c, in) -> {
                    double r = Extra.n(in, 0), h = Extra.n(in, 1);
                    double l = Math.hypot(r, h);
                    return T(c, "体积：", "體積：", "Volume: ") + Kit.fmt(Math.PI * r * r * h / 3, 3)
                            + "\n" + T(c, "母线：", "母線：", "Slant: ") + Kit.fmt(l, 3)
                            + "\n" + T(c, "表面积：", "表面積：", "Surface: ") + Kit.fmt(Math.PI * r * (r + l), 3);
                }));

        Tools.add(Tools.t("math.progression", "math", "数列第 n 项", "數列第 n 項", "Progression",
                "等差或等比的首项、公差/比、项数", "等差或等比的首項、公差/比、項數", "Arithmetic or geometric sequence.",
                new Tool.In[]{I("首项 a1", "首項 a1", "First term", "例如 2", "例如 2", "e.g. 2"),
                        I("公差或公比 d", "公差或公比 d", "d / r", "例如 3", "例如 3", "e.g. 3"),
                        I("项数 n", "項數 n", "n", "例如 5", "例如 5", "e.g. 5"),
                        I("类型（等差/等比）", "類型（等差/等比）", "Type (ap/gp)", "例如 等差", "例如 等差", "e.g. ap")},
                (c, in) -> {
                    double a1 = Extra.n(in, 0), d = Extra.n(in, 1), n = Extra.n(in, 2);
                    if (n < 1) throw new IllegalArgumentException("range");
                    boolean gp = in[3].trim().toLowerCase(Locale.US).startsWith("g") || in[3].contains("等比");
                    double an = gp ? a1 * Math.pow(d, n - 1) : a1 + (n - 1) * d;
                    double sum = gp ? (Math.abs(d - 1) < 1e-12 ? a1 * n : a1 * (Math.pow(d, n) - 1) / (d - 1))
                            : n * (a1 + an) / 2;
                    return T(c, "第 ", "第 ", "Term ") + Kit.fmt(n, 0) + T(c, " 项：", " 項：", ": ") + Kit.fmt(an, 4)
                            + "\n" + T(c, "前 n 项和：", "前 n 項和：", "Sum: ") + Kit.fmt(sum, 4);
                }));

        Tools.add(Tools.t("math.modpow", "math", "幂取模", "冪取模", "Modular power",
                "算 a 的 b 次方再对 m 取余，大数也不会溢出", "算 a 的 b 次方再對 m 取餘，大數也不會溢位", "a^b mod m by fast power.",
                new Tool.In[]{I("底数 a", "底數 a", "Base a", "例如 2", "例如 2", "e.g. 2"),
                        I("指数 b", "指數 b", "Exponent b", "例如 100", "例如 100", "e.g. 100"),
                        I("模 m", "模 m", "Modulus m", "例如 1000", "例如 1000", "e.g. 1000")},
                (c, in) -> {
                    long a = (long) Extra.n(in, 0), b = (long) Extra.n(in, 1), m = (long) Extra.n(in, 2);
                    if (m <= 0) throw new IllegalArgumentException("range");
                    long base = ((a % m) + m) % m, result = 1 % m, e = b;
                    while (e > 0) {
                        if ((e & 1) == 1) result = (result * base) % m;
                        base = (base * base) % m;
                        e >>= 1;
                    }
                    return T(c, "结果：", "結果：", "Result: ") + result;
                }));
    }

    // ================= 金融 =================
    private static void money() {
        Tools.add(Tools.t("money.vat", "money", "含税与不含税", "含稅與不含稅", "VAT in or out",
                "已知一个价格，算出另一个口径", "已知一個價格，算出另一個口徑", "Convert between tax-inclusive and exclusive.",
                new Tool.In[]{I("金额", "金額", "Amount", "例如 1130", "例如 1130", "e.g. 1130"),
                        I("税率 %", "稅率 %", "Rate %", "例如 13", "例如 13", "e.g. 13"),
                        I("这个数含税吗（是/否）", "這個數含稅嗎（是/否）", "Includes tax (yes/no)", "例如 是", "例如 是", "e.g. yes")},
                (c, in) -> {
                    double v = Extra.n(in, 0), r = Extra.n(in, 1) / 100;
                    boolean inc = !in[2].trim().toLowerCase(Locale.US).startsWith("n") && !in[2].contains("否");
                    double net = inc ? v / (1 + r) : v;
                    double gross = inc ? v : v * (1 + r);
                    return T(c, "不含税：", "不含稅：", "Net: ") + Kit.money(net)
                            + "\n" + T(c, "税额：", "稅額：", "Tax: ") + Kit.money(gross - net)
                            + "\n" + T(c, "含税：", "含稅：", "Gross: ") + Kit.money(gross);
                }));

        Tools.add(Tools.t("money.roi", "money", "投资回报率", "投資報酬率", "ROI",
                "投入多少、拿回多少、放了几年", "投入多少、拿回多少、放了幾年", "Return on investment, annualised.",
                new Tool.In[]{I("投入", "投入", "Invested", "例如 10000", "例如 10000", "e.g. 10000"),
                        I("拿回", "拿回", "Returned", "例如 15000", "例如 15000", "e.g. 15000"),
                        I("年数", "年數", "Years", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    double p = Extra.n(in, 0), f = Extra.n(in, 1), y = Extra.n(in, 2);
                    if (p <= 0 || y <= 0) throw new IllegalArgumentException("zero");
                    double roi = (f - p) / p;
                    double cagr = Math.pow(f / p, 1 / y) - 1;
                    return T(c, "总回报：", "總報酬：", "Total return: ") + Kit.fmt(roi * 100, 2) + "%"
                            + "\n" + T(c, "年化：", "年化：", "Annualised: ") + Kit.fmt(cagr * 100, 2) + "%"
                            + "\n" + T(c, "赚了：", "賺了：", "Profit: ") + Kit.money(f - p);
                }));

        Tools.add(Tools.t("money.payback", "money", "回本周期", "回本週期", "Payback period",
                "投入一笔，每月能省或赚多少，多久回本", "投入一筆，每月能省或賺多少，多久回本", "Months until the investment pays back.",
                new Tool.In[]{I("投入", "投入", "Cost", "例如 3600", "例如 3600", "e.g. 3600"),
                        I("每月收益或节省", "每月收益或節省", "Monthly saving", "例如 300", "例如 300", "e.g. 300")},
                (c, in) -> {
                    double cost = Extra.n(in, 0), m = Extra.n(in, 1);
                    if (m <= 0) throw new IllegalArgumentException("zero");
                    double months = cost / m;
                    return T(c, "回本：", "回本：", "Payback: ") + Kit.fmt(months, 1) + T(c, " 个月", " 個月", " months")
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.fmt(months / 12, 2) + T(c, " 年", " 年", " years");
                }));

        Tools.add(Tools.tLong("money.breakeven", "money", "盈亏平衡", "損益平衡", "Break-even",
                "固定成本、单价、单件变动成本，算保本销量", "固定成本、單價、單件變動成本，算保本銷量", "Units needed to break even.",
                new Tool.In[]{I("固定成本", "固定成本", "Fixed cost", "例如 20000", "例如 20000", "e.g. 20000"),
                        I("单价", "單價", "Price", "例如 50", "例如 50", "e.g. 50"),
                        I("单件变动成本", "單件變動成本", "Variable cost", "例如 30", "例如 30", "e.g. 30")},
                (c, in) -> {
                    double f = Extra.n(in, 0), p = Extra.n(in, 1), v = Extra.n(in, 2);
                    double margin = p - v;
                    if (margin <= 0) throw new IllegalArgumentException("zero");
                    double units = f / margin;
                    return T(c, "保本销量：", "保本銷量：", "Break-even units: ") + Kit.fmt(Math.ceil(units), 0)
                            + "\n" + T(c, "保本销售额：", "保本銷售額：", "Break-even revenue: ") + Kit.money(Math.ceil(units) * p)
                            + "\n" + T(c, "单件毛利：", "單件毛利：", "Unit margin: ") + Kit.money(margin);
                }));

        Tools.add(Tools.t("money.raise", "money", "涨薪幅度", "調薪幅度", "Raise",
                "原工资和新工资，涨了多少", "原工資和新工資，漲了多少", "How much a raise is.",
                new Tool.In[]{I("原月薪", "原月薪", "Before", "例如 8000", "例如 8000", "e.g. 8000"),
                        I("新月薪", "新月薪", "After", "例如 9200", "例如 9200", "e.g. 9200")},
                (c, in) -> {
                    double a = Extra.n(in, 0), b = Extra.n(in, 1);
                    if (a <= 0) throw new IllegalArgumentException("zero");
                    return T(c, "涨幅：", "漲幅：", "Raise: ") + Kit.fmt((b - a) / a * 100, 2) + "%"
                            + "\n" + T(c, "每月多：", "每月多：", "Monthly gain: ") + Kit.money(b - a)
                            + "\n" + T(c, "一年多：", "一年多：", "Yearly gain: ") + Kit.money((b - a) * 12);
                }));

        Tools.add(Tools.t("money.commission", "money", "佣金与到手", "佣金與到手", "Commission",
                "成交额、佣金比例、税费，算到手多少", "成交額、佣金比例、稅費，算到手多少", "Commission and what you keep.",
                new Tool.In[]{I("成交额", "成交額", "Deal amount", "例如 20000", "例如 20000", "e.g. 20000"),
                        I("佣金比例 %", "佣金比例 %", "Commission %", "例如 5", "例如 5", "e.g. 5"),
                        I("税费 %", "稅費 %", "Tax %", "可填 0", "可填 0", "may be 0")},
                (c, in) -> {
                    double deal = Extra.n(in, 0), rate = Extra.n(in, 1) / 100;
                    double tax = in.length > 2 && !in[2].trim().isEmpty() ? Extra.n(in, 2) / 100 : 0;
                    double commission = deal * rate;
                    return T(c, "佣金：", "佣金：", "Commission: ") + Kit.money(commission)
                            + "\n" + T(c, "税费：", "稅費：", "Tax: ") + Kit.money(commission * tax)
                            + "\n" + T(c, "到手：", "到手：", "Net: ") + Kit.money(commission * (1 - tax));
                }));

        Tools.add(Tools.t("money.apr", "money", "名义利率转实际", "名目利率轉實際", "APR to effective",
                "按月复利时的实际年利率", "依月複利時的實際年利率", "Effective annual rate from a nominal APR.",
                new Tool.In[]{I("名义年利率 %", "名目年利率 %", "Nominal APR %", "例如 12", "例如 12", "e.g. 12"),
                        I("每年复利次数", "每年複利次數", "Compounds per year", "例如 12", "例如 12", "e.g. 12")},
                (c, in) -> {
                    double apr = Extra.n(in, 0) / 100, n = Extra.n(in, 1);
                    if (n <= 0) throw new IllegalArgumentException("zero");
                    double eff = Math.pow(1 + apr / n, n) - 1;
                    return T(c, "实际年利率：", "實際年利率：", "Effective APR: ") + Kit.fmt(eff * 100, 3) + "%"
                            + "\n" + T(c, "差额：", "差額：", "Difference: ") + Kit.fmt((eff - apr) * 100, 3) + " 个百分点";
                }));
    }

    // ================= 时间 =================
    private static void time() {
        Tools.add(Tools.t("time.season", "time", "日期查季节", "日期查季節", "Season",
                "按北半球节气粗略给出季节", "依北半球節氣粗略給出季節", "Northern-hemisphere season.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setTimeInMillis(Kit.flexibleDate(in[0]));
                    int m = cal.get(Calendar.MONTH) + 1, d = cal.get(Calendar.DAY_OF_MONTH);
                    int md = m * 100 + d;
                    String s = md >= 320 && md < 621 ? T(c, "春季", "春季", "Spring")
                            : md >= 621 && md < 923 ? T(c, "夏季", "夏季", "Summer")
                            : md >= 923 && md < 1221 ? T(c, "秋季", "秋季", "Autumn")
                            : T(c, "冬季", "冬季", "Winter");
                    return Kit.date(cal.getTimeInMillis(), "yyyy-MM-dd") + "  " + s;
                }));

        Tools.add(Tools.t("time.moonphase", "time", "月相", "月相", "Moon phase",
                "按 29.53 天周期粗略推算月相", "依 29.53 天週期粗略推算月相", "Rough moon phase from a known new moon.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    long ms = Kit.flexibleDate(in[0]);
                    long known = 947182440000L;
                    double days = ((ms - known) / 86400000.0) % 29.530588;
                    if (days < 0) days += 29.530588;
                    String name;
                    if (days < 1.85) name = T(c, "新月", "新月", "New moon");
                    else if (days < 5.54) name = T(c, "娥眉月", "娥眉月", "Waxing crescent");
                    else if (days < 9.23) name = T(c, "上弦月", "上弦月", "First quarter");
                    else if (days < 12.91) name = T(c, "盈凸月", "盈凸月", "Waxing gibbous");
                    else if (days < 16.61) name = T(c, "满月", "滿月", "Full moon");
                    else if (days < 20.30) name = T(c, "亏凸月", "虧凸月", "Waning gibbous");
                    else if (days < 23.99) name = T(c, "下弦月", "下弦月", "Last quarter");
                    else if (days < 27.68) name = T(c, "残月", "殘月", "Waning crescent");
                    else name = T(c, "新月", "新月", "New moon");
                    return name + "\n" + T(c, "月龄约 ", "月齡約 ", "Age ≈ ") + Kit.fmt(days, 1) + T(c, " 天", " 天", " days");
                }));

        Tools.add(Tools.t("time.addmonths", "time", "日期加月数", "日期加月數", "Add months",
                "加几个月后是哪天，合同到期常用", "加幾個月後是哪天，合約到期常用", "Date after N months.",
                new Tool.In[]{I("起始日期", "起始日期", "Start date", "2026-01-31", "2026-01-31", "2026-01-31"),
                        I("加几个月", "加幾個月", "Months", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setTimeInMillis(Kit.flexibleDate(in[0]));
                    int day = cal.get(Calendar.DAY_OF_MONTH);
                    cal.add(Calendar.MONTH, (int) Extra.n(in, 1));
                    if (cal.get(Calendar.DAY_OF_MONTH) < day)
                        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                    return Kit.date(cal.getTimeInMillis(), "yyyy-MM-dd")
                            + "\n" + T(c, "星期", "星期", "Weekday ") + Kit.date(cal.getTimeInMillis(), "EEEE");
                }));

        Tools.add(Tools.t("time.weekofmonth", "time", "本月第几周", "本月第幾週", "Week of month",
                "这个日期落在本月的第几周", "這個日期落在本月的第幾週", "Which week of the month.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setTimeInMillis(Kit.flexibleDate(in[0]));
                    int n = cal.get(Calendar.WEEK_OF_MONTH);
                    return Kit.date(cal.getTimeInMillis(), "yyyy-MM-dd")
                            + "\n" + T(c, "本月第 ", "本月第 ", "Week ") + n + T(c, " 周", " 週", " of the month")
                            + "\n" + T(c, "本年第 ", "本年第 ", "Week ") + cal.get(Calendar.WEEK_OF_YEAR) + T(c, " 周", " 週", " of the year");
                }));

        Tools.add(Tools.t("time.tzoffset", "time", "时区偏移查询", "時區偏移查詢", "Timezone offset",
                "给时区名，看现在偏移几小时", "給時區名，看現在偏移幾小時", "Current offset of a timezone name.",
                new Tool.In[]{I("时区名", "時區名", "Timezone", "例如 Asia/Shanghai", "例如 Asia/Shanghai", "e.g. Asia/Shanghai")},
                (c, in) -> {
                    String id = in[0].trim();
                    TimeZone tz = TimeZone.getTimeZone(id);
                    if ("GMT".equals(tz.getID()) && !id.startsWith("GMT") && !id.equals("UTC"))
                        throw new IllegalArgumentException("tz");
                    int off = tz.getOffset(System.currentTimeMillis());
                    double h = off / 3600000.0;
                    return id + "\nUTC" + (h >= 0 ? "+" : "") + Kit.fmt(h, 1)
                            + "\n" + T(c, "当地现在：", "當地現在：", "Local now: ") + Kit.date(System.currentTimeMillis() + off, "yyyy-MM-dd HH:mm");
                }));

        Tools.add(Tools.tLong("time.quarter", "time", "季度与财季", "季度與財季", "Quarter",
                "日期属于哪个季度，顺带给出起止", "日期屬於哪個季度，順帶給出起止", "Quarter of a date with its range.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    Calendar cal = Calendar.getInstance(Locale.US);
                    cal.setTimeInMillis(Kit.flexibleDate(in[0]));
                    int y = cal.get(Calendar.YEAR), m = cal.get(Calendar.MONTH);
                    int q = m / 3 + 1;
                    return y + " Q" + q + "\n"
                            + T(c, "起：", "起：", "From: ") + y + "-" + String.format(Locale.US, "%02d", (q - 1) * 3 + 1) + "-01"
                            + "\n" + T(c, "止：", "止：", "To: ") + y + "-" + String.format(Locale.US, "%02d", q * 3) + "-"
                            + (q == 1 ? "31" : q == 2 ? "30" : "31");
                }));
    }

    // ================= 随机 =================
    private static void rand() {
        Tools.add(Tools.t("rand.hex", "rand", "随机十六进制", "隨機十六進位", "Random hex",
                "生成一段随机十六进制，颜色、密钥前缀都能用", "產生一段隨機十六進位，顏色、金鑰前綴都能用", "A random hex string.",
                new Tool.In[]{I("字节数", "位元組數", "Bytes", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    int n = Math.max(1, Math.min(64, (int) Extra.n(in, 0)));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < n; i++) sb.append(String.format(Locale.US, "%02X", RND.nextInt(256)));
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("rand.numlist", "rand", "随机数列", "隨機數列", "Random numbers",
                "在范围内生成 N 个整数，可要求不重复", "在範圍內產生 N 個整數，可要求不重複", "N integers in a range.",
                new Tool.In[]{I("最小值", "最小值", "Min", "例如 1", "例如 1", "e.g. 1"),
                        I("最大值", "最大值", "Max", "例如 100", "例如 100", "e.g. 100"),
                        I("个数", "個數", "Count", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    int lo = (int) Extra.n(in, 0), hi = (int) Extra.n(in, 1), n = (int) Extra.n(in, 2);
                    if (hi < lo || n < 1 || n > 200) throw new IllegalArgumentException("range");
                    List<String> out = new ArrayList<>();
                    int span = hi - lo + 1;
                    if (n <= span) {
                        List<Integer> pool = new ArrayList<>();
                        for (int i = 0; i < span; i++) pool.add(lo + i);
                        Collections.shuffle(pool, RND);
                        for (int i = 0; i < n; i++) out.add(String.valueOf(pool.get(i)));
                    } else {
                        for (int i = 0; i < n; i++) out.add(String.valueOf(lo + RND.nextInt(span)));
                    }
                    return Kit.join(out, ", ") + "\n" + T(c, "共 ", "共 ", "") + n + T(c, " 个", " 個", " values");
                }));

        Tools.add(Tools.tLong("rand.pickmany", "rand", "抽多个不重复", "抽多個不重複", "Draw several",
                "从名单里一次抽几个，不重复", "從名單裡一次抽幾個，不重複", "Draw several distinct names.",
                new Tool.In[]{M("名单", "名單", "Names", "一行一个", "一行一個", "one per line"),
                        I("抽几个", "抽幾個", "Count", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    List<String> pool = new ArrayList<>();
                    for (String x : Kit.splitLines(in[0])) if (!x.trim().isEmpty()) pool.add(x.trim());
                    int n = (int) Extra.n(in, 1);
                    if (pool.isEmpty() || n < 1 || n > pool.size()) throw new IllegalArgumentException("range");
                    Collections.shuffle(pool, RND);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < n; i++) sb.append(i + 1).append(". ").append(pool.get(i)).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("rand.letters", "rand", "随机字母串", "隨機字母串", "Random letters",
                "生成随机英文字母，做占位符正合适", "產生隨機英文字母，做佔位符正合適", "A random letter string.",
                new Tool.In[]{I("长度", "長度", "Length", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    int n = Math.max(1, Math.min(64, (int) Extra.n(in, 0)));
                    String pool = "abcdefghijkmnpqrstuvwxyz";
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < n; i++) sb.append(pool.charAt(RND.nextInt(pool.length())));
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("rand.shufflenum", "rand", "打乱 1 到 N", "打亂 1 到 N", "Shuffle 1..N",
                "把 1 到 N 打乱顺序，分组抽人很好用", "把 1 到 N 打亂順序，分組抽人很好用", "Numbers 1..N in random order.",
                new Tool.In[]{I("N", "N", "N", "例如 10", "例如 10", "e.g. 10")},
                (c, in) -> {
                    int n = (int) Extra.n(in, 0);
                    if (n < 1 || n > 500) throw new IllegalArgumentException("range");
                    List<Integer> list = new ArrayList<>();
                    for (int i = 1; i <= n; i++) list.add(i);
                    Collections.shuffle(list, RND);
                    List<String> out = new ArrayList<>();
                    for (int x : list) out.add(String.valueOf(x));
                    return Kit.join(out, " ");
                }));
    }

    // ================= 颜色 =================
    private static void color() {
        Tools.add(Tools.t("color.texton", "color", "搭配文字色", "搭配文字色", "Text on colour",
                "这个背景上用黑字还是白字更清楚", "這個背景上用黑字還是白字更清楚", "Black or white text on this background.",
                new Tool.In[]{I("背景色", "背景色", "Background", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    int bg = Kit.color(in[0]);
                    double l = Kit.luminance(bg);
                    int black = Kit.rgb(0, 0, 0), white = Kit.rgb(255, 255, 255);
                    double cb = contrast(bg, black), cw = contrast(bg, white);
                    return T(c, "推荐：", "推薦：", "Use: ") + (cb >= cw ? T(c, "黑字", "黑字", "black text") : T(c, "白字", "白字", "white text"))
                            + "\n" + T(c, "黑字对比度：", "黑字對比度：", "Black: ") + Kit.fmt(cb, 2)
                            + "\n" + T(c, "白字对比度：", "白字對比度：", "White: ") + Kit.fmt(cw, 2)
                            + "\n" + T(c, "亮度：", "亮度：", "Luminance: ") + Kit.fmt(l * 100, 1) + "%";
                }));

        Tools.add(Tools.t("color.saturate", "color", "饱和度调整", "飽和度調整", "Saturate",
                "调高或调低饱和度，比如 -20 或 15", "調高或調低飽和度，比如 -20 或 15", "Raise or lower saturation.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C"),
                        I("调整百分点", "調整百分點", "Delta %", "例如 -20", "例如 -20", "e.g. -20")},
                (c, in) -> {
                    double[] hsl = Kit.hsl(Kit.color(in[0]));
                    double s = Math.max(0, Math.min(1, hsl[1] + Extra.n(in, 1) / 100));
                    return Kit.hexOf(Kit.fromHsl(hsl[0], s, hsl[2]))
                            + "\n" + T(c, "饱和度：", "飽和度：", "Saturation: ") + Kit.fmt(s * 100, 0) + "%";
                }));

        Tools.add(Tools.t("color.hue", "color", "色相旋转", "色相旋轉", "Rotate hue",
                "色相转多少度，快速找邻近色", "色相轉多少度，快速找鄰近色", "Rotate the hue by degrees.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C"),
                        I("旋转角度", "旋轉角度", "Degrees", "例如 30", "例如 30", "e.g. 30")},
                (c, in) -> {
                    double[] hsl = Kit.hsl(Kit.color(in[0]));
                    double h = (hsl[0] + Extra.n(in, 1)) % 360;
                    if (h < 0) h += 360;
                    return Kit.hexOf(Kit.fromHsl(h, hsl[1], hsl[2]))
                            + "\n" + T(c, "新色相：", "新色相：", "Hue: ") + Kit.fmt(h, 0) + "°";
                }));

        Tools.add(Tools.t("color.nearest", "color", "近似颜色名", "近似顏色名", "Nearest name",
                "给出最接近的常见颜色名，描述配色时用", "給出最接近的常見顏色名，描述配色時用", "Closest common colour name.",
                new Tool.In[]{I("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C")},
                (c, in) -> {
                    String[] names = {"黑", "深灰", "灰", "浅灰", "白", "红", "橙", "黄", "黄绿", "绿",
                            "青绿", "青", "天蓝", "蓝", "靛蓝", "紫", "品红", "粉"};
                    int[] refs = {0x000000, 0x333333, 0x808080, 0xBFBFBF, 0xFFFFFF, 0xD32F2F, 0xF57C00, 0xFBC02D,
                            0xAFB42B, 0x388E3C, 0x16B98C, 0x00ACC1, 0x039BE5, 0x1E63C8, 0x3949AB, 0x8E24AA,
                            0xD81B60, 0xF48FB1};
                    int target = Kit.color(in[0]);
                    int best = 0;
                    double bd = Double.MAX_VALUE;
                    for (int i = 0; i < refs.length; i++) {
                        double d = Math.pow(Kit.channel(refs[i], 16) - Kit.channel(target, 16), 2)
                                + Math.pow(Kit.channel(refs[i], 8) - Kit.channel(target, 8), 2)
                                + Math.pow(Kit.channel(refs[i], 0) - Kit.channel(target, 0), 2);
                        if (d < bd) { bd = d; best = i; }
                    }
                    return names[best] + "\n" + T(c, "参考色：", "參考色：", "Reference: ") + Kit.hexOf(refs[best])
                            + "\n" + T(c, "距离：", "距離：", "Distance: ") + Kit.fmt(Math.sqrt(bd), 1);
                }));

        Tools.add(Tools.t("color.over", "color", "半透明叠加", "半透明疊加", "Overlay colour",
                "把一层半透明色盖在背景上，算出实际颜色", "把一層半透明色蓋在背景上，算出實際顏色", "Composite a translucent layer over a background.",
                new Tool.In[]{I("前景色", "前景色", "Foreground", "#16B98C", "#16B98C", "#16B98C"),
                        I("不透明度 %", "不透明度 %", "Opacity %", "例如 30", "例如 30", "e.g. 30"),
                        I("背景色", "背景色", "Background", "#F5FAF8", "#F5FAF8", "#F5FAF8")},
                (c, in) -> {
                    int fg = Kit.color(in[0]), bg = Kit.color(in.length > 2 ? in[2] : "#F5FAF8");
                    double a = Math.max(0, Math.min(100, Extra.n(in, 1))) / 100;
                    int r = (int) Math.round(Kit.channel(fg, 16) * a + Kit.channel(bg, 16) * (1 - a));
                    int g = (int) Math.round(Kit.channel(fg, 8) * a + Kit.channel(bg, 8) * (1 - a));
                    int b = (int) Math.round(Kit.channel(fg, 0) * a + Kit.channel(bg, 0) * (1 - a));
                    return Kit.hexOf(Kit.rgb(r, g, b)) + "\n" + T(c, "相当于：", "相當於：", "Equals ") + "rgba(" + r + ", " + g + ", " + b + ", " + Kit.fmt(a, 2) + ")";
                }));
    }

    private static double contrast(int a, int b) {
        double la = Kit.luminance(a), lb = Kit.luminance(b);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    // ================= 开发 =================
    private static void dev() {
        Tools.add(Tools.tLong("dev.jsontype", "dev", "推断 JSON 类型", "推斷 JSON 類型", "JSON types",
                "逐字段列出类型，对接接口时核对", "逐欄位列出類型，對接介面時核對", "Per-field types in a JSON object.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    org.json.JSONObject o = new org.json.JSONObject(in[0].trim());
                    StringBuilder sb = new StringBuilder();
                    java.util.Iterator<String> it = o.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        Object v = o.get(k);
                        String t = v == null || v == org.json.JSONObject.NULL ? "null"
                                : v instanceof org.json.JSONObject ? "object"
                                : v instanceof org.json.JSONArray ? "array"
                                : v instanceof Boolean ? "boolean"
                                : v instanceof Number ? (v instanceof Double || v instanceof Float ? "number(float)" : "number(int)")
                                : "string";
                        sb.append(k).append(" : ").append(t).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.jsonflatten", "dev", "JSON 扁平化", "JSON 扁平化", "Flatten JSON",
                "把嵌套结构摊平成 a.b.0.c = 值", "把巢狀結構攤平成 a.b.0.c = 值", "Flatten nesting into dotted paths.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    Object root = new org.json.JSONTokener(in[0].trim()).nextValue();
                    List<String> out = new ArrayList<>();
                    flatten(root, "", out);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < Math.min(out.size(), 200); i++) sb.append(out.get(i)).append('\n');
                    if (out.isEmpty()) throw new IllegalArgumentException("empty");
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.tableextract", "dev", "提取表格行", "提取表格列", "Extract table",
                "把 HTML 表格里的每行每格拆出来，用竖线分隔", "把 HTML 表格裡的每列每格拆出來，用直線分隔", "HTML table cells, pipe separated.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    Matcher tr = Pattern.compile("<tr[^>]*>(.*?)</tr>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(in[0]);
                    StringBuilder sb = new StringBuilder();
                    int rows = 0;
                    while (tr.find() && rows < 100) {
                        List<String> cells = new ArrayList<>();
                        Matcher td = Pattern.compile("<t[dh][^>]*>(.*?)</t[dh]>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(tr.group(1));
                        while (td.find()) cells.add(td.group(1).replaceAll("<[^>]+>", "").trim());
                        if (!cells.isEmpty()) { sb.append(Kit.join(cells, " | ")).append('\n'); rows++; }
                    }
                    return rows == 0 ? T(c, "没找到表格行。", "沒找到表格列。", "No table rows found.") : sb.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.cron", "dev", "cron 表达式解释", "cron 表達式解釋", "Explain cron",
                "五段式 cron 逐段翻译成人话", "五段式 cron 逐段翻譯成人話", "Translate a five-field cron expression.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    String[] p = in[0].trim().split("\\s+");
                    if (p.length < 5) throw new IllegalArgumentException("cron");
                    StringBuilder sb = new StringBuilder();
                    sb.append(T(c, "分：", "分：", "Minute: ")).append(field(c, p[0], 0, 59)).append('\n');
                    sb.append(T(c, "时：", "時：", "Hour: ")).append(field(c, p[1], 0, 23)).append('\n');
                    sb.append(T(c, "日：", "日：", "Day: ")).append(field(c, p[2], 1, 31)).append('\n');
                    sb.append(T(c, "月：", "月：", "Month: ")).append(field(c, p[3], 1, 12)).append('\n');
                    sb.append(T(c, "周：", "週：", "Weekday: ")).append(field(c, p[4], 0, 7)).append('\n');
                    sb.append(T(c, "规律：", "規律：", "Pattern: ")).append(summary(p));
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("dev.pathparts", "dev", "路径拆解", "路徑拆解", "Path parts",
                "目录、文件名、扩展名分开看", "目錄、檔名、副檔名分開看", "Split a path into parts.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    String p = in[0].trim().replace('\\', '/');
                    int slash = p.lastIndexOf('/');
                    String dir = slash >= 0 ? p.substring(0, slash + 1) : "";
                    String name = slash >= 0 ? p.substring(slash + 1) : p;
                    int dot = name.lastIndexOf('.');
                    String base = dot > 0 ? name.substring(0, dot) : name;
                    String ext = dot > 0 ? name.substring(dot) : "";
                    return T(c, "目录：", "目錄：", "Dir: ") + (dir.isEmpty() ? "/" : dir)
                            + "\n" + T(c, "文件：", "檔案：", "File: ") + name
                            + "\n" + T(c, "主名：", "主名：", "Base: ") + base
                            + "\n" + T(c, "扩展名：", "副檔名：", "Ext: ") + (ext.isEmpty() ? "—" : ext);
                }));

        Tools.add(Tools.tLong("dev.diff", "dev", "文本逐行对比", "文字逐行比對", "Line diff",
                "两段文字哪些行改了，标 - 和 +", "兩段文字哪些列改了，標 - 和 +", "Which lines changed, marked - and +.",
                new Tool.In[]{M("原文", "原文", "Before", "旧内容", "舊內容", "old text"),
                        M("新文", "新文", "After", "新内容", "新內容", "new text")},
                (c, in) -> {
                    String[] a = Kit.splitLines(in[0]);
                    String[] b = Kit.splitLines(in[1]);
                    StringBuilder sb = new StringBuilder();
                    int n = Math.max(a.length, b.length), changes = 0;
                    for (int i = 0; i < n; i++) {
                        String x = i < a.length ? a[i] : null;
                        String y = i < b.length ? b[i] : null;
                        if (x != null && x.equals(y)) continue;
                        if (x != null) { sb.append("- ").append(x).append('\n'); changes++; }
                        if (y != null) { sb.append("+ ").append(y).append('\n'); changes++; }
                    }
                    if (changes == 0) return T(c, "逐行完全一致。", "逐列完全一致。", "Identical, line for line.");
                    return sb.append(T(c, "共 ", "共 ", "")).append(changes).append(T(c, " 行不同", " 列不同", " lines differ")).toString();
                }));

        Tools.add(Tools.tLong("dev.env", "dev", "解析环境变量", "解析環境變數", "Parse env",
                "把 KEY=VALUE 列成表，顺手去掉引号", "把 KEY=VALUE 列成表，順手去掉引號", "KEY=VALUE pairs as a table.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    for (String line : Kit.splitLines(in[0])) {
                        String t = line.trim();
                        if (t.isEmpty() || t.startsWith("#") || !t.contains("=")) continue;
                        int eq = t.indexOf('=');
                        String k = t.substring(0, eq).trim().replaceFirst("^export\\s+", "");
                        String v = t.substring(eq + 1).trim().replaceAll("^[\"']|[\"']$", "");
                        sb.append(k).append(" = ").append(v).append('\n');
                        n++;
                    }
                    if (n == 0) throw new IllegalArgumentException("env");
                    return sb.append(T(c, "共 ", "共 ", "")).append(n).append(T(c, " 项", " 項", " entries")).toString();
                }));

        Tools.add(Tools.t("dev.jsonsum", "dev", "JSON 数值求和", "JSON 數值求和", "Sum JSON numbers",
                "把 JSON 里所有数字字段加起来", "把 JSON 裡所有數字欄位加起來", "Add every numeric field.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    Object root = new org.json.JSONTokener(in[0].trim()).nextValue();
                    double[] sum = new double[2];
                    sumNumbers(root, sum);
                    if ((int) sum[1] == 0) throw new IllegalArgumentException("none");
                    return T(c, "合计：", "合計：", "Sum: ") + Kit.fmt(sum[0], 4)
                            + "\n" + T(c, "数字字段：", "數字欄位：", "Numeric fields: ") + (int) sum[1];
                }));

        Tools.add(Tools.tLong("dev.csvsort", "dev", "CSV 按列排序", "CSV 依欄排序", "Sort CSV",
                "指定第几列，数字按大小、其他按字典序", "指定第幾欄，數字依大小、其他依字典序", "Sort rows by a column.",
                new Tool.In[]{Tools.textIn(), I("按第几列（从 1 数）", "依第幾欄（從 1 數）", "Column", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    List<String> rows = new ArrayList<>();
                    for (String line : Kit.splitLines(in[0])) if (!line.trim().isEmpty()) rows.add(line);
                    if (rows.size() < 1) throw new IllegalArgumentException("empty");
                    final int col = Math.max(1, (int) Extra.n(in, 1)) - 1;
                    String head = rows.get(0);
                    final List<String> body = new ArrayList<>(rows.subList(1, rows.size()));
                    Collections.sort(body, (x, y) -> {
                        String[] a = x.split(",", -1), b = y.split(",", -1);
                        String va = col < a.length ? a[col].trim() : "";
                        String vb = col < b.length ? b[col].trim() : "";
                        try {
                            return Double.compare(Double.parseDouble(va), Double.parseDouble(vb));
                        } catch (NumberFormatException e) {
                            return va.compareTo(vb);
                        }
                    });
                    StringBuilder sb = new StringBuilder(head).append('\n');
                    for (String r : body) sb.append(r).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("dev.htmltags", "dev", "统计 HTML 标签", "統計 HTML 標籤", "HTML tags",
                "页面里用了哪些标签、各几次", "頁面裡用了哪些標籤、各幾次", "Which tags appear and how often.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    Matcher m = Pattern.compile("<([a-zA-Z][a-zA-Z0-9]*)[\\s/>]", Pattern.MULTILINE).matcher(in[0]);
                    Map<String, Integer> count = new LinkedHashMap<>();
                    while (m.find()) {
                        String t = m.group(1).toLowerCase(Locale.US);
                        count.put(t, count.containsKey(t) ? count.get(t) + 1 : 1);
                    }
                    if (count.isEmpty()) throw new IllegalArgumentException("none");
                    List<Map.Entry<String, Integer>> list = new ArrayList<>(count.entrySet());
                    Collections.sort(list, (x, y) -> y.getValue() - x.getValue());
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < Math.min(list.size(), 30); i++)
                        sb.append(list.get(i).getKey()).append(" × ").append(list.get(i).getValue()).append('\n');
                    return sb.toString().trim();
                }));
    }

    private static void flatten(Object o, String prefix, List<String> out) throws Exception {
        if (out.size() > 200) return;
        if (o instanceof org.json.JSONObject) {
            org.json.JSONObject jo = (org.json.JSONObject) o;
            java.util.Iterator<String> it = jo.keys();
            while (it.hasNext()) {
                String k = it.next();
                flatten(jo.get(k), prefix.isEmpty() ? k : prefix + "." + k, out);
            }
        } else if (o instanceof org.json.JSONArray) {
            org.json.JSONArray ja = (org.json.JSONArray) o;
            for (int i = 0; i < ja.length(); i++) flatten(ja.get(i), prefix + "." + i, out);
        } else if (o == null || o == org.json.JSONObject.NULL) {
            out.add(prefix + " = null");
        } else {
            out.add(prefix + " = " + o);
        }
    }

    private static void sumNumbers(Object o, double[] acc) throws Exception {
        if (o instanceof org.json.JSONObject) {
            org.json.JSONObject jo = (org.json.JSONObject) o;
            java.util.Iterator<String> it = jo.keys();
            while (it.hasNext()) sumNumbers(jo.get(it.next()), acc);
        } else if (o instanceof org.json.JSONArray) {
            org.json.JSONArray ja = (org.json.JSONArray) o;
            for (int i = 0; i < ja.length(); i++) sumNumbers(ja.get(i), acc);
        } else if (o instanceof Number) {
            acc[0] += ((Number) o).doubleValue();
            acc[1]++;
        }
    }

    private static String field(Context c, String f, int lo, int hi) {
        if ("*".equals(f)) return T(c, "每个", "每個", "every");
        if (f.startsWith("*/")) return T(c, "每 ", "每 ", "every ") + f.substring(2) + T(c, " 一次", " 一次", "");
        if (f.contains("-")) return f.replace("-", T(c, " 到 ", " 到 ", " to "));
        if (f.contains(",")) return f.replace(",", T(c, "、", "、", ", "));
        return f;
    }

    private static String summary(String[] p) {
        if ("*".equals(p[0]) && "*".equals(p[1])) return "每分钟/每小时都跑（看分钟位）";
        if (p[1].startsWith("*/")) return "每 " + p[1].substring(2) + " 小时";
        if ("*".equals(p[0])) return "每小时整点";
        return "每天 " + p[1] + ":" + (p[0].length() == 1 ? "0" + p[0] : p[0]);
    }

    // ================= 网络 =================
    private static void net() {
        Tools.add(Tools.tLong("net.ua", "net", "解析 User-Agent", "解析 User-Agent", "Parse UA",
                "看出浏览器、系统、是不是手机", "看出瀏覽器、系統、是不是手機", "Browser, OS and device type.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    String ua = in[0];
                    String os = ua.contains("Android") ? "Android"
                            : ua.contains("iPhone") || ua.contains("iPad") ? "iOS"
                            : ua.contains("Windows") ? "Windows"
                            : ua.contains("Mac OS X") ? "macOS"
                            : ua.contains("Linux") ? "Linux" : T(c, "未知", "未知", "Unknown");
                    String browser = ua.contains("Edg/") ? "Edge"
                            : ua.contains("Chrome/") ? "Chrome"
                            : ua.contains("Firefox/") ? "Firefox"
                            : ua.contains("Safari/") ? "Safari"
                            : ua.contains("curl/") ? "curl" : T(c, "未知", "未知", "Unknown");
                    boolean mobile = ua.contains("Mobile") || ua.contains("Android") || ua.contains("iPhone");
                    Matcher m = Pattern.compile("(Chrome|Firefox|Version|Edg)/([0-9.]+)").matcher(ua);
                    String ver = m.find() ? m.group(2) : "—";
                    return T(c, "系统：", "系統：", "OS: ") + os
                            + "\n" + T(c, "浏览器：", "瀏覽器：", "Browser: ") + browser
                            + "\n" + T(c, "版本：", "版本：", "Version: ") + ver
                            + "\n" + T(c, "设备：", "裝置：", "Device: ") + (mobile ? T(c, "手机或平板", "手機或平板", "mobile") : T(c, "桌面", "桌面", "desktop"));
                }));

        Tools.add(Tools.tLong("net.cookie", "net", "解析 Cookie", "解析 Cookie", "Parse cookies",
                "把一串 Cookie 拆成键值表", "把一串 Cookie 拆成鍵值表", "Cookie header into key/value pairs.",
                new Tool.In[]{Tools.textIn()},
                (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    int n = 0;
                    for (String part : in[0].split(";")) {
                        String t = part.trim();
                        if (t.isEmpty()) continue;
                        int eq = t.indexOf('=');
                        String k = eq >= 0 ? t.substring(0, eq).trim() : t;
                        String v = eq >= 0 ? t.substring(eq + 1).trim() : "";
                        sb.append(k).append(" = ").append(v).append('\n');
                        n++;
                    }
                    if (n == 0) throw new IllegalArgumentException("cookie");
                    return sb.append(T(c, "共 ", "共 ", "")).append(n).append(T(c, " 项", " 項", " cookies")).toString();
                }));

        Tools.add(Tools.t("net.ipclass", "net", "IP 类别判断", "IP 類別判斷", "IP class",
                "A/B/C 类、私有段、保留段一眼看清", "A/B/C 類、私有段、保留段一眼看清", "Class, private and reserved ranges.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    long v = Extra3.ipToLong(in[0].trim());
                    int first = (int) ((v >> 24) & 255), second = (int) ((v >> 16) & 255);
                    String cls = first < 128 ? "A" : first < 192 ? "B" : first < 224 ? "C" : first < 240 ? "D（组播）" : "E（保留）";
                    String kind = first == 10 ? T(c, "私有", "私有", "private")
                            : first == 172 && second >= 16 && second <= 31 ? T(c, "私有", "私有", "private")
                            : first == 192 && second == 168 ? T(c, "私有", "私有", "private")
                            : first == 127 ? T(c, "回环", "回環", "loopback")
                            : first == 169 && second == 254 ? T(c, "链路本地", "鏈路本機", "link-local")
                            : T(c, "公网", "公網", "public");
                    return T(c, "类别：", "類別：", "Class: ") + cls
                            + "\n" + T(c, "属性：", "屬性：", "Scope: ") + kind;
                }));

        Tools.add(Tools.t("net.dltime", "net", "下载耗时估算", "下載耗時估算", "Download time",
                "文件多大、网速多少，算要等多久", "檔案多大、網速多少，算要等多久", "How long a download takes.",
                new Tool.In[]{I("文件大小 MB", "檔案大小 MB", "Size MB", "例如 800", "例如 800", "e.g. 800"),
                        I("带宽 Mbps", "頻寬 Mbps", "Speed Mbps", "例如 100", "例如 100", "e.g. 100")},
                (c, in) -> {
                    double mb = Extra.n(in, 0), mbps = Extra.n(in, 1);
                    if (mbps <= 0) throw new IllegalArgumentException("zero");
                    double sec = mb * 8 / mbps;
                    return T(c, "理想耗时：", "理想耗時：", "Ideal: ") + Kit.fmt(sec, 1) + T(c, " 秒", " 秒", " s")
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.fmt(sec / 60, 2) + T(c, " 分钟", " 分鐘", " min")
                            + "\n" + T(c, "按实际七成速度：", "依實際七成速度：", "At 70%: ") + Kit.fmt(sec / 0.7 / 60, 1) + T(c, " 分钟", " 分鐘", " min");
                }));

        Tools.add(Tools.tLong("net.subnetsplit", "net", "网段切分", "網段切分", "Split subnet",
                "把一个大网段切成更小的 /N 子网", "把一個大網段切成更小的 /N 子網", "Split a subnet into smaller blocks.",
                new Tool.In[]{I("网段", "網段", "Subnet", "192.168.0.0/16", "192.168.0.0/16", "192.168.0.0/16"),
                        I("新前缀", "新前綴", "New prefix", "例如 24", "例如 24", "e.g. 24")},
                (c, in) -> {
                    String s = in[1].trim();
                    String net = in[0].trim();
                    if (!net.contains("/")) throw new IllegalArgumentException("ip");
                    int oldPrefix = Integer.parseInt(net.substring(net.indexOf('/') + 1));
                    int newPrefix = (int) Extra.n(in, 1);
                    if (newPrefix < oldPrefix || newPrefix > 32) throw new IllegalArgumentException("range");
                    long base = Extra3.ipToLong(net.substring(0, net.indexOf('/')));
                    long oldMask = oldPrefix == 0 ? 0 : (0xFFFFFFFFL << (32 - oldPrefix)) & 0xFFFFFFFFL;
                    long start = base & oldMask;
                    long step = 1L << (32 - newPrefix);
                    long count = 1L << (newPrefix - oldPrefix);
                    StringBuilder sb = new StringBuilder();
                    for (long i = 0; i < Math.min(count, 8); i++) {
                        sb.append(Extra3.longToIp(start + i * step)).append('/').append(newPrefix).append('\n');
                    }
                    if (count > 8) sb.append("… ").append(T(c, "共 ", "共 ", "total ")).append(count).append(T(c, " 个", " 個", " subnets"));
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("net.urlsec", "net", "URL 安全检查", "URL 安全檢查", "Check URL",
                "是不是 https、端口是否标准、有没有明文参数", "是不是 https、埠是否標準、有沒有明文參數", "Protocol, port and query exposure.",
                new Tool.In[]{Tools.lineIn()},
                (c, in) -> {
                    java.net.URL u;
                    try { u = new java.net.URL(in[0].trim()); }
                    catch (java.net.MalformedURLException e) { throw new IllegalArgumentException("url"); }
                    String proto = u.getProtocol();
                    int port = u.getPort();
                    boolean https = "https".equalsIgnoreCase(proto);
                    boolean std = port < 0 || (https ? port == 443 : port == 80);
                    boolean hasQuery = u.getQuery() != null && !u.getQuery().isEmpty();
                    StringBuilder sb = new StringBuilder();
                    sb.append(https ? T(c, "✓ 使用了加密传输", "✓ 使用了加密傳輸", "✓ encrypted") : T(c, "✗ 明文传输，别传敏感信息", "✗ 明文傳輸，別傳敏感資訊", "✗ plaintext"));
                    sb.append('\n').append(std ? T(c, "✓ 端口正常", "✓ 埠正常", "✓ standard port") : T(c, "· 非常规端口 ", "· 非常規埠 ", "· unusual port ") + port);
                    if (hasQuery) sb.append('\n').append(T(c, "· 带查询参数，注意别把隐私拼在链接里", "· 帶查詢參數，注意別把隱私拼在連結裡", "· has query string; avoid private data in URLs"));
                    return sb.toString();
                }));
    }

    // ================= 健康 =================
    private static void health() {
        Tools.add(Tools.tLong("health.macro", "health", "三大营养素分配", "三大營養素分配", "Macros",
                "每天总热量拆成碳水、蛋白、脂肪的克数", "每天總熱量拆成碳水、蛋白、脂肪的公克數", "Split daily calories into macros.",
                new Tool.In[]{I("每日热量 kcal", "每日熱量 kcal", "Calories", "例如 2000", "例如 2000", "e.g. 2000"),
                        I("蛋白比例 %", "蛋白比例 %", "Protein %", "例如 30", "例如 30", "e.g. 30"),
                        I("脂肪比例 %", "脂肪比例 %", "Fat %", "例如 25", "例如 25", "e.g. 25")},
                (c, in) -> {
                    double kcal = Extra.n(in, 0), p = Extra.n(in, 1) / 100, f = Extra.n(in, 2) / 100;
                    if (p + f >= 1) throw new IllegalArgumentException("range");
                    double carb = 1 - p - f;
                    return T(c, "碳水：", "碳水：", "Carbs: ") + Kit.fmt(kcal * carb / 4, 0) + " g（" + Kit.fmt(carb * 100, 0) + "%）"
                            + "\n" + T(c, "蛋白：", "蛋白：", "Protein: ") + Kit.fmt(kcal * p / 4, 0) + " g（" + Kit.fmt(p * 100, 0) + "%）"
                            + "\n" + T(c, "脂肪：", "脂肪：", "Fat: ") + Kit.fmt(kcal * f / 9, 0) + " g（" + Kit.fmt(f * 100, 0) + "%）";
                }));

        Tools.add(Tools.t("health.sleepdebt", "health", "睡眠债", "睡眠債", "Sleep debt",
                "这几天平均睡不够，累计缺多少", "這幾天平均睡不夠，累計缺多少", "Accumulated sleep debt.",
                new Tool.In[]{I("每天目标小时", "每天目標小時", "Goal hours", "例如 8", "例如 8", "e.g. 8"),
                        I("最近几天平均小时", "最近幾天平均小時", "Average hours", "例如 6.5", "例如 6.5", "e.g. 6.5"),
                        I("天数", "天數", "Days", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double goal = Extra.n(in, 0), avg = Extra.n(in, 1), days = Extra.n(in, 2);
                    double debt = (goal - avg) * days;
                    return T(c, "累计睡眠债：", "累計睡眠債：", "Sleep debt: ") + Kit.fmt(debt, 1) + T(c, " 小时", " 小時", " h")
                            + "\n" + (debt <= 0 ? T(c, "没有欠账，保持住。", "沒有欠帳，保持住。", "No debt — keep it up.")
                            : T(c, "大约要 ", "大約要 ", "Needs about ") + Kit.fmt(debt, 1) + T(c, " 小时的补觉，别一次补完。", " 小時的補眠，別一次補完。", " h of catch-up, spread out."));
                }));

        Tools.add(Tools.t("health.onerm", "health", "最大重量估算", "最大重量估算", "One-rep max",
                "用能做几次的重量推算极限重量", "用能做幾次的重量推算極限重量", "Estimate 1RM from a set.",
                new Tool.In[]{I("重量 kg", "重量 kg", "Weight kg", "例如 60", "例如 60", "e.g. 60"),
                        I("做了几次", "做了幾次", "Reps", "例如 8", "例如 8", "e.g. 8")},
                (c, in) -> {
                    double w = Extra.n(in, 0), r = Extra.n(in, 1);
                    if (w <= 0 || r < 1 || r > 20) throw new IllegalArgumentException("range");
                    double epley = w * (1 + r / 30.0);
                    double brzycki = w * 36 / (37 - r);
                    return T(c, "估算 1RM：", "估算 1RM：", "Estimated 1RM: ") + Kit.fmt((epley + brzycki) / 2, 1) + " kg"
                            + "\n" + T(c, "Epley：", "Epley：", "Epley: ") + Kit.fmt(epley, 1) + " kg"
                            + "\n" + T(c, "Brzycki：", "Brzycki：", "Brzycki: ") + Kit.fmt(brzycki, 1) + " kg";
                }));

        Tools.add(Tools.t("health.ffmi", "health", "去脂体重指数", "去脂體重指數", "FFMI",
                "除开脂肪的肌肉量指数，比 BMI 更能看体型", "除開脂肪的肌肉量指數，比 BMI 更能看體型", "Fat-free mass index.",
                new Tool.In[]{I("体重 kg", "體重 kg", "Weight kg", "例如 75", "例如 75", "e.g. 75"),
                        I("体脂率 %", "體脂率 %", "Body fat %", "例如 18", "例如 18", "e.g. 18"),
                        I("身高 cm", "身高 cm", "Height cm", "例如 178", "例如 178", "e.g. 178")},
                (c, in) -> {
                    double w = Extra.n(in, 0), bf = Extra.n(in, 1) / 100, h = Extra.n(in, 2) / 100;
                    if (h <= 0) throw new IllegalArgumentException("zero");
                    double ffm = w * (1 - bf);
                    double ffmi = ffm / (h * h);
                    double norm = ffmi + 6.1 * (1.8 - h);
                    return T(c, "去脂体重：", "去脂體重：", "Fat-free mass: ") + Kit.fmt(ffm, 1) + " kg"
                            + "\nFFMI：" + Kit.fmt(ffmi, 2)
                            + "\n" + T(c, "标准身高折算：", "標準身高折算：", "Height-normalised: ") + Kit.fmt(norm, 2)
                            + "\n" + (norm < 18 ? T(c, "偏瘦，肌肉量偏低。", "偏瘦，肌肉量偏低。", "Low muscle mass.")
                            : norm < 20 ? T(c, "普通水平。", "普通水準。", "Average.")
                            : norm < 22 ? T(c, "高于平均。", "高於平均。", "Above average.")
                            : T(c, "肌肉量很突出（自然训练上限附近）。", "肌肉量很突出（自然訓練上限附近）。", "Very muscular, near natural limits."));
                }));

        Tools.add(Tools.t("health.vo2max", "health", "有氧能力估算", "有氧能力估算", "VO2 max",
                "12 分钟跑多远，估算最大摄氧量", "12 分鐘跑多遠，估算最大攝氧量", "Cooper test estimate.",
                new Tool.In[]{I("12 分钟跑的距离 m", "12 分鐘跑的距離 m", "Distance m", "例如 2400", "例如 2400", "e.g. 2400"),
                        I("年龄", "年齡", "Age", "例如 30", "例如 30", "e.g. 30")},
                (c, in) -> {
                    double d = Extra.n(in, 0), age = Extra.n(in, 1);
                    double vo2 = (d - 504.9) / 44.73;
                    if (vo2 <= 0) throw new IllegalArgumentException("range");
                    return "VO₂max ≈ " + Kit.fmt(vo2, 1) + " ml/kg/min"
                            + "\n" + T(c, "同龄参考（男）：", "同齡參考（男）：", "Male peers: ") + (vo2 > 50 ? T(c, "优秀", "優秀", "excellent") : vo2 > 43 ? T(c, "良好", "良好", "good") : vo2 > 36 ? T(c, "一般", "一般", "fair") : T(c, "偏弱", "偏弱", "low"))
                            + "\n" + T(c, "同龄参考（女）：", "同齡參考（女）：", "Female peers: ") + (vo2 > 44 ? T(c, "优秀", "優秀", "excellent") : vo2 > 36 ? T(c, "良好", "良好", "good") : vo2 > 30 ? T(c, "一般", "一般", "fair") : T(c, "偏弱", "偏弱", "low"))
                            + "\n" + T(c, "（按 ", "（依 ", "(age ") + Kit.fmt(age, 0) + T(c, " 岁粗估，仅供参照）", " 歲粗估，僅供參照）", ", rough only)");
                }));

        Tools.add(Tools.t("health.bodyage", "health", "身体年龄估算", "身體年齡估算", "Body age",
                "按 BMI、运动习惯粗略折算身体年龄", "依 BMI、運動習慣粗略折算身體年齡", "Rough body age from BMI and activity.",
                new Tool.In[]{I("实际年龄", "實際年齡", "Age", "例如 30", "例如 30", "e.g. 30"),
                        I("BMI", "BMI", "BMI", "例如 24", "例如 24", "e.g. 24"),
                        I("每周运动次数", "每週運動次數", "Workouts/week", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    double age = Extra.n(in, 0), bmi = Extra.n(in, 1), ex = Extra.n(in, 2);
                    double delta = 0;
                    if (bmi < 18.5) delta += 1;
                    else if (bmi >= 28) delta += 4;
                    else if (bmi >= 24) delta += 2;
                    if (ex >= 4) delta -= 3;
                    else if (ex >= 2) delta -= 1.5;
                    else if (ex == 0) delta += 2;
                    double body = Math.max(16, age + delta);
                    return T(c, "身体年龄约：", "身體年齡約：", "Body age ≈ ") + Kit.fmt(body, 0) + T(c, " 岁", " 歲", "")
                            + "\n" + T(c, "与实际相差：", "與實際相差：", "Difference: ") + (delta >= 0 ? "+" : "") + Kit.fmt(delta, 1) + T(c, " 岁", " 歲", " years")
                            + "\n" + T(c, "（只是按公开指标粗略折算，不是医学结论）", "（只是依公開指標粗略折算，不是醫學結論）", "(rough, not a medical result)");
                }));
    }

    // ================= 生活 =================
    private static void life() {
        Tools.add(Tools.t("life.boxes", "life", "搬家纸箱数", "搬家紙箱數", "Moving boxes",
                "按房间面积估要几个箱子", "依房間面積估要幾個箱子", "How many boxes to pack.",
                new Tool.In[]{I("面积 m²", "面積 m²", "Area m²", "例如 60", "例如 60", "e.g. 60"),
                        I("人数", "人數", "People", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    double area = Extra.n(in, 0), ppl = Math.max(1, Extra.n(in, 1));
                    double boxes = area / 6 + ppl * 3;
                    return T(c, "大概需要 ", "大概需要 ", "About ") + Kit.fmt(Math.ceil(boxes), 0) + T(c, " 个纸箱", " 個紙箱", " boxes")
                            + "\n" + T(c, "大箱 ", "大箱 ", "Large: ") + Kit.fmt(Math.ceil(boxes * 0.4), 0)
                            + T(c, " 个，小箱 ", " 個，小箱 ", ", small: ") + Kit.fmt(Math.ceil(boxes * 0.6), 0) + T(c, " 个", " 個", "");
                }));

        Tools.add(Tools.t("life.pizza", "life", "披萨性价比", "披薩性價比", "Pizza value",
                "两个尺寸哪个更划算，算每平方厘米单价", "兩個尺寸哪個更划算，算每平方公分單價", "Which pizza size is better value.",
                new Tool.In[]{I("尺寸 A 英寸", "尺寸 A 英寸", "Size A in", "例如 9", "例如 9", "e.g. 9"),
                        I("价格 A", "價格 A", "Price A", "例如 59", "例如 59", "e.g. 59"),
                        I("尺寸 B 英寸", "尺寸 B 英寸", "Size B in", "例如 12", "例如 12", "e.g. 12"),
                        I("价格 B", "價格 B", "Price B", "例如 89", "例如 89", "e.g. 89")},
                (c, in) -> {
                    double da = Extra.n(in, 0), pa = Extra.n(in, 1), db = Extra.n(in, 2), pb = Extra.n(in, 3);
                    double aa = Math.PI * Math.pow(da * 2.54 / 2, 2), ab = Math.PI * Math.pow(db * 2.54 / 2, 2);
                    double ua = pa / aa, ub = pb / ab;
                    return "A: " + Kit.fmt(aa, 0) + " cm² · " + Kit.fmt(ua, 3) + T(c, " 元/cm²", " 元/cm²", " per cm²")
                            + "\nB: " + Kit.fmt(ab, 0) + " cm² · " + Kit.fmt(ub, 3) + T(c, " 元/cm²", " 元/cm²", " per cm²")
                            + "\n" + (ua < ub ? T(c, "A 更划算，便宜 ", "A 更划算，便宜 ", "A is better by ") : T(c, "B 更划算，便宜 ", "B 更划算，便宜 ", "B is better by "))
                            + Kit.fmt(Math.abs(ua - ub) / Math.max(ua, ub) * 100, 1) + "%";
                }));

        Tools.add(Tools.t("life.formula", "life", "奶粉用量估算", "奶粉用量估算", "Formula amount",
                "按体重估一天大概要多少奶粉", "依體重估一天大概要多少奶粉", "Daily formula estimate by weight.",
                new Tool.In[]{I("宝宝体重 kg", "寶寶體重 kg", "Baby weight kg", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double w = Extra.n(in, 0);
                    if (w <= 0) throw new IllegalArgumentException("zero");
                    double ml = w * 150;
                    return T(c, "每日奶量约：", "每日奶量約：", "Daily milk ≈ ") + Kit.fmt(ml, 0) + " ml"
                            + "\n" + T(c, "约 ", "約 ", "≈ ") + Kit.fmt(ml / 120, 1) + T(c, " 次（每次 120 ml）", " 次（每次 120 ml）", " feeds of 120 ml")
                            + "\n" + T(c, "奶粉约：", "奶粉約：", "Powder ≈ ") + Kit.fmt(ml / 4.5, 0) + " g"
                            + "\n" + T(c, "（按每公斤 150 ml 粗估，以医嘱为准）", "（依每公斤 150 ml 粗估，以醫囑為準）", "(150 ml/kg, follow your doctor)");
                }));

        Tools.add(Tools.t("life.petfood", "life", "宠物每日粮量", "寵物每日糧量", "Pet food",
                "猫狗按体重估一天吃多少克", "貓狗依體重估一天吃多少公克", "Daily food by pet weight.",
                new Tool.In[]{I("体重 kg", "體重 kg", "Weight kg", "例如 4", "例如 4", "e.g. 4"),
                        I("猫还是狗", "貓還是狗", "Cat or dog", "猫", "貓", "cat")},
                (c, in) -> {
                    double w = Extra.n(in, 0);
                    boolean cat = in[1].contains("猫") || in[1].contains("貓") || in[1].toLowerCase(Locale.US).startsWith("c");
                    double g = cat ? w * 15 + 20 : Math.pow(w, 0.75) * 12;
                    return T(c, "每日约：", "每日約：", "Daily ≈ ") + Kit.fmt(g, 0) + " g"
                            + "\n" + T(c, "分两餐：", "分兩餐：", "Split: ") + Kit.fmt(g / 2, 0) + " g × 2"
                            + "\n" + T(c, "（按常见粮热量粗估，换粮请循序渐进）", "（依常見糧熱量粗估，換糧請循序漸進）", "(rough; switch food gradually)");
                }));

        Tools.add(Tools.t("life.wallpaper", "life", "墙纸卷数", "壁紙卷數", "Wallpaper rolls",
                "房间周长和层高，估要几卷墙纸", "房間周長和層高，估要幾捲壁紙", "Rolls of wallpaper needed.",
                new Tool.In[]{I("周长 m", "周長 m", "Perimeter m", "例如 18", "例如 18", "e.g. 18"),
                        I("层高 m", "層高 m", "Height m", "例如 2.8", "例如 2.8", "e.g. 2.8"),
                        I("每卷可贴 m²", "每捲可貼 m²", "Per roll m²", "例如 5.3", "例如 5.3", "e.g. 5.3")},
                (c, in) -> {
                    double p = Extra.n(in, 0), h = Extra.n(in, 1), per = Extra.n(in, 2);
                    if (per <= 0) throw new IllegalArgumentException("zero");
                    double area = p * h;
                    double rolls = area / per * 1.1;
                    return T(c, "墙面面积：", "牆面面積：", "Wall area: ") + Kit.fmt(area, 1) + " m²"
                            + "\n" + T(c, "建议买：", "建議買：", "Buy ") + Kit.fmt(Math.ceil(rolls), 0) + T(c, " 卷（含 10% 损耗）", " 捲（含 10% 耗損）", " rolls (10% waste)");
                }));

        Tools.add(Tools.t("life.floor", "life", "地板片数", "地板片數", "Floor planks",
                "面积和每片尺寸，算要多少片", "面積和每片尺寸，算要多少片", "Planks needed for a floor.",
                new Tool.In[]{I("面积 m²", "面積 m²", "Area m²", "例如 30", "例如 30", "e.g. 30"),
                        I("每片长 m", "每片長 m", "Plank length m", "例如 1.2", "例如 1.2", "e.g. 1.2"),
                        I("每片宽 m", "每片寬 m", "Plank width m", "例如 0.15", "例如 0.15", "e.g. 0.15")},
                (c, in) -> {
                    double area = Extra.n(in, 0), l = Extra.n(in, 1), w = Extra.n(in, 2);
                    if (l <= 0 || w <= 0) throw new IllegalArgumentException("zero");
                    double per = l * w;
                    double n = area / per * 1.08;
                    return T(c, "每片面积：", "每片面積：", "Per plank: ") + Kit.fmt(per, 3) + " m²"
                            + "\n" + T(c, "需要：", "需要：", "Needed: ") + Kit.fmt(Math.ceil(n), 0) + T(c, " 片（含 8% 损耗）", " 片（含 8% 耗損）", " planks (8% waste)");
                }));

        Tools.add(Tools.t("life.curtain", "life", "窗帘用料", "窗簾用料", "Curtain fabric",
                "窗宽乘褶皱倍数，算要多少米布", "窗寬乘皺褶倍數，算要多少公尺布", "Fabric length for curtains.",
                new Tool.In[]{I("窗宽 m", "窗寬 m", "Width m", "例如 3", "例如 3", "e.g. 3"),
                        I("窗高 m", "窗高 m", "Height m", "例如 2.6", "例如 2.6", "e.g. 2.6"),
                        I("褶皱倍数", "皺褶倍數", "Gather ratio", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    double w = Extra.n(in, 0), h = Extra.n(in, 1), r = Extra.n(in, 2);
                    if (r <= 0) throw new IllegalArgumentException("zero");
                    double fabricW = w * r;
                    double fabric = fabricW * (h + 0.3);
                    return T(c, "布料宽度：", "布料寬度：", "Fabric width: ") + Kit.fmt(fabricW, 2) + " m"
                            + "\n" + T(c, "用料面积：", "用料面積：", "Fabric: ") + Kit.fmt(fabric, 2) + " m²"
                            + "\n" + T(c, "（高度已加 30 cm 折边）", "（高度已加 30 cm 折邊）", "(30 cm hem included)");
                }));

        Tools.add(Tools.t("life.ac", "life", "空调匹数", "空調匹數", "AC size",
                "房间面积对应多少匹，别买小了", "房間面積對應多少匹，別買小了", "Which AC capacity fits a room.",
                new Tool.In[]{I("房间面积 m²", "房間面積 m²", "Room m²", "例如 20", "例如 20", "e.g. 20"),
                        I("层高 m", "層高 m", "Height m", "例如 2.8", "例如 2.8", "e.g. 2.8"),
                        I("是否顶楼或西晒（是/否）", "是否頂樓或西曬（是/否）", "Top floor / west sun", "例如 否", "例如 否", "e.g. no")},
                (c, in) -> {
                    double area = Extra.n(in, 0), h = Extra.n(in, 1);
                    boolean hot = in.length > 2 && (in[2].contains("是") || in[2].toLowerCase(Locale.US).startsWith("y"));
                    double load = area * (h / 2.8) * (hot ? 180 : 150);
                    double hp = load / 2500;
                    return T(c, "所需制冷量：", "所需製冷量：", "Cooling load: ") + Kit.fmt(load, 0) + " W"
                            + "\n" + T(c, "建议匹数：", "建議匹數", "Recommended: ") + Kit.fmt(Math.max(1, Math.ceil(hp * 2) / 2.0), 1) + " 匹"
                            + "\n" + T(c, "（顶楼、西晒、大玻璃窗再加半匹更稳）", "（頂樓、西曬、大玻璃窗再加半匹更穩）", "(add half a unit for top floors or big windows)");
                }));

        Tools.add(Tools.t("life.bbq", "life", "烧烤备料", "燒烤備料", "BBQ amounts",
                "几个人烤，肉菜炭大概要多少", "幾個人烤，肉菜炭大概要多少", "How much meat and charcoal.",
                new Tool.In[]{I("人数", "人數", "People", "例如 6", "例如 6", "e.g. 6")},
                (c, in) -> {
                    double n = Extra.n(in, 0);
                    if (n < 1) throw new IllegalArgumentException("range");
                    return T(c, "肉类：", "肉類：", "Meat: ") + Kit.fmt(n * 250, 0) + " g"
                            + "\n" + T(c, "蔬菜：", "蔬菜：", "Veg: ") + Kit.fmt(n * 200, 0) + " g"
                            + "\n" + T(c, "炭：", "炭：", "Charcoal: ") + Kit.fmt(n * 0.4, 1) + " kg"
                            + "\n" + T(c, "（按每人 250 g 肉、200 g 菜估）", "（依每人 250 g 肉、200 g 菜估）", "(250 g meat, 200 g veg each)");
                }));

        Tools.add(Tools.t("life.party", "life", "聚会饮品量", "聚會飲品量", "Party drinks",
                "多少人几小时，饮料买多少瓶", "多少人幾小時，飲料買多少瓶", "How many bottles to buy.",
                new Tool.In[]{I("人数", "人數", "People", "例如 10", "例如 10", "e.g. 10"),
                        I("时长（小时）", "時長（小時）", "Hours", "例如 3", "例如 3", "e.g. 3")},
                (c, in) -> {
                    double n = Extra.n(in, 0), h = Extra.n(in, 1);
                    if (n < 1) throw new IllegalArgumentException("range");
                    double cups = n * Math.max(1, h) * 1.2;
                    double bottles = cups * 250 / 500;
                    return T(c, "约需 ", "約需 ", "Need about ") + Kit.fmt(Math.ceil(cups), 0) + T(c, " 杯（250 ml）", " 杯（250 ml）", " cups (250 ml)")
                            + "\n" + T(c, "折合 ", "折合 ", "≈ ") + Kit.fmt(Math.ceil(bottles), 0) + T(c, " 瓶 500 ml", " 瓶 500 ml", " bottles of 500 ml")
                            + "\n" + T(c, "冰块：", "冰塊：", "Ice: ") + Kit.fmt(n * 0.4, 1) + " kg";
                }));
    }

    private Extra7() {}
}
