package com.clearblue.furrywall;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 一个公开源。adapter 只决定解析方式，是否可用由本机网络和可选 Key 决定。 */
public final class SourceDef {
    public final String id;
    public final String labelZh;
    public final String labelTw;
    public final String labelEn;
    public final String region; // CN / GLOBAL
    public final String adapter;
    public final String kind;
    public final boolean needsKey;
    public final String keyName;
    public final int pages;
    public final boolean defaultOn;
    public final String[] categories;

    public SourceDef(String id, String zh, String tw, String en, String region, String adapter,
                     String kind, boolean needsKey, String keyName, int pages, boolean defaultOn,
                     String... categories) {
        this.id = id; this.labelZh = zh; this.labelTw = tw; this.labelEn = en;
        this.region = region; this.adapter = adapter; this.kind = kind;
        this.needsKey = needsKey; this.keyName = keyName; this.pages = pages;
        this.defaultOn = defaultOn; this.categories = categories;
    }

    public String label(Context c) {
        int i = LocaleHelper.index(c);
        return i == 2 ? labelEn : i == 1 ? labelTw : labelZh;
    }

    public String key(Context c) {
        return needsKey ? FwPrefs.str(c, "source_key_" + id, "") : "";
    }

    public boolean ready(Context c) {
        return !needsKey || key(c).trim().length() > 0;
    }

    public boolean hasCategory(String cat) {
        if ("all".equals(cat)) return true;
        for (String s : categories) {
            if (s.equals(cat)) return true;
            if ("dynamic".equals(cat) && ("gif".equals(s) || "video".equals(s))) return true;
        }
        return false;
    }

    public List<WallpaperItem> load(Context c, String category, int page, int perPage, String query) {
        try {
            return Adapters.fetch(this, c, category, Math.max(1, page), Math.max(1, perPage), query);
        } catch (Throwable t) {
            return new ArrayList<WallpaperItem>();
        }
    }
}
