package com.winlator.execompat;

import android.content.Context;

import com.winlator.core.FileUtils;
import com.winlator.core.TarCompressorUtils;

import java.io.File;

/**
 * 1.4.0046：内置 Windows x64 JRE（Temurin 17 JRE，去掉 legal 与 .lib）的解压与检测。
 *
 * 用户导入的 WifiScreenPC 是 java -jar 程序，Wine 前缀里没有 Java 运行时，
 * 原脚本会停在「未找到 Java」并 pause。这里把 JRE 解到 C:\ecx\jre，由 runner 把它
 * 加进 PATH 并直接调 bin\java.exe。
 */
public class JreRuntime {

    public static final String ASSET = "jre_win64.txz";
    public static final String JRE_DOS = "C:\\ecx\\jre";

    public static File jreDir(File driveC) {
        return driveC == null ? null : new File(new File(driveC, "ecx"), "jre");
    }

    public static File javaExe(File driveC) {
        File jre = jreDir(driveC);
        return jre == null ? null : new File(jre, "bin/java.exe");
    }

    public static boolean ready(File driveC) {
        File exe = javaExe(driveC);
        return exe != null && exe.isFile();
    }

    /**
     * 需要时解压一次。返回是否可用。失败会写 .jre_failed 标记，避免每次启动都重试 27MB 的解压。
     */
    public static boolean ensure(Context context, File driveC) {
        if (driveC == null || context == null) return false;
        if (ready(driveC)) return true;
        File ecx = new File(driveC, "ecx");
        File failed = new File(ecx, ".jre_failed");
        if (failed.isFile()) return false;
        try {
            if (!ecx.isDirectory() && !ecx.mkdirs()) return false;
            boolean ok = TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, context, ASSET, ecx);
            if (ok && ready(driveC)) {
                FileUtils.delete(failed);
                return true;
            }
            FileUtils.writeString(failed, "extract failed: " + TarCompressorUtils.getLastError());
            return false;
        }
        catch (Throwable t) {
            try { FileUtils.writeString(failed, "extract failed: " + t); } catch (Throwable ignored) {}
            return false;
        }
    }
}
