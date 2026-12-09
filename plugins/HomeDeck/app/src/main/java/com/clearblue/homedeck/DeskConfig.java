package com.clearblue.homedeck;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 桌面全部配置 v3：多页、每页独立版式与配色、应用与文件夹、右侧侧边栏宽度。
 * 兼容 v1（单页 SharedPreferences）与 v2（只有应用字符串），迁移不丢数据。
 */
final class DeskConfig {

    static final int SCHEMA = 3;
    private static final String PREF = "desk";
    private static final String KEY = "config";
    private static final String OLD_PREF = "home_deck";

    int schema = SCHEMA;
    int current = 0;
    boolean reduceMotion = false;
    boolean railEnabled = true;
    int railWidthDp = 70;
    /** 只影响右侧栏的排列，不改桌面图标位置。 */
    final List<String> railOrder = new ArrayList<>();
    /** 屏幕方向：0 跟随系统，1 锁定竖屏，2 锁定横屏。 */
    int orientation = 0;
    /** 横竖屏切换时的图标编排动画。 */
    boolean animRotate = true;
    /** 锁定桌面：禁止长按拖动。 */
    boolean lockDesk = false;
    boolean introSeen = false;
    /** 壁纸：内容 URI，dim 为压暗百分比 0–80。 */
    String wallpaperUri = null;
    int wallpaperDim = 35;
    boolean wallpaperBlur = false;
    /** 跟随系统/动态壁纸插件：没有自定义壁纸时让窗口透出系统壁纸。 */
    boolean liveWallpaper = true;
    /** 桌面排版样式：0 标准、1 紧凑、2 舒适、3 大图标。 */
    int deskLayout = 0;
    /** 通知角标。 */
    boolean badgeEnabled = false;
    /** 0=正常应用，1=系统应用；只影响应用列表显示，不改桌面已有应用。 */
    int appScope = 0;
    /** 底栏是否显示"全部应用/搜索"两个按钮。 */
    boolean dockDrawer = true;
    boolean dockSearch = true;
    /** 图标包包名，null 表示系统图标。 */
    String iconPack = null;
    final java.util.HashMap<String, String> labels = new java.util.HashMap<>();

    private transient java.util.HashMap<String, int[]> locateCache;
    private static final java.util.concurrent.ConcurrentHashMap<String, String> LABELS = new java.util.concurrent.ConcurrentHashMap<>();

    final List<Page> pages = new ArrayList<>();
    /** 用户自定义配色，每项 8 个语义色。 */
    final List<int[]> customPalettes = new ArrayList<>();

    /** 桌面上的一格：应用，或一个文件夹。 */
    static final class DeskItem {
        static final int APP = 0;
        static final int FOLDER = 1;

        int type = APP;
        String pkg;
        String id;
        String name;
        /** 用户自定义显示名，null 用系统应用名。 */
        String label;
        final List<String> children = new ArrayList<>();
        /** 嵌套在里面的子文件夹（可任意层级）。 */
        final List<DeskItem> subs = new ArrayList<>();

        static DeskItem app(String pkg) {
            DeskItem d = new DeskItem();
            d.type = APP;
            d.pkg = pkg;
            return d;
        }

        static DeskItem folder(String name, String firstPkg) {
            DeskItem d = new DeskItem();
            d.type = FOLDER;
            d.id = UUID.randomUUID().toString().substring(0, 8);
            d.name = name;
            if (firstPkg != null) d.children.add(firstPkg);
            return d;
        }

        boolean isFolder() {
            return type == FOLDER;
        }

        boolean contains(String p) {
            if (p == null) return false;
            if (type == APP) return p.equals(pkg);
            if (children.contains(p)) return true;
            for (DeskItem sub : subs) {
                if (sub.contains(p)) return true;
            }
            return false;
        }

        boolean isEmptyFolder() {
            return type == FOLDER && children.isEmpty() && subs.isEmpty();
        }

        int appCount() {
            int n = children.size();
            for (DeskItem sub : subs) n += sub.appCount();
            return n;
        }

        List<String> apps() {
            List<String> out = new ArrayList<>();
            if (type == APP) {
                out.add(pkg);
                return out;
            }
            out.addAll(children);
            for (DeskItem sub : subs) out.addAll(sub.apps());
            return out;
        }
    }

    static final class Page {
        String id = UUID.randomUUID().toString().substring(0, 8);
        int cols = 4;
        int iconDp = 56;
        int radiusDp = 18;
        int labelSp = 11;
        int palette = 0;
        boolean clock = true;
        boolean hideLabels = false;
        String name = null;
        final List<Integer> widgetIds = new ArrayList<>();
        final List<DeskItem> items = new ArrayList<>();

        Page copy() {
            Page p = new Page();
            p.id = id;
            p.cols = cols;
            p.iconDp = iconDp;
            p.radiusDp = radiusDp;
            p.labelSp = labelSp;
            p.palette = palette;
            p.clock = clock;
            p.hideLabels = hideLabels;
            p.name = name;
            p.widgetIds.addAll(widgetIds);
            p.items.addAll(items);
            return p;
        }
    }

