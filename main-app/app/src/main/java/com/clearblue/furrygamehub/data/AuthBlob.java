package com.clearblue.furrygamehub.data;

import android.util.Base64;

import org.json.JSONObject;

import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 注册凭据上传前的五层封装：名片里那段 auth 不再出现盐和哈希原文。
 *
 * 上传的东西（Gitee 公开仓库，谁都能读，所以必须默认「对手手里有文件」）：
 *   {"v":3,"a":"pbkdf2+hmac+aesgcm+xor+hmac","b":"<base64(magic|ver|tag16|body)>"}
 *
 * 五层：
 *  ① 密码本身从不出现：进来的 h 已经是 PBKDF2-HMAC-SHA256（60000 轮，盐每账号一份，
 *     密钥材料里还混了 PEPPER|ID）的单向结果；拿到它也反推不回密码，也没有现成哈希表。
 *  ② 与 ID 焊死：再用 HMAC-SHA256(密钥 = 由 ID 派生) 对整段明文做摘要，取前 16 字节放最前面，
 *     整段凭据搬到别的 ID 上立刻验不过。
 *  ③ 整体加密：AES-256-GCM，密钥 = SHA-256("FGH|auth3|" + ID)。盐在明文里，但不参与密钥，
 *     所以换机登录只要知道 ID 就能解。
 *  ④ 混淆：先用 HMAC 派生的流做 XOR，再按固定表置换字节，打散 GCM 密文的样子。
 *  ⑤ 完整性：对前四层结果 + ID 再做 HMAC-SHA256，取前 16 字节写进头；改一个字节即失效。
 *
 * 兼容：老名片里是明文 {"v":2,"s":…,"h":…}，照旧能读；登录成功后本机会按新格式重发一次。
 */
public final class AuthBlob {

    private static final byte[] MAGIC = {'F', 'A', 'U', '3'};
    private static final byte VERSION = 1;
    private static final int TAG = 16;

    private AuthBlob() {}

