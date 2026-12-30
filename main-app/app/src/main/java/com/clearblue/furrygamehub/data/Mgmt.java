package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.MessageDigest;
import javax.crypto.spec.SecretKeySpec;

/**
 * 管理层开关与激活文件解析。
 *
 * 激活文件是「二层 AES-256-GCM」：第一层结果是一段 base64，再拿另一把钥匙包一层。
 * 两把钥匙都由固定字符串 SHA-256 派生、直接编进软件里，文件本身不含任何明文密钥；
 * 解出来的明文是 {@code FGH_MGMT|1|KEY=MGMT-xxxx-...}，KEY 那一段就是这台的激活密钥，
 * 激活后写进 pref，之后不再要文件。
 */
public final class Mgmt {

    private static final String PREF = "fgh_mgmt";
    private static final String K_ON = "on";
    private static final String K_KEY = "key";
    private static final String K_SINCE = "since";

    /** v3 文件的固定头（当前唯一认的格式）。 */
    private static final String V3_HEAD = "FGH-MGMT-3";
    /** v2 只剩一个常量，用来给出「旧文件已作废」的明确提示，不再参与验证。 */
    public static final String V2_HEAD = "FGH-MGMT-2";
    /** v1 老文件的标记，同样只用于提示。 */
    public static final String V1_MARK = "---BEGIN---";
    /** 激活密钥前缀，解出来的东西必须长这样才认。 */
    public static final String KEY_PREFIX = "MGMT-";

    private Mgmt() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static boolean on(Context c) {
        return sp(c).getBoolean(K_ON, false);
    }

    public static String key(Context c) {
        return sp(c).getString(K_KEY, "");
    }



    public static void off(Context c) {
        com.clearblue.furrygamehub.data.Rev.bump(Rev.MGMT);
        sp(c).edit().remove(K_ON).remove(K_KEY).remove(K_SINCE).apply();
    }

    /**
     * 读激活文件。这一版只认 v3：
     *
     * 三行纯文本 —— 头部 "FGH-MGMT-3"、一行 base64 的正文、一行 HMAC-SHA256 十六进制签名。
     * 正文是 FGH_MGMT|3|KEY=...|ISS=<毫秒>|VN=3。签名换成了新的一套密钥材料
     * （v2 的密钥、v1 的两把 AES 钥匙都随旧版安装包一起作废），改一个字符、
     * 自己拼一段 base64 都过不去；签发时间不在合理区间也不认。
     *
     * v1 / v2 的老文件一律返回 null —— 旧密钥已经在旧版包里公开过，留着兼容等于没换。
     * 手里还有老文件的，必须换成本版新发的这一份；已经激活过的设备不受影响（激活态存在本机）。
     */
    public static String read(byte[] data) {
        if (data == null || data.length == 0 || data.length > 64 * 1024) return null;
        try {
            String text = new String(data, "UTF-8").trim();
            return readV3(text);
        } catch (Throwable t) {
            return null;
        }
    }

    /** v3：头部 + base64 正文 + HMAC，三段缺一不可。 */
    private static String readV3(String text) {
        if (!text.startsWith(V3_HEAD)) return null;
        String[] lines = text.split("\r?\n");
        if (lines.length < 3) return null;
        if (!V3_HEAD.equals(lines[0].trim())) return null;
        String body = lines[1].trim();
        String sig = lines[2].trim().toLowerCase(java.util.Locale.US);
        if (body.length() < 24 || sig.length() != 64) return null;
        if (!body.matches("[A-Za-z0-9+/=]+") || !sig.matches("[0-9a-f]{64}")) return null;
        byte[] raw;
        try {
            raw = Base64.decode(body, Base64.NO_WRAP);
        } catch (Throwable e) {
            return null;
        }
        if (raw == null || raw.length == 0) return null;
        if (!constantTimeEquals(hmacHex3(body), sig)) return null;
        String p;
        try {
            p = new String(raw, "UTF-8");
        } catch (Throwable e) {
            return null;
        }
        if (!p.startsWith("FGH_MGMT|3|KEY=")) return null;
        int bar = p.indexOf("|ISS=");
        if (bar < 0) return null;
        String k = p.substring("FGH_MGMT|3|KEY=".length(), bar).trim();
        if (!keyLooksValid(k)) return null;
        String tail = p.substring(bar + 5).trim();
        /* 尾部必须带 |VN=3，缺了就是自己拼的 */
        int vn = tail.indexOf("|VN=");
        if (vn < 0 || !"3".equals(tail.substring(vn + 4).trim())) return null;
        long iss;
        try {
            iss = Long.parseLong(tail.substring(0, vn).trim());
        } catch (Throwable e) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (iss < 1767225600000L || iss > now + 86400000L) return null;
        return k;
    }

    /** 密钥形状：MGMT- 开头、只有大写字母数字与短横、总长合理。 */
    private static boolean keyLooksValid(String k) {
        if (k == null) return false;
        if (!k.startsWith(KEY_PREFIX)) return false;
        if (k.length() < 14 || k.length() > 40) return false;
        return k.matches("MGMT-[A-Za-z0-9-]{8,36}");
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) diff |= a.charAt(i) ^ b.charAt(i);
        return diff == 0;
    }

    private static String hmacHex3(String body) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey3(), "HmacSHA256"));
            byte[] out = mac.doFinal(body.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : out) b.append(String.format(java.util.Locale.US, "%02x", x));
            return b.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * v3 的签名密钥材料：**不在源码里**。
     *
     * 公开仓库里的这份代码只有算法，没有盐值 —— 盐值在构建时由 local.properties 里的
     * FGH_MGMT_SALT 注入 BuildConfig（见 app/build.gradle）。别人照源码编译出来的包，
     * 盐是空串，既算不出正确签名、也无法凭空造一份能过的激活文件。
     * 空盐时这里直接抛异常，read() 会当作「文件不认」，激活功能不可用但不会崩。
     */
    private static byte[] hmacKey3() throws Exception {
        String salt = com.clearblue.furrygamehub.BuildConfig.MGMT_SALT;
        if (salt == null || salt.length() == 0) {
            throw new IllegalStateException("no mgmt salt in this build");
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return md.digest(("fgh-mgmt/v3:" + salt).getBytes("UTF-8"));
    }

    /** 界面上只露头尾，不再把整串密钥摆在页面里。 */
    public static String maskedKey(Context c) {
        String k = key(c);
        if (k == null || k.length() < 8) return "—";
        return k.substring(0, 5) + "……" + k.substring(k.length() - 3);
    }

    public static boolean activate(Context c, byte[] data) {
        String k = read(data);
        if (k == null) return false;
        sp(c).edit().putBoolean(K_ON, true).putString(K_KEY, k)
                .putLong(K_SINCE, System.currentTimeMillis()).apply();
        return true;
    }

}
