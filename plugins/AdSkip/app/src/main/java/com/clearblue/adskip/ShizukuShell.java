package com.clearblue.adskip;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/** 只通过 Shizuku 执行 appops 命令，不申请 Root。 */
public final class ShizukuShell {
    public static final int REQ = 8101;
    private ShizukuShell() {}

    public static boolean available() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    public static void request(Activity a) {
        try { Shizuku.requestPermission(REQ); } catch (Throwable ignored) {}
    }

    public static String run(String cmd) {
        IRemoteProcess p = null;
        try {
            IShizukuService svc = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (svc == null) return "";
            p = svc.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            StringBuilder out = new StringBuilder();
            ParcelFileDescriptor fd = p.getInputStream();
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new ParcelFileDescriptor.AutoCloseInputStream(fd), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) out.append(line).append('\n');
            r.close();
            p.waitFor();
            return out.toString().trim();
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (p != null) p.destroy(); } catch (Throwable ignored) {}
        }
    }
}
