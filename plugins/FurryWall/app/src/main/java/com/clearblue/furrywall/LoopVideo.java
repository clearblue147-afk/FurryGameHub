package com.clearblue.furrywall;

import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mixkit 免费循环短片索引：解析公开分类页里的真实 720p mp4。
 * 只收录风景、抽象、水面、城市、科技、太空、云、竖向等循环素材，不混入动漫片段。
 */
public final class LoopVideo {
    private static final String[] GROUPS = {
            "https://mixkit.co/free-stock-video/",
            "https://mixkit.co/free-stock-video/nature/",
            "https://mixkit.co/free-stock-video/abstract/",
            "https://mixkit.co/free-stock-video/water/",
            "https://mixkit.co/free-stock-video/city/",
            "https://mixkit.co/free-stock-video/technology/",
            "https://mixkit.co/free-stock-video/space/",
            "https://mixkit.co/free-stock-video/clouds/",
            "https://mixkit.co/free-vertical-videos/"
    };
    private static final Pattern CARD = Pattern.compile(
            "data-item-grid--video-player-item-id-value=\"(\\d+)\"(.*?)(?=data-item-grid--video-player-item-id-value=\"|$)",
            Pattern.DOTALL);
    private static final Pattern VIDEO = Pattern.compile("<video[^>]*src=\"([^\"]+)\"", Pattern.DOTALL);
    private static final Pattern IMG = Pattern.compile("<img[^>]*src=\"([^\"]+)\"[^>]*alt=\"([^\"]*)\"", Pattern.DOTALL);
    private static final Pattern HREF = Pattern.compile("href=\"(/free-stock-video/[^\"]+)\"");

    private static final long CACHE_MS = 10 * 60 * 1000L;
    private static String cachedGroup;
    private static long cachedAt;
    private static List<WallpaperItem> cachedItems = new ArrayList<WallpaperItem>();

    private LoopVideo() {}

    public static List<WallpaperItem> page(SourceDef d, String cat, int page, int per, String query) {
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        int safePage = Math.max(1, page);
        int group;
        int offset;
        String wanted = categoryGroup(cat);
        if (wanted != null) {
            group = groupIndex(wanted);
            offset = (safePage - 1) * Math.max(1, per);
        } else {
            group = (safePage - 1) % GROUPS.length;
            offset = ((safePage - 1) / GROUPS.length) * Math.max(1, per);
        }
        List<WallpaperItem> all = group(d, group);
        if (all.isEmpty()) return out;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = offset; i < all.size() && out.size() < per; i++) {
            WallpaperItem w = all.get(i);
            if (q.length() > 0) {
                String hay = (w.title + " " + w.author + " " + w.tags).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            out.add(w);
        }
        return out;
    }

    private static String categoryGroup(String cat) {
        if ("nature".equals(cat)) return "nature";
        if ("art".equals(cat)) return "abstract";
        if ("water".equals(cat)) return "water";
        if ("city".equals(cat)) return "city";
        if ("space".equals(cat)) return "space";
        if ("clouds".equals(cat)) return "clouds";
        if ("texture".equals(cat)) return "technology";
        return null;
    }

    private static int groupIndex(String needle) {
        for (int i = 0; i < GROUPS.length; i++) {
            if (GROUPS[i].contains("/" + needle + "/") || GROUPS[i].endsWith("/" + needle)) return i;
        }
        return 0;
    }

    private static synchronized List<WallpaperItem> group(SourceDef d, int index) {
        String url = GROUPS[index];
        long now = System.currentTimeMillis();
        if (url.equals(cachedGroup) && now - cachedAt < CACHE_MS && !cachedItems.isEmpty()) {
            return cachedItems;
        }
        String html = Net.get(url, 12000);
        if (html == null || html.length() < 1000) return new ArrayList<WallpaperItem>();
        List<WallpaperItem> list = new ArrayList<WallpaperItem>();
        Matcher m = CARD.matcher(html);
        while (m.find() && list.size() < 40) {
            String id = m.group(1);
            String block = m.group(2);
            Matcher v = VIDEO.matcher(block);
            if (!v.find()) continue;
            String src = decode(v.group(1));
            if (src.length() == 0 || !src.endsWith(".mp4")) continue;
            if (!src.contains("-360.mp4")) continue;
            String high = src.replace("-360.mp4", "-720.mp4");
            Matcher im = IMG.matcher(block);
            String thumb = "";
            String title = "";
            if (im.find()) {
                thumb = decode(im.group(1));
                title = decode(im.group(2));
            }
            if (thumb.length() == 0) thumb = high;
            if (title.length() == 0) title = "Mixkit loop " + id;
            Matcher h = HREF.matcher(block);
            String pageUrl = "https://mixkit.co/free-stock-video/";
            if (h.find()) pageUrl = "https://mixkit.co" + h.group(1);
            boolean vertical = url.contains("vertical");
            WallpaperItem w = new WallpaperItem();
            w.sourceId = d.id; w.sourceName = d.labelZh; w.key = d.id + ":" + id;
            w.title = title; w.author = "Mixkit";
            w.thumbUrl = thumb; w.previewUrl = thumb; w.fullUrl = high;
            w.pageUrl = pageUrl;
            w.width = vertical ? 720 : 1280;
            w.height = vertical ? 1280 : 720;
            w.kind = WallpaperItem.VIDEO;
            w.license = "Mixkit Free License · 可免费使用";
            w.tags.add("video"); w.tags.add("dynamic"); w.tags.add("loop");
            w.tags.add(vertical ? "portrait" : "landscape");
            if (url.contains("nature")) w.tags.add("nature");
            else if (url.contains("abstract")) w.tags.add("art");
            else if (url.contains("water")) { w.tags.add("water"); w.tags.add("nature"); }
            else if (url.contains("city")) w.tags.add("city");
            else if (url.contains("technology")) w.tags.add("texture");
            else if (url.contains("space")) w.tags.add("space");
            else if (url.contains("clouds")) { w.tags.add("clouds"); w.tags.add("nature"); }
            list.add(w);
        }
        cachedGroup = url; cachedAt = now; cachedItems = list;
        return list;
    }

    private static String decode(String s) {
        try { return URLDecoder.decode(s.replace("&amp;", "&"), "UTF-8"); }
        catch (Throwable t) { return s == null ? "" : s.replace("&amp;", "&"); }
    }
}
