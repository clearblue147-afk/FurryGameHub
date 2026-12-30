package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.core.Bg;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 留言板与点赞。
 *
 * 一处内容一条保留消息：payload 里带整份留言列表和点赞账号列表，
 * 谁都能读、谁都能（在够等级的前提下）追加一条，读到之后再整份写回。
 * 只开放两种目标：公开合集、名片。没有私聊，没有图片，纯文字，
 * 单条长度和每人条数都卡住，避免公共 broker 被刷爆。
 */
public final class Msg {

    /** 合集留言 / 名片留言 / 点赞 三种主题根。 */
    public static final String COL = "fgh/colm/v1/";
    public static final String CARD = "fgh/msg/v1/";
    public static final String LIKE = "fgh/coll/v1/";

    /** 每人每处最多几条。 */
    public static final int PER_USER = 2;
    /** 一条最长多少字。 */
    public static final int MAX_CHARS = 80;
    /** 一处最多留多少条，超了从最旧的丢。 */
    public static final int MAX_ITEMS = 60;

    /** 一条留言。 */
    public static final class Item {
        public String uid = "";
        public String name = "";
        public int lv = 1;
        public String text = "";
        public long at = 0L;
        /** 回复谁：回复对象的账号 ID 与名字，空着就是直接留言。 */
        public String ru = "";
        public String rn = "";

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("u", uid);
                o.put("n", name);
                o.put("l", lv);
                o.put("t", text);
                o.put("a", at);
                if (ru.length() > 0) {
                    o.put("ru", ru);
                    o.put("rn", rn);
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
            return o;
        }

        static Item of(JSONObject o) {
            Item i = new Item();
            i.uid = o.optString("u", "");
            i.name = o.optString("n", "");
            i.lv = o.optInt("l", 1);
            i.text = o.optString("t", "");
            i.at = o.optLong("a", 0L);
            i.ru = o.optString("ru", "");
            i.rn = o.optString("rn", "");
            return i;
        }
    }

    /** 一处内容当前的留言与点赞。 */
    public static final class Board {
        public List<Item> items = new ArrayList<Item>();
        public List<String> likes = new ArrayList<String>();
        public int mine = 0;

        public boolean liked(String uid) {
            return uid != null && likes.contains(uid);
        }
    }

    public interface OnBoard {
        void done(Board board);
    }

    private Msg() {}

