package com.clearblue.furrygamehub.wallpaper;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.util.LruCache;
import android.widget.ImageView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 免 Key 的公开壁纸源，按分类分页。
 *
 * 精选：Lorem Picsum（Unsplash）约 1000 张；其余分类全部使用 360 壁纸公开接口，均为真实摄影/壁纸图片。
 * 风景 / 萌宠 / 动漫 / 游戏 / 小清新 / 汽车 / 影视 / 纹理 / 4K：360 壁纸公开分类接口，合计约 7 万张。
 * 所有列表都按每页 20 张请求，只在用户点击时下载到本机。
 */
public final class OnlineWallpapers {
    static final int PAGE_SIZE = 20;

    private static final String KIND_PICSUM = "picsum";
    private static final String KIND_360 = "360";
    private static final String KIND_GBIF = "gbif";
    private static final String KIND_NASA = "nasa";
    private static final String KIND_CMA = "cma";
    private static final String KIND_NEKOS = "nekos";

    static final class Category {
        final String id;
        final int labelRes;
        final String kind;
        final String arg;
        final int pages;
        Category(String id, int labelRes, String kind, String arg, int pages) {
            this.id = id;
            this.labelRes = labelRes;
            this.kind = kind;
            this.arg = arg;
            this.pages = pages;
        }
    }

    static final Category[] CATEGORIES = {
            new Category("featured", R.string.wallpaper_cat_featured, KIND_PICSUM, "", 50),
            new Category("landscape", R.string.wallpaper_cat_landscape, KIND_360, "9", 500),
            new Category("pet", R.string.wallpaper_cat_pet, KIND_360, "14", 458),
            new Category("anime", R.string.wallpaper_cat_anime, KIND_360, "26", 500),
            new Category("game", R.string.wallpaper_cat_game, KIND_360, "5", 500),
            new Category("fresh", R.string.wallpaper_cat_fresh, KIND_360, "15", 500),
            new Category("car", R.string.wallpaper_cat_car, KIND_360, "12", 500),
            new Category("movie", R.string.wallpaper_cat_movie, KIND_360, "7", 464),
            new Category("texture", R.string.wallpaper_cat_texture, KIND_360, "32", 7),
            new Category("4k", R.string.wallpaper_cat_4k, KIND_360, "36", 178)
    };

    private static final String W360_LIST = "http://wallpaper.apc.360.cn/index.php"
            + "?c=WallPaper&a=getAppsByCategory&cid=%s&start=%d&count=20";
    private static final String PICSUM_LIST = "https://picsum.photos/v2/list?page=%d&limit=20";
    private static final String PICSUM_IMAGE = "https://picsum.photos/id/%s/1080/1920";
    private static final String PICSUM_ALT = "https://picsum.photos/id/%s/1200/2133";
    private static final String PICSUM_THUMB = "https://picsum.photos/id/%s/300/500";
    private static final String GBIF_LIST = "https://api.gbif.org/v1/occurrence/search"
            + "?mediaType=StillImage&basisOfRecord=HUMAN_OBSERVATION"
            + "&taxonKey=%s&limit=20&offset=%d";
    private static final String NASA_LIST = "https://images-api.nasa.gov/search"
            + "?q=%s&media_type=image&page=%d&page_size=20";
    private static final String CMA_LIST = "https://openaccess-api.clevelandart.org/api/artworks"
            + "?limit=20&skip=%d&has_image=1";
    private static final String NEKOS_LIST = "https://api.nekosapi.com/v4/images"
            + "?page=%d&limit=20&rating=safe";

    private static final String[] NASA_QUERIES = {"space", "earth", "mars", "moon", "astronaut"};

    private static final Map<String, List<Item>> PAGE_CACHE = new HashMap<String, List<Item>>();

