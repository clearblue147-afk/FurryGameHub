package com.inkshelf.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** ZIP+CRC 快照：manifest + inkshelf.json，恢复时校验 SHA-256 与 ZIP CRC。 */
public final class Backup {
    public static final int REQ_EXPORT = 3301;
    public static final int REQ_IMPORT = 3302;
    public static final int REQ_TREE = 3303;
    private static final String ENTRY_JSON = "inkshelf.json";
    private static final String ENTRY_MANIFEST = "manifest.json";
    private Backup() {}

    public static void dialog(final Activity a, final Palette p) {
        String[] items = autoLatest(a) == null
                ? new String[]{"导出 ZIP 快照", "恢复 ZIP / JSON / Tachibk 快照"}
                : new String[]{"导出 ZIP 快照", "恢复 ZIP / JSON / Tachibk 快照", "恢复最近自动备份"};
        new TrAlertDialogBuilder(a).setTitle("备份与恢复")
                .setItems(items, (d, w) -> {
                    if (w == 0) export(a);
                    else if (w == 1) importFile(a);
                    else restoreAuto(a);
                }).show();
    }

    /** 每天首次打开时在本机留一份自动备份，最多保留 7 份；设置了外部目录时同步写一份。 */
    public static void auto(Context c) {
        try {
            String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.CHINA).format(new java.util.Date());
            java.io.File[] files = autoFiles(c);
            boolean made = false;
            if (files != null) for (java.io.File f : files) if (f.getName().startsWith("auto-" + day)) { made = true; break; }
            if (!made) autoNow(c);
            writeExternalIfDue(c);
        } catch (Throwable ignored) {}
    }

    public static void autoNow(Context c) {
        try {
            java.io.File dir = new java.io.File(c.getFilesDir(), "backup");
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.CHINA).format(new java.util.Date());
            java.io.File f = new java.io.File(dir, "auto-" + stamp + ".json");
            JSONObject o = snapshot(c);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            out.write(o.toString(2).getBytes("UTF-8")); out.close();
            java.io.File[] files = dir.listFiles();
            if (files != null && files.length > 7) {
                java.util.Arrays.sort(files, (x, y) -> Long.compare(x.lastModified(), y.lastModified()));
                for (int i = 0; i < files.length - 7; i++) files[i].delete();
            }
            writeExternalIfDue(c);
        } catch (Throwable ignored) {}
    }

    public static void chooseExternal(Activity a) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        a.startActivityForResult(i, REQ_TREE);
    }

    public static void setExternalTree(Activity a, Uri tree) {
        try {
            a.getContentResolver().takePersistableUriPermission(tree,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Throwable ignored) {}
        Store.sp(a).edit().putString("backup_tree_uri", tree.toString()).remove("backup_external_day").apply();
        writeExternalForce(a);
    }

    public static void clearExternal(Context c) {
        Store.sp(c).edit().remove("backup_tree_uri").remove("backup_external_day").apply();
    }

    public static String externalSummary(Context c) {
        String tree = Store.sp(c).getString("backup_tree_uri", "");
        if (tree == null || tree.length() == 0) return "未设置 · 只存本机";
        String day = Store.sp(c).getString("backup_external_day", "");
        return "已设置外部目录" + (day.length() > 0 ? " · 最近 " + day : " · 等待首次写入");
    }

    private static void writeExternalIfDue(Context c) {
        String tree = Store.sp(c).getString("backup_tree_uri", "");
        if (tree == null || tree.length() == 0) return;
        String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.CHINA).format(new java.util.Date());
        if (day.equals(Store.sp(c).getString("backup_external_day", ""))) return;
        writeExternalForce(c);
    }

    /** SAF 外部目录：写同一天的 JSON 快照；目录权限失效时静默保留本机备份。 */
    public static boolean writeExternalForce(Context c) {
        String raw = Store.sp(c).getString("backup_tree_uri", "");
        if (raw == null || raw.length() == 0) return false;
        try {
            Uri tree = Uri.parse(raw);
            String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.CHINA).format(new java.util.Date());
            Uri parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,
                    android.provider.DocumentsContract.getTreeDocumentId(tree));
            Uri doc = android.provider.DocumentsContract.createDocument(c.getContentResolver(), parent,
                    "application/json", "inkshelf-auto-" + day + ".json");
            OutputStream out = c.getContentResolver().openOutputStream(doc, "wt");
            out.write(snapshot(c).toString(2).getBytes("UTF-8"));
            out.close();
            Store.sp(c).edit().putString("backup_external_day", day).apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String autoSummary(Context c) {
        java.io.File[] files = autoFiles(c);
        if (files == null || files.length == 0) return "尚未生成";
        java.io.File latest = files[files.length - 1];
        return files.length + " 份 · 最近 " + new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(latest.lastModified()));
    }

    public static void restoreAuto(Activity a) {
        java.io.File[] files = autoFiles(a);
        if (files == null || files.length == 0) {
            Tr.toast(a, "还没有自动备份", Toast.LENGTH_SHORT).show(); return;
        }
        java.io.File latest = files[files.length - 1];
        try {
            byte[] data = new byte[(int) latest.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(latest);
            int off = 0, n;
            while (off < data.length && (n = in.read(data, off, data.length - off)) > 0) off += n;
            in.close();
            JSONObject o = new JSONObject(new String(data, "UTF-8"));
            restoreObject(a, o);
            Tr.toast(a, "已恢复自动备份：" + latest.getName(), Toast.LENGTH_LONG).show();
        } catch (Throwable t) { Tr.toast(a, "恢复自动备份失败：" + t.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private static java.io.File[] autoFiles(Context c) {
        java.io.File dir = new java.io.File(c.getFilesDir(), "backup");
        java.io.File[] files = dir.listFiles((d, name) -> name.startsWith("auto-") && name.endsWith(".json"));
        if (files != null) java.util.Arrays.sort(files, (x, y) -> Long.compare(x.lastModified(), y.lastModified()));
        return files;
    }

    private static java.io.File autoLatest(Context c) {
        java.io.File[] files = autoFiles(c);
        return files == null || files.length == 0 ? null : files[files.length - 1];
    }

    public static void export(Activity a) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "inkshelf-backup.zip");
        a.startActivityForResult(i, REQ_EXPORT);
    }

    public static void importFile(Activity a) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        a.startActivityForResult(i, REQ_IMPORT);
    }

    public static void write(Context c, Uri uri) {
        try {
            JSONObject o = snapshot(c);
            byte[] json = o.toString(2).getBytes("UTF-8");
            String sha = sha256(json);
            OutputStream raw = c.getContentResolver().openOutputStream(uri);
            ZipOutputStream zip = new ZipOutputStream(raw);
            zip.setLevel(6);
            zip.putNextEntry(new ZipEntry(ENTRY_JSON));
            zip.write(json);
            zip.closeEntry();
            JSONObject mf = new JSONObject();
            mf.put("format", "inkshelf-zip-v1");
            mf.put("entry", ENTRY_JSON);
            mf.put("size", json.length);
            mf.put("sha256", sha);
            mf.put("exportedAt", o.optLong("exportedAt"));
            zip.putNextEntry(new ZipEntry(ENTRY_MANIFEST));
            zip.write(mf.toString(2).getBytes("UTF-8"));
            zip.closeEntry();
            zip.close();
            raw.close();
            Tr.toast(c, "ZIP 快照已导出（含 CRC/SHA-256）", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) { Tr.toast(c, "导出失败：" + t.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    public static void restore(Context c, Uri uri) {
        try {
            byte[] data = readAll(c, uri);
            if (data.length > 2 && (data[0] & 0xff) == 0x1f && (data[1] & 0xff) == 0x8b) {
                int n = TachibkImporter.importBackup(c, data);
                Tr.toast(c, "已导入 " + n + " 本 Mihon/Tachiyomi 书库元数据；扩展图源内容仍需扩展 ABI 才能阅读", Toast.LENGTH_LONG).show();
                return;
            }
            JSONObject o;
            if (data.length > 2 && data[0] == 'P' && data[1] == 'K') {
                o = readZip(data);
            } else {
                o = new JSONObject(new String(data, "UTF-8"));
            }
            if (!"inkshelf-json-v1".equals(o.optString("format"))) throw new Exception("不是墨阁快照");
            restoreObject(c, o);
            Tr.toast(c, "已合并恢复书架、章节、分类、仓库、历史与统计", Toast.LENGTH_LONG).show();
        } catch (Throwable t) { Tr.toast(c, "恢复失败：" + t.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private static JSONObject readZip(byte[] data) throws Exception {
        byte[] json = null;
        String expectSha = null;
        ZipInputStream zin = new ZipInputStream(new java.io.ByteArrayInputStream(data));
        ZipEntry e;
        while ((e = zin.getNextEntry()) != null) {
            byte[] b = readEntry(zin);
            if (ENTRY_JSON.equals(e.getName())) json = b;
            else if (ENTRY_MANIFEST.equals(e.getName())) {
                expectSha = new JSONObject(new String(b, "UTF-8")).optString("sha256");
            }
            zin.closeEntry();
        }
        zin.close();
        if (json == null) throw new Exception("ZIP 里没有 inkshelf.json");
        if (expectSha != null && expectSha.length() > 0 && !expectSha.equals(sha256(json)))
            throw new Exception("SHA-256 校验不一致");
        return new JSONObject(new String(json, "UTF-8"));
    }

    private static byte[] readEntry(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static byte[] readAll(Context c, Uri uri) throws Exception {
        InputStream in = c.getContentResolver().openInputStream(uri);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static String sha256(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(data);
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format("%02x", x));
        return b.toString();
    }

    private static JSONObject snapshot(Context c) throws Exception {
        JSONObject o = new JSONObject();
        o.put("format", "inkshelf-json-v1");
        o.put("version", 2);
        o.put("exportedAt", System.currentTimeMillis());
        JSONArray lib = new JSONArray();
        for (Store.Manga m : Store.library(c)) {
            JSONObject x = new JSONObject();
            x.put("id", m.id); x.put("title", m.title); x.put("author", m.author);
            x.put("source", m.source); x.put("path", m.path); x.put("cover", m.cover);
            x.put("category", m.category); x.put("total", m.total); x.put("unread", m.unread);
            x.put("updated", m.updated); x.put("readingMs", m.readingMs); x.put("favorite", m.favorite);
            x.put("chapterIndex", m.chapterIndex); x.put("pageIndex", m.pageIndex);
            JSONArray pages = new JSONArray(); for (String s : m.pages) pages.put(s); x.put("pages", pages);
            JSONArray chapters = new JSONArray();
            for (Store.Chapter ch : m.chapters) {
                JSONObject cc = new JSONObject();
                cc.put("id", ch.id); cc.put("title", ch.title); cc.put("remoteId", ch.remoteId);
                cc.put("pageCount", ch.pageCount); cc.put("read", ch.read);
                JSONArray cp = new JSONArray(); for (String s : ch.pages) cp.put(s); cc.put("pages", cp);
                chapters.put(cc);
            }
            x.put("chapters", chapters);
            lib.put(x);
        }
        o.put("library", lib);
        JSONArray cats = new JSONArray(); for (String s : Store.categories(c)) cats.put(s); o.put("categories", cats);
        o.put("statsMs", Store.statMs(c)); o.put("statsChapters", Store.statChapters(c));
        o.put("history", new JSONArray(Store.sp(c).getString("history", "[]")));
        o.put("repos", new JSONArray(Store.reposJson(c)));
        return o;
    }

    private static void restoreObject(Context c, JSONObject o) throws Exception {
        JSONArray lib = o.optJSONArray("library");
        if (lib != null) {
            for (int i = 0; i < lib.length(); i++) {
                JSONObject x = lib.getJSONObject(i);
                Store.Manga m = new Store.Manga();
                m.id = x.optString("id"); m.title = x.optString("title"); m.author = x.optString("author");
                m.source = x.optString("source", "本地"); m.path = x.optString("path"); m.cover = x.optString("cover");
                m.category = x.optString("category", "默认"); m.total = x.optInt("total"); m.unread = x.optInt("unread");
                m.updated = x.optLong("updated"); m.readingMs = x.optLong("readingMs"); m.favorite = x.optBoolean("favorite", true);
                m.chapterIndex = x.optInt("chapterIndex"); m.pageIndex = x.optInt("pageIndex");
                JSONArray pages = x.optJSONArray("pages"); if (pages != null) for (int j = 0; j < pages.length(); j++) m.pages.add(pages.optString(j));
                JSONArray chapters = x.optJSONArray("chapters");
                if (chapters != null) for (int j = 0; j < chapters.length(); j++) {
                    JSONObject cc = chapters.getJSONObject(j);
                    Store.Chapter ch = new Store.Chapter();
                    ch.id = cc.optString("id"); ch.title = cc.optString("title"); ch.remoteId = cc.optString("remoteId"); ch.read = cc.optBoolean("read");
                    JSONArray cp = cc.optJSONArray("pages");
                    if (cp != null) for (int k = 0; k < cp.length(); k++) ch.pages.add(cp.optString(k));
                    m.chapters.add(ch);
                }
                if (m.chapters.isEmpty() && !m.pages.isEmpty()) {
                    Store.Chapter ch = new Store.Chapter();
                    ch.id = m.id + "-c1"; ch.title = "全本"; ch.pages.addAll(m.pages); m.chapters.add(ch);
                }
                if (m.id.length() > 0) Store.save(c, m);
            }
        }
        JSONArray cats = o.optJSONArray("categories");
        if (cats != null && cats.length() > 0) {
            java.util.List<String> list = new java.util.ArrayList<>();
            for (int i = 0; i < cats.length(); i++) { String s = cats.optString(i); if (s.length() > 0 && !list.contains(s)) list.add(s); }
            if (!list.isEmpty()) Store.setCategories(c, list);
        }
        JSONArray history = o.optJSONArray("history");
        if (history != null) Store.sp(c).edit().putString("history", history.toString()).apply();
        Store.mergeRepos(c, o.optJSONArray("repos"));
        long ms = o.optLong("statsMs", 0); int ch = o.optInt("statsChapters", 0);
        if (ms > Store.statMs(c)) Store.sp(c).edit().putLong("stat_ms", ms).apply();
        if (ch > Store.statChapters(c)) Store.sp(c).edit().putInt("stat_chapters", ch).apply();
    }
}
