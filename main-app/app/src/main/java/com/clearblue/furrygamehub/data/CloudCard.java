package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.core.Bg;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 云名片：把个人页发布到一个公开的 GitHub 仓库里，别人按 ID 就能打开。
 *
 * 不用自己租服务器：仓库公开，读 raw 地址不需要任何账号，只有发布那侧要一个自己的 token。
 *
 * 目录结构（每个人一个文件夹，内容再多也不会把单个文件撑爆、写不进去）：
 * <pre>
 *   u/&lt;ID&gt;/card.json      资料：名称、简介、标签、统计、头像、背景图
 *   u/&lt;ID&gt;/rec.json       推荐（含推荐语）
 *   u/&lt;ID&gt;/fav.json       内容收藏
 *   u/&lt;ID&gt;/web.json       网页收藏
 *   u/&lt;ID&gt;/history.json   浏览历史
 *   i/&lt;00..31&gt;.json       用户索引分片（id / 名称 / 小头像），用来随机逛人
 * </pre>
 * 索引按 ID 去重，所以同一 ID 永远只有一条，不会重复。
 */
public final class CloudCard {

    public static final String OWNER_DEFAULT = "clearblue147-afk";
    public static final String REPO_DEFAULT = "fgh-cards";

    /** 分栏数据文件，与公开设置里的四个开关同名。 */
    public static final String[] SECTIONS = {"rec", "fav", "web", "history"};

    /** 索引分片数：32 片足够打散，单个人发布时只改一片。 */
    public static final int BUCKETS = 32;

    /** 单栏最多上传多少条，配合「每人一个文件夹」防止单个文件过大。 */
    private static final int CAP_REC = 500;
    /**
     * 浏览记录公开到什么程度：0 关闭（默认）、1 只发标题、2 最近 50 条带链接、3 全部带链接（上限 500）。
     */
    public static int hisMode(Context c) {
        return sp(c).getInt(KEY_HIS_MODE, 0);
    }

    public static void setHisMode(Context c, int mode) {
        sp(c).edit().putInt(KEY_HIS_MODE, Math.max(0, Math.min(3, mode))).apply();
        autoSync(c);
    }

    public static String hisModeName(int m) {
        if (m == 0) return "关闭";
        if (m == 1) return "只发标题";
        if (m == 2) return "最近 50 条带链接";
        return "全部带链接";
    }
    private static final int CAP_FAV = 500;
    private static final int CAP_WEB = 500;
    private static final int CAP_HIS = 500;

    /** 默认中转：全员通用，装上就能发布，不需要自己填任何东西。 */
    public static final String RELAY_DEFAULT = "https://clearbluefgh.clearblue147.workers.dev";

    /** 中转默认口令，与 relay-worker.js 里的 APP_KEY 一致。 */
    public static final String KEY_DEFAULT = "fgh-2026-clearblue";

    private static final String PREF = "fgh_cloud";
    private static final String KEY_RELAY = "relay";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_OWNER = "owner";
    private static final String KEY_REPO = "repo";
    private static final String KEY_MIRROR = "mirror";
    private static final String KEY_MIRROR_EXTRA = "mirror_extra";
    private static final String KEY_RELAY_EXTRA = "relay_extra";
    private static final String KEY_RELAY_GOOD = "relay_good";
    private static final String KEY_MQ = "mq";
    private static final String KEY_MQ_STATE = "mq_state";

    /* ---- Gitee 当数据仓库：国内直连，读走 raw、写走 OpenAPI。
       在 GitHub 与公共 broker 都不通的网络里，这是唯一稳的一条。 ---- */
    public static final String GT_OWNER_DEFAULT = "clearbluefgh";
    public static final String GT_REPO_DEFAULT = "furrygamehubyouju";
    /* 内置令牌不在代码里：assets/gt.bin 是四层加密 + HMAC 校验的文件，
       每次读取都重新验一遍，被改就直接拒绝（见 GtKey）。 */
    private static final String GT_BRANCH = "master";
    private static final String KEY_GT_OWNER = "gt_owner";
    private static final String KEY_GT_REPO = "gt_repo";
    private static final String KEY_GT_TOKEN = "gt_token";
    private static final String KEY_BACKEND = "cloud_backend";
    /** 后端：gitee（默认，先写 Gitee 仓库）/ github（老路径）/ auto（Gitee 不行再回落）。 */
    public static final String BACKEND_GITEE = "gitee";
    public static final String BACKEND_GITHUB = "github";

    /** 云端快速通道：MQTT 保留消息。GitHub 那份照样传，两条通道内容一致。 */
    public static final String MQ_DEFAULT = "broker.codenow.cn:1883\n"
            + "broker.emqx.io:1883\n"
            + "broker.emqx.io:8883\n"
            + "public.mqtthq.com:1883\n"
            + "test.mosquitto.org:1883\n"
            + "test.mosquitto.org:8886\n"
            + "mqtt.eclipseprojects.io:8883\n"
            + "broker.hivemq.com:8883";

    /** 单条云端消息上限，超过就退成不带图的那版。 */
    private static final int MQ_CAP = 900000;

    private CloudCard() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** token 在本地是加密存的（见 SecretBox）；老版本明文读出来顺手迁一次。 */
    public static String token(Context c) {
        String stored = sp(c).getString(KEY_TOKEN, "");
        if (stored == null || stored.length() == 0) return "";
        String plain = sanitize(SecretBox.open(c, stored));
        if (!stored.startsWith("enc:v1:") && plain.length() > 0) {
            sp(c).edit().putString(KEY_TOKEN, SecretBox.seal(c, plain)).apply();
        }
        return plain;
    }

    public static void setToken(Context c, String token) {
        String v = sanitize(token);
        sp(c).edit().putString(KEY_TOKEN, v.length() == 0 ? "" : SecretBox.seal(c, v)).apply();
    }

