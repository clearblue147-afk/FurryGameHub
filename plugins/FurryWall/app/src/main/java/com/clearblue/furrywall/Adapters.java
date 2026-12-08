package com.clearblue.furrywall;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 公开源解析器。只用公开 HTTP 接口；失败就返回空列表，由上层继续其它源。 */
public final class Adapters {
    private static final int T = 9000;

    private Adapters() {}

    public static List<WallpaperItem> fetch(SourceDef d, Context c, String cat, int page, int per, String query) {
        String q = query == null ? "" : query.trim();
        switch (d.adapter) {
            case "360": return w360(d, cat, page, per);
            case "picsum": return picsum(d, cat, page, per);
            case "nasa": return nasa(d, cat, page, per, q);
            case "gbif": return gbif(d, cat, page, per, q);
            case "cma": return cma(d, cat, page, per, q);
            case "met": return met(d, cat, page, per, q);
            case "bing": return bing(d, cat, page);
            case "nekos": return nekos(d, cat, page, per);
            case "safebooru": return safebooru(d, cat, page, per, q, false);
            case "safebooru_gif": return safebooru(d, cat, page, per, q, true);
            case "mixkit": return LoopVideo.page(d, cat, page, per, q);
            case "kitsu": return kitsu(d, cat, page, per, q);
            case "randomfox": return randomfox(d, cat);
            case "catapi": return catapi(d, cat, page, per);
            case "dogceo": return dogceo(d, cat);
            case "wikimedia": return wikimedia(d, cat, page, per, q);
            case "openverse": return openverse(d, cat, page, per, q);
            case "wallhaven": return wallhaven(d, cat, page, per);
            case "artic": return artic(d, cat, page, per, q);
            case "loremflickr": return loremflickr(d, cat, page, per, q);
            case "waifu": return waifu(d, cat);
            case "nekosbest": return nekosbest(d, cat, page, per);
            case "nekoslife": return nekoslife(d, cat);
            case "nekosgif": return nekosgif(d, cat);
            case "randomdog": return randomdog(d, cat);
            case "inat": return inat(d, cat, page, per, q);
            case "unsplash": return unsplash(d, c, cat, page, per, q);
            case "pexels": return pexels(d, c, cat, page, per, q);
            case "pixabay": return pixabay(d, c, cat, page, per, q);
            case "coverr": return coverr(d, c, cat, page, per, q);
            case "pexelsvideo": return pexelsVideo(d, c, cat, page, per, q);
            case "pixabayvideo": return pixabayVideo(d, c, cat, page, per, q);
            case "giphy": return giphy(d, c, cat, page, per, q);
            case "tenor": return tenor(d, c, cat, page, per, q);
            case "smithsonian": return smithsonian(d, c, cat, page, per, q);
            case "europeana": return europeana(d, c, cat, page, per, q);
            case "harvard": return harvard(d, c, cat, page, per, q);
            case "rijks": return rijks(d, c, cat, page, per, q);
            default: return new ArrayList<WallpaperItem>();
        }
    }

    // ---------- helpers ----------
    private static WallpaperItem item(SourceDef d, String id, String title, String author,
                                      String thumb, String full, String pageUrl, int w, int h) {
        if (full == null || full.length() == 0) return null;
        WallpaperItem i = new WallpaperItem();
        i.sourceId = d.id; i.sourceName = d.labelZh; i.key = d.id + ":" + id;
        i.title = title == null ? d.labelZh : title;
        i.author = author == null ? "" : author;
        i.thumbUrl = Net.https(thumb == null || thumb.length() == 0 ? full : thumb);
        i.fullUrl = Net.https(full);
        i.previewUrl = i.thumbUrl;
        i.pageUrl = Net.https(pageUrl);
        i.width = w; i.height = h;
        i.kind = d.kind;
        i.license = "公开源 · 请遵守原作者许可";
        if (w > 0 && h > 0) i.tags.add(h >= w ? "portrait" : "landscape");
        if ("3d".equals(d.id)) i.depth = true;
        return i;
    }

    private static WallpaperItem item(SourceDef d, String id, String title, String author,
                                      String thumb, String full, String pageUrl) {
        return item(d, id, title, author, thumb, full, pageUrl, 0, 0);
    }

    private static void tag(WallpaperItem i, String... tags) {
        if (i == null) return;
        for (String t : tags) if (!i.tags.contains(t)) i.tags.add(t);
        if (i.tags.contains("3d")) i.depth = true;
    }

    private static String strip(String s) {
        return s == null ? "" : s.replaceAll("<[^>]*>", "").replace("&amp;", "&").trim();
    }

    private static String firstCat(String cat) { return cat == null ? "" : cat; }