    private static final ExecutorService PREFETCH_POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "fgh-online-prefetch");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "fgh-online-wallpaper");
        t.setDaemon(true);
        return t;
    });
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(24 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap value) {
                    return value == null ? 0 : value.getByteCount();
                }
            };

    static final class Item {
        final String id;
        final String author;
        /** 原图 / 下载地址。 */
        final String source;
        /** 列表缩略图，优先小图。 */
        final String thumb;
        /** 大图预览地址，通常比原图小。 */
        final String preview;
        /** 作品页或媒体详情页，用于追溯来源。 */
        final String page;
        Item(String id, String author, String source, String thumb, String preview, String page) {
            this.id = id;
            this.author = author;
            this.source = source;
            this.thumb = thumb;
            this.preview = preview;
            this.page = page;
        }
    }

    private OnlineWallpapers() {}

    static Category defaultCategory() {
        return CATEGORIES[0];
    }

    /** 已缓存的整页；没有缓存时返回 null。 */
    static List<Item> cachedPage(Category category, int page) {
        Category cat = category == null ? CATEGORIES[0] : category;
        int p = Math.max(1, Math.min(cat.pages, page));
        synchronized (PAGE_CACHE) {
            List<Item> cached = PAGE_CACHE.get(cat.id + ":" + p);
            return cached == null ? null : new ArrayList<>(cached);
        }
    }

    /** 后台预取相邻页，让连续翻页不必等网络。 */
    static void prefetch(final Category category, final int page) {
        final Category cat = category == null ? CATEGORIES[0] : category;
        final int p = Math.max(1, Math.min(cat.pages, page));
        if (cachedPage(cat, p) != null) return;
        PREFETCH_POOL.execute(new Runnable() {
            @Override public void run() { loadPage(cat, p); }
        });
    }

    static List<Item> loadPage(Category category, int page) {
        Category cat = category == null ? CATEGORIES[0] : category;
        int p = Math.max(1, Math.min(cat.pages, page));
        String key = cat.id + ":" + p;
        synchronized (PAGE_CACHE) {
            List<Item> cached = PAGE_CACHE.get(key);
            if (cached != null) return new ArrayList<>(cached);
        }
        List<Item> out;
        switch (cat.kind) {
            case KIND_360: out = load360(cat.arg, p); break;
            case KIND_GBIF: out = loadGbif(cat.arg, p); break;
            case KIND_NASA: out = loadNasa(p); break;
            case KIND_CMA: out = loadCma(cat.arg, p); break;
            case KIND_NEKOS: out = loadNekos(p); break;
            default: out = loadPicsum(p); break;
        }
        if (!out.isEmpty()) {
            synchronized (PAGE_CACHE) { PAGE_CACHE.put(key, new ArrayList<>(out)); }
        }
        return out;
    }

    private static List<Item> load360(String cid, int p) {
        List<Item> out = new ArrayList<>();
        String url = String.format(java.util.Locale.US, W360_LIST, enc(cid), Math.max(0, (p - 1) * PAGE_SIZE));
        JSONObject root = jsonObject(get(url, 2 * 1024 * 1024));
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) return out;
        for (int i = 0; i < arr.length() && out.size() < PAGE_SIZE; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            String full = https(o.optString("img_1600_900", ""));
            if (full.length() == 0) full = https(o.optString("url", ""));
            String thumb = https(o.optString("url_thumb", ""));
            if (thumb.length() == 0) thumb = https(o.optString("img_1024_768", ""));
            String preview = https(o.optString("img_1440_900", ""));
            if (preview.length() == 0) preview = full;
            if (full.length() == 0 || id.length() == 0) continue;
            String author = o.optString("utag", "");
            if (author.length() == 0) author = "360壁纸";
            out.add(new Item("360:" + id, author, full, thumb.length() == 0 ? full : thumb,
                    preview, "https://wallpaper.360.cn/"));
        }
        return out;
    }

    private static String https(String url) {
        if (url == null) return "";
        if (url.startsWith("http://")) return "https://" + url.substring(7);
        return url;
    }

    private static List<Item> loadPicsum(int p) {
        List<Item> out = new ArrayList<>();
        JSONArray arr = jsonArray(get(String.format(java.util.Locale.US, PICSUM_LIST, p), 2 * 1024 * 1024));
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String raw = String.valueOf(o.opt("id"));
            if (raw.length() == 0 || "null".equals(raw)) continue;
            String author = o.optString("author", "Lorem Picsum");
            String source = o.optString("download_url", "");
            String full = String.format(java.util.Locale.US, PICSUM_IMAGE, raw);
            String thumb = String.format(java.util.Locale.US, PICSUM_THUMB, raw);
            out.add(new Item("picsum:" + raw, author, full, thumb, full,
                    "https://picsum.photos/id/" + raw));
        }
        return out;
    }

    private static List<Item> loadGbif(String taxon, int p) {
        List<Item> out = new ArrayList<>();
        int offset = Math.max(0, (p - 1) * PAGE_SIZE);
        String url = String.format(java.util.Locale.US, GBIF_LIST, enc(taxon), offset);
        JSONObject root = jsonObject(get(url, 4 * 1024 * 1024));
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("results");
        if (arr == null) return out;
        for (int i = 0; i < arr.length() && out.size() < PAGE_SIZE; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            JSONArray media = o.optJSONArray("media");
            String image = "";
            String credit = "";
            String page = "";
            for (int j = 0; media != null && j < media.length(); j++) {
                JSONObject m = media.optJSONObject(j);
                if (m == null) continue;
                String format = m.optString("format", "");
                String ref = m.optString("identifier", "");
                if (ref.length() == 0) continue;
                if (format.length() > 0 && !format.startsWith("image")) continue;
                image = ref;
                credit = m.optString("creator", "");
                page = m.optString("references", ref);
                break;
            }
            if (image.length() == 0) continue;
            if (image.startsWith("http://")) image = "https://" + image.substring(7);
            if (page.startsWith("http://")) page = "https://" + page.substring(7);
            String author = credit.length() == 0
                    ? o.optString("scientificName", "GBIF") : stripTags(credit);
            String id = String.valueOf(o.opt("key")) + ":" + out.size();
            String thumb = thumbFor(image);
            String preview = previewFor(image);
            out.add(new Item("gbif:" + id, author, image, thumb, preview, page));
        }
        return out;
    }

    private static List<Item> loadNasa(int p) {
        int per = 500;
        int index = Math.min(NASA_QUERIES.length - 1, (p - 1) / per);
        int local = ((p - 1) % per) + 1;
        String q = NASA_QUERIES[index];
        List<Item> out = new ArrayList<>();
        JSONObject root = jsonObject(get(String.format(java.util.Locale.US, NASA_LIST,
                enc(q), local), 6 * 1024 * 1024));
        if (root == null) return out;
        JSONObject collection = root.optJSONObject("collection");
        if (collection == null) return out;
        JSONArray arr = collection.optJSONArray("items");
        if (arr == null) return out;
        for (int i = 0; i < arr.length() && out.size() < PAGE_SIZE; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            JSONArray data = o.optJSONArray("data");
            JSONObject meta = data == null ? null : data.optJSONObject(0);
            if (meta == null) continue;
            String nasaId = meta.optString("nasa_id", "");
            String title = meta.optString("title", "NASA");
            String center = meta.optString("center", "NASA");
            String page = "https://images.nasa.gov/details/" + nasaId;
            JSONArray links = o.optJSONArray("links");
            String orig = null, medium = null, small = null, thumb = null;
            for (int j = 0; links != null && j < links.length(); j++) {
                JSONObject link = links.optJSONObject(j);
                String href = link == null ? "" : link.optString("href", "");
                if (href.length() == 0) continue;
                if (href.contains("~orig.")) orig = href;
                else if (href.contains("~medium.")) medium = href;
                else if (href.contains("~small.")) small = href;
                else if (href.contains("~thumb.")) thumb = href;
                else if (medium == null) medium = href;
            }
            String preview = previewForNasa(medium, small);
            if (preview == null) preview = orig;
            if (preview == null) continue;
            if (thumb == null) thumb = small != null ? small : preview;
            String full = orig != null ? orig : preview;
            String id = nasaId.length() == 0 ? preview : nasaId;
            out.add(new Item("nasa:" + id, center.length() == 0 ? title : center,
                    full, thumb, preview, page));
        }
        return out;
    }

    private static List<Item> loadCma(String department, int p) {
        List<Item> out = new ArrayList<>();
        String dep = department == null ? "" : department;
        String url = String.format(java.util.Locale.US, CMA_LIST, Math.max(0, (p - 1) * PAGE_SIZE));
        if (dep.length() > 0) url += "&department=" + enc(dep);
        JSONObject root = jsonObject(get(url, 8 * 1024 * 1024));
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) return out;
        for (int i = 0; i < arr.length() && out.size() < PAGE_SIZE; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            JSONObject images = o.optJSONObject("images");
            JSONObject web = images == null ? null : images.optJSONObject("web");
            JSONObject print = images == null ? null : images.optJSONObject("print");
            String thumb = web == null ? "" : web.optString("url", "");
            String full = print == null ? "" : print.optString("url", "");
            if (thumb.length() == 0 && full.length() == 0) continue;
            if (full.length() == 0) full = thumb;
            if (thumb.length() == 0) thumb = full;
            String id = String.valueOf(o.opt("id"));
            String author = "Cleveland Museum of Art";
            JSONArray creators = o.optJSONArray("creators");
            if (creators != null && creators.length() > 0) {
                JSONObject creator = creators.optJSONObject(0);
                if (creator != null) {
                    String d = creator.optString("description", "");
                    if (d.length() > 0) author = stripTags(d);
                }
            }
            String page = "https://www.clevelandart.org/art/"
                    + o.optString("accession_number", id);
            out.add(new Item("cma:" + id, author, full, thumb, thumb, page));
        }
        return out;
    }

    private static List<Item> loadNekos(int p) {
        List<Item> out = new ArrayList<>();
        JSONObject root = jsonObject(get(String.format(java.util.Locale.US, NEKOS_LIST, p), 4 * 1024 * 1024));
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("items");
        if (arr == null) return out;
        for (int i = 0; i < arr.length() && out.size() < PAGE_SIZE; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (!"safe".equalsIgnoreCase(o.optString("rating", ""))) continue;
            String url = o.optString("url", "");
            if (url.length() == 0) continue;
            String author = o.optString("artist_name", "NekosAPI");
            if (author.length() == 0) author = "NekosAPI";
            String id = String.valueOf(o.opt("id"));
            String page = o.optString("source_url", "");
            out.add(new Item("nekos:" + id, author, url, url, url, page));
        }
        return out;
    }

    static boolean download(Context c, Item item) {
        if (item == null) return false;
        String[] urls = new String[]{item.source, downloadFallback(item), item.preview, item.thumb};
        for (String url : urls) {
            if (url == null || url.length() == 0) continue;
            Bitmap bmp = loadImage(url, 1800);
            if (bmp != null) {
                boolean ok = WallpaperStore.saveOnline(c, item.id, item.author, item.source, bmp);
                if (ok) return true;
                bmp.recycle();
            }
        }
        return false;
    }

    static Bitmap loadPreview(Item item) {
        if (item == null) return null;
        String[] urls = new String[]{item.preview, item.source, downloadFallback(item), item.thumb};
        for (String url : urls) {
            if (url == null || url.length() == 0) continue;
            Bitmap bmp = loadImage(url, 1600);
            if (bmp != null) return bmp;
        }
        return null;
    }

    static void loadThumb(final ImageView view, final Item item) {
        if (view == null || item == null) return;
        final String tag = item.id;
        view.setTag(tag);
        Bitmap cached = CACHE.get(tag);
        if (cached != null && !cached.isRecycled()) {
            view.setImageBitmap(cached);
            return;
        }
        POOL.execute(new Runnable() {
            @Override public void run() {
                String url = item.thumb != null && item.thumb.length() > 0
                        ? item.thumb : item.preview;
                final Bitmap bmp = loadImage(url, 600);
                if (bmp == null) return;
                CACHE.put(tag, bmp);
                view.post(new Runnable() {
                    @Override public void run() {
                        if (tag.equals(view.getTag()) && view.isAttachedToWindow()) {
                            view.setImageBitmap(bmp);
                        }
                    }
                });
            }
        });
    }

    private static String previewForNasa(String medium, String small) {
        if (medium != null && medium.length() > 0) return medium;
        return small;
    }

    private static String thumbFor(String url) {
        if (url.contains("inaturalist") && url.contains("/original.")) {
            return url.replace("/original.", "/square.");
        }
        return url;
    }

    private static String previewFor(String url) {
        if (url.contains("inaturalist") && url.contains("/original.")) {
            return url.replace("/original.", "/large.");
        }
        return url;
    }

    private static String downloadFallback(Item item) {
        if (item.id != null && item.id.startsWith("picsum:")) {
            String raw = item.id.substring("picsum:".length());
            return String.format(java.util.Locale.US, PICSUM_ALT, raw);
        }
        return item.source;
    }

    private static Bitmap loadImage(String url, int maxSide) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = open(url);
            in = new BufferedInputStream(conn.getInputStream());
            byte[] bytes = readBytes(in, 16 * 1024 * 1024);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            int sample = 1;
            int side = Math.max(bounds.outWidth, bounds.outHeight);
            while (side / sample > maxSide * 2 && sample < 16) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        } catch (Throwable t) {
            return null;
        } finally {
            close(in, conn);
        }
    }

    private static HttpURLConnection open(String url) throws Exception {
        return open(url, 28000);
    }

    private static HttpURLConnection open(String url, int readTimeout) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(readTimeout);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "FurryGameHub/1.2 (Android; public-wallpaper)");
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("Accept-Encoding", "identity");
        c.connect();
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            c.disconnect();
            throw new IllegalStateException("HTTP " + code);
        }
        return c;
    }

    private static String get(String url, int max) {
        HttpURLConnection c = null;
        InputStream in = null;
        try {
            c = open(url, 45000);
            in = new BufferedInputStream(c.getInputStream());
            return read(in, max);
        } catch (Throwable t) {
            return "";
        } finally {
            close(in, c);
        }
    }

    private static JSONArray jsonArray(String body) {
        try { return new JSONArray(body); } catch (Throwable t) { return null; }
    }

    private static JSONObject jsonObject(String body) {
        try { return new JSONObject(body); } catch (Throwable t) { return null; }
    }

    private static String read(InputStream in, int max) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > max) throw new IllegalStateException("response too large");
        }
        return out.toString("UTF-8");
    }

    private static byte[] readBytes(InputStream in, int max) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > max) throw new IllegalStateException("image too large");
        }
        return out.toByteArray();
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (Throwable t) { return ""; }
    }

    private static String stripTags(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", "").replace("&amp;", "&").trim();
    }

    private static void close(InputStream in, HttpURLConnection c) {
        try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "OnlineWallpapers"); }
        try { if (c != null) c.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "OnlineWallpapers"); }
    }
}
