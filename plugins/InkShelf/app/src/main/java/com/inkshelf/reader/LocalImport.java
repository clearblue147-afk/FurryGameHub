package com.inkshelf.reader;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 通过 SAF 把一个文件夹识别为本地图源。
 * 根目录直接放图片＝单章「全本」；子文件夹＝一章一章。
 */
public final class LocalImport {
    private LocalImport() {}

    public static Store.Manga scan(Context c, Uri tree) {
        Store.Manga m = new Store.Manga();
        m.id = "local-" + Integer.toHexString(tree.toString().hashCode());
        m.title = rootName(c, tree);
        m.source = "本地";
        m.category = Store.defaultCategory(c);
        m.path = tree.toString();
        m.favorite = true;
        m.updated = System.currentTimeMillis();

        String rootId = DocumentsContract.getTreeDocumentId(tree);
        List<String> rootPages = new ArrayList<>();
        int chapterNo = 0;
        String rootComicInfo = null;
        for (Doc d : children(c, tree, rootId)) {
            if (!d.dir && "ComicInfo.xml".equalsIgnoreCase(d.name)) { rootComicInfo = d.uri; continue; }
            if (d.dir) {
                List<String> pages = new ArrayList<>();
                walk(c, tree, d.id, pages, 0);
                sortPages(pages);
                if (!pages.isEmpty()) {
                    Store.Chapter ch = new Store.Chapter();
                    ch.id = m.id + "-c" + (++chapterNo);
                    ch.title = d.name;
                    ch.pages.addAll(pages); ch.pageCount = pages.size();
                    m.chapters.add(ch);
                }
            } else if (isImage(d.name, d.mime)) {
                rootPages.add(d.uri);
            }
        }
        if (rootComicInfo != null) applyComicInfo(c, rootComicInfo, m);
        sortPages(rootPages);
        if (!rootPages.isEmpty()) {
            Store.Chapter ch = new Store.Chapter();
            ch.id = m.id + "-c" + (++chapterNo);
            ch.title = m.chapters.isEmpty() ? "全本" : "散图";
            ch.pages.addAll(rootPages); ch.pageCount = rootPages.size();
            m.chapters.add(ch);
        }
        for (Store.Chapter ch : m.chapters) m.pages.addAll(ch.pages);
        m.total = m.pages.size();
        m.unread = m.pages.size();
        if (!m.pages.isEmpty()) m.cover = m.pages.get(0);
        if (m.chapters.isEmpty()) {
            Store.Chapter ch = new Store.Chapter();
            ch.id = m.id + "-c1"; ch.title = "全本";
            m.chapters.add(ch);
        }
        return m;
    }


    /** 读取 ComicInfo.xml 的标题/作者；解析失败不影响扫描。 */
    private static void applyComicInfo(Context c, String uri, Store.Manga m) {
        try (InputStream in = c.getContentResolver().openInputStream(Uri.parse(uri))) {
            if (in == null) return;
            XmlPullParser p = Xml.newPullParser();
            p.setInput(in, "UTF-8");
            String title = "", series = "", writer = "", volume = "";
            int year = 0;
            int event;
            while ((event = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (event != XmlPullParser.START_TAG) continue;
                String tag = p.getName();
                if ("Title".equalsIgnoreCase(tag) || "Series".equalsIgnoreCase(tag)
                        || "Writer".equalsIgnoreCase(tag) || "Volume".equalsIgnoreCase(tag)
                        || "Year".equalsIgnoreCase(tag)) {
                    String text = p.nextText().trim();
                    if ("Title".equalsIgnoreCase(tag)) title = text;
                    else if ("Series".equalsIgnoreCase(tag)) series = text;
                    else if ("Writer".equalsIgnoreCase(tag)) writer = text;
                    else if ("Volume".equalsIgnoreCase(tag)) volume = text;
                    else {
                        try { year = Integer.parseInt(text.replaceAll("[^0-9]", "")); } catch (Throwable ignored) {}
                    }
                }
            }
            if (title.length() == 0) title = series;
            if (title.length() > 0) m.title = title;
            if (writer.length() > 0) m.author = writer;
            if (volume.length() > 0) m.volume = volume;
            if (year > 0) m.year = year;
        } catch (Throwable ignored) {}
    }

    private static final class Doc {
        String id, name, uri, mime; boolean dir;
    }

    private static List<Doc> children(Context c, Uri tree, String parentId) {
        List<Doc> out = new ArrayList<>();
        Uri uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(uri, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
            while (cur != null && cur.moveToNext()) {
                Doc d = new Doc();
                d.id = cur.getString(0); d.name = cur.getString(1) == null ? "" : cur.getString(1);
                d.mime = cur.getString(2);
                d.dir = d.mime != null && d.mime.startsWith("vnd.android.document/directory");
                d.uri = DocumentsContract.buildDocumentUriUsingTree(tree, d.id).toString();
                out.add(d);
            }
        } catch (Throwable ignored) {
        } finally { if (cur != null) cur.close(); }
        Collections.sort(out, Comparator.comparing(o -> o.name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    private static String rootName(Context c, Uri tree) {
        try {
            String id = DocumentsContract.getTreeDocumentId(tree);
            Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, id);
            Cursor cur = c.getContentResolver().query(doc, new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
            if (cur != null && cur.moveToFirst()) { String n = cur.getString(0); cur.close(); return n == null ? "本地文件夹" : n; }
        } catch (Throwable ignored) {}
        return "本地文件夹";
    }

    private static void walk(Context c, Uri tree, String parentId, List<String> out, int depth) {
        if (depth > 8 || out.size() > 5000) return;
        for (Doc d : children(c, tree, parentId)) {
            if (d.dir) walk(c, tree, d.id, out, depth + 1);
            else if (isImage(d.name, d.mime)) out.add(d.uri);
        }
    }

    private static void sortPages(List<String> pages) {
        Collections.sort(pages, (a, b) -> naturalCompare(a, b));
    }

    /** 让 1.jpg / 2.jpg / 10.jpg 按数字而不是字典序排。 */
    private static int naturalCompare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i), cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int si = i, sj = j;
                while (i < a.length() && Character.isDigit(a.charAt(i))) i++;
                while (j < b.length() && Character.isDigit(b.charAt(j))) j++;
                String na = a.substring(si, i), nb = b.substring(sj, j);
                int cmp = new java.math.BigInteger(na).compareTo(new java.math.BigInteger(nb));
                if (cmp != 0) return cmp;
            } else {
                if (ca != cb) return ca < cb ? -1 : 1;
                i++; j++;
            }
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }

    private static boolean isImage(String name, String mime) {
        if (mime != null && mime.startsWith("image/")) return true;
        String n = name == null ? "" : name.toLowerCase();
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp")
                || n.endsWith(".gif") || n.endsWith(".avif") || n.endsWith(".heic");
    }
}
