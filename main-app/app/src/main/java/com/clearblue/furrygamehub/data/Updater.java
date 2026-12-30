package com.clearblue.furrygamehub.data;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * 检查更新：不架服务器，靠两条现成通道。
 *
 * 1) 云端（MQTT 保留消息）主题 fgh/rel/v1：一到两秒就能拿到，先问它；
 * 2) GitHub 里 v/latest.json：走多镜像回落（直连 / gh-proxy / ghproxy.net / jsdelivr），总截止 9 秒。
 *
 * 只提示、不静默安装；下载地址只认自己的 CDN，下载完还要比对签名指纹，
 * 对不上就删掉，防止公共通道被人塞一条假链接。
 */
public final class Updater {

    /** 版本信息放在这个主题上。 */
    public static final String TOPIC = "fgh/rel/v1";

    private static final String RAW =
            "https://raw.githubusercontent.com/clearblue147-afk/fgh-cards/main/v/latest.json";
    private static final String JSD =
            "https://cdn.jsdelivr.net/gh/clearblue147-afk/fgh-cards@main/v/latest.json";
    /** Gitee 上同一份 latest.json：国内直连，GitHub 全挂时靠它拿到新版本号。 */
    private static final String GITEE =
            "https://gitee.com/clearbluefgh/furrygamehubyouju/raw/master/v/latest.json";
    /** 历史版本清单（发布脚本每次都往里补一条）：管理层选「更新到哪一版」时用它列版本。 */
    private static final String HIST_GT =
            "https://gitee.com/clearbluefgh/furrygamehubyouju/raw/master/v/hist.json";
    private static final String HIST_RAW =
            "https://raw.githubusercontent.com/clearblue147-afk/fgh-cards/main/v/hist.json";
    private static final String HIST_JSD =
            "https://cdn.jsdelivr.net/gh/clearblue147-afk/fgh-cards@main/v/hist.json";
    /**
     * 备用下载地址文件：Cloud CDN 直连不通时给人一条能自己打开的链接（云盘等）。
     * 它单独躺一个文件里，换地址只改这份 JSON，不用重新打包、也不用重新发版。
     * 结构：{"url":"https://…","name":"1.8.0913","code":917,"at":ms}（签名可选，见 bkOf）
     */
    private static final String BK_GT =
            "https://gitee.com/clearbluefgh/furrygamehubyouju/raw/master/v/backup.json";
    private static final String BK_RAW =
            "https://raw.githubusercontent.com/clearblue147-afk/fgh-cards/main/v/backup.json";
    private static final String BK_JSD =
            "https://cdn.jsdelivr.net/gh/clearblue147-afk/fgh-cards@main/v/backup.json";
    private static final String[] MIRRORS = {
            "gitee", "", "https://gh-proxy.com/", "https://ghproxy.net/", "jsd"
    };

    /** 自己的签名指纹，下载完比对。 */
    private static final String SIGN =
            "30ea81fb54bdaae3e62f3a5b12cc98628cc5935b73496547042f522c51b837f6";

    /** 打开软件就查一次；同一分钟内重复调用（onCreate 多处触发）只发一次请求。 */
    private static final long AUTO_GAP = 60L * 1000;
    /** 已经有弹窗在屏幕上时不再叠一个。 */
    private static boolean showing = false;

    private Updater() {}

    public interface Check { void done(JSONObject latest, String err); }

