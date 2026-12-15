package com.winlator.execompat;

import android.content.Context;

import com.winlator.core.TarCompressorUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 随包内置的完整 Linux（Ubuntu 22.04 base, arm64）。
 *
 * 它和 Windows 容器是两套东西：
 * - Windows：rootfs 里的 Wine + Box64，跑 exe；
 * - Linux：这里解压出来的 Ubuntu 用户态，原生 arm64，不需要 box64，也不吃 Wine 的兼容层。
 *
 * 两者共用手机存储，所以文件天然互通：
 * - Linux 里 /mnt/c 就是当前容器的 C: 盘（可读可写）；
 * - Linux 里 /mnt/share 和 Windows 的 C:\Share 是同一个目录。
 */
public final class LinuxSystem {

    public static final String ASSET = "linux_rootfs.txz";
    private static final String MARK = ".fgh_linux_ok";

    private LinuxSystem() {}

    public static File base(Context c) {
        return new File(c.getFilesDir(), "linux");
    }

    public static File root(Context c) {
        return new File(base(c), "rootfs");
    }

    public static File proot(Context c) {
        return new File(root(c), "usr/local/bin/proot");
    }

    public static File loader(Context c) {
        return new File(root(c), "usr/local/libexec/proot/loader");
    }

    public static File mark(Context c) {
        return new File(root(c), MARK);
    }

    public static boolean installed(Context c) {
        return mark(c).isFile()
                && new File(root(c), "usr/bin/bash").isFile()
                // 老版本装出来的 rootfs 没有 CA 证书，apt 走 https 会全红，这里顺带要求证书存在。
                && new File(root(c), "etc/ssl/certs/ca-certificates.crt").isFile();
    }

    public static String archWarning() {
        // 内置的是 arm64 用户态；x86_64 设备（极少）无法原生执行。
        return RuntimeArch.isX86() ? "这台设备是 x86_64，内置 Linux 是 arm64，无法直接运行。" : null;
    }

