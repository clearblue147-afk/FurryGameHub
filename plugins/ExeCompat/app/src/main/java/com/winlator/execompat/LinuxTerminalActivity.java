package com.winlator.execompat;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Linux 终端：内置 Ubuntu 22.04（arm64）的完整用户态，跑在 proot 里。
 *
 * 说明写清楚，不糊：
 * - 这是行模式终端。apt、dpkg、python、gcc、node 这些都能用；
 * - 全屏 TUI（vim、top、htop）没有真 PTY，画面会是一行行刷，不建议在手机上用；
 * - root 身份是 proot -0 的假 root，能装包、能改 /etc，但改不了手机系统本身。
 */
public class LinuxTerminalActivity extends AppCompatActivity {

    private static final int PAPER = 0xFFF2FBF8;
    private static final int CARD = 0xFFFFFFFF;
    private static final int SOFT = 0xFFE4F6F0;
    private static final int LINE = 0xFFD3EAE3;
    private static final int INK = 0xFF0B1A16;
    private static final int SUB = 0xFF5A6B66;
    private static final int MINT = 0xFF16B98C;
    private static final int MINT_DARK = 0xFF0F5F4A;
    private static final int ERR = 0xFFC0392B;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final SpannableStringBuilder buffer = new SpannableStringBuilder();

    private TextView log;
    private ScrollView logScroll;
    private TextView promptView;
    private EditText input;
    private TextView statusView;
    private TextView runBtn;
    private View installLayer;

    private String cwd = "/root";
    private Process running;
    private boolean busy;
    private boolean firstHints = true;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(CARD);
        w.setNavigationBarColor(CARD);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        setContentView(root);
        root.addView(buildUi());

