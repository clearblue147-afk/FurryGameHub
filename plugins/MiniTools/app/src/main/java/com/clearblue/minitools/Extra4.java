package com.clearblue.minitools;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 扩展第四批：文本进阶与编码补充。 */
final class Extra4 {

    static void addAll() {
        text();
        code();
        Extra5.addAll();
    }

    private static Tool.In I(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.I(zh, tw, en, hz, htw, hen);
    }

    private static Tool.In M(String zh, String tw, String en, String hz, String htw, String hen) {
        return Extra.M(zh, tw, en, hz, htw, hen);
    }

    private static String T(Context c, String zh, String tw, String en) { return L.t(c, zh, tw, en); }

    private static void text() {
        Tools.add(Tools.tLong("text.swapcase", "text", "大小写互换", "大小寫互換", "Swap case",
                "大写变小写、小写变大写", "大寫變小寫、小寫變大寫", "Upper becomes lower and the reverse.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) {
                        if (Character.isUpperCase(ch)) sb.append(Character.toLowerCase(ch));
                        else if (Character.isLowerCase(ch)) sb.append(Character.toUpperCase(ch));
                        else sb.append(ch);
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("text.titlecase", "text", "词首大写", "詞首大寫", "Title case",
                "每个英文单词首字母大写，其余小写", "每個英文單字首字母大寫，其餘小寫", "Capitalise the first letter of each word.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    boolean start = true;
                    for (char ch : in[0].toCharArray()) {
                        if (Character.isLetterOrDigit(ch)) {
                            sb.append(start ? Character.toUpperCase(ch) : ch);
                            start = false;
                        } else {
                            sb.append(ch);
                            start = ch != '\'';
                        }
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.t("text.uniqchars", "text", "字符去重", "字元去重", "Unique characters",
                "相同字符只留第一次出现，顺序不变", "相同字元只留第一次出現，順序不變", "Keep only the first occurrence of each character.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    java.util.Set<Character> seen = new java.util.HashSet<>();
                    for (char ch : in[0].toCharArray()) if (seen.add(ch)) sb.append(ch);
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("text.split", "text", "按分隔符拆分", "依分隔符拆分", "Split",
                "把一段文本按分隔符拆成多行", "把一段文字依分隔符拆成多行", "Split text into lines by a delimiter.",
                new Tool.In[]{M("文本", "文字", "Text", "a,b,c", "a,b,c", "a,b,c"),
                        I("分隔符", "分隔符", "Delimiter", "例如 ,", "例如 ,", "e.g. ,")},
                (c, in) -> {
                    String d = in[1];
                    if (d.isEmpty()) throw new IllegalArgumentException("empty");
                    String[] parts = in[0].split(Pattern.quote(d));
                    return Kit.join(new ArrayList<>(java.util.Arrays.asList(parts)), "\n");
                }));

        Tools.add(Tools.tLong("text.join", "text", "按分隔符合并", "依分隔符合併", "Join",
                "多行合成一行，用你给的分隔符连接", "多行併成一行，用你給的分隔符連接", "Join lines with a delimiter.",
                new Tool.In[]{M("每行一个", "每行一個", "One per line", "a\nb\nc", "a\nb\nc", "a\nb\nc"),
                        I("分隔符", "分隔符", "Delimiter", "例如 , 或 \\n", "例如 , 或 \\n", "e.g. , or \\n")},
                (c, in) -> {
                    String d = in[1].replace("\\n", "\n").replace("\\t", "\t");
                    List<String> out = new ArrayList<>();
                    for (String x : Kit.splitLines(in[0])) if (!x.trim().isEmpty()) out.add(x.trim());
                    if (out.isEmpty()) throw new IllegalArgumentException("empty");
                    return Kit.join(out, d);
                }));

        Tools.add(Tools.tLong("text.pad", "text", "定宽对齐", "定寬對齊", "Pad to width",
                "每行右侧补空格到指定宽度，方便贴进等宽环境",
                "每行右側補空白到指定寬度，方便貼進等寬環境",
                "Right-pad every line to a fixed width.",
                new Tool.In[]{M("文本", "文字", "Text", "多行文本", "多行文字", "multi-line text"),
                        I("宽度", "寬度", "Width", "例如 20", "例如 20", "e.g. 20")},
                (c, in) -> {
                    int w = (int) Extra.n(in, 1);
                    if (w <= 0 || w > 200) throw new IllegalArgumentException("range");
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) {
                        sb.append(line);
                        for (int i = line.length(); i < w; i++) sb.append(' ');
                        sb.append('\n');
                    }
                    return sb.toString().replaceAll("\\n$", "");
                }));

        Tools.add(Tools.tLong("text.dupcount", "text", "重复行统计", "重複行統計", "Count duplicates",
                "看哪些行出现了不止一次，按次数排序", "看哪些行出現了不止一次，依次數排序", "Which lines repeat, most frequent first.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    Map<String, Integer> map = new LinkedHashMap<>();
                    for (String line : Kit.splitLines(in[0])) {
                        String s = line.trim();
                        if (s.isEmpty()) continue;
                        map.put(s, map.containsKey(s) ? map.get(s) + 1 : 1);
                    }
                    List<Map.Entry<String, Integer>> list = new ArrayList<>(map.entrySet());
                    java.util.Collections.sort(list, (a, b) -> b.getValue() - a.getValue());
                    StringBuilder sb = new StringBuilder();
                    int shown = 0;
                    for (Map.Entry<String, Integer> e : list) {
                        if (e.getValue() < 2) continue;
                        sb.append(e.getValue()).append(" × ").append(e.getKey()).append('\n');
                        if (++shown >= 50) break;
                    }
                    return shown == 0 ? T(c, "没有重复行。", "沒有重複行。", "No duplicate lines.") : sb.toString().trim();
                }));

        Tools.add(Tools.tLong("text.vertical", "text", "竖排文字", "豎排文字", "Vertical text",
                "把一段话竖着排，一个字一行", "把一段話豎著排，一個字一行", "One character per line.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].replace(" ", "").toCharArray()) sb.append(ch).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("text.reverselines", "text", "每行反转", "每行反轉", "Reverse each line",
                "行数不变，每行文字倒过来", "行數不變，每行文字倒過來", "Reverse the characters of each line.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    List<String> out = new ArrayList<>();
                    for (String line : Kit.splitLines(in[0])) out.add(new StringBuilder(line).reverse().toString());
                    return Kit.join(out, "\n");
                }));

        Tools.add(Tools.tLong("text.strip", "text", "删除指定字符", "刪除指定字元", "Remove characters",
                "把文本里出现的这些字符全删掉", "把文字裡出現的這些字元全刪掉", "Delete every listed character.",
                new Tool.In[]{M("文本", "文字", "Text", "粘贴文本…", "貼上文字…", "paste text…"),
                        I("要删的字符", "要刪的字元", "Characters", "例如 ，。 空格", "例如 ，。 空白", "e.g. , . space")},
                (c, in) -> {
                    String drop = in[1].replace("空格", " ").replace("空白", " ");
                    if (drop.isEmpty()) throw new IllegalArgumentException("empty");
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) if (drop.indexOf(ch) < 0) sb.append(ch);
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("text.keep", "text", "只保留指定字符", "只保留指定字元", "Keep characters",
                "除了这些字符，其他全部删掉", "除了這些字元，其他全部刪掉", "Keep only the listed characters.",
                new Tool.In[]{M("文本", "文字", "Text", "粘贴文本…", "貼上文字…", "paste text…"),
                        I("保留的字符", "保留的字元", "Characters", "例如 0-9a-zA-Z", "例如 0-9a-zA-Z", "e.g. 0-9a-zA-Z")},
                (c, in) -> {
                    String spec = in[1].trim();
                    if (spec.isEmpty()) throw new IllegalArgumentException("empty");
                    String re = "[" + spec.replace("\\", "\\\\") + "]";
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) if (String.valueOf(ch).matches(re)) sb.append(ch);
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("text.col", "text", "提取第几列", "提取第幾欄", "Pick a column",
                "按分隔符切开，只取第 n 列", "依分隔符切開，只取第 n 欄", "Split by a delimiter and keep column n.",
                new Tool.In[]{M("文本", "文字", "Text", "a,1\nb,2", "a,1\nb,2", "a,1\nb,2"),
                        I("第几列", "第幾欄", "Column", "例如 2", "例如 2", "e.g. 2"),
                        I("分隔符", "分隔符", "Delimiter", "默认 ,", "預設 ,", "default ,")},
                (c, in) -> {
                    int n = (int) Extra.n(in, 1);
                    if (n <= 0) throw new IllegalArgumentException("range");
                    String d = in.length > 2 && !in[2].trim().isEmpty() ? in[2] : ",";
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) {
                        String[] parts = line.split(Pattern.quote(d), -1);
                        if (n <= parts.length) sb.append(parts[n - 1]).append('\n');
                    }
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("text.affix", "text", "每行加前后缀", "每行加前後綴", "Prefix and suffix",
                "批量给每行加东西，生成列表或代码很方便", "批次給每行加東西，產生清單或程式碼很方便", "Add a prefix and a suffix to every line.",
                new Tool.In[]{M("每行一个", "每行一個", "One per line", "a\nb", "a\nb", "a\nb"),
                        I("前缀", "前綴", "Prefix", "例如 - ", "例如 - ", "e.g. - "),
                        I("后缀", "後綴", "Suffix", "例如 ;", "例如 ;", "e.g. ;")},
                (c, in) -> {
                    String pre = in.length > 1 ? in[1] : "", suf = in.length > 2 ? in[2] : "";
                    StringBuilder sb = new StringBuilder();
                    for (String line : Kit.splitLines(in[0])) sb.append(pre).append(line).append(suf).append('\n');
                    return sb.toString().replaceAll("\\n$", "");
                }));

        Tools.add(Tools.t("text.sentence", "text", "句子与段落", "句子與段落", "Sentences",
                "数一数有几个句子、几个段落", "數一數有幾個句子、幾個段落", "Count sentences and paragraphs.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String s = in[0].trim();
                    if (s.isEmpty()) throw new IllegalArgumentException("empty");
                    int sentences = 0;
                    Matcher m = Pattern.compile("[.!?。！？]+").matcher(s);
                    while (m.find()) sentences++;
                    if (sentences == 0) sentences = 1;
                    int paras = 0;
                    for (String p : s.split("\\n\\s*\\n")) if (!p.trim().isEmpty()) paras++;
                    return T(c, "句子：", "句子：", "Sentences: ") + sentences
                            + "\n" + T(c, "段落：", "段落：", "Paragraphs: ") + Math.max(1, paras);
                }));

        Tools.add(Tools.tLong("text.punctfull", "text", "英文标点转全角", "英文標點轉全形", "Full-width punctuation",
                "把 , . ! ? 换成中文里的标点", "把 , . ! ? 換成中文裡的標點", "Turn ASCII punctuation into full-width forms.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> in[0]
                        .replace(',', '，').replace('.', '。').replace('!', '！').replace('?', '？')
                        .replace(':', '：').replace(';', '；').replace('(', '（').replace(')', '）')));

        Tools.add(Tools.t("text.maskemail", "text", "邮箱脱敏", "信箱脫敏", "Mask an email",
                "保留首尾字符，中间打星", "保留首尾字元，中間打星", "Keep the edges, star the middle.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim();
                    int at = s.indexOf('@');
                    if (at <= 0) throw new IllegalArgumentException("email");
                    String name = s.substring(0, at), host = s.substring(at);
                    if (name.length() <= 2) return name.charAt(0) + "***" + host;
                    return name.charAt(0) + "***" + name.charAt(name.length() - 1) + host;
                }));

        Tools.add(Tools.tLong("text.idcard", "text", "身份证校验", "身分證校驗", "ID number",
                "校验 18 位号码的校验位，并给出脱敏写法", "校驗 18 位號碼的校驗位，並給出脫敏寫法", "Check the checksum and mask the number.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].trim().toUpperCase(Locale.US);
                    if (s.length() != 18) throw new IllegalArgumentException("idcard");
                    int[] w = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
                    String map = "10X98765432";
                    int sum = 0;
                    for (int i = 0; i < 17; i++) {
                        char ch = s.charAt(i);
                        if (ch < '0' || ch > '9') throw new IllegalArgumentException("idcard");
                        sum += (ch - '0') * w[i];
                    }
                    char want = map.charAt(sum % 11);
                    boolean ok = want == s.charAt(17);
                    String masked = s.substring(0, 6) + "********" + s.substring(14);
                    return masked + "\n" + (ok ? T(c, "校验位正确。", "校驗位正確。", "Checksum is valid.")
                            : T(c, "校验位不对，应为 ", "校驗位不對，應為 ", "Checksum should be ") + want);
                }));

        Tools.add(Tools.t("text.luhn", "text", "银行卡 Luhn 校验", "銀行卡 Luhn 校驗", "Luhn check",
                "按 Luhn 算法检查卡号有没有打错", "依 Luhn 演算法檢查卡號有沒有打錯", "Luhn check for a card number.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String s = in[0].replaceAll("\\D", "");
                    if (s.length() < 12) throw new IllegalArgumentException("card");
                    int sum = 0;
                    boolean dbl = false;
                    for (int i = s.length() - 1; i >= 0; i--) {
                        int d = s.charAt(i) - '0';
                        if (dbl) {
                            d *= 2;
                            if (d > 9) d -= 9;
                        }
                        sum += d;
                        dbl = !dbl;
                    }
                    return (sum % 10 == 0 ? T(c, "校验通过，格式看起来是对的。", "校驗通過，格式看起來是對的。", "Passes the Luhn check.")
                            : T(c, "校验不通过，可能有一位数字打错了。", "校驗不通過，可能有一位數字打錯了。", "Fails the Luhn check."))
                            + "\n" + T(c, "位数：", "位數：", "Digits: ") + s.length();
                }));
    }

