 package com.inkshelf.reader;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Mihon/Tachiyomi .tachibk 备份导入：gzip + protobuf 的书库元数据。
 * 只导入书名、作者、封面、分类、章节标题/已读状态；扩展图源内容仍需要对应的扩展 ABI。
 */
public final class TachibkImporter {
    private TachibkImporter() {}

    public static int importBackup(Context c, byte[] raw) throws Exception {
        byte[] data = raw;
        if (data.length >= 2 && (data[0] & 0xff) == 0x1f && (data[1] & 0xff) == 0x8b) {
            try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(raw))) {
                data = readAll(in);
            }
        }
        List<TManga> mangas = new ArrayList<>();
        Map<Long, String> categories = new HashMap<>();
        Map<Long, String> sources = new HashMap<>();
        Reader r = new Reader(data);
        while (r.pos < r.end) {
            long tag = r.varint();
            int field = (int) (tag >>> 3);
            int wire = (int) (tag & 7);
            if (field == 1 && wire == 2) {
                int len = r.length();
                int start = r.pos;
                mangas.add(parseManga(r, start, start + len));
                r.pos = start + len;
            } else if (field == 2 && wire == 2) {
                int len = r.length(); int start = r.pos;
                parseCategory(r, start, start + len, categories);
                r.pos = start + len;
            } else if (field == 101 && wire == 2) {
                int len = r.length(); int start = r.pos;
                parseSource(r, start, start + len, sources);
                r.pos = start + len;
            } else {
                r.skip(wire);
            }
        }
        if (mangas.isEmpty()) throw new Exception("备份里没有书库条目");

        List<String> allCats = new ArrayList<>(Store.categories(c));
        for (String name : categories.values()) if (!allCats.contains(name)) allCats.add(name);
        Store.setCategories(c, allCats);

        int imported = 0;
        for (TManga tm : mangas) {
            Store.Manga m = new Store.Manga();
            m.id = "tachi-" + tm.source + "-" + Integer.toHexString((tm.url + "|" + tm.title).hashCode());
            m.title = tm.title.length() == 0 ? "Mihon 备份 " + (imported + 1) : tm.title;
            m.author = tm.author;
            m.source = sources.containsKey(tm.source) && sources.get(tm.source).length() > 0
                    ? sources.get(tm.source) : "Mihon 扩展 " + tm.source;
            m.path = tm.url;
            m.cover = tm.cover;
            m.category = "Mihon 备份";
            List<String> catNames = new ArrayList<>();
            for (Long id : tm.categories) {
                String name = categories.get(id);
                if (name != null && name.length() > 0 && !catNames.contains(name)) catNames.add(name);
            }
            if (!catNames.isEmpty()) {
                StringBuilder b = new StringBuilder();
                for (String name : catNames) { if (b.length() > 0) b.append(" / "); b.append(name); }
                m.category = b.toString();
            }
            m.favorite = true;
            m.updated = tm.dateAdded > 0 ? tm.dateAdded : System.currentTimeMillis();
            m.total = 0;
            m.unread = 0;
            for (int i = 0; i < tm.chapters.size(); i++) {
                TChapter tc = tm.chapters.get(i);
                Store.Chapter ch = new Store.Chapter();
                ch.id = m.id + "-t" + (i + 1);
                ch.title = tc.name.length() == 0 ? ("章节 " + (i + 1)) : tc.name;
                ch.remoteId = "";
                ch.pageCount = 0;
                ch.read = tc.read;
                m.chapters.add(ch);
            }
            if (m.chapters.isEmpty()) {
                Store.Chapter ch = new Store.Chapter();
                ch.id = m.id + "-t1"; ch.title = "章节（备份中无目录）"; m.chapters.add(ch);
            }
            Store.save(c, m);
            imported++;
        }
        return imported;
    }

    private static TManga parseManga(Reader outer, int start, int end) throws Exception {
        TManga m = new TManga();
        Reader r = new Reader(outer.b, start, end);
        while (r.pos < r.end) {
            long tag = r.varint();
            int field = (int) (tag >>> 3);
            int wire = (int) (tag & 7);
            if (field == 1 && wire == 0) m.source = r.varint();
            else if (field == 2 && wire == 2) m.url = r.string();
            else if (field == 3 && wire == 2) m.title = r.string();
            else if (field == 5 && wire == 2) m.author = r.string();
            else if (field == 9 && wire == 2) m.cover = r.string();
            else if (field == 13 && wire == 0) m.dateAdded = r.varint();
            else if (field == 17 && wire == 0) m.categories.add(r.varint());
            else if (field == 16 && wire == 2) {
                int len = r.length(); int s = r.pos;
                m.chapters.add(parseChapter(r, s, s + len));
                r.pos = s + len;
            } else {
                r.skip(wire);
            }
        }
        return m;
    }

    private static TChapter parseChapter(Reader outer, int start, int end) throws Exception {
        TChapter ch = new TChapter();
        Reader r = new Reader(outer.b, start, end);
        while (r.pos < r.end) {
            long tag = r.varint();
            int field = (int) (tag >>> 3);
            int wire = (int) (tag & 7);
            if (field == 1 && wire == 2) ch.url = r.string();
            else if (field == 2 && wire == 2) ch.name = r.string();
            else if (field == 4 && wire == 0) ch.read = r.varint() != 0;
            else if (field == 6 && wire == 0) ch.lastPage = (int) Math.min(Integer.MAX_VALUE, r.varint());
            else r.skip(wire);
        }
        return ch;
    }

    private static void parseCategory(Reader outer, int start, int end, Map<Long, String> out) throws Exception {
        long id = 0; String name = "";
        Reader r = new Reader(outer.b, start, end);
        while (r.pos < r.end) {
            long tag = r.varint();
            int field = (int) (tag >>> 3);
            int wire = (int) (tag & 7);
            if (field == 1 && wire == 2) name = r.string();
            else if (field == 3 && wire == 0) id = r.varint();
            else r.skip(wire);
        }
        if (name.length() > 0) out.put(id, name);
    }

    private static void parseSource(Reader outer, int start, int end, Map<Long, String> out) throws Exception {
        long id = 0; String name = "";
        Reader r = new Reader(outer.b, start, end);
        while (r.pos < r.end) {
            long tag = r.varint();
            int field = (int) (tag >>> 3);
            int wire = (int) (tag & 7);
            if (field == 1 && wire == 2) name = r.string();
            else if (field == 2 && wire == 0) id = r.varint();
            else r.skip(wire);
        }
        if (id != 0) out.put(id, name);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static final class TManga {
        long source, dateAdded;
        String url = "", title = "", author = "", cover = "";
        List<Long> categories = new ArrayList<>();
        List<TChapter> chapters = new ArrayList<>();
    }

    private static final class TChapter {
        String url = "", name = "";
        boolean read;
        int lastPage;
    }

    /** 最小 protobuf wire reader：只读本导入器需要的字段。 */
    private static final class Reader {
        final byte[] b; int pos, end;
        Reader(byte[] b) { this(b, 0, b.length); }
        Reader(byte[] b, int start, int end) { this.b = b; this.pos = start; this.end = end; }

        long varint() throws Exception {
            long v = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                if (pos >= end) throw new Exception("备份数据截断");
                int x = b[pos++] & 0xff;
                v |= (long) (x & 0x7f) << shift;
                if ((x & 0x80) == 0) return v;
            }
            throw new Exception("非法 varint");
        }

        int length() throws Exception {
            long n = varint();
            if (n < 0 || n > Integer.MAX_VALUE || pos + n > end) throw new Exception("备份长度非法");
            return (int) n;
        }

        String string() throws Exception {
            int n = length();
            String s = new String(b, pos, n, "UTF-8");
            pos += n;
            return s;
        }

        void skip(int wire) throws Exception {
            if (wire == 0) varint();
            else if (wire == 1) { if (pos + 8 > end) throw new Exception("截断"); pos += 8; }
            else if (wire == 2) { int n = length(); pos += n; }
            else if (wire == 5) { if (pos + 4 > end) throw new Exception("截断"); pos += 4; }
            else throw new Exception("未知 protobuf wire " + wire);
        }
    }
}
