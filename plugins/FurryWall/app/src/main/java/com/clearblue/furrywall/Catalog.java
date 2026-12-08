package com.clearblue.furrywall;

import android.content.Context;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** 聚合多个公开源；单页并行请求、去重、按分类过滤，并预取下一页。 */
public final class Catalog {
    public static final int PAGE_SIZE = 10;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(8, r -> {
        Thread t = new Thread(r, "fw-catalog"); t.setDaemon(true); return t;
    });
    private static final LruCache<String, Result> CACHE = new LruCache<String, Result>(12) {
        @Override protected int sizeOf(String k, Result v) { return 1; }
    };

    public static final class Result {
        public final List<WallpaperItem> items = new ArrayList<WallpaperItem>();
        public final List<String> failed = new ArrayList<String>();
        public int sources;
        public long ms;
        public boolean timeout;
    }

    private Catalog() {}

    public static Result cached(Context c, String cat, int page, String q, Set<String> selected) {
        synchronized (CACHE) { return CACHE.get(key(cat, page, q, selected)); }
    }

    public static Result load(Context c, String cat, int page, String q, Set<String> selected) {
        String key = key(cat, page, q, selected);
        Result old;
        synchronized (CACHE) { old = CACHE.get(key); }
        if (old != null) return old;

        final long start = System.currentTimeMillis();
        Result result = new Result();
        List<SourceDef> defs = new ArrayList<SourceDef>();
        for (SourceDef d : SourceRegistry.ALL) {
            if (selected.contains(d.id) && d.hasCategory(cat) && d.ready(c)) defs.add(d);
        }
        result.sources = selected.size();
        if (defs.isEmpty()) {
            // 分类没有匹配源时，退回所有已选源再过滤，避免空页
            for (SourceDef d : SourceRegistry.ALL) if (selected.contains(d.id) && d.ready(c)) defs.add(d);
        }
        if (defs.isEmpty()) return result;
        java.util.Collections.sort(defs, new Comparator<SourceDef>() {
            @Override public int compare(SourceDef a, SourceDef b) {
                return Integer.compare(SourceRegistry.priority(a.id), SourceRegistry.priority(b.id));
            }
        });

        boolean dynCat = "dynamic".equals(cat) || "video".equals(cat) || "gif".equals(cat);
        if (dynCat) defs = preferDynamic(defs, cat);

        // 逻辑页固定 10 张。静态优先 Safebooru；动态只优先真实 GIF/动画源。
        // 如果当前源这一页为空，自动换下一个同类源，避免第 3 页被某个小源卡死。
        int sourcePage = dynCat ? (Math.max(1, page) - 1) / Math.max(1, defs.size()) + 1
                : Math.max(1, page);
        int sourceIndex = dynCat ? (Math.max(1, page) - 1) % Math.max(1, defs.size()) : 0;
        int attempts = dynCat ? Math.min(2, defs.size()) : Math.min(3, defs.size());
        Set<String> keys = new HashSet<String>();
        Set<String> visual = new HashSet<String>();
        for (int n = 0; n < attempts && result.items.size() < PAGE_SIZE; n++) {
            SourceDef chosen = defs.get((sourceIndex + n) % defs.size());
            List<WallpaperItem> list = fetch(chosen, c, cat, sourcePage, q, result);
            if (list == null) continue;
            for (WallpaperItem it : list) {
                if (it == null || it.fullUrl == null || it.fullUrl.length() == 0) continue;
                if (!match(it, cat, q)) continue;
                if (!keys.add(it.key)) continue;
                if (!visual.add(it.identity())) continue;
                result.items.add(it);
                if (result.items.size() >= PAGE_SIZE) break;
            }
        }
        Collections.sort(result.items, new Comparator<WallpaperItem>() {
            @Override public int compare(WallpaperItem a, WallpaperItem b) {
                int x = Boolean.compare(b.depth, a.depth);
                if (x != 0) return x;
                long areaA = (long) a.width * a.height;
                long areaB = (long) b.width * b.height;
                int y = Long.compare(areaB, areaA);
                if (y != 0) return y;
                return a.key.compareTo(b.key);
            }
        });
        if (result.items.size() > PAGE_SIZE) {
            result.items.subList(PAGE_SIZE, result.items.size()).clear();
        }
        result.ms = System.currentTimeMillis() - start;
        // 空结果/超时不要永久缓存，否则第 3 页一旦瞬时失败就再也翻不过去。
        if (!result.items.isEmpty()) {
            synchronized (CACHE) { CACHE.put(key, result); }
        }
        return result;
    }