    private static void code() {
        Tools.add(Tools.tLong("code.sha384", "code", "SHA-384", "SHA-384", "SHA-384",
                "384 位摘要，SHA-2 家族里比 256 长、比 512 短", "384 位摘要，SHA-2 家族裡比 256 長、比 512 短", "384-bit digest from the SHA-2 family.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> Kit.digest("SHA-384", in[0])));

        Tools.add(Tools.tLong("code.b64mime", "code", "Base64 折行", "Base64 折行", "Base64 with line breaks",
                "每 76 个字符换一行，贴进邮件或配置文件不炸行",
                "每 76 個字元換一行，貼進郵件或設定檔不炸行",
                "Wrap Base64 every 76 characters.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    String b = android.util.Base64.encodeToString(in[0].getBytes("UTF-8"), android.util.Base64.NO_WRAP);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < b.length(); i += 76)
                        sb.append(b, i, Math.min(b.length(), i + 76)).append('\n');
                    return sb.toString().trim();
                }));

        Tools.add(Tools.tLong("code.cescape", "code", "C 字符串转义", "C 字串轉義", "C escape",
                "转成带 \\n \\t \\\" 的写法，放进代码里", "轉成帶 \\n \\t \\\" 的寫法，放進程式碼裡", "Escape into a C-style string literal.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) {
                        switch (ch) {
                            case '\\': sb.append("\\\\"); break;
                            case '"': sb.append("\\\""); break;
                            case '\n': sb.append("\\n"); break;
                            case '\r': sb.append("\\r"); break;
                            case '\t': sb.append("\\t"); break;
                            default:
                                if (ch < 0x20) sb.append(String.format(Locale.US, "\\u%04x", (int) ch));
                                else sb.append(ch);
                        }
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("code.cunescape", "code", "C 字符串还原", "C 字串還原", "C unescape",
                "把 \\n \\t \\u4e2d 这些转义还原成真字符", "把 \\n \\t \\u4e2d 這些轉義還原成真字元", "Turn escapes back into characters.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    String s = in[0];
                    for (int i = 0; i < s.length(); i++) {
                        char ch = s.charAt(i);
                        if (ch != '\\' || i + 1 >= s.length()) { sb.append(ch); continue; }
                        char n = s.charAt(++i);
                        switch (n) {
                            case 'n': sb.append('\n'); break;
                            case 'r': sb.append('\r'); break;
                            case 't': sb.append('\t'); break;
                            case '\\': sb.append('\\'); break;
                            case '"': sb.append('"'); break;
                            case '\'': sb.append('\''); break;
                            case 'u':
                                if (i + 4 < s.length()) {
                                    sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                                    i += 4;
                                } else sb.append("\\u");
                                break;
                            default: sb.append('\\').append(n);
                        }
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("code.jesc", "code", "JSON 字符串转义", "JSON 字串轉義", "JSON escape",
                "把文本转成可以塞进 JSON 双引号里的样子", "把文字轉成可以塞進 JSON 雙引號裡的樣子", "Escape text for a JSON string.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    StringBuilder sb = new StringBuilder();
                    for (char ch : in[0].toCharArray()) {
                        switch (ch) {
                            case '"': sb.append("\\\""); break;
                            case '\\': sb.append("\\\\"); break;
                            case '\n': sb.append("\\n"); break;
                            case '\r': sb.append("\\r"); break;
                            case '\t': sb.append("\\t"); break;
                            default:
                                if (ch < 0x20) sb.append(String.format(Locale.US, "\\u%04x", (int) ch));
                                else sb.append(ch);
                        }
                    }
                    return sb.toString();
                }));

        Tools.add(Tools.tLong("code.junesc", "code", "JSON 字符串还原", "JSON 字串還原", "JSON unescape",
                "把 \\u4e2d \\n 这些还原成原字符", "把 \\u4e2d \\n 這些還原成原字元", "Decode JSON escapes.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    try {
                        return new org.json.JSONArray("[\"" + in[0].replace("\n", "\\n") + "\"]").getString(0);
                    } catch (Exception e) {
                        throw new IllegalArgumentException("json:escape");
                    }
                }));

        Tools.add(new Tool("code.totp", "code", "动态验证码 TOTP", "動態驗證碼 TOTP", "TOTP code",
                "按 Base32 密钥算当前 6 位动态码，30 秒一换",
                "依 Base32 金鑰算目前 6 位動態碼，30 秒一換",
                "Current 6-digit TOTP from a Base32 secret.",
                new Tool.In[]{I("Base32 密钥", "Base32 金鑰", "Base32 secret", "例如 JBSWY3DPEHPK3PXP", "例如 JBSWY3DPEHPK3PXP", "e.g. JBSWY3DPEHPK3PXP")},
                (c, in) -> {
                    String secret = in[0].trim().replace(" ", "").toUpperCase(Locale.US);
                    if (secret.isEmpty()) throw new IllegalArgumentException("empty");
                    byte[] key = android.util.Base64.decode(padB32(secret), android.util.Base64.DEFAULT);
                    long step = System.currentTimeMillis() / 1000 / 30;
                    byte[] msg = new byte[8];
                    for (int i = 7; i >= 0; i--) {
                        msg[i] = (byte) (step & 0xFF);
                        step >>= 8;
                    }
                    javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA1");
                    mac.init(new javax.crypto.spec.SecretKeySpec(key, "HmacSHA1"));
                    byte[] h = mac.doFinal(msg);
                    int off = h[h.length - 1] & 0x0F;
                    int bin = ((h[off] & 0x7F) << 24) | ((h[off + 1] & 0xFF) << 16)
                            | ((h[off + 2] & 0xFF) << 8) | (h[off + 3] & 0xFF);
                    int code = bin % 1000000;
                    long left = 30 - (System.currentTimeMillis() / 1000 % 30);
                    return String.format(Locale.US, "%06d", code)
                            + "\n" + T(c, "剩余 ", "剩餘 ", "Expires in ") + left + T(c, " 秒", " 秒", " s");
                }, false, false));

        Tools.add(Tools.t("code.adler32", "code", "Adler-32 校验", "Adler-32 校驗", "Adler-32",
                "比 CRC32 更快的轻量校验", "比 CRC32 更快的輕量校驗", "A lightweight checksum faster than CRC32.",
                new Tool.In[]{Tools.textIn()}, (c, in) -> {
                    java.util.zip.Adler32 a = new java.util.zip.Adler32();
                    a.update(in[0].getBytes("UTF-8"));
                    return String.format(Locale.US, "%08x  (%d)", a.getValue(), a.getValue());
                }));

        Tools.add(Tools.tLong("code.xor", "code", "XOR 加密", "XOR 加密", "XOR encrypt",
                "用密钥逐字节异或，输出十六进制；只适合练手，别当真加密",
                "用金鑰逐位元組互斥或，輸出十六進位；只適合練手，別當真加密",
                "Byte-wise XOR with a key, hex out. Toy only, not real crypto.",
                new Tool.In[]{M("文本", "文字", "Text", "要处理的内容", "要處理的內容", "content"),
                        I("密钥", "金鑰", "Key", "例如 abc", "例如 abc", "e.g. abc")},
                (c, in) -> {
                    byte[] key = in[1].getBytes("UTF-8");
                    if (key.length == 0) throw new IllegalArgumentException("empty");
                    byte[] data = in[0].getBytes("UTF-8");
                    byte[] out = new byte[data.length];
                    for (int i = 0; i < data.length; i++) out[i] = (byte) (data[i] ^ key[i % key.length]);
                    return Kit.hex(out);
                }));

        Tools.add(Tools.tLong("code.unxor", "code", "XOR 解密", "XOR 解密", "XOR decrypt",
                "把上一步的十六进制还原回文本", "把上一步的十六進位還原回文字", "Turn the hex back into text.",
                new Tool.In[]{Tools.lineIn(), I("密钥", "金鑰", "Key", "与加密时相同", "與加密時相同", "same key")},
                (c, in) -> {
                    byte[] key = in[1].getBytes("UTF-8");
                    if (key.length == 0) throw new IllegalArgumentException("empty");
                    byte[] data = Kit.unhex(in[0]);
                    byte[] out = new byte[data.length];
                    for (int i = 0; i < data.length; i++) out[i] = (byte) (data[i] ^ key[i % key.length]);
                    return new String(out, "UTF-8");
                }));

        Tools.add(Tools.tLong("code.base58", "code", "Base58 编解码", "Base58 編解碼", "Base58",
                "比特币用的字母表，去掉了容易看混的 0OIl",
                "比特幣用的字母表，去掉了容易看混的 0OIl",
                "The Bitcoin alphabet without 0OIl.",
                new Tool.In[]{Tools.lineIn()}, (c, in) -> {
                    String enc = base58(in[0].getBytes("UTF-8"), true);
                    String dec = base58(enc.getBytes("UTF-8"), false);
                    return enc + "\n" + T(c, "解回：", "解回：", "Decoded: ") + dec;
                }));
    }

    private static String padB32(String s) {
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() % 8 != 0) sb.append('=');
        return sb.toString();
    }

