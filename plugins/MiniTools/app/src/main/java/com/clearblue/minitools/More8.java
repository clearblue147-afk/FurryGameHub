package com.clearblue.minitools;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 文件导入与格式转换：编码、行尾、JSON / CSV / XML / Markdown、哈希、压缩、货币对。 */
final class More8 {

    private More8() {}

    private static Tool.In fIn(String zh, String tw, String en, String mime) {
        return Tool.In.pick(zh, tw, en, mime);
    }

    private static final String MIME_ANY = "*/*";
    private static final String MIME_TEXT = "text/*";

    static void addAll() {
        money();
        charset();
        eol();
        lines();
        json();
        table();
        markup();
        encode();
        hash();
        pack();
        info();
        matrix();
    }

    // ============ 货币两两换算 ============

    private static void money() {
        String[] M = Rates.MAJOR;
        for (final String a : M) {
            for (final String b : M) {
                if (a.equals(b)) continue;
                Tools.add(Tools.t("cur." + a + "." + b, "cur",
                        Rates.zhName(a) + " → " + Rates.zhName(b),
                        Rates.twName(a) + " → " + Rates.twName(b),
                        Rates.enName(a) + " to " + Rates.enName(b),
                        "输入" + Rates.zhName(a) + "金额，按最新汇率折成" + Rates.zhName(b) + "。",
                        "輸入" + Rates.twName(a) + "金額，依最新匯率折成" + Rates.twName(b) + "。",
                        "Enter an amount in " + Rates.enName(a) + " and convert it to " + Rates.enName(b) + ".",
                        new Tool.In[]{new Tool.In("金额", "金額", "Amount", "输入金额", "輸入金額", "Amount", false)},
                        (c, in) -> {
                            double v = Gen.n(in, 0);
                            double r = Rates.convert(c, v, a, b);
                            double unit = Rates.convert(c, 1, a, b);
                            return Gen.f(v, 4) + " " + a
                                    + "\n= " + Gen.f(r, 4) + " " + b
                                    + "\n\n1 " + a + " = " + Gen.f(unit, 6) + " " + b
                                    + "\n" + L.t(c, "参考汇率 · ", "參考匯率 · ", "Reference rate · ") + Rates.stamp(c);
                        }));
            }
        }
    }

    // ============ 文本编码互转 ============

    private static final String[] CS = {"UTF-8", "GBK", "UTF-16LE", "UTF-16BE", "ISO-8859-1", "Big5"};

    private static void charset() {
        for (final String src : CS) {
            for (final String dst : CS) {
                if (src.equals(dst)) continue;
                Tools.add(Tools.t("f.cs." + tag(src) + "." + tag(dst), "file",
                        src + " → " + dst, src + " → " + dst, src + " → " + dst,
                        "把文本文件从 " + src + " 转成 " + dst + " 编码，导出成新文件。",
                        "把文字檔案從 " + src + " 轉成 " + dst + " 編碼，匯出新檔案。",
                        "Convert a text file from " + src + " to " + dst + " and export a new file.",
                        new Tool.In[]{fIn("原文件", "原檔案", "Source file", MIME_ANY)},
                        (c, in) -> {
                            byte[] raw = Files.bytes(c, Tools.s(in, 0));
                            Charset s0 = Charset.forName(src);
                            Charset d0 = Charset.forName(dst);
                            String text;
                            try {
                                text = new String(raw, s0);
                            } catch (Exception e) {
                                text = Files.text(c, Tools.s(in, 0));
                            }
                            byte[] out = text.getBytes(d0);
                            return put(c, in, 0, "." + tag(dst).toLowerCase(Locale.US) + ".txt", out,
                                    L.t(c, "编码 " + src + " → " + dst, "編碼 " + src + " → " + dst,
                                            "Encoding " + src + " → " + dst)
                                            + "\n" + L.t(c, "字符数：", "字元數：", "Characters: ") + text.length()
                                            + "  ·  " + text.length() + " → " + out.length + " B");
                        }));
            }
        }
    }

    private static String tag(String cs) {
        return cs.replace("-", "").replace("_", "");
    }

    // ============ 行尾与 BOM ============

