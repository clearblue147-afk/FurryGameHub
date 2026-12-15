package com.clearblue.storagelab;

import android.app.Activity;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;
import java.util.Map;

/** 存储实验室主界面：先看设备，再按「浏览 / 检测 / 速度 / 安全 / 恢复 / 底层」分组做操作。 */
public class DiskLabActivity extends Activity {

    private Palette p;
    private LinearLayout body;
    private boolean lastAllFiles;
    private int currentPage = 0;
    private static final String ACTION_USB_PERMISSION = "com.clearblue.storagelab.USB_PERMISSION";
    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!ACTION_USB_PERMISSION.equals(i.getAction())) return;
            boolean ok = i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            Toast.makeText(DiskLabActivity.this, ok ? "USB 设备已授权，可以读取了" : "USB 设备授权被拒绝", Toast.LENGTH_SHORT).show();
            if (ok) { currentPage = 1; setContentView(build()); }
        }
    };

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SpringStyle.install(this);
        String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        setContentView(build());
        try {
            IntentFilter f = new IntentFilter(ACTION_USB_PERMISSION);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, f, RECEIVER_NOT_EXPORTED);
            else registerReceiver(usbReceiver, f);
        } catch (Throwable ignored) {}
        lastAllFiles = allFiles();
        if (!lastAllFiles && Build.VERSION.SDK_INT >= 30) showPermissionDialog();
    }

    private boolean allFiles() {
        return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
    }

    @Override protected void onResume() {
        super.onResume();
        boolean now = allFiles();
        if (now != lastAllFiles) {
            lastAllFiles = now;
            setContentView(build());
            Toast.makeText(this, now ? "已获得「所有文件访问」，可以浏览和读写了" : "尚未获得「所有文件访问」", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(usbReceiver); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private void showPermissionDialog() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, "需要「所有文件访问」", 20, p.text, true));
        TextView bodyText = Ui.tv(this, "存储管理要读取 U 盘、内存卡、移动硬盘里的文件，并做容量、坏块、备份等检测。请授予「管理所有文件」权限；不授权也能看设备列表，但无法浏览和读写。", 12, p.textSub, false);
        bodyText.setLineSpacing(dp(3), 1f);
        bodyText.setPadding(0, dp(8), 0, dp(14));
        root.addView(bodyText);
        LinearLayout row = Ui.row(this);
        TextView later = smallButton("稍后", p.surfaceAlt, p.chipText);
        later.setGravity(Gravity.CENTER);
        later.setPadding(dp(12), dp(9), dp(12), dp(9));
        later.setOnClickListener(v -> d.dismiss());
        TextView go = smallButton("去授权", p.primary, p.onPrimary);
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(12), dp(9), dp(12), dp(9));
        go.setOnClickListener(v -> {
            d.dismiss();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
            } catch (Throwable t2) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        });
        row.addView(later, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, dp(8)));
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root);
        SpringStyle.animateDialog(d);
        d.show();
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        root.setFitsSystemWindows(true);

        FrameLayout host = new FrameLayout(this);
        root.addView(host, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (currentPage == 1) host.addView(pageExternal());
        else if (currentPage == 2) host.addView(pageHelp());
        else host.addView(pageFunctions());
        root.addView(bottomNav());
        return root;
    }

    private View pageFunctions() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(10), dp(16), dp(28));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView kicker = Ui.tv(this, "FGH · 存储管理", 10.5f, p.primary, true);
        kicker.setLetterSpacing(0.08f);
        body.addView(kicker);
        TextView title = Ui.tv(this, "外部存储工具", 22, p.text, true);
        title.setPadding(0, dp(4), 0, dp(4));
        body.addView(title);
        TextView sub = Ui.tv(this, "只处理 U 盘、移动硬盘、内存卡等外接存储；手机自带存储不在本工具里操作。",
                12, p.textSub, false);
        sub.setLineSpacing(dp(3), 1f);
        body.addView(sub);

        addStatus();
        addAllTools();
        addSection("浏览与整理", "先确认卷挂载正常，再进入文件浏览器。", new String[][]{
                {"文件浏览", "打开双栏 / 搜索 / 压缩 / 十六进制 / 文本编辑", "browse"},
                {"真实占用", "表观大小 vs 磁盘实际占用，找出稀疏文件与隐藏占用", "real"},
                {"大文件与重复", "5 MB 以上大文件、同尺寸同内容重复文件", "dup"},
                {"回收站", "查看本工具安全删除的暂存文件", "trash"},
        });
        addSection("设备与文件系统", "看到系统实际公开的卷、挂载点、设备节点和文件系统类型。", new String[][]{
                {"设备总览", "型号、内存、root、所有卷容量与文件系统", "info"},
                {"挂载表", "逐条列出挂载点、设备、文件系统与挂载选项", "mounts"},
                {"分区表", "MBR / GPT / 分区节点；原始表需要 root", "partitions"},
                {"S.M.A.R.T.", "读硬盘健康项；需要 root 与 smartmontools", "smart"},
                {"硬盘固件信息", "HPA/DCO、缓存、硬盘参数；root 的 hdparm", "hddinfo"},
        });
        addSection("速度与检测", "顺序读写、4K 随机 IOPS、逐字节读取与慢块定位。", new String[][]{
                {"顺序读写测试", "可写 64 / 256 / 512 MB，写后 fsync，立即读回", "bench"},
                {"读取完整性", "逐文件读取，记录 I/O 错误与超过 200 ms 的慢读", "readscan"},
                {"空闲空间擦除", "用随机数据覆盖并删除临时文件，降低旧数据可读性", "wipe"},
        });
        addSection("备份与恢复", "备份带 SHA-256 清单，恢复前逐个校验，不静默覆盖坏文件。", new String[][]{
                {"目录备份", "源目录完整复制到 StorageManager/Backups，生成校验清单", "backup"},
                {"从备份恢复", "校验清单后恢复到指定目录，坏块/缺失逐条报告", "restore"},
                {"找回已删除", "媒体库孤儿记录、LOST.DIR、.Trash、暂存区", "recover"},
                {"原始扇区恢复", "root 只读 dd，按文件签名切段；非 root 走残留记录", "rawscan"},
        });
        addSection("底层维护（高风险）", "裸设备操作需要 root；未 root 时只展示原因，不假装执行。", new String[][]{
                {"格式化", "ext4 / f2fs / vfat / exfat / ntfs；先卸载，双重确认", "format"},
                {"文件系统检查", "fsck 只读检查，卷必须已卸载", "fsck"},
                {"安全擦除文件", "3 遍随机覆盖后删除；闪存受磨损均衡限制", "shred"},
                {"丢失分区扫描", "只读扫描 GPT/MBR、分区节点与候选卷，不自动写回", "partfix"},
                {"挂载设备", "root mount；非 root 给系统挂载入口", "mount"},
                {"卸载设备", "root umount；非 root 只说明", "unmount"},
                {"权限与所有者", "root chmod/chown；非 root 只改可访问文件", "perm"},
                {"TRIM 维护", "root fstrim；非 root 只说明", "trim"},
                {"坏道扫描", "非 root 文件级读取；root badblocks 只读盘面", "badblocks"},
                {"GPT 校验", "root sgdisk/gdisk/parted 只读校验", "gptverify"},
                {"GPT 备份头修复", "先备份头尾，再 sgdisk -e；极危险", "gptrepair"},
                {"分区镜像", "root dd 到 .img；非 root 用目录备份", "image"},
                {"应用数据占用", "root 统计 /data/data；非 root 看不到", "sysapp"},
        });

        TextView foot = Ui.tv(this, "第 2 页只显示外接存储；第 3 页是完整说明。", 10.5f, p.textSub, false);
        foot.setPadding(0, dp(18), 0, 0);
        body.addView(foot);
        return sv;
    }

    private View pageExternal() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(10), dp(16), dp(28));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView kicker = Ui.tv(this, "第 2 页 · 外接存储", 10.5f, p.primary, true);
        kicker.setLetterSpacing(0.08f);
        body.addView(kicker);
        TextView title = Ui.tv(this, "U 盘 / 移动硬盘 / 内存卡", 22, p.text, true);
        title.setPadding(0, dp(4), 0, dp(4));
        body.addView(title);
        TextView sub = Ui.tv(this, "手机自带存储不在这里显示。插上 OTG 设备或内存卡后点「刷新外部存储」。",
                12, p.textSub, false);
        sub.setLineSpacing(dp(3), 1f);
        body.addView(sub);

        addStatus();
        addUsbAccess();
        LinearLayout row = Ui.row(this);
        TextView refresh = smallButton("刷新外部存储", p.primary, p.onPrimary);
        refresh.setOnClickListener(v -> { currentPage = 1; setContentView(build()); });
        row.addView(refresh);
        TextView help = smallButton("看第 3 页说明", p.surfaceAlt, p.chipText);
        help.setOnClickListener(v -> { currentPage = 2; setContentView(build()); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        row.addView(help, lp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        body.addView(row, rlp);

        addVolumes(body);
        return sv;
    }

    private View pageHelp() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(10), dp(16), dp(28));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView kicker = Ui.tv(this, "第 3 页 · 说明", 10.5f, p.primary, true);
        kicker.setLetterSpacing(0.08f);
        body.addView(kicker);
        TextView title = Ui.tv(this, "先看这里，再动手", 22, p.text, true);
        title.setPadding(0, dp(4), 0, dp(4));
        body.addView(title);

        addHelpText("第 1 页 · 功能", "功能按类别收起：浏览与整理、设备与文件系统、速度与检测、备份与恢复、底层维护。点标题展开，再点具体条目进入工具页。");
        addHelpText("第 2 页 · 外接存储", "只列出系统公开且不是手机自带的可移动卷。U 盘、移动硬盘用 OTG 连接；内存卡直接插入。连接后若列表为空，先点刷新，再到系统通知里确认 USB 用途。");
        addHelpText("授权", "「所有文件访问」用于按路径浏览、备份、测速和恢复；USB 设备授权用于 USB Host 识别。没有 root 时，裸块设备、分区表、格式化、安全擦除等操作不会假装成功。");
        addHelpText("安全弹出", "每个外接卷卡片都有「安全弹出」。优先用 root 的 sm 命令，其次调用系统存储服务；系统不开放接口时会明确提示去系统设置里弹出。弹出前请停止写入和备份任务。");
        addHelpText("与文件管理联动", "已安装文件管理插件 1.5.0016 时，「浏览此卷」会直接打开文件管理并定位目录；未安装时文件走系统预览应用，文件夹走系统目录选择器。");
        addHelpText("风险", "格式化、分区修复、GPT 修复、镜像写入都会改动设备。先备份，确认目标卷没有选错；不要在弹出、断电或写入过程中拔线。");

        addHelpCard();
        return sv;
    }

    private void addHelpText(String title, String text) {
        LinearLayout card = card();
        card.setBackground(Ui.bgStroke(this, p.surface, 14, p.divider, 0.5f));
        TextView t = Ui.tv(this, title, 14, p.text, true);
        card.addView(t);
        TextView s = Ui.tv(this, text, 11.5f, p.textSub, false);
        s.setLineSpacing(dp(3), 1f);
        s.setPadding(0, dp(6), 0, 0);
        card.addView(s);
        body.addView(card);
    }

    private View bottomNav() {
        LinearLayout bar = Ui.row(this);
        bar.setPadding(dp(10), dp(7), dp(10), dp(7));
        bar.setBackgroundColor(p.surface);
        bar.setElevation(dp(8));
        String[] labels = {"功能", "外部存储", "说明"};
        for (int i = 0; i < labels.length; i++) {
            TextView item = Ui.tv(this, labels[i], 12.5f, i == currentPage ? p.primary : p.textSub, i == currentPage);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(9), 0, dp(9));
            if (i == currentPage) item.setBackground(Ui.bg(this, p.chipBg, 12));
            final int page = i;
            item.setOnClickListener(v -> { if (currentPage != page) { currentPage = page; setContentView(build()); } });
            Ui.clickable(this, item, p, 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            bar.addView(item, lp);
        }
        return bar;
    }

    private void addAllTools() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(Ui.bgStroke(this, p.surface, 14, p.divider, 0.5f));
        LinearLayout top = Ui.row(this);
        TextView title = Ui.tv(this, "全部功能", 14, p.text, true);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pill = Ui.tv(this, "54 项", 9, p.primary, true);
        pill.setPadding(dp(7), dp(3), dp(7), dp(3));
        pill.setBackground(Ui.bg(this, p.chipBg, 8));
        top.addView(pill);
        card.addView(top);
        TextView sub = Ui.tv(this, "设备树、文件系统、分区、备份、性能、安全、自动化，每项标 root / 条件。", 10.5f, p.textSub, false);
        sub.setPadding(0, dp(4), 0, 0);
        card.addView(sub);
        card.setOnClickListener(v -> startActivity(new Intent(this, StorageToolboxActivity.class)));
        Ui.clickable(this, card, p, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        body.addView(card, lp);
    }

    private void addUsbAccess() {
        LinearLayout card = card();
        card.setBackground(Ui.bgStroke(this, p.surface, 14, p.divider, 0.5f));
        card.addView(Ui.tv(this, "USB 外接设备授权", 14, p.text, true));
        TextView sub = Ui.tv(this, "OTG 连接的 U 盘、移动硬盘需要 USB Host 授权才能读取设备信息和部分底层操作。",
                11, p.textSub, false);
        sub.setLineSpacing(dp(2), 1f);
        sub.setPadding(0, dp(5), 0, dp(8));
        card.addView(sub);
        TextView go = smallButton("申请 USB 权限", p.primary, p.onPrimary);
        go.setOnClickListener(v -> requestUsbPermissions());
        card.addView(go);
        body.addView(card);
    }

    private void requestUsbPermissions() {
        try {
            UsbManager um = (UsbManager) getSystemService(USB_SERVICE);
            Map<String, UsbDevice> list = um == null ? null : um.getDeviceList();
            if (list == null || list.isEmpty()) {
                Toast.makeText(this, "没有检测到 USB 设备，请先插好 OTG / U 盘", Toast.LENGTH_SHORT).show();
                return;
            }
            int asked = 0;
            for (UsbDevice d : list.values()) {
                if (um.hasPermission(d)) continue;
                Intent i = new Intent(ACTION_USB_PERMISSION).setPackage(getPackageName());
                android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(this, d.getDeviceId(), i,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
                um.requestPermission(d, pi);
                asked++;
            }
            Toast.makeText(this, asked == 0 ? "已授权的 USB 设备无需重复申请" : "已发起 " + asked + " 个 USB 授权请求", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "USB 授权失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void addStatus() {
        LinearLayout card = card();
        boolean mgr = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
        TextView t = Ui.tv(this, (mgr ? "文件访问：已授权" : "文件访问：未授权") + "   ·   root：检测中",
                12, mgr ? p.primary : p.danger, true);
        card.addView(t);
        final boolean granted = mgr;
        final Runnable checkRoot = new Runnable() {
            @Override public void run() {
                t.setText((granted ? "文件访问：已授权" : "文件访问：未授权") + "   ·   root：检测中…");
                new Thread(() -> {
                    final boolean root = StorageProbe.hasRoot();
                    runOnUiThread(() -> t.setText((granted ? "文件访问：已授权" : "文件访问：未授权")
                            + "   ·   root：" + (root ? "可用（可解锁底层方案）" : "不可用（底层走安全方案）")
                            + "   · 点此重测"));
                }, "disk-root-check").start();
            }
        };
        checkRoot.run();
        t.setOnClickListener(v -> checkRoot.run());
        TextView s = Ui.tv(this, mgr ? "可以浏览卷内文件并执行备份、测速、恢复。"
                : "点此授予「所有文件访问」，否则只能查看卷信息。", 11, p.textSub, false);
        s.setPadding(0, dp(4), 0, 0);
        card.addView(s);
        if (!mgr) card.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()))); }
            catch (Throwable t2) { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
        });
        body.addView(card);
    }

    private void addVolumes(LinearLayout target) {
        TextView h = sectionTitle("已连接的外部存储");
        target.addView(h);
        List<StorageProbe.Volume> vols = StorageProbe.externalVolumes(this);
        if (vols.isEmpty()) {
            TextView empty = Ui.tv(this, "当前没有检测到外接存储。请用 OTG 连接 U 盘 / 移动硬盘，或插入内存卡，然后点「刷新外部存储」。", 11.5f, p.textSub, false);
            target.addView(empty);
            return;
        }
        for (StorageProbe.Volume v : vols) {
            LinearLayout card = card();
            LinearLayout top = Ui.row(this);
            TextView name = Ui.tv(this, v.label == null || v.label.isEmpty() ? "未命名卷" : v.label, 15, p.text, true);
            top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView badge = Ui.tv(this, v.kind, 9.5f, p.chipText, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.bg(this, p.chipBg, 8));
            badge.setPadding(dp(7), dp(3), dp(7), dp(3));
            top.addView(badge);
            card.addView(top);
            TextView path = Ui.tv(this, v.path, 10.5f, p.textSub, false);
            path.setSingleLine(true);
            path.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            path.setPadding(0, dp(5), 0, dp(2));
            card.addView(path);
            TextView meta = Ui.tv(this, v.fs + " · " + StorageProbe.fmtBytes(v.total)
                    + " · 可用 " + StorageProbe.fmtBytes(v.free) + " · " + v.rotational, 11, p.textSub, false);
            meta.setPadding(0, dp(2), 0, dp(8));
            card.addView(meta);
            LinearLayout actions = Ui.row(this);
            TextView open = smallButton("浏览此卷", p.primary, p.onPrimary);
            open.setOnClickListener(x -> FileLink.open(this, v.path));
            actions.addView(open);
            TextView detail = smallButton("设备信息", p.surfaceAlt, p.chipText);
            detail.setOnClickListener(x -> openTool("info", v.path));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(8);
            actions.addView(detail, lp);
            TextView eject = smallButton("安全弹出", p.surfaceAlt, p.danger);
            eject.setOnClickListener(x -> confirmEject(v));
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.leftMargin = dp(8);
            actions.addView(eject, elp);
            card.addView(actions);
            LinearLayout capRow = Ui.row(this);
            TextView cap = smallButton("容量对比", p.surfaceAlt, p.chipText);
            cap.setOnClickListener(x -> openTool("capacity", v.path));
            capRow.addView(cap);
            TextView capFull = smallButton("完整容量校验", p.surfaceAlt, p.chipText);
            capFull.setOnClickListener(x -> openTool("capacityfull", v.path));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.leftMargin = dp(8);
            capRow.addView(capFull, clp);
            LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            crlp.topMargin = dp(8);
            card.addView(capRow, crlp);
            target.addView(card);
        }
    }

    private void confirmEject(final StorageProbe.Volume v) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, "安全弹出", 20, p.text, true));
        TextView b = Ui.tv(this, "确定要弹出「" + (v.label == null || v.label.isEmpty() ? v.path : v.label)
                + "」吗？弹出前请确认没有复制、备份、测速或格式化正在运行。", 12, p.textSub, false);
        b.setLineSpacing(dp(3), 1f);
        b.setPadding(0, dp(8), 0, dp(14));
        root.addView(b);
        LinearLayout row = Ui.row(this);
        TextView cancel = smallButton("取消", p.surfaceAlt, p.chipText);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(x -> d.dismiss());
        TextView go = smallButton("弹出", p.danger, 0xFFFFFFFF);
        go.setGravity(Gravity.CENTER);
        go.setOnClickListener(x -> { d.dismiss(); ejectNow(v); });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, dp(8)));
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root);
        SpringStyle.animateDialog(d);
        d.show();
    }

    private void ejectNow(final StorageProbe.Volume v) {
        final Dialog wait = showProgress("正在安全弹出…");
        new Thread(() -> {
            final StorageProbe.EjectResult r = StorageProbe.ejectVolume(this, v);
            runOnUiThread(() -> {
                try { if (wait.isShowing()) wait.dismiss(); } catch (Throwable ignored) {}
                Toast.makeText(this, r.ok ? "已发起安全弹出；确认系统提示后再拔线" : "弹出失败：" + r.output, Toast.LENGTH_LONG).show();
                currentPage = 1;
                setContentView(build());
            });
        }, "disk-eject").start();
    }

    private Dialog showProgress(String text) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        box.setBackground(Ui.bg(this, p.surface, 16));
        ProgressBar bar = new ProgressBar(this);
        bar.setIndeterminate(true);
        bar.getIndeterminateDrawable().setColorFilter(p.primary, android.graphics.PorterDuff.Mode.SRC_IN);
        box.addView(bar, new LinearLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER_HORIZONTAL));
        TextView tv = Ui.tv(this, text, 12.5f, p.text, false);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(9), 0, 0);
        box.addView(tv);
        d.setContentView(box);
        d.setCancelable(false);
        SpringStyle.animateDialog(d);
        d.show();
        return d;
    }

    private void addSection(String title, String desc, String[][] items) {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = Ui.row(this);
        head.setPadding(dp(13), dp(12), dp(11), dp(12));
        head.setBackground(Ui.bgStroke(this, p.surface, 14, p.divider, 0.5f));
        TextView h = Ui.tv(this, title, 15, p.text, true);
        head.addView(h, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView count = Ui.tv(this, items.length + " 项", 10.5f, p.textSub, false);
        head.addView(count);
        TextView arrow = Ui.tv(this, "›", 18, p.primary, true);
        arrow.setPadding(dp(8), 0, 0, 0);
        head.addView(arrow);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(8), 0, dp(2));
        content.setVisibility(View.GONE);
        TextView d = Ui.tv(this, desc, 10.8f, p.textSub, false);
        d.setLineSpacing(dp(2), 1f);
        d.setPadding(dp(4), 0, dp(4), dp(8));
        content.addView(d);
        for (String[] item : items) {
            final String mode = item[2];
            LinearLayout card = actionCard(item[0], item[1]);
            card.setOnClickListener(v -> {
                if ("browse".equals(mode)) FileLink.open(this, Environment.getExternalStorageDirectory().getAbsolutePath());
                else openTool(mode, null);
            });
            Ui.clickable(this, card, p, 14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            content.addView(card, lp);
        }
        head.setOnClickListener(v -> {
            boolean show = content.getVisibility() != View.VISIBLE;
            content.setVisibility(show ? View.VISIBLE : View.GONE);
            arrow.animate().rotation(show ? 90 : 0).setDuration(220).start();
            head.setBackground(Ui.bgStroke(this, show ? p.surfaceAlt : p.surface, 14, p.divider, 0.5f));
        });
        section.addView(head);
        section.addView(content);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = dp(9);
        body.addView(section, slp);
    }

    private LinearLayout actionCard(String name, String desc) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(12), dp(11), dp(11), dp(11));
        c.setBackground(Ui.bg(this, p.surface, 14));
        c.setElevation(dp(1));
        TextView t = Ui.tv(this, name, 13, p.text, true);
        c.addView(t);
        TextView s = Ui.tv(this, desc, 10.2f, p.textSub, false);
        s.setLineSpacing(dp(2), 1f);
        s.setPadding(0, dp(4), 0, 0);
        c.addView(s);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private void addHelpCard() {
        LinearLayout card = card();
        card.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        TextView t = Ui.tv(this, "完整使用说明", 15, p.text, true);
        card.addView(t);
        TextView s = Ui.tv(this, "每个功能的用途、步骤、风险、root 要求、支持范围，逐条写清楚。",
                11, p.textSub, false);
        s.setPadding(0, dp(4), 0, dp(8));
        card.addView(s);
        TextView go = smallButton("打开说明", p.primary, p.onPrimary);
        go.setOnClickListener(v -> startActivity(new Intent(this, HelpActivity.class)));
        card.addView(go);
        body.addView(card);
    }

    private void openTool(String mode, String path) {
        Intent i = new Intent(this, ToolActivity.class);
        i.putExtra("mode", mode);
        if (path != null) i.putExtra("path", path);
        startActivity(i);
    }

    private TextView sectionTitle(String s) {
        TextView t = Ui.tv(this, s, 15, p.text, true);
        t.setPadding(0, dp(18), 0, dp(4));
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setBackground(Ui.bg(this, p.surface, 14));
        c.setElevation(dp(1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView smallButton(String text, int bg, int fg) {
        TextView t = Ui.tv(this, text, 10.8f, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.bg(this, bg, 9));
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        return t;
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
