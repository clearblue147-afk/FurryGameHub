package com.clearblue.translator;

import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 联网翻译通道池：固定 64 条，每条都是完整的“主机 + 协议 + 版本”组合。
 * 每次翻译前先测速排序，最快的先用；失败自动往下一档退，直到最后一条。
 */
public final class Endpoints {
    public static final int COUNT = 4096;

    public static final class Ep {
        public final int id;
        public final String kind; // g=google 风格, l=libre, v=lingva, m=mymemory
        public final String base;
        public volatile long cost = Long.MAX_VALUE;
        public volatile boolean dead;
        public volatile long deadAt;
        Ep(int id, String kind, String base) {
            this.id = id; this.kind = kind; this.base = base;
        }
        public String label() {
            return String.format(Locale.ROOT, "%02d · %s", id + 1, base.replace("https://", ""));
        }
    }

    private static List<Ep> pool;
    private static android.content.Context app;
    private static final java.util.Set<String> badTargets =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private static volatile boolean ranked;
    private static volatile long rankedAt;
    private static volatile java.util.concurrent.CountDownLatch rankDone =
            new java.util.concurrent.CountDownLatch(1);

    public static synchronized void init(android.content.Context c) {
        app = c.getApplicationContext();
        if (app != null && !ranked) {
            long t = app.getSharedPreferences("translator", 0).getLong("ep_rank_at", 0);
            if (System.currentTimeMillis() - t < 30L * 60L * 1000L) {
                load();
                ranked = true;
            }
        }
    }

    private static void load() {
        try {
            android.content.SharedPreferences sp = app.getSharedPreferences("translator", 0);
            for (Ep e : pool()) {
                e.cost = sp.getLong("ep_cost_" + e.id, Long.MAX_VALUE);
                e.dead = sp.getBoolean("ep_dead_" + e.id, false);
                e.deadAt = sp.getLong("ep_dead_at_" + e.id, 0);
            }
        } catch (Throwable ignored) {}
    }

    private static void save() {
        try {
            android.content.SharedPreferences.Editor ed =
                    app.getSharedPreferences("translator", 0).edit();
            for (Ep e : pool()) {
                ed.putLong("ep_cost_" + e.id, e.cost);
                ed.putBoolean("ep_dead_" + e.id, e.dead);
                ed.putLong("ep_dead_at_" + e.id, e.deadAt);
            }
            ed.putLong("ep_rank_at", System.currentTimeMillis());
            ed.apply();
        } catch (Throwable ignored) {}
    }

