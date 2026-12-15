package com.winlator.execompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/**
 * 真 root 探测与两种真 root 终端：
 * 1. host：su -c 直接进 Android 主机 shell（能看 /data、/dev/block、mount、sm）。
 * 2. chroot：su + bind mount 后 chroot 进内置 Ubuntu rootfs（真 root 的完整用户态）。
 *
 * 注意：root 只代表有 uid=0，不代表内核允许 bind mount / chroot；SELinux、内核配置、
 * 厂商限制都会让 chroot 失败。失败时终端会把原始报错打出来，并建议回退 proot。
 */
public final class RootBridge {

    private RootBridge() {}

    private static Boolean available;
    private static Boolean chroot;

    public static synchronized boolean available() {
        if (available != null) return available;
        String out = exec("id", 8);
        available = out.contains("uid=0");
        return available;
    }

    public static synchronized boolean chrootSupported() {
        if (!available()) return false;
        if (chroot != null) return chroot;
        String out = exec("command -v chroot 2>/dev/null; command -v mount 2>/dev/null", 8);
        chroot = out.contains("chroot") && out.contains("mount");
        return chroot;
    }

    /** 直接跑一条 root 命令，返回合并后的输出；超时就杀进程，避免 su 弹窗把线程挂死。 */
    public static String exec(String cmd, int timeoutSec) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            final Process fp = p;
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                BufferedReader br = null;
                try {
                    br = new BufferedReader(new InputStreamReader(fp.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                } catch (Throwable ignored) {}
                finally { try { if (br != null) br.close(); } catch (Throwable ignored) {} }
            });
            reader.start();
            boolean done = p.waitFor(Math.max(2, timeoutSec), TimeUnit.SECONDS);
            if (!done) {
                p.destroy();
                return sb.toString();
            }
            reader.join(1200);
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }

    /** Android 主机 shell（不是 Ubuntu）。 */
    public static Process startHost(String cwd, String cmd) throws Exception {
        String script = "cd " + q(cwd) + " 2>/dev/null || cd /; " + cmd;
        return new ProcessBuilder("su", "-c", script).redirectErrorStream(false).start();
    }

    /**
     * 真 root chroot：把 /dev、/proc、/sys、/data、/storage 绑进 rootfs，再 chroot。
     * 每次执行前都 mount 一次，已挂载时 mount 会报 busy，但不影响后续命令。
     */
    public static Process startChroot(File rootfs, String cwd, String cmd) throws Exception {
        String r = q(rootfs.getAbsolutePath());
        String inner = "cd " + q(cwd) + " 2>/dev/null || cd /root; " + cmd;
        String script =
                "R=" + r + "; "
              + "mkdir -p $R/dev $R/proc $R/sys $R/data $R/storage 2>/dev/null; "
              + "mount -o bind /dev $R/dev 2>/dev/null; "
              + "mount -o bind /proc $R/proc 2>/dev/null; "
              + "mount -o bind /sys $R/sys 2>/dev/null; "
              + "mount -o bind /data $R/data 2>/dev/null; "
              + "mount -o bind /storage $R/storage 2>/dev/null; "
              + "chroot $R /bin/bash -lc " + q(inner);
        return new ProcessBuilder("su", "-c", script).redirectErrorStream(false).start();
    }

    /** 卸载 chroot 绑定，退出终端时调用；失败无所谓。 */
    public static void unmount(File rootfs) {
        String r = q(rootfs.getAbsolutePath());
        exec("R=" + r + "; for d in dev proc sys data storage; do umount $R/$d 2>/dev/null; done; true", 4);
    }

    private static String q(String s) {
        if (s == null) return "''";
        return "'" + s.replace("'", "'\\''") + "'";
    }
}
