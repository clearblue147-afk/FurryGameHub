package com.winlator.xenvironment.components;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.os.Build;

import androidx.preference.PreferenceManager;

import com.winlator.box64.Box64Preset;
import com.winlator.box64.Box64PresetManager;
import com.winlator.core.Callback;
import com.winlator.core.DefaultVersion;
import com.winlator.core.EnvVars;
import com.winlator.core.FileUtils;
import com.winlator.core.GeneralComponents;
import com.winlator.core.LocaleHelper;
import com.winlator.core.ProcessHelper;
import com.winlator.widget.LogView;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xenvironment.EnvironmentComponent;
import com.winlator.xenvironment.RootFS;
import com.winlator.xenvironment.RootFSInstaller;

import java.io.File;
import java.util.List;

public class GuestProgramLauncherComponent extends EnvironmentComponent {
    private String guestExecutable;
    private static int pid = -1;
    private EnvVars envVars;
    private String box64Preset = Box64Preset.CONSERVATIVE;
    private Callback<Integer> terminationCallback;
    private static final Object lock = new Object();

    @Override
    public void start() {
        synchronized (lock) {
            stop();
            if (!isX86_64()) {
                extractBox64File();
                copyDefaultBox64RCFile();
                File box64 = new File(environment.getRootFS().getRootDir(), "usr/local/bin/box64");
                if (!box64.isFile()) throw new IllegalStateException("缺少 box64：解压后 " + box64.getAbsolutePath() + " 不存在");
                if (box64.length() < 1024) throw new IllegalStateException("box64 文件不完整: " + box64.length() + " 字节");
                FileUtils.chmod(box64, 0755);
                if (!box64.canExecute()) throw new IllegalStateException("box64 没有执行权限");
            }
            else {
                File loader = new File(environment.getRootFS().getRootDir(), "usr/local/bin/proot-loader");
                if (!loader.isFile()) throw new IllegalStateException("x86_64 缺少 proot-loader");
            }
            pid = execGuestProgram();
            if (pid <= 0) throw new IllegalStateException("启动进程失败: " + ProcessHelper.getLastError());
        }
    }

    @Override
    public void stop() {
        synchronized (lock) {
            if (pid != -1) {
                Process.killProcess(pid);
                pid = -1;
            }
        }
    }

    public Callback<Integer> getTerminationCallback() {
        return terminationCallback;
    }

    public void setTerminationCallback(Callback<Integer> terminationCallback) {
        this.terminationCallback = terminationCallback;
    }

    public String getGuestExecutable() {
        return guestExecutable;
    }

    public void setGuestExecutable(String guestExecutable) {
        this.guestExecutable = guestExecutable;
    }

    public EnvVars getEnvVars() {
        return envVars;
    }

    public void setEnvVars(EnvVars envVars) {
        this.envVars = envVars;
    }

    public String getBox64Preset() {
        return box64Preset;
    }

    public void setBox64Preset(String box64Preset) {
        this.box64Preset = box64Preset;
    }

    private boolean isX86_64() {
        return RootFSInstaller.isX86_64();
    }