    /** 侧边栏里的一条：应用所在的页与所在文件夹。 */
    static final class Flat {
        final String pkg;
        final int page;
        final String folderId;

        Flat(String pkg, int page, String folderId) {
            this.pkg = pkg;
            this.page = page;
            this.folderId = folderId;
        }
    }

    // ------------------------------------------------------------ 读写

    static DeskConfig load(Context c) {
        DeskConfig cfg = new DeskConfig();
        String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null);
        if (raw != null) {
            try {
                if (cfg.fromJson(new JSONObject(raw)) && !cfg.pages.isEmpty()) {
                    cfg.normalize();
                    cfg.rebuildLabels();
                    return cfg;
                }
            } catch (Throwable ignored) {
            }
        }
        cfg.migrateV1(c);
        cfg.normalize();
        // 全新桌面：放入一组真正常用的系统应用，避免第一次进来是一张白纸。
        if (!cfg.pages.isEmpty() && cfg.pages.get(0).items.isEmpty()) {
            cfg.seedDefaults(c);
        }
        cfg.save(c);
        return cfg;
    }

    static String rawJson(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null);
    }

    void rebuildLabels() {
        LABELS.clear();
        LABELS.putAll(labels);
        for (Page p : pages) for (DeskItem d : p.items) collectLabels(d);
    }

    private static void collectLabels(DeskItem d) {
        if (d == null) return;
        if (d.type == DeskItem.APP) {
            if (d.label != null && !d.label.isEmpty()) LABELS.put(d.pkg, d.label);
        } else {
            for (DeskItem sub : d.subs) collectLabels(sub);
        }
    }

    static String customLabel(String pkg) {
        return pkg == null ? null : LABELS.get(pkg);
    }

    static void putLabel(String pkg, String label) {
        if (pkg == null) return;
        if (label == null || label.isEmpty()) LABELS.remove(pkg);
        else LABELS.put(pkg, label);
    }

    /** 文件夹的完整路径，用于面包屑标题。 */
    String folderPath(String id) {
        DeskItem f = folderById(id);
        if (f == null) return "";
        java.util.List<String> names = new ArrayList<>();
        String path = pathOf(f, names);
        if (path == null) return f.name == null ? "" : f.name;
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            if (sb.length() > 0) sb.append(" / ");
            sb.append(n);
        }
        return sb.toString();
    }

    private String pathOf(DeskItem target, java.util.List<String> names) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                if (pathIn(d, target, names)) return "ok";
            }
        }
        return null;
    }

    private boolean pathIn(DeskItem node, DeskItem target, java.util.List<String> names) {
        if (node == null || !node.isFolder()) return false;
        names.add(node.name == null || node.name.isEmpty() ? "文件夹" : node.name);
        if (node == target) return true;
        for (DeskItem sub : node.subs) {
            if (pathIn(sub, target, names)) return true;
        }
        names.remove(names.size() - 1);
        return false;
    }

    private boolean fromJson(JSONObject o) {
        schema = o.optInt("schema", 0);
        if (schema > SCHEMA) return false;
        current = o.optInt("current", 0);
        reduceMotion = o.optBoolean("reduceMotion", false);
        railEnabled = o.optBoolean("railEnabled", true);
        railWidthDp = clamp(o.optInt("railWidthDp", 70), 48, 110);
        railOrder.clear();
        JSONArray ro = o.optJSONArray("railOrder");
        if (ro != null) for (int i = 0; i < ro.length(); i++) {
            String rp = ro.optString(i, null);
            if (rp != null && !rp.isEmpty() && !railOrder.contains(rp)) railOrder.add(rp);
        }
        orientation = clamp(o.optInt("orientation", 0), 0, 2);
        animRotate = o.optBoolean("animRotate", true);
        lockDesk = o.optBoolean("lockDesk", false);
        introSeen = o.optBoolean("introSeen", true);
        wallpaperUri = o.optString("wallpaperUri", null);
        if (wallpaperUri != null && wallpaperUri.isEmpty()) wallpaperUri = null;
        wallpaperDim = clamp(o.optInt("wallpaperDim", 35), 0, 80);
        wallpaperBlur = o.optBoolean("wallpaperBlur", false);
        liveWallpaper = o.optBoolean("liveWallpaper", true);
        deskLayout = clamp(o.optInt("deskLayout", 0), 0, 3);
        badgeEnabled = o.optBoolean("badgeEnabled", false);
        appScope = clamp(o.optInt("appScope", 0), 0, 1);
        dockDrawer = o.optBoolean("dockDrawer", true);
        dockSearch = o.optBoolean("dockSearch", true);
        iconPack = o.has("iconPack") && !o.isNull("iconPack") ? o.optString("iconPack", null) : null;
        labels.clear();
        JSONObject lo = o.optJSONObject("labels");
        if (lo != null) {
            java.util.Iterator<String> keys = lo.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                String v = lo.optString(k, null);
                if (v != null && !v.isEmpty()) labels.put(k, v);
            }
        }
        customPalettes.clear();
        JSONArray cp = o.optJSONArray("customPalettes");
        if (cp != null) {
            for (int i = 0; i < cp.length(); i++) {
                JSONArray ca = cp.optJSONArray(i);
                if (ca == null || ca.length() < Palette.N) continue;
                int[] colors = new int[Palette.N];
                for (int k = 0; k < Palette.N; k++) colors[k] = ca.optInt(k, 0);
                customPalettes.add(colors);
            }
        }
        Palette.setCustoms(customPalettes);
        JSONArray arr = o.optJSONArray("pages");
        if (arr == null) return false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject po = arr.optJSONObject(i);
            if (po == null) continue;
            Page p = new Page();
            p.id = po.optString("id", p.id);
            p.cols = clamp(po.optInt("cols", 4), 3, 6);
            p.iconDp = clamp(po.optInt("iconDp", 56), 40, 84);
            p.radiusDp = clamp(po.optInt("radiusDp", 18), 0, 26);
            p.labelSp = clamp(po.optInt("labelSp", 11), 8, 15);
            p.palette = clamp(po.optInt("palette", 0), 0, Palette.count() - 1);
            p.clock = po.optBoolean("clock", true);
            p.hideLabels = po.optBoolean("hideLabels", false);
            p.name = po.optString("name", null);
            if (p.name != null && (p.name.isEmpty() || "null".equals(p.name))) p.name = null;
            p.widgetIds.clear();
            JSONArray wa = po.optJSONArray("widgets");
            if (wa != null) {
                for (int k = 0; k < wa.length(); k++) {
                    int wid = wa.optInt(k, -1);
                    if (wid >= 0) p.widgetIds.add(wid);
                }
            } else {
                int wid = po.optInt("widgetId", -1);
                if (wid >= 0) p.widgetIds.add(wid);
            }
            JSONArray it = po.optJSONArray("items");
            if (it != null) for (int k = 0; k < it.length(); k++) {
                Object rawItem = it.opt(k);
                if (rawItem instanceof String) {
                    String pkg = (String) rawItem;
                    if (!pkg.isEmpty() && !containsAnywhere(pkg)) p.items.add(DeskItem.app(pkg));
                } else if (rawItem instanceof JSONObject) {
                    DeskItem d = parseItem((JSONObject) rawItem);
                    if (d == null) continue;
                    p.items.add(d);
                }
            }
            pages.add(p);
        }
        schema = SCHEMA;
        return true;
    }

    private static DeskItem parseItem(JSONObject io) {
        DeskItem d = new DeskItem();
        d.type = io.optInt("t", 0);
        if (d.type == DeskItem.FOLDER) {
            d.id = io.optString("id", UUID.randomUUID().toString().substring(0, 8));
            d.name = io.optString("n", "");
            JSONArray ch = io.optJSONArray("c");
            if (ch != null) for (int z = 0; z < ch.length(); z++) {
                String cp = ch.optString(z, null);
                if (cp != null && !cp.isEmpty() && !d.children.contains(cp)) d.children.add(cp);
            }
            JSONArray subs = io.optJSONArray("s");
            if (subs != null) for (int z = 0; z < subs.length(); z++) {
                JSONObject so = subs.optJSONObject(z);
                if (so == null) continue;
                DeskItem sub = parseItem(so);
                if (sub != null && sub.isFolder()) d.subs.add(sub);
            }
            return d;
        }
        d.pkg = io.optString("p", null);
        String lb = io.optString("l", null);
        d.label = (lb == null || lb.isEmpty()) ? null : lb;
        return (d.pkg == null || d.pkg.isEmpty()) ? null : d;
    }

    private static JSONObject itemToJson(DeskItem d) throws org.json.JSONException {
        JSONObject io = new JSONObject();
        if (d.isFolder()) {
            io.put("t", DeskItem.FOLDER);
            io.put("id", d.id);
            io.put("n", d.name);
            JSONArray ch = new JSONArray();
            for (String cp : d.children) ch.put(cp);
            io.put("c", ch);
            JSONArray subs = new JSONArray();
            for (DeskItem sub : d.subs) subs.put(itemToJson(sub));
            io.put("s", subs);
        } else {
            io.put("t", DeskItem.APP);
            io.put("p", d.pkg);
            if (d.label != null) io.put("l", d.label);
        }
        return io;
    }

    private JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("schema", SCHEMA);
            o.put("current", current);
            o.put("reduceMotion", reduceMotion);
            o.put("railEnabled", railEnabled);
            o.put("railWidthDp", railWidthDp);
            JSONArray ro = new JSONArray();
            for (String rp : railOrder) ro.put(rp);
            o.put("railOrder", ro);
            o.put("orientation", orientation);
            o.put("animRotate", animRotate);
            o.put("lockDesk", lockDesk);
            o.put("introSeen", introSeen);
            if (wallpaperUri != null) o.put("wallpaperUri", wallpaperUri);
            o.put("wallpaperDim", wallpaperDim);
            o.put("wallpaperBlur", wallpaperBlur);
            o.put("liveWallpaper", liveWallpaper);
            o.put("deskLayout", deskLayout);
            o.put("badgeEnabled", badgeEnabled);
            o.put("appScope", appScope);
            o.put("dockDrawer", dockDrawer);
            o.put("dockSearch", dockSearch);
            if (iconPack != null) o.put("iconPack", iconPack);
            JSONObject lo = new JSONObject();
            for (java.util.Map.Entry<String, String> e : labels.entrySet()) {
                if (e.getValue() != null && !e.getValue().isEmpty()) lo.put(e.getKey(), e.getValue());
            }
            o.put("labels", lo);
            JSONArray cp = new JSONArray();
            for (int[] colors : customPalettes) {
                JSONArray ca = new JSONArray();
                for (int c : colors) ca.put(c);
                cp.put(ca);
            }
            o.put("customPalettes", cp);
            JSONArray arr = new JSONArray();
            for (Page p : pages) {
                JSONObject po = new JSONObject();
                po.put("id", p.id);
                po.put("cols", p.cols);
                po.put("iconDp", p.iconDp);
                po.put("radiusDp", p.radiusDp);
                po.put("labelSp", p.labelSp);
                po.put("palette", p.palette);
                po.put("clock", p.clock);
                po.put("hideLabels", p.hideLabels);
                if (p.name != null) po.put("name", p.name);
                JSONArray wa = new JSONArray();
                for (Integer wid : p.widgetIds) if (wid != null && wid >= 0) wa.put(wid.intValue());
                po.put("widgets", wa);
                JSONArray it = new JSONArray();
                for (DeskItem d : p.items) {
                    it.put(itemToJson(d));
                }
                po.put("items", it);
                arr.put(po);
            }
            o.put("pages", arr);
        } catch (Throwable ignored) {
        }
        return o;
    }

    void save(Context c) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString(KEY, toJson().toString()).apply();
    }

    String exportJson() {
        return toJson().toString();
    }

    boolean importJson(String raw) {
        try {
            DeskConfig tmp = new DeskConfig();
            if (!tmp.fromJson(new JSONObject(raw)) || tmp.pages.isEmpty()) return false;
            tmp.normalize();
            pages.clear();
            pages.addAll(tmp.pages);
            current = tmp.current;
            reduceMotion = tmp.reduceMotion;
            railEnabled = tmp.railEnabled;
            railWidthDp = tmp.railWidthDp;
            orientation = tmp.orientation;
            animRotate = tmp.animRotate;
            lockDesk = tmp.lockDesk;
            introSeen = tmp.introSeen;
            wallpaperUri = tmp.wallpaperUri;
            iconPack = tmp.iconPack;
            customPalettes.clear();
            customPalettes.addAll(tmp.customPalettes);
            Palette.setCustoms(customPalettes);
            labels.clear();
            labels.putAll(tmp.labels);
            rebuildLabels();
            wallpaperDim = tmp.wallpaperDim;
            wallpaperBlur = tmp.wallpaperBlur;
            liveWallpaper = tmp.liveWallpaper;
            badgeEnabled = tmp.badgeEnabled;
            appScope = tmp.appScope;
            dockDrawer = tmp.dockDrawer;
            dockSearch = tmp.dockSearch;
            schema = SCHEMA;
            normalize();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 首次创建桌面时的默认应用：只挑系统里真实存在、能正常打开的核心应用。 */
    int seedDefaults(Context c) {
        if (pages.isEmpty()) return 0;
        Page p = pages.get(0);
        int before = p.items.size();
        addSeedApp(c, p, new Intent(Intent.ACTION_DIAL));
        addSeedApp(c, p, new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));
        addSeedApp(c, p, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        addSeedApp(c, p, new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")));
        addSeedApp(c, p, new Intent(AlarmClock.ACTION_SHOW_ALARMS));
        addSeedApp(c, p, new Intent(Settings.ACTION_SETTINGS));
        return p.items.size() - before;
    }

    private boolean addSeedApp(Context c, Page page, Intent intent) {
        if (page.items.size() >= 7) return false;
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> list;
        try {
            list = pm.queryIntentActivities(intent, 0);
        } catch (Throwable t) {
            return false;
        }
        for (ResolveInfo ri : list) {
            if (ri == null || ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg == null || pkg.equals(c.getPackageName())) continue;
            if (pkg.equals("android") || pkg.contains("intentresolver")) continue;
            if (containsAnywhere(pkg)) continue;
            if (pm.getLaunchIntentForPackage(pkg) == null) continue;
            page.items.add(DeskItem.app(pkg));
            invalidateLocate();
            return true;
        }
        return false;
    }

    private void migrateV1(Context c) {
        SharedPreferences old = c.getSharedPreferences(OLD_PREF, Context.MODE_PRIVATE);
        Page p = new Page();
        p.cols = clamp(old.getInt("columns", 4), 3, 6);
        p.iconDp = clamp(old.getInt("icon", 56), 40, 84);
        p.radiusDp = clamp(old.getInt("radius", 18), 0, 26);
        p.labelSp = clamp(old.getInt("label", 11), 8, 15);
        p.clock = old.getBoolean("clock", true);
        int oldTheme = old.getInt("theme", 0);
        int[] map = {0, 6, 4, 7, 2, 5};
        p.palette = clamp(map[oldTheme < 0 || oldTheme >= map.length ? 0 : oldTheme], 0, Palette.count() - 1);
        Set<String> apps = old.getStringSet("apps", new HashSet<String>());
        for (String s : apps) if (s != null && !s.isEmpty()) p.items.add(DeskItem.app(s));
        pages.add(p);
        current = 0;
        introSeen = false;
    }

    private void normalize() {
        invalidateLocate();
        if (pages.isEmpty()) {
            Page p = new Page();
            p.id = "home";
            pages.add(p);
        }
        current = clamp(current, 0, pages.size() - 1);
        railWidthDp = clamp(railWidthDp, 48, 110);
        for (Page p : pages) {
            p.cols = clamp(p.cols, 3, 6);
            p.iconDp = clamp(p.iconDp, 40, 84);
            p.radiusDp = clamp(p.radiusDp, 0, 26);
            p.labelSp = clamp(p.labelSp, 8, 15);
            p.palette = clamp(p.palette, 0, Palette.count() - 1);
            for (DeskItem d : p.items) if (d.isFolder()) dedupe(d);
        }
    }

    // ------------------------------------------------------------ 查询

    Page page() {
        return pages.get(clamp(current, 0, pages.size() - 1));
    }

    Page page(int i) {
        return pages.get(clamp(i, 0, pages.size() - 1));
    }

    int pageCount() {
        return pages.size();
    }

    int indexOfPage(Page target) {
        return pages.indexOf(target);
    }

    /** 找出应用所在地：返回 {pageIndex, itemIndex, isFolder(0/1)}，找不到返回 null。 */
    int[] locate(String pkg) {
        if (pkg == null) return null;
        if (locateCache == null) locateCache = new java.util.HashMap<String, int[]>();
        int[] hit = locateCache.get(pkg);
        if (hit != null) return hit;
        int[] found = locateUncached(pkg);
        if (found != null) locateCache.put(pkg, found);
        return found;
    }

    private int[] locateUncached(String pkg) {
        for (int pi = 0; pi < pages.size(); pi++) {
            List<DeskItem> items = pages.get(pi).items;
            for (int ii = 0; ii < items.size(); ii++) {
                DeskItem d = items.get(ii);
                if (d.type == DeskItem.APP && pkg.equals(d.pkg)) {
                    return new int[]{pi, ii, 0};
                }
                if (d.type == DeskItem.FOLDER && d.contains(pkg)) {
                    return new int[]{pi, ii, 1};
                }
            }
        }
        return null;
    }

    void invalidateLocate() {
        locateCache = null;
    }

    /** 直接装着这个应用的文件夹（嵌套时返回最里层）。 */
    DeskItem folderContaining(String pkg) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                DeskItem hit = folderContainingIn(d, pkg);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static DeskItem folderContainingIn(DeskItem node, String pkg) {
        if (node == null || !node.isFolder()) return null;
        if (node.children.contains(pkg)) return node;
        for (DeskItem sub : node.subs) {
            DeskItem hit = folderContainingIn(sub, pkg);
            if (hit != null) return hit;
        }
        return null;
    }

    private DeskItem itemById(String id) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                DeskItem hit = itemIn(d, id);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private DeskItem itemIn(DeskItem d, String id) {
        if (d == null) return null;
        if (d.id != null && d.id.equals(id)) return d;
        if (d.type == DeskItem.APP && d.pkg != null && d.pkg.equals(id)) return d;
        for (DeskItem sub : d.subs) {
            DeskItem hit = itemIn(sub, id);
            if (hit != null) return hit;
        }
        return null;
    }

    DeskItem folderById(String id) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                DeskItem hit = findFolder(d, id);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static DeskItem findFolder(DeskItem node, String id) {
        if (node == null || !node.isFolder()) return null;
        if (id.equals(node.id)) return node;
        for (DeskItem sub : node.subs) {
            DeskItem hit = findFolder(sub, id);
            if (hit != null) return hit;
        }
        return null;
    }

    int pageOfFolder(String id) {
        for (int i = 0; i < pages.size(); i++) {
            for (DeskItem d : pages.get(i).items) {
                if (findFolder(d, id) != null) return i;
            }
        }
        return -1;
    }

    boolean containsAnywhere(String pkg) {
        return locate(pkg) != null;
    }

    List<Flat> flatten() {
        List<Flat> out = new ArrayList<>();
        for (int pi = 0; pi < pages.size(); pi++) {
            for (DeskItem d : pages.get(pi).items) {
                if (d.type == DeskItem.APP) {
                    out.add(new Flat(d.pkg, pi, null));
                } else {
                    flattenFolder(d, pi, out);
                }
            }
        }
        if (railOrder.isEmpty() || out.size() < 2) return out;
        List<Flat> ordered = new ArrayList<>();
        for (String rp : railOrder) {
            for (Flat f : out) {
                if (rp.equals(f.pkg) && !containsFlat(ordered, f.pkg)) ordered.add(f);
            }
        }
        for (Flat f : out) {
            if (!containsFlat(ordered, f.pkg)) ordered.add(f);
        }
        return ordered;
    }

    private static boolean containsFlat(List<Flat> list, String pkg) {
        for (Flat f : list) if (f.pkg.equals(pkg)) return true;
        return false;
    }

    /** 侧栏拖动只重排 railOrder，不动 pages。 */
    boolean moveInRail(String from, String to) {
        if (from == null || to == null || from.equals(to)) return false;
        List<String> order = new ArrayList<>();
        for (Flat f : flatten()) if (!order.contains(f.pkg)) order.add(f.pkg);
        int fi = order.indexOf(from);
        if (fi < 0) return false;
        order.remove(fi);
        int ti = order.indexOf(to);
        if (ti < 0) {
            order.add(from);
        } else {
            order.add(ti, from);
        }
        railOrder.clear();
        railOrder.addAll(order);
        invalidateLocate();
        return true;
    }

    private static void flattenFolder(DeskItem f, int page, List<Flat> out) {
        for (String cp : f.children) out.add(new Flat(cp, page, f.id));
        for (DeskItem sub : f.subs) flattenFolder(sub, page, out);
    }

    // ------------------------------------------------------------ 修改

    Page addPage() {
        invalidateLocate();
        Page p = new Page();
        Page cur = page();
        p.cols = cur.cols;
        p.iconDp = cur.iconDp;
        p.radiusDp = cur.radiusDp;
        p.labelSp = cur.labelSp;
        p.clock = cur.clock;
        p.hideLabels = cur.hideLabels;
        p.name = null;
        p.palette = (cur.palette + 1) % Palette.count();
        pages.add(p);
        return p;
    }

    boolean sortPage(Context c, int index) {
        if (pages.isEmpty()) return false;
        final PackageManager pm = c.getPackageManager();
        java.util.Collections.sort(page(index).items, new java.util.Comparator<DeskItem>() {
            @Override
            public int compare(DeskItem a, DeskItem b) {
                return nameOf(pm, a).compareToIgnoreCase(nameOf(pm, b));
            }
        });
        invalidateLocate();
        return true;
    }

    private static String nameOf(PackageManager pm, DeskItem d) {
        if (d.isFolder()) return d.name == null ? "" : d.name;
        if (d.label != null && !d.label.isEmpty()) return d.label;
        return IconCache.label(pm, d.pkg);
    }

    boolean removePage(int index) {
        if (pages.size() <= 1) return false;
        invalidateLocate();
        pages.remove(index);
        normalize();
        return true;
    }

    void movePage(int from, int to) {
        if (from < 0 || from >= pages.size()) return;
        invalidateLocate();
        int t = clamp(to, 0, pages.size() - 1);
        Page p = pages.remove(from);
        pages.add(t, p);
        normalize();
    }

    /** 应用放进指定页末尾；已在任何页/文件夹里就返回 false。 */
    boolean addApp(int pageIndex, String pkg) {
        if (containsAnywhere(pkg)) return false;
        invalidateLocate();
        page(pageIndex).items.add(DeskItem.app(pkg));
        return true;
    }

    /** 从任何页、任何文件夹里移出，空文件夹自动消失。 */
    boolean removeAppEverywhere(String pkg) {
        invalidateLocate();
        boolean removed = false;
        for (Page p : pages) {
            for (int i = p.items.size() - 1; i >= 0; i--) {
                DeskItem d = p.items.get(i);
                if (d.type == DeskItem.APP && pkg.equals(d.pkg)) {
                    p.items.remove(i);
                    removed = true;
                } else if (d.type == DeskItem.FOLDER) {
                    // 只有真的从这个文件夹里移除了应用，才允许清理空文件夹。
                    // 否则拖一个应用到"空文件夹"时，会先把目标文件夹本身清掉。
                    boolean changed = removeDeep(d, pkg);
                    if (changed) {
                        removed = true;
                        if (d.isEmptyFolder()) p.items.remove(i);
                    }
                }
            }
        }
        return removed;
    }

    private static boolean removeDeep(DeskItem f, String pkg) {
        boolean removed = false;
        if (f.children.remove(pkg)) removed = true;
        for (int i = f.subs.size() - 1; i >= 0; i--) {
            DeskItem sub = f.subs.get(i);
            if (removeDeep(sub, pkg)) removed = true;
            if (sub.isEmptyFolder()) f.subs.remove(i);
        }
        return removed;
    }

    private static void dedupe(DeskItem f) {
        List<String> uniq = new ArrayList<>();
        for (String cp : f.children) if (!uniq.contains(cp)) uniq.add(cp);
        f.children.clear();
        f.children.addAll(uniq);
        for (DeskItem sub : f.subs) {
            dedupe(sub);
            for (String cp : new ArrayList<>(sub.children)) {
                if (f.children.contains(cp)) sub.children.remove(cp);
            }
        }
    }

    void removeNode(int pageIndex, DeskItem d) {
        page(pageIndex).items.remove(d);
    }

    /** 把应用从原位置取出（用于拖动后的重新插入）。 */
    void detach(String pkg) {
        removeAppEverywhere(pkg);
    }

    /** 精确移除某个文件夹里的应用；空了就把这个文件夹从父级摘掉。 */
    String removeFromAnyFolder(String pkg) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                if (!d.isFolder()) continue;
                String owner = removeFromTree(d, pkg, null);
                if (owner != null) {
                    invalidateLocate();
                    return owner;
                }
            }
        }
        return null;
    }

    private String removeFromTree(DeskItem f, String pkg, DeskItem parent) {
        if (f.children.remove(pkg)) {
            String owner = f.id;
            if (f.isEmptyFolder() && parent != null) parent.subs.remove(f);
            return owner;
        }
        for (int i = f.subs.size() - 1; i >= 0; i--) {
            DeskItem sub = f.subs.get(i);
            String hit = removeFromTree(sub, pkg, f);
            if (hit != null) return hit;
            if (sub.isEmptyFolder()) f.subs.remove(i);
        }
        return null;
    }

    /** 拖到另一个应用或文件夹上：合并/加入文件夹。 */
    boolean mergeInto(String dragPkg, int targetPage, DeskItem target, String defaultName) {
        if (target == null || target.contains(dragPkg)) return false;
        invalidateLocate();
        detach(dragPkg);
        if (target.isFolder()) {
            target.children.add(dragPkg);
        } else {
            int idx = page(targetPage).items.indexOf(target);
            DeskItem folder = DeskItem.folder(defaultName, target.pkg);
            folder.children.add(dragPkg);
            page(targetPage).items.set(idx, folder);
        }
        return true;
    }

    void insertApp(int pageIndex, int index, String pkg) {
        invalidateLocate();
        detach(pkg);
        Page p = page(pageIndex);
        int at = clamp(index, 0, p.items.size());
        p.items.add(at, DeskItem.app(pkg));
    }

    void moveItemWithin(int pageIndex, int from, int to) {
        invalidateLocate();
        Page p = page(pageIndex);
        if (from < 0 || from >= p.items.size()) return;
        int t = clamp(to, 0, p.items.size() - 1);
        DeskItem d = p.items.remove(from);
        p.items.add(t, d);
    }

    int itemIndex(int pageIndex, String pkg) {
        List<DeskItem> items = page(pageIndex).items;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).contains(pkg)) return i;
        }
        return -1;
    }

    DeskItem createFolder(int pageIndex, String name) {
        DeskItem f = DeskItem.folder(name, null);
        page(pageIndex).items.add(f);
        invalidateLocate();
        return f;
    }

    /** 侧栏排序：在同页顶层或同一文件夹里前后挪一格。 */
    boolean moveInContainer(String pkg, int delta) {
        List<String> list = directChildrenList(pkg);
        if (list != null) {
            int from = list.indexOf(pkg);
            int to = clamp(from + delta, 0, list.size() - 1);
            if (from < 0 || from == to) return false;
            String moved = list.remove(from);
            list.add(to, moved);
            invalidateLocate();
            return true;
        }
        int[] loc = locate(pkg);
        if (loc == null) return false;
        Page p = page(loc[0]);
        int to = clamp(loc[1] + delta, 0, p.items.size() - 1);
        if (to == loc[1]) return false;
        DeskItem moved = p.items.remove(loc[1]);
        p.items.add(to, moved);
        invalidateLocate();
        return true;
    }

    private List<String> directChildrenList(String pkg) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                List<String> hit = listInTree(d, pkg);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static List<String> listInTree(DeskItem node, String pkg) {
        if (node == null || !node.isFolder()) return null;
        if (node.children.contains(pkg)) return node.children;
        for (DeskItem sub : node.subs) {
            List<String> hit = listInTree(sub, pkg);
            if (hit != null) return hit;
        }
        return null;
    }

    boolean moveInContainerToEdge(String pkg, boolean top) {
        List<String> list = directChildrenList(pkg);
        if (list != null) {
            int from = list.indexOf(pkg);
            if (from < 0 || list.size() <= 1) return false;
            String moved = list.remove(from);
            if (top) list.add(0, moved);
            else list.add(moved);
            invalidateLocate();
            return true;
        }
        int[] loc = locate(pkg);
        if (loc == null) return false;
        Page p = page(loc[0]);
        if (p.items.size() <= 1) return false;
        DeskItem moved = p.items.remove(loc[1]);
        p.items.add(top ? 0 : p.items.size(), moved);
        invalidateLocate();
        return true;
    }

    boolean moveTo(String from, String to) {
        if (from == null || to == null || from.equals(to)) return false;
        int[] fromLoc = locate(from);
        if (fromLoc == null) return false;
        DeskItem moving = itemById(from);
        if (moving != null && moving.isFolder() && directChildrenList(to) != null) {
            // 文件夹拖进文件夹的排序索引属于另一套结构，直接拒绝，避免把 id 塞进应用列表。
            return false;
        }
        invalidateLocate();
        List<String> fromList = directChildrenList(from);
        if (fromList != null) {
            fromList.remove(from);
        } else {
            Page fp = page(fromLoc[0]);
            DeskItem fi = findTopItem(fp, from);
            if (fi != null) fp.items.remove(fi);
        }
        List<String> toList = directChildrenList(to);
        int[] toLoc = locate(to);
        if (toList != null) {
            int ti = toList.indexOf(to);
            toList.add(ti < 0 ? toList.size() : ti, from);
        } else if (toLoc != null) {
            Page tp = page(toLoc[0]);
            DeskItem ti = findTopItem(tp, to);
            int at = ti == null ? tp.items.size() : tp.items.indexOf(ti);
            tp.items.add(at, moving != null ? moving : DeskItem.app(from));
        } else {
            Page fp = page(fromLoc[0]);
            if (moving != null) fp.items.add(moving);
            else fp.items.add(DeskItem.app(from));
        }
        invalidateLocate();
        return true;
    }

    private static DeskItem findTopItem(Page p, String pkg) {
        for (DeskItem d : p.items) if (d.contains(pkg)) return d;
        return null;
    }

    void saveSlot(Context c, int slot) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("slot" + slot, toJson().toString())
                .putLong("slotAt" + slot, System.currentTimeMillis())
                .apply();
    }

    String slotSummary(Context c, int slot) {
        long at = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong("slotAt" + slot, 0);
        if (at <= 0) return "";
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault());
        return f.format(new java.util.Date(at));
    }

    boolean loadSlot(Context c, int slot) {
        String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("slot" + slot, null);
        if (raw == null) return false;
        return importJson(raw);
    }

    void clearSlot(Context c, int slot) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .remove("slot" + slot).remove("slotAt" + slot).apply();
    }

    boolean removeFromFolder(String folderId, String pkg) {
        DeskItem f = folderById(folderId);
        if (f == null) return false;
        boolean removed = false;
        if (f.children.remove(pkg)) removed = true;
        for (int i = f.subs.size() - 1; i >= 0; i--) {
            DeskItem sub = f.subs.get(i);
            if (sub.children.remove(pkg)) removed = true;
            if (sub.isEmptyFolder()) f.subs.remove(i);
        }
        if (removed) invalidateLocate();
        return removed;
    }

    private void removeFolderFromParent(DeskItem target) {
        for (Page p : pages) {
            if (p.items.remove(target)) return;
            for (DeskItem d : p.items) if (d.isFolder() && removeSub(d, target)) return;
        }
    }

    private static boolean removeSub(DeskItem parent, DeskItem target) {
        if (parent.subs.remove(target)) return true;
        for (DeskItem sub : parent.subs) if (removeSub(sub, target)) return true;
        return false;
    }

    boolean inFolderDirect(String folderId, String pkg) {
        DeskItem f = folderById(folderId);
        return f != null && f.children.contains(pkg);
    }

    boolean addAppToFolder(String folderId, String pkg) {
        DeskItem f = folderById(folderId);
        if (f == null || containsAnywhere(pkg)) return false;
        f.children.add(pkg);
        invalidateLocate();
        return true;
    }

    DeskItem createSubFolder(String folderId, String name) {
        DeskItem f = folderById(folderId);
        if (f == null) return null;
        DeskItem sub = DeskItem.folder(name, null);
        f.subs.add(sub);
        invalidateLocate();
        return sub;
    }

    void renameApp(String pkg, String label) {
        for (Page p : pages) {
            for (DeskItem d : p.items) renameItem(d, pkg, label);
        }
        if (label == null || label.isEmpty()) labels.remove(pkg);
        else labels.put(pkg, label);
        putLabel(pkg, label);
        invalidateLocate();
    }

    private static void renameItem(DeskItem d, String pkg, String label) {
        if (d == null) return;
        if (d.type == DeskItem.APP) {
            if (pkg.equals(d.pkg)) d.label = label;
        } else {
            for (DeskItem sub : d.subs) renameItem(sub, pkg, label);
        }
    }

    void renameFolder(String folderId, String name) {
        DeskItem f = folderById(folderId);
        if (f != null) f.name = name;
    }

    boolean dissolveFolder(String folderId, int pageIndex) {
        invalidateLocate();
        DeskItem f = folderById(folderId);
        if (f == null) return false;
        List<String> apps = f.apps();
        Page p = page(pageIndex);
        int idx = p.items.indexOf(f);
        if (idx >= 0) {
            p.items.remove(idx);
            int at = idx;
            for (String cp : apps) p.items.add(clamp(at++, 0, p.items.size()), DeskItem.app(cp));
            return true;
        }
        DeskItem parent = parentOfSub(f);
        if (parent == null) return false;
        parent.subs.remove(f);
        parent.children.addAll(apps);
        return true;
    }

    private DeskItem parentOfSub(DeskItem target) {
        for (Page p : pages) {
            for (DeskItem d : p.items) {
                DeskItem hit = parentInTree(d, target);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static DeskItem parentInTree(DeskItem node, DeskItem target) {
        if (!node.isFolder()) return null;
        if (node.subs.contains(target)) return node;
        for (DeskItem sub : node.subs) {
            DeskItem hit = parentInTree(sub, target);
            if (hit != null) return hit;
        }
        return null;
    }

    static int clamp(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }
}
