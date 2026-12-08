package com.clearblue.furrywall;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 一条真实公开图源作品；localPath 非空表示本机上传/下载。 */
public final class WallpaperItem {
    public static final String IMAGE = "image";
    public static final String VIDEO = "video";
    public static final String GIF = "gif";

    public String key;
    public String sourceId;
    public String sourceName;
    public String title;
    public String author;
    public String pageUrl;
    public String thumbUrl;
    public String fullUrl;
    public String previewUrl;
    public String localPath;
    public String kind = IMAGE;
    public int width;
    public int height;
    public float fps;
    public long durationMs;
    public String license;
    public boolean depth;
    public boolean motion;
    public final List<String> tags = new ArrayList<String>();
    public final List<WallpaperLayer> layers = new ArrayList<WallpaperLayer>();

    public boolean hasLayers() { return layers != null && layers.size() > 0; }

    public boolean isVideo() { return VIDEO.equals(kind); }
    public boolean isGif() { return GIF.equals(kind); }
    public boolean isLocal() { return localPath != null && localPath.length() > 0; }

    /** 同一张图/同一个视频的稳定身份，用于跨页、跨源去重；避免换一个 key 又占一格。 */
    public String identity() {
        if (isLocal()) return "local:" + localPath;
        String u = fullUrl != null && fullUrl.length() > 0 ? fullUrl
                : (thumbUrl != null ? thumbUrl : previewUrl);
        if (u == null) u = "";
        u = u.trim();
        if (u.length() == 0) return "key:" + (key == null ? "" : key);
        if (!isVideo()) {
            int q = u.indexOf('?');
            if (q >= 0) u = u.substring(0, q);
            int h = u.indexOf('#');
            if (h >= 0) u = u.substring(0, h);
        }
        return u;
    }

    public boolean portrait() {
        if (height > 0) return height >= width;
        return tags.contains("portrait");
    }

    public String orientationLabel() {
        if (tags.contains("portrait")) return "竖屏";
        if (tags.contains("landscape")) return "横屏";
        return portrait() ? "竖屏" : "横屏";
    }

    public String resolutionLabel() {
        if (width <= 0 || height <= 0) return "原始";
        return Math.min(width, height) + "×" + Math.max(width, height);
    }

    public String fpsLabel() {
        return fps > 0 ? (Math.round(fps) + " fps") : "原帧率";
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("key", key); o.put("sourceId", sourceId); o.put("sourceName", sourceName);
            o.put("title", title); o.put("author", author); o.put("pageUrl", pageUrl);
            o.put("thumbUrl", thumbUrl); o.put("fullUrl", fullUrl); o.put("previewUrl", previewUrl);
            o.put("localPath", localPath); o.put("kind", kind);
            o.put("width", width); o.put("height", height);
            o.put("fps", (double) fps); o.put("durationMs", durationMs);
            o.put("license", license); o.put("depth", depth); o.put("motion", motion);
            o.put("tags", new JSONArray(tags));
            JSONArray la = new JSONArray();
            for (WallpaperLayer l : layers) if (l != null) la.put(l.toJson());
            o.put("layers", la);
        } catch (Throwable ignored) {}
        return o;
    }

    public static WallpaperItem fromJson(JSONObject o) {
        if (o == null) return null;
        WallpaperItem w = new WallpaperItem();
        w.key = o.optString("key");
        w.sourceId = o.optString("sourceId");
        w.sourceName = o.optString("sourceName");
        w.title = o.optString("title");
        w.author = o.optString("author");
        w.pageUrl = o.optString("pageUrl");
        w.thumbUrl = o.optString("thumbUrl");
        w.fullUrl = o.optString("fullUrl");
        w.previewUrl = o.optString("previewUrl");
        w.localPath = o.optString("localPath", "");
        w.kind = o.optString("kind", IMAGE);
        w.width = o.optInt("width");
        w.height = o.optInt("height");
        w.fps = (float) o.optDouble("fps", 0);
        w.durationMs = o.optLong("durationMs");
        w.license = o.optString("license");
        w.depth = o.optBoolean("depth"); w.motion = o.optBoolean("motion");
        JSONArray a = o.optJSONArray("tags");
        if (a != null) for (int i = 0; i < a.length(); i++) w.tags.add(a.optString(i));
        JSONArray la = o.optJSONArray("layers");
        if (la != null) for (int i = 0; i < la.length(); i++) {
            WallpaperLayer l = WallpaperLayer.fromJson(la.optJSONObject(i));
            if (l != null && l.path != null && l.path.length() > 0) w.layers.add(l);
        }
        return w.key.length() == 0 ? null : w;
    }
}
