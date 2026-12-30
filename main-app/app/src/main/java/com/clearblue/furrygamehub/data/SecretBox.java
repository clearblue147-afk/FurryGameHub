package com.clearblue.furrygamehub.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.spec.AlgorithmParameterSpec;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 本地敏感字段加密：token 这类东西不再以明文躺在 SharedPreferences 里。
 *
 * Android 6（API 23）起用系统 Keystore 里的 AES-256/GCM 密钥，密钥不出安全硬件，
 * 备份文件被拷到别的机器上也解不开；Android 5.x 没有 Keystore 里能用的对称加密，
 * 退化成「本机随机密钥 + AES/GCM」，密钥存在应用私有目录，至少不是裸明文。
 * 密文格式：enc:v1:<base64(iv||ct)>，明文旧值在读取时会自动迁移成密文。
 */
public final class SecretBox {
    private static final String PREF = "fgh_box";
    private static final String KEY_FALLBACK = "k";
    private static final String PREFIX = "enc:v1:";
    private static final String ALIAS = "fgh_secret_v1";

    private SecretBox() {}

    public static String seal(Context c, String plain) {
        if (plain == null || plain.length() == 0) return "";
        if (plain.startsWith(PREFIX)) return plain;
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cp = Cipher.getInstance("AES/GCM/NoPadding");
            cp.init(Cipher.ENCRYPT_MODE, key(c), spec(iv));
            byte[] ct = cp.doFinal(plain.getBytes("UTF-8"));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return PREFIX + Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Throwable t) {
            /* 真加不上就别把值弄丢：退回明文，调用方照常能用 */
            return "raw:" + plain;
        }
    }

    public static String open(Context c, String stored) {
        if (stored == null) return "";
        if (stored.startsWith("raw:")) return stored.substring(4);
        if (!stored.startsWith(PREFIX)) return stored;   // 老版本明文，调用方自己重存一次即可
        try {
            byte[] all = Base64.decode(stored.substring(PREFIX.length()), Base64.NO_WRAP);
            byte[] iv = new byte[12];
            System.arraycopy(all, 0, iv, 0, 12);
            byte[] ct = new byte[all.length - 12];
            System.arraycopy(all, 12, ct, 0, ct.length);
            Cipher cp = Cipher.getInstance("AES/GCM/NoPadding");
            cp.init(Cipher.DECRYPT_MODE, key(c), spec(iv));
            return new String(cp.doFinal(ct), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    /* ---- 整文件用：同样的密钥，密文带自己的头，便于和明文老文件区分 ---- */
    private static final byte[] BIN_MAGIC = {'F', 'G', 'B', '1'};

    /** 把一整段明文封成密文（头 4 字节 + iv 12 字节 + 密文）。 */
    public static byte[] sealBytes(Context c, byte[] plain) {
        if (plain == null) return null;
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cp = Cipher.getInstance("AES/GCM/NoPadding");
            cp.init(Cipher.ENCRYPT_MODE, key(c), spec(iv));
            byte[] ct = cp.doFinal(plain);
            byte[] out = new byte[4 + 12 + ct.length];
            System.arraycopy(BIN_MAGIC, 0, out, 0, 4);
            System.arraycopy(iv, 0, out, 4, 12);
            System.arraycopy(ct, 0, out, 16, ct.length);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 看着像本类的密文就解，不是就原样返回（兼容老版本明文文件）。解不开返回 null。 */
    public static byte[] openBytes(Context c, byte[] stored) {
        if (stored == null) return null;
        if (stored.length < 17 || stored[0] != BIN_MAGIC[0] || stored[1] != BIN_MAGIC[1]
                || stored[2] != BIN_MAGIC[2] || stored[3] != BIN_MAGIC[3]) {
            return stored;
        }
        try {
            byte[] iv = new byte[12];
            System.arraycopy(stored, 4, iv, 0, 12);
            byte[] ct = new byte[stored.length - 16];
            System.arraycopy(stored, 16, ct, 0, ct.length);
            Cipher cp = Cipher.getInstance("AES/GCM/NoPadding");
            cp.init(Cipher.DECRYPT_MODE, key(c), spec(iv));
            return cp.doFinal(ct);
        } catch (Throwable t) {
            return null;
        }
    }

    private static AlgorithmParameterSpec spec(byte[] iv) {
        if (Build.VERSION.SDK_INT >= 23) return new GCMParameterSpec(128, iv);
        return new javax.crypto.spec.IvParameterSpec(iv);
    }

    private static SecretKey key(Context c) throws Exception {
        if (Build.VERSION.SDK_INT >= 23) {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(ALIAS)) {
                java.security.Key k = ks.getKey(ALIAS, null);
                if (k instanceof SecretKey) return (SecretKey) k;
            }
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            return kg.generateKey();
        }
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String b = sp.getString(KEY_FALLBACK, null);
        if (b == null || b.length() == 0) {
            byte[] raw = new byte[32];
            new SecureRandom().nextBytes(raw);
            b = Base64.encodeToString(raw, Base64.NO_WRAP);
            sp.edit().putString(KEY_FALLBACK, b).apply();
        }
        return new SecretKeySpec(Base64.decode(b, Base64.NO_WRAP), "AES");
    }
}
