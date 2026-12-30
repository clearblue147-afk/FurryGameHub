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
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLException;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okio.BufferedSource;

/**
 * 链接体检。四万条不再用 SharedPreferences 的单个 JSON，结果落 SQLite；
 * 检测走 OkHttp 连接池、短超时、快扫 + 异常慢复查，只有确认 404/410 或平台明确提示文件不存在才判失效。
 */
public final class LinkHealth {

    public static final String MODE_ACCURATE = "accurate";
    public static final String MODE_BALANCED = "balanced";
    public static final String MODE_FAST = "fast";
    private static final String PREF_MODE = "link_health_mode";
    private static final String PREF_SCOPE = "link_health_scope";
    public static final String SCOPE_ALL = "all";
    public static final String SCOPE_UNCHECKED = "unchecked";
    public static final String SCOPE_ISSUES = "issues";
    public static final String SCOPE_FILTER = "filter";

    public static final String OK = "ok";
    public static final String DEAD = "dead";
    public static final String SUSPECT = "suspect";
    public static final String BLOCKED = "blocked";
    public static final String CAPTCHA = "captcha";
    public static final String RATE = "rate";
    public static final String TIMEOUT = "timeout";
    public static final String DNS = "dns";
    public static final String TLS = "tls";
    public static final String CONNECT = "connect";
    public static final String SERVER = "server";
    public static final String INVALID = "invalid";
    public static final String UNKNOWN = "unknown";

    private static final long MIN = 60L * 1000L;
    private static final long HOUR = 60L * MIN;
    private static final long DAY = 24L * HOUR;

    private static volatile boolean running = false;
    private static volatile long startedAt = 0;
    private static final AtomicInteger PROGRESS_DONE = new AtomicInteger(0);
    private static volatile int progressTotal = 0;
    private static final Map<String, Result> LIVE = new ConcurrentHashMap<String, Result>();
    private static final AtomicInteger VERSION = new AtomicInteger(0);

    /* 一次检测会话的状态。暂停不是取消：进度、已查结果和剩余队列都保留，继续时接着跑。 */
    private static volatile boolean paused = false;
    /** 点击暂停那一刻的进度；暂停期间在途请求仍可能收尾，但页面数字不再跳动。 */
    private static volatile int pausedDone = 0;
    private static volatile boolean preparing = false;
    private static volatile boolean sessionThreadRunning = false;
    private static volatile boolean sessionSlow = false;
    private static volatile boolean sessionFirstDone = false;
    private static volatile boolean sessionForce = false;
    private static volatile String sessionMode = MODE_BALANCED;
    /** 只测子集时不要 prune 全库，否则会把没参与本轮的其他链接结果删掉。 */
    private static volatile boolean sessionPrune = true;
    /** 子集检测只补结果，不归档、不重置全库，历史轮次仍以全量为准。 */
    private static volatile boolean sessionSubset = false;
    private static volatile List<Target> sessionWork = new ArrayList<Target>();
    private static volatile List<Target> sessionPending = new ArrayList<Target>();
    private static final Map<String, Result> SESSION_RESULTS = new ConcurrentHashMap<String, Result>();
    private static final Object SESSION_LOCK = new Object();

    private static final Object WRITE_LOCK = new Object();
    private static final List<Result> WRITE_QUEUE = new ArrayList<Result>();
    private static final int WRITE_BATCH = 200;

    private static final Map<String, Semaphore> HOST_SEMS = new ConcurrentHashMap<String, Semaphore>();
    /* 声明成 ConcurrentHashMap 而不是 Map：Map 接口上的 putIfAbsent 是 Java 8 的默认方法，
       在 Android 7.0（API 24）以下会 NoSuchMethodError——链接自检在 5.0/6.0 上直接崩。
       ConcurrentHashMap 自己有实现，API 1 起就在。 */
    private static final ConcurrentHashMap<String, AtomicInteger> HOST_FAILS =
            new ConcurrentHashMap<String, AtomicInteger>();
    private static final Set<String> HOST_BAD = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private static final int THREADS = 128;

    private static final String UA = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36 FurryGameHub/LinkHealth";

    private static final OkHttpClient FAST = client(3, 4, 96);
    private static final OkHttpClient SLOW = client(5, 8, 48);

    private LinkHealth() {
    }

