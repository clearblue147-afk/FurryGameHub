package com.clearblue.novelreader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 编码解码、章节切分、自然排序、Gutenberg 头尾清理。 */
public final class Txt {
    private Txt() { }

    public static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        return out.toByteArray();
    }

    public static String decode(byte[] b) {
        if (b == null) return "";
        if (b.length >= 3 && b[0] == (byte) 0xEF && b[1] == (byte) 0xBB && b[2] == (byte) 0xBF)
            return new String(b, 3, b.length - 3, StandardCharsets.UTF_8);
        if (b.length >= 2 && b[0] == (byte) 0xFE && b[1] == (byte) 0xFF)
            return new String(b, 2, b.length - 2, StandardCharsets.UTF_16BE);
        if (b.length >= 2 && b[0] == (byte) 0xFF && b[1] == (byte) 0xFE)
            return new String(b, 2, b.length - 2, StandardCharsets.UTF_16LE);
        String s = new String(b, StandardCharsets.UTF_8);
        if (looksMojibake(s)) {
            for (String cs : new String[]{"GB18030", "GBK", "Big5", "ISO-8859-1"}) {
                try {
                    String t = new String(b, Charset.forName(cs));
                    if (!looksMojibake(t)) return t;
                } catch (Throwable ignored) { }
            }
        }
        return s;
    }

    private static boolean looksMojibake(String s) {
        int bad = 0, n = Math.min(s.length(), 4000);
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if ((c >= 0x80 && c <= 0x9F) || c == '\uFFFD') bad++;
        }
        return n > 0 && bad * 100 / n > 6;
    }

    public static String stripGutenberg(String s) {
        if (s == null) return "";
        String t = s;
        int start = t.indexOf("*** START OF");
        if (start < 0) start = t.indexOf("***START OF");
        if (start >= 0) {
            int nl = t.indexOf('\n', start);
            if (nl > 0) t = t.substring(nl + 1);
        }
        int end = t.indexOf("*** END OF");
        if (end < 0) end = t.indexOf("***END OF");
        if (end > 0) t = t.substring(0, end);
        return t.trim();
    }

    /**
     * 把下载或导入的正文整理成清楚的段落：
     * 1. 空行、章节标题单独成块；
     * 2. 中文按“一行一段”为准，只有上一行没写完（逗号、冒号、破折号、未完句）才并回同一段；
     * 3. 英文按空行分段，段内被硬换行的句子重新接回去；
     * 4. 超长整块在没有分段的数据里按句末切成可读段落，绝不从句子中间切断。
     */
    public static String normalizeParagraphs(String s, String lang) {
        if (s == null) return "";
        String t = s.replace("\r\n", "\n").replace('\r', '\n')
                .replace("\uFEFF", "").replace('\u00a0', ' ');
        boolean cjk = "zh".equals(lang) || isCjkText(t);
        String[] lines = t.split("\n", -1);
        StringBuilder out = new StringBuilder(t.length() + Math.max(16, t.length() / 8));
        StringBuilder para = new StringBuilder();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.length() == 0) {
                flushParagraph(out, para, cjk);
                continue;
            }
            if (isChapterHeadingLine(line)) {
                flushParagraph(out, para, cjk);
                appendBlock(out, line);
                continue;
            }
            if (para.length() == 0) {
                para.append(line);
            } else if (cjk && !continuesCjk(para, line)) {
                flushParagraph(out, para, cjk);
                para.append(line);
            } else {
                appendContinuation(para, line, cjk);
            }
        }
        flushParagraph(out, para, cjk);
        return out.toString().trim();
    }

    public static boolean isChapterHeadingLine(String line) {
        if (line == null) return false;
        String s = line.trim();
        return s.length() > 0 && CHAPTER.matcher(s).matches();
    }

    private static boolean isCjkText(String s) {
        int cjk = 0, latin = 0;
        int n = Math.min(s.length(), 6000);
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) cjk++;
            else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) latin++;
        }
        return cjk > 0 && cjk * 2 >= latin;
    }

    private static boolean continuesCjk(CharSequence prev, String next) {
        if (prev.length() == 0 || next.length() == 0) return false;
        int i = prev.length() - 1;
        while (i >= 0 && isClosingMark(prev.charAt(i))) i--;
        if (i < 0) return true;
        char last = prev.charAt(i);
        if ("，、：；,;:—…-（《「『“‘".indexOf(last) >= 0) return true;
        char first = next.charAt(0);
        if (isClosingMark(first) || "，。！？、；：,.;:!?".indexOf(first) >= 0) return true;
        return !isSentenceEnd(last);
    }

    private static boolean isSentenceEnd(char c) {
        return "。！？!?…".indexOf(c) >= 0;
    }

    private static boolean isClosingMark(char c) {
        return "”’」』）)】》〉".indexOf(c) >= 0;
    }

    private static void appendContinuation(StringBuilder para, String line, boolean cjk) {
        if (para.length() == 0) { para.append(line); return; }
        char prev = para.charAt(para.length() - 1);
        char first = line.charAt(0);
        if (cjk || isClosingMark(first) || "，。！？、；：,.;:!?".indexOf(first) >= 0
                || prev == '-' || prev == '—' || prev == '（' || prev == '(') {
            para.append(line);
        } else {
            para.append(' ').append(line);
        }
    }

    private static void flushParagraph(StringBuilder out, StringBuilder para, boolean cjk) {
        if (para.length() == 0) return;
        String p = para.toString().trim();
        para.setLength(0);
        if (p.length() == 0) return;
        for (String part : splitLongParagraph(p, cjk)) appendBlock(out, part);
    }

    private static List<String> splitLongParagraph(String p, boolean cjk) {
        List<String> out = new ArrayList<>();
        int hard = cjk ? 420 : 1200;
        if (p.length() <= hard) { out.add(p); return out; }
        int target = cjk ? 220 : 620;
        int start = 0;
        while (start < p.length()) {
            if (p.length() - start <= hard) {
                String tail = p.substring(start).trim();
                if (tail.length() > 0) out.add(tail);
                break;
            }
            int end = findSentenceEnd(p, start + target, Math.min(p.length(), start + hard));
            if (end <= start) end = findBreakPoint(p, start + target, Math.min(p.length(), start + hard));
            if (end <= start) end = Math.min(p.length(), start + hard);
            String part = p.substring(start, end).trim();
            if (part.length() > 0) out.add(part);
            start = end;
            while (start < p.length() && Character.isWhitespace(p.charAt(start))) start++;
        }
        return out;
    }

    private static int findSentenceEnd(String p, int from, int to) {
        for (int i = Math.max(0, from); i < to; i++) {
            if (isSentenceEnd(p.charAt(i))) {
                int end = i + 1;
                while (end < p.length() && isClosingMark(p.charAt(end))) end++;
                return end;
            }
        }
        return -1;
    }

    private static int findBreakPoint(String p, int from, int to) {
        for (int i = Math.max(0, from); i < to; i++) {
            char c = p.charAt(i);
            if (c == '，' || c == '、' || c == '；' || c == ',' || c == ';' || Character.isWhitespace(c)) return i + 1;
        }
        return -1;
    }

    private static void appendBlock(StringBuilder out, String block) {
        String b = block == null ? "" : block.trim();
        if (b.length() == 0) return;
        while (out.length() > 0 && out.charAt(out.length() - 1) == '\n') out.setLength(out.length() - 1);
        if (out.length() > 0) out.append("\n\n");
        out.append(b);
    }

    public static final class JSONChapter {
        public String title; public int start; public int end;
        JSONChapter(String t, int s, int e) { title = t; start = s; end = e; }
    }

    private static final Pattern CHAPTER = Pattern.compile(
            "(?im)^[\\t ]*(第[零一二三四五六七八九十百千万0-9]{1,12}[章回节卷部篇][^\\n]{0,60}|"
                    + "Chapter\\s+[IVXLCDM0-9]{1,12}[^\\n]{0,80}|CHAPTER\\s+[IVXLCDM0-9]{1,12}[^\\n]{0,80}|"
                    + "#{1,4}\\s+[^\\n]{1,80})\\s*$");

    public static List<JSONChapter> split(String s) {
        List<JSONChapter> out = new ArrayList<>();
        if (s == null || s.trim().length() == 0) return out;
        Matcher m = CHAPTER.matcher(s);
        List<int[]> marks = new ArrayList<>();
        List<String> names = new ArrayList<>();
        while (m.find()) {
            String name = m.group(1).trim();
            name = name.replaceAll("^#{1,4}\\s+", "").trim();
            if (name.length() > 90) name = name.substring(0, 90);
            marks.add(new int[]{m.start(), m.end()});
            names.add(name);
        }
        if (marks.size() < 2) {
            out.add(new JSONChapter("第 1 章", 0, s.length()));
            return out;
        }
        int contentStart = 0;
        int first = marks.get(0)[0];
        if (first > 200 && s.substring(0, first).trim().length() > 0) {
            out.add(new JSONChapter("序", 0, first));
        }
        for (int i = 0; i < marks.size(); i++) {
            int start = marks.get(i)[0];
            int end = i + 1 < marks.size() ? marks.get(i + 1)[0] : s.length();
            out.add(new JSONChapter(names.get(i), start, end));
        }
        return out;
    }

    /** 根据扩展名把 Markdown / HTML / 纯文本统一成可读纯文本。 */
    public static String toPlain(String entryName, String raw) {
        if (raw == null) return "";
        String n = entryName == null ? "" : entryName.toLowerCase(java.util.Locale.ROOT);
        String s = raw;
        if (n.endsWith(".html") || n.endsWith(".htm") || n.endsWith(".xhtml") || n.endsWith(".xml")) {
            s = HtmlText.extract(s);
        } else if (n.endsWith(".md") || n.endsWith(".markdown") || n.endsWith(".mdx")) {
            s = stripMarkdown(s, true);
        } else {
            s = s.replace("\r\n", "\n").replace('\r', '\n');
        }
        return s.trim();
    }

    /** 去掉 Markdown 的常见标记；keepHeadings=true 时保留 # 以便按标题分章。 */
    public static String stripMarkdown(String s, boolean keepHeadings) {
        if (s == null) return "";
        String t = s.replace("\r\n", "\n").replace('\r', '\n');
        // YAML front matter
        if (t.startsWith("---\n")) {
            int end = t.indexOf("\n---", 3);
            if (end > 0) t = t.substring(end + 4);
        }
        t = t.replaceAll("(?s)```[^\\n]*\\n.*?```", "");
        t = t.replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "");
        t = t.replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");
        t = t.replaceAll("(?m)^\\s*>\\s?", "");
        t = t.replaceAll("(?m)^\\s{0,3}([-*_]\\s*){3,}$", "");
        t = t.replaceAll("\\*\\*([^*]+)\\*\\*", "$1");
        t = t.replaceAll("(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)", "$1");
        t = t.replaceAll("`([^`]+)`", "$1");
        if (!keepHeadings) t = t.replaceAll("(?m)^\\s{0,3}#{1,6}\\s+", "");
        return t.trim();
    }

    /** 阅读时再清一遍行首的 #，避免把 Markdown 标题符号显示给读者。 */
    public static String displayText(String s) {
        if (s == null) return "";
        return s.replaceAll("(?m)^\\s{0,3}#{1,6}\\s+", "").replaceAll("(?m)^\\s{0,3}([-*_]\\s*){3,}$", "");
    }

    public static boolean looksBinary(byte[] b) {
        if (b == null || b.length == 0) return true;
        int n = Math.min(b.length, 12000), bad = 0;
        for (int i = 0; i < n; i++) {
            int v = b[i] & 0xff;
            if (v == 0) return true;
            if (v < 9 || (v > 13 && v < 32)) bad++;
        }
        return bad * 100 > n * 8;
    }

    public static String chapterTitleFromFile(String name) {
        String n = name.replace('\\', '/');
        int slash = n.lastIndexOf('/');
        if (slash >= 0) n = n.substring(slash + 1);
        String low = n.toLowerCase(java.util.Locale.ROOT);
        for (String ext : new String[]{".txt", ".md", ".markdown", ".mdx", ".html", ".htm", ".xhtml",
                ".text", ".log", ".rst", ".adoc", ".tex", ".json", ".xml"}) {
            if (low.endsWith(ext)) { n = n.substring(0, n.length() - ext.length()); break; }
        }
        n = n.replace('_', ' ').trim();
        return n.length() == 0 ? "章节" : n;
    }

    public static int naturalCompare(String a, String b) {
        return naturalKey(a).compareTo(naturalKey(b));
    }

    private static String naturalKey(String s) {
        StringBuilder out = new StringBuilder();
        String t = s == null ? "" : s.toLowerCase(java.util.Locale.ROOT);
        Matcher m = Pattern.compile("\\d+|\\D+").matcher(t);
        while (m.find()) {
            String p = m.group();
            if (p.matches("\\d+")) out.append(String.format(java.util.Locale.US, "%010d", Long.parseLong(p)));
            else out.append(p);
        }
        return out.toString();
    }
}
