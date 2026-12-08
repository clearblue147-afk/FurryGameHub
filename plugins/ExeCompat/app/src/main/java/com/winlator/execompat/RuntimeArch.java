package com.winlator.execompat;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.preference.PreferenceManager;

/** 运行架构选择：同一个通用包里手动选择 ARM64 或 x86_64，初始化时取对应 rootfs。 */
public final class RuntimeArch {
    public static final String AUTO = "auto";
    public static final String ARM64 = "arm64";
    public static final String X86_64 = "x86_64";
    private static final String KEY = "runtime_arch";
    private static volatile String current = AUTO;

    private RuntimeArch() {}

    public static void init(Context context) {
        try {
            SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(context);
            String v = p.getString(KEY, AUTO);
            if (!ARM64.equals(v) && !X86_64.equals(v)) v = AUTO;
            current = v;
        }
        catch (Throwable ignored) {}
    }

    public static boolean isX86() {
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
