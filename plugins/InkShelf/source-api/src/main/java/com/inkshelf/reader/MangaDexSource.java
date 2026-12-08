package com.inkshelf.reader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 可选的在线源：MangaDex 公共 API。
 * 只做搜索、详情、章节与图片地址；内容不内置、不缓存到服务器。
 */
public final class MangaDexSource {
    private static final String API = "https://api.mangadex.org";
    /** 上次查询命中的全库条目数（MangaDex 自己返回的 total，不是本页条数）。 */
    public static volatile int lastTotal;
    private MangaDexSource() {}

    public interface SearchCb { void on(List<Result> list, String error); }
    public interface MangaCb { void on(Store.Manga manga, String error); }
    public interface PagesCb { void on(List<String> pages, String error); }

    public static final class Result {
        public String id, title, author, desc, cover, originalLanguage = "";
        public List<String> languages = new ArrayList<>();
    }

    public static void search(final String query, final SearchCb cb) { search(query, 0, "", cb); }

    public static void search(final String query, final int offset, final SearchCb cb) {
        search(query, offset, "", cb);
    }

    /** 15 部一页；lang 为空表示全部，否则按 MangaDex 的可用翻译语言筛选。 */
    public static void search(final String query, final int offset, final String lang, final SearchCb cb) {
        new Thread(() -> {
            try {
                String q = query == null ? "" : query.trim();
                String url = API + "/manga?limit=15&offset=" + Math.max(0, offset)
                        + "&includes%5B%5D=cover_art&includes%5B%5D=author"
                        + (q.length() == 0 ? "&order%5BfollowedCount%5D=desc" : "&title=" + URLEncoder.encode(q, "UTF-8"))
                        + langQuery(lang);
                cb.on(parseList(get(url)), null);
            } catch (Throwable t) { cb.on(null, msg(t)); }
        }, "mangadex-search").start();
    }

    /** 最新更新：移植 Keiyoushi MangaDex 源码的 latest 排序入口。 */
    public static void latest(final SearchCb cb) { latest(0, "", cb); }

    public static void latest(final int offset, final SearchCb cb) { latest(offset, "", cb); }

    public static void latest(final int offset, final String lang, final SearchCb cb) {
        new Thread(() -> {
            try {
                cb.on(parseList(get(API + "/manga?limit=15&offset=" + Math.max(0, offset) + "&order%5BlatestUploadedChapter%5D=desc"
                        + "&hasAvailableChapters=true&includes%5B%5D=cover_art&includes%5B%5D=author"
                        + "&contentRating%5B%5D=safe&contentRating%5B%5D=suggestive" + langQuery(lang))), null);
            } catch (Throwable t) { cb.on(null, msg(t)); }
        }, "mangadex-latest").start();
    }

    private static String langQuery(String lang) {
        if (lang == null || lang.length() == 0) return "";
        return "&availableTranslatedLanguage%5B%5D=" + URLEncoder.encode(lang);
    }

    private static List<Result> parseList(JSONObject o) throws Exception {
        lastTotal = o.optInt("total", 0);
        JSONArray data = o.optJSONArray("data");
        List<Result> out = new ArrayList<>();
        if (data != null) for (int i = 0; i < data.length(); i++) {
            JSONObject m = data.optJSONObject(i);
            if (m == null) continue;
            Result r = new Result();
            r.id = m.optString("id");
            JSONObject at = m.optJSONObject("attributes");
            if (at != null && "porn".equals(at.optString("contentRating"))) continue;
            r.title = title(at);
            r.desc = desc(at);
            r.cover = cover(m);
            r.author = author(m);
            r.originalLanguage = normLang(at == null ? "" : at.optString("originalLanguage"));
            JSONArray langs = at == null ? null : at.optJSONArray("availableTranslatedLanguages");
            if (langs != null) for (int j = 0; j < langs.length(); j++) addLang(r.languages, langs.optString(j));
            if (r.originalLanguage.length() > 0 && !r.languages.contains(r.originalLanguage))
                r.languages.add(0, r.originalLanguage);
            out.add(r);
        }
        return out;
    }

