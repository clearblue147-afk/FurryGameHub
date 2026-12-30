package com.clearblue.furrygamehub.data;

import android.content.Context;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;

/**
 * 内置 Gitee 令牌：不放在代码里，也不放明文，而是 assets/gt.bin 这个加密文件。
 *
 * 四层：明文先与流密钥异或 → 字节置换 → RC4 → 整体加 HMAC-SHA256 前 16 字节校验。
 * 每次用之前都重新校验一遍：只要有一个字节被改（哪怕换成另一个「看起来正常」的文件），
 * HMAC 就对不上，于是界面直接说「令牌已被更改，请重新获取安装包」，并且不发任何请求。
 *
 * 分库的人用 tools/make_gt_key.py 生成自己的文件即可，代码一行都不用改。
 */
public final class GtKey {

    public static final String TAMPERED = "内置令牌文件已被更改，请重新获取安装包";

    private static final byte[] MAGIC = {'F', 'G', 'H', 'K'};
    private static final byte VER = 2;
    private static final byte[] S1 = "FGH|L1|ClearBlue|2027".getBytes();
    private static final byte[] S2 = "FGH|L2|ClearBlue|2027".getBytes();
    private static final byte[] S3 = "FGH|L3|ClearBlue|2027".getBytes();
    private static final byte[] S4 = "FGH|L4|ClearBlue|2027".getBytes();

    private static boolean loaded;
    private static boolean tampered;
    private static String plain;

    private GtKey() {}

    /** 内置的 "owner\nrepo\ntoken"；没有这个文件返回 null；文件被改过也返回 null（此时用 tampered() 区分）。 */
    public static synchronized String builtin(Context c) {
        if (!loaded) read(c);
        return tampered ? null : plain;
    }

    /** 文件在，但校验/解密不过。 */
    public static synchronized boolean tampered(Context c) {
        if (!loaded) read(c);
        return tampered;
    }

    /** 0=用户名 1=仓库 2=令牌；取不到返回空串。 */
    public static String part(Context c, int idx) {
        String p = builtin(c);
        if (p == null) return "";
        String[] lines = p.split("\n");
        if (idx < 0 || idx >= lines.length) return "";
        return lines[idx].trim();
    }

    private static void read(Context c) {
        loaded = true;
        tampered = false;
        plain = null;
        InputStream in = null;
        try {
            in = c.getAssets().open("gt.bin");
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[512];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            byte[] blob = bo.toByteArray();
            String s = decode(blob);
            if (s == null) {
                tampered = true;
                com.clearblue.furrygamehub.core.AppLog.add("cloud", "内置令牌文件校验不过（被改过或不是本程序的文件）");
                return;
            }
            plain = s;
        } catch (java.io.IOException missing) {
            /* 没有这个文件是合法情况：分库的人可能故意不带，那就靠用户在设置里自己填 */
            plain = null;
        } catch (Throwable t) {
            tampered = true;
            com.clearblue.furrygamehub.core.AppLog.add("cloud",
                    "内置令牌文件读不了：" + t.getClass().getSimpleName());
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GtKey"); }
        }
    }

    /** 与 tools/make_gt_key.py 对应的反向过程；不合法一律返回 null。 */
    private static String decode(byte[] blob) {
        if (blob == null || blob.length < 21) return null;
        for (int i = 0; i < 4; i++) if (blob[i] != MAGIC[i]) return null;
        if (blob[4] != VER) return null;
        byte[] tag = Arrays.copyOfRange(blob, 5, 21);
        byte[] body = Arrays.copyOfRange(blob, 21, blob.length);
        byte[] head = Arrays.copyOfRange(blob, 0, 5);
        byte[] calc = hmac(head, body);
        if (calc == null) return null;
        for (int i = 0; i < 16; i++) if (calc[i] != tag[i]) return null;
        byte[] b = rc4(sha256(S3, 16), body);
        int n = b.length;
        if (n <= 0 || n > 4096) return null;
        int[] order = perm(n);
        byte[] a = new byte[n];
        for (int pos = 0; pos < n; pos++) a[order[pos]] = b[pos];
        byte[] ks = ks1(n);
        byte[] raw = new byte[n];
        for (int i = 0; i < n; i++) raw[i] = (byte) (a[i] ^ ks[i]);
        try {
            return new String(raw, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] sha256(byte[] in, int take) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(in);
            return take > 0 && take < d.length ? Arrays.copyOf(d, take) : d;
        } catch (Throwable t) {
            return null;
        }
    }

    /** HMAC-SHA256(S4, data)，由 S4 当密钥、data = head|body。 */
    private static byte[] hmac(byte[] head, byte[] body) {
        try {
            javax.crypto.Mac m = javax.crypto.Mac.getInstance("HmacSHA256");
            m.init(new javax.crypto.spec.SecretKeySpec(S4, "HmacSHA256"));
            m.update(head);
            m.update(body);
            return Arrays.copyOf(m.doFinal(), 16);
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] ks1(int n) {
        byte[] out = new byte[n];
        int pos = 0;
        int block = 0;
        while (pos < n) {
            byte[] k = sha256(concat(S1, new byte[]{(byte) (block & 0xFF)}), 0);
            if (k == null) return null;
            for (int i = 0; i < k.length && pos < n; i++) out[pos++] = k[i];
            block++;
        }
        return out;
    }

    private static int[] perm(final int n) {
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                byte[] ka = sha256(concat(S2, new byte[]{(byte) (a & 0xFF)}), 8);
                byte[] kb = sha256(concat(S2, new byte[]{(byte) (b & 0xFF)}), 8);
                if (ka == null || kb == null) return a - b;
                for (int i = 0; i < 8; i++) {
                    int x = ka[i] & 0xFF;
                    int y = kb[i] & 0xFF;
                    if (x != y) return x - y;
                }
                return 0;
            }
        });
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = idx[i];
        return out;
    }

    private static byte[] rc4(byte[] key, byte[] data) {
        if (key == null || data == null) return new byte[0];
        int[] s = new int[256];
        for (int i = 0; i < 256; i++) s[i] = i;
        int j = 0;
        for (int i = 0; i < 256; i++) {
            j = (j + s[i] + (key[i % key.length] & 0xFF)) & 0xFF;
            int t = s[i]; s[i] = s[j]; s[j] = t;
        }
        int i = 0;
        j = 0;
        byte[] out = new byte[data.length];
        for (int k = 0; k < data.length; k++) {
            i = (i + 1) & 0xFF;
            j = (j + s[i]) & 0xFF;
            int t = s[i]; s[i] = s[j]; s[j] = t;
            out[k] = (byte) (data[k] ^ s[(s[i] + s[j]) & 0xFF]);
        }
        return out;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }
}
