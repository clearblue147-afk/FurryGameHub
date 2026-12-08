package com.winlator.execompat;

import android.util.Log;

/** 统一记录过去被静默吞掉的异常，真机排查时至少能看到一条原因。 */
public final class Logs {
    private static final String TAG = "ExeCompat";
    private Logs() {}
    public static void ignore(Exception e) {
        if (e == null) return;
        Log.w(TAG, e.getClass().getSimpleName() + ": " + e.getMessage());
    }
    public static void warn(String message, Exception e) {
        Log.w(TAG, message + (e == null ? "" : ": " + e.getMessage()));
    }
}