    private static String sigText(String root, String key, List<Item> items, int likes) {
        StringBuilder b = new StringBuilder();
        b.append("msg|").append(root).append('|').append(key).append('|').append(likes).append('|');
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            b.append(it.uid).append(',').append(it.text.length()).append(',').append(it.at).append(';');
        }
        return b.toString();
    }

    /** 带回复信息的签名口径：回复对象也进签名，免得被人偷改成「回复某某」。 */
    private static String sigText2(String root, String key, List<Item> items, int likes) {
        StringBuilder b = new StringBuilder(sigText(root, key, items, likes));
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            b.append('|').append(it.ru).append(',').append(it.rn);
        }
        return b.toString();
    }

    private static JSONObject payload(String root, String key, List<Item> items, List<String> likes) {
        JSONObject o = new JSONObject();
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < items.size(); i++) arr.put(items.get(i).toJson());
            JSONArray lk = new JSONArray();
            for (int i = 0; i < likes.size(); i++) lk.put(likes.get(i));
            o.put("k", key);
            o.put("it", arr);
            o.put("lk", lk);
            o.put("at", System.currentTimeMillis());
            o.put("sg", Sig.sign(sigText(root, key, items, likes.size())));
            boolean rep = false;
            for (int i = 0; i < items.size(); i++) if (items.get(i).ru.length() > 0) { rep = true; break; }
            if (rep) o.put("sg2", Sig.sign(sigText2(root, key, items, likes.size())));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
        return o;
    }

    /** 从一份 payload 里把留言与点赞读出来；签名不对就当没有。 */
    private static Board parse(String root, String key, byte[] raw) {
        if (raw == null || raw.length == 0) return null;
        try {
            JSONObject o = new JSONObject(new String(raw, "UTF-8"));
            Board b = new Board();
            JSONArray arr = o.optJSONArray("it");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject j = arr.optJSONObject(i);
                    if (j != null) b.items.add(Item.of(j));
                }
            }
            JSONArray lk = o.optJSONArray("lk");
            if (lk != null) {
                for (int i = 0; i < lk.length(); i++) b.likes.add(lk.optString(i, ""));
            }
            String sg = o.optString("sg", "");
            String sg2 = o.optString("sg2", "");
            boolean okSig;
            if (sg2.length() > 0) okSig = Sig.ok(sigText2(root, key, b.items, b.likes.size()), sg2);
            else okSig = sg.length() > 0 && Sig.ok(sigText(root, key, b.items, b.likes.size()), sg);
            if (!okSig) return null;
            return b;
        } catch (Throwable e) {
            return null;
        }
    }

    private static android.content.SharedPreferences cacheSp(Context c) {
        return c.getSharedPreferences("fgh_msg_cache", Context.MODE_PRIVATE);
    }

    private static String cacheKey(String root, String key) {
        return (root + key).replace('/', '_');
    }

    /** 上一次从云端读到的这一处（签名仍校验）；换手机、断网时至少还能看到上次的样子。 */
    public static Board cached(Context c, String root, String key) {
        try {
            String raw = cacheSp(c).getString(cacheKey(root, key), "");
            if (raw == null || raw.length() == 0) return null;
            Board b = parse(root, key, raw.getBytes("UTF-8"));
            if (b != null) {
                String me = ProfileStore.id(c);
                for (int i = 0; i < b.items.size(); i++) if (b.items.get(i).uid.equals(me)) b.mine++;
            }
            return b;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void cacheSave(Context c, String root, String key, byte[] raw) {
        try {
            if (raw == null || raw.length == 0) return;
            cacheSp(c).edit().putString(cacheKey(root, key), new String(raw, "UTF-8")).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
    }

    /** 读一处（合集或名片）；读不到云端就用本机上一次的副本。 */
    public static void fetch(final Context c, final String root, final String key, final OnBoard cb) {
        if (key == null || key.length() == 0) return;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                Board got = null;
                int tries = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (tries++ >= 9) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        List<byte[]> list = m.fetchAll(root + key, 1, 4000);
                        if (list == null || list.isEmpty()) continue;
                        byte[] raw = list.get(list.size() - 1);
                        Board b = parse(root, key, raw);
                        if (b == null) continue;
                        cacheSave(c, root, key, raw);
                        got = b;
                        break;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); } finally {
                        if (m != null) m.close();
                    }
                }
                /* 云端全挂时也要能在 Gitee 镜像上看到留言：写入是先落 r/ 再发云端的，
                   那一份就在仓库里，只是这里以前没去读。 */
                if (got == null) {
                    try {
                        byte[] mir = com.clearblue.furrygamehub.data.Mirrors.get(c, root + key);
                        if (mir != null && mir.length > 0) {
                            Board b = parse(root, key, mir);
                            if (b != null) got = b;
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
                }
                final Board out = got != null ? got : cached(c, root, key);
                final String me = ProfileStore.id(c);
                if (out != null) {
                    for (int i = 0; i < out.items.size(); i++) {
                        if (out.items.get(i).uid.equals(me)) out.mine++;
                    }
                }
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        if (cb != null) cb.done(out);
                    }
                });
            }
        });
    }

    /** 从任意一台 broker 读到的最新一份；读不到返回 null。 */
    private static Board readOne(Context c, String root, String key, int maxBrokers) {
        int tries = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (tries++ >= maxBrokers) break;
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 5000);
                List<byte[]> list = m.fetchAll(root + key, 1, 3500);
                if (list != null && !list.isEmpty()) {
                    Board b = parse(root, key, list.get(list.size() - 1));
                    if (b != null) return b;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); } finally {
                if (m != null) m.close();
            }
        }
        return null;
    }

    /** 整份写到每台 broker；只要有一台成功就算发出去过。 */
    private static boolean publishAll(Context c, String root, String key, List<Item> items, List<String> likes) {
        byte[] raw = payload(root, key, items, likes).toString().getBytes();
        boolean any = false;
        int n = 0;
        for (String hp : CloudCard.orderLive(c)) {
            if (n++ >= 9) break;
            String host = CloudCard.hostOf(hp);
            int port = CloudCard.portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 5000);
                m.publishRetained(root + key, raw);
                any = true;
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); } finally {
                if (m != null) m.close();
            }
        }
        return any;
    }

    /**
     * 写一处：读整份 → 改 → 写回。
     * 这里是「后写覆盖前写」，两个人几乎同时发会丢一条，所以发完要读回来核对一次：
     * 自己那条不在（或点赞没生效）就重新读、重新叠加，最多试三轮。
     * action = "msg" 追加留言；"like" 点赞/取消；"unlike" 只取消；"del" 删自己的一条。
     */
    private static void write(final Context c, final String root, final String key, final String action,
                              final String text, final CloudCard.Done cb) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.MSG);
        write(c, root, key, action, text, cb, true);
    }

    private static void write(final Context c, final String root, final String key, final String action,
                              final String text, final CloudCard.Done cb, final boolean needUnlock) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.MSG);
        write(c, root, key, action, text, cb, needUnlock, "", "");
    }

    private static void write(final Context c, final String root, final String key, final String action,
                              final String text, final CloudCard.Done cb, final boolean needUnlock,
                              final String ru, final String rn) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.MSG);
        final String me = ProfileStore.id(c);
        if (me == null || me.length() == 0) {
            if (cb != null) cb.fail("noid");
            return;
        }
        if (needUnlock && !Xp.unlocked(c, me)) {
            if (cb != null) cb.fail("lowlevel");
            return;
        }
        final String name = ProfileStore.name(c);
        final int lv = Xp.level(c, me);
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                String err = "";
                boolean sent = false;
                long lastStamp = 0L;
                for (int attempt = 0; attempt < 3; attempt++) {
                    Board cur = readOne(c, root, key, 5);
                    if (cur == null) cur = new Board();
                    err = "";
                    long stamp = System.currentTimeMillis();
                    if ("msg".equals(action)) {
                        int mine = 0;
                        for (int i = 0; i < cur.items.size(); i++) if (cur.items.get(i).uid.equals(me)) mine++;
                        if (mine >= PER_USER) {
                            err = "dup";
                        } else {
                            String t = text == null ? "" : text.trim();
                            if (t.length() == 0) err = "empty";
                            else {
                                if (com.clearblue.furrygamehub.ktext.Grapheme.count(t) > MAX_CHARS) {
                                    t = com.clearblue.furrygamehub.ktext.Grapheme.safeCut(t, MAX_CHARS).toString();
                                }
                                Item it = new Item();
                                it.uid = me;
                                it.name = name == null ? "" : name;
                                it.lv = lv;
                                it.text = t;
                                it.at = stamp;
                                it.ru = ru == null ? "" : ru;
                                it.rn = rn == null ? "" : rn;
                                cur.items.add(it);
                                while (cur.items.size() > MAX_ITEMS) cur.items.remove(0);
                            }
                        }
                    } else if ("del".equals(action)) {
                        long at = 0L;
                        try { at = Long.parseLong(text == null ? "0" : text.trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
                        for (int i = cur.items.size() - 1; i >= 0; i--) {
                            Item it = cur.items.get(i);
                            if (it.uid.equals(me) && (at == 0L || it.at == at)) cur.items.remove(i);
                        }
                    } else if ("like".equals(action)) {
                        if (cur.likes.contains(me)) cur.likes.remove(me);
                        else cur.likes.add(me);
                    } else if ("unlike".equals(action)) {
                        cur.likes.remove(me);
                    }
                    if (err.length() > 0) break;
                    lastStamp = stamp;
                    if (!publishAll(c, root, key, cur.items, cur.likes)) { err = "net"; break; }
                    sent = true;

                    /* 读回来核对：有人抢先写回，我们这份就被盖掉了，得重来一轮把它叠上去 */
                    Board back = readOne(c, root, key, 3);
                    if (back == null) break;
                    boolean ok = true;
                    if ("msg".equals(action)) {
                        ok = false;
                        for (int i = 0; i < back.items.size(); i++) {
                            Item it = back.items.get(i);
                            if (it.uid.equals(me) && it.at == stamp) { ok = true; break; }
                        }
                    } else if ("del".equals(action)) {
                        long at = 0L;
                        try { at = Long.parseLong(text == null ? "0" : text.trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
                        ok = true;
                        for (int i = 0; i < back.items.size(); i++) {
                            Item it = back.items.get(i);
                            if (it.uid.equals(me) && (at == 0L || it.at == at)) { ok = false; break; }
                        }
                    } else if ("like".equals(action)) {
                        ok = back.likes.contains(me);
                    } else if ("unlike".equals(action)) {
                        ok = !back.likes.contains(me);
                    }
                    if (ok) break;
                }
                if ("msg".equals(action) && sent && err.length() == 0) {
                    ledgerAdd(c, root, key, text == null ? "" : text.trim(), lastStamp);
                }
                if ("del".equals(action) && sent && err.length() == 0) {
                    long at = 0L;
                    try { at = Long.parseLong(text == null ? "0" : text.trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
                    ledgerDel(c, at);
                }
                final String e2 = err;
                final boolean got = sent;
                if (cb != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (e2.length() > 0) cb.fail(e2);
                            else if (got) cb.ok("ok");
                            else cb.fail("net");
                        }
                    });
                }
            }
        });
    }

    public static void send(Context c, String root, String key, String text, CloudCard.Done cb) {
        write(c, root, key, "msg", text, cb);
    }

    /** 回复某人：带上对方的 ID 与名字，显示成「↳ 回复 某某」。 */
    public static void reply(Context c, String root, String key, String text,
                             String ru, String rn, CloudCard.Done cb) {
        write(c, root, key, "msg", text, cb, true, ru, rn);
    }

    /** 删掉自己的一条留言；就算等级掉了也允许删自己的。 */
    public static void remove(Context c, String root, String key, long at, CloudCard.Done cb) {
        write(c, root, key, "del", String.valueOf(at), cb, false);
    }

    /** 点赞/取消：不看等级，任何人随时可以点（等级只约束留言）。 */
    public static void toggleLike(Context c, String root, String key, CloudCard.Done cb) {
        write(c, root, key, "like", "", cb, false);
    }

    /** 把一处的内容整份抹掉（发布者撤回合集时用）。 */
    public static void clear(final Context c, final String root, final String key) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                int n = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (n++ >= 9) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        m.publishRetained(root + key, new byte[0]);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); } finally {
                        if (m != null) m.close();
                    }
                }
            }
        });
    }

    // ---- 本机留言账本：我发过哪些留言，方便自己一条条删 ----

    private static SharedPreferences ledgerSp(Context c) {
        return c.getSharedPreferences("fgh_msg_mine", Context.MODE_PRIVATE);
    }

    private static void ledgerAdd(Context c, String root, String key, String text, long at) {
        try {
            JSONArray a = new JSONArray(ledgerSp(c).getString("list", "[]"));
            JSONObject o = new JSONObject();
            o.put("r", root);
            o.put("k", key);
            o.put("t", text);
            o.put("a", at);
            a.put(o);
            while (a.length() > 200) a.remove(0);
            ledgerSp(c).edit().putString("list", a.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
    }

    private static void ledgerDel(Context c, long at) {
        try {
            JSONArray a = new JSONArray(ledgerSp(c).getString("list", "[]"));
            JSONArray out = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                if (at != 0L && o.optLong("a", 0L) == at) continue;
                out.put(o);
            }
            ledgerSp(c).edit().putString("list", out.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
    }

    /**
     * 别人回复我的留言：从本机保存的每份留言板副本里找 ru==我 的条目。
     * 只在本机已有副本的范围内找（不会为了这个去把每个 broker 都问一遍）。
     * 每项 {主题根, 目标, 作者ID, 作者名, 文字, 时间}。
     */
    public static java.util.List<Object[]> inbox(Context c, String me) {
        java.util.ArrayList<Object[]> out = new java.util.ArrayList<Object[]>();
        if (me == null || me.length() == 0) return out;
        try {
            java.util.Map<String, ?> all = cacheSp(c).getAll();
            for (java.util.Map.Entry<String, ?> e : all.entrySet()) {
                Object v = e.getValue();
                if (!(v instanceof String)) continue;
                String name = e.getKey();
                String root;
                if (name.startsWith("fgh_colm_v1_")) root = COL;
                else if (name.startsWith("fgh_msg_v1_")) root = CARD;
                else continue;
                String key = name.substring(root.replace('/', '_').length());
                Board b = parse(root, key, ((String) v).getBytes("UTF-8"));
                if (b == null) continue;
                for (int i = b.items.size() - 1; i >= 0; i--) {
                    Item it = b.items.get(i);
                    if (me.equals(it.ru)) {
                        out.add(new Object[]{root, key, it.uid, it.name, it.text, it.at});
                    }
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
        /* 时间新的在前 */
        java.util.Collections.sort(out, new java.util.Comparator<Object[]>() {
            @Override public int compare(Object[] a, Object[] b) {
                long x = ((Long) a[5]);
                long y = ((Long) b[5]);
                return y == x ? 0 : (y > x ? 1 : -1);
            }
        });
        return out;
    }

    /** 我发过的留言，新的在前；每项 {主题根, 目标, 文字, 时间}。 */
    public static java.util.List<Object[]> mine(Context c) {
        java.util.ArrayList<Object[]> out = new java.util.ArrayList<Object[]>();
        try {
            JSONArray a = new JSONArray(ledgerSp(c).getString("list", "[]"));
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                out.add(new Object[]{o.optString("r", ""), o.optString("k", ""),
                        o.optString("t", ""), o.optLong("a", 0L)});
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Msg"); }
        return out;
    }
}
