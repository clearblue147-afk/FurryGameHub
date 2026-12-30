package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.clearblue.furrygamehub.ui.TitleLook;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 称号：按用户 ID 存一份，管理层授予。
 *
 * <p>一个账号可以同时拿到好几个称号（官方、共创者、内测……），本机存成一个列表，
 * 另外记着「现在显示哪一个」。列表里每一条都有文字和一套外观（色块底、文字色、
 * 头像右下角圆标色、头像框那一圈色），外观只有管理层能改，改完跟着称号一起上云。</p>
 *
 * <p>记录格式：<code>{"t":当前文字,"s":当前外观,"all":[{t,s}...],"sel":下标,"pick":1}</code>。
 * <code>pick=1</code> 表示本人手动挑过显示哪一个，此后管理层再发称号不会顶掉他的选择。
 * 旧版本只存了纯文字或单条 {t,s}，读到时自动当成只有一条的列表。</p>
 */
public final class TitleStore {

    private static final String PREF = "fgh_titles";
    private static final String SHOW = "show|";
    /** 从云端拿到的称号（管理层发出去的那条保留消息），和本机授予的分开存。 */
    private static final String REMOTE = "fgh_ti_remote";

    /** 授予时可以直接点的高频称号。 */
    public static final String[] PRESETS = {
            "官方", "管理员", "共创者", "贡献者", "开发者", "测试员",
            "内测", "审核员", "翻译组", "美术", "策划", "赞助者",
            "元老", "技术支持", "活动组", "特别鸣谢"
    };

    private TitleStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static SharedPreferences rem(Context c) {
        return c.getSharedPreferences(REMOTE, Context.MODE_PRIVATE);
    }

    /** 收拾一下：去掉分隔符，限 10 字。 */
    public static String clean(String t) {
        if (t == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length() && b.length() < 10; i++) {
            char ch = t.charAt(i);
            if (ch == '\n' || ch == '\r' || ch == '|' || ch == ',') continue;
            b.append(ch);
        }
        return b.toString().trim();
    }

    /* ---------------------------------------------------------------- 记录 */

