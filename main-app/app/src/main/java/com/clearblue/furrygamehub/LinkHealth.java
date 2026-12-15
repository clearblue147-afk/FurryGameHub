package com.clearblue.furrygamehub;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import android.view.View;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;

/**
 * 链接体检：把主软件里所有可访问入口摆到同一张表里，后台逐条探活并缓存结果。
 * 检测只读响应头和极短响应体，不下载文件，不把网址或结果发到作者服务器。
 */
public final class LinkHealth {

    public static final String OK = "ok";
    public static final String DEAD = "dead";
    public static final String BLOCKED = "blocked";
    public static final String TIMEOUT = "timeout";
    public static final String DNS = "dns";
    public static final String TLS = "tls";
    public static final String ERROR = "error";
    public static final String UNKNOWN = "unknown";

    private static final String PREFS = "link_health_v1";
    private static final long FRESH_MS = 24L * 60L * 60L * 1000L;
    private static volatile boolean running = false;
    private static volatile long startedAt = 0;
    private static volatile int progressDone = 0;
    private static volatile int progressTotal = 0;

    private LinkHealth() {
    }

    /** 一条可跳回原页面的链接。 */
    public static final class Target {
        public String title = "";
        public String section = "";
        public String url = "";
        public String iconRes = "";
        public String detailType = "";
        public int detailIndex = -1;
        public String pluginKey = "";
        public String packageName = "";
    }

    public static final class Result {
        public String url = "";
        public String status = UNKNOWN;
        public int code = 0;
        public long checkedAt = 0;
        public String message = "";
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static Map<String, Result> results(Context c) {
        Map<String, Result> out = new HashMap<String, Result>();
        try {
            String raw = prefs(c).getString("results", "{}");
            JSONObject all = new JSONObject(raw);
            java.util.Iterator<String> it = all.keys();
            while (it.hasNext()) {
                String url = it.next();
                JSONObject o = all.optJSONObject(url);
                if (o == null) continue;
                Result r = new Result();
                r.url = url;
                r.status = o.optString("s", UNKNOWN);
                r.code = o.optInt("c", 0);
                r.checkedAt = o.optLong("t", 0);
                r.message = o.optString("m", "");
                out.put(url, r);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static Result result(Context c, String url) {
        return results(c).get(url);
    }

    public static boolean isBad(String status) {
        return DEAD.equals(status) || TIMEOUT.equals(status) || DNS.equals(status) || TLS.equals(status) || ERROR.equals(status);
    }

    public static int deadCount(Context c) {
        int n = 0;
        for (Result r : results(c).values()) if (isBad(r.status)) n++;
        return n;
    }

    public static int checkedCount(Context c) {
        return results(c).size();
    }

    public static boolean isRunning() {
        return running;
    }

    public static int progressDone() { return progressDone; }
    public static int progressTotal() { return progressTotal; }

    public static String statusLabel(Context c, String status) {
        if (OK.equals(status)) return L10n.tr(c, "正常", "正常", "OK");
        if (DEAD.equals(status)) return L10n.tr(c, "已失效", "已失效", "Dead");
        if (BLOCKED.equals(status)) return L10n.tr(c, "受限", "受限", "Restricted");
        if (TIMEOUT.equals(status)) return L10n.tr(c, "超时", "逾時", "Timeout");
        if (DNS.equals(status)) return L10n.tr(c, "域名解析失败", "網域解析失敗", "DNS failed");
        if (TLS.equals(status)) return L10n.tr(c, "证书错误", "憑證錯誤", "TLS error");
        if (ERROR.equals(status)) return L10n.tr(c, "连接失败", "連線失敗", "Connection failed");
        return L10n.tr(c, "未检测", "未檢測", "Not checked");
    }

    /** 打开软件后自动跑一次；只补过期或没查过的链接，不阻塞界面。 */
    public static void autoStart(final Context c) {
        if (running) return;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try { Thread.sleep(2500); } catch (Throwable ignored) {}
                List<Target> all = targets(app);
                List<Target> stale = new ArrayList<Target>();
                Map<String, Result> old = results(app);
                long now = System.currentTimeMillis();
                Set<String> seen = new HashSet<String>();
                for (Target t : all) {
                    if (t.url == null || t.url.length() == 0) continue;
                    if (!seen.add(t.url)) continue;
                    Result r = old.get(t.url);
                    if (r == null || r.checkedAt == 0 || now - r.checkedAt > FRESH_MS) stale.add(t);
                }
                if (!stale.isEmpty()) start(app, stale, false);
            }
        }, "link-health-prepare").start();
    }

