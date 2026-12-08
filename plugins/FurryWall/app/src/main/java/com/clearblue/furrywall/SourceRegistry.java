package com.clearblue.furrywall;

import android.content.Context;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 38 个公开源：国内 + 国外；26 个免 Key，12 个可选 Key。 */
public final class SourceRegistry {
    public static final List<SourceDef> ALL = new ArrayList<SourceDef>();

    static {
        // 国内
        add("360", "360 壁纸", "360 壁紙", "360 Wallpapers", "CN", "360", WallpaperItem.IMAGE,
                false, "", 6300, true, "landscape", "nature", "pet", "game", "texture", "4k");
        // 免 Key 国外
        add("safebooru", "Safebooru 动漫", "Safebooru 動漫", "Safebooru Anime", "GLOBAL", "safebooru", WallpaperItem.IMAGE,
                false, "", 12000, true, "anime", "character", "portrait", "landscape");
        add("mixkit", "Mixkit 循环短片", "Mixkit 循環短片", "Mixkit Loops", "GLOBAL", "mixkit", WallpaperItem.VIDEO,
                false, "", 40, true, "video", "dynamic", "loop", "nature", "art", "texture", "city", "space", "clouds", "water");
        add("kitsu", "Kitsu 动漫角色", "Kitsu 動漫角色", "Kitsu Characters", "GLOBAL", "kitsu", WallpaperItem.IMAGE,
                false, "", 11000, true, "anime", "character");
        add("picsum", "Lorem Picsum", "Lorem Picsum", "Lorem Picsum", "GLOBAL", "picsum", WallpaperItem.IMAGE,
                false, "", 50, true, "portrait", "landscape");
        add("nasa", "NASA 图像库", "NASA 圖像庫", "NASA Images", "GLOBAL", "nasa", WallpaperItem.IMAGE,
                false, "", 20, true, "portrait", "landscape", "space", "3d", "nature");
        add("gbif", "GBIF 生物图库", "GBIF 生物圖庫", "GBIF Occurrences", "GLOBAL", "gbif", WallpaperItem.IMAGE,
                false, "", 50, true, "portrait", "landscape", "pet", "nature");
        add("cma", "克利夫兰艺术馆", "克利夫蘭藝術館", "Cleveland Museum", "GLOBAL", "cma", WallpaperItem.IMAGE,
                false, "", 30, true, "portrait", "landscape", "art", "texture");
        add("met", "大都会艺术馆", "大都會藝術館", "The Met", "GLOBAL", "met", WallpaperItem.IMAGE,
                false, "", 40, false, "portrait", "landscape", "art", "texture");
        add("bing", "Bing 每日壁纸", "Bing 每日壁紙", "Bing Daily", "GLOBAL", "bing", WallpaperItem.IMAGE,
                false, "", 1, true, "landscape", "nature");
        add("nekos", "NekosAPI", "NekosAPI", "NekosAPI", "GLOBAL", "nekos", WallpaperItem.IMAGE,
                false, "", 50, true, "portrait", "anime", "pet");
        add("randomfox", "RandomFox", "RandomFox", "RandomFox", "GLOBAL", "randomfox", WallpaperItem.IMAGE,
                false, "", 30, true, "portrait", "landscape", "pet");
        add("catapi", "TheCatAPI", "TheCatAPI", "TheCatAPI", "GLOBAL", "catapi", WallpaperItem.IMAGE,
                false, "", 40, true, "portrait", "landscape", "pet");
        add("dogceo", "Dog CEO", "Dog CEO", "Dog CEO", "GLOBAL", "dogceo", WallpaperItem.IMAGE,
                false, "", 30, true, "portrait", "landscape", "pet");
        add("wikimedia", "Wikimedia Commons", "Wikimedia Commons", "Wikimedia Commons", "GLOBAL", "wikimedia", WallpaperItem.IMAGE,
                false, "", 40, false, "portrait", "landscape", "art", "nature", "space", "texture");
        add("openverse", "Openverse", "Openverse", "Openverse", "GLOBAL", "openverse", WallpaperItem.IMAGE,
                false, "", 30, false, "portrait", "landscape", "art", "nature", "texture");
        add("wallhaven", "Wallhaven", "Wallhaven", "Wallhaven", "GLOBAL", "wallhaven", WallpaperItem.IMAGE,
                false, "", 40, false, "portrait", "landscape", "anime", "nature", "texture");
        add("artic", "芝加哥艺术馆", "芝加哥藝術館", "Art Institute Chicago", "GLOBAL", "artic", WallpaperItem.IMAGE,
                false, "", 30, false, "portrait", "landscape", "art", "texture");
        add("loremflickr", "LoremFlickr", "LoremFlickr", "LoremFlickr", "GLOBAL", "loremflickr", WallpaperItem.IMAGE,
                false, "", 30, true, "portrait", "landscape", "nature", "pet");
        add("waifu", "waifu.pics", "waifu.pics", "waifu.pics", "GLOBAL", "waifu", WallpaperItem.IMAGE,
                false, "", 30, true, "portrait", "anime", "character");
        add("nekosbest", "nekos.best", "nekos.best", "nekos.best", "GLOBAL", "nekosbest", WallpaperItem.IMAGE,
                false, "", 30, true, "portrait", "anime");
        add("nekoslife", "nekos.life", "nekos.life", "nekos.life", "GLOBAL", "nekoslife", WallpaperItem.IMAGE,
                false, "", 20, true, "portrait", "anime");
        add("randomdog", "RandomDog", "RandomDog", "RandomDog", "GLOBAL", "randomdog", WallpaperItem.IMAGE,
                false, "", 20, true, "portrait", "landscape", "pet");
        add("inat", "iNaturalist 观察", "iNaturalist 觀察", "iNaturalist", "GLOBAL", "inat", WallpaperItem.IMAGE,
                false, "", 40, true, "portrait", "landscape", "pet", "nature");
        // 可选 Key
        add("unsplash", "Unsplash", "Unsplash", "Unsplash", "GLOBAL", "unsplash", WallpaperItem.IMAGE,
                true, "Unsplash Access Key", 50, false, "portrait", "landscape", "nature", "city", "texture");
        add("pexels", "Pexels", "Pexels", "Pexels", "GLOBAL", "pexels", WallpaperItem.IMAGE,
                true, "Pexels API Key", 50, false, "portrait", "landscape", "nature", "city", "pet");
        add("pixabay", "Pixabay", "Pixabay", "Pixabay", "GLOBAL", "pixabay", WallpaperItem.IMAGE,
                true, "Pixabay API Key", 50, false, "portrait", "landscape", "nature", "city", "texture");
        add("coverr", "Coverr 视频", "Coverr 影片", "Coverr Video", "GLOBAL", "coverr", WallpaperItem.VIDEO,
                true, "Coverr API Key", 30, false, "landscape", "portrait", "video", "nature", "city");
        add("pexelsvideo", "Pexels 视频", "Pexels 影片", "Pexels Video", "GLOBAL", "pexelsvideo", WallpaperItem.VIDEO,
                true, "Pexels API Key", 40, false, "landscape", "portrait", "video", "nature", "city");
        add("pixabayvideo", "Pixabay 视频", "Pixabay 影片", "Pixabay Video", "GLOBAL", "pixabayvideo", WallpaperItem.VIDEO,
                true, "Pixabay API Key", 40, false, "landscape", "portrait", "video", "nature", "city");
        add("giphy", "Giphy GIF", "Giphy GIF", "Giphy GIF", "GLOBAL", "giphy", WallpaperItem.GIF,
                true, "Giphy API Key", 40, false, "portrait", "landscape", "gif", "anime", "pet");
        add("tenor", "Tenor GIF", "Tenor GIF", "Tenor GIF", "GLOBAL", "tenor", WallpaperItem.GIF,
                true, "Tenor API Key", 40, false, "portrait", "landscape", "gif", "anime", "pet");
        add("smithsonian", "史密森尼", "史密森尼", "Smithsonian", "GLOBAL", "smithsonian", WallpaperItem.IMAGE,
                true, "Smithsonian API Key", 30, false, "portrait", "landscape", "art", "nature");
        add("europeana", "Europeana", "Europeana", "Europeana", "GLOBAL", "europeana", WallpaperItem.IMAGE,
                true, "Europeana API Key", 30, false, "portrait", "landscape", "art", "texture");
        add("harvard", "哈佛艺术馆", "哈佛藝術館", "Harvard Art Museums", "GLOBAL", "harvard", WallpaperItem.IMAGE,
                true, "Harvard API Key", 30, false, "portrait", "landscape", "art", "texture");
        add("rijks", "荷兰国立博物馆", "荷蘭國立博物館", "Rijksmuseum", "GLOBAL", "rijks", WallpaperItem.IMAGE,
                true, "Rijksmuseum API Key", 30, false, "portrait", "landscape", "art", "texture");
    }

