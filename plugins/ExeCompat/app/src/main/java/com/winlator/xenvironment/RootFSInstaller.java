package com.winlator.xenvironment;

import android.content.Context;
import android.os.Build;
import android.os.StatFs;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.winlator.R;
import com.winlator.SettingsFragment;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.execompat.CrashStore;
import com.winlator.execompat.RuntimeArch;
import com.winlator.core.AppUtils;
import com.winlator.core.DownloadProgressDialog;
import com.winlator.core.FileUtils;
import com.winlator.core.PreloaderDialog;
import com.winlator.core.TarCompressorUtils;
import com.winlator.core.WineInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public abstract class RootFSInstaller {
    public static final byte LATEST_VERSION = 28; // 0031 clean rootfs + same-length wine socket path patch
    public static final byte UPDATE_WINEPREFIX_VERSION = 16; // set it if main wine version change
    public static final String FILENAME = "rootfs.txz";
    public static final String FILENAME_X86_64 = "rootfs-x86_64.txz";

    public static String rootfsFileName() {
        return RuntimeArch.isX86() ? FILENAME_X86_64 : FILENAME;
    }

    public static boolean isX86_64() {
        return RuntimeArch.isX86();
    }

    private static void resetContainerRFSVersions(Context context) {
        ContainerManager manager = new ContainerManager(context);
        for (Container container : manager.getContainers()) {
            try {
                String rfsVersion = container.getExtra("rfsVersion");
                String wineVersion = container.getWineVersion();
                if (rfsVersion != null && !rfsVersion.isEmpty() && WineInfo.isMainWineVersion(wineVersion)
                        && Short.parseShort(rfsVersion) <= UPDATE_WINEPREFIX_VERSION) {
                    container.putExtra("wineprefixNeedsUpdate", "t");
                }
                container.putExtra("rfsVersion", null);
                container.saveData();
            }
            catch (Throwable ignored) {}
        }
    }

    public interface InstallListener {
        void onInstallResult(boolean success, String message);
    }

    public static void install(final AppCompatActivity activity) {
        install(activity, null);
    }

    public static void install(final AppCompatActivity activity, final InstallListener listener) {
        final String assetName = rootfsFileName();
        final RootFS rootFS = RootFS.find(activity);
        final File rootDir = rootFS.getRootDir();
        CrashStore.resetTrace(activity);
        CrashStore.trace(activity, "初始化开始 asset=" + assetName + " root=" + rootDir.getAbsolutePath());

        try {
            activity.getAssets().open(assetName).close();
        }
        catch (Exception e) {
            CrashStore.trace(activity, "资产打开失败: " + e);
            fail(activity, listener, "安装包内缺少系统文件 " + assetName, e);
            return;
        }

        StatFs statFs = new StatFs(rootDir.getParentFile() != null ? rootDir.getParentFile().getPath() : rootDir.getPath());
        long freeBytes = statFs.getAvailableBytes();
        CrashStore.trace(activity, "可用空间 " + (freeBytes / 1024L / 1024L) + " MB");
        // 解压后实际体积：arm64 rootfs 约 394 MB，x86_64 rootfs 约 894 MB，还要留系统余量。
        long requiredBytes = isX86_64() ? 1400L * 1024L * 1024L : 900L * 1024L * 1024L;
        if (freeBytes < requiredBytes) {
            CrashStore.trace(activity, "空间不足，终止");
            fail(activity, listener, "存储空间不足：本次需要约 " + (requiredBytes / 1024L / 1024L)
                    + " MB 可用空间，当前仅 " + (freeBytes / 1024L / 1024L) + " MB。请清理后重试。", null);
            return;
        }

        AppUtils.keepScreenOn(activity);
        SettingsFragment.resetPreferenceVersions(activity);

        final DownloadProgressDialog dialog = new DownloadProgressDialog(activity);
        dialog.show(R.string.installing_system_files);
        dialog.setTitle("正在安装系统文件 · " + assetName + " (" + RuntimeArch.label() + ")");

        CrashStore.trace(activity, "显示安装进度页");
        Executors.newSingleThreadExecutor().execute(() -> {
            final long startedAt = System.currentTimeMillis();
            String error = null;
            boolean success = false;
            try {
                CrashStore.trace(activity, "清理旧 rootfs");
                clearRootDir(rootDir);
                CrashStore.trace(activity, "清理完成，开始解压");
                final long estimatedTotal = Math.max(1L, assetSize(activity, assetName) * 4L);
                final AtomicLong totalSizeRef = new AtomicLong();
                final AtomicInteger filesRef = new AtomicInteger();
                final AtomicInteger lastProgress = new AtomicInteger(-1);
                final AtomicLong lastUiUpdate = new AtomicLong(0);
                success = TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, activity, assetName, rootDir, (file, size) -> {
                    filesRef.incrementAndGet();
                    if (size > 0) {
                        long totalSize = totalSizeRef.addAndGet(size);
                        final int progress = (int)Math.min(99, ((float)totalSize / estimatedTotal) * 100);
                        long now = System.currentTimeMillis();
                        if (progress != lastProgress.get() && now - lastUiUpdate.get() >= 400) {
                            lastProgress.set(progress);
                            lastUiUpdate.set(now);
                            if (progress % 10 == 0) CrashStore.trace(activity, "解压进度 " + progress + "%");
                            final String relative = file.getAbsolutePath().replace(rootDir.getAbsolutePath(), "");
                            activity.runOnUiThread(() -> {
                                if (activity.isFinishing() || activity.isDestroyed()) return;
                                dialog.setProgress(progress);
                                dialog.setTitle("正在释放 " + (relative.isEmpty() ? assetName : relative));
                                dialog.setDetail(com.winlator.execompat.ExeText.releaseFiles(filesRef.get(), progress));
                            });
                        }
                    }
                    return file;
                });
                CrashStore.trace(activity, "解压结束 success=" + success + (success ? "" : " 原因=" + TarCompressorUtils.getLastError()));
                if (success) {
                    if (!new File(rootDir, "opt/wine/bin/wine").exists()) {
                        success = false;
                        error = "系统文件解压完成，但 Wine 主程序缺失";
                    }
                    else if (isX86_64() && !new File(rootDir, "usr/local/bin/proot-loader").exists()) {
                        success = false;
                        error = "系统文件解压完成，但 x86_64 启动器缺失";
                    }
                    else if (!isX86_64() && !TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, activity, "wine_socket_patch.txz", rootDir)) {
                        success = false;
                        error = "系统文件解压完成，但 Wine 服务端路径修复失败";
                    }
                    else {
                        String problem = IntegrityVerifier.verify(activity, rootDir);
                        if (problem != null) {
                            success = false;
                            error = problem;
                        }
                        CrashStore.trace(activity, "校验通过，写入 rfs 版本");
                        // 先落版本号：即使旧容器数据异常，也不会把一次成功的解压判成失败而反复重装。
                        rootFS.createRFSVersionFile(LATEST_VERSION);
                        FileUtils.writeString(new File(rootDir, ".rfs_arch"), RuntimeArch.selected());
                        try {
                            resetContainerRFSVersions(activity);
                        }
                        catch (Throwable t) {
                            CrashStore.trace(activity, "重置旧容器版本失败（已忽略）: " + t.getClass().getSimpleName() + ": " + t.getMessage());
                        }
                        long wineLen = new File(rootDir, "opt/wine/bin/wine").length();
                        CrashStore.trace(activity, "wine 大小 " + wineLen + " B，rfs 版本 " + rootFS.getVersion());
                        if (wineLen < 1024) {
                            success = false;
                            error = "系统文件不完整：Wine 主程序只有 " + wineLen + " 字节";
                        }
                    }
                }
                else {
                    // 解压失败时删除半成品，避免占着几百 MB 导致下次重试空间更少。
                    CrashStore.trace(activity, "解压失败，删除半成品 rootfs");
                    try { FileUtils.delete(rootDir); } catch (Throwable ignored) {}
                    String detail = TarCompressorUtils.getLastError();
                    error = "系统文件解压失败" + (detail.isEmpty() ? "（XZ 数据损坏或存储空间不足）" : "：" + detail);
                }
            }
            catch (Throwable t) {
                CrashStore.trace(activity, "安装异常 " + t.getClass().getSimpleName() + ": " + t.getMessage());
                success = false;
                error = "系统文件安装异常：" + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            }
            final boolean finalSuccess = success;
            final String finalError = error;
            final long elapsed = System.currentTimeMillis() - startedAt;
            CrashStore.trace(activity, "回调 UI success=" + finalSuccess + " elapsed=" + elapsed + "ms");
            activity.runOnUiThread(() -> {
                dialog.close();
                if (finalSuccess) {
                    AppUtils.showToast(activity, "兼容引擎初始化完成（" + (elapsed / 1000) + " 秒）");
                    if (listener != null) listener.onInstallResult(true, null);
                }
                else {
                    if (listener != null) listener.onInstallResult(false, finalError);
                    else showInstallError(activity, finalError);
                }
            });
        });
    }

    private static long assetSize(Context context, String assetName) {
        try {
            return context.getAssets().openFd(assetName).getLength();
        }
        catch (Exception e) {
            return 1;
        }
    }

    private static void fail(AppCompatActivity activity, InstallListener listener, String message, Throwable t) {
        String detail = t == null ? message : message + "（" + t.getClass().getSimpleName() + "）";
        activity.runOnUiThread(() -> {
            if (listener != null) listener.onInstallResult(false, detail);
            else showInstallError(activity, detail);
        });
    }

    private static void showInstallError(AppCompatActivity activity, String message) {
        try {
            new AlertDialog.Builder(activity)
                .setTitle("初始化失败")
                .setMessage(message + "\n\nABI：" + (Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown")
                        + "\n系统文件：" + rootfsFileName())
                .setPositiveButton("重试", (d, w) -> install(activity))
                .setNegativeButton("关闭", null)
                .show();
        }
        catch (Exception e) {
            AppUtils.showToast(activity, message);
        }
    }

    public static void installIfNeeded(final AppCompatActivity activity) {
        installIfNeeded(activity, null);
    }

    public static void installIfNeeded(final AppCompatActivity activity, final InstallListener listener) {
        RootFS rootFS = RootFS.find(activity);
        if (rootFS.isUsable() && rootFS.getVersion() >= LATEST_VERSION) {
            if (listener != null) activity.runOnUiThread(() -> listener.onInstallResult(true, null));
        }
        else install(activity, listener);
    }

    private static void clearOptDir(File optDir) {
        File[] files = optDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().equals("installed-wine")) continue;
                FileUtils.delete(file);
            }
        }
    }

    private static void clearRootDir(File rootDir) {
        if (rootDir.isDirectory()) {
            File[] files = rootDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        String name = file.getName();
                        if (name.equals("home") || name.equals("opt")) {
                            if (name.equals("opt")) clearOptDir(file);
                            continue;
                        }
                    }
                    FileUtils.delete(file);
                }
            }
        }
        else rootDir.mkdirs();
    }

    public static void generateCompactContainerPattern(final AppCompatActivity activity) {
        AppUtils.keepScreenOn(activity);
        PreloaderDialog preloaderDialog = new PreloaderDialog(activity);
        preloaderDialog.show(R.string.loading);
        Executors.newSingleThreadExecutor().execute(() -> {
            File[] srcFiles, dstFiles;
            File rootDir = RootFS.find(activity).getRootDir();
            File wineSystem32Dir = new File(rootDir, "/opt/wine/lib/wine/x86_64-windows");
            File wineSysWoW64Dir = new File(rootDir, "/opt/wine/lib/wine/i386-windows");

            File containerPatternDir = new File(activity.getCacheDir(), "container_pattern");
            FileUtils.delete(containerPatternDir);
            TarCompressorUtils.extract(TarCompressorUtils.Type.XZ, activity, "container_pattern.txz", containerPatternDir);

            File containerSystem32Dir = new File(containerPatternDir, ".wine/drive_c/windows/system32");
            File containerSysWoW64Dir = new File(containerPatternDir, ".wine/drive_c/windows/syswow64");

            dstFiles = containerSystem32Dir.listFiles();
            srcFiles = wineSystem32Dir.listFiles();

            ArrayList<String> system32Files = new ArrayList<>();
            ArrayList<String> syswow64Files = new ArrayList<>();

            for (File dstFile : dstFiles) {
                for (File srcFile : srcFiles) {
                    if (dstFile.getName().equals(srcFile.getName())) {
                        if (FileUtils.contentEquals(srcFile, dstFile)) system32Files.add(srcFile.getName());
                        break;
                    }
                }
            }

            dstFiles = containerSysWoW64Dir.listFiles();
            srcFiles = wineSysWoW64Dir.listFiles();

            for (File dstFile : dstFiles) {
                for (File srcFile : srcFiles) {
                    if (dstFile.getName().equals(srcFile.getName())) {
                        if (FileUtils.contentEquals(srcFile, dstFile)) syswow64Files.add(srcFile.getName());
                        break;
                    }
                }
            }

            try {
                JSONObject data = new JSONObject();

                JSONArray system32JSONArray = new JSONArray();
                for (String name : system32Files) {
                    FileUtils.delete(new File(containerSystem32Dir, name));
                    system32JSONArray.put(name);
                }
                data.put("system32", system32JSONArray);

                JSONArray syswow64JSONArray = new JSONArray();
                for (String name : syswow64Files) {
                    FileUtils.delete(new File(containerSysWoW64Dir, name));
                    syswow64JSONArray.put(name);
                }
                data.put("syswow64", syswow64JSONArray);

                FileUtils.writeString(new File(activity.getCacheDir(), "common_dlls.json"), data.toString());

                File outputFile = new File(activity.getCacheDir(), "container_pattern.txz");
                FileUtils.delete(outputFile);
                TarCompressorUtils.compress(TarCompressorUtils.Type.XZ, new File(containerPatternDir, ".wine"), outputFile, 6);

                FileUtils.delete(containerPatternDir);
                preloaderDialog.closeOnUiThread();
            }
            catch (JSONException e) {}
        });
    }
}