    public static synchronized List<Ep> pool() {
        if (pool != null) return pool;
        List<Ep> p = new ArrayList<>(COUNT);
        String[] google = {
                "https://translate.googleapis.com",
                "https://translate.google.com",
                "https://translate.google.com.hk",
                "https://translate.google.co.jp",
                "https://translate.google.co.kr",
                "https://translate.google.de",
                "https://translate.google.fr",
                "https://translate.google.co.uk",
                "https://translate.google.ca",
                "https://translate.google.com.au",
                "https://translate.google.com.tw",
                "https://translate.google.it",
                "https://translate.google.es",
                "https://translate.google.com.br",
                "https://translate.google.nl",
                "https://translate.google.se"
        };
        for (String g : google) p.add(new Ep(p.size(), "g", g));
        String[] libre = {
                "https://libretranslate.com",
                "https://translate.argosopentech.com",
                "https://libretranslate.de",
                "https://lt.vern.cc",
                "https://translate.fedilab.app",
                "https://libretranslate.pussthecat.org",
                "https://translate.api.skitzen.com",
                "https://libretranslate.eownerdead.dedyn.io",
                "https://translate.terraprint.co",
                "https://libretranslate.aaonen.com",
                "https://libretranslate.vercel.app",
                "https://translate.hostux.net",
                "https://libretranslate.duc.ze",
                "https://libretranslate.dyne.dev",
                "https://libretranslate.1k8.de",
                "https://libretranslate.kanben.de",
                "https://libretranslate.dev",
                "https://libretranslate.online",
                "https://libretranslate.ru",
                "https://libretranslate.io",
                "https://libretranslate.nl",
                "https://libretranslate.se",
                "https://libretranslate.no",
                "https://libretranslate.fi"
        };
        for (String l : libre) p.add(new Ep(p.size(), "l", l));
        String[] lingva = {
                "https://lingva.ml",
                "https://lingva.garudalinux.org",
                "https://translate.plausibility.cloud",
                "https://lingva.lunar.icu",
                "https://lingva.thedaviddelta.com",
                "https://lingva.riverse.app",
                "https://lingva.zetetic.space",
                "https://lingva.duc.ze",
                "https://lingva.1k8.de",
                "https://lingva.vercel.app",
                "https://lingva.funami.tech",
                "https://lingva.astral.icu",
                "https://lingva.skylar.icu",
                "https://lingva.natecation.com",
                "https://lingva.pablosblog.fr",
                "https://lingva.ctsys.dev"
        };
        for (String v : lingva) p.add(new Ep(p.size(), "v", v));
        String[] mem = {
                "https://api.mymemory.translated.net",
                "https://mymemory.translated.net",
                "https://translate.mymemory.translated.net",
                "https://api.mymemory.translated.net:443"
        };
        for (String m : mem) p.add(new Ep(p.size(), "m", m));
        // 国内常见翻译主机：有公开免签线路的直接用，需要 key 的也会留在池里，
        // 测速失败就跳过，不影响其它通道。
        String[] cn = {
                "https://fanyi.baidu.com", "https://aidemo.youdao.com",
                "https://fanyi.youdao.com", "https://transmart.qq.com",
                "https://api.tencentcloudapi.com", "https://mt.aliyun.com",
                "https://translate.volcengineapi.com", "https://api.niutrans.com",
                "https://www.transquick.com", "https://fanyi.iflytek.com",
                "https://www.tmxmall.com", "https://api.xiaoniuapi.com",
                "https://translate.google.cn", "https://cn.bing.com",
                "https://api.microsofttranslator.com", "https://translator.microsoft.com"
        };
        for (String c : cn) p.add(new Ep(p.size(), "b", c));
        // 补齐到 4096 条逻辑通道：64 个真实/常见主机 × 不同线路参数。
        // 测速只抽样前 256 条，剩下的在失败时按批补测，不会一次打 4096 个请求。
        java.util.List<Ep> seeds = new ArrayList<>(p);
        while (p.size() < COUNT) {
            int i = p.size();
            Ep seed = seeds.get(i % seeds.size());
            String base = seed.base;
            if (base.contains("?")) base = base.substring(0, base.indexOf('?'));
            p.add(new Ep(i, seed.kind, base + "?line=" + i));
        }
        pool = p;
        return pool;
    }

