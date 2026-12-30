package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.core.Bg;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/**
 * 主软件自身的下载与安装记录，只算「软件里的检测更新」这一条通道。
 *
 * 两个口径，都按累计次数算：
 * - 下载：从软件内下载新版安装包的次数，下一次加一
 * - 安装：唤起系统安装器的次数，装新版、装更新的都算，一次加一
 *
 * 两个数都随统计消息上云，管理层把所有人的条目加起来，得到的是全网累计，
 * 不是只算这台设备。
 *
 * 记录同时写本机 pref 和云端一条保留消息（fgh/st/v1/&lt;ID&gt;），
 * 管理层把云端所有条目合并起来看全局数字；发不出去就只留本机，下次再补。
 *
 * 每条记录带一个时间戳（本机最后一次改写它时的时间），并且额外存一份
 * files/stats_local.json 快照：pref 被清掉时快照能救回来，云端被清掉时
 * 本地这份时间更新的记录会被重新发上去（谁发的都发，谁都可能先发现云端空了）。
 */
public final class Stats {

    private static final String PREF = "fgh_stats";
    /** 旧版「有没有下载过」的标记，留着兼容旧数据。 */
    private static final String DL = "adl|";
    /** 下载累计次数。 */
    private static final String DLC = "adlc|";
    private static final String INST = "ainst|";
    /** 这条记录本机最后一次改写（或从云端认领）的时间，毫秒。 */
    private static final String AT = "aat|";
    /** 本机整表快照，pref 被清掉时从这里恢复。 */
    private static final String MIRROR = "stats_local.json";
    private static final String SYNC_AT = "sync_at";

    private Stats() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static String id(Context c) {
        String i = ProfileStore.id(c);
        return i == null ? "" : i;
    }

    /** 软件内下载了一次新版安装包：每下一次加一，谁下的都算。 */
    public static void appDownload(Context c) {
        final String id = id(c);
        if (id.length() == 0) return;
        int n = downloads(c) + 1;
        long now = System.currentTimeMillis();
        sp(c).edit().putInt(DLC + id, n).putBoolean(DL + id, true).putLong(AT + id, now).apply();
        mirror(c);
        CloudCard.publishStats(c, id, n, installed(c), now, null);
    }

    /** 软件内唤起了一次安装：新旧版本、安装更新都算，一次加一。 */
    public static void appInstall(Context c) {
        final String id = id(c);
        if (id.length() == 0) return;
        int n = installed(c) + 1;
        long now = System.currentTimeMillis();
        sp(c).edit().putInt(INST + id, n).putLong(AT + id, now).apply();
        mirror(c);
        CloudCard.publishStats(c, id, downloads(c), n, now, null);
    }

    /** 这台设备上这个账号一共下载过几次新版。 */
    public static int downloads(Context c) {
        String id = id(c);
        if (id.length() == 0) return 0;
        return sp(c).getInt(DLC + id, 0);
    }



    public static int installed(Context c) {
        String id = id(c);
        return id.length() == 0 ? 0 : sp(c).getInt(INST + id, 0);
    }

    /**
     * 这台设备自己的随机标识（首次用时生成，重装会变）。
     * 只用来把「下载/安装次数」按设备去重，跟账号 ID 无关，也不上名片。
     */
    public static String deviceId(Context c) {
        String v = sp(c).getString("dev_id", "");
        if (v != null && v.length() > 0) return v;
        StringBuilder b = new StringBuilder();
        java.util.Random r = new java.util.Random(System.currentTimeMillis() ^ (long) (Math.random() * 1e9));
        for (int i = 0; i < 12; i++) b.append(Integer.toHexString(r.nextInt(16)));
        sp(c).edit().putString("dev_id", b.toString()).apply();
        return b.toString();
    }


    public static int localDlc(Context c, String id) {
        return sp(c).getInt(DLC + id, 0);
    }