    private SourceRegistry() {}

    private static void add(String id, String zh, String tw, String en, String region, String adapter,
                            String kind, boolean needsKey, String keyName, int pages, boolean defaultOn,
                            String... cats) {
        ALL.add(new SourceDef(id, zh, tw, en, region, adapter, kind, needsKey, keyName, pages, defaultOn, cats));
    }

    public static SourceDef find(String id) {
        for (SourceDef d : ALL) if (d.id.equals(id)) return d;
        return null;
    }

    public static Set<String> selected(Context c) {
        Set<String> out = new LinkedHashSet<String>();
        boolean saved = FwPrefs.p(c).contains(FwPrefs.KEY_SOURCES);
        String raw = FwPrefs.str(c, FwPrefs.KEY_SOURCES, "");
        if (!saved) {
            for (SourceDef d : ALL) if (d.defaultOn && d.ready(c)) out.add(d.id);
            return out;
        }
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                String id = a.optString(i);
                if (find(id) != null) out.add(id);
            }
            // 升级后动态分区只保留循环短片；老用户自动补上 Mixkit，不再注入动漫片段源。
            if (!out.contains("mixkit")) out.add("mixkit");
        } catch (Throwable ignored) {
            for (SourceDef d : ALL) if (d.defaultOn && d.ready(c)) out.add(d.id);
        }
        return out;
    }

    public static void saveSelected(Context c, Set<String> ids) {
        JSONArray a = new JSONArray();
        for (String id : ids) a.put(id);
        FwPrefs.set(c, FwPrefs.KEY_SOURCES, a.toString());
    }

    public static List<SourceDef> selectedDefs(Context c) {
        List<SourceDef> out = new ArrayList<SourceDef>();
        for (SourceDef d : ALL) if (selected(c).contains(d.id)) out.add(d);
        return out;
    }

    public static int readyCount(Context c) {
        int n = 0;
        for (SourceDef d : ALL) if (d.ready(c)) n++;
        return n;
    }

    public static List<SourceDef> ordered(Context c) {
        List<SourceDef> out = new ArrayList<SourceDef>(ALL);
        java.util.Collections.sort(out, new java.util.Comparator<SourceDef>() {
            @Override public int compare(SourceDef a, SourceDef b) {
                int x = priority(a.id) - priority(b.id);
                return x != 0 ? x : a.id.compareTo(b.id);
            }
        });
        return out;
    }

    static int priority(String id) {
        if ("safebooru".equals(id)) return 0;
        if ("mixkit".equals(id)) return 1;
        if ("kitsu".equals(id)) return 2;
        if ("360".equals(id)) return 3;
        if ("nekos".equals(id)) return 5;
        if ("nekosbest".equals(id)) return 6;
        if ("nekoslife".equals(id)) return 7;
        if ("nekosgif".equals(id)) return 8;
        if ("waifu".equals(id)) return 9;
        if ("randomfox".equals(id)) return 10;
        return 20;
    }
}
