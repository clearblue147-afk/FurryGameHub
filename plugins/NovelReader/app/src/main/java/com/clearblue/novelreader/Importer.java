package com.clearblue.novelreader;

import android.content.Context;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** ZIP 导入：一个 .txt = 一章；可选 cover 图片。标题从文件名读取。 */
public final class Importer {
    private Importer() { }

    /** 下载进度：unit=B 时按字节，unit=vol 时按分卷，unit=stage 表示下载完成后的整理阶段。 */
    public interface Progress { void onProgress(long done, long total, String unit, long bytes); }

    public static Book importZip(Context c, Uri uri) throws Exception {
        String display = Storage.displayName(c, uri);
        String base = display == null || display.length() == 0 ? "本地小说" : display;
        if (base.toLowerCase().endsWith(".zip")) base = base.substring(0, base.length() - 4);
        String id = newId();
        File dir = Storage.bookDir(c, id);
        File zip = new File(dir, "source.zip");
        Storage.copyTo(c, uri, zip);

        List<String> entries = new ArrayList<>();
        String coverName = null;
        try (ZipFile z = new ZipFile(zip)) {
            Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String n = e.getName().replace('\\', '/');
                String low = n.toLowerCase(java.util.Locale.ROOT);
                if (low.startsWith("__macosx/") || n.startsWith(".")) continue;
                if (isCover(low)) { if (coverName == null) coverName = n; continue; }
                if (e.getSize() == 0) continue;
                // 不按扩展名死板限制：先读一小段，二进制跳过，剩下都按文本处理。
                byte[] head;
                try (InputStream in = z.getInputStream(e)) { head = readHead(in, 16000); }
                if (head.length == 0 || Txt.looksBinary(head)) continue;
                entries.add(n);
            }
            if (entries.isEmpty()) throw new Exception("压缩包里没有可读的文本（支持 .txt/.md/.html 等，编码 UTF-8/GBK/Big5/UTF-16）");
            Collections.sort(entries, Txt::naturalCompare);
            if (coverName != null) {
                ZipEntry ce = z.getEntry(coverName);
                if (ce != null) {
                    String ext = coverName.substring(coverName.lastIndexOf('.'));
                    try (InputStream in = z.getInputStream(ce); OutputStream out = new FileOutputStream(new File(dir, "cover" + ext))) {
                        byte[] buf = new byte[8192]; int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                }
            }
        }

        StringBuilder all = new StringBuilder();
        JSONArray chapters = new JSONArray();
        List<int[]> charRanges = new ArrayList<>();
        List<String> names = new ArrayList<>();
        try (ZipFile z = new ZipFile(zip)) {
            for (String entry : entries) {
                String raw;
                try (InputStream in = z.getInputStream(z.getEntry(entry))) { raw = Txt.decode(Txt.readAll(in)); }
                String text = Txt.toPlain(entry, raw);
                if (text.trim().length() == 0) continue;
                text = Txt.normalizeParagraphs(text, guessLang(entry + " " + text.substring(0, Math.min(800, text.length()))));
                int baseOffset = all.length();
                List<Txt.JSONChapter> parts = Txt.split(text);
                if (parts.size() > 1) {
                    for (Txt.JSONChapter ch : parts) {
                        names.add(ch.title);
                        charRanges.add(new int[]{baseOffset + ch.start, baseOffset + ch.end});
                    }
                } else {
                    names.add(titleOf(entry, text));
                    charRanges.add(new int[]{baseOffset, baseOffset + text.length()});
                }
                all.append(text).append("\n\n");
            }
        }
        if (all.length() == 0) throw new Exception("压缩包里的文本为空");
        File txt = new File(dir, "source.txt");
        String finalText = all.toString();
        try (FileOutputStream out = new FileOutputStream(txt)) {
            out.write(finalText.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        for (int i = 0; i < charRanges.size(); i++) {
            JSONObject o = new JSONObject();
            o.put("t", names.get(i));
            o.put("s", byteOffset(finalText, charRanges.get(i)[0]));
            o.put("e", byteOffset(finalText, charRanges.get(i)[1]));
            chapters.put(o);
        }

        Book b = new Book();
        b.id = id; b.title = base; b.author = "本地导入";
        b.lang = guessLang(base + " " + finalText.substring(0, Math.min(800, finalText.length())));
        b.type = "text"; b.path = txt.getAbsolutePath(); b.source = "本地压缩包";
        b.chapters = chapters; b.created = System.currentTimeMillis();
        File cover = firstFile(dir, "cover");
        b.cover = cover == null ? "" : cover.getAbsolutePath();
        return b;
    }

    private static boolean isCover(String low) {
        return low.endsWith("/cover.png") || low.endsWith("/cover.jpg") || low.endsWith("/cover.jpeg")
                || low.endsWith("/cover.webp") || low.equals("cover.png") || low.equals("cover.jpg")
                || low.equals("cover.jpeg") || low.equals("cover.webp");
    }

    private static byte[] readHead(InputStream in, int max) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n; int total = 0;
        while ((n = in.read(buf)) > 0 && total < max) {
            int take = Math.min(n, max - total);
            out.write(buf, 0, take); total += take;
        }
        return out.toByteArray();
    }

    private static String guessLang(String sample) {
        int latin = 0, cjk = 0;
        for (int i = 0; i < sample.length(); i++) {
            char ch = sample.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')) latin++;
            else if (ch >= 0x4E00 && ch <= 0x9FFF) cjk++;
        }
        return cjk >= latin / 2 ? "zh" : "en";
    }

    private static String titleOf(String entry, String text) {
        String t = Txt.chapterTitleFromFile(entry);
        if (t.matches("(?i)^(chapter|chap|ch)?[ _-]?\\d+$") || t.matches("^\\d+$")) {
            int nl = text.indexOf('\n');
            String first = (nl > 0 ? text.substring(0, nl) : text).trim();
            if (first.length() > 0 && first.length() <= 60) return first;
        }
        return t;
    }

    public static void setCover(Context c, Book b, Uri uri) throws Exception {
        String name = Storage.displayName(c, uri);
        String ext = ".jpg";
        if (name != null && name.lastIndexOf('.') > 0) ext = name.substring(name.lastIndexOf('.'));
        File dir = Storage.bookDir(c, b.id);
        File dst = new File(dir, "cover-edit" + ext);
        Storage.copyTo(c, uri, dst);
        b.cover = dst.getAbsolutePath();
        Store.save(c, b);
    }

    public static Book downloadOnline(Context c, Catalog.Meta o) throws Exception {
        return downloadOnline(c, o, null);
    }

    public static Book downloadOnline(Context c, Catalog.Meta o, Progress p) throws Exception {
        String title = o.title;
        if (title == null || title.length() == 0) throw new Exception("在线条目缺少书名");
        String id = newId();
        File dir = Storage.bookDir(c, id);
        String text;
        Exception last = null;
        if (o.isDzg()) {
            // Dzg.download 会处理“书籍首页 + 分卷”的情况，不能只读首页简介。
            text = Dzg.download(o.bookId, p == null ? null
                    : (done, total, bytes) -> p.onProgress(done, total, "vol", bytes));
        } else if (o.isCn()) {
            if (o.shard == null || o.shard.length() == 0 || o.length <= 0)
                throw new Exception("该条目缺少正文定位信息");
            text = null;
            Exception cnErr = null;
            // 国内直连 huggingface.co 经常超时；主镜像失败后自动换 hf-mirror，两边分片内容一致。
            String[] bases = {o.cnUrl(), o.cnUrlMirror()};
            for (String u : bases) {
                try {
                    Net.Progress np = p == null ? null : (done, total) -> p.onProgress(done, total, "B", done);
                    byte[] line = Net.getRangeBytes(u, o.start, o.length, 64L * 1024 * 1024, np);
                    JSONObject row = new JSONObject(Txt.decode(line));
                    String got = row.optString("text", "");
                    if (got != null && got.trim().length() >= 200) { text = got; break; }
                } catch (Exception e) { cnErr = e; }
            }
            if (text == null) throw new Exception("正文取回失败" + (cnErr == null ? "" : "：" + cnErr.getMessage()));
        } else {
            byte[] data = null;
            for (String url : o.textUrls()) {
                try {
                    Net.Progress np = p == null ? null : (done, total) -> p.onProgress(done, total, "B", done);
                    data = Net.getBytes(url, 32L * 1024 * 1024, np);
                    if (data != null && data.length > 200) break;
                    data = null;
                } catch (Exception e) { last = e; }
            }
            if (data == null) throw new Exception("正文下载失败" + (last == null ? "" : "：" + last.getMessage()));
            text = Txt.stripGutenberg(Txt.decode(data));
        }
        if (text == null || text.trim().length() < 200) throw new Exception("正文为空或下载失败");
        if (p != null) p.onProgress(1, 1, "stage", 0);
        text = Txt.normalizeParagraphs(text, o.lang);
        File txt = new File(dir, "source.txt");
        try (FileOutputStream out = new FileOutputStream(txt)) { out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
        JSONArray chapters = new JSONArray();
        for (Txt.JSONChapter ch : Txt.split(text)) {
            JSONObject x = new JSONObject();
            x.put("t", ch.title);
            x.put("s", byteOffset(text, ch.start));
            x.put("e", byteOffset(text, ch.end));
            chapters.put(x);
        }
        Book b = new Book();
        b.id = id; b.title = title; b.author = o.author.length() == 0 ? "佚名" : o.author;
        b.lang = o.lang; b.cover = "";
        b.type = "text"; b.path = txt.getAbsolutePath();
        b.source = o.sourceName();
        b.onlineId = o.onlineId(); b.textUrl = o.textUrls().length > 0 ? o.textUrls()[0] : "";
        if (o.isCn()) b.textUrl = o.cnUrl();
        b.chapters = chapters; b.created = System.currentTimeMillis();
        // 不再下载任何封面：封面图会拖慢下载，也会让无图来源显示破图。
        b.cover = "";
        return b;
    }

    private static int byteOffset(String text, int charOffset) {
        if (charOffset <= 0) return 0;
        if (charOffset >= text.length()) return text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        return text.substring(0, charOffset).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    private static File firstFile(File dir, String prefix) {
        File[] fs = dir.listFiles();
        if (fs == null) return null;
        for (File f : fs) if (f.getName().startsWith(prefix)) return f;
        return null;
    }

    private static String newId() {
        return Long.toHexString(System.currentTimeMillis()) + Integer.toHexString((int) (Math.random() * 0x7fffffff));
    }
}