    /** 解压内置 rootfs。阻塞调用，请放到工作线程。 */
    public static boolean install(Context c, Progress p) {
        File root = root(c);
        File mark = mark(c);
        try {
            if (mark.isFile()) mark.delete();
            if (p != null) p.onStage("准备目录");
            // 不删旧目录：重复安装只覆盖系统文件，/root 里的东西保留。
            root.mkdirs();
            if (p != null) p.onStage("解压 Ubuntu 22.04（约 76 MB，首次约 1–3 分钟）");
            final int[] n = {0};
            boolean ok = TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, c, ASSET, root,
                    (destination, size) -> {
                        n[0]++;
                        if (p != null && n[0] % 40 == 0) p.onStage("解压中 · 已写入 " + n[0] + " 个文件");
                        return destination;
                    });
            if (!ok) {
                if (p != null) p.onStage("解压失败：" + TarCompressorUtils.getLastError());
                return false;
            }
            // 可执行位在 zip 里会丢，这里补回来。
            chmod(new File(root, "usr/local/bin/proot"), 0755);
            chmod(new File(root, "usr/local/libexec/proot/loader"), 0755);
            chmod(new File(root, "usr/local/libexec/proot/loader32"), 0755);
            chmod(new File(root, "usr/bin/sudo"), 0755);
            chmod(new File(root, "usr/local/bin/fgh-doctor"), 0755);
            chmod(new File(root, "usr/local/bin/fgh-mirror"), 0755);
            repair(c);
            chmod(new File(root, "tmp"), 01777);
            if (p != null) p.onStage("自检：启动 bash");
            String probe = runAndCapture(c, "echo FGH_OK", 30000);
            if (!probe.contains("FGH_OK")) {
                if (p != null) p.onStage("安装后自检失败：" + probe);
                return false;
            }
            if (p != null) p.onStage("写入完成标记");
            writeText(mark, "ubuntu-22.04-arm64 proot\n");
            return true;
        } catch (Throwable t) {
            if (p != null) p.onStage("安装失败：" + t);
            return false;
        }
    }

    public interface Progress {
        void onStage(String text);
    }

    // ───────────────────────── 执行 ─────────────────────────

    public static final class Cmd {
        public final String[] argv;
        public final File dir;
        public final String envExtra;
        Cmd(String[] argv, File dir, String envExtra) {
            this.argv = argv; this.dir = dir; this.envExtra = envExtra;
        }
    }

    /** 在工作目录 cwd 下执行一条 bash 命令；shareDir / driveC 可以为 null。 */
    public static Cmd build(Context c, String cwd, String command, File shareDir, File driveC) {
        File root = root(c);
        String work = (cwd == null || cwd.trim().isEmpty()) ? "/root" : cwd.trim();

        List<String> a = new ArrayList<>();
        a.add(proot(c).getAbsolutePath());
        a.add("--kill-on-exit");
        a.add("--link2symlink");
        a.add("-0");
        a.add("-r");
        a.add(root.getAbsolutePath());
        a.add("-b");
        a.add("/dev");
        a.add("-b");
        a.add("/proc");
        a.add("-b");
        a.add("/sys");
        a.add("-b");
        a.add("/dev/urandom");
        File shm = new File("/dev/shm");
        if (shm.isDirectory()) {
            a.add("-b");
            a.add("/dev/shm");
        }
        a.add("-w");
        a.add(work);
        if (shareDir != null && shareDir.isDirectory()) {
            a.add("-b");
            a.add(shareDir.getAbsolutePath() + ":/mnt/share");
        }
        if (driveC != null && driveC.isDirectory()) {
            a.add("-b");
            a.add(driveC.getAbsolutePath() + ":/mnt/c");
        }
        a.add("/usr/bin/env");
        a.add("-i");
        a.add("HOME=/root");
        a.add("USER=root");
        a.add("TERM=xterm-256color");
        a.add("LANG=C.UTF-8");
        a.add("LC_ALL=C.UTF-8");
        a.add("PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin");
        a.add("SHELL=/bin/bash");
        a.add("TMPDIR=/tmp");
        a.add("/bin/bash");
        a.add("--noprofile");
        a.add("--norc");
        a.add("-lc");
        a.add("cd '" + work.replace("'", "'\\''") + "' 2>/dev/null; " + guardApt(command));

        String[] argv = a.toArray(new String[0]);
        File linuxBase = base(c);
        File tmpDir = new File(linuxBase, "tmp");
        tmpDir.mkdirs();
        // proot 用这个目录放临时 socket；上一次被强杀会留残骸，导致新会话 bind 失败。
        File[] stale = tmpDir.listFiles();
        if (stale != null) for (File f : stale) deleteTree(f);
        return new Cmd(argv, linuxBase, tmpDir.getAbsolutePath());
    }

    /** 在 rootfs 里跑一条命令并取回全部输出（用于系统信息、路径校验）。 */
    public static String runAndCapture(Context c, String command, int timeoutMs) {
        Process p = null;
        try {
            Cmd cmd = build(c, "/root", command, shareDir(c), driveC(c));
            ProcessBuilder pb = new ProcessBuilder(cmd.argv);
            pb.directory(cmd.dir);
            pb.redirectErrorStream(true);
            pb.environment().put("PROOT_TMP_DIR", cmd.envExtra);
            pb.environment().put("PROOT_LOADER", loader(c).getAbsolutePath());
            pb.environment().put("PROOT_NO_SECCOMP", "1");
            pb.environment().put("LD_LIBRARY_PATH", root(c).getAbsolutePath() + "/usr/local/lib");
            p = pb.start();
            final Process fp = p;
            Thread killer = new Thread(() -> {
                try { Thread.sleep(Math.max(1000, timeoutMs)); } catch (InterruptedException ignored) {}
                try { fp.destroy(); } catch (Throwable ignored) {}
            });
            killer.setDaemon(true);
            killer.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (sb.length() < 20000) sb.append(line).append('\n');
                }
            }
            p.waitFor();
            return sb.toString().trim();
        } catch (Throwable t) {
            return "错误：" + t;
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
        }
    }

    /** 把 rootfs 里 DOS 风格或相对路径换算成真实路径（cd 用）。 */
    public static String resolveDir(Context c, String cwd, String arg) {
        String base = (cwd == null || cwd.isEmpty()) ? "/root" : cwd;
        if (arg == null || arg.isEmpty() || arg.equals("~")) return "/root";
        String path;
        if (arg.startsWith("/")) path = arg;
        else if (arg.startsWith("~")) path = "/root" + arg.substring(1);
        else path = base.endsWith("/") ? base + arg : base + "/" + arg;
        String out = runAndCapture(c, "cd " + quote(path) + " 2>/dev/null && pwd -P", 8000);
        if (out.startsWith("/")) return out.trim();
        return null;
    }

    public static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    /** 共享目录：优先放在 Windows 的 C:\\Share，两边看到的是同一份文件。 */
    public static File shareDir(Context c) {
        File dc = driveC(c);
        File f = (dc != null) ? new File(dc, "Share") : new File(c.getFilesDir(), "share");
        if (!f.isDirectory()) f.mkdirs();
        return f;
    }

    /** 当前容器的 C: 盘（没有容器就返回 null）。 */
    public static File driveC(Context c) {
        try {
            com.winlator.container.ContainerManager m = new com.winlator.container.ContainerManager(c);
            ArrayList<com.winlator.container.Container> list = m.getContainers();
            if (list == null || list.isEmpty()) return null;
            com.winlator.container.Container ct = list.get(0);
            int last = c.getSharedPreferences("win_desktop", Context.MODE_PRIVATE).getInt("last_container", -1);
            for (com.winlator.container.Container x : list) if (x.id == last) ct = x;
            File f = new File(ct.getRootDir(), ".wine/drive_c");
            return f.isDirectory() ? f : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 修复老安装或被杀进程留下的坏状态：缺的配置文件补上、apt 锁清掉、目录权限摆正。
     * 只在本地写几个小文件，秒级完成，可以每次开终端都跑。
     */
    public static void repair(Context c) {
        try {
            File root = root(c);
            File tmp = new File(linuxBaseMkdir(c), "tmp");
            if (!tmp.isDirectory()) tmp.mkdirs();
            String[] dirs = {"var/lib/apt/lists/partial", "var/cache/apt/archives/partial",
                    "var/log/apt", "var/lib/dpkg/updates", "root", "tmp"};
            for (String d : dirs) {
                File f = new File(root, d);
                if (!f.isDirectory()) f.mkdirs();
            }
            File resolv = new File(root, "etc/resolv.conf");
            if (!resolv.isFile() || resolv.length() < 8) {
                writeText(resolv, "nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 8.8.8.8\n");
            }
            File hosts = new File(root, "etc/hosts");
            if (!hosts.isFile() || hosts.length() < 8) {
                writeText(hosts, "127.0.0.1 localhost\n::1 localhost\n");
            }
            File locale = new File(root, "etc/default/locale");
            if (!locale.isFile()) writeText(locale, "LANG=C.UTF-8\nLC_ALL=C.UTF-8\n");
            File aptConf = new File(root, "etc/apt/apt.conf.d/99fgh");
            writeText(aptConf, APT_CONF);
            File sources = new File(root, "etc/apt/sources.list");
            String src = sources.isFile() ? readFile(sources, 8000) : "";
            if (src.trim().isEmpty() || src.contains("https://")) {
                writeText(sources, SOURCES_TUNA);
            }
            writeText(new File(root, "usr/local/bin/fgh-doctor"), DOCTOR);
            writeText(new File(root, "usr/local/bin/fgh-mirror"), MIRROR);
            writeText(new File(root, "usr/local/bin/fgh-info"), INFO);
            writeText(new File(root, "usr/local/bin/fgh-full"), FULL);
            chmod(new File(root, "usr/local/bin/fgh-doctor"), 0755);
            chmod(new File(root, "usr/local/bin/fgh-mirror"), 0755);
            chmod(new File(root, "usr/local/bin/fgh-info"), 0755);
            chmod(new File(root, "usr/local/bin/fgh-full"), 0755);
            chmod(new File(root, "tmp"), 01777);
            // 被杀掉的 apt 会留下锁，下一次直接报 "Could not get lock"
            String[] locks = {"var/lib/apt/lists/lock", "var/lib/dpkg/lock",
                    "var/lib/dpkg/lock-frontend", "var/cache/apt/archives/lock"};
            for (String l : locks) {
                File f = new File(root, l);
                if (f.isFile()) f.delete();
            }
        } catch (Throwable ignored) {}
    }

    private static File linuxBaseMkdir(Context c) {
        File b = base(c);
        if (!b.isDirectory()) b.mkdirs();
        return b;
    }

    private static final String SOURCES_TUNA =
            "deb http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/ jammy main restricted universe multiverse\n"
          + "deb http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/ jammy-updates main restricted universe multiverse\n"
          + "deb http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/ jammy-backports main restricted universe multiverse\n"
          + "deb http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/ jammy-security main restricted universe multiverse\n";

    private static final String APT_CONF =
            "APT::Sandbox::User \"root\";\n"
          + "Acquire::http::Pipeline-Depth \"0\";\n"
          + "Acquire::http::Timeout \"30\";\n"
          + "Acquire::Retries \"3\";\n"
          + "Acquire::ForceIPv4 \"true\";\n"
          + "Acquire::Check-Valid-Until \"false\";\n"
          + "Acquire::Languages \"none\";\n"
          + "Dpkg::Use-Pty \"false\";\n"
          + "Dpkg::Options { \"--force-confdef\"; \"--force-confold\"; };\n";

    private static final String DOCTOR =
            "#!/bin/sh\n"
          + "rm -f /var/lib/apt/lists/lock /var/lib/dpkg/lock /var/lib/dpkg/lock-frontend /var/cache/apt/archives/lock 2>/dev/null\n"
          + "mkdir -p /var/lib/apt/lists/partial /var/cache/apt/archives/partial /var/log/apt /tmp\n"
          + "chmod 1777 /tmp 2>/dev/null\n"
          + "dpkg --configure -a 2>&1 | tail -20\n"
          + "echo \"修复完成：可以重新执行 apt-get update\"\n";

    private static final String MIRROR =
            "#!/bin/sh\n"
          + "case \"$1\" in\n"
          + "  aliyun|ali) M=http://mirrors.aliyun.com/ubuntu-ports/ ;;\n"
          + "  *) M=http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/ ;;\n"
          + "esac\n"
          + "printf 'deb %s jammy main restricted universe multiverse\\ndeb %s jammy-updates main restricted universe multiverse\\ndeb %s jammy-backports main restricted universe multiverse\\ndeb %s jammy-security main restricted universe multiverse\\n' $M $M $M $M > /etc/apt/sources.list\n"
          + "echo \"已切换到 $M\"\n";

    private static final String FULL =
            "#!/bin/sh\n"
          + "exec apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y \\\n"
          + "  ca-certificates curl wget git nano vim-tiny less tree file unzip zip tar gzip bzip2 xz-utils \\\n"
          + "  python3 python3-pip python3-venv sqlite3 jq bc htop procps psmisc net-tools iproute2 dnsutils \\\n"
          + "  openssh-client rsync build-essential gcc g++ make cmake pkg-config libssl-dev zlib1g-dev \\\n"
          + "  libffi-dev libreadline-dev ffmpeg imagemagick nodejs npm\n";

    private static final String INFO = String.join("\n",
            "#!/bin/sh",
            "echo \"=== FGH Linux 状态 ===\"",
            "echo \"系统：$(. /etc/os-release; echo $PRETTY_NAME)\"",
            "echo \"架构：$(uname -m) / proot root\"",
            "echo \"Python：$(python3 --version 2>/dev/null || echo 未安装)\"",
            "echo \"Git：$(git --version 2>/dev/null || echo 未安装)\"",
            "echo \"磁盘：\"",
            "df -h / /mnt/c /mnt/share 2>/dev/null | head -6",
            "echo \"共享目录：/mnt/share -> C:\\\\Share\"",
            "echo \"安装工具链：fgh-full  ·  修 apt：fgh-doctor  ·  换源：fgh-mirror aliyun\"",
            "");

    /** apt/dpkg 前先擦锁、补配置，避免上一次中断把这一次也带崩。 */
    private static String guardApt(String cmd) {
        String t = cmd.trim();
        String low = t.toLowerCase(java.util.Locale.US);
        boolean apt = low.startsWith("apt ") || low.startsWith("apt-get ") || low.startsWith("aptitude ")
                || low.startsWith("dpkg ") || low.startsWith("dpkg-reconfigure ")
                || low.startsWith("sudo apt") || low.startsWith("sudo dpkg");
        if (!apt) return cmd;
        StringBuilder sb = new StringBuilder();
        sb.append("rm -f /var/lib/apt/lists/lock /var/lib/dpkg/lock /var/lib/dpkg/lock-frontend ")
          .append("/var/cache/apt/archives/lock 2>/dev/null; ");
        if (low.contains("install") || low.contains("upgrade") || low.contains("dist-upgrade")) {
            sb.append("dpkg --configure -a >/dev/null 2>&1; ");
        }
        sb.append(cmd);
        return sb.toString();
    }

    // ───────────────────────── 杂项 ─────────────────────────

    private static void chmod(File f, int mode) {
        try {
            if (!f.exists()) return;
            android.system.Os.chmod(f.getAbsolutePath(), mode);
        } catch (Throwable ignored) {}
    }

    private static void writeText(File f, String s) throws IOException {
        File p = f.getParentFile();
        if (p != null && !p.isDirectory()) p.mkdirs();
        try (OutputStream out = new java.io.FileOutputStream(f)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** 输出里去掉 ANSI 控制符，TextView 直接显示不会花。 */
    public static String stripAnsi(String s) {
        if (s == null) return "";
        return s.replaceAll("\u001B\\[[;\\d?]*[ -/]*[@-~]", "")
                .replaceAll("\u001B\\][^\u0007]*\u0007", "")
                .replace("\r", "");
    }

    public static String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024) return String.format(java.util.Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0);
        return String.format(java.util.Locale.US, "%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0);
    }

    public static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        File[] list = f.listFiles();
        if (list != null) for (File x : list) n += dirSize(x);
        return n;
    }

    public static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] list = f.listFiles();
            if (list != null) for (File x : list) deleteTree(x);
        }
        f.delete();
    }

    /** 从 rootfs 里读一个小文件（读不到返回空串）。 */
    public static String readFile(File f, int maxBytes) {
        try (InputStream in = new java.io.FileInputStream(f)) {
            byte[] buf = new byte[Math.min(maxBytes, Math.max(1, in.available()))];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8) : "";
        } catch (Throwable t) {
            return "";
        }
    }
}