    /** 把「盐 + 已单向的哈希」封成可上传的一段。失败返回 null（调用方退回老格式）。 */
    public static JSONObject pack(String id, String salt, String hash) {
        if (id == null || id.length() == 0 || hash == null || hash.length() == 0) return null;
        String s = salt == null ? "" : salt;
        try {
            JSONObject inner = new JSONObject();
            inner.put("id", id);
            inner.put("s", s);
            inner.put("h", hash);
            inner.put("at", System.currentTimeMillis());
            byte[] plain = inner.toString().getBytes("UTF-8");

            byte[] key = aesKey(id);

            /* ② 摘要头 + 明文：搬到别的 ID 上验不过 */
            byte[] bind = mac(key, plain);
            byte[] body = new byte[TAG + plain.length];
            System.arraycopy(bind, 0, body, 0, TAG);
            System.arraycopy(plain, 0, body, TAG, plain.length);

            /* ③ AES-256-GCM 整体加密 */
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cp = Cipher.getInstance("AES/GCM/NoPadding");
            cp.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] sealed = cp.doFinal(body);

            /* ④ 混淆 */
            byte[] mixed = new byte[12 + sealed.length];
            System.arraycopy(iv, 0, mixed, 0, 12);
            System.arraycopy(sealed, 0, mixed, 12, sealed.length);
            byte[] stream = mac(key, "xor4".getBytes("UTF-8"));
            xor(mixed, stream);
            permute(mixed);

            /* ⑤ 完整性头 */
            byte[] tag = mac(key, concat(("auth5|" + id + "|").getBytes("UTF-8"), mixed));
            byte[] out = new byte[4 + 1 + TAG + mixed.length];
            System.arraycopy(MAGIC, 0, out, 0, 4);
            out[4] = VERSION;
            System.arraycopy(tag, 0, out, 5, TAG);
            System.arraycopy(mixed, 0, out, 5 + TAG, mixed.length);

            JSONObject o = new JSONObject();
            o.put("v", 3);
            o.put("a", "pbkdf2+hmac+aesgcm+xor+hmac");
            o.put("b", Base64.encodeToString(out, Base64.NO_WRAP));
            return o;
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.AppLog.add("auth", "凭据封装失败：" + t.getMessage());
            return null;
        }
    }

    /**
     * 从名片里的 auth 段读回 {盐, 哈希}；解不开 / 被改过返回 null。
     * v3 走五层，v2 明文原样返回。
     */
    public static String[] unpack(String id, JSONObject auth) {
        if (auth == null || id == null || id.length() == 0) return null;
        String b = auth.optString("b", "");
        if (auth.optInt("v", 0) >= 3 || b.length() > 0) return decode(id, b);
        String s = auth.optString("s", "");
        String h = auth.optString("h", "");
        if (h.length() == 0) return null;
        return new String[]{s, h};
    }

    private static String[] decode(String id, String b64) {
        if (b64 == null || b64.length() == 0) return null;
        try {
            byte[] all = Base64.decode(b64, Base64.NO_WRAP);
            if (all.length < 5 + TAG + 12 + TAG) return null;
            for (int i = 0; i < 4; i++) if (all[i] != MAGIC[i]) return null;
            if (all[4] != VERSION) return null;
            byte[] key = aesKey(id);

            byte[] tag = new byte[TAG];
            System.arraycopy(all, 5, tag, 0, TAG);
            byte[] mixed = new byte[all.length - 5 - TAG];
            System.arraycopy(all, 5 + TAG, mixed, 0, mixed.length);

            /* ⑤ 先验完整性：头不对就当没这份凭据，不去猜 */
            byte[] want = mac(key, concat(("auth5|" + id + "|").getBytes("UTF-8"), mixed));
            for (int i = 0; i < TAG; i++) if (want[i] != tag[i]) return null;

            /* ④ 反混淆 */
            unpermute(mixed);
            xor(mixed, mac(key, "xor4".getBytes("UTF-8")));

            byte[] iv = new byte[12];
            System.arraycopy(mixed, 0, iv, 0, 12);
            byte[] ct = new byte[mixed.length - 12];
            System.arraycopy(mixed, 12, ct, 0, ct.length);

            /* ③ 解密 */
            Cipher cp = Cipher.getInstance("AES/GCM/NoPadding");
            cp.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] body = cp.doFinal(ct);
            if (body.length <= TAG) return null;

            /* ② 验 ID 绑定 */
            byte[] plain = new byte[body.length - TAG];
            System.arraycopy(body, TAG, plain, 0, plain.length);
            byte[] bind = mac(key, plain);
            for (int i = 0; i < TAG; i++) if (bind[i] != body[i]) return null;

            JSONObject inner = new JSONObject(new String(plain, "UTF-8"));
            if (!id.equals(inner.optString("id", ""))) return null;
            return new String[]{inner.optString("s", ""), inner.optString("h", "")};
        } catch (Throwable t) {
            return null;
        }
    }

    /* ------------------------------------------------------------ 基础件 */

    private static byte[] aesKey(String id) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return md.digest(("FGH|auth3|" + id).getBytes("UTF-8"));
    }

    private static byte[] mac(byte[] key, byte[] data) throws Exception {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(key, "HmacSHA256"));
        return m.doFinal(data);
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static void xor(byte[] data, byte[] key) {
        for (int i = 0; i < data.length; i++) data[i] ^= key[i % key.length];
    }

    /**
     * 固定置换（洗牌）：前一半和后一半对插，长度是奇数时最后那一个原地不动。
     * 这是严格的一一对应，反变换 {@link #unpermute(byte[])} 能原样还原。
     */
    private static void permute(byte[] d) {
        int n = d.length;
        if (n < 2) return;
        int half = n / 2;
        byte[] t = new byte[n];
        int k = 0;
        for (int i = 0; i < half; i++) {
            t[k++] = d[i];
            t[k++] = d[n - half + i];
        }
        if (k < n) t[k] = d[half];   /* 奇数长度中间那个 */
        System.arraycopy(t, 0, d, 0, n);
    }

    private static void unpermute(byte[] d) {
        int n = d.length;
        if (n < 2) return;
        int half = n / 2;
        byte[] t = new byte[n];
        int k = 0;
        for (int i = 0; i < half; i++) {
            t[i] = d[k++];
            t[n - half + i] = d[k++];
        }
        if (k < n) t[half] = d[k];
        System.arraycopy(t, 0, d, 0, n);
    }
}