    public static void loadManga(final String id, final MangaCb cb) {
        new Thread(() -> {
            try {
                JSONObject root = get(API + "/manga/" + id + "?includes%5B%5D=cover_art&includes%5B%5D=author");
                JSONObject m = root.optJSONObject("data");
                if (m == null) throw new Exception("没有找到这部漫画");
                Store.Manga manga = new Store.Manga();
                manga.id = "mdx-" + id;
                manga.source = "MangaDex";
                manga.category = "在线";
                manga.favorite = true;
                manga.path = "https://mangadex.org/manga/" + id;
                JSONObject at = m.optJSONObject("attributes");
                if (at != null && "porn".equals(at.optString("contentRating"))) throw new Exception("该作品分级为 18+，已隐藏");
                manga.title = title(at);
                manga.author = author(m);
                manga.cover = cover(m);
                manga.desc = desc(at);
                JSONArray data = feedAll(id);
                int total = 0;
                if (data != null) for (int i = 0; i < data.length(); i++) {
                    JSONObject c = data.optJSONObject(i);
                    if (c == null) continue;
                    JSONObject a = c.optJSONObject("attributes");
                    if (a == null || a.optBoolean("isUnavailable") || a.optInt("pages") <= 0) continue;
                    Store.Chapter ch = new Store.Chapter();
                    ch.remoteId = c.optString("id");
                    String no = a.optString("chapter");
                    if (no.length() == 0) no = a.optString("volume");
                    String lang = a.optString("translatedLanguage", "?");
                    String name = a.optString("title");
                    ch.title = (no.length() == 0 ? "章节" : "第 " + no + " 话")
                            + (name.length() == 0 ? "" : " · " + name) + "  [" + lang + "]";
                    ch.id = manga.id + "-c" + (i + 1);
                    ch.pageCount = a.optInt("pages");
                    manga.chapters.add(ch);
                    total += a.optInt("pages");
                }
                manga.total = total;
                manga.unread = total;
                manga.updated = System.currentTimeMillis();
                cb.on(manga, null);
            } catch (Throwable t) { cb.on(null, msg(t)); }
        }, "mangadex-manga").start();
    }

    public static List<String> fetchPages(String chapterId) throws Exception {
        JSONObject o = get(API + "/at-home/server/" + chapterId);
        String base = o.optString("baseUrl");
        JSONObject ch = o.optJSONObject("chapter");
        if (ch == null) throw new Exception("章节没有图片");
        String hash = ch.optString("hash");
        JSONArray data = ch.optJSONArray("data");
        List<String> pages = new ArrayList<>();
        if (data != null) for (int i = 0; i < data.length(); i++) {
            pages.add(base + "/data/" + hash + "/" + data.optString(i));
        }
        if (pages.isEmpty()) throw new Exception("这一章没有可用图片");
        return pages;
    }

    public static void loadPages(final String chapterId, final PagesCb cb) {
        new Thread(() -> {
            try { cb.on(fetchPages(chapterId), null); }
            catch (Throwable t) { cb.on(null, msg(t)); }
        }, "mangadex-pages").start();
    }