    public static int localInst(Context c, String id) {
        return sp(c).getInt(INST + id, 0);
    }

    public static long localAt(Context c, String id) {
        return sp(c).getLong(AT + id, 0L);
    }

    /** 本机所有用过的 ID（多账号时会有几条），给管理层兜底合并。 */
    public static JSONObject localAll(Context c) {
        JSONObject o = new JSONObject();
        try {
            for (java.util.Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
                String k = e.getKey();
                String i = k.startsWith(DLC) ? k.substring(DLC.length())
                        : k.startsWith(DL) ? k.substring(DL.length())
                        : k.startsWith(INST) ? k.substring(INST.length()) : null;
                if (i == null || i.length() == 0) continue;
                JSONObject one = o.optJSONObject(i);
                if (one == null) one = new JSONObject();
                int dlc = localDlc(c, i);
                one.put("dlc", dlc);
                if (dlc > 0) one.put("dl", 1);
                one.put("inst", localInst(c, i));
                one.put("at", localAt(c, i));
                one.put("id", i);
                o.put(i, one);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Stats"); }
        return o;
    }

    /* ───────────────── 本机快照与云端对账 ───────────────── */

    /** 整表写一份到 files/stats_local.json：pref 被清掉还能救。 */
    private static void mirror(Context c) {
        try {
            JSONObject root = new JSONObject();
            root.put("at", System.currentTimeMillis());
            JSONObject rec = new JSONObject();
            for (java.util.Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
                String k = e.getKey();
                if (!k.startsWith(DLC) && !k.startsWith(DL) && !k.startsWith(INST)) continue;
                String i = k.startsWith(DLC) ? k.substring(DLC.length())
                        : k.startsWith(DL) ? k.substring(DL.length())
                        : k.substring(INST.length());
                if (i.length() == 0) continue;
                JSONObject one = rec.optJSONObject(i);
                if (one == null) { one = new JSONObject(); rec.put(i, one); }
                one.put("dlc", localDlc(c, i));
                one.put("inst", localInst(c, i));
                one.put("at", localAt(c, i));
            }
            root.put("rec", rec);
            java.io.File f = new java.io.File(c.getFilesDir(), MIRROR);
            java.io.File tmp = new java.io.File(c.getFilesDir(), MIRROR + ".tmp");
            java.io.FileOutputStream out = new java.io.FileOutputStream(tmp);
            out.write(root.toString().getBytes("UTF-8"));
            out.flush();
            out.close();
            if (!tmp.renameTo(f)) {
                /* 某些机型 renameTo 会失败，退回覆盖写 */
                java.io.FileOutputStream o2 = new java.io.FileOutputStream(f);
                o2.write(root.toString().getBytes("UTF-8"));
                o2.flush();
                o2.close();
                tmp.delete();
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Stats"); }
    }

    /** 快照里比 pref 新的记录补回 pref：重装/清数据后本机这份不至于白丢。 */
    public static void restore(Context c) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), MIRROR);
            if (!f.exists() || f.length() == 0) return;
            byte[] b = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int off = 0, r;
            while (off < b.length && (r = in.read(b, off, b.length - off)) > 0) off += r;
            in.close();
            JSONObject rec = new JSONObject(new String(b, "UTF-8")).optJSONObject("rec");
            if (rec == null) return;
            SharedPreferences.Editor ed = sp(c).edit();
            java.util.Iterator<String> it = rec.keys();
            while (it.hasNext()) {
                String i = it.next();
                JSONObject one = rec.optJSONObject(i);
                if (one == null || i.length() == 0) continue;
                long at = one.optLong("at", 0L);
                if (at <= localAt(c, i)) continue;
                ed.putInt(DLC + i, Math.max(localDlc(c, i), one.optInt("dlc", 0)));
                ed.putInt(INST + i, Math.max(localInst(c, i), one.optInt("inst", 0)));
                ed.putLong(AT + i, at);
                if (one.optInt("dlc", 0) > 0) ed.putBoolean(DL + i, true);
            }
            ed.apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Stats"); }
    }

    private static volatile boolean syncing;

    /** 进前台顺手对一次账：本轮进程只跑一次，隔半小时再允许第二次。 */
    public static void syncCloudIfDue(Context c) {
        long last = sp(c).getLong(SYNC_AT, 0L);
        if (System.currentTimeMillis() - last < 30L * 60L * 1000L) return;
        syncCloud(c, null);
    }

    /**
     * 本地与云端双向对账。
     * 云端没有、本地有 → 把本地这条重新发上去（云端被清了靠的就是这一步）。
     * 云端的时间比本地新 → 拉下来覆盖本地。
     * 两边都有、本地更新 → 推上去。
     */
    public static void syncCloud(final Context c, final CloudCard.Done cb) {
        if (syncing) return;
        syncing = true;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                int pushed = 0, pulled = 0;
                try {
                    restore(c);
                    org.json.JSONArray arr = CloudCard.fetchAllStats(c);
                    java.util.Map<String, JSONObject> cloud = new java.util.HashMap<>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String i2 = o.optString("id", "");
                        if (i2.length() > 0) cloud.put(i2, o);
                    }
                    /* 先把两边都有的、以及只在云端有的处理掉 */
                    for (java.util.Map.Entry<String, JSONObject> e : cloud.entrySet()) {
                        String i = e.getKey();
                        JSONObject o = e.getValue();
                        int cDlc = o.optInt("dlc", o.optInt("dl", 0));
                        int cInst = o.optInt("inst", 0);
                        long cAt = o.optLong("at", 0L);
                        long lAt = localAt(c, i);
                        SharedPreferences.Editor ed = sp(c).edit();
                        if (lAt == 0L) {
                            /* 本地没有：整条认领下来，顺带离线可用 */
                            ed.putInt(DLC + i, cDlc);
                            ed.putInt(INST + i, cInst);
                            ed.putLong(AT + i, cAt);
                            if (cDlc > 0) ed.putBoolean(DL + i, true);
                            ed.apply();
                            pulled++;
                        } else if (cAt > lAt) {
                            /* 云端更新（换机、清数据后重登都算）：以云端为准 */
                            ed.putInt(DLC + i, Math.max(cDlc, localDlc(c, i)));
                            ed.putInt(INST + i, Math.max(cInst, localInst(c, i)));
                            ed.putLong(AT + i, cAt);
                            if (cDlc > 0) ed.putBoolean(DL + i, true);
                            ed.apply();
                            pulled++;
                        } else if (lAt > cAt && (localDlc(c, i) > cDlc || localInst(c, i) > cInst)) {
                            CloudCard.publishStats(c, i, localDlc(c, i), localInst(c, i), lAt, null);
                            pushed++;
                        }
                    }
                    /* 只在本地有的：云端被清了，补发上去 */
                    JSONObject mine = localAll(c);
                    java.util.Iterator<String> it = mine.keys();
                    while (it.hasNext()) {
                        String i = it.next();
                        if (cloud.containsKey(i)) continue;
                        JSONObject one = mine.optJSONObject(i);
                        if (one == null) continue;
                        int dlc = one.optInt("dlc", 0);
                        int inst = one.optInt("inst", 0);
                        if (dlc <= 0 && inst <= 0) continue;
                        CloudCard.publishStats(c, i, dlc, inst, localAt(c, i), null);
                        pushed++;
                    }
                    mirror(c);
                    sp(c).edit().putLong(SYNC_AT, System.currentTimeMillis()).apply();
                    if (cb != null) cb.ok("上推 " + pushed + " · 下拉 " + pulled);
                } catch (Throwable t) {
                    if (cb != null) cb.fail(t.getClass().getSimpleName());
                } finally {
                    syncing = false;
                }
            }
        });
    }
}
