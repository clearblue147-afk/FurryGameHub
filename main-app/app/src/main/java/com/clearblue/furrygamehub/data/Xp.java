package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import com.clearblue.furrygamehub.ktext.LevelMath;

/**
 * 等级与经验。
 *
 * 只做一件事：给"留言"这类会被批量刷的动作加一道真实成本（点赞不看等级）。
 * 经验只涨不跌，签到按一次才 +5；曲线本身（1 级 10 点、每级 ×1.25、个位抹成 5、满 100 级）
 * 已经搬到 Kotlin 模块 ktext 里的 LevelMath，纯算术、一次预算成表，这里只负责读写本机数据。
 *
 * 数据只存本机偏好里，名片里只带一个等级数字，不带经验明细，也不带生日。
 * 管理层改别人的等级走一条单独的保留消息，机主下次启动自己拉回来覆盖。
 */
public final class Xp {

    private static final String PREF = "fgh_xp";
    private static final String KEY = "table";
    public static final String TOPIC_ROOT = "fgh/lvl/v1/";
    /** 满级：常量只有一份，在 LevelMath 里，这里引用过来，避免两处各写一个数将来改漏。 */
    public static final int MAX_LEVEL = LevelMath.MAX_LEVEL;
    /** 解锁「留言」的等级：10 级。点赞不看等级（随时可以点）。 */
    public static final int UNLOCK = 10;

    private Xp() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static JSONObject table(Context c) {
        try {
            return new JSONObject(sp(c).getString(KEY, "{}"));
        } catch (Throwable e) {
            return new JSONObject();
        }
    }

    private static void save(Context c, JSONObject t) {
        sp(c).edit().putString(KEY, t.toString()).apply();
    }

    /** 本机某个账号的总经验。
        原来这里 table(c) 被调了两次 —— 也就是把整张 JSON（所有账号 + 每人最多 200 条流水）
        解析了两遍；名片列表一屏十几张卡时这点开销叠起来很可观。现在只解析一次。 */
    public static long total(Context c, String uid) {
        if (uid == null || uid.length() == 0) return 0L;
        try {
            JSONObject one = table(c).optJSONObject(uid);
            return one == null ? 0L : one.optLong("xp", 0L);
        } catch (Throwable e) {
            return 0L;
        }
    }