    /** 用同一部作品的 feed 合并章节：保留已读、已加载页面和缓存，只补新增章节。 */
    public static void refresh(final Store.Manga current, final MangaCb cb) {
        new Thread(() -> {
            try {
                String remote = current.id != null && current.id.startsWith("mdx-") ? current.id.substring(4) : "";
                if (remote.length() == 0 && current.path != null && current.path.contains("/manga/"))
                    remote = current.path.substring(current.path.lastIndexOf("/manga/") + 7);
                if (remote.length() == 0) throw new Exception("缺少 MangaDex 作品 ID");
                JSONArray data = feedAll(remote);
                if (data == null) throw new Exception("没有章节数据");
                java.util.Map<String, Store.Chapter> old = new java.util.HashMap<>();
                for (Store.Chapter c : current.chapters) if (c.remoteId != null) old.put(c.remoteId, c);
                java.util.List<Store.Chapter> merged = new ArrayList<>();
                int total = 0;
                for (int i = 0; i < data.length(); i++) {
                    JSONObject c = data.optJSONObject(i);
                    if (c == null) continue;
                    JSONObject a = c.optJSONObject("attributes");
                    if (a == null || a.optBoolean("isUnavailable") || a.optInt("pages") <= 0) continue;
                    String rid = c.optString("id");
                    Store.Chapter ch = old.get(rid);
                    if (ch == null) {
                        ch = new Store.Chapter();
                        ch.remoteId = rid;
                        String no = a.optString("chapter");
                        if (no.length() == 0) no = a.optString("volume");
                        String lang = a.optString("translatedLanguage", "?");
                        String name = a.optString("title");
                        ch.title = (no.length() == 0 ? "章节" : "第 " + no + " 话")
                                + (name.length() == 0 ? "" : " · " + name) + "  [" + lang + "]";
                        ch.id = current.id + "-" + rid;

                    }
                    if (ch.pageCount <= 0) ch.pageCount = a.optInt("pages");
                    merged.add(ch);
                    total += ch.pages.isEmpty() ? Math.max(1, ch.pageCount) : ch.pages.size();
                }
                if (merged.isEmpty()) throw new Exception("没有可读章节");
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (Store.Chapter c : merged) if (c.remoteId != null) seen.add(c.remoteId);
                for (Store.Chapter c : current.chapters) {
                    if (c.remoteId == null || !seen.contains(c.remoteId)) {
                        merged.add(c);
                        total += c.pages.isEmpty() ? Math.max(1, c.pageCount) : c.pages.size();
                    }
                }
                current.chapters.clear(); current.chapters.addAll(merged);
                current.total = total;
                current.unread = Math.max(0, total - readPages(current));
                current.updated = System.currentTimeMillis();
                cb.on(current, null);
            } catch (Throwable t) { cb.on(null, msg(t)); }
        }, "mangadex-refresh").start();
    }

    /** MangaDex feed 单次最多 500 条，超过会被 400 拒绝；这里自动翻页。 */
    private static JSONArray feedAll(String mangaId) throws Exception {
        JSONArray all = new JSONArray();
        int offset = 0;
        while (true) {
            JSONObject page = get(API + "/manga/" + mangaId
                    + "/feed?limit=500&offset=" + offset + "&order%5Bchapter%5D=asc");
            JSONArray data = page.optJSONArray("data");
            if (data == null) break;
            for (int i = 0; i < data.length(); i++) all.put(data.optJSONObject(i));
            if (data.length() < 500) break;
            offset += data.length();
            if (offset > 20000) break;
        }
        return all;
    }

    private static void addLang(List<String> out, String raw) {
        String code = normLang(raw);
        if (code.length() > 0 && !out.contains(code)) out.add(code);
    }

