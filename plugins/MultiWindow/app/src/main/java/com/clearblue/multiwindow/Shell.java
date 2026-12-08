package com.clearblue.multiwindow;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/** 只经 Shizuku 执行 freeform 命令，不申请 Root。 */
public final class Shell {
    public static final int REQ = 8201;

    private Shell() {
    }

    public static boolean ready() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean binderAlive() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static void request(Activity a) {
        try {
            Shizuku.requestPermission(REQ);
        } catch (Throwable ignored) {
        }
    }

    public static void openManager(Activity a) {
        try {
            Intent i = a.getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                a.startActivity(i);
            }
        } catch (Throwable ignored) {
        }
    }

    public static final class Out {
        public final int code;
        public final String text;

        Out(int code, String text) {
            this.code = code;
            this.text = text == null ? "" : text;
        }

        public boolean ok() {
            String t = text.toLowerCase();
            return code == 0 && !t.contains("exception") && !t.contains("error:")
                    && !t.contains("unknown option") && !t.contains("not found");
        }
    }

    public static Out run(String cmd) {
        IRemoteProcess p = null;
        try {
            IShizukuService svc = IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (svc == null) return new Out(-1, "");
            p = svc.newProcess(new String[]{"sh", "-c", cmd}, null, null);
            StringBuilder out = new StringBuilder();
            ParcelFileDescriptor fd = p.getInputStream();
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new ParcelFileDescriptor.AutoCloseInputStream(fd), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) out.append(line).append('\n');
            r.close();
            int code = p.waitFor();
            return new Out(code, out.toString().trim());
        } catch (Throwable t) {
            return new Out(-1, String.valueOf(t.getMessage()));
        } finally {
            try {
                if (p != null) p.destroy();
            } catch (Throwable ignored) {
            }
        }
    }
}
