package com.clearblue.furrygamehub;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

/** 小工具：复制文本（插件页与日志目录共用）。 */
final class Plugins {

    private Plugins() {
    }

    static void copyToClipboard(Context c, String text, int toastRes) {
        copyToClipboard(c, text, c.getString(toastRes));
    }

    static void copyToClipboard(Context c, String text, CharSequence toast) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("fgh", text));
            Toast.makeText(c, toast, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }
}
