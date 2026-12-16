package com.clearblue.furrygamehub;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;

/** 素材清单 → 应用内结构化数据（一次性从 assets 载入）。 */
public class DataStore {

    /** 一条访问入口：平台/来源说明 + 地址。一个条目可以有多条（安卓、iOS、官网……）。 */
    public static class Link {
        public String label, url;
    }

    public static class Software {
        public String name, version, pkg, code, size, category, link, desc, iconRes;
        /** 原始链接失效时使用的备用链接；原始 link 不修改。 */
        public String backupLink;
        public String backupLabel;
        /** 版本内置标签：内容分级、Furry/其他、类型、平台、玩法。不可由用户编辑。 */
        public final List<String> tags = new ArrayList<String>();
        public final List<Link> links = new ArrayList<Link>();
        /** windows / ios / android / other；多平台条目每个平台都能命中。 */
        public final List<String> platforms = new ArrayList<String>();
        /** 是否已审：主清单里都是已审，unreviewed.json 里的是待审。 */
        public boolean reviewed = true;
        /** 分级依据，详情页直接展示，避免用户只看到一个结论。 */
        public String ratingNote = "";
        /** 该条目的核查来源链接。 */
        public final List<String> evidence = new ArrayList<String>();
        /** 最近一次新增批次的排序号；0 表示不是本批次新增。 */
        public int addedRank = 0;
        public String addedAt = "";
    }

    public static class AiSite {
        public String name, iconRes, avatarRes, desc;
        public final LinkedHashMap<String, String> fields = new LinkedHashMap<String, String>();
    }

    public static class FurrySite {
        public String name, link, desc, en;
    }

    public static class Work {
        public String name, desc, link, group;
        public final List<String> links = new ArrayList<String>();
    }

    private static DataStore instance;
    private static int loadedLang = -1;
    private static volatile boolean preloading;
    /** 最近一次数据装载失败的说明；为空表示没有失败。 */
    public static volatile String loadError = "";

    public final List<Software> software = new ArrayList<Software>();
    /** 待审条目（先预留，清单随后补进来即可，没有这个文件也不影响启动）。 */
    public final List<Software> pending = new ArrayList<Software>();
    public final List<AiSite> aiSites = new ArrayList<AiSite>();
    public final List<FurrySite> domestic = new ArrayList<FurrySite>();
    public final List<FurrySite> foreign = new ArrayList<FurrySite>();
    public final LinkedHashMap<String, List<String>> warnings = new LinkedHashMap<String, List<String>>();
    public final List<Work> works = new ArrayList<Work>();
    public final List<Work> accounts = new ArrayList<Work>();

    public static synchronized DataStore get(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (instance == null || loadedLang != lang) {
            instance = load(c, lang);
            loadedLang = lang;
        }
        return instance;
    }

