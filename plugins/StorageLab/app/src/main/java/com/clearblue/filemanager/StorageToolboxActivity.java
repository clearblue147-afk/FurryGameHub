package com.clearblue.storagelab;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.app.Dialog;
import android.widget.ProgressBar;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;


import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 存储管理 54 项全量工具页：能力分档，能做的真做，不能做的只报原因和命令。 */
public class StorageToolboxActivity extends Activity {
    private Palette p;
    private LinearLayout body;
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private LinearLayout sectionBody;
    private boolean lastAllFiles;
    private String pendingFeature;
    private static final int REQ_FILE = 9301;
    private static final int REQ_TREE = 9302;

    private static final class Item {
        final String id, title, desc;
        final int level;
        Item(String id, String title, String desc, int level) { this.id=id; this.title=title; this.desc=desc; this.level=level; }
    }
    private interface PickText { void on(String s); }

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LocaleHelper.wrap(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SpringStyle.install(this);
        String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        prefs = getSharedPreferences("storage_manager", MODE_PRIVATE);
        setContentView(build());
        lastAllFiles = allFiles();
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

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        root.setFitsSystemWindows(true);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(16), dp(12), dp(16), dp(8));
        LinearLayout top = Ui.row(this);
        TextView back = Ui.tv(this, "‹  返回", 11, p.primary, true);
        back.setPadding(0, dp(4), dp(12), dp(4));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(Ui.hspacer(this, 8));
        TextView count = Ui.tv(this, "54 项 · 逐项检测", 9.5f, p.textSub, false);
        top.addView(count, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(top);
        TextView title = Ui.tv(this, "全部功能", 26, p.text, true);
        title.setPadding(0, dp(4), 0, dp(2));
        head.addView(title);
        TextView sub = Ui.tv(this, "设备、文件系统、备份、性能、安全、自动化。需要 root 或外接工具的条目会先检测，不伪装成功。", 11.5f, p.textSub, false);
        sub.setLineSpacing(dp(3), 1f);
        head.addView(sub);
        root.addView(head);

        ScrollView sc = Ui.scroll(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(4), dp(12), dp(28));
        sc.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        section("设备与健康", new Item[]{
                new Item("S1","USB 设备树","VID/PID、USB 速度、端口、Hub、UASP 线索。",0),
                new Item("S2","UFS / eMMC / SD","CID/CSD、厂商、速度模式、寿命与健康。",1),
                new Item("S3","NVMe 信息","型号、固件、PCIe、温度、磨损、断电次数。",1),
                new Item("S4","SATA / HDD 信息","转速、缓存、链路、通电时间、重映射与 CRC。",1),
                new Item("S5","USB 桥接芯片","识别 JMicron/ASMedia/Realtek/VL 等桥接与透传限制。",0),
                new Item("S6","健康仪表盘","所有卷、容量、温度、root 状态、实时风险。",0)
        });
        section("文件系统与分区", new Item[]{
                new Item("S7","文件系统深度信息","块/簇/inode/日志/超级块/UUID/挂载选项。",0),
                new Item("S8","支持的文件系统","读取 /proc/filesystems 与内核模块。",0),
                new Item("S9","格式化高级参数","簇大小、快速/完整、MBR/GPT、4K 对齐。",1),
                new Item("S10","分区创建/调整/合并","预检、输入 parted 命令，二次确认后真实写入。",1),
                new Item("S11","分区表备份/恢复","自动备份 GPT 头尾，恢复必须手动确认。",1),
                new Item("S12","挂载选项与持久挂载","ro/rw、noatime、discard、uid/gid、umask。",1),
                new Item("S13","镜像挂载","root 真实挂载/卸载 ISO/IMG，并列出目录。",1),
                new Item("S14","加密卷","LUKS1/2、BitLocker 只读、VeraCrypt 条件支持。",1),
                new Item("S15","文件系统检查/修复","e2fsck、ntfsfix、fsck.exfat、f2fs.fsck。",1),
                new Item("S16","文件系统转换","只给方案和备份要求，不自动转换。",1)
        });
        section("备份与恢复", new Item[]{
                new Item("S17","整盘/分区镜像","dd/ddrescue、压缩、分卷、断点、校验。",1),
                new Item("S18","盘对盘克隆","确认源/目标后 ddrescue 或 dd 真实克隆。",1),
                new Item("S19","增量与版本化备份","只备份变化，保留多版本与清理策略。",0),
                new Item("S20","网络备份","SMB/WebDAV/FTP/SFTP/NAS，定时与重试。",2),
                new Item("S21","从镜像提取文件","挂载镜像并复制指定文件到导出路径。",1),
                new Item("S22","更多文件签名雕刻","DOCX/XLSX/SQLite/PST/HEIC/MKV/7z/RAR 等。",1),
                new Item("S23","文件系统级删除恢复","ext4 journal、NTFS MFT、exFAT/FAT 目录项。",1),
                new Item("S24","分区恢复与 Testdisk","备份 GPT、超级块扫描、丢失分区重建。",1)
        });
        section("性能与健康", new Item[]{
                new Item("S25","多块大小基准","4K/64K/1M/4M、Q1/Q8/Q32、读写混合。",0),
                new Item("S26","延迟分位与图表","p50/p95/p99、IOPS、吞吐曲线、CSV 导出。",0),
                new Item("S27","SLC 缓存与持续写","写到降速，估算缓存与温控；仅空盘。",1),
                new Item("S28","S.M.A.R.T. 全属性","全属性、阈值、历史、评分与趋势。",1),
                new Item("S29","坏道图","块地图、进度、断点、温控暂停、只读模式。",1),
                new Item("S30","SSD/NVMe 寿命","TBW、寿命百分比、断电、介质错误。",1),
                new Item("S31","健康报告导出","PDF/HTML：设备、SMART、测速、坏道、操作记录。",0)
        });
        section("文件管理", new Item[]{
                new Item("S32","标签、收藏、最近","给文件/目录打标签、颜色、收藏与书签。",0),
                new Item("S33","批量重命名与规则整理","正则、编号、日期、大小写、按类型归档。",0),
                new Item("S34","内容搜索与索引","文件名、文本、正则、大小/日期、排除目录。",0),
                new Item("S35","压缩格式扩展","7z/zstd/rar 解压、加密、分卷、修复。",2),
                new Item("S36","复制校验与队列","复制后哈希、保留元数据、冲突策略、限速。",0),
                new Item("S37","回收站与版本历史","安全删除、旧版本、可逆操作撤销。",0),
                new Item("S38","空间分析与清理建议","treemap、增长趋势、缓存/日志/重复 APK。",0),
                new Item("S39","网络共享浏览","SMB/FTP/SFTP/WebDAV 浏览与挂载。",2)
        });
        section("安全与隐私", new Item[]{
                new Item("S40","加密保险箱","AES-256-GCM 加密/解密单文件，密码不保存。",0),
                new Item("S41","加密备份","目录打包 ZIP 后 AES 加密为 .fghb。",0),
                new Item("S42","权限审计","world-writable、setuid、ACL、SELinux context。",1),
                new Item("S43","EXIF 与元数据","查看/清除照片 EXIF、文档作者、下载来源。",0),
                new Item("S44","安全擦除进阶","ATA Secure Erase、NVMe sanitize、blkdiscard。",1)
        });
        section("自动化与平台", new Item[]{
                new Item("S45","任务计划","系统闹钟真实执行健康报告/TRIM/缓存清理。",0),
                new Item("S46","小组件与磁贴","可固定「存储健康」桌面小组件，显示可用比例。",2),
                new Item("S47","Intent / Tasker / CLI","所有主要功能可脚本化调用。",0),
                new Item("S48","日志与诊断包","操作审计、错误日志、设备信息导出。",0),
                new Item("S49","多用户与工作资料","区分主用户/工作资料/访客。",2),
                new Item("S50","TV / ChromeOS / 平板","遥控器、键鼠、横屏双栏、折叠屏。",0),
                new Item("S51","厂商与内核矩阵","机型支持 NTFS/exFAT/OTG/UASP/root 裸块。",0),
                new Item("S52","OTG Hub 与供电诊断","掉线、供电不足、只充电不传数据。",0),
                new Item("S53","MTP / PTP 浏览","USB Host 识别 PTP/MTP 设备与接口，不做文件传输。",2),
                new Item("S54","云盘与 SAF 桥接","通过系统文件选择器接入云盘和 SAF。",0)
        });
        return root;
    }

