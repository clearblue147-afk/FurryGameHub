package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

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
        /** 数据库主键；0 表示不是来自库里的临时对象。 */
        public long id;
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
        public String name, iconRes, desc;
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

    /** AppDb 需要的 Context（只读库，不含界面引用，不会泄漏 Activity）。 */
    private Context cachedContext;

    public final List<Software> software = new ArrayList<Software>();
    /** 待审条目（先预留，清单随后补进来即可，没有这个文件也不影响启动）。 */
    public final List<Software> pending = new ArrayList<Software>();
    /** Google Play VPN 专区条目，同时并入 pending，保证详情页下标与全库一致。 */
    public final List<Software> vpn = new ArrayList<Software>();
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
                /* 首次启动要把 60MB 的 apps.db 从 assets 拷到私有目录，放在这个后台线程里做完，
                   免得用户点进应用页时在主线程卡住。 */
                try { AppDb.get(c.getApplicationContext()); }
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
        if (latestBatchCache == null) latestBatchCache = db().stats().latestBatch;
        return latestBatchCache;
    }

    /** 库里的条目总数（已审 + 未审 + VPN 专区）。 */
    public int appTotal() { return db().stats().total; }

    public int reviewedCount() { return db().stats().reviewed; }

    public int pendingCount() { return db().stats().pending; }

    public AppDb db() { return AppDb.get(cachedContext); }

    /**
     * 兼容旧调用：流式把全库读成列表。8 万条规模下这会占几十 MB，
     * 新代码请改用 AppDb.page()/quick()/each()，只有确实需要全量遍历的地方才用它。
     */
    public List<Software> allApps() {
        final List<Software> list = new ArrayList<Software>();
        db().each(new AppDb.RowVisitor() {
            @Override public void visit(Software s) { list.add(s); }
        });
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
        d.cachedContext = c.getApplicationContext();
        /* 应用条目已迁到 assets/data/library/core.db（SQLite），这里不再解析 33MB 的 JSON：
           全量 JSONArray 在 8 万条规模下会直接 OOM，页面改用 AppDb 分页查询。 */
        /* VPN 专区同样并入 apps 表（audit_vpn=1），不再单独维护一份 JSON 列表。 */
        try {
            JSONArray arr = new JSONArray(readAsset(c, "catalog/ai-sites.json"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                AiSite a = new AiSite();
                a.name = text(o, "name");
                a.iconRes = str(o, "iconRes");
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
            dataFail("catalog/ai-sites.json", t);
        }
        try {
            JSONObject o = new JSONObject(readAsset(c, "catalog/furry-sites.json"));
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
            dataFail("catalog/furry-sites.json", t);
        }
        try {
            JSONObject o = new JSONObject(readAsset(c, "catalog/about.json"));
            JSONArray ws = o.optJSONArray("works");
            if (ws != null) {
                for (int i = 0; i < ws.length(); i++) d.works.add(work(ws.getJSONObject(i), lang));
            }
            JSONArray as = o.optJSONArray("accounts");
            if (as != null) {
                for (int i = 0; i < as.length(); i++) d.accounts.add(work(as.getJSONObject(i), lang));
            }
        } catch (Throwable t) {
            dataFail("catalog/about.json", t);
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