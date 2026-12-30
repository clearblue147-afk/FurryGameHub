package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.core.Bg;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 公开合集：把一组收藏打成一个可分享的清单。
 *
 * 刻意做轻：一条合集就是一条 MQTT 保留消息，主题 fgh/col/v1/&lt;合集号&gt;，
 * payload 只有名字、一句说明、是否公开、条目 ID 列表与时间。没有服务端、
 * 没有长连接、不做私聊——itch.io 也是这么取舍的，交流留在公开处。
 *
 * 本机那份存在偏好里，user 改了名字/条目再点"发到云端"才会推送，
 * 这样翻收藏、改来改去不会把公共 broker 刷爆。
 */
public final class Col {

    private static final String PREF = "fgh_col";
    private static final String KEY = "list";
    public static final String TOPIC_ROOT = "fgh/col/v1/";

    /** 一条合集。it 里存的是应用库条目 ID，跨设备靠 ID 对上同一条。 */
    public static final class One {
        public String uid = "";
        /** 作者账号 ID：云端靠它认归属，管理层清号时按这个找合集。 */
        public String own = "";
        public String name = "";
        public String note = "";
        public boolean pub;
        /** 作者是否允许别人在这条合集下留言、点赞；默认开。 */
        public boolean allow = true;
        /* ---- 下面这些是作者本机的展示设置：只存在这台手机上，不上云（签名里也不带） ---- */
        /** 是否在我的合集列表里显示；关掉等于先收起来，不删数据、不撤云端。 */
        public boolean show = true;
        /** 置顶：排在列表最前面。 */
        public boolean pin = false;
        /** 手动排序号：越小越前；没设过的按创建时间排。 */
        public long order = 0L;
        /** 自定义标记色（0 表示用默认），以及卡片上的小标记（1～2 个字或一个符号）。 */
        public int color = 0;
        public String cover = "";
        /** 不显示条目数量（别人看到的是公开那份，本机这里只影响自己的列表）。 */
        public boolean hideCount = false;
        public long at;
        public ArrayList<String> items = new ArrayList<String>();
        /** 与 items 一一对应的条目名字：本机库编号对不上时按名字再找一次（老版本读到的没有这一段）。 */
        public ArrayList<String> names = new ArrayList<String>();

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("uid", uid);
                o.put("u", own);
                o.put("n", name);
                o.put("d", note);
                o.put("p", pub ? 1 : 0);
                o.put("al", allow ? 1 : 0);
                o.put("at", at);
                o.put("it", new JSONArray(items));
                if (!names.isEmpty()) o.put("nm", new JSONArray(names));
                o.put("sh", show ? 1 : 0);
                o.put("pin", pin ? 1 : 0);
                o.put("od", order);
                if (color != 0) o.put("co", color);
                if (cover != null && cover.length() > 0) o.put("cv", cover);
                if (hideCount) o.put("hc", 1);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
            return o;
        }

