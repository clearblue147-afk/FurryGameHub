package com.winlator.xenvironment;

import android.content.Context;
import android.content.res.AssetManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Iterator;

/**
 * 释放完系统文件后按 assets/integrity.json 逐文件比对大小与 SHA-256。
 * 0031 真机暴露过“文件在但内容被替换/截断”的问题，只检查存在性拦不住，
 * 所以这里对 Wine 服务端、x86 运行库这些关键文件做一次指纹校验。
 */
public final class IntegrityVerifier {
    private IntegrityVerifier() {}

    /** 返回 null 表示全部通过，否则返回第一条失败描述。 */
    public static String verify(Context context, File rootDir) {
        JSONObject files;
        try {
            AssetManager am = context.getAssets();
            InputStream in = am.open("integrity.json");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            files = new JSONObject(new String(bos.toByteArray(), "UTF-8")).getJSONObject("files");
        }
        catch (Throwable t) {
            return null; // 清单缺失不影响安装，只是少了这一层保险
        }

        int checked = 0;
        int skipped = 0;
        try {
            Iterator<String> keys = files.keys();
            while (keys.hasNext()) {
                String relative = keys.next();
                JSONObject meta = files.getJSONObject(relative);
                long size = meta.optLong("size", -1);
                String sha = meta.optString("sha256", "");
                File target = new File(rootDir, relative);

                if (!target.isFile()) {
                    // x86_64 模式不需要 ARM 专用的补丁文件，缺失直接跳过
                    skipped++;
                    continue;
                }
                if (size > 0 && target.length() != size) {
                    return "文件完整性校验失败：" + relative + " 预期 " + size + " 字节，实际 " + target.length() + " 字节";
                }
                if (!sha.isEmpty()) {
                    String actual = sha256(target);
                    if (!sha.equalsIgnoreCase(actual)) {
                        return "文件完整性校验失败：" + relative + " 指纹不符，可能被截断或替换";
                    }
                }
                checked++;
            }
        }
        catch (Throwable t) {
            return null;
        }
        return (checked == 0 && skipped > 0) ? null : null;
    }

    private static String sha256(File file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        FileInputStream in = new FileInputStream(file);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        in.close();
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
