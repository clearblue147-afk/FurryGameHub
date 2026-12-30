package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import com.clearblue.furrygamehub.L10n;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;

/**
 * 指纹快速登录。
 *
 * 关键点：指纹不是身份凭证，密码才是。这里只用 Android Keystore 生成一把「每次使用都要
 * 用户认证」的 AES 密钥，把「这个账号已登录」这句话加密存在本机；指纹通过才解得开。
 * 所以：换机、重装、删掉指纹录入之后密钥直接失效，只能回去用 ID + 密码登录，不会留下后门。
 *
 * API 28+ 用系统 BiometricPrompt（也吃屏下指纹/人脸），24–27 退回 FingerprintManager；
 * 不引 androidx 库，离线也能编。
 *
 * 【5.0/6.0 兼容】指纹相关的类（FingerprintManager 是 API 23、KeyGenParameterSpec 是 23、
 * setInvalidatedByBiometricEnrollment 是 24）全部收进 Fp / Keys / B28 三个内部类里。
 * 这样 API 21/22 的机器加载 BioUnlock 本体时根本不会碰到这些类，不会出现
 * NoClassDefFoundError / VerifyError —— 只靠方法里写 if (SDK_INT >= 23) 是不够的，
 * 因为类引用写在同一个类的方法体里，jit/verifier 仍可能提前解析。
 */
public final class BioUnlock {

    private static final String ALIAS = "fgh_bio_unlock";
    private static final String PREFS = "fgh_acct";
    private static final String KEY_ON = "bio_on_";     /* 每个账号一个开关 */
    private static final String KEY_BLOB = "bio_blob";  /* iv:密文 */

    /* 指纹能用的最低版本：24 才有 setInvalidatedByBiometricEnrollment，也才稳定。 */
    private static final int MIN_BIO = 24;

    public interface Done {
        void ok(String id);

        void fail(String why);
    }

    private BioUnlock() {
    }

    /** 这台设备现在能不能用指纹：有硬件、有录入、锁屏也设了。 */
    public static boolean available(Context c) {
        if (Build.VERSION.SDK_INT < MIN_BIO) return false;
        return Fp.ready(c);
    }