        public static One of(JSONObject o) {
            One c = new One();
            if (o == null) return c;
            c.uid = o.optString("uid", "");
            c.own = o.optString("u", "");
            c.name = o.optString("n", "");
            c.note = o.optString("d", "");
            c.pub = o.optInt("p", 0) == 1;
            c.allow = o.optInt("al", 1) == 1;
            c.at = o.optLong("at", 0L);
            c.show = o.optInt("sh", 1) == 1;
            c.pin = o.optInt("pin", 0) == 1;
            c.order = o.optLong("od", 0L);
            c.color = o.optInt("co", 0);
            c.cover = o.optString("cv", "");
            c.hideCount = o.optInt("hc", 0) == 1;
            JSONArray nm = o.optJSONArray("nm");
            if (nm != null) {
                for (int i = 0; i < nm.length(); i++) {
                    String v = nm.optString(i, "");
                    c.names.add(v == null ? "" : v);
                }
            }
            JSONArray it = o.optJSONArray("it");
            if (it != null) {
                for (int i = 0; i < it.length(); i++) {
                    String v = it.optString(i, "");
                    if (v != null && v.length() > 0) c.items.add(v);
                }
            }
            return c;
        }
    }

    private Col() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static List<One> all(Context c) {
        ArrayList<One> out = new ArrayList<One>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(One.of(arr.optJSONObject(i)));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
        return out;
    }

    /** 按「置顶 → 手动序号 → 创建时间」排好的列表（含隐藏的，隐藏由界面自己标灰）。 */
    public static List<One> sorted(Context c) {
        List<One> list = all(c);
        final java.util.HashMap<String, Long> ord = new java.util.HashMap<String, Long>();
        for (One o : list) ord.put(o.uid, o.order);
        java.util.Collections.sort(list, new java.util.Comparator<One>() {
            @Override public int compare(One a, One b) {
                if (a.pin != b.pin) return a.pin ? -1 : 1;
                Long oa = ord.get(a.uid), ob = ord.get(b.uid);
                long x = oa == null ? 0L : oa, y = ob == null ? 0L : ob;
                if (x != y) return x < y ? -1 : 1;
                if (a.at != b.at) return a.at > b.at ? -1 : 1;
                return a.uid.compareTo(b.uid);
            }
        });
        return list;
    }

    /** 显示的合集（个人页、详情页的「加入合集」只用这些）。 */
    public static List<One> visible(Context c) {
        List<One> out = new ArrayList<One>();
        for (One o : sorted(c)) if (o.show) out.add(o);
        return out;
    }

    public static void setShow(Context c, String uid, boolean show) {
        One o = byUid(c, uid);
        if (o == null) return;
        o.show = show;
        update(c, o);
    }

    public static void setPin(Context c, String uid, boolean pin) {
        One o = byUid(c, uid);
        if (o == null) return;
        o.pin = pin;
        update(c, o);
    }

    /** 上移／下移一位：按当前排好的顺序换一次序号，落成显式的 order。 */
    public static void move(Context c, String uid, int dir) {
        List<One> list = sorted(c);
        int i = -1;
        for (int k = 0; k < list.size(); k++) if (list.get(k).uid.equals(uid)) { i = k; break; }
        if (i < 0) return;
        int j = i + dir;
        if (j < 0 || j >= list.size()) return;
        /* 先把整表按当前顺序固化成序号，再交换这两条 */
        for (int k = 0; k < list.size(); k++) list.get(k).order = (k + 1) * 10L;
        long tmp = list.get(i).order;
        list.get(i).order = list.get(j).order;
        list.get(j).order = tmp;
        save(c, list);
    }

    public static void setLook(Context c, String uid, int color, String cover) {
        One o = byUid(c, uid);
        if (o == null) return;
        o.color = color;
        o.cover = cover == null ? "" : cover.trim();
        update(c, o);
    }

    public static void rename(Context c, String uid, String name, String note) {
        One o = byUid(c, uid);
        if (o == null) return;
        o.name = name == null ? "" : name.trim();
        o.note = note == null ? "" : note.trim();
        o.at = System.currentTimeMillis();
        update(c, o);
    }

    public static void setHideCount(Context c, String uid, boolean hide) {
        One o = byUid(c, uid);
        if (o == null) return;
        o.hideCount = hide;
        update(c, o);
    }

    public static One byUid(Context c, String uid) {
        for (One o : all(c)) if (uid != null && uid.equals(o.uid)) return o;
        return null;
    }

    public static void save(Context c, List<One> list) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.COL);
        JSONArray arr = new JSONArray();
        for (One o : list) arr.put(o.toJson());
        sp(c).edit().putString(KEY, arr.toString()).apply();
    }

    /** 新建一条，返回新合集号；合集号只用来拼主题，不暴露账号 ID。 */
    public static One create(Context c, String name, String note, boolean pub) {
        One o = new One();
        o.uid = uid();
        o.name = name == null ? "" : name.trim();
        o.note = note == null ? "" : note.trim();
        o.pub = pub;
        o.at = System.currentTimeMillis();
        List<One> list = all(c);
        list.add(o);
        save(c, list);
        return o;
    }

    /** 把别人公开的一条合集抄成本机的一份（条目照搬，不改原合集）。 */
    public static One cloneFrom(Context c, One src, String name) {
        One o = create(c, name == null || name.trim().length() == 0
                ? (src.name == null ? "" : src.name) : name.trim(),
                src.note == null ? "" : src.note, false);
        int n = 0;
        for (String id : src.items) {
            if (n++ >= 500) break;
            o.items.add(id);
        }
        o.names.clear();
        o.at = System.currentTimeMillis();
        update(c, o);
        return o;
    }

    public static void update(Context c, One target) {
        List<One> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).uid.equals(target.uid)) {
                list.set(i, target);
                save(c, list);
                return;
            }
        }
        list.add(target);
        save(c, list);
    }

    public static void remove(Context c, String uid) {
        List<One> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).uid.equals(uid)) {
                list.remove(i);
                save(c, list);
                return;
            }
        }
    }

    /** 条目加进去或去掉，返回加进去之后的条目数。 */
    public static int toggleItem(Context c, String uid, String appId) {
        One o = byUid(c, uid);
        if (o == null || appId == null || appId.length() == 0) return 0;
        if (o.items.contains(appId)) o.items.remove(appId);
        else o.items.add(appId);
        o.names.clear();
        o.at = System.currentTimeMillis();
        update(c, o);
        return o.items.size();
    }

    /** 合集内条目上移／下移一位。 */
    public static void moveItem(Context c, String uid, String appId, int dir) {
        One o = byUid(c, uid);
        if (o == null) return;
        int i = o.items.indexOf(appId);
        int j = i + dir;
        if (i < 0 || j < 0 || j >= o.items.size()) return;
        String t = o.items.get(i);
        o.items.set(i, o.items.get(j));
        o.items.set(j, t);
        if (o.names.size() == o.items.size()) {
            String tn = o.names.get(i);
            o.names.set(i, o.names.get(j));
            o.names.set(j, tn);
        } else {
            o.names.clear();
        }
        o.at = System.currentTimeMillis();
        update(c, o);
    }

    /** 批量移出若干条目，返回实际移掉的条数。 */
    public static int removeItems(Context c, String uid, java.util.Collection<String> ids) {
        One o = byUid(c, uid);
        if (o == null || ids == null || ids.isEmpty()) return 0;
        int n = 0;
        for (String id : new java.util.ArrayList<String>(ids)) {
            if (o.items.remove(id)) n++;
        }
        if (n > 0) {
            o.names.clear();
            o.at = System.currentTimeMillis();
            update(c, o);
        }
        return n;
    }

    public static boolean contains(One o, String appId) {
        return o != null && appId != null && o.items.contains(appId);
    }

    private static String uid() {
        String s = Long.toHexString(System.currentTimeMillis());
        s = s.length() > 6 ? s.substring(s.length() - 6) : s;
        return s + Integer.toHexString((int) (Math.random() * 0xFFFF) & 0xFFFF);
    }

    /** 签名口径固定，避免有人拿别的合集的签名套过来。 */
    private static String sigText2(One o) {
        return sigText(o) + "|al=" + (o.allow ? 1 : 0) + "|u=" + o.own;
    }

    /**
     * 条目名字的签名：单独一条 sg3。
     * 不并进 sg2 是为了老版本还能读新合集 —— 老版本只验 sg2，验证照旧通过，
     * 只是它看不到名字；新版本用 sg3 确认名字没被改过，对不上就丢掉名字。
     */
    private static String sigText3(One o) {
        StringBuilder sb = new StringBuilder(sigText(o));
        sb.append("|nm=");
        for (String n : o.names) sb.append(n == null ? "" : n).append('\u0001');
        return sb.toString();
    }

    private static String sigText(One o) {
        StringBuilder sb = new StringBuilder("col|");
        sb.append(o.uid).append('|').append(o.name).append('|').append(o.pub ? 1 : 0)
                .append('|').append(o.at).append('|');
        for (String it : o.items) sb.append(it).append(',');
        return sb.toString();
    }

    /**
     * 分享前先确认云端有没有这一版：有且不比本机旧就直接用，没有或更旧才发一次。
     *
     * 以前「分享二维码」是纯本地动作：链接给出去，对方扫了却读不到，因为作者从没点过
     * 「发到云端」。现在把这一步并进分享里——只在缺的时候补一次，别每次分享都刷公共 broker。
     * 回调 ok(msg)：msg 是 "cloud"（云端已经有）或 "upload"（刚发上去）；fail 表示发不出去。
     */
    public static void ensureCloud(final Context c, final One o, final CloudCard.Done cb) {
        if (o == null) {
            if (cb != null) cb.fail("null");
            return;
        }
        if (!o.pub) {
            if (cb != null) cb.fail("private");
            return;
        }
        fetch(c, o.uid, new OnCol() {
            @Override public void done(One remote) {
                if (remote != null && remote.at >= o.at) {
                    if (cb != null) cb.ok("cloud");
                    return;
                }
                publish(c, o, cb == null ? null : new CloudCard.Done() {
                    @Override public void ok(String msg) { cb.ok("upload"); }
                    @Override public void fail(String msg) { cb.fail(msg); }
                });
            }
        });
    }

    /**
     * 发到云端：每台 broker 各发一份，谁连哪台都能读到。
     * 只有公开的合集才允许发；私有的留在本机，别把私人清单落到公共 broker 上。
     */
    public static void publish(final Context c, final One o, final CloudCard.Done cb) {
        if (o == null) return;
        if (!o.pub) {
            if (cb != null) cb.fail("private");
            return;
        }
        if (o.own == null || o.own.length() == 0) {
            o.own = ProfileStore.id(c);
            if (o.own == null) o.own = "";
            update(c, o);
        }
        fillNames(c, o);
        final String payload = payloadOf(o);
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                boolean ok = false;
                int tries = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (tries++ >= 9) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        m.publishRetained(TOPIC_ROOT + o.uid, payload.getBytes("UTF-8"));
                        ok = true;   /* 不 break：每台都存，别人连哪台都看得到 */
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); } finally {
                        if (m != null) m.close();
                    }
                }
                final boolean got = ok;
                if (cb != null) {
                    final String msg = got ? "ok" : "fail";
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (got) cb.ok(msg);
                            else cb.fail(msg);
                        }
                    });
                }
            }
        });
    }

    /** 撤掉云端那一份：发空载荷，读取端看到空就当它不存在。 */
    public static void unpublish(final Context c, final String uid, final CloudCard.Done cb) {
        if (uid == null || uid.length() == 0) return;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                boolean ok = false;
                int tries = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (tries++ >= 9) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        m.publishRetained(TOPIC_ROOT + uid, new byte[0]);
                        ok = true;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); } finally {
                        if (m != null) m.close();
                    }
                }
                final boolean got2 = ok;
                if (cb != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (got2) cb.ok("ok");
                            else cb.fail("fail");
                        }
                    });
                }
            }
        });
    }

    private static String payloadOf(One o) {
        JSONObject p = o.toJson();
        /* 本机的展示设置（是否显示、置顶、序号、配色、标记）不跟着上云：
           别人的设备不需要知道你在这台手机上怎么摆的。 */
        p.remove("sh");
        p.remove("pin");
        p.remove("od");
        p.remove("co");
        p.remove("cv");
        p.remove("hc");
        try {
            p.put("sg", Sig.sign(sigText(o)));
            p.put("sg2", Sig.sign(sigText2(o)));
            if (!o.names.isEmpty() && o.names.size() == o.items.size()) {
                p.put("sg3", Sig.sign(sigText3(o)));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
        return p.toString();
    }

    /** 从云端读到的一段 payload 解析成合集；签名不对、或者是私有的，返回 null。 */
    public static One fromPayload(String body) {
        if (body == null || body.trim().length() == 0) return null;
        try {
            JSONObject p = new JSONObject(body.trim());
            One o = One.of(p);
            String sg2 = p.optString("sg2", "");
            String sg = p.optString("sg", "");
            boolean signed;
            if (sg2.length() > 0) signed = Sig.ok(sigText2(o), sg2);
            else signed = sg.length() > 0 && Sig.ok(sigText(o), sg);
            if (!signed || !o.pub) return null;
            checkNames(o, p.optString("sg3", ""));
            return o;
        } catch (Throwable e) {
            return null;
        }
    }

    /** 名字段只认 sg3 验过的、且条数对得上的；否则整段丢掉，只用编号。 */
    private static void checkNames(One o, String sg3) {
        if (o == null) return;
        if (sg3 == null || sg3.length() == 0 || o.names.size() != o.items.size()
                || !Sig.ok(sigText3(o), sg3)) {
            o.names.clear();
        }
    }

    /** 发布前把条目名字补齐（编号 → 本机库里的名字）；条目变了、数量对不上就整段重填。 */
    public static void fillNames(Context c, One o) {
        if (o == null) return;
        if (o.names.size() == o.items.size() && !o.items.isEmpty()) return;
        o.names.clear();
        try {
            AppDb db = com.clearblue.furrygamehub.data.DataStore.get(c).db();
            for (String id : o.items) {
                String nm = "";
                try {
                    DataStore.Software sw = db.byId(Long.parseLong(id));
                    if (sw != null && sw.name != null) nm = sw.name;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
                o.names.add(nm);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
    }

    /** 读别人的合集：拿到一条就回，签名不对的回 null。 */
    /** 把云端或镜像里的原始字节解析成一条合集：签名不对、不是公开的都当没有。 */
    private static One parseSigned(Context c, byte[] raw) {
        try {
            JSONObject p = new JSONObject(new String(raw, "UTF-8"));
            One o = One.of(p);
            String sg = p.optString("sg", "");
            String sg2 = p.optString("sg2", "");
            boolean signed;
            if (sg2.length() > 0) signed = Sig.ok(sigText2(o), sg2);
            else signed = sg.length() > 0 && Sig.ok(sigText(o), sg);
            if (!signed) return null;
            if (!o.pub) return null;
            checkNames(o, p.optString("sg3", ""));
            return o;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void fetch(final Context c, final String uid, final OnCol cb) {
        if (uid == null || uid.trim().length() == 0) {
            if (cb != null) cb.done(null);
            return;
        }
        final String clean = uid.trim();
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                One found = null;
                int tries = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (tries++ >= 9) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        List<byte[]> list = m.fetchAll(TOPIC_ROOT + clean, 1, 4000);
                        if (list == null || list.isEmpty()) continue;
                        byte[] raw = list.get(list.size() - 1);
                        if (raw == null || raw.length == 0) continue;
                        One o = parseSigned(c, raw);
                        if (o == null) continue;
                        found = o;
                        break;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); } finally {
                        if (m != null) m.close();
                    }
                }
                /* 云端一台都没拿到：合集的 Gitee 镜像里其实有这一份（发布时先落的 r/），
                   不补这一读，云端不通时别人拿合集号就永远读不到。 */
                if (found == null) {
                    try {
                        byte[] mir = com.clearblue.furrygamehub.data.Mirrors.get(c, TOPIC_ROOT + clean);
                        if (mir != null && mir.length > 0) found = parseSigned(c, mir);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
                }
                final One out = found;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        if (cb != null) cb.done(out);
                    }
                });
            }
        });
    }

    /** 整份导出成一段 JSON 文本：备份、换机、发给别人都用它。 */
    public static String exportText(Context c) {
        JSONObject o = new JSONObject();
        try {
            o.put("v", 1);
            o.put("at", System.currentTimeMillis());
            JSONArray arr = new JSONArray();
            for (One one : all(c)) arr.put(one.toJson());
            o.put("list", arr);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
        return o.toString();
    }

    /**
     * 导入一段 JSON：按合集号合并。
     * 同一合集号两边都有时，取「更新时间更新」的那一份，但本机的展示设置（显示、置顶、序号、配色）保留本机这边的。
     * 返回导入进来（新增或更新）的条数。
     */
    public static int importText(Context c, String text) {
        if (text == null || text.trim().length() == 0) return 0;
        int n = 0;
        try {
            JSONObject o = new JSONObject(text.trim());
            JSONArray arr = o.optJSONArray("list");
            if (arr == null) arr = new JSONArray(text.trim());
            List<One> mine = all(c);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject j = arr.optJSONObject(i);
                if (j == null) continue;
                One in = One.of(j);
                if (in.uid.length() == 0) continue;
                int hit = -1;
                for (int k = 0; k < mine.size(); k++) {
                    if (mine.get(k).uid.equals(in.uid)) { hit = k; break; }
                }
                if (hit < 0) {
                    mine.add(in);
                    n++;
                } else {
                    One old = mine.get(hit);
                    if (in.at >= old.at) {
                        in.show = old.show;
                        in.pin = old.pin;
                        in.order = old.order;
                        in.color = old.color;
                        in.cover = old.cover;
                        in.hideCount = old.hideCount;
                        mine.set(hit, in);
                        n++;
                    }
                }
            }
            save(c, mine);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Col"); }
        return n;
    }

    public interface OnCol {
        void done(One one);
    }
}