    private static OkHttpClient client(int connectSec, int readSec, int maxPerHost) {
        OkHttpClient c = new OkHttpClient.Builder()
                .connectTimeout(connectSec, TimeUnit.SECONDS)
                .readTimeout(readSec, TimeUnit.SECONDS)
                .writeTimeout(readSec, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(false)
                .build();
        c.dispatcher().setMaxRequests(THREADS);
        c.dispatcher().setMaxRequestsPerHost(maxPerHost);
        return c;
    }

    public static final class Target {
        public String title = "";
        public String section = "";
        /** 这个链接在软件里的页面位置，例如“应用库”“AI 站点”“关于页 · 官方账号”。 */
        public String page = "";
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
        public int retries = 0;
        /** 归档结果里保存的名称/分类/页面，旧链接从当前库移除后导出仍有内容。 */
        public String title = "";
        public String section = "";
        public String page = "";
    }

    public static Map<String, Result> results(Context c) {
        Map<String, Result> out = LinkStore.get(c).all();
        out.putAll(LIVE);
        return out;
    }

    public static Result result(Context c, String url) {
        Result live = LIVE.get(url);
        if (live != null) return live;
        return LinkStore.get(c).get(url);
    }

    public static int version() { return VERSION.get(); }
    public static boolean isRunning() { return running; }
    public static boolean isPaused() { return paused; }
    public static boolean isPreparing() { return preparing; }
    public static int progressDone() { return paused ? pausedDone : PROGRESS_DONE.get(); }
    public static int progressTotal() { return progressTotal; }

    /** 只有确认失效才返回 true：403、429、超时、连接失败、5xx 都不算。 */
    public static boolean isBad(String status) {
        return DEAD.equals(status);
    }



    public static boolean isIssue(String status) {
        return !OK.equals(status) && !UNKNOWN.equals(status);
    }

    public static int deadCount(Context c) {
        return LinkStore.get(c).count(DEAD);
    }

    public static int checkedCount(Context c) {
        return LinkStore.get(c).count("all");
    }

    public static int issueCount(Context c) {
        int n = 0;
        for (String st : new String[]{SUSPECT, BLOCKED, CAPTCHA, RATE, TIMEOUT, DNS, TLS, CONNECT, SERVER, INVALID})
            n += LinkStore.get(c).count(st);
        return n;
    }

    /** 删除已经不属于当前条目的历史结果；页面首次打开时后台调用一次即可。 */
    public static void syncTargets(Context c, List<Target> list) {
        syncTargets(c, list, null);
    }

    public static void syncTargets(Context c, List<Target> list, LoadProgress lp) {
        Set<String> current = new HashSet<String>();
        if (list != null) for (Target t : list) if (t != null && t.url != null) current.add(canonical(t.url));
        LinkStore.get(c).ensureTargets(list, lp);
        LinkStore.get(c).prune(current);
    }

    public static void syncTargetsAsync(final Context c, final List<Target> list, final Runnable done) {
        syncTargetsAsync(c, list, null, done);
    }

    public static void syncTargetsAsync(final Context c, final List<Target> list,
                                        final LoadProgress lp, final Runnable done) {
        new Thread(new Runnable() {
            @Override public void run() {
                syncTargets(c, list, lp);
                if (done != null) new Handler(Looper.getMainLooper()).post(done);
            }
        }, "link-health-prune").start();
    }

    /** 同一个 URL 可能同时出现在插件、详情和备用入口里；体检只算一次。 */
    public static List<Target> uniqueTargets(Context c) {
        return uniqueTargets(c, null);
    }

    public static List<Target> uniqueTargets(Context c, LoadProgress lp) {
        List<Target> all = targets(c, lp);
        java.util.LinkedHashMap<String, Target> map = new java.util.LinkedHashMap<String, Target>();
        for (Target t : all) {
            if (t == null || t.url == null || t.url.length() == 0) continue;
            String key = canonical(t.url);
            Target old = map.get(key);
            if (old == null) {
                t.url = key;
                map.put(key, t);
            } else {
                // 同一个链接出现在多个页面时保留全部页面位置，不再只留第一个。
                mergePage(old, t.page);
                if (old.section == null || old.section.length() == 0) old.section = t.section;
            }
        }
        return new ArrayList<Target>(map.values());
    }

    private static void mergePage(Target t, String page) {
        if (t == null || page == null || page.length() == 0) return;
        if (t.page == null || t.page.length() == 0) {
            t.page = page;
            return;
        }
        String[] parts = page.split("、");
        StringBuilder b = new StringBuilder(t.page);
        for (String p : parts) {
            String v = p.trim();
            if (v.length() == 0 || t.page.contains(v)) continue;
            if (b.length() > 0) b.append("、");
            b.append(v);
            t.page = b.toString();
        }
    }

    private static String canonical(String raw) {
        try {
            URL u = new URL(raw.trim());
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            int port = u.getPort();
            String path = u.getPath() == null || u.getPath().length() == 0 ? "/" : u.getPath();
            String query = u.getQuery();
            StringBuilder b = new StringBuilder();
            b.append(u.getProtocol().toLowerCase(Locale.ROOT)).append("://").append(host);
            if (port > 0 && port != u.getDefaultPort()) b.append(':').append(port);
            b.append(path);
            if (query != null && query.length() > 0) b.append('?').append(query);
            return b.toString();
        } catch (Throwable e) {
            return raw == null ? "" : raw.trim();
        }
    }

    /** 页面显示用：用符号直接标出状态，正常状态不加任何符号。 */
    public static String displayUrl(String url, String status) {
        if (url == null) return "";
        if (OK.equals(status)) return url;
        if (SUSPECT.equals(status)) return "?" + url + "?";
        if (DEAD.equals(status)) return "✕" + url + "✕";
        if (CAPTCHA.equals(status)) return "×" + url;
        if (TIMEOUT.equals(status)) return "..." + url;
        if (BLOCKED.equals(status)) return "⊘" + url;
        if (RATE.equals(status)) return "⏳" + url;
        if (DNS.equals(status)) return "⌁" + url;
        if (TLS.equals(status)) return "⚿" + url;
        if (CONNECT.equals(status)) return "⚡" + url;
        if (SERVER.equals(status)) return "⚙" + url;
        if (INVALID.equals(status)) return "⚠" + url + "⚠";
        if (UNKNOWN.equals(status)) return "○" + url;
        return url;
    }

    public static String statusLabel(Context c, String status) {
        if (OK.equals(status)) return L10n.tr(c, "正常", "正常", "OK");
        if (DEAD.equals(status)) return L10n.tr(c, "已失效", "已失效", "Dead");
        if (SUSPECT.equals(status)) return L10n.tr(c, "疑似失效", "疑似失效", "Suspected dead");
        if (BLOCKED.equals(status)) return L10n.tr(c, "受限/需登录", "受限/需登入", "Restricted/login");
        if (CAPTCHA.equals(status)) return L10n.tr(c, "反爬验证", "反爬驗證", "Bot check");
        if (RATE.equals(status)) return L10n.tr(c, "请求过多", "請求過多", "Rate limited");
        if (TIMEOUT.equals(status)) return L10n.tr(c, "超时", "逾時", "Timeout");
        if (DNS.equals(status)) return L10n.tr(c, "域名解析失败", "網域解析失敗", "DNS failed");
        if (TLS.equals(status)) return L10n.tr(c, "证书/协议错误", "憑證/協定錯誤", "TLS error");
        if (CONNECT.equals(status)) return L10n.tr(c, "连接失败", "連線失敗", "Connect failed");
        if (SERVER.equals(status)) return L10n.tr(c, "服务端异常", "伺服器異常", "Server error");
        if (INVALID.equals(status)) return L10n.tr(c, "地址错误", "位址錯誤", "Bad URL");
        return L10n.tr(c, "未检测/待复查", "未檢測/待複查", "Not checked");
    }


    public static String mode(Context c) {
        String m = c.getSharedPreferences("link_health_prefs", Context.MODE_PRIVATE)
                .getString(PREF_MODE, MODE_BALANCED);
        return MODE_FAST.equals(m) || MODE_ACCURATE.equals(m) || MODE_BALANCED.equals(m) ? m : MODE_BALANCED;
    }

    public static void setMode(Context c, String mode) {
        if (mode == null) return;
        c.getSharedPreferences("link_health_prefs", Context.MODE_PRIVATE)
                .edit().putString(PREF_MODE, mode).apply();
    }

    public static String scope(Context c) {
        String v = c.getSharedPreferences("link_health_prefs", Context.MODE_PRIVATE)
                .getString(PREF_SCOPE, SCOPE_ALL);
        return SCOPE_UNCHECKED.equals(v) || SCOPE_ISSUES.equals(v) || SCOPE_FILTER.equals(v)
                ? v : SCOPE_ALL;
    }

    public static void setScope(Context c, String scope) {
        if (scope == null) return;
        c.getSharedPreferences("link_health_prefs", Context.MODE_PRIVATE)
                .edit().putString(PREF_SCOPE, scope).apply();
    }

    public static String scopeLabel(Context c, String scope) {
        if (SCOPE_UNCHECKED.equals(scope)) return L10n.tr(c, "未检测", "未檢測", "Unchecked");
        if (SCOPE_ISSUES.equals(scope)) return L10n.tr(c, "失效/异常", "失效/異常", "Dead/issues");
        if (SCOPE_FILTER.equals(scope)) return L10n.tr(c, "当前分类", "目前分類", "Current filter");
        return L10n.tr(c, "全部", "全部", "All");
    }

    /** 写死的“约几分钟”早就和百万级清单对不上了，这里改成按实测速度算。 */
    public static String modeLabel(Context c, String mode) {
        if (MODE_FAST.equals(mode)) return L10n.tr(c, "极速", "極速", "Fast");
        if (MODE_ACCURATE.equals(mode)) return L10n.tr(c, "精准", "精準", "Accurate");
        return L10n.tr(c, "均衡", "均衡", "Balanced");
    }

    /** 带预计时长的模式名：pending 条按这一档的实测速度换算；还没跑过就不瞎猜。 */
    public static String modeLabel(Context c, String mode, int pending) {
        String base = modeLabel(c, mode);
        if (pending <= 0) return base;
        double sps = speed(c, mode);
        if (sps <= 0) return base + L10n.tr(c, " · 待检 " + group(pending), " · 待檢 " + group(pending),
                " · " + group(pending) + " to check");
        return base + " · " + group(pending) + L10n.tr(c, " 条 · 约 ", " 條 · 約 ", " · about ")
                + duration(c, (long) Math.round(pending / sps));
    }

    /** 每条链接的实测速度（条/秒），按模式分开存，带平滑别被某一秒的抖动带跑。 */
    public static void setSpeed(Context c, String mode, double sps) {
        if (c == null || mode == null || sps <= 0 || Double.isNaN(sps) || Double.isInfinite(sps)) return;
        SharedPreferences sp = c.getSharedPreferences("link_health_prefs", Context.MODE_PRIVATE);
        double old = sp.getFloat("speed_" + mode, 0f);
        double v = old <= 0 ? sps : old * 0.7 + sps * 0.3;
        sp.edit().putFloat("speed_" + mode, (float) v).apply();
    }

    public static double speed(Context c, String mode) {
        if (c == null || mode == null) return 0;
        return c.getSharedPreferences("link_health_prefs", Context.MODE_PRIVATE)
                .getFloat("speed_" + mode, 0f);
    }

    /** 千分位，界面里数字多，不加分隔看着累。 */
    public static String group(int n) {
        return String.format(java.util.Locale.US, "%,d", n);
    }

    /** 秒数换成人话：1 天 2 小时 / 26 小时 11 分 / 3 分 20 秒 / 不到 1 分。 */
    public static String duration(Context c, long sec) {
        if (sec <= 0) return L10n.tr(c, "不到 1 分", "不到 1 分", "under 1 min");
        long d = sec / 86400, h = (sec % 86400) / 3600, m = (sec % 3600) / 60;
        String s1 = L10n.tr(c, " 天 ", " 天 ", " d "), s2 = L10n.tr(c, " 小时 ", " 小時 ", " h ");
        String s3 = L10n.tr(c, " 分", " 分", " min"), s4 = L10n.tr(c, " 秒", " 秒", " s");
        if (d > 0) return d + s1 + h + s2 + (h > 0 ? "" : m + s3);
        if (h > 0) return h + s2 + m + s3;
        if (m > 0) return m + s3 + (m < 10 ? " " + (sec % 60) + s4 : "");
        return sec + s4;
    }

    /** 暂停：不再从队列取新链接，正在请求的几条会自然结束；进度和剩余队列都保留。 */
    public static void pause(Context c) {
        if (!running || paused) return;
        pausedDone = PROGRESS_DONE.get();
        paused = true;
        bumpVersion();
    }

    /** 继续：如果旧线程还在收尾就让它接着跑；已经退出则重新拉起会话线程。 */
    public static void resume(Context c) {
        if (!running || !paused) return;
        paused = false;
        bumpVersion();
        ensureSessionThread(c.getApplicationContext());
    }

    public static void start(final Context c, final List<Target> targets, final boolean force) {
        start(c, targets, force, mode(c), true);
    }

    public static void start(final Context c, final List<Target> targets, final boolean force, final String mode) {
        start(c, targets, force, mode, true);
    }

    public static void start(final Context c, final List<Target> targets, final boolean force,
                             final String mode, final boolean prune) {
        if (running) return;
        final List<Target> work = new ArrayList<Target>();
        Set<String> uniq = new HashSet<String>();
        for (Target t : targets) {
            if (t == null || t.url == null || t.url.length() == 0) continue;
            String u = canonical(t.url);
            if (uniq.add(u)) {
                t.url = u;
                work.add(t);
            }
        }
        if (work.isEmpty()) return;
        final Context app = c.getApplicationContext();
        final Set<String> current = new HashSet<String>(uniq);
        HOST_SEMS.clear();
        HOST_FAILS.clear();
        HOST_BAD.clear();
        LIVE.clear();
        SESSION_RESULTS.clear();
        sessionWork = work;
        sessionPending = work;
        sessionSlow = false;
        sessionFirstDone = false;
        sessionForce = force;
        sessionMode = mode;
        sessionPrune = prune;
        sessionSubset = !prune;
        sessionNeedsArchive = !sessionSubset;
        sessionPrevComplete = sessionSubset || LinkStore.get(app).lastSessionComplete();
        if (!sessionSubset) LinkStore.get(app).beginSession(work.size(), mode);
        sessionCurrent = current;
        running = true;
        paused = false;
        pausedDone = 0;
        preparing = true;
        startedAt = System.currentTimeMillis();
        PROGRESS_DONE.set(0);
        progressTotal = work.size();
        bumpVersion();
        LinkHealthService.start(app);
        ensureSessionThread(app);
    }

    private static volatile boolean sessionNeedsArchive = false;
    private static volatile boolean sessionPrevComplete = false;
    private static volatile Set<String> sessionCurrent = null;

    private static void bumpVersion() { VERSION.incrementAndGet(); }

    private static void ensureSessionThread(final Context c) {
        synchronized (SESSION_LOCK) {
            if (!running || paused || sessionThreadRunning) return;
            sessionThreadRunning = true;
            new Thread(new Runnable() {
                @Override public void run() { runSession(c); }
            }, "link-health-run").start();
        }
    }

    private static void runSession(Context c) {
        try {
            if (sessionNeedsArchive) {
                sessionNeedsArchive = false;
                // 新一轮开始前，上一轮结果单独归档，再把当前表重置为未检测。
                LinkStore.get(c).archiveAndReset(sessionPrevComplete);
                if (sessionPrune && sessionCurrent != null) LinkStore.get(c).prune(sessionCurrent);
                LIVE.clear();
                preparing = false;
                bumpVersion();
            } else {
                preparing = false;
                bumpVersion();
            }
            while (running) {
                if (paused) {
                    flushWrites(c);
                    return;
                }
                List<Target> pending = sessionPending == null ? new ArrayList<Target>() : sessionPending;
                if (pending.isEmpty()) {
                    if (!sessionSlow && !sessionFirstDone) {
                        sessionFirstDone = true;
                        List<Target> retry = buildRetryList();
                        if (!retry.isEmpty()) {
                            sessionPending = retry;
                            sessionSlow = true;
                            progressTotal = sessionWork.size() + retry.size();
                            continue;
                        }
                    }
                    break;
                }
                RoundOutcome out = runRound(c, pending, sessionSlow,
                        sessionSlow ? true : sessionForce, sessionMode);
                SESSION_RESULTS.putAll(out.found);
                if (paused) {
                    sessionPending = out.remaining;
                    flushWrites(c);
                    return;
                }
                sessionPending = out.remaining;
                if (!sessionSlow) {
                    sessionFirstDone = true;
                    List<Target> retry = buildRetryList();
                    if (!retry.isEmpty()) {
                        sessionPending = retry;
                        sessionSlow = true;
                        progressTotal = sessionWork.size() + retry.size();
                        continue;
                    }
                }
            }
            flushWrites(c);
            // 只有整条队列都跑完、且不是暂停退出时才标记完成；
            // 异常退出或进程被杀都不会写这个标记。
            if (!paused && !sessionSubset) LinkStore.get(c).finishSession(progressDone());
            running = false;
            paused = false;
            preparing = false;
            bumpVersion();
            LinkHealthService.stop(c);
        } catch (Throwable e) {
            try { flushWrites(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealth"); }
            running = false;
            paused = false;
            preparing = false;
            bumpVersion();
            LinkHealthService.stop(c);
        } finally {
            synchronized (SESSION_LOCK) {
                sessionThreadRunning = false;
            }
            if (running && !paused) ensureSessionThread(c);
        }
    }

    private static List<Target> buildRetryList() {
        List<Target> retry = new ArrayList<Target>();
        for (Target t : sessionWork) {
            Result r = SESSION_RESULTS.get(t.url);
            if (r != null && needsSlow(r.status, sessionMode)) retry.add(t);
        }
        if (MODE_BALANCED.equals(sessionMode) && retry.size() > 2500) {
            retry = new ArrayList<Target>(retry.subList(0, 2500));
        }
        return retry;
    }

    private static final class RoundOutcome {
        Map<String, Result> found = new ConcurrentHashMap<String, Result>();
        List<Target> remaining = new ArrayList<Target>();
    }

    private static RoundOutcome runRound(final Context c, List<Target> work,
                                         final boolean slow, final boolean noCache,
                                         final String mode) {
        final RoundOutcome out = new RoundOutcome();
        final ConcurrentLinkedQueue<Target> queue = new ConcurrentLinkedQueue<Target>(work);
        /* 线程上限不能只按队列长度来：没导入应用库时队列只有一百多条内置链接，
           以前会一次开 128 条线程，每条线程一份栈 + 一个连接池，低配机直接 OOM 崩掉。
           现在按「CPU 核数 × 4」封顶，最少 4 条，最多 48 条，小队列也不会炸。 */
        int cores = Runtime.getRuntime().availableProcessors();
        int cap = Math.max(4, Math.min(48, cores * 4 + 2));
        final int workers = Math.max(1, Math.min(Math.min(THREADS, cap), work.size()));
        final CountDownLatch done = new CountDownLatch(workers);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        for (int i = 0; i < workers; i++) {
            pool.execute(new Runnable() {
                @Override public void run() {
                    try {
                        while (!paused) {
                            Target t = queue.poll();
                            if (t == null) break;
                            Result r = null;
                            try {
                                r = probeWithCache(c, t.url, slow, noCache, mode);
                            } catch (Throwable e) {
                                r = fail(t.url, UNKNOWN, friendly(e));
                            } finally {
                                if (r == null) r = fail(t.url, UNKNOWN, "unknown");
                                if (slow) r.retries = Math.max(1, r.retries);
                                out.found.put(t.url, r);
                                LIVE.put(t.url, r);
                                PROGRESS_DONE.incrementAndGet();
                                bumpVersion();
                                enqueueWrite(c, r);
                            }
                        }
                    } finally {
                        done.countDown();
                    }
                }
            });
        }
        try { done.await(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealth"); }
        pool.shutdown();
        out.remaining = new ArrayList<Target>(queue);
        flushWrites(c);
        return out;
    }

    private static boolean needsSlow(String status, String mode) {
        if (MODE_FAST.equals(mode)) return false;
        return needsSlow(status);
    }

    private static boolean needsSlow(String status) {
        return TIMEOUT.equals(status) || CONNECT.equals(status) || SERVER.equals(status)
                || UNKNOWN.equals(status) || DNS.equals(status);
    }

    private static Result probeWithCache(Context c, String url, boolean slow, boolean noCache, String mode) {
        if (!noCache) {
            Result old = result(c, url);
            if (old != null && old.checkedAt > 0 && isFresh(old)) return old;
        }
        String host = hostOf(url);
        if (HOST_BAD.contains(host)) {
            return fail(url, CONNECT, "同域连续连接失败，未逐条重试");
        }
        Semaphore sem = hostSem(host);
        try {
            if (!sem.tryAcquire(4, TimeUnit.SECONDS)) {
                return fail(url, RATE, "同域并发排队超时");
            }
        } catch (Throwable ignored) {
            return fail(url, RATE, "同域并发排队失败");
        }
        try {
            Result r = probe(url, slow, mode);
            noteHost(host, r.status);
            return r;
        } finally {
            sem.release();
        }
    }

    private static Semaphore hostSem(String host) {
        Semaphore s = HOST_SEMS.get(host);
        if (s == null) {
            synchronized (HOST_SEMS) {
                s = HOST_SEMS.get(host);
                if (s == null) {
                    s = new Semaphore(maxPerHost(host));
                    HOST_SEMS.put(host, s);
                }
            }
        }
        return s;
    }

    private static int maxPerHost(String host) {
        if (host == null) return 6;
        String h = host.toLowerCase(Locale.ROOT);
        if (h.contains("doubaocdn") || h.contains("lanzou") || h.contains("lanzoux")
                || h.contains("lanzouy") || h.contains("github") || h.contains("githubusercontent")
                || h.contains("aliyuncs") || h.contains("cloudfront") || h.contains("jsdelivr")
                || h.contains("gitee") || h.contains("bing") || h.contains("google")) return 24;
        return 6;
    }

    private static void noteHost(String host, String status) {
        if (status == null || host == null || host.length() == 0) return;
        if (CONNECT.equals(status)) {
            AtomicInteger n = HOST_FAILS.get(host);
            if (n == null) {
                n = new AtomicInteger(0);
                AtomicInteger old = HOST_FAILS.putIfAbsent(host, n);
                if (old != null) n = old;
            }
            if (n.incrementAndGet() >= 5) HOST_BAD.add(host);
        } else if (OK.equals(status) || BLOCKED.equals(status) || CAPTCHA.equals(status)
                || RATE.equals(status) || DEAD.equals(status)) {
            AtomicInteger n = HOST_FAILS.get(host);
            if (n != null) n.set(0);
            HOST_BAD.remove(host);
        }
    }

    private static boolean isFresh(Result r) {
        if (r == null || r.checkedAt <= 0) return false;
        long age = System.currentTimeMillis() - r.checkedAt;
        long ttl;
        if (OK.equals(r.status)) ttl = 7 * DAY;
        else if (DEAD.equals(r.status)) ttl = 12 * HOUR;
        else if (SUSPECT.equals(r.status)) ttl = 6 * HOUR;
        else if (TLS.equals(r.status) || INVALID.equals(r.status)) ttl = 6 * HOUR;
        else if (DNS.equals(r.status) || TIMEOUT.equals(r.status) || CONNECT.equals(r.status)) ttl = 2 * HOUR;
        else if (SERVER.equals(r.status)) ttl = 1 * HOUR;
        else ttl = 30 * MIN;
        return age >= 0 && age <= ttl;
    }

    private static final class HttpInfo {
        int code = 0;
        String body = "";
        String server = "";
        Throwable error;
    }

    /**
     * 三种检测方式：
     *  - fast：只发 HEAD，最快，但会漏掉“200 但正文说文件不存在”的软失效；
     *  - balanced：HEAD 快筛，只对文件站和可疑状态补 GET，3–5 分钟；
     *  - accurate：全量 GET 1KB，404/410 再确认一次，最准但 8–15 分钟。
     */
    private static Result probe(String url, boolean slow, String mode) {
        String host = hostOf(url);
        boolean fast = MODE_FAST.equals(mode);
        boolean accurate = MODE_ACCURATE.equals(mode);
        HttpInfo info = fetch(url, fast ? "HEAD" : "GET", slow);
        if (info.error != null) return fromError(url, info.error);

        if (fast && (info.code == 405 || info.code == 501)) {
            // 少数服务器不支持 HEAD，退回 GET 才不会把正常链接误判成受限。
            info = fetch(url, "GET", slow);
            if (info.error != null) return fromError(url, info.error);
        } else if (!fast && !accurate && info.code >= 200 && info.code < 400) {
            // 均衡模式：普通 2xx 不读正文；文件站要读正文，避免 200 软失效漏判。
            if (isFileHost(host)) {
                info = fetch(url, "GET", slow);
                if (info.error != null) return fromError(url, info.error);
            }
        } else if (!fast && !accurate) {
            // 均衡模式：HEAD 已经失败，用 GET 复核，避免 HEAD 403/404 的假失败。
            info = fetch(url, "GET", slow);
            if (info.error != null) return fromError(url, info.error);
        }

        boolean captcha = looksCaptcha(info.body == null ? "" : info.body.toLowerCase(Locale.ROOT),
                info.server, info.code);
        if (accurate && (info.code == 404 || info.code == 410) && !captcha) {
            // 精准模式：死链再确认一次，排除 WAF 或瞬时的假 404。
            HttpInfo again = fetch(url, "GET", slow);
            if (again.error == null) {
                info = again;
                captcha = looksCaptcha(info.body == null ? "" : info.body.toLowerCase(Locale.ROOT),
                        info.server, info.code);
            }
        }
        return classify(url, info, captcha);
    }

    private static HttpInfo fetch(String url, String method, boolean slow) {
        HttpInfo info = new HttpInfo();
        Response resp = null;
        try {
            Request.Builder b = new Request.Builder()
                    .url(url)
                    .header("User-Agent", UA)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7");
            if ("HEAD".equals(method)) {
                b.head();
            } else {
                b.header("Range", "bytes=0-1023").get();
            }
            resp = (slow ? SLOW : FAST).newCall(b.build()).execute();
            info.code = resp.code();
            info.server = resp.header("Server", "");
            info.body = "HEAD".equals(method) ? "" : readBody(resp, 2048);
        } catch (Throwable e) {
            info.error = e;
        } finally {
            if (resp != null) try { if (resp.body() != null) resp.body().close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealth"); }
        }
        return info;
    }

    private static Result classify(String url, HttpInfo info, boolean captcha) {
        Result r = new Result();
        r.url = url;
        r.checkedAt = System.currentTimeMillis();
        r.code = info.code;
        String low = info.body == null ? "" : info.body.toLowerCase(Locale.ROOT);
        boolean softDead = looksSoftDead(low);
        boolean weakDead = looksWeakDead(low);
        boolean password = looksPassword(low);
        if (info.code >= 200 && info.code < 400) {
            if (captcha) {
                r.status = CAPTCHA;
                r.message = "站点返回人机验证/反爬页面，未判失效";
            } else if (softDead) {
                r.status = DEAD;
                r.message = "页面明确提示文件不存在或分享已取消";
            } else if (weakDead) {
                r.status = SUSPECT;
                r.message = "页面有不存在/找不到的字样，但证据不足，未直接判失效";
            } else if (password) {
                r.status = BLOCKED;
                r.message = "需要提取码或登录才能访问，未判失效";
            } else {
                r.status = OK;
            }
        } else if (info.code == 401 || info.code == 407) {
            r.status = BLOCKED;
            r.message = "需要登录或授权，未判失效";
        } else if (info.code == 403) {
            r.status = captcha ? CAPTCHA : BLOCKED;
            r.message = captcha ? "被反爬验证拦住，未判失效" : "服务器拒绝访问，未判失效";
        } else if (info.code == 404 || info.code == 410) {
            if (captcha) {
                r.status = CAPTCHA;
                r.message = "404 页面带反爬特征，未判失效";
            } else {
                r.status = DEAD;
                r.message = "HTTP " + info.code + "，确认资源不存在";
            }
        } else if (info.code == 408) {
            r.status = TIMEOUT;
            r.message = "服务器响应超时，未判失效";
        } else if (info.code == 429) {
            r.status = RATE;
            r.message = "请求过多/被限流，未判失效";
        } else if (info.code == 451) {
            r.status = BLOCKED;
            r.message = "因地区或政策限制，未判失效";
        } else if (info.code >= 500) {
            r.status = SERVER;
            r.message = "服务端 " + info.code + "，未判失效";
        } else if (info.code == 400 || info.code == 414) {
            r.status = INVALID;
            r.message = "地址格式或长度异常";
        } else {
            r.status = BLOCKED;
            r.message = "HTTP " + info.code + "，未判失效";
        }
        return r;
    }

    private static Result fromError(String url, Throwable e) {
        if (e instanceof UnknownHostException) return fail(url, DNS, "域名无法解析（可能是网络/地区问题，未判失效）");
        if (e instanceof SocketTimeoutException) return fail(url, TIMEOUT, "连接或读取超时，未判失效");
        if (e instanceof ConnectException) return fail(url, CONNECT, "服务器拒绝连接，未判失效");
        if (e instanceof NoRouteToHostException) return fail(url, CONNECT, "网络不可达，未判失效");
        if (e instanceof SocketException) return fail(url, CONNECT, "连接被重置，未判失效");
        if (e instanceof SSLException) return fail(url, TLS, "证书或 TLS 握手失败，未判失效");
        if (e instanceof IOException) return fail(url, UNKNOWN, "网络异常：" + friendly(e));
        return fail(url, UNKNOWN, friendly(e));
    }

    private static boolean isFileHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        return h.contains("lanzou") || h.contains("lanzoux") || h.contains("lanzouy")
                || h.contains("baidu") || h.contains("pan.quark") || h.contains("quark")
                || h.contains("aliyundrive") || h.contains("123pan") || h.contains("weiyun")
                || h.contains("xunlei") || h.contains("thunder");
    }

    private static String readBody(Response resp, int max) {
        try {
            if (resp.body() == null) return "";
            BufferedSource src = resp.body().source();
            return src.readUtf8(max);
        } catch (Throwable e) {
            return "";
        } finally {
            try { if (resp.body() != null) resp.body().close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealth"); }
        }
    }

    private static boolean looksCaptcha(String low, String server, int code) {
        if (low == null) return false;
        String s = server == null ? "" : server.toLowerCase(Locale.ROOT);
        if (code != 403 && code != 429 && code != 503 && code != 404) return false;
        return low.contains("cf-chl") || low.contains("challenge-platform")
                || low.contains("captcha") || low.contains("人机验证")
                || low.contains("访问验证") || low.contains("安全验证")
                || s.contains("cloudflare");
    }

    private static boolean looksSoftDead(String low) {
        if (low == null || low.length() == 0) return false;
        return low.contains("文件不存在") || low.contains("文件已删除")
                || low.contains("分享已取消") || low.contains("分享文件已被取消")
                || low.contains("链接已失效") || low.contains("该文件不存在")
                || low.contains("文件已被取消") || low.contains("file has been removed")
                || low.contains("file has been deleted") || low.contains("link is dead");
    }

    private static boolean looksWeakDead(String low) {
        if (low == null || low.length() == 0) return false;
        return low.contains("页面不存在") || low.contains("您访问的页面不存在")
                || low.contains("file not found") || low.contains("does not exist")
                || low.contains("not found");
    }

    private static boolean looksPassword(String low) {
        if (low == null || low.length() == 0) return false;
        return low.contains("请输入密码") || low.contains("输入提取码")
                || low.contains("提取码") || low.contains("请输入提取码")
                || low.contains("password required");
    }

    private static String hostOf(String url) {
        try { return new URL(url).getHost(); } catch (Throwable e) { return ""; }
    }

    private static Result fail(String url, String status, String message) {
        Result r = new Result();
        r.url = url;
        r.status = status;
        r.checkedAt = System.currentTimeMillis();
        r.message = message == null ? "" : message;
        return r;
    }

    private static String friendly(Throwable e) {
        String m = e == null ? "" : e.getClass().getSimpleName();
        String s = e == null ? "" : e.getMessage();
        if (s != null && s.length() > 0) m += ": " + s;
        return m.length() > 180 ? m.substring(0, 180) : m;
    }

    private static void enqueueWrite(Context c, Result r) {
        if (r == null) return;
        List<Result> batch = null;
        synchronized (WRITE_LOCK) {
            WRITE_QUEUE.add(r);
            if (WRITE_QUEUE.size() >= WRITE_BATCH) {
                batch = new ArrayList<Result>(WRITE_QUEUE);
                WRITE_QUEUE.clear();
            }
        }
        if (batch != null) LinkStore.get(c).putAll(batch);
    }

    private static void flushWrites(Context c) {
        List<Result> batch = null;
        synchronized (WRITE_LOCK) {
            if (!WRITE_QUEUE.isEmpty()) {
                batch = new ArrayList<Result>(WRITE_QUEUE);
                WRITE_QUEUE.clear();
            }
        }
        if (batch != null) LinkStore.get(c).putAll(batch);
    }

    public static void clear(Context c) {
        LIVE.clear();
        LinkStore.get(c).clear();
    }

    /** 详情页用：只查本页链接，有缓存先显示，不启动整库任务。 */
    public interface PageListener { void onResult(Target t, Result r); }

    private static final ExecutorService QUICK = Executors.newFixedThreadPool(4);
    private static final Set<String> QUICK_IN_FLIGHT = java.util.Collections.newSetFromMap(
            new ConcurrentHashMap<String, Boolean>());

    public static void quickCheck(final Context c, List<Target> targets, final PageListener listener) {
        if (targets == null || listener == null) return;
        final Context app = c.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        Set<String> seen = new HashSet<String>();
        for (final Target t : targets) {
            if (t == null || t.url == null || t.url.length() == 0) continue;
            final String u = canonical(t.url);
            if (!seen.add(u)) continue;
            Result cached = result(app, u);
            if (cached != null && cached.checkedAt > 0 && isFresh(cached)) {
                final Result cr = cached;
                main.post(new Runnable() { @Override public void run() { listener.onResult(t, cr); } });
                continue;
            }
            if (!QUICK_IN_FLIGHT.add(u)) continue;
            QUICK.execute(new Runnable() {
                @Override public void run() {
                    Result r;
                    try { r = probeWithCache(app, u, false, true, MODE_ACCURATE); }
                    catch (Throwable e) { r = fail(u, UNKNOWN, friendly(e)); }
                    finally { QUICK_IN_FLIGHT.remove(u); }
                    LIVE.put(u, r);
                    bumpVersion();
                    LinkStore.get(app).put(r);
                    final Result fr = r;
                    main.post(new Runnable() { @Override public void run() { listener.onResult(t, fr); } });
                }
            });
        }
    }

    /** 软件库顶部的小标识：只有确认失效才报红，异常类单独显示数量。 */
    public static TextView badge(final android.app.Activity a, final Palette p) {
        int dead = deadCount(a);
        int issues = issueCount(a);
        int checked = checkedCount(a);
        String text;
        if (running) text = L10n.tr(a, "链接体检 · 检测中 ", "連結體檢 · 檢測中 ", "Link check · checking ")
                + progressDone() + "/" + progressTotal;
        else if (dead > 0) text = L10n.tr(a, "链接体检 · 失效 ", "連結體檢 · 失效 ", "Link check · dead ") + dead;
        else if (issues > 0) text = L10n.tr(a, "链接体检 · 异常 ", "連結體檢 · 異常 ", "Link check · issues ") + issues;
        else if (checked > 0) text = L10n.tr(a, "链接体检 · 无失效", "連結體檢 · 無失效", "Link check · no dead links");
        else text = L10n.tr(a, "链接体检", "連結體檢", "Link check");
        final TextView chip = Ui.tv(a, text, 11.5f, dead > 0 ? 0xFFC43B2E : p.chipText, true);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        chip.setBackground(Ui.bg(a, dead > 0 ? 0xFFF8E3DF : p.chipBg, 16));
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { a.startActivity(new android.content.Intent(a, LinkHealthActivity.class)); }
                catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealth"); }
            }
        });
        return chip;
    }

    // ---------- 收集入口 ----------
    /** 收集链接时的进度：done 已扫过的条目数，total 应用库总条数。 */
    public interface LoadProgress { void onProgress(int done, int total); }

    public static List<Target> targets(Context c) {
        return targets(c, null);
    }

    public static List<Target> targets(final Context c, final LoadProgress lp) {
        List<Target> out = new ArrayList<Target>();
        DataStore d = DataStore.get(c);
        String pApps = L10n.tr(c, "应用库", "應用庫", "Apps");
        String pAi = L10n.tr(c, "AI 站点", "AI 站點", "AI sites");
        String pFurryCn = L10n.tr(c, "Furry 网站 · 国内", "Furry 網站 · 國內", "Furry sites · domestic");
        String pFurryEn = L10n.tr(c, "Furry 网站 · 国外", "Furry 網站 · 國外", "Furry sites · overseas");
        String pWorks = L10n.tr(c, "关于页 · 其他作品", "關於頁 · 其他作品", "About · other works");
        String pAccounts = L10n.tr(c, "关于页 · 官方账号", "關於頁 · 官方帳號", "About · official accounts");
        String pPlugins = L10n.tr(c, "插件下载", "外掛下載", "Plugin downloads");
        String pCe = L10n.tr(c, "CE 详情", "CE 詳情", "CE detail");
        String pLite = L10n.tr(c, "关于页 · 精简版", "關於頁 · 精簡版", "About · lite edition");
        String pWifi = L10n.tr(c, "插件详情 · WIFI 共享屏幕", "外掛詳情 · WIFI 共享螢幕", "Plugin detail · Wi-Fi screen");
        String pSource = L10n.tr(c, "开源信息", "開源資訊", "Open source");
        /* 全库都收：八万条应用按游标流式扫，一边扫一边回调进度，
           不再像以前那样只取前 5000 条，也不会把整库读进内存。 */
        final List<Target> appTargets = new ArrayList<Target>();
        final Context ctx = c;
        try {
        d.db().each(new AppDb.RowVisitor() {
            @Override public void visit(DataStore.Software s) {
                int i = (int) s.id;
                if (Pages.isUrl(s.link)) add(appTargets, s.name, s.category, pApps, s.link, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
                if (Pages.isUrl(s.backupLink)) add(appTargets, s.name, L10n.tr(ctx, "备用入口", "備用入口", "Backup"), pApps, s.backupLink, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
                for (DataStore.Link l : s.links) {
                    if (Pages.isUrl(l.url)) add(appTargets, s.name, l.label, pApps, l.url, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
                }
                for (String e : s.evidence) if (Pages.isUrl(e)) add(appTargets, s.name, L10n.tr(ctx, "核查来源", "核查來源", "Evidence"), pApps, e, s.iconRes, DetailActivity.TYPE_APP, i, "", s.pkg);
            }
        }, lp == null ? null : new AppDb.Progress() {
            @Override public void onProgress(int done, int total) { lp.onProgress(done, total); }
        });
        } catch (Throwable ignored) {
            /* 没导入库包、库文件损坏、表缺失：应用库这一块直接跳过，
               内置的 Furry 站点、插件、关于页链接照常体检，界面不再崩。 */
            try { AppLog.add("LH", "apps scan skipped"); } catch (Throwable ignored2) { com.clearblue.furrygamehub.core.Err.silent(ignored2, "LinkHealth"); }
        }
        out.addAll(appTargets);
        for (int i = 0; i < d.aiSites.size(); i++) {
            DataStore.AiSite s = d.aiSites.get(i);
            for (Map.Entry<String, String> e : s.fields.entrySet()) {
                if (Pages.isUrl(e.getValue())) add(out, s.name, e.getKey(), pAi, e.getValue(), s.iconRes, DetailActivity.TYPE_AI, i, "", "");
            }
        }
        for (int i = 0; i < d.domestic.size(); i++) {
            DataStore.FurrySite s = d.domestic.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, L10n.tr(c, "国内站点", "國內站點", "Domestic"), pFurryCn, s.link, "", DetailActivity.TYPE_FURRY, i, "", "");
        }
        for (int i = 0; i < d.foreign.size(); i++) {
            DataStore.FurrySite s = d.foreign.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, L10n.tr(c, "国外站点", "國外站點", "Overseas"), pFurryEn, s.link, "", DetailActivity.TYPE_FURRY, d.domestic.size() + i, "", "");
        }
        for (int i = 0; i < d.works.size(); i++) {
            DataStore.Work s = d.works.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, s.group, pWorks, s.link, "", DetailActivity.TYPE_WORK, i, "", "");
            for (String u : s.links) if (Pages.isUrl(u)) add(out, s.name, s.group, pWorks, u, "", DetailActivity.TYPE_WORK, i, "", "");
        }
        for (int i = 0; i < d.accounts.size(); i++) {
            DataStore.Work s = d.accounts.get(i);
            if (Pages.isUrl(s.link)) add(out, s.name, s.group, pAccounts, s.link, "", DetailActivity.TYPE_ACCOUNT, i, "", "");
            for (String u : s.links) if (Pages.isUrl(u)) add(out, s.name, s.group, pAccounts, u, "", DetailActivity.TYPE_ACCOUNT, i, "", "");
        }
        for (int i = 0; i < PluginWare.ALL.size(); i++) {
            PluginWare.Item it = PluginWare.ALL.get(i);
            String name = safe(c.getString(it.nameRes));
            add(out, name, L10n.tr(c, "插件下载 · ARM64", "外掛下載 · ARM64", "Plugin download · ARM64"), pPlugins, it.apkUrl, iconName(it), DetailActivity.TYPE_PLUGIN, i, it.key, it.pkgForDevice());
            if (it.urlX86 != null && !it.urlX86.equals(it.apkUrl))
                add(out, name + " · x86_64", L10n.tr(c, "插件下载 · x86_64", "外掛下載 · x86_64", "Plugin download · x86_64"), pPlugins, it.urlX86, iconName(it), DetailActivity.TYPE_PLUGIN, i, it.key, it.pkgForDevice());
            if ("wifiscreen".equals(it.key)) {
                add(out, name, L10n.tr(c, "网页端", "網頁端", "Web viewer"), pWifi, DetailActivity.WIFISCREEN_WEB_URL, iconName(it), DetailActivity.TYPE_PLUGIN, i, it.key, it.pkgForDevice());
                add(out, name, L10n.tr(c, "电脑端", "電腦端", "Desktop"), pWifi, DetailActivity.WIFISCREEN_DESKTOP_URL, iconName(it), DetailActivity.TYPE_PLUGIN, i, it.key, it.pkgForDevice());
            }
        }
        if (Pages.isUrl(CeInfo.URL)) add(out, CeInfo.title(c), "CE", pCe, CeInfo.URL, "", DetailActivity.TYPE_CE, -1, "", "");
        if (Pages.isUrl(CeInfo.LITE_APK_URL)) add(out, CeInfo.title(c), "Lite APK", pCe, CeInfo.LITE_APK_URL, "", DetailActivity.TYPE_CE, -1, "", "");
        if (Pages.isUrl(CeInfo.MAIN_LITE_URL)) add(out, CeInfo.title(c), "Lite", pLite, CeInfo.MAIN_LITE_URL, "", DetailActivity.TYPE_CE, -1, "", "");
        for (String[] row : PageAbout.linkRows(c))
            add(out, row[0], row[2], row[1], row[3], "", "", -1, "", "");
        if (Pages.isUrl(OpenSourceActivity.REPO_URL))
            add(out, "FurryGameHub GitHub", L10n.tr(c, "源码", "原始碼", "Source"), pSource, OpenSourceActivity.REPO_URL, "", "", -1, "", "");
        return out;
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String iconName(PluginWare.Item it) {
        try { return "plugin:" + it.key; } catch (Throwable e) { return ""; }
    }

    private static void add(List<Target> out, String title, String section, String page, String url, String icon,
                            String type, int index, String pluginKey, String pkg) {
        if (!Pages.isUrl(url)) return;
        Target t = new Target();
        t.title = title == null ? "" : title;
        t.section = section == null ? "" : section;
        t.page = page == null ? "" : page;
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
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealth"); }
            return R.drawable.ic_generic_50;
        }
        if (t.iconRes != null && t.iconRes.length() > 0) {
            int id = Ui.drawable(c, t.iconRes);
            if (id != 0) return id;
        }
        return R.drawable.ic_generic_50;
    }
}