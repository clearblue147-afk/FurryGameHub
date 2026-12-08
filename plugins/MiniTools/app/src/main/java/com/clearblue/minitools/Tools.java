package com.clearblue.minitools;

import android.content.Context;
import android.text.TextUtils;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/** 全部小工具的登记表：分类、名称、输入和算法都写在这里，界面只负责渲染。 */
public final class Tools {

    public static final class Cat {
        public final String id;
        public final String zh, tw, en;
        public final int tint;

        Cat(String id, String zh, String tw, String en, int tint) {
            this.id = id; this.zh = zh; this.tw = tw; this.en = en; this.tint = tint;
        }

        public String name(Context c) { return L.t(c, zh, tw, en); }
    }

    public static final Cat[] CATS = {
            new Cat("file", "文件转换", "檔案轉換", "Files", 0xFF6D7FA8),
            new Cat("img", "图片转换", "圖片轉換", "Images", 0xFF8A6D9E),
            new Cat("cur", "货币换算", "貨幣換算", "Currency", 0xFFB08A3E),
            new Cat("text", "文本处理", "文字處理", "Text", 0xFF4A7FB5),
            new Cat("code", "编码与加密", "編碼與加密", "Encode", 0xFF5C8A72),
            new Cat("calc", "计算与换算", "計算與換算", "Calculate", 0xFFB5743E),
            new Cat("u.len", "长度换算", "長度換算", "Length", 0xFF3F7F92),
            new Cat("u.mass", "质量换算", "質量換算", "Mass", 0xFF4B8A78),
            new Cat("u.area", "面积换算", "面積換算", "Area", 0xFF5B8F5E),
            new Cat("u.vol", "容积换算", "容積換算", "Volume", 0xFF3E8C9E),
            new Cat("u.speed", "速度换算", "速度換算", "Speed", 0xFF6A8F44),
            new Cat("u.temp", "温度换算", "溫度換算", "Temperature", 0xFFB06A4A),
            new Cat("u.press", "压力换算", "壓力換算", "Pressure", 0xFF7C6BA8),
            new Cat("u.energy", "能量换算", "能量換算", "Energy", 0xFFB8873F),
            new Cat("u.power", "功率换算", "功率換算", "Power", 0xFF8A6A3F),
            new Cat("u.data", "数据量换算", "資料量換算", "Data size", 0xFF4F6F9E),
            new Cat("u.time", "时长换算", "時長換算", "Duration", 0xFF8A5B7A),
            new Cat("u.angle", "角度换算", "角度換算", "Angle", 0xFF4A8FA0),
            new Cat("u.force", "力换算", "力換算", "Force", 0xFF9E5B5B),
            new Cat("u.freq", "频率换算", "頻率換算", "Frequency", 0xFF5B7AA0),
            new Cat("u.illum", "照度换算", "照度換算", "Illuminance", 0xFFA08A3F),
            new Cat("u.rad", "辐射剂量换算", "輻射劑量換算", "Radiation dose", 0xFF7A8A3F),
            new Cat("u.torque", "扭矩换算", "扭矩換算", "Torque", 0xFF6B7FA8),
            new Cat("u.density", "密度换算", "密度換算", "Density", 0xFF5F8F7A),
            new Cat("u.visc", "黏度换算", "黏度換算", "Viscosity", 0xFF8F7A5B),
            new Cat("u.flow", "流量换算", "流量換算", "Flow rate", 0xFF4A7F8F),
            new Cat("u.cook", "厨房称量换算", "廚房稱量換算", "Cooking weight", 0xFFA06A7A),
            new Cat("base", "进制换算", "進制換算", "Number bases", 0xFF5A6FA0),
            new Cat("u.rate", "数据速率", "資料速率", "Data rate", 0xFF4F8C9E),
            new Cat("u.fuel", "油耗换算", "油耗換算", "Fuel economy", 0xFF8C7A4F),
            new Cat("u.volt", "电压换算", "電壓換算", "Voltage", 0xFFB0873F),
            new Cat("u.amp", "电流换算", "電流換算", "Current", 0xFFB05B3F),
            new Cat("u.ohm", "电阻换算", "電阻換算", "Resistance", 0xFF7A4F9E),
            new Cat("u.cap", "电容换算", "電容換算", "Capacitance", 0xFF3F6F9E),
            new Cat("u.ind", "电感换算", "電感換算", "Inductance", 0xFF3F9E8C),
            new Cat("u.charge", "电荷量换算", "電荷量換算", "Charge", 0xFF9E3F6F),
            new Cat("u.lum", "亮度换算", "亮度換算", "Luminance", 0xFF9E8C3F),
            new Cat("u.avel", "角速度换算", "角速度換算", "Angular velocity", 0xFF5F8C7A),
            new Cat("u.therm", "导热率换算", "導熱率換算", "Thermal conductivity", 0xFF8C5F3F),
            new Cat("music", "音乐与音高", "音樂與音高", "Music", 0xFF7A5FA8),
            new Cat("math", "数学", "數學", "Maths", 0xFF4F6F9E),
            new Cat("money", "金融与汇率", "金融與匯率", "Money", 0xFF3E7A63),
            new Cat("time", "时间与日期", "時間與日期", "Date", 0xFF7A6AAE),
            new Cat("city", "城市时间", "城市時間", "City time", 0xFF6A7FB0),
            new Cat("zone", "世界时区", "世界時區", "Time zones", 0xFF5A7F9E),
            new Cat("rand", "随机与生成", "隨機與產生", "Random", 0xFFB0577A),
            new Cat("color", "颜色", "顏色", "Colour", 0xFFC08A2E),
            new Cat("dev", "开发与格式", "開發與格式", "Developer", 0xFF4F8C8C),
            new Cat("net", "网络与设备", "網路與裝置", "Network", 0xFF5A7A8C),
            new Cat("health", "健康与身体", "健康與身體", "Health", 0xFFB05B5B),
            new Cat("life", "生活计算", "生活計算", "Everyday", 0xFF8A6B4F),
    };

    public static final List<Tool> ALL = new ArrayList<>();

    // 常用输入框
    static Tool.In textIn() {
        return new Tool.In("文本", "文字", "Text", "在这里粘贴或输入…", "在這裡貼上或輸入…", "Paste or type here…", true);
    }

    static Tool.In lineIn() {
        return new Tool.In("输入", "輸入", "Input", "输入一行内容", "輸入一行內容", "One line", false);
    }

    static Tool.In numIn() {
        return new Tool.In("数值", "數值", "Number", "输入数字", "輸入數字", "Enter a number", false);
    }

    static Tool.In num2In() {
        return new Tool.In("第二个数值", "第二個數值", "Second number", "输入数字", "輸入數字", "Enter a number", false);
    }

    static void add(Tool t) { ALL.add(t); }

    static Tool t(String id, String cat, String zh, String tw, String en,
                          String dzh, String dtw, String den, Tool.In[] inputs, Tool.Fn fn) {
        return new Tool(id, cat, zh, tw, en, dzh, dtw, den, inputs, fn, false);
    }

    static Tool tLong(String id, String cat, String zh, String tw, String en,
                              String dzh, String dtw, String den, Tool.In[] inputs, Tool.Fn fn) {
        return new Tool(id, cat, zh, tw, en, dzh, dtw, den, inputs, fn, true);
    }

    static String s(String[] in, int i) { return in.length > i && in[i] != null ? in[i] : ""; }

    static List<String> lines(String v) {
        String[] a = v.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        return new ArrayList<>(Arrays.asList(a));
    }

