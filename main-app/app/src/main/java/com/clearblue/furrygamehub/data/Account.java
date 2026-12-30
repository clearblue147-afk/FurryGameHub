package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 账号与密码。
 *
 * 三件事：
 * 1）本机有没有「注册过」，注册过的才允许往云上传内容；没注册只管本地编辑，一个字节都不上云。
 * 2）密码是两层加密后存的：第一层 800 轮加盐 SHA-256（抹掉明文也让单次哈希表查不出来），
 *    第二层用「账号 ID 当密钥」再做 HMAC-SHA-256，把哈希和这个 ID 绑死。
 *    所以别人拿到存下来的那串，既反推不出密码，也没法搬到别的 ID 上用。
 * 3）换手机/重装之后按「ID + 密码」登录：ID 在云端没有名片就是「ID 错误」，
 *    有名片但哈希对不上就是「密码错误」。
 */
public final class Account {

    private static final String PREF = "fgh_acct";
    private static final String KEY_LIST = "list";     /* [{"id","s","h","n","at"}] */
    private static final String KEY_CUR = "cur";
    private static final String PEPPER = "fgh-auth-v2";
    private static final int ROUNDS = 800;
    /** 新算法的迭代次数（PBKDF2-HMAC-SHA256，32 字节输出）。 */
    private static final int PBKDF2_ROUNDS = 60000;
    /** 新哈希的前缀：带前缀的是新算法，不带前缀的是旧算法（只为让老密码还能登进来一次）。 */
    private static final String NEW_PREFIX = "p2:";