    public static void start(final Context c, final List<Target> targets, final boolean force) {
        if (running) return;
        running = true;
        startedAt = System.currentTimeMillis();
        progressDone = 0;
        progressTotal = targets.size();
        final Context app = c.getApplicationContext();
        final ExecutorService pool = Executors.newFixedThreadPool(6);
        final AtomicInteger done = new AtomicInteger(0);
        final Map<String, Result> found = Collections.synchronizedMap(new HashMap<String, Result>());
        for (final Target t : targets) {
            pool.execute(new Runnable() {
                @Override public void run() {
                    try {
                        Result old = result(app, t.url);
                        if (!force && old != null && old.checkedAt > 0
                                && System.currentTimeMillis() - old.checkedAt <= FRESH_MS) {
                            found.put(t.url, old);
                        } else {
                            found.put(t.url, probe(t.url));
                        }
                    } catch (Throwable e) {
                        Result r = new Result();
                        r.url = t.url;
                        r.status = ERROR;
                        r.message = friendly(e);
                        r.checkedAt = System.currentTimeMillis();
                        found.put(t.url, r);
                    } finally {
                        progressDone = done.incrementAndGet();
                    }
                }
            });
        }
        pool.shutdown();
        new Thread(new Runnable() {
            @Override public void run() {
                while (!pool.isTerminated()) {
                    try { Thread.sleep(250); } catch (Throwable ignored) {}
                }
                try { save(app, found, true); } catch (Throwable ignored) {}
                running = false;
            }
        }, "link-health-save").start();
    }

    private static void save(Context c, Map<String, Result> found, boolean merge) {
        JSONObject all = new JSONObject();
        Map<String, Result> old = results(c);
        if (merge) for (Map.Entry<String, Result> e : old.entrySet()) {
            try {
                Result r = e.getValue();
                all.put(e.getKey(), new JSONObject().put("s", r.status).put("c", r.code)
                        .put("t", r.checkedAt).put("m", r.message));
            } catch (Throwable ignored) {}
        }
        for (Map.Entry<String, Result> e : found.entrySet()) {
            try {
                Result r = e.getValue();
                all.put(e.getKey(), new JSONObject().put("s", r.status).put("c", r.code)
                        .put("t", r.checkedAt).put("m", r.message));
            } catch (Throwable ignored) {}
        }
        prefs(c).edit().putString("results", all.toString())
                .putLong("last_run", System.currentTimeMillis()).apply();
    }

    public static void clear(Context c) {
        prefs(c).edit().clear().apply();
    }

    private static Result probe(String urlText) {
        Result r = new Result();
        r.url = urlText;
        r.checkedAt = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            URL u = new URL(urlText);
            conn = (HttpURLConnection) u.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(12000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Range", "bytes=0-0");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) FurryGameHub/LinkHealth");
            conn.setRequestProperty("Accept", "*/*");
            int code = conn.getResponseCode();
            r.code = code;
            if (code >= 200 && code < 400) r.status = OK;
            else if (code == 401 || code == 403 || code == 405 || code == 429) r.status = BLOCKED;
            else if (code == 404 || code == 410 || code >= 500) r.status = DEAD;
            else r.status = BLOCKED;
            try {
                InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (in != null) {
                    byte[] b = new byte[128];
                    in.read(b);
                    in.close();
                }
            } catch (Throwable ignored) {}
        } catch (SSLHandshakeException e) {
            r.status = TLS;
            r.message = friendly(e);
        } catch (SSLException e) {
            r.status = TLS;
            r.message = friendly(e);
        } catch (java.net.SocketTimeoutException e) {
            r.status = TIMEOUT;
            r.message = friendly(e);
        } catch (java.net.UnknownHostException e) {
            r.status = DNS;
            r.message = friendly(e);
        } catch (Throwable e) {
            r.status = ERROR;
            r.message = friendly(e);
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
        }
        return r;
    }

    private static String friendly(Throwable e) {
        String m = e == null ? "" : e.getClass().getSimpleName();
        String s = e == null ? "" : e.getMessage();
        if (s != null && s.length() > 0) m += ": " + s;
        return m.length() > 180 ? m.substring(0, 180) : m;
    }