    private static String normLang(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.length() > 2) s = s.substring(0, 2);
        return s;
    }

    private static int readPages(Store.Manga m) {
        int n = 0;
        for (Store.Chapter c : m.chapters) if (c.read) n += c.pages.isEmpty() ? Math.max(1, c.pageCount) : c.pages.size();
        return n;
    }

    private static JSONObject get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "InkShelf/1.0 (Android; reader)");
        c.setRequestProperty("Accept", "application/json");
        int code = c.getResponseCode();
        if (code != 200) throw new Exception("HTTP " + code);
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder b = new StringBuilder(); String line;
        while ((line = r.readLine()) != null) b.append(line);
        r.close(); c.disconnect();
        return new JSONObject(b.toString());
    }

    private static String title(JSONObject at) {
        if (at == null) return "未命名";
        JSONObject t = at.optJSONObject("title");
        if (t == null) return "未命名";
        for (String k : new String[]{"zh", "zh-hans", "zh-hant", "en", "ja-ro", "ja"}) {
            String s = t.optString(k);
            if (s != null && s.length() > 0) return s;
        }
        java.util.Iterator<String> it = t.keys();
        return it.hasNext() ? t.optString(it.next()) : "未命名";
    }

    private static String desc(JSONObject at) {
        if (at == null) return "";
        JSONObject d = at.optJSONObject("description");
        if (d == null) return "";
        for (String k : new String[]{"zh", "zh-hans", "zh-hant", "en"}) {
            String s = d.optString(k);
            if (s != null && s.length() > 0) return cleanDescription(s);
        }
        java.util.Iterator<String> it = d.keys();
        while (it.hasNext()) {
            String s = d.optString(it.next());
            if (s.length() > 0) return cleanDescription(s);
        }
        return "";
    }

    /** MangaDex 简介常含 Markdown 链接、预告片与购买页；只保留真正的故事简介。 */
    private static String cleanDescription(String raw) {
        if (raw == null) return "";
        String s = raw.replace("\r", "").replace("<br>", "\n").replace("<br/>", "\n")
                .replace("<br />", "\n").replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">");
        StringBuilder out = new StringBuilder();
        for (String line : s.split("\n")) {
            String t = line.trim();
            if (t.length() == 0) { if (out.length() > 0) out.append('\n'); continue; }
            if (t.contains("](http") || t.contains("](https") || t.matches(".*https?://.*")
                    || t.startsWith("![") || t.equals("---") || t.equals("***")) continue;
            t = t.replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");
            t = t.replaceAll("<[^>]+>", "");
            t = t.replace("*", "").replace("`", "").replace("~~", "");
            if (t.startsWith("- ") && t.length() < 3) continue;
            if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append('\n');
            out.append(t);
        }
        String clean = out.toString().replaceAll("\n{3,}", "\n\n").trim();
        return clean.length() > 12000 ? clean.substring(0, 12000) + "…" : clean;
    }

    public static String langLabel(String code) {
        if (code == null) return "其他";
        switch (code) {
            case "zh": return "中文"; case "en": return "英文"; case "ja": return "日语"; case "ko": return "韩语";
            case "es": return "西班牙语"; case "fr": return "法语"; case "de": return "德语"; case "it": return "意大利语";
            case "pt": return "葡萄牙语"; case "ru": return "俄语"; case "id": return "印尼语"; case "th": return "泰语";
            case "vi": return "越南语"; case "ar": return "阿拉伯语"; case "uk": return "乌克兰语"; case "pl": return "波兰语";
            case "tr": return "土耳其语"; case "hi": return "印地语"; case "ms": return "马来语"; case "nl": return "荷兰语";
            case "ro": return "罗马尼亚语"; case "hu": return "匈牙利语"; case "lt": return "立陶宛语"; case "ka": return "格鲁吉亚语";
            case "he": return "希伯来语"; case "fa": return "波斯语"; case "kk": return "哈萨克语"; case "cs": return "捷克语";
            case "sv": return "瑞典语"; case "ta": return "泰米尔语"; case "te": return "泰卢固语"; case "sr": return "塞尔维亚语";
            case "tl": return "菲律宾语"; case "el": return "希腊语"; case "bn": return "孟加拉语"; case "my": return "缅甸语";
            case "ukr": return "乌克兰语"; case "no": return "挪威语"; case "da": return "丹麦语"; case "fi": return "芬兰语";
            case "bg": return "保加利亚语"; case "sk": return "斯洛伐克语"; case "sl": return "斯洛文尼亚语"; case "hr": return "克罗地亚语";
            default: return code;
        }
    }

    public static String langLabels(List<String> codes) {
        if (codes == null || codes.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (String code : codes) {
            if (b.length() > 0) b.append(" / ");
            b.append(langLabel(code));
        }
        return b.toString();
    }

    private static String cover(JSONObject manga) {
        JSONArray rel = manga.optJSONArray("relationships");
        if (rel == null) return "";
        for (int i = 0; i < rel.length(); i++) {
            JSONObject r = rel.optJSONObject(i);
            if (r == null || !"cover_art".equals(r.optString("type"))) continue;
            String file = r.optJSONObject("attributes") == null ? "" : r.optJSONObject("attributes").optString("fileName");
            if (file.length() > 0) return "https://uploads.mangadex.org/covers/" + manga.optString("id") + "/" + file + ".256.jpg";
        }
        return "";
    }

    private static String author(JSONObject manga) {
        JSONArray rel = manga.optJSONArray("relationships");
        if (rel == null) return "";
        for (int i = 0; i < rel.length(); i++) {
            JSONObject r = rel.optJSONObject(i);
            if (r != null && "author".equals(r.optString("type")) && r.optJSONObject("attributes") != null)
                return r.optJSONObject("attributes").optString("name");
        }
        return "";
    }

    private static String msg(Throwable t) {
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
}
