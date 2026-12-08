package com.clearblue.minitools;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 扩展工具第一批：文本、编码、计算、数学。 */
final class Extra {

    static void addAll() {
        text();
        code();
        calc();
        math();
        Extra2.addAll();
    }

    static Tool.In I(String zh, String tw, String en, String hz, String htw, String hen) {
        return new Tool.In(zh, tw, en, hz, htw, hen, false);
    }

    static Tool.In M(String zh, String tw, String en, String hz, String htw, String hen) {
        return new Tool.In(zh, tw, en, hz, htw, hen, true);
    }

    static String v(String[] a, int i) { return Tools.s(a, i); }

    static double n(String[] a, int i) { return Kit.num(Tools.s(a, i)); }

    static String T(Context c, String zh, String tw, String en) { return L.t(c, zh, tw, en); }

    private static final Random RND = new Random();

    static List<Double> nums(String raw) {
        List<Double> out = new ArrayList<>();
        for (String p : raw.split("[^0-9eE+\\-.]+")) {
            if (p.isEmpty() || p.equals("-") || p.equals(".") || p.equals("+")) continue;
            try { out.add(Double.parseDouble(p)); } catch (Exception ignored) {}
        }
        return out;
    }

    // ======================= 文本 =======================
    private static void text() {
        Tools.add(Tools.tLong("text.regexrep", "text", "正则替换", "正則替換", "Regex replace",
                "按正则表达式查找并替换，支持 $1 这类分组引用",
                "依正則表達式尋找並替換，支援 $1 這類群組引用",
                "Find and replace with a regular expression; $1 back-references work.",
                new Tool.In[]{M("文本", "文字", "Text", "粘贴文本…", "貼上文字…", "Paste text…"),
                        I("正则", "正則", "Pattern", "例如 \\d+", "例如 \\d+", "e.g. \\d+"),
                        I("替换为", "替換為", "Replace with", "例如 [数字]", "例如 [數字]", "e.g. [num]")},
                (c, in) -> {
                    Pattern p = Pattern.compile(v(in, 1));
                    return p.matcher(v(in, 0)).replaceAll(v(in, 2));
                }));

        Tools.add(Tools.tLong("text.regextest", "text", "正则测试", "正則測試", "Regex test",
                "看看正则能匹配到哪些片段、一共几处",
                "看看正則能匹配到哪些片段、一共幾處",
                "See what a pattern matches and how many hits there are.",
                new Tool.In[]{M("文本", "文字", "Text", "粘贴文本…", "貼上文字…", "Paste text…"),
                        I("正则", "正則", "Pattern", "例如 [\\w.]+@[\\w.]+", "例如 [\\w.]+@[\\w.]+", "e.g. [\\w.]+@[\\w.]+")},
                (c, in) -> {
                    Matcher m = Pattern.compile(v(in, 1)).matcher(v(in, 0));
                    StringBuilder sb = new StringBuilder();
                    int k = 0;
                    while (m.find() && k < 50) {
                        k++;
                        sb.append(k).append(". ").append(m.group());
                        if (m.groupCount() > 0) sb.append("  (").append(m.group(1)).append(")");
                        sb.append('\n');
                    }
                    if (k == 0) return T(c, "没有匹配。", "沒有匹配。", "No match.");
                    return T(c, "匹配 ", "匹配 ", "Matches: ") + k + "\n" + sb.toString().trim();
                }));

        Tools.add(Tools.t("text.rot13", "text", "ROT13", "ROT13", "ROT13",
                "字母整体错位 13 位，再解一次就还原", "字母整體錯位 13 位，再解一次就還原", "Shift letters by 13; apply again to undo.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : v(in, 0).toCharArray()) {
                        if (ch >= 'a' && ch <= 'z') sb.append((char) ('a' + (ch - 'a' + 13) % 26));
                        else if (ch >= 'A' && ch <= 'Z') sb.append((char) ('A' + (ch - 'A' + 13) % 26));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.t("text.caesar", "text", "凯撒密码", "凱撒密碼", "Caesar cipher",
                "按给定位移量整体移动字母", "依給定位移量整體移動字母", "Shift letters by the given amount.",
                new Tool.In[]{Tools.textIn(), I("位移", "位移", "Shift", "例如 3，负数是反方向", "例如 3，負數是反方向", "e.g. 3, negative goes back")},
                (c, in) -> {
                    int k = (int) n(in, 1) % 26;
                    if (k < 0) k += 26;
                    StringBuilder sb = new StringBuilder();
                    for (char ch : v(in, 0).toCharArray()) {
                        if (ch >= 'a' && ch <= 'z') sb.append((char) ('a' + (ch - 'a' + k) % 26));
                        else if (ch >= 'A' && ch <= 'Z') sb.append((char) ('A' + (ch - 'A' + k) % 26));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("text.morse", "text", "摩斯电码编码", "摩斯電碼編碼", "Morse encode",
                "英文与数字转成点和划，单词之间用 / 分开",
                "英文與數字轉成點和劃，單字之間用 / 分開",
                "English letters and digits to dots and dashes; words split by /.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> morseEncode(c, v(in, 0))));

        Tools.add(Tools.tLong("text.unmorse", "text", "摩斯电码解码", "摩斯電碼解碼", "Morse decode",
                "点和划还原成文字，用 / 或空格分词", "點和劃還原成文字，用 / 或空白分詞", "Dots and dashes back to text.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> morseDecode(v(in, 0))));

        Tools.add(Tools.tLong("text.digits", "text", "提取数字", "提取數字", "Extract numbers",
                "把文本里所有数字挑出来", "把文字裡所有數字挑出來", "Pull every number out of the text.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    Matcher m = Pattern.compile("-?\\d+(\\.\\d+)?").matcher(v(in, 0));
                    List<String> list = new ArrayList<>();
                    while (m.find()) list.add(m.group());
                    if (list.isEmpty()) return T(c, "没有数字。", "沒有數字。", "No numbers found.");
                    return T(c, "共 ", "共 ", "Found ") + list.size() + T(c, " 个：\n", " 個：\n", ":\n")
                            + Kit.join(list, ", ")
                            + "\n" + T(c, "合计：", "合計：", "Sum: ") + sumStrings(list);
                }));

        Tools.add(Tools.tLong("text.links", "text", "提取链接", "提取連結", "Extract links",
                "从文本里挑出 http/https 链接", "從文字裡挑出 http/https 連結", "Collect http and https links.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    Matcher m = Pattern.compile("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+").matcher(v(in, 0));
                    List<String> list = new ArrayList<>();
                    while (m.find()) list.add(m.group());
                    if (list.isEmpty()) return T(c, "没有链接。", "沒有連結。", "No links found.");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < list.size(); i++) sb.append(i + 1).append(". ").append(list.get(i)).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("text.emails", "text", "提取邮箱", "提取信箱", "Extract emails",
                "从文本里挑出邮箱地址", "從文字裡挑出信箱位址", "Collect email addresses.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    Matcher m = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+").matcher(v(in, 0));
                    List<String> list = new ArrayList<>();
                    while (m.find()) list.add(m.group());
                    if (list.isEmpty()) return T(c, "没有邮箱。", "沒有信箱。", "No email found.");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < list.size(); i++) sb.append(i + 1).append(". ").append(list.get(i)).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.t("text.mask", "text", "手机号脱敏", "手機號碼脫敏", "Mask a phone number",
                "保留前三后四，中间打星；其他号码按长度处理",
                "保留前三後四，中間打星；其他號碼依長度處理",
                "Keep the first three and last four digits and star the middle.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = v(in, 0).trim();
                    String digits = s.replaceAll("\\D", "");
                    if (digits.length() < 7) return T(c, "号码太短。", "號碼太短。", "Number is too short.");
                    String head = digits.substring(0, 3);
                    String tail = digits.substring(digits.length() - 4);
                    StringBuilder stars = new StringBuilder();
                    for (int i = 0; i < digits.length() - 7; i++) stars.append('*');
                    return head + stars + tail;
                }));

        Tools.add(Tools.tLong("text.template", "text", "模板填充", "模板填充", "Fill a template",
                "把 {name} 这类占位符换掉，键值用 name=小明 的格式写",
                "把 {name} 這類預留位置換掉，鍵值用 name=小明 的格式寫",
                "Replace {name} placeholders; write keys as name=Alex.",
                new Tool.In[]{M("模板", "模板", "Template", "你好 {name}，今天 {n} 度", "你好 {name}，今天 {n} 度", "Hi {name}, it is {n} degrees"),
                        M("键值", "鍵值", "Values", "name=小明\nn=30", "name=小明\nn=30", "name=Alex\nn=30")},
                (c, in) -> {
                    String out = v(in, 0);
                    for (String line : Kit.splitLines(v(in, 1))) {
                        int eq = line.indexOf('=');
                        if (eq <= 0) continue;
                        String k = line.substring(0, eq).trim();
                        String val = line.substring(eq + 1);
                        out = out.replace("{" + k + "}", val);
                    }
                    return out;
                }));

        Tools.add(Tools.t("text.brackets", "text", "括号匹配检查", "括號配對檢查", "Bracket check",
                "检查圆括号、方括号、花括号是否成对",
                "檢查圓括號、方括號、大括號是否成對",
                "Check that (), [] and {} are balanced.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = v(in, 0);
                    String open = "([{", close = ")]}";
                    ArrayList<Character> st = new ArrayList<>();
                    for (int i = 0; i < s.length(); i++) {
                        char ch = s.charAt(i);
                        int oi = open.indexOf(ch), ci = close.indexOf(ch);
                        if (oi >= 0) st.add(ch);
                        else if (ci >= 0) {
                            if (st.isEmpty() || open.indexOf(st.remove(st.size() - 1)) != ci)
                                return T(c, "不配对，问题在第 " + (i + 1) + " 个字符附近。",
                                        "不配對，問題在第 " + (i + 1) + " 個字元附近。",
                                        "Not balanced near character " + (i + 1) + ".");
                        }
                    }
                    return st.isEmpty() ? T(c, "括号全部成对。", "括號全部成對。", "All brackets are balanced.")
                            : T(c, "还有 " + st.size() + " 个左括号没关上。", "還有 " + st.size() + " 個左括號沒關上。", st.size() + " unclosed opening brackets.");
                }));

        Tools.add(Tools.tLong("text.space", "text", "空白规范化", "空白規範化", "Tidy whitespace",
                "连续空格压成一个，去掉行尾空格和多余空行",
                "連續空白壓成一個，去掉行尾空白和多餘空行",
                "Collapse runs of spaces, trim line ends and drop extra blank lines.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    List<String> out = new ArrayList<>();
                    boolean lastBlank = false;
                    for (String line : Kit.splitLines(v(in, 0))) {
                        String s = line.replaceAll("[ \\t\\u3000]+", " ").trim();
                        if (s.isEmpty()) {
                            if (lastBlank) continue;
                            lastBlank = true;
                        } else lastBlank = false;
                        out.add(s);
                    }
                    return Kit.join(out, "\n").trim();
                }));

        Tools.add(Tools.t("text.punct", "text", "中文标点转英文", "中文標點轉英文", "Full-width punctuation",
                "，。！？：；（）换成 , . ! ? : ; ( )", "，。！？：；（）換成 , . ! ? : ; ( )", "Turn full-width punctuation into ASCII.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> v(in, 0)
                        .replace('，', ',').replace('。', '.').replace('！', '!').replace('？', '?')
                        .replace('：', ':').replace('；', ';').replace('（', '(').replace('）', ')')
                        .replace('“', '"').replace('”', '"').replace('‘', '\'').replace('’', '\'')
                        .replace('、', ',').replace('《', '<').replace('》', '>')));

        Tools.add(Tools.tLong("text.revwords", "text", "词序反转", "詞序反轉", "Reverse words",
                "每个词不动，顺序倒过来；中文按空格分词",
                "每個詞不動，順序倒過來；中文依空白分詞",
                "Keep each word intact but reverse their order.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String[] w = v(in, 0).trim().split("\\s+");
                    List<String> l = new ArrayList<>(Arrays.asList(w));
                    Collections.reverse(l);
                    return Kit.join(l, " ");
                }));

        Tools.add(Tools.tLong("text.sortlen", "text", "按长度排序行", "依長度排序行", "Sort lines by length",
                "短行在前，长度一样时保持原顺序", "短行在前，長度一樣時保持原順序", "Shortest line first, ties keep original order.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    List<String> l = Kit.lines(v(in, 0));
                    Collections.sort(l, (a, b) -> a.trim().length() - b.trim().length());
                    return Kit.join(l, "\n");
                }));

        Tools.add(Tools.t("text.readtime", "text", "阅读时间", "閱讀時間", "Reading time",
                "按中文 400 字/分钟、英文 220 词/分钟估算",
                "依中文 400 字/分鐘、英文 220 詞/分鐘估算",
                "Estimate with 400 CJK chars or 220 words per minute.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = v(in, 0);
                    int cjk = 0;
                    for (int i = 0; i < s.length(); i++) {
                        char ch = s.charAt(i);
                        if (ch >= 0x4E00 && ch <= 0x9FFF) cjk++;
                    }
                    int words = s.replaceAll("[\\u4E00-\\u9FFF]", " ").trim().split("\\s+").length;
                    if (s.trim().isEmpty()) words = 0;
                    double min = cjk / 400.0 + words / 220.0;
                    return T(c, "汉字 ", "漢字 ", "CJK ") + cjk + T(c, " 个，英文 ", " 個，英文 ", " chars, words ") + words
                            + T(c, " 个\n约 ", " 個\n約 ", "\nAbout ") + Kit.fmt(min * 60, 0) + T(c, " 秒（含图会再长些）", " 秒（含圖會再長些）", " seconds");
                }));

        Tools.add(Tools.t("text.acronym", "text", "首字母缩写", "首字母縮寫", "Acronym",
                "取每个词的首字母并大写", "取每個詞的首字母並大寫", "First letter of every word, uppercased.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (String w : v(in, 0).trim().split("[\\s-]+")) {
                        if (!w.isEmpty()) sb.append(Character.toUpperCase(w.charAt(0)));
                    }
                    return sb.length() == 0 ? T(c, "输入为空。", "輸入為空。", "Input is empty.") : sb.toString();
                }));
    }

    static String sumStrings(List<String> list) {
        double s = 0;
        for (String x : list) {
            try { s += Double.parseDouble(x); } catch (Exception ignored) {}
        }
        return Kit.fmt(s);
    }

    private static final String[] MORSE_A = {".-", "-...", "-.-.", "-..", ".", "..-.", "--.", "....", "..",
            ".---", "-.-", ".-..", "--", "-.", "---", ".--.", "--.-", ".-.", "...", "-", "..-", "...-", ".--",
            "-..-", "-.--", "--.."};
    private static final String[] MORSE_N = {"-----", ".----", "..---", "...--", "....-", ".....", "-....",
            "--...", "---..", "----."};

    static String morseEncode(Context c, String s) {
        StringBuilder sb = new StringBuilder();
        StringBuilder skipped = new StringBuilder();
        for (char ch : s.toUpperCase(Locale.US).toCharArray()) {
            if (ch == ' ') { sb.append(" / "); continue; }
            if (ch >= 'A' && ch <= 'Z') sb.append(MORSE_A[ch - 'A']).append(' ');
            else if (ch >= '0' && ch <= '9') sb.append(MORSE_N[ch - '0']).append(' ');
            else if (ch != '\n' && ch != '\r' && skipped.indexOf(String.valueOf(ch)) < 0) skipped.append(ch);
        }
        String out = sb.toString().trim();
        if (out.isEmpty()) throw new IllegalArgumentException("morse");
        if (skipped.length() > 0) {
            out += "\n\n" + L.t(c, "摩斯电码只覆盖英文字母和数字，已跳过：", "摩斯電碼只涵蓋英文字母和數字，已跳過：", "Morse covers A–Z and 0–9 only; skipped: ") + skipped;
        }
        return out;
    }

    static String morseDecode(String s) {
        StringBuilder sb = new StringBuilder();
        for (String word : s.replace("/", " | ").trim().split("\\s+")) {
            if (word.equals("|")) { sb.append(' '); continue; }
            int idx = Arrays.asList(MORSE_A).indexOf(word);
            if (idx >= 0) sb.append((char) ('A' + idx));
            else {
                int d = Arrays.asList(MORSE_N).indexOf(word);
                if (d >= 0) sb.append((char) ('0' + d));
            }
        }
        if (sb.length() == 0) throw new IllegalArgumentException("morse");
        return sb.toString();
    }

    // ======================= 编码 =======================
    private static void code() {
        Tools.add(Tools.tLong("code.base32", "code", "Base32 编码", "Base32 編碼", "Base32 encode",
                "RFC 4648 的 Base32，常用于密钥和二次验证",
                "RFC 4648 的 Base32，常用於金鑰和二次驗證",
                "RFC 4648 Base32, common for secrets and 2FA.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> base32(v(in, 0).getBytes("UTF-8"), true)));

        Tools.add(Tools.tLong("code.unbase32", "code", "Base32 解码", "Base32 解碼", "Base32 decode",
                "把 Base32 还原成文字", "把 Base32 還原成文字", "Turn Base32 back into text.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> base32(v(in, 0).getBytes("UTF-8"), false)));

        Tools.add(Tools.tLong("code.sha512", "code", "SHA-512", "SHA-512", "SHA-512",
                "512 位摘要，比 SHA-256 更长", "512 位摘要，比 SHA-256 更長", "512-bit digest, longer than SHA-256.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> Kit.digest("SHA-512", v(in, 0))));

        Tools.add(Tools.t("code.crc32", "code", "CRC32 校验", "CRC32 校驗", "CRC32",
                "常用于压缩包和传输校验", "常用於壓縮檔和傳輸校驗", "Common for archives and transfer checks.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    java.util.zip.CRC32 crc = new java.util.zip.CRC32();
                    crc.update(v(in, 0).getBytes("UTF-8"));
                    long x = crc.getValue();
                    return String.format(Locale.US, "%08x", x) + "  (" + x + ")";
                }));

        Tools.add(Tools.tLong("code.jwt", "code", "JWT 解析", "JWT 解析", "Decode JWT",
                "只看内容不解密：拆出头信息与负载，顺手格式化成 JSON",
                "只看內容不解密：拆出標頭資訊與負載，順手格式化成 JSON",
                "Read-only: split header and payload and pretty-print them.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = v(in, 0).trim();
                    String[] p = s.split("\\.");
                    if (p.length < 2) throw new IllegalArgumentException("jwt");
                    String head = new String(b64u(p[0]), "UTF-8");
                    String body = new String(b64u(p[1]), "UTF-8");
                    String tail = p.length > 2 ? T(c, "签名段长度 ", "簽名段長度 ", "Signature length ") + p[2].length() : "";
                    return T(c, "头信息：\n", "標頭資訊：\n", "Header:\n") + Kit.jsonPretty(head)
                            + "\n\n" + T(c, "负载：\n", "負載：\n", "Payload:\n") + Kit.jsonPretty(body)
                            + (tail.isEmpty() ? "" : "\n\n" + tail);
                }));

        Tools.add(Tools.tLong("code.charcodes", "code", "字符转码位", "字元轉碼位", "Characters to code points",
                "每个字符的 Unicode 码位，十六进制", "每個字元的 Unicode 碼位，十六進位", "Unicode code point of each character.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    String s = v(in, 0);
                    for (int i = 0; i < s.length(); ) {
                        int cp = s.codePointAt(i);
                        sb.append(new String(Character.toChars(cp))).append("  U+")
                                .append(String.format(Locale.US, "%04X", cp)).append("  ").append(cp).append('\n');
                        i += Character.charCount(cp);
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("code.fromcodes", "code", "码位转字符", "碼位轉字元", "Code points to characters",
                "输入 U+4E2D 或 20013，用空格或逗号隔开",
                "輸入 U+4E2D 或 20013，用空白或逗號隔開",
                "Enter U+4E2D or 20013, separated by spaces or commas.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (String p : v(in, 0).trim().split("[\\s,]+")) {
                        if (p.isEmpty()) continue;
                        String h = p.toUpperCase(Locale.US).replace("U+", "").replace("0X", "");
                        int cp = Integer.parseInt(h, 16);
                        sb.appendCodePoint(cp);
                    }
                    if (sb.length() == 0) throw new IllegalArgumentException("empty");
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("code.utf8", "code", "UTF-8 字节分析", "UTF-8 位元組分析", "UTF-8 bytes",
                "字节数、十六进制串，以及每个字符占几个字节",
                "位元組數、十六進位串，以及每個字元佔幾個位元組",
                "Byte count, hex bytes and bytes per character.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    byte[] b = v(in, 0).getBytes("UTF-8");
                    StringBuilder per = new StringBuilder();
                    for (char ch : v(in, 0).toCharArray())
                        per.append(ch).append(':').append(String.valueOf(ch).getBytes("UTF-8").length).append("B  ");
                    return T(c, "字节数：", "位元組數：", "Bytes: ") + b.length
                            + "\nHEX: " + Kit.hex(b)
                            + "\n" + per.toString().trim();
                }));

        Tools.add(Tools.t("code.hmac", "code", "HMAC-SHA256", "HMAC-SHA256", "HMAC-SHA256",
                "用密钥对文本求签名，常用于接口校验",
                "用金鑰對文字求簽章，常用於介面校驗",
                "Sign text with a key, as API checks do.",
                new Tool.In[]{Tools.textIn(), I("密钥", "金鑰", "Key", "密钥文本", "金鑰文字", "Key text")},
                (c, in) -> {
                    javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
                    mac.init(new javax.crypto.spec.SecretKeySpec(v(in, 1).getBytes("UTF-8"), "HmacSHA256"));
                    return Kit.hex(mac.doFinal(v(in, 0).getBytes("UTF-8")));
                }));

        Tools.add(Tools.tLong("code.tooct", "code", "文本转八进制", "文字轉八進位", "Text to octal",
                "每个字节三位八进制，用空格隔开", "每個位元組三位八進位，用空白隔開", "Each byte as three octal digits.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (byte b : v(in, 0).getBytes("UTF-8")) sb.append(String.format(Locale.US, "%03o ", b & 0xFF));
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("code.fromoct", "code", "八进制转文本", "八進位轉文字", "Octal to text",
                "把三位一组的八进制还原成文字", "把三位一組的八進位還原成文字", "Turn three-digit octal groups back into text.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = v(in, 0).trim();
                    StringBuilder hex = new StringBuilder();
                    for (String p : s.split("\\s+")) {
                        if (p.isEmpty()) continue;
                        if (!p.matches("[0-7]{1,3}")) throw new IllegalArgumentException("oct");
                        hex.append(String.format(Locale.US, "%02x", Integer.parseInt(p, 8)));
                    }
                    return new String(Kit.unhex(hex.toString()), "UTF-8");
                }));
    }

    static String base32(byte[] data, boolean encode) throws Exception {
        if (encode) {
            String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
            StringBuilder sb = new StringBuilder();
            int buffer = 0, bits = 0;
            for (byte b : data) {
                buffer = (buffer << 8) | (b & 0xFF);
                bits += 8;
                while (bits >= 5) {
                    sb.append(abc.charAt((buffer >> (bits - 5)) & 31));
                    bits -= 5;
                }
            }
            if (bits > 0) sb.append(abc.charAt((buffer << (5 - bits)) & 31));
            while (sb.length() % 8 != 0) sb.append('=');
            return sb.toString();
        }
        String s = new String(data, "UTF-8").trim().replace("=", "").replace(" ", "").toUpperCase(Locale.US);
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int buffer = 0, bits = 0;
        for (char ch : s.toCharArray()) {
            int val = abc.indexOf(ch);
            if (val < 0) throw new IllegalArgumentException("base32");
            buffer = (buffer << 5) | val;
            bits += 5;
            if (bits >= 8) {
                out.write((buffer >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        return new String(out.toByteArray(), "UTF-8");
    }

    static byte[] b64u(String s) {
        return android.util.Base64.decode(s, android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING
                | android.util.Base64.NO_WRAP);
    }

    // ======================= 计算补充 =======================
    private static void calc() {
        Tools.add(Tools.t("calc.pctchange", "calc", "百分比变化", "百分比變化", "Percent change",
                "从 A 到 B 涨跌了百分之几", "從 A 到 B 漲跌了百分之幾", "How much B changed from A, in percent.",
                new Tool.In[]{I("原值 A", "原值 A", "From A", "例如 120", "例如 120", "e.g. 120"),
                        I("新值 B", "新值 B", "To B", "例如 150", "例如 150", "e.g. 150")},
                (c, in) -> {
                    double a = n(in, 0), b = n(in, 1);
                    if (a == 0) throw new IllegalArgumentException("zero");
                    double p = (b - a) / Math.abs(a) * 100;
                    return (p >= 0 ? T(c, "上涨 ", "上漲 ", "Up ") : T(c, "下降 ", "下降 ", "Down "))
                            + Kit.fmt(Math.abs(p), 2) + "%\n" + T(c, "变化量：", "變化量：", "Change: ") + Kit.fmt(b - a, 2);
                }));

        Tools.add(Tools.tLong("calc.sumlist", "calc", "求和", "求和", "Sum",
                "一串数字加起来，用空格、逗号或换行分开",
                "一串數字加起來，用空白、逗號或換行分開",
                "Add up a list of numbers.",
                new Tool.In[]{M("数字列表", "數字列表", "Numbers", "1 2 3.5\n或者一行一个", "1 2 3.5\n或者一行一個", "1 2 3.5")},
                (c, in) -> {
                    List<Double> l = nums(v(in, 0));
                    if (l.isEmpty()) throw new IllegalArgumentException("empty");
                    double s = 0;
                    for (double d : l) s += d;
                    return T(c, "共 ", "共 ", "Count ") + l.size() + T(c, " 个\n合计：", " 個\n合計：", "\nSum: ")
                            + Kit.fmt(s) + "\n" + T(c, "平均：", "平均：", "Mean: ") + Kit.fmt(s / l.size(), 4);
                }));

        Tools.add(Tools.t("calc.max", "calc", "最大值", "最大值", "Maximum",
                "一串数字里最大的那个", "一串數字裡最大的那個", "Largest value in a list.",
                new Tool.In[]{M("数字列表", "數字列表", "Numbers", "1 2 3", "1 2 3", "1 2 3")},
                (c, in) -> {
                    List<Double> l = nums(v(in, 0));
                    if (l.isEmpty()) throw new IllegalArgumentException("empty");
                    return Kit.fmt(Collections.max(l));
                }));

        Tools.add(Tools.t("calc.min", "calc", "最小值", "最小值", "Minimum",
                "一串数字里最小的那个", "一串數字裡最小的那個", "Smallest value in a list.",
                new Tool.In[]{M("数字列表", "數字列表", "Numbers", "1 2 3", "1 2 3", "1 2 3")},
                (c, in) -> {
                    List<Double> l = nums(v(in, 0));
                    if (l.isEmpty()) throw new IllegalArgumentException("empty");
                    return Kit.fmt(Collections.min(l));
                }));

        Tools.add(Tools.t("calc.mean", "calc", "平均值", "平均值", "Average",
                "算术平均，只看数字不看其他字符", "算術平均，只看數字不看其他字元", "Arithmetic mean of all numbers.",
                new Tool.In[]{M("数字列表", "數字列表", "Numbers", "1 2 3", "1 2 3", "1 2 3")},
                (c, in) -> {
                    List<Double> l = nums(v(in, 0));
                    if (l.isEmpty()) throw new IllegalArgumentException("empty");
                    double s = 0;
                    for (double d : l) s += d;
                    return Kit.fmt(s / l.size(), 4);
                }));

        Tools.add(Tools.tLong("calc.compare", "calc", "两数对比", "兩數對比", "Compare two numbers",
                "差多少、比值多少、谁大", "差多少、比值多少、誰大", "Difference, ratio and which is larger.",
                new Tool.In[]{Tools.numIn(), Tools.num2In()},
                (c, in) -> {
                    double a = n(in, 0), b = n(in, 1);
                    String cmp = a > b ? T(c, "A 更大", "A 更大", "A is larger")
                            : a < b ? T(c, "B 更大", "B 更大", "B is larger") : T(c, "两者相等", "兩者相等", "Equal");
                    return cmp + "\n" + T(c, "差：", "差：", "Difference: ") + Kit.fmt(a - b)
                            + "\n" + T(c, "比值 A/B：", "比值 A/B：", "Ratio A/B: ") + (b == 0 ? "—" : Kit.fmt(a / b, 4));
                }));
    }

    // ======================= 数学 =======================
    private static void math() {
        Tools.add(Tools.t("math.factorial", "math", "阶乘", "階乘", "Factorial",
                "n! 的值，n 建议不超过 170", "n! 的值，n 建議不超過 170", "n!, with n up to 170.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    int k = (int) n(in, 0);
                    if (k < 0 || k > 170) throw new IllegalArgumentException("range");
                    java.math.BigDecimal r = java.math.BigDecimal.ONE;
                    for (int i = 2; i <= k; i++) r = r.multiply(java.math.BigDecimal.valueOf(i));
                    return r.toPlainString();
                }));

        Tools.add(Tools.t("math.perm", "math", "排列数", "排列數", "Permutations",
                "从 n 个里取 k 个并讲究顺序", "從 n 個裡取 k 個並講究順序", "Ordered selections of k from n.",
                new Tool.In[]{I("n", "n", "n", "总数", "總數", "total"), I("k", "k", "k", "取出几个", "取出幾個", "how many")},
                (c, in) -> {
                    int N = (int) n(in, 0), K = (int) n(in, 1);
                    if (K < 0 || K > N) throw new IllegalArgumentException("range");
                    java.math.BigDecimal r = java.math.BigDecimal.ONE;
                    for (int i = 0; i < K; i++) r = r.multiply(java.math.BigDecimal.valueOf(N - i));
                    return r.toPlainString();
                }));

        Tools.add(Tools.t("math.comb", "math", "组合数", "組合數", "Combinations",
                "从 n 个里取 k 个，不考虑顺序", "從 n 個裡取 k 個，不考慮順序", "Unordered selections of k from n.",
                new Tool.In[]{I("n", "n", "n", "总数", "總數", "total"), I("k", "k", "k", "取出几个", "取出幾個", "how many")},
                (c, in) -> {
                    int N = (int) n(in, 0), K = (int) n(in, 1);
                    if (K < 0 || K > N) throw new IllegalArgumentException("range");
                    K = Math.min(K, N - K);
                    java.math.BigDecimal r = java.math.BigDecimal.ONE;
                    for (int i = 1; i <= K; i++)
                        r = r.multiply(java.math.BigDecimal.valueOf(N - K + i))
                                .divide(java.math.BigDecimal.valueOf(i), 0, java.math.RoundingMode.HALF_UP);
                    return r.toPlainString();
                }));

        Tools.add(Tools.t("math.sqrt", "math", "平方根", "平方根", "Square root",
                "顺便给出保留几位小数的结果", "順便給出保留幾位小數的結果", "Square root, with rounded forms.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    double x = n(in, 0);
                    if (x < 0) throw new IllegalArgumentException("negative");
                    double r = Math.sqrt(x);
                    return Kit.fmt(r, 8) + "\n" + T(c, "两位：", "兩位：", "2 dp: ") + Kit.fmt(r, 2)
                            + "\n" + T(c, "整数：", "整數：", "Rounded: ") + Kit.fmt(Math.round(r), 0);
                }));

        Tools.add(Tools.t("math.cbrt", "math", "立方根", "立方根", "Cube root",
                "负数也能算", "負數也能算", "Works for negative numbers too.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> Kit.fmt(Math.cbrt(n(in, 0)), 8)));

        Tools.add(Tools.t("math.log", "math", "对数", "對數", "Logarithm",
                "自然对数、以 10 为底、以 2 为底", "自然對數、以 10 為底、以 2 為底", "Natural, base-10 and base-2 logs.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    double x = n(in, 0);
                    if (x <= 0) throw new IllegalArgumentException("range");
                    return "ln: " + Kit.fmt(Math.log(x), 6) + "\nlog10: " + Kit.fmt(Math.log10(x), 6)
                            + "\nlog2: " + Kit.fmt(Math.log(x) / Math.log(2), 6);
                }));

        Tools.add(Tools.t("math.round", "math", "四舍五入", "四捨五入", "Round",
                "保留指定位数", "保留指定位數", "Round to a number of decimal places.",
                new Tool.In[]{Tools.numIn(), I("小数位", "小數位", "Decimals", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> Kit.fmt(n(in, 0), Math.max(0, (int) n(in, 1)))));

        Tools.add(Tools.t("math.ceil", "math", "向上取整", "向上取整", "Ceiling",
                "不小于它的最小整数", "不小於它的最小整數", "Smallest integer not below the value.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> String.valueOf((long) Math.ceil(n(in, 0)))));

        Tools.add(Tools.t("math.floor", "math", "向下取整", "向下取整", "Floor",
                "不大于它的最大整数", "不大於它的最大整數", "Largest integer not above the value.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> String.valueOf((long) Math.floor(n(in, 0)))));

        Tools.add(Tools.t("math.abs", "math", "绝对值", "絕對值", "Absolute value",
                "去掉正负号", "去掉正負號", "Drop the sign.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> Kit.fmt(Math.abs(n(in, 0)))));

        Tools.add(Tools.t("math.series", "math", "连续整数和", "連續整數和", "Sum 1 to n",
                "1 加到 n，顺便给乘积", "1 加到 n，順便給乘積", "1+2+…+n and n!.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    long k = (long) n(in, 0);
                    if (k < 0) throw new IllegalArgumentException("range");
                    return T(c, "和：", "和：", "Sum: ") + (k * (k + 1) / 2) + "\n" + T(c, "项数：", "項數：", "Terms: ") + k;
                }));

        Tools.add(Tools.tLong("math.median", "math", "中位数", "中位數", "Median",
                "排序后正中间的数，偶数个就取平均", "排序後正中間的數，偶數個就取平均", "Middle value after sorting.",
                new Tool.In[]{M("数字列表", "數字列表", "Numbers", "1 3 5 9", "1 3 5 9", "1 3 5 9")},
                (c, in) -> {
                    List<Double> l = nums(v(in, 0));
                    if (l.isEmpty()) throw new IllegalArgumentException("empty");
                    Collections.sort(l);
                    int sz = l.size();
                    double m = sz % 2 == 1 ? l.get(sz / 2) : (l.get(sz / 2 - 1) + l.get(sz / 2)) / 2;
                    return T(c, "中位数：", "中位數：", "Median: ") + Kit.fmt(m, 4)
                            + "\n" + T(c, "最小 ", "最小 ", "Min ") + Kit.fmt(l.get(0)) + T(c, "，最大 ", "，最大 ", ", max ") + Kit.fmt(l.get(sz - 1));
                }));

        Tools.add(Tools.tLong("math.stdev", "math", "标准差", "標準差", "Standard deviation",
                "给出总体和样本两种结果", "給出母體和樣本兩種結果", "Both population and sample values.",
                new Tool.In[]{M("数字列表", "數字列表", "Numbers", "1 2 3 4", "1 2 3 4", "1 2 3 4")},
                (c, in) -> {
                    List<Double> l = nums(v(in, 0));
                    if (l.size() < 2) throw new IllegalArgumentException("range");
                    double s = 0;
                    for (double d : l) s += d;
                    double mean = s / l.size(), ss = 0;
                    for (double d : l) ss += (d - mean) * (d - mean);
                    return T(c, "总体标准差：", "母體標準差：", "Population: ") + Kit.fmt(Math.sqrt(ss / l.size()), 6)
                            + "\n" + T(c, "样本标准差：", "樣本標準差：", "Sample: ") + Kit.fmt(Math.sqrt(ss / (l.size() - 1)), 6)
                            + "\n" + T(c, "平均：", "平均：", "Mean: ") + Kit.fmt(mean, 6);
                }));

        Tools.add(Tools.tLong("math.quadratic", "math", "一元二次方程", "一元二次方程", "Quadratic",
                "ax²+bx+c=0，给出判别式和根", "ax²+bx+c=0，給出判別式和根", "Roots of ax²+bx+c=0.",
                new Tool.In[]{I("a", "a", "a", "例如 1", "例如 1", "e.g. 1"),
                        I("b", "b", "b", "例如 -3", "例如 -3", "e.g. -3"),
                        I("c", "c", "c", "例如 2", "例如 2", "e.g. 2")},
                (c, in) -> {
                    double a = n(in, 0), b = n(in, 1), cc = n(in, 2);
                    if (a == 0) throw new IllegalArgumentException("zero");
                    double d = b * b - 4 * a * cc;
                    String head = "Δ = " + Kit.fmt(d, 6);
                    if (d > 0) {
                        double r1 = (-b + Math.sqrt(d)) / (2 * a), r2 = (-b - Math.sqrt(d)) / (2 * a);
                        return head + "\n" + T(c, "两个实根：", "兩個實根：", "Two real roots: ") + Kit.fmt(r1, 6) + " , " + Kit.fmt(r2, 6);
                    }
                    if (d == 0) return head + "\n" + T(c, "一个重根：", "一個重根：", "One repeated root: ") + Kit.fmt(-b / (2 * a), 6);
                    double re = -b / (2 * a), im = Math.sqrt(-d) / (2 * a);
                    return head + "\n" + T(c, "一对共轭复根：", "一對共軛複根：", "Complex roots: ")
                            + Kit.fmt(re, 6) + " ± " + Kit.fmt(im, 6) + "i";
                }));

        Tools.add(Tools.t("math.circle", "math", "圆的计算", "圓的計算", "Circle",
                "半径给面积、周长、直径", "半徑給面積、周長、直徑", "Area, circumference and diameter from radius.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    double r = n(in, 0);
                    if (r < 0) throw new IllegalArgumentException("negative");
                    return T(c, "直径：", "直徑：", "Diameter: ") + Kit.fmt(r * 2, 4)
                            + "\n" + T(c, "周长：", "周長：", "Circumference: ") + Kit.fmt(2 * Math.PI * r, 4)
                            + "\n" + T(c, "面积：", "面積：", "Area: ") + Kit.fmt(Math.PI * r * r, 4);
                }));

        Tools.add(Tools.t("math.triangle", "math", "三角形面积", "三角形面積", "Triangle area",
                "三边长度，海伦公式", "三邊長度，海龍公式", "Three sides, Heron's formula.",
                new Tool.In[]{I("边 a", "邊 a", "Side a", "例如 3", "例如 3", "e.g. 3"),
                        I("边 b", "邊 b", "Side b", "例如 4", "例如 4", "e.g. 4"),
                        I("边 c", "邊 c", "Side c", "例如 5", "例如 5", "e.g. 5")},
                (c, in) -> {
                    double a = n(in, 0), b = n(in, 1), cc = n(in, 2);
                    if (a + b <= cc || a + cc <= b || b + cc <= a) throw new IllegalArgumentException("range");
                    double p = (a + b + cc) / 2;
                    double area = Math.sqrt(p * (p - a) * (p - b) * (p - cc));
                    return T(c, "面积：", "面積：", "Area: ") + Kit.fmt(area, 4)
                            + "\n" + T(c, "半周长：", "半周長：", "Semi-perimeter: ") + Kit.fmt(p, 4);
                }));

        Tools.add(Tools.t("math.sphere", "math", "球体积与表面积", "球體積與表面積", "Sphere",
                "半径给体积和表面积", "半徑給體積和表面積", "Volume and surface area from radius.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    double r = n(in, 0);
                    if (r < 0) throw new IllegalArgumentException("negative");
                    return T(c, "体积：", "體積：", "Volume: ") + Kit.fmt(4.0 / 3 * Math.PI * r * r * r, 4)
                            + "\n" + T(c, "表面积：", "表面積：", "Surface: ") + Kit.fmt(4 * Math.PI * r * r, 4);
                }));

        Tools.add(Tools.t("math.perr", "math", "百分比误差", "百分比誤差", "Percent error",
                "测量值和真实值之间的偏差", "測量值和真實值之間的偏差", "Deviation between measured and true value.",
                new Tool.In[]{I("测量值", "測量值", "Measured", "例如 9.8", "例如 9.8", "e.g. 9.8"),
                        I("真实值", "真實值", "Actual", "例如 9.81", "例如 9.81", "e.g. 9.81")},
                (c, in) -> {
                    double m = n(in, 0), a = n(in, 1);
                    if (a == 0) throw new IllegalArgumentException("zero");
                    return Kit.fmt(Math.abs(m - a) / Math.abs(a) * 100, 3) + "%";
                }));

        Tools.add(Tools.t("math.prime", "math", "质数判断", "質數判斷", "Prime check",
                "判断一个数是不是质数，顺便给出因数个数",
                "判斷一個數是不是質數，順便給出因數個數",
                "Whether a number is prime and how many divisors it has.",
                new Tool.In[]{Tools.numIn()}, (c, in) -> {
                    long k = (long) n(in, 0);
                    if (k < 2) return T(c, k + " 不是质数。", k + " 不是質數。", k + " is not prime.");
                    int cnt = 0;
                    for (long i = 1; i * i <= k; i++) {
                        if (k % i == 0) cnt += (i * i == k) ? 1 : 2;
                    }
                    return (cnt == 2 ? T(c, k + " 是质数。", k + " 是質數。", k + " is prime.")
                            : T(c, k + " 不是质数。", k + " 不是質數。", k + " is not prime."))
                            + "\n" + T(c, "因数个数：", "因數個數：", "Divisors: ") + cnt;
                }));
    }

    private Extra() {}
}
