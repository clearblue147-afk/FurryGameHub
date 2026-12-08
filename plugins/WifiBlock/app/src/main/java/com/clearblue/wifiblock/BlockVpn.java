package com.clearblue.wifiblock;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;

public final class BlockVpn {
    public static final int REQ_VPN = 4108;
    private BlockVpn() {}

    /** 返回 null 表示已可以直接启动；否则返回需要用户确认的 Intent。 */
    public static Intent prepare(Context c) {
        try { return VpnService.prepare(c); } catch (Throwable t) { return null; }
    }

    public static void start(Context c) {
        Intent i = new Intent(c, BlockVpnService.class).setAction(BlockVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void reload(Context c) {
        Intent i = new Intent(c, BlockVpnService.class).setAction(BlockVpnService.ACTION_RELOAD);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void stop(Context c) {
        Intent i = new Intent(c, BlockVpnService.class).setAction(BlockVpnService.ACTION_STOP);
        try { c.startService(i); } catch (Throwable ignored) {}
        c.stopService(new Intent(c, BlockVpnService.class));
        BlockStore.setRunning(c, false);
    }

    public static void sync(Activity a) {
        if (BlockStore.blocked(a).isEmpty()) {
            stop(a);
            BlockStore.setRunning(a, false);
            return;
        }
        Intent ask = prepare(a);
        if (ask != null) {
            a.startActivityForResult(ask, REQ_VPN);
            return;
        }
        if (BlockStore.running(a)) reload(a); else start(a);
    }
}
