package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 更新锁：默认锁着，只有管理层在「更新锁」里打开「全员更新」，或者把某个账号加进邀请名单，
 * 那台手机才查得到新版本；没解锁的人怎么点检测更新都只会看到「已经是最新版本」。
 *
 * 通道还是 MQTT 保留消息（每台 broker 各发一份，读的时候全量合并取 at 最新）：
 *   fgh/ulock/v1  {"on":0/1,"ids":["<ID>",…],"at":ms,"sg":签名}
 *
 * 本机缓存一份到 fgh_ulock，更新检测时先刷一次云端再判断，网络不通就按缓存算。
 */
public final class UpdateLock {

    public static final String TOPIC = "fgh/ulock/v1";
    private static final String PREF = "fgh_ulock";
    private static final String K_ON = "on";
    private static final String K_IDS = "ids";
    private static final String K_AT = "at";
    /* 版本上限：管理层选定「所有人都更新到这一版」，之后发再多新版都不越过它，
       直到管理层解除或换到下一版。字段单独签名（sg2），老客户端不认识 cap 也不会因此丢掉整条锁。 */
    private static final String K_CAP = "cap";
    private static final String K_CAP_NAME = "cname";
    private static final String K_CAP_URL = "curl";
    /* 备用下载地址：CDN 短链挂了的时候给人一条能自己打开的链接（云盘之类）。
       这条不做下载、只用来「用浏览器打开」，所以不套 CDN 白名单。 */
    private static final String K_FB = "fb";
    /* 云盘提取码/密码：备用地址所在网盘要密码时一并下发，留空就是没密码。 */
    private static final String K_PW = "pw";

    private UpdateLock() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static String sigText(boolean on, String ids, long at) {
        return "ulock|" + (on ? 1 : 0) + "|" + ids + "|" + at;
    }

    static String sigText2(int cap, long at) {
        return "ulock2|" + cap + "|" + at;
    }

    static String sigText3(String fb, long at) {
        return "ulock3|" + (fb == null ? "" : fb.trim()) + "|" + at;
    }

    static String sigText4(String pw, long at) {
        return "ulock4|" + (pw == null ? "" : pw.trim()) + "|" + at;
    }

    /** 本机缓存里的开关（不联网）。 */
    public static boolean cachedOpen(Context c) {
        return sp(c).getBoolean(K_ON, false);
    }