    /**
     * 启动时先在后台把 33MB 未审库解析出来，等用户真正打开应用页时不必在主线程等整包解析。
     * 这不是“后台静默加载数据”，只是把同一个只读素材提前读进内存；失败时仍然回退到按需加载。
     */
    public static void preload(final Context c) {
        if (instance != null || preloading) return;
        // Robolectric 里每个测试都会重建 Application，预读线程只会拖慢用例，也没有收益。
        if ("robolectric".equals(Build.FINGERPRINT)) return;
        preloading = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try { get(c.getApplicationContext()); }
                catch (Throwable ignored) {}
                finally { preloading = false; }
            }
        }, "data-preload").start();
    }

    /** 语言切换后清空缓存，下一次读取按新语言重建。 */
    public static synchronized void reset() {
        instance = null;
        loadedLang = -1;
    }

    private static String localized(JSONObject o, String key, int lang) {
        if (lang == 2) {
            String en = str(o, key + "_en");
            if (en != null) return en;
        } else if (lang == 1) {
            String tw = str(o, key + "_tw");
            if (tw != null) return tw;
        }
        return text(o, key);
    }

    /** 已审 + 待审合并后的完整清单，顺序与页面列表一致（详情页按同一套下标取条目）。 */
    private String latestBatchCache = null;

    /** 当前这一批新增条目的批次号（addedAt 最大值）；批次由数据决定，换版不用改代码。 */
    public String latestBatch() {
        if (latestBatchCache == null) {
            String best = "";
            List<Software> list = allApps();
            for (int i = 0; i < list.size(); i++) {
                Software s = list.get(i);
                if (s.addedRank <= 0) continue;
                if (s.addedAt != null && s.addedAt.compareTo(best) > 0) best = s.addedAt;
            }
            latestBatchCache = best;
        }
        return latestBatchCache;
    }

    public List<Software> allApps() {
        List<Software> list = new ArrayList<Software>();
        list.addAll(software);
        list.addAll(pending);
        return list;
    }

    public int furryTotal() {
        return domestic.size() + foreign.size();
    }

    private static String str(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return null;
        String v = o.optString(key, null);
        return (v == null || v.length() == 0) ? null : v;
    }

    private static String text(JSONObject o, String key) {
        String v = str(o, key);
        return v == null ? "" : v;
    }

    /** 读多链接：有 links 数组就用它，只有单个 link 时也收成一条，界面统一按列表走。 */
    private static void readLinks(JSONObject o, Software s, int lang) {
        try {
            JSONArray arr = o.optJSONArray("links");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject l = arr.optJSONObject(i);
                    if (l == null) continue;
                    String url = str(l, "url");
                    if (url == null) continue;
                    Link one = new Link();
                    one.url = url;
                    one.label = localized(l, "label", lang);
                    s.links.add(one);
                }
            }
        } catch (Exception ignored) {
        }
        if (s.links.isEmpty() && s.link != null && s.link.length() > 0) {
            Link one = new Link();
            one.url = s.link;
            one.label = "";
            s.links.add(one);
        }
    }

    /** 读取内置标签；没有标签的旧数据至少补一个 other，保证筛选不会把它漏掉。 */
    private static void readTags(JSONObject o, Software s) {
        try {
            JSONArray a = o.optJSONArray("tags");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    String v = a.optString(i, "").trim();
                    if (v.length() > 0 && !s.tags.contains(v)) s.tags.add(v);
                }
            }
        } catch (Exception ignored) {
        }
        if (s.tags.isEmpty()) s.tags.add("other");
    }

    private static void readExtras(JSONObject o, Software s) {
        s.backupLink = text(o, "backupLink");
        s.backupLabel = text(o, "backupLabel");
        s.ratingNote = text(o, "ratingNote");
        s.addedRank = o.optInt("addedRank", 0);
        s.addedAt = text(o, "addedAt");
        try {
            JSONArray a = o.optJSONArray("evidence");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    String v = a.optString(i, "").trim();
                    if (v.length() > 0 && !s.evidence.contains(v)) s.evidence.add(v);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void readPlatforms(JSONObject o, Software s) {
        try {
            JSONArray a = o.optJSONArray("platforms");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    String v = a.optString(i, "").trim().toLowerCase(java.util.Locale.ROOT);
                    if (v.length() > 0 && !s.platforms.contains(v)) s.platforms.add(v);
                }
            }
        } catch (Exception ignored) {
        }
        if (s.platforms.isEmpty()) s.platforms.add("other");
    }

    private static String readAsset(Context c, String name) throws Exception {
        InputStream is = c.getAssets().open(name);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        is.close();
        return new String(bos.toByteArray(), "UTF-8");
    }

    private static void dataFail(String asset, Throwable t) {
        String msg = asset + ": " + (t == null ? "unknown" : t.getClass().getSimpleName()
                + " " + (t.getMessage() == null ? "" : t.getMessage()));
        loadError = msg;
        try { AppLog.add("DATA", msg); } catch (Throwable ignored) {}
    }

    private static DataStore load(Context c, int lang) {
        loadError = "";
        DataStore d = new DataStore();
        try {
            JSONArray arr = new JSONArray(readAsset(c, "software.json"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Software s = new Software();
                s.name = text(o, "name");
                s.version = text(o, "version");
                s.pkg = text(o, "package");
                s.code = text(o, "code");
                s.size = text(o, "size");
                s.category = text(o, "category");
                s.link = text(o, "link");
                s.desc = localized(o, "desc", lang);
                s.iconRes = str(o, "iconRes");
                s.reviewed = o.optBoolean("reviewed", true);
                readTags(o, s);
                readPlatforms(o, s);
                readLinks(o, s, lang);
                readExtras(o, s);
                d.software.add(s);
            }
        } catch (Throwable t) {
            dataFail("software.json", t);
        }
        try {
            JSONArray arr = new JSONArray(readAsset(c, "unreviewed.json"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Software s = new Software();
                s.name = text(o, "name");
                s.version = text(o, "version");
                s.pkg = text(o, "package");
                s.code = text(o, "code");
                s.size = text(o, "size");
                s.category = text(o, "category");
                s.link = text(o, "link");
                s.desc = localized(o, "desc", lang);
                s.iconRes = str(o, "iconRes");
                s.reviewed = false;
                readTags(o, s);
                readPlatforms(o, s);
                readLinks(o, s, lang);
                readExtras(o, s);
                d.pending.add(s);
            }
        } catch (Throwable t) {
            dataFail("unreviewed.json", t);
        }
        try {
            JSONArray arr = new JSONArray(readAsset(c, "aisites.json"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                AiSite a = new AiSite();
                a.name = text(o, "name");
                a.iconRes = str(o, "iconRes");
                a.avatarRes = str(o, "avatarRes");
                a.desc = localized(o, "desc", lang);
                JSONObject f = o.optJSONObject("fields");
                if (f != null) {
                    Iterator<String> it = f.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        a.fields.put(k, f.optString(k, ""));
                    }
                }
                d.aiSites.add(a);
            }
        } catch (Throwable t) {
            dataFail("aisites.json", t);
        }
        try {
            JSONObject o = new JSONObject(readAsset(c, "furry.json"));
            JSONArray dom = o.optJSONArray("domestic");
            if (dom != null) {
                for (int i = 0; i < dom.length(); i++) {
                    JSONObject t = dom.getJSONObject(i);
                    FurrySite f = new FurrySite();
                    f.name = text(t, "name");
                    f.link = text(t, "link");
                    f.desc = localized(t, "desc", lang);
                    f.en = text(t, "en");
                    d.domestic.add(f);
                }
            }
            JSONArray fo = o.optJSONArray("foreign");
            if (fo != null) {
                for (int i = 0; i < fo.length(); i++) {
                    JSONObject t = fo.getJSONObject(i);
                    FurrySite f = new FurrySite();
                    f.name = text(t, "name");
                    f.link = text(t, "link");
                    f.desc = localized(t, "desc", lang);
                    f.en = text(t, "en");
                    d.foreign.add(f);
                }
            }
            JSONObject w = o.optJSONObject(lang == 2 ? "warnings_en" : lang == 1 ? "warnings_tw" : "warnings");
            if (w != null) {
                Iterator<String> it = w.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    JSONArray seg = w.optJSONArray(k);
                    List<String> lines = new ArrayList<String>();
                    if (seg != null) {
                        for (int i = 0; i < seg.length(); i++) lines.add(seg.optString(i, ""));
                    }
                    d.warnings.put(k, lines);
                }
            }
        } catch (Throwable t) {
            dataFail("furry.json", t);
        }
        try {
            JSONObject o = new JSONObject(readAsset(c, "about.json"));
            JSONArray ws = o.optJSONArray("works");
            if (ws != null) {
                for (int i = 0; i < ws.length(); i++) d.works.add(work(ws.getJSONObject(i), lang));
            }
            JSONArray as = o.optJSONArray("accounts");
            if (as != null) {
                for (int i = 0; i < as.length(); i++) d.accounts.add(work(as.getJSONObject(i), lang));
            }
        } catch (Throwable t) {
            dataFail("about.json", t);
        }
        return d;
    }

    private static Work work(JSONObject o, int lang) {
        Work w = new Work();
        w.name = text(o, "name");
        w.desc = localized(o, "desc", lang);
        w.link = text(o, "link");
        w.group = text(o, "group");
        JSONArray ls = o.optJSONArray("links");
        if (ls != null) {
            for (int i = 0; i < ls.length(); i++) {
                String v = ls.optString(i, "");
                if (v.length() > 0) w.links.add(v);
            }
        }
        return w;
    }
}