package com.winlator.execompat;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.preference.PreferenceManager;

/** 运行架构选择：安装包只带当前设备需要的 rootfs，避免把另一套系统文件也塞进手机。 */
public final class RuntimeArch {
    public static final String AUTO = "auto";
    public static final String ARM64 = "arm64";
    public static final String X86_64 = "x86_64";
    private static final String KEY = "runtime_arch";
    private static volatile String current = AUTO;
    private static volatile boolean hasArm64 = true;
    private static volatile boolean hasX86 = true;

    private RuntimeArch() {}

    public static void init(Context context) {
        try {
            hasArm64 = assetExists(context, "rootfs.txz");
            hasX86 = assetExists(context, "rootfs-x86_64.txz");
            SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(context);
            String v = p.getString(KEY, AUTO);
            if (!ARM64.equals(v) && !X86_64.equals(v)) v = AUTO;
            /* 分包后只有一个系统文件：不管旧偏好选了什么，都按实际包内容走。 */
            if (hasX86 && !hasArm64) current = X86_64;
            else if (hasArm64 && !hasX86) current = ARM64;
            else current = v;
        }
        catch (Throwable ignored) {}
    }

    private static boolean assetExists(Context c, String name) {
        try {
            String[] list = c.getAssets().list("");
            if (list != null) for (String s : list) if (name.equals(s)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    public static boolean hasBundle(String arch) {
        if (X86_64.equals(arch)) return hasX86;
        if (ARM64.equals(arch)) return hasArm64;
        return hasArm64 || hasX86;
    }

    public static String bundleLabel() {
        if (hasArm64 && hasX86) return "ARM64 + x86_64";
        if (hasX86) return "x86_64";
        return "ARM64";
    }

    public static boolean isX86() {
        if (hasX86 && !hasArm64) return true;
        if (hasArm64 && !hasX86) return false;
        if (X86_64.equals(current)) return true;
        if (ARM64.equals(current)) return false;
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        return abi.equals("x86_64") || abi.equals("x86");
    }

    public static String selected() {
        if (X86_64.equals(current)) return X86_64;
        if (ARM64.equals(current)) return ARM64;
        return isX86() ? X86_64 : ARM64;
    }

    public static boolean isAuto() {
        return AUTO.equals(current);
    }

    public static void set(Context context, String value) {
        current = value;
        try {
            PreferenceManager.getDefaultSharedPreferences(context).edit().putString(KEY, value).apply();
        }
        catch (Throwable ignored) {}
    }

    public static String label() {
        return isX86() ? "x86_64" : "ARM64";
    }
}
