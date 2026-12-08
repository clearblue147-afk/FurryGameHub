package com.clearblue.furrywall;

import org.json.JSONObject;

/** 一层自定义图片；透明 PNG 原样保留，angle 是可正负的 3D 最大角度（-5..5）。 */
public final class WallpaperLayer {
    public String path = "";
    public String name = "图层";
    public int order;
    public float angle = 3f;

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("path", path); o.put("name", name); o.put("order", order);
            o.put("angle", (double) angle);
        } catch (Throwable ignored) {}
        return o;
    }

    public static WallpaperLayer fromJson(JSONObject o) {
        if (o == null) return null;
        WallpaperLayer l = new WallpaperLayer();
        l.path = o.optString("path");
        l.name = o.optString("name", "图层");
        l.order = o.optInt("order");
        l.angle = (float) o.optDouble("angle", 3);
        return l;
    }
}
