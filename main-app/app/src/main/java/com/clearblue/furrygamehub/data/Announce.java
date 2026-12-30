package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.clearblue.furrygamehub.L10n;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 公告推送：管理层推一条公告，所有人打开软件就看到；看过的回一条已读，
 * 管理层那边能看到多少人读了。
 *
 * 通道还是 MQTT 保留消息，不需要服务器：
 *   公告 fgh/ann/v1          一条，最后推的覆盖前一条
 *   已读 fgh/annr/v1/<ID>    谁读了哪一条，保留着给管理层数人头
 *
 * 本机还留一份「收到的公告」清单（inbox）：离线期间推的、弹窗时正在别的页面的，
 * 下次打开在「设置 → 公告记录」里照样能看到，也能自己清掉。
 */
public final class Announce {

    private static final String PREF = "fgh_ann";
    /** 本机已经看过哪一条（避免同一条反复弹）。 */
    private static final String SEEN = "seen";
    /** 本机收到的公告清单，新的在前。 */
    private static final String INBOX = "inbox";
    public static final String TOPIC = "fgh/ann/v1";
    public static final String READ_ROOT = "fgh/annr/v1/";

    private Announce() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 推一条公告：内容原样覆盖云端那一条（立即生效、不重复）。 */
    public static void publish(final Context c, final String title, final String body,
                               final CloudCard.Done cb) {
        publish(c, title, body, 0L, 0L, "", cb);
    }

    /**
     * 推一条公告，可带展示时间段与重复。
     *
     * @param st 开始时间（毫秒，0 = 立即生效）
     * @param en 结束时间（毫秒，0 = 不限）
     * @param rp 重复："": 只弹一次；"d": 每天再弹一次；"w": 每周再弹一次
     */
    public static void publish(final Context c, final String title, final String body,
                               final long st, final long en, final String rp,
                               final CloudCard.Done cb) {
        publish(c, title, body, st, en, rp, "all", 0, cb);
    }

    /**
     * 带受众的公告。
     *
     * @param aud "all" 全体；"inv" 只给「更新锁」里被邀请/已开全员更新的账号
     * @param after 只有本机版本号 ≥ 这个值才展示（0 = 不限），用来做「更新完成后再推」
     */
    public static void publish(final Context c, final String title, final String body,
                               final long st, final long en, final String rp,
                               final String aud, final int after,
                               final CloudCard.Done cb) {
        publish(c, title, body, st, en, rp, aud, after, 0, cb);
    }