    private int execGuestProgram() {
        RootFS rootFS = environment.getRootFS();
        File rootDir = rootFS.getRootDir();

        EnvVars envVars = new EnvVars();
        String command;

        // Wine 编译期把服务端目录写死为旧包名；0031 用同长度路径替换为应用私有 tmp。
        // 这里保证该目录存在，否则 wineserver 会在 mkdir .wine-<uid> 时直接退出 1。
        File appTmp = new File(environment.getContext().getApplicationInfo().dataDir, "tmp");
        if (!appTmp.isDirectory()) appTmp.mkdirs();
        FileUtils.chmod(appTmp, 0771);

        // 0038：等长路径补丁把 wine/libxcb 里的 tmp 改成了 <data>/tmp//，而 X 服务器的 socket
        // 实际建在 <rootfs>/tmp/.X11-unix/X0。两边对不上，wine 的 X11 驱动就打不开显示
        // （nodrv_CreateWindow Application tried to create a window, but no driver could be loaded）。
        // 这里把 <data>/tmp/.X11-unix 指回 rootfs，让两边指同一个目录。
        try {
            File rootTmp = new File(rootDir, "tmp");
            File rootX11 = new File(rootTmp, ".X11-unix");
            if (!rootX11.isDirectory()) rootX11.mkdirs();
            File linkX11 = new File(appTmp, ".X11-unix");
            if (!linkX11.exists()) {
                android.system.Os.symlink(rootX11.getAbsolutePath(), linkX11.getAbsolutePath());
            }
            ProcessHelper.noteHeader("x11 socket: " + rootX11.getAbsolutePath() + " <- " + linkX11.getAbsolutePath()
                    + " (ok=" + linkX11.exists() + ")");
        }
        catch (Throwable t) {
            ProcessHelper.noteHeader("x11 socket 链接失败: " + t);
        }

        if (isX86_64()) {
            String root = rootDir.getPath();
            String nativeDir = environment.getContext().getApplicationInfo().nativeLibraryDir;
            envVars.put("HOME", "/home/" + RootFS.USER);
            envVars.put("USER", RootFS.USER);
            envVars.put("TMPDIR", "/tmp");
            envVars.put("DISPLAY", ":0");
            envVars.put("PATH", "/opt/wine/bin:/usr/local/bin:/usr/bin:/bin");
            envVars.put("LD_LIBRARY_PATH", "/usr/lib/x86_64-linux-gnu:/opt/wine/lib");
            envVars.put("WINEPREFIX", "/home/" + RootFS.USER + "/.wine");
            envVars.put("WINEDATADIR", "/opt/wine/share/wine");
            envVars.put("WINEDLLPATH", "/opt/wine/lib/wine/x86_64-unix:/opt/wine/lib/wine/x86_64-windows");
            envVars.put("WINELOADER", "/opt/wine/bin/wine");
            envVars.put("WINEARCH", "win64");
            envVars.put("PROOT_LOADER", root + "/usr/local/bin/proot-loader");
            envVars.put("PROOT_TMP_DIR", root + "/tmp");
            envVars.put("ANDROID_SYSVSHM_SERVER", UnixSocketConfig.SYSVSHM_SERVER_PATH);

            String guest = guestExecutable == null ? "" : guestExecutable;
            if (guest.startsWith("wine ")) guest = guest.substring(5);

            command = nativeDir + "/libproot.so"
                + " -r " + root
                + " -b /dev -b /proc -b /sys"
                + " -w / /opt/wine/bin/wine " + guest;
        }
        else {
            addBox64EnvVars(envVars);
            envVars.put("HOME", rootDir + RootFS.HOME_PATH);
            envVars.put("USER", RootFS.USER);
            envVars.put("WINEPREFIX", rootDir + RootFS.HOME_PATH + "/.wine");
            envVars.put("WINESERVER", rootDir + "/opt/wine/bin/wineserver");
            // rootfs 内 Wine 编译期写死了旧包名 /data/data/com.winlator。
            // 不要改 ELF 字符串，否则会破坏动态段偏移；统一用环境变量覆盖。
            envVars.put("WINEDATADIR", rootDir + "/opt/wine/share/wine");
            envVars.put("WINEDLLPATH", rootDir + "/opt/wine/lib/wine/x86_64-unix:" + rootDir + "/opt/wine/lib/wine/x86_64-windows");
            envVars.put("WINELOADER", rootDir + "/opt/wine/bin/wine");
            envVars.put("WINEARCH", "win64");
            envVars.put("TMPDIR", rootDir + "/tmp");
            envVars.put("DISPLAY", ":0");
            // rootfs 里带了 etc/fonts/fonts.conf，但没 chroot 时 fontconfig 只会找 /etc/fonts，
            // 所以每个进程都刷 "Cannot load default config file"。显式指过去。
            envVars.put("FONTCONFIG_FILE", rootDir + "/etc/fonts/fonts.conf");
            envVars.put("FONTCONFIG_PATH", rootDir + "/etc/fonts");
            envVars.put("PATH", rootDir + rootFS.getWinePath() + "/bin:" + rootDir + "/usr/local/bin:" + rootDir + "/usr/bin");
            envVars.put("LD_LIBRARY_PATH", rootFS.getLibDir().getPath());
            envVars.put("BOX64_LD_LIBRARY_PATH", rootDir + "/usr/lib/x86_64-linux-gnu:"
                    + rootDir + "/usr/lib64:" + rootDir + "/opt/wine/lib/wine/x86_64-unix");
            envVars.put("ANDROID_SYSVSHM_SERVER", rootDir + UnixSocketConfig.SYSVSHM_SERVER_PATH);
            command = rootDir + "/usr/local/bin/box64 " + guestExecutable;
            try {
                android.content.SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(environment.getContext());
                if (prefs.getBoolean("startup_probe", true)) runStartupProbes(rootDir, envVars);
            }
            catch (Throwable t) {
                ProcessHelper.noteHeader("自检异常: " + t);
            }
        }

        LocaleHelper.setEnvVars(envVars);
        File shmDir = new File(rootDir, "/tmp/shm");
        if (!shmDir.isDirectory()) shmDir.mkdirs();

        if (this.envVars != null) envVars.putAll(this.envVars);

        // Android 的 /dev 是只读 tmpfs，设备上通常没有 /dev/shm；容器里也没有 proc 挂载可以补。
        // Wine 的 esync 会 shm_open("/wine-xxx-esync") 建共享映射，失败后 wineserver 拿着 -1 的 fd
        // 继续 expand page，最后在 box64 里以 SIGSEGV/SIGBUS 退出（0031 真机就是这个 1 + Signal 17）。
        // 检测不到 /dev/shm 就强制关掉 esync/fsync，退回 socket 同步，功能不受影响，只损失一点同步性能。
        if (!new File("/dev/shm").isDirectory()) {
            envVars.put("WINEESYNC", "0");
            envVars.put("WINEFSYNC", "0");
        }

        return ProcessHelper.exec(command, envVars, rootDir, (status) -> {
            synchronized (lock) {
                pid = -1;
            }
            if (terminationCallback != null) terminationCallback.call(status);
        });
    }


