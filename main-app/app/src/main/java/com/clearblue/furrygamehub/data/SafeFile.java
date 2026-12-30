package com.clearblue.furrygamehub.data;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * 本机敏感文件的加解密落盘：名单快照、待发队列、名片副本、自己的名片快照全走这里。
 *
 * 密钥就是 {@link SecretBox} 那把（Android 6+ 在系统 Keystore 里，出不了安全硬件），
 * 密文带自己的头，所以老版本留下的明文文件也能照读，读过一次就顺手转成密文。
 * 加密失败时不删原文件、也不丢内容：宁可先写明文，也不能让用户数据消失。
 */
public final class SafeFile {

    private SafeFile() {}

    /** 这份文件现在是不是密文（列表、统计、设置页判断用）。 */
    public static boolean isSealed(File f) {
        if (f == null || !f.isFile() || f.length() < 17) return false;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] head = new byte[4];
            if (in.read(head) != 4) return false;
            return head[0] == 'F' && head[1] == 'G' && head[2] == 'B' && head[3] == '1';
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SafeFile"); }
        }
    }

    /** 读成明文；文件不存在或解不开返回 null。明文老文件读成功后会自动转密文。 */
    public static String readText(Context c, File f) {
        byte[] raw = bytes(f);
        if (raw == null) return null;
        boolean sealed = isSealedBytes(raw);
        byte[] plain = SecretBox.openBytes(c, raw);
        if (plain == null) return null;
        String text;
        try {
            text = new String(plain, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
        if (!sealed && text.length() > 0) writeTextQuiet(c, f, text);
        return text;
    }

    /** 加密落盘（原子写：先写 .tmp 再换）。加不上就写明文，内容不丢。 */
    public static void writeText(Context c, File f, String text) {
        if (f == null || text == null) return;
        byte[] plain = text.getBytes();
        try {
            plain = text.getBytes("UTF-8");
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SafeFile"); }
        byte[] blob = SecretBox.sealBytes(c, plain);
        if (blob == null) blob = plain;
        File tmp = new File(f.getPath() + ".tmp");
        FileOutputStream out = null;
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            out = new FileOutputStream(tmp);
            out.write(blob);
            out.flush();
            out.close();
            out = null;
            if (f.isFile()) f.delete();
            if (!tmp.renameTo(f)) {
                FileOutputStream direct = new FileOutputStream(f);
                direct.write(blob);
                direct.close();
                tmp.delete();
            }
        } catch (Throwable ignored) {
            try { tmp.delete(); } catch (Throwable ignored2) { com.clearblue.furrygamehub.core.Err.silent(ignored2, "SafeFile"); }
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SafeFile"); }
        }
    }

    private static void writeTextQuiet(Context c, File f, String text) {
        try { writeText(c, f, text); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SafeFile"); }
    }

    private static boolean isSealedBytes(byte[] raw) {
        return raw != null && raw.length >= 4 && raw[0] == 'F' && raw[1] == 'G'
                && raw[2] == 'B' && raw[3] == '1';
    }

    private static byte[] bytes(File f) {
        if (f == null || !f.isFile() || f.length() <= 0) return null;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "SafeFile"); }
        }
    }
}