    /**
     * 再加一个「只给旧版本」：<code>before &gt; 0</code> 时，本机版本号小于等于它的才展示。
     * 用来推「请更新」，已经更新过的人不会再被这条打扰。
     */
    public static void publish(final Context c, final String title, final String body,
                               final long st, final long en, final String rp,
                               final String aud, final int after, final int before,
                               final CloudCard.Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    JSONObject o = new JSONObject();
                    o.put("id", String.valueOf(System.currentTimeMillis()));
                    o.put("t", title == null ? "" : title);
                    o.put("b", body == null ? "" : body);
                    o.put("at", System.currentTimeMillis());
                    o.put("st", st);
                    o.put("en", en);
                    o.put("rp", rp == null ? "" : rp);
                    o.put("aud", aud == null ? "all" : aud);
                    o.put("after", after);
                    if (before > 0) o.put("before", before);
                    String by = "";
                    try { by = ProfileStore.id(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                    o.put("by", by);
                    /* 只有管理层推的公告可信：带一段签名，客户端验不过就丢掉 */
                    o.put("sg", Sig.sign(sigText(o)));
                    byte[] payload = o.toString().getBytes("UTF-8");
                    err = "没连上云端";
                    int okCount = 0;
                    /* 每台 broker 都要发：大家连的不是同一台，只发一台＝别的手机永远收不到 */
                    for (String hp : allHosts(c)) {
                        String host = CloudCard.hostOf(hp);
                        int port = CloudCard.portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 6000);
                            m.publishRetained(TOPIC, payload);
                            okCount++;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
                            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                        }
                    }
                    if (okCount > 0) err = null;
                    if (okCount > 0) { remember(c, o); recv(c, o); }
                } catch (Throwable t) {
                    err = String.valueOf(t.getMessage());
                }
                try { com.clearblue.furrygamehub.core.AppLog.add("ANN", err == null ? "公告已推送：" + title : "公告推送失败：" + err); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                if (cb != null) {
                    if (err == null) cb.ok("公告已经推上去（Gitee 优先，其次云端），打开软件的人都会看到。");
                    else cb.fail("没推出去：" + err);
                }
            }
        }).start();
    }

    /**
     * 要读要写的 broker：本机配置的那几条 + 出厂默认那几条，去重。
     * 早几个版本把本机配置裁到只剩两台，公告恰好不在那两台上时就会永远读不到，所以这里并上默认。
     */
    static java.util.List<String> allHosts(Context c) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<String>();
        try {
            for (String hp : CloudCard.orderLive(c)) {
                String s = hp == null ? "" : hp.trim();
                if (s.length() > 0 && s.indexOf(':') > 0) set.add(s);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
        try {
            for (String hp : CloudCard.MQ_DEFAULT.split("\n")) {
                String s = hp == null ? "" : hp.trim();
                if (s.length() > 0 && s.indexOf(':') > 0) set.add(s);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
        java.util.List<String> out = new java.util.ArrayList<String>(set);
        if (out.size() > 10) out = out.subList(0, 10);
        return out;
    }

    /** 公告签名的原文：字段顺序固定，避免 JSON 顺序差异导致验签失败。 */
    static String sigText(JSONObject o) {
        return "ann|" + o.optString("id", "") + "|" + o.optString("t", "")
                + "|" + o.optString("b", "") + "|" + o.optLong("at", 0)
                + "|" + o.optLong("st", 0) + "|" + o.optLong("en", 0)
                + "|" + o.optString("rp", "")
                + "|" + o.optString("aud", "all") + "|" + o.optInt("after", 0);
    }

    /** 上一版（有时间段、没有受众字段）的签名原文。 */
    static String sigTextV2(JSONObject o) {
        return "ann|" + o.optString("id", "") + "|" + o.optString("t", "")
                + "|" + o.optString("b", "") + "|" + o.optLong("at", 0)
                + "|" + o.optLong("st", 0) + "|" + o.optLong("en", 0)
                + "|" + o.optString("rp", "");
    }

    /** 旧版（没有时间段字段）的签名原文，老公告照样能验过。 */
    static String sigTextLegacy(JSONObject o) {
        return "ann|" + o.optString("id", "") + "|" + o.optString("t", "")
                + "|" + o.optString("b", "") + "|" + o.optLong("at", 0);
    }

    /** 读云端那条公告：每台都读，取时间最新的那条（旧 broker 上的旧公告不能盖住新的）。 */
    public static JSONObject fetch(Context c) {
        java.util.List<String> hosts = allHosts(c);
        /* 云端一台都没有也继续往下：Gitee 镜像里可能就有一条公告 */
        final JSONObject[] best = new JSONObject[1];
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        for (int i = 0; i < hosts.size(); i++) {
            final String host = CloudCard.hostOf(hosts.get(i));
            final int port = CloudCard.portOf(hosts.get(i));
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    JSONObject one = readOne(host, port);
                    if (one == null) return;
                    synchronized (lock) {
                        if (best[0] == null || one.optLong("at", 0) > best[0].optLong("at", 0)) best[0] = one;
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        long deadline = System.currentTimeMillis() + 9000L;
        for (Thread t : ts) {
            try {
                long left = deadline - System.currentTimeMillis();
                if (left > 0) t.join(left);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
        }
        /* 云端读不到时补读 Gitee 镜像：公告必须能在这条通道上找到，不然「推上去了」没法核对 */
        JSONObject mir = com.clearblue.furrygamehub.data.Mirrors.json(c, TOPIC);
        if (mir != null && (best[0] == null || mir.optLong("at", 0) > best[0].optLong("at", 0))) best[0] = mir;
        return best[0];
    }

    /** 单台读一条：先按「只收保留消息」读（最省事），没有再按通配收一遍。 */
    private static JSONObject readOne(String host, int port) {
        if (host.length() == 0) return null;
        Mq m = null;
        try {
            m = Mq.openAuto(host, port, 4000);
            byte[] raw = m.fetchBrokerOnly(TOPIC, 4500);
            JSONObject o = parse(raw);
            if (o != null) return o;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
        }
        m = null;
        try {
            m = Mq.openAuto(host, port, 4000);
            java.util.List<byte[]> list = m.fetchAll(TOPIC, 700, 5000);
            if (list == null) return null;
            JSONObject hit = null;
            for (byte[] raw : list) {
                JSONObject o = parse(raw);
                if (o == null) continue;
                if (hit == null || o.optLong("at", 0) > hit.optLong("at", 0)) hit = o;
            }
            return hit;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
        }
    }

    private static JSONObject parse(byte[] raw) {
        if (raw == null || raw.length == 0) return null;
        try {
            JSONObject o = new JSONObject(new String(raw, "UTF-8"));
            String sg = o.optString("sg", "");
            if (sg.length() > 0 && !Sig.ok(sigText(o), sg)
                    && !Sig.ok(sigTextV2(o), sg)
                    && !Sig.ok(sigTextLegacy(o), sg)) return null;
            if (o.optString("id", "").length() == 0) return null;
            return o;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 这条看过没有。 */
    public static boolean seen(Context c, String id) {
        if (id == null || id.length() == 0) return true;
        return id.equals(sp(c).getString(SEEN, ""));
    }

    public static String seenId(Context c) {
        return sp(c).getString(SEEN, "");
    }

    /** 记下「看过了」，并往云端回一条已读（失败也无所谓，下次打开再回）。 */
    public static void markRead(final Context c, final JSONObject ann) {
        if (ann == null) return;
        final String id = ann.optString("id", "");
        if (id.length() == 0) return;
        sp(c).edit().putString(SEEN, id)
                .putString(LAST_KEY, repeatKey(ann.optString("rp", ""), System.currentTimeMillis()))
                .apply();
        recv(c, ann);
        markLocalRead(c, id);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String me = ProfileStore.id(c);
                    if (me.length() == 0) return;
                    JSONObject o = new JSONObject();
                    o.put("id", id);
                    o.put("u", me);
                    String n = "";
                    try { n = ProfileStore.name(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                    o.put("n", n == null ? "" : n);
                    o.put("at", System.currentTimeMillis());
                    /* 回执带上版本：管理层能看出是哪一版读的，旧版本收不到新公告时一眼看得出来 */
                    try {
                        android.content.pm.PackageInfo pi = c.getPackageManager()
                                .getPackageInfo(c.getPackageName(), 0);
                        o.put("ver", pi.versionCode);
                        o.put("vn", pi.versionName == null ? "" : pi.versionName);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                    byte[] payload = o.toString().getBytes("UTF-8");
                    for (String hp : allHosts(c)) {
                        String host = CloudCard.hostOf(hp);
                        int port = CloudCard.portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 4000);
                            m.publishRetained(READ_ROOT + me, payload);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
                            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                        }
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
            }
        }).start();
    }

    /** 这条公告有多少人读了（管理层看）。 */
    public static java.util.List<JSONObject> reads(Context c, String annId) {
        /* 同一个人可能把同一条已读发到了好几台 broker 上（每台各留一份），
           也可能同一秒重发过两次：这里按「用户 ID」全局去重，只留时间最晚的那份。
           以前每台内部各建一个去重集合，跨 broker 的同一人会被算成两个人。 */
        final java.util.LinkedHashMap<String, JSONObject> byUser =
                new java.util.LinkedHashMap<String, JSONObject>();
        if (annId == null || annId.length() == 0) return new java.util.ArrayList<JSONObject>();
        /* 已读是逐台顺序扫的，只扫前 6 台，别让人等太久 */
        java.util.List<String> hosts = allHosts(c);
        if (hosts.size() > 6) hosts = hosts.subList(0, 6);
        for (String hp : hosts) {
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 6000);
                java.util.List<byte[]> list = m.fetchAll(READ_ROOT + "+", 1400, 7000);
                if (list == null || list.isEmpty()) continue;
                for (byte[] raw : list) {
                    try {
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        if (!annId.equals(o.optString("id"))) continue;
                        String u = o.optString("u", "");
                        if (u.length() == 0) continue;
                        JSONObject had = byUser.get(u);
                        if (had == null || o.optLong("at", 0) > had.optLong("at", 0)) byUser.put(u, o);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
                if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
            }
        }
        /* 云端一台都没给出结果时，再从 Gitee 的回执镜像补一遍：
           回执上传时本来就镜像了一份（主题 fgh/annr/v1/<id>），但 Gitee 读不了通配，
           所以写入侧顺手登记了 r/_annr_index.json，这里按索引逐条读。 */
        if (byUser.isEmpty()) {
            java.util.ArrayList<String> mirrorTopics = com.clearblue.furrygamehub.data.Mirrors.readTopics(c);
            int scanned = 0;
            for (String tp : mirrorTopics) {
                if (scanned++ >= 40) break;      /* 索引最多 80 条，这里再收一半，别让管理层干等 */
                if (!tp.startsWith(READ_ROOT)) continue;
                try {
                    byte[] raw = com.clearblue.furrygamehub.data.Mirrors.get(c, tp);
                    if (raw == null || raw.length == 0) continue;
                    JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                    if (!annId.equals(o.optString("id"))) continue;
                    String u = o.optString("u", "");
                    if (u.length() == 0) continue;
                    JSONObject had = byUser.get(u);
                    if (had == null || o.optLong("at", 0) > had.optLong("at", 0)) byUser.put(u, o);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
            }
        }
        java.util.List<JSONObject> out = new java.util.ArrayList<JSONObject>(byUser.values());
        java.util.Collections.sort(out, new java.util.Comparator<JSONObject>() {
            @Override public int compare(JSONObject a, JSONObject b) {
                long x = a.optLong("at", 0), y = b.optLong("at", 0);
                return x == y ? 0 : (x < y ? 1 : -1);
            }
        });
        return out;
    }

    /** 管理层在「已读记录」里「重发」一条回执：把这条记录再往所有 broker 推一遍。 */
    public static void republishRead(final Context c, final JSONObject record, final CloudCard.Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                try {
                    String u = record.optString("u", "");
                    if (u.length() == 0) {
                        if (cb != null) cb.fail("这条记录没有用户 ID，发不出去");
                        return;
                    }
                    byte[] payload = record.toString().getBytes("UTF-8");
                    for (String hp : allHosts(c)) {
                        String host = CloudCard.hostOf(hp);
                        int port = CloudCard.portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 5000);
                            m.publishRetained(READ_ROOT + u, payload);
                            ok++;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
                            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                        }
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                if (cb != null) {
                    if (ok > 0) cb.ok("已重发到 " + ok + " 台云端");
                    else cb.fail("一台都没连上，没发出去");
                }
            }
        }).start();
    }

    /** 删掉某个人对某条公告的已读回执：每台 broker 的保留消息发空载荷。 */
    public static void deleteRead(final Context c, final String user, final CloudCard.Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                if (user == null || user.length() == 0) {
                    if (cb != null) cb.fail("没有用户 ID，删不了");
                    return;
                }
                for (String hp : allHosts(c)) {
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        m.publishRetained(READ_ROOT + user, new byte[0]);
                        ok++;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                    }
                }
                if (cb != null) {
                    if (ok > 0) cb.ok("已删掉这条已读记录（" + ok + " 台）");
                    else cb.fail("一台都没连上，删不掉");
                }
            }
        }).start();
    }

    /** 这条公告现在是否在展示时间段内。 */
    public static boolean active(JSONObject ann, long now) {
        if (ann == null) return false;
        long st = ann.optLong("st", 0L);
        long en = ann.optLong("en", 0L);
        if (st > 0 && now < st) return false;
        if (en > 0 && now > en) return false;
        return true;
    }

    /** 现在的「重复档位」键：每天一个键、每周一个键、不重复返回空串。 */
    static String repeatKey(String rp, long now) {
        if (rp == null || rp.length() == 0) return "";
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(now);
        if ("d".equals(rp)) {
            return "d" + cal.get(java.util.Calendar.YEAR) + "-"
                    + (cal.get(java.util.Calendar.DAY_OF_YEAR));
        }
        if ("w".equals(rp)) {
            return "w" + cal.get(java.util.Calendar.YEAR) + "-"
                    + cal.get(java.util.Calendar.WEEK_OF_YEAR);
        }
        return "";
    }

    /**
     * 这次要不要弹：新公告、或在展示时间段内、或「每天/每周」到了新的一档。
     * 过期、还没到开始时间的一律不弹（但本机公告记录里仍然看得到）。
     */
    public static boolean needShow(Context c, JSONObject ann) {
        if (ann == null) return false;
        String id = ann.optString("id", "");
        if (id.length() == 0) return false;
        long now = System.currentTimeMillis();
        if (!active(ann, now)) return false;
        /* 受众：只给被邀请更新的账号 / 或者只有更新完成（版本够新）的人 */
        if ("inv".equals(ann.optString("aud", "all")) && !UpdateLock.invited(c)) return false;
        int after = ann.optInt("after", 0);
        int before = ann.optInt("before", 0);
        if (after > 0 || before > 0) {
            int mine = 0;
            try { mine = Updater.currentCode(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
            if (after > 0 && mine < after) return false;
            if (before > 0 && mine > before) return false;
        }
        String seen = seenId(c);
        if (!id.equals(seen)) return true;
        String rp = ann.optString("rp", "");
        String key = repeatKey(rp, now);
        if (key.length() == 0) return false;
        return !key.equals(sp(c).getString(LAST_KEY, ""));
    }

    private static final String LAST_KEY = "lastkey";

    /** 受众的人话描述（管理层和公告记录里显示用）。 */
    public static String audienceText(Context c, JSONObject ann) {
        String aud = ann == null ? "all" : ann.optString("aud", "all");
        int after = ann == null ? 0 : ann.optInt("after", 0);
        String base = "inv".equals(aud)
                ? L10n.tr(c, "只发给更新邀请名单里的人", "只發給更新邀請名單裡的人",
                "Only update-invited accounts")
                : L10n.tr(c, "全体用户", "全體使用者", "Everyone");
        int before = ann == null ? 0 : ann.optInt("before", 0);
        if (after > 0) {
            base += L10n.tr(c, " · 更新到 " + after + " 之后才展示", " · 更新到 " + after + " 之後才展示",
                    " · only after updating to " + after);
        }
        if (before > 0) {
            base += L10n.tr(c, " · 只给 " + before + " 及更旧版本", " · 只給 " + before + " 及更舊版本",
                    " · only builds " + before + " and older");
        }
        return base;
    }

    /** 展示时间段的人话描述。 */
    public static String windowText(Context c, JSONObject ann) {
        if (ann == null) return "";
        long st = ann.optLong("st", 0L);
        long en = ann.optLong("en", 0L);
        String rp = ann.optString("rp", "");
        String rep = "";
        if ("d".equals(rp)) rep = L10n.tr(c, " · 每天再弹一次", " · 每天再彈一次", " · reappears daily");
        else if ("w".equals(rp)) rep = L10n.tr(c, " · 每周再弹一次", " · 每週再彈一次", " · reappears weekly");
        if (st <= 0 && en <= 0) return L10n.tr(c, "长期有效", "長期有效", "Always on") + rep;
        String a = st > 0 ? When.stamp(st) : L10n.tr(c, "现在", "現在", "now");
        String b = en > 0 ? When.stamp(en) : L10n.tr(c, "不限", "不限", "no end");
        return a + " → " + b + rep;
    }

    // ---------------------------------------------------------- 本机公告记录

    private static final String HIST = "hist";

    /** 本机留一份推过的公告，最多 50 条，新的在前。 */
    private static void remember(Context c, JSONObject ann) {
        try {
            JSONArray arr = hist(c);
            JSONArray out = new JSONArray();
            out.put(new JSONObject(ann.toString()));
            String id = ann.optString("id", "");
            for (int i = 0; i < arr.length() && out.length() < 50; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || id.equals(o.optString("id", ""))) continue;
                out.put(o);
            }
            sp(c).edit().putString(HIST, out.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
    }

    public static JSONArray hist(Context c) {
        try {
            JSONArray a = new JSONArray(sp(c).getString(HIST, "[]"));
            return a == null ? new JSONArray() : a;
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    /** 收到的公告落一份在本机：离线期间推的、弹窗时正在别的页面的，都能在公告记录里补看。 */
    public static void recv(Context c, JSONObject ann) {
        if (ann == null) return;
        String id = ann.optString("id", "");
        if (id.length() == 0) return;
        try {
            JSONArray arr = inbox(c);
            boolean wasRead = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && id.equals(o.optString("id", "")) && o.optInt("rd", 0) == 1) wasRead = true;
            }
            JSONObject fresh = new JSONObject();
            fresh.put("id", id);
            fresh.put("t", ann.optString("t", ""));
            fresh.put("b", ann.optString("b", ""));
            fresh.put("at", ann.optLong("at", 0));
            fresh.put("rd", (wasRead || seen(c, id)) ? 1 : 0);
            JSONArray out = new JSONArray();
            out.put(fresh);
            for (int i = 0; i < arr.length() && out.length() < 60; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || id.equals(o.optString("id", ""))) continue;
                out.put(o);
            }
            sp(c).edit().putString(INBOX, out.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
    }

    public static JSONArray inbox(Context c) {
        try {
            JSONArray a = new JSONArray(sp(c).getString(INBOX, "[]"));
            return a == null ? new JSONArray() : a;
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    public static int unread(Context c) {
        int n = 0;
        JSONArray arr = inbox(c);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && o.optInt("rd", 0) != 1) n++;
        }
        return n;
    }

    public static void markLocalRead(Context c, String id) {
        if (id == null || id.length() == 0) return;
        try {
            JSONArray arr = inbox(c);
            boolean hit = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !id.equals(o.optString("id", ""))) continue;
                o.put("rd", 1);
                hit = true;
            }
            if (hit) sp(c).edit().putString(INBOX, arr.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
    }

    /** 清掉本机记录（不动云端）。 */
    public static void clearLocal(Context c) {
        sp(c).edit().remove(HIST).remove(SEEN).remove(INBOX).apply();
    }

    /** 撤下云端公告：每台 broker 的保留消息都要清掉，不然别的机器还会读到旧的。 */
    public static void clearCloud(final Context c, final CloudCard.Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                for (String hp : allHosts(c)) {
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        m.publishRetained(TOPIC, new byte[0]);
                        ok++;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Announce"); }
                    }
                }
                if (ok > 0) {
                    sp(c).edit().remove(SEEN).remove(INBOX).apply();
                }
                if (cb != null) {
                    if (ok > 0) cb.ok("云端公告已撤下，本机记录也清空了");
                    else cb.fail("没连上云端，撤不下来");
                }
            }
        }).start();
    }
}
