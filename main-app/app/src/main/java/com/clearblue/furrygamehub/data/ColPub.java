package com.clearblue.furrygamehub.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * 公开合集的索引：把云端所有公开合集扫一遍，在本机留一份缓存。
 *
 * 用途有两个：一是「发现公开合集」列表，二是应用详情页上的「被 N 个合集收录」。
 * 扫描本身要把每台 broker 的主题都列一遍，比较慢，所以缓存 10 分钟，过期才重扫。
 */
public final class ColPub {

    private static final String PREF = "fgh_colpub";
    private static final String KEY = "list";
    private static final String AT = "at";
    /** 缓存多久算过期。 */
    private static final long FRESH = 10L * 60 * 1000;

    private ColPub() {}

    public interface OnList {
        void done(List<Col.One> list, boolean fromCache);
    }

    private static android.content.SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 缓存里的列表（可能过期，也可能为空）。 */
    public static List<Col.One> cached(Context c) {
        ArrayList<Col.One> out = new ArrayList<Col.One>();
        try {
            JSONArray a = new JSONArray(sp(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Col.One one = Col.One.of(o);
                if (one.uid.length() > 0 && one.pub) out.add(one);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColPub"); }
        return out;
    }

    /** 清掉本机这份公开合集快照（下次进发现页重新扫）。 */
    public static void drop(Context c) {
        try {
            sp(c).edit().remove(KEY).remove(AT).apply();
            com.clearblue.furrygamehub.data.Rev.bump(Rev.COL);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColPub"); }
    }

    private static boolean fresh(Context c) {
        long at = sp(c).getLong(AT, 0L);
        return at > 0L && System.currentTimeMillis() - at < FRESH;
    }

    private static void save(Context c, List<Col.One> list) {
        try {
            org.json.JSONArray a = new org.json.JSONArray();
            for (int i = 0; i < list.size(); i++) a.put(list.get(i).toJson());
            sp(c).edit().putString(KEY, a.toString()).putLong(AT, System.currentTimeMillis()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColPub"); }
    }

    /** 扫一遍云端；same 为 true 时直接用缓存，不重扫。 */
    public static void load(final Context c, final boolean forceRefresh, final OnList cb) {
        if (!forceRefresh && fresh(c)) {
            if (cb != null) cb.done(cached(c), true);
            return;
        }
        final java.util.LinkedHashMap<String, Col.One> map = new java.util.LinkedHashMap<String, Col.One>();
        new Thread(new Runnable() {
            @Override public void run() {
                int n = 0;
                for (String hp : CloudCard.orderLive(c)) {
                    if (n++ >= 6) break;
                    String host = CloudCard.hostOf(hp);
                    int port = CloudCard.portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 5000);
                        List<String[]> pairs = m.fetchAllTopics("fgh/col/v1/+", 900, 6000);
                        for (String[] pair : pairs) {
                            if (pair == null || pair.length < 2 || pair[1] == null) continue;
                            Col.One one = Col.fromPayload(pair[1]);
                            if (one == null) continue;
                            Col.One old = map.get(one.uid);
                            if (old == null || one.at >= old.at) map.put(one.uid, one);
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColPub"); } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColPub"); }
                    }
                }
                final ArrayList<Col.One> out = new ArrayList<Col.One>(map.values());
                java.util.Collections.sort(out, new java.util.Comparator<Col.One>() {
                    @Override public int compare(Col.One a, Col.One b) {
                        if (a.at == b.at) return 0;
                        return a.at < b.at ? 1 : -1;
                    }
                });
                if (!out.isEmpty()) save(c, out);
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        if (cb != null) cb.done(out.isEmpty() ? cached(c) : out, false);
                    }
                });
            }
        }).start();
    }

    public interface OnCount {
        void done(int n);
    }

    /** 某个条目被多少条公开合集收录；缓存过期就顺手重扫一次。 */
    public static void countFor(final Context c, final String appId, final OnCount cb) {
        if (appId == null || appId.length() == 0) return;
        if (fresh(c)) {
            if (cb != null) cb.done(count(cached(c), appId));
            return;
        }
        load(c, false, new OnList() {
            @Override public void done(List<Col.One> list, boolean fromCache) {
                if (cb != null) cb.done(count(list, appId));
            }
        });
    }

    private static int count(List<Col.One> list, String appId) {
        int n = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).items.contains(appId)) n++;
        }
        return n;
    }
}
