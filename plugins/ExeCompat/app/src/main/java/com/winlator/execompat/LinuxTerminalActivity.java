package com.winlator.execompat;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.res.Configuration;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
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
import java.util.Locale;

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
    private long lastCommitAt;
    private boolean commitQueued;
    private final Runnable commitTask = () -> {
        commitQueued = false;
        flushCommit();
    };

    private TextView log;
    private ScrollView logScroll;
    private TextView promptView;
    private EditText input;
    private TextView statusView;
    private TextView runBtn;
    private View installLayer;
    private LinearLayout downloadBar;
    private TextView downloadName;
    private TextView downloadPct;
    private android.widget.ProgressBar downloadProgress;
    private String lastDownloadResource;
    private final Runnable hideDownloadTask = () -> {
        if (downloadBar != null) downloadBar.setVisibility(View.GONE);
        lastDownloadResource = null;
    };

    private String cwd = "/root";
    private final java.util.ArrayList<String> history = new java.util.ArrayList<>();
    private int historyPos = 0;
    private Process running;
    private boolean busy;
    private boolean firstHints = true;
    private String initialCommand;

    private boolean rootOk;
    private boolean chrootOk;
    private String termMode = "proot";
    private LinearLayout rootRow;
    private TextView modeHint;

    private static final int REQ_IMPORT = 71;
    private static final String FULL_SETUP =
            "apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y "
          + "ca-certificates curl wget git nano vim-tiny less tree file unzip zip tar gzip bzip2 xz-utils "
          + "python3 python3-pip python3-venv sqlite3 jq bc htop procps psmisc net-tools iproute2 dnsutils "
          + "openssh-client rsync build-essential gcc g++ make cmake pkg-config libssl-dev zlib1g-dev "
          + "libffi-dev libreadline-dev ffmpeg imagemagick nodejs npm";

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
        initialCommand = getIntent() == null ? null : getIntent().getStringExtra("cmd");
        if (!LinuxSystem.installed(this)) showInstallGate(root);
        else preflight();
    }

    @Override protected void onDestroy() {
        stopRunning();
        if (rootOk && "chroot".equals(termMode)) RootBridge.unmount(LinuxSystem.root(this));
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        setContentView(root);
        root.addView(buildUi());
        if (installLayer != null) {
            try {
                ViewGroup old = (ViewGroup) installLayer.getParent();
                if (old != null) old.removeView(installLayer);
                root.addView(installLayer, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } catch (Throwable ignored) {}
        }
        if (log != null) log.setText(buffer);
        updateStatus();
        refreshModeUi();
    }

    @Override public void onBackPressed() {
        if (busy) { stopRunning(); return; }
        super.onBackPressed();
    }

    /** 每次进入先做一次环境自检（补 DNS / 清 apt 锁 / 摆正权限），再放行命令。 */
    private void preflight() {
        statusView.setText("检查 Linux 环境与 root…");
        new Thread(() -> {
            LinuxSystem.repair(this);
            final boolean r = RootBridge.available();
            final boolean ch = r && RootBridge.chrootSupported();
            ui.post(() -> {
                rootOk = r;
                chrootOk = ch;
                termMode = getSharedPreferences("linux_term", 0).getString("mode", "proot");
                if (!rootOk && !"proot".equals(termMode)) termMode = "proot";
                if ("chroot".equals(termMode) && !chrootOk) termMode = "proot";
                refreshModeUi();
                startSession();
            });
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

        TextView copy = text("复制", 11, MINT_DARK, false);
        copy.setPadding(dp(8), dp(6), dp(2), dp(6));
        copy.setOnClickListener(v -> copyOutput());
        bar.addView(copy);
        TextView desk = text("Windows 桌面 ›", 11, MINT_DARK, false);
        desk.setPadding(dp(8), dp(6), dp(2), dp(6));
        desk.setOnClickListener(v -> {
            startActivity(new Intent(this, WinDesktopActivity.class));
            finish();
        });
        bar.addView(desk);
        col.addView(bar);
        col.addView(divider());

        View info = infoCard();
        View logView = buildLog();
        View shortcuts = buildShortcutPanel();
        View inputRow = buildInputRow();
        View status = buildStatusView();
        View download = buildDownloadBar();

        if (isLandscape()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBackgroundColor(0xFFFBFEFD);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setBackgroundColor(PAPER);
            ScrollView leftScroll = new ScrollView(this);
            LinearLayout leftBody = new LinearLayout(this);
            leftBody.setOrientation(LinearLayout.VERTICAL);
            leftBody.setPadding(dp(4), dp(4), dp(4), dp(8));
            leftBody.addView(info);
            leftBody.addView(shortcuts);
            leftScroll.addView(leftBody);
            left.addView(leftScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            row.addView(left, new LinearLayout.LayoutParams(dp(270), ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            right.addView(logView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            right.addView(inputRow);
            right.addView(status);
            right.addView(download);
            row.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            col.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            col.addView(info);
            col.addView(logView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            col.addView(shortcuts);
            col.addView(inputRow);
            col.addView(status);
            col.addView(download);
        }
        return col;
    }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private View buildLog() {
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
        return logScroll;
    }

    private View buildShortcutPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(CARD);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(12), dp(9), dp(10), dp(9));
        TextView title = text("常用快捷指令", 11, MINT_DARK, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = text("›", 16, MINT_DARK, true);
        head.addView(arrow);
        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(CARD);
        content.setVisibility(isLandscape() ? View.GONE : View.VISIBLE);
        addChipGroup(content, "常用", new String[][]{
                {"目录", "ls -al"}, {"回家", "cd /root"}, {"清屏", "clear"},
                {"看系统", "fgh-info"}, {"修环境", "fgh-doctor"}, {"换阿里源", "fgh-mirror aliyun && apt-get update"}});
        addChipGroup(content, "装软件", new String[][]{
                {"更新源", "apt-get update"}, {"一键满血", "__FULL__"},
                {"装 nano", "apt-get install -y nano"}, {"装 Python", "apt-get install -y python3 python3-pip"},
                {"装 Git", "apt-get install -y git"}, {"装 ffmpeg", "apt-get install -y ffmpeg"}});
        addChipGroup(content, "系统", new String[][]{
                {"磁盘", "df -h / /mnt/c /mnt/share"}, {"内存", "free -h"}, {"进程", "ps aux --sort=-%cpu | head -15"},
                {"内核", "uname -a"}, {"网络", "ip addr"}, {"挂载", "mount | head -40"}});
        addChipGroup(content, "互通", new String[][]{
                {"C 盘", "ls -al /mnt/c"}, {"共享", "ls -al /mnt/share"}, {"导入文件", "__IMPORT__"},
                {"复制到共享", "cp -rv /root/你的文件 /mnt/share/"}});
        arrow.setRotation(isLandscape() ? 90 : 0);
        head.setOnClickListener(v -> {
            boolean show = content.getVisibility() != View.VISIBLE;
            content.setVisibility(show ? View.VISIBLE : View.GONE);
            arrow.animate().rotation(show ? 90 : 0).setDuration(180).start();
        });
        panel.addView(head);
        panel.addView(content);
        return panel;
    }

    private View buildInputRow() {
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.setPadding(dp(10), dp(6), dp(10), dp(10));
        inputRow.setBackgroundColor(CARD);

        TextView prev = text("↑", 14, MINT_DARK, true);
        prev.setGravity(Gravity.CENTER);
        prev.setPadding(dp(8), dp(2), dp(8), dp(2));
        prev.setOnClickListener(v -> historyMove(-1));
        inputRow.addView(prev);
        TextView next = text("↓", 14, MINT_DARK, true);
        next.setGravity(Gravity.CENTER);
        next.setPadding(dp(8), dp(2), dp(8), dp(2));
        next.setOnClickListener(v -> historyMove(1));
        inputRow.addView(next);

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
        return inputRow;
    }

    private View buildStatusView() {
        statusView = text("", 9.5f, SUB, false);
        statusView.setPadding(dp(12), 0, dp(12), dp(6));
        statusView.setBackgroundColor(CARD);
        return statusView;
    }

    private View buildDownloadBar() {
        downloadBar = new LinearLayout(this);
        downloadBar.setOrientation(LinearLayout.VERTICAL);
        downloadBar.setPadding(dp(12), dp(7), dp(12), dp(8));
        downloadBar.setBackgroundColor(CARD);
        downloadBar.setVisibility(View.GONE);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        downloadName = text("", 10.5f, MINT_DARK, true);
        top.addView(downloadName, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        downloadPct = text("0%", 10.5f, MINT_DARK, true);
        top.addView(downloadPct);
        downloadBar.addView(top);
        downloadProgress = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        downloadProgress.setMax(100);
        downloadProgress.getProgressDrawable().setColorFilter(MINT, PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5));
        plp.topMargin = dp(4);
        downloadBar.addView(downloadProgress, plp);
        return downloadBar;
    }

    private View infoCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(9));
        card.setBackground(roundBg(SOFT, 12, 0));
        TextView t = text("Ubuntu 22.04 · proot root · apt 可装软件", 10.5f, MINT_DARK, true);
        card.addView(t);
        TextView sub = text("/mnt/c = Windows C: 盘   ·   /mnt/share = C:\\Share", 10, SUB, false);
        sub.setPadding(0, dp(3), 0, dp(6));
        card.addView(sub);
        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        TextView full = text("一键满血工具链", 11, Color.WHITE, true);
        full.setGravity(Gravity.CENTER);
        full.setBackground(roundBg(MINT, 10, 0));
        full.setPadding(dp(12), dp(7), dp(12), dp(7));
        full.setOnClickListener(v -> askFullSetup());
        acts.addView(full);
        TextView imp = text("导入文件到共享目录", 11, MINT_DARK, true);
        imp.setGravity(Gravity.CENTER);
        imp.setBackground(roundBg(CARD, 10, LINE));
        imp.setPadding(dp(12), dp(7), dp(12), dp(7));
        imp.setOnClickListener(v -> importFile());
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.leftMargin = dp(8);
        acts.addView(imp, ilp);
        card.addView(acts);

        TextView modeTitle = text("终端方案（检测到 root 后解锁完整模式）", 10, SUB, true);
        modeTitle.setPadding(0, dp(8), 0, dp(3));
        card.addView(modeTitle);
        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        modes.addView(modeChip("安全 proot", "proot"));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.leftMargin = dp(6);
        modes.addView(modeChip("Root 直通", "host"), mlp);
        LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp2.leftMargin = dp(6);
        modes.addView(modeChip("Root chroot", "chroot"), mlp2);
        card.addView(modes);
        modeHint = text("", 9.8f, SUB, false);
        modeHint.setPadding(0, dp(4), 0, 0);
        modeHint.setOnClickListener(v -> showModeHelp());
        card.addView(modeHint);

        rootRow = new LinearLayout(this);
        rootRow.setOrientation(LinearLayout.HORIZONTAL);
        rootRow.setPadding(0, dp(7), 0, 0);
        card.addView(rootRow);
        return card;
    }

    private TextView modeChip(String label, String mode) {
        TextView chip = text(label, 10, MINT_DARK, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(9), dp(5), dp(9), dp(5));
        chip.setBackground(roundBg(CARD, 8, LINE));
        chip.setOnClickListener(v -> {
            if (!"proot".equals(mode) && !rootOk) {
                Toast.makeText(this, "没有检测到可用 root，先 root 后再用这个方案", Toast.LENGTH_LONG).show();
                return;
            }
            if ("chroot".equals(mode) && !chrootOk) {
                Toast.makeText(this, "root 有了，但 chroot / bind mount 被内核或 SELinux 拒绝；请用 Root 直通或安全 proot", Toast.LENGTH_LONG).show();
                return;
            }
            termMode = mode;
            getSharedPreferences("linux_term", 0).edit().putString("mode", mode).apply();
            refreshModeUi();
            append("已切换终端方案：" + modeLabel(mode) + "\n");
        });
        return chip;
    }

    private void refreshModeUi() {
        if (modeHint == null) return;
        if (rootRow != null) {
            rootRow.removeAllViews();
            if (rootOk) {
                TextView tag = text("Root 工具：", 9.5f, MINT_DARK, true);
                rootRow.addView(tag);
                String[][] cmds = {
                        {"看 data", "ls -al /data | head -40"},
                        {"看块设备", "ls -l /dev/block | head -40"},
                        {"挂载表", "mount | head -30"},
                        {"分区", "cat /proc/partitions"},
                        {"磁盘", "df -h / /data /storage"},
                        {"SELinux", "getenforce"}
                };
                for (String[] c : cmds) {
                    TextView chip = text(c[0], 9.2f, MINT_DARK, false);
                    chip.setPadding(dp(7), dp(4), dp(7), dp(4));
                    chip.setBackground(roundBg(SOFT, 7, 0));
                    chip.setOnClickListener(v -> { input.setText(c[1]); submit(); });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.leftMargin = dp(5);
                    rootRow.addView(chip, lp);
                }
            } else {
                TextView no = text("未检测到 root：只能用安全 proot；root 专属的挂载、/data、/dev/block、分区工具不会出现。",
                        9.4f, SUB, false);
                rootRow.addView(no);
            }
        }
        String state = "root：" + (rootOk ? "可用" : "不可用")
                + "  ·  chroot：" + (chrootOk ? "可用" : "不可用")
                + "  ·  当前：" + modeLabel(termMode);
        modeHint.setText(state + "（点此看三种方案优缺点）");
    }

    private String modeLabel(String m) {
        if ("host".equals(m)) return "Root 直通";
        if ("chroot".equals(m)) return "Root chroot";
        return "安全 proot";
    }

    private void showModeHelp() {
        new AlertDialog.Builder(this)
                .setTitle("三种终端方案")
                .setMessage("1. 安全 proot（所有人都能用）\n"
                        + "优点：不依赖 root，装了就能跑，apt / gcc / python 都能用；不会碰到手机系统文件，误操作只坏 rootfs。\n"
                        + "缺点：root 是 proot -0 的假 root；改不了手机系统，读不到 /data 和裸块设备，全屏 TUI 没有真 PTY。\n\n"
                        + "2. Root 直通（需要 root）\n"
                        + "优点：直接进 Android 主机 shell，能读 /data、/dev/block，能 mount、sm、getprop，权限最真。\n"
                        + "缺点：不是 Ubuntu 用户态，apt / gcc 不在主机 PATH；改系统文件风险高，SELinux 仍可能拦。\n\n"
                        + "3. Root chroot（需要 root + 内核允许 bind mount/chroot）\n"
                        + "优点：真 uid=0 + 内置 Ubuntu 用户态，能 apt、能挂载、能读 /data 和块设备，最接近电脑上的完整 Linux。\n"
                        + "缺点：依赖内核和 SELinux；部分厂商 ROM 会拒绝 mount/chroot；每次进终端要绑定目录；仍然不是独立内核，不能跑别的内核模块。\n\n"
                        + "选择建议：没 root 用方案 1；只是要看分区/挂载用方案 2；要在 Ubuntu 里做完整工具链和系统级操作，用方案 3。")
                .setPositiveButton("知道了", null)
                .show();
    }

    private void addChipGroup(LinearLayout box, String title, String[][] items) {
        TextView cap = text(title, 9.5f, SUB, true);
        cap.setPadding(dp(10), dp(4), dp(10), 0);
        box.addView(cap);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(8), dp(2), dp(8), dp(4));
        for (String[] it : items) addChip(row, it[0], it[1]);
        hs.addView(row);
        box.addView(hs);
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
            if ("__FULL__".equals(cmd)) { askFullSetup(); return; }
            if ("__IMPORT__".equals(cmd)) { importFile(); return; }
            input.setText(cmd);
            submit();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(7);
        row.addView(c, lp);
    }

    private void historyMove(int delta) {
        if (history.isEmpty()) return;
        historyPos = Math.max(0, Math.min(history.size(), historyPos + delta));
        if (historyPos >= history.size()) input.setText("");
        else input.setText(history.get(historyPos));
        input.setSelection(input.getText().length());
    }

    private void copyOutput() {
        String text = buffer.toString();
        if (text.length() == 0) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Linux 输出", text));
        Toast.makeText(this, "整段输出已复制", Toast.LENGTH_SHORT).show();
    }

    private void askFullSetup() {
        if (!LinuxSystem.installed(this)) {
            Toast.makeText(this, "请先安装 Linux", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("一键满血工具链")
                .setMessage("会执行 apt-get update，并安装 Python、Git、编译工具、ffmpeg、nodejs、"
                        + "压缩工具、网络诊断等常用软件。\n\n首次约 600 MB–1.5 GB，取决于源和依赖；"
                        + "耗时可能 10–40 分钟。中途可点“停止”，已装好的包会保留。")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始安装", (d, w) -> runCommand(FULL_SETUP))
                .show();
    }

    private void importFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivityForResult(i, REQ_IMPORT); }
        catch (Throwable t) { Toast.makeText(this, "系统没有文件选择器", Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMPORT || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        String name = "imported-" + System.currentTimeMillis();
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && !c.isNull(idx)) name = c.getString(idx);
            }
        } catch (Throwable ignored) {}
        final String fname = name.replace("/", "_").replace("\\", "_");
        final File out = new File(LinuxSystem.shareDir(this), fname);
        Toast.makeText(this, "正在复制到共享目录…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try (java.io.InputStream in = getContentResolver().openInputStream(uri);
                 java.io.OutputStream os = new java.io.FileOutputStream(out)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                ui.post(() -> {
                    Toast.makeText(this, "已放入 C:\\Share：" + fname, Toast.LENGTH_LONG).show();
                    append("已导入 /mnt/share/" + fname + "\n\n");
                });
            } catch (Throwable t) {
                ui.post(() -> Toast.makeText(this, "导入失败：" + t, Toast.LENGTH_LONG).show());
            }
        }, "linux-import").start();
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
        statusView.setText("工作目录 " + cwd + " · " + modeLabel(termMode)
                + (rootOk ? " · root 可用" : " · root 不可用")
                + " · " + (c == null ? "未找到 Windows 容器" : "C: 已挂到 /mnt/c")
                + " · 共享 " + share.getAbsolutePath());

        append(pretty + "\n");
        append("root@furry  ·  " + modeLabel(termMode) + "  ·  内核 " + System.getProperty("os.version") + "\n");
        append("root 检测：" + (rootOk ? "可用" : "不可用") + "  ·  chroot：" + (chrootOk ? "可用" : "不可用")
                + (rootOk ? "  ·  可在上方切换 Root 直通 / Root chroot" : "  ·  只能使用安全 proot") + "\n");
        append("C: 盘 → /mnt/c   ·   共享目录 → /mnt/share（Windows 侧是 C:\\Share）\n");
        append("提示：apt 可在国内直连（已换清华源）。全屏 TUI（vim/top）没有真 PTY，不建议用。\n\n");
        if (firstHints) {
            firstHints = false;
            append("root@furry:~# 输 help 看常用命令\n\n");
        }
        refreshPrompt();
        if (initialCommand != null && !initialCommand.isEmpty()) {
            final String cmd0 = initialCommand;
            initialCommand = null;
            input.setText(cmd0);
            ui.postDelayed(this::submit, 400);
        }
    }

    private void refreshPrompt() {
        String shown = cwd.equals("/root") ? "~" : cwd;
        promptView.setText("root@furry:" + shown + "#");
    }

    private void submit() {
        final String cmd = input.getText() == null ? "" : input.getText().toString().trim();
        if (cmd.isEmpty() || busy) return;
        input.setText("");
        if (!history.isEmpty() && history.get(history.size() - 1).equals(cmd)) {
            // 连续执行同一条不重复占历史
        } else {
            history.add(cmd);
            if (history.size() > 80) history.remove(0);
        }
        historyPos = history.size();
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
                    + "root：检测到后会解锁「Root 直通 / Root chroot」，可读 /data、/dev/block、mount、sm。\n"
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
                if (rootOk && "chroot".equals(termMode) && chrootOk) {
                    p = RootBridge.startChroot(LinuxSystem.root(this), cwd, cmd);
                } else if (rootOk && "host".equals(termMode)) {
                    p = RootBridge.startHost(cwd, cmd);
                } else {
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
                }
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

    /** 从 apt / wget / curl / pip 输出里提取资源名和百分比。 */
    private void trackDownload(String line) {
        if (downloadBar == null || line == null || line.isEmpty()) return;
        String lower = line.toLowerCase(Locale.ROOT);
        int pct = percentOf(line);
        String name = resourceOf(line, lower);
        boolean hint = lower.contains("get:") || lower.contains("downloading")
                || lower.contains("fetched") || lower.contains("wget") || lower.contains("curl")
                || lower.contains("apt-get") || lower.contains("解压进度") || lower.contains("download");
        if (name != null && !name.equals(lastDownloadResource)) {
            lastDownloadResource = name;
            ui.removeCallbacks(hideDownloadTask);
            downloadName.setText("正在下载：" + name);
            downloadPct.setText("0%");
            downloadProgress.setProgress(0);
            downloadBar.setVisibility(View.VISIBLE);
        } else if (name == null && hint && lastDownloadResource == null) {
            lastDownloadResource = "准备资源";
            ui.removeCallbacks(hideDownloadTask);
            downloadName.setText("正在下载：准备资源");
            downloadPct.setText("0%");
            downloadProgress.setProgress(0);
            downloadBar.setVisibility(View.VISIBLE);
        }
        if (pct >= 0 && downloadBar.getVisibility() == View.VISIBLE) {
            int p = Math.max(0, Math.min(100, pct));
            downloadProgress.setProgress(p);
            downloadPct.setText(p + "%");
        }
        if (lower.contains("fetched") || lower.contains("下载完成") || lower.contains("解压结束")
                || lower.contains("setting up") || pct >= 100) {
            if (downloadBar.getVisibility() == View.VISIBLE) {
                downloadProgress.setProgress(100);
                downloadPct.setText("100%");
                ui.removeCallbacks(hideDownloadTask);
                ui.postDelayed(hideDownloadTask, 1400);
            }
        }
    }

    private int percentOf(String line) {
        int best = -1;
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) != '%') continue;
            int j = i - 1;
            while (j >= 0 && line.charAt(j) == ' ') j--;
            int end = j + 1;
            while (j >= 0 && Character.isDigit(line.charAt(j))) j--;
            if (end > j + 1) {
                try { best = Integer.parseInt(line.substring(j + 1, end)); } catch (Throwable ignored) {}
            }
        }
        return best;
    }

    private String resourceOf(String line, String lower) {
        int i = lower.indexOf("get:");
        if (i >= 0) {
            String t = line.substring(i + 4).trim();
            int b = t.indexOf('[');
            if (b >= 0) t = t.substring(0, b).trim();
            String[] p = t.split("\\s+");
            if (p.length > 0) return p[p.length - 1];
        }
        i = lower.indexOf("downloading");
        if (i >= 0) {
            String t = line.substring(i + "downloading".length()).trim();
            int cut = t.indexOf('(');
            if (cut < 0) cut = t.indexOf('[');
            if (cut >= 0) t = t.substring(0, cut).trim();
            if (!t.isEmpty()) return t;
        }
        if (lower.contains("解压进度")) return "Linux 系统解压";
        if ((lower.contains("wget") || lower.contains("curl")) && line.contains("http")) {
            int h = line.indexOf("http");
            String tail = line.substring(h);
            int q = tail.indexOf(' ');
            if (q >= 0) tail = tail.substring(0, q);
            int slash = tail.lastIndexOf('/');
            return slash >= 0 && slash + 1 < tail.length() ? tail.substring(slash + 1) : tail;
        }
        return null;
    }

    /** 命令输出：ANSI 原样上色；没有 ANSI 的按语义（失败红/下载绿/警告黄）。 */
    private void appendOutput(String line, boolean stderr) {
        if (line == null) return;
        trackDownload(line);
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

    /** 输出可能一次刷几百行；合并成最多 5 次/秒，避免 TextView 在 UI 线程重排整块富文本导致 ANR。 */
    private void commit() {
        if (buffer.length() > 8000) {
            buffer.delete(0, 4000);
        }
        if (commitQueued) return;
        commitQueued = true;
        long wait = Math.max(0, 350 - (android.os.SystemClock.uptimeMillis() - lastCommitAt));
        ui.postDelayed(commitTask, wait);
    }

    private void flushCommit() {
        if (log == null || isFinishing() || isDestroyed()) return;
        lastCommitAt = android.os.SystemClock.uptimeMillis();
        log.setText(buffer);
        if (logScroll != null) logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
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