    public static void setTotal(Context c, String uid, long xp) {
        if (uid == null || uid.length() == 0) return;
        if (xp < 0) xp = 0;
        try {
            JSONObject t = table(c);
            JSONObject one = t.optJSONObject(uid);
            if (one == null) one = new JSONObject();
            one.put("xp", xp);
            one.put("at", System.currentTimeMillis());
            t.put(uid, one);
            save(c, t);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
    }

    /**
     * 从 level 级升到下一级需要多少。
     *
     * 原始值始终是 10 × 1.25^(level-1)，每一级都从原始值重新乘，
     * 不是拿上一级"已经取整显示"的数字去乘——否则误差会一级级放大。
     * 显示时去掉小数，再把这个数的个位抹成 5：个位是 0 就留着，
     * 个位是 1—9 一律并成 5（12 → 15、18 → 15、20 → 20），最低 5。
     */
    public static long needFor(int level) {
        return LevelMath.needFor(level);
    }

    /** 总经验换成等级：够了就上一级，100 级封顶。 */
    public static int levelOf(long total) {
        return LevelMath.levelOf(total);
    }

    /** 当前等级内已经攒了多少。 */
    public static long into(Context c, String uid) {
        return LevelMath.intoOf(total(c, uid));
    }

    public static int level(Context c, String uid) {
        return levelOf(total(c, uid));
    }

    /** 够不够留言（点赞不需要）。 */
    public static boolean unlocked(Context c, String uid) {
        return level(c, uid) >= UNLOCK;
    }

    /** 记一条经验流水，最多留 200 条，只在本机。 */
    public static void log(Context c, String uid, int delta, String kind) {
        if (uid == null || uid.length() == 0 || delta == 0) return;
        try {
            JSONObject t = table(c);
            JSONObject one = t.optJSONObject(uid);
            if (one == null) one = new JSONObject();
            org.json.JSONArray arr = one.optJSONArray("log");
            if (arr == null) arr = new org.json.JSONArray();
            JSONObject e = new JSONObject();
            e.put("d", delta);
            e.put("k", kind == null ? "" : kind);
            e.put("t", System.currentTimeMillis());
            arr.put(e);
            while (arr.length() > 200) arr.remove(0);
            one.put("log", arr);
            t.put(uid, one);
            save(c, t);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
    }

    /** 经验流水，新的在前。每项是 {增量, 原因, 时间戳}。 */
    public static java.util.List<Object[]> logOf(Context c, String uid) {
        java.util.ArrayList<Object[]> out = new java.util.ArrayList<Object[]>();
        if (uid == null || uid.length() == 0) return out;
        try {
            JSONObject one = table(c).optJSONObject(uid);
            if (one == null) return out;
            org.json.JSONArray arr = one.optJSONArray("log");
            if (arr == null) return out;
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject e = arr.optJSONObject(i);
                if (e == null) continue;
                out.add(new Object[]{e.optInt("d", 0), e.optString("k", ""), e.optLong("t", 0L)});
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
        return out;
    }

    public static int add(Context c, String uid, int n) {
        if (uid == null || uid.length() == 0 || n == 0) return 0;
        com.clearblue.furrygamehub.data.Rev.bump(Rev.XP);
        long now = total(c, uid) + n;
        if (now < 0) now = 0;
        setTotal(c, uid, now);
        return levelOf(now);
    }

    private static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(new java.util.Date());
    }

    /** 今天签到了没有。 */
    public static boolean signedToday(Context c, String uid) {
        if (uid == null || uid.length() == 0) return false;
        try {
            JSONObject one = table(c).optJSONObject(uid);
            if (one == null) return false;
            return today().equals(one.optString("day", ""));
        } catch (Throwable e) {
            return false;
        }
    }

    /** 签到记录：一串 yyyy-MM-dd，日历页用来画勾。 */
    public static java.util.List<String> signedDays(Context c, String uid) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        if (uid == null || uid.length() == 0) return out;
        try {
            JSONObject one = table(c).optJSONObject(uid);
            if (one == null) return out;
            org.json.JSONArray arr = one.optJSONArray("days");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                String d = arr.optString(i, "");
                if (d != null && d.length() > 0) out.add(d);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
        return out;
    }

    /**
     * 手动签到：按一下才 +5，今天按过就不再给。
     * 不做"打开就送"，否则上线、退线、再上线可以反复刷。
     */
    public static int sign(Context c, String uid) {
        return sign(c, uid, "签到");
    }

    /** 带原因的手动签到：注册那天用「注册」写进明细。 */
    public static int sign(Context c, String uid, String kind) {
        if (uid == null || uid.length() == 0) return 0;
        com.clearblue.furrygamehub.data.Rev.bump(Rev.XP);
        String day = today();
        try {
            JSONObject t = table(c);
            JSONObject one = t.optJSONObject(uid);
            if (one == null) one = new JSONObject();
            if (day.equals(one.optString("day", ""))) return 0;
            one.put("day", day);
            one.put("xp", one.optLong("xp", 0L) + 5L);
            org.json.JSONArray arr = one.optJSONArray("days");
            if (arr == null) arr = new org.json.JSONArray();
            arr.put(day);
            while (arr.length() > 400) arr.remove(0);
            one.put("days", arr);
            t.put(uid, one);
            save(c, t);
            log(c, uid, 5, kind == null ? "签到" : kind);
            return 5;
        } catch (Throwable e) {
            return 0;
        }
    }

    /** 连续签到天数（含今天，今天没签就从昨天往回数）。 */
    public static int streak(Context c, String uid) {
        java.util.List<String> days = signedDays(c, uid);
        java.util.HashSet<String> set = new java.util.HashSet<String>(days);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
        java.util.Calendar cal = java.util.Calendar.getInstance();
        for (int i = 0; i < 400; i++) {
            String d = f.format(cal.getTime());
            if (!set.contains(d)) {
                if (i == 0) {
                    cal.add(java.util.Calendar.DAY_OF_MONTH, -1);
                    continue;
                }
                return i;
            }
            cal.add(java.util.Calendar.DAY_OF_MONTH, -1);
        }
        return days.size();
    }

    /** 管理层改等级：换算成总经验直接覆盖。 */
    public static void setLevel(Context c, String uid, int level) {
        setTotal(c, uid, LevelMath.totalForLevel(level));
    }

    /** 跨设备：管理层把某账号的等级发出去，机主下次启动拉回来。 */
    public static void publish(final Context c, final String uid, final long xp, final int level,
                               final CloudCard.Done cb) {
        if (uid == null || uid.length() == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                boolean okFlag = false;
                try {
                    JSONObject o = new JSONObject();
                    o.put("id", uid);
                    o.put("lv", level);
                    o.put("xp", xp);
                    o.put("at", System.currentTimeMillis());
                    String body = o.toString();
                    String sg = Sig.sign("lvl|" + uid + "|" + level + "|" + xp + "|" + o.optLong("at"));
                    o.put("sg", sg);
                    byte[] raw = o.toString().getBytes("UTF-8");
                    int tries = 0;
                    for (String hp : CloudCard.orderLive(c)) {
                        if (tries++ >= 9) break;
                        String host = CloudCard.hostOf(hp);
                        int port = CloudCard.portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 5000);
                            m.publishRetained(TOPIC_ROOT + uid, raw);
                            okFlag = true;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); } finally {
                            if (m != null) m.close();
                        }
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
                final boolean got = okFlag;
                if (cb != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (got) cb.ok("ok"); else cb.fail("fail");
                        }
                    });
                }
            }
        }).start();
    }

    /** 机主侧：把管理层改过的等级（如果比本机新）拉回本机。 */
    public static void pull(final Context c, final String uid) {
        if (uid == null || uid.length() == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                int tries = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (tries++ >= 6) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 4000);
                        java.util.List<byte[]> list = m.fetchAll(TOPIC_ROOT + uid, 1, 3000);
                        if (list == null || list.isEmpty()) continue;
                        byte[] raw = list.get(list.size() - 1);
                        if (raw == null || raw.length == 0) continue;
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        if (applyRemote(c, uid, o)) return;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); } finally {
                        if (m != null) m.close();
                    }
                }
                /* 云端一台都没读到：管理层那次改动也写进了 Gitee 镜像（先落 r/ 再发云端），
                   不补这一读，云端不通时「管理层改等级」永远到不了对方手机。 */
                try {
                    org.json.JSONObject mir = com.clearblue.furrygamehub.data.Mirrors.json(c, TOPIC_ROOT + uid);
                    if (mir != null) applyRemote(c, uid, mir);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
            }
        }).start();
    }

    /**
     * 把一条云端/镜像里的等级记录用到本机：签名不对就丢掉；本机在那次改动之后又签到过就以本机为准。
     * 返回 true 表示这条被采纳了（外层据此停止继续找）。
     */
    private static boolean applyRemote(Context c, String uid, org.json.JSONObject o) {
        try {
            String sg = o.optString("sg", "");
            String want = "lvl|" + uid + "|" + o.optInt("lv") + "|" + o.optLong("xp")
                    + "|" + o.optLong("at");
            if (sg.length() == 0 || !Sig.ok(want, sg)) return false;
            long xp = o.optLong("xp", -1L);
            if (xp < 0) xp = 0;
            long remoteAt = o.optLong("at", 0L);
            long localAt = 0L;
            try {
                org.json.JSONObject mine = table(c).optJSONObject(uid);
                if (mine != null) localAt = mine.optLong("at", 0L);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Xp"); }
            /* 本机在管理层那次改动之后又签到过，就以本机为准，不要把新经验冲掉 */
            if (localAt > 0L && remoteAt > 0L && localAt > remoteAt) return true;
            long before = total(c, uid);
            if (before == xp) return true;
            setTotal(c, uid, xp);
            log(c, uid, (int) (xp - before), "管理层调整");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 一句人话，页面直接用。 */
    public static String line(Context c, String uid) {
        int lv = level(c, uid);
        if (lv >= MAX_LEVEL) return "Lv." + lv + " · 满级";
        return "Lv." + lv + " · " + into(c, uid) + "/" + needFor(lv);
    }
}
