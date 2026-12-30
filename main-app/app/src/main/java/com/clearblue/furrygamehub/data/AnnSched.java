package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/**
 * 公告定时：把「要推的公告」先存在本机，到点才真的推上去。
 *
 * 没有服务器，定时只能靠这台手机自己到点动手：所以说明写在界面上——
 * 到点那会儿如果没人开软件，就等下一次打开时补发。存的时候记下原定时间，
 * 补发时会把「原定时间」写进正文末尾，免得读者以为公告是刚刚写的。
 */
public final class AnnSched {

    private static final String PREF = "fgh_ann_sched";

    private AnnSched() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 存一条待发公告。 */
    public static void save(Context c, String title, String body, long at,
                            long st, long en, String rep, String aud, int after, int before) {
        try {
            JSONObject o = new JSONObject();
            o.put("t", title == null ? "" : title);
            o.put("b", body == null ? "" : body);
            o.put("at", at);
            o.put("st", st);
            o.put("en", en);
            o.put("rp", rep == null ? "" : rep);
            o.put("aud", aud == null ? "all" : aud);
            o.put("af", after);
            o.put("bf", before);
            sp(c).edit().putString("one", o.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnSched"); }
    }

    public static JSONObject peek(Context c) {
        try {
            String s = sp(c).getString("one", "");
            if (s.length() == 0) return null;
            return new JSONObject(s);
        } catch (Throwable t) {
            return null;
        }
    }

    public static void clear(Context c) {
        sp(c).edit().remove("one").apply();
    }

    /** 有没有到点的待发公告。 */
    public static JSONObject due(Context c) {
        JSONObject o = peek(c);
        if (o == null) return null;
        long at = o.optLong("at", 0L);
        if (at <= 0L || at > System.currentTimeMillis()) return null;
        return o;
    }

    /** 到点就推；推完清掉。返回是否真推了。 */
    public static boolean fireIfDue(final Context c) {
        final JSONObject o = due(c);
        if (o == null) return false;
        /* 先清掉再推：推失败也不会每分钟重试刷屏，管理层能看到记录里的失败提示 */
        clear(c);
        String t = o.optString("t", "");
        String b = o.optString("b", "");
        long at = o.optLong("at", 0L);
        String tag = com.clearblue.furrygamehub.data.When.stamp(at);
        if (b.length() > 0) b = b + "\n\n（原定 " + tag + " 发布）";
        else b = "（原定 " + tag + " 发布）";
        Announce.publish(c, t, b, o.optLong("st", 0L), o.optLong("en", 0L),
                o.optString("rp", ""), o.optString("aud", "all"),
                o.optInt("af", 0), o.optInt("bf", 0), new CloudCard.Done() {
            @Override public void ok(String msg) {
                try {
                    Audit.noteLocal(c, "ann.sched", "定时公告已推送");
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnSched"); }
            }
            @Override public void fail(String why) {
                try {
                    Audit.noteLocal(c, "ann.sched", "定时公告推送失败：" + why);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnSched"); }
            }
        });
        return true;
    }
}
