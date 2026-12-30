package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * 留言提醒：本机记一个「上次看到的时间」，下次打开软件时比一比，
 * 只有别人的新留言才算「新」，自己发的不提醒。
 *
 * 不去云端写东西，也不做推送（没有服务器），纯本机提示。
 * 全程回调串起来，不阻塞任何线程：读一块留言板要几秒，串行最多四块。
 */
public final class MsgWatch {

    private static final String PREF = "fgh_msg_watch";

    private MsgWatch() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static long seen(Context c, String topic) {
        return sp(c).getLong("s:" + topic, 0L);
    }

    public static void markSeen(Context c, String topic, long at) {
        if (topic == null || topic.length() == 0 || at <= 0L) return;
        long old = seen(c, topic);
        if (at <= old) return;
        sp(c).edit().putLong("s:" + topic, at).apply();
    }

    /** 上次扫出来的「新留言」条数，个人页拿去显示。 */
    public static int pending(Context c) {
        return sp(c).getInt("n", 0);
    }

    public static void clearPending(Context c) {
        sp(c).edit().putInt("n", 0).apply();
    }

    private static void post(final Runnable r) {
        if (r == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }

    /**
     * 扫一轮：自己名片下的留言板 + 本机里自己公开的合集留言板，最多看 4 块。
     * 完成后把「新留言」总数写进本机，回调在主线程。
     */
    public static void scan(final Context c, final Runnable after) {
        final String me = ProfileStore.id(c);
        if (me == null || me.length() == 0) {
            post(after);
            return;
        }
        /* 半小时内只扫一轮：四块留言板各要连一遍 broker，扫太勤纯耗电 */
        long lastAt = sp(c).getLong("at", 0L);
        if (lastAt > 0L && System.currentTimeMillis() - lastAt < 30L * 60L * 1000L) {
            post(after);
            return;
        }
        sp(c).edit().putLong("at", System.currentTimeMillis()).apply();
        ArrayList<String> topics = new ArrayList<String>();
        topics.add(Msg.CARD + me);
        List<Col.One> cols = Col.all(c);
        int n = 0;
        for (int i = 0; i < cols.size() && n < 3; i++) {
            Col.One o = cols.get(i);
            if (o == null || !o.pub || o.uid.length() == 0) continue;
            topics.add(Msg.COL + o.uid);
            n++;
        }
        step(c, me, topics, 0, 0, after);
    }

    private static void step(final Context c, final String me, final ArrayList<String> topics,
                             final int i, final int sum, final Runnable after) {
        if (i >= topics.size()) {
            sp(c).edit().putInt("n", sum).apply();
            post(after);
            return;
        }
        final String topic = topics.get(i);
        final long last = seen(c, topic);
        final String root = topic.startsWith(Msg.CARD) ? Msg.CARD : Msg.COL;
        final String key = topic.substring(topic.lastIndexOf('/') + 1);
        Msg.fetch(c, root, key, new Msg.OnBoard() {
            @Override public void done(Msg.Board b) {
                int fresh = 0;
                if (b != null) {
                    long top = last;
                    for (int k = 0; k < b.items.size(); k++) {
                        Msg.Item it = b.items.get(k);
                        if (it.at > top) top = it.at;
                        if (!me.equals(it.uid) && it.at > last) fresh++;
                    }
                    /* 第一次扫：把现有的都当底数，不报成「新留言」 */
                    if (last == 0L) {
                        fresh = 0;
                        if (top > 0L) markSeen(c, topic, top);
                    }
                }
                step(c, me, topics, i + 1, sum + fresh, after);
            }
        });
    }
}