    /** 解析一条记录；纯文字、单条 {t,s}、多称号列表三种都认。 */
    private static JSONObject parse(String raw) {
        if (raw == null || raw.length() == 0) return null;
        String v = raw.trim();
        if (v.startsWith("{")) {
            try {
                JSONObject o = new JSONObject(v);
                if (items(o).length() == 0) return null;
                return o;
            } catch (Throwable ignored) {
                return null;
            }
        }
        JSONObject o = new JSONObject();
        try {
            String t = clean(v);
            if (t.length() == 0) return null;
            o.put("t", t);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
        return o;
    }

    /** 一条记录里的全部称号，统一成 [{t,s}...]。 */
    private static JSONArray items(JSONObject rec) {
        JSONArray out = new JSONArray();
        if (rec == null) return out;
        JSONArray a = rec.optJSONArray("all");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) {
                    String t = clean(a.optString(i, ""));
                    if (t.length() > 0) {
                        JSONObject e = new JSONObject();
                        try {
                            e.put("t", t);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
                        out.put(e);
                    }
                    continue;
                }
                String t = clean(o.optString("t", ""));
                if (t.length() == 0) continue;
                JSONObject e = new JSONObject();
                try {
                    e.put("t", t);
                    String s = o.optString("s", "");
                    if (s.length() > 0) e.put("s", s);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
                out.put(e);
            }
        }
        if (out.length() == 0) {
            String t = clean(rec.optString("t", ""));
            if (t.length() > 0) {
                JSONObject e = new JSONObject();
                try {
                    e.put("t", t);
                    String s = rec.optString("s", "");
                    if (s.length() > 0) e.put("s", s);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
                out.put(e);
            }
        }
        return out;
    }

    /** 当前显示的是第几条；越界就回到 0。 */
    private static int indexOf(JSONArray list, JSONObject rec) {
        int n = list.length();
        if (n == 0) return 0;
        int sel = rec == null ? 0 : rec.optInt("sel", 0);
        String cur = rec == null ? "" : clean(rec.optString("t", ""));
        if (cur.length() > 0) {
            for (int i = 0; i < n; i++) {
                JSONObject o = list.optJSONObject(i);
                if (o != null && clean(o.optString("t", "")).equals(cur)) return i;
            }
        }
        if (sel < 0 || sel >= n) return 0;
        return sel;
    }

    private static String encode(JSONArray list, int sel, boolean pick) {
        JSONObject o = new JSONObject();
        try {
            o.put("all", list);
            o.put("sel", sel);
            JSONObject cur = sel >= 0 && sel < list.length() ? list.optJSONObject(sel) : null;
            if (cur != null) {
                o.put("t", cur.optString("t", ""));
                String s = cur.optString("s", "");
                if (s.length() > 0) o.put("s", s);
            }
            if (pick) o.put("pick", 1);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
        return o.toString();
    }

    private static JSONArray item(String title, int[] look) {
        JSONArray a = new JSONArray();
        String t = clean(title);
        if (t.length() == 0) return a;
        JSONObject e = new JSONObject();
        try {
            e.put("t", t);
            if (look != null) e.put("s", TitleLook.pack(look));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
        a.put(e);
        return a;
    }

    /** 两条称号是不是同一个（只比文字）。 */
    private static int find(JSONArray list, String title) {
        String t = clean(title);
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null && clean(o.optString("t", "")).equals(t)) return i;
        }
        return -1;
    }

    /** 这一条还在有效期里吗。<code>exp</code> 缺省或 0 = 永久。 */
    public static boolean alive(JSONObject o) {
        if (o == null) return false;
        long e = o.optLong("exp", 0L);
        return e <= 0L || e > System.currentTimeMillis();
    }

    /** 云端/本地那份里的到期时间（毫秒，0 = 永久）。 */
    public static long expOf(JSONObject o) {
        return o == null ? 0L : o.optLong("exp", 0L);
    }

    /** 只留还没过期的条目。 */
    private static JSONArray aliveItems(JSONArray raw) {
        JSONArray out = new JSONArray();
        if (raw == null) return out;
        for (int i = 0; i < raw.length(); i++) {
            JSONObject o = raw.optJSONObject(i);
            if (o == null || !alive(o)) continue;
            out.put(o);
        }
        return out;
    }

    /** 目录里那枚 ti 可能已经过期（目录只有一个文字字段，过期时间放 tex）。 */
    public static String indexTi(JSONObject idx) {
        if (idx == null) return "";
        long e = idx.optLong("tex", 0L);
        if (e > 0L && e <= System.currentTimeMillis()) return "";
        return clean(idx.optString("ti", ""));
    }

    /* ---------------------------------------------------------------- 读写 */

    /** 本机那个账号的全部称号。 */
    public static JSONArray list(Context c, String id) {
        if (id == null || id.length() == 0) return new JSONArray();
        JSONObject o = parse(sp(c).getString(id, ""));
        if (o == null) return new JSONArray();
        return aliveItems(items(o));
    }

    /** 云端那条记录里的全部称号。 */
    public static JSONArray remoteList(Context c, String id) {
        if (id == null || id.length() == 0) return new JSONArray();
        JSONObject o = parse(rem(c).getString(id, ""));
        if (o == null) return new JSONArray();
        return aliveItems(items(o));
    }

    /** 实际能挑选的全部称号：本机有的先用，没有就看云端那条。 */
    public static JSONArray shownList(Context c, String id) {
        JSONArray a = list(c, id);
        return a.length() > 0 ? a : remoteList(c, id);
    }

    /** 现在显示的文字。 */
    public static String get(Context c, String id) {
        if (id == null || id.length() == 0) return "";
        return shownOf(list(c, id), parse(sp(c).getString(id, "")));
    }

    private static String shownOf(JSONArray list, JSONObject rec) {
        if (list.length() == 0) return "";
        int i = indexOf(list, rec);
        JSONObject o = list.optJSONObject(i);
        return o == null ? "" : clean(o.optString("t", ""));
    }

    /** 现在显示那一条的外观。 */
    public static int[] style(Context c, String id) {
        return looksAt(list(c, id), chooseIdx(c, id));
    }

    private static int[] looksAt(JSONArray list, int idx) {
        if (list.length() == 0 || idx < 0 || idx >= list.length()) return TitleLook.defaults();
        JSONObject o = list.optJSONObject(idx);
        String s = o == null ? "" : o.optString("s", "");
        return s.length() == 0 ? TitleLook.defaults() : TitleLook.unpack(s);
    }

    /** 现在显示的是第几条。 */
    public static int chooseIdx(Context c, String id) {
        JSONArray l = list(c, id);
        return indexOf(l, parse(sp(c).getString(id, "")));
    }

    /** 本人手动挑一条显示（之后管理层再发不会顶掉）。 */
    public static void select(Context c, String id, int idx) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.TITLE);
        if (id == null || id.length() == 0) return;
        JSONArray l = list(c, id);
        if (l.length() == 0) return;
        if (idx < 0 || idx >= l.length()) return;
        sp(c).edit().putString(id, encode(l, idx, true)).apply();
    }

    /** 本机授予一条：已有同名的就更新外观，没有就追加；没手动挑过就把新的设成当前。 */
    public static void put(Context c, String id, String title, int[] look) {
        put(c, id, title, look, 0L);
    }

    /** 带有效期的版本：<code>exp</code> 为 0 表示永久。 */
    public static void put(Context c, String id, String title, int[] look, long exp) {
        String v = clean(title);
        if (id == null || id.length() == 0) return;
        if (v.length() == 0) {
            sp(c).edit().remove(id).apply();
            return;
        }
        JSONObject rec = parse(sp(c).getString(id, ""));
        JSONArray l = items(rec);
        boolean picked = rec != null && rec.optInt("pick", 0) == 1;
        int at = find(l, v);
        JSONObject e = new JSONObject();
        try {
            e.put("t", v);
            e.put("s", TitleLook.pack(look == null ? TitleLook.defaults() : look));
            if (exp > 0L) e.put("exp", exp);
            if (at >= 0) l.put(at, e);
            else l.put(e);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
        int sel = picked && at < 0 ? indexOf(l, rec) : (at >= 0 ? at : l.length() - 1);
        if (!picked) sel = at >= 0 ? at : l.length() - 1;
        sp(c).edit().putString(id, encode(l, sel, picked)).apply();
    }

    /** 只改文字，外观沿用原来那套（没设过就是默认）。 */
    public static void set(Context c, String id, String title) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.TITLE);
        put(c, id, title, style(c, id));
    }

    /** 只改外观，文字不动。 */
    public static void setStyle(Context c, String id, int[] look) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.TITLE);
        String t = get(c, id);
        if (t.length() == 0) return;
        put(c, id, t, look, exp(c, id));
    }

    /** 现在显示那条的到期时间（0 = 永久）。 */
    public static long exp(Context c, String id) {
        JSONObject rec = parse(sp(c).getString(id, ""));
        JSONArray l = aliveItems(items(rec));
        return expOf(l.optJSONObject(indexOf(l, rec)));
    }

    public static long remoteExp(Context c, String id) {
        JSONObject rec = parse(rem(c).getString(id, ""));
        JSONArray l = aliveItems(items(rec));
        return expOf(l.optJSONObject(indexOf(l, rec)));
    }

    /** 本机存着称号的所有账号 ID（不含显示开关、提醒开关这些键）。 */
    public static java.util.List<String> owners(Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            for (String k : sp(c).getAll().keySet()) {
                if (k.startsWith(SHOW) || "remind_on".equals(k)) continue;
                if (get(c, k).length() > 0 || remote(c, k).length() > 0) out.add(k);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
        return out;
    }

    /** 把某个账号里已过期的称号清掉（本地那份和云端缓存都清）。 */
    public static void prune(Context c, String id) {
        if (id == null || id.length() == 0) return;
        pruneOne(sp(c), id, false);
        pruneOne(rem(c), id, true);
    }

    private static void pruneOne(SharedPreferences p, String id, boolean remote) {
        try {
            String raw = p.getString(id, "");
            if (raw == null || raw.length() == 0) return;
            JSONObject rec = parse(raw);
            if (rec == null) return;
            JSONArray all = items(rec);
            JSONArray live = aliveItems(all);
            if (live.length() == all.length()) return;
            if (live.length() == 0) {
                p.edit().remove(id).apply();
                return;
            }
            int sel = indexOf(live, rec);
            if (sel < 0 || sel >= live.length()) sel = 0;
            boolean picked = rec.optInt("pick", 0) == 1;
            p.edit().putString(id, encode(live, sel, picked)).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
    }

    /** 启动时整体扫一遍本机称号：过期的直接丢掉，不留旧条目在列表里。 */
    public static void pruneAll(Context c) {
        try {
            for (String k : new java.util.ArrayList<String>(sp(c).getAll().keySet())) {
                if (k.startsWith(SHOW) || "remind_on".equals(k)) continue;
                pruneOne(sp(c), k, false);
            }
            for (String k : new java.util.ArrayList<String>(rem(c).getAll().keySet())) {
                pruneOne(rem(c), k, true);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
    }

    /** 去掉其中一条（下标越界就算了）。 */
    public static void removeAt(Context c, String id, int idx) {
        JSONArray l = list(c, id);
        if (idx < 0 || idx >= l.length()) return;
        JSONArray out = new JSONArray();
        int sel = chooseIdx(c, id);
        int newSel = 0;
        for (int i = 0; i < l.length(); i++) {
            JSONObject o = l.optJSONObject(i);
            if (o == null) continue;
            if (i == idx) {
                if (i < sel) newSel = sel - 1;
                else newSel = Math.min(sel, l.length() - 2);
                continue;
            }
            out.put(o);
        }
        if (out.length() == 0) {
            sp(c).edit().remove(id).apply();
            return;
        }
        if (newSel < 0 || newSel >= out.length()) newSel = 0;
        sp(c).edit().putString(id, encode(out, newSel, true)).apply();
    }

    /* ---------------------------------------------------------- 云端那条 */

    public static String remote(Context c, String id) {
        if (id == null || id.length() == 0) return "";
        return shownOf(remoteList(c, id), parse(rem(c).getString(id, "")));
    }

    public static int[] remoteStyle(Context c, String id) {
        JSONObject rec = parse(rem(c).getString(id, ""));
        JSONArray l = remoteList(c, id);
        return looksAt(l, indexOf(l, rec));
    }

    public static void setRemote(Context c, String id, String title) {
        setRemote(c, id, title, remoteStyle(c, id));
    }

    /* 云端只有一条（老版本或单发）：整份替换成这一条。 */
    public static void setRemote(Context c, String id, String title, int[] look) {
        String v = clean(title);
        if (id == null || id.length() == 0) return;
        JSONArray a = item(v, look);
        if (a.length() == 0) rem(c).edit().remove(id).apply();
        else rem(c).edit().putString(id, encode(a, 0, false)).apply();
    }

    /** 云端那份是一个列表：整份替换（保留云端指定的当前下标）。 */
    public static void setRemoteList(Context c, String id, JSONArray list, int sel) {
        if (id == null || id.length() == 0) return;
        JSONArray a = new JSONArray();
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            String t = clean(o.optString("t", ""));
            if (t.length() == 0) continue;
            JSONObject e = new JSONObject();
            try {
                e.put("t", t);
                String s = o.optString("s", "");
                if (s.length() > 0) e.put("s", s);
                long ex = o.optLong("exp", 0L);
                if (ex > 0L) e.put("exp", ex);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
            a.put(e);
        }
        if (a.length() == 0) {
            rem(c).edit().remove(id).apply();
            return;
        }
        if (sel < 0 || sel >= a.length()) sel = 0;
        rem(c).edit().putString(id, encode(a, sel, false)).apply();
    }

    /**
     * 自己收到云端那份列表时，把本地列表也补齐（本地没有的并进来），
     * 这样「显示哪个称号」里能看到管理层发的全部。手动挑过的选择不动。
     */
    public static void mergeFromRemote(Context c, String id, JSONArray remote) {
        if (id == null || id.length() == 0 || remote.length() == 0) return;
        JSONObject rec = parse(sp(c).getString(id, ""));
        JSONArray l = items(rec);
        int before = l.length();
        boolean picked = rec != null && rec.optInt("pick", 0) == 1;
        boolean lookChanged = false;
        for (int i = 0; i < remote.length(); i++) {
            JSONObject o = remote.optJSONObject(i);
            if (o == null) continue;
            String t = clean(o.optString("t", ""));
            if (t.length() == 0) continue;
            String rs = o.optString("s", "");
            int had = find(l, t);
            if (had >= 0) {
                /* 同名条目已经在了：云端这套配色更新过就要跟着换，
                   以前这里直接 continue，导致第三条以后所有称号都还是最早那套颜色 */
                JSONObject e = l.optJSONObject(had);
                if (e != null) {
                    try {
                        if (rs.length() > 0 && !rs.equals(e.optString("s", ""))) {
                            e.put("s", rs);
                            lookChanged = true;
                        }
                        long rex = o.optLong("exp", 0L);
                        if (rex != e.optLong("exp", 0L)) {
                            if (rex > 0L) e.put("exp", rex); else e.remove("exp");
                            lookChanged = true;
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
                }
                continue;
            }
            JSONObject e = new JSONObject();
            try {
                e.put("t", t);
                String s = o.optString("s", "");
                if (s.length() > 0) e.put("s", s);
                long ex = o.optLong("exp", 0L);
                if (ex > 0L) e.put("exp", ex);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
            l.put(e);
        }
        if (l.length() == before && !lookChanged) return;
        int sel = picked ? indexOf(l, rec) : l.length() - 1;
        sp(c).edit().putString(id, encode(l, sel, picked)).apply();
    }

    /* ------------------------------------------------------------ 展示 */

    /** 实际该显示的称号：本机授予的优先，其次是从云端拿到的。 */
    public static String shown(Context c, String id) {
        String local = get(c, id);
        return local.length() > 0 ? local : remote(c, id);
    }

    /** 实际该显示的外观，规则同上。 */
    public static int[] shownStyle(Context c, String id) {
        if (get(c, id).length() > 0) return style(c, id);
        if (remote(c, id).length() > 0) return remoteStyle(c, id);
        return TitleLook.defaults();
    }

    public static void remove(Context c, String id) {
        if (id != null && id.length() > 0) sp(c).edit().remove(id).apply();
    }

    /** 云端已经撤销：本机这份（含云端缓存）一起忘掉，界面立刻回到「无称号」。 */
    public static void forget(Context c, String id) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.TITLE);
        if (id == null || id.length() == 0) return;
        sp(c).edit().remove(id).remove(SHOW + id).apply();
        rem(c).edit().remove(id).apply();
    }

    /** 当前账号的称号（没有就是空串）。 */
    public static String self(Context c) {
        return shown(c, ProfileStore.id(c));
    }

    public static int[] selfStyle(Context c) {
        return shownStyle(c, ProfileStore.id(c));
    }

    /** 当前账号能挑的全部称号。 */
    public static JSONArray selfList(Context c) {
        return shownList(c, ProfileStore.id(c));
    }

    /** 称号快到期要不要在自己这里提醒一句（默认开）。 */
    public static boolean remind(Context c) {
        return sp(c).getBoolean("remind_on", true);
    }

    public static void setRemind(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.TITLE);
        sp(c).edit().putBoolean("remind_on", on).apply();
    }

    /** 是否在名字后面显示自己的称号，默认显示。 */
    public static boolean show(Context c) {
        return sp(c).getBoolean(SHOW + ProfileStore.id(c), true);
    }

    public static void setShow(Context c, boolean on) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.TITLE);
        sp(c).edit().putBoolean(SHOW + ProfileStore.id(c), on).apply();
    }

    /** 整张表（管理层里列出来用）：ID → 当前显示的文字。 */
    public static JSONObject all(Context c) {
        JSONObject o = new JSONObject();
        try {
            for (java.util.Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
                String k = e.getKey();
                if (k.startsWith(SHOW) || !(e.getValue() instanceof String)) continue;
                JSONObject rec = parse((String) e.getValue());
                if (rec != null) {
                    JSONArray al = aliveItems(items(rec));
                    o.put(k, shownOf(al, rec));
                }
            }
            for (java.util.Map.Entry<String, ?> e : rem(c).getAll().entrySet()) {
                String k = e.getKey();
                if (!(e.getValue() instanceof String) || o.has(k)) continue;
                JSONObject rec = parse((String) e.getValue());
                if (rec != null) {
                    JSONArray al = aliveItems(items(rec));
                    o.put(k, shownOf(al, rec));
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "TitleStore"); }
        return o;
    }
}