    private static final String B58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";

    static String base58(byte[] data, boolean encode) {
        if (encode) {
            java.math.BigInteger v = new java.math.BigInteger(1, data);
            StringBuilder sb = new StringBuilder();
            while (v.signum() > 0) {
                java.math.BigInteger[] qr = v.divideAndRemainder(java.math.BigInteger.valueOf(58));
                sb.append(B58.charAt(qr[1].intValue()));
                v = qr[0];
            }
            for (byte b : data) {
                if (b == 0) sb.append('1'); else break;
            }
            return sb.reverse().toString();
        }
        String s = new String(data);
        java.math.BigInteger v = java.math.BigInteger.ZERO;
        for (char ch : s.toCharArray()) {
            int d = B58.indexOf(ch);
            if (d < 0) throw new IllegalArgumentException("base58");
            v = v.multiply(java.math.BigInteger.valueOf(58)).add(java.math.BigInteger.valueOf(d));
        }
        byte[] raw = v.toByteArray();
        int zeros = 0;
        while (zeros < s.length() && s.charAt(zeros) == '1') zeros++;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < zeros; i++) out.write(0);
        int start = raw.length > 1 && raw[0] == 0 ? 1 : 0;
        out.write(raw, start, raw.length - start);
        try {
            return new String(out.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private Extra4() {}
}