        w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (!LinuxSystem.installed(this)) showInstallGate(root);
        else preflight();
    }

    @Override protected void onDestroy() {
        stopRunning();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (busy) { stopRunning(); return; }
        super.onBackPressed();
    }

    /** 每次进入先做一次环境自检（补 DNS / 清 apt 锁 / 摆正权限），再放行命令。 */
    private void preflight() {
        statusView.setText("检查 Linux 环境…");
        new Thread(() -> {
            LinuxSystem.repair(this);
            ui.post(() -> startSession());
        }, "linux-preflight").start();
    }

    // ───────────────────────── 界面 ─────────────────────────

    private View buildUi() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // 顶栏
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10), dp(12), dp(10));
        bar.setBackgroundColor(CARD);

        TextView back = text("‹ 桌面", 14, MINT_DARK, true);
        back.setPadding(dp(6), dp(8), dp(12), dp(8));
        back.setOnClickListener(v -> finish());
        bar.addView(back);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(text("Linux 终端", 15, INK, true));
        TextView sub = text("Ubuntu 22.04 · arm64 · root", 9.5f, SUB, false);
        titles.addView(sub);
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView desk = text("Windows 桌面 ›", 11, MINT_DARK, false);
        desk.setPadding(dp(8), dp(6), dp(2), dp(6));
        desk.setOnClickListener(v -> {
            startActivity(new Intent(this, WinDesktopActivity.class));
            finish();
        });
        bar.addView(desk);
        col.addView(bar);
        col.addView(divider());

        // 日志
        log = text("", 11.5f, INK, false);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        log.setLineSpacing(dp(3), 1f);
        log.setPadding(dp(12), dp(10), dp(12), dp(10));

        logScroll = new ScrollView(this);
        logScroll.setBackgroundColor(0xFFFBFEFD);
        logScroll.setVerticalScrollBarEnabled(true);
        logScroll.addView(log, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(logScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        col.addView(divider());

        // 快捷键
        HorizontalScrollView chips = new HorizontalScrollView(this);
        chips.setHorizontalScrollBarEnabled(false);
        chips.setBackgroundColor(CARD);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(dp(8), dp(6), dp(8), dp(6));
        addChip(chipRow, "ls -al", "ls -al");
        addChip(chipRow, "apt 更新", "apt-get update");
        addChip(chipRow, "装 nano", "apt-get install -y nano");
        addChip(chipRow, "装 python3", "apt-get install -y python3");
        addChip(chipRow, "磁盘", "df -h /");
        addChip(chipRow, "内存", "free -h");
        addChip(chipRow, "内核", "uname -a");
        addChip(chipRow, "打开 C 盘", "ls -al /mnt/c");
        addChip(chipRow, "共享目录", "ls -al /mnt/share");
        addChip(chipRow, "修复 apt", "fgh-doctor && apt-get update");
        addChip(chipRow, "换阿里源", "fgh-mirror aliyun && apt-get update");
        addChip(chipRow, "清屏", "clear");
        chips.addView(chipRow);
        col.addView(chips);

        // 输入行
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.setPadding(dp(10), dp(6), dp(10), dp(10));
        inputRow.setBackgroundColor(CARD);

        promptView = text("root@furry:/#", 11, MINT_DARK, true);
        promptView.setTypeface(Typeface.MONOSPACE);
        inputRow.addView(promptView);

        input = new EditText(this);
        input.setHint("输入命令，回车执行");
        input.setHintTextColor(0xFF98A2B3);
        input.setTextColor(INK);
        input.setTextSize(13);
        input.setTypeface(Typeface.MONOSPACE);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setBackground(null);
        input.setPadding(dp(6), dp(4), dp(6), dp(4));
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) { submit(); return true; }
            return false;
        });
        inputRow.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        runBtn = text("运行", 12, Color.WHITE, true);
        runBtn.setGravity(Gravity.CENTER);
        runBtn.setBackground(roundBg(MINT, 11, 0));
        runBtn.setPadding(dp(14), dp(8), dp(14), dp(8));
        runBtn.setOnClickListener(v -> submit());
        inputRow.addView(runBtn);
        col.addView(inputRow);

        statusView = text("", 9.5f, SUB, false);
        statusView.setPadding(dp(12), 0, dp(12), dp(8));
        statusView.setBackgroundColor(CARD);
        col.addView(statusView);

        return col;
    }

    private void addChip(LinearLayout row, String label, final String cmd) {
        TextView c = text(label, 10.5f, MINT_DARK, false);
        c.setTypeface(Typeface.MONOSPACE);
        c.setGravity(Gravity.CENTER);
        c.setBackground(roundBg(SOFT, 11, 0));
        c.setPadding(dp(11), dp(7), dp(11), dp(7));
        c.setOnClickListener(v -> {
            if (!LinuxSystem.installed(this)) {
                Toast.makeText(this, "Linux 还没装好，先在上面点“开始安装”", Toast.LENGTH_SHORT).show();
                return;
            }
            input.setText(cmd);
            submit();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(7);
        row.addView(c, lp);
    }

    private void showInstallGate(FrameLayout root) {
        LinearLayout lay = new LinearLayout(this);
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.setGravity(Gravity.CENTER);
        lay.setPadding(dp(24), dp(24), dp(24), dp(24));
        lay.setBackgroundColor(PAPER);

        TextView t = text("安装 Linux 系统", 20, INK, true);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        lay.addView(t);

        TextView d = text("内置 Ubuntu 22.04（arm64）完整用户态，约 76 MB，装完可 apt 装软件。\n"
                + "它和 Windows 容器共用存储：Linux 里 /mnt/c 就是 C: 盘，/mnt/share 与 C:\\Share 是同一个目录。",
                12, SUB, false);
        d.setGravity(Gravity.CENTER_HORIZONTAL);
        d.setLineSpacing(dp(3), 1f);
        d.setPadding(0, dp(10), 0, dp(16));
        lay.addView(d);

        final TextView stage = text("", 11, MINT_DARK, false);
        stage.setGravity(Gravity.CENTER_HORIZONTAL);
        stage.setPadding(0, 0, 0, dp(12));
        lay.addView(stage);

        final TextView go = text("开始安装", 14, Color.WHITE, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(roundBg(MINT, 14, 0));
        go.setPadding(dp(28), dp(12), dp(28), dp(12));
        final TextView space = text("可用空间 " + LinuxSystem.humanSize(getFilesDir().getUsableSpace()),
                10, SUB, false);
        space.setGravity(Gravity.CENTER_HORIZONTAL);
        space.setPadding(0, 0, 0, dp(10));
        lay.addView(space);

        go.setOnClickListener(v -> {
            long free = getFilesDir().getUsableSpace();
            if (free < 300L * 1024 * 1024) {
                stage.setText("空间不够：至少需要 300 MB，当前只剩 " + LinuxSystem.humanSize(free) + "。");
                return;
            }
            go.setEnabled(false);
            go.setText("安装中…");
            new Thread(() -> {
                boolean ok = LinuxSystem.install(this, s -> ui.post(() -> stage.setText(s)));
                ui.post(() -> {
                    if (ok) {
                        stage.setText("安装完成");
                        if (installLayer != null) root.removeView(installLayer);
                        installLayer = null;
                        startSession();
                    } else {
                        stage.setText(stage.getText() + "\n可重试；若空间不足请先清理。");
                        go.setEnabled(true);
                        go.setText("重试安装");
                    }
                });
            }, "linux-install").start();
        });
        lay.addView(go);

        String warn = LinuxSystem.archWarning();
        if (warn != null) {
            TextView w = text(warn, 11, ERR, false);
            w.setGravity(Gravity.CENTER_HORIZONTAL);
            w.setPadding(0, dp(12), 0, 0);
            lay.addView(w);
        }

        installLayer = lay;
        root.addView(lay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ───────────────────────── 会话 ─────────────────────────

    private void startSession() {
        File root = LinuxSystem.root(this);
        File os = new File(root, "etc/os-release");
        String distro = LinuxSystem.readFile(os, 400);
        String pretty = "Ubuntu 22.04 LTS (arm64)";
        for (String line : distro.split("\n")) {
            if (line.startsWith("PRETTY_NAME=")) {
                pretty = line.substring("PRETTY_NAME=".length()).replace("\"", "").trim();
            }
        }
        File c = LinuxSystem.driveC(this);
        File share = LinuxSystem.shareDir(this);
        statusView.setText("工作目录 " + cwd + " · proot -0 · "
                + (c == null ? "未找到 Windows 容器" : "C: 已挂到 /mnt/c")
                + " · 共享 " + share.getAbsolutePath());

        append(pretty + "\n");
        append("root@furry  ·  proot 虚拟根  ·  内核 " + System.getProperty("os.version") + "\n");
        append("C: 盘 → /mnt/c   ·   共享目录 → /mnt/share（Windows 侧是 C:\\Share）\n");
        append("提示：apt 可在国内直连（已换清华源）。全屏 TUI（vim/top）没有真 PTY，不建议用。\n\n");
        if (firstHints) {
            firstHints = false;
            append("root@furry:~# 输 help 看常用命令\n\n");
        }
        refreshPrompt();
    }

    private void refreshPrompt() {
        String shown = cwd.equals("/root") ? "~" : cwd;
        promptView.setText("root@furry:" + shown + "#");
    }

    private void submit() {
        final String cmd = input.getText() == null ? "" : input.getText().toString().trim();
        if (cmd.isEmpty() || busy) return;
        input.setText("");
        append("root@furry:" + (cwd.equals("/root") ? "~" : cwd) + "# " + cmd + "\n");

        if (cmd.equals("clear") || cmd.equals("cls")) {
            buffer.clear();
            log.setText("");
            refreshPrompt();
            return;
        }
        if (cmd.equals("help")) {
            append("常用：ls / cd / pwd / cat / nano / apt-get install -y 包名 / python3 / gcc / curl / df -h / free -h\n"
                    + "挂载：/mnt/c 是 Windows C: 盘，/mnt/share 与 C:\\Share 互通。\n"
                    + "抢修：fgh-doctor 修 apt/dpkg 坏状态，fgh-mirror aliyun 换阿里源。\n"
                    + "退出：按返回键或输入 exit。\n\n");
            refreshPrompt();
            return;
        }
        if (cmd.equals("exit") || cmd.equals("logout")) {
            finish();
            return;
        }
        if (cmd.equals("cd") || cmd.startsWith("cd ")) {
            final String arg = cmd.length() > 2 ? cmd.substring(2).trim() : "";
            append("");
            busy = true;
            setBusyUi(true);
            new Thread(() -> {
                String dir = LinuxSystem.resolveDir(this, cwd, arg);
                ui.post(() -> {
                    busy = false;
                    setBusyUi(false);
                    if (dir == null) append("cd: 没有这个目录：" + arg + "\n\n");
                    else { cwd = dir; append(""); }
                    refreshPrompt();
                    updateStatus();
                });
            }, "linux-cd").start();
            return;
        }
        runCommand(cmd);
    }

    private void runCommand(final String cmd) {
        busy = true;
        setBusyUi(true);
        final File driveC = LinuxSystem.driveC(this);
        final File share = LinuxSystem.shareDir(this);
        append("");

        Thread t = new Thread(() -> {
            Process p = null;
            try {
                LinuxSystem.Cmd c = LinuxSystem.build(this, cwd, cmd, share, driveC);
                ProcessBuilder pb = new ProcessBuilder(c.argv);
                pb.directory(c.dir);
                pb.redirectErrorStream(true);
                pb.environment().put("PROOT_TMP_DIR", c.envExtra);
                pb.environment().put("PROOT_LOADER", LinuxSystem.loader(this).getAbsolutePath());
                pb.environment().put("PROOT_NO_SECCOMP", "1");
                pb.environment().put("LD_LIBRARY_PATH",
                        LinuxSystem.root(this).getAbsolutePath() + "/usr/local/lib");
                pb.redirectErrorStream(false);
                p = pb.start();
                running = p;
                final java.io.BufferedReader out = new java.io.BufferedReader(
                        new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                final java.io.BufferedReader err = new java.io.BufferedReader(
                        new java.io.InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8));
                Thread to = new Thread(() -> {
                    try {
                        String line;
                        while ((line = out.readLine()) != null) {
                            final String l = line;
                            ui.post(() -> appendOutput(l, false));
                        }
                    } catch (Throwable ignored) {}
                }, "linux-out");
                Thread te = new Thread(() -> {
                    try {
                        String line;
                        while ((line = err.readLine()) != null) {
                            final String l = line;
                            ui.post(() -> appendOutput(l, true));
                        }
                    } catch (Throwable ignored) {}
                }, "linux-err");
                to.start(); te.start();
                int code = p.waitFor();
                to.join(1500); te.join(1500);
                ui.post(() -> {
                    if (code != 0) append("[退出码 " + code + "]\n\n");
                    else append("\n");
                    busy = false;
                    running = null;
                    setBusyUi(false);
                    refreshPrompt();
                    updateStatus();
                });
            } catch (Throwable e) {
                ui.post(() -> {
                    append("执行失败：" + e + "\n\n");
                    busy = false;
                    running = null;
                    setBusyUi(false);
                });
            } finally {
                if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
            }
        }, "linux-cmd");
        t.start();
    }

    private void stopRunning() {
        final Process p = running;
        running = null;
        if (p == null) return;
        try { p.destroy(); } catch (Throwable ignored) {}
        // proot 不一定马上退，2 秒后强杀，避免下一条命令卡在旧进程上。
        ui.postDelayed(() -> {
            try { p.destroyForcibly(); } catch (Throwable ignored) {}
        }, 2000);
    }

    private void setBusyUi(boolean b) {
        input.setEnabled(!b);
        runBtn.setText(b ? "停止" : "运行");
        runBtn.setOnClickListener(v -> { if (busy) { stopRunning(); append("^C\n\n"); } else submit(); });
        if (!b) input.requestFocus();
    }

    private void updateStatus() {
        File c = LinuxSystem.driveC(this);
        long free = LinuxSystem.root(this).getUsableSpace();
        statusView.setText("工作目录 " + cwd + " · proot -0 · "
                + (c == null ? "未找到 Windows 容器" : "C: 已挂到 /mnt/c")
                + " · 剩余 " + LinuxSystem.humanSize(free));
    }

    /** 我们自己写的话：薄荷绿/深墨，不加语义色。 */
    private void append(String s) {
        if (s == null || s.isEmpty()) return;
        int start = buffer.length();
        buffer.append(s);
        buffer.setSpan(new ForegroundColorSpan(0xFF0B1A16), start, buffer.length(),
                SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        commit();
    }

    /** 命令输出：ANSI 原样上色；没有 ANSI 的按语义（失败红/下载绿/警告黄）。 */
    private void appendOutput(String line, boolean stderr) {
        if (line == null) return;
        int start = buffer.length();
        if (line.indexOf('\u001B') >= 0) {
            AnsiColors.append(buffer, line, stderr ? ERR : INK, false);
            buffer.append("\n");
            if (buffer.length() > start && stderr) {
                // stderr 未带颜色时整体压红
                boolean colored = false;
                for (ForegroundColorSpan sp : buffer.getSpans(start, buffer.length(), ForegroundColorSpan.class)) colored = true;
                if (!colored) buffer.setSpan(new ForegroundColorSpan(ERR), start, buffer.length(),
                        SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        } else {
            int color = AnsiColors.semanticColor(line, stderr ? ERR : INK);
            buffer.append(line).append("\n");
            buffer.setSpan(new ForegroundColorSpan(color), start, buffer.length(),
                    SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        commit();
    }

    private void commit() {
        if (buffer.length() > 200000) {
            buffer.delete(0, buffer.length() - 140000);
        }
        log.setText(buffer);
        logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
    }

    // ───────────────────────── 小工具 ─────────────────────────

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private GradientDrawable roundBg(int color, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }
}
