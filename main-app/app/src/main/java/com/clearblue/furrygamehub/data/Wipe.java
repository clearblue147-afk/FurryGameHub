package com.clearblue.furrygamehub.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 注销（自己注销自己）与「已注销用户」账本。
 *
 * 一条保留消息 fgh/tomb/v1 里记着所有自己注销掉的 ID 和时间，形如 {"users":{"<ID>":毫秒}}。
 * 注销时先把云端跟这个 ID 相关的几条保留消息清空（名片、索引、称号、统计、在线），
 * 再把 ID 记进账本：账本上的东西管理层能在「已注销用户」页手动清掉，
 * 那时候就是真的什么都不剩了。
 */
public final class Wipe {

    private Wipe() {}

    public static final String TOMB = "fgh/tomb/v1";
    /** 彻底删掉的账号清单：读目录快照时按这份过滤，删过的人不会再冒出来。 */
    public static final String GONE = "fgh/gone/v1";

    /** 自己注销后要清空的几条云端保留消息（索引不在这里，见 selfWipe：改成一条「已注销」标记）。 */
    private static String[] ownTopics(String id) {
        return new String[]{
                "fgh/card/v1/" + id,
                "fgh/ti/v1/" + id,
                "fgh/st/v1/" + id,
                "fgh/on/v1/" + id
        };
    }

    /** 「已注销」这个专属标签，界面和管理层都按这个字符串认。 */
    public static final String TAG = "已注销";

    /**
     * 原 ID 的数据不整个抹掉，而换成一条只剩标记的目录消息：
     * 名称就是「已注销」，带 tomb=1。这样别人在用户里能看到「已注销」这个标签，
     * 管理层也能在账本里找到它；真删要等管理层手动清。
     */
    private static String publishTombIndex(Context c, String id) {
        try {
            org.json.JSONObject idx = new org.json.JSONObject();
            idx.put("id", id);
            idx.put("n", TAG);
            idx.put("ti", TAG);
            idx.put("tomb", 1);
            idx.put("at", System.currentTimeMillis());
            idx.put("rg", 0);
            idx.put("r", 0);
            return pub(c, "fgh/idx/v1/" + id, idx.toString().getBytes("UTF-8"));
        } catch (Throwable t) {
            return "打包失败";
        }
    }

    // ------------------------------------------------------------ 云端读写