    /** 软件库顶部的小标识：有失效项时直接显示数量，点开进入体检页。 */
    public static TextView badge(final android.app.Activity a, final Palette p) {
        int bad = deadCount(a);
        int checked = checkedCount(a);
        String text;
        if (running) text = L10n.tr(a, "链接体检 · 检测中 ", "連結體檢 · 檢測中 ", "Link check · checking ")
                + progressDone + "/" + progressTotal;
        else if (bad > 0) text = L10n.tr(a, "链接体检 · 失效 ", "連結體檢 · 失效 ", "Link check · dead ") + bad;
        else if (checked > 0) text = L10n.tr(a, "链接体检 · 全部正常", "連結體檢 · 全部正常", "Link check · all OK");
        else text = L10n.tr(a, "链接体检", "連結體檢", "Link check");
        final TextView chip = Ui.tv(a, text, 11.5f, bad > 0 ? 0xFFC43B2E : p.chipText, true);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        chip.setBackground(Ui.bg(a, bad > 0 ? 0xFFF8E3DF : p.chipBg, 16));
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { a.startActivity(new android.content.Intent(a, LinkHealthActivity.class)); }
                catch (Throwable ignored) {}
            }
        });
        return chip;
    }

    // ---------- 收集入口 ----------

    public static List<Target> targets(Context c) {
        List<Target> out = new ArrayList<Target>();
        DataStore d = DataStore.get(c);
        List<DataStore.Software> apps = d.allApps();
        for (int i = 0; i < apps.size(); i++) {
            DataStore.Software s = apps.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, s.category, s.link, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
            if (Pages.isUrl(s.backupLink)) add(out, s.name, L10n.tr(c, "备用入口", "備用入口", "Backup"), s.backupLink, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
            for (DataStore.Link l : s.links) {
                if (Pages.isUrl(l.url)) add(out, s.name, l.label, l.url, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
            }
            for (String e : s.evidence) if (Pages.isUrl(e)) add(out, s.name, L10n.tr(c, "核查来源", "核查來源", "Evidence"), e, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
        }
        for (int i = 0; i < d.aiSites.size(); i++) {
            DataStore.AiSite s = d.aiSites.get(i);
            for (Map.Entry<String, String> e : s.fields.entrySet()) {
                if (Pages.isUrl(e.getValue())) add(out, s.name, e.getKey(), e.getValue(), s.iconRes, DetailActivity.TYPE_AI, i, "", "");
            }
        }
        for (int i = 0; i < d.domestic.size(); i++) {
            DataStore.FurrySite s = d.domestic.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, L10n.tr(c, "国内站点", "國內站點", "Domestic"), s.link, "", DetailActivity.TYPE_FURRY, i, "", "");
        }
        for (int i = 0; i < d.foreign.size(); i++) {
            DataStore.FurrySite s = d.foreign.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, L10n.tr(c, "国外站点", "國外站點", "Foreign"), s.link, "", DetailActivity.TYPE_FURRY, d.domestic.size() + i, "", "");
        }
        for (int i = 0; i < d.works.size(); i++) {
            DataStore.Work s = d.works.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, s.group, s.link, "", DetailActivity.TYPE_WORK, i, "", "");
            for (String u : s.links) if (Pages.isUrl(u)) add(out, s.name, s.group, u, "", DetailActivity.TYPE_WORK, i, "", "");
        }
        for (int i = 0; i < d.accounts.size(); i++) {
            DataStore.Work s = d.accounts.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, s.group, s.link, "", DetailActivity.TYPE_ACCOUNT, i, "", "");
            for (String u : s.links) if (Pages.isUrl(u)) add(out, s.name, s.group, u, "", DetailActivity.TYPE_ACCOUNT, i, "", "");
        }
        for (int i = 0; i < PluginWare.ALL.size(); i++) {
            PluginWare.Item it = PluginWare.ALL.get(i);
            String name = safe(c.getString(it.nameRes));
            add(out, name, L10n.tr(c, "插件下载 · ARM64", "外掛下載 · ARM64", "Plugin download · ARM64"), it.apkUrl, iconName(it), DetailActivity.TYPE_PLUGIN, i, it.key, it.pkgForDevice());
            if (it.urlX86 != null && !it.urlX86.equals(it.apkUrl))
                add(out, name + " · x86_64", L10n.tr(c, "插件下载 · x86_64", "外掛下載 · x86_64", "Plugin download · x86_64"), it.urlX86, iconName(it), DetailActivity.TYPE_PLUGIN, i, it.key, it.pkgForDevice());
        }
        if (Pages.isUrl(CeInfo.URL)) add(out, CeInfo.title(c), "CE", CeInfo.URL, "", DetailActivity.TYPE_CE, -1, "", "");
        if (Pages.isUrl(CeInfo.LITE_APK_URL)) add(out, CeInfo.title(c), "Lite APK", CeInfo.LITE_APK_URL, "", DetailActivity.TYPE_CE, -1, "", "");
        if (Pages.isUrl(CeInfo.MAIN_LITE_URL)) add(out, CeInfo.title(c), "Lite", CeInfo.MAIN_LITE_URL, "", DetailActivity.TYPE_CE, -1, "", "");
        return out;
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String iconName(PluginWare.Item it) {
        try { return "plugin:" + it.key; } catch (Throwable e) { return ""; }
    }

    private static void add(List<Target> out, String title, String section, String url, String icon,
                            String type, int index, String pluginKey, String pkg) {
        if (!Pages.isUrl(url)) return;
        Target t = new Target();
        t.title = title == null ? "" : title;
        t.section = section == null ? "" : section;
        t.url = url;
        t.iconRes = icon == null ? "" : icon;
        t.detailType = type == null ? "" : type;
        t.detailIndex = index;
        t.pluginKey = pluginKey == null ? "" : pluginKey;
        t.packageName = pkg == null ? "" : pkg;
        out.add(t);
    }

    /** 插件图标按 key 找主软件里的 drawable，找不到就回落到默认插件图标。 */
    public static int iconFor(Context c, Target t) {
        if (t == null) return R.drawable.ic_generic_50;
        if (t.iconRes != null && t.iconRes.startsWith("plugin:")) {
            try {
                int id = c.getResources().getIdentifier("ic_plugin_" + t.iconRes.substring(7), "drawable", c.getPackageName());
                if (id != 0) return id;
            } catch (Throwable ignored) {}
            return R.drawable.ic_generic_50;
        }
        if (t.iconRes != null && t.iconRes.length() > 0) {
            int id = Ui.drawable(c, t.iconRes);
            if (id != 0) return id;
        }
        return R.drawable.ic_generic_50;
    }
}