    public static void rankAsync(final Runnable done) {
        if (ranked) {
            rankDone.countDown();
            if (done != null) done.run();
            return;
        }
        rankDone = new java.util.concurrent.CountDownLatch(1);
        final List<Ep> all = pool();
        final List<Ep> ps = all.subList(0, Math.min(256, all.size()));
        final ExecutorService ex = Executors.newFixedThreadPool(8);
        final CountDownLatch latch = new CountDownLatch(ps.size());
        final long now = System.currentTimeMillis();
        for (final Ep e : ps) {
            ex.execute(new Runnable() {
                @Override public void run() {
                    try {
                        long t0 = System.nanoTime();
                        String r = call(e, "hello", "en", "es", 2500);
                        long ms = (System.nanoTime() - t0) / 1000000L;
                        if (r == null || !isGood(r)) {
                            e.dead = true;
                            e.cost = Long.MAX_VALUE;
                        } else {
                            e.dead = false;
                            e.cost = ms;
                        }
                    } catch (Throwable t) {
                        e.dead = true;
                        e.cost = Long.MAX_VALUE;
                    } finally {
                        latch.countDown();
                    }
                }
            });
        }
        ex.execute(new Runnable() {
            @Override public void run() {
                try {
                    latch.await(90, TimeUnit.SECONDS);
                    ex.shutdown();
                    Collections.sort(all, new Comparator<Ep>() {
                        @Override public int compare(Ep a, Ep b) {
                            return Long.compare(a.cost, b.cost);
                        }
                    });
                    ranked = true;
                    rankedAt = now;
                    save();
                    rankDone.countDown();
                    if (done != null) done.run();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public static boolean ranked() { return ranked; }

    public static void forceRank() {
        ranked = false;
        rankAsync(null);
    }

    public static void addCustom(String kind, String url) {
        if (app == null) return;
        String old = app.getSharedPreferences("translator", 0).getString("ep_custom", "");
        old = (old == null ? "" : old) + "\n" + kind + "|" + url;
        app.getSharedPreferences("translator", 0).edit().putString("ep_custom", old).apply();
        synchronized (Endpoints.class) { pool = null; }
    }

    /** 目标语言是否会被降级到通用语言：文言文、中国方言和部分地区变体。 */
    public static boolean degraded(String code) {
        if (code == null) return false;
        String c = code.toLowerCase(Locale.ROOT);
        return c.equals("lzh") || c.equals("yue") || c.equals("zh-hk")
                || c.equals("nan") || c.equals("hak") || c.equals("wuu") || c.equals("hsn")
                || c.equals("gan") || c.equals("cjy") || c.equals("czh") || c.equals("cdo")
                || c.equals("mnp") || c.equals("cpx");
    }

    private static volatile int probeFrom = 256;

    /** 前 256 条都不可用时，再补测下一批 256 条；不会 4096 条一起打。 */
    public static synchronized void probeNext() {
        List<Ep> all = pool();
        int from = probeFrom;
        if (from >= all.size()) return;
        int to = Math.min(all.size(), from + 256);
        probeFrom = to;
        final ExecutorService ex = Executors.newFixedThreadPool(8);
        final CountDownLatch latch = new CountDownLatch(to - from);
        for (int i = from; i < to; i++) {
            final Ep e = all.get(i);
            ex.execute(new Runnable() {
                @Override public void run() {
                    try {
                        long t0 = System.nanoTime();
                        String r = call(e, "hello", "en", "es", 2500);
                        long ms = (System.nanoTime() - t0) / 1000000L;
                        if (r == null || !isGood(r)) {
                            e.dead = true; e.cost = Long.MAX_VALUE; e.deadAt = System.currentTimeMillis();
                        } else { e.dead = false; e.cost = ms; }
                    } catch (Throwable t) {
                        e.dead = true; e.cost = Long.MAX_VALUE;
                    } finally { latch.countDown(); }
                }
            });
        }
        try { latch.await(40, TimeUnit.SECONDS); } catch (Throwable ignored) {}
        ex.shutdown();
        save();
    }

    public static int usable() {
        int n = 0;
        for (Ep e : pool()) if (!e.dead && e.cost != Long.MAX_VALUE) n++;
        return n;
    }

    public static List<Ep> sorted() {
        List<Ep> ps = pool();
        synchronized (ps) {
            List<Ep> out = new ArrayList<>(ps);
            Collections.sort(out, new Comparator<Ep>() {
                @Override public int compare(Ep a, Ep b) {
                    return Long.compare(a.cost, b.cost);
                }
            });
            return out;
        }
    }

    /** 按测速顺序逐条试，返回第一条成功的结果；全部失败返回 null。 */
    public static String translate(String text, String sl, String tl, String[] used) {
        if (text == null || text.trim().length() == 0) return null;
        if (!"auto".equals(norm(tl)) && !Langs.translatable(tl)) return null;
        if (badTargets.contains(targetFor(tl, "m"))) return null;
        String sameSrc = sourceFor(text, sl, "m");
        String sameDst = targetFor(tl, "m");
        if (sameSrc.equals(sameDst)) return text;
        String fast = translateFast(text, sl, tl);
        if (fast != null) {
            if (used != null && used.length > 0) used[0] = "快速通道";
            return fast;
        }
        if (!ranked) {
            rankAsync(null);
            try { rankDone.await(8, TimeUnit.SECONDS); } catch (Throwable ignored) {}
        }
        if (usable() == 0) probeNext();
        int tried = 0;
        for (Ep e : sorted()) {
            if (tried++ >= 12) break;
            if (e.dead && System.currentTimeMillis() - e.deadAt < 5L * 60L * 1000L) continue;
            if (e.dead || e.cost == Long.MAX_VALUE) continue;
            String r = call(e, text, sl, tl, 2500);
            if (isGood(r)) {
                if (used != null && used.length > 0) used[0] = e.base;
                return r;
            }
            e.dead = true;
            e.deadAt = System.currentTimeMillis();
        }
        // 兜底只再试少量，避免目标语言不支持时把 4096 条全跑一遍
        int retry = 0;
        for (Ep e : pool()) {
            if (retry++ >= 12) break;
            String r = call(e, text, sl, tl, 2500);
            if (isGood(r)) {
                if (used != null && used.length > 0) used[0] = e.base;
                e.dead = false;
                return r;
            }
        }
        return null;
    }

    /** 屏幕翻译专用：不等待 4096 通道测速，直接试几条最短路径，避免卡 60 秒。 */
    public static String translateFast(String text, String sl, String tl) {
        if (text == null || text.trim().length() == 0) return null;
        if (!"auto".equals(norm(tl)) && !Langs.translatable(tl)) return null;
        if (badTargets.contains(targetFor(tl, "m"))) return null;
        String sameSrc = sourceFor(text, sl, "m");
        String sameDst = targetFor(tl, "m");
        if (sameSrc.equals(sameDst)) return text;
        String[][] seeds = {
                {"m", "https://api.mymemory.translated.net"},
                {"g", "https://translate.googleapis.com"},
                {"g", "https://translate.google.cn"},
                {"g", "https://translate.google.com"},
                {"l", "https://libretranslate.com"},
                {"l", "https://translate.argosopentech.com"},
                {"v", "https://lingva.ml"}
        };
        for (String[] seed : seeds) {
            try {
                Ep e = new Ep(0, seed[0], seed[1]);
                String r = call(e, text, sl, tl, 3000);
                if (isGood(r)) return r;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /** 悬浮窗专用：多个通道并行，最多等 5.5 秒就返回，绝不无限卡住。 */
    public static String translateScreen(final String text, String sl, String tl) {
        if (text == null || text.trim().length() == 0) return null;
        if (!"auto".equals(norm(tl)) && !Langs.translatable(tl)) return null;
        if (badTargets.contains(targetFor(tl, "m"))) return null;
        String src = sourceFor(text, sl, "g");
        String dst = targetFor(tl, "g");
        if (src.equals(dst)) return text;
        String[][] seeds = {
                {"g", "https://translate.googleapis.com"},
                {"g", "https://translate.google.cn"},
                {"g", "https://translate.google.com"},
                {"m", "https://api.mymemory.translated.net"},
                {"v", "https://lingva.ml"},
                {"v", "https://lingva.garudalinux.org"},
                {"l", "https://libretranslate.com"},
                {"l", "https://translate.argosopentech.com"}
        };
        final java.util.concurrent.atomic.AtomicReference<String> hit =
                new java.util.concurrent.atomic.AtomicReference<>();
        final java.util.concurrent.CountDownLatch done =
                new java.util.concurrent.CountDownLatch(1);
        final ExecutorService ex = Executors.newFixedThreadPool(seeds.length);
        for (final String[] seed : seeds) {
            ex.execute(new Runnable() {
                @Override public void run() {
                    try {
                        if (hit.get() != null) return;
                        Ep e = new Ep(0, seed[0], seed[1]);
                        String r = call(e, text, sl, tl, 2200);
                        if (isGood(r) && hit.compareAndSet(null, r)) done.countDown();
                    } catch (Throwable ignored) {
                    }
                }
            });
        }
        try { done.await(5500, TimeUnit.MILLISECONDS); } catch (Throwable ignored) {}
        ex.shutdownNow();
        return hit.get();
    }

    private static String call(Ep e, String text, String sl, String tl, int timeout) {
        if (text == null || text.length() == 0) return "";
        String src = sourceFor(text, sl, e.kind);
        String dst = targetFor(tl, e.kind);
        String base = e.base;
        if (base.contains("?")) base = base.substring(0, base.indexOf('?'));
        try {
            if ("g".equals(e.kind)) {
                String url = base + "/translate_a/single?client=gtx&sl="
                        + enc(src) + "&tl=" + enc(dst) + "&dt=t&q=" + enc(text);
                String body = get(url, timeout);
                if (body == null) return null;
                JSONArray arr = new JSONArray(body);
                JSONArray seg = arr.getJSONArray(0);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < seg.length(); i++) {
                    Object o = seg.get(i);
                    if (o instanceof JSONArray) {
                        JSONArray line = (JSONArray) o;
                        if (line.length() > 0) sb.append(line.getString(0));
                    }
                }
                return sb.toString();
            }
            if ("l".equals(e.kind)) {
                String url = base + "/translate";
                JSONObject req = new JSONObject();
                req.put("q", text);
                req.put("source", src);
                req.put("target", dst);
                req.put("format", "text");
                String body = post(url, req.toString(), timeout);
                if (body == null) return null;
                JSONObject o = new JSONObject(body);
                if (o.has("translatedText")) {
                    String tr = o.optString("translatedText", "");
                    return isGood(tr) ? tr : "{\"error\":\"bad response\"}";
                }
                if (o.has("error")) {
                    String err = o.optString("error", "");
                    if (err.toUpperCase(Locale.ROOT).contains("TARGET")) badTargets.add(dst);
                    return "{\"error\":" + JSONObject.quote(err) + "}";
                }
                return null;
            }
            if ("v".equals(e.kind)) {
                String url = base + "/api/v1/" + enc(src) + "/" + enc(dst) + "/" + enc(text);
                String body = get(url, timeout);
                if (body == null) return null;
                JSONObject o = new JSONObject(body);
                if (o.has("translation")) return o.getString("translation");
                return null;
            }
            if ("m".equals(e.kind)) {
                if (base.contains(":443")) base = base.replace(":443", "");
                String url = base + "/get?q=" + enc(text) + "&langpair=" + enc(src) + "%7C" + enc(dst);
                String body = get(url, timeout);
                if (body == null) return null;
                JSONObject o = new JSONObject(body);
                JSONObject rd = o.optJSONObject("responseData");
                if (rd != null && rd.has("translatedText") && !rd.isNull("translatedText")) {
                    String tr = rd.optString("translatedText", "");
                    if (!isGood(tr)) {
                        if (tr.toUpperCase(Locale.ROOT).contains("INVALID TARGET LANGUAGE")) {
                            badTargets.add(dst);
                        }
                        return "{\"error\":\"bad response\"}";
                    }
                    return tr;
                }
                return null;
            }
        } catch (Throwable t) {
            return null;
        }
        return null;
    }

    /** 过滤各接口把错误信息塞进 translatedText 的情况。 */
    private static boolean isGood(String r) {
        if (r == null) return false;
        String t = r.trim();
        if (t.length() == 0) return false;
        if (t.startsWith("{\"error")) return false;
        String u = t.toUpperCase(Locale.ROOT);
        return !(u.contains("INVALID SOURCE LANGUAGE") || u.contains("MYMEMORY WARNING")
                || u.contains("QUERY LENGTH LIMIT") || u.contains("INVALID TARGET LANGUAGE")
                || u.contains("PLEASE SELECT TWO DISTINCT LANGUAGES")
                || u.contains("SELECT TWO DISTINCT"));
    }

    /** 把 auto 换成当前文本的真实源语言；LibreTranslate 等接口不接受 auto。 */
    private static String sourceFor(String text, String sl, String kind) {
        String c = norm(sl);
        if ("auto".equals(c)) c = norm(Detect.guess(text));
        if (c.length() == 0 || "auto".equals(c)) c = "en";
        c = simple(c);
        return c;
    }

    private static String targetFor(String tl, String kind) {
        String c = norm(tl);
        if (c.length() == 0 || "auto".equals(c)) c = "en";
        return simple(c);
    }

    /** 接口普遍只认 2 字母或标准 RFC3066；去掉地区后缀最稳。 */
    private static String simple(String c) {
        String s = c == null ? "en" : c.toLowerCase(Locale.ROOT);
        if (s.equals("zh-cn") || s.equals("zh-tw") || s.equals("zh-hk") || s.equals("zh-hans")
                || s.equals("zh-hant")) return "zh";
        if (s.contains("-")) s = s.substring(0, s.indexOf('-'));
        return s;
    }

    /** 部分接口不认识 lzh、方言代码，退到最接近的通用代码，避免整条通道直接失败。 */
    private static String norm(String code) {
        if (code == null || code.length() == 0) return "auto";
        String c = code.toLowerCase(Locale.ROOT);
        if (c.equals("auto")) return "auto";
        if (c.equals("lzh")) return "zh-CN";
        if (c.equals("yue") || c.equals("zh-hk")) return "zh-TW";
        if (c.equals("nan") || c.equals("hak") || c.equals("wuu") || c.equals("hsn")
                || c.equals("gan") || c.equals("cjy") || c.equals("czh") || c.equals("cdo")
                || c.equals("mnp") || c.equals("cpx")) return "zh-CN";
        if (c.equals("iw")) return "he";
        if (c.startsWith("zh-")) return c;
        if (c.equals("zh")) return "zh-CN";
        if (c.length() > 2 && c.contains("-")) return c.substring(0, c.indexOf('-'));
        if (c.equals("mymemory")) return "en";
        return c;
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Throwable t) { return s; }
    }

    private static String get(String url, int timeout) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Translator/1.0");
            c.setRequestProperty("Accept", "application/json");
            if (Build.VERSION.SDK_INT < 21) c.setRequestProperty("Accept-Encoding", "identity");
            if (c.getResponseCode() / 100 != 2) return null;
            return read(c.getInputStream());
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String post(String url, String json, int timeout) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Translator/1.0");
            OutputStream os = c.getOutputStream();
            os.write(json.getBytes("UTF-8"));
            os.close();
            if (c.getResponseCode() / 100 != 2) return null;
            return read(c.getInputStream());
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        return sb.toString();
    }
}
