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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 通知里的“安装/暂停”动作，不进入主软件也能处理。 */
public class DownloadActionReceiver extends BroadcastReceiver {
    public static final String ACTION_INSTALL = "com.clearblue.furrygamehub.DOWNLOAD_INSTALL";
    public static final String ACTION_PAUSE = "com.clearblue.furrygamehub.DOWNLOAD_PAUSE";

    @Override public void onReceive(Context c, Intent i) {
        if (i == null) return;
        String id = i.getStringExtra("id");
        if (id == null) return;
        Downloads.Task t = Downloads.find(id);
        if (t == null) return;
        if (ACTION_INSTALL.equals(i.getAction())) {
            if (t.state != Downloads.STATE_DONE) return;
            if (Downloads.isPackage(c.getApplicationContext(), t)) Downloads.install(c.getApplicationContext(), t);
            else Downloads.openExternal(c.getApplicationContext(), t);
        } else if (ACTION_PAUSE.equals(i.getAction())) {
            if (t.state == Downloads.STATE_RUNNING) Downloads.pause(id);
            else if (t.state != Downloads.STATE_DONE) Downloads.resume(c, id);
        }
    }
}
