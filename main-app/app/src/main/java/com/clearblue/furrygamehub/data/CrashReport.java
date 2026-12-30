package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 崩溃共享：自己这边崩了，把一份精简记录发到云端，管理层（以及带「官方」称号的人）
 * 在「崩溃日志」页里能看到是谁、什么设备、什么时候、装的是哪版、崩在哪一行。
 *
 * 通道用 MQTT 保留消息：一条崩溃一条主题 fgh/crash/v1/&lt;ID&gt;-&lt;时间&gt;，
 * 这样管理层什么时候打开都能收到，不需要那时候人正好在线。
 *
 * 发送时机：崩溃发生当场尽力发一次（限时 1.8 秒，进程要走了不能等太久），
 * 没发出去的记在本机，下次启动由 {@link #flush} 补发。
 */
public final class CrashReport {

    private static final String PREF = "fgh_crash";
    /** 已经成功发出去的本机崩溃文件（避免同一份反复发）。 */
    private static final String SENT = "sent";
    /** 本机攒着还没发出去的文件名。 */
    private static final String QUEUE = "queue";
    public static final String TOPIC_ROOT = "fgh/crash/v1/";
    /** 同一台机器、同一个版本、同一个异常，只报一次；指纹存在本机。 */
    private static final String FP = "fp";
    private static final int FP_MAX = 40;

    private CrashReport() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static String safe(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < 48; i++) {
            char ch = s.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')
                    || ch == '-' || ch == '_') b.append(ch);
        }
        return b.length() == 0 ? "anon" : b.toString();
    }

    /** 一条崩溃的主题：带 ID 与毫秒时间，天然不覆盖别人的。 */
    public static String topic(String id, long at) {
        return TOPIC_ROOT + safe(id) + "-" + at;
    }

    /** 崩了：打包、发、发不出去就排队。整个方法绝不抛。 */
    public static void share(Context c, Throwable error, String threadName) {
        if (c == null) return;
        try {
            JSONObject o = pack(c, error, threadName, System.currentTimeMillis());
            /* 同一个人、同一台机器、同一个版本、同一个异常反复崩：只报一次，别把管理层的列表刷满 */
            String fp = fingerprint(o);
            if (seen(c, fp)) return;
            byte[] payload = o.toString().getBytes("UTF-8");
            String topic = topic(o.optString("id", ""), o.optLong("at", 0L));
            boolean ok = send(c, topic, payload, 1800);
            if (ok) remember(c, fp);
            else enqueue(c, topic, payload);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
    }

    /**
     * 一条崩溃的指纹：设备 + 版本 + 异常 + 堆栈里第一帧能定位的代码行。
     * 同一个地方蹦同样的错才算同一条；换个地方崩就算新的。
     */
    public static String fingerprint(JSONObject o) {
        if (o == null) return "";
        String dv = o.optString("dv", "");
        String ver = o.optString("ver", "");
        String msg = o.optString("msg", "");
        String line = "";
        String st = o.optString("st", "");
        if (st.length() > 0) {
            String[] rows = st.split("\n");
            for (String r : rows) {
                String t = r == null ? "" : r.trim();
                if (t.startsWith("at ")) {
                    line = t;
                    break;
                }
            }
        }
        String raw = dv + "|" + ver + "|" + msg + "|" + line;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(raw.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8 && i < d.length; i++) {
                b.append(String.format("%02x", d[i] & 0xFF));
            }
            return b.toString();
        } catch (Throwable t) {
            return Integer.toHexString(raw.hashCode());
        }
    }

    private static boolean seen(Context c, String fp) {
        if (fp == null || fp.length() == 0) return false;
        try {
            return sp(c).getStringSet(FP, new java.util.HashSet<String>()).contains(fp);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void remember(Context c, String fp) {
        if (fp == null || fp.length() == 0) return;
        try {
            java.util.Set<String> set = new java.util.HashSet<String>(
                    sp(c).getStringSet(FP, new java.util.HashSet<String>()));
            set.add(fp);
            while (set.size() > FP_MAX) {
                java.util.Iterator<String> it = set.iterator();
                if (it.hasNext()) { it.next(); it.remove(); }
            }
            sp(c).edit().putStringSet(FP, set).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
    }


    /** 打包一条记录：能拿到的都塞进去，拿不到的留空，不因为某个字段失败就整条丢掉。 */
    public static JSONObject pack(Context c, Throwable error, String threadName, long at) {
        JSONObject o = new JSONObject();
        try {
            String id = "";
            String name = "";
            try { id = ProfileStore.id(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            try { name = ProfileStore.name(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            if (name == null || name.trim().length() == 0) name = id;
            o.put("id", id == null ? "" : id);
            /* 昵称打码：定位靠 ID，不需要把用户昵称原样公开在公共 broker 上 */
            o.put("n", maskName(name));
            o.put("dv", android.os.Build.BRAND + " " + android.os.Build.MODEL);
            o.put("os", "Android " + android.os.Build.VERSION.RELEASE
                    + " (API " + android.os.Build.VERSION.SDK_INT + ")");
            String ver = "";
            try {
                android.content.pm.PackageInfo pi = c.getPackageManager()
                        .getPackageInfo(c.getPackageName(), 0);
                ver = pi.versionName + "（" + pi.versionCode + "）";
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            o.put("ver", ver);
            String th = "";
            try { th = TitleStore.self(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            o.put("ti", th == null ? "" : th);
            o.put("at", at);
            o.put("thr", threadName == null ? "" : threadName);
            String msg = error == null ? "" : String.valueOf(error);
            o.put("msg", trim(msg, 300));
            String st = "";
            try {
                java.io.StringWriter sw = new java.io.StringWriter();
                java.io.PrintWriter pw = new java.io.PrintWriter(sw);
                if (error != null) error.printStackTrace(pw);
                pw.flush();
                st = sw.toString();
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            o.put("st", trim(st, 2200));
            /* 屏幕尺寸顺手带上：小屏挤爆、折叠屏拉伸这类问题靠它判断 */
            try {
                android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
                o.put("scr", dm.widthPixels + "×" + dm.heightPixels + " @" + dm.densityDpi);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            /* 现场三样：当时在哪一页、最近走过什么路径、还剩多少内存。
               只有堆栈只能猜崩在哪个方法，有了路径才谈得上复现。 */
            try {
                o.put("pg", com.clearblue.furrygamehub.ui.Breadcrumb.last());
                o.put("path", trim(com.clearblue.furrygamehub.ui.Breadcrumb.trail(), 240));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            try {
                android.app.ActivityManager am = (android.app.ActivityManager)
                        c.getSystemService(Context.ACTIVITY_SERVICE);
                if (am != null) {
                    android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    o.put("mem", (mi.availMem / 1048576L) + "/" + (mi.totalMem / 1048576L) + " MB");
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
        } catch (Throwable ignored) {
            try { o.put("msg", String.valueOf(error)); } catch (Throwable ignored2) { com.clearblue.furrygamehub.core.Err.silent(ignored2, "CrashReport"); }
        }
        return o;
    }

    /** 昵称只留前两个字，剩下的打星：够认人，又不至于把昵称整段公开。 */
    private static String maskName(String name) {
        if (name == null) return "";
        String t = name.trim();
        if (t.length() <= 2) return t;
        if (t.length() <= 4) return t.substring(0, 1) + "**";
        return t.substring(0, 2) + "**";
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    /** 往云端丢一条；成功返回 true。 */
    private static boolean send(Context c, String topic, byte[] payload, int budgetMs) {
        int tries = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (tries++ >= 2) break;
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, Math.max(1200, budgetMs));
                m.publishRetained(topic, payload);
                return true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); } finally {
                if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            }
        }
        return false;
    }

    /** 发不出去就先存在本机，下次启动补发。最多留 6 条，老的先丢。 */
    private static void enqueue(Context c, String topic, byte[] payload) {
        try {
            JSONArray q = queue(c);
            JSONObject one = new JSONObject();
            one.put("t", topic);
            one.put("b", android.util.Base64.encodeToString(payload, android.util.Base64.NO_WRAP));
            q.put(one);
            while (q.length() > 6) q.remove(0);
            sp(c).edit().putString(QUEUE, q.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
    }

    private static JSONArray queue(Context c) {
        try {
            return new JSONArray(sp(c).getString(QUEUE, "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    /** 启动时补发：队列里攒着的 + 上次崩了但没发出去的那份。 */
    public static void flush(final Context c) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONArray q = queue(c);
                    JSONArray keep = new JSONArray();
                    for (int i = 0; i < q.length(); i++) {
                        JSONObject one = q.optJSONObject(i);
                        if (one == null) continue;
                        String topic = one.optString("t", "");
                        byte[] payload = null;
                        try {
                            payload = android.util.Base64.decode(one.optString("b", ""),
                                    android.util.Base64.NO_WRAP);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
                        if (topic.length() == 0 || payload == null) continue;
                        if (!send(c, topic, payload, 5000)) keep.put(one);
                    }
                    sp(c).edit().putString(QUEUE, keep.toString()).apply();

                    /* 本机崩溃目录里还没发过的那些（上次可能连接口都没来得及建） */
                    for (File f : com.clearblue.furrygamehub.core.CrashLog.recent(c)) {
                        if (f.length() <= 0) continue;
                        String name = f.getName();
                        if (sp(c).getStringSet(SENT, new java.util.HashSet<String>())
                                .contains(name)) continue;
                        String text = com.clearblue.furrygamehub.core.CrashLog.read(f);
                        if (text.length() == 0) continue;
                        JSONObject o = pack(c, null, "unknown", f.lastModified());
                        o.put("st", trim(text, 6000));
                        String fp = fingerprint(o);
                        if (seen(c, fp)) {
                            markSent(c, name);
                            continue;
                        }
                        byte[] payload = o.toString().getBytes("UTF-8");
                        String topic = topic(o.optString("id", ""), o.optLong("at", 0L));
                        if (!send(c, topic, payload, 5000)) continue;
                        remember(c, fp);
                        markSent(c, name);
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            }
        }).start();
    }

    private static void markSent(Context c, String name) {
        java.util.Set<String> set = new java.util.HashSet<String>(
                sp(c).getStringSet(SENT, new java.util.HashSet<String>()));
        set.add(name);
        while (set.size() > 60) {
            java.util.Iterator<String> it = set.iterator();
            if (it.hasNext()) { it.next(); it.remove(); }
        }
        sp(c).edit().putStringSet(SENT, set).apply();
    }

    /** 管理层读：把云端所有崩溃记录拉回来，最新的排前面。 */
    public static List<JSONObject> fetchAll(Context c) {
        return dedupe(fetchAllRaw(c));
    }

    /** 按指纹去重：同一次崩溃撞上「崩的瞬间没来得及记指纹、下次启动又补发一次」时只留最新那条。 */
    public static List<JSONObject> dedupe(List<JSONObject> raw) {
        if (raw == null) return new ArrayList<JSONObject>();
        java.util.LinkedHashMap<String, JSONObject> uniq =
                new java.util.LinkedHashMap<String, JSONObject>();
        for (int i = 0; i < raw.size(); i++) {
            JSONObject o = raw.get(i);
            if (o == null) continue;
            String fp = fingerprint(o);
            if (fp.length() == 0) fp = o.optString("id", "") + "#" + o.optLong("at", 0L);
            JSONObject prev = uniq.get(fp);
            if (prev == null || o.optLong("at", 0L) >= prev.optLong("at", 0L)) uniq.put(fp, o);
        }
        return new ArrayList<JSONObject>(uniq.values());
    }

    /** 云端所有原始记录，不去重——清空时要按这些原始主题逐条清，漏一条下次又冒出来。 */
    public static List<JSONObject> fetchAllRaw(Context c) {
        List<JSONObject> out = new ArrayList<>();
        int tries = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (tries++ >= 2) break;
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 6000);
                java.util.List<byte[]> list = m.fetchAll(TOPIC_ROOT + "+", 1400, 9000);
                if (list == null || list.isEmpty()) continue;
                for (byte[] raw : list) {
                    try {
                        out.add(new JSONObject(new String(raw, "UTF-8")));
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
                }
                break;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); } finally {
                if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
            }
        }
        /* 云端通配读不到时，Gitee 那边是「一条主题一个文件」，靠镜像时登记的索引列出来。
           两边都读、按主题去重，谁的 at 新用谁 —— 这样断网/云端全挂也能看到报错记录。 */
        try {
            java.util.ArrayList<String> topics = com.clearblue.furrygamehub.data.Mirrors.crashTopics(c);
            /* 一条主题一次请求：索引最多 60 条，全读在网络差时要转好几分钟，
               这里只补最近 20 条，并且整体给 8 秒预算，超了就先把已经拿到的显示出来。 */
            long t0 = System.currentTimeMillis();
            int cap = Math.min(topics.size(), 20);
            for (int ti = 0; ti < cap; ti++) {
                if (System.currentTimeMillis() - t0 > 8000L) break;
                String t = topics.get(ti);
                JSONObject o = com.clearblue.furrygamehub.data.Mirrors.json(c, t);
                if (o == null || o.optString("id", "").length() == 0) continue;   /* 跳过墓碑 */
                boolean dup = false;
                for (JSONObject x : out) {
                    if (x.optString("id", "").equals(o.optString("id", ""))
                            && x.optLong("at", 0L) == o.optLong("at", 0L)) { dup = true; break; }
                }
                if (!dup) out.add(o);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
        java.util.Collections.sort(out, new java.util.Comparator<JSONObject>() {
            @Override public int compare(JSONObject x, JSONObject y) {
                return Long.compare(y.optLong("at", 0L), x.optLong("at", 0L));
            }
        });
        return out;
    }

    public interface Wipe { void done(int cleared, String err); }

    /** 清空云端崩溃：把每条记录的保留消息发成 0 字节，broker 收到就把这条删掉。 */
    public static void wipeCloud(final Context c, final List<JSONObject> list, final Wipe cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                int cleared = 0;
                String err = "没有可清的云端记录";
                if (list == null || list.isEmpty()) {
                    if (cb != null) cb.done(0, err);
                    return;
                }
                int tries = 0;
                boolean okAny = false;
                for (String hp : CloudCard.orderLive(c)) {
                    if (tries++ >= 2) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 6000);
                        for (int i = 0; i < list.size(); i++) {
                            JSONObject o = list.get(i);
                            String t = topic(o.optString("id", ""), o.optLong("at", 0L));
                            m.publishRetained(t, new byte[0]);
                            cleared++;
                        }
                        okAny = true;
                        break;
                    } catch (Throwable t) {
                        err = hp + " 不清空失败（" + (t.getMessage() == null
                                ? t.getClass().getSimpleName() : t.getMessage()) + "）";
                    } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
                    }
                }
                if (cb != null) cb.done(okAny ? cleared : 0, okAny ? null : err);
            }
        }).start();
    }

    /** 当前这个人有没有资格看崩溃共享（管理层已激活，或带官方称号）。 */
    public static boolean canRead(Context c) {
        try {
            if (Mgmt.on(c)) return true;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
        try {
            String ti = TitleStore.self(c);
            if (ti != null && (ti.contains("官方") || ti.contains("官方") || ti.contains("Admin"))) return true;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CrashReport"); }
        return false;
    }
}
