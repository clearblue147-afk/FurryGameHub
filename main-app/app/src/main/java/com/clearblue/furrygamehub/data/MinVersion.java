package com.clearblue.furrygamehub.data;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.view.View;
import android.widget.LinearLayout;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

import org.json.JSONObject;

/**
 * 强制最低版本：管理层定一个版本号，低于它的手机进软件就被挡住，只能更新或退出。
 *
 * 通道 MQTT 保留消息 fgh/min/v1 {"min":813,"at":ms,"sg":签名}，每台 broker 各一份，读时取 at 最新。
 * 管理层自己不受限（不然管理层把门槛调高后自己也进不去了）。
 */
public final class MinVersion {

    public static final String TOPIC = "fgh/min/v1";
    private static final String PREF = "fgh_minver";
    private static final String K_MIN = "min";
    private static final String K_AT = "at";

    private MinVersion() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static String sigText(int min, long at) {
        return "min|" + min + "|" + at;
    }

    /** 本机缓存的最低版本（0 表示没有要求）。 */
    public static int cached(Context c) {
        return sp(c).getInt(K_MIN, 0);
    }

    public static long cachedAt(Context c) {
        return sp(c).getLong(K_AT, 0L);
    }

    /** 本机安装的 versionCode，读不到就当 0。 */
    public static int myCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return android.os.Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void cache(Context c, int min, long at) {
        sp(c).edit().putInt(K_MIN, min).putLong(K_AT, at).apply();
    }

    /** 联网读一次；读到就更新缓存。 */
    public static JSONObject refresh(Context c) {
        java.util.List<String> hosts = Announce.allHosts(c);
        /* 云端一台都没有也继续：Gitee 镜像里可能已经有最低版本号 */
        final JSONObject[] best = new JSONObject[1];
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        for (int i = 0; i < hosts.size() && i < 8; i++) {
            final String host = CloudCard.hostOf(hosts.get(i));
            final int port = CloudCard.portOf(hosts.get(i));
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 4000);
                        byte[] raw = m.fetchBrokerOnly(TOPIC, 4000);
                        if (raw == null || raw.length == 0) return;
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        String sg = o.optString("sg", "");
                        if (sg.length() > 0
                                && !Sig.ok(sigText(o.optInt("min", 0), o.optLong("at", 0)), sg)) return;
                        synchronized (lock) {
                            if (best[0] == null || o.optLong("at", 0) > best[0].optLong("at", 0)) best[0] = o;
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); } finally {
                        if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); }
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        for (Thread t : ts) {
            try { t.join(7000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); }
        }
        JSONObject mir = com.clearblue.furrygamehub.data.Mirrors.json(c, TOPIC);
        if (mir != null) {
            String sg = mir.optString("sg", "");
            boolean sigOk = sg.length() == 0
                    || Sig.ok(sigText(mir.optInt("min", 0), mir.optLong("at", 0)), sg);
            if (sigOk && (best[0] == null || mir.optLong("at", 0) >= best[0].optLong("at", 0))) best[0] = mir;
        }
        JSONObject got = best[0];
        if (got != null) cache(c, got.optInt("min", 0), got.optLong("at", 0));
        return got;
    }

    public static void refreshIfStale(final Context c, long maxAge) {
        if (System.currentTimeMillis() - cachedAt(c) < maxAge) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try { refresh(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); }
            }
        }).start();
    }

    /** 管理层下发：0 表示取消要求。 */
    public static void publish(final Context c, final int min, final CloudCard.Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                try {
                    long at = System.currentTimeMillis();
                    JSONObject o = new JSONObject();
                    o.put("min", min);
                    o.put("at", at);
                    o.put("sg", Sig.sign(sigText(min, at)));
                    byte[] payload = o.toString().getBytes("UTF-8");
                    for (String hp : Announce.allHosts(c)) {
                        String host = CloudCard.hostOf(hp);
                        int port = CloudCard.portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 6000);
                            m.publishRetained(TOPIC, payload);
                            ok++;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); } finally {
                            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); }
                        }
                    }
                    if (ok > 0) cache(c, min, at);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); }
                try {
                    com.clearblue.furrygamehub.core.AppLog.add("MINVER", "最低版本 -> "
                            + (min <= 0 ? "取消要求" : String.valueOf(min)) + " · " + ok + " 台云端");
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MinVersion"); }
                if (cb != null) {
                    if (ok > 0) cb.ok(min <= 0 ? "已取消最低版本要求（" + ok + " 台云端）"
                            : "已要求最低 " + min + "（" + ok + " 台云端）");
                    else cb.fail("一台云端都没连上，没保存成功");
                }
            }
        }).start();
    }

    /** 本机现在是否被挡住。 */
    public static boolean blocked(Context c) {
        if (UpdateLock.isMgmt(c)) return false;
        int min = cached(c);
        int me = myCode(c);
        return min > 0 && me > 0 && me < min;
    }

    /**
     * 界面入口调用：被挡住就弹一个必须处理的层，只能「去更新」或「退出」。
     * 返回 true 表示已经挡住，调用方不要再继续后面的刷新。
     */
    public static boolean enforce(final Activity a) {
        if (!blocked(a)) return false;
        final Palette p = Palette.of(a);
        final LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "需要更新后才能继续使用",
                "需要更新後才能繼續使用", "Update required")));
        body.addView(Sheet.note(a, p, L10n.tr(a,
                "当前版本低于管理层设定的最低版本（最低 " + cached(a) + "，本机 " + myCode(a) + "）。",
                "目前版本低於管理層設定的最低版本（最低 " + cached(a) + "，本機 " + myCode(a) + "）。",
                "This build is below the minimum management set (min " + cached(a)
                        + ", here " + myCode(a) + ").")));
        LinearLayout go = Sheet.row(a, p, L10n.tr(a, "去更新", "去更新", "Update now"), null, p.primary);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.data.Updater.check(a, new Updater.Check() {
                    @Override public void done(final JSONObject latest, final String err) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (latest == null) {
                                    android.widget.Toast.makeText(a,
                                            L10n.tr(a, "查不到更新，可能网络不通：", "查不到更新，可能網路不通：",
                                                    "Cannot reach the update server: ") + err,
                                            android.widget.Toast.LENGTH_LONG).show();
                                    return;
                                }
                                com.clearblue.furrygamehub.data.Updater.show(a, Palette.of(a), latest, true);
                            }
                        });
                    }
                });
            }
        });
        body.addView(go);
        LinearLayout exit = Sheet.row(a, p, L10n.tr(a, "退出", "退出", "Quit"), null, p.textSub);
        exit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.dismissTop(a);
                a.finish();
            }
        });
        body.addView(exit);
        android.app.Dialog d = Sheet.show(a, p, body);
        if (d != null) {
            d.setCancelable(false);
            d.setCanceledOnTouchOutside(false);
            d.setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override public void onCancel(DialogInterface dialog) { a.finish(); }
            });
        }
        return true;
    }

    /** 设置/更新锁页里显示的文案。 */
    public static String label(Context c) {
        int min = cached(c);
        int me = myCode(c);
        if (min <= 0) return L10n.tr(c, "没有要求", "沒有要求", "None");
        return min + L10n.tr(c, "（本机 " + me + "）", "（本機 " + me + "）", " (here " + me + ")");
    }
}
