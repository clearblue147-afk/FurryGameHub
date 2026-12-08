package com.winlator.core;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.winlator.R;
import com.winlator.execompat.ExeText;

public class PreloaderDialog {
    private final Activity activity;
    private Dialog dialog;
    private volatile String stage = "准备运行环境…";
    private volatile boolean failed = false;
    private Runnable retryAction, exitAction;

    public PreloaderDialog(Activity activity) {
        this.activity = activity;
    }

    /**
     * 0048：修复切后台时 WindowManager.BadTokenException: Unable to add window。
     * Activity 已不在前台 / 已 destroyed 时直接放弃弹窗（失败信息仍然会写进 Download 日志），
     * 任何情况下都不让弹窗把进程带崩。
     */
    private void safeShow() {
        try {
            if (activity == null || activity.isFinishing()) return;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.JELLY_BEAN_MR1 && activity.isDestroyed()) return;
            if (dialog == null) return;
            if (dialog.isShowing()) return;
            dialog.show();
        }
        catch (android.view.WindowManager.BadTokenException e) {
            com.winlator.core.ProcessHelper.noteHeader("弹窗跳过：Activity 不在前台（" + e.getClass().getSimpleName() + "）");
        }
        catch (Throwable t) {
            com.winlator.core.ProcessHelper.noteHeader("弹窗异常已忽略：" + t);
        }
    }

    private void create() {
        if (dialog != null) return;
        dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setContentView(R.layout.preloader_dialog);

        Window window = dialog.getWindow();
        if (window != null) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }
    }

    public synchronized void show(int textResId) {
        if (isShowing()) return;
        close();
        if (dialog == null) create();
        ((TextView)dialog.findViewById(R.id.Title)).setText(ExeText.startTitle());
        ((TextView)dialog.findViewById(R.id.Status)).setText(ExeText.preparing());
        ProgressBar bar = dialog.findViewById(R.id.Progress);
        failed = false;
        if (bar != null) bar.setProgress(0);
        TextView percent = dialog.findViewById(R.id.Percent);
        if (percent != null) percent.setText("0%");
        safeShow();
    }

    public synchronized void setProgress(int value, String stage) {
        if (dialog == null || !dialog.isShowing()) return;
        int p = Math.max(0, Math.min(100, value));
        ProgressBar bar = dialog.findViewById(R.id.Progress);
        TextView status = dialog.findViewById(R.id.Status);
        TextView percent = dialog.findViewById(R.id.Percent);
        if (bar != null) bar.setProgress(p);
        if (percent != null) percent.setText(p + "%");
        if (stage != null && !stage.isEmpty()) this.stage = stage;
        if (status != null && stage != null && !stage.isEmpty()) status.setText(stage);
    }

    public void setProgressOnUiThread(final int value, final String stage) {
        activity.runOnUiThread(() -> setProgress(value, stage));
    }

    public synchronized void setProgress(int value) {
        setProgress(value, null);
    }

    public void updateStageOnUiThread(final String stage) {
        activity.runOnUiThread(() -> {
            if (dialog != null && dialog.isShowing()) {
                TextView status = dialog.findViewById(R.id.Status);
                if (status != null) status.setText(stage);
            }
        });
    }

    public void showOnUiThread(final int textResId) {
        activity.runOnUiThread(() -> show(textResId));
    }

    public String getStage() { return stage; }

    public void setFailureActions(Runnable retry, Runnable exit) {
        this.retryAction = retry;
        this.exitAction = exit;
    }

    public void showFailureOnUiThread(final String message) {
        activity.runOnUiThread(() -> showFailure(message));
    }

    public synchronized void showFailure(String message) {
        if (dialog == null) create();
        ((TextView)dialog.findViewById(R.id.Title)).setText(ExeText.startFailed());
        TextView status = dialog.findViewById(R.id.Status);
        status.setText(message);
        MaxHeightScrollView statusScroll = dialog.findViewById(R.id.StatusScroll);
        if (statusScroll != null) statusScroll.post(() -> statusScroll.fullScroll(View.FOCUS_UP));
        ((ProgressBar)dialog.findViewById(R.id.Progress)).setProgress(100);
        ((TextView)dialog.findViewById(R.id.Percent)).setText("×");
        TextView copy = dialog.findViewById(R.id.BtnCopy);
        if (copy != null) {
            copy.setText(ExeText.copyLog());
            copy.setVisibility(View.VISIBLE);
            copy.setOnClickListener(v -> {
                String full = buildFullLog(message);
                android.content.ClipboardManager cm = (android.content.ClipboardManager)activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("EXE Compat log", full));
                }
                String saved = exportLog(full);
                String tip = saved != null ? ExeText.logSaved(saved) : ExeText.logCopied();
                android.widget.Toast.makeText(activity, tip, android.widget.Toast.LENGTH_LONG).show();
            });
        }
        View actions = dialog.findViewById(R.id.FailureActions);
        if (actions != null) {
            actions.setVisibility(View.VISIBLE);
            ((android.widget.Button)actions.findViewById(R.id.BtnRetry)).setText(ExeText.retry());
            ((android.widget.Button)actions.findViewById(R.id.BtnExit)).setText(ExeText.exit());
            actions.findViewById(R.id.BtnRetry).setOnClickListener(v -> {
                close();
                if (retryAction != null) retryAction.run();
            });
            actions.findViewById(R.id.BtnExit).setOnClickListener(v -> {
                close();
                if (exitAction != null) exitAction.run();
                else activity.finish();
            });
        }
        failed = true;
        // 0035：失败即自动写一份完整日志到 Download，用户直接去文件管理器取，不必再点“复制日志”。
        try {
            String autoSaved = exportLog(buildFullLog(message));
            if (autoSaved != null) status.append("\n\n完整日志已保存：" + autoSaved);
        }
        catch (Throwable ignored) {}
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnCancelListener(d -> activity.finish());
        dialog.setOnDismissListener(d -> { if (failed) activity.finish(); });
        if (!dialog.isShowing()) safeShow();
    }

    /** 拼出可复现的完整现场：时间、设备、ABI、box64 与全部进程输出。 */
    private String buildFullLog(String message) {
        StringBuilder sb = new StringBuilder();
        sb.append("EXE Compat 启动日志\n");
        sb.append("time=").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date())).append('\n');
        sb.append("device=").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL).append('\n');
        sb.append("android=").append(android.os.Build.VERSION.RELEASE).append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n");
        sb.append("abis=").append(java.util.Arrays.toString(android.os.Build.SUPPORTED_ABIS)).append('\n');
        try {
            sb.append("version=").append(activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName).append('\n');
        } catch (Exception ignored) {}
        sb.append("arch=").append(com.winlator.xenvironment.RootFSInstaller.isX86_64() ? "x86_64" : "arm64-v8a").append('\n');
        sb.append("dev_shm=").append(new java.io.File("/dev/shm").isDirectory()).append('\n');
        sb.append("\n--- 失败信息 ---\n").append(message).append("\n");
        sb.append("\n--- 启动现场 ---\n").append(com.winlator.core.ProcessHelper.getHeader()).append('\n');
        sb.append("\n--- 进程输出（开头，关键错误在这里）---\n");
        String head = com.winlator.core.ProcessHelper.getLastOutputHead(6000);
        sb.append(head.isEmpty() ? "(无)" : head).append("\n");
        sb.append("\n--- 全部进程输出 ---\n").append(com.winlator.core.ProcessHelper.getAllOutputs()).append("\n");
        return sb.toString();
    }

    /** 导出到系统下载目录（Android 10+ 走 MediaStore，旧系统退回应用外部目录）。 */
    private String exportLog(String text) {
        String name = "EXE兼容-启动日志-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new java.util.Date()) + ".txt";
        try {
            byte[] data = text.getBytes("UTF-8");
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain");
                cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
                android.net.Uri uri = activity.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return null;
                java.io.OutputStream os = activity.getContentResolver().openOutputStream(uri);
                if (os == null) return null;
                os.write(data);
                os.close();
                return "Download/" + name;
            }
            java.io.File dir = activity.getExternalFilesDir(null);
            if (dir == null) return null;
            java.io.File out = new java.io.File(dir, name);
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            fo.write(data);
            fo.close();
            return out.getAbsolutePath();
        } catch (Exception ignored) {
            return null;
        }
    }

    public boolean isFailed() { return failed; }

    public synchronized void close() {
        try {
            if (dialog != null) {
                dialog.dismiss();
            }
        }
        catch (Exception e) {}
    }

    public void closeOnUiThread() {
        activity.runOnUiThread(this::close);
    }

    public boolean isShowing() {
        return dialog != null && dialog.isShowing();
    }
}