    private static String rand(int len, String pool) {
        Random r = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) sb.append(pool.charAt(r.nextInt(pool.length())));
        return sb.toString();
    }

    // ================= 文本处理 =================

    static {
        add(t("text.count", "text", "字数统计", "字數統計", "Count",
                "字符数、去空格字符数、行数、词数、汉字数",
                "字元數、去空格字元數、行數、詞數、漢字數",
                "Characters, characters without spaces, lines, words and CJK characters.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    String v = s(in, 0);
                    int chars = v.length();
                    int noSpace = v.replaceAll("\\s", "").length();
                    int lines = v.isEmpty() ? 0 : lines(v).size();
                    String trim = v.trim();
                    int words = trim.isEmpty() ? 0 : trim.split("\\s+").length;
                    int cjk = 0;
                    for (int i = 0; i < v.length(); i++) {
                        char ch = v.charAt(i);
                        if (ch >= 0x4E00 && ch <= 0x9FFF) cjk++;
                    }
                    return L.t(c, "字符数：", "字元數：", "Characters: ") + chars
                            + "\n" + L.t(c, "去空格：", "去空格：", "Without spaces: ") + noSpace
                            + "\n" + L.t(c, "行数：", "行數：", "Lines: ") + lines
                            + "\n" + L.t(c, "词数：", "詞數：", "Words: ") + words
                            + "\n" + L.t(c, "汉字数：", "漢字數：", "CJK characters: ") + cjk;
                }));
    }

    static {
        add(t("text.upper", "text", "转大写", "轉大寫", "Uppercase",
                "把英文字母全部转成大写", "把英文字母全部轉成大寫", "Turn every letter into uppercase.",
                new Tool.In[]{textIn()}, (c, in) -> s(in, 0).toUpperCase(Locale.ROOT)));
        add(t("text.lower", "text", "转小写", "轉小寫", "Lowercase",
                "把英文字母全部转成小写", "把英文字母全部轉成小寫", "Turn every letter into lowercase.",
                new Tool.In[]{textIn()}, (c, in) -> s(in, 0).toLowerCase(Locale.ROOT)));
        add(t("text.title", "text", "首字母大写", "首字母大寫", "Title case",
                "每个单词首字母大写，其余小写", "每個單詞首字母大寫，其餘小寫", "Capitalise the first letter of each word.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    String[] parts = s(in, 0).toLowerCase(Locale.ROOT).split(" ", -1);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < parts.length; i++) {
                        if (i > 0) sb.append(' ');
                        String w = parts[i];
                        sb.append(w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1));
                    }
                    return sb.toString();
                }));
        add(t("text.trim", "text", "去行首尾空格", "去行首尾空格", "Trim lines",
                "清掉每一行开头和结尾的空白", "清掉每一行開頭和結尾的空白", "Strip leading and trailing spaces on each line.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> out = new ArrayList<>();
                    for (String x : lines(s(in, 0))) out.add(x.trim());
                    return Kit.join(out, "\n");
                }));
        add(t("text.noblank", "text", "删除空行", "刪除空行", "Drop blank lines",
                "只留下有内容的行", "只留下有內容的行", "Keep only lines that contain something.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> out = new ArrayList<>();
                    for (String x : lines(s(in, 0))) if (!x.trim().isEmpty()) out.add(x);
                    return Kit.join(out, "\n");
                }));
        add(t("text.uniq", "text", "行去重", "行去重", "Unique lines",
                "重复的行只保留第一次出现", "重複的行只保留第一次出現", "Keep the first occurrence of each line.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> out = new ArrayList<>();
                    for (String x : lines(s(in, 0))) if (!out.contains(x)) out.add(x);
                    return Kit.join(out, "\n");
                }));
        add(t("text.sort", "text", "行排序", "行排序", "Sort lines",
                "按字典顺序排列每一行", "按字典順序排列每一行", "Sort the lines alphabetically.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> out = lines(s(in, 0));
                    Collections.sort(out);
                    return Kit.join(out, "\n");
                }));
        add(t("text.reverse", "text", "反转文本", "反轉文字", "Reverse",
                "把整段文字倒过来", "把整段文字倒過來", "Reverse the whole string.",
                new Tool.In[]{textIn()}, (c, in) -> new StringBuilder(s(in, 0)).reverse().toString()));
        add(t("text.nospace", "text", "去掉所有空格", "去掉所有空格", "Remove spaces",
                "空格、换行、制表符全部删掉", "空格、換行、定位字元全部刪掉", "Delete spaces, tabs and line breaks.",
                new Tool.In[]{textIn()}, (c, in) -> s(in, 0).replaceAll("\\s+", "")));
        add(t("text.lineno", "text", "加行号", "加行號", "Add line numbers",
                "每行前加 1、2、3…", "每行前加 1、2、3…", "Prefix each line with its index.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> out = lines(s(in, 0));
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < out.size(); i++) {
                        if (i > 0) sb.append('\n');
                        sb.append(i + 1).append(". ").append(out.get(i));
                    }
                    return sb.toString();
                }));
        add(t("text.half", "text", "全角转半角", "全形轉半形", "Full-width to half",
                "输入法打出的全角字母数字转回半角", "輸入法打出的全形字母數字轉回半形", "Convert full-width letters and digits to half-width.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : s(in, 0).toCharArray()) {
                        if (ch == 0x3000) sb.append(' ');
                        else if (ch >= 0xFF01 && ch <= 0xFF5E) sb.append((char) (ch - 0xFEE0));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));
        add(t("text.full", "text", "半角转全角", "半形轉全形", "Half-width to full",
                "把英文和数字撑成全角", "把英文和數字撐成全形", "Expand ASCII letters and digits to full-width.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : s(in, 0).toCharArray()) {
                        if (ch == ' ') sb.append((char) 0x3000);
                        else if (ch >= 0x21 && ch <= 0x7E) sb.append((char) (ch + 0xFEE0));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));
        add(t("text.freq", "text", "字符频率", "字元頻率", "Character frequency",
                "看看哪个字符出现得最多（前 15 个）", "看看哪個字元出現得最多（前 15 個）", "Show the 15 most frequent characters.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    String v = s(in, 0);
                    final java.util.Map<Character, Integer> map = new java.util.HashMap<>();
                    for (char ch : v.toCharArray()) {
                        if (Character.isWhitespace(ch)) continue;
                        Integer n = map.get(ch);
                        map.put(ch, n == null ? 1 : n + 1);
                    }
                    List<java.util.Map.Entry<Character, Integer>> list = new ArrayList<>(map.entrySet());
                    Collections.sort(list, (a, b) -> b.getValue() - a.getValue());
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < Math.min(15, list.size()); i++) {
                        java.util.Map.Entry<Character, Integer> e = list.get(i);
                        sb.append(e.getKey()).append("  ×  ").append(e.getValue()).append('\n');
                    }
                    return sb.length() == 0 ? L.t(c, "没有可统计的字符。", "沒有可統計的字元。", "Nothing to count.") : sb.toString().trim();
                }));
    }

    // ================= 编码与加密 =================

    static {
        add(t("code.b64e", "code", "Base64 编码", "Base64 編碼", "Base64 encode",
                "把文本编码成 Base64", "把文字編碼成 Base64", "Encode text as Base64.",
                new Tool.In[]{textIn()}, (c, in) -> android.util.Base64.encodeToString(
                        s(in, 0).getBytes("UTF-8"), android.util.Base64.NO_WRAP)));
        add(t("code.b64d", "code", "Base64 解码", "Base64 解碼", "Base64 decode",
                "把 Base64 还原成文本", "把 Base64 還原成文字", "Decode Base64 back to text.",
                new Tool.In[]{textIn()}, (c, in) -> new String(android.util.Base64.decode(
                        s(in, 0).replaceAll("\\s", ""), android.util.Base64.DEFAULT), "UTF-8")));
        add(t("code.urle", "code", "URL 编码", "URL 編碼", "URL encode",
                "把中文和符号转成 %XX", "把中文和符號轉成 %XX", "Percent-encode the text for URLs.",
                new Tool.In[]{textIn()}, (c, in) -> URLEncoder.encode(s(in, 0), "UTF-8")));
        add(t("code.urld", "code", "URL 解码", "URL 解碼", "URL decode",
                "把 %XX 还原成原文", "把 %XX 還原成原文", "Decode percent-escapes.",
                new Tool.In[]{textIn()}, (c, in) -> URLDecoder.decode(s(in, 0), "UTF-8")));
        add(t("code.htmle", "code", "HTML 转义", "HTML 跳脫", "HTML escape",
                "尖括号和引号转成实体，避免破坏页面", "尖括號和引號轉成實體", "Escape angle brackets and quotes as entities.",
                new Tool.In[]{textIn()}, (c, in) -> s(in, 0).replace("&", "&amp;").replace("<", "&lt;")
                        .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")));
        add(t("code.htmld", "code", "HTML 反转义", "HTML 反跳脫", "HTML unescape",
                "把 &lt; 这类实体还原", "把 &lt; 這類實體還原", "Turn entities back into characters.",
                new Tool.In[]{textIn()}, (c, in) -> s(in, 0).replace("&lt;", "<").replace("&gt;", ">")
                        .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ").replace("&amp;", "&")));
        add(t("code.tohex", "code", "文本转十六进制", "文字轉十六進位", "Text to hex",
                "UTF-8 字节转成 16 进制", "UTF-8 位元組轉成 16 進位", "UTF-8 bytes as hexadecimal.",
                new Tool.In[]{textIn()}, (c, in) -> Kit.hex(s(in, 0).getBytes("UTF-8"))));
        add(t("code.fromhex", "code", "十六进制转文本", "十六進位轉文字", "Hex to text",
                "每两位一个字节还原成文本", "每兩位一個位元組還原成文字", "Read hex pairs back as UTF-8 text.",
                new Tool.In[]{textIn()}, (c, in) -> new String(Kit.unhex(s(in, 0)), "UTF-8")));
        add(t("code.touni", "code", "文本转 Unicode 转义", "文字轉 Unicode 轉義", "Text to \\u escapes",
                "每个字符转成 \\uXXXX", "每個字元轉成 \\uXXXX", "Escape every character as \\uXXXX.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : s(in, 0).toCharArray()) sb.append(String.format(Locale.US, "\\u%04x", (int) ch));
                    return sb.toString();
                }));
        add(t("code.fromuni", "code", "Unicode 转义转文本", "Unicode 轉義轉文字", "\\u escapes to text",
                "把 \\u4F60 这类写法还原", "把 \\u4F60 這類寫法還原", "Decode \\uXXXX escapes.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    String v = s(in, 0);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < v.length(); i++) {
                        char ch = v.charAt(i);
                        if (ch == '\\' && i + 5 < v.length() && (v.charAt(i + 1) == 'u' || v.charAt(i + 1) == 'U')) {
                            sb.append((char) Integer.parseInt(v.substring(i + 2, i + 6), 16));
                            i += 5;
                        } else sb.append(ch);
                    }
                    return sb.toString();
                }));
        add(t("code.md5", "code", "MD5", "MD5", "MD5",
                "32 位小写 MD5 摘要", "32 位小寫 MD5 摘要", "32-character lowercase MD5 digest.",
                new Tool.In[]{textIn()}, (c, in) -> Kit.digest("MD5", s(in, 0))));
        add(t("code.sha1", "code", "SHA-1", "SHA-1", "SHA-1",
                "40 位 SHA-1 摘要", "40 位 SHA-1 摘要", "40-character SHA-1 digest.",
                new Tool.In[]{textIn()}, (c, in) -> Kit.digest("SHA-1", s(in, 0))));
        add(t("code.sha256", "code", "SHA-256", "SHA-256", "SHA-256",
                "64 位 SHA-256 摘要", "64 位 SHA-256 摘要", "64-character SHA-256 digest.",
                new Tool.In[]{textIn()}, (c, in) -> Kit.digest("SHA-256", s(in, 0))));
        add(t("code.tobin", "code", "文本转二进制", "文字轉二進位", "Text to binary",
                "每个字节写成 8 位 0/1", "每個位元組寫成 8 位 0/1", "Each byte as eight bits.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (byte b : s(in, 0).getBytes("UTF-8")) sb.append(String.format(Locale.US, "%8s", Integer.toBinaryString(b & 0xFF)).replace(' ', '0')).append(' ');
                    return sb.toString().trim();
                }));
        add(t("code.frombin", "code", "二进制转文本", "二進位轉文字", "Binary to text",
                "8 位一组还原成文本", "8 位一組還原成文字", "Group bits in eights and decode.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    String bits = s(in, 0).replaceAll("[^01]", "");
                    if (bits.length() % 8 != 0) throw new IllegalArgumentException("binary");
                    byte[] data = new byte[bits.length() / 8];
                    for (int i = 0; i < data.length; i++) data[i] = (byte) Integer.parseInt(bits.substring(i * 8, i * 8 + 8), 2);
                    return new String(data, "UTF-8");
                }));
    }

    // ================= 计算与换算 =================

    static {
        add(t("calc.expr", "calc", "表达式计算", "表達式計算", "Calculator",
                "支持 + - × ÷ ^ % 括号，sqrt/abs/log/sin 等函数",
                "支援 + - × ÷ ^ % 括號，sqrt/abs/log/sin 等函式",
                "Supports + - * / ^ % brackets and sqrt/abs/log/sin and friends.",
                new Tool.In[]{new Tool.In("表达式", "表達式", "Expression", "例如 (12+8)*3/4", "例如 (12+8)*3/4", "e.g. (12+8)*3/4", false)},
                (c, in) -> Kit.fmt(Kit.eval(s(in, 0)))));
        add(t("calc.percentOf", "calc", "求百分之几", "求百分之幾", "Percentage of",
                "A 的 B% 是多少", "A 的 B% 是多少", "What is B percent of A?",
                new Tool.In[]{numIn(), new Tool.In("百分比", "百分比", "Percent", "例如 15", "例如 15", "e.g. 15", false)},
                (c, in) -> Kit.fmt(Kit.num(s(in, 0)) * Kit.num(s(in, 1)) / 100)));
        add(t("calc.ratio", "calc", "占比计算", "佔比計算", "Share",
                "A 占 B 的百分比", "A 佔 B 的百分比", "A as a percentage of B.",
                new Tool.In[]{numIn(), num2In()},
                (c, in) -> Kit.fmt(Kit.num(s(in, 0)) / Kit.num(s(in, 1)) * 100, 2) + "%"));
        add(t("calc.discount", "calc", "打折后价格", "打折後價格", "After discount",
                "原价和折扣（例如 8 折填 80）算实付", "原價和折扣（例如 8 折填 80）算實付", "Price after a percentage discount.",
                new Tool.In[]{new Tool.In("原价", "原價", "Price", "例如 199", "例如 199", "e.g. 199", false),
                        new Tool.In("折扣百分比", "折扣百分比", "Percent paid", "8 折填 80", "8 折填 80", "80 for 20% off", false)},
                (c, in) -> L.t(c, "实付：¥", "實付：¥", "You pay: ¥") + Kit.money(Kit.num(s(in, 0)) * Kit.num(s(in, 1)) / 100)
                        + "\n" + L.t(c, "省下：¥", "省下：¥", "Saved: ¥") + Kit.money(Kit.num(s(in, 0)) * (100 - Kit.num(s(in, 1))) / 100)));
        add(t("calc.split", "calc", "AA 分摊", "AA 分攤", "Split the bill",
                "总额、人数和可选小费百分比", "總額、人數和可選小費百分比", "Total, head count and optional tip.",
                new Tool.In[]{new Tool.In("总额", "總額", "Total", "例如 328", "例如 328", "e.g. 328", false),
                        new Tool.In("人数", "人數", "People", "例如 4", "例如 4", "e.g. 4", false),
                        new Tool.In("小费 %（可空）", "小費 %（可空）", "Tip % (optional)", "例如 10", "例如 10", "e.g. 10", false)},
                (c, in) -> {
                    double total = Kit.num(s(in, 0));
                    int n = (int) Kit.num(s(in, 1));
                    if (n <= 0) throw new IllegalArgumentException("people");
                    String tip = s(in, 2).trim();
                    if (!tip.isEmpty()) total *= 1 + Kit.num(tip) / 100;
                    return L.t(c, "每人：¥", "每人：¥", "Each: ¥") + Kit.money(total / n)
                            + "\n" + L.t(c, "合计：¥", "合計：¥", "Total: ¥") + Kit.money(total);
                }));
        add(t("calc.bmi", "calc", "BMI", "BMI", "BMI",
                "身高（厘米）和体重（公斤）", "身高（公分）和體重（公斤）", "Height in cm and weight in kg.",
                new Tool.In[]{new Tool.In("身高 cm", "身高 cm", "Height cm", "例如 175", "例如 175", "e.g. 175", false),
                        new Tool.In("体重 kg", "體重 kg", "Weight kg", "例如 68", "例如 68", "e.g. 68", false)},
                (c, in) -> {
                    double h = Kit.num(s(in, 0)) / 100, w = Kit.num(s(in, 1));
                    if (h <= 0) throw new IllegalArgumentException("height");
                    double bmi = w / (h * h);
                    String tag = bmi < 18.5 ? L.t(c, "偏瘦", "偏瘦", "Underweight")
                            : bmi < 24 ? L.t(c, "正常", "正常", "Normal")
                            : bmi < 28 ? L.t(c, "偏胖", "偏胖", "Overweight")
                            : L.t(c, "肥胖", "肥胖", "Obese");
                    return "BMI " + Kit.fmt(bmi, 1) + " · " + tag;
                }));
        add(t("calc.bmr", "calc", "基础代谢", "基礎代謝", "BMR",
                " Mifflin 公式：体重、身高、年龄、性别（男/女）",
                " Mifflin 公式：體重、身高、年齡、性別（男/女）",
                "Mifflin-St Jeor: weight, height, age and sex (m/f).",
                new Tool.In[]{new Tool.In("体重 kg", "體重 kg", "Weight kg", "例如 68", "例如 68", "e.g. 68", false),
                        new Tool.In("身高 cm", "身高 cm", "Height cm", "例如 175", "例如 175", "e.g. 175", false),
                        new Tool.In("年龄", "年齡", "Age", "例如 25", "例如 25", "e.g. 25", false),
                        new Tool.In("性别 m/f", "性別 m/f", "Sex m/f", "男填 m，女填 f", "男填 m，女填 f", "m or f", false)},
                (c, in) -> {
                    double w = Kit.num(s(in, 0)), h = Kit.num(s(in, 1)), age = Kit.num(s(in, 2));
                    boolean male = !"f".equalsIgnoreCase(s(in, 3).trim());
                    double bmr = 10 * w + 6.25 * h - 5 * age + (male ? 5 : -161);
                    return L.t(c, "每天约 ", "每天約 ", "About ") + Kit.fmt(bmr, 0) + L.t(c, " 千卡（静息）", " 千卡（靜息）", " kcal at rest")
                            + "\n" + L.t(c, "轻度活动 ≈ ", "輕度活動 ≈ ", "Light activity ≈ ") + Kit.fmt(bmr * 1.375, 0)
                            + L.t(c, " 千卡", " 千卡", " kcal");
                }));
        add(t("calc.length", "calc", "长度换算", "長度換算", "Length",
                "米 → 厘米 / 千米 / 英寸 / 英尺 / 英里", "公尺 → 公分 / 公里 / 英吋 / 英尺 / 英里", "Metres to cm, km, inches, feet and miles.",
                new Tool.In[]{new Tool.In("米", "公尺", "Metres", "例如 1.8", "例如 1.8", "e.g. 1.8", false)},
                (c, in) -> {
                    double m = Kit.num(s(in, 0));
                    return L.t(c, "厘米：", "公分：", "Centimetres: ") + Kit.fmt(m * 100, 2)
                            + "\n" + L.t(c, "千米：", "公里：", "Kilometres: ") + Kit.fmt(m / 1000, 4)
                            + "\n" + L.t(c, "英寸：", "英吋：", "Inches: ") + Kit.fmt(m / 0.0254, 2)
                            + "\n" + L.t(c, "英尺：", "英尺：", "Feet: ") + Kit.fmt(m / 0.3048, 2)
                            + "\n" + L.t(c, "英里：", "英里：", "Miles: ") + Kit.fmt(m / 1609.344, 4);
                }));
        add(t("calc.weight", "calc", "重量换算", "重量換算", "Weight",
                "公斤 → 克 / 斤 / 磅 / 盎司", "公斤 → 公克 / 斤 / 磅 / 盎司", "Kilograms to grams, jin, pounds and ounces.",
                new Tool.In[]{new Tool.In("公斤", "公斤", "Kilograms", "例如 65", "例如 65", "e.g. 65", false)},
                (c, in) -> {
                    double kg = Kit.num(s(in, 0));
                    return L.t(c, "克：", "公克：", "Grams: ") + Kit.fmt(kg * 1000, 1)
                            + "\n" + L.t(c, "斤：", "斤：", "Jin: ") + Kit.fmt(kg * 2, 2)
                            + "\n" + L.t(c, "磅：", "磅：", "Pounds: ") + Kit.fmt(kg * 2.20462, 2)
                            + "\n" + L.t(c, "盎司：", "盎司：", "Ounces: ") + Kit.fmt(kg * 35.274, 2);
                }));
        add(t("calc.area", "calc", "面积换算", "面積換算", "Area",
                "平方米 → 平方厘米 / 亩 / 平方英尺", "平方公尺 → 平方公分 / 畝 / 平方英尺", "Square metres to cm², mu and ft².",
                new Tool.In[]{new Tool.In("平方米", "平方公尺", "m²", "例如 89.5", "例如 89.5", "e.g. 89.5", false)},
                (c, in) -> {
                    double a = Kit.num(s(in, 0));
                    return L.t(c, "平方厘米：", "平方公分：", "cm²: ") + Kit.fmt(a * 10000, 0)
                            + "\n" + L.t(c, "亩：", "畝：", "Mu: ") + Kit.fmt(a / 666.6667, 4)
                            + "\n" + L.t(c, "平方英尺：", "平方英尺：", "ft²: ") + Kit.fmt(a * 10.7639, 2);
                }));
        add(t("calc.temp", "calc", "温度换算", "溫度換算", "Temperature",
                "摄氏度 → 华氏度 / 开尔文", "攝氏度 → 華氏度 / 克耳文", "Celsius to Fahrenheit and Kelvin.",
                new Tool.In[]{new Tool.In("摄氏度", "攝氏度", "Celsius", "例如 36.5", "例如 36.5", "e.g. 36.5", false)},
                (c, in) -> {
                    double v = Kit.num(s(in, 0));
                    return L.t(c, "华氏度：", "華氏度：", "Fahrenheit: ") + Kit.fmt(v * 9 / 5 + 32, 2)
                            + "\n" + L.t(c, "开尔文：", "克耳文：", "Kelvin: ") + Kit.fmt(v + 273.15, 2);
                }));
        add(t("calc.speed", "calc", "速度换算", "速度換算", "Speed",
                " km/h → m/s / mph / 节", " km/h → m/s / mph / 節", "km/h to m/s, mph and knots.",
                new Tool.In[]{new Tool.In("公里每小时", "公里每小時", "km/h", "例如 60", "例如 60", "e.g. 60", false)},
                (c, in) -> {
                    double v = Kit.num(s(in, 0));
                    return "m/s: " + Kit.fmt(v / 3.6, 2)
                            + "\nmph: " + Kit.fmt(v / 1.609344, 2)
                            + "\n" + L.t(c, "节：", "節：", "Knots: ") + Kit.fmt(v / 1.852, 2);
                }));
        add(t("calc.data", "calc", "数据容量换算", "資料容量換算", "Data size",
                "MB → KB / GB / TB", "MB → KB / GB / TB", "Megabytes to KB, GB and TB.",
                new Tool.In[]{new Tool.In("MB", "MB", "MB", "例如 512", "例如 512", "e.g. 512", false)},
                (c, in) -> {
                    double mb = Kit.num(s(in, 0));
                    return "KB: " + Kit.fmt(mb * 1024, 0)
                            + "\nGB: " + Kit.fmt(mb / 1024, 4)
                            + "\nTB: " + Kit.fmt(mb / 1048576, 6);
                }));
        add(t("calc.radix", "calc", "进制转换", "進位轉換", "Radix",
                "十进制数 → 二 / 八 / 十六进制", "十進位數 → 二 / 八 / 十六進位", "Decimal to binary, octal and hex.",
                new Tool.In[]{numIn()},
                (c, in) -> {
                    long v = (long) Kit.num(s(in, 0));
                    return "BIN: " + Long.toBinaryString(v)
                            + "\nOCT: " + Long.toOctalString(v)
                            + "\nHEX: " + Long.toHexString(v).toUpperCase(Locale.US);
                }));
        add(t("calc.roman", "calc", "罗马数字", "羅馬數字", "Roman numerals",
                "1–3999 的整数转罗马数字", "1–3999 的整數轉羅馬數字", "Convert 1–3999 to Roman numerals.",
                new Tool.In[]{numIn()}, (c, in) -> {
                    int v = (int) Kit.num(s(in, 0));
                    if (v <= 0 || v > 3999) throw new IllegalArgumentException("range");
                    int[] vals = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
                    String[] sym = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < vals.length; i++) while (v >= vals[i]) { sb.append(sym[i]); v -= vals[i]; }
                    return sb.toString();
                }));
        add(t("calc.prime", "calc", "质数判断", "質數判斷", "Prime check",
                "判断一个整数是不是质数，并给出邻近质数", "判斷一個整數是不是質數，並給出鄰近質數", "Check primality and show nearby primes.",
                new Tool.In[]{numIn()}, (c, in) -> {
                    long v = (long) Kit.num(s(in, 0));
                    boolean prime = v >= 2;
                    for (long i = 2; prime && i * i <= v; i++) if (v % i == 0) prime = false;
                    long up = v + 1;
                    while (!isPrime(up)) up++;
                    long down = v - 1;
                    while (down > 1 && !isPrime(down)) down--;
                    return (prime ? L.t(c, "是质数", "是質數", "Is prime") : L.t(c, "不是质数", "不是質數", "Not prime"))
                            + "\n" + L.t(c, "下一个质数：", "下一個質數：", "Next prime: ") + up
                            + "\n" + L.t(c, "上一个质数：", "上一個質數：", "Previous prime: ") + (down > 1 ? String.valueOf(down) : "—");
                }));
        add(t("calc.gcd", "calc", "最大公约数 / 最小公倍数", "最大公因數 / 最小公倍數", "GCD & LCM",
                "输入两个正整数", "輸入兩個正整數", "Two positive integers.",
                new Tool.In[]{numIn(), num2In()},
                (c, in) -> {
                    long a = (long) Kit.num(s(in, 0)), b = (long) Kit.num(s(in, 1));
                    if (a <= 0 || b <= 0) throw new IllegalArgumentException("range");
                    long g = gcd(a, b);
                    return "GCD: " + g + "\nLCM: " + (a / g * b);
                }));
        add(t("calc.stats", "calc", "数据统计", "資料統計", "Statistics",
                "每行一个数字：合计、平均、中位数、最大最小", "每行一個數字：合計、平均、中位數、最大最小", "One number per line: sum, mean, median, min, max.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<Double> vals = new ArrayList<>();
                    for (String x : lines(s(in, 0))) if (!x.trim().isEmpty()) vals.add(Kit.num(x));
                    if (vals.isEmpty()) throw new IllegalArgumentException("empty");
                    double sum = 0;
                    for (double v : vals) sum += v;
                    List<Double> sorted = new ArrayList<>(vals);
                    Collections.sort(sorted);
                    double median = sorted.size() % 2 == 1 ? sorted.get(sorted.size() / 2)
                            : (sorted.get(sorted.size() / 2 - 1) + sorted.get(sorted.size() / 2)) / 2;
                    return L.t(c, "数量：", "數量：", "Count: ") + vals.size()
                            + "\n" + L.t(c, "合计：", "合計：", "Sum: ") + Kit.fmt(sum)
                            + "\n" + L.t(c, "平均：", "平均：", "Mean: ") + Kit.fmt(sum / vals.size(), 4)
                            + "\n" + L.t(c, "中位数：", "中位數：", "Median: ") + Kit.fmt(median, 4)
                            + "\n" + L.t(c, "最小 / 最大：", "最小 / 最大：", "Min / max: ") + Kit.fmt(sorted.get(0)) + " / " + Kit.fmt(sorted.get(sorted.size() - 1));
                }));
    }

    private static boolean isPrime(long v) {
        if (v < 2) return false;
        for (long i = 2; i * i <= v; i++) if (v % i == 0) return false;
        return true;
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    // ================= 时间与日期 =================

    static {
        add(t("time.ts2date", "time", "时间戳转日期", "時間戳轉日期", "Timestamp to date",
                "秒或毫秒时间戳都认，按本地时区显示", "秒或毫秒時間戳都認，依本地時區顯示", "Accepts seconds or milliseconds, shown in local time.",
                new Tool.In[]{new Tool.In("时间戳", "時間戳", "Timestamp", "例如 1765000000", "例如 1765000000", "e.g. 1765000000", false)},
                (c, in) -> {
                    String v = s(in, 0).trim();
                    long n = Long.parseLong(v);
                    if (v.length() <= 10) n *= 1000;
                    return Kit.date(n, "yyyy-MM-dd HH:mm:ss") + "\n" + Kit.date(n, "yyyy年M月d日 EEEE");
                }));
        add(t("time.date2ts", "time", "日期转时间戳", "日期轉時間戳", "Date to timestamp",
                "输入 2026-12-06 或 2026-12-06 08:30", "輸入 2026-12-06 或 2026-12-06 08:30", "Enter 2026-12-06 or 2026-12-06 08:30.",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim();
                    long ms = v.contains(":") ? Kit.parseDate(v, "yyyy-MM-dd HH:mm") : Kit.flexibleDate(v);
                    return L.t(c, "秒：", "秒：", "Seconds: ") + (ms / 1000) + "\n" + L.t(c, "毫秒：", "毫秒：", "Milliseconds: ") + ms;
                }));
        add(t("time.diff", "time", "日期相差", "日期相差", "Date difference",
                "两个日期之间差多少天", "兩個日期之間差多少天", "Days between two dates.",
                new Tool.In[]{new Tool.In("起始日期", "起始日期", "From", "2026-01-01", "2026-01-01", "2026-01-01", false),
                        new Tool.In("结束日期", "結束日期", "To", "2026-12-31", "2026-12-31", "2026-12-31", false)},
                (c, in) -> {
                    long a = Kit.flexibleDate(s(in, 0)), b = Kit.flexibleDate(s(in, 1));
                    long days = Math.round((b - a) / 86400000.0);
                    return L.t(c, "相差 ", "相差 ", "") + Math.abs(days) + L.t(c, " 天", " 天", " days") + " (" + Kit.date(Math.min(a, b), "yyyy-MM-dd") + " → " + Kit.date(Math.max(a, b), "yyyy-MM-dd") + ")";
                }));
        add(t("time.add", "time", "日期加减天数", "日期加減天數", "Add days",
                "在某天基础上加或减若干天", "在某天基礎上加或減若干天", "Shift a date by a number of days.",
                new Tool.In[]{new Tool.In("日期", "日期", "Date", "2026-12-06", "2026-12-06", "2026-12-06", false),
                        new Tool.In("天数（可为负）", "天數（可為負）", "Days (may be negative)", "例如 30", "例如 30", "e.g. 30", false)},
                (c, in) -> {
                    long ms = Kit.flexibleDate(s(in, 0)) + (long) Kit.num(s(in, 1)) * 86400000L;
                    return Kit.date(ms, "yyyy-MM-dd") + " " + Kit.date(ms, "EEEE");
                }));
        add(t("time.weekday", "time", "星期几", "星期幾", "Weekday",
                "查某天是星期几、当年第几天", "查某天是星期幾、當年第幾天", "Weekday and day-of-year for a date.",
                new Tool.In[]{new Tool.In("日期", "日期", "Date", "2026-12-06", "2026-12-06", "2026-12-06", false)},
                (c, in) -> {
                    long ms = Kit.flexibleDate(s(in, 0));
                    Calendar cal = Calendar.getInstance();
                    cal.setTimeInMillis(ms);
                    return Kit.date(ms, "yyyy-MM-dd EEEE")
                            + "\n" + L.t(c, "当年第 ", "當年第 ", "Day of year: ") + cal.get(Calendar.DAY_OF_YEAR) + L.t(c, " 天", " 天", "");
                }));
        add(t("time.age", "time", "年龄计算", "年齡計算", "Age",
                "按生日算周岁和虚岁", "依生日算週歲和虛歲", "Exact age from a birthday.",
                new Tool.In[]{new Tool.In("生日", "生日", "Birthday", "1998-06-15", "1998-06-15", "1998-06-15", false)},
                (c, in) -> {
                    Calendar b = Calendar.getInstance();
                    b.setTimeInMillis(Kit.flexibleDate(s(in, 0)));
                    Calendar now = Calendar.getInstance();
                    int age = now.get(Calendar.YEAR) - b.get(Calendar.YEAR);
                    if (now.get(Calendar.DAY_OF_YEAR) < b.get(Calendar.DAY_OF_YEAR)) age--;
                    return L.t(c, "周岁：", "週歲：", "Age: ") + age
                            + "\n" + L.t(c, "虚岁：", "虛歲：", "Chinese age: ") + (now.get(Calendar.YEAR) - b.get(Calendar.YEAR) + 1)
                            + "\n" + L.t(c, "已度过：", "已度過：", "Days lived: ") + ((now.getTimeInMillis() - b.getTimeInMillis()) / 86400000L) + L.t(c, " 天", " 天", " days");
                }));
        add(t("time.sec2hms", "time", "秒转时分秒", "秒轉時分秒", "Seconds to time",
                "把秒数拆成 x 时 x 分 x 秒", "把秒數拆成 x 時 x 分 x 秒", "Split seconds into h/m/s.",
                new Tool.In[]{numIn()}, (c, in) -> {
                    long v = Math.abs((long) Kit.num(s(in, 0)));
                    long h = v / 3600, m = v % 3600 / 60, sec = v % 60;
                    return h + L.t(c, " 时 ", " 時 ", " h ") + m + L.t(c, " 分 ", " 分 ", " m ") + sec + L.t(c, " 秒", " 秒", " s");
                }));
        add(t("time.hms2sec", "time", "时分秒转秒", "時分秒轉秒", "Time to seconds",
                "分别填时、分、秒", "分別填時、分、秒", "Fill hours, minutes and seconds.",
                new Tool.In[]{numIn(), num2In(), new Tool.In("秒", "秒", "Seconds", "例如 30", "例如 30", "e.g. 30", false)},
                (c, in) -> String.valueOf((long) (Kit.num(s(in, 0)) * 3600 + Kit.num(s(in, 1)) * 60 + Kit.num(s(in, 2))))));
        add(t("time.format", "time", "日期格式化", "日期格式化", "Format date",
                "输入日期和格式串，如 yyyy/MM/dd HH:mm", "輸入日期和格式串，如 yyyy/MM/dd HH:mm", "Enter a date and a pattern such as yyyy/MM/dd HH:mm.",
                new Tool.In[]{new Tool.In("日期", "日期", "Date", "2026-12-06 08:30", "2026-12-06 08:30", "2026-12-06 08:30", false),
                        new Tool.In("格式", "格式", "Pattern", "yyyy/MM/dd HH:mm", "yyyy/MM/dd HH:mm", "yyyy/MM/dd HH:mm", false)},
                (c, in) -> {
                    String v = s(in, 0).trim();
                    long ms = v.contains(":") ? Kit.parseDate(v, "yyyy-MM-dd HH:mm") : Kit.flexibleDate(v);
                    String pattern = s(in, 1).trim();
                    if (pattern.isEmpty()) pattern = "yyyy-MM-dd HH:mm:ss";
                    return Kit.date(ms, pattern);
                }));
        add(t("time.workdays", "time", "工作日天数", "工作日天數", "Workdays",
                "两个日期之间有多少个周一到周五（不含法定调休）", "兩個日期之間有多少個週一到週五（不含法定調休）", "Count weekdays between two dates (public holidays not included).",
                new Tool.In[]{new Tool.In("起始日期", "起始日期", "From", "2026-12-01", "2026-12-01", "2026-12-01", false),
                        new Tool.In("结束日期", "結束日期", "To", "2026-12-31", "2026-12-31", "2026-12-31", false)},
                (c, in) -> {
                    long a = Kit.flexibleDate(s(in, 0)), b = Kit.flexibleDate(s(in, 1));
                    long from = Math.min(a, b), to = Math.max(a, b);
                    int days = 0;
                    for (long x = from; x <= to; x += 86400000L) {
                        Calendar cal = Calendar.getInstance();
                        cal.setTimeInMillis(x);
                        int d = cal.get(Calendar.DAY_OF_WEEK);
                        if (d != Calendar.SATURDAY && d != Calendar.SUNDAY) days++;
                    }
                    return L.t(c, "工作日 ", "工作日 ", "") + days + L.t(c, " 天（含首尾）", " 天（含首尾）", " weekdays, inclusive");
                }));
        add(t("time.monthdays", "time", "某月天数", "某月天數", "Days in month",
                "例如 2026-02", "例如 2026-02", "e.g. 2026-02",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim().replace("/", "-");
                    String[] p = v.split("-");
                    if (p.length < 2) throw new IllegalArgumentException("date");
                    int y = Integer.parseInt(p[0].trim()), m = Integer.parseInt(p[1].trim());
                    if (m < 1 || m > 12) throw new IllegalArgumentException("date");
                    Calendar cal = Calendar.getInstance();
                    cal.clear();
                    cal.set(y, m - 1, 1);
                    int days = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
                    return y + L.t(c, " 年 ", " 年 ", "-") + m + L.t(c, " 月有 ", " 月有 ", " has ") + days + L.t(c, " 天", " 天", " days");
                }));
        add(t("time.countdown", "time", "倒数天数", "倒數天數", "Countdown",
                "距离指定日期还有多少天", "距離指定日期還有多少天", "Days remaining until a date.",
                new Tool.In[]{new Tool.In("目标日期", "目標日期", "Target date", "2027-01-01", "2027-01-01", "2027-01-01", false)},
                (c, in) -> {
                    long target = Kit.flexibleDate(s(in, 0));
                    Calendar today = Calendar.getInstance();
                    today.set(Calendar.HOUR_OF_DAY, 0);
                    today.set(Calendar.MINUTE, 0);
                    today.set(Calendar.SECOND, 0);
                    today.set(Calendar.MILLISECOND, 0);
                    long days = Math.round((target - today.getTimeInMillis()) / 86400000.0);
                    return days >= 0 ? L.t(c, "还有 ", "還有 ", "") + days + L.t(c, " 天", " 天", " days to go")
                            : L.t(c, "已经过去 ", "已經過去 ", "") + (-days) + L.t(c, " 天", " 天", " days ago");
                }));
    }

    // ================= 随机与生成 =================

    static {
        add(t("rand.number", "rand", "随机数", "隨機數", "Random number",
                "在最小值与最大值之间取一个整数", "在最小值與最大值之間取一個整數", "An integer between min and max.",
                new Tool.In[]{new Tool.In("最小", "最小", "Min", "1", "1", "1", false),
                        new Tool.In("最大", "最大", "Max", "100", "100", "100", false)},
                (c, in) -> {
                    int a = (int) Kit.num(s(in, 0)), b = (int) Kit.num(s(in, 1));
                    int lo = Math.min(a, b), hi = Math.max(a, b);
                    return String.valueOf(lo + new Random().nextInt(hi - lo + 1));
                }));
        add(t("rand.password", "rand", "随机密码", "隨機密碼", "Password",
                "指定长度，包含大小写、数字和符号", "指定長度，包含大小寫、數字和符號", "Set a length; mixes case, digits and symbols.",
                new Tool.In[]{new Tool.In("长度", "長度", "Length", "例如 16", "例如 16", "e.g. 16", false)},
                (c, in) -> {
                    int n = (int) Kit.num(s(in, 0));
                    if (n <= 0 || n > 128) throw new IllegalArgumentException("length");
                    String pool = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*";
                    return rand(n, pool);
                }));
        add(t("rand.uuid", "rand", "UUID", "UUID", "UUID",
                "生成一个标准 36 位 UUID", "產生一個標準 36 位 UUID", "Generate a standard 36-character UUID.",
                new Tool.In[0], (c, in) -> UUID.randomUUID().toString()));
        add(t("rand.string", "rand", "随机字符串", "隨機字串", "Random string",
                "指定长度的纯字母数字串", "指定長度的純字母數字串", "Letters and digits of a given length.",
                new Tool.In[]{new Tool.In("长度", "長度", "Length", "例如 12", "例如 12", "e.g. 12", false)},
                (c, in) -> {
                    int n = (int) Kit.num(s(in, 0));
                    if (n <= 0 || n > 256) throw new IllegalArgumentException("length");
                    return rand(n, "abcdefghijklmnopqrstuvwxyz0123456789");
                }));
        add(t("rand.dice", "rand", "掷骰子", "擲骰子", "Dice",
                "指定面数，投一颗", "指定面數，投一顆", "Roll one die with the given number of sides.",
                new Tool.In[]{new Tool.In("面数", "面數", "Sides", "默认 6", "預設 6", "default 6", false)},
                (c, in) -> {
                    String v = s(in, 0).trim();
                    int sides = v.isEmpty() ? 6 : (int) Kit.num(v);
                    if (sides < 2) throw new IllegalArgumentException("sides");
                    return String.valueOf(1 + new Random().nextInt(sides));
                }));
        add(t("rand.coin", "rand", "抛硬币", "拋硬幣", "Coin flip",
                "正面还是反面", "正面還是反面", "Heads or tails.",
                new Tool.In[0], (c, in) -> new Random().nextBoolean()
                        ? L.t(c, "正面", "正面", "Heads") : L.t(c, "反面", "反面", "Tails")));
        add(t("rand.pick", "rand", "随机抽取", "隨機抽取", "Pick one",
                "每行一个候选项，随机抽一个", "每行一個候選項，隨機抽一個", "One option per line; pick one at random.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> list = new ArrayList<>();
                    for (String x : lines(s(in, 0))) if (!x.trim().isEmpty()) list.add(x.trim());
                    if (list.isEmpty()) throw new IllegalArgumentException("empty");
                    return list.get(new Random().nextInt(list.size()));
                }));
        add(t("rand.color", "rand", "随机颜色", "隨機顏色", "Random colour",
                "生成一个柔和的随机色值", "產生一個柔和的隨機色值", "Generate a random colour hex.",
                new Tool.In[0], (c, in) -> {
                    Random r = new Random();
                    int col = Kit.rgb(90 + r.nextInt(160), 90 + r.nextInt(160), 90 + r.nextInt(160));
                    return Kit.hexOf(col);
                }));
        add(t("rand.lottery", "rand", "随机号码", "隨機號碼", "Number draw",
                "双色球：6 个红球（1–33）+ 1 个蓝球（1–16）", "雙色球：6 個紅球（1–33）+ 1 個藍球（1–16）", "Six red balls 1–33 plus one blue 1–16.",
                new Tool.In[0], (c, in) -> {
                    List<Integer> red = new ArrayList<>();
                    Random r = new Random();
                    while (red.size() < 6) {
                        int n = 1 + r.nextInt(33);
                        if (!red.contains(n)) red.add(n);
                    }
                    Collections.sort(red);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < red.size(); i++) {
                        if (i > 0) sb.append(' ');
                        sb.append(String.format(Locale.US, "%02d", red.get(i)));
                    }
                    return L.t(c, "红球：", "紅球：", "Red: ") + sb + "\n" + L.t(c, "蓝球：", "藍球：", "Blue: ")
                            + String.format(Locale.US, "%02d", 1 + r.nextInt(16));
                }));
        add(t("rand.shuffle", "rand", "随机打乱", "隨機打亂", "Shuffle",
                "把每行内容随机换顺序", "把每行內容隨機換順序", "Randomly reorder the lines.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> list = lines(s(in, 0));
                    Collections.shuffle(list);
                    return Kit.join(list, "\n");
                }));
    }

    // ================= 颜色 =================

    static {
        add(t("color.hex2rgb", "color", "HEX 转 RGB", "HEX 轉 RGB", "HEX to RGB",
                "#16B98C → 22, 185, 140", "#16B98C → 22, 185, 140", "#16B98C to 22, 185, 140.",
                new Tool.In[]{new Tool.In("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C", false)},
                (c, in) -> {
                    int col = Kit.color(s(in, 0));
                    return "R " + Kit.channel(col, 16) + "\nG " + Kit.channel(col, 8) + "\nB " + Kit.channel(col, 0);
                }));
        add(t("color.rgb2hex", "color", "RGB 转 HEX", "RGB 轉 HEX", "RGB to HEX",
                "三个通道转成 #RRGGBB", "三個通道轉成 #RRGGBB", "Three channels to #RRGGBB.",
                new Tool.In[]{numIn(), num2In(), new Tool.In("蓝", "藍", "Blue", "0–255", "0–255", "0–255", false)},
                (c, in) -> Kit.hexOf(Kit.rgb((int) Kit.num(s(in, 0)), (int) Kit.num(s(in, 1)), (int) Kit.num(s(in, 2))))));
        add(t("color.lighten", "color", "调亮", "調亮", "Lighten",
                "颜色变亮，幅度 0–100", "顏色變亮，幅度 0–100", "Lighten a colour by 0–100.",
                new Tool.In[]{new Tool.In("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C", false),
                        new Tool.In("幅度", "幅度", "Amount", "例如 20", "例如 20", "e.g. 20", false)},
                (c, in) -> {
                    double[] hsl = Kit.hsl(Kit.color(s(in, 0)));
                    return Kit.hexOf(Kit.fromHsl(hsl[0], hsl[1], hsl[2] + Kit.num(s(in, 1))));
                }));
        add(t("color.darken", "color", "调暗", "調暗", "Darken",
                "颜色变暗，幅度 0–100", "顏色變暗，幅度 0–100", "Darken a colour by 0–100.",
                new Tool.In[]{new Tool.In("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C", false),
                        new Tool.In("幅度", "幅度", "Amount", "例如 20", "例如 20", "e.g. 20", false)},
                (c, in) -> {
                    double[] hsl = Kit.hsl(Kit.color(s(in, 0)));
                    return Kit.hexOf(Kit.fromHsl(hsl[0], hsl[1], hsl[2] - Kit.num(s(in, 1))));
                }));
        add(t("color.invert", "color", "反色", "反色", "Invert",
                "取 RGB 的补值", "取 RGB 的補值", "Invert the RGB channels.",
                new Tool.In[]{new Tool.In("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C", false)},
                (c, in) -> {
                    int col = Kit.color(s(in, 0));
                    return Kit.hexOf(Kit.rgb(255 - Kit.channel(col, 16), 255 - Kit.channel(col, 8), 255 - Kit.channel(col, 0)));
                }));
        add(t("color.complement", "color", "互补色", "互補色", "Complement",
                "色相转 180 度", "色相轉 180 度", "Shift hue by 180 degrees.",
                new Tool.In[]{new Tool.In("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C", false)},
                (c, in) -> {
                    double[] hsl = Kit.hsl(Kit.color(s(in, 0)));
                    return Kit.hexOf(Kit.fromHsl(hsl[0] + 180, hsl[1], hsl[2]));
                }));
        add(t("color.rgb2hsl", "color", "RGB 转 HSL", "RGB 轉 HSL", "RGB to HSL",
                "看色相、饱和度、亮度", "看色相、飽和度、亮度", "Hue, saturation and lightness.",
                new Tool.In[]{new Tool.In("颜色", "顏色", "Colour", "#16B98C", "#16B98C", "#16B98C", false)},
                (c, in) -> {
                    double[] hsl = Kit.hsl(Kit.color(s(in, 0)));
                    return "H " + Kit.fmt(hsl[0], 0) + "\nS " + Kit.fmt(hsl[1], 0) + "%\nL " + Kit.fmt(hsl[2], 0) + "%";
                }));
        add(t("color.hsl2rgb", "color", "HSL 转颜色", "HSL 轉顏色", "HSL to colour",
                "填色相、饱和度、亮度", "填色相、飽和度、亮度", "Fill hue, saturation and lightness.",
                new Tool.In[]{numIn(), num2In(), new Tool.In("亮度 %", "亮度 %", "Lightness %", "0–100", "0–100", "0–100", false)},
                (c, in) -> Kit.hexOf(Kit.fromHsl(Kit.num(s(in, 0)), Kit.num(s(in, 1)), Kit.num(s(in, 2))))));
        add(t("color.blend", "color", "颜色混合", "顏色混合", "Blend colours",
                "两种颜色按比例混合，比例 0–100", "兩種顏色依比例混合，比例 0–100", "Mix two colours; ratio 0–100.",
                new Tool.In[]{new Tool.In("颜色 A", "顏色 A", "Colour A", "#16B98C", "#16B98C", "#16B98C", false),
                        new Tool.In("颜色 B", "顏色 B", "Colour B", "#FFFFFF", "#FFFFFF", "#FFFFFF", false),
                        new Tool.In("A 的比例", "A 的比例", "A ratio", "例如 50", "例如 50", "e.g. 50", false)},
                (c, in) -> {
                    int a = Kit.color(s(in, 0)), b = Kit.color(s(in, 1));
                    double k = Math.max(0, Math.min(100, Kit.num(s(in, 2)))) / 100;
                    return Kit.hexOf(Kit.rgb((int) Math.round(Kit.channel(a, 16) * k + Kit.channel(b, 16) * (1 - k)),
                            (int) Math.round(Kit.channel(a, 8) * k + Kit.channel(b, 8) * (1 - k)),
                            (int) Math.round(Kit.channel(a, 0) * k + Kit.channel(b, 0) * (1 - k))));
                }));
        add(t("color.contrast", "color", "文字配色", "文字配色", "Text colour",
                "这个底色上应该放黑字还是白字", "這個底色上應該放黑字還是白字", "Should text on this colour be black or white?",
                new Tool.In[]{new Tool.In("背景色", "背景色", "Background", "#16B98C", "#16B98C", "#16B98C", false)},
                (c, in) -> {
                    double lum = Kit.luminance(Kit.color(s(in, 0)));
                    return lum > 0.55
                            ? L.t(c, "用黑字（#111111）更清楚", "用黑字（#111111）更清楚", "Use black text (#111111)")
                            : L.t(c, "用白字（#FFFFFF）更清楚", "用白字（#FFFFFF）更清楚", "Use white text (#FFFFFF)");
                }));
    }

    // ================= 开发与格式 =================

    static {
        add(tLong("dev.jsonpretty", "dev", "JSON 美化", "JSON 美化", "Format JSON",
                "按层级缩进，两格一层", "依層級縮排，兩格一層", "Indent JSON two spaces per level.",
                new Tool.In[]{textIn()}, (c, in) -> Kit.jsonPretty(s(in, 0))));
        add(t("dev.jsonmin", "dev", "JSON 压缩", "JSON 壓縮", "Minify JSON",
                "去掉空白，保留字符串内容", "去掉空白，保留字串內容", "Strip whitespace, keep string contents.",
                new Tool.In[]{textIn()}, (c, in) -> Kit.jsonMinify(s(in, 0))));
        add(t("dev.sqlone", "dev", "SQL 压成一行", "SQL 壓成一行", "Inline SQL",
                "把换行和多余空格收成一个空格", "把換行和多餘空格收成一個空格", "Collapse newlines and repeated spaces.",
                new Tool.In[]{textIn()}, (c, in) -> s(in, 0).replaceAll("\\s+", " ").trim()));
        add(t("dev.thousands", "dev", "千分位", "千分位", "Thousands separator",
                "给数字加上逗号", "給數字加上逗號", "Group digits with commas.",
                new Tool.In[]{numIn()},
                (c, in) -> {
                    java.math.BigDecimal b = new java.math.BigDecimal(Kit.num(s(in, 0)))
                            .setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
                    String plain = b.toPlainString();
                    int dot = plain.indexOf('.');
                    String intPart = dot < 0 ? plain : plain.substring(0, dot);
                    String frac = dot < 0 ? "" : plain.substring(dot);
                    boolean neg = intPart.startsWith("-");
                    if (neg) intPart = intPart.substring(1);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < intPart.length(); i++) {
                        if (i > 0 && (intPart.length() - i) % 3 == 0) sb.append(',');
                        sb.append(intPart.charAt(i));
                    }
                    return (neg ? "-" : "") + sb + frac;
                }));
        add(t("dev.camel", "dev", "转驼峰", "轉駝峰", "camelCase",
                "hello world → helloWorld", "hello world → helloWorld", "hello world to helloWorld.",
                new Tool.In[]{lineIn()}, (c, in) -> camel(s(in, 0), false)));
        add(t("dev.pascal", "dev", "转大驼峰", "轉大駝峰", "PascalCase",
                "hello world → HelloWorld", "hello world → HelloWorld", "hello world to HelloWorld.",
                new Tool.In[]{lineIn()}, (c, in) -> camel(s(in, 0), true)));
        add(t("dev.snake", "dev", "转下划线", "轉底線", "snake_case",
                "helloWorld → hello_world", "helloWorld → hello_world", "helloWorld to hello_world.",
                new Tool.In[]{lineIn()}, (c, in) -> splitWords(s(in, 0), "_")));
        add(t("dev.kebab", "dev", "转短横线", "轉短橫線", "kebab-case",
                "helloWorld → hello-world", "helloWorld → hello-world", "helloWorld to hello-world.",
                new Tool.In[]{lineIn()}, (c, in) -> splitWords(s(in, 0), "-")));
        add(t("dev.query", "dev", "解析链接参数", "解析連結參數", "Parse query",
                "把 ?a=1&b=2 拆成一行一条", "把 ?a=1&b=2 拆成一行一條", "Split ?a=1&b=2 into one key per line.",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim();
                    int i = v.indexOf('?');
                    if (i >= 0) v = v.substring(i + 1);
                    StringBuilder sb = new StringBuilder();
                    for (String pair : v.split("&")) {
                        if (pair.isEmpty()) continue;
                        int eq = pair.indexOf('=');
                        String k = eq >= 0 ? pair.substring(0, eq) : pair;
                        String val = eq >= 0 ? pair.substring(eq + 1) : "";
                        sb.append(URLDecoder.decode(k, "UTF-8")).append(" = ").append(URLDecoder.decode(val, "UTF-8")).append('\n');
                    }
                    return sb.length() == 0 ? L.t(c, "没有参数。", "沒有參數。", "No parameters.") : sb.toString().trim();
                }));
        add(t("dev.ascii", "dev", "ASCII 查询", "ASCII 查詢", "ASCII lookup",
                "输入一个字符查编码，或输入数字查字符", "輸入一個字元查編碼，或輸入數字查字元", "Enter a character for its code, or a number for the character.",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim();
                    if (v.isEmpty()) throw new IllegalArgumentException("empty");
                    if (v.matches("\\d+")) {
                        int code = Integer.parseInt(v);
                        return L.t(c, "字符：", "字元：", "Character: ") + (char) code + "\nHEX: " + Integer.toHexString(code).toUpperCase(Locale.US);
                    }
                    char ch = v.charAt(0);
                    return L.t(c, "十进制：", "十進位：", "Decimal: ") + (int) ch
                            + "\nHEX: " + Integer.toHexString(ch).toUpperCase(Locale.US);
                }));
        add(t("dev.pxdp", "dev", "px 与 dp 换算", "px 與 dp 換算", "px ↔ dp",
                "按当前屏幕密度换算，输入 px 或 dp：值+单位", "依目前螢幕密度換算，輸入 px 或 dp：值+單位", "Convert using this screen's density; enter a value with px or dp.",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim().toLowerCase(Locale.US);
                    float density = c.getResources().getDisplayMetrics().density;
                    double n;
                    boolean px = v.endsWith("px");
                    String num = px ? v.substring(0, v.length() - 2) : v.endsWith("dp") ? v.substring(0, v.length() - 2) : v;
                    n = Kit.num(num);
                    return px
                            ? Kit.fmt(n / density, 2) + " dp\n" + Kit.fmt(n / density, 2) + " dp ≈ " + Kit.fmt(n, 0) + " px"
                            : Kit.fmt(n * density, 1) + " px\n" + Kit.fmt(n, 2) + " dp ≈ " + Kit.fmt(n * density, 1) + " px";
                }));
        add(t("dev.csvjson", "dev", "CSV 转 JSON", "CSV 轉 JSON", "CSV to JSON",
                "每行一条逗号分隔数据，转成二维数组", "每行一條逗號分隔資料，轉成二維陣列", "Comma-separated rows into a JSON array of arrays.",
                new Tool.In[]{textIn()}, (c, in) -> {
                    List<String> rows = lines(s(in, 0));
                    StringBuilder sb = new StringBuilder("[\n");
                    for (int i = 0; i < rows.size(); i++) {
                        if (rows.get(i).trim().isEmpty()) continue;
                        sb.append("  [");
                        String[] cells = rows.get(i).split(",", -1);
                        for (int j = 0; j < cells.length; j++) {
                            if (j > 0) sb.append(", ");
                            sb.append('"').append(cells[j].trim().replace("\"", "\\\"")).append('"');
                        }
                        sb.append("]");
                        if (i < rows.size() - 1) sb.append(",");
                        sb.append('\n');
                    }
                    return sb.append("]").toString();
                }));
        add(t("dev.regexesc", "dev", "正则转义", "正則轉義", "Escape regex",
                "把会被当成正则符号的字符加反斜杠", "把會被當成正則符號的字元加反斜槓", "Backslash-escape regex metacharacters.",
                new Tool.In[]{lineIn()}, (c, in) -> s(in, 0).replaceAll("([\\\\.\\^$|?*+()\\[\\]{}])", "\\\\$1")));
    }

    private static String camel(String s, boolean upperFirst) {
        StringBuilder sb = new StringBuilder();
        boolean up = upperFirst;
        for (char ch : s.toCharArray()) {
            if (!Character.isLetterOrDigit(ch)) { up = true; continue; }
            sb.append(up ? Character.toUpperCase(ch) : Character.toLowerCase(ch));
            up = false;
        }
        return sb.toString();
    }

    private static String splitWords(String s, String sep) {
        StringBuilder sb = new StringBuilder();
        char prev = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                if (Character.isUpperCase(ch) && i > 0 && Character.isLowerCase(prev) && sb.length() > 0 && !sb.toString().endsWith(sep))
                    sb.append(sep);
                sb.append(Character.toLowerCase(ch));
            } else if (sb.length() > 0 && !sb.toString().endsWith(sep)) sb.append(sep);
            prev = ch;
        }
        String out = sb.toString();
        while (out.endsWith(sep)) out = out.substring(0, out.length() - sep.length());
        return out;
    }

    // ================= 生活计算 =================

    static {
        add(t("life.electric", "life", "电费估算", "電費估算", "Electricity cost",
                "功率（瓦）、每天用几小时、电价（元/度）", "功率（瓦）、每天用幾小時、電價（元/度）", "Watts, hours per day and price per kWh.",
                new Tool.In[]{numIn(), new Tool.In("每天小时", "每天小時", "Hours per day", "例如 8", "例如 8", "e.g. 8", false),
                        new Tool.In("电价 / 度", "電價 / 度", "Price per kWh", "例如 0.55", "例如 0.55", "e.g. 0.55", false)},
                (c, in) -> {
                    double w = Kit.num(s(in, 0)), h = Kit.num(s(in, 1)), price = Kit.num(s(in, 2));
                    double kwh = w * h / 1000;
                    return L.t(c, "每天：", "每天：", "Per day: ") + Kit.fmt(kwh, 3) + L.t(c, " 度，", " 度，", " kWh, ")
                            + "¥" + Kit.money(kwh * price)
                            + "\n" + L.t(c, "每月：", "每月：", "Per month: ") + Kit.fmt(kwh * 30, 2) + L.t(c, " 度，", " 度，", " kWh, ")
                            + "¥" + Kit.money(kwh * 30 * price)
                            + "\n" + L.t(c, "每年：", "每年：", "Per year: ") + "¥" + Kit.money(kwh * 365 * price);
                }));
        add(t("life.fuel", "life", "油耗计算", "油耗計算", "Fuel economy",
                "加了多少升、跑了多少公里", "加了多少公升、跑了多少公里", "Litres added and kilometres driven.",
                new Tool.In[]{numIn(), num2In()},
                (c, in) -> {
                    double l = Kit.num(s(in, 0)), km = Kit.num(s(in, 1));
                    if (km <= 0) throw new IllegalArgumentException("km");
                    return L.t(c, "百公里油耗：", "百公里油耗：", "L/100 km: ") + Kit.fmt(l / km * 100, 2)
                            + "\n" + L.t(c, "每升能跑：", "每公升能跑：", "km per litre: ") + Kit.fmt(km / l, 2);
                }));
        add(t("life.loan", "life", "房贷月供", "房貸月供", "Loan payment",
                "贷款额（万元）、年利率 %、年限", "貸款額（萬元）、年利率 %、年限", "Loan in 10k yuan, annual rate %, years.",
                new Tool.In[]{new Tool.In("贷款 万元", "貸款 萬元", "Loan (10k)", "例如 100", "例如 100", "e.g. 100", false),
                        new Tool.In("年利率 %", "年利率 %", "Annual rate %", "例如 3.1", "例如 3.1", "e.g. 3.1", false),
                        new Tool.In("年限", "年限", "Years", "例如 30", "例如 30", "e.g. 30", false)},
                (c, in) -> {
                    double principal = Kit.num(s(in, 0)) * 10000;
                    double rate = Kit.num(s(in, 1)) / 100 / 12;
                    double months = Kit.num(s(in, 2)) * 12;
                    if (months <= 0) throw new IllegalArgumentException("months");
                    double pay = rate == 0 ? principal / months
                            : principal * rate * Math.pow(1 + rate, months) / (Math.pow(1 + rate, months) - 1);
                    return L.t(c, "每月还款：¥", "每月還款：¥", "Monthly: ¥") + Kit.money(pay)
                            + "\n" + L.t(c, "利息合计：¥", "利息合計：¥", "Total interest: ¥") + Kit.money(pay * months - principal)
                            + "\n" + L.t(c, "还款合计：¥", "還款合計：¥", "Total paid: ¥") + Kit.money(pay * months);
                }));
        add(t("life.deposit", "life", "存款利息", "存款利息", "Savings interest",
                "本金、年利率 %、年数，按单利计算", "本金、年利率 %、年數，依單利計算", "Principal, annual rate % and years, simple interest.",
                new Tool.In[]{numIn(), num2In(), new Tool.In("年数", "年數", "Years", "例如 3", "例如 3", "e.g. 3", false)},
                (c, in) -> {
                    double p = Kit.num(s(in, 0)), r = Kit.num(s(in, 1)) / 100, y = Kit.num(s(in, 2));
                    return L.t(c, "利息：¥", "利息：¥", "Interest: ¥") + Kit.money(p * r * y)
                            + "\n" + L.t(c, "到期本息：¥", "到期本息：¥", "At maturity: ¥") + Kit.money(p + p * r * y)
                            + "\n" + L.t(c, "复利参考：¥", "複利參考：¥", "With compounding: ¥") + Kit.money(p * Math.pow(1 + r, y));
                }));
        add(t("life.tip", "life", "小费计算", "小費計算", "Tip",
                "账单金额和小费百分比", "帳單金額和小費百分比", "Bill and tip percentage.",
                new Tool.In[]{numIn(), num2In()},
                (c, in) -> {
                    double bill = Kit.num(s(in, 0)), pct = Kit.num(s(in, 1));
                    double tip = bill * pct / 100;
                    return L.t(c, "小费：¥", "小費：¥", "Tip: ¥") + Kit.money(tip)
                            + "\n" + L.t(c, "合计：¥", "合計：¥", "Total: ¥") + Kit.money(bill + tip);
                }));
        add(t("life.shoe", "life", "鞋码换算", "鞋碼換算", "Shoe size",
                "输入脚长（厘米，如 25.5）", "輸入腳長（公分，如 25.5）", "Foot length in cm, e.g. 25.5.",
                new Tool.In[]{numIn()},
                (c, in) -> {
                    double cm = Kit.num(s(in, 0));
                    double eu = cm * 2 - 10;
                    return L.t(c, "欧码：", "歐碼：", "EU: ") + Kit.fmt(eu, 1)
                            + "\n" + L.t(c, "中国码：", "中國碼：", "CN: ") + Kit.fmt(eu, 0)
                            + "\nUS: " + Kit.fmt(cm / 2.54 * 3 - 22, 1)
                            + "\nUK: " + Kit.fmt(cm / 2.54 * 3 - 23, 1);
                }));
        add(t("life.paper", "life", "纸张尺寸", "紙張尺寸", "Paper size",
                "例如 A4，也支持 A0–A6、Letter", "例如 A4，也支援 A0–A6、Letter", "e.g. A4; A0–A6 and Letter work too",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim().toUpperCase(Locale.US);
                    switch (v) {
                        case "A0": return "841 × 1189 mm";
                        case "A1": return "594 × 841 mm";
                        case "A2": return "420 × 594 mm";
                        case "A3": return "297 × 420 mm";
                        case "A4": return "210 × 297 mm";
                        case "A5": return "148 × 210 mm";
                        case "A6": return "105 × 148 mm";
                        case "LETTER": case "US LETTER": return "216 × 279 mm";
                        case "LEGAL": return "216 × 356 mm";
                        default: throw new IllegalArgumentException("paper");
                    }
                }));
        add(t("life.cook", "life", "烹饪单位换算", "烹飪單位換算", "Cooking units",
                "例如 2 tbsp，或 1杯 / 30 g", "例如 2 tbsp，或 1杯 / 30 g", "e.g. 2 tbsp, or 1 cup / 30 g",
                new Tool.In[]{lineIn()}, (c, in) -> {
                    String v = s(in, 0).trim().toLowerCase(Locale.US);
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9.]+)\\s*(ml|g|kg|l|cup|杯|tbsp|大匙|tsp|小匙|oz)").matcher(v);
                    if (!m.find()) throw new IllegalArgumentException("unit");
                    double n = Double.parseDouble(m.group(1));
                    String u = m.group(2);
                    double ml;
                    switch (u) {
                        case "l": ml = n * 1000; break;
                        case "cup": case "杯": ml = n * 240; break;
                        case "tbsp": case "大匙": ml = n * 15; break;
                        case "tsp": case "小匙": ml = n * 5; break;
                        case "g": return L.t(c, "约 ", "約 ", "About ") + Kit.fmt(n, 1) + " g ≈ " + Kit.fmt(n, 0) + " ml（按水算）";
                        case "kg": ml = n * 1000; break;
                        case "oz": ml = n * 29.5735; break;
                        default: ml = n;
                    }
                    return Kit.fmt(ml, 1) + " ml\n" + Kit.fmt(ml / 240, 2) + L.t(c, " 杯", " 杯", " cups")
                            + "\n" + Kit.fmt(ml / 15, 1) + " tbsp\n" + Kit.fmt(ml / 5, 1) + " tsp";
                }));
        add(t("life.fuelcost", "life", "每公里油费", "每公里油費", "Cost per km",
                "百公里油耗和油价", "百公里油耗和油價", "L/100 km and fuel price.",
                new Tool.In[]{numIn(), num2In()},
                (c, in) -> {
                    double l100 = Kit.num(s(in, 0)), price = Kit.num(s(in, 1));
                    return L.t(c, "每公里：¥", "每公里：¥", "Per km: ¥") + Kit.fmt(l100 * price / 100, 3)
                            + "\n" + L.t(c, "每月 1000 km：¥", "每月 1000 km：¥", "Monthly 1000 km: ¥") + Kit.money(l100 * price * 10);
                }));
        add(t("life.sleep", "life", "睡眠时间", "睡眠時間", "Sleep time",
                "几点上床 + 睡几小时 → 几点起", "幾點上床 + 睡幾小時 → 幾點起", "Bedtime plus hours asleep gives wake time.",
                new Tool.In[]{new Tool.In("上床时间 HH:mm", "上床時間 HH:mm", "Bedtime HH:mm", "23:30", "23:30", "23:30", false),
                        new Tool.In("睡几小时", "睡幾小時", "Hours", "例如 7.5", "例如 7.5", "e.g. 7.5", false)},
                (c, in) -> {
                    String[] p = s(in, 0).trim().split(":");
                    int h = Integer.parseInt(p[0]), m = p.length > 1 ? Integer.parseInt(p[1]) : 0;
                    double hours = Kit.num(s(in, 1));
                    int total = (int) Math.round(h * 60 + m + hours * 60);
                    return L.t(c, "起床时间：", "起床時間：", "Wake at: ")
                            + String.format(Locale.US, "%02d:%02d", (total / 60) % 24, total % 60);
                }));
        add(t("life.kcal", "life", "千焦千卡换算", "千焦千卡換算", "kJ ↔ kcal",
                "两个单位互相换算", "兩個單位互相換算", "Convert between kJ and kcal.",
                new Tool.In[]{numIn()},
                (c, in) -> {
                    double v = Kit.num(s(in, 0));
                    return "kcal: " + Kit.fmt(v, 1) + "\nkJ: " + Kit.fmt(v * 4.184, 1)
                            + "\n" + L.t(c, "反过来：", "反過來：", "Reverse: ") + Kit.fmt(v, 1) + " kJ = " + Kit.fmt(v / 4.184, 1) + " kcal";
                }));
        add(t("life.water", "life", "每日饮水量", "每日飲水量", "Daily water",
                "按体重估算建议饮水量", "依體重估算建議飲水量", "Estimate daily water from body weight.",
                new Tool.In[]{numIn()},
                (c, in) -> {
                    double kg = Kit.num(s(in, 0));
                    double ml = kg * 35;
                    return L.t(c, "建议约 ", "建議約 ", "About ") + Kit.fmt(ml, 0) + " ml"
                            + "\n" + L.t(c, "约 ", "約 ", "≈ ") + Kit.fmt(ml / 250, 0) + L.t(c, " 杯（250 ml）", " 杯（250 ml）", " cups of 250 ml");
                }));
        add(t("life.pace", "life", "跑步配速", "跑步配速", "Running pace",
                "距离（公里）和用时（mm:ss）", "距離（公里）和用時（mm:ss）", "Distance in km and time as mm:ss.",
                new Tool.In[]{numIn(), new Tool.In("用时 mm:ss", "用時 mm:ss", "Time mm:ss", "例如 28:30", "例如 28:30", "e.g. 28:30", false)},
                (c, in) -> {
                    double km = Kit.num(s(in, 0));
                    String[] p = s(in, 1).trim().split(":");
                    if (p.length < 2) throw new IllegalArgumentException("time");
                    double sec = Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
                    if (km <= 0 || sec <= 0) throw new IllegalArgumentException("zero");
                    double perKm = sec / km;
                    return L.t(c, "配速：", "配速：", "Pace: ") + String.format(Locale.US, "%d:%02d", (int) (perKm / 60), (int) Math.round(perKm % 60))
                            + " /km\n" + L.t(c, "时速：", "時速：", "Speed: ") + Kit.fmt(km / (sec / 3600), 2) + " km/h";
                }));
    }

    /** 按分类取工具。 */
    public static List<Tool> byCat(String cat) {
        List<Tool> out = new ArrayList<>();
        for (Tool t : ALL) if (t.cat.equals(cat)) out.add(t);
        return out;
    }

    public static Tool find(String id) {
        for (Tool t : ALL) if (t.id.equals(id)) return t;
        return null;
    }

    public static int catCount(String cat) { return byCat(cat).size(); }

    /** 扩展工具在 Extra 里登记，静态块保证在基础工具之后执行。 */
    static {
        Extra.addAll();
        Extra4.addAll();
        Extra7.addAll();
        Units.addAll();
        Bases.addAll();
        More1.addAll();
        More2.addAll();
        More3.addAll();
        More4.addAll();
        More5.addAll();
        More6.addAll();
        Zones.addAll();
        More8.addAll();
        More9.addAll();
        CssColors.addAll();
    }

    private Tools() {}
}