    /** 动态分类只走 Mixkit 循环短片；不再混入动漫 GIF/动画片段。 */
    private static List<SourceDef> preferDynamic(List<SourceDef> defs, String cat) {
        List<SourceDef> picked = new ArrayList<SourceDef>();
        addDef(picked, defs, "mixkit");
        return picked.isEmpty() ? defs : picked;
    }

    private static void addDef(List<SourceDef> out, List<SourceDef> defs, String id) {
        for (SourceDef d : defs) if (id.equals(d.id)) { out.add(d); return; }
    }

    private static List<WallpaperItem> fetch(SourceDef d, Context c, String cat,
                                             int page, String q, Result result) {
        final Context app = c.getApplicationContext();
        java.util.concurrent.Future<List<WallpaperItem>> f = POOL.submit(
                () -> d.load(app, cat, page, PAGE_SIZE, q));
        try {
            return f.get(6000, TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException te) {
            f.cancel(true);
            result.timeout = true;
            result.failed.add(d.id);
            return null;
        } catch (Throwable t) {
            f.cancel(true);
            result.failed.add(d.id);
            return null;
        }
    }

    public static void prefetch(final Context c, final String cat, final int page, final String q, final Set<String> selected) {
        final Context app = c.getApplicationContext();
        POOL.execute(new Runnable() {
            @Override public void run() { load(app, cat, page, q, selected); }
        });
    }

    private static String key(String cat, int page, String q, Set<String> selected) {
        StringBuilder b = new StringBuilder(cat).append(':').append(page).append(':').append(q).append(':');
        for (String s : selected) b.append(s).append(',');
        return b.toString();
    }

    static boolean visibleForTest(WallpaperItem it, String cat) {
        return match(it, cat, "");
    }

    private static boolean match(WallpaperItem it, String cat, String q) {
        if (it == null) return false;
        boolean animated = it.isVideo() || it.isGif();
        boolean dynamicCat = "dynamic".equals(cat) || "video".equals(cat) || "gif".equals(cat);
        if (dynamicCat && !animated) return false;
        if (!"all".equals(cat) && !dynamicCat && (animated || it.motion)) return false;
        if ("motion".equals(cat)) return false; // 旧动态化分类彻底下线，只保留真实 GIF/视频
        if ("video".equals(cat) && !it.isVideo()) return false;
        if ("gif".equals(cat) && !it.isGif()) return false;
        if (dynamicCat && !"dynamic".equals(cat) && !"video".equals(cat) && !"gif".equals(cat)
                && !it.tags.contains(cat)) return false;
        if ("3d".equals(cat) && !it.depth && !it.tags.contains("3d")) return false;
        if ("portrait".equals(cat) && !it.portrait() && !it.tags.contains("portrait")) return false;
        if ("landscape".equals(cat) && it.portrait() && !it.tags.contains("landscape")) return false;
        if (!"all".equals(cat) && !"portrait".equals(cat) && !"landscape".equals(cat)
                && !"video".equals(cat) && !"gif".equals(cat) && !"dynamic".equals(cat)
                && !"3d".equals(cat)) {
            // 每个 adapter 都会把请求分类写进 tags；严格过滤，避免串页
            if (!it.tags.contains(cat)) return false;
        }
        if (q != null && q.length() > 0) {
            String s = (it.title + " " + it.author + " " + it.sourceName + " " + it.tags).toLowerCase();
            return s.contains(q.toLowerCase());
        }
        return true;
    }
}