    public static String currentName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    public static int currentCode(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static android.content.SharedPreferences sp(Context c) {
        return c.getSharedPreferences("fgh_cloud", Context.MODE_PRIVATE);
    }

    /**
     * 打开软件就查一次更新：没有新版本什么都不弹，有新版本才弹「立即更新 / 暂不更新」。
     * 之前「忽略此版本」会永久屏蔽，这里不再走那套：每次打开都会再问一次。
     */
    public static void autoCheck(final Activity a) {
        if (showing) return;
        long last = sp(a).getLong("upd_at", 0L);
        if (System.currentTimeMillis() - last < AUTO_GAP) return;
        sp(a).edit().putLong("upd_at", System.currentTimeMillis()).apply();
        check(a, new Check() {
            @Override public void done(final JSONObject latest, final String err) {
                if (latest == null) {
                    /* 这次没查通：把时间戳退回去，下次打开还能再试 */
                    sp(a).edit().putLong("upd_at", 0L).apply();
                    return;
                }
                final Activity act = a;
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (act.isFinishing() || showing) return;
                        if (isNewer(act, latest)) show(act, Palette.of(act), latest, false);
                    }
                });
            }
        });
    }

    public static void check(final Context c, final Check cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject o = null;
                String err = "";
                /* 更新锁：默认锁着，只有管理层开了「全员更新」或被单独邀请的账号才查得到新版本；
                   其余人不管怎么点，都只能看到「已经是最新版本」。 */
                if (!UpdateLock.isMgmt(c)) {
                    try { UpdateLock.refresh(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
                    if (!UpdateLock.allowed(c)) {
                        JSONObject cur = new JSONObject();
                        try {
                            cur.put("code", currentCode(c));
                            cur.put("name", currentName(c));
                            cur.put("url", "");
                            cur.put("note", "");
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
                        sp(c).edit().putLong("upd_checked", System.currentTimeMillis())
                                .putString("upd_src", "LOCKED")
                                .putInt("upd_code", currentCode(c)).apply();
                        if (cb != null) cb.done(cur, "");
                        return;
                    }
                }
                /* 版本消息也存在每台 broker 上：只读一台时读到的是旧的那份，
                   就会出现「明明发了新版，点半天还说当前是最新」。全读、取 code 最大。 */
                o = fromMqBest(c);
                /* MQTT 上的保留消息只要比本机新就直接用；否则再问 GitHub，
                   两边都拿到时取 code 大的那一个——旧保留消息不能再把新版挡住。 */
                boolean mqNewer = o != null && o.optInt("code", 0) > currentCode(c);
                if (!mqNewer) {
                    String[] last = new String[]{""};
                    JSONObject gh = fromGh(c, last);
                    if (gh == null) {
                        err = last[0];
                    } else if (o == null || gh.optInt("code", 0) >= o.optInt("code", 0)) {
                        o = gh;
                    }
                }
                JSONObject good = trusted(o) ? o : null;
                good = applyCap(c, good);
                sp(c).edit().putLong("upd_checked", System.currentTimeMillis())
                        .putString("upd_src", good == null ? "" : (mqNewer ? "MQTT" : "GitHub"))
                        .putInt("upd_code", good == null ? 0 : good.optInt("code", 0)).apply();
                if (cb != null) cb.done(good, err);
            }
        }).start();
    }

    /**
     * 版本上限：管理层把「全部更新到哪一版」定下来之后，任何人再点检测更新都只能看到那一版。
     * 之后的发布都不会越过它，直到管理层解除或者换到下一版。
     * 上限地址只认白名单域名；地址不可信时当没设上限处理。
     */
    private static JSONObject applyCap(Context c, JSONObject o) {
        if (o == null) return null;
        try {
            if (UpdateLock.isMgmt(c)) return o;
            int cap = UpdateLock.capCode(c);
            String capUrl = UpdateLock.capUrl(c);
            if (cap <= 0 || capUrl.length() == 0) return o;
            if (!trustedUrl(capUrl)) return o;
            if (o.optInt("code", 0) <= cap) return o;
            JSONObject z = new JSONObject();
            z.put("code", cap);
            z.put("name", UpdateLock.capName(c));
            z.put("url", capUrl);
            z.put("note", L10n.tr(c, "管理层锁定的版本", "管理層鎖定的版本", "Version set by the team"));
            z.put("cap", 1);
            return z;
        } catch (Throwable t) {
            return o;
        }
    }

    public interface Hist { void done(JSONArray list); }

    /** 历史版本清单：Gitee → GitHub 直连 → jsDelivr，读到就缓存一份。 */
    public static void history(final Context c, final Hist cb) {
        String cached = sp(c).getString("hist_json", "");
        if (cached.length() > 0 && cb != null) {
            try { cb.done(new JSONArray(cached)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
        }
        new Thread(new Runnable() {
            @Override public void run() {
                JSONArray list = null;
                String[] urls = {HIST_GT, HIST_RAW, HIST_JSD};
                for (String base : urls) {
                    String url = base + (base.indexOf('?') >= 0 ? "&" : "?") + "t=" + System.currentTimeMillis();
                    HttpURLConnection hc = null;
                    try {
                        hc = (HttpURLConnection) new URL(url).openConnection();
                        hc.setConnectTimeout(3000);
                        hc.setReadTimeout(3500);
                        hc.setInstanceFollowRedirects(true);
                        hc.setUseCaches(false);
                        if (hc.getResponseCode() != 200) continue;
                        InputStream in = hc.getInputStream();
                        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[2048];
                        int n;
                        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                        in.close();
                        String text = new String(bo.toByteArray(), "UTF-8");
                        JSONArray arr = new JSONArray(text);
                        /* 只留「带可信地址」的条目：清单被人改过也塞不进安装包 */
                        JSONArray keep = new JSONArray();
                        java.util.ArrayList<JSONObject> rows = new java.util.ArrayList<JSONObject>();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject r = arr.optJSONObject(i);
                            if (r == null) continue;
                            if (r.optInt("code", 0) <= 0) continue;
                            if (!trustedUrl(r.optString("url", ""))) continue;
                            rows.add(r);
                        }
                        java.util.Collections.sort(rows, new java.util.Comparator<JSONObject>() {
                            @Override public int compare(JSONObject x, JSONObject y) {
                                return y.optInt("code", 0) - x.optInt("code", 0);
                            }
                        });
                        for (JSONObject r : rows) keep.put(r);
                        list = keep;
                        sp(c).edit().putString("hist_json", keep.toString()).apply();
                        break;
                    } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater");
                    } finally {
                        if (hc != null) hc.disconnect();
                    }
                }
                if (list != null && cb != null) {
                    final JSONArray out = list;
                    if (c instanceof Activity) {
                        ((Activity) c).runOnUiThread(new Runnable() {
                            @Override public void run() { cb.done(out); }
                        });
                    } else {
                        cb.done(out);
                    }
                }
            }
        }).start();
    }

    /** 把每台服务器上的版本保留消息都读回来，取 code 最大的那条。 */
    private static JSONObject fromMqBest(Context c) {
        final String[] hosts = new String[8];
        final int[] ports = new int[8];
        final String[] all = new String[8];
        int n = 0;
        for (String hp : CloudCard.orderLive(c)) {
            /* 只问 4 台：每台一个线程一次握手，8 台同时开会把主线程饿住（检测更新时整页发顿） */
            if (n >= 4) break;
            String host = CloudCard.hostOf(hp);
            if (host.length() == 0) continue;
            hosts[n] = host;
            ports[n] = CloudCard.portOf(hp);
            n++;
        }
        if (n == 0) return null;
        final JSONObject[] best = new JSONObject[1];
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        for (int i = 0; i < n; i++) {
            final String host = hosts[i];
            final int port = ports[i];
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 3000);
                        byte[] raw = m.fetchRetained(TOPIC, 2000);
                        if (raw == null || raw.length == 0) return;
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        synchronized (lock) {
                            if (best[0] == null || o.optInt("code", 0) > best[0].optInt("code", 0)) best[0] = o;
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); } finally {
                        if (m != null) m.close();
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        long deadline = System.currentTimeMillis() + 4500L;
        for (Thread t : ts) {
            try {
                long left = deadline - System.currentTimeMillis();
                if (left > 0) t.join(left);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
        }
        return best[0];
    }

    private static JSONObject fromGh(Context c, String[] lastErr) {
        long deadline = System.currentTimeMillis() + 9000;
        /* 上次哪个镜像通了就先试它，省掉前面几个必超时的等待。
           直连的镜像值是空串，存下来也等于没存，所以直连另记成 "direct"。 */
        String hit = sp(c).getString("gh_hit", "");
        if ("direct".equals(hit)) hit = "";
        java.util.LinkedList<String> order = new java.util.LinkedList<String>();
        if (hit != null) {
            for (String m : MIRRORS) if (m.equals(hit)) order.add(m);
        }
        for (String m : MIRRORS) if (!order.contains(m)) order.add(m);
        for (String m : order) {
            if (System.currentTimeMillis() > deadline) break;
            String base = "gitee".equals(m) ? GITEE
                    : ("jsd".equals(m) ? JSD : (m.length() == 0 ? RAW : m + RAW));
            String url = base + (base.indexOf('?') >= 0 ? "&" : "?") + "t=" + System.currentTimeMillis();
            HttpURLConnection hc = null;
            try {
                hc = (HttpURLConnection) new URL(url).openConnection();
                hc.setConnectTimeout(3000);
                hc.setReadTimeout(3500);
                hc.setInstanceFollowRedirects(true);
                hc.setRequestProperty("Cache-Control", "no-cache, no-store");
                hc.setRequestProperty("Pragma", "no-cache");
                hc.setUseCaches(false);
                if (hc.getResponseCode() != 200) {
                    lastErr[0] = "HTTP " + hc.getResponseCode() + " · " + url;
                    continue;
                }
                InputStream in = hc.getInputStream();
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                sp(c).edit().putString("gh_hit", m.length() == 0 ? "direct" : m).apply();
                return new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            } catch (Throwable t) {
                lastErr[0] = (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            } finally {
                if (hc != null) hc.disconnect();
            }
        }
        return null;
    }

    /** 允许用来发安装包的域名；以后换 CDN 只改这一行，不用再动判断逻辑。 */
    private static final String[] TRUSTED_HOSTS = {
            "https://aka.doubaocdn.com/",
            "https://doubaocdn.com/",
    };

    /** 地址必须是白名单里某个域名开头的 https 链接。 */
    public static boolean trustedUrl(String url) {
        if (url == null) return false;
        for (String host : TRUSTED_HOSTS) if (url.startsWith(host)) return true;
        return false;
    }

    /** 来源不可信的直接丢掉。 */
    private static boolean trusted(JSONObject o) {
        if (o == null) return false;
        if (o.optInt("code", 0) <= 0) return false;
        return trustedUrl(o.optString("url", ""));
    }

    /** 「上次检查：昨天 21:03 · 来源 GitHub」这样一行小字。 */
    public static String lastCheckText(Context c) {
        long at = sp(c).getLong("upd_checked", 0L);
        if (at <= 0L) return L10n.tr(c, "这次是第一次检查更新", "這次是第一次檢查更新", "First update check");
        String src = sp(c).getString("upd_src", "");
        String when = When.stamp(at);
        String who = "MQTT".equals(src) ? "MQTT" : ("GitHub".equals(src) ? "GitHub" : L10n.tr(c, "未知", "未知", "unknown"));
        return L10n.tr(c, "上次检查 ", "上次檢查 ", "Last check ") + when
                + L10n.tr(c, " · 来源 ", " · 來源 ", " · via ") + who;
    }

    public static boolean isNewer(Context c, JSONObject o) {
        return o != null && o.optInt("code", 0) > currentCode(c);
    }

    private static boolean isSkipped(Context c, JSONObject o) {
        int skip = sp(c).getInt("upd_skip", 0);
        return o != null && skip > 0 && o.optInt("code", 0) <= skip;
    }

    /** 本机缓存的备用下载地址（不联网）：先看管理层在更新锁里设的那条，再看文件缓存。 */
    public static String backupCached(Context c) {
        String fb = "";
        try { fb = UpdateLock.fallbackUrl(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
        if (fb.length() > 0) return fb;
        return sp(c).getString("bk_url", "");
    }

    /** 云盘提取码/密码（没有就空串）：管理层设的那条优先，其次文件里的。 */
    public static String backupPwd(Context c) {
        String fb = "";
        try { fb = UpdateLock.fallbackUrl(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
        if (fb.length() > 0) {
            String pw = "";
            try { pw = UpdateLock.fallbackPwd(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
            if (pw != null && pw.length() > 0) return pw;
        }
        return sp(c).getString("bk_pwd", "");
    }

    /** 只取 v/backup.json 那一份缓存（不看更新锁里设的），给管理层看状态用。 */
    public static String fileBackupUrl(Context c) {
        return sp(c).getString("bk_url", "");
    }

    public static String fileBackupPwd(Context c) {
        return sp(c).getString("bk_pwd", "");
    }

    /** 备用地址文件里的版本名（没有就空串）。 */
    public static String backupName(Context c) {
        String fb = backupCached(c);
        String u = sp(c).getString("bk_url", "");
        if (fb.length() == 0 || !fb.equals(u)) return "";
        return sp(c).getString("bk_name", "");
    }

    /**
     * 后台读一次 v/backup.json 并写进缓存，读完回调（不保证有网）。
     * 顺序：Gitee raw → GitHub 直连 → jsDelivr，和 latest.json 一致。
     */
    public static void fetchBackup(final Context c, final Runnable done) {
        new Thread(new Runnable() {
            @Override public void run() {
                String[] urls = {BK_GT, BK_RAW, BK_JSD};
                for (String base : urls) {
                    String url = base + (base.indexOf('?') >= 0 ? "&" : "?") + "t=" + System.currentTimeMillis();
                    HttpURLConnection hc = null;
                    try {
                        hc = (HttpURLConnection) new URL(url).openConnection();
                        hc.setConnectTimeout(3000);
                        hc.setReadTimeout(3500);
                        hc.setInstanceFollowRedirects(true);
                        hc.setUseCaches(false);
                        if (hc.getResponseCode() != 200) continue;
                        InputStream in = hc.getInputStream();
                        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[1024];
                        int n;
                        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                        in.close();
                        JSONObject o = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
                        String u = o.optString("url", "").trim();
                        if (!(u.startsWith("https://") || u.startsWith("http://"))) {
                            /* 文件里空着或写错：清掉缓存，别把旧地址一直挂在那儿 */
                            sp(c).edit().remove("bk_url").remove("bk_name").remove("bk_pwd").apply();
                            break;
                        }
                        sp(c).edit().putString("bk_url", u)
                                .putString("bk_name", o.optString("name", ""))
                                .putString("bk_pwd", o.optString("pwd", "").trim()).apply();
                        break;
                    } catch (Throwable ignored) {
                        com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater");
                    } finally {
                        if (hc != null) hc.disconnect();
                    }
                }
                if (done != null) {
                    if (c instanceof Activity) {
                        ((Activity) c).runOnUiThread(done);
                    } else {
                        done.run();
                    }
                }
            }
        }).start();
    }

    public static void skip(Context c, int code) {
        sp(c).edit().putInt("upd_skip", code).apply();
    }

    /** 弹更新提示：只给「去下载 / 忽略此版本 / 以后再说」，不自动装。 */
    public static void show(final Activity a, Palette p, final JSONObject o, boolean manual) {
        /* 自动检查要遵守「忽略此版本」：用户点过忽略，同一个 code 就静默跳过，
           下一版照常提醒；手动点「检查更新」不受影响，自己点了就该看见。 */
        if (!manual && isSkipped(a, o)) return;
        final Dialog[] holder = new Dialog[1];
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "发现新版本 ", "發現新版本 ", "New version ")
                + o.optString("name", "")));
        String note = o.optString("note", "");
        String head = L10n.tr(a, "当前 ", "目前 ", "Now ") + currentName(a) + " → "
                + L10n.tr(a, "最新 ", "最新 ", "latest ") + o.optString("name", "");
        body.addView(Sheet.note(a, p, head + (note.length() == 0 ? "" : "\n\n" + note)
                + "\n\n" + lastCheckText(a)));

        final TextView status = Sheet.note(a, p, "");
        status.setVisibility(View.GONE);
        body.addView(status);

        /* 备用地址（云盘之类）：CDN 短链下不动的时候，点一下就用浏览器打开，自己去下。
           来源两处：管理层在更新锁里设的那条（带签名），或者仓库里的 v/backup.json
           ——后者换地址只要改文件，不用重新打包、不用重新发版。
           它不参与自动下载，所以不做 CDN 白名单校验，只挡非 http(s)。 */
        final TextView alt = Sheet.note(a, p, "");
        alt.setTextColor(p.primary);
        alt.setPadding(0, Ui.dp(a, 10), 0, 0);
        alt.setVisibility(View.GONE);
        body.addView(alt);
        final String[] fb = new String[]{backupCached(a)};
        final Runnable paintAlt = new Runnable() {
            @Override public void run() {
                String u = backupCached(a);
                fb[0] = u;
                if (u.length() == 0) {
                    alt.setText("");
                    alt.setVisibility(View.GONE);
                    return;
                }
                String nm = backupName(a);
                final String pw = backupPwd(a);
                alt.setText(L10n.tr(a, "下载很慢或失败？用备用链接（浏览器打开）",
                                "下載很慢或失敗？用備用連結（瀏覽器開啟）",
                                "Download slow or failing? Use the backup link (opens in browser)")
                        + (nm.length() == 0 ? "" : " · " + nm)
                        + "\n" + u
                        + (pw.length() == 0 ? ""
                        : "\n" + L10n.tr(a, "提取码：" + pw + "（长按这一行可复制）",
                                "提取碼：" + pw + "（長按這一行可複製）",
                                "Passcode: " + pw + " (long-press to copy)")));
                alt.setVisibility(View.VISIBLE);
            }
        };
        paintAlt.run();
        alt.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String u = fb[0] == null ? "" : fb[0].trim();
                if (u.length() == 0) return;
                try {
                    Intent it = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(it);
                } catch (Throwable t) {
                    Toast.makeText(a, L10n.tr(a, "打不开这条链接，先复制它到浏览器里",
                                    "打不開這條連結，先複製它到瀏覽器裡",
                                    "Can't open it; copy the link into a browser"), Toast.LENGTH_LONG).show();
                }
            }
        });
        alt.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                String u = fb[0] == null ? "" : fb[0].trim();
                String pw = backupPwd(a);
                String txt = pw.length() == 0 ? u : u + "\n" + pw;
                if (txt.length() == 0) return false;
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("fgh", txt));
                    Toast.makeText(a, L10n.tr(a, "链接和提取码已复制", "連結和提取碼已複製",
                            "Link and passcode copied"), Toast.LENGTH_SHORT).show();
                    return true;
                } catch (Throwable t) {
                    return false;
                }
            }
        });
        /* 手动点「检查更新」时才去刷这份备用地址，别在自动检查里白跑一次网络 */
        if (manual) fetchBackup(a, paintAlt);

        /* 按钮用会自动换行的行容器：窄屏上三颗按钮放不下就落到第二行，
           不再把最右边那颗压成一条竖条。 */
        com.clearblue.furrygamehub.ui.FlowLayout row =
                new com.clearblue.furrygamehub.ui.FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.setPadding(0, Ui.dp(a, 12), 0, 0);

        final TextView later = pill(a, p, L10n.tr(a, "暂不更新", "暫不更新", "Not now"), false);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        final TextView go = pill(a, p, L10n.tr(a, "立即更新", "立即更新", "Update now"), true);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                go.setEnabled(false);
                go.setAlpha(0.5f);
                status.setVisibility(View.VISIBLE);
                status.setText(L10n.tr(a, "开始下载…", "開始下載…", "Starting…"));
                download(a, o.optString("url", ""), new Progress() {
                    @Override public void step(final long got, final long total) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                status.setText(L10n.tr(a, "正在下载 ", "正在下載 ", "Downloading ")
                                        + (total > 0 ? (got * 100 / total) + "%" : (got / 1024) + " KB"));
                            }
                        });
                    }
                    @Override public void done(final File apk, final boolean ok, final String msg) {
                        a.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (!ok) {
                                    status.setText(L10n.tr(a, "下载或校验失败：", "下載或校驗失敗：",
                                            "Download or check failed: ") + msg
                                            + (fb[0] != null && fb[0].length() > 0
                                            ? L10n.tr(a, "\n点上面的备用链接，用浏览器自己下载安装包。",
                                                    "\n點上面的備用連結，用瀏覽器自己下載安裝包。",
                                                    "\nTap the backup link above and grab the APK in your browser.")
                                            : ""));
                                    go.setEnabled(true);
                                    go.setAlpha(1f);
                                    return;
                                }
                                /* 软件内把新版包下完了：这个用户算「下载过」 */
                                try { com.clearblue.furrygamehub.data.Stats.appDownload(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
                                status.setText(L10n.tr(a, "校验通过，正在打开安装界面…",
                                        "校驗通過，正在開啟安裝介面…", "Verified; opening the installer…"));
                                if (holder[0] != null) holder[0].dismiss();
                                install(a, apk);
                            }
                        });
                    }
                });
            }
        });
        final TextView skip = pill(a, p, L10n.tr(a, "忽略此版本", "忽略此版本", "Skip this build"), false);
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.skip(a, o.optInt("code", 0));
                if (holder[0] != null) holder[0].dismiss();
                Toast.makeText(a, L10n.tr(a, "这一版不再提示你，下一版照常提醒",
                                "這一版不再提示你，下一版照常提醒",
                                "Skipped this build; the next one will still be announced"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        row.addView(go);
        row.addView(skip);
        row.addView(later);
        body.addView(row);
        showing = true;
        holder[0] = Sheet.show(a, p, body);
        if (holder[0] != null) {
            holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface d) { showing = false; }
            });
        } else {
            showing = false;
        }
    }

    public interface Progress {
        void step(long got, long total);
        void done(File apk, boolean ok, String msg);
    }

    /** 下载到插件包目录（ApkProvider 认识这里），下完比对签名指纹。 */
    public static void download(final Context c, final String url, final Progress cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                if (!trustedUrl(url)) {
                    cb.done(null, false, "来源不可信");
                    return;
                }
                File dir = com.clearblue.furrygamehub.plugin.PluginInstaller.apkDir(c);
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "FGH-update.apk");
                File part = new File(dir, "FGH-update.apk.part");
                /* 断点续传：上次下了半截就接着下；签名对不上就丢掉重下一次 */
                int attempt = 0;
                Throwable last = null;
                while (attempt < 2) {
                    attempt++;
                    boolean resume = part.isFile() && part.length() > 0;
                    HttpURLConnection hc = null;
                    try {
                        hc = (HttpURLConnection) new URL(url).openConnection();
                        hc.setConnectTimeout(8000);
                        hc.setReadTimeout(15000);
                        hc.setInstanceFollowRedirects(true);
                        long have = resume ? part.length() : 0L;
                        if (have > 0) hc.setRequestProperty("Range", "bytes=" + have + "-");
                        int resp = hc.getResponseCode();
                        boolean ranged = resp == 206;
                        long total;
                        if (!ranged) {
                            /* 服务端不认 Range：从头来 */
                            have = 0L;
                            if (part.exists()) part.delete();
                        }
                        long len = hc.getContentLength();
                        total = ranged ? have + len : len;
                        InputStream in = hc.getInputStream();
                        FileOutputStream fo = new FileOutputStream(part, ranged);
                        byte[] buf = new byte[8192];
                        long got = have;
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            fo.write(buf, 0, n);
                            got += n;
                            cb.step(got, total);
                        }
                        fo.flush();
                        fo.close();
                        in.close();
                        hc.disconnect();
                        if (out.exists()) out.delete();
                        if (!part.renameTo(out)) {
                            FileOutputStream copyOut = new FileOutputStream(out, false);
                            java.io.FileInputStream fi = new java.io.FileInputStream(part);
                            while ((n = fi.read(buf)) > 0) copyOut.write(buf, 0, n);
                            fi.close();
                            copyOut.close();
                            part.delete();
                        }
                        String cert = certOf(c, out.getAbsolutePath());
                        if (cert == null) {
                            out.delete();
                            last = new Exception("安装包读不出来");
                            if (attempt < 2) continue;
                            cb.done(null, false, "安装包读不出来");
                            return;
                        }
                        if (!SIGN.equalsIgnoreCase(cert)) {
                            out.delete();
                            last = new Exception("签名指纹对不上");
                            /* 常见原因是续传拼坏了：删掉重下一次再说 */
                            if (attempt < 2) continue;
                            cb.done(null, false, "签名指纹对不上，已删除");
                            return;
                        }
                        cb.done(out, true, "");
                        return;
                    } catch (Throwable t) {
                        last = t;
                        try { if (hc != null) hc.disconnect(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
                        /* 网络断了：半截留着，下一轮续传 */
                        if (attempt >= 2) {
                            String msg = last.getMessage() == null
                                    ? last.getClass().getSimpleName() : last.getMessage();
                            cb.done(null, false, msg + "（已保留进度，再点一次接着下）");
                            return;
                        }
                    }
                }
                cb.done(null, false, last == null ? "下载失败" : String.valueOf(last));
            }
        }).start();
    }

    private static String certOf(Context c, String path) {
        try {
            PackageManager pm = c.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo pi = pm.getPackageArchiveInfo(path, flags);
            if (pi == null) return null;
            Signature sig = null;
            if (pi.signatures != null && pi.signatures.length > 0) sig = pi.signatures[0];
            else if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                Signature[] arr = pi.signingInfo.getApkContentsSigners();
                if (arr != null && arr.length > 0) sig = arr[0];
            }
            if (sig == null) return null;
            byte[] d = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray());
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format(java.util.Locale.US, "%02x", x));
            return b.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    public static void install(Context c, File apk) {
        /* 软件内装新版：装一次算一次，装更新也算；拉不起安装器的那次不算，别虚增 */
        boolean launched = false;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(ApkProvider.uriFor(c, apk), "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(i);
            launched = true;
        } catch (Throwable t) {
            Toast.makeText(c, L10n.tr(c, "打不开安装界面，请到文件里手动安装",
                    "打不開安裝介面，請到檔案裡手動安裝",
                    "Cannot open the installer; install the file manually"), Toast.LENGTH_LONG).show();
        }
        if (launched) {
            try { com.clearblue.furrygamehub.data.Stats.appInstall(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Updater"); }
        }
    }

    private static TextView pill(Activity a, Palette p, String text, boolean primary) {
        TextView t = Ui.tv(a, text, 12.5f, primary ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        /* 单行：文字绝不折行，宁可整颗按钮换到下一行 */
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setMinHeight(Ui.dp(a, 34));
        t.setPadding(Ui.dp(a, 14), Ui.dp(a, 9), Ui.dp(a, 14), Ui.dp(a, 9));
        t.setBackground(Ui.bg(a, primary ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 18));
        t.setClickable(true);
        return t;
    }
}