    // ---------- 国内 ----------
    private static List<WallpaperItem> w360(SourceDef d, String cat, int page, int per) {
        int cid;
        if ("pet".equals(cat)) cid = 14;
        else if ("anime".equals(cat)) return new ArrayList<WallpaperItem>(); // 360 动漫池混入场景图，不冒充角色
        else if ("game".equals(cat)) cid = 5;
        else if ("texture".equals(cat)) cid = 32;
        else if ("city".equals(cat)) return new ArrayList<WallpaperItem>(); // cid 12 实际是汽车，不冒充城市
        else if ("4k".equals(cat)) cid = 36;
        else if ("portrait".equals(cat) || "art".equals(cat) || "space".equals(cat)) {
            return new ArrayList<WallpaperItem>(); // 360 没有这些分类，别把通用图乱塞
        }
        else cid = 9;
        int start = Math.max(0, (page - 1) * per);
        String url = "http://wallpaper.apc.360.cn/index.php?c=WallPaper&a=getAppsByCategory&cid="
                + cid + "&start=" + start + "&count=" + per;
        JSONObject root = Net.json(url, T);
        if (root == null) return new ArrayList<WallpaperItem>();
        JSONArray arr = root.optJSONArray("data");
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            if ("anime".equals(cat)) {
                String tag = o.optString("tag", "");
                if (!tag.contains("动漫") && !tag.contains("原神") && !tag.contains("二次元")) continue;
            }
            String id = o.optString("id");
            String full = Net.https(o.optString("img_1600_900", ""));
            if (full.length() == 0) full = Net.https(o.optString("url", ""));
            String thumb = Net.https(o.optString("url_thumb", ""));
            if (thumb.length() == 0) thumb = Net.https(o.optString("img_1024_768", ""));
            WallpaperItem i = item(d, id, o.optString("name", "360壁纸"), o.optString("utag", "360壁纸"),
                    thumb, full, "https://wallpaper.360.cn/", 1600, 900);
            tag(i, "landscape", "static", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> picsum(SourceDef d, String cat, int page, int per) {
        JSONArray arr = Net.array("https://picsum.photos/v2/list?page=" + page + "&limit=" + per, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String id = String.valueOf(o.opt("id"));
            String author = o.optString("author", "Lorem Picsum");
            boolean p = "portrait".equals(cat) || (!"landscape".equals(cat) && "all".equals(cat));
            int w = p ? 1080 : 1600, h = p ? 1920 : 900;
            String full = "https://picsum.photos/id/" + id + "/" + w + "/" + h;
            String thumb = "https://picsum.photos/id/" + id + "/" + (p ? 300 : 500) + "/" + (p ? 500 : 280);
            WallpaperItem i = item(d, id, "Picsum #" + id, author, thumb, full,
                    "https://picsum.photos/id/" + id, w, h);
            tag(i, p ? "portrait" : "landscape", "photo", "static", "3d");
            if (i != null) out.add(i);
        }
        return out;
    }

    // ---------- 免 Key 国外 ----------
    private static List<WallpaperItem> nasa(SourceDef d, String cat, int page, int per, String query) {
        String q = query.length() > 0 ? query : ("space".equals(cat) ? "nebula" : "earth");
        String url = "https://images-api.nasa.gov/search?q=" + Net.enc(q)
                + "&media_type=image&page=" + page + "&page_size=" + per;
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONObject col = root.optJSONObject("collection");
        JSONArray arr = col == null ? null : col.optJSONArray("items");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONArray data = o.optJSONArray("data");
            JSONObject meta = data == null ? null : data.optJSONObject(0);
            if (meta == null) continue;
            String title = meta.optString("title", "NASA");
            String center = meta.optString("center", "NASA");
            String id = meta.optString("nasa_id", title);
            String best = "";
            JSONArray links = o.optJSONArray("links");
            for (int j = 0; links != null && j < links.length(); j++) {
                JSONObject l = links.optJSONObject(j);
                String href = l == null ? "" : l.optString("href", "");
                if (href.contains("~orig.")) { best = href; break; }
                if (href.contains("~medium.") && best.length() == 0) best = href;
                if (href.contains("~small.") && best.length() == 0) best = href;
            }
            WallpaperItem i = item(d, id, title, center, best, best,
                    "https://images.nasa.gov/details/" + id, 0, 0);
            tag(i, "landscape", "space", "photo", "static", "3d");
            i.depth = true;
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> gbif(SourceDef d, String cat, int page, int per, String query) {
        String q = query.length() > 0 ? query : "animalia";
        String url = "https://api.gbif.org/v1/occurrence/search?mediaType=StillImage"
                + "&basisOfRecord=HUMAN_OBSERVATION&q=" + Net.enc(q)
                + "&limit=" + per + "&offset=" + Math.max(0, (page - 1) * per);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONArray media = o.optJSONArray("media");
            if (media == null || media.length() == 0) continue;
            JSONObject m = media.optJSONObject(0);
            String img = m == null ? "" : m.optString("identifier", "");
            if (img.length() == 0) continue;
            String author = strip(m.optString("creator", o.optString("scientificName", "GBIF")));
            String id = String.valueOf(o.opt("key")) + "-" + k;
            WallpaperItem i = item(d, id, o.optString("scientificName", "GBIF"), author, img, img,
                    m.optString("references", "https://www.gbif.org/"), 0, 0);
            tag(i, "landscape", "nature", "photo", "static", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> cma(SourceDef d, String cat, int page, int per, String query) {
        String url = "https://openaccess-api.clevelandart.org/api/artworks?limit=" + per
                + "&skip=" + Math.max(0, (page - 1) * per) + "&has_image=1";
        if (query.length() > 0) url += "&q=" + Net.enc(query);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("data");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject images = o.optJSONObject("images");
            JSONObject web = images == null ? null : images.optJSONObject("web");
            JSONObject print = images == null ? null : images.optJSONObject("print");
            String thumb = web == null ? "" : web.optString("url", "");
            String full = print == null ? "" : print.optString("url", "");
            if (full.length() == 0) full = thumb;
            if (thumb.length() == 0) thumb = full;
            String id = String.valueOf(o.opt("id"));
            String author = "Cleveland Museum of Art";
            JSONArray creators = o.optJSONArray("creators");
            JSONObject cr = creators == null ? null : creators.optJSONObject(0);
            if (cr != null) author = strip(cr.optString("description", author));
            WallpaperItem i = item(d, id, o.optString("title", "Artwork"), author, thumb, full,
                    "https://www.clevelandart.org/art/" + o.optString("accession_number", id), 0, 0);
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> met(SourceDef d, String cat, int page, int per, String query) {
        int department = "anime".equals(cat) ? 6 : "art".equals(cat) ? 1 : 9;
        String list = "https://collectionapi.metmuseum.org/public/collection/v1/objects?departmentIds=" + department;
        JSONObject root = Net.json(list, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray ids = root.optJSONArray("objectIDs");
        if (ids == null) return out;
        int start = Math.max(0, (page - 1) * per);
        int end = Math.min(ids.length(), start + Math.min(per, 2));
        for (int k = start; k < end; k++) {
            int oid = ids.optInt(k);
            JSONObject o = Net.json("https://collectionapi.metmuseum.org/public/collection/v1/objects/" + oid, T);
            if (o == null) continue;
            String img = o.optString("primaryImage", "");
            if (img.length() == 0) continue;
            String author = o.optString("artistDisplayName", "The Met");
            WallpaperItem i = item(d, String.valueOf(oid), o.optString("title", "The Met"), author,
                    o.optString("primaryImageSmall", img), img, o.optString("objectURL", ""), 0, 0);
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> bing(SourceDef d, String cat, int page) {
        String url = "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=zh-CN";
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("images");
        JSONObject o = arr == null ? null : arr.optJSONObject(0);
        if (o == null) return out;
        String path = o.optString("url", "");
        String full = path.startsWith("http") ? path : "https://www.bing.com" + path;
        WallpaperItem i = item(d, o.optString("startdate", "bing"), o.optString("title", "Bing"),
                "Bing", full, full, "https://www.bing.com/", 1920, 1080);
        tag(i, "landscape", "photo", "static", cat);
        if (i != null) out.add(i);
        return out;
    }

    private static List<WallpaperItem> safebooru(SourceDef d, String cat, int page, int per, String query, boolean gif) {
        int limit = Math.max(1, Math.min(per, 100));
        int pid = Math.max(0, page - 1);
        String tags = gif ? "rating%3Ageneral+animated" : "rating%3Ageneral+absurdres+-animated";
        String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.length() > 0) tags += "+" + Net.enc(q.replace(' ', '_'));
        String url = "https://safebooru.org/index.php?page=dapi&s=post&q=index&json=1"
                + "&limit=" + limit + "&pid=" + pid + "&tags=" + tags;
        JSONArray arr = Net.array(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            int w = o.optInt("width", 0), h = o.optInt("height", 0);
            if ("portrait".equals(cat) && !(h > w)) continue;
            if ("landscape".equals(cat) && !(w > h)) continue;
            String full = Net.https(o.optString("file_url", ""));
            if (full.length() == 0) full = Net.https(o.optString("sample_url", ""));
            String thumb = Net.https(o.optString("preview_url", ""));
            if (thumb.length() == 0) thumb = Net.https(o.optString("sample_url", full));
            if (full.length() == 0) continue;
            if (!gif && full.toLowerCase().endsWith(".gif")) continue;
            String title = Naming.fromSafebooru(o.optString("tags", ""), o.optString("id"));
            WallpaperItem i = item(d, "safebooru-" + o.optString("id"), title,
                    o.optString("owner", "Safebooru"), thumb, full,
                    "https://safebooru.org/index.php?page=post&s=view&id=" + o.optString("id"), w, h);
            if (i == null) continue;
            i.motion = false;
            tag(i, gif ? "gif" : "static", "anime", "character",
                    w > h ? "landscape" : "portrait");
            if (gif) {
                i.kind = WallpaperItem.GIF;
                tag(i, "dynamic", "gif");
            }
            out.add(i);
        }
        return out;
    }

    /** Sakugabooru 的真实动画短片：JSON 数组，file_url 为 mp4/webm。 */
    private static List<WallpaperItem> sakugabooru(SourceDef d, String cat, int page, int per, String query) {
        int limit = Math.max(1, Math.min(per, 100));
        String tags = "animated";
        String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.length() > 0) tags += "+" + Net.enc(q.replace(' ', '_'));
        String url = "https://www.sakugabooru.com/post.json?tags=" + tags
                + "&limit=" + limit + "&page=" + Math.max(1, page);
        JSONArray arr = Net.array(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String ext = o.optString("file_ext", "").toLowerCase();
            // VideoView/MediaPlayer 对 webm 兼容性差，统一只收 mp4；Sakuga 绝大多数也是 mp4。
            if (!"mp4".equals(ext)) continue;
            if (!o.optBoolean("is_shown_in_index", true)) continue;
            String rawTags = o.optString("tags", "");
            String low = rawTags.toLowerCase();
            if (low.contains("sex") || low.contains("nude") || low.contains("penis")
                    || low.contains("vagina") || low.contains("cum") || low.contains("loli")
                    || low.contains("shota") || low.contains("guro") || low.contains("censored")) continue;
            long bytes = o.optLong("file_size", 0);
            if (bytes > 45L * 1024 * 1024) continue;
            String full = Net.https(o.optString("file_url", ""));
            String thumb = Net.https(o.optString("preview_url", ""));
            if (thumb.length() == 0) thumb = Net.https(o.optString("jpeg_url", ""));
            if (full.length() == 0 || thumb.length() == 0) continue;
            int w = o.optInt("sample_width", 0);
            int h = o.optInt("sample_height", 0);
            WallpaperItem i = item(d, "sakuga-" + o.optString("id"),
                    Naming.fromSakugabooru(rawTags, o.optString("id")), "Sakugabooru",
                    thumb, full, "https://www.sakugabooru.com/post/show/" + o.optString("id"), w, h);
            if (i == null) continue;
            i.kind = WallpaperItem.VIDEO;
            tag(i, "video", "dynamic", "anime");
            if (w > h) i.tags.add("landscape"); else i.tags.add("portrait");
            out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> kitsu(SourceDef d, String cat, int page, int per, String query) {
        int limit = Math.max(1, Math.min(per, 20));
        int offset = (Math.max(1, page) - 1) * limit;
        String url = "https://kitsu.io/api/edge/characters?page[limit]=" + limit
                + "&page[offset]=" + offset;
        String q = query == null ? "" : query.trim();
        if (q.length() > 0) url += "&filter[text]=" + Net.enc(q);
        JSONObject root = Net.json(url, 12000, "Accept", "application/vnd.api+json");
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        JSONArray arr = root == null ? null : root.optJSONArray("data");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject a = o.optJSONObject("attributes");
            if (a == null) continue;
            JSONObject image = a.optJSONObject("image");
            if (image == null) continue;
            String full = image.optString("original", "");
            if (full.length() == 0) full = image.optString("large", "");
            String thumb = image.optString("large", full);
            String title = a.optString("canonicalName", a.optString("name", "Kitsu 角色"));
            WallpaperItem i = item(d, "kitsu-" + o.optString("id"), title, "Kitsu",
                    thumb, full, "https://kitsu.io/characters/" + o.optString("id"), 0, 0);
            if (i == null) continue;
            i.motion = false;
            tag(i, "static", "anime", "character");
            out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> nekos(SourceDef d, String cat, int page, int per) {
        JSONObject root = Net.json("https://api.nekosapi.com/v4/images?page=" + page
                + "&limit=" + per + "&rating=safe", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("items");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String url = o.optString("url", "");
            if (url.length() == 0) continue;
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), "Nekos #" + o.opt("id"),
                    o.optString("artist_name", "NekosAPI"), url, url, o.optString("source_url", ""), 0, 0);
            tag(i, "anime", "static", cat);
            i.fps = 0;
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> randomfox(SourceDef d, String cat) {
        JSONObject o = Net.json("https://randomfox.ca/floof/", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (o == null) return out;
        String img = o.optString("image", "");
        WallpaperItem i = item(d, "fox-" + System.currentTimeMillis(), "Random Fox", "RandomFox",
                img, img, o.optString("link", "https://randomfox.ca/"), 0, 0);
        tag(i, "portrait", "pet", "photo", "static", cat);
        if (i != null) out.add(i);
        return out;
    }

    private static List<WallpaperItem> catapi(SourceDef d, String cat, int page, int per) {
        JSONArray arr = Net.array("https://api.thecatapi.com/v1/images/search?limit=" + per
                + "&page=" + page + "&order=RANDOM&mime_types=jpg,png", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            String url = o == null ? "" : o.optString("url", "");
            WallpaperItem i = item(d, "cat-" + (o == null ? k : o.optString("id", String.valueOf(k))),
                    "TheCatAPI", "TheCatAPI", url, url, "https://thecatapi.com/", 0, 0);
            tag(i, "portrait", "pet", "photo", "static", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> dogceo(SourceDef d, String cat) {
        JSONObject o = Net.json("https://dog.ceo/api/breeds/image/random/10", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (o == null) return out;
        JSONArray arr = o.optJSONArray("message");
        for (int k = 0; arr != null && k < arr.length(); k++) {
            String url = arr.optString(k, "");
            WallpaperItem i = item(d, "dog-" + System.currentTimeMillis() + "-" + k, "Dog CEO", "Dog CEO",
                    url, url, "https://dog.ceo/", 0, 0);
            tag(i, "landscape", "pet", "photo", "static", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> wikimedia(SourceDef d, String cat, int page, int per, String query) {
        String q = query.length() > 0 ? query : "wallpaper";
        String url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search"
                + "&gsrsearch=" + Net.enc(q + " filetype:bitmap") + "&gsrnamespace=6"
                + "&gsrlimit=" + per + "&gsroffset=" + Math.max(0, (page - 1) * per)
                + "&prop=imageinfo&iiprop=url|size|extmetadata&iiurlwidth=800&format=json&origin=*";
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONObject pages = root.optJSONObject("query");
        JSONObject pageMap = pages == null ? null : pages.optJSONObject("pages");
        if (pageMap == null) return out;
        java.util.Iterator<String> it = pageMap.keys();
        while (it.hasNext() && out.size() < per) {
            JSONObject p = pageMap.optJSONObject(it.next());
            JSONArray ii = p == null ? null : p.optJSONArray("imageinfo");
            JSONObject info = ii == null ? null : ii.optJSONObject(0);
            if (info == null) continue;
            String full = info.optString("url", "");
            String thumb = info.optString("thumburl", full);
            WallpaperItem i = item(d, String.valueOf(p.opt("pageid")), p.optString("title", "Wikimedia"),
                    "Wikimedia Commons", thumb, full, info.optString("descriptionurl", ""),
                    info.optInt("width"), info.optInt("height"));
            tag(i, "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> openverse(SourceDef d, String cat, int page, int per, String query) {
        String q = query.length() > 0 ? query : "wallpaper";
        JSONObject root = Net.json("https://api.openverse.org/v1/images/?q=" + Net.enc(q)
                + "&page=" + page + "&page_size=" + per, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String full = o.optString("url", "");
            String thumb = o.optString("thumbnail", full);
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), o.optString("title", "Openverse"),
                    o.optString("creator", "Openverse"), thumb, full, o.optString("foreign_landing_url", ""),
                    o.optInt("width"), o.optInt("height"));
            tag(i, "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> wallhaven(SourceDef d, String cat, int page, int per) {
        String url = "https://wallhaven.cc/api/v1/search?page=" + page + "&purity=100&sorting=toplist";
        if ("portrait".equals(cat)) url += "&ratios=portrait";
        if ("landscape".equals(cat)) url += "&ratios=landscape";
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("data");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String full = o.optString("path", "");
            String thumb = o.optString("thumbs_large", o.optString("thumbs_small", full));
            WallpaperItem i = item(d, o.optString("id"), "Wallhaven " + o.optString("id"),
                    "Wallhaven", thumb, full, o.optString("url", ""),
                    o.optInt("dimension_x"), o.optInt("dimension_y"));
            tag(i, "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> artic(SourceDef d, String cat, int page, int per, String query) {
        String url = "https://api.artic.edu/api/v1/artworks?page=" + page + "&limit=" + per
                + "&fields=id,title,image_id,artist_display,thumbnail";
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("data");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String imageId = o.optString("image_id", "");
            if (imageId.length() == 0) continue;
            String full = "https://www.artic.edu/iiif/2/" + imageId + "/full/1686,/0/default.jpg";
            String thumb = "https://www.artic.edu/iiif/2/" + imageId + "/full/400,/0/default.jpg";
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), o.optString("title", "Artwork"),
                    strip(o.optString("artist_display", "Art Institute Chicago")), thumb, full,
                    "https://www.artic.edu/artworks/" + o.opt("id"), 0, 0);
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> loremflickr(SourceDef d, String cat, int page, int per, String query) {
        String q = query.length() > 0 ? query : ("pet".equals(cat) ? "animal" : "nature");
        boolean p = !"landscape".equals(cat);
        int w = p ? 1080 : 1600, h = p ? 1920 : 900;
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        for (int k = 0; k < per; k++) {
            int lock = Math.abs((page * 131 + k * 37 + q.hashCode()) % 100000) + 1;
            String url = "https://loremflickr.com/" + w + "/" + h + "/" + Net.enc(q) + "?lock=" + lock;
            WallpaperItem i = item(d, "lf-" + lock, "LoremFlickr " + q, "LoremFlickr", url, url,
                    "https://loremflickr.com/", w, h);
            tag(i, p ? "portrait" : "landscape", "photo", "static", "3d");
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> waifu(SourceDef d, String cat) {
        JSONObject o = Net.json("https://api.waifu.pics/sfw/waifu", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        String url = o == null ? "" : o.optString("url", "");
        WallpaperItem i = item(d, "waifu-" + System.currentTimeMillis(), "waifu.pics", "waifu.pics",
                url, url, "https://waifu.pics/", 0, 0);
        tag(i, "portrait", "anime", "static", cat);
        if (i != null) out.add(i);
        return out;
    }

    private static List<WallpaperItem> nekosbest(SourceDef d, String cat, int page, int per) {
        JSONObject root = Net.json("https://nekos.best/api/v2/neko?amount=" + Math.min(per, 20), T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            String url = o == null ? "" : o.optString("url", "");
            WallpaperItem i = item(d, "nb-" + System.currentTimeMillis() + "-" + k, "nekos.best",
                    o == null ? "nekos.best" : o.optString("artist_name", "nekos.best"), url, url,
                    o == null ? "" : o.optString("source_url", ""), 0, 0);
            tag(i, "anime", "static", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    // ---------- 可选 Key 源 ----------
    private static List<WallpaperItem> unsplash(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://api.unsplash.com/photos?page=" + page + "&per_page=" + per
                + "&client_id=" + Net.enc(key);
        if (q.length() > 0) url = "https://api.unsplash.com/search/photos?query=" + Net.enc(q)
                + "&page=" + page + "&per_page=" + per + "&client_id=" + Net.enc(key);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        if (arr == null) arr = root.optJSONArray("data");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject urls = o.optJSONObject("urls");
            if (urls == null) continue;
            String full = urls.optString("full", urls.optString("regular", ""));
            String thumb = urls.optString("small", urls.optString("thumb", full));
            WallpaperItem i = item(d, o.optString("id"), o.optString("description", "Unsplash"),
                    o.optString("user", "Unsplash"), thumb, full, o.optString("links", ""),
                    o.optInt("width"), o.optInt("height"));
            tag(i, "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> pexels(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = q.length() > 0
                ? "https://api.pexels.com/v1/search?query=" + Net.enc(q) + "&page=" + page + "&per_page=" + per
                : "https://api.pexels.com/v1/curated?page=" + page + "&per_page=" + per;
        JSONObject root = Net.json(url, T, "Authorization", key);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("photos");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject src = o.optJSONObject("src");
            if (src == null) continue;
            String full = src.optString("original", src.optString("large2x", ""));
            String thumb = src.optString("medium", src.optString("small", full));
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), o.optString("alt", "Pexels"),
                    o.optString("photographer", "Pexels"), thumb, full, o.optString("url", ""),
                    o.optInt("width"), o.optInt("height"));
            tag(i, "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> pixabay(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://pixabay.com/api/?key=" + Net.enc(key) + "&page=" + page
                + "&per_page=" + Math.min(per, 20) + "&image_type=photo&safesearch=true";
        if (q.length() > 0) url += "&q=" + Net.enc(q);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("hits");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String full = o.optString("largeImageURL", o.optString("webformatURL", ""));
            String thumb = o.optString("previewURL", o.optString("webformatURL", full));
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), o.optString("tags", "Pixabay"),
                    o.optString("user", "Pixabay"), thumb, full, o.optString("pageURL", ""),
                    o.optInt("imageWidth"), o.optInt("imageHeight"));
            tag(i, "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> coverr(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://api.coverr.co/videos?page=" + page + "&per_page=" + per
                + "&query=" + Net.enc(q.length() > 0 ? q : "nature") + "&api_key=" + Net.enc(key);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("hits");
        if (arr == null) arr = root.optJSONArray("videos");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String mp4 = "";
            JSONObject urls = o.optJSONObject("urls");
            if (urls != null) mp4 = urls.optString("mp4", urls.optString("h264", ""));
            JSONArray vids = o.optJSONArray("video_files");
            if (mp4.length() == 0 && vids != null && vids.length() > 0) {
                JSONObject v = vids.optJSONObject(0);
                if (v != null) mp4 = v.optString("link", v.optString("url", ""));
            }
            if (mp4.length() == 0) continue;
            String cover = o.optString("image", o.optString("thumbnail", ""));
            WallpaperItem i = item(d, o.optString("id", String.valueOf(k)), o.optString("title", "Coverr"),
                    "Coverr", cover.length() == 0 ? mp4 : cover, mp4, o.optString("link", ""), 0, 0);
            if (i != null) i.fps = (float) o.optDouble("fps", 0);
            tag(i, "video", "landscape", "nature", cat);
            if (i != null) { i.kind = WallpaperItem.VIDEO; out.add(i); }
        }
        return out;
    }

    private static List<WallpaperItem> pexelsVideo(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = q.length() > 0
                ? "https://api.pexels.com/videos/search?query=" + Net.enc(q) + "&page=" + page + "&per_page=" + per
                : "https://api.pexels.com/videos/popular?page=" + page + "&per_page=" + per;
        JSONObject root = Net.json(url, T, "Authorization", key);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("videos");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONArray files = o.optJSONArray("video_files");
            String mp4 = "";
            int w = 0, h = 0;
            for (int j = 0; files != null && j < files.length(); j++) {
                JSONObject f = files.optJSONObject(j);
                if (f == null) continue;
                if ("mp4".equals(f.optString("file_type")) && (w == 0 || f.optInt("width") <= 1920)) {
                    mp4 = f.optString("link", "");
                    w = f.optInt("width"); h = f.optInt("height");
                }
            }
            if (mp4.length() == 0) continue;
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), "Pexels Video",
                    o.optString("user", "Pexels"), o.optString("image", mp4), mp4, o.optString("url", ""), w, h);
            if (i != null && files != null && files.length() > 0) {
                JSONObject f0 = files.optJSONObject(0);
                if (f0 != null) i.fps = (float) f0.optDouble("fps", 0);
            }
            tag(i, "video", cat);
            if (i != null) { i.kind = WallpaperItem.VIDEO; out.add(i); }
        }
        return out;
    }

    private static List<WallpaperItem> pixabayVideo(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://pixabay.com/api/videos/?key=" + Net.enc(key) + "&page=" + page
                + "&per_page=" + Math.min(per, 20) + "&safesearch=true";
        if (q.length() > 0) url += "&q=" + Net.enc(q);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("hits");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject videos = o.optJSONObject("videos");
            JSONObject medium = videos == null ? null : videos.optJSONObject("medium");
            String mp4 = medium == null ? "" : medium.optString("url", "");
            if (mp4.length() == 0) continue;
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), o.optString("tags", "Pixabay Video"),
                    o.optString("user", "Pixabay"), o.optString("picture_id", ""), mp4,
                    o.optString("pageURL", ""), medium.optInt("width"), medium.optInt("height"));
            if (i != null) i.fps = (float) medium.optDouble("fps", 0);
            tag(i, "video", cat);
            if (i != null) { i.kind = WallpaperItem.VIDEO; out.add(i); }
        }
        return out;
    }

    private static List<WallpaperItem> nekoslife(SourceDef d, String cat) {
        JSONObject o = Net.json("https://nekos.life/api/v2/img/neko", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        String url = o == null ? "" : o.optString("url", "");
        WallpaperItem i = item(d, "nl-" + System.currentTimeMillis(), "nekos.life", "nekos.life",
                url, url, "https://nekos.life/", 0, 0);
        tag(i, "portrait", "anime", "static", cat);
        if (i != null) out.add(i);
        return out;
    }

    private static List<WallpaperItem> randomdog(SourceDef d, String cat) {
        JSONObject o = Net.json("https://random.dog/woof.json", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        String url = o == null ? "" : o.optString("url", "");
        WallpaperItem i = item(d, "rd-" + System.currentTimeMillis(), "RandomDog", "RandomDog",
                url, url, "https://random.dog/", 0, 0);
        if (i != null && (url.endsWith(".mp4") || url.endsWith(".webm"))) {
            i.kind = WallpaperItem.VIDEO;
            tag(i, "video", "pet", cat);
        } else {
            tag(i, "portrait", "pet", "static", "3d", cat);
        }
        if (i != null) out.add(i);
        return out;
    }

    private static List<WallpaperItem> nekosgif(SourceDef d, String cat) {
        JSONObject o = Net.json("https://nekos.life/api/v2/img/ngif", T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        String url = o == null ? "" : o.optString("url", "");
        String nid = "ng-" + System.currentTimeMillis();
        WallpaperItem i = item(d, nid, "Nekos GIF #" + nid, "nekos.life",
                url, url, "https://nekos.life/", 0, 0);
        if (i != null) i.kind = WallpaperItem.GIF;
        tag(i, "gif", "anime", "portrait", cat);
        if (i != null) out.add(i);
        return out;
    }

    private static List<WallpaperItem> inat(SourceDef d, String cat, int page, int per, String query) {
        JSONObject root = Net.json("https://api.inaturalist.org/v1/observations?photos=true&per_page=" + per
                + "&page=" + page, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONArray photos = o.optJSONArray("photos");
            JSONObject p = photos == null ? null : photos.optJSONObject(0);
            if (p == null) continue;
            String url = p.optString("url", "");
            if (url.length() == 0) continue;
            String large = url.replace("/square.", "/large.");
            JSONObject dim = p.optJSONObject("original_dimensions");
            int w = dim == null ? 0 : dim.optInt("width");
            int h = dim == null ? 0 : dim.optInt("height");
            String title = o.optString("species_guess", "iNaturalist");
            String author = strip(p.optString("attribution", "iNaturalist"));
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), title, author, large, large,
                    "https://www.inaturalist.org/observations/" + o.opt("id"), w, h);
            tag(i, "nature", "photo", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> giphy(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = q.length() > 0
                ? "https://api.giphy.com/v1/gifs/search?api_key=" + Net.enc(key) + "&q=" + Net.enc(q) + "&limit=" + per + "&offset=" + ((page - 1) * per)
                : "https://api.giphy.com/v1/gifs/trending?api_key=" + Net.enc(key) + "&limit=" + per + "&offset=" + ((page - 1) * per);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("data");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject images = o.optJSONObject("images");
            JSONObject orig = images == null ? null : images.optJSONObject("original");
            if (orig == null) continue;
            String full = orig.optString("url", "");
            String thumb = orig.optString("url", "");
            JSONObject fixed = images.optJSONObject("fixed_width_small");
            if (fixed != null) thumb = fixed.optString("url", thumb);
            String gtitle = o.optString("title", "");
            if (gtitle.length() == 0) gtitle = "Giphy #" + o.optString("id");
            WallpaperItem i = item(d, o.optString("id"), gtitle, "Giphy",
                    thumb, full, o.optString("url", ""), orig.optInt("width"), orig.optInt("height"));
            tag(i, "gif", "anime", cat);
            if (i != null) { i.kind = WallpaperItem.GIF; out.add(i); }
        }
        return out;
    }

    private static List<WallpaperItem> tenor(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = q.length() > 0
                ? "https://tenor.googleapis.com/v2/search?q=" + Net.enc(q) + "&key=" + Net.enc(key) + "&limit=" + per + "&pos=" + ((page - 1) * per)
                : "https://tenor.googleapis.com/v2/featured?key=" + Net.enc(key) + "&limit=" + per + "&pos=" + ((page - 1) * per);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject media = o.optJSONObject("media_formats");
            if (media == null) continue;
            JSONObject gif = media.optJSONObject("gif");
            if (gif == null) gif = media.optJSONObject("tinygif");
            if (gif == null) continue;
            String ttitle = o.optString("content_description", "");
            if (ttitle.length() == 0) ttitle = "Tenor #" + o.optString("id");
            WallpaperItem i = item(d, o.optString("id"), ttitle,
                    "Tenor", gif.optString("preview", gif.optString("url", "")), gif.optString("url", ""),
                    o.optString("itemurl", ""), gif.optInt("dims", 0), 0);
            tag(i, "gif", "anime", cat);
            if (i != null) { i.kind = WallpaperItem.GIF; out.add(i); }
        }
        return out;
    }

    private static List<WallpaperItem> smithsonian(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://api.si.edu/openaccess/api/v1.0/search?q=" + Net.enc(q.length() > 0 ? q : "art")
                + "&rows=" + per + "&start=" + Math.max(0, (page - 1) * per) + "&api_key=" + Net.enc(key);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONObject response = root.optJSONObject("response");
        JSONArray rows = response == null ? null : response.optJSONArray("rows");
        for (int k = 0; rows != null && k < rows.length() && out.size() < per; k++) {
            JSONObject o = rows.optJSONObject(k);
            if (o == null) continue;
            String id = o.optString("id", String.valueOf(k));
            String title = o.optString("title", "Smithsonian");
            String img = "";
            JSONObject content = o.optJSONObject("content");
            if (content != null) {
                JSONObject ds = content.optJSONObject("descriptiveNonRepeating");
                JSONObject online = ds == null ? null : ds.optJSONObject("online_media");
                JSONArray media = online == null ? null : online.optJSONArray("media");
                JSONObject m = media == null ? null : media.optJSONObject(0);
                if (m != null) img = m.optString("content", "");
            }
            WallpaperItem i = item(d, id, title, "Smithsonian", img, img, "", 0, 0);
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> europeana(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://api.europeana.eu/record/v2/search.json?wskey=" + Net.enc(key)
                + "&query=" + Net.enc(q.length() > 0 ? q : "art") + "&rows=" + per
                + "&start=" + Math.max(1, (page - 1) * per + 1) + "&media=true";
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("items");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            String full = o.optString("edmIsShownBy", "");
            if (full.length() == 0) {
                JSONArray previews = o.optJSONArray("edmPreview");
                if (previews != null && previews.length() > 0) full = previews.optString(0);
            }
            WallpaperItem i = item(d, o.optString("id", String.valueOf(k)), o.optString("title", "Europeana"),
                    o.optString("dcCreator", "Europeana"), full, full, o.optString("guid", ""), 0, 0);
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> harvard(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://api.harvardartmuseums.org/object?apikey=" + Net.enc(key)
                + "&size=" + per + "&page=" + page + "&hasimage=1";
        if (q.length() > 0) url += "&q=" + Net.enc(q);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("records");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONArray images = o.optJSONArray("images");
            JSONObject img = images == null ? null : images.optJSONObject(0);
            String full = img == null ? "" : img.optString("baseimageurl", "");
            if (full.length() == 0) continue;
            WallpaperItem i = item(d, String.valueOf(o.opt("id")), o.optString("title", "Harvard Art Museums"),
                    o.optString("people", "Harvard"), full, full, o.optString("url", ""), 0, 0);
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }

    private static List<WallpaperItem> rijks(SourceDef d, Context c, String cat, int page, int per, String q) {
        String key = d.key(c);
        if (key.length() == 0) return new ArrayList<WallpaperItem>();
        String url = "https://www.rijksmuseum.nl/api/en/collection?key=" + Net.enc(key)
                + "&ps=" + per + "&p=" + page + "&imgonly=true";
        if (q.length() > 0) url += "&q=" + Net.enc(q);
        JSONObject root = Net.json(url, T);
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("artObjects");
        for (int k = 0; arr != null && k < arr.length() && out.size() < per; k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            JSONObject web = o.optJSONObject("webImage");
            String full = web == null ? "" : web.optString("url", "");
            WallpaperItem i = item(d, o.optString("objectNumber", String.valueOf(k)),
                    o.optString("title", "Rijksmuseum"), o.optString("principalOrFirstMaker", "Rijksmuseum"),
                    full, full, o.optString("links", ""), web == null ? 0 : web.optInt("width"),
                    web == null ? 0 : web.optInt("height"));
            tag(i, "landscape", "art", "static", "3d", cat);
            if (i != null) out.add(i);
        }
        return out;
    }
}