    private Account() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------ 加解密

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) {
            int v = x & 0xff;
            if (v < 16) s.append('0');
            s.append(Integer.toHexString(v));
        }
        return s.toString();
    }

    private static byte[] sha(byte[] in) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(in);
        } catch (Throwable t) {
            return new byte[32];
        }
    }

    /** 新账号用的随机盐。 */
    public static String salt() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return hex(b);
    }

    /**
     * 两层加密：加盐反复 SHA-256 → 再用「PEPPER|ID」当密钥 HMAC-SHA-256。
     * 同一个密码换 ID 或换盐就得到完全不同的结果。
     */
    public static String hash(String id, String pw, String salt) {
        try {
            byte[] saltB = salt.getBytes("UTF-8");
            byte[] cur = new byte[saltB.length + pw.getBytes("UTF-8").length];
            System.arraycopy(saltB, 0, cur, 0, saltB.length);
            System.arraycopy(pw.getBytes("UTF-8"), 0, cur, saltB.length, pw.getBytes("UTF-8").length);
            byte[] d = sha(cur);
            for (int i = 0; i < ROUNDS; i++) {
                byte[] mix = new byte[d.length + saltB.length];
                System.arraycopy(d, 0, mix, 0, d.length);
                System.arraycopy(saltB, 0, mix, d.length, saltB.length);
                d = sha(mix);
            }
            String first = hex(d);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec((PEPPER + "|" + id).getBytes("UTF-8"), "HmacSHA256"));
            return hex(mac.doFinal(first.getBytes("UTF-8")));
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * 新算法：PBKDF2-HMAC-SHA256，盐单独存，密钥材料仍是「PEPPER|ID」。
     * 结果带 p2: 前缀，读的时候一眼能看出该用哪套验。
     */
    public static String hashV2(String id, String pw, String salt) {
        try {
            javax.crypto.SecretKeyFactory f =
                    javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(
                    (pw == null ? "" : pw).toCharArray(),
                    (PEPPER + "|" + id + "|" + salt).getBytes("UTF-8"), PBKDF2_ROUNDS, 256);
            byte[] d = f.generateSecret(spec).getEncoded();
            return NEW_PREFIX + hex(d);
        } catch (Throwable t) {
            return "";
        }
    }

    /** 存着的这段哈希是不是新算法的。 */
    public static boolean isNew(String h) {
        return h != null && h.startsWith(NEW_PREFIX);
    }

    /** 按存着的那段自己判断该用哪套算法验：新哈希用 PBKDF2，旧哈希用老的两层 SHA。 */
    public static boolean matches(String id, String pw, String salt, String stored) {
        if (stored == null || stored.length() == 0) return false;
        if (isNew(stored)) {
            String want = hashV2(id, pw, salt);
            return want.length() > 0 && want.equals(stored);
        }
        String want = hash(id, pw, salt);
        return want.length() > 0 && want.equals(stored);
    }

    // ------------------------------------------------------------ 账号表

    private static JSONArray list(Context c) {
        try {
            return new JSONArray(sp(c).getString(KEY_LIST, "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    private static void save(Context c, JSONArray a) {
        sp(c).edit().putString(KEY_LIST, a.toString()).apply();
    }

    /** 这个 ID 在本机有没有设过密码。 */
    public static JSONObject entry(Context c, String id) {
        JSONArray a = list(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    /** 本机当前这个 ID 是否已注册（注册过的才允许上传）。 */
    public static boolean registered(Context c) {
        String id = ProfileStore.id(c);
        if (id.length() == 0) return false;
        if (!id.equals(sp(c).getString(KEY_CUR, ""))) return false;
        JSONObject o = entry(c, id);
        return o != null && o.optString("h").length() > 0;
    }

    public static boolean hasPassword(Context c, String id) {
        JSONObject o = entry(c, id);
        return o != null && o.optString("h").length() > 0;
    }

    /** 本机这个 ID 是否曾经上传过内容（用来区分「补密码」和「新注册」）。按 ID 分开记，别串到别的账号头上。 */
    public static boolean everUploaded(Context c) {
        String id = ProfileStore.id(c);
        if (id.length() == 0) return false;
        SharedPreferences p = sp(c);
        if (p.contains("ever_up|" + id)) return p.getBoolean("ever_up|" + id, false);
        /* 老版本只有一个全局标记：只认给「旧资料真正的主人」，别拿它套到新账号上 */
        if (id.equals(ProfileStore.owner(c))) {
            return CloudCard.legacyAutoState(c).length() > 0 || p.getBoolean("ever_up", false);
        }
        return false;
    }

    public static void markUploaded(Context c) {
        String id = ProfileStore.id(c);
        sp(c).edit().putBoolean(id.length() == 0 ? "ever_up" : "ever_up|" + id, true).apply();
    }

    public static String savedHash(Context c, String id) {
        JSONObject o = entry(c, id);
        return o == null ? "" : o.optString("h");
    }

    public static String savedSalt(Context c, String id) {
        JSONObject o = entry(c, id);
        return o == null ? "" : o.optString("s");
    }

    /** 写入/更新一条账号（盐 + 双层哈希），并把当前身份切成它。 */
    private static void put(Context c, String id, String salt, String hash, String name) {
        JSONArray a = list(c);
        boolean done = false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) {
                try {
                    o.put("s", salt);
                    o.put("h", hash);
                    if (name != null && name.length() > 0) o.put("n", name);
                    /* at 会被「补密码 / 改密码 / 改名 / 切换」反复刷新，只能当「最近用过」；
                       建号时间单独存 cre，判断「老账号是谁」必须看它，否则谁刚登录谁就成了最新的。 */
                    if (!o.has("cre")) o.put("cre", o.optLong("at", System.currentTimeMillis()));
                    o.put("at", System.currentTimeMillis());
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Account"); }
                done = true;
                break;
            }
        }
        if (!done) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", id);
                o.put("s", salt);
                o.put("h", hash);
                o.put("n", name == null ? id : name);
                o.put("at", System.currentTimeMillis());
                o.put("cre", System.currentTimeMillis());
                a.put(o);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Account"); }
        }
        save(c, a);
        sp(c).edit().putString(KEY_CUR, id).apply();
    }

    /** 注册/补密码：同一个入口，有旧密码的算「补上」。 */
    public static void setPassword(Context c, String id, String pw) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.ACCOUNT);
        setPassword(c, id, pw, ProfileStore.name(c));
    }

    /**
     * 新账号注册用：显示名就是新 ID，别把老账号的名字带过去。
     *
     * 首次注册送 5 点经验（跟一次签到一样多），同时把「今天」记成已签到：
     * 注册当天不能再签，第二天才开始正常签到。
     */
    public static void setPassword(Context c, String id, String pw, String name) {
        boolean existed = hasPassword(c, id);
        String s = salt();
        String nh = hashV2(id, pw, s);
        if (nh.length() == 0) nh = hash(id, pw, s);
        put(c, id, s, nh, name);
        if (!existed) {
            try {
                /* sign() 会 +5 并把今天标成已签到，一举两得 */
                Xp.sign(c, id, "注册奖励");
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Account"); }
        }
    }

    public static boolean verify(Context c, String id, String pw) {
        String h = savedHash(c, id);
        String s = savedSalt(c, id);
        if (h.length() == 0) return false;
        if (!matches(id, pw, s, h)) return false;
        /* 旧算法验通过就顺手换成新算法：下次登进来直接用新哈希，旧算法代码不再被用到 */
        if (!isNew(h)) {
            String up = hashV2(id, pw, s);
            if (up.length() > 0) {
                put(c, id, s, up, ProfileStore.name(c));
                try { com.clearblue.furrygamehub.data.CloudCard.autoSync(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Account"); }
            }
        }
        return true;
    }

    /** 用本机存着的账号登录（断网也能用）。 */
    public static boolean loginLocal(Context c, String id, String pw) {
        if (!verify(c, id, pw)) return false;
        ProfileStore.setId(c, id);
        sp(c).edit().putString(KEY_CUR, id).apply();
        return true;
    }

    /** 把身份切到这个已在本机注册过的 ID。 */
    public static void activate(Context c, String id) {
        ProfileStore.setId(c, id);
        sp(c).edit().putString(KEY_CUR, id).apply();
    }

    // ------------------------------------------------------------ 尝试次数限制

    private static final int MAX_FAIL = 5;
    private static final long FAIL_WINDOW = 10 * 60 * 1000L;

    /** 十分钟内错到 5 次就先按住，别让人拿本机慢慢试。 */
    public static boolean blocked(Context c, String id) {
        long at = sp(c).getLong("f_at_" + id, 0L);
        int n = sp(c).getInt("f_n_" + id, 0);
        if (at <= 0L || n < MAX_FAIL) return false;
        return System.currentTimeMillis() - at < FAIL_WINDOW;
    }

    public static void noteFail(Context c, String id) {
        SharedPreferences p = sp(c);
        long at = p.getLong("f_at_" + id, 0L);
        int n = p.getInt("f_n_" + id, 0);
        /* 上一轮早就过窗口了还没重置计数的话，这一笔就从 1 重新算，
           否则停手十分钟后随便敲错一个字又被按住十分钟。 */
        if (at <= 0L || System.currentTimeMillis() - at > FAIL_WINDOW) n = 0;
        n = n + 1;
        sp(c).edit().putInt("f_n_" + id, n)
                .putLong("f_at_" + id, System.currentTimeMillis()).apply();
    }

    public static void resetFail(Context c, String id) {
        sp(c).edit().remove("f_n_" + id).remove("f_at_" + id).apply();
    }

    /** 登出：身份不再算已注册，从此不再上传；本地资料和账号表都留着，随时能再登回来。 */
    public static void logout(Context c) {
        sp(c).edit().putString(KEY_CUR, "").apply();
    }

    public static JSONArray all(Context c) {
        return list(c);
    }

    public static void remove(Context c, String id) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.ACCOUNT);
        JSONArray a = list(c);
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && !id.equals(o.optString("id"))) out.put(o);
        }
        save(c, out);
        if (id.equals(sp(c).getString(KEY_CUR, ""))) sp(c).edit().putString(KEY_CUR, "").apply();
    }

    // ------------------------------------------------------------ 云端登录

    public interface Login {
        /** 登录成功。 */
        void ok(String id, String name);

        /** why = "id"（没有这个 ID）/ "nopw"（这个 ID 还没设密码）/ "pw"（密码错误）/ 其它＝网络错误原文。 */
        void fail(String why, String detail);
    }

    /**
     * 重装/换机后登录：按 ID 去云端拿名片，先看有没有这个人，再核密码。
     * 拿不到名片就是 ID 错误；名片里的哈希对不上就是密码错误。
     */
    public static void loginRemote(final Context c, final String id, final String pw, final Login cb) {
        final String clean = ProfileStore.clean(id, 32).replace(" ", "");
        if (clean.length() == 0) {
            cb.fail("id", "");
            return;
        }
        CloudCard.loadAuth(c, clean, new CloudCard.Load() {
            @Override public void ok(JSONObject card) {
                JSONObject auth = card.optJSONObject("auth");
                /* v3 是五层封装过的，解出来才是盐和哈希；v2 是老的明文格式 */
                String[] got = AuthBlob.unpack(clean, auth);
                String h = got == null ? "" : got[1];
                String s = got == null ? "" : got[0];
                if (got == null && auth != null && auth.optString("b", "").length() > 0) {
                    /* v3 凭据在，但五层校验没过：文件被改过或不完整，别再让人以为「没设密码」 */
                    cb.fail("bad", "");
                    return;
                }
                if (h.length() == 0) {
                    /* 这个 ID 在云端有，但还没设过密码：让他在本机补一个，补完就能登录 */
                    cb.fail("nopw", "");
                    return;
                }
                if (!matches(clean, pw, s, h)) {
                    cb.fail("pw", "");
                    return;
                }
                String name = card.optString("name", clean);
                String store = h;
                if (!isNew(h)) {
                    /* 云端还是旧哈希：这次登录已经验过了，换成本机的那个拼法重算一份新的存起来 */
                    String up = hashV2(clean, pw, s);
                    if (up.length() > 0) store = up;
                }
                put(c, clean, s, store, name);
                ProfileStore.setId(c, clean);
                if (ProfileStore.name(c).equals(clean)) ProfileStore.setName(c, name);
                cb.ok(clean, name);
            }

            @Override public void fail(String msg) {
                if (msg != null && msg.contains("没有这个 ID")) cb.fail("id", msg);
                else cb.fail("net", msg == null ? "" : msg);
            }
        });
    }

    /** 名称改了之后同步到账号表，切换列表才显示得出名字。 */
    public static void syncName(Context c) {
        String id = ProfileStore.id(c);
        if (!registered(c)) return;
        JSONArray a = list(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) {
                try {
                    o.put("n", ProfileStore.name(c));
                    o.put("at", System.currentTimeMillis());
                    if (!o.has("cre")) o.put("cre", o.optLong("at", System.currentTimeMillis()));
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Account"); }
                save(c, a);
                return;
            }
        }
    }

    /**
     * 名片里要带的那一小段：盐 + 哈希，五层封装后才上传（见 {@link AuthBlob}）。
     *
     * 上传的仓库是公开的，谁都能读，所以绝不能出现明文 s/h：
     * ① 密码只会以 PBKDF2 单向结果出现；② 与 ID 焊死；③ AES-256-GCM 加密；
     * ④ XOR + 洗牌混淆；⑤ 整体 HMAC 校验，被改一个字节就当作无效凭据。
     * 封装失败（极少数机型）才退回老的明文格式，保证还能登录。
     */
    public static JSONObject authJson(Context c) {
        if (!registered(c)) return null;
        String id = ProfileStore.id(c);
        String salt = savedSalt(c, id);
        String hash = savedHash(c, id);
        JSONObject packed = AuthBlob.pack(id, salt, hash);
        if (packed != null) return packed;
        try {
            JSONObject o = new JSONObject();
            o.put("v", 2);
            o.put("s", salt);
            o.put("h", hash);
            return o;
        } catch (Throwable t) {
            return null;
        }
    }
}
