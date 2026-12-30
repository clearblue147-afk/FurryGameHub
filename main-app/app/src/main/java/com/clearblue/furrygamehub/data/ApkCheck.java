package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 安装前做最低系统版本与 CPU 架构检查；不替代系统安装器，只提前说明风险。 */
public final class ApkCheck {
    private ApkCheck() {}

    public static String reason(Context c, File apk) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), 0);
            if (pi == null) return L10n.tr(c, "安装包无法解析", "安裝包無法解析", "Cannot parse the package");
            int min = 0;
            try {
                if (pi.applicationInfo != null) {
                    if (Build.VERSION.SDK_INT >= 24) min = pi.applicationInfo.minSdkVersion;
                    else {
                        java.lang.reflect.Field f = pi.applicationInfo.getClass().getField("minSdkVersion");
                        min = f.getInt(pi.applicationInfo);
                    }
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ApkCheck"); }
            if (min > Build.VERSION.SDK_INT) {
                return L10n.tr(c, "需要 Android ", "需要 Android ", "Requires Android ") + min
                        + L10n.tr(c, "，当前 ", "，目前 ", ", current ") + Build.VERSION.SDK_INT;
            }
            List<String> libs = new ArrayList<>();
            ZipFile zip = null;
            try {
                zip = new ZipFile(apk);
                java.util.Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    String n = e.getName();
                    if (n.startsWith("lib/") && n.length() > 5) {
                        String abi = n.substring(4).split("/")[0];
                        if (!libs.contains(abi)) libs.add(abi);
                    }
                }
            } finally {
                if (zip != null) try { zip.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ApkCheck"); }
            }
            if (!libs.isEmpty()) {
                boolean ok = false;
                for (String abi : Build.SUPPORTED_ABIS) if (libs.contains(abi)) { ok = true; break; }
                if (!ok) return L10n.tr(c, "CPU 架构不匹配：包内含 ", "CPU 架構不符：套件內含 ", "CPU ABI mismatch: package has ") + libs
                            + L10n.tr(c, "，本机支持 ", "，本機支援 ", "; device supports ") + java.util.Arrays.toString(Build.SUPPORTED_ABIS);
            }
        } catch (Throwable t) {
            return L10n.tr(c, "兼容检查失败：", "相容性檢查失敗：", "Compatibility check failed: ") + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
        }
        return null;
    }
}