    /**
     * token 只留有效字符：粘贴时常带换行、空格、引号，甚至把「token xxx」整段复制进来，
     * 这些都会让 GitHub 直接回 401，所以先洗一遍再用。
     */
    public static String sanitize(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == ' ' || ch == '\n' || ch == '\r' || ch == '\t' || ch == '"' || ch == '\'') continue;
            sb.append(ch);
        }
        String v = sb.toString();
        if (v.regionMatches(true, 0, "Authorization:", 0, 14)) v = v.substring(14);
        if (v.regionMatches(true, 0, "token", 0, 5)) v = v.substring(5);
        if (v.regionMatches(true, 0, "Bearer", 0, 6)) v = v.substring(6);
        return v.trim();
    }

    public static String owner(Context c) {
        String v = sp(c).getString(KEY_OWNER, "");
        return v == null || v.length() == 0 ? OWNER_DEFAULT : v.trim();
    }

    public static String repo(Context c) {
        String v = sp(c).getString(KEY_REPO, "");
        return v == null || v.length() == 0 ? REPO_DEFAULT : v.trim();
    }

    public static void setTarget(Context c, String owner, String repo) {
        sp(c).edit().putString(KEY_OWNER, owner == null ? "" : owner.trim())
                .putString(KEY_REPO, repo == null ? "" : repo.trim()).apply();
    }

    /**
     * 中转地址：没手动改过就用内置的那个；历史版本存错的那个自动丢弃。
     *
     * 【写路径为什么是「三条」，不能收敛成一条】
     * 1) MQTT 保留消息：新版本客户端都从这里读，发一条一两秒内所有人可见；
     * 2) GitHub raw：1.7.07xx 之前的老包只认 raw 地址，所以还得继续写，不然老用户看到空白名片；
     * 3) 中转 Worker：替手里没有 GitHub token 的用户去写第 2 条，它本身不是第四份数据。
     * 逻辑上就是「MQTT（主）+ GitHub（兼容老版本）」双写，中转只是 GitHub 那一路的代笔。
     * 删掉任一条都不是简化，而是让某一批用户看不见内容 —— 这条以前在报告里被当成"债务"，是误判。
     */
    public static String relay(Context c) {
        String v = sp(c).getString(KEY_RELAY, "");
        if (v == null) v = "";
        v = v.trim();
        if (v.length() == 0) return RELAY_DEFAULT;
        /* 1.7.0679/0680 内置过一个多写一个字母的地址，存下来的旧值一律作废，
           否则手机会一直用那个不存在的 Worker，表现为 404（error code 1042）。 */
        if (v.contains("clearbbluefgh")) {
            sp(c).edit().remove(KEY_RELAY).apply();
            return RELAY_DEFAULT;
        }
        return v;
    }

    /** 把中转清空，回到内置的默认中转。 */
    public static void setRelay(Context c, String url) {
        sp(c).edit().putString(KEY_RELAY, url == null ? "" : url.trim()).apply();
    }

    /** 备用中转：每行一个，主地址连不上时按顺序试。 */
    public static String relayExtra(Context c) {
        String v = sp(c).getString(KEY_RELAY_EXTRA, "");
        return v == null ? "" : v;
    }

    public static void setRelayExtra(Context c, String v) {
        sp(c).edit().putString(KEY_RELAY_EXTRA, v == null ? "" : v.trim()).apply();
    }

    /** 发布候选：上次成功的 → 主地址 → 备用地址 → 内置默认。 */
    private static List<String> relays(Context c) {
        List<String> out = new ArrayList<String>();
        String good = sp(c).getString(KEY_RELAY_GOOD, null);
        if (good != null && good.length() > 0) out.add(good);
        String main = relay(c);
        if (main.length() > 0 && !out.contains(main)) out.add(main);
        for (String line : splitLines(relayExtra(c))) {
            if (line.startsWith("http") && !out.contains(line)) out.add(line);
        }
        if (!out.contains(RELAY_DEFAULT)) out.add(RELAY_DEFAULT);
        return out;
    }

    /** 上次发布成功用的中转，界面用来显示。 */
    public static String appKey(Context c) {
        String v = sp(c).getString("app_key", "");
        return v == null || v.length() == 0 ? KEY_DEFAULT : v.trim();
    }

    /** 能发布即可：中转优先，没有中转才需要 token。 */
    public static boolean ready(Context c) {
        return relay(c).length() > 0 || token(c).length() > 0;
    }

    // ------------------------------------------------------------------ 地址

    private static String raw(Context c) {
        return "https://raw.githubusercontent.com/" + owner(c) + "/" + repo(c) + "/main/";
    }

    /** 云端目录里记着每个人发布到哪个仓库；读别人的名片时按他那个仓库取，不然自定义仓的读不到。 */
    private static java.util.HashMap<String, String> repoMap(Context c) {
        java.util.HashMap<String, String> m = new java.util.HashMap<>();
        try {
            JSONObject o = new JSONObject(sp(c).getString("repo_map", "{}"));
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                String v = o.optString(k, "");
                if (v != null && v.contains("/")) m.put(k, v);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return m;
    }

    public static void rememberRepo(Context c, String id, String owner, String repo) {
        if (id == null || id.length() == 0 || owner == null || owner.length() == 0
                || repo == null || repo.length() == 0) return;
        try {
            JSONObject o = new JSONObject(sp(c).getString("repo_map", "{}"));
            String v = owner + "/" + repo;
            if (v.equals(o.optString(id, ""))) return;
            /* 只留最近记的 300 个：目录里人数会越来越多，不裁剪会一直长 */
            if (o.length() >= 300) {
                java.util.ArrayList<String> keys = new java.util.ArrayList<>();
                java.util.Iterator<String> it = o.keys();
                while (it.hasNext()) keys.add(it.next());
                java.util.Collections.shuffle(keys, new java.util.Random(0));
                for (int i = 0; i < 60 && i < keys.size(); i++) o.remove(keys.get(i));
            }
            o.put(id, v);
            sp(c).edit().putString("repo_map", o.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 这个 ID 的读取根地址：自己用本机设置，别人用目录里记的仓库。 */
    private static String rawFor(Context c, String id) {
        String self = ProfileStore.id(c);
        if (id != null && id.equals(self)) return raw(c);
        String v = repoMap(c).get(id == null ? "" : id);
        if (v == null) return raw(c);
        return "https://raw.githubusercontent.com/" + v + "/main/";
    }

    private static String api(Context c) {
        return "https://api.github.com/repos/" + owner(c) + "/" + repo(c) + "/contents/";
    }

    // ------------------------------------------------------------ Gitee 数据仓库

    public static String gtOwner(Context c) {
        String v = sp(c).getString(KEY_GT_OWNER, "");
        if (v != null && v.trim().length() > 0) return v.trim();
        String b = GtKey.part(c, 0);
        return b.length() == 0 ? GT_OWNER_DEFAULT : b;
    }

    public static void setGtOwner(Context c, String v) {
        sp(c).edit().putString(KEY_GT_OWNER, v == null ? "" : v.trim()).apply();
    }

    public static String gtRepo(Context c) {
        String v = sp(c).getString(KEY_GT_REPO, "");
        if (v != null && v.trim().length() > 0) return v.trim();
        String b = GtKey.part(c, 1);
        return b.length() == 0 ? GT_REPO_DEFAULT : b;
    }

    public static void setGtRepo(Context c, String v) {
        sp(c).edit().putString(KEY_GT_REPO, v == null ? "" : v.trim()).apply();
    }

    public static String gtToken(Context c) {
        String v = sp(c).getString(KEY_GT_TOKEN, "");
        if (v == null) v = "";
        v = v.trim();
        /* 用户手填的优先；没填就读内置加密文件；文件被改过就什么都给不出来 */
        return v.length() == 0 ? GtKey.part(c, 2) : v;
    }

    /** 内置令牌文件被改过（或损坏）：界面上要明说，且不发出任何请求。 */
    public static boolean gtTampered(Context c) {
        return GtKey.tampered(c);
    }

    public static void setGtToken(Context c, String v) {
        sp(c).edit().putString(KEY_GT_TOKEN, v == null ? "" : v.trim()).apply();
    }

    /** 设置里那一格要显示的东西：用户自己填的才算，空的就显示空（内置的不铺出来）。 */
    public static String gtTokenField(Context c) {
        String v = sp(c).getString(KEY_GT_TOKEN, "");
        return v == null ? "" : v.trim();
    }

    public static String backend(Context c) {
        String v = sp(c).getString(KEY_BACKEND, "");
        if (v == null || v.length() == 0) return BACKEND_GITEE;
        return v;
    }

    public static void setBackend(Context c, String v) {
        if (v == null || v.length() == 0) v = BACKEND_GITEE;
        sp(c).edit().putString(KEY_BACKEND, v).apply();
    }

    /** Gitee 上这份文件的读取地址（匿名可读，公开仓库）。 */
    private static String gtRawBase(Context c) {
        return "https://gitee.com/" + gtOwner(c) + "/" + gtRepo(c) + "/raw/" + GT_BRANCH + "/";
    }

    private static String gtApi(Context c) {
        return "https://gitee.com/api/v5/repos/" + gtOwner(c) + "/" + gtRepo(c) + "/contents/";
    }

    /**
     * 取云端某个文件在 Gitee 上的 sha 与内容（同时拿两样，省一次请求）。
     * 404 表示还没有这个文件，返回长度 0 的数组；其它错误码按异常抛出。
     */
    private static Object[] gtResult(Context c, String path) throws Exception {
        HttpURLConnection get = null;
        try {
            String u = gtApi(c) + path + "?access_token=" + gtToken(c)
                    + "&ref=" + GT_BRANCH + "&r=" + (System.currentTimeMillis() % 1000000L);
            get = (HttpURLConnection) new URL(u).openConnection();
            get.setUseCaches(false);
            get.setConnectTimeout(10000);
            get.setReadTimeout(15000);
            get.setRequestProperty("Cache-Control", "no-cache");
            int code = get.getResponseCode();
            if (code == 404) return new Object[]{null, null};
            if (code != 200) {
                String detail = "";
                try {
                    java.io.InputStream es = get.getErrorStream();
                    if (es != null) detail = gtMessage(read(es));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                if (code == 401 || code == 403) {
                    throw new Exception("Gitee 令牌无效或没权限（HTTP " + code + "）" + detail);
                }
                if (code == 404) return new Object[]{null, null};
                throw new Exception("读 Gitee 失败 HTTP " + code + " " + detail);
            }
            /* Gitee 的怪脾气：路径不存在时不回 404，而是回 200 加一个空数组（列目录）。
               这里只认对象，拿到数组就当「还没这个文件」。 */
            String text = read(get.getInputStream());
            if (text == null || text.trim().length() == 0 || text.trim().charAt(0) != '{') {
                return new Object[]{null, null};
            }
            JSONObject o = new JSONObject(text);
            String sha = o.optString("sha", null);
            byte[] data = null;
            String b64 = o.optString("content", "");
            if (b64 != null && b64.length() > 0) {
                try {
                    data = Base64.decode(b64.replace("\n", "").replace("\r", ""), Base64.DEFAULT);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
            return new Object[]{sha, data};
        } finally {
            if (get != null) get.disconnect();
        }
    }

    /** 单次写入尝试：返回 HTTP 码（200/201 成功），失败不抛，交给上层决定要不要合并重试。 */
    private static int gtPutOnce(Context c, String path, byte[] bytes, String msg)
            throws Exception {
        Object[] cur = gtResult(c, path);
        String sha = (String) cur[0];
        JSONObject body = new JSONObject();
        body.put("access_token", gtToken(c));
        body.put("content", Base64.encodeToString(bytes, Base64.NO_WRAP));
        body.put("message", msg == null ? "update " + path : msg);
        body.put("branch", GT_BRANCH);
        if (sha != null && sha.length() > 0) body.put("sha", sha);
        HttpURLConnection put = null;
        try {
            put = (HttpURLConnection) new URL(gtApi(c) + path).openConnection();
            put.setRequestMethod(sha == null || sha.length() == 0 ? "POST" : "PUT");
            put.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            put.setDoOutput(true);
            put.setConnectTimeout(10000);
            put.setReadTimeout(20000);
            OutputStream os = put.getOutputStream();
            os.write(body.toString().getBytes("UTF-8"));
            os.flush();
            os.close();
            int code = put.getResponseCode();
            if (code != 200 && code != 201) {
                String detail = "";
                try {
                    java.io.InputStream es = put.getErrorStream();
                    if (es != null) detail = gtMessage(read(es));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                com.clearblue.furrygamehub.core.AppLog.add("publish",
                        "Gitee PUT " + path + " HTTP " + code + " " + detail);
            }
            return code;
        } finally {
            if (put != null) put.disconnect();
        }
    }

    /** 索引类文件的写入串行锁：同进程里两个索引写不能各自读-改-写，否则后写的会吃掉前一条。 */
    private static final Object INDEX_LOCK = new Object();

    /**
     * 合并型写入（目录索引 i/、统计索引 s/_index、报错索引 r/_crash_index 这类「一份文件装一列条目」的）。
     * 读 → 把对方新增的条目并进来 → 写，整段在锁里做；撞上 409/422 就重读再并一次，
     * 最多三次。这样两台手机同时在写同一份索引时，不会互相把对方的条目覆盖掉。
     *
     * @param field 条目数组所在的字段名（e / ids / t）
     * @param key   对象条目的主键字段（如 id）；传空串表示数组元素本身就是字符串
     */
    public static void gtPutMerged(Context c, String path, String field, String key,
                                   JSONObject mine, String msg) throws Exception {
        synchronized (INDEX_LOCK) {
            JSONObject box = mine;
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    Object[] cur = gtResult(c, path);
                    byte[] oldRaw = (byte[]) cur[1];
                    if (oldRaw != null && oldRaw.length > 0 && attempt > 0) {
                        try {
                            box = mergeIndex(new JSONObject(new String(oldRaw, "UTF-8")),
                                    box, field, key);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                    int code = gtPutOnce(c, path, box.toString().getBytes("UTF-8"), msg);
                    if (code == 200 || code == 201) return;
                    if (code == 409 || code == 422) {
                        try { Thread.sleep(300L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                        continue;   /* 别人刚写过：重读、并进来、再写 */
                    }
                    throw new Exception("写 Gitee 失败 HTTP " + code + " @ " + path);
                } catch (java.io.IOException io) {
                    if (attempt >= 2) throw io;
                    try { Thread.sleep(500L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                }
            }
            throw new Exception("索引一直在被别人同时改写，稍后再点一次");
        }
    }

    /** 把 old 里我没有的条目补到 box 前面（老的在后，不改变我这条的权威性）。 */
    private static JSONObject mergeIndex(JSONObject old, JSONObject box, String field, String key)
            throws Exception {
        JSONArray mine = box.optJSONArray(field);
        if (mine == null) mine = new JSONArray();
        JSONArray theirs = old.optJSONArray(field);
        if (theirs == null) return box;
        java.util.HashSet<String> have = new java.util.HashSet<String>();
        for (int i = 0; i < mine.length(); i++) {
            if (key.length() == 0) {
                have.add(mine.optString(i, "\u0000#" + i));
            } else {
                JSONObject e = mine.optJSONObject(i);
                if (e != null) have.add(e.optString(key, ""));
            }
        }
        JSONArray merged = new JSONArray();
        for (int i = 0; i < theirs.length(); i++) {
            String k;
            if (key.length() == 0) {
                k = theirs.optString(i, "");
                if (k.length() == 0 || have.contains(k)) continue;
            } else {
                JSONObject e = theirs.optJSONObject(i);
                if (e == null) continue;
                k = e.optString(key, "");
                if (k.length() == 0 || have.contains(k)) continue;
            }
            merged.put(theirs.get(i));
            have.add(k);
        }
        for (int i = 0; i < mine.length(); i++) merged.put(mine.get(i));
        box.put(field, merged);
        return box;
    }

    /** 写一份文件到 Gitee：没有就新建、有就更新，sha 冲突重取一次再写。 */
    private static void gtPut(Context c, String path, byte[] bytes, String msg) throws Exception {
        Object[] cur = gtResult(c, path);
        String sha = (String) cur[0];
        for (int attempt = 0; attempt < 3; attempt++) {
            JSONObject body = new JSONObject();
            body.put("access_token", gtToken(c));
            body.put("content", Base64.encodeToString(bytes, Base64.NO_WRAP));
            body.put("message", msg == null ? "update " + path : msg);
            body.put("branch", GT_BRANCH);
            if (sha != null && sha.length() > 0) body.put("sha", sha);
            HttpURLConnection put = null;
            try {
                put = (HttpURLConnection) new URL(gtApi(c) + path).openConnection();
                put.setRequestMethod(sha == null || sha.length() == 0 ? "POST" : "PUT");
                put.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                put.setDoOutput(true);
                put.setConnectTimeout(10000);
                put.setReadTimeout(20000);
                OutputStream os = put.getOutputStream();
                os.write(body.toString().getBytes("UTF-8"));
                os.flush();
                os.close();
                int code = put.getResponseCode();
                String detail = "";
                try {
                    java.io.InputStream es = code >= 400 ? put.getErrorStream() : null;
                    if (es != null) detail = gtMessage(read(es));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                if (code == 200 || code == 201) return;
                com.clearblue.furrygamehub.core.AppLog.add("publish",
                        "Gitee PUT " + path + " HTTP " + code + " " + detail);
                /* 409/422：同一份文件被别人同时改了，手里的 sha 过期；重取再写。
                   429/403 多数是提交太快被限流，等一会儿再写，不直接判失败。 */
                if (attempt < 2 && (code == 409 || code == 422 || code == 429
                        || code == 403 || code >= 500)) {
                    try { Thread.sleep(code == 429 || code == 403 ? 1600L : 400L); }
                    catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    sha = (String) gtResult(c, path)[0];
                    continue;
                }
                throw new Exception("写 Gitee 失败 HTTP " + code + " @ " + path
                        + (detail.length() == 0 ? "" : "（" + detail + "）"));
            } finally {
                if (put != null) put.disconnect();
            }
        }
        throw new Exception("文件一直在被别人同时改写，稍后再点一次上传");
    }

    private static String gtMessage(String body) {
        if (body == null) return "";
        try {
            JSONObject o = new JSONObject(body);
            String m = o.optString("message", "");
            if (m != null && m.length() > 0) return m;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return body.length() > 120 ? body.substring(0, 120) : body;
    }

    /** 新增/更新目录索引（i/<片>.json）在 Gitee 上的那份。 */
    private static void gtUpdateIndex(Context c, String id) throws Exception {
        String path = "i/" + bucketName(id) + ".json";
        Object[] cur = gtResult(c, path);
        String sha = (String) cur[0];
        Object data = cur[1];
        JSONObject before = null;
        if (data != null) {
            try {
                before = new JSONObject(new String((byte[]) data, "UTF-8"));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        }
        if (before == null) before = new JSONObject();
        JSONArray list = before.optJSONArray("e");
        JSONArray out = new JSONArray();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject e = list.optJSONObject(i);
                if (e == null) continue;
                if (id.equals(e.optString("id", ""))) continue;
                out.put(e);
            }
        }
        JSONObject entry = new JSONObject();
        entry.put("id", id);
        entry.put("n", ProfileStore.name(c));
        entry.put("a", thumb(ProfileStore.avatarFile(c).getAbsolutePath(), 64, true));
        entry.put("rg", com.clearblue.furrygamehub.data.Account.registered(c) ? 1 : 0);
        entry.put("at", System.currentTimeMillis());
        entry.put("phn", com.clearblue.furrygamehub.data.ProfileStore.photoPublic(c)
                ? com.clearblue.furrygamehub.data.PhotoStore.count(c) : 0);
        String ti0 = TitleStore.self(c);
        if (ti0.length() > 0) {
            entry.put("ti", ti0);
            entry.put("ts", com.clearblue.furrygamehub.ui.TitleLook.pack(TitleStore.selfStyle(c)));
            entry.put("tl", titleList(c));
            entry.put("tsel", TitleStore.chooseIdx(c, ProfileStore.id(c)));
        }
        entry.put("o", gtOwner(c));
        entry.put("r", gtRepo(c));
        /* 本机安装标识：同一个安装里换了 ID（重注册、迁移加密前的老数据）时，
           靠它能在索引里认出「这几条其实是同一个账号」，只留最新的一条。 */
        String inst = installId(c);
        if (inst.length() > 0) entry.put("did", inst);
        out.put(entry);
        JSONObject box = new JSONObject();
        box.put("e", out);
        box.put("at", System.currentTimeMillis());
        gtPutMerged(c, path, "e", "id", box, "index " + id);
    }

    /**
     * 这台手机上的安装标识（随机 12 位，装一次生成一次，存在本机设置里）。
     * 只用来在索引里认出「同一个安装留下的多条记录」，不含任何设备信息、可从外面随便看。
     */
    public static String installId(Context c) {
        android.content.SharedPreferences p0 = sp(c);
        String v = p0.getString(KEY_INST, "");
        if (v != null && v.length() >= 8) return v;
        StringBuilder sb = new StringBuilder();
        Random r = new Random(System.nanoTime() ^ (long) (Math.random() * 1e9));
        String abc = "abcdefghijkmnpqrstuvwxyz23456789";
        for (int i = 0; i < 12; i++) sb.append(abc.charAt(r.nextInt(abc.length())));
        v = sb.toString();
        p0.edit().putString(KEY_INST, v).apply();
        return v;
    }

    private static final String KEY_INST = "inst_id";

    /** 只读探一下仓库和令牌：通了返回 null，不通返回一句能看懂的原因。 */
    public static String gtCheck(Context c) {
        if (GtKey.tampered(c)) return GtKey.TAMPERED;
        if (gtToken(c).length() == 0) {
            return "没有可用的 Gitee 令牌：内置文件缺失，请在设置里自己填一份";
        }
        HttpURLConnection get = null;
        try {
            String u = "https://gitee.com/api/v5/repos/" + gtOwner(c) + "/" + gtRepo(c)
                    + "?access_token=" + gtToken(c);
            get = (HttpURLConnection) new URL(u).openConnection();
            get.setConnectTimeout(10000);
            get.setReadTimeout(12000);
            int code = get.getResponseCode();
            if (code == 200) {
                JSONObject o = new JSONObject(read(get.getInputStream()));
                if ("false".equals(o.optString("public", "true"))) {
                    return "仓库是私有的，别人读不到，请在 Gitee 仓库设置里改成公开";
                }
                return null;
            }
            if (code == 401 || code == 403) return "Gitee 令牌无效或权限不够（HTTP " + code + "）";
            if (code == 404) return "Gitee 仓库不存在（HTTP 404）：检查用户名和仓库名";
            return "Gitee 返回 HTTP " + code;
        } catch (Throwable t) {
            return "连不上 Gitee：" + (t.getMessage() == null
                    ? t.getClass().getSimpleName() : t.getMessage());
        } finally {
            if (get != null) get.disconnect();
        }
    }

    /**
     * 静默写一份小文件到 Gitee（称号 / 统计 / 全局开关这类单条数据走这里）。
     * 成功返回 null，失败返回一句原因，从不抛。
     */
    /* ---------------- 写通道闸门：同一个文件不并发写，整体最多 3 个在飞 ---------------- */
    /* 用户实测：连点按钮时一次点会打出好几条上传，通道自己被堵死，最后一条都连不上。
       点击侧现在有 Clicks 挡连点，这里再加一道底：同一路径正在写时，后来的等它写完
       直接拿它结果，不再多打一次请求；全局同时在飞的写请求压到 3 个以内。 */
    private static final java.util.HashMap<String, Long> WRITING_PATH = new java.util.HashMap<String, Long>();
    private static final java.util.HashMap<String, Object[]> WRITE_RESULT =
            new java.util.HashMap<String, Object[]>();
    private static final java.util.concurrent.atomic.AtomicInteger WRITE_LIVE =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private static final int WRITE_MAX = 3;

    private static String gtWriteQuiet(Context c, String path, byte[] bytes, String msg) {
        if (GtKey.tampered(c)) return GtKey.TAMPERED;
        if (gtToken(c).length() == 0) return "没有 Gitee 令牌";
        String key = path == null ? "" : path;
        boolean owner = false;
        synchronized (WRITING_PATH) {
            Long at = WRITING_PATH.get(key);
            if (at == null || System.currentTimeMillis() - at > 60000L) {
                WRITING_PATH.put(key, System.currentTimeMillis());
                owner = true;
            }
        }
        if (!owner) {
            /* 同一个文件正在写：等它，拿它的结果，绝不再打一遍 */
            long deadline = System.currentTimeMillis() + 20000L;
            while (System.currentTimeMillis() < deadline) {
                synchronized (WRITING_PATH) {
                    if (!WRITING_PATH.containsKey(key)) break;
                }
                try { Thread.sleep(80L); } catch (Throwable ignored) { }
            }
            synchronized (WRITING_PATH) {
                Object[] r = WRITE_RESULT.get(key);
                if (r != null) return (String) r[0];
            }
            return null;   // 追不到结果就当成功：那份内容对方已经在写了
        }
        /* 全局并发闸门 */
        long gate = System.currentTimeMillis() + 10000L;
        while (WRITE_LIVE.get() >= WRITE_MAX && System.currentTimeMillis() < gate) {
            try { Thread.sleep(60L); } catch (Throwable ignored) { }
        }
        WRITE_LIVE.incrementAndGet();
        try {
            gtPut(c, path, bytes, msg);
            rememberWrite(key, null);
            return null;
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.AppLog.add("publish",
                    "Gitee 小文件 " + path + " 失败：" + t.getMessage());
            String err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            rememberWrite(key, err);
            return err;
        } finally {
            WRITE_LIVE.decrementAndGet();
            synchronized (WRITING_PATH) {
                WRITING_PATH.remove(key);
            }
        }
    }

    private static void rememberWrite(String key, String err) {
        synchronized (WRITING_PATH) {
            if (WRITE_RESULT.size() > 200) WRITE_RESULT.clear();
            WRITE_RESULT.put(key, new Object[]{err, System.currentTimeMillis()});
        }
    }

    /* ---------------- 通用镜像口（Mirrors 用）：任何主题一份小文件，独立在 r/ 目录 ---------------- */

    /** 镜像写：成功返回 null，失败返回原因，从不抛。 */
    public static String mirrorPut(Context c, String path, byte[] bytes) {
        return gtWriteQuiet(c, path, bytes, "mirror " + path);
    }

    /** 镜像读：没有就 null（不抛）。 */
    public static byte[] mirrorRead(Context c, String path) {
        if (GtKey.tampered(c)) return null;
        if (gtToken(c).length() == 0) return null;
        try {
            Object[] cur = gtResult(c, path);
            return (byte[]) cur[1];
        } catch (Throwable t) {
            return null;
        }
    }

    /** 第三路：有 GitHub token 时后台镜像一份，失败只记日志，不影响任何判断。 */
    public static void mirrorGithub(final Context c, final String path, final byte[] bytes) {
        final String tk = token(c);
        if (tk == null || tk.length() == 0) return;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    putFile(app, tk, path, bytes, "mirror " + path);
                } catch (Throwable t) {
                    com.clearblue.furrygamehub.core.AppLog.add("publish",
                            "GitHub 镜像没成（不影响）：" + t.getMessage());
                }
            }
        }, "gh-mirror").start();
    }

    /** 设置页「测试连接」用：一句人话结果。 */
    public static String gtProbe(Context c) {
        String bad = gtCheck(c);
        if (bad != null) return bad;
        try {
            gtResult(c, "v/ping.json");
        } catch (Throwable t) {
            return "仓库能进，但读文件失败：" + (t.getMessage() == null
                    ? t.getClass().getSimpleName() : t.getMessage());
        }
        return "通：Gitee 仓库可读可写（" + gtOwner(c) + "/" + gtRepo(c) + "）";
    }

    /** 云端名片/目录条目里带了仓库就记下来，之后按 ID 读别人名片会走他自己的仓库。 */
    public static void noteRepo(Context c, JSONObject o) {
        if (o == null) return;
        rememberRepo(c, o.optString("id", ""), o.optString("o", ""), o.optString("r", ""));
    }

    public static String cardUrl(Context c, String id) {
        return rawFor(c, id) + "u/" + id + "/card.json";
    }

    public static String allUrl(Context c, String id) {
        return rawFor(c, id) + "u/" + id + "/all.json";
    }

    public static String secUrl(Context c, String id, String key) {
        return rawFor(c, id) + "u/" + id + "/" + key + ".json";
    }



    /** 该 ID 落在哪一片索引里。 */
    public static int bucket(String id) {
        return (id.hashCode() & 0x7fffffff) % BUCKETS;
    }

    private static String bucketName(String id) {
        int b = bucket(id);
        return (b < 10 ? "0" : "") + b;
    }

    // ------------------------------------------------------------------ 构建

    public interface Done {
        void ok(String msg);
        void fail(String msg);
    }

    public interface Load {
        void ok(JSONObject card);
        void fail(String msg);
    }

    public interface ListDone {
        void ok(JSONArray users);

        void fail(String msg);

        /** 列表来源的一句说明（比如「云端被清空，显示的是本机存下的」），可以不管。 */
        void note(String text);

        /**
         * 本机快照到底是不是最新。kind：0 = 跟云端完全一致（最新），1 = 有更新已写入本机，
         * 2 = 没能核对上云端（本机这份可能不是最新）。
         */
        void status(String text, int kind);
    }

    /** 自己全部称号打包成 [{"t","s"}...]，给名片和目录条目用。 */
    private static JSONArray titleList(Context c) {
        JSONArray out = new JSONArray();
        try {
            JSONArray all = TitleStore.list(c, ProfileStore.id(c));
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.optJSONObject(i);
                if (o == null) continue;
                JSONObject e = new JSONObject();
                e.put("t", o.optString("t", ""));
                String st = o.optString("s", "");
                if (st.length() > 0) e.put("s", st);
                out.put(e);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return out;
    }

    /** 资料文件：只放头像、背景图这类小东西，单文件几十 KB。 */
    public static JSONObject buildProfile(Context c) {
        JSONObject o = new JSONObject();
        try {
            o.put("v", 1);
            o.put("id", ProfileStore.id(c));
            o.put("name", ProfileStore.name(c));
            o.put("bio", ProfileStore.bio(c));
            o.put("days", ProfileStore.days(c));
            /* 等级：名片上只带一个数字，经验明细与生日都不上传 */
            try {
                o.put("lv", Xp.level(c, ProfileStore.id(c)));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            o.put("downloads", ProfileStore.downloads(c));
            o.put("at", System.currentTimeMillis());

            /* 账号凭据（盐 + 双层哈希）跟着名片走：换机登录时靠它区分「ID 错误」和「密码错误」 */
            JSONObject auth = com.clearblue.furrygamehub.data.Account.authJson(c);
            if (auth != null) o.put("auth", auth);

            /* 称号：拿到的才带，自己关掉显示就不带（关掉=别人也看不到） */
            String ti = TitleStore.self(c);
            if (ti.length() > 0 && TitleStore.show(c)) {
                o.put("ti", ti);
                o.put("ts", com.clearblue.furrygamehub.ui.TitleLook.pack(TitleStore.selfStyle(c)));
                /* 别的称号一起带上：名片上只显示当前这条，点开名称/简介时才列出来 */
                o.put("tl", titleList(c));
                o.put("tsel", TitleStore.chooseIdx(c, ProfileStore.id(c)));
            }

            JSONArray tags = new JSONArray();
            for (String t : ProfileStore.tags(c)) {
                JSONObject j = new JSONObject();
                j.put("t", t);
                j.put("c", ProfileStore.tagColor(c, t));
                tags.put(j);
            }
            o.put("tags", tags);
            o.put("av", thumb(ProfileStore.avatarFile(c).getAbsolutePath(), 320, true));
            /* 背景图只留本机：名片不再跟随个人页那张图，公开仓库里也不留缩略图 */

            /* 精选照片：关掉就一张都不带（读的人看不到这一块） */
            boolean phOn = ProfileStore.photoPublic(c);
            o.put("ph_on", phOn ? 1 : 0);
            lastPhotoSkipped = 0;
            if (phOn) {
                JSONArray ph = new JSONArray();
                int budget = 200 * 1024;
                for (int slot : com.clearblue.furrygamehub.data.PhotoStore.slots(c)) {
                    /* 设成私密的那张只在自己页看，名片上一条都不带 */
                    if (com.clearblue.furrygamehub.data.PhotoStore.hidden(c, slot)) continue;
                    /* 只显示在个人页的那张也不上传 */
                    if (!com.clearblue.furrygamehub.data.PhotoStore.onCard(c, slot)) continue;
                    String b = thumbQ(com.clearblue.furrygamehub.data.PhotoStore.file(c, slot)
                            .getAbsolutePath(), 320, false, 78);
                    if (b.length() == 0) continue;
                    /* 五张一起塞进名片会太大，按剩余额度逐级降质，宁可糊一点也不让名片文件爆掉 */
                    for (int q = 66; b.length() > budget && q >= 40; q -= 8) {
                        String smaller = thumbQ(com.clearblue.furrygamehub.data.PhotoStore
                                .file(c, slot).getAbsolutePath(), 240, false, q);
                        if (smaller.length() > 0) b = smaller;
                    }
                    if (b.length() > budget) {
                        /* 额度不够：宁可少传一张也不让名片文件爆掉，但要如实告诉用户 */
                        lastPhotoSkipped++;
                        continue;
                    }
                    budget -= b.length();
                    JSONObject one = new JSONObject();
                    one.put("b", b);
                    String d = com.clearblue.furrygamehub.data.PhotoStore.desc(c, slot);
                    if (d.length() > 0) one.put("d", d);
                    ph.put(one);
                }
                if (ph.length() > 0) o.put("ph", ph);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return o;
    }

    /** 把一栏塞进名片对象：只留列表，另外记一个 off_<key> 标记，界面据此决定要不要显示这一栏。 */
    private static void putSection(JSONObject card, String key, JSONObject sec) {
        if (card == null) return;
        try {
            if (sec == null) {
                card.put(key, new JSONArray());
                card.remove("off_" + key);
                return;
            }
            JSONArray list = sec.optJSONArray("list");
            card.put(key, list == null ? new JSONArray() : list);
            if (sec.optInt("off", 0) == 1) card.put("off_" + key, true);
            else card.remove("off_" + key);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 某一栏的数据文件：{"v":1,"id":..,"n":条数,"list":[...]}。 */
    /**
     * 真正要发出去的那一栏：开关关着就给一份空的。
     * 空也必须发——上一次公开过、这次关掉的话，只有写一份空的才能把云端旧内容清掉。
     */
    public static JSONObject outSection(Context c, String key) {
        JSONObject s = buildSection(c, key);
        if (ProfileStore.pub(c, key)) return s;
        JSONObject o = new JSONObject();
        try {
            o.put("n", 0);
            o.put("off", 1);
            o.put("list", new JSONArray());
            o.put("at", System.currentTimeMillis());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return o;
    }

    /** 关掉公开的栏数量，发布完顺手告诉用户「这几栏没传」。 */
    static int offCount(Context c) {
        int n = 0;
        for (String k : SECTIONS) if (!ProfileStore.pub(c, k)) n++;
        return n;
    }

    public static JSONObject buildSection(Context c, String key) {
        JSONObject o = new JSONObject();
        JSONArray list = new JSONArray();
        try {
            o.put("v", 1);
            o.put("id", ProfileStore.id(c));
            if (!ProfileStore.pub(c, key)) {
                o.put("n", 0);
                o.put("list", list);
                return o;
            }
            if ("rec".equals(key)) {
                for (ProfileStore.Rec r : ProfileStore.recs(c)) {
                    if (list.length() >= CAP_REC) break;
                    JSONObject j = new JSONObject();
                    j.put("t", r.title);
                    j.put("d", r.desc);
                    list.put(j);
                }
            } else if ("fav".equals(key)) {
                List<FavStore.Item> items = FavStore.list(c);
                for (int i = 0; i < items.size() && list.length() < CAP_FAV; i++) {
                    FavStore.Item it = items.get(i);
                    JSONObject j = new JSONObject();
                    j.put("t", it.title);
                    j.put("k", it.type);
                    j.put("i", it.index);
                    list.put(j);
                }
            } else if ("web".equals(key)) {
                for (WebStore.Item it : WebStore.favorites(c)) {
                    if (list.length() >= CAP_WEB) break;
                    JSONObject j = new JSONObject();
                    j.put("t", it.title == null ? "" : it.title);
                    j.put("u", it.url);
                    list.put(j);
                }
            } else if ("history".equals(key)) {
                int mode = hisMode(c);
                if (mode == 0) {
                    o.put("n", 0);
                    o.put("list", list);
                    return o;
                }
                int cap = mode == 2 ? 50 : CAP_HIS;
                for (WebStore.Item it : WebStore.history(c)) {
                    if (list.length() >= cap) break;
                    JSONObject j = new JSONObject();
                    j.put("t", it.title == null ? "" : it.title);
                    if (mode >= 2) j.put("u", it.url);
                    list.put(j);
                }
            }
            o.put("n", list.length());
            o.put("list", list);
        } catch (Throwable t) { com.clearblue.furrygamehub.core.Err.silent(t, "CloudCard"); }
        return o;
    }

    private static String thumb(String path, int maxW, boolean png) {
        return thumbQ(path, maxW, png, png ? 100 : 82);
    }

    /** 可以指定 JPEG 质量的缩略图：精选图要按剩余流量逐级降质。 */
    private static String thumbQ(String path, int maxW, boolean png, int quality) {
        try {
            java.io.File f = new java.io.File(path);
            if (!f.exists() || f.length() == 0) return "";
            BitmapFactory.Options op = new BitmapFactory.Options();
            op.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, op);
            int sample = 1;
            while (op.outWidth / (sample * 2) >= maxW) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            Bitmap src = BitmapFactory.decodeFile(path, o2);
            if (src == null) return "";
            int w = Math.min(maxW, src.getWidth());
            int h = Math.max(1, Math.round(src.getHeight() * (w / (float) src.getWidth())));
            Bitmap scaled = Bitmap.createScaledBitmap(src, w, h, true);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            scaled.compress(png ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG,
                    png ? 100 : Math.max(30, Math.min(100, quality)), bos);
            if (src != scaled) src.recycle();
            scaled.recycle();
            return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable t) {
            return "";
        }
    }

    // ------------------------------------------------------------------ 发布

    /**
     * 后台发布：先推资料，再推四栏数据，最后更新索引。
     * 每写完一个文件回报一次进度，界面据此显示「正在上传 3/6」。
     */
    public static interface Progress {
        void step(String label, int done, int total);
    }

    /**
     * 发布到 Gitee 数据仓库（默认主通道）。
     * 顺序：校验仓库 → 四栏 → 名片 → 整份快照 → 索引；云端那条顺带发一条，不通不算失败。
     */
    private static void publishGitee(final Context c, final Progress prog, final Done done) {
        final String id = ProfileStore.id(c);
        final JSONObject profile = buildProfile(c);
        final JSONObject[] secs = new JSONObject[SECTIONS.length];
        for (int i = 0; i < SECTIONS.length; i++) secs[i] = outSection(c, SECTIONS[i]);
        final int total = SECTIONS.length + 5;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    int step = 0;
                    long t0 = System.currentTimeMillis();
                    if (prog != null) prog.step("校验", step, total);
                    String bad = gtCheck(c);
                    if (bad != null) {
                        com.clearblue.furrygamehub.core.AppLog.add("publish", "Gitee 校验失败 " + bad);
                        done.fail(bad);
                        return;
                    }
                    step++;
                    /* 云端（MQTT）那条给老版本用户留的：它不通不影响这次发布，
                       现在真正的数据在 Gitee 仓库里，不靠保留消息。 */
                    if (prog != null) prog.step("云端", step, total);
                    String mqErr = mqPublish(c, cloudBody(c), 12000L);
                    step++;
                    for (int i = 0; i < SECTIONS.length; i++) {
                        if (System.currentTimeMillis() - t0 > 70000L) {
                            throw new Exception("写了 " + i + "/" + SECTIONS.length
                                    + " 栏就超时了（网太慢或被 Gitee 限流），已写好的部分保留，过半分钟再点一次");
                        }
                        if (prog != null) prog.step(SECTIONS[i], step, total);
                        gtPut(c, "u/" + id + "/" + SECTIONS[i] + ".json",
                                secs[i].toString().getBytes("UTF-8"), SECTIONS[i] + " " + id);
                        step++;
                    }
                    if (prog != null) prog.step("资料", step, total);
                    gtPut(c, "u/" + id + "/card.json", profile.toString().getBytes("UTF-8"),
                            "card " + id);
                    step++;
                    JSONObject all = new JSONObject(profile.toString());
                    for (int i = 0; i < SECTIONS.length; i++) {
                        all.put(SECTIONS[i], secs[i].optJSONArray("list") == null
                                ? new JSONArray() : secs[i].optJSONArray("list"));
                    }
                    all.put("at", System.currentTimeMillis());
                    if (prog != null) prog.step("快照", step, total);
                    gtPut(c, "u/" + id + "/all.json", all.toString().getBytes("UTF-8"), "all " + id);
                    step++;
                    if (prog != null) prog.step("index", step, total);
                    gtUpdateIndex(c, id);
                    saveSnapshot(c);
                    com.clearblue.furrygamehub.data.Account.markUploaded(c);
                    setAutoState(c, (mqErr == null ? "云端 + Gitee 都已更新 · " : "Gitee 已更新 · ")
                            + When.stamp(System.currentTimeMillis())
                            + (mqErr == null ? "" : "\n云端那条这次没通：" + mqErr));
                    pushLog(c, mqErr == null ? "Gitee + 云端" : "Gitee", all.toString().length());
                    com.clearblue.furrygamehub.core.AppLog.add("publish",
                            "Gitee 发布用时 " + (System.currentTimeMillis() - t0) + "ms，云端="
                                    + (mqErr == null ? "ok" : mqErr));
                    /* 第三路：填了 GitHub token 就顺带镜像一份，慢也好失败也好，都不影响这次发布 */
                    final String ghTk = token(c);
                    if (ghTk.length() > 0) {
                        final JSONObject mirror = all;
                        new Thread(new Runnable() {
                            @Override public void run() {
                                try {
                                    putFile(c, ghTk, "u/" + id + "/all.json",
                                            mirror.toString().getBytes("UTF-8"), "all " + id);
                                    putFile(c, ghTk, "u/" + id + "/card.json",
                                            profile.toString().getBytes("UTF-8"), "card " + id);
                                    com.clearblue.furrygamehub.core.AppLog.add("publish", "GitHub 镜像完成 " + id);
                                } catch (Throwable t) {
                                    com.clearblue.furrygamehub.core.AppLog.add("publish",
                                            "GitHub 镜像没成（不影响）：" + t.getMessage());
                                }
                            }
                        }, "gh-mirror").start();
                    }
                    int off = offCount(c);
                    String tail = off == 0 ? "" : "；有 " + off + " 栏没开公开，发的是空的";
                    done.ok(mqErr == null
                            ? "已发布：Gitee 仓库和云端都更新了，别人打开就能看到" + tail
                            : "已发布到 Gitee 仓库，别人打开就能看到；云端那条这次没通（" + mqErr
                                    + "），不影响查看" + tail);
                } catch (Throwable t) {
                    com.clearblue.furrygamehub.core.AppLog.add("publish",
                            "Gitee 发布失败 " + t.getClass().getSimpleName() + " " + t.getMessage());
                    done.fail("发布失败：" + (t.getMessage() == null
                            ? t.getClass().getSimpleName() : t.getMessage())
                            + "（检查 Gitee 令牌是否勾了 projects、仓库是否公开）");
                }
            }
        });
    }

    public static void publish(final Context c, final Progress prog, final Done done) {
        if (!com.clearblue.furrygamehub.data.Account.registered(c)) {
            if (done != null) done.fail("还没注册账号，内容只保存在本机；在「我的」里设个密码才算注册");
            return;
        }
        if (com.clearblue.furrygamehub.data.Kill.flagged(c, ProfileStore.id(c))) {
            if (done != null) done.fail(com.clearblue.furrygamehub.data.Kill.killedText(c));
            return;
        }
        com.clearblue.furrygamehub.data.Account.syncName(c);
        /* 默认走 Gitee：你那网络里 GitHub 与公共 broker 都可能连不上，
           而 Gitee 是国内的、直连的，先把数据实打实落到仓库里，云端那条只是附带。 */
        if (!BACKEND_GITHUB.equals(backend(c))) {
            publishGitee(c, prog, done);
            return;
        }
        /* 中转刚被判定不可用（503 那种），而用户手上有 token：直接走直传，
           别让他因为一个挂掉的内置中转传不上去。 */
        if (relay(c).length() > 0 && !(relayRecentlyBad(c) && token(c).length() > 0)) {
            publishRelay(c, prog, done);
            return;
        }
        final String token = token(c);
        if (token.length() == 0) {
            done.fail("还没填 GitHub token");
            return;
        }
        final String id = ProfileStore.id(c);
        final JSONObject profile = buildProfile(c);
        final JSONObject[] secs = new JSONObject[SECTIONS.length];
        for (int i = 0; i < SECTIONS.length; i++) secs[i] = outSection(c, SECTIONS[i]);
        final int total = SECTIONS.length + 3;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    int step = 0;
                    long t0 = System.currentTimeMillis();
                    /* 先验一次 token 与仓库：无效就别再拿六个文件各撞一次 30 秒超时，
                       那是「一直转圈然后发布失败」的另一半原因。 */
                    if (prog != null) prog.step("校验", 0, total);
                    String bad = checkToken(c, token);
                    if (bad != null) {
                        com.clearblue.furrygamehub.core.AppLog.add("publish", "token 校验失败 " + bad);
                        done.fail(bad);
                        return;
                    }
                    String mqErr = mqPublish(c, cloudBody(c), 15000L);
                    /* 先把四栏写上去再写名片：中途断掉时读者最多看到「旧名片 + 新四栏」，
                       不会出现名片已经换了、下面四栏还是空的错位。 */
                    for (int i = 0; i < SECTIONS.length; i++) {
                        if (System.currentTimeMillis() - t0 > 45000L) {
                            throw new java.io.IOException("GitHub 45 秒还没写完，先停下（网速或仓库权限问题）");
                        }
                        if (prog != null) prog.step(SECTIONS[i], step, total);
                        putFile(c, token, "u/" + id + "/" + SECTIONS[i] + ".json",
                                secs[i].toString().getBytes("UTF-8"), SECTIONS[i] + " " + id);
                        step++;
                    }
                    if (prog != null) prog.step("资料", step, total);
                    putFile(c, token, "u/" + id + "/card.json", profile.toString().getBytes("UTF-8"),
                            "card " + id);
                    step++;
                    /* 整份快照最后写：读的人拿到它时，四栏和名片一定是同一轮的，
                       不会出现「新简介配旧收藏」这种半新版。 */
                    JSONObject all = new JSONObject(profile.toString());
                    for (int i = 0; i < SECTIONS.length; i++) {
                        all.put(SECTIONS[i], secs[i].optJSONArray("list") == null
                                ? new JSONArray() : secs[i].optJSONArray("list"));
                    }
                    all.put("at", System.currentTimeMillis());
                    if (prog != null) prog.step("快照", step, total);
                    putFile(c, token, "u/" + id + "/all.json", all.toString().getBytes("UTF-8"),
                            "all " + id);
                    step++;
                    if (prog != null) prog.step("index", step, total);
                    updateIndex(c, token, id);
                    saveSnapshot(c);
                    com.clearblue.furrygamehub.data.Account.markUploaded(c);
                    int off = offCount(c);
                    pushLog(c, mqErr == null ? "云端 + GitHub" : "GitHub", all.toString().length());
                    String tail = off == 0 ? "" : "；有 " + off + " 栏没开公开，发的是空的";
                    done.ok((mqErr == null ? "已发布：云端和 GitHub 都更新了"
                            : "已发布到 GitHub；云端这次没通（" + mqErr + "）。") + tail);
                } catch (Throwable t) {
                    /* 失败原因落一份到本机日志：用户来问「发布失败」时能直接看到是哪一步断的 */
                    com.clearblue.furrygamehub.core.AppLog.add("publish",
                            "直写失败 " + t.getClass().getSimpleName() + " " + t.getMessage());
                    done.fail("发布失败：" + (t.getMessage() == null
                            ? t.getClass().getSimpleName() : t.getMessage())
                            + "（可以清空 token 改用中转，或重新生成带 repo 写权限的 token）");
                }
            }
        });
    }

    /**
     * 走中转发布：一次 POST 把六份文件交给中转函数，由它替你提交。
     * 中转可能被网络挡住，所以按「上次成功的 → 手填的 → 内置的」依次试；
     * 全都不通就把这份内容先存在手机上，回到本页会自动补发。
     */
    private static void publishRelay(final Context c, final Progress prog, final Done done) {
        final String key = appKey(c);
        final JSONObject body = cloudBody(c);
        final String payload = body.toString();
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                long t0 = System.currentTimeMillis();
                // 云端先发：一条保留消息，一两秒就能让所有人读到新简介
                if (prog != null) prog.step("云端", 0, 2);
                String mqErr = mqPublish(c, body, 20000L);
                if (prog != null) prog.step("GitHub", 1, 2);
                String err = postRelays(c, payload, key, prog, 18000L);
                com.clearblue.furrygamehub.core.AppLog.add("publish",
                        "一轮发布用时 " + (System.currentTimeMillis() - t0) + "ms，云端="
                                + (mqErr == null ? "ok" : mqErr) + "，GitHub=" + (err == null ? "ok" : err));
                if (err == null) {
                    clearPending(c);
                    saveSnapshot(c);
                    pushLog(c, mqErr == null ? "中转 + 云端" : "中转", payload.length());
                    com.clearblue.furrygamehub.data.Account.markUploaded(c);
                    done.ok(mqErr == null ? "已发布：云端和 GitHub 都更新了"
                            : "已发布到 GitHub；云端这次没通（" + mqErr + "），不影响别人按 ID 查看。");
                } else {
                    com.clearblue.furrygamehub.core.AppLog.add("publish",
                            "中转全失败：" + err);
                    if (mqErr == null) {
                        /* 云端那条通道已经发出去了，别人按 ID 就能看到——
                           「上传时间」得按这个算，否则界面会一直说「还没上传过」，
                           用户会以为整份内容都没出去。 */
                        com.clearblue.furrygamehub.data.Account.markUploaded(c);
                        setAutoState(c, "云端已更新 · " + When.stamp(System.currentTimeMillis())
                                + "\nGitHub 那一路没通：" + err);
                        /* 云端已经发出去了，就不再往队列里塞：否则每次进页面都要为
                           「GitHub 镜像」白等一轮，用户看到永远清不掉的「N 份没发出去」。 */
                        clearPending(c);
                        done.ok("云端已更新，别人现在就能按 ID 看到；GitHub 那一路没通（" + err
                                + "），不影响别人查看。");
                    } else {
                        savePending(c, payload);
                        armRetry(c);
                        done.ok("已暂存：云端和 GitHub 都没连通（" + err + "）。内容存在手机上，"
                                + waitText(sp(c).getLong(KEY_RETRY_AT, 0L)) + "后自动再试。");
                    }
                }
            }
        });
    }

    private static final String KEY_RELAY_BAD = "relay_bad";
    private static final long RELAY_BAD_TTL = 10 * 60 * 1000L;

    /** 记下「这个中转现在不可用」：10 分钟内优先走别的通道，别再让它挡住发布。 */
    private static void noteRelayBad(Context c, String url, int code, String msg) {
        sp(c).edit().putString(KEY_RELAY_BAD, System.currentTimeMillis() + "|" + url
                + "|HTTP " + code + (msg == null || msg.length() == 0 ? "" : "：" + msg)).apply();
    }

    /** 最近一次中转不可用的说明（空串表示中转没出过问题）。 */
    public static String relayBadText(Context c) {
        String v = sp(c).getString(KEY_RELAY_BAD, "");
        if (v == null || v.length() == 0) return "";
        String[] parts = v.split("\\|", 3);
        if (parts.length < 3) return "";
        long at = 0;
        try { at = Long.parseLong(parts[0]); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        if (at <= 0 || System.currentTimeMillis() - at > RELAY_BAD_TTL) return "";
        return parts[2];
    }

    /** 中转刚坏（10 分钟内）返回 true。 */
    private static boolean relayRecentlyBad(Context c) {
        return relayBadText(c).length() > 0;
    }

    /** 依次尝试所有中转，成功返回 null，全失败返回最后一条错误。 */
    private static String postRelays(Context c, String payload, String key, Progress prog) {
        return postRelays(c, payload, key, prog, 18000L);
    }

    /**
     * 依次尝试所有中转，成功返回 null，全失败返回最后一条错误。
     * budgetMs：整轮预算，用完就收手——以前每个地址试两轮 × 30 秒读超时，
     * 三个地址能转三分钟，界面就一直卡在「正在发布」。
     */
    private static String postRelays(Context c, String payload, String key, Progress prog, long budgetMs) {
        String last = "";
        long deadline = System.currentTimeMillis() + Math.max(6000L, budgetMs);
        for (String url : relays(c)) {
            if (System.currentTimeMillis() >= deadline) {
                if (last.length() == 0) last = "超时（中转没在预算内答复）";
                break;
            }
            for (int attempt = 0; attempt < 2; attempt++) {
                if (prog != null) prog.step("relay", 1, 2);
                String[] r = postOnce(url, key, payload, 12000);
                int code = Integer.parseInt(r[0]);
                String text = r[1];
                if (code == 200) {
                    sp(c).edit().putString(KEY_RELAY_GOOD, url).apply();
                    if (prog != null) prog.step("relay", 2, 2);
                    return null;
                }
                if (code == 404) {
                    last = "地址不存在（404）";
                    break;   // 地址本身错了，重试没意义，换下一个中转
                }
                String msg = text;
                try {
                    msg = new JSONObject(text).optString("error", text);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                if (code >= 500) {
                    /* 5xx 是中转自己挂了（Cloudflare 那边 upstream 超时、Worker 被停用等），
                       跟手机网络无关，重试同一个地址也是白等，直接换下一个并记下这个状态。 */
                    noteRelayBad(c, url, code, msg);
                    last = "中转暂不可用（HTTP " + code + (msg.length() == 0 ? "" : "：" + msg) + "）";
                    break;
                }
                last = code == 0 ? "网络不通" : ("HTTP " + code + (msg.length() == 0 ? "" : "：" + msg));
                if (code > 0 && code < 500) break;   // 4xx 是内容或口令问题，换中转也没用
                if (System.currentTimeMillis() >= deadline) break;
                try {
                    Thread.sleep(1200);
                } catch (InterruptedException ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
        }
        return last.length() == 0 ? "网络不通" : last;
    }

    /**
     * 直写前的轻量校验：token 能不能用、仓库能不能写。
     * 返回 null 表示没问题，否则返回一句给人看的话。只发一个 5 秒的 GET。
     */
    private static String checkToken(Context c, String token) {
        HttpURLConnection conn = null;
        try {
            String url = "https://api.github.com/repos/" + owner(c) + "/" + repo(c);
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestProperty("Authorization", "token " + token);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            int code = conn.getResponseCode();
            if (code == 200) return null;   /* 仓库读得到：token 有效、仓库存在 */
            if (code == 401) return "GitHub token 无效或已过期（HTTP 401），重新生成一个再填";
            if (code == 403) return "GitHub token 没这个仓库的写权限（HTTP 403），勾上 repo 权限";
            if (code == 404) return "GitHub 上找不到仓库 " + owner(c) + "/" + repo(c) + "（HTTP 404）";
            return "GitHub 校验没通过（HTTP " + code + "）";
        } catch (Throwable t) {
            /* 网络本身不通：交给后面的写入去报具体错，这里不拦 */
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** 一次 POST，返回 {状态码, 响应体}；连不上时状态码为 0。 */
    private static String[] postOnce(String url, String key, String payload) {
        return postOnce(url, key, payload, 30000);
    }

    private static String[] postOnce(String url, String key, String payload, int readMs) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("X-FGH-Key", key);
            conn.setDoOutput(true);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(Math.max(5000, readMs));
            OutputStream os = conn.getOutputStream();
            os.write(payload.getBytes("UTF-8"));
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            String text = "";
            try {
                InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (in != null) text = read(in);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            return new String[]{String.valueOf(code), text};
        } catch (Throwable t) {
            return new String[]{"0", t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()};
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    // ------------------------------------------------ 离线暂存 / 自动补发

    private static java.io.File pendingFile(Context c) {
        return new java.io.File(c.getFilesDir(), "cloud_pending.json");
    }

    public static boolean hasPending(Context c) {
        try {
            if (Drafts.size(c) > 0) return true;
            java.io.File f = pendingFile(c);
            return f.exists() && f.length() > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 队列里还排着几份没发出去（老的单份文件也算一份）。 */
    public static int pendingCount(Context c) {
        int n = 0;
        try {
            n = Drafts.size(c);
            if (n == 0) {
                java.io.File f = pendingFile(c);
                if (f.exists() && f.length() > 0) n = 1;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return n;
    }

    public static void clearPending(Context c) {
        try {
            Drafts.clear(c);
            java.io.File f = pendingFile(c);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 发不出去就进队列：同账号只留最新那份，最多五份。 */
    private static void savePending(Context c, String payload) {
        try {
            Drafts.enqueue(c, com.clearblue.furrygamehub.data.ProfileStore.id(c), payload);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    private static String readPending(Context c) {
        try {
            java.io.File f = pendingFile(c);
            if (!f.exists() || f.length() == 0) return null;
            String text = SafeFile.readText(c, f);
            if (text == null || text.length() == 0) return null;
            return text;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 回到云名片页 / 每次启动时调用：把队列里没发出去的按时间从旧到新补一遍。
     * 中途一旦失败就停（后面那份更旧，先发出去反而会覆盖成旧内容），剩下的留到下次。
     */
    public static void retryPending(final Context c, final Done done) {
        retryPending(c, done, false);
    }

    /**
     * @param force true = 用户自己点的，无视节流立刻试；false = 进页面顺带补发，
     *              上次失败后要等到下次排期，不然每进一次页面都要白等几个 20 秒超时。
     */
    public static void retryPending(final Context c, final Done done, boolean force) {
        if (!hasPending(c)) return;
        long at = sp(c).getLong(KEY_RETRY_AT, 0L);
        if (!force && at > System.currentTimeMillis()) {
            if (done != null) done.fail("上次没发出去 · " + waitText(at)
                    + "后自动再试（点下面那行可以立刻重试）");
            return;
        }
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                int ok = 0;
                String lastErr = null;
                /* 老版本留下的单份文件先发掉 */
                String legacy = readPending(c);
                if (legacy != null) {
                    String err = postRelays(c, legacy, appKey(c), null);
                    if (err == null) {
                        try {
                            java.io.File f = pendingFile(c);
                            if (f.exists()) f.delete();
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                        saveSnapshot(c);
                        pushLog(c, "补发", legacy.length());
                        ok++;
                    } else {
                        lastErr = err;
                    }
                }
                while (lastErr == null) {
                    Drafts.Item it = Drafts.peek(c);
                    if (it == null) break;
                    String err = postRelays(c, it.payload, appKey(c), null);
                    if (err == null) {
                        Drafts.remove(c, it.id, it.at);
                        saveSnapshot(c);
                        pushLog(c, "补发", it.payload.length());
                        ok++;
                    } else {
                        lastErr = err;
                    }
                }
                if (lastErr == null) {
                    sp(c).edit().putInt(KEY_RETRY_N, 0).putLong(KEY_RETRY_AT, 0L).apply();
                    if (ok > 0) {
                        clearPending(c);
                        setAutoState(c, com.clearblue.furrygamehub.L10n.tr(c, "已自动补发 · ", "已自動補發 · ", "Resent · ")
                                + When.stamp(System.currentTimeMillis()) + "\n" + counts(c));
                        if (done != null) done.ok("存着的内容都补发出去了。");
                    }
                } else {
                    setAutoState(c, "自动上传未完成：" + lastErr + "，内容已暂存");
                    armRetry(c);
                    long at = sp(c).getLong(KEY_RETRY_AT, 0L);
                    if (done != null) done.fail("还没发出去：" + lastErr + "。内容留在手机上，"
                            + waitText(at) + "后再试。");
                }
            }
        });
    }

    /** 写索引分片：同一个 ID 只保留一条（先删后加），保证 ID 不重复。 */
    private static void updateIndex(Context c, String token, String id) throws Exception {
        String path = "i/" + bucketName(id) + ".json";
        String url = api(c) + path;
        JSONObject cur = null;
        String sha = null;
        HttpURLConnection get = (HttpURLConnection) new URL(url).openConnection();
        get.setRequestProperty("Authorization", "token " + token);
        get.setRequestProperty("Accept", "application/vnd.github+json");
        get.setConnectTimeout(10000);
        get.setReadTimeout(12000);
        int getCode = get.getResponseCode();
        if (getCode == 200) {
            JSONObject wrap = new JSONObject(read(get.getInputStream()));
            sha = wrap.optString("sha", null);
            String b64 = wrap.optString("content", "");
            if (b64.length() > 0) {
                try {
                    byte[] raw = Base64.decode(b64.replace("\n", ""), Base64.DEFAULT);
                    cur = new JSONObject(new String(raw, "UTF-8"));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
        } else if (getCode != 404) {
            /* 401 是 token 失效、403 是被限流、5xx 是 GitHub 自己抽风：
               一律说清是哪一种，不要把「没读到 sha」当成「文件不存在」硬写一遍再报 422 */
            get.disconnect();
            throw new Exception(explain(getCode, "") + "（读索引 HTTP " + getCode + "）");
        }
        get.disconnect();
        if (cur == null) cur = new JSONObject();
        JSONArray list = cur.optJSONArray("e");
        JSONArray out = new JSONArray();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject e = list.optJSONObject(i);
                if (e == null) continue;
                if (id.equals(e.optString("id", ""))) continue;
                out.put(e);
            }
        }
        JSONObject entry = new JSONObject();
        entry.put("id", id);
        entry.put("n", ProfileStore.name(c));
        entry.put("a", thumb(ProfileStore.avatarFile(c).getAbsolutePath(), 64, true));
        entry.put("rg", com.clearblue.furrygamehub.data.Account.registered(c) ? 1 : 0);
        entry.put("at", System.currentTimeMillis());
        entry.put("phn", com.clearblue.furrygamehub.data.ProfileStore.photoPublic(c)
                ? com.clearblue.furrygamehub.data.PhotoStore.count(c) : 0);
        String ti0 = TitleStore.self(c);
        if (ti0.length() > 0) {
            entry.put("ti", ti0);
            entry.put("ts", com.clearblue.furrygamehub.ui.TitleLook.pack(TitleStore.selfStyle(c)));
            entry.put("tl", titleList(c));
            entry.put("tsel", TitleStore.chooseIdx(c, ProfileStore.id(c)));
        }
        out.put(entry);
        JSONObject next = new JSONObject();
        next.put("v", 1);
        next.put("e", out);
        putFile(c, token, path, next.toString().getBytes("UTF-8"), "index " + id, sha);
    }

    private static void putFile(Context c, String token, String path, byte[] bytes, String msg)
            throws Exception {
        String url = api(c) + path;
        String sha = null;
        HttpURLConnection get = (HttpURLConnection) new URL(url).openConnection();
        get.setRequestProperty("Authorization", "token " + token);
        get.setRequestProperty("Accept", "application/vnd.github+json");
        get.setConnectTimeout(15000);
        get.setReadTimeout(15000);
        if (get.getResponseCode() == 200) {
            JSONObject cur = new JSONObject(read(get.getInputStream()));
            sha = cur.optString("sha", null);
        }
        get.disconnect();
        putFile(c, token, path, bytes, msg, sha);
    }

    private static void putFile(Context c, String token, String path, byte[] bytes, String msg,
                                String sha) throws Exception {
        for (int attempt = 0; attempt < 3; attempt++) {
            JSONObject body = new JSONObject();
            body.put("message", msg);
            body.put("content", Base64.encodeToString(bytes, Base64.NO_WRAP));
            if (sha != null && sha.length() > 0) body.put("sha", sha);
            HttpURLConnection put = (HttpURLConnection) new URL(api(c) + path).openConnection();
            put.setRequestMethod("PUT");
            put.setRequestProperty("Authorization", "token " + token);
            put.setRequestProperty("Accept", "application/vnd.github+json");
            put.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            put.setDoOutput(true);
            put.setConnectTimeout(10000);
            put.setReadTimeout(15000);
            OutputStream os = put.getOutputStream();
            os.write(body.toString().getBytes("UTF-8"));
            os.flush();
            os.close();
            int code = put.getResponseCode();
            String detail = "";
            try {
                java.io.InputStream err = code >= 400 ? put.getErrorStream() : null;
                if (err != null) detail = apiMessage(read(err));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            put.disconnect();
            if (code == 200 || code == 201) return;
            /* 409/422：别的设备或中转刚好也在写同一个文件，手里这个 sha 过期了。
               重新取一次 sha 再写，不该直接判「上传失败」。 */
            if ((code == 409 || code == 422) && attempt < 2) {
                com.clearblue.furrygamehub.core.AppLog.add("publish",
                        "PUT " + path + " 冲突 HTTP " + code + "，重取 sha 再写（第 " + (attempt + 1) + " 次）");
                sha = shaOf(c, token, path);
                continue;
            }
            com.clearblue.furrygamehub.core.AppLog.add("publish",
                    "PUT " + path + " 失败 HTTP " + code + " " + detail);
            throw new Exception(explain(code, detail) + "（HTTP " + code + " @ " + path + "）");
        }
        /* 到这里说明三次都在冲突：给出能看懂的原因，不要只说「上传失败」 */
        throw new Exception("文件一直在被别人同时改写（sha 冲突），稍后再点一次上传");
    }

    /** 只问一个文件当前的 sha：不存在返回 null；token/限流/服务器出错直接抛，别当成「没有这个文件」。 */
    private static String shaOf(Context c, String token, String path) throws Exception {
        HttpURLConnection get = (HttpURLConnection) new URL(api(c) + path).openConnection();
        get.setRequestProperty("Authorization", "token " + token);
        get.setRequestProperty("Accept", "application/vnd.github+json");
        get.setConnectTimeout(15000);
        get.setReadTimeout(15000);
        int code = get.getResponseCode();
        String sha = null;
        if (code == 200) {
            JSONObject cur = new JSONObject(read(get.getInputStream()));
            sha = cur.optString("sha", null);
        }
        get.disconnect();
        if (code != 200 && code != 404) {
            throw new Exception(explain(code, "") + "（HTTP " + code + " @ " + path + "）");
        }
        return sha;
    }

    // ------------------------------------------------ 自动上传

    private static final String KEY_AUTO = "auto_state";
    private static final String KEY_HIS_MODE = "his_mode";
    private static final String KEY_RETRY_AT = "retry_at";
    private static final String KEY_RETRY_N = "retry_n";
    private static android.os.Handler autoHandler;
    private static Runnable autoTask;
    private static boolean autoRunning;

    /** 上次自动上传的结果，界面用来显示一行状态。按账号分开存：换号之后别显示上一个账号的结果。 */
    public static String autoState(Context c) {
        String id = com.clearblue.furrygamehub.data.ProfileStore.id(c);
        String v = id.length() == 0 ? sp(c).getString(KEY_AUTO, "")
                : sp(c).getString(KEY_AUTO + "|" + id, "");
        return v == null ? "" : v;
    }

    /** 老版本那份不分账号的自动上传状态，只给「旧资料的主人」兼容用。 */
    public static String legacyAutoState(Context c) {
        String v = sp(c).getString(KEY_AUTO, "");
        return v == null ? "" : v;
    }

    private static void setAutoState(Context c, String v) {        String id = com.clearblue.furrygamehub.data.ProfileStore.id(c);
        android.content.SharedPreferences.Editor e = sp(c).edit();
        e.putString(id.length() == 0 ? KEY_AUTO : KEY_AUTO + "|" + id, v == null ? "" : v);
        /* 成功那一次记下时间：名片页拿它显示「上次上传」，比一串状态字好读 */
        if (v != null && (v.startsWith("已自动上传") || v.startsWith("已自动补发"))) {
            e.putLong(id.length() == 0 ? "pushed_at" : "pushed_at|" + id,
                    System.currentTimeMillis());
        }
        e.apply();
    }

    /** 「约 3 分钟」这种倒计时说法，给节流提示用。 */
    private static String waitText(long at) {
        long ms = at - System.currentTimeMillis();
        if (ms <= 0) return "马上";
        long min = (ms + 59999L) / 60000L;
        return min <= 1 ? "约 1 分钟" : ("约 " + min + " 分钟");
    }

    /** 补发失败后排下一次自动重试（1、2、5、15、30 分钟逐次拉长）。 */
    private static void armRetry(Context c) {
        int n = sp(c).getInt(KEY_RETRY_N, 0);
        long gap = RETRY_GAP[Math.min(n, RETRY_GAP.length - 1)];
        sp(c).edit().putInt(KEY_RETRY_N, n + 1)
                .putLong(KEY_RETRY_AT, System.currentTimeMillis() + gap).apply();
    }

    /** 「还有 N 份没发出去」这类提示；队列空着返回空串。 */
    public static String pendingText(Context c) {
        int n = pendingCount(c);
        if (n <= 0) return "";
        java.util.List<String> ids = Drafts.pendingIds(c);
        String who = ids.isEmpty() ? "" : ids.get(0);
        /* 点这一行就是「立刻再试一遍」，所以别再说「联网后自动补发」——
           中转自己挂掉的时候，联网也不会自己好。 */
        String bad = relayBadText(c);
        return n + " 份内容还没发出去" + (who.length() > 0 ? "（含 " + who + "）" : "")
                + " · 点这里立刻重试" + (bad.length() == 0 ? "" : "（中转 " + bad + "）");
    }

    /** 最近一次上传成功的时间戳（0 表示还没传过）。 */
    public static long lastPushed(Context c) {
        String id = com.clearblue.furrygamehub.data.ProfileStore.id(c);
        return sp(c).getLong(id.length() == 0 ? "pushed_at" : "pushed_at|" + id, 0L);
    }

    /**
     * 用户改完名字、简介、标签、头像、推荐之后调这里：
     * 等三秒（怕他还在改）就自动传一次，替换掉旧的那份。
     * 成功只轻轻提示一下；失败就把原因写进状态并提示「自动上传失败」，内容照旧留在手机上等下次补发。
     */
    private static final long[] RETRY_GAP = {60000L, 120000L, 300000L, 900000L, 1800000L};

    /** 失败后排一次：1、2、5、15、30 分钟各试一次，成功后计数归零。 */
    private static void scheduleRetry(final Context c) {
        if (autoHandler == null) autoHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        int n = sp(c).getInt(KEY_RETRY_N, 0);
        long gap = RETRY_GAP[Math.min(n, RETRY_GAP.length - 1)];
        sp(c).edit().putInt(KEY_RETRY_N, n + 1)
                .putLong(KEY_RETRY_AT, System.currentTimeMillis() + gap).apply();
        autoHandler.postDelayed(new Runnable() {
            @Override public void run() {
                autoSync(c);
            }
        }, gap);
    }

    /** 下一次自动重试的时间；没有排程返回 0。 */
    public static long retryAt(Context c) {
        return sp(c).getLong(KEY_RETRY_AT, 0L);
    }

    private static void resetRetry(Context c) {
        sp(c).edit().putInt(KEY_RETRY_N, 0).putLong(KEY_RETRY_AT, 0L).apply();
    }

    /** 把失败原因翻成人能照着做的一句话。 */
    public static String advice(String err) {
        String e = err == null ? "" : err;
        String low = e.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("token") || low.contains("401") || e.contains("没填")) {
            return "多半是 token 失效或权限不够：重新生成一个带 repo 写权限的 token 再填进来。";
        }
        if (low.contains("403") || low.contains("429")) {
            return "被 GitHub 限流了，等几分钟再试；拦得多的话可以在「更多设置」里换成自己的仓库。";
        }
        if (low.contains("timeout") || low.contains("timed out") || e.contains("超时")) {
            return "网络没通（GitHub 和镜像都没响应）。开加速或换 Wi-Fi 后再试，内容不会丢。";
        }
        if (low.contains("404")) {
            return "仓库或路径不存在：确认仓库名对、是 public、main 分支存在。";
        }
        if (low.contains("413") || e.contains("太大")) {
            return "内容太大被拒了：关掉「浏览记录」那栏再传，或把浏览记录改成「最近 50 条」。";
        }
        if (e.contains("云端")) {
            return "云端服务器没连上，不影响 GitHub；可以在「更多设置」里点「测一遍云端服务器」。";
        }
        return "重试一次看看；如果一直这样，回到「更多设置」检查仓库和中转地址。";
    }

    /** 分享用的一段话：ID + 别人能打开的地址。 */
    public static String shareText(Context c) {
        String id = ProfileStore.id(c);
        String name = ProfileStore.name(c);
        return "FGH 名片：" + (name == null || name.length() == 0 ? id : name + "（" + id + "）")
                + "\n在 FurryGameHub「用户」页输入 ID 就能打开：\n" + id
                + "\n直接看：" + cardUrl(c, id);
    }

    private static final String KEY_AUTOOFF = "auto_off";

    /** 自动上传是不是被用户关掉了：关掉之后只在手动点上传时发。 */
    public static boolean autoOff(Context c) {
        return sp(c).getBoolean(KEY_AUTOOFF, false);
    }

    public static void setAutoOff(Context c, boolean off) {
        sp(c).edit().putBoolean(KEY_AUTOOFF, off).apply();
    }

    /**
     * 自动上传总闸：新装第一次打开时先别传，等用户勾完条款、进到主页面之后
     * 由主界面过 5 秒再放行一次（见 MainActivity.scheduleFirstSync）。
     */
    public static boolean syncReady(Context c) {
        return sp(c).getBoolean("sync_ready", false);
    }

    public static void setSyncReady(Context c) {
        sp(c).edit().putBoolean("sync_ready", true).apply();
    }

    /** 上一次打包名片时因为额度不够没带上的精选图张数，界面上要如实说。 */
    public static int lastPhotoSkipped;

    /** 改完内容等五秒再传：五秒内又改了，重新数；正在编辑时不动，编辑结束再数五秒。 */
    private static final long AUTO_GAP_MS = 5000L;
    private static Runnable autoResume;
    /** 计时用的 Context：弹层暂停那一步也要拿它判断。 */
    private static Context autoCtx;

    public static void autoSync(Context ctx) {
        final Context c = ctx.getApplicationContext();
        autoCtx = c;
        if (!syncReady(c)) return;
        /* 设置里关掉「自动上传」之后一个字节都不自动发；手动点上传不受影响 */
        if (autoOff(c)) return;
        if (token(c).length() == 0 && relay(c).length() == 0) return;
        /* 没注册就一个字节都不上云：本地怎么改都行，注册后才会开始传 */
        if (!com.clearblue.furrygamehub.data.Account.registered(c)) {
            if (sp(c).getBoolean("his_dirty", false)) sp(c).edit().putBoolean("his_dirty", true).apply();
            return;
        }
        if (com.clearblue.furrygamehub.data.Kill.flagged(c, ProfileStore.id(c))) return;
        if (autoHandler == null) autoHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        if (autoResume == null) {
            autoResume = new Runnable() {
                @Override public void run() {
                    if (autoCtx != null && com.clearblue.furrygamehub.ui.Sheet.hasVisible(autoCtx)) {
                        autoHandler.postDelayed(this, 800);
                        return;
                    }
                    /* 编辑结束：从这里重新开始数五秒 */
                    if (autoTask != null) {
                        autoHandler.removeCallbacks(autoTask);
                        autoHandler.postDelayed(autoTask, AUTO_GAP_MS);
                    }
                }
            };
        }
        if (autoTask != null) autoHandler.removeCallbacks(autoTask);
        autoHandler.removeCallbacks(autoResume);
        autoTask = new Runnable() {
            @Override public void run() {
                /* 还在编辑（有弹层/输入框开着）：计时暂停，关掉之后再从头数五秒 */
                if (com.clearblue.furrygamehub.ui.Sheet.hasVisible(c)) {
                    autoHandler.removeCallbacks(autoResume);
                    autoHandler.postDelayed(autoResume, 800);
                    return;
                }
                if (autoRunning) {          // 上一次还没传完，等它结束再来
                    autoHandler.postDelayed(this, 2500);
                    return;
                }
                autoRunning = true;
                publish(c, null, new Done() {
                    @Override public void ok(final String msg) {
                        autoRunning = false;
                        if (hasPending(c)) {
                            /* 原因由 publish 那一步写好了（哪条通道、什么报错），
                               这里不要再硬写一句「GitHub 没连上」，容易跟真实原因对不上。 */
                            String st = autoState(c);
                            if (st.length() == 0) {
                                setAutoState(c, "自动上传未完成：内容已暂存，稍后自动重试");
                            }
                            toast(c, "自动上传没完成，内容已暂存");
                        } else {
                            resetRetry(c);
                            setAutoState(c, com.clearblue.furrygamehub.L10n.tr(c, "已自动上传 · ", "已自動上傳 · ", "Uploaded · ")
                                    + When.stamp(System.currentTimeMillis()) + "\n" + counts(c));
                            toast(c, "已自动上传：" + counts(c));
                        }
                    }
                    @Override public void fail(final String msg) {
                        autoRunning = false;
                        scheduleRetry(c);
                        setAutoState(c, "自动上传失败：" + msg + "\n" + advice(msg) + "\n" + counts(c));
                        toast(c, "自动上传失败：" + msg);
                    }
                });
            }
        };
        autoHandler.postDelayed(autoTask, AUTO_GAP_MS);
    }

    /** 每次发布成功记一条，最多留 30 条（时间、通道、字节、结果），给「同步历史」看。 */
    public static void pushLog(Context c, String channel, int bytes) {
        try {
            JSONArray arr;
            try {
                arr = new JSONArray(sp(c).getString("push_log", "[]"));
            } catch (Throwable t) {
                arr = new JSONArray();
            }
            JSONObject one = new JSONObject();
            one.put("at", System.currentTimeMillis());
            one.put("ch", channel == null ? "" : channel);
            one.put("b", bytes);
            arr.put(one);
            while (arr.length() > 30) arr.remove(0);
            sp(c).edit().putString("push_log", arr.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 读同步历史，最新在前。 */
    public static JSONArray pushHistory(Context c) {
        JSONArray out = new JSONArray();
        try {
            JSONArray arr = new JSONArray(sp(c).getString("push_log", "[]"));
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.put(o);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return out;
    }

    /** 这一份内容里四栏各有多少条，状态行用它让人一眼看出到底发出去的是不是带内容的。 */
    public static String counts(Context c) {
        StringBuilder b = new StringBuilder();
        String[] names = {"推荐", "收藏", "网页", "历史"};
        String[] keys = {"rec", "fav", "web", "history"};
        for (int i = 0; i < keys.length; i++) {
            int n = 0;
            try {
                n = buildSection(c, keys[i]).optInt("n", 0);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            if (i > 0) b.append(" · ");
            b.append(names[i]).append(" ").append(n);
        }
        try {
            b.append(" · 精选 ").append(com.clearblue.furrygamehub.data.PhotoStore.count(c));
            if (lastPhotoSkipped > 0) b.append("（").append(lastPhotoSkipped).append(" 张额度不够没传）");
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return b.toString();
    }

    /** 浏览记录每次翻页都会变，没必要每次都传：五分钟内的变化合并成一次。 */
    public static void autoSyncHistory(Context c) {
        sp(c).edit().putBoolean("his_dirty", true).apply();
        long last = sp(c).getLong("his_at", 0L);
        long now = System.currentTimeMillis();
        if (now - last < 300000L) return;
        sp(c).edit().putLong("his_at", now).putBoolean("his_dirty", false).apply();
        autoSync(c);
    }

    /** 退到后台/退出前把还没到点的浏览记录补发一次，免得最后几分钟的记录丢了。 */
    public static void flushHistory(Context c) {
        if (!sp(c).getBoolean("his_dirty", false)) return;
        if (!ready(c)) return;
        sp(c).edit().putBoolean("his_dirty", false)
                .putLong("his_at", System.currentTimeMillis()).apply();
        autoSync(c);
    }

    private static void toast(final Context c, final String text) {
        if (autoHandler == null) return;
        autoHandler.post(new Runnable() {
            @Override public void run() {
                try {
                    android.widget.Toast.makeText(c, text, android.widget.Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
        });
    }

    /** 只重传某一栏：直连 GitHub 时按文件写，走中转时没有单栏接口，退回整份发布。 */
    public static void publishSection(final Context c, final String key, final Done done) {
        if (!com.clearblue.furrygamehub.data.Account.registered(c)) {
            done.fail("还没注册账号，内容只保存在本机");
            return;
        }
        /* 走 Gitee 时单栏重传没有「只传这一栏」的必要：整份也就六份小文件，
           顺手把索引和名片一起刷新，省得半新半旧。 */
        if (!BACKEND_GITHUB.equals(backend(c))) {
            publish(c, null, done);
            return;
        }
        if (relay(c).length() > 0) {
            publish(c, null, new Done() {
                @Override public void ok(String m) { done.ok(m); }
                @Override public void fail(String m) { done.fail(m); }
            });
            return;
        }
        final String token = token(c);
        if (token.length() == 0) {
            done.fail("单栏重传要 GitHub token；现在也可以点「立即上传全部」走中转。");
            return;
        }
        final String id = ProfileStore.id(c);
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    JSONObject sec = outSection(c, key);
                    putFile(c, token, "u/" + id + "/" + key + ".json",
                            sec.toString().getBytes("UTF-8"), key + " " + id);
                    saveSnapshot(c);
                    done.ok(sec.optInt("off", 0) == 1
                            ? keyName(key) + " 没有开公开，已把云端这一栏清空"
                            : "已重传 " + keyName(key) + "（" + sec.optInt("n", 0) + " 条）");
                } catch (Throwable t) {
                    done.fail("重传失败：" + (t.getMessage() == null
                            ? t.getClass().getSimpleName() : t.getMessage()));
                }
            }
        });
    }

    public static String keyName(String key) {
        if ("rec".equals(key)) return "推荐";
        if ("fav".equals(key)) return "收藏";
        if ("web".equals(key)) return "网页收藏";
        if ("history".equals(key)) return "浏览记录";
        return key;
    }

    /** 逐个云端服务器实测：能连上、能读回保留消息才算通。 */
    public interface Probe { void line(String server, boolean ok, String note); void done(); }

    public static void probeServers(final Context c, final Probe cb) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                final String topic = "fgh/idx/v1/" + ProfileStore.id(c);
                final java.util.List<String> list = candidateServers(c);
                final java.util.List<String> okList = java.util.Collections.synchronizedList(
                        new java.util.ArrayList<String>());
                /* 三台一起测（再多会把弱机主线程饿住），每台最多等 4.5s 握手 + 4.5s 读，
                   十几个端口两分钟太久。测完把通的排前面、记下最快的那条。 */
                for (int base = 0; base < list.size(); base += 3) {
                    java.util.List<Thread> wave = new java.util.ArrayList<Thread>();
                    for (int i = base; i < Math.min(list.size(), base + 3); i++) {
                        final String hp = list.get(i);
                        if (hp.length() == 0) continue;
                        Thread t = new Thread(new Runnable() {
                            @Override public void run() {
                                String h = hostOf(hp);
                                int port = portOf(hp);
                                long t0 = System.currentTimeMillis();
                                Mq mq = null;
                                try {
                                    mq = Mq.openAuto(h, port, 4500);
                                    byte[] b = mq.fetchRetained(topic, 4500);
                                    long ms = System.currentTimeMillis() - t0;
                                    okList.add(hp);
                                    cb.line(hp, true, ms + "ms" + (b == null
                                            ? " · 连上了，自己还没发过所以读不到"
                                            : " · 读回 " + b.length + " 字节"));
                                } catch (Throwable ex) {
                                    long ms = System.currentTimeMillis() - t0;
                                    cb.line(hp, false, ms + "ms · " + (ex.getMessage() == null
                                            ? ex.getClass().getSimpleName() : ex.getMessage()));
                                } finally {
                                    if (mq != null) try { mq.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                                }
                            }
                        });
                        wave.add(t);
                        t.start();
                    }
                    for (Thread t : wave) {
                        try { t.join(11000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                }
                /* 只把通的写回配置（不通的不留在名单里白等），最快的排第一 */
                if (!okList.isEmpty()) {
                    StringBuilder b = new StringBuilder();
                    for (String hp : okList) {
                        if (b.length() > 0) b.append('\n');
                        b.append(hp);
                    }
                    setMqServers(c, b.toString());
                    noteMqGood(c, okList.get(0));
                }
                cb.done();
            }
        });
    }

    // ------------------------------------------------ 云端快速通道（MQTT）

    /**
     * 读任意主题的一条保留消息（版本检查这类一次性小消息用）。
     * 走的是同一套「先试上次通了的那条」的服务器顺序。
     */
    public static byte[] mqFetchBytes(Context c, String topic, int timeoutMs) {
        int tried = 0;
        long deadline = System.currentTimeMillis() + Math.max(1500, timeoutMs);
        for (String hp : orderLive(c)) {
            if (tried++ >= 6 || System.currentTimeMillis() > deadline) break;
            Mq m = null;
            try {
                m = Mq.openAuto(hostOf(hp), portOf(hp), 4000);
                byte[] b = m.fetchRetained(topic, Math.max(1200, timeoutMs));
                if (b != null) {
                    noteMqGood(c, hp);
                    return b;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                if (m != null) m.close();
            }
        }
        return null;
    }

    /** 上次连通的那条云端服务器（手机实际走的是它），用于下次优先尝试。 */
    public static String mqGood(Context c) {
        String v = sp(c).getString("mq_good", "");
        return v == null ? "" : v.trim();
    }

    private static void noteMqGood(Context c, String hp) {
        if (hp == null || hp.length() == 0) return;
        sp(c).edit().putString("mq_good", hp)
                .putLong("mq_good_at", System.currentTimeMillis()).apply();
    }

    /** 最近一次成功的时间（毫秒），0 表示还没有成功过。 */
    public static long mqGoodAt(Context c) {
        return sp(c).getLong("mq_good_at", 0L);
    }

    /** 把上次通了的那条排到最前面，其余保持原顺序。 */
    public static List<String> mqOrder(Context c) {
        List<String> all = splitLines(mqServers(c));
        String good = mqGood(c);
        List<String> out = new java.util.ArrayList<>();
        if (good.length() > 0 && all.contains(good)) out.add(good);
        for (String s : all) if (!s.equals(good)) out.add(s);
        return out;
    }

    /**
     * 读的时候用的服务器顺序：刚连不上的（本进程内记着，5 分钟）先跳过。
     *
     * 以前每次读取都从第一台开始试，某几台在你这儿连不上时，每次读都要先为它们各付一次 TLS 握手 + 超时，
     * 一次读八台就是几十秒的空转，主线程被这些握手挤得没有空——表现就是「一读云端就卡」。
     * 现在连不上的先跳过，通了的那台排最前，读取快了一大截；全部被标记时仍按原顺序全试。
     */
    /** 每台主机上值得一试的端口：8883/8886 是 TLS，1883/1884 是明文。
        某台机器封了 8883，不代表它的 1883 也不通；固定只连一个端口，一封就整条通道死掉。 */
    private static final int[] FALLBACK_PORTS = {8883, 1883, 8886, 1884};

    /**
     * 真正要连的候选清单：配置里写的每条 host:port 原样保留；
     * 再给前三台主机补上没写到的常用端口（封 8883 时可以走 1883），去重后返回。
     */
    public static List<String> candidateServers(Context c) {
        List<String> out = new java.util.ArrayList<String>();
        List<String> lines = splitLines(mqServers(c));
        for (String hp : lines) {
            String hpv = hp.trim();
            if (hpv.length() == 0 || hostOf(hpv).length() == 0) continue;
            String one = hostOf(hpv) + ":" + portOf(hpv);
            if (!out.contains(one)) out.add(one);
        }
        int hosts = 0;
        java.util.LinkedHashSet<String> seenHost = new java.util.LinkedHashSet<String>();
        for (String hp : lines) {
            String host = hostOf(hp);
            if (host.length() == 0 || !seenHost.add(host)) continue;
            if (++hosts > 3) break;
            for (int port : FALLBACK_PORTS) {
                String one = host + ":" + port;
                if (!out.contains(one)) out.add(one);
            }
        }
        return out;
    }

    public static List<String> orderLive(Context c) {
        List<String> all = candidateServers(c);
        List<String> live = new java.util.ArrayList<String>();
        for (String hp : all) {
            if (!Mq.isBad(hostOf(hp), portOf(hp))) live.add(hp);
        }
        if (live.isEmpty()) return all;
        String good = Mq.lastGood();
        if (good.length() > 0) {
            for (int i = 0; i < live.size(); i++) {
                String hp = live.get(i);
                if (Mq.key(hostOf(hp), portOf(hp)).equals(good)) {
                    live.remove(i);
                    live.add(0, hp);
                    break;
                }
            }
        }
        return live;
    }

    /** 一句话写清手机现在走的是哪条云端（界面状态行用）。 */
    public static String mqWhere(Context c) {
        String good = mqGood(c);
        long at = mqGoodAt(c);
        if (good.length() == 0) return "";
        String when = "";
        if (at > 0) {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.setTimeInMillis(at);
            when = When.stamp(at);
        }
        return good + (when.length() > 0 ? com.clearblue.furrygamehub.L10n.tr(c, "（" + when + " 通的）", "（" + when + " 通的）",
                " (last OK at " + when + ")") : "");
    }

    public static String hostOf(String hp) {
        int cut = hp.lastIndexOf(':');
        return cut > 0 ? hp.substring(0, cut).trim() : hp.trim();
    }

    public static int portOf(String hp) {
        int cut = hp.lastIndexOf(':');
        if (cut > 0) {
            try { return Integer.parseInt(hp.substring(cut + 1).trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        }
        return 8883;
    }

    /** 云端服务器：每行 host:port，前一个不通就试下一个。 */
    public static String mqServers(Context c) {
        String v = sp(c).getString(KEY_MQ, "");
        if (v == null || v.trim().length() == 0) return MQ_DEFAULT;
        /* 以前存下来的默认列表自动换成现在这一批（国内入口排前面），省得用户自己清 */
        String t = v.trim();
        if (t.equals("test.mosquitto.org:8886\nbroker.emqx.io:8883")) return MQ_DEFAULT;
        if (t.equals("test.mosquitto.org:1883\ntest.mosquitto.org:8886\nbroker.emqx.io:1883\n"
                + "broker.emqx.io:8883\npublic.mqtthq.com:1883\nmqtt.p2hp.com:1883\n"
                + "mqtt.eclipseprojects.io:8883\nbroker.hivemq.com:8883")) return MQ_DEFAULT;
        if (t.equals("broker.emqx.io:1883\nbroker.emqx.io:8883\npublic.mqtthq.com:1883\n"
                + "mqtt.p2hp.com:1883\nmqtt.eclipseprojects.io:8883\n"
                + "broker.hivemq.com:8883")) return MQ_DEFAULT;
        return v;
    }

    public static void setMqServers(Context c, String v) {
        sp(c).edit().putString(KEY_MQ, v == null ? "" : v.trim()).apply();
    }



    private static void setMqState(Context c, String v) {
        sp(c).edit().putString(KEY_MQ_STATE, v == null ? "" : v).apply();
    }

    /** 每个 ID 一条主题；GitHub 上那份和这里这份是同一份内容。 */
    public static String mqTopic(String id) {
        return "fgh/card/v1/" + id;
    }

    /** 云端与 GitHub 传的是同一份：资料 + 四栏 + 小头像。 */
    private static JSONObject cloudBody(Context c) {
        JSONObject body = new JSONObject();
        try {
            String id = ProfileStore.id(c);
            body.put("id", id);
            body.put("name", ProfileStore.name(c));
            body.put("av", thumb(ProfileStore.avatarFile(c).getAbsolutePath(), 64, true));
            body.put("card", buildProfile(c));
            for (String sec : SECTIONS) body.put(sec, outSection(c, sec));
            /* 带上仓库位置：别人按 ID 读不到自定义仓时，可以照这个去取 */
            body.put("o", owner(c));
            body.put("r", repo(c));
            body.put("at", System.currentTimeMillis());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return body;
    }

    /** 打包成一条云端消息：整份 JSON 先压缩再 base64，几 KB 就够。 */
    private static byte[] mqPack(JSONObject body) throws Exception {
        byte[] raw = body.toString().getBytes("UTF-8");
        if (raw.length > MQ_CAP) {
            // 太大就把两张图摘掉，文字和分栏照发，GitHub 那份仍然是完整的
            body.remove("av");
            JSONObject card = body.optJSONObject("card");
            if (card != null) {
                card.remove("av");
                card.remove("bn");
            }
            raw = body.toString().getBytes("UTF-8");
        }
        byte[] z = deflate(raw);
        JSONObject wrap = new JSONObject();
        wrap.put("v", 1);
        wrap.put("id", body.optString("id", ""));
        wrap.put("at", body.optLong("at", System.currentTimeMillis()));
        wrap.put("n", raw.length);
        wrap.put("d", Base64.encodeToString(z, Base64.NO_WRAP));
        return wrap.toString().getBytes("UTF-8");
    }

    private static JSONObject mqUnpack(byte[] payload) {
        try {
            JSONObject wrap = new JSONObject(new String(payload, "UTF-8"));
            String d = wrap.optString("d", "");
            if (d.length() == 0) return null;
            byte[] raw = inflate(Base64.decode(d, Base64.NO_WRAP));
            JSONObject body = new JSONObject(new String(raw, "UTF-8"));
            return flatten(body);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 把「和 GitHub 一样的那份内容」摊平成名片对象，界面两边都按同一种结构读。 */
    private static JSONObject flatten(JSONObject body) {
        JSONObject card = body.optJSONObject("card");
        JSONObject out = card == null ? new JSONObject() : card;
        try {
            if (!out.has("id")) out.put("id", body.optString("id", ""));
            if (!out.has("name")) out.put("name", body.optString("name", ""));
            if (!out.has("av")) out.put("av", body.optString("av", ""));
            if (!out.has("at")) out.put("at", body.optLong("at", 0));
            out.put("src", "mq");
            out.put("o", body.optString("o", ""));
            out.put("r", body.optString("r", ""));
            for (String key : SECTIONS) {
                JSONObject sec = body.optJSONObject(key);
                if (sec != null) putSection(out, key, sec);
                else {
                    JSONArray a = body.optJSONArray(key);
                    out.put(key, a == null ? new JSONArray() : a);
                    out.remove("off_" + key);
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return out;
    }

    /**
     * 把名片发到云端：每个服务器发一条保留消息，至少一条成功就算成功。
     * 返回 null 表示成功，否则是最后一条错误。
     */
    public static String mqPublish(Context c, JSONObject body) {
        return mqPublish(c, body, 20000L);
    }

    /** budgetMs：整轮预算。卡在「正在发布」多半就是这里没上限，十几台 × 6.5 秒串着等。 */
    public static String mqPublish(Context c, JSONObject body, long budgetMs) {
        if (!com.clearblue.furrygamehub.data.Account.registered(c)) return "not-registered";
        byte[] payload;
        try {
            payload = mqPack(body);
        } catch (Throwable t) {
            return "打包失败：" + t.getClass().getSimpleName();
        }
        String id = body.optString("id", "");
        String last = "";
        String firstOk = "";
        int okCount = 0;
        long deadline = System.currentTimeMillis() + Math.max(6000L, budgetMs);
        int tried = 0;
        for (String hp : orderLive(c)) {
            String host = hostOf(hp);
            int port = portOf(hp);
            if (host.length() == 0) continue;
            if (tried++ >= 6) { if (last.length() == 0) last = "试了 6 台都没存住"; break; }
            long left = deadline - System.currentTimeMillis();
            if (left < 4000) { if (last.length() == 0) last = "预算用完了"; break; }
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, (int) Math.min(2500L, left));
                m.publishRetained(mqTopic(id), payload);
                /* 发出去不等于存住了：EMQX 那台公共 broker 实测收下 PUBLISH 却
                   不保存保留消息（自己再订阅也读不回来）。所以必须当场回读一遍，
                   读得到才算这台能用，否则别人永远看不到这张名片。 */
                byte[] back = m.fetchRetained(mqTopic(id),
                        (int) Math.min(4000L, Math.max(1500L, deadline - System.currentTimeMillis())));
                if (back == null || back.length == 0) {
                    Mq.noteBad(host, port);
                    last = hp + " 收下了却不保存（读不回来）";
                    continue;
                }
                okCount++;
                if (firstOk.length() == 0) {
                    firstOk = hp;
                    noteMqGood(c, hp);
                }
                if (okCount >= 2) break;   // 两台校验通过就够了，剩下的别人也能读到
            } catch (Throwable t) {
                last = hp + " 不通（" + (t.getMessage() == null
                        ? t.getClass().getSimpleName() : t.getMessage()) + "）";
            } finally {
                if (m != null) m.close();
            }
        }
        if (okCount > 0) {
            mqPublishIndex(c, body);
            setMqState(c, "已发云端 · " + firstOk
                    + (okCount > 1 ? " 等 " + okCount + " 条" : ""));
            return null;
        }
        setMqState(c, "云端没发出去：" + last);
        return last.length() == 0 ? "没有配置云端服务器" : last;
    }

    /** 从云端取某个 ID 的名片；取不到返回 null。 */
    public static JSONObject mqLoad(Context c, String id) {
        List<String> servers = mqOrder(c);
        int tried = 0;
        long deadline = System.currentTimeMillis() + 6500;   // 一共只等这么久，超了就直接回落 GitHub
        for (String hp : servers) {
            if (tried++ >= 3 || System.currentTimeMillis() > deadline) break;
            String host = hostOf(hp);
            int port = portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 4000);
                byte[] payload = m.fetchRetained(mqTopic(id), 2500);
                if (payload != null) {
                    JSONObject o = mqUnpack(payload);
                    if (o != null) {
                        noteMqGood(c, hp);
                        return o;
                    }
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                if (m != null) m.close();
            }
        }
        return null;
    }

    /**
     * 三条通道各读各的：Gitee、云端、GitHub。
     * 界面上一人一份名片，但顶部要能看清「这份是从哪一条读来的」，
     * 所以三条必须分开读，不能像以前那样把 Gitee 的内容混进 GitHub 那一路。
     */
    public interface All3 {
        void ok(JSONObject mq, JSONObject gt, JSONObject gh, String mqErr);
    }

    public static void loadThree(final Context c, final String id, final All3 cb) {
        final String clean = ProfileStore.clean(id, 32).replace(" ", "");
        if (clean.length() == 0) {
            cb.ok(null, null, null, "ID 不合法");
            return;
        }
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                final JSONObject[] mq = new JSONObject[1];
                final JSONObject[] gt = new JSONObject[1];
                final JSONObject[] gh = new JSONObject[1];
                final String[] mqErr = new String[]{""};

                Thread t1 = new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            mq[0] = mqLoad(c, clean);
                            if (mq[0] == null) mqErr[0] = "云端没有这份";
                        } catch (Throwable t) {
                            mqErr[0] = "云端读取失败";
                        }
                    }
                });
                /* Gitee 那一路：只读 gitee.com 的 raw，不掺 GitHub 镜像 */
                Thread t2 = new Thread(new Runnable() {
                    @Override public void run() {
                        try { gt[0] = gtCard(c, clean); }
                        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                });
                /* GitHub 那一路：只读 raw.githubusercontent.com（对方自己的仓库优先） */
                Thread t3 = new Thread(new Runnable() {
                    @Override public void run() {
                        try { gh[0] = ghCard(c, clean); }
                        catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                });
                t1.start();
                t2.start();
                t3.start();
                try { t1.join(9000); } catch (InterruptedException ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                try { t2.join(9000); } catch (InterruptedException ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                try { t3.join(9000); } catch (InterruptedException ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                cb.ok(mq[0], gt[0], gh[0], mqErr[0]);
            }
        });
    }

    /** 只从 Gitee 仓库读这张名片（all.json 优先，没有再拼 card + 四栏）。 */
    public static JSONObject gtCard(Context c, String id) {
        String base = "@gitee:" + gtOwner(c) + "/" + gtRepo(c);
        long deadline = System.currentTimeMillis() + 8000;
        String url = rawFor(c, id);
        JSONObject o = fetch(base, url + "u/" + id + "/all.json", deadline);
        if (o != null && o.optString("id", "").length() > 0) return o;
        JSONObject card = fetch(base, url + "u/" + id + "/card.json", deadline);
        if (card == null) return null;
        for (String key : SECTIONS) {
            putSection(card, key, fetch(base, url + "u/" + id + "/" + key + ".json", deadline));
        }
        return card;
    }

    /** 只从 GitHub raw 读这张名片；对方自己的仓库（repoMap）优先。 */
    public static JSONObject ghCard(Context c, String id) {
        long deadline = System.currentTimeMillis() + 8000;
        String url = rawFor(c, id);
        JSONObject o = fetch("", url + "u/" + id + "/all.json", deadline);
        if (o != null && o.optString("id", "").length() > 0) return o;
        JSONObject card = fetch("", url + "u/" + id + "/card.json", deadline);
        if (card == null) return null;
        for (String key : SECTIONS) {
            putSection(card, key, fetch("", url + "u/" + id + "/" + key + ".json", deadline));
        }
        return card;
    }

    /**
     * 一次把两条通道都读回来，界面据此合并成一个用户、顶部给个来源切换。
     * 两条都在就按时间新的那个当默认，只有一条就只用那一条。
     */
    public interface Both {
        void ok(JSONObject mq, JSONObject gh, String mqErr);
    }

    public static void loadBoth(final Context c, final String id, final Both cb) {
        final String clean = ProfileStore.clean(id, 32).replace(" ", "");
        if (clean.length() == 0) {
            cb.ok(null, null, "ID 不合法");
            return;
        }
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                final JSONObject[] mq = new JSONObject[1];
                final JSONObject[] gh = new JSONObject[1];
                final String[] mqErr = new String[]{""};
                Thread t1 = new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            mq[0] = mqLoad(c, clean);
                            if (mq[0] == null) mqErr[0] = "云端没有这份";
                        } catch (Throwable t) {
                            mqErr[0] = "云端读取失败";
                        }
                    }
                });
                Thread t2 = new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            JSONObject snap = snapshot(c, clean);
                            if (snap != null) {
                                snap.put("src", "gh");
                                gh[0] = snap;
                                return;
                            }
                            JSONObject one = readJson(c, allUrl(c, clean));
                            if (one != null && one.optString("id", "").length() > 0) {
                                one.put("src", "gh");
                                gh[0] = one;
                                return;
                            }
                            JSONObject o = readJson(c, cardUrl(c, clean));
                            if (o != null) {
                                for (String key : SECTIONS) {
                                    putSection(o, key, readJson(c, secUrl(c, clean, key)));
                                }
                                o.put("src", "gh");
                                gh[0] = o;
                            }
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                });
                t1.start();
                t2.start();
                try { t1.join(9000); } catch (InterruptedException ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                try { t2.join(9000); } catch (InterruptedException ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                cb.ok(mq[0], gh[0], mqErr[0]);
            }
        });
    }

    private static byte[] deflate(byte[] raw) {
        java.util.zip.Deflater d = new java.util.zip.Deflater(9);
        try {
            d.setInput(raw);
            d.finish();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            while (!d.finished()) {
                int n = d.deflate(buf);
                if (n <= 0) break;
                bo.write(buf, 0, n);
            }
            return bo.toByteArray();
        } finally {
            d.end();
        }
    }

    private static byte[] inflate(byte[] z) throws Exception {
        java.util.zip.Inflater inf = new java.util.zip.Inflater();
        try {
            inf.setInput(z);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n <= 0) {
                    if (inf.needsInput()) break;
                    continue;
                }
                bo.write(buf, 0, n);
            }
            return bo.toByteArray();
        } finally {
            inf.end();
        }
    }

    // ------------------------------------------------------------------ 读取

    /**
     * 发布成功后把刚发出去的那份留在本机。GitHub 的 raw 地址有约 5 分钟的公共缓存，
     * 不留这一份，改完简介再打开自己名片还会看到旧内容。
     */
    private static java.io.File snapFile(Context c) {
        return new java.io.File(c.getFilesDir(), "cloud_card_" + ProfileStore.id(c) + ".json");
    }

    public static void saveSnapshot(Context c) {
        try {
            JSONObject o = buildProfile(c);
            for (String key : SECTIONS) {
                putSection(o, key, outSection(c, key));
            }
            java.io.File f = snapFile(c);
            /* 自己的名片快照（含昵称、简介、照片地址、四栏）落盘前加密 */
            SafeFile.writeText(c, f, o.toString());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 读自己那份本地快照；不是自己、没发过或过期就返回 null。 */
    private static JSONObject snapshot(Context c, String id) {
        try {
            if (!id.equals(ProfileStore.id(c))) return null;
            java.io.File f = snapFile(c);
            if (!f.exists() || f.length() == 0) return null;
            if (System.currentTimeMillis() - f.lastModified() > 30L * 24 * 3600 * 1000) return null;
            String text = SafeFile.readText(c, f);
            if (text == null || text.length() == 0) return null;
            return new JSONObject(text);
        } catch (Throwable t) {
            return null;
        }
    }


    /** 读资料；顺带把四栏小文件一起取回来（都不大，一次读齐省得翻栏再等）。 */
    public static void load(final Context c, final String id, final Load cb) {
        String clean = ProfileStore.clean(id, 32).replace(" ", "");
        if (clean.length() == 0) {
            cb.fail("ID 不合法");
            return;
        }
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    JSONObject snap = snapshot(c, clean);
                    if (snap != null) {
                        cb.ok(snap);
                        return;
                    }
                    // 云端那份是「最新版本」，先问它；问不到再回 GitHub
                    JSONObject mq = mqLoad(c, clean);
                    if (mq != null) {
                        applyRemoteTitle(c, clean, mq);
                        cb.ok(mq);
                        return;
                    }
                    JSONObject one = readJson(c, allUrl(c, clean));
                    if (one != null && one.optString("id", "").length() > 0) {
                        applyRemoteTitle(c, clean, one);
                        cb.ok(one);
                        return;
                    }
                    JSONObject o = readJson(c, cardUrl(c, clean));
                    if (o == null) {
                        cb.fail("没有这个 ID 的名片");
                        return;
                    }
                    for (String key : SECTIONS) {
                        putSection(o, key, readJson(c, secUrl(c, clean, key)));
                    }
                    cb.ok(o);
                } catch (Throwable t) {
                    cb.fail("读取失败：" + t.getClass().getSimpleName());
                }
            }
        });
    }

    /** 只取资料（列表里用不上分栏，省流量）。 */
    public static void loadProfile(final Context c, final String id, final Load cb) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    JSONObject snap = snapshot(c, id);
                    if (snap != null) {
                        cb.ok(snap);
                        return;
                    }
                    JSONObject o = readJson(c, cardUrl(c, id));
                    if (o == null) cb.fail("没有这个 ID 的名片");
                    else cb.ok(o);
                } catch (Throwable t) {
                    cb.fail("读取失败：" + t.getClass().getSimpleName());
                }
            }
        });
    }

    /**
     * 只读远端的名片原件（不吃本机快照）：登录校验要的是云端那一份，
     * 本机快照可能是登出前留下的、甚至根本是别人的。
     */
    public static void loadAuth(final Context c, final String id, final Load cb) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = readJson(c, cardUrl(c, id));
                    if (o == null || o.optString("id", "").length() == 0) {
                        cb.fail("没有这个 ID 的名片");
                        return;
                    }
                    cb.ok(o);
                } catch (Throwable t) {
                    cb.fail("读取失败：" + t.getClass().getSimpleName());
                }
            }
        });
    }

    /** 国内能直连的 GitHub raw 加速前缀；空串＝官方直连。成功的那个会被记住，之后只走它。 */
    private static final String[] MIRROR_BUILTIN = {
            "https://gh-proxy.com/",
            "https://ghproxy.net/",
            "@jsd:gcore.jsdelivr.net",
            "@jsd:fastly.jsdelivr.net",
            "@jsd:testingcf.jsdelivr.net",
            "@jsd:cdn.jsdelivr.net",
            ""
    };

    /** 读一份远端 JSON：按镜像顺序试，成功就记住这个镜像；全部失败返回 null。 */
    private static JSONObject readJson(Context c, String url) {
        return readJson(c, url, 0);
    }

    /**
     * 带截止时间的读取：deadline 为 0 表示不设总时限。
     * 列表页最怕「一直转圈」，所以它传一个总时限进来，到点就带着已拿到的结果返回。
     */
    private static JSONObject readJson(Context c, String url, long deadline) {
        List<String> candidates = mirrors(c);
        String cachedMirror = sp(c).getString(KEY_MIRROR, null);
        boolean cached = cachedMirror != null && cachedMirror.length() > 0;
        int max = cached ? 4 : 6;
        for (int i = 0; i < candidates.size(); i++) {
            if (i >= max) break;
            if (deadline > 0 && System.currentTimeMillis() > deadline) return null;
            String prefix = candidates.get(i);
            JSONObject o = fetch(prefix, url, deadline);
            if (o != null) {
                sp(c).edit().putString(KEY_MIRROR, prefix).apply();
                return o;
            }
            if (cached && prefix.equals(cachedMirror)) {
                // 上次那个已经不通了，作废并放宽尝试次数
                sp(c).edit().remove(KEY_MIRROR).apply();
                cached = false;
                cachedMirror = null;
                if (i < 2) max = 6;
            }
        }
        return null;
    }

    /** jsDelivr 这类镜像不是简单加前缀，得把 raw 地址改写成它自己的形式。 */
    private static String rewrite(String prefix, String url) {
        if (prefix == null || prefix.length() == 0) return url;
        /* @gitee:owner/repo —— 同一份相对路径搬到 Gitee 仓库上读。
           国内直连，是 GitHub 打不开时最先该试的一条。 */
        if (prefix.startsWith("@gitee:")) {
            String raw = "https://raw.githubusercontent.com/";
            if (!url.startsWith(raw)) return null;
            String rest = url.substring(raw.length());
            int a = rest.indexOf('/');
            if (a < 0) return null;
            int b = rest.indexOf('/', a + 1);
            if (b < 0) return null;
            int d = rest.indexOf('/', b + 1);
            if (d < 0) return null;
            return "https://gitee.com/" + prefix.substring(7) + "/raw/" + GT_BRANCH
                    + "/" + rest.substring(d + 1);
        }
        if (!prefix.startsWith("@jsd:")) return prefix + url;
        String raw = "https://raw.githubusercontent.com/";
        if (!url.startsWith(raw)) return null;
        String[] parts = url.substring(raw.length()).split("/", 4);
        if (parts.length < 4) return null;
        return "https://" + prefix.substring(5) + "/gh/" + parts[0] + "/" + parts[1]
                + "@" + parts[2] + "/" + parts[3];
    }

    private static JSONObject fetch(String prefix, String url, long deadline) {
        HttpURLConnection conn = null;
        try {
            // GitHub 的 raw 地址带 5 分钟公共缓存；加随机参数并声明不走缓存，避免读到旧内容
            String u = rewrite(prefix, url);
            if (u == null) return null;
            u = u + (u.indexOf('?') >= 0 ? "&" : "?") + "r=" + (System.currentTimeMillis() % 100000000L);
            conn = (HttpURLConnection) new URL(u).openConnection();
            conn.setUseCaches(false);
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setRequestProperty("Pragma", "no-cache");
            int left = 0;
            if (deadline > 0) left = (int) (deadline - System.currentTimeMillis());
            conn.setConnectTimeout(left > 0 ? Math.min(5000, Math.max(1200, left)) : 5000);
            conn.setReadTimeout(left > 0 ? Math.min(8000, Math.max(1500, left)) : 8000);
            if (conn.getResponseCode() != 200) return null;
            String body = read(conn.getInputStream());
            if (body == null) return null;
            body = body.trim();
            if (body.length() == 0 || body.charAt(0) != '{') return null;
            return new JSONObject(body);
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** 候选镜像：上次成功的 → 用户手填的 → 内置的。 */
    private static List<String> mirrors(Context c) {
        List<String> out = new ArrayList<String>();
        String gt = "@gitee:" + gtOwner(c) + "/" + gtRepo(c);
        /* Gitee 排第一：这是唯一在国内普通网络里稳的读取口子。
           之前成功过的那条紧跟着它，再往后才是手填的与内置的 GitHub 镜像。 */
        if (!BACKEND_GITHUB.equals(backend(c))) out.add(gt);
        String cachedMirror = sp(c).getString(KEY_MIRROR, null);
        if (cachedMirror != null && cachedMirror.length() > 0 && !out.contains(cachedMirror)) {
            out.add(cachedMirror);
        }
        if (!out.contains(gt)) out.add(gt);
        for (String line : splitLines(mirrorExtra(c))) {
            if (line.startsWith("http") && !out.contains(line)) out.add(line);
        }
        for (String m : MIRROR_BUILTIN) {
            if (!out.contains(m)) out.add(m);
        }
        return out;
    }

    private static List<String> splitLines(String raw) {
        List<String> out = new ArrayList<String>();
        if (raw == null) return out;
        for (String line : raw.split("\n")) {
            String v = line.trim();
            if (v.length() > 0) out.add(v);
        }
        return out;
    }

    public static String mirrorExtra(Context c) {
        String v = sp(c).getString(KEY_MIRROR_EXTRA, "");
        return v == null ? "" : v;
    }

    public static void setMirrorExtra(Context c, String v) {
        sp(c).edit().putString(KEY_MIRROR_EXTRA, v == null ? "" : v.trim()).apply();
    }




    /**
     * 随机逛人：按随机顺序读索引分片，凑够 want 条就停，最后打乱顺序返回。
     * gitee=true 只读 Gitee 仓库的 i/ 分片，false 只读 GitHub 的 i/ 分片；
     * 两条通道各读各的，界面上才能如实告诉用户「这份是从哪边读来的」。
     */
    public static void listUsers(final Context c, final int want, final ListDone cb) {
        listFrom(c, want, false, cb);
    }

    /**
     * 自动按「Gitee → 云端 → GitHub」的优先级拉一次用户目录，给管理层用。
     * 管理层不需要像用户页那样手动切来源，它只要拿到人就行；但必须按这个顺序试，
     * 因为国内网络里 Gitee 最稳，云端常常连不上。
     */
    public interface ListAuto {
        void ok(JSONArray users, String src);
        void fail(String msg);
        void status(String text, int kind);
    }

    public static void listUsersAuto(final Context c, final int want, final ListAuto cb) {
        gtListUsers(c, want, new ListDone() {
            @Override public void ok(JSONArray users) {
                if (users != null && users.length() > 0) { cb.ok(users, "Gitee"); return; }
                next();
            }
            @Override public void fail(String msg) { next(); }
            @Override public void note(String text) { }
            @Override public void status(String text, int kind) { cb.status(text, kind); }

            private void next() {
                mqListUsers(c, want, new ListDone() {
                    @Override public void ok(JSONArray users) {
                        if (users != null && users.length() > 0) { cb.ok(users, "云端"); return; }
                        next2();
                    }
                    @Override public void fail(String msg) { next2(); }
                    @Override public void note(String text) { }
                    @Override public void status(String text, int kind) { cb.status(text, kind); }

                    private void next2() {
                        listUsers(c, want, new ListDone() {
                            @Override public void ok(JSONArray users) { cb.ok(users, "GitHub"); }
                            @Override public void fail(String msg) { cb.fail(msg); }
                            @Override public void note(String text) { }
                            @Override public void status(String text, int kind) { cb.status(text, kind); }
                        });
                    }
                });
            }
        });
    }

    /** 用户页「Gitee」那一条：只走 gitee.com 的 raw，不混 GitHub 镜像。 */
    public static void gtListUsers(final Context c, final int want, final ListDone cb) {
        listFrom(c, want, true, cb);
    }

    private static void listFrom(final Context c, final int want, final boolean gitee,
                                 final ListDone cb) {
        final String label = gitee ? "Gitee" : "GitHub";
        final String base = gitee ? ("@gitee:" + gtOwner(c) + "/" + gtRepo(c)) : raw(c);
        final String urls = raw(c);   /* 拼相对路径用 GitHub 的形状，Gitee 会在 rewrite 里换过去 */
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    List<Integer> order = new ArrayList<Integer>();
                    for (int i = 0; i < BUCKETS; i++) order.add(i);
                    Collections.shuffle(order, new Random(System.nanoTime()));
                    List<JSONObject> found = new ArrayList<JSONObject>();
                    /* 每个分片读到的最原始样子：后面要据此把「同一个人多出来的旧条目」真正删掉 */
                    java.util.LinkedHashMap<Integer, JSONObject> shards =
                            new java.util.LinkedHashMap<Integer, JSONObject>();
                    java.util.Set<String> gone = null;
                    try { gone = Wipe.goneIds(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    boolean any = false;
                    // 一条都读不到时最多等 9 秒，到点就把已经拿到的交出去，绝不让界面一直转圈
                    long deadline = System.currentTimeMillis() + 9000;
                    for (int i = 0; i < order.size() && found.size() < want; i++) {
                        if (System.currentTimeMillis() > deadline) break;
                        int b = order.get(i);
                        String name = (b < 10 ? "0" : "") + b;
                        JSONObject o = fetch(base, urls + "i/" + name + ".json", deadline);
                        if (o == null) continue;
                        any = true;
                        shards.put(b, o);
                        JSONArray e = o.optJSONArray("e");
                        if (e == null) continue;
                        for (int k = 0; k < e.length(); k++) {
                            JSONObject it = e.optJSONObject(k);
                            if (it == null) continue;
                            /* 索引是「谁传过名片」的账本：账号删了、名片撤了条目还在。
                               超过 60 天没再上传、或已经彻底清号的 ID 直接不看，不然旧数据永远在列表里。 */
                            if (it.optLong("at", 0L) < System.currentTimeMillis() - 60L * 86400000L) continue;
                            if (gone != null && gone.contains(it.optString("id", ""))) continue;
                            found.add(it);
                        }
                    }
                    /* 同一个人可能在多个分片里各留过一条（换个名字重发、或早期分桶规则不同），
                       不按 ID 合并就会出现「同一个 ID 在列表里出现两三次、名字还互不相同」。
                       按 ID 归并，留上传时间最新的那一条，其余丢掉。 */
                    java.util.LinkedHashMap<String, JSONObject> uniq =
                            new java.util.LinkedHashMap<String, JSONObject>();
                    for (JSONObject it : found) {
                        String key = it.optString("id", "");
                        if (key.length() == 0) continue;
                        JSONObject prev = uniq.get(key);
                        if (prev == null || it.optLong("at", 0L) > prev.optLong("at", 0L)) uniq.put(key, it);
                    }
                    found = new ArrayList<JSONObject>(uniq.values());

                    /* 光「显示去重」不够：旧那一条还留在分片里，换台手机、换个批次又会冒出来。
                       这里把「同一个 ID 保留哪条（at 最大的）」算出来，读完之后后台去分片里删旧的。 */
                    java.util.LinkedHashMap<String, Long> keepAt = new java.util.LinkedHashMap<String, Long>();
                    /* 同一个安装标识下只保留 at 最大的那一条（换 ID 后老条目自动让路） */
                    java.util.LinkedHashMap<String, Long> keepDid = new java.util.LinkedHashMap<String, Long>();
                    for (Integer bk : shards.keySet()) {
                        JSONArray ea = shards.get(bk).optJSONArray("e");
                        if (ea == null) continue;
                        for (int k = 0; k < ea.length(); k++) {
                            JSONObject it = ea.optJSONObject(k);
                            if (it == null) continue;
                            long at = it.optLong("at", 0L);
                            String key = it.optString("id", "");
                            if (key.length() > 0) {
                                Long prev = keepAt.get(key);
                                if (prev == null || at > prev.longValue()) keepAt.put(key, Long.valueOf(at));
                            }
                            String did = it.optString("did", "");
                            if (did.length() > 0) {
                                Long prev2 = keepDid.get(did);
                                if (prev2 == null || at > prev2.longValue()) keepDid.put(did, Long.valueOf(at));
                            }
                        }
                    }
                    final boolean giteeLeg = gitee;
                    final java.util.LinkedHashMap<Integer, JSONObject> shardsCopy =
                            new java.util.LinkedHashMap<Integer, JSONObject>(shards);
                    final java.util.LinkedHashMap<String, Long> keepCopy =
                            new java.util.LinkedHashMap<String, Long>(keepAt);
                    final java.util.LinkedHashMap<String, Long> keepDidCopy =
                            new java.util.LinkedHashMap<String, Long>(keepDid);
                    if (giteeLeg) {
                        Bg.run("dedup", new Runnable() {
                            @Override public void run() {
                                try { gtDedup(c, shardsCopy, keepCopy, keepDidCopy); }
                                catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                            }
                        });
                    }
                    Collections.shuffle(found, new Random(System.nanoTime()));
                    JSONArray out = new JSONArray();
                    for (int i = 0; i < found.size() && i < want; i++) out.put(found.get(i));
                    /* 顺手把读到的这几位也收进本机快照：这条通道哪天读不到，列表也不至于全空 */
                    JSONArray fresh = new JSONArray();
                    for (JSONObject o : found) fresh.put(o);
                    JSONArray base0 = loadUserCache(c);
                    JSONArray merged = mergeUserIndex(base0, fresh);
                    if (merged.length() > 0 && !sameUserIndex(base0, merged)) saveUserCache(c, merged);
                    if (out.length() == 0) {
                        if (merged.length() > 0) {
                            cb.status("本机存着 " + merged.length() + " 位 · 这次没核对上" + label
                                    + "，可能不是最新", 2);
                            JSONArray back = new JSONArray();
                            for (int i = 0; i < merged.length() && i < want; i++) back.put(merged.opt(i));
                            cb.ok(back);
                        } else {
                            cb.fail(any ? "还没有人发布名片"
                                    : label + " 这边读不到，点右上角换一条通道试试");
                        }
                    } else {
                        cb.status(!sameUserIndex(base0, merged) || merged.length() == 0
                                ? "已同步 · " + label + " 读到的 " + fresh.length() + " 条已跟本机核对，共 "
                                        + merged.length() + " 位"
                                : "本机已是最新 · " + label + " 这 " + fresh.length() + " 条的日期跟本机完全一致", 0);
                        cb.ok(out);
                    }
                } catch (Throwable t) {
                    cb.fail("读取失败：" + t.getClass().getSimpleName());
                }
            }
        });
    }

    /**
     * 这条索引记录是不是「旧的那条」：
     *  ① 同一个 ID 在别处有更新的（同 ID 重复）；
     *  ② 同一个安装标识（did）在别处有更新的（换 ID 后留下的老账号）。
     * 两种都只认「时间更小的那条该走」，别的记录不动。
     */
    private static boolean staleEntry(JSONObject it, java.util.Map<String, Long> keepAt,
                                      java.util.Map<String, Long> keepDid) {
        if (it == null) return false;
        long at = it.optLong("at", 0L);
        Long best = keepAt.get(it.optString("id", ""));
        if (best != null && at < best.longValue()) return true;
        Long best2 = keepDid.get(it.optString("did", ""));
        return best2 != null && at < best2.longValue();
    }

    private static final String KEY_DEDUP = "dedup_done";

    /**
     * 分片里同一个 ID 留了多条时，把旧的真正删掉（保留 at 最大的那条）。
     *
     * 规则：
     *  - 只动 Gitee 的 i/ 分片，别的目录（u/ s/ v/ r/）一律不碰；
     *  - 写之前重新读一遍分片，读到什么改什么，绝不用内存里的旧内容覆盖别人刚发的新条目；
     *  - 只删「同 ID 且 at 小于最新」的条目，别的条目一个字节都不动；
     *  - 读不到就不写（宁可留着重复，也不能把整片写成空）；
     *  - 一次最多清 8 个分片，避免一堆写请求同时打上去；
     *  - 清过的 ID@时间 记在本机，下次进页面不重复写同一个分片。
     */
    private static void gtDedup(Context c, java.util.LinkedHashMap<Integer, JSONObject> shards,
                                java.util.LinkedHashMap<String, Long> keepAt,
                                java.util.LinkedHashMap<String, Long> keepDid) {
        if (shards.isEmpty() || keepAt.isEmpty()) return;
        if (GtKey.tampered(c)) return;
        if (gtToken(c).length() == 0) return;

        android.content.SharedPreferences sp0 = sp(c);
        java.util.HashSet<String> done = new java.util.HashSet<String>();
        String doneRaw = sp0.getString(KEY_DEDUP, "");
        if (doneRaw != null && doneRaw.length() > 0) {
            for (String one : doneRaw.split("\n")) if (one.length() > 0) done.add(one);
        }

        String base = "@gitee:" + gtOwner(c) + "/" + gtRepo(c);
        String urls = raw(c);
        int written = 0;
        StringBuilder added = new StringBuilder();
        for (Integer bk : shards.keySet()) {
            if (written >= 8) break;
            JSONArray ea = shards.get(bk).optJSONArray("e");
            if (ea == null || ea.length() == 0) continue;
            /* 这个分片里有没有「该走的旧条目」 */
            boolean dirty = false;
            for (int k = 0; k < ea.length() && !dirty; k++) {
                JSONObject it = ea.optJSONObject(k);
                if (it == null) continue;
                if (staleEntry(it, keepAt, keepDid)) dirty = true;
            }
            if (!dirty) continue;

            String name = (bk.intValue() < 10 ? "0" : "") + bk;
            String path = "i/" + name + ".json";
            /* 写前重读：万一别人刚发过名片，按最新的那份来删 */
            JSONObject fresh = fetch(base, urls + path, System.currentTimeMillis() + 8000);
            if (fresh == null) continue;
            JSONArray in = fresh.optJSONArray("e");
            if (in == null) continue;
            JSONArray keep = new JSONArray();
            boolean changed = false;
            for (int k = 0; k < in.length(); k++) {
                JSONObject it = in.optJSONObject(k);
                if (it == null) continue;
                String id = it.optString("id", "");
                if (staleEntry(it, keepAt, keepDid)) {
                    changed = true;
                    String mark = "x " + id + "@" + it.optLong("at", 0L);
                    if (done.add(mark)) added.append(mark).append("\n");
                    continue;
                }
                keep.put(it);
            }
            if (!changed) continue;
            JSONObject box = new JSONObject();
            try {
                box.put("e", keep);
                box.put("at", fresh.optLong("at", System.currentTimeMillis()));
                gtPut(c, path, box.toString().getBytes("UTF-8"), "dedupe " + path);
                written++;
            } catch (Throwable t) {
                com.clearblue.furrygamehub.core.Err.silent(t, "CloudCard");
            }
        }

        if (added.length() > 0) {
            String all = (doneRaw == null ? "" : doneRaw) + added.toString();
            /* 只留最近 400 条，别让它无限长大 */
            String[] lines = all.split("\n");
            StringBuilder cut = new StringBuilder();
            int from = Math.max(0, lines.length - 400);
            for (int i = from; i < lines.length; i++) if (lines[i].length() > 0) cut.append(lines[i]).append("\n");
            sp0.edit().putString(KEY_DEDUP, cut.toString()).apply();
        }
        if (written > 0) {
            com.clearblue.furrygamehub.core.AppLog.add("索引去重", "清了 " + written + " 个分片里的重复条目");
        }
    }

    // ------------------------------------------------ 云端用户目录

    public static String mqIndexTopic(String id) {
        return "fgh/idx/v1/" + id;
    }

    private static final String KEY_USRC = "usrc";

    /** 用户页右上角的那个选择：gt = 走 Gitee，gh = 走 GitHub，mq = 走云端。 */
    public static String userSource(Context c) {
        String v = sp(c).getString(KEY_USRC, "gt");
        if ("mq".equals(v) || "gh".equals(v) || "gt".equals(v)) return v;
        return "gt";
    }

    public static void setUserSource(Context c, String v) {
        String k = ("mq".equals(v) || "gh".equals(v)) ? v : "gt";
        sp(c).edit().putString(KEY_USRC, k).apply();
    }

    /**
     * 目录消息里只放一张 96px 的小头像。
     *
     * 原来目录里塞的是整张头像的 base64（上限 900KB）。每台手机刷一次用户列表，
     * 就要把所有人的原图整份下载 + 解码 + 分配几十兆内存，GC 一压住主线程，就是「一读云端就卡死」。
     * 头像本来就只显示 50dp，96px 的 JPEG 足够了；太大的旧目录消息在读取侧也会被丢掉。
     */
    static String shrinkAvatar(String b64) {
        if (b64 == null || b64.length() == 0) return "";
        if (b64.length() <= 5000) return b64;
        android.graphics.Bitmap small = null;
        android.graphics.Bitmap bmp = null;
        try {
            byte[] raw = android.util.Base64.decode(b64, android.util.Base64.NO_WRAP);
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            int sample = 1;
            int max = Math.max(o.outWidth, o.outHeight);
            while (max / (sample * 2) >= 96) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
            bmp = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            if (bmp == null) return "";
            int w = bmp.getWidth(), h = bmp.getHeight();
            int side = Math.min(w, h);
            android.graphics.Bitmap sq = android.graphics.Bitmap.createBitmap(
                    bmp, (w - side) / 2, (h - side) / 2, side, side);
            small = android.graphics.Bitmap.createScaledBitmap(sq, 96, 96, true);
            if (sq != bmp) sq.recycle();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, bo);
            return android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (small != null) small.recycle(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            try { if (bmp != null) bmp.recycle(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        }
    }

    /** 发名片时顺手发一条目录消息，别人在「云端」里才逛得到你。 */
    private static void mqPublishIndex(Context c, JSONObject body) {
        try {
            JSONObject idx = new JSONObject();
            idx.put("id", body.optString("id", ""));
            idx.put("n", body.optString("name", ""));
            JSONObject card = body.optJSONObject("card");
            if (card != null && card.optString("ti", "").length() > 0) idx.put("ti", card.optString("ti", ""));
            /* 目录只带小头像：整张原图会让别人每次刷列表都下载几十兆（卡死的根就在这儿） */
            idx.put("a", shrinkAvatar(body.optString("av", "")));
            idx.put("at", body.optLong("at", System.currentTimeMillis()));
            idx.put("rg", com.clearblue.furrygamehub.data.Account.registered(c) ? 1 : 0);
            idx.put("o", body.optString("o", ""));
            /* 精选图片这一栏开没开、有几张：管理层按这两个数统计「开了精选图的人」。
               老版本发的目录没有这两项，读到就是 0，下次发布后自然补上。 */
            boolean photoOn = com.clearblue.furrygamehub.data.ProfileStore.photoPublic(c);
            idx.put("ph", photoOn ? 1 : 0);
            idx.put("phn", photoOn ? com.clearblue.furrygamehub.data.PhotoStore.count(c) : 0);
            idx.put("r", body.optString("r", ""));
            byte[] payload = idx.toString().getBytes("UTF-8");
            String topic = mqIndexTopic(idx.optString("id", ""));
            int tries = 0;
            for (String hp : orderLive(c)) {
                if (tries++ >= 9) break;
                String host = hp;
                int port = 8883;
                int cut = hp.lastIndexOf(':');
                if (cut > 0) {
                    host = hp.substring(0, cut).trim();
                    try { port = Integer.parseInt(hp.substring(cut + 1).trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                }
                Mq m = null;
                try {
                    m = Mq.openAuto(host, port, 2500);
                    m.publishRetained(topic, payload);
                    noteMqGood(c, hp);
                    /* 自己刚发的这条也存进本机目录快照，下次云端被清也能看到自己 */
                    cacheUser(c, idx);
                    return;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                    if (m != null) m.close();
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    // ------------------------------------------------------------ 主软件下载/安装统计

    // ------------------------------------------------------------ 水印策略（管理层统一下发）

    /** 管理层开关水印：一条保留消息，任何人打开软件都会来读一次。 */
    private static final String WM_TOPIC = "fgh/wm/v1";

    /** 管理层把策略写上云；保留消息谁连上都能看到。 */
    public static void publishWm(final Context c, final boolean on, final Done cb) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                boolean ok = false;
                /* 全局开关也先落一份到 Gitee：云端不通时至少仓库里是准的 */
                boolean gtOk = false;
                try {
                    JSONObject w = new JSONObject();
                    w.put("v", on ? 1 : 0);
                    w.put("at", System.currentTimeMillis());
                    w.put("sg", Sig.sign("wm|" + (on ? "1" : "0")));
                    gtOk = gtWriteQuiet(c, "wm.json", w.toString().getBytes("UTF-8"), "wm") == null;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                int tries = 0;
                for (String hp : orderLive(c)) {
                    if (tries++ >= 9) break;
                    String host = hostOf(hp);
                    int port = portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 2500);
                        String v = on ? "1" : "0";
                        m.publishRetained(WM_TOPIC, (v + "|" + Sig.sign("wm|" + v)).getBytes("UTF-8"));
                        ok = true;   /* 不 break：每台 broker 各存一份，谁连哪台都能读到 */
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                        if (m != null) m.close();
                    }
                }
                final boolean got = ok || gtOk;
                if (cb != null) {
                    final String msg = got ? (ok ? "ok" : "gitee") : "fail";
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            if (got) cb.ok(msg);
                            else cb.fail(msg);
                        }
                    });
                }
            }
        });
    }

    /** 客户端开机读一次：读到就落到本机，读不到就沿用上次的。 */
    public static void applyWm(final Context c) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    /* Gitee 那份是首选：国内直连，读不到再退回云端保留消息 */
                    JSONObject g = readJson(c, raw(c) + "wm.json");
                    if (g != null) {
                        String val = String.valueOf(g.optInt("v", 0));
                        String sg = g.optString("sg", "");
                        if (sg.length() == 0 || Sig.ok("wm|" + val, sg)) {
                            com.clearblue.furrygamehub.data.PhotoStore.setForced(c, "1".equals(val));
                            return;
                        }
                    }
                    int tries = 0;
                    for (String hp : orderLive(c)) {
                        if (tries++ >= 9) break;
                        String host = hostOf(hp);
                        int port = portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 2500);
                            java.util.List<byte[]> list = m.fetchAll(WM_TOPIC, 1, 4000);
                            if (list == null || list.isEmpty()) continue;
                            String v = new String(list.get(0), "UTF-8").trim();
                            /* 新格式「值|签名」；老格式只有一个值，按未签名兼容 */
                            String[] parts = v.split("\\|");
                            String val = parts.length > 0 ? parts[0].trim() : v;
                            if (parts.length > 1 && !Sig.ok("wm|" + val, parts[1])) continue;
                            com.clearblue.furrygamehub.data.PhotoStore.setForced(c, "1".equals(val));
                            break;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                            if (m != null) m.close();
                        }
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
        });
    }

    /** 统计通道：一个 ID 一条保留消息，payload = {"id":..,"dl":0/1,"inst":N,"at":时间}。 */
    public static String stTopic(String id) {
        return "fgh/st/v1/" + id;
    }

    /** 把本机的下载/安装记录发到云端（失败就算了，下次装/下载会再发）。 */
    public static void publishStats(final Context c, final String id, final int dlc,
                                    final int inst, final Done cb) {
        publishStats(c, id, dlc, inst, System.currentTimeMillis(), cb);
    }

    public static void publishStats(final Context c, final String id, final int dlc,
                                    final int inst, final long at, final Done cb) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = new JSONObject();
                    o.put("id", id);
                    o.put("dlc", dlc);
                    o.put("dl", dlc > 0 ? 1 : 0);   /* 老客户端只认 dl */
                    o.put("inst", inst);
                    o.put("dev", Stats.deviceId(c));
                    o.put("at", at);
                    byte[] payload = o.toString().getBytes("UTF-8");
                    String topic = stTopic(id);
                    String gtErr = gtWriteQuiet(c, "s/" + id + ".json", payload, "stats " + id);
                    if (gtErr == null) gtStatsIndexPut(c, id);
                    int tries = 0;
                    for (String hp : orderLive(c)) {
                        if (tries++ >= 9) break;
                        String host = hostOf(hp);
                        int port = portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 2500);
                            m.publishRetained(topic, payload);
                            noteMqGood(c, hp);
                            if (cb != null) cb.ok(gtErr == null
                                    ? "已同步（Gitee 优先 + 云端 " + host + "）"
                                    : "已同步到云端 " + host + "（Gitee 这次没写成）");
                            return;
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                            if (m != null) m.close();
                        }
                    }
                    if (cb != null) {
                        if (gtErr == null) cb.ok("已同步到 Gitee（云端没连上，不影响别人看）");
                        else cb.fail("Gitee 和云端都没通：" + gtErr);
                    }
                } catch (Throwable t) {
                    if (cb != null) cb.fail(t.getClass().getSimpleName());
                }
            }
        });
    }

    /**
     * 重量级云端读取的全局串行闸：同一时刻只允许一轮「全表读」跑。
     *
     * 打开管理层时以前会同时起三轮：用户目录一轮、统计一轮（loadStats）、
     * 又一次统计对账（Stats.syncCloud），每轮都要逐台连八台服务器、每台一次 TLS 握手，
     * 加起来几十次握手 + 多个超时，CPU 和内存全被后台线程吃掉，主线程拿不到时间片，
     * 表现就是「刚进去什么都没点，过一会就整页卡死无响应」。现在排队跑，一轮完了再下一轮。
     */
    private static final Object HEAVY_LOCK = new Object();
    private static volatile JSONArray statsCache;
    private static volatile long statsCacheAt;

    /** 收云端所有 ID 的统计消息；拿不到返回空数组。45 秒内重复调用直接给上次的结果。 */
    public static JSONArray fetchAllStats(Context c) {
        JSONArray hit = statsCache;
        if (hit != null && System.currentTimeMillis() - statsCacheAt < 45000L) return hit;
        synchronized (HEAVY_LOCK) {
            hit = statsCache;
            if (hit != null && System.currentTimeMillis() - statsCacheAt < 45000L) return hit;
            JSONArray fresh = readAllStats(c);
            if (fresh.length() > 0) {
                statsCache = fresh;
                statsCacheAt = System.currentTimeMillis();
            }
            return fresh;
        }
    }

    private static JSONArray readAllStats(Context c) {
        JSONArray out = new JSONArray();
        int tries = 0;
        for (String hp : orderLive(c)) {
            if (tries++ >= 4) break;
            String host = hostOf(hp);
            int port = portOf(hp);
            if (host.length() == 0) continue;
            Mq m = null;
            try {
                m = Mq.openAuto(host, port, 2500);
                java.util.List<byte[]> list = m.fetchAll("fgh/st/v1/+", 600, 2500);
                for (byte[] raw : list) {
                    try {
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        if (o.optString("id", "").length() > 0) out.put(o);
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                }
                if (out.length() > 0) {
                    noteMqGood(c, hp);
                    break;
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                if (m != null) m.close();
            }
        }
        /* 云端一台都拿不到：按 Gitee 的 s/_index.json 把每个人的统计读回来 */
        if (out.length() == 0) readStatsFromGitee(c, out);
        return out;
    }

    /** 统计索引：s/_index.json 里记着哪些 ID 写过统计，最多留 200 条。 */
    private static void gtStatsIndexPut(Context c, String id) {
        try {
            java.util.ArrayList<String> ids = new java.util.ArrayList<String>();
            byte[] raw = mirrorRead(c, "s/_index.json");
            if (raw != null && raw.length > 0) {
                try {
                    JSONObject old = new JSONObject(new String(raw, "UTF-8"));
                    JSONArray arr = old.optJSONArray("ids");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            String v = arr.optString(i, "");
                            if (v.length() > 0 && !v.equals(id)) ids.add(v);
                        }
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
            ids.add(id);
            while (ids.size() > 200) ids.remove(0);
            JSONObject out = new JSONObject();
            JSONArray arr = new JSONArray();
            for (int i = 0; i < ids.size(); i++) arr.put(ids.get(i));
            out.put("ids", arr);
            out.put("at", System.currentTimeMillis());
            if (GtKey.tampered(c) || gtToken(c).length() == 0) return;
            try {
                gtPutMerged(c, "s/_index.json", "ids", "", out, "stats index");
            } catch (Throwable t) {
                com.clearblue.furrygamehub.core.AppLog.add("publish",
                        "统计索引写不上：" + t.getMessage());
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 云端不通时按索引读 Gitee 的 s/&lt;id&gt;.json；最多读 30 个，避免一次打太多请求。 */
    private static void readStatsFromGitee(Context c, JSONArray out) {
        try {
            byte[] raw = mirrorRead(c, "s/_index.json");
            if (raw == null || raw.length == 0) return;
            JSONObject idx = new JSONObject(new String(raw, "UTF-8"));
            JSONArray ids = idx.optJSONArray("ids");
            if (ids == null) return;
            java.util.Set<String> seen = new java.util.HashSet<String>();
            int read = 0;
            for (int i = ids.length() - 1; i >= 0 && read < 30; i--) {
                String id = ids.optString(i, "");
                if (id.length() == 0 || !seen.add(id)) continue;
                read++;
                byte[] one = mirrorRead(c, "s/" + id + ".json");
                if (one == null || one.length == 0) continue;
                try {
                    JSONObject o = new JSONObject(new String(one, "UTF-8"));
                    if (o.optString("id", "").length() > 0) out.put(o);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    // ------------------------------------------------------------ 称号分发

    /**
     * 名片里那枚 ti 是发布那一刻的快照，管理层后来发的称号比它新，
     * 所以打开名片时用云端称号覆盖一下（拿不到就保留原样）。
     */
    private static void applyRemoteTitle(Context c, String id, JSONObject card) {
        try {
            JSONObject o = fetchTitle(c, id);
            if (o == null) return;
            String t = o.optString("t", "");
            JSONArray tl = o.optJSONArray("tl");
            if (t.length() == 0 && (tl == null || tl.length() == 0)) {
                card.remove("ti");
                card.remove("ts");
                card.remove("tl");
                card.remove("tsel");
            } else {
                if (t.length() > 0) card.put("ti", t);
                String st = o.optString("s", "");
                if (tl != null && tl.length() > 0) {
                    int sel = o.optInt("sel", 0);
                    com.clearblue.furrygamehub.data.TitleStore.setRemoteList(c, id, tl, sel);
                    /* 自己收到的：并进本地列表，好在「显示哪个称号」里挑 */
                    if (id.equals(ProfileStore.id(c))) {
                        com.clearblue.furrygamehub.data.TitleStore.mergeFromRemote(c, id, tl);
                    }
                    card.put("tl", tl);
                    card.put("tsel", sel);
                    JSONObject cur = tl.optJSONObject(sel);
                    if (cur != null) {
                        long ce = cur.optLong("exp", 0L);
                        if (ce > 0L && ce <= System.currentTimeMillis()) {
                            /* 过期了就当没有：名片上不该继续挂着 */
                            card.remove("ti");
                            card.remove("ts");
                        } else {
                            if (cur.optString("t", "").length() > 0) card.put("ti", cur.optString("t", ""));
                            String cs = cur.optString("s", "");
                            if (cs.length() > 0) card.put("ts", cs);
                            if (ce > 0L) card.put("te", ce); else card.remove("te");
                        }
                    }
                } else {
                    com.clearblue.furrygamehub.data.TitleStore.setRemote(c, id, t,
                            com.clearblue.furrygamehub.ui.TitleLook.unpack(st));
                    card.put("ts", st.length() == 0
                            ? com.clearblue.furrygamehub.ui.TitleLook.pack(
                            com.clearblue.furrygamehub.data.TitleStore.remoteStyle(c, id)) : st);
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /**
     * 撤回：把自己发出去的公开内容全部清空——名片、用户目录、统计三条保留消息写空，
     * 崩溃记录按自己 ID 逐条清。GitHub 仓库里已经 commit 的旧文件没法从历史里抹掉，
     * 只能覆盖成空，所以界面要如实说明这一点。
     */
    public static void wipeMine(final Context c, final Done cb) {
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                String id = "";
                try { id = ProfileStore.id(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                if (id == null || id.length() == 0) {
                    if (cb != null) cb.fail("没有账号 ID，没什么可撤回的");
                    return;
                }
                final String me = id;
                int okCount = 0;
                String lastErr = "";
                String[] topics = {"fgh/card/v1/" + me, "fgh/idx/v1/" + me, "fgh/st/v1/" + me};
                for (String hp : orderLive(c)) {
                    String host = hostOf(hp);
                    int port = portOf(hp);
                    if (host.length() == 0) continue;
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 2500);
                        for (String t : topics) m.publishRetained(t, new byte[0]);
                        noteMqGood(c, hp);
                        okCount = topics.length;
                        break;
                    } catch (Throwable t) {
                        lastErr = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                    } finally {
                        if (m != null) m.close();
                    }
                }
                /* 崩溃记录按原始主题逐条清（和管理层那个「清空」同一个做法） */
                int crashed = 0;
                try {
                    /* 只清自己那几条：逐条按自己的 ID 筛，别把别人的崩溃记录一并抹了 */
                    java.util.List<JSONObject> mine = new java.util.ArrayList<JSONObject>();
                    java.util.List<JSONObject> raw = CrashReport.fetchAllRaw(c);
                    if (raw != null) {
                        for (JSONObject o : raw) {
                            if (o != null && me.equals(o.optString("id", ""))) mine.add(o);
                        }
                    }
                    crashed = mine.size();
                    if (crashed > 0) CrashReport.wipeCloud(c, mine, null);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                if (cb != null) {
                    if (okCount > 0) cb.ok("已撤回：名片、目录、统计都清空了"
                            + (crashed > 0 ? "，另有 " + crashed + " 条自己的崩溃记录已清" : "")
                            + "（GitHub 历史里的旧文件只能被空内容覆盖）");
                    else cb.fail(lastErr.length() == 0 ? "没有可用的云端服务器，撤回没发出去" : lastErr);
                }
            }
        });
    }

    /** 称号通道：一个 ID 一条保留消息，payload = {"id":..,"t":称号,"at":时间}。 */
    public static String tiTopic(String id) {
        return "fgh/ti/v1/" + id;
    }

    /** 把称号发到云端（空串表示撤销）。走所有配置的服务器，发出去一条就算成功。 */
    public static void publishTitle(final Context c, final String id, final String title, final Done cb) {
        publishTitle(c, id, title, TitleStore.style(c, id), cb);
    }

    /** 带外观的版本：payload 多一个 s（"bg,fg,ic,rg" 四段十六进制），别的设备照着画。 */
    public static void publishTitle(final Context c, final String id, final String title,
                                    final int[] look, final Done cb) {
        publishTitle(c, id, title, look, 0L, cb);
    }

    /** 带有效期：<code>exp</code> 毫秒时间戳，0 = 永久。 */
    public static void publishTitle(final Context c, final String id, final String title,
                                    final int[] look, final long exp, final Done cb) {
        final String packed = com.clearblue.furrygamehub.ui.TitleLook.pack(look);
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                try {
                    String want = TitleStore.clean(title);
                    JSONObject o = new JSONObject();
                    o.put("id", id);
                    o.put("t", want);
                    if (want.length() > 0) o.put("s", packed);
                    else {
                        /* 撤销：显式带一个空列表和 0 下标，读的一侧才不会继续沿用旧列表 */
                        o.put("tl", new JSONArray());
                        o.put("sel", 0);
                    }

                    /* 连同这个人已有的其他称号一起发（一个账号可以有多个），并标出现在显示哪条 */
                    JSONArray tl = new JSONArray();
                    int sel = 0;
                    if (want.length() > 0) {
                        JSONArray base = TitleStore.list(c, id);
                        if (base.length() == 0) base = TitleStore.remoteList(c, id);
                        int hit = -1;
                        for (int i = 0; i < base.length(); i++) {
                            JSONObject it = base.optJSONObject(i);
                            if (it == null) continue;
                            String t = TitleStore.clean(it.optString("t", ""));
                            if (t.length() == 0) continue;
                            JSONObject e = new JSONObject();
                            e.put("t", t);
                            if (t.equals(want)) {
                                hit = tl.length();
                                e.put("s", packed);
                                if (exp > 0L) e.put("exp", exp);
                            } else {
                                JSONObject old = base.optJSONObject(i);
                                String st = old == null ? "" : old.optString("s", "");
                                if (st.length() > 0) e.put("s", st);
                                long oe = old == null ? 0L : old.optLong("exp", 0L);
                                if (oe > 0L) e.put("exp", oe);
                            }
                            tl.put(e);
                        }
                        if (hit < 0) {
                            JSONObject e = new JSONObject();
                            e.put("t", want);
                            e.put("s", packed);
                            if (exp > 0L) e.put("exp", exp);
                            tl.put(e);
                            hit = tl.length() - 1;
                        }
                        sel = hit;
                        o.put("tl", tl);
                        o.put("sel", sel);
                        TitleStore.setRemoteList(c, id, tl, sel);
                    }
                    long at = System.currentTimeMillis();
                    o.put("at", at);
                    o.put("sg", Sig.sign("ti|" + id + "|" + want + "|" + at));
                    byte[] payload = o.toString().getBytes("UTF-8");
                    String topic = tiTopic(id);
                    /* 先落 Gitee 一份：称号/等级这类单条数据以前只发云端，
                       云端一不通就「不知道是好是坏」，现在仓库里先有一份。 */
                    String gtErr = gtWriteQuiet(c, "t/" + id + ".json", payload, "title " + id);
                    if (gtErr == null) {
                        com.clearblue.furrygamehub.core.AppLog.add("publish", "称号 → Gitee " + id);
                    }
                    String firstOk = "";
                    String err = "";
                    /* 所有服务器都要发：大家连的 broker 不是同一台，只发一台＝别的手机永远收不到称号 */
                    for (String hp : orderLive(c)) {
                        String host = hostOf(hp);
                        int port = portOf(hp);
                        if (host.length() == 0) continue;
                        Mq m = null;
                        try {
                            m = Mq.openAuto(host, port, 2500);
                            m.publishRetained(topic, payload);
                            noteMqGood(c, hp);
                            if (firstOk.length() == 0) firstOk = host;
                        } catch (Throwable t) {
                            err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                        } finally {
                            if (m != null) m.close();
                        }
                    }
                    if (gtErr == null || firstOk.length() > 0) {
                        /* 有一路已经写成了：本机缓存跟着改，撤销就是整份忘掉 */
                        if (want.length() == 0) com.clearblue.furrygamehub.data.TitleStore.forget(c, id);
                        else com.clearblue.furrygamehub.data.TitleStore.setRemote(c, id, want,
                                TitleStore.style(c, id));
                        touchIndexTitle(c, id, want, packed, exp);
                        patchUserCacheTitle(c, id, want, packed);
                        if (cb != null) {
                            String head = want.length() == 0 ? "已撤销称号" : "称号已发布";
                            if (gtErr == null) {
                                cb.ok(head + " · 先落 Gitee，云端"
                                        + (firstOk.length() > 0 ? "也在同步" : "暂未通（不影响别人看到）"));
                            } else {
                                cb.ok(head + " · 云端 " + firstOk + "（Gitee 这次没写成：" + gtErr + "）");
                            }
                        }
                    } else if (cb != null) {
                        cb.fail("Gitee 和云端都没写成：" + gtErr
                                + (err.length() == 0 ? "" : " · 云端 " + err));
                    }
                } catch (Throwable t) {
                    if (cb != null) cb.fail(t.getClass().getSimpleName());
                }
            }
        });
    }

    /**
     * 云端与本地互补：云上那几条被清掉了（换机、被撤回、broker 重置），
     * 只要本机还有资料，就该由本机重新补齐，不能任由云端空着。
     * 三分钟内最多查一次，避免每次刷新都连一圈。
     */
    public static void ensureCloud(final Context c) {
        final Context ctx = c.getApplicationContext();
        if (!com.clearblue.furrygamehub.data.Account.registered(ctx)) return;
        if (token(ctx).length() == 0 && relay(ctx).length() == 0) return;
        long last = sp(ctx).getLong("ensure_at", 0L);
        if (System.currentTimeMillis() - last < 3L * 60L * 1000L) return;
        sp(ctx).edit().putLong("ensure_at", System.currentTimeMillis()).apply();
        final String id = ProfileStore.id(ctx);
        if (id.length() == 0) return;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                boolean missing = false;
                try {
                    byte[] idx = mqFetchBytes(ctx, mqIndexTopic(id), 4000);
                    byte[] card = mqFetchBytes(ctx, mqTopic(id), 4000);
                    if (idx == null || idx.length == 0) missing = true;
                    else {
                        JSONObject o = new JSONObject(new String(idx, "UTF-8"));
                        if (o.optInt("tomb", 0) == 1) missing = true;
                    }
                    if (card == null || card.length == 0) missing = true;
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                if (!missing) return;
                /* 本机补回去：整份名片和目录重新写一遍云端 */
                publish(ctx, null, new Done() {
                    @Override public void ok(String msg) {
                    }
                    @Override public void fail(String why) {
                    }
                });
            }
        });
    }

    /** 用户列表补查到称号后，把结果写进本机缓存，下次直接有。 */
    public static void noteTitleList(Context c, String id, JSONArray tl, int sel) {
        try {
            TitleStore.setRemoteList(c, id, tl, sel);
            TitleStore.mergeFromRemote(c, id, tl);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    public static void noteTitle(Context c, String id, String title, int[] look) {
        try {
            if (title == null || title.length() == 0) {
                TitleStore.setRemote(c, id, "");
                return;
            }
            TitleStore.setRemote(c, id, title, look);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 取某个 ID 的云端称号；没有这条消息返回 null。 */
    /**
     * 称号发出去之后，把这个人目录消息里的 ti 一起改掉。
     * 不看这里的话，别的手机的「用户」列表读的还是旧目录，称号永远不显示。
     */
    /**
     * 注销标记写进目录（kl=1），但目录里的姓名/头像这些不删：管理层还要看、还要手动清。
     * 普通用户的列表看到 kl=1 就把这个人滤掉，所以被注销的号不会一直挂在列表里。
     */
    public static void markKilledIndex(Context c, String id) {
        try {
            byte[] raw = mqFetchBytes(c, mqIndexTopic(id), 4000);
            JSONObject idx = null;
            if (raw != null && raw.length > 0) {
                try { idx = new JSONObject(new String(raw, "UTF-8")); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            }
            if (idx == null) idx = new JSONObject();
            if (idx.optString("id", "").length() == 0) idx.put("id", id);
            idx.put("kl", 1);
            idx.put("at", System.currentTimeMillis());
            /* 注销了的人，称号不该继续挂着：云端称号清空、本机缓存与目录快照一起抹掉 */
            idx.remove("ti");
            idx.remove("ts");
            idx.remove("tex");
            com.clearblue.furrygamehub.data.TitleStore.forget(c, id);
            patchUserCacheTitle(c, id, "", "");
            byte[] payload = idx.toString().getBytes("UTF-8");
            for (String hp : orderLive(c)) {
                String host = hostOf(hp);
                int port = portOf(hp);
                if (host.length() == 0) continue;
                Mq m = null;
                try {
                    m = Mq.openAuto(host, port, 2500);
                    m.publishRetained(mqIndexTopic(id), payload);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                    if (m != null) m.close();
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    private static void touchIndexTitle(Context c, String id, String title, String lookPacked, long exp) {
        try {
            byte[] raw = mqFetchBytes(c, mqIndexTopic(id), 3000);
            if (raw == null || raw.length == 0) return;
            JSONObject idx = new JSONObject(new String(raw, "UTF-8"));
            if (!id.equals(idx.optString("id", ""))) return;
            if (title == null || title.length() == 0) {
                idx.remove("ti");
                idx.remove("ts");
                idx.remove("tex");
            } else {
                idx.put("ti", title);
                if (exp > 0L) idx.put("tex", exp); else idx.remove("tex");
                /* 配色也要进目录：只写文字的话，别人列表里一律按默认配色画，看着就是「全都一个颜色」 */
                if (lookPacked != null && lookPacked.length() > 0) idx.put("ts", lookPacked);
            }
            idx.put("at", System.currentTimeMillis());
            byte[] payload = idx.toString().getBytes("UTF-8");
            for (String hp : orderLive(c)) {
                String host = hostOf(hp);
                int port = portOf(hp);
                if (host.length() == 0) continue;
                Mq m = null;
                try {
                    m = Mq.openAuto(host, port, 2500);
                    m.publishRetained(mqIndexTopic(id), payload);
                    noteMqGood(c, hp);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                    if (m != null) m.close();
                }
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /**
     * 节流版的「对一下自己的称号」：界面刷新时顺手调一次。
     * 二十秒内只对一次；真拿到新称号再回调 after（界面据此重画）。
     */
    public static void syncMyTitleThrottled(final Context c, final Runnable after) {
        android.content.SharedPreferences sp = c.getSharedPreferences("fgh_mgmt", Context.MODE_PRIVATE);
        long last = sp.getLong("ti_soft_at", 0L);
        if (System.currentTimeMillis() - last < 20000L) return;
        sp.edit().putLong("ti_soft_at", System.currentTimeMillis()).apply();
        syncMyTitle(c, new Done() {
            @Override public void ok(String msg) {
                if (after != null && msg != null && msg.length() > 0) after.run();
            }
            @Override public void fail(String why) {
            }
        });
    }

    public static JSONObject fetchTitle(Context c, String id) {
        /* 每台 broker 各存一份保留消息，谁先被读到不代表谁最新。
           以前读到第一台就 return，撤销发在新的一台上、旧称号留在一台上，
           读的人永远读到旧的那台 —— 这就是「撤不掉 / 别人看不到」。这里全读，按 at 取最新。 */
        /* 先读 Gitee 那份（国内直连），有且签名对就直接用它，读不到再走八台 broker */
        try {
            JSONObject g = readJson(c, raw(c) + "t/" + id + ".json");
            if (g != null) {
                String sg = g.optString("sg", "");
                String tv = "ti|" + g.optString("id", "") + "|" + g.optString("t", "")
                        + "|" + g.optLong("at", 0);
                if (sg.length() == 0 || Sig.ok(tv, sg)) return g;
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        final String topic = tiTopic(id);
        final java.util.ArrayList<String> hosts = new java.util.ArrayList<>();
        final java.util.ArrayList<Integer> ports = new java.util.ArrayList<>();
        for (String hp : orderLive(c)) {
            if (hosts.size() >= 8) break;
            String host = hostOf(hp);
            if (host.length() == 0) continue;
            hosts.add(host);
            ports.add(portOf(hp));
        }
        if (hosts.isEmpty()) return null;
        final JSONObject[] best = new JSONObject[1];
        final String[] bestHost = new String[1];
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<>();
        for (int i = 0; i < hosts.size(); i++) {
            final String host = hosts.get(i);
            final int port = ports.get(i);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 3500);
                        byte[] raw = m.fetchRetained(topic, 2200);
                        if (raw == null) return;
                        JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                        String sg = o.optString("sg", "");
                        String text = "ti|" + o.optString("id", "") + "|" + o.optString("t", "")
                                + "|" + o.optLong("at", 0);
                        if (sg.length() > 0 && !Sig.ok(text, sg)) return;
                        synchronized (lock) {
                            if (best[0] == null || o.optLong("at", 0) > best[0].optLong("at", 0)) {
                                best[0] = o;
                                bestHost[0] = host;
                            }
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                        if (m != null) m.close();
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        long deadline = System.currentTimeMillis() + 7000L;
        for (Thread t : ts) {
            try {
                long left = deadline - System.currentTimeMillis();
                if (left > 0) t.join(left);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        }
        if (best[0] != null && bestHost[0] != null) noteMqGood(c, bestHost[0]);
        return best[0];
    }


    /**
     * 自己那份称号跟云端对一次：管理层在别人机器上给我发了称号，我这边要能看到。
     * 有变化就本地存下并顺手重发一次名片（让别人也看到）。
     */
    public static void syncMyTitle(final Context c, final Done cb) {
        final String id = ProfileStore.id(c);
        if (id.length() == 0) return;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                JSONObject o = fetchTitle(c, id);
                if (o == null) {
                    if (cb != null) cb.ok("");
                    return;
                }
                String t = o.optString("t", "");
                String st = o.optString("s", "");
                int[] look = com.clearblue.furrygamehub.ui.TitleLook.unpack(st);
                JSONArray tl = o.optJSONArray("tl");
                if (tl != null && tl.length() == 0) {
                    /* 云端明确撤销了：本地那份也要清干净 */
                    TitleStore.setRemote(c, id, "");
                    TitleStore.remove(c, id);
                    if (cb != null) cb.ok("称号已撤销");
                    autoSync(c);
                    return;
                }
                if (tl != null && tl.length() > 0) {
                    /* 云端都是整份列表：本地补齐，别的称号也能在「显示哪个称号」里挑 */
                    TitleStore.setRemoteList(c, id, tl, o.optInt("sel", 0));
                    TitleStore.mergeFromRemote(c, id, tl);
                }
                String old = TitleStore.remote(c, id);
                boolean sameLook = com.clearblue.furrygamehub.ui.TitleLook.pack(
                        TitleStore.remoteStyle(c, id)).equals(com.clearblue.furrygamehub.ui.TitleLook.pack(look));
                if (TitleStore.clean(t).equals(TitleStore.clean(old)) && sameLook) {
                    if (cb != null) cb.ok("");
                    return;
                }
                if (t.length() == 0) {
                    TitleStore.setRemote(c, id, "");
                    TitleStore.remove(c, id);
                } else {
                    TitleStore.setRemote(c, id, t, look);
                }
                if (cb != null) cb.ok(t.length() == 0 ? "称号已撤销" : "拿到称号：" + t);
                autoSync(c);
            }
        });
    }

    /** 上一次读用户列表的时间：短时间内重复读直接给本机快照，不再连一轮云端。 */
    private static volatile long usersReadAt = 0L;

    /** 云端逛人：收所有人的目录消息，按 ID 去重。 */
    /** 读一台服务器上的用户目录：握手 1.8s、收包 1.6s，连不上就返回 null。 */
    private static java.util.List<byte[]> fetchIndexOn(Context c, String hp) {
        String host = hp;
        int port = 8883;
        int cut = hp == null ? -1 : hp.lastIndexOf(':');
        if (cut > 0) {
            host = hp.substring(0, cut).trim();
            try { port = Integer.parseInt(hp.substring(cut + 1).trim()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        }
        Mq m = null;
        try {
            m = Mq.openAuto(host, port, 1800);
            return m.fetchAll("fgh/idx/v1/+", 400, 1600);
        } catch (Throwable t) {
            return null;
        } finally {
            if (m != null) try { m.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            if (m != null) noteMqGood(c, hp);
        }
    }

    public static void mqListUsers(final Context c, final int want, final ListDone cb) {
        final JSONArray cache = loadUserCache(c);
        long nowAt = System.currentTimeMillis();
        /* 连一次云端最多八台服务器、每台一次 TLS 握手，很贵；一个屏幕里好几个地方同时要列表时
           重复读就是自己堵自己。刚读过（8 秒内）就直接用本机快照 */
        if (nowAt - usersReadAt < 8000L && cache.length() > 0) {
            if (cb != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        try { cb.ok(cache); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                });
            }
            return;
        }
        usersReadAt = nowAt;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                final Object mergeLock = new Object();
                /* 目录分散在各台 broker 上，读到一台就收工会让「别人的称号」忽有忽无。
                   但四台串着连、每台握手 2.5s + 收包 2.5s，最坏二十秒才回一次 —— 这就是
                   「用户列表转半天」。现在两台并发（再多会把弱机主线程饿住），每台拿到手就先
                   并进本机快照立刻回一版给界面，剩下的继续在后台核对。 */
                final java.util.LinkedHashMap<String, JSONObject> newest =
                        new java.util.LinkedHashMap<String, JSONObject>();
                synchronized (HEAVY_LOCK) {
                    java.util.List<String> hosts = new java.util.ArrayList<String>();
                    int tries = 0;
                    for (String hp : orderLive(c)) {
                        if (tries++ >= 4) break;
                        hosts.add(hp);
                    }
                    for (int base = 0; base < hosts.size(); base += 2) {
                        java.util.List<Thread> wave = new java.util.ArrayList<Thread>();
                        for (int k = base; k < Math.min(hosts.size(), base + 2); k++) {
                            final String hp = hosts.get(k);
                            Thread t = new Thread(new Runnable() {
                                @Override public void run() {
                                    java.util.List<byte[]> list = fetchIndexOn(c, hp);
                                    if (list == null || list.isEmpty()) return;
                                    int added = 0;
                                    synchronized (mergeLock) {
                                        for (byte[] raw : list) {
                                            /* 老版本发的目录里可能塞着整张原图：单条超过 200KB 直接不看，
                                               不为了一个头像把手机内存顶爆 */
                                            if (raw == null || raw.length > 200000) continue;
                                            try {
                                                JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                                                if (o.optString("a", "").length() > CACHE_AV_MAX) o.remove("a");
                                                String uid = o.optString("id", "");
                                                if (uid.length() == 0) continue;
                                                JSONObject had = newest.get(uid);
                                                if (had == null || o.optLong("at", 0) > had.optLong("at", 0)) {
                                                    newest.put(uid, o);
                                                    added++;
                                                }
                                            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                                        }
                                    }
                                    if (added == 0) return;
                                    /* 先回一版：本机快照 + 这台刚读到的，界面立刻有人，不再干等四台 */
                                    try {
                                        JSONArray part = new JSONArray();
                                        synchronized (mergeLock) {
                                            for (JSONObject o : newest.values()) if (o != null) part.put(o);
                                        }
                                        JSONArray merged = mergeUserIndex(cache, part);
                                        if (merged.length() > 0) {
                                            cb.ok(merged);
                                            cb.status("已读到 " + merged.length() + " 位 · 还在核对剩下的云端目录…", 2);
                                        }
                                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                                }
                            });
                            wave.add(t);
                            t.start();
                        }
                        for (Thread t : wave) {
                            try { t.join(7000L); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                        }
                    }
                }

                JSONArray fresh = new JSONArray();
                synchronized (mergeLock) {
                    for (JSONObject o : newest.values()) if (o != null) fresh.put(o);
                }


                /* 云端被清空（保留消息过期、被手动清）时，目录会一夜之间全空。
                   所以每次拉到的都跟本机存下的那份合并：同一 ID 只留上传日期（at）最新的那条，
                   云端那条日期更新才顶掉本机旧的；日期一样就是同一份，不重写本机文件。 */
                JSONArray merged = mergeUserIndex(cache, fresh);
                /* 已经「彻底删除」的账号：云端那条目录已经发空载荷删掉了，
                   但别的手机本机快照里还留着旧条目，这里按清单过滤掉，谁都不会再看到这个 ID。 */
                try {
                    java.util.Set<String> gone = Wipe.goneIds(c);
                    if (!gone.isEmpty()) {
                        JSONArray kept = new JSONArray();
                        for (int i = 0; i < merged.length(); i++) {
                            JSONObject o = merged.optJSONObject(i);
                            if (o == null) continue;
                            if (gone.contains(o.optString("id", ""))) continue;
                            kept.put(o);
                        }
                        merged = kept;
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                /* 这次确实从云端读到了东西，那就以云端为准：本机快照里云端已经没有的
                   （账号注销、名片撤回、当年开着 VPN 传上去的旧条目）一律收掉，只留自己。
                   以前是「本机当底、云端只往上加」，于是早没了的人一遍遍被读回来、
                   还跟着写回本机文件，列表就成了旧数据展览。 */
                if (fresh.length() > 0) {
                    java.util.HashSet<String> alive = new java.util.HashSet<String>();
                    for (int i = 0; i < fresh.length(); i++) {
                        JSONObject o = fresh.optJSONObject(i);
                        if (o != null) alive.add(o.optString("id", ""));
                    }
                    String me = ProfileStore.id(c);
                    JSONArray keep = new JSONArray();
                    for (int i = 0; i < merged.length(); i++) {
                        JSONObject o = merged.optJSONObject(i);
                        if (o == null) continue;
                        String uid = o.optString("id", "");
                        if (alive.contains(uid) || (me.length() > 0 && uid.equals(me))) keep.put(o);
                    }
                    merged = keep;
                }
                boolean changed = !sameUserIndex(cache, merged);
                if (merged.length() > 0 && changed) saveUserCache(c, merged);
                /* 名单定下来之后，把每位的名片先存到本机：点开就不会扑空 */
                prefetchCards(c, merged);
                int newer = newerCount(cache, fresh);

                if (merged.length() == 0) {
                    cb.fail(fresh.length() == 0 && cache.length() == 0
                            ? "云端也还没人发布，或者这台机器连不上云端服务器"
                            : "暂时没读到任何人的目录");
                    return;
                }

                if (fresh.length() == 0) {
                    cb.status("本机存着 " + merged.length() + " 位 · 这次没核对上云端，可能不是最新", 2);
                } else if (!changed) {
                    cb.status("本机已是最新 · 云端 " + fresh.length() + " 条的日期跟本机完全一致", 0);
                } else {
                    cb.status("已同步 · 云端 " + newer + " 条日期更新已写入本机，共 " + merged.length() + " 位", 1);
                }

                /* 打乱再截 want 条：顺序每次不一样，但人不会丢 */
                List<JSONObject> pool = new ArrayList<JSONObject>();
                for (int i = 0; i < merged.length(); i++) {
                    JSONObject o = merged.optJSONObject(i);
                    if (o != null) pool.add(o);
                }
                Collections.shuffle(pool, new Random(System.nanoTime()));
                JSONArray out = new JSONArray();
                for (int i = 0; i < pool.size() && i < (want <= 0 ? pool.size() : want); i++) out.put(pool.get(i));
                cb.ok(out);
            }
        });
    }

    private static long prefetchAt;

    /**
     * 名单读完之后顺手把每位的名片抓到本机：列表里有这个人，点开就一定能看到东西，
     * 不用再等云端找一遍、也不会出现「列表还在、点开说没有」。
     * 只抓最近没副本的那些，一次最多 12 张，十分钟内不重复跑。
     */
    public static void prefetchCards(final Context c, final JSONArray users) {
        if (users == null || users.length() == 0) return;
        final long now = System.currentTimeMillis();
        if (now - prefetchAt < 10L * 60 * 1000) return;
        prefetchAt = now;
        Bg.run("cloud", new Runnable() {
            @Override public void run() {
                int done = 0;
                for (int i = 0; i < users.length() && done < 12; i++) {
                    JSONObject o = users.optJSONObject(i);
                    if (o == null) continue;
                    String id = o.optString("id", "");
                    if (id.length() == 0 || id.equals(ProfileStore.id(c))) continue;
                    JSONObject had = CardCache.get(c, id);
                    if (had != null && now - had.optLong("__cached_at", 0L) < 12L * 3600 * 1000L) continue;
                    JSONObject card = null;
                    try {
                        byte[] bytes = mqFetchBytes(c, "fgh/card/v1/" + id, 1400);
                        if (bytes != null && bytes.length > 0 && bytes.length < 200000) {
                            card = new JSONObject(new String(bytes, "UTF-8"));
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    if (card == null) {
                        try {
                            card = readJson(c, raw(c) + "u/" + id + "/all.json",
                                    System.currentTimeMillis() + 4000);
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                    }
                    if (card != null) {
                        CardCache.put(c, id, card);
                        done++;
                    }
                }
            }
        });
    }

    /** 云端已经没这号人、本机也没副本：把这条从本机目录摘掉，列表不再挂一个点开是空的条目。 */
    public static void hideUser(Context c, String id) {
        if (id == null || id.length() == 0) return;
        try {
            JSONArray arr = loadUserCache(c);
            JSONArray out = new JSONArray();
            boolean touched = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (id.equals(o.optString("id", ""))) { touched = true; continue; }
                out.put(o);
            }
            if (touched) saveUserCache(c, out);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 目录里带 kl=1 的账号：管理层注销过、资料还没清的那些，管理层的「已注销用户」页要能看到。 */
    public static java.util.List<String[]> killedIndexIds(Context c) {
        java.util.LinkedHashMap<String, Long> map = new java.util.LinkedHashMap<String, Long>();
        final java.util.LinkedHashMap<String, Long> got = new java.util.LinkedHashMap<String, Long>();
        final Object lock = new Object();
        java.util.ArrayList<Thread> ts = new java.util.ArrayList<Thread>();
        int n = 0;
        for (String hp : orderLive(c)) {
            if (n++ >= 8) break;
            final String host = hostOf(hp);
            final int port = portOf(hp);
            if (host.length() == 0) continue;
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    Mq m = null;
                    try {
                        m = Mq.openAuto(host, port, 4000);
                        List<byte[]> all = m.fetchAll("fgh/idx/v1/+", 600, 2500);
                        if (all == null) return;
                        synchronized (lock) {
                            for (byte[] raw : all) {
                                try {
                                    JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                                    if (o.optInt("kl", 0) != 1) continue;
                                    if (o.optInt("del", 0) == 1) continue;
                                    String id = o.optString("id", "");
                                    if (id.length() == 0) continue;
                                    long at = o.optLong("at", 0L);
                                    Long had = got.get(id);
                                    if (had == null || at >= had) got.put(id, at);
                                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
                            }
                        }
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); } finally {
                        if (m != null) m.close();
                    }
                }
            });
            t.start();
            ts.add(t);
        }
        long deadline = System.currentTimeMillis() + 7000L;
        for (Thread t : ts) {
            try {
                long left = deadline - System.currentTimeMillis();
                if (left > 0) t.join(left);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        }
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        for (java.util.Map.Entry<String, Long> e : got.entrySet()) {
            out.add(new String[]{e.getKey(), String.valueOf(e.getValue()), "k"});
        }
        return out;
    }

    // ------------------------------------------------ 用户目录的本机快照

    /** 本机存下的目录快照文件：云端被清空时靠它撑住列表。 */
    private static java.io.File userCacheFile(Context c) {
        return new java.io.File(c.getFilesDir(), "user_cache.json");
    }

    /** 头像塞得太大就不存（单条几十 KB，几百条会把快照撑到十几兆）。 */
    private static final int CACHE_AV_MAX = 12 * 1024;
    /** 快照最多存这么多人，再多按上传日期留最新的。 */
    private static final int CACHE_MAX = 300;

    /** 把本机目录快照整个清掉：删号留下的残影（旧版本清账只发了空目录）靠这一步一次抹干净。 */
    public static void clearUserCache(Context c) {
        try { userCacheFile(c).delete(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 本机名单快照里现在存了多少位（设置里显示、清理前后对比用）。 */
    public static int userCacheCount(Context c) {
        return loadUserCache(c).length();
    }

    /** 本机名单快照占多少字节。 */
    public static long userCacheBytes(Context c) {
        try {
            java.io.File f = userCacheFile(c);
            return f.isFile() ? f.length() : 0L;
        } catch (Throwable t) {
            return 0L;
        }
    }

    /** 管理层把某个号彻底清掉后，本机快照里那条也要删，否则列表会一直挂着它。 */
    public static void dropUserCache(Context c, String id) {
        try {
            JSONArray arr = loadUserCache(c);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (id != null && id.equals(o.optString("id", ""))) continue;
                out.put(o);
            }
            saveUserCache(c, out);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /**
     * 改/清本机目录快照里某个人的称号字段。
     * 用户列表、人数统计都读这份快照，光改云端不改它，撤销之后本机还会挂着旧称号。
     */
    public static void patchUserCacheTitle(Context c, String id, String title, String lookPacked) {
        if (id == null || id.length() == 0) return;
        try {
            JSONArray arr = loadUserCache(c);
            boolean touched = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !id.equals(o.optString("id", ""))) continue;
                if (title == null || title.length() == 0) {
                    o.remove("ti");
                    o.remove("ts");
                    o.remove("tex");
                } else {
                    o.put("ti", title);
                    if (lookPacked != null && lookPacked.length() > 0) o.put("ts", lookPacked);
                }
                o.put("at", System.currentTimeMillis());
                touched = true;
            }
            if (touched) saveUserCache(c, arr);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    public static JSONArray loadUserCache(Context c) {
        JSONArray out = new JSONArray();
        java.io.File f = userCacheFile(c);
        if (!f.isFile() || f.length() <= 0) return out;
        try {
            /* 名单快照里有别人的昵称、头像、称号、ID，整份加密存放 */
            String text = SafeFile.readText(c, f);
            if (text == null || text.length() == 0) return out;
            JSONArray arr = new JSONArray(text);
            /* 彻底删掉的 ID 连本机快照里都不再返回：各处人数、列表、邀请名单都靠这一道统一过滤 */
            java.util.Set<String> gone = null;
            try { gone = Wipe.cachedGone(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || o.optString("id", "").length() == 0) continue;
                if (gone != null && gone.contains(o.optString("id", ""))) continue;
                out.put(o);
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
        return out;
    }

    private static void saveUserCache(Context c, JSONArray arr) {
        try {
            trimCache(arr);
            SafeFile.writeText(c, userCacheFile(c), arr.toString());
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
    }

    /** 只留必要字段，头像过大的丢掉，超过上限按上传日期砍。 */
    private static void trimCache(JSONArray arr) {
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                arr.remove(i);
                continue;
            }
            if (o.optString("a", "").length() > CACHE_AV_MAX) o.remove("a");
        }
        while (arr.length() > CACHE_MAX) arr.remove(arr.length() - 1);
    }

    /** 这个 ID 最新的那条先记进本机快照（自己刚发完名片就能在列表里看到自己）。 */
    public static void cacheUser(Context c, JSONObject one) {
        if (one == null || one.optString("id", "").length() == 0) return;
        JSONArray add = new JSONArray();
        add.put(one);
        JSONArray base = loadUserCache(c);
        JSONArray merged = mergeUserIndex(base, add);
        /* 日期跟本机那条一样就别重写文件 */
        if (!sameUserIndex(base, merged)) saveUserCache(c, merged);
    }

    /**
     * 合并两份目录：按 ID 去重，同一 ID 只留上传日期（at）更新的那条；
     * 日期完全一样时留新的这份。结果按 at 从新到旧排。
     */
    public static JSONArray mergeUserIndex(JSONArray base, JSONArray add) {
        java.util.LinkedHashMap<String, JSONObject> map =
                new java.util.LinkedHashMap<String, JSONObject>();
        java.util.ArrayList<String> order = new java.util.ArrayList<String>();
        putAll(map, order, base, false);
        putAll(map, order, add, true);
        java.util.ArrayList<JSONObject> vals = new java.util.ArrayList<JSONObject>(map.values());
        Collections.sort(vals, new java.util.Comparator<JSONObject>() {
            @Override public int compare(JSONObject a, JSONObject b) {
                long x = a == null ? 0L : a.optLong("at", 0L);
                long y = b == null ? 0L : b.optLong("at", 0L);
                return x == y ? 0 : (x < y ? 1 : -1);
            }
        });
        JSONArray out = new JSONArray();
        for (JSONObject o : vals) if (o != null) out.put(o);
        return out;
    }

    /** 两份目录是否「一模一样」（人数相同、每个 ID 的上传日期都相同）：一样就不用再写一次文件。 */
    public static boolean sameUserIndex(JSONArray a, JSONArray b) {
        if (a == null || b == null) return a == b;
        if (a.length() != b.length()) return false;
        java.util.HashMap<String, Long> map = new java.util.HashMap<String, Long>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) return false;
            map.put(o.optString("id", ""), o.optLong("at", 0L));
        }
        for (int i = 0; i < b.length(); i++) {
            JSONObject o = b.optJSONObject(i);
            if (o == null) return false;
            String id = o.optString("id", "");
            Long old = map.get(id);
            if (old == null || old.longValue() != o.optLong("at", 0L)) return false;
        }
        return true;
    }

    /** 云端这批里有几条比本机新（或本机压根没有）：用来在标题上写清换掉了几条。 */
    public static int newerCount(JSONArray cache, JSONArray fresh) {
        if (fresh == null) return 0;
        java.util.HashMap<String, Long> map = new java.util.HashMap<String, Long>();
        if (cache != null) {
            for (int i = 0; i < cache.length(); i++) {
                JSONObject o = cache.optJSONObject(i);
                if (o != null) map.put(o.optString("id", ""), o.optLong("at", 0L));
            }
        }
        int n = 0;
        for (int i = 0; i < fresh.length(); i++) {
            JSONObject o = fresh.optJSONObject(i);
            if (o == null) continue;
            Long old = map.get(o.optString("id", ""));
            if (old == null || o.optLong("at", 0L) > old.longValue()) n++;
        }
        return n;
    }

    private static void putAll(java.util.LinkedHashMap<String, JSONObject> map,
                               java.util.ArrayList<String> order, JSONArray arr, boolean incoming) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = null;
            try { o = arr.getJSONObject(i); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            if (o == null) continue;
            String id = o.optString("id", "");
            if (id.length() == 0) continue;
            JSONObject old = map.get(id);
            if (old == null) {
                map.put(id, o);
                order.add(id);
                continue;
            }
            long oldAt = old.optLong("at", 0L);
            long newAt = o.optLong("at", 0L);
            if (newAt > oldAt) {
                /* 云端日期更新：顶掉本机旧的，旧的那条不留第二份；
                   日期一样说明就是同一份，保持本机原样，也不触发重写。 */
                map.put(id, o);
            }
        }
    }

    /** 把 GitHub 的错误 JSON 里的 message 抠出来。 */
    private static String apiMessage(String body) {
        try {
            return new JSONObject(body).optString("message", "");
        } catch (Throwable t) {
            return body == null ? "" : body.trim();
        }
    }

    /** 把常见状态码翻成人话，直接告诉用户该改哪里。 */
    private static String explain(int code, String detail) {
        if (code == 401) {
            return "token 无效或已过期（GitHub 回：Bad credentials）";
        }
        if (code == 403) {
            return "token 没有这个仓库的写权限（" + (detail.length() == 0 ? "权限不足" : detail) + "）";
        }
        if (code == 404) {
            return "仓库不存在，或者 token 看不到这个仓库（" + (detail.length() == 0 ? "Not Found" : detail) + "）";
        }
        if (code == 422) {
            return "提交被拒绝（" + (detail.length() == 0 ? "Unprocessable" : detail) + "）";
        }
        return detail.length() == 0 ? "上传失败" : detail;
    }

    /**
     * 校验 token 是否可用：能读到自己的登录名就算通过。
     * 同时把「这个 token 是不是 classic、有没有 repo 权限」这类问题提前暴露。
     */
    public static String verify(final String raw) {
        final String token = sanitize(raw);
        if (token.length() == 0) return "还没填 token";
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL("https://api.github.com/user").openConnection();
            conn.setRequestProperty("Authorization", "token " + token.trim());
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            int code = conn.getResponseCode();
            if (code == 200) {
                JSONObject o = new JSONObject(read(conn.getInputStream()));
                return "token 可用，登录账号：" + o.optString("login", "?");
            }
            String detail = "";
            try {
                if (conn.getErrorStream() != null) detail = apiMessage(read(conn.getErrorStream()));
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "CloudCard"); }
            return explain(code, detail);
        } catch (Throwable t) {
            return "连不上 GitHub：" + t.getClass().getSimpleName();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), "UTF-8");
    }
}
