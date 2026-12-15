package com.clearblue.storagelab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 通用工具页：一个模式 = 一段可解释的流程；所有输出都留在同一块日志里。 */
public class ToolActivity extends Activity {

    private Palette p;
    private String mode = "info";
    private String startPath;
    private LinearLayout body;
    private LinearLayout fields;
    private TextView output;
    private TextView runButton;
    private TextView progressView;
    private boolean busy;
    private volatile boolean cancelled;

    private EditText path1;
    private EditText path2;
    private EditText path3;
    private int benchMb = 256;
    private String scheme = "auto";
    private boolean rootAvailable;
    private boolean rootChecked;
    private LinearLayout schemeRow;
    private TextView schemeHint;
    private boolean useExternalPath;
    private String selectedExternalPath = "";
    private TextView manualChip;
    private TextView externalChip;
    private LinearLayout externalBox;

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
        mode = getIntent() == null ? "info" : getIntent().getStringExtra("mode");
        if (mode == null) mode = "info";
        startPath = getIntent() == null ? null : getIntent().getStringExtra("path");
        setContentView(build());
        new Thread(() -> {
            final boolean r = StorageProbe.hasRoot();
            runOnUiThread(() -> {
                rootAvailable = r;
                rootChecked = true;
                refreshScheme();
            });
        }, "root-check").start();
        if ("info".equals(mode) || "mounts".equals(mode) || "partitions".equals(mode)
                || "smart".equals(mode) || "recover".equals(mode)) {
            run();
        }
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        root.setFitsSystemWindows(true);

        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 10, 12, 8);
        TextView back = Ui.tv(this, "返回", 11.5f, p.textSub, false);
        back.setPadding(dp(6), dp(6), dp(10), dp(6));
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView title = Ui.tv(this, titleOf(mode), 17, p.text, true);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView copy = Ui.tv(this, "复制输出", 10.5f, p.primary, true);
        copy.setPadding(dp(8), dp(6), dp(2), dp(6));
        copy.setOnClickListener(v -> copyOutput());
        bar.addView(copy);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), 0, dp(16), dp(28));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView desc = Ui.tv(this, descOf(mode), 11.5f, p.textSub, false);
        desc.setLineSpacing(dp(3), 1f);
        body.addView(desc);

        body.addView(schemeCard());
        fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(0, dp(10), 0, dp(4));
        body.addView(fields);
        buildFields();

        runButton = Ui.tv(this, "开始", 13, p.onPrimary, true);
        runButton.setGravity(Gravity.CENTER);
        runButton.setBackground(Ui.bg(this, p.primary, 11));
        runButton.setPadding(dp(14), dp(10), dp(14), dp(10));
        runButton.setOnClickListener(v -> confirmThenRun());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.bottomMargin = dp(8);
        body.addView(runButton, blp);

        progressView = Ui.tv(this, "", 10.5f, p.primary, false);
        progressView.setPadding(dp(2), 0, dp(2), dp(6));
        body.addView(progressView);

        output = Ui.tv(this, "", 10.5f, p.text, false);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true);
        output.setLineSpacing(dp(2), 1f);
        output.setPadding(dp(12), dp(12), dp(12), dp(12));
        output.setBackground(Ui.bg(this, p.surface, 12));
        body.addView(output);

        if ("recover".equals(mode)) {
            TextView restore = Ui.tv(this, "把能读到的项目复制到 StorageManager/Recovered", 11, p.chipText, true);
            restore.setGravity(Gravity.CENTER);
            restore.setBackground(Ui.bg(this, p.surfaceAlt, 10));
            restore.setPadding(dp(12), dp(9), dp(12), dp(9));
            restore.setOnClickListener(v -> restoreAll());
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(8);
            body.addView(restore, rlp);
        }
        if ("format".equals(mode)) {
            TextView sys = Ui.tv(this, "打开系统存储设置（非 root 时可在这里格式化 SD 卡 / U 盘）", 11, p.textSub, true);
            sys.setGravity(Gravity.CENTER);
            sys.setPadding(dp(10), dp(10), dp(10), dp(10));
            sys.setOnClickListener(v -> {
                try { startActivity(new Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)); }
                catch (Throwable t) { Toast.makeText(this, "系统没有存储设置页", Toast.LENGTH_SHORT).show(); }
            });
            body.addView(sys);
        }
        return root;
    }

    private View schemeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(8));
        card.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        TextView title = Ui.tv(this, "执行方案（root / 非 root 自己选）", 10.5f, p.text, true);
        card.addView(title);
        schemeRow = new LinearLayout(this);
        schemeRow.setOrientation(LinearLayout.HORIZONTAL);
        schemeRow.setPadding(0, dp(6), 0, 0);
        card.addView(schemeRow);
        schemeHint = Ui.tv(this, "", 9.8f, p.textSub, false);
        schemeHint.setLineSpacing(dp(2), 1f);
        schemeHint.setPadding(0, dp(5), 0, 0);
        card.addView(schemeHint);
        scheme = getSharedPreferences("storage_scheme", 0).getString("scheme", "auto");
        refreshScheme();
        return card;
    }

    private void refreshScheme() {
        if (schemeRow == null) return;
        schemeRow.removeAllViews();
        addSchemeChip("自动", "auto", "有 root 时优先用 root，没有就自动走安全方案");
        addSchemeChip("仅安全", "safe", "只用应用层权限，不碰裸设备");
        addSchemeChip("强制 Root", "root", "只走 root；没 root 会直接报错，不偷偷降级");
        String root = rootChecked ? (rootAvailable ? "可用" : "不可用") : "检测中";
        String current = "auto".equals(scheme) ? "自动" : ("safe".equals(scheme) ? "仅安全" : "强制 Root");
        schemeHint.setText("root：" + root + "  ·  当前：" + current + "\n" + schemePros(scheme)
                + "\n本功能：" + modeSchemeNote());
    }

    private void addSchemeChip(String label, String key, String desc) {
        boolean selected = key.equals(scheme);
        TextView chip = Ui.tv(this, label, 10, selected ? p.primary : p.chipText, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(9), dp(6), dp(9), dp(6));
        chip.setBackground(Ui.bg(this, selected ? p.surface : p.chipBg, 8));
        chip.setOnClickListener(v -> {
            scheme = key;
            getSharedPreferences("storage_scheme", 0).edit().putString("scheme", key).apply();
            refreshScheme();
        });
        chip.setTag(desc);
        schemeRow.addView(chip);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(7);
        chip.setLayoutParams(lp);
    }

    private String modeSchemeNote() {
        switch (mode) {
            case "format": return "非 root 只能打开系统设置格式化；root 才能对指定 /dev/block 选 ext4/vfat/exfat/ntfs/f2fs，控制更细，但写错设备不可逆。";
            case "backup": return "两种方案都做文件复制 + SHA-256；root 额外可保留权限/时间（当前界面仍走安全复制，避免 tar 恢复踩权限坑）。";
            case "recover": return "非 root 查媒体库/回收站；root 可加「原始扇区恢复」按签名切段，但结果不保证完整。";
            case "badblocks": return "非 root 是文件级读错误；root 是盘面 badblocks，耗时更长但更接近电脑检测。";
            case "mount": return "非 root 不能 mount，只能跳系统设置；root 可指定设备和挂载点。";
            case "perm": return "非 root 只能改自己能访问的文件；root 可 chmod/chown 系统和其他应用文件，风险更高。";
            case "trim": return "非 root 不能发 TRIM；root 可对指定挂载点 fstrim。";
            case "hddinfo": return "非 root 只看卷；root 可读 HPA/DCO、缓存等固件参数。";
            case "gptverify": return "非 root 只看挂载；root 可只读校验 GPT/MBR。";
            case "gptrepair": return "只有 root 能写分区表；非 root 直接拒绝。写前先备份头尾。";
            case "image": return "非 root 用目录备份；root 用 dd 做分区/整盘镜像，能保留空闲块和分区表。";
            case "sysapp": return "非 root 看不到 /data/data；root 可统计各应用数据占用。";
            case "readscan": return "此功能不分 root/非 root，都是文件级读取；root 版本请用「坏道扫描」。";
            case "real": case "bench": case "dup": case "wipe": case "shred": return "此功能两种方案相同，都走应用层文件 API；不碰裸设备。";
            default: return "此功能默认按当前方案执行；界面会写明实际走了哪条路。";
        }
    }

    private String schemePros(String s) {
        if ("safe".equals(s)) return "安全方案：不动裸设备、不申请 root、误操作最多坏文件；缺点是格式化、坏道、分区、S.M.A.R.T.、/data 这些都做不了。";
        if ("root".equals(s)) return "Root 方案：能读块设备、挂载、格式化、fsck、坏道、S.M.A.R.T.、分区表；缺点是错误命令可能直接毁盘，必须先备份。";
        return "自动：有 root 就用 root 做底层，没有就退回安全方案；优点是不用每次选，缺点是你无法预知这次到底走了哪条路。";
    }

    private boolean useRoot() {
        if ("safe".equals(scheme)) return false;
        if (!rootChecked) { rootAvailable = StorageProbe.hasRoot(); rootChecked = true; }
        if ("root".equals(scheme) && !rootAvailable) return false;
        return rootAvailable;
    }

    private boolean requireRootForced() {
        if ("root".equals(scheme) && !rootAvailable) {
            append("你选了「强制 Root」，但当前没有可用 root。请先 root，或把方案切回「自动 / 仅安全」。");
            return true;
        }
        return false;
    }

    private void buildFields() {
        fields.removeAllViews();
        boolean externalable = externalableMode();
        useExternalPath = false;
        selectedExternalPath = "";
        if (externalable) addPathModeCard();
        String defPath = startPath;
        if (defPath == null || defPath.isEmpty()) defPath = Environment.getExternalStorageDirectory().getAbsolutePath();
        if ("capacity".equals(mode) || "capacityfull".equals(mode)) {
            path1 = field("外接存储路径", defPath);
        } else if ("badblocks".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…，需先卸载）", firstDevice());
        } else if ("rawscan".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…）", firstDevice());
            path2 = field("最多扫描多少 MB（1–4096）", "256");
            path2.setInputType(InputType.TYPE_CLASS_NUMBER);
        } else if ("mount".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…）", firstDevice());
            path2 = field("挂载点（绝对路径，例如 /mnt/usb）", "/mnt/usb");
        } else if ("unmount".equals(mode)) {
            path1 = field("要卸载的挂载点", "/mnt/usb");
        } else if ("perm".equals(mode)) {
            path1 = field("文件或目录路径", defPath);
            path2 = field("权限（例如 755，可留空）", "755");
            path3 = field("所有者（例如 root:root，可留空）", "");
        } else if ("trim".equals(mode)) {
            path1 = field("要 TRIM 的挂载点", "/data");
        } else if ("hddinfo".equals(mode) || "gptverify".equals(mode) || "gptrepair".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…）", firstDevice());
        } else if ("image".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…）", firstDevice());
            path2 = field("镜像输出文件", new File(Environment.getExternalStorageDirectory(),
                    "StorageManager/Images/partition-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".img").getAbsolutePath());
            path3 = field("最多多少 MB（0 = 整盘，可能很大）", "0");
            path3.setInputType(InputType.TYPE_CLASS_NUMBER);
        } else if ("bench".equals(mode)) {
            path1 = field("测试目录（必须可写）", new File(Environment.getExternalStorageDirectory(), "StorageManager/Bench").getAbsolutePath());
            addSizeChips();
        } else if ("real".equals(mode) || "readscan".equals(mode) || "dup".equals(mode)) {
            path1 = field("要扫描的目录", defPath);
        } else if ("backup".equals(mode)) {
            path1 = field("源目录", defPath);
            path2 = field("备份到", new File(Environment.getExternalStorageDirectory(),
                    "StorageManager/Backups/" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date())).getAbsolutePath());
        } else if ("restore".equals(mode)) {
            path1 = field("备份目录（含 _storagelab_manifest.txt）", new File(Environment.getExternalStorageDirectory(), "StorageManager/Backups").getAbsolutePath());
            path2 = field("恢复到", new File(Environment.getExternalStorageDirectory(), "StorageManager/Restored").getAbsolutePath());
        } else if ("shred".equals(mode)) {
            path1 = field("要安全删除的文件", defPath);
        } else if ("wipe".equals(mode)) {
            path1 = field("要覆盖空闲空间的目录", defPath);
            path2 = field("覆盖多少 MB", "256");
            path2.setInputType(InputType.TYPE_CLASS_NUMBER);
        } else if ("format".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…）", firstDevice());
            addFsChips();
        } else if ("fsck".equals(mode) || "smart".equals(mode)) {
            path1 = field("块设备路径（/dev/block/…）", firstDevice());
        } else {
            path1 = field("可选：只看某个路径", defPath);
        }
        if (externalable) addExternalChooser();
    }

    private boolean externalableMode() {
        return "real".equals(mode) || "readscan".equals(mode) || "dup".equals(mode)
                || "bench".equals(mode) || "backup".equals(mode) || "restore".equals(mode)
                || "shred".equals(mode) || "wipe".equals(mode) || "perm".equals(mode)
                || "capacity".equals(mode) || "capacityfull".equals(mode);
    }

    private void addPathModeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(9));
        card.setBackground(Ui.bgStroke(this, p.surfaceAlt, 12, p.divider, 0.5f));
        card.addView(Ui.tv(this, "路径来源（每次执行只能选一种）", 10.5f, p.text, true));
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(7), 0, 0);
        manualChip = Ui.tv(this, "手动输入", 11, p.chipText, true);
        externalChip = Ui.tv(this, "选择外接存储", 11, p.chipText, true);
        manualChip.setGravity(Gravity.CENTER);
        externalChip.setGravity(Gravity.CENTER);
        manualChip.setPadding(dp(12), dp(8), dp(12), dp(8));
        externalChip.setPadding(dp(12), dp(8), dp(12), dp(8));
        manualChip.setOnClickListener(v -> { useExternalPath = false; updatePathMode(); });
        externalChip.setOnClickListener(v -> {
            if (StorageProbe.externalVolumes(this).isEmpty()) {
                Toast.makeText(this, "没有检测到外接存储，请先插好 OTG / 内存卡", Toast.LENGTH_SHORT).show();
                return;
            }
            useExternalPath = true;
            updatePathMode();
        });
        row.addView(manualChip);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        row.addView(externalChip, lp);
        card.addView(row);
        fields.addView(card);
    }

    private void addExternalChooser() {
        externalBox = new LinearLayout(this);
        externalBox.setOrientation(LinearLayout.VERTICAL);
        externalBox.setPadding(0, dp(6), 0, 0);
        externalBox.addView(Ui.tv(this, "检测到的外接存储（点一下选中）", 10.5f, p.textSub, true));
        List<StorageProbe.Volume> vols = StorageProbe.externalVolumes(this);
        if (vols.isEmpty()) {
            externalBox.addView(Ui.tv(this, "当前没有外接存储。接好设备后返回第 2 页刷新。", 11, p.textSub, false));
        } else {
            for (StorageProbe.Volume v : vols) {
                TextView item = Ui.tv(this, v.label + "  ·  " + v.path, 11, p.chipText, false);
                item.setPadding(dp(11), dp(8), dp(11), dp(8));
                item.setBackground(Ui.bg(this, p.surface, 9));
                item.setOnClickListener(x -> {
                    selectedExternalPath = v.path;
                    for (int i = 0; i < externalBox.getChildCount(); i++) {
                        View child = externalBox.getChildAt(i);
                        if (child instanceof TextView && child != externalBox.getChildAt(0))
                            child.setBackground(Ui.bg(this, p.surface, 9));
                    }
                    item.setBackground(Ui.bg(this, p.surfaceAlt, 9));
                    updatePathMode();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(5);
                externalBox.addView(item, lp);
            }
            selectedExternalPath = startPath != null && !startPath.isEmpty() ? startPath : vols.get(0).path;
            for (int i = 1; i < externalBox.getChildCount(); i++) {
                View child = externalBox.getChildAt(i);
                if (child instanceof TextView && ((TextView) child).getText().toString().contains(selectedExternalPath))
                    child.setBackground(Ui.bg(this, p.surfaceAlt, 9));
            }
        }
        fields.addView(externalBox);
        updatePathMode();
    }

    private void updatePathMode() {
        if (manualChip == null || externalChip == null) return;
        manualChip.setBackground(Ui.bg(this, useExternalPath ? p.surface : p.surfaceAlt, 9));
        externalChip.setBackground(Ui.bg(this, useExternalPath ? p.surfaceAlt : p.surface, 9));
        if (path1 != null) {
            path1.setEnabled(!useExternalPath);
            path1.setAlpha(useExternalPath ? 0.55f : 1f);
        }
        if (externalBox != null) externalBox.setVisibility(useExternalPath ? View.VISIBLE : View.GONE);
    }

    private String firstDevice() {
        List<StorageProbe.Volume> vs = StorageProbe.volumes(this);
        for (StorageProbe.Volume v : vs) if (v.device != null && v.device.startsWith("/dev/block/")) return v.device;
        return "/dev/block/sda";
    }

    private EditText field(String label, String value) {
        TextView l = Ui.tv(this, label, 10.5f, p.textSub, true);
        l.setPadding(0, dp(6), 0, dp(3));
        fields.addView(l);
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextSize(12);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setSingleLine(true);
        e.setPadding(dp(11), dp(8), dp(11), dp(8));
        e.setBackground(Ui.bg(this, p.surface, 10));
        fields.addView(e);
        return e;
    }

    private void addSizeChips() {
        TextView l = Ui.tv(this, "测试大小", 10.5f, p.textSub, true);
        l.setPadding(0, dp(8), 0, dp(4));
        fields.addView(l);
        LinearLayout row = Ui.row(this);
        int[] sizes = {64, 256, 512};
        for (final int size : sizes) {
            TextView chip = Ui.tv(this, size + " MB", 11, p.chipText, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(13), dp(7), dp(13), dp(7));
            chip.setBackground(Ui.bg(this, size == benchMb ? p.surfaceAlt : p.chipBg, 9));
            chip.setOnClickListener(v -> {
                benchMb = size;
                for (int i = 0; i < row.getChildCount(); i++) {
                    row.getChildAt(i).setBackground(Ui.bg(this, p.chipBg, 9));
                }
                chip.setBackground(Ui.bg(this, p.surfaceAlt, 9));
            });
            row.addView(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            chip.setLayoutParams(lp);
        }
        fields.addView(row);
    }

    private String chosenFs = "ext4";

    private void addFsChips() {
        TextView l = Ui.tv(this, "目标文件系统", 10.5f, p.textSub, true);
        l.setPadding(0, dp(9), 0, dp(4));
        fields.addView(l);
        LinearLayout row = Ui.row(this);
        String[] fss = {"ext4", "vfat", "exfat", "ntfs", "f2fs"};
        for (final String fs : fss) {
            TextView chip = Ui.tv(this, fs, 10.8f, p.chipText, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(11), dp(7), dp(11), dp(7));
            chip.setBackground(Ui.bg(this, fs.equals(chosenFs) ? p.surfaceAlt : p.chipBg, 9));
            chip.setOnClickListener(v -> {
                chosenFs = fs;
                for (int i = 0; i < row.getChildCount(); i++) row.getChildAt(i).setBackground(Ui.bg(this, p.chipBg, 9));
                chip.setBackground(Ui.bg(this, p.surfaceAlt, 9));
            });
            row.addView(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(7);
            chip.setLayoutParams(lp);
        }
        fields.addView(row);
    }

    private boolean destructive() {
        return "format".equals(mode) || "fsck".equals(mode) || "shred".equals(mode) || "wipe".equals(mode)
                || "capacityfull".equals(mode);
    }

    private void confirmThenRun() {
        if (busy) { Toast.makeText(this, "正在执行，请稍候", Toast.LENGTH_SHORT).show(); return; }
        String tip = "";
        if ("format".equals(mode)) tip = "格式化会抹掉 " + text(path1) + " 上的分区数据，且不可撤销。\n\n确认设备路径无误、卷已卸载、重要数据已备份。";
        else if ("fsck".equals(mode)) tip = "fsck 只读检查，但卷必须已卸载；挂载状态下执行会被拒绝。";
        else if ("shred".equals(mode)) tip = "将用随机数据覆盖该文件 3 遍再删除。闪存因磨损均衡，物理擦除无法百分百保证。";
        else if ("wipe".equals(mode)) tip = "会在目标目录创建大文件再删除，用来覆盖空闲空间。空间不足会中断，不会删除原有文件。";
        else if ("capacityfull".equals(mode)) tip = "会向外接卷写满可用空间再回读校验，最后删除测试文件。容量大时可能耗时很久；期间不要拔线、断电或运行其他写入任务。";
        if (destructive()) {
            new AlertDialog.Builder(this)
                    .setTitle("确认高风险操作")
                    .setMessage(tip)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("我确认，继续", (d, w) -> {
                        if ("format".equals(mode)) secondConfirmFormat(); else run();
                    })
                    .show();
        } else run();
    }

    private void secondConfirmFormat() {
        EditText check = new EditText(this);
        check.setHint("输入设备名，例如 sda1");
        String dev = text(path1);
        String name = dev.substring(dev.lastIndexOf('/') + 1);
        new AlertDialog.Builder(this)
                .setTitle("再确认一次")
                .setMessage("即将对 " + dev + " 执行 mkfs." + chosenFs + "。\n请输入设备名 " + name + " 以继续。")
                .setView(check)
                .setNegativeButton("取消", null)
                .setPositiveButton("格式化", (d, w) -> {
                    if (name.equals(check.getText().toString().trim())) run();
                    else Toast.makeText(this, "设备名不一致，已取消", Toast.LENGTH_LONG).show();
                })
                .show();
    }

    private void run() {
        if (busy) return;
        busy = true;
        cancelled = false;
        output.setText("");
        setRun("执行中…", p.surfaceAlt, p.textSub);
        progress("准备中…");
        new Thread(this::work, "storagelab-tool").start();
    }

    private void work() {
        try {
            switch (mode) {
                case "badblocks": {
                    if (requireRootForced()) break;
                    boolean root = useRoot();
                    append("方案：" + (root ? "Root 只读扇区扫描" : "安全模式（不做盘面扫描）") + "\n\n");
                    append(StorageProbe.badBlocks(root, text(path1)));
                    break;
                }
                case "rawscan": {
                    if (requireRootForced()) break;
                    boolean root = useRoot();
                    append("方案：" + (root ? "Root 原始扇区签名扫描" : "安全模式（媒体库/回收站）") + "\n\n");
                    File out = new File(Environment.getExternalStorageDirectory(), "StorageManager/Recovered-Raw");
                    append(StorageProbe.rawCarve(root, text(path1), parseInt(text(path2), 256), out, this::progress));
                    break;
                }
                case "mount": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root mount" : "非 root（只能给系统设置入口）") + "\n\n");
                    if (!useRoot()) {
                        append("未 root：应用层不能 mount。\n请用系统设置里的存储挂载，或 root 后再用。");
                        break;
                    }
                    append(StorageProbe.mountDevice(true, text(path1), text(path2)));
                    break;
                }
                case "unmount": {
                    if (requireRootForced()) break;
                    if (!useRoot()) { append("未 root：应用层不能 umount。"); break; }
                    append(StorageProbe.unmount(true, text(path1)));
                    break;
                }
                case "perm": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root chmod/chown" : "非 root（只改自己能访问的）") + "\n\n");
                    append(StorageProbe.chmodChown(useRoot(), text(path1), text(path2), text(path3)));
                    break;
                }
                case "trim": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root fstrim" : "非 root（只给说明）") + "\n\n");
                    append(StorageProbe.trim(useRoot(), text(path1)));
                    break;
                }
                case "hddinfo": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root hdparm" : "非 root（只给卷信息）") + "\n\n");
                    if (!useRoot()) { append("未 root：读不到 HPA/DCO、缓存、SMART。\n"); append(StorageProbe.humanInfo(this)); break; }
                    append(StorageProbe.hddInfo(true, text(path1)));
                    break;
                }
                case "gptverify": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root 只读校验" : "非 root（只给挂载信息）") + "\n\n");
                    append(StorageProbe.gptVerify(useRoot(), text(path1)));
                    break;
                }
                case "gptrepair": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root 备份头修复（危险）" : "非 root（拒绝写分区表）") + "\n\n");
                    append(StorageProbe.gptRepairBackup(useRoot(), text(path1)));
                    break;
                }
                case "image": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root dd 镜像" : "非 root（目录备份）") + "\n\n");
                    append(StorageProbe.imageDump(useRoot(), text(path1), new File(text(path2)), parseInt(text(path3), 0)));
                    break;
                }
                case "sysapp": {
                    if (requireRootForced()) break;
                    append("方案：" + (useRoot() ? "Root 读取 /data/data 统计" : "非 root（看不到）") + "\n\n");
                    append(StorageProbe.systemApps(useRoot()));
                    break;
                }
                case "info": append(StorageProbe.humanInfo(this)); break;
                case "mounts": showMounts(); break;
                case "partitions": {
                    boolean root = StorageProbe.hasRoot();
                    append("root：" + (root ? "可用" : "不可用") + "\n");
                    append(join(StorageProbe.partitionTable(this, root)));
                    break;
                }
                case "smart": {
                    if (requireRootForced()) break;
                    boolean root = useRoot();
                    append("root：" + (root ? "可用" : "不可用") + "\n");
                    append(join(StorageProbe.smartInfo(text(path1), root)));
                    break;
                }
                case "capacity": {
                    StorageProbe.Volume v = StorageProbe.findVolume(this, text(path1));
                    if (v == null) v = StorageProbe.volumeAt(text(path1));
                    append(StorageProbe.capacityQuick(v, useRoot()));
                    break;
                }
                case "capacityfull": {
                    StorageProbe.Volume v = StorageProbe.findVolume(this, text(path1));
                    if (v == null) v = StorageProbe.volumeAt(text(path1));
                    append(StorageProbe.capacityFull(v, this::progress, () -> cancelled));
                    break;
                }
                case "bench": runBench(); break;
                case "real": runScan(false); break;
                case "readscan": runScan(true); break;
                case "dup": runDup(); break;
                case "wipe": runWipe(); break;
                case "backup": runBackup(); break;
                case "restore": runRestore(); break;
                case "recover": runRecover(); break;
                case "shred": append(StorageProbe.shred(new File(text(path1)))); break;
                case "format": {
                    if (requireRootForced()) break;
                    boolean root = useRoot();
                    append(StorageProbe.format(root, text(path1), chosenFs, null));
                    break;
                }
                case "partfix": {
                    if (requireRootForced()) break;
                    boolean root = useRoot();
                    append(StorageProbe.lostPartitionScan(root));
                    break;
                }
                case "fsck": {
                    if (requireRootForced()) break;
                    boolean root = useRoot();
                    append(StorageProbe.fsck(root, text(path1)) + "\n\n文件系统：" + StorageProbe.fsOf(text(path1)));
                    break;
                }
                default: append("未知模式：" + mode);
            }
        } catch (Throwable t) {
            append("执行失败：" + StorageProbe.shortErr(t));
        } finally {
            final String done = cancelled ? "已取消" : "完成";
            runOnUiThread(() -> {
                busy = false;
                setRun("再执行一次", p.primary, p.onPrimary);
                progress(done);
            });
        }
    }

    private void showMounts() {
        append("挂载点 | 文件系统 | 设备 | 选项\n");
        for (StorageProbe.Mount m : StorageProbe.realMounts()) {
            append(m.point + " | " + m.fs + " | " + m.source + " | " + m.options + "\n");
        }
    }

    private void runBench() {
        File dir = new File(text(path1));
        if (!dir.exists()) dir.mkdirs();
        append("目标：" + dir.getAbsolutePath() + "\n文件系统：" + StorageProbe.fsOf(dir.getAbsolutePath()) + "\n\n");
        final StorageProbe.BenchResult[] box = new StorageProbe.BenchResult[1];
        box[0] = StorageProbe.benchmark(dir, benchMb, this::progress);
        StorageProbe.BenchResult r = box[0];
        if (r.writeMs <= 0 && r.readMs <= 0) { append(r.path); return; }
        append("写入：" + StorageProbe.fmtBytes(r.bytes) + " / " + r.writeMs + " ms = "
                + String.format(Locale.US, "%.1f MB/s", r.writeMb) + "\n");
        append("读取：" + StorageProbe.fmtBytes(r.bytes) + " / " + r.readMs + " ms = "
                + String.format(Locale.US, "%.1f MB/s", r.readMb) + "\n");
        append("4K 随机写：" + String.format(Locale.US, "%.0f IOPS", r.randomIops)
                + "（" + r.randomMs + " ms，256 次）\n\n");
        append("说明：应用层测的是「文件 + 文件系统 + 内核缓存」后的速度，不等于硬盘厂商标称的裸盘速度；"
                + "U 盘、读卡器还受 USB 总线和卡本身限制。\n");
    }

    private void runScan(boolean read) {
        File root = new File(text(path1));
        append("扫描：" + root.getAbsolutePath() + "\n文件系统：" + StorageProbe.fsOf(root.getAbsolutePath()) + "\n\n");
        StorageProbe.ScanResult r = StorageProbe.scan(root, read, this::progress);
        append("文件 " + r.files + "，目录 " + r.dirs + "，用时 " + (r.elapsedMs / 1000) + " 秒\n");
        append("表观大小：" + StorageProbe.fmtBytes(r.apparent) + "\n");
        append("磁盘实际占用：" + StorageProbe.fmtBytes(r.allocated) + "\n");
        append("两者差值：" + StorageProbe.fmtBytes(Math.abs(r.apparent - r.allocated))
                + (r.apparent > r.allocated ? "（稀疏 / 压缩 / 共享块）" : "（簇对齐、元数据、目录占用）") + "\n");
        if (read) {
            append("逐字节读取：" + StorageProbe.fmtBytes(r.bytes) + "，I/O 错误 " + r.errors
                    + "，慢读 " + r.slowReads + " 次（>200ms）\n");
            for (String s : r.errorSamples) append("  ! " + s + "\n");
            for (String s : r.slowSamples) append("  · " + s + "\n");
            append("\n这不是硬盘 SMART 坏道表；它只能发现「读不出来 / 读得异常慢」的文件和区域。"
                    + "真正的盘面坏道需要 root + 厂商工具或 smartctl。\n");
        }
        if (!r.bigFiles.isEmpty()) {
            append("\n最大的文件：\n");
            int n = 0;
            for (File f : r.bigFiles) {
                append("  " + StorageProbe.fmtBytes(f.length()) + "  " + f.getAbsolutePath() + "\n");
                if (++n >= 20) break;
            }
        }
        if (r.unreadable > 0) append("\n无法列出的目录：" + r.unreadable + " 个（权限或坏块）\n");
    }

    private void runDup() {
        File root = new File(text(path1));
        append("扫描 5 MB 以上文件，按「大小 + 首 1 MB SHA-256」找重复。\n\n");
        List<File> dup = StorageProbe.duplicates(root, 200);
        if (dup.isEmpty()) { append("没有找到重复文件。"); return; }
        append("疑似重复 " + dup.size() + " 个：\n");
        long waste = 0;
        for (File f : dup) {
            append("  " + StorageProbe.fmtBytes(f.length()) + "  " + f.getAbsolutePath() + "\n");
            waste += f.length();
        }
        append("\n合计 " + StorageProbe.fmtBytes(waste) + "，删除前请自己确认不是同名不同内容。\n");
    }

    private void runWipe() {
        int mb;
        try { mb = Integer.parseInt(text(path2)); } catch (Throwable t) { mb = 256; }
        append("目标目录：" + text(path1) + "\n覆盖量：" + mb + " MB\n\n");
        append(StorageProbe.wipeFree(new File(text(path1)), mb, this::progress));
    }

    private void runBackup() {
        File src = new File(text(path1));
        File dst = new File(text(path2));
        append("源：" + src.getAbsolutePath() + "\n目标：" + dst.getAbsolutePath() + "\n\n");
        List<String> log = new ArrayList<>();
        boolean ok = StorageProbe.backup(src, dst, this::progress, log);
        append(join(log));
        append(ok ? "\n备份完成。" : "\n备份未完成，请看上面的原因。");
    }

    private void runRestore() {
        File src = new File(text(path1));
        File dst = new File(text(path2));
        append("备份：" + src.getAbsolutePath() + "\n恢复到：" + dst.getAbsolutePath() + "\n\n");
        List<String> log = new ArrayList<>();
        boolean ok = StorageProbe.restore(src, dst, this::progress, log);
        append(join(log));
        append(ok ? "\n恢复完成，所有文件校验通过。" : "\n恢复结束，但有条目未通过，请看日志。");
    }

    private void runRecover() {
        append("正在查媒体库残留、LOST.DIR、.Trash 与暂存区…\n\n");
        List<StorageProbe.RecoveryItem> items = StorageProbe.recoverable(this);
        if (items.isEmpty()) {
            append("没有找到可读的残留记录。\n\n说明：Android 应用层没有裸块设备权限，"
                    + "无法像电脑上的 Recuva / PhotoRec 那样扫描已删除扇区。"
                    + "这里的「找回」只覆盖系统媒体库还留着索引、但文件已被删的记录，"
                    + "以及系统/应用回收站里仍存在的文件。要深度扇区恢复，需要 root 后对块设备做只读扫描，"
                    + "且恢复结果不能写回原盘。\n");
            return;
        }
        append("找到 " + items.size() + " 项：\n");
        for (StorageProbe.RecoveryItem it : items) {
            append("  [" + it.source + "] " + it.name + "  " + StorageProbe.fmtBytes(it.size) + "\n      " + it.path + "\n");
        }
        append("\n能读到原文件的，可用下面的按钮复制到 StorageManager/Recovered；"
                + "只剩媒体库记录、原文件已不在的，应用层无法凭空还原内容。\n");
    }

    private void restoreAll() {
        new Thread(() -> {
            List<StorageProbe.RecoveryItem> items = StorageProbe.recoverable(this);
            File outDir = new File(Environment.getExternalStorageDirectory(), "StorageManager/Recovered");
            if (!outDir.exists()) outDir.mkdirs();
            int ok = 0, fail = 0;
            for (StorageProbe.RecoveryItem it : items) {
                File in = new File(it.path);
                if (!in.isFile()) { fail++; continue; }
                File out = new File(outDir, System.currentTimeMillis() + "_" + it.name.replace("/", "_"));
                try {
                    java.io.FileInputStream fis = new java.io.FileInputStream(in);
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
                    fis.close(); fos.close();
                    ok++;
                } catch (Throwable t) { fail++; }
            }
            final int fok = ok, ffail = fail;
            runOnUiThread(() -> {
                progress("已复制 " + fok + "，失败 " + ffail);
                Toast.makeText(this, "已复制 " + fok + " 项到 StorageManager/Recovered", Toast.LENGTH_LONG).show();
            });
        }, "recover-copy").start();
    }

    private void progress(String s) {
        runOnUiThread(() -> progressView.setText(s));
    }

    private void append(String s) {
        runOnUiThread(() -> {
            output.append(s);
            if (!s.endsWith("\n")) output.append("\n");
        });
    }

    private void setRun(String text, int bg, int fg) {
        runButton.setText(text);
        runButton.setBackground(Ui.bg(this, bg, 11));
        runButton.setTextColor(fg);
    }

    private void copyOutput() {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("存储实验室输出", output.getText()));
        Toast.makeText(this, "输出已复制", Toast.LENGTH_SHORT).show();
    }

    private String text(EditText e) {
        if (e == path1 && useExternalPath && selectedExternalPath != null && !selectedExternalPath.isEmpty())
            return selectedExternalPath;
        return e == null ? "" : e.getText().toString().trim();
    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }

    private String join(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) sb.append(s).append('\n');
        return sb.toString();
    }

    private String titleOf(String m) {
        switch (m) {
            case "info": return "设备总览";
            case "mounts": return "挂载表";
            case "partitions": return "分区表";
            case "smart": return "S.M.A.R.T. 健康";
            case "bench": return "顺序读写与 4K 随机";
            case "capacity": return "真实容量对比";
            case "capacityfull": return "完整容量校验";
            case "real": return "真实占用扫描";
            case "readscan": return "读取完整性与慢块";
            case "dup": return "大文件与重复文件";
            case "wipe": return "覆盖空闲空间";
            case "backup": return "目录备份";
            case "restore": return "从备份恢复";
            case "recover": return "找回已删除文件";
            case "shred": return "安全擦除文件";
            case "format": return "格式化";
            case "partfix": return "丢失分区扫描";
            case "fsck": return "文件系统检查";
            case "badblocks": return "坏道扫描";
            case "rawscan": return "原始扇区恢复";
            case "mount": return "挂载设备";
            case "unmount": return "卸载设备";
            case "perm": return "权限与所有者";
            case "trim": return "TRIM 维护";
            case "hddinfo": return "硬盘固件信息";
            case "gptverify": return "GPT 分区表校验";
            case "gptrepair": return "GPT 备份头修复";
            case "image": return "分区镜像";
            case "sysapp": return "应用数据占用";
            default: return "存储工具";
        }
    }

    private String descOf(String m) {
        switch (m) {
            case "info": return "一次性列出设备型号、Android 版本、内核、内存、root 状态，以及每个卷的路径、文件系统、容量、设备节点、UUID、是否可热插拔。";
            case "mounts": return "逐条读取 /proc/self/mountinfo（读不到时回退 /proc/mounts）。挂载点是判断文件系统类型和设备节点的主要依据。";
            case "partitions": return "读取 /proc/partitions 和挂载表；有 root 时再尝试 fdisk / parted 输出 GPT、MBR 与分区边界。";
            case "smart": return "通过 smartctl 读硬盘健康项。需要 root；应用层自身不可能直接读 S.M.A.R.T.。";
            case "capacity": return "对比系统展示的总容量/可用/已用，与块设备真实容量；展示值来自文件系统，真实值来自 /sys 或 blockdev。它不把已占用当成容量结论。";
            case "capacityfull": return "向外接卷写满可用空间，记录实际写入量，再逐字节回读校验，最后删除测试文件。用于识别扩容盘、只能写一小段就报错的盘和坏块。";
            case "bench": return "在目标目录创建临时文件，写入后 fsync 落盘，再读回；另外做 256 次 4K 随机写估算 IOPS。测完自动删除临时文件。";
            case "real": return "递归统计表观大小与磁盘分配块（st_blocks）。两者差得大，通常是稀疏文件、压缩、共享块或簇对齐。";
            case "readscan": return "把目录里每个文件逐字节读一遍，记录读失败与超过 200 ms 的慢读。用于发现「文件打不开 / 复制卡住」的位置，不替代 SMART 坏道表。";
            case "dup": return "先按文件大小分组，再对同尺寸文件算首 1 MB 的 SHA-256。只做候选判定，删除前请人工确认。";
            case "wipe": return "在目标目录写入随机数据文件并删除，反复直到达到设定 MB。用来降低已删除数据的可读性；不会动原有文件。";
            case "backup": return "完整复制源目录，并生成 _storagelab_manifest.txt，每行记录 SHA-256、大小、相对路径。目标不能放在源目录内部。";
            case "restore": return "读取备份清单，逐个校验 SHA-256，再复制到目标目录。校验失败或缺失的条目会跳过并写进日志，不会静默覆盖。";
            case "recover": return "查 MediaStore 里「有记录、文件已不在」的孤儿项，以及 LOST.DIR、.Trash、暂存区里仍存在的文件。应用层无法扫描裸盘已删除扇区。";
            case "shred": return "对单个文件做 3 遍随机覆盖并 fsync，然后删除。适合 HDD；SSD / U 盘 / 内存卡因磨损均衡与预留块，不能保证物理擦除。";
            case "format": return "对 /dev/block 下的裸设备执行 mkfs。必须 root、必须已卸载、必须通过两次确认（第二次手输设备名）。未 root 时只给系统设置入口。";
            case "partfix": return "只读扫描分区表、块设备、blkid 与 parted 输出，列出 GPT/MBR、分区边界、候选文件系统和现有挂载。不会自动写回分区表；修复步骤会给出命令，但必须由你在镜像上确认后执行。";
            case "badblocks": return "安全方案：只做文件级读取错误与慢块；Root 方案：对已卸载的块设备执行 badblocks 只读扫描。后者更接近电脑式坏道表，但耗时可能几十分钟到几小时。";
            case "rawscan": return "安全方案：只查 MediaStore、LOST.DIR、.Trash 与暂存区；Root 方案：用 dd 只读读块设备，按 JPEG/PNG/PDF/ZIP/MP4/GIF 签名切出候选项。签名切段不是文件系统级恢复。";
            case "mount": return "安全方案：应用层不能 mount，只给系统设置入口；Root 方案：mkdir 挂载点后 mount -t auto。挂载错误、文件系统不支持、SELinux 都会失败。";
            case "unmount": return "安全方案：应用层不能 umount；Root 方案：umount 指定挂载点。仍有进程占用时会失败。";
            case "perm": return "安全方案：只能改自己可访问的文件；Root 方案：chmod/chown 任意路径。改系统文件权限可能导致开机失败。";
            case "trim": return "安全方案：只给说明；Root 方案：fstrim 指定挂载点。TRIM 不可逆，但能帮助闪存回收块。";
            case "hddinfo": return "安全方案：只看卷信息；Root 方案：hdparm 读 HPA/DCO、缓存与硬盘参数。USB 桥接芯片可能不支持。";
            case "gptverify": return "安全方案：只看挂载表；Root 方案：sgdisk -v、gdisk -l、parted -l 只读校验 GPT/MBR。";
            case "gptrepair": return "只在 Root 方案可用：先把 GPT 头尾 dd 到 StorageManager/GPT-Backups，再执行 sgdisk -e 把备份 GPT 移到盘尾。写分区表极危险，必须先有整盘镜像。";
            case "image": return "安全方案：用目录备份；Root 方案：dd 分区/整盘到 .img，conv=noerror,sync 遇坏块继续。镜像可能很大，先确认空间。";
            case "sysapp": return "安全方案：看不到 /data/data；Root 方案：du -sh 统计各应用数据占用。只看，不要直接删别人的数据。";
            case "fsck": return "用 fsck -f -n 做只读检查。卷仍挂载时会被拒绝；需要 root。真正修复要在卸载后由你手动执行 fsck -f -y。";
            default: return "";
        }
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
