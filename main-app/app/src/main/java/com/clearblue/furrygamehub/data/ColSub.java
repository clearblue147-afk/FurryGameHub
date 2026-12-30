package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 合集订阅：把别人的公开合集标成「关注」，下次有新条目或改动时在这台手机上标出来。
 *
 * 只是本机的一份名单 + 一个「上次看到的更新时间」，不往云端写任何东西，
 * 所以别人不会知道谁订阅了他。
 */
public final class ColSub {

    private static final String PREF = "fgh_col_sub";

    private ColSub() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 一条订阅：uid、名字、上次看到的时间、有没有更新。 */
    public static final class Sub {
        public String uid = "";
        public String name = "";
        public long seen = 0L;
        /** 这一轮拉到的更新时间，点开之后用它当新的「看过」。 */
        public long nl = 0L;
        public boolean newer;
    }

    public static List<Sub> list(Context c) {
        ArrayList<Sub> out = new ArrayList<Sub>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Sub s = new Sub();
                s.uid = o.optString("u", "");
                s.name = o.optString("n", "");
                s.seen = o.optLong("s", 0L);
                s.nl = o.optLong("g", 0L);
                s.newer = o.optInt("w", 0) == 1;
                if (s.uid.length() > 0) out.add(s);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColSub"); }
        return out;
    }

    private static void save(Context c, List<Sub> list) {
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < list.size(); i++) {
                Sub s = list.get(i);
                JSONObject o = new JSONObject();
                o.put("u", s.uid);
                o.put("n", s.name);
                o.put("s", s.seen);
                o.put("g", s.nl);
                o.put("w", s.newer ? 1 : 0);
                a.put(o);
            }
            sp(c).edit().putString("list", a.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColSub"); }
    }

    public static boolean has(Context c, String uid) {
        for (Sub s : list(c)) if (s.uid.equals(uid)) return true;
        return false;
    }

    /** 订阅或取消订阅；订阅时跳过自己发的合集。 */
    public static void toggle(Context c, String uid, String name, long at) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.COL);
        if (uid == null || uid.length() == 0) return;
        List<Sub> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).uid.equals(uid)) {
                all.remove(i);
                save(c, all);
                return;
            }
        }
        Sub s = new Sub();
        s.uid = uid;
        s.name = name == null ? "" : name;
        s.seen = at;
        all.add(s);
        while (all.size() > 30) all.remove(0);
        save(c, all);
    }

    public static void remove(Context c, String uid) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.COL);
        List<Sub> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).uid.equals(uid)) {
                all.remove(i);
                save(c, all);
                return;
            }
        }
    }

    /** 点开过就算看过了：把「看过」推到这一轮拉到的最新时间。 */
    public static void markSeen(Context c, String uid) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.COL);
        List<Sub> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            Sub s = all.get(i);
            if (s.uid.equals(uid)) {
                if (s.nl > s.seen) s.seen = s.nl;
                s.newer = false;
                save(c, all);
                return;
            }
        }
    }

    /** 隔一段时间自动拉一次：进前台时用，别把 broker 问爆。 */
    public static void refreshIfStale(final Context c, long gapMs) {
        long now = System.currentTimeMillis();
        if (now - sp(c).getLong("at", 0L) < gapMs) return;
        if (list(c).isEmpty()) return;
        sp(c).edit().putLong("at", now).apply();
        refresh(c, null);
    }

    /** 拉一轮：逐条读，比上次看到的时间新就标「有更新」。最多看 8 条，回调串行。 */
    public static void refresh(final Context c, final Runnable after) {
        final List<Sub> all = list(c);
        if (all.isEmpty()) {
            post(after);
            return;
        }
        step(c, all, 0, after);
    }

    private static void post(final Runnable r) {
        if (r == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }

    private static void step(final Context c, final List<Sub> all, final int i, final Runnable after) {
        if (i >= all.size() || i >= 8) {
            save(c, all);
            post(after);
            return;
        }
        final Sub s = all.get(i);
        Col.fetch(c, s.uid, new Col.OnCol() {
            @Override public void done(Col.One one) {
                if (one != null && one.at > s.seen) {
                    s.newer = true;
                    s.nl = one.at;
                    if (one.name != null && one.name.length() > 0) s.name = one.name;
                }
                step(c, all, i + 1, after);
            }
        });
    }

    public static int newerCount(Context c) {
        int n = 0;
        for (Sub s : list(c)) if (s.newer) n++;
        return n;
    }
}