    /**
     * 0036：启动前逐层自检，结果写进日志“启动现场”。
     * 这一版真机日志里除了 box64 的 SIGCHLD 刷屏和 fontconfig 报错，Wine 一句话都没输出，
     * 光看那个没法判断是 box64 跑不动 wine，还是 wine 起来了但 explorer/winhandler 失败。
     * 所以每次启动先跑三条探针，把断点钉死在具体一层。
     */
    private void runStartupProbes(File rootDir, EnvVars envVars) {
        String box64 = rootDir + "/usr/local/bin/box64";
        String winePath = rootDir + "/opt/wine/bin/wine";
        ProcessHelper.noteHeader(probe("box64 --version", new String[]{box64, "--version"}, envVars, rootDir, 8000));
        ProcessHelper.noteHeader(probe("wine --version", new String[]{box64, winePath, "--version"}, envVars, rootDir, 20000));
        ProcessHelper.noteHeader(probe("wine cmd /c echo ok", new String[]{box64, winePath, "cmd", "/c", "echo", "ok"}, envVars, rootDir, 40000));
        // explorer 单独跑 8 秒：如果它自己就秒退，说明桌面建不起来，跟具体 exe 无关。
        ProcessHelper.noteHeader(probeKeepAlive("wine explorer /desktop=probe,1280x720", new String[]{box64, winePath, "explorer", "/desktop=probe,1280x720"}, envVars, rootDir, 8000));
    }


