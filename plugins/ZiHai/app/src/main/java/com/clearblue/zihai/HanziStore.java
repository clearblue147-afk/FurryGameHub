package com.clearblue.zihai;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HanziStore {
    public static final class Data {
        public final List<Entry> all = new ArrayList<>();
        public final Map<String, List<Entry>> authors = new HashMap<>();
        public final Map<String, String> bios = new HashMap<>();
        public final Map<String, String> authorDynasty = new HashMap<>();
        public int hanziCount, commonCount, extaCount, ethnicCount, dialectCount, traditionalCount;
        public int idiomCount, phraseCount, quoteCount, wordCount;
        public int literatureCount, poetryCount, bookCount;
    }

    private static Data cached;
    private static AssetManager assets;

    /** 详情页按字节偏移读取完整释义，避免 13 万条正文全部常驻 Java 堆。 */
    public static String definition(int offset, int length) {
        if (assets == null || offset < 0 || length <= 0) return null;
        try (AssetFileDescriptor afd = assets.openFd("characters.tsv")) {
            try (FileInputStream in = new FileInputStream(afd.getFileDescriptor())) {
                in.getChannel().position(afd.getStartOffset() + offset);
                byte[] b = new byte[length];
                int got = 0;
                while (got < length) {
                    int n = in.read(b, got, length - got);
                    if (n <= 0) break;
                    got += n;
                }
                return new String(b, 0, got, "UTF-8");
            }
        } catch (Throwable t) {
            return definitionByStream(offset, length);
        }
    }

    /** 某些 ROM 的 openFd 对存储型 assets 不可用时，退回顺序流跳过读取。 */
    private static String definitionByStream(int offset, int length) {
        try (InputStream in = assets.open("characters.tsv")) {
            long left = offset;
            while (left > 0) {
                long n = in.skip(left);
                if (n <= 0) {
                    if (in.read() < 0) return null;
                    left--;
                } else {
                    left -= n;
                }
            }
            byte[] b = new byte[length];
            int got = 0;
            while (got < length) {
                int n = in.read(b, got, length - got);
                if (n <= 0) break;
                got += n;
            }
            return new String(b, 0, got, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private static String preview(String s) {
        if (s == null) return "";
        return s.length() <= 80 ? s : s.substring(0, 80);
    }

    /** 只在后台读一次；列表按 ListView 可见项取用，避免一次性把十几万条塞进视图。 */
    public static synchronized Data load(Context c) {
        if (cached != null) return cached;
        Variants.init(c);
        Data d = new Data();
        AssetManager am = c.getAssets();
        assets = am;
        int[] defOffsets = new int[160000];
        int[] defLengths = new int[160000];
        int indexCount = 0;
        try (BufferedReader ir = new BufferedReader(new InputStreamReader(am.open("characters.index.tsv"), "UTF-8"))) {
            String il;
            while ((il = ir.readLine()) != null && indexCount < defOffsets.length) {
                int t = il.indexOf('\t');
                if (t > 0) {
                    defOffsets[indexCount] = Integer.parseInt(il.substring(0, t));
                    defLengths[indexCount] = Integer.parseInt(il.substring(t + 1));
                }
                indexCount++;
            }
        } catch (Throwable ignored) {
        }
        try (BufferedReader r = new BufferedReader(new InputStreamReader(am.open("characters.tsv"), "UTF-8"))) {
            String line;
            int row = 0;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                row++;
                if (f.length < 7) continue;
                String tags = f.length > 8 ? f[8] : "";
                int doff = row <= indexCount ? defOffsets[row - 1] : -1;
                int dlen = row <= indexCount ? defLengths[row - 1] : 0;
                Entry e = new Entry(f[0], f[1], preview(f[2]), f[3], f[4], f[5], f[6],
                        f.length > 7 ? f[7] : "", tags,
                        f.length > 9 ? f[9] : "", f.length > 10 ? f[10] : "", f.length > 11 ? f[11] : "",
                        doff, dlen);
                d.all.add(e);
                if (e.isHanzi()) {
                    d.hanziCount++;
                    if (tags.contains("繁体")) d.traditionalCount++;
                    if ("common".equals(e.kind)) d.commonCount++;
                    if ("exta".equals(e.kind)) d.extaCount++;
                } else if ("ethnic".equals(e.kind)) d.ethnicCount++;
                else if ("dialect".equals(e.kind)) d.dialectCount++;
                else if ("idiom".equals(e.kind)) d.idiomCount++;
                else if ("phrase".equals(e.kind)) d.phraseCount++;
                else if ("quote".equals(e.kind)) d.quoteCount++;
                if (e.isLiterature()) {
                    d.literatureCount++;
                    if (e.isPoetry()) d.poetryCount++; else d.bookCount++;
                    String a = e.author.length() == 0 ? "佚名" : e.author;
                    List<Entry> list = d.authors.get(a);
                    if (list == null) {
                        list = new ArrayList<>();
                        d.authors.put(a, list);
                    }
                    list.add(e);
                    if (!d.authorDynasty.containsKey(a)) {
                        String[] t = tags.split(",");
                        d.authorDynasty.put(a, t.length == 0 ? "" : t[t.length - 1]);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        d.wordCount = d.idiomCount + d.phraseCount;
        // 作者小传与朝代，单独一张小表，不随正文重复。
        try (BufferedReader r = new BufferedReader(new InputStreamReader(am.open("authors.tsv"), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                if (f.length < 2) continue;
                if (f[1].length() > 0) d.bios.put(f[0], f[1]);
                if (f.length > 2 && f[2].length() > 0 && !d.authorDynasty.containsKey(f[0])) {
                    d.authorDynasty.put(f[0], f[2]);
                }
            }
        } catch (Throwable ignored) {
        }
        cached = d;
        return d;
    }
}
