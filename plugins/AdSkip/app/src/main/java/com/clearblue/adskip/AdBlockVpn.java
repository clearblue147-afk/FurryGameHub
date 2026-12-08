package com.clearblue.adskip;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;

public final class AdBlockVpn {
    public static final int REQ_VPN = 7101;
    private AdBlockVpn() {}

    /** null 表示已授权，可直接启动；否则是需要用户确认的 Intent。 */
    public static Intent prepare(Context c) {
        try { return VpnService.prepare(c); } catch (Throwable t) { return null; }
    }

    public static void start(Context c) {
        Prefs.setEnabled(c, true);
        Intent i = new Intent(c, AdBlockVpnService.class).setAction(AdBlockVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void stop(Context c) {
        // 先落盘“用户主动关闭”，再直接销毁服务。
        // 不要先 startService(ACTION_STOP) 再 stopService：两次调用存在竞态，
        // 某些 ROM 会上一条命令把服务重新拉起，导致开关显示已关闭但 VPN 还在跑。
        Prefs.setEnabled(c, false);
        Prefs.setVpn(c, false);
        Prefs.setStatus(c, "未开启：打开开关并允许 VPN 后生效");
        try { c.stopService(new Intent(c, AdBlockVpnService.class)); } catch (Throwable ignored) {}
    }

    public static void reload(Context c) {
        try { c.startService(new Intent(c, AdBlockVpnService.class).setAction(AdBlockVpnService.ACTION_RELOAD)); }
        catch (Throwable ignored) {}
    }

    public static void sync(Activity a) {
        Intent ask = prepare(a);
        if (ask != null) {
            a.startActivityForResult(ask, REQ_VPN);
            return;
        }
        start(a);
    }
}