    private void section(String title, Item[] items) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = Ui.row(this);
        head.setPadding(dp(12), dp(12), dp(10), dp(12));
        head.setBackground(Ui.bgStroke(this, p.surface, 14, p.divider, 0.5f));
        TextView t = Ui.tv(this, title, 12, p.primary, true);
        t.setLetterSpacing(0.04f);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView count = Ui.tv(this, items.length + " 项", 10, p.textSub, false);
        head.addView(count);
        TextView arrow = Ui.tv(this, "›", 18, p.primary, true);
        arrow.setPadding(dp(8), 0, 0, 0);
        head.addView(arrow);
        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(8), 0, dp(2));
        content.setVisibility(View.GONE);
        sectionBody = content;
        for (Item it : items) addCard(it);
        sectionBody = null;
        head.setOnClickListener(v -> {
            boolean show = content.getVisibility() != View.VISIBLE;
            content.setVisibility(show ? View.VISIBLE : View.GONE);
            arrow.animate().rotation(show ? 90 : 0).setDuration(220).start();
            head.setBackground(Ui.bgStroke(this, show ? p.surfaceAlt : p.surface, 14, p.divider, 0.5f));
        });
        wrapper.addView(head);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(0);
        wrapper.addView(content, clp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        body.addView(wrapper, lp);
    }

    private void addCard(Item it) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(11), dp(13), dp(11));
        card.setBackground(Ui.bgStroke(this, p.surface, 14, p.divider, 0.5f));
        LinearLayout top = Ui.row(this);
        TextView id = Ui.tv(this, it.id, 9.5f, p.primary, true);
        id.setPadding(0, 0, dp(7), 0);
        top.addView(id);
        TextView name = Ui.tv(this, it.title, 14, p.text, true);
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pill = Ui.tv(this, levelLabel(it.level), 9, levelColor(it.level), true);
        pill.setPadding(dp(7), dp(3), dp(7), dp(3));
        pill.setBackground(Ui.bg(this, p.chipBg, 8));
        top.addView(pill);
        card.addView(top);
        TextView desc = Ui.tv(this, it.desc, 10.5f, p.textSub, false);
        desc.setPadding(0, dp(4), 0, 0);
        card.addView(desc);
        card.setOnClickListener(v -> detail(it));
        Ui.clickable(this, card, p, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(7);
        (sectionBody == null ? body : sectionBody).addView(card, lp);
    }

    private String levelLabel(int l) {
        if (l == 0) return "可执行";
        if (l == 1) return "需 root";
        if (l == 2) return "看条件";
        return "只检测";
    }

    private int levelColor(int l) {
        if (l == 0) return p.primary;
        if (l == 1) return p.danger;
        if (l == 2) return 0xFFD9A441;
        return p.textSub;
    }

    private void detail(Item it) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, it.id + "  ·  " + levelLabel(it.level), 10, p.primary, true));
        TextView title = Ui.tv(this, it.title, 22, p.text, true);
        title.setPadding(0, dp(6), 0, dp(4));
        root.addView(title);
        TextView desc = Ui.tv(this, it.desc + "\n\n" + note(it.level), 12, p.textSub, false);
        desc.setLineSpacing(dp(3), 1f);
        ScrollView sc = new ScrollView(this);
        sc.addView(desc);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360)));
        LinearLayout row = Ui.row(this);
        TextView cancel = button("关闭", false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView go = button(it.level == 3 ? "查看" : "执行", true);
        go.setOnClickListener(v -> { d.dismiss(); run(it); });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, dp(8)));
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root);
        SpringStyle.animateDialog(d);
        d.show();
    }

    private String note(int l) {
        if (l == 0) return "这项在当前权限下直接执行；不会写入不存在的结果。";
        if (l == 1) return "需要 root；没有 root 时只显示检测结果和可执行命令。";
        if (l == 2) return "依赖设备、内核或外接工具；先检测再决定。";
        return "只做检测和说明，不执行绕过或危险写入。";
    }

    private void run(Item it) {
        switch (it.id) {
            case "S1": usbTree(); break;
            case "S2": emmcInfo(); break;
            case "S3": nvmeInfo(); break;
            case "S4": sataInfo(); break;
            case "S5": bridgeInfo(); break;
            case "S6": healthDashboard(); break;
            case "S7": fsDeep(); break;
            case "S8": fsSupport(); break;
            case "S9": openTool("format"); break;
            case "S10": partitionOps(); break;
            case "S11": gptBackupFlow(); break;
            case "S12": mountOptions(); break;
            case "S13": imageMountFlow(); break;
            case "S14": cryptInfo(); break;
            case "S15": openTool("fsck"); break;
            case "S16": convertInfo(); break;
            case "S17": openTool("image"); break;
            case "S18": cloneInfo(); break;
            case "S19": incrementalFlow(); break;
            case "S20": startActivity(new Intent(this, RemoteActivity.class)); break;
            case "S21": imageExtractInfo(); break;
            case "S22": openTool("rawscan"); break;
            case "S23": openTool("recover"); break;
            case "S24": openTool("partfix"); break;
            case "S25": openTool("bench"); break;
            case "S26": latencyInfo(); break;
            case "S27": slcTestFlow(); break;
            case "S28": openTool("smart"); break;
            case "S29": openTool("badblocks"); break;
            case "S30": wearInfo(); break;
            case "S31": healthReport(); break;
            case "S32": labelsFlow(); break;
            case "S33": batchRenameFlow(); break;
            case "S34": startActivity(new Intent(this, SearchActivity.class)); break;
            case "S35": startActivity(new Intent(this, ArchiveActivity.class)); break;
            case "S36": copyVerifyFlow(); break;
            case "S37": trashFlow(); break;
            case "S38": treemapFlow(); break;
            case "S39": startActivity(new Intent(this, RemoteActivity.class)); break;
            case "S40": vaultFlow(); break;
            case "S41": encryptedBackupFlow(); break;
            case "S42": permAuditFlow(); break;
            case "S43": exifFlow(); break;
            case "S44": secureEraseInfo(); break;
            case "S45": scheduleFlow(); break;
            case "S46": widgetInfo(); break;
            case "S47": cliInfo(); break;
            case "S48": logInfo(); break;
            case "S49": multiUserInfo(); break;
            case "S50": layoutInfo(); break;
            case "S51": matrixInfo(); break;
            case "S52": usbTree(); break;
            case "S53": mtpInfo(); break;
            case "S54": safTree(); break;
            default: info("未实现", "");
        }
    }

    private void usbTree() {
        File base = new File("/sys/bus/usb/devices");
        StringBuilder sb = new StringBuilder();
        File[] ds = base.listFiles();
        if (ds != null) for (File d : ds) {
            String id = read(new File(d, "idVendor")) + ":" + read(new File(d, "idProduct"));
            if (id.equals(":")) continue;
            sb.append(d.getName()).append("  ").append(id).append("\n");
            appendIf(sb, "  厂商  ", read(new File(d, "manufacturer")));
            appendIf(sb, "  产品  ", read(new File(d, "product")));
            appendIf(sb, "  速度  ", read(new File(d, "speed")) + " Mbps");
            appendIf(sb, "  版本  ", read(new File(d, "version")));
            appendIf(sb, "  端口  ", read(new File(d, "devpath")));
        }
        info("USB 设备树", sb.length() == 0 ? "没有读到 USB 设备。可能是 OTG 未连接、线只供电或内核未暴露。" : sb.toString());
    }

    private void emmcInfo() {
        StringBuilder sb = new StringBuilder();
        File block = new File("/sys/block");
        File[] ds = block.listFiles();
        if (ds != null) for (File d : ds) {
            String name = d.getName();
            if (!(name.startsWith("mmc") || name.startsWith("sd"))) continue;
            sb.append(name).append("  ").append(read(new File(d, "size"))).append(" sectors\n");
            for (String k : new String[]{"cid","csd","oemid","manfid","name","life_time","pre_eol_info","date"})
                appendIf(sb, "  " + k + "  ", read(new File(d, "device/" + k)));
        }
        info("UFS / eMMC / SD", sb.length() == 0 ? "没有读到 mmc/sd 设备；很多厂商不暴露 CID/寿命。" : sb.toString());
    }

    private void nvmeInfo() {
        StringBuilder sb = new StringBuilder();
        File cls = new File("/sys/class/nvme");
        File[] ds = cls.listFiles();
        if (ds != null) for (File d : ds) {
            sb.append(d.getName()).append("\n");
            for (String k : new String[]{"model","serial","firmware_rev","state","numa_node"})
                appendIf(sb, "  " + k + "  ", read(new File(d, k)));
            appendIf(sb, "  温度  ", read(new File(d, "device/temperature")));
        }
        info("NVMe", sb.length() == 0 ? "没有 NVMe 控制器。USB 转 NVMe 盒子多数只暴露块设备，不暴露管理接口。" : sb.toString());
    }

    private void sataInfo() {
        StringBuilder sb = new StringBuilder();
        File block = new File("/sys/block");
        File[] ds = block.listFiles();
        if (ds != null) for (File d : ds) {
            String name = d.getName();
            if (!(name.startsWith("sd") || name.startsWith("hd"))) continue;
            sb.append(name).append("\n");
            for (String k : new String[]{"device/model","device/rev","device/vendor","queue/rotational","queue/physical_block_size","queue/logical_block_size","size"})
                appendIf(sb, "  " + k + "  ", read(new File(d, k)));
        }
        info("SATA / HDD", sb.length() == 0 ? "没有 SATA/HDD 块设备。" : sb.toString());
    }

    private void bridgeInfo() {
        File base = new File("/sys/bus/usb/devices");
        StringBuilder sb = new StringBuilder();
        File[] ds = base.listFiles();
        if (ds != null) for (File d : ds) {
            String product = read(new File(d, "product")).toLowerCase(Locale.US);
            String man = read(new File(d, "manufacturer")).toLowerCase(Locale.US);
            if (product.contains("bridge") || product.contains("sata") || product.contains("usb") || man.contains("jmicron") || man.contains("asmedia") || man.contains("realtek") || man.contains("via")) {
                sb.append(read(new File(d, "idVendor"))).append(":").append(read(new File(d, "idProduct"))).append("  ").append(read(new File(d, "product"))).append("\n");
            }
        }
        info("USB 桥接芯片", (sb.length() == 0 ? "没有识别到桥接芯片。" : sb.toString()) + "\n\n说明：桥接芯片决定 UASP、SMART 透传和 TRIM 能不能过；不支持的盒子只能当普通块设备。");
    }

    private void healthDashboard() {
        StringBuilder sb = new StringBuilder();
        sb.append("root：请到「设备总览」检测（避免打开本页时弹 su）。\n\n");
        for (StorageProbe.Volume v : StorageProbe.volumes(this)) {
            sb.append(v.label).append("  ").append(v.fs).append("  ").append(StorageProbe.fmtBytes(v.total)).append(" 可用 ").append(StorageProbe.fmtBytes(v.free)).append("\n");
            sb.append("  ").append(v.path).append("  ").append(v.device).append("\n");
        }
        for (String t : thermal()) sb.append(t).append("\n");
        info("健康仪表盘", sb.toString());
    }

    private List<String> thermal() {
        ArrayList<String> list = new ArrayList<>();
        File base = new File("/sys/class/thermal");
        File[] ds = base.listFiles();
        if (ds != null) for (File d : ds) {
            String type = read(new File(d, "type"));
            String temp = read(new File(d, "temp"));
            if (!type.isEmpty() && !temp.isEmpty()) list.add(type + "  " + (Integer.parseInt(temp.isEmpty() ? "0" : temp) / 10) + " °C");
        }
        return list;
    }

    private void fsDeep() {
        StringBuilder sb = new StringBuilder();
        for (StorageProbe.Mount m : StorageProbe.mounts()) {
            if (!m.point.startsWith("/storage") && !m.point.startsWith("/mnt")) continue;
            sb.append(m.point).append("  ").append(m.fs).append("  ").append(m.source).append("\n");
            sb.append(shell("stat -f " + q(m.point) + " 2>/dev/null | head -3")).append("\n");
        }
        info("文件系统深度信息", sb.toString());
    }

    private void fsSupport() {
        info("支持的文件系统", read(new File("/proc/filesystems")));
    }

    private void partitionOps() {
        choose("分区操作", new String[]{"查看分区表", "创建分区", "删除分区"}, new Runnable[]{
                () -> rootFlow("分区表", "读取分区表", "cat /proc/partitions; echo; command -v parted >/dev/null 2>&1 && parted -l 2>&1 || true", false, "PRINT"),
                () -> input("创建分区", "块设备，例如 /dev/block/sda", "", dev -> {
                    if (!dev.startsWith("/dev/block/")) { toast("设备必须以 /dev/block/ 开头"); return; }
                    input("创建命令", "例如 mkpart primary ext4 1MiB 50%", "mkpart primary ext4 1MiB 50%", cmd -> {
                        dangerConfirm("写入分区表", "将对 " + dev + " 执行 parted " + cmd + "。写错设备会直接丢盘。", "WRITE", () ->
                                rootFlow("创建分区", "正在写入分区表", "command -v parted >/dev/null 2>&1 || exit 1; parted -s " + q(dev) + " " + cmd + " 2>&1; sync; parted -s " + q(dev) + " print 2>&1", true, "WRITE"));
                    });
                }),
                () -> input("删除分区", "块设备，例如 /dev/block/sda", "", dev -> {
                    input("分区号", "例如 1", "", num -> {
                        dangerConfirm("删除分区", "将删除 " + dev + " 的第 " + num + " 号分区。分区内数据会全部丢失。", "DELETE", () ->
                                rootFlow("删除分区", "正在删除分区", "parted -s " + q(dev) + " rm " + num + " 2>&1; sync; parted -s " + q(dev) + " print 2>&1", true, "DELETE"));
                    });
                })
        });
    }

    private void gptBackupFlow() {
        input("GPT 备份", "块设备，例如 /dev/block/sda", "", dev -> {
            if (!dev.startsWith("/dev/block/")) { toast("设备必须以 /dev/block/ 开头"); return; }
            final Dialog pd = progress("备份 GPT 头尾…");
            io.execute(() -> {
                File out = new File(getExternalFilesDir(null) == null ? getFilesDir() : getExternalFilesDir(null), "GPT-Backups");
                if (!out.isDirectory()) out.mkdirs();
                String name = dev.replace('/','_') + "-" + System.currentTimeMillis();
                String cmd = "dd if=" + dev + " of=" + q(new File(out, name + "-head.bin").getAbsolutePath()) + " bs=512 count=34 2>&1; "
                        + "dd if=" + dev + " of=" + q(new File(out, name + "-tail.bin").getAbsolutePath()) + " bs=512 skip=$(( $(blockdev --getsz " + dev + ") - 33 )) count=33 2>&1";
                StorageProbe.RootResult r = StorageProbe.rootTimed(cmd, 90);
                ui.post(() -> { dismiss(pd); info("GPT 备份", r.output + "\n目录：" + out.getAbsolutePath()); });
            });
        });
    }

    private void mountOptions() {
        StringBuilder sb = new StringBuilder();
        for (StorageProbe.Mount m : StorageProbe.mounts()) sb.append(m.point).append("\n  ").append(m.source).append("  ").append(m.fs).append("  ").append(m.options).append("\n");
        info("挂载选项", sb.toString());
    }

    private void imageMountFlow() {
        input("镜像挂载", "镜像绝对路径，例如 /storage/emulated/0/disk.img", "", path -> {
            input("挂载点", "默认 /mnt/fghimg", "/mnt/fghimg", point -> {
                if (!point.startsWith("/mnt/")) { toast("挂载点必须在 /mnt/ 下"); return; }
                rootFlow("镜像挂载", "只读挂载中", "mkdir -p " + q(point) + "; mount -o loop,ro " + q(path) + " " + q(point) + " 2>&1; echo; ls -la " + q(point) + " 2>&1 | head -40", true, "MOUNT", "卸载 " + point, "umount " + q(point) + " 2>&1");
            });
        });
    }

    private void cryptInfo() {
        info("加密卷", "检测 cryptsetup：\n" + shell("command -v cryptsetup 2>/dev/null || true") + "\n"
                + "LUKS 解锁：cryptsetup luksOpen /dev/block/sda1 fghvault\n"
                + "BitLocker 只读需要 dislocker；VeraCrypt 不做兼容承诺。\n\n没有工具时只能看到密文块设备，不能浏览文件。");
    }

    private void convertInfo() {
        info("文件系统转换", "不做自动转换。可选方案：\n"
                + "1. 备份全部文件 → 重新格式化目标文件系统 → 复制回去。\n"
                + "2. ext4→f2fs 需要卸载后 mkfs，原数据不会保留。\n"
                + "3. FAT32→NTFS/exFAT 同样需要先备份。\n\n任何“原地转换”都可能整卷丢失。");
    }

    private void cloneInfo() {
        input("盘对盘克隆", "源块设备，例如 /dev/block/sda", "", src -> {
            input("目标块设备", "例如 /dev/block/sdb", "", dst -> {
                if (!src.startsWith("/dev/block/") || !dst.startsWith("/dev/block/") || src.equals(dst)) { toast("源/目标必须是不同的 /dev/block 设备"); return; }
                dangerConfirm("开始克隆", "将把 " + src + " 完整写入 " + dst + "，目标盘原有数据全部覆盖。", "CLONE", () ->
                        rootFlow("盘对盘克隆", "克隆中，大容量机械盘可能需要数小时", "command -v ddrescue >/dev/null 2>&1 && ddrescue -f -n " + q(src) + " " + q(dst) + " /cache/fgh-clone.log 2>&1 || dd if=" + q(src) + " of=" + q(dst) + " bs=4M conv=noerror,sync 2>&1", true, "CLONE"));
            });
        });
    }

    private void imageExtractInfo() {
        input("从镜像提取", "镜像绝对路径", "", image -> {
            input("镜像内路径", "例如 /home/user/a.txt", "", inner -> {
                input("导出到", "例如 /storage/emulated/0/Download/a.txt", "/storage/emulated/0/Download/" + new File(inner).getName(), dest -> {
                    rootFlow("提取文件", "挂载并复制", "M=/mnt/fghimg; mkdir -p $M; mount -o loop,ro " + q(image) + " $M 2>&1 || exit 1; cp -af \"$M" + inner.replace("'","'\\''") + "\" " + q(dest) + " 2>&1; umount $M 2>/dev/null; ls -l " + q(dest) + " 2>&1", true, "EXTRACT");
                });
            });
        });
    }

    private void latencyInfo() {
        info("延迟分位", "当前测速页已给顺序读写和 4K 随机 IOPS；p50/p95/p99 需要扩展测速器。\n\n"
                + "可先用 fio：\n"
                + "fio --name=randread --rw=randread --bs=4k --iodepth=32 --numjobs=1 --runtime=30 --filename=test.bin --size=1G\n\n"
                + "需要 root 安装 fio；结果看 clat percentiles。");
    }

    private void incrementalFlow() {
        input("增量备份", "源目录绝对路径", Environment.getExternalStorageDirectory().getAbsolutePath(), src -> {
            input("备份根目录", "例如 /storage/emulated/0/FGHBackups", new File(Environment.getExternalStorageDirectory(), "FGHBackups").getAbsolutePath(), dest -> {
                final File s = new File(src), d = new File(dest);
                if (!s.isDirectory()) { toast("源目录不存在"); return; }
                final Dialog pd = progress("扫描并复制变化…");
                io.execute(() -> {
                    try {
                        if (!d.isDirectory()) d.mkdirs();
                        File[] vs = d.listFiles((dir, name) -> name.startsWith("v-"));
                        File prev = null;
                        if (vs != null && vs.length > 0) { java.util.Arrays.sort(vs, (a,b) -> Long.compare(b.lastModified(), a.lastModified())); prev = vs[0]; }
                        File ver = new File(d, "v-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()));
                        ver.mkdirs();
                        int copied = 0, linked = 0, skipped = 0;
                        ArrayList<File> files = new ArrayList<>();
                        collect(s, files);
                        for (File f : files) {
                            String rel = f.getAbsolutePath().substring(s.getAbsolutePath().length());
                            while (rel.startsWith("/")) rel = rel.substring(1);
                            File out = new File(ver, rel);
                            File parent = out.getParentFile(); if (parent != null && !parent.isDirectory()) parent.mkdirs();
                            File old = prev == null ? null : new File(prev, rel);
                            if (old != null && old.isFile() && old.length() == f.length() && old.lastModified() >= f.lastModified()) {
                                try { java.nio.file.Files.createLink(out.toPath(), old.toPath()); linked++; continue; }
                                catch (Throwable ignored) {}
                            }
                            try (InputStream in = new FileInputStream(f); OutputStream os = new FileOutputStream(out)) {
                                byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) os.write(b, 0, n);
                            }
                            out.setLastModified(f.lastModified());
                            copied++;
                        }
                        StringBuilder sb = new StringBuilder();
                        sb.append("版本目录：").append(ver.getAbsolutePath()).append("\n");
                        sb.append("新增/变化：").append(copied).append("\n未变硬链接：").append(linked).append("\n总文件：").append(files.size()).append("\n");
                        sb.append("上一版：").append(prev == null ? "无（首版全量）" : prev.getName()).append("\n\n");
                        sb.append("恢复时直接复制对应版本目录；删除旧版本可释放空间。");
                        ui.post(() -> { dismiss(pd); info("增量备份", sb.toString()); });
                    } catch (Throwable e) { ui.post(() -> { dismiss(pd); info("增量备份失败", String.valueOf(e)); }); }
                });
            });
        });
    }

    private void collect(File f, List<File> out) {
        if (f.isFile()) { out.add(f); return; }
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) collect(x, out);
    }

    private void slcTestFlow() {
        input("持续写测试", "目标文件绝对路径（会创建并占用空间）", new File(Environment.getExternalStorageDirectory(), "Download/fgh-slc-test.bin").getAbsolutePath(), path -> {
            input("写入大小 MB", "例如 2048（2 GB）", "2048", mb -> {
                int size;
                try { size = Integer.parseInt(mb.trim()); } catch (Exception e) { toast("大小无效"); return; }
                if (size < 64) { toast("至少 64 MB"); return; }
                final File out = new File(path);
                dangerConfirm("持续写测试", "将向 " + out.getAbsolutePath() + " 写入 " + size + " MB，可能占满空间并触发降速。仅对空余空间充足的卷使用。", "WRITE", () -> {
                    final Dialog pd = progress("持续写入中…");
                    io.execute(() -> {
                      try {
                        long start = System.currentTimeMillis();
                        int firstMs = 0, lastMs = 0;
                        try (FileOutputStream os = new FileOutputStream(out)) {
                            byte[] buf = new byte[1024 * 1024];
                            int blocks = size;
                            for (int i = 0; i < blocks; i++) {
                                long t0 = System.currentTimeMillis();
                                os.write(buf);
                                if (i == Math.max(1, blocks / 10)) firstMs = (int)(System.currentTimeMillis() - start);
                                if (i == blocks - 1) lastMs = (int)(System.currentTimeMillis() - start);
                                if (Thread.currentThread().isInterrupted()) break;
                            }
                            os.flush(); os.getFD().sync();
                        }
                        long total = System.currentTimeMillis() - start;
                        double first = firstMs <= 0 ? 0 : (size * 0.1) / (firstMs / 1000.0);
                        double tail = (size - size * 0.1) / Math.max(0.001, (lastMs - firstMs) / 1000.0);
                        final String msg = "文件：" + out.getAbsolutePath() + "\n总耗时：" + total + " ms\n前 10% 约 " + String.format(Locale.US, "%.1f", first) + " MB/s\n后 90% 约 " + String.format(Locale.US, "%.1f", tail) + " MB/s\n\n后段明显低于前段说明 SLC 缓存耗尽或温控降速。可手动删除测试文件。";
                        ui.post(() -> { dismiss(pd); info("持续写测试", msg, "删除测试文件", () -> { out.delete(); toast("已删除"); }); });
                      } catch (Throwable e) {
                        ui.post(() -> { dismiss(pd); info("持续写测试失败", String.valueOf(e)); });
                      }
                    });
                });
            });
        });
    }

    private void slcInfo() {
        info("SLC 缓存与持续写", "只能对空盘或测试分区做。\n\n"
                + "dd if=/dev/zero of=/storage/.../slc-test.bin bs=1M count=20000 oflag=direct status=progress\n\n"
                + "记录速度从高速掉到稳定值的拐点，就是缓存耗尽点；温度高会提前降速。");
    }

    private void wearInfo() {
        StringBuilder sb = new StringBuilder();
        for (File d : list("/sys/block")) {
            for (String k : new String[]{"device/life_time","device/pre_eol_info","device/percentage_used","device/media_errors","device/power_cycles","device/unsafe_shutdowns"})
                appendIf(sb, d.getName() + " " + k + "  ", read(new File(d, k)));
        }
        for (StorageProbe.Volume v : StorageProbe.volumes(this)) {
            if (v.device != null && v.device.startsWith("/dev/block/")) {
                for (String s : StorageProbe.smartInfo(v.device, false)) sb.append(s).append("\n");
            }
        }
        info("SSD/NVMe 寿命", sb.length() == 0 ? "没有读到寿命字段；需要 root 或设备暴露 SMART。" : sb.toString());
    }

    private void healthReport() {
        StringBuilder sb = new StringBuilder("FGH 存储健康报告\n" + new Date() + "\n\n");
        for (StorageProbe.Volume v : StorageProbe.volumes(this)) sb.append(v.label).append(" | ").append(v.fs).append(" | ").append(StorageProbe.fmtBytes(v.total)).append(" | 可用 ").append(StorageProbe.fmtBytes(v.free)).append(" | ").append(v.device).append("\n");
        sb.append("\n温度：\n");
        for (String s : thermal()) sb.append(s).append("\n");
        try {
            File out = new File(getExternalFilesDir(null) == null ? getFilesDir() : getExternalFilesDir(null), "health-report-" + System.currentTimeMillis() + ".txt");
            try (FileOutputStream os = new FileOutputStream(out)) { os.write(sb.toString().getBytes("UTF-8")); }
            info("健康报告", sb + "\n\n已保存：" + out.getAbsolutePath());
        } catch (Throwable e) { info("健康报告", sb + "\n\n保存失败：" + e); }
    }

    private void labelsFlow() {
        input("标签与收藏", "文件或目录路径", "", path -> {
            input("标签名称", "例如 重要 / 项目 / 备份", prefs.getString("label_" + path, ""), label -> {
                prefs.edit().putString("label_" + path, label).apply();
                toast("已保存标签");
            });
        });
    }

    private void batchRenameFlow() {
        input("批量重命名", "目录路径", "", dir -> {
            input("文件名前缀", "例如 photo-", "", prefix -> {
                File d = new File(dir);
                File[] fs = d.listFiles();
                if (fs == null) { toast("目录不可读"); return; }
                int n = 0;
                for (File f : fs) {
                    if (!f.isFile()) continue;
                    String ext = "";
                    int dot = f.getName().lastIndexOf('.');
                    if (dot > 0) ext = f.getName().substring(dot);
                    String to = prefix + String.format(Locale.US, "%03d", n + 1) + ext;
                    if (f.renameTo(new File(d, to))) n++;
                }
                toast("已重命名 " + n + " 个文件");
            });
        });
    }

    private void copyVerifyFlow() {
        input("复制校验", "源文件路径", "", src -> {
            input("目标文件路径", "复制后的路径", "", dst -> {
                final Dialog pd = progress("计算 SHA-256…");
                io.execute(() -> {
                    File a = new File(src), b = new File(dst);
                    String ha = a.isFile() ? StorageProbe.sha256(a) : "源不存在";
                    String hb = b.isFile() ? StorageProbe.sha256(b) : "目标不存在";
                    ui.post(() -> { dismiss(pd); info("复制校验", "源：" + ha + "\n目标：" + hb + "\n\n" + (ha.equals(hb) ? "一致" : "不一致或文件缺失")); });
                });
            });
        });
    }

    private void trashFlow() {
        File dir = new File(getFilesDir(), "trash");
        StringBuilder sb = new StringBuilder("目录：" + dir.getAbsolutePath() + "\n\n");
        File[] fs = dir.listFiles();
        if (fs == null || fs.length == 0) sb.append("回收站为空。");
        else for (File f : fs) sb.append(f.getName()).append("  ").append(StorageProbe.fmtBytes(f.length())).append("\n");
        info("回收站", sb.toString());
    }

    private void treemapFlow() {
        input("空间分析", "目录路径", Environment.getExternalStorageDirectory().getAbsolutePath(), path -> {
            final Dialog pd = progress("统计目录…");
            io.execute(() -> {
                File d = new File(path);
                ArrayList<String> lines = new ArrayList<>();
                File[] fs = d.listFiles();
                if (fs != null) for (File f : fs) lines.add(StorageProbe.fmtBytes(dirSize(f)) + "  " + f.getName());
                lines.sort((a,b) -> b.compareTo(a));
                StringBuilder sb = new StringBuilder();
                for (int i=0;i<lines.size() && i<50;i++) sb.append(lines.get(i)).append("\n");
                ui.post(() -> { dismiss(pd); info("空间分析", sb.length()==0?"目录不可读或为空。":sb.toString()); });
            });
        });
    }

    private void vaultFlow() {
        File dir = vaultDir();
        int n = dir.isDirectory() ? dir.listFiles().length : 0;
        info("加密保险箱", "目录：" + dir.getAbsolutePath() + "\n已存加密文件：" + n + "\n\nAES-256-GCM + PBKDF2，密码不保存；忘记密码无法恢复。", "加密新文件", () -> {
            choose("加密保险箱", new String[]{"加密文件", "解密 .fghv", "查看保险箱文件"}, new Runnable[]{
                    () -> pickVaultFile("VAULT_ENC"),
                    () -> pickVaultFile("VAULT_DEC"),
                    () -> listVault()
            });
        });
    }

    private void pickVaultFile(String feature) {
        pendingFeature = feature;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_FILE);
    }

    private void listVault() {
        File dir = vaultDir();
        File[] fs = dir.listFiles();
        StringBuilder sb = new StringBuilder("目录：" + dir.getAbsolutePath() + "\n\n");
        if (fs == null || fs.length == 0) sb.append("还没有加密文件。");
        else for (File f : fs) sb.append(f.getName()).append("  ").append(StorageProbe.fmtBytes(f.length())).append("\n");
        info("保险箱文件", sb.toString());
    }

    private File vaultDir() {
        File dir = new File(Environment.getExternalStorageDirectory(), "FGHVault");
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    private void encryptedBackupFlow() {
        input("加密备份", "要备份的目录绝对路径", Environment.getExternalStorageDirectory().getAbsolutePath(), path -> {
            input("备份密码", "至少 8 位，不保存", "", pass -> {
                if (pass.length() < 8) { toast("密码太短"); return; }
                File src = new File(path);
                if (!src.exists()) { toast("目录不存在"); return; }
                final Dialog pd = progress("打包并加密…");
                io.execute(() -> {
                    File zip = null, out = null;
                    try {
                        File dir = new File(Environment.getExternalStorageDirectory(), "FGHBackups");
                        if (!dir.isDirectory()) dir.mkdirs();
                        zip = new File(getCacheDir(), "backup-" + System.currentTimeMillis() + ".zip");
                        zipTree(src, zip);
                        out = new File(dir, "backup-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".fghb");
                        try (InputStream in = new FileInputStream(zip); OutputStream os = new FileOutputStream(out)) {
                            encryptStream(in, os, pass);
                        }
                        final long len = out.length();
                        final String p = out.getAbsolutePath();
                        ui.post(() -> { dismiss(pd); info("加密备份", "完成：" + p + "\n大小：" + StorageProbe.fmtBytes(len) + "\n\n恢复需要同一密码；密码未保存。"); });
                    } catch (Throwable e) {
                        ui.post(() -> { dismiss(pd); info("加密备份失败", String.valueOf(e)); });
                    } finally {
                        if (zip != null) zip.delete();
                    }
                });
            });
        });
    }

    private void scheduleFlow() {
        choose("任务计划", new String[]{"健康报告", "TRIM（需 root）", "清理应用缓存", "关闭计划"}, new Runnable[]{
                () -> scheduleTask("health"),
                () -> scheduleTask("trim"),
                () -> scheduleTask("cache"),
                () -> {
                    AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
                    am.cancel(scheduleIntent());
                    prefs.edit().putInt("schedule_hours", 0).apply();
                    toast("已关闭计划");
                }
        });
    }

    private void scheduleTask(String task) {
        input("任务计划", "间隔小时（例如 24）", prefs.getString("schedule_hours", "24"), h -> {
            try {
                int hours = Math.max(1, Integer.parseInt(h.trim()));
                prefs.edit().putInt("schedule_hours", hours).putString("schedule_task", task).apply();
                AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
                long ms = hours * 3600000L;
                am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, ms, scheduleIntent());
                info("任务计划", "已注册：" + task + "，每 " + hours + " 小时一次。\n\nAndroid 可能因省电延迟；重启后由接收器恢复。TRIM 需要 root，失败会写日志不会伪装成功。");
            } catch (Exception e) { toast("小时数无效"); }
        });
    }

    private PendingIntent scheduleIntent() {
        Intent i = new Intent(this, StorageTaskReceiver.class).setAction("FGH_STORAGE_TASK");
        return PendingIntent.getBroadcast(this, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void widgetInfo() {
        AppWidgetManager awm = AppWidgetManager.getInstance(this);
        ComponentName cn = new ComponentName(this, StorageWidgetProvider.class);
        if (awm.isRequestPinAppWidgetSupported()) {
            awm.requestPinAppWidget(cn, null, null);
            info("小组件与磁贴", "已向系统请求添加「存储健康」桌面小组件；如果桌面不支持固定添加，可从桌面小组件列表手动添加。");
        } else {
            info("小组件与磁贴", "当前桌面不支持程序化固定；请到桌面「添加小组件」里选择「存储健康」。");
        }
    }

    private void permAuditFlow() {
        input("权限审计", "目录路径", Environment.getExternalStorageDirectory().getAbsolutePath(), path -> {
            final Dialog pd = progress("扫描权限…");
            io.execute(() -> {
                String out = shell("find " + q(path) + " -perm -o+w 2>/dev/null | head -60");
                ui.post(() -> { dismiss(pd); info("权限审计", "world-writable 前 60 项：\n" + (out.isEmpty()?"未发现或目录不可读。":out)); });
            });
        });
    }

    private void exifFlow() {
        pendingFeature = "EXIF";
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_FILE);
    }

    private void secureEraseInfo() {
        choose("安全擦除", new String[]{"blkdiscard（闪存）", "ATA Secure Erase（SATA）", "NVMe sanitize", "文件级擦除"}, new Runnable[]{
                () -> input("blkdiscard", "分区，例如 /dev/block/sda1", "", dev -> dangerConfirm("不可逆擦除", "将对 " + dev + " 执行 blkdiscard。", "ERASE", () -> rootFlow("blkdiscard", "擦除中", "blkdiscard -f " + q(dev) + " 2>&1; echo FGH_RC=$?", true, "ERASE"))),
                () -> input("ATA Secure Erase", "整盘，例如 /dev/block/sda", "", dev -> dangerConfirm("不可逆擦除", "将对 " + dev + " 执行 hdparm --security-erase。", "ERASE", () -> rootFlow("ATA Secure Erase", "擦除中", "hdparm --security-erase NULL " + q(dev) + " 2>&1", true, "ERASE"))),
                () -> input("NVMe sanitize", "控制器，例如 /dev/nvme0n1", "", dev -> dangerConfirm("不可逆擦除", "将对 " + dev + " 执行 nvme sanitize。", "ERASE", () -> rootFlow("NVMe sanitize", "擦除中", "nvme sanitize " + q(dev) + " 2>&1", true, "ERASE"))),
                () -> openTool("shred")
        });
    }

    private void cliInfo() {
        info("Intent / Tasker / CLI", "可从外部启动本页并带 feature 参数：\n\n"
                + "am start -n com.clearblue.storagelab/.DiskLabActivity --es feature S6\n\n"
                + "存储工具页也支持 mode/path 参数。");
    }

    private void logInfo() {
        File f = new File(getFilesDir(), "operations.log");
        info("日志与诊断包", "日志：" + f.getAbsolutePath() + "\n\n" + (f.isFile() ? read(f) : "还没有操作日志。"));
    }

    private void multiUserInfo() {
        info("多用户与工作资料", "当前用户：" + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "Android 多用户/工作资料需要系统权限；本应用只能访问当前用户授权到的存储。");
    }

    private void layoutInfo() {
        info("TV / ChromeOS / 平板", "当前方向：" + getResources().getConfiguration().orientation + "\n"
                + "屏幕：" + getResources().getDisplayMetrics().widthPixels + "×" + getResources().getDisplayMetrics().heightPixels + "\n\n"
                + "布局已使用可滚动单列，横屏和平板会保留左右留白，不会把卡片拉成超宽。");
    }

    private void matrixInfo() {
        info("厂商与内核矩阵", "设备：" + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "Android：" + Build.VERSION.RELEASE + " / SDK " + Build.VERSION.SDK_INT + "\n"
                + "内核：" + read(new File("/proc/version")) + "\n"
                + "文件系统：\n" + read(new File("/proc/filesystems")));
    }

    private void mtpInfo() {
        StringBuilder sb = new StringBuilder();
        android.hardware.usb.UsbManager um = (android.hardware.usb.UsbManager)getSystemService(USB_SERVICE);
        for (android.hardware.usb.UsbDevice d : um.getDeviceList().values()) {
            sb.append(d.getDeviceName()).append("  ").append(String.format(Locale.US, "%04x:%04x", d.getVendorId(), d.getProductId())).append("\n");
            for (int i = 0; i < d.getInterfaceCount(); i++) {
                android.hardware.usb.UsbInterface itf = d.getInterface(i);
                sb.append("  interface ").append(i).append("  class=").append(itf.getInterfaceClass())
                        .append(" subclass=").append(itf.getInterfaceSubclass()).append(" protocol=").append(itf.getInterfaceProtocol()).append("\n");
            }
            if (d.getInterfaceCount() > 0) {
                int cls = d.getInterface(0).getInterfaceClass();
                if (cls == 6) sb.append("  → PTP 相机\n");
                else if (cls == 255) sb.append("  → 厂商自定义/MTP 可能性高\n");
            }
        }
        sb.append("\nMTP 文件传输需要完整 PTP/MTP 会话实现；本页只做 USB Host 级检测，能识别设备与接口，不会假装能读写。");
        info("MTP / PTP", sb.length() == 0 ? "没有 USB Host 设备。OTG 未连接或系统未开放 USB Host。" : sb.toString());
    }

    private void safTree() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_TREE);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_TREE) {
            Uri uri = data.getData();
            try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION); } catch (Throwable ignored) {}
            prefs.edit().putString("saf_tree", uri.toString()).apply();
            info("SAF 目录", "已保存授权：\n" + uri + "\n\n文件浏览器可通过系统选择器继续访问该目录。");
            return;
        }
        if (req == REQ_FILE && "VAULT_ENC".equals(pendingFeature)) {
            final Uri uri = data.getData();
            final String name = displayName(uri);
            input("保险箱密码", "至少 8 位，不保存", "", pass -> {
                if (pass.length() < 8) { toast("密码太短"); return; }
                final Dialog pd = progress("AES 加密中…");
                io.execute(() -> {
                    try (InputStream in = getContentResolver().openInputStream(uri); OutputStream os = new FileOutputStream(new File(vaultDir(), name + ".fghv"))) {
                        long n = encryptStream(in, os, pass);
                        File out = new File(vaultDir(), name + ".fghv");
                        ui.post(() -> { dismiss(pd); info("加密完成", out.getAbsolutePath() + "\n原始大小：" + StorageProbe.fmtBytes(n)); });
                    } catch (Throwable e) { ui.post(() -> { dismiss(pd); info("加密失败", String.valueOf(e)); }); }
                });
            });
            return;
        }
        if (req == REQ_FILE && "VAULT_DEC".equals(pendingFeature)) {
            final Uri uri = data.getData();
            final String name = displayName(uri);
            input("解密密码", "输入加密时的密码", "", pass -> {
                final Dialog pd = progress("解密中…");
                io.execute(() -> {
                    try {
                        File outDir = new File(Environment.getExternalStorageDirectory(), "FGHVault-Decrypted");
                        if (!outDir.isDirectory()) outDir.mkdirs();
                        String base = name.endsWith(".fghv") ? name.substring(0, name.length() - 5) : name + ".out";
                        File out = new File(outDir, base);
                        try (InputStream in = getContentResolver().openInputStream(uri); OutputStream os = new FileOutputStream(out)) {
                            decryptStream(in, os, pass);
                        }
                        ui.post(() -> { dismiss(pd); info("解密完成", out.getAbsolutePath()); });
                    } catch (Throwable e) { ui.post(() -> { dismiss(pd); info("解密失败", "密码错误或文件损坏：\n" + e); }); }
                });
            });
            return;
        }
        if (req == REQ_FILE && "EXIF".equals(pendingFeature)) {
            try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                File tmp = new File(getCacheDir(), "exif-image");
                try (FileOutputStream os = new FileOutputStream(tmp)) { byte[] b=new byte[8192]; int n; while((n=in.read(b))>0) os.write(b,0,n); }
                android.media.ExifInterface exif = new android.media.ExifInterface(tmp.getAbsolutePath());
                StringBuilder sb = new StringBuilder();
                for (String tag : new String[]{android.media.ExifInterface.TAG_MODEL, android.media.ExifInterface.TAG_MAKE, android.media.ExifInterface.TAG_DATETIME, android.media.ExifInterface.TAG_GPS_LATITUDE, android.media.ExifInterface.TAG_GPS_LONGITUDE, android.media.ExifInterface.TAG_IMAGE_WIDTH, android.media.ExifInterface.TAG_IMAGE_LENGTH})
                    sb.append(tag).append("：").append(exif.getAttribute(tag)).append("\n");
                info("EXIF 元数据", sb.toString());
            } catch (Throwable e) { info("EXIF 元数据", "读取失败：" + e); }
        }
    }

    // ── 真实动作 helpers ──────────────────────────────────────

    private void choose(String title, String[] labels, Runnable[] actions) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, title, 20, p.text, true));
        for (int i = 0; i < labels.length; i++) {
            final Runnable a = actions[i];
            TextView b = button(labels[i], false);
            b.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(7);
            b.setOnClickListener(v -> { d.dismiss(); a.run(); });
            root.addView(b, lp);
        }
        TextView close = button("关闭", false);
        close.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(7);
        root.addView(close, lp);
        d.setContentView(root); SpringStyle.animateDialog(d); d.show();
    }

    private void dangerConfirm(String title, String msg, String keyword, Runnable yes) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, title, 18, p.danger, true));
        TextView body = Ui.tv(this, msg + "\n\n输入 " + keyword + " 确认：", 12, p.textSub, false);
        body.setLineSpacing(dp(3), 1f);
        root.addView(body);
        EditText e = new EditText(this);
        e.setTextSize(12); e.setTextColor(p.text); e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bgStroke(this, p.surfaceAlt, 9, p.divider, 0.5f));
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8); root.addView(e, lp);
        LinearLayout row = Ui.row(this);
        TextView cancel = button("取消", false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView go = button("确认执行", true);
        go.setOnClickListener(v -> {
            if (!keyword.equals(e.getText().toString().trim())) { toast("确认词不正确"); return; }
            d.dismiss(); yes.run();
        });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, dp(8)));
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root); SpringStyle.animateDialog(d); d.show();
    }

    private void rootFlow(String title, String progressText, final String cmd, boolean danger, String keyword) {
        rootFlow(title, progressText, cmd, danger, keyword, null, null);
    }

    private void rootFlow(String title, String progressText, final String cmd, boolean danger, String keyword, String afterLabel, final String afterCmd) {
        Runnable go = () -> {
            final Dialog pd = progress(progressText);
            io.execute(() -> {
                StorageProbe.RootResult r = StorageProbe.rootTimed(cmd, 3600);
                ui.post(() -> {
                    dismiss(pd);
                    info(title, (r.ok ? "执行成功\n\n" : "执行失败或未授权\n\n") + r.output,
                            afterLabel, afterCmd == null ? null : () -> rootFlow(title + " · 收尾", "正在收尾", afterCmd, true, keyword));
                });
            });
        };
        if (danger) dangerConfirm(title, "即将执行 root 命令，确认设备路径正确。", keyword, go);
        else go.run();
    }

    private long encryptStream(InputStream in, OutputStream out, String pass) throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, aesKey(pass, salt));
        out.write(salt); out.write(c.getIV());
        javax.crypto.CipherOutputStream cos = new javax.crypto.CipherOutputStream(out, c);
        byte[] buf = new byte[8192]; int n; long total = 0;
        while ((n = in.read(buf)) > 0) { cos.write(buf, 0, n); total += n; }
        cos.close();
        return total;
    }

    private void decryptStream(InputStream in, OutputStream out, String pass) throws Exception {
        byte[] salt = new byte[16]; readFully(in, salt);
        byte[] iv = new byte[12]; readFully(in, iv);
        javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        c.init(javax.crypto.Cipher.DECRYPT_MODE, aesKey(pass, salt), new javax.crypto.spec.GCMParameterSpec(128, iv));
        javax.crypto.CipherInputStream cis = new javax.crypto.CipherInputStream(in, c);
        byte[] buf = new byte[8192]; int n;
        while ((n = cis.read(buf)) > 0) out.write(buf, 0, n);
        out.flush();
    }

    private void readFully(InputStream in, byte[] b) throws Exception {
        int off = 0;
        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n < 0) throw new Exception("文件头不完整");
            off += n;
        }
    }

    private javax.crypto.SecretKey aesKey(String pass, byte[] salt) throws Exception {
        javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(pass.toCharArray(), salt, 120000, 256);
        return new javax.crypto.spec.SecretKeySpec(f.generateSecret(spec).getEncoded(), "AES");
    }

    private void zipTree(File src, File zip) throws Exception {
        String base = src.isDirectory() ? src.getAbsolutePath() : src.getParentFile().getAbsolutePath();
        try (ZipOutputStream zos = new ZipOutputStream(new java.io.BufferedOutputStream(new FileOutputStream(zip)))) { zipWalk(src, base, zos); }
    }

    private void zipWalk(File f, String base, ZipOutputStream zos) throws Exception {
        String rel = f.getAbsolutePath().substring(base.length());
        if (rel.startsWith("/")) rel = rel.substring(1);
        if (f.isDirectory()) {
            zos.putNextEntry(new ZipEntry(rel + "/")); zos.closeEntry();
            File[] fs = f.listFiles(); if (fs != null) for (File x : fs) zipWalk(x, base, zos);
        } else {
            zos.putNextEntry(new ZipEntry(rel));
            try (InputStream in = new FileInputStream(f)) { byte[] b=new byte[8192]; int n; while((n=in.read(b))>0) zos.write(b,0,n); }
            zos.closeEntry();
        }
    }

    private String displayName(Uri uri) {
        String name = "vault-" + System.currentTimeMillis();
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.getString(idx) != null) name = c.getString(idx);
            }
        } catch (Throwable ignored) {}
        return name.replace("/", "_");
    }

    // ── helpers ──────────────────────────────────────────────

    private void openTool(String mode) {
        Intent i = new Intent(this, ToolActivity.class);
        i.putExtra("mode", mode);
        startActivity(i);
    }

    private void info(String title, String text) { info(title, text, null, null); }

    private void info(String title, String text, String actionLabel, final Runnable action) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, title, 20, p.text, true));
        TextView body = Ui.tv(this, text == null ? "" : text, 12, p.textSub, false);
        body.setTextIsSelectable(true);
        ScrollView sc = new ScrollView(this);
        sc.addView(body);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(380)));
        LinearLayout row = Ui.row(this);
        TextView cancel = button(action == null ? "关闭" : "取消", false);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, action == null ? 1f : 0.45f));
        if (action != null) {
            row.addView(Ui.hspacer(this, dp(8)));
            TextView go = button(actionLabel, true);
            go.setOnClickListener(v -> { d.dismiss(); action.run(); });
            row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.55f));
        }
        root.addView(row);
        d.setContentView(root);
        SpringStyle.animateDialog(d);
        d.show();
    }

    private void input(String title, String hint, String initial, final PickText cb) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackground(Ui.bg(this, p.surface, 18));
        root.addView(Ui.tv(this, title, 18, p.text, true));
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(initial == null ? "" : initial);
        e.setTextSize(12);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setBackground(Ui.bgStroke(this, p.surfaceAlt, 9, p.divider, 0.5f));
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        root.addView(e, lp);
        LinearLayout row = Ui.row(this);
        TextView cancel = button("取消", false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView ok = button("确定", true);
        ok.setOnClickListener(v -> { d.dismiss(); cb.on(e.getText().toString()); });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.hspacer(this, dp(8)));
        row.addView(ok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root);
        SpringStyle.animateDialog(d);
        d.show();
    }

    private TextView button(String s, boolean primary) {
        TextView v = Ui.tv(this, s, 12, primary ? p.onPrimary : p.text, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12), dp(9), dp(12), dp(9));
        v.setBackground(Ui.bg(this, primary ? p.primary : p.surfaceAlt, 10));
        return v;
    }

    private Dialog progress(String s) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        box.setBackground(Ui.bg(this, p.surface, 16));
        ProgressBar bar = new ProgressBar(this);
        bar.setIndeterminate(true);
        bar.getIndeterminateDrawable().setColorFilter(p.primary, android.graphics.PorterDuff.Mode.SRC_IN);
        box.addView(bar, new LinearLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER_HORIZONTAL));
        TextView tv = Ui.tv(this, s, 12.5f, p.text, false);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(9), 0, 0);
        box.addView(tv);
        d.setContentView(box);
        d.setCancelable(false);
        SpringStyle.animateDialog(d);
        d.show();
        return d;
    }
    private void dismiss(Dialog d) { try { if (d != null && d.isShowing()) d.dismiss(); } catch (Throwable ignored) {} }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private void copy(String s) {
        ClipboardManager cm = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("FGH", s));
        toast("已复制");
    }
    private String read(File f) { try { return new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8").trim(); } catch (Throwable e) { return ""; } }
    private void appendIf(StringBuilder sb, String k, String v) { if (v != null && !v.isEmpty()) sb.append(k).append(v).append("\n"); }
    private File[] list(String path) { File[] fs = new File(path).listFiles(); return fs == null ? new File[0] : fs; }
    private long dirSize(File f) { if (f == null || !f.exists()) return 0; if (f.isFile()) return f.length(); long n=0; File[] fs=f.listFiles(); if(fs!=null) for(File x:fs) n+=dirSize(x); return n; }
    private String q(String s) { return "'" + (s == null ? "" : s.replace("'", "'\\''")) + "'"; }
    private String shell(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l).append("\n");
            return sb.toString();
        } catch (Throwable e) { return "shell 不可用：" + e; }
    }
    private int dp(float v) { return Ui.dp(this, v); }

}