    private static void eol() {
        Tools.add(Tools.t("f.eol.crlf2lf", "file", "CRLF → LF", "CRLF → LF", "CRLF → LF",
                "把 Windows 换行转成 Unix 换行，导出新文件。",
                "把 Windows 換行轉成 Unix 換行，匯出新檔案。",
                "Turn Windows line endings into Unix ones.",
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_TEXT)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    byte[] out = new String(raw, Charset.forName("UTF-8")).replace("\r\n", "\n")
                            .getBytes(Charset.forName("UTF-8"));
                    return put(c, in, 0, ".lf.txt", out, L.t(c, "已统一为 LF 换行", "已統一為 LF 換行", "Normalised to LF"));
                }));
        Tools.add(Tools.t("f.eol.lf2crlf", "file", "LF → CRLF", "LF → CRLF", "LF → CRLF",
                "把 Unix 换行转成 Windows 换行，导出新文件。",
                "把 Unix 換行轉成 Windows 換行，匯出新檔案。",
                "Turn Unix line endings into Windows ones.",
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_TEXT)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    String t = new String(raw, Charset.forName("UTF-8")).replace("\r\n", "\n").replace("\n", "\r\n");
                    return put(c, in, 0, ".crlf.txt", t.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "已统一为 CRLF 换行", "已統一為 CRLF 換行", "Normalised to CRLF"));
                }));
        Tools.add(Tools.t("f.bom.add", "file", "加 UTF-8 BOM", "加 UTF-8 BOM", "Add UTF-8 BOM",
                "给文本文件开头补上 BOM，方便旧版 Excel 正确识别。",
                "在文字檔案開頭補上 BOM，方便舊版 Excel 正確辨識。",
                "Prepend a UTF-8 BOM so older Excel reads it correctly.",
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_TEXT)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    byte[] out = new byte[raw.length + 3];
                    out[0] = (byte) 0xEF; out[1] = (byte) 0xBB; out[2] = (byte) 0xBF;
                    System.arraycopy(raw, 0, out, 3, raw.length);
                    return put(c, in, 0, ".bom.txt", out, L.t(c, "已加 BOM", "已加 BOM", "BOM added"));
                }));
        Tools.add(Tools.t("f.bom.strip", "file", "去 UTF-8 BOM", "去 UTF-8 BOM", "Strip UTF-8 BOM",
                "去掉文件开头的 BOM，避免程序把它当正文。",
                "去掉檔案開頭的 BOM，避免程式把它當正文。",
                "Remove a leading BOM from the file.",
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_TEXT)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    int st = (raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB
                            && (raw[2] & 0xFF) == 0xBF) ? 3 : 0;
                    byte[] out = new byte[raw.length - st];
                    System.arraycopy(raw, st, out, 0, out.length);
                    return put(c, in, 0, ".nobom.txt", out,
                            st == 0 ? L.t(c, "本来就没有 BOM", "本來就沒有 BOM", "No BOM was present")
                                    : L.t(c, "已去掉 BOM", "已去掉 BOM", "BOM removed"));
                }));
    }

    // ============ 逐行处理 ============

    private static void lines() {
        addLine("f.line.trim", "逐行去空格", "逐行去空格", "Trim each line",
                "清掉每一行首尾的空白字符。", "清掉每一行首尾的空白字元。", "Strip spaces at both ends of every line.",
                ".trim.txt", input -> {
                    List<String> o = new ArrayList<>();
                    for (String x : input) o.add(x.trim());
                    return o;
                });
        addLine("f.line.noempty", "删空行", "刪空行", "Drop blank lines",
                "去掉所有空白行，段落之间不再留空。", "去掉所有空白行，段落之間不再留空。", "Remove every blank line.",
                ".noempty.txt", input -> {
                    List<String> o = new ArrayList<>();
                    for (String x : input) if (!x.trim().isEmpty()) o.add(x);
                    return o;
                });
        addLine("f.line.dedupe", "去重复行", "去重複行", "Remove duplicate lines",
                "相同内容只保留第一次出现的那一行。", "相同內容只保留第一次出現的那一行。", "Keep only the first of each duplicate line.",
                ".dedupe.txt", input -> new ArrayList<>(new LinkedHashSet<>(input)));
        addLine("f.line.sort", "按行排序", "依列排序", "Sort lines",
                "按字符编码顺序升序排列所有行。", "依字元編碼順序遞增排列所有列。", "Sort all lines ascending.",
                ".sorted.txt", input -> {
                    List<String> o = new ArrayList<>(input);
                    Collections.sort(o);
                    return o;
                });
        addLine("f.line.sortdesc", "按行倒序", "依列倒序", "Sort lines descending",
                "按字符编码顺序降序排列所有行。", "依字元編碼順序遞減排列所有列。", "Sort all lines descending.",
                ".sorted-desc.txt", input -> {
                    List<String> o = new ArrayList<>(input);
                    Collections.sort(o, Collections.reverseOrder());
                    return o;
                });
        addLine("f.line.reverse", "颠倒行序", "顛倒列序", "Reverse line order",
                "把最后一行放到最前，依次倒过来。", "把最後一列放到最前，依序倒過來。", "Put the last line first, and so on.",
                ".reversed.txt", input -> {
                    List<String> o = new ArrayList<>(input);
                    Collections.reverse(o);
                    return o;
                });
        addLine("f.line.number", "加行号", "加行號", "Number lines",
                "每行前面加上从 1 开始的行号。", "每列前面加上從 1 開始的行號。", "Prefix each line with a running number.",
                ".numbered.txt", input -> {
                    List<String> o = new ArrayList<>();
                    int i = 1;
                    for (String x : input) o.add((i++) + ". " + x);
                    return o;
                });
        addLine("f.line.merge", "合并成一行", "合併成一列", "Join into one line",
                "把所有行用空格拼成一段。", "把所有列用空格拼成一段。", "Join all lines with a space.",
                ".oneline.txt", input -> {
                    StringBuilder sb = new StringBuilder();
                    for (String x : input) {
                        if (sb.length() > 0) sb.append(' ');
                        sb.append(x.trim());
                    }
                    List<String> o = new ArrayList<>();
                    o.add(sb.toString());
                    return o;
                });
    }

    private interface LineOp {
        List<String> run(List<String> in);
    }

    private static void addLine(String id, String zh, String tw, String en,
                                String dzh, String dtw, String den,
                                final String suffix, final LineOp op) {
        Tools.add(Tools.t(id, "file", zh, tw, en, dzh, dtw, den,
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_TEXT)},
                (c, in) -> {
                    String text = Files.text(c, Tools.s(in, 0));
                    List<String> input = new ArrayList<>(java.util.Arrays.asList(
                            text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)));
                    List<String> out = op.run(input);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < out.size(); i++) {
                        if (i > 0) sb.append('\n');
                        sb.append(out.get(i));
                    }
                    String body = sb.toString();
                    return put(c, in, 0, suffix, body.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "行数 ", "列數 ", "Lines ") + input.size() + " → " + out.size());
                }));
    }

    // ============ JSON / CSV / XML / Markdown ============

    private static void json() {
        Tools.add(Tools.t("f.json.pretty", "file", "JSON 美化", "JSON 美化", "Beautify JSON",
                "把压缩的 JSON 展开成带缩进的样子，导出新文件。",
                "把壓縮的 JSON 展開成有縮排的樣子，匯出新檔案。",
                "Expand a minified JSON file into an indented one.",
                new Tool.In[]{fIn("JSON 文件", "JSON 檔案", "JSON file", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    String out = pretty(t);
                    return put(c, in, 0, ".pretty.json", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "已美化", "已美化", "Beautified") + " · " + out.length() + " B");
                }));
        Tools.add(Tools.t("f.json.min", "file", "JSON 压缩", "JSON 壓縮", "Minify JSON",
                "去掉 JSON 里所有多余空白，导出一行版。",
                "去掉 JSON 裡所有多餘空白，匯出一行版。",
                "Strip all insignificant whitespace from a JSON file.",
                new Tool.In[]{fIn("JSON 文件", "JSON 檔案", "JSON file", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    String out = minify(t);
                    return put(c, in, 0, ".min.json", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "已压缩：", "已壓縮：", "Minified: ") + t.length() + " → " + out.length() + " B");
                }));
    }

    private static void table() {
        Tools.add(Tools.t("f.csv.json", "file", "CSV → JSON", "CSV → JSON", "CSV → JSON",
                "按首行表头把 CSV 转成 JSON 数组，导出文件。",
                "依首列表頭把 CSV 轉成 JSON 陣列，匯出檔案。",
                "Turn a CSV file into a JSON array keyed by the header row.",
                new Tool.In[]{fIn("CSV 文件", "CSV 檔案", "CSV file", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    List<String[]> rows = csv(t, ',');
                    String out = toJson(rows);
                    return put(c, in, 0, ".json", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "记录数 ", "記錄數 ", "Records ") + Math.max(0, rows.size() - 1));
                }));
        Tools.add(Tools.t("f.csv.tsv", "file", "CSV → TSV", "CSV → TSV", "CSV → TSV",
                "把逗号分隔改成制表符分隔，方便贴进表格软件。",
                "把逗號分隔改成定位字元分隔，方便貼進試算表。",
                "Switch comma separators to tabs for spreadsheets.",
                new Tool.In[]{fIn("CSV 文件", "CSV 檔案", "CSV file", MIME_ANY)},
                (c, in) -> {
                    List<String[]> rows = csv(Files.text(c, Tools.s(in, 0)), ',');
                    String out = joinRows(rows, '\t');
                    return put(c, in, 0, ".tsv", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "已转成 TSV", "已轉成 TSV", "Converted to TSV"));
                }));
        Tools.add(Tools.t("f.csv.md", "file", "CSV → Markdown 表", "CSV → Markdown 表", "CSV → Markdown table",
                "生成可直接贴进 Markdown 的表格。", "產生可直接貼進 Markdown 的表格。",
                "Build a Markdown table from the CSV file.",
                new Tool.In[]{fIn("CSV 文件", "CSV 檔案", "CSV file", MIME_ANY)},
                (c, in) -> {
                    List<String[]> rows = csv(Files.text(c, Tools.s(in, 0)), ',');
                    String out = mdTable(rows);
                    return put(c, in, 0, ".md", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "表格行数 ", "表格列數 ", "Table rows ") + rows.size());
                }));
        Tools.add(Tools.t("f.csv.cols", "file", "CSV 列数检查", "CSV 欄數檢查", "Check CSV columns",
                "看看有没有哪一行的字段数跟表头对不上。", "看看有沒有哪一列的欄位數跟表頭對不上。",
                "Report rows whose field count differs from the header.",
                new Tool.In[]{fIn("CSV 文件", "CSV 檔案", "CSV file", MIME_ANY)},
                (c, in) -> {
                    List<String[]> rows = csv(Files.text(c, Tools.s(in, 0)), ',');
                    if (rows.isEmpty()) return L.t(c, "文件是空的", "檔案是空的", "The file is empty");
                    int n = rows.get(0).length;
                    StringBuilder sb = new StringBuilder();
                    sb.append(L.t(c, "表头字段数：", "表頭欄位數：", "Header fields: ")).append(n);
                    int bad = 0;
                    for (int i = 1; i < rows.size(); i++) {
                        if (rows.get(i).length != n) {
                            bad++;
                            if (bad <= 20) sb.append("\n#").append(i).append(": ").append(rows.get(i).length);
                        }
                    }
                    sb.append("\n").append(L.t(c, "异常行数：", "異常列數：", "Odd rows: ")).append(bad);
                    return sb.toString();
                }));
    }

    private static void markup() {
        Tools.add(Tools.t("f.xml.min", "file", "XML 压缩", "XML 壓縮", "Minify XML",
                "去掉标签之间多余的空行与缩进。", "去掉標籤之間多餘的空行與縮排。", "Remove redundant whitespace between tags.",
                new Tool.In[]{fIn("XML 文件", "XML 檔案", "XML file", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    String out = t.replaceAll(">\\s+<", "><").trim();
                    return put(c, in, 0, ".min.xml", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "已压缩：", "已壓縮：", "Minified: ") + t.length() + " → " + out.length() + " B");
                }));
        Tools.add(Tools.t("f.md.html", "file", "Markdown → HTML", "Markdown → HTML", "Markdown → HTML",
                "把标题、列表、代码块、粗体、链接转成 HTML 片段。",
                "把標題、清單、程式碼區塊、粗體、連結轉成 HTML 片段。",
                "Render headings, lists, code, bold and links as HTML.",
                new Tool.In[]{fIn("Markdown 文件", "Markdown 檔案", "Markdown file", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    String out = md2html(t);
                    return put(c, in, 0, ".html", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "已生成 HTML 片段", "已產生 HTML 片段", "HTML fragment generated"));
                }));
        Tools.add(Tools.t("f.html.text", "file", "HTML → 纯文本", "HTML → 純文字", "HTML → plain text",
                "去掉所有标签，保留可读正文。", "去掉所有標籤，保留可讀正文。", "Strip every tag and keep readable text.",
                new Tool.In[]{fIn("HTML 文件", "HTML 檔案", "HTML file", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    String out = htmlText(t);
                    return put(c, in, 0, ".txt", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "正文字符数：", "正文字元數：", "Characters: ") + out.length());
                }));
    }

    // ============ 编码 / 哈希 / 压缩 ============

    private static void encode() {
        Tools.add(Tools.t("f.enc.base64", "file", "文件 → Base64", "檔案 → Base64", "File → Base64",
                "把任意文件读成 Base64 文本，导出 txt。", "把任意檔案讀成 Base64 文字，匯出 txt。",
                "Encode any file as Base64 text.",
                new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    String out = android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP);
                    return put(c, in, 0, ".base64.txt", out.getBytes(Charset.forName("US-ASCII")),
                            L.t(c, "Base64 长度：", "Base64 長度：", "Base64 length: ") + out.length());
                }));
        Tools.add(Tools.t("f.enc.hex", "file", "文件 → 十六进制", "檔案 → 十六進位", "File → hex dump",
                "输出带偏移量的十六进制转储，方便看二进制结构。",
                "輸出帶位移量的十六進位傾印，方便看二進位結構。",
                "Dump the file as offset + hex + ASCII.",
                new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    String out = hexDump(raw, 256 * 1024);
                    return put(c, in, 0, ".hex.txt", out.getBytes(Charset.forName("UTF-8")),
                            L.t(c, "字节数：", "位元組數：", "Bytes: ") + raw.length
                                    + (raw.length > 256 * 1024 ? L.t(c, "（只转储前 256 KB）", "（只傾印前 256 KB）", " (first 256 KB)") : ""));
                }));
        Tools.add(Tools.t("f.dec.base64", "file", "Base64 文本 → 文件", "Base64 文字 → 檔案", "Base64 → file",
                "把纯 Base64 文本还原成原始二进制文件。", "把純 Base64 文字還原成原始二進位檔案。",
                "Decode Base64 text back into the original binary file.",
                new Tool.In[]{fIn("Base64 文本", "Base64 文字", "Base64 text", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0)).replaceAll("\\s", "");
                    byte[] out = android.util.Base64.decode(t, android.util.Base64.DEFAULT);
                    return put(c, in, 0, ".bin", out, L.t(c, "还原字节数：", "還原位元組數：", "Bytes: ") + out.length);
                }));
        Tools.add(Tools.t("f.dec.hex", "file", "十六进制 → 文件", "十六進位 → 檔案", "Hex → file",
                "把十六进制数字串还原成二进制文件。", "把十六進位數字串還原成二進位檔案。",
                "Decode a hex string into a binary file.",
                new Tool.In[]{fIn("十六进制文本", "十六進位文字", "Hex text", MIME_ANY)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0)).replaceAll("[^0-9a-fA-F]", "");
                    if (t.length() % 2 == 1) t = t.substring(0, t.length() - 1);
                    byte[] out = new byte[t.length() / 2];
                    for (int i = 0; i < out.length; i++) {
                        out[i] = (byte) Integer.parseInt(t.substring(i * 2, i * 2 + 2), 16);
                    }
                    return put(c, in, 0, ".bin", out, L.t(c, "还原字节数：", "還原位元組數：", "Bytes: ") + out.length);
                }));
    }

    private static void hash() {
        String[][] hs = {
                {"md5", "MD5"}, {"sha1", "SHA-1"}, {"sha256", "SHA-256"},
                {"sha512", "SHA-512"}, {"crc32", "CRC32"},
        };
        for (final String[] h : hs) {
            Tools.add(Tools.t("f.hash." + h[0], "file", "文件 " + h[1], "檔案 " + h[1], "File " + h[1],
                    "计算整个文件的 " + h[1] + " 校验值。", "計算整個檔案的 " + h[1] + " 檢查值。",
                    "Compute the " + h[1] + " checksum of the whole file.",
                    new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                    (c, in) -> {
                        byte[] raw = Files.bytes(c, Tools.s(in, 0));
                        String v;
                        if ("crc32".equals(h[0])) {
                            CRC32 crc = new CRC32();
                            crc.update(raw);
                            v = String.format(Locale.US, "%08x", crc.getValue());
                        } else {
                            java.security.MessageDigest md = java.security.MessageDigest.getInstance(h[1]);
                            v = hex(md.digest(raw));
                        }
                        return Files.name(c, Tools.s(in, 0)) + "\n" + h[1] + ": " + v
                                + "\n" + L.t(c, "大小：", "大小：", "Size: ") + raw.length + " B";
                    }));
        }
    }

    private static void pack() {
        Tools.add(Tools.t("f.zip.gzip", "file", "GZIP 压缩", "GZIP 壓縮", "GZIP compress",
                "生成 .gz 单文件压缩包。", "產生 .gz 單檔壓縮包。", "Produce a single-file .gz archive.",
                new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    GZIPOutputStream gz = new GZIPOutputStream(bo);
                    gz.write(raw);
                    gz.close();
                    return put(c, in, 0, ".gz", bo.toByteArray(),
                            L.t(c, "压缩：", "壓縮：", "Compressed: ") + raw.length + " → " + bo.size() + " B");
                }));
        Tools.add(Tools.t("f.zip.gunzip", "file", "GZIP 解压", "GZIP 解壓", "GZIP decompress",
                "把 .gz 还原成原始文件。", "把 .gz 還原成原始檔案。", "Restore the original file from .gz.",
                new Tool.In[]{fIn(".gz 文件", ".gz 檔案", ".gz file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    GZIPInputStream gz = new GZIPInputStream(new java.io.ByteArrayInputStream(raw));
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = gz.read(buf)) > 0) bo.write(buf, 0, n);
                    gz.close();
                    String nm = Files.name(c, Tools.s(in, 0));
                    if (nm.toLowerCase(Locale.US).endsWith(".gz")) nm = nm.substring(0, nm.length() - 3);
                    String path = Files.save(c, Files.safe(nm), bo.toByteArray());
                    return Files.out(path, L.t(c, "解压后：", "解壓後：", "Unpacked: ") + bo.size() + " B\n" + nm);
                }));
        Tools.add(Tools.t("f.zip.zip", "file", "打包成 ZIP", "打包成 ZIP", "Pack as ZIP",
                "把选中的文件压进一个 zip，文件名沿用原名。",
                "把選取的檔案壓進一個 zip，檔名沿用原名。",
                "Wrap the chosen file into a zip keeping its name.",
                new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                (c, in) -> {
                    String nm = Files.name(c, Tools.s(in, 0));
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    ZipOutputStream zo = new ZipOutputStream(bo);
                    zo.putNextEntry(new ZipEntry(nm));
                    zo.write(raw);
                    zo.closeEntry();
                    zo.close();
                    return put(c, in, 0, ".zip", bo.toByteArray(),
                            L.t(c, "压缩：", "壓縮：", "Compressed: ") + raw.length + " → " + bo.size() + " B");
                }));
    }

    private static void info() {
        Tools.add(Tools.t("f.info.size", "file", "文件大小", "檔案大小", "File size",
                "看字节数、KB、MB 三种写法。", "看位元組數、KB、MB 三種寫法。", "Show the size in bytes, KB and MB.",
                new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    return Files.name(c, Tools.s(in, 0)) + "\n" + raw.length + " B\n"
                            + String.format(Locale.US, "%.2f KB", raw.length / 1024.0) + "\n"
                            + String.format(Locale.US, "%.3f MB", raw.length / 1048576.0);
                }));
        Tools.add(Tools.t("f.info.ext", "file", "文件类型识别", "檔案類型辨識", "Detect file type",
                "按扩展名和文件头猜类型。", "依副檔名和檔頭猜類型。", "Guess the type from extension and magic bytes.",
                new Tool.In[]{fIn("任意文件", "任意檔案", "Any file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    String nm = Files.name(c, Tools.s(in, 0));
                    return nm + "\n" + L.t(c, "扩展名：", "副檔名：", "Extension: ") + Files.ext(nm)
                            + "\n" + L.t(c, "推测：", "推測：", "Guess: ") + magic(raw)
                            + "\n" + L.t(c, "文件头：", "檔頭：", "Magic: ") + hex(Arrays2(raw, 8));
                }));
        Tools.add(Tools.t("f.info.text", "file", "文本统计", "文字統計", "Text statistics",
                "统计行数、字符数、词数、最长行。", "統計列數、字元數、詞數、最長列。",
                "Count lines, characters, words and the longest line.",
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_TEXT)},
                (c, in) -> {
                    String t = Files.text(c, Tools.s(in, 0));
                    String[] arr = t.replace("\r\n", "\n").split("\n", -1);
                    int longest = 0;
                    for (String x : arr) longest = Math.max(longest, x.length());
                    String trim = t.trim();
                    int words = trim.isEmpty() ? 0 : trim.split("\\s+").length;
                    return L.t(c, "行数：", "列數：", "Lines: ") + arr.length
                            + "\n" + L.t(c, "字符数：", "字元數：", "Characters: ") + t.length()
                            + "\n" + L.t(c, "词数：", "詞數：", "Words: ") + words
                            + "\n" + L.t(c, "最长行：", "最長列：", "Longest line: ") + longest;
                }));
        Tools.add(Tools.t("f.info.charset", "file", "编码探测", "編碼偵測", "Detect encoding",
                "按 BOM 和字节规律猜文本编码。", "依 BOM 和位元組規律猜文字編碼。", "Guess the text encoding from BOM and bytes.",
                new Tool.In[]{fIn("文本文件", "文字檔案", "Text file", MIME_ANY)},
                (c, in) -> {
                    byte[] raw = Files.bytes(c, Tools.s(in, 0));
                    return L.t(c, "推测编码：", "推測編碼：", "Likely encoding: ") + guessCharset(raw)
                            + "\n" + L.t(c, "字节数：", "位元組數：", "Bytes: ") + raw.length;
                }));
    }

    // ============ 表格格式矩阵 ============

    private static final String[] SRC = {"CSV", "TSV", "MD"};
    private static final String[] DST = {"CSV", "TSV", "JSON", "JSON对象", "MD", "HTML", "SQL"};

    private static void matrix() {
        for (final String s : SRC) {
            for (final String d : DST) {
                if (s.equals(d)) continue;
                String mime = "*/*";
                Tools.add(Tools.t("f.mx." + s + "." + d, "file",
                        s + " → " + d, s + " → " + d, s + " → " + d,
                        "把 " + s + " 文件转换成 " + d + " 格式，导出新文件。",
                        "把 " + s + " 檔案轉換成 " + d + " 格式，匯出新檔案。",
                        "Convert a " + s + " file into " + d + " and export it.",
                        new Tool.In[]{fIn(s + " 文件", s + " 檔案", s + " file", mime)},
                        (c, in) -> {
                            String text = Files.text(c, Tools.s(in, 0));
                            List<String[]> rows;
                            if ("CSV".equals(s)) rows = csv(text, ',');
                            else if ("TSV".equals(s)) rows = csv(text, '\t');
                            else rows = mdRows(text);
                            String out;
                            String suffix;
                            if ("CSV".equals(d)) { out = joinRows(rows, ','); suffix = ".csv"; }
                            else if ("TSV".equals(d)) { out = joinRows(rows, '\t'); suffix = ".tsv"; }
                            else if ("JSON".equals(d)) { out = toJson(rows); suffix = ".json"; }
                            else if ("JSON对象".equals(d)) { out = toJsonObjects(rows); suffix = ".json"; }
                            else if ("MD".equals(d)) { out = mdTable(rows); suffix = ".md"; }
                            else if ("HTML".equals(d)) { out = htmlTable(rows); suffix = ".html"; }
                            else { out = sqlInserts(rows); suffix = ".sql"; }
                            return put(c, in, 0, suffix, out.getBytes(Charset.forName("UTF-8")),
                                    L.t(c, "表格行数 ", "表格列數 ", "Rows ") + rows.size()
                                            + " · " + out.length() + " B");
                        }));
            }
        }
    }

    // ============ 通用辅助 ============

    private static String put(Context c, String[] in, int idx, String suffix,
                              byte[] data, String note) throws Exception {
        String nm = Files.name(c, Tools.s(in, idx));
        String out = Files.base(nm) + suffix;
        String path = Files.save(c, out, data);
        return Files.out(path, nm + " → " + out + "\n" + note);
    }

    private static byte[] Arrays2(byte[] a, int n) {
        byte[] o = new byte[Math.min(n, a.length)];
        System.arraycopy(a, 0, o, 0, o.length);
        return o;
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(Locale.US, "%02x", x & 0xFF));
        return sb.toString();
    }

    private static String hexDump(byte[] b, int limit) {
        StringBuilder sb = new StringBuilder();
        int n = Math.min(b.length, limit);
        for (int i = 0; i < n; i += 16) {
            sb.append(String.format(Locale.US, "%08x  ", i));
            StringBuilder asc = new StringBuilder();
            for (int j = 0; j < 16; j++) {
                if (i + j < n) {
                    sb.append(String.format(Locale.US, "%02x ", b[i + j] & 0xFF));
                    int ch = b[i + j] & 0xFF;
                    asc.append(ch >= 32 && ch < 127 ? (char) ch : '.');
                } else {
                    sb.append("   ");
                }
                if (j == 7) sb.append(' ');
            }
            sb.append(" |").append(asc).append("|\n");
        }
        return sb.toString();
    }

    private static String magic(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "JPEG";
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "PNG";
        if (b.length >= 4 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F') return "RIFF / WEBP";
        if (b.length >= 4 && b[0] == 'P' && b[1] == 'K') return "ZIP / Office / APK";
        if (b.length >= 2 && (b[0] & 0xFF) == 0x1F && (b[1] & 0xFF) == 0x8B) return "GZIP";
        if (b.length >= 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') return "PDF";
        if (b.length >= 4 && (b[0] & 0xFF) == 0x7F && b[1] == 'E' && b[2] == 'L' && b[3] == 'F') return "ELF";
        if (b.length >= 2 && b[0] == 'M' && b[1] == 'Z') return "Windows EXE";
        return "未知 / 文本";
    }

    private static String guessCharset(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB) return "UTF-8 (BOM)";
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) return "UTF-16LE (BOM)";
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) return "UTF-16BE (BOM)";
        for (byte x : b) {
            if ((x & 0x80) != 0) return "UTF-8 或 GBK（无 BOM）";
        }
        return "ASCII / UTF-8";
    }

    /** 简易 CSV 解析：支持双引号包裹与 "" 转义。 */
    private static List<String[]> csv(String text, char sep) {
        List<String[]> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (q) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { cell.append('"'); i++; }
                    else q = false;
                } else cell.append(ch);
            } else if (ch == '"') {
                q = true;
            } else if (ch == sep) {
                cur.add(cell.toString());
                cell.setLength(0);
            } else if (ch == '\n') {
                cur.add(cell.toString());
                cell.setLength(0);
                rows.add(cur.toArray(new String[0]));
                cur.clear();
            } else if (ch != '\r') {
                cell.append(ch);
            }
        }
        if (cell.length() > 0 || !cur.isEmpty()) {
            cur.add(cell.toString());
            rows.add(cur.toArray(new String[0]));
        }
        return rows;
    }

    private static String joinRows(List<String[]> rows, char sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            for (int j = 0; j < r.length; j++) {
                if (j > 0) sb.append(sep);
                String v = r[j] == null ? "" : r[j];
                if (v.indexOf(sep) >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0) {
                    sb.append('"').append(v.replace("\"", "\"\"")).append('"');
                } else sb.append(v);
            }
            if (i < rows.size() - 1) sb.append('\n');
        }
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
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
    }

    private static String toJson(List<String[]> rows) {
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            sb.append("  [");
            for (int j = 0; j < r.length; j++) {
                if (j > 0) sb.append(", ");
                sb.append('"').append(esc(r[j])).append('"');
            }
            sb.append(']');
            if (i < rows.size() - 1) sb.append(',');
            sb.append('\n');
        }
        return sb.append(']').toString();
    }

    private static String toJsonObjects(List<String[]> rows) {
        if (rows.isEmpty()) return "[]";
        String[] head = rows.get(0);
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            sb.append("  {");
            for (int j = 0; j < head.length; j++) {
                if (j > 0) sb.append(", ");
                sb.append('"').append(esc(head[j])).append("\": \"")
                        .append(esc(j < r.length ? r[j] : "")).append('"');
            }
            sb.append('}');
            if (i < rows.size() - 1) sb.append(',');
            sb.append('\n');
        }
        return sb.append(']').toString();
    }

    private static String mdTable(List<String[]> rows) {
        if (rows.isEmpty()) return "";
        int cols = 0;
        for (String[] r : rows) cols = Math.max(cols, r.length);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            sb.append('|');
            for (int j = 0; j < cols; j++) {
                sb.append(' ').append(j < r.length ? r[j].replace("|", "\\|") : "").append(" |");
            }
            sb.append('\n');
            if (i == 0) {
                sb.append('|');
                for (int j = 0; j < cols; j++) sb.append(" --- |");
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static String htmlTable(List<String[]> rows) {
        StringBuilder sb = new StringBuilder("<table>\n");
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            String tag = i == 0 ? "th" : "td";
            sb.append("  <tr>");
            for (String v : r) sb.append('<').append(tag).append('>').append(htmlEsc(v == null ? "" : v))
                    .append("</").append(tag).append('>');
            sb.append("</tr>\n");
        }
        return sb.append("</table>").toString();
    }

    private static String sqlInserts(List<String[]> rows) {
        if (rows.isEmpty()) return "";
        String[] head = rows.get(0);
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            sb.append("INSERT INTO t (");
            for (int j = 0; j < head.length; j++) {
                if (j > 0) sb.append(", ");
                sb.append(head[j].replaceAll("[^A-Za-z0-9_]", ""));
            }
            sb.append(") VALUES (");
            for (int j = 0; j < head.length; j++) {
                if (j > 0) sb.append(", ");
                String v = j < r.length ? r[j] : "";
                sb.append('\'').append(v.replace("'", "''")).append('\'');
            }
            sb.append(");\n");
        }
        return sb.toString();
    }

    private static String htmlEsc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static List<String[]> mdRows(String text) {
        List<String[]> rows = new ArrayList<>();
        for (String line : text.split("\n", -1)) {
            String t = line.trim();
            if (!t.startsWith("|")) continue;
            if (t.matches("\\|\\s*[-: ]+\\|.*")) continue;
            if (t.endsWith("|")) t = t.substring(0, t.length() - 1);
            t = t.substring(1);
            String[] cells = t.split("\\|", -1);
            for (int i = 0; i < cells.length; i++) cells[i] = cells[i].trim().replace("\\|", "|");
            rows.add(cells);
        }
        return rows;
    }

    private static String pretty(String json) {
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        boolean inStr = false;
        for (int i = 0; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (inStr) {
                sb.append(ch);
                if (ch == '\\' && i + 1 < json.length()) { sb.append(json.charAt(++i)); }
                else if (ch == '"') inStr = false;
                continue;
            }
            switch (ch) {
                case '"': inStr = true; sb.append(ch); break;
                case '{': case '[':
                    sb.append(ch).append('\n');
                    depth++;
                    indent(sb, depth);
                    break;
                case '}': case ']':
                    sb.append('\n');
                    depth = Math.max(0, depth - 1);
                    indent(sb, depth);
                    sb.append(ch);
                    break;
                case ',': sb.append(ch).append('\n'); indent(sb, depth); break;
                case ':': sb.append(": "); break;
                case ' ': case '\t': case '\n': case '\r': break;
                default: sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static void indent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) sb.append("  ");
    }

    private static String minify(String json) {
        StringBuilder sb = new StringBuilder();
        boolean inStr = false;
        for (int i = 0; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (inStr) {
                sb.append(ch);
                if (ch == '\\' && i + 1 < json.length()) sb.append(json.charAt(++i));
                else if (ch == '"') inStr = false;
            } else if (ch == '"') {
                inStr = true;
                sb.append(ch);
            } else if (ch != ' ' && ch != '\n' && ch != '\r' && ch != '\t') {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static String md2html(String md) {
        StringBuilder sb = new StringBuilder();
        boolean inList = false;
        boolean inCode = false;
        StringBuilder code = new StringBuilder();
        for (String line : md.replace("\r\n", "\n").split("\n", -1)) {
            String t = line.trim();
            if (t.startsWith("```")) {
                if (inCode) {
                    sb.append("<pre><code>").append(htmlEsc(code.toString())).append("</code></pre>\n");
                    code.setLength(0);
                    inCode = false;
                } else inCode = true;
                continue;
            }
            if (inCode) { code.append(line).append('\n'); continue; }
            if (t.isEmpty()) {
                if (inList) { sb.append("</ul>\n"); inList = false; }
                continue;
            }
            int h = 0;
            while (h < t.length() && t.charAt(h) == '#') h++;
            if (h > 0 && h <= 6 && h < t.length() && t.charAt(h) == ' ') {
                if (inList) { sb.append("</ul>\n"); inList = false; }
                sb.append("<h").append(h).append('>').append(inline(t.substring(h + 1)))
                        .append("</h").append(h).append(">\n");
                continue;
            }
            if (t.startsWith("- ") || t.startsWith("* ")) {
                if (!inList) { sb.append("<ul>\n"); inList = true; }
                sb.append("  <li>").append(inline(t.substring(2))).append("</li>\n");
                continue;
            }
            if (inList) { sb.append("</ul>\n"); inList = false; }
            sb.append("<p>").append(inline(t)).append("</p>\n");
        }
        if (inList) sb.append("</ul>\n");
        if (inCode) sb.append("<pre><code>").append(htmlEsc(code.toString())).append("</code></pre>\n");
        return sb.toString();
    }

    private static String inline(String s) {
        String r = htmlEsc(s);
        r = r.replaceAll("\\*\\*(.+?)\\*\\*", "<strong>$1</strong>");
        r = r.replaceAll("\\*(.+?)\\*", "<em>$1</em>");
        r = r.replaceAll("`(.+?)`", "<code>$1</code>");
        r = r.replaceAll("\\[([^\\]]+)\\]\\(([^)]+)\\)", "<a href=\"$2\">$1</a>");
        return r;
    }

    private static String htmlText(String html) {
        String s = html.replaceAll("(?is)<script.*?</script>", "")
                .replaceAll("(?is)<style.*?</style>", "")
                .replaceAll("(?is)<br\\s*/?>", "\n")
                .replaceAll("(?is)</(p|div|li|tr|h[1-6])>", "\n")
                .replaceAll("(?s)<[^>]+>", "");
        s = htmlEscDecode(s);
        s = s.replaceAll("[ \t]+", " ").replaceAll("\n{3,}", "\n\n");
        return s.trim();
    }

    private static String htmlEscDecode(String s) {
        return s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&");
    }
}