    public static java.util.List<String> cachedInvited(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString(K_IDS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (s.length() > 0) out.add(s);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
        return out;
    }

    public static long cachedAt(Context c) {
        return sp(c).getLong(K_AT, 0L);
    }

    /** 本机缓存里的版本上限（0 = 不锁，跟随最新）。 */
    public static int capCode(Context c) {
        return sp(c).getInt(K_CAP, 0);
    }

    public static String capName(Context c) {
        return sp(c).getString(K_CAP_NAME, "");
    }

    public static String capUrl(Context c) {
        return sp(c).getString(K_CAP_URL, "");
    }

    /** 备用下载地址（云盘短链之类）：直连不通时给人手动打开，不参与自动下载。 */
    public static String fallbackUrl(Context c) {
        String s = sp(c).getString(K_FB, "");
        return s == null ? "" : s.trim();
    }

    /** 云盘密码（留空 = 没有密码）。 */
    public static String fallbackPwd(Context c) {
        String s = sp(c).getString(K_PW, "");
        return s == null ? "" : s.trim();
    }

    /** 管理层给「全员更新」设的目标版本（0 = 跟随最新）。 */
    public static boolean capped(Context c) {
        return capCode(c) > 0 && capUrl(c).length() > 0;
    }

    /** 管理层自己永远能更新。 */
    public static boolean isMgmt(Context c) {
        try { return Mgmt.on(c); } catch (Throwable t) { return false; }
    }

    /** 按缓存判断「这台手机现在能不能更新」。 */
    public static boolean allowed(Context c) {
        if (isMgmt(c)) return true;
        if (cachedOpen(c)) return true;
        String me = "";
        try { me = ProfileStore.id(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
        return me.length() > 0 && cachedInvited(c).contains(me);
    }

    /** 是不是「被单独邀请」的那批人（更新邀请名单里，或全员已开）。 */
    public static boolean invited(Context c) {
        if (isMgmt(c) || cachedOpen(c)) return true;
        String me = "";
        try { me = ProfileStore.id(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
        return me.length() > 0 && cachedInvited(c).contains(me);
    }

    /** 顺手把状态写进缓存。 */
    private static void cache(Context c, boolean on, java.util.List<String> ids, long at) {
        cache(c, on, ids, at, 0, "", "", "");
    }

    private static void cache(Context c, boolean on, java.util.List<String> ids, long at,
                              int cap, String capName, String capUrl) {
        cache(c, on, ids, at, cap, capName, capUrl, fallbackUrl(c));
    }

    private static void cache(Context c, boolean on, java.util.List<String> ids, long at,
                              int cap, String capName, String capUrl, String fb) {
        cache(c, on, ids, at, cap, capName, capUrl, fb, fallbackPwd(c));
    }

    private static void cache(Context c, boolean on, java.util.List<String> ids, long at,
                              int cap, String capName, String capUrl, String fb, String pw) {
        JSONArray arr = new JSONArray();
        for (String s : ids) arr.put(s);
        sp(c).edit().putBoolean(K_ON, on).putString(K_IDS, arr.toString()).putLong(K_AT, at)
                .putInt(K_CAP, Math.max(0, cap))
                .putString(K_CAP_NAME, capName == null ? "" : capName)
                .putString(K_CAP_URL, capUrl == null ? "" : capUrl)
                .putString(K_FB, fb == null ? "" : fb.trim())
                .putString(K_PW, pw == null ? "" : pw.trim())
                .apply();
    }

    /** 联网读一次云端状态；读到就更新缓存，读不到就保持缓存。 */
    public static JSONObject refresh(Context c) {
        java.util.List<String> hosts = Announce.allHosts(c);
        /* 一台 broker 都没有也要往下走：Gitee 镜像里可能就有一份，不能因为云端空着就直接放弃 */
        final JSONObject[] best = new JSONObject[1];
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        for (int i = 0; i < hosts.size() && i < 8; i++) {
            final String host = CloudCard.hostOf(hosts.get(i));
            final int port = CloudCard.portOf(hosts.get(i));
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 4000);
                        byte[] raw = m.fetchBrokerOnly(TOPIC, 4000);
                        if (raw == null || raw.length == 0) return;
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        String sg = o.optString("sg", "");
                        String idsText = joinIds(o.optJSONArray("ids"));
                        if (sg.length() > 0
                                && !Sig.ok(sigText(o.optInt("on", 0) == 1, idsText, o.optLong("at", 0)), sg)) return;
                        if (!capOk(o)) return;
                        synchronized (lock) {
                            if (best[0] == null || o.optLong("at", 0) > best[0].optLong("at", 0)) best[0] = o;
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        for (Thread t : ts) {
            try { t.join(7000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
        }
        /* 云端那批都读完还没有（或都挂了），再补读一份 Gitee 镜像：更新锁的真相优先看它 */
        JSONObject mir = com.clearblue.furrygamehub.data.Mirrors.json(c, TOPIC);
        if (mir != null) {
            String sg = mir.optString("sg", "");
            String idsText = joinIds(mir.optJSONArray("ids"));
            boolean sigOk = sg.length() == 0
                    || Sig.ok(sigText(mir.optInt("on", 0) == 1, idsText, mir.optLong("at", 0)), sg);
            if (sigOk && capOk(mir)
                    && (best[0] == null || mir.optLong("at", 0) >= best[0].optLong("at", 0))) best[0] = mir;
        }
        JSONObject got = best[0];
        if (got != null) {
            int cap = Math.max(0, got.optInt("cap", 0));
            String cname = got.optString("cname", "");
            String curl = got.optString("curl", "");
            if (cap <= 0) { cname = ""; curl = ""; }
            cache(c, got.optInt("on", 0) == 1, listOf(got.optJSONArray("ids")), got.optLong("at", 0),
                    cap, cname, curl, fbOf(got), pwOf(got));
        }
        return got;
    }

    /**
     * 上限那段必须自带签名，签名不对就当「没有上限」（= 跟最新），
     * 而不是整条丢弃：整条丢了会让锁状态退回本机缓存，等于白同步。
     */
    /** 备用地址也自带签名；签名不对就当没设，别把它当成一条能自动下载的地址。 */
    private static String fbOf(JSONObject o) {
        String fb = o.optString("fb", "").trim();
        if (fb.length() == 0) return "";
        if (!(fb.startsWith("https://") || fb.startsWith("http://"))) return "";
        String sg3 = o.optString("sg3", "");
        if (sg3.length() == 0 || !Sig.ok(sigText3(fb, o.optLong("at", 0)), sg3)) return "";
        return fb;
    }

    /** 云盘密码也自带签名；签名不对就当没密码（反正也只是给人看一眼）。 */
    private static String pwOf(JSONObject o) {
        String pw = o.optString("pw", "").trim();
        if (pw.length() == 0) return "";
        String sg4 = o.optString("sg4", "");
        if (sg4.length() == 0 || !Sig.ok(sigText4(pw, o.optLong("at", 0)), sg4)) return "";
        return pw;
    }

    private static boolean capOk(JSONObject o) {
        int cap = Math.max(0, o.optInt("cap", 0));
        if (cap <= 0) return true;
        String sg2 = o.optString("sg2", "");
        return sg2.length() > 0 && Sig.ok(sigText2(cap, o.optLong("at", 0)), sg2);
    }

    /** 超过 maxAge 才去刷新（前台定期调用，别每次都连 8 台）。 */
    public static void refreshIfStale(final Context c, long maxAge) {
        if (System.currentTimeMillis() - cachedAt(c) < maxAge) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try { refresh(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
            }
        }).start();
    }

    /** 管理层保存：每台 broker 都发一份，再回读确认。 */
    public static void save(final Context c, final boolean on, final java.util.List<String> ids,
                            final CloudCard.Done cb) {
        /* 老的调用口：保持当前已经生效的上限与备用地址不变 */
        save(c, on, ids, capCode(c), capName(c), capUrl(c), fallbackUrl(c), fallbackPwd(c), cb);
    }

    public static void save(final Context c, final boolean on, final java.util.List<String> ids,
                            final int cap, final String capName, final String capUrl,
                            final CloudCard.Done cb) {
        save(c, on, ids, cap, capName, capUrl, fallbackUrl(c), fallbackPwd(c), cb);
    }

    public static void save(final Context c, final boolean on, final java.util.List<String> ids,
                            final int cap, final String capName, final String capUrl,
                            final String fb, final CloudCard.Done cb) {
        save(c, on, ids, cap, capName, capUrl, fb, fallbackPwd(c), cb);
    }

    public static void save(final Context c, final boolean on, final java.util.List<String> ids,
                            final int cap, final String capName, final String capUrl,
                            final String fb, final String pw, final CloudCard.Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                boolean fbOk = false;
                boolean giteeOk = false;
                try {
                    JSONArray arr = new JSONArray();
                    for (String s : ids) if (s != null && s.length() > 0) arr.put(s);
                    String idsText = joinIds(arr);
                    long at = System.currentTimeMillis();
                    JSONObject o = new JSONObject();
                    o.put("on", on ? 1 : 0);
                    o.put("ids", arr);
                    o.put("at", at);
                    o.put("sg", Sig.sign(sigText(on, idsText, at)));
                    int useCap = Math.max(0, cap);
                    if (useCap > 0 && capUrl != null && capUrl.length() > 0) {
                        o.put("cap", useCap);
                        o.put("cname", capName == null ? "" : capName);
                        o.put("curl", capUrl);
                        o.put("sg2", Sig.sign(sigText2(useCap, at)));
                    }
                    String useFb = fb == null ? "" : fb.trim();
                    fbOk = useFb.length() > 0
                            && (useFb.startsWith("https://") || useFb.startsWith("http://"));
                    if (!fbOk) useFb = "";
                    String usePw = pw == null ? "" : pw.trim();
                    if (fbOk) {
                        o.put("fb", useFb);
                        o.put("sg3", Sig.sign(sigText3(useFb, at)));
                        if (usePw.length() > 0) {
                            o.put("pw", usePw);
                            o.put("sg4", Sig.sign(sigText4(usePw, at)));
                        }
                    } else {
                        usePw = "";
                    }
                    final byte[] payload = o.toString().getBytes("UTF-8");
                    /* 先把 Gitee 那份写下去：它才是主通道，也是「保存成没成功」的依据。
                       以前是「某台 broker 连上了、发的时候顺带镜像」，8 台全连不上时
                       Gitee 一次都没试过，界面就报「都没写成功」——正是「别处 Gitee 好好的，
                       偏偏更新锁存不了」的根因。 */
                    try {
                        giteeOk = com.clearblue.furrygamehub.data.Mirrors.put(c, TOPIC, payload);
                    } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock");
                    }
                    /* 云端只做「能连就发」：多台并发、单台 3.5 秒、总共最多等 9 秒。
                       以前串行 8 台 × 6 秒，网络差时存一次要等近一分钟。 */
                    final java.util.concurrent.atomic.AtomicInteger cloudOk =
                            new java.util.concurrent.atomic.AtomicInteger(0);
                    java.util.List<Thread> pool = new java.util.ArrayList<Thread>();
                    for (String hp : Announce.allHosts(c)) {
                        final String host = CloudCard.hostOf(hp);
                        final int port = CloudCard.portOf(hp);
                        if (host.length() == 0) continue;
                        Thread th = new Thread(new Runnable() {
                            @Override public void run() {
                                Mq m = null;
                                try {
                                    m = Mq.openAuto(host, port, 3500);
                                    m.publishRetained(TOPIC, payload);
                                    cloudOk.incrementAndGet();
                                } catch (Throwable ignored) {
                                    com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock");
                                } finally {
                                    if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
                                }
                            }
                        }, "ulock-pub");
                        th.setDaemon(true);
                        pool.add(th);
                        th.start();
                    }
                    long deadline = System.currentTimeMillis() + 9000;
                    for (Thread th : pool) {
                        long left = deadline - System.currentTimeMillis();
                        if (left <= 0) break;
                        try { th.join(left); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
                    }
                    ok = cloudOk.get();
                    if (ok > 0 || giteeOk) {
                        boolean keep = cap > 0 && capUrl != null && capUrl.length() > 0;
                        cache(c, on, listOf(arr), at, keep ? cap : 0,
                                keep ? capName : "", keep ? capUrl : "", useFb);
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
                try {
                    com.clearblue.furrygamehub.core.AppLog.add("ULOCK", "更新锁 -> "
                            + (on ? "全员可更新" : "仅邀请可更新") + " · 邀请 " + ids.size() + " 人"
                            + " · 上限 " + (cap > 0 ? cap + " / " + capName : "跟随最新")
                            + (fbOk ? " · 备用地址已设" : ""));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
                if (cb != null) {
                    if (ok > 0 || giteeOk) {
                        String where = (giteeOk ? "Gitee" : "") + (giteeOk && ok > 0 ? " + " : "")
                                + (ok > 0 ? ok + " 台云端" : "");
                        String tail = cap > 0 && capUrl != null && capUrl.length() > 0
                                ? "，全部更新到 " + (capName == null || capName.length() == 0 ? String.valueOf(cap) : capName)
                                : "，版本跟随最新";
                        String extra = (!giteeOk && ok > 0) ? "；Gitee 这次没写进去"
                                : (ok == 0 ? "；云端这次没连上，客户端会从 Gitee 读，不影响生效" : "");
                        cb.ok((on ? "已开启全员更新" : "已关闭全员更新") + tail
                                + "（已写入 " + where + extra + "）");
                    } else {
                        String why = "";
                        try {
                            String probe = CloudCard.gtProbe(c);
                            if (probe != null && probe.length() > 0) why = "：" + probe;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "UpdateLock"); }
                        cb.fail("Gitee 和云端都没写成功" + why);
                    }
                }
            }
        }).start();
    }

    private static String joinIds(JSONArray arr) {
        if (arr == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (s.length() == 0) continue;
            if (b.length() > 0) b.append(',');
            b.append(s);
        }
        return b.toString();
    }

    private static java.util.List<String> listOf(JSONArray arr) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (s.length() > 0) out.add(s);
        }
        return out;
    }
}
