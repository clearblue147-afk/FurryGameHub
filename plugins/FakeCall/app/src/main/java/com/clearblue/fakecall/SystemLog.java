package com.clearblue.fakecall;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.CallLog;

/** 可选：把模拟来电写进系统电话的通话记录；不写联系人，不改通讯录。 */
public final class SystemLog {
    private SystemLog() {}

    public static void add(Context c, String number, String name, int seconds, boolean missed) {
        if (c.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG)
                != PackageManager.PERMISSION_GRANTED) return;
        try {
            ContentValues v = new ContentValues();
            v.put(CallLog.Calls.NUMBER, number);
            v.put(CallLog.Calls.TYPE, CallLog.Calls.INCOMING_TYPE);
            v.put(CallLog.Calls.DATE, System.currentTimeMillis());
            v.put(CallLog.Calls.DURATION, seconds);
            v.put(CallLog.Calls.NEW, missed ? 1 : 0);
            if (name != null && name.length() > 0) {
                v.put(CallLog.Calls.CACHED_NAME, name);
            }
            c.getContentResolver().insert(CallLog.Calls.CONTENT_URI, v);
        } catch (Throwable ignored) {
        }
    }
}
