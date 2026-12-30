package com.clearblue.furrygamehub.plugin;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

/** 小工具：复制文本（插件页与日志目录共用）。 */
public final class Plugins {

    private Plugins() {
    }

    public static void copyToClipboard(Context c, String text, int toastRes) {
        copyToClipboard(c, text, c.getString(toastRes));
    }

    public static void copyToClipboard(Context c, String text, CharSequence toast) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("fgh", text));
            Toast.makeText(c, toast, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Plugins"); }
    }
}