    public static boolean enabled(Context c, String id) {
        return id != null && id.length() > 0
                && c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON + id, false);
    }

    public static void setEnabled(Context c, String id, boolean on) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ON + id, on).apply();
        if (!on) c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_BLOB).apply();
    }

    /**
     * 开启：弹一次指纹，通过后把「这个 ID」加密存下来。
     * 一定要先指纹再加密，因为密钥本身要求每次使用都认证。
     */
    public static void enable(final Activity a, final String id, final Done cb) {
        if (!available(a)) {
            cb.fail("nobio");
            return;
        }
        try {
            final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, Keys.get());
            prompt(a, cipher, new Prompt() {
                @Override public void ok() {
                    try {
                        byte[] ct = cipher.doFinal(id.getBytes("UTF-8"));
                        String blob = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":"
                                + Base64.encodeToString(ct, Base64.NO_WRAP);
                        a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                                .putBoolean(KEY_ON + id, true).putString(KEY_BLOB, blob).apply();
                        cb.ok(id);
                    } catch (Throwable t) {
                        cb.fail("enc");
                    }
                }

                @Override public void fail(String why) {
                    cb.fail(why);
                }
            }, a);
        } catch (Throwable t) {
            cb.fail("key");
        }
    }

    /** 用指纹把登录态解出来；解出来的 ID 必须和你要登的那个一致。 */
    public static void unlock(final Activity a, final String want, final Done cb) {
        if (!available(a)) {
            cb.fail("nobio");
            return;
        }
        String blob = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BLOB, "");
        int cut = blob.indexOf(':');
        if (cut <= 0) {
            cb.fail("nokey");
            return;
        }
        try {
            byte[] iv = Base64.decode(blob.substring(0, cut), Base64.NO_WRAP);
            final byte[] ct = Base64.decode(blob.substring(cut + 1), Base64.NO_WRAP);
            final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, Keys.get(), new GCMParameterSpec(128, iv));
            prompt(a, cipher, new Prompt() {
                @Override public void ok() {
                    try {
                        String id = new String(cipher.doFinal(ct), "UTF-8");
                        if (id.equals(want)) {
                            cb.ok(id);
                        } else {
                            /* 存的是别的号：这台设备只认一个指纹身份，让密码登录 */
                            cb.fail("other");
                        }
                    } catch (Throwable t) {
                        cb.fail("dec");
                    }
                }

                @Override public void fail(String why) {
                    cb.fail(why);
                }
            }, a);
        } catch (Throwable t) {
            dropKey();
            cb.fail("key");
        }
    }

    private static void dropKey() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "BioUnlock"); }
    }

    // ------------------------------------------------------------ 系统弹层

    private interface Prompt {
        void ok();

        void fail(String why);
    }

    private static void prompt(final Activity a, final Cipher cipher, final Prompt cb, final Context c) {
        final String title = L10n.tr(a, "用指纹登录", "用指紋登入", "Fingerprint unlock");
        final String cancel = L10n.tr(a, "改用密码", "改用密碼", "Use password");
        if (Build.VERSION.SDK_INT >= 28) {
            B28.prompt(a, cipher, cb, title, cancel);
            return;
        }
        Fp.auth(a, cipher, cb);
    }

    /** API 23 起才有的指纹硬件查询与指纹验证，单独关在这里。 */
    @android.annotation.TargetApi(23)
    private static final class Fp {

        static boolean ready(Context c) {
            try {
                android.hardware.fingerprint.FingerprintManager m = mgr(c);
                if (m == null || !m.isHardwareDetected() || !m.hasEnrolledFingerprints()) return false;
            } catch (Throwable t) {
                return false;
            }
            try {
                KeyguardManager k = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
                return k == null || k.isKeyguardSecure();
            } catch (Throwable t) {
                return true;
            }
        }

        static android.hardware.fingerprint.FingerprintManager mgr(Context c) {
            try {
                return (android.hardware.fingerprint.FingerprintManager)
                        c.getSystemService(Context.FINGERPRINT_SERVICE);
            } catch (Throwable t) {
                return null;
            }
        }

        static void auth(final Activity a, final Cipher cipher, final Prompt cb) {
            android.hardware.fingerprint.FingerprintManager m = mgr(a);
            if (m == null) {
                cb.fail("nobio");
                return;
            }
            final android.os.CancellationSignal cs = new android.os.CancellationSignal();
            try {
                m.authenticate(new android.hardware.fingerprint.FingerprintManager.CryptoObject(cipher),
                        cs, 0, new android.hardware.fingerprint.FingerprintManager.AuthenticationCallback() {
                            @Override public void onAuthenticationSucceeded(
                                    android.hardware.fingerprint.FingerprintManager.AuthenticationResult r) {
                                cb.ok();
                            }

                            @Override public void onAuthenticationError(int code, CharSequence msg) {
                                cb.fail("error");
                            }
                        }, new Handler(Looper.getMainLooper()));
            } catch (Throwable t) {
                cb.fail("error");
            }
        }
    }

    /** 指纹专用的 AES 密钥：24 起才用 setInvalidatedByBiometricEnrollment。 */
    @android.annotation.TargetApi(24)
    private static final class Keys {

        static javax.crypto.SecretKey get() throws Exception {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (!ks.containsAlias(ALIAS)) {
                javax.crypto.KeyGenerator kg = javax.crypto.KeyGenerator.getInstance(
                        android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                android.security.keystore.KeyGenParameterSpec.Builder b =
                        new android.security.keystore.KeyGenParameterSpec.Builder(ALIAS,
                                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT
                                        | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                                .setEncryptionPaddings(
                                        android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                                .setUserAuthenticationRequired(true);
                if (Build.VERSION.SDK_INT >= 24) b.setInvalidatedByBiometricEnrollment(true);
                kg.init(b.build());
                kg.generateKey();
            }
            return (javax.crypto.SecretKey) ks.getKey(ALIAS, null);
        }
    }

    /** API 28 的系统生物识别弹层（屏下指纹、人脸都走这里）。 */
    @android.annotation.TargetApi(28)
    private static final class B28 {

        static void prompt(final Activity a, final Cipher cipher, final Prompt cb,
                           String title, String cancel) {
            android.hardware.biometrics.BiometricPrompt bp =
                    new android.hardware.biometrics.BiometricPrompt.Builder(a)
                            .setTitle(title)
                            .setNegativeButton(cancel, a.getMainExecutor(),
                                    new android.content.DialogInterface.OnClickListener() {
                                        @Override public void onClick(android.content.DialogInterface d, int w) {
                                            cb.fail("cancel");
                                        }
                                    })
                            .build();
            bp.authenticate(new android.hardware.biometrics.BiometricPrompt.CryptoObject(cipher),
                    new android.os.CancellationSignal(), a.getMainExecutor(),
                    new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(
                                android.hardware.biometrics.BiometricPrompt.AuthenticationResult r) {
                            cb.ok();
                        }

                        @Override public void onAuthenticationError(int code, CharSequence msg) {
                            cb.fail("error");
                        }
                    });
        }
    }
}