    private static byte[] titleRevoke(Context c, String id) {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("id", id);
            o.put("t", "");
            o.put("tl", new org.json.JSONArray());
            o.put("sel", 0);
            long at = System.currentTimeMillis();
            o.put("at", at);
            o.put("sg", Sig.sign("ti|" + id + "||" + at));
            return o.toString().getBytes("UTF-8");
        } catch (Throwable t) {
            return new byte[0];
        }
    }

    private static String pub(Context c, String topic, byte[] payload) {
        int ok = 0;
        String last = "";
        List<String> servers = CloudCard.orderLive(c);
        for (String hp : servers) {
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 6000);
                m.publishRetained(topic, payload);
                ok++;
            } catch (Throwable t) {
                last = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            } finally {
                if (m != null) m.close();
            }
        }
        return ok > 0 ? null : (last.length() == 0 ? "没有配置云端服务器" : last);
    }

    /** 读整本账：所有服务器都读，按 ID 合并（同一 ID 取更新的时间），读不到返回空账。 */
    public static JSONObject readAll(Context c) {
        JSONObject out = new JSONObject();
        try { out.put("users", new JSONObject()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        final JSONObject users = out.optJSONObject("users");
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        int n = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (n++ >= 8) break;
            final String host = CloudCard.hostOf(hp);
            final int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 3500);
                        byte[] raw = m.fetchBrokerOnly(TOMB, 2200);
                        if (raw == null || raw.length == 0) return;
                        String text = new String(raw, "UTF-8").trim();
                        if (text.length() == 0 || "null".equals(text)) return;
                        JSONObject u = new JSONObject(text).optJSONObject("users");
                        if (u == null) return;
                        synchronized (lock) {
                            java.util.Iterator<String> it = u.keys();
                            while (it.hasNext()) {
                                String id = it.next();
                                long at = u.optLong(id, 0L);
                                if (at >= users.optLong(id, 0L)) {
                                    try { users.put(id, at); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
                                }
                            }
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); } finally {
                        if (m != null) m.close();
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        long deadline = System.currentTimeMillis() + 6000L;
        for (Thread t : ts) {
            try {
                long left = deadline - System.currentTimeMillis();
                if (left > 0) t.join(left);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        }
        /* 云端那批读不到时，再从 Gitee 镜像补一遍账本：清号记录不能因为 broker 不通就消失 */
        JSONObject mir = com.clearblue.furrygamehub.data.Mirrors.json(c, TOMB);
        JSONObject mu = mir == null ? null : mir.optJSONObject("users");
        if (mu != null) {
            synchronized (lock) {
                java.util.Iterator<String> it = mu.keys();
                while (it.hasNext()) {
                    String id = it.next();
                    long at = mu.optLong(id, 0L);
                    if (at >= users.optLong(id, 0L)) {
                        try { users.put(id, at); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
                    }
                }
            }
        }
        return out;
    }


    /** 已注销用户清单，按时间倒排。 */
    public static List<String[]> list(Context c) {
        List<String[]> rows = new ArrayList<>();
        final JSONObject users = readAll(c).optJSONObject("users");
        if (users == null) return rows;
        List<String> ids = new ArrayList<>();
        Iterator<String> it = users.keys();
        while (it.hasNext()) ids.add(it.next());
        java.util.Collections.sort(ids, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) {
                long x = users.optLong(a, 0L), y = users.optLong(b, 0L);
                return x == y ? a.compareTo(b) : (x > y ? -1 : 1);
            }
        });
        for (String id : ids) {
            rows.add(new String[]{id, String.valueOf(users.optLong(id, 0L))});
        }
        return rows;
    }

    private static String write(Context c, JSONObject users) {
        try {
            JSONObject body = new JSONObject();
            body.put("users", users);
            body.put("at", System.currentTimeMillis());
            if (users.length() == 0) {
                /* 账本空了就把这条保留消息清掉，云端一个字都不留 */
                return pub(c, TOMB, new byte[0]);
            }
            return pub(c, TOMB, body.toString().getBytes("UTF-8"));
        } catch (Throwable t) {
            return "打包失败";
        }
    }

    // ------------------------------------------------------------ 自己注销

    /**
     * 自己注销：先清云端名片/索引/称号/统计/在线，再把自己记进账本。
     * 返回 null 表示成功，否则是错误说明。
     */
    public static String selfWipe(Context c, String id) {
        if (id == null || id.length() == 0) return "ID 为空";
        String last = "";
        for (String t : ownTopics(id)) {
            byte[] payload = t.contains("/ti/") ? titleRevoke(c, id) : new byte[0];
            String err = pub(c, t, payload);
            if (err != null) last = err;
        }
        String idxErr = publishTombIndex(c, id);
        if (idxErr != null) last = idxErr;
        JSONObject users = readAll(c).optJSONObject("users");
        if (users == null) users = new JSONObject();
        try { users.put(id, System.currentTimeMillis()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        String err = write(c, users);
        if (err != null) return err;
        return last.length() > 0 ? last : null;
    }

    // ------------------------------------------------------------ 管理层清账

    /**
     * 只把 ID 记进「已注销」账本，不碰云端名片/目录：管理层注销某个账号后调用。
     * 这样它会出现在管理层的「已注销用户」页里，等管理层自己确认后再手动清干净。
     */
    public static void record(Context c, String id) {
        if (id == null || id.length() == 0) return;
        JSONObject users = readAll(c).optJSONObject("users");
        if (users == null) users = new JSONObject();
        try { users.put(id, System.currentTimeMillis()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        write(c, users);
    }

    /** 清账进度：清到哪一步了，界面上要能看见，不能干等一个「正在删除」不动。 */
    public interface Step {
        void at(String what);
    }

    /** 清号前先看一眼会清哪些主题：预演不写任何东西。 */
    public static java.util.List<String> preview(String id) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (String t : ownTopics(id)) out.add(t);
        out.add("fgh/annr/v1/" + id);
        out.add("fgh/crash/v1/" + id + "-*");
        out.add("fgh/lvl/v1/" + id);
        out.add("fgh/msg/v1/" + id);
        out.add("fgh/col/v1/*（作者是该账号的公开合集）");
        out.add("fgh/idx/v1/" + id);
        out.add("fgh/tomb/v1（账本里这一条）");
        return out;
    }

    /** 管理层删掉账本里某个 ID：云端那几条消息（含「已注销」目录标签）再清一遍，账本里也删掉。 */
    public static String purge(Context c, String id) {
        return purge(c, id, null);
    }

    public static String purge(Context c, String id, Step step) {
        String last = "";
        for (String t : ownTopics(id)) {
            if (step != null) step.at(t);
            byte[] payload = t.contains("/ti/") ? titleRevoke(c, id) : new byte[0];
            String err = pub(c, t, payload);
            if (err != null) last = err;
        }
        if (step != null) step.at("fgh/annr/v1/" + id);
        String e1 = pub(c, "fgh/annr/v1/" + id, new byte[0]);
        if (e1 != null) last = e1;

        /* 新加的几条主题也要一起清：等级、名片留言，以及这个人公开过的合集和合集下的留言点赞。
           合集的归属靠 payload 里的 u（作者账号 ID）认；老版本发出去的合集没带这个字段，
           归属不明就留着，免得误删别人的东西。 */
        if (step != null) step.at("fgh/lvl/v1/" + id);
        String eLv = pub(c, "fgh/lvl/v1/" + id, new byte[0]);
        if (eLv != null) last = eLv;
        if (step != null) step.at("fgh/msg/v1/" + id);
        String eMsg = pub(c, "fgh/msg/v1/" + id, new byte[0]);
        if (eMsg != null) last = eMsg;
        if (step != null) step.at("fgh/col/v1/* 里属于这个账号的合集");
        for (String hp : CloudCard.orderLive(c)) {
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 4000);
                List<String[]> pairs = m.fetchAllTopics("fgh/col/v1/+", 900, 5000);
                for (String[] pair : pairs) {
                    if (pair == null || pair.length < 2 || pair[1] == null) continue;
                    String topic = pair[0] == null ? "" : pair[0];
                    String body = pair[1] == null ? "" : pair[1].trim();
                    if (topic.length() == 0 || body.length() == 0) continue;
                    JSONObject o = new JSONObject(body);
                    if (!id.equals(o.optString("u", ""))) continue;
                    String cu = topic.substring(topic.lastIndexOf('/') + 1);
                    m.publishRetained(topic, new byte[0]);
                    m.publishRetained("fgh/colm/v1/" + cu, new byte[0]);
                    m.publishRetained("fgh/coll/v1/" + cu, new byte[0]);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); } finally {
                if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
            }
        }

        /* 崩溃记录是每条一个主题（fgh/crash/v1/<ID>-<at>），得先把主题读出来再逐条清 */
        if (step != null) step.at("fgh/crash/v1/" + id + "-*");
        for (String hp : CloudCard.orderLive(c)) {
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 4000);
                List<String[]> pairs = m.fetchAllTopics("fgh/crash/v1/+", 900, 5000);
                for (String[] pair : pairs) {
                    if (pair == null || pair.length < 1) continue;
                    String topic = pair[0] == null ? "" : pair[0];
                    if (!topic.startsWith("fgh/crash/v1/" + id + "-")) continue;
                    m.publishRetained(topic, new byte[0]);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); } finally {
                if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
            }
        }

        /* 目录直接发空载荷：云端这一条彻底没有，用户列表里不会再出现这个 ID。
           本机快照靠「彻底删掉的清单」（GONE）过滤，旧快照里残留的也不会再显示。 */
        if (step != null) step.at("fgh/idx/v1/" + id);
        String idxErr = pub(c, "fgh/idx/v1/" + id, new byte[0]);
        if (idxErr != null) last = idxErr;

        if (step != null) step.at("登记「已彻底删除」");
        java.util.Set<String> gone = readGone(c);
        gone.add(id);
        String goneErr = writeGone(c, gone);
        if (goneErr != null) last = goneErr;

        JSONObject u = readAll(c).optJSONObject("users");
        JSONObject users = u == null ? new JSONObject() : u;
        users.remove(id);
        String err = write(c, users);
        try { CloudCard.dropUserCache(c, id); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        /* 清账也留痕：清的是谁、有没有失败的主题，事后能对上 */
        Audit.note(c, Audit.PURGE, id, last.length() == 0
                ? "云端各主题已清空 · 目录已删"
                : "有主题没清干净：" + last);
        if (err != null) return err;
        return last.length() > 0 ? last : null;
    }

    // ------------------------------------------------------------ 彻底删掉的清单

    private static final String PREF = "fgh_cloud";
    private static final String K_GONE = "gone_ids";
    private static final String K_GONE_AT = "gone_at";

    /** 本机缓存的「已彻底删除」ID，不联网也用得上。 */
    public static java.util.Set<String> cachedGone(Context c) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<String>();
        try {
            String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(K_GONE, "[]");
            org.json.JSONArray arr = new org.json.JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (s.length() > 0) out.add(s);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        return out;
    }

    /** 云端 + 本机合并的「已彻底删除」ID（超过 60 秒才联网刷新）。 */
    public static java.util.Set<String> goneIds(Context c) {
        java.util.Set<String> out = cachedGone(c);
        android.content.SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        long at = sp.getLong(K_GONE_AT, 0L);
        if (System.currentTimeMillis() - at < 60 * 1000L) return out;
        out.addAll(readGone(c));
        sp.edit().putLong(K_GONE_AT, System.currentTimeMillis()).apply();
        return out;
    }

    /** 从云端读那份清单，并行读多台取并集。 */
    private static java.util.Set<String> readGone(Context c) {
        final java.util.LinkedHashSet<String> got = new java.util.LinkedHashSet<String>();
        final java.util.LinkedHashSet<String> mine = new java.util.LinkedHashSet<String>(cachedGone(c));
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        int n = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (n++ >= 8) break;
            final String host = CloudCard.hostOf(hp);
            final int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 3500);
                        byte[] raw = m.fetchBrokerOnly(GONE, 2500);
                        if (raw == null || raw.length == 0) return;
                        org.json.JSONArray arr = new org.json.JSONArray(new String(raw, "UTF-8"));
                        synchronized (lock) {
                            for (int i = 0; i < arr.length(); i++) {
                                String s = arr.optString(i, "");
                                if (s.length() > 0) got.add(s);
                            }
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        for (Thread t : ts) {
            try { t.join(5000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        }
        /* 再补读 Gitee 镜像那份清单 */
        try {
            byte[] mraw = com.clearblue.furrygamehub.data.Mirrors.get(c, GONE);
            if (mraw != null && mraw.length > 0) {
                org.json.JSONArray marr = new org.json.JSONArray(new String(mraw, "UTF-8"));
                synchronized (lock) {
                    for (int i = 0; i < marr.length(); i++) {
                        String one = marr.optString(i, "");
                        if (one.length() > 0) got.add(one);
                    }
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
        synchronized (lock) {
            got.addAll(mine);
            /* 顺手落一份本机缓存 */
            org.json.JSONArray arr = new org.json.JSONArray();
            for (String s : got) arr.put(s);
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                    .putString(K_GONE, arr.toString()).apply();
        }
        return got;
    }

    private static String writeGone(Context c, java.util.Set<String> ids) {
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (String s : ids) if (s != null && s.length() > 0) arr.put(s);
            byte[] payload = arr.toString().getBytes("UTF-8");
            String last = null;
            for (String hp : CloudCard.orderLive(c)) {
                String host = CloudCard.hostOf(hp);
                int port = CloudCard.portOf(hp);
                if (host.length() == 0) continue;
                Mq m = null;
                try {
                    m = Mq.openAuto(host, port, 5000);
                    m.publishRetained(GONE, payload);
                } catch (Throwable t) {
                    last = t.getMessage() == null ? "发布失败" : t.getMessage();
                } finally {
                    if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Wipe"); }
                }
            }
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                    .putString(K_GONE, arr.toString())
                    .putLong(K_GONE_AT, System.currentTimeMillis()).apply();
            return last;
        } catch (Throwable t) {
            return "打包失败";
        }
    }
}
