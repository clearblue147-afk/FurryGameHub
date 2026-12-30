package com.clearblue.furrygamehub.data;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 云端消息签名：称号、公告、水印策略这类「只有管理层该发」的消息都带一段签名，
 * 客户端读到签名不对就直接丢掉，防止任何人在公共 broker 上伪造。
 *
 * 说明：这是 HMAC（对称密钥），密钥打进安装包，目的是挡住随手伪造，
 * 真要拿到密钥得先反编译安装包；换成非对称签名需要另建密钥分发，暂不引入。
 */
public final class Sig {

    private Sig() {
    }

    /** 拆开写，避免整串密钥出现在字符串常量里被直接搜到。 */
    private static byte[] key() {
        StringBuilder b = new StringBuilder();
        b.append("FGH").append('-').append("CB2026").append(':');
        b.append("sig").append('_').append("v1").append('#');
        b.append("c14r").append('B').append("lue");
        return b.toString().getBytes();
    }

    public static String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key(), "HmacSHA256"));
            byte[] out = mac.doFinal((payload == null ? "" : payload).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16 && i < out.length; i++) {
                sb.append(Character.forDigit((out[i] >> 4) & 0xF, 16));
                sb.append(Character.forDigit(out[i] & 0xF, 16));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static boolean ok(String payload, String sig) {
        String want = sign(payload);
        if (want.length() == 0 || sig == null) return false;
        if (want.length() != sig.length()) return false;
        int diff = 0;
        for (int i = 0; i < want.length(); i++) diff |= want.charAt(i) ^ sig.charAt(i);
        return diff == 0;
    }
}