    /** 起进程后观察 8 秒：还活着说明这一层没问题，秒退就把退出码和输出记下来。 */
    private String probeKeepAlive(String label, String[] cmd, EnvVars envVars, File dir, int aliveMs) {
        StringBuilder out = new StringBuilder();
        java.lang.Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd).directory(dir);
            pb.redirectErrorStream(true);
            for (String name : envVars) pb.environment().put(name, envVars.get(name));
            process = pb.start();
            final java.lang.Process fp = process;
            Thread reader = new Thread(() -> {
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(fp.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        synchronized (out) {
                            if (out.length() < 3000) out.append(line).append('\n');
                        }
                    }
                }
                catch (Throwable ignored) {}
            });
            reader.setDaemon(true);
            reader.start();
            if (process.waitFor(aliveMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                return label + " => 已退出 exit " + process.exitValue() + "\n" + out;
            }
            process.destroyForcibly();
            return label + " => 存活 " + aliveMs + "ms 后被结束\n" + out;
        }
        catch (Throwable t) {
            return label + " => 异常 " + t;
        }
        finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    private String probe(String label, String[] cmd, EnvVars envVars, File dir, int timeoutMs) {
        StringBuilder out = new StringBuilder();
        java.lang.Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd).directory(dir);
            pb.redirectErrorStream(true);
            for (String name : envVars) pb.environment().put(name, envVars.get(name));
            process = pb.start();
            final java.lang.Process fp = process;
            Thread reader = new Thread(() -> {
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(fp.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        synchronized (out) {
                            if (out.length() < 6000) out.append(line).append('\n');
                        }
                    }
                }
                catch (Throwable ignored) {}
            });
            reader.setDaemon(true);
            reader.start();
            boolean done = process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (!done) {
                process.destroyForcibly();
                return label + " => 超时(" + timeoutMs + "ms)\n" + out;
            }
            reader.join(600);
            return label + " => exit " + process.exitValue() + "\n" + out;
        }
        catch (Throwable t) {
            return label + " => 异常 " + t;
        }
        finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    private void extractBox64File() {
        Context context = environment.getContext();
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        String box64Version = preferences.getString("box64_version", DefaultVersion.BOX64);
        String currentBox64Version = preferences.getString("current_box64_version", "");
        String assetMarker = String.valueOf(com.winlator.core.AppUtils.getVersionCode(context)) + "/" + box64Version;
        String currentMarker = preferences.getString("current_box64_asset_marker", "");

        File box64File = new File(environment.getRootFS().getRootDir(), "usr/local/bin/box64");
        if (!assetMarker.equals(currentMarker) || !box64Version.equals(currentBox64Version) || !box64File.isFile()) {
            GeneralComponents.extractFile(GeneralComponents.Type.BOX64, context, box64Version, DefaultVersion.BOX64);
            preferences.edit().putString("current_box64_version", box64Version)
                    .putString("current_box64_asset_marker", assetMarker).apply();
        }
    }

    private void copyDefaultBox64RCFile() {
        Context context = environment.getContext();
        RootFS rootFS = environment.getRootFS();
        FileUtils.copy(context, "box64/default.box64rc", new File(rootFS.getRootDir(), "/etc/config.box64rc"));
    }

    private void addBox64EnvVars(EnvVars envVars) {
        Context context = environment.getContext();
        RootFS rootFS = environment.getRootFS();
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        int box64Logs = preferences.getInt("box64_logs", 0);
        boolean saveToFile = preferences.getBoolean("save_logs_to_file", false);

        envVars.put("BOX64_NOBANNER", box64Logs >= 1 ? "0" : "1");
        envVars.put("BOX64_DYNAREC", preferences.getBoolean("box64_dynarec", true) ? "1" : "0");
        envVars.put("BOX64_DYNACACHE", "0");
        envVars.put("BOX64_SHOWSEGV", "1");

        if (box64Logs >= 1) {
            envVars.put("BOX64_LOG", "1");
            envVars.put("BOX64_DYNAREC_MISSING", "1");

            if (box64Logs == 2) {
                envVars.put("BOX64_SHOWSEGV", "1");
                envVars.put("BOX64_DLSYM_ERROR", "1");
                envVars.put("BOX64_TRACE_FILE", "stderr");

                if (saveToFile) {
                    File parent = (new File(preferences.getString("log_file", LogView.getLogFile().getPath()))).getParentFile();
                    if (parent != null && parent.isDirectory()) {
                        File traceDir = new File(parent, "trace");
                        if (!traceDir.isDirectory()) traceDir.mkdirs();
                        FileUtils.clear(traceDir);

                        envVars.put("BOX64_TRACE_FILE", traceDir+"/box64-%pid.txt");
                    }
                }
            }
        }

        envVars.putAll(Box64PresetManager.getEnvVars(context, box64Preset));
        envVars.put("BOX64_DYNAREC", preferences.getBoolean("box64_dynarec", true) ? "1" : "0");
        envVars.put("BOX64_SHOWSEGV", "1");

        File box64RCFile = new File(rootFS.getRootDir(), "/etc/config.box64rc");
        envVars.put("BOX64_RCFILE", box64RCFile.getPath());
    }

    @Override
    public void onPause() {
        synchronized (lock) {
            if (pid != -1) {
                List<ProcessHelper.PStat> processes = ProcessHelper.getChildProcesses();
                for (int i = processes.size()-1; i >= 0; i--) {
                    ProcessHelper.PStat process = processes.get(i);
                    if (process.guestProcess && process.state != ProcessHelper.PState.STOPPED) {
                        ProcessHelper.suspendProcess(process.pid);
                    }
                }
            }
        }
    }

    @Override
    public void onResume() {
        synchronized (lock) {
            if (pid != -1) {
                List<ProcessHelper.PStat> processes = ProcessHelper.getChildProcesses();
                for (int i = 0; i < processes.size(); i++) {
                    ProcessHelper.PStat process = processes.get(i);
                    if (process.guestProcess && process.state == ProcessHelper.PState.STOPPED) {
                        ProcessHelper.resumeProcess(process.pid);
                    }
                }
            }
        }
    }
}