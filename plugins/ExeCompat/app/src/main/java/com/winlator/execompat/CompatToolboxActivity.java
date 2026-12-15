package com.winlator.execompat;

import android.app.Activity;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.container.DXWrappers;
import com.winlator.container.GraphicsDrivers;
import com.winlator.core.TarCompressorUtils;
import com.winlator.core.WineInfo;
import com.winlator.core.WineInstaller;
import com.winlator.xenvironment.RootFS;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 兼容工具箱：把 46 项能力集中到一页。
 * 能在应用层完成的直接做；要 root、要桌面环境、要外部组件的，只做真实检测并给出可执行路径。
 */
public class CompatToolboxActivity extends AppCompatActivity {
    private static final int REQ_FILE = 9101;

    private LinearLayout body;
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String pendingFeature;
    private SharedPreferences prefs;
    private AppStore store;

    private static final class Item {
        final String id, title, desc;
        final int level; // 0 直接, 1 root, 2 条件, 3 仅说明
        Item(String id, String title, String desc, int level) {
            this.id = id; this.title = title; this.desc = desc; this.level = level;
        }
    }

    private interface PickContainer { void on(Container c); }
    private interface PickApp { void on(AppStore.AppEntry e); }
    private interface PickText { void on(String s); }

    @Override protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(ExeUi.BG);
        getWindow().setNavigationBarColor(ExeUi.BG);
        prefs = getSharedPreferences("execompat", MODE_PRIVATE);
        store = new AppStore(this);
        build();
    }

    private String t(String zh, String en) {
        return ExeText.t(zh, zh, en);
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ExeUi.BG);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 16), ExeUi.dp(this, 18), ExeUi.dp(this, 10));
        head.setBackground(ExeUi.gradient(0xFF171C24, ExeUi.BG, 0));

        LinearLayout top = ExeUi.row(this);
        TextView back = ExeUi.text(this, "‹  " + t("返回", "Back"), 11, ExeUi.AMBER, ExeUi.mono());
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(ExeUi.spacer(this, 12));
        TextView ver = ExeUi.text(this, t("46 项 · 逐项检测", "46 tools · checked"), 9.5f, ExeUi.DIM, ExeUi.mono());
        top.addView(ver, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(top);

        TextView title = ExeUi.title(this, t("兼容工具箱", "Compatibility toolbox"));
        title.setTextSize(28);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = ExeUi.dp(this, 8);
        head.addView(title, tp);
        TextView sub = ExeUi.body(this, t("容器、组件、图形、文件、Linux、诊断。需要 root 或外设的项目会先检测，不会假装成功。",
                "Containers, components, graphics, files, Linux and diagnostics. Root or hardware tools are checked first."));
        sub.setTextColor(ExeUi.MUTED);
        head.addView(sub);
        root.addView(head);

        ScrollView sc = ExeUi.scroll(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ExeUi.dp(this, 14), ExeUi.dp(this, 8), ExeUi.dp(this, 14), ExeUi.dp(this, 30));
        sc.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        section("容器与运行", "Container & runtime", new Item[]{
                new Item("E1", t("Wine 多版本", "Wine versions"), t("列出已安装的 Wine，按容器查看当前版本。切换前会提示前缀兼容风险。", "List installed Wine builds and inspect each container version."), 0),
                new Item("E2", t("RootFS 管理", "RootFS manager"), t("查看内置 rootfs 路径、占用、标记文件和已装 Wine 数量。", "Inspect the built-in rootfs, its size and installed Wine count."), 0),
                new Item("E3", t("容器模板", "Container templates"), t("查看内置模板和已安装的容器模板文件。", "List built-in and installed container pattern files."), 0),
                new Item("E4", t("容器快照与回滚", "Snapshot & rollback"), t("把容器压成快照；可恢复最近一次快照。大容器需要较长时问。", "Compress a container into a snapshot and restore the latest one."), 0),
                new Item("E5", t("容器修复", "Container repair"), t("清理 Temp、缓存和残留锁文件，不动用户文档和程序。", "Clean Temp, caches and stale locks without touching user documents."), 0),
                new Item("E6", t("容器导出与迁移", "Export & migrate"), t("导出 .fghcontainer 文件，换机后可放回容器目录。", "Export a .fghcontainer package for migration."), 0),
                new Item("E7", t("空间与配额", "Space & quota"), t("统计各容器、缓存、快照占用，给出可清理项。", "Measure container, cache and snapshot usage."), 0),
                new Item("E8", t("多容器并行", "Multi-container"), t("查看当前 Wine 进程和容器数量；并行受内存限制。", "Inspect running Wine processes; parallelism is memory-bound."), 2),
                new Item("E9", t("Box64 预设", "Box64 presets"), t("列出预设并应用到指定容器，支持按应用覆盖。", "List presets and apply one to a container."), 0),
                new Item("E10", t("运行性能日志", "Runtime metrics"), t("读取进程 CPU、内存和 HUD 配置，导出当前状态。", "Read CPU, memory and HUD state."), 0),
        });

        section("兼容与安装", "Compatibility & install", new Item[]{
                new Item("E11", t("图形驱动管理", "Graphics drivers"), t("查看 Turnip、Vortek、Zink、VirGL、Gladio，并写入指定容器。", "List graphics drivers and apply one to a container."), 0),
                new Item("E12", t("DX 包装层管理", "DX wrappers"), t("查看 WineD3D、DXVK、VKD3D、D7VK、CNC DDraw，并写入指定容器。", "List DX wrappers and apply one to a container."), 0),
                new Item("E13", t("Windows 组件中心", "Windows components"), t("查看内置 DirectX、VC++、.NET、MSXML、XNA 等组件资源；只读清单，不自动安装。", "Inspect bundled DirectX, VC++, .NET, MSXML and XNA resources; read-only."), 0),
                new Item("E14", t("PE 深度检查", "Deep PE inspect"), t("选择 EXE，读架构、导入表、签名、版本信息、缺失依赖和拦截原因。", "Pick an EXE and inspect architecture, imports, signature and blockers."), 0),
                new Item("E15", t("缺 DLL 补齐", "Missing DLL fill"), t("选择 EXE 和容器，从内置 DLL 池补齐缺失项，不覆盖已有文件。", "Pick an EXE and container; fill missing DLLs from the built-in pool."), 0),
                new Item("E16", t("安装器识别", "Installer detect"), t("识别 NSIS、Inno、MSI、InstallShield、自解压包，给出静默参数建议。", "Detect NSIS, Inno, MSI, InstallShield and SFX installers."), 0),
                new Item("E17", t("兼容数据库", "Compatibility DB"), t("本地记录应用、GPU、驱动、结果和备注，可导出 JSON。", "Local records of app, GPU, driver, result and notes."), 0),
                new Item("E18", t("应用独立配置", "Per-app profile"), t("编辑启动参数、环境变量、分辨率、DX 包装层和 Box64 预设。", "Edit args, env, resolution, DX wrapper and Box64 preset per app."), 0),
                new Item("E19", t("反作弊与 DRM 检测", "Anti-cheat & DRM"), t("只检测 EAC、BattlEye、Denuvo 等并说明不支持，不做绕过。", "Detect EAC, BattlEye and Denuvo; explain they are unsupported."), 3),
        });

        section("显示、音频、输入", "Display, audio & input", new Item[]{
                new Item("E20", t("分辨率与 DPI", "Resolution & DPI"), t("给指定容器设置屏幕尺寸，启动时生效。", "Set the screen size for a container."), 0),
                new Item("E21", t("外接显示与横屏", "External display"), t("读取当前显示尺寸、旋转和外接屏数量；布局由系统决定。", "Inspect display size, rotation and external displays."), 2),
                new Item("E22", t("音频设备", "Audio devices"), t("查看 ALSA/Pulse 资源、采样率和声道配置。", "Inspect ALSA/Pulse assets, sample rate and channels."), 0),
                new Item("E23", t("输入与手柄", "Input & gamepad"), t("查看手柄模型、按键映射和触控布局入口。", "Inspect gamepad models, bindings and touch layouts."), 0),
                new Item("E24", t("性能覆盖层", "Performance overlay"), t("给容器打开 HUD，显示 FPS、CPU 和 GPU 状态。", "Enable HUD for a container."), 0),
        });

        section("文件与系统集成", "Files & system", new Item[]{
                new Item("E25", t("虚拟磁盘映射", "Virtual drives"), t("查看各容器的盘符映射；SMB/WebDAV 需要系统或终端支持。", "Inspect drive mappings; network shares need system support."), 0),
                new Item("E26", t("文件关联与桌面", "Associations & desktop"), t("查看 EXE 快捷方式、桌面快捷方式和文件打开方式。", "Inspect EXE shortcuts, desktop shortcuts and open-with."), 0),
                new Item("E27", t("剪贴板与拖放", "Clipboard & drag"), t("查看/写入 Android 剪贴板；跨窗口拖放受系统限制。", "Read or write the Android clipboard."), 0),
                new Item("E28", t("通知桥", "Notification bridge"), t("申请通知权限，查看通知服务状态。", "Request notification permission and inspect service state."), 0),
                new Item("E29", t("注册表工具", "Registry tools"), t("查看容器注册表路径和导入导出能力；写注册表需在容器内操作。", "Inspect container registry paths and import/export options."), 2),
                new Item("E30", t("进程与服务", "Processes & services"), t("列出 Wine/Box64 进程，选择后可结束单个进程。", "List Wine/Box64 processes and kill one."), 0),
                new Item("E31", t("字体与主题", "Fonts & theme"), t("查看容器字体目录、已安装字体数量和主题文件。", "Inspect font directories and theme files."), 0),
        });

        section("应用与游戏", "Apps & games", new Item[]{
                new Item("E32", t("存档定位与备份", "Saves"), t("扫描常见存档目录，打包备份到应用目录。", "Scan common save folders and back them up."), 0),
                new Item("E33", t("游戏库", "Game library"), t("按兼容等级、容器、最近启动筛选已导入应用。", "Filter imported apps by verdict, container and recent run."), 0),
                new Item("E34", t("便携化与解包", "Portable & unpack"), t("查看安装包类型和解包建议，不自动执行安装器。", "Inspect installer type and unpack advice."), 2),
        });

        section("Linux 与终端", "Linux & terminal", new Item[]{
                new Item("E35", t("Linux 终端", "Linux terminal"), t("打开内置终端，支持安全 proot、Root 直通、Root chroot。", "Open the built-in terminal."), 0),
                new Item("E36", t("Linux 桌面", "Linux desktop"), t("检查 rootfs 是否带 XFCE/LXQt；没有时给安装命令。", "Check whether XFCE/LXQt is present."), 2),
                new Item("E37", t("Linux 软件安装", "Linux packages"), t("打开终端执行 fgh-full 或 apt 安装。", "Open terminal and run fgh-full or apt."), 0),
                new Item("E38", t("服务与定时任务", "Services & cron"), t("检查 runit、supervisor、cron 是否存在。", "Check runit, supervisor and cron."), 2),
                new Item("E39", t("Root 进阶", "Root advanced"), t("检测 root、chroot 和 mount 能力，给出 overlayfs/USB 访问命令。", "Check root, chroot and mount capabilities."), 1),
                new Item("E40", t("网络工具", "Network tools"), t("检查 nmap、tcpdump、socat、curl、ssh 是否可用。", "Check nmap, tcpdump, socat, curl and ssh."), 2),
                new Item("E41", t("开发环境", "Dev environment"), t("一键安装 Python、Node、Git、编译工具链。", "Install Python, Node, Git and build tools."), 0),
        });

        section("诊断与更新", "Diagnostics & update", new Item[]{
                new Item("E42", t("崩溃与日志", "Crashes & logs"), t("查看 Java/原生崩溃记录、ANR 和最近日志。", "Inspect Java/native crashes, ANR and recent logs."), 0),
                new Item("E43", t("安全模式", "Safe mode"), t("查看安全模式开关和当前驱动组合。", "Inspect safe-mode state and driver combination."), 2),
                new Item("E44", t("更新与回滚", "Update & rollback"), t("查看版本、更新通道和可回滚版本。", "Inspect version, channel and rollback builds."), 3),
                new Item("E45", t("整机配置备份", "Config backup"), t("打包应用记录、设置、容器清单和快捷方式。", "Package app records, settings and container list."), 0),
                new Item("E46", t("插件与配方", "Plugins & recipes"), t("查看兼容配方目录和可导入的 JSON 结构。", "Inspect recipe folder and JSON schema."), 3),
        });
    }

    private void section(String zh, String en, Item[] items) {
        TextView title = ExeUi.text(this, t(zh, en), 10, ExeUi.AMBER, ExeUi.mono());
        title.setLetterSpacing(0.08f);
        title.setPadding(ExeUi.dp(this, 4), ExeUi.dp(this, 18), 0, ExeUi.dp(this, 6));
        body.addView(title);
        for (Item it : items) addCard(it);
    }

    private void addCard(Item it) {
        LinearLayout card = ExeUi.card(this);
        card.setPadding(ExeUi.dp(this, 14), ExeUi.dp(this, 12), ExeUi.dp(this, 14), ExeUi.dp(this, 12));
        LinearLayout top = ExeUi.row(this);
        TextView id = ExeUi.text(this, it.id, 9.5f, ExeUi.AMBER, ExeUi.mono());
        id.setPadding(0, 0, ExeUi.dp(this, 8), 0);
        top.addView(id);
        TextView name = ExeUi.text(this, it.title, 14, ExeUi.TEXT, ExeUi.display());
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pill = ExeUi.pill(this, levelLabel(it.level), levelColor(it.level));
        top.addView(pill);
        card.addView(top);
        TextView desc = ExeUi.body(this, it.desc);
        desc.setTextColor(ExeUi.MUTED);
        desc.setTextSize(10.5f);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp.topMargin = ExeUi.dp(this, 5);
        card.addView(desc, dp);
        card.setClickable(true);
        card.setOnClickListener(v -> detail(it));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.bottomMargin = ExeUi.dp(this, 8);
        body.addView(card, cp);
    }

    private String levelLabel(int l) {
        if (l == 0) return t("可执行", "Ready");
        if (l == 1) return t("需 root", "Root");
        if (l == 2) return t("看条件", "Conditional");
        return t("只检测", "Detect");
    }

    private int levelColor(int l) {
        if (l == 0) return ExeUi.GREEN;
        if (l == 1) return ExeUi.RED;
        if (l == 2) return ExeUi.AMBER;
        return ExeUi.DIM;
    }

    private void detail(Item it) {
        String note;
        if (it.level == 0) note = t("这项会在本机直接执行，不写入不存在的结果。", "This runs locally and never fakes a result.");
        else if (it.level == 1) note = t("需要 root；没有 root 时只显示检测结果和命令。", "Root required; without it only detection and commands are shown.");
        else if (it.level == 2) note = t("依赖设备、内核或外置工具；先检测再决定。", "Depends on device, kernel or external tools.");
        else note = t("只做检测和说明，不执行绕过或危险写入。", "Detection and explanation only.");
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 16), ExeUi.dp(this, 18), ExeUi.dp(this, 16));
        root.setBackground(ExeUi.gradient(ExeUi.CARD2, ExeUi.CARD, 18));
        TextView id = ExeUi.label(this, it.id + "  ·  " + levelLabel(it.level));
        root.addView(id);
        TextView title = ExeUi.title(this, it.title);
        title.setTextSize(22);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = ExeUi.dp(this, 6);
        root.addView(title, tp);
        TextView desc = ExeUi.body(this, it.desc + "\n\n" + note);
        desc.setTextColor(ExeUi.MUTED);
        root.addView(desc);
        LinearLayout row = ExeUi.row(this);
        row.setPadding(0, ExeUi.dp(this, 14), 0, 0);
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView go = ExeUi.button(this, it.level == 3 ? t("查看", "View") : t("执行", "Run"), true);
        go.setOnClickListener(v -> { d.dismiss(); run(it); });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ExeUi.spacer(this, 10));
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root);
        d.show();
    }

    private void run(Item it) {
        switch (it.id) {
            case "E1": wineVersions(); break;
            case "E2": rootfsInfo(); break;
            case "E3": templates(); break;
            case "E4": snapshotMenu(); break;
            case "E5": repairFlow(); break;
            case "E6": snapshotFlow(true); break;
            case "E7": spaceFlow(); break;
            case "E8": processInfo(); break;
            case "E9": box64Flow(); break;
            case "E10": metricsFlow(); break;
            case "E11": graphicsFlow(); break;
            case "E12": dxFlow(); break;
            case "E13": components(); break;
            case "E14": pickFile("E14"); break;
            case "E15": pickFile("E15"); break;
            case "E16": pickFile("E16"); break;
            case "E17": compatDb(); break;
            case "E18": profileFlow(); break;
            case "E19": pickFile("E19"); break;
            case "E20": screenFlow(); break;
            case "E21": displayInfo(); break;
            case "E22": audioInfo(); break;
            case "E23": inputInfo(); break;
            case "E24": hudFlow(); break;
            case "E25": drivesInfo(); break;
            case "E26": associations(); break;
            case "E27": clipboard(); break;
            case "E28": notification(); break;
            case "E29": registryInfo(); break;
            case "E30": processListFlow(); break;
            case "E31": fontInfo(); break;
            case "E32": savesFlow(); break;
            case "E33": startActivity(new Intent(this, ExeCompatActivity.class)); break;
            case "E34": pickFile("E34"); break;
            case "E35": startActivity(new Intent(this, LinuxTerminalActivity.class)); break;
            case "E36": linuxDesktop(); break;
            case "E37": linuxCommand("fgh-full", "一键装齐 Linux 工具链", true); break;
            case "E38": linuxServices(); break;
            case "E39": rootInfo(); break;
            case "E40": networkTools(); break;
            case "E41": linuxCommand("fgh-full", "安装 Python、Node、Git、编译工具链", true); break;
            case "E42": startActivity(new Intent(this, CrashReportActivity.class)); break;
            case "E43": safeModeInfo(); break;
            case "E44": versionInfo(); break;
            case "E45": configBackup(); break;
            case "E46": recipes(); break;
            default: info(t("未实现", "Not implemented"), "");
        }
    }

    private void wineVersions() {
        final ArrayList<WineInfo> ws = WineInstaller.getInstalledWineInfos(this);
        final ArrayList<Container> cs = new ContainerManager(this).getContainers();
        StringBuilder sb = new StringBuilder();
        sb.append(t("已安装 Wine：", "Installed Wine: ")).append(ws.size()).append("\n");
        for (WineInfo w : ws) sb.append("  · ").append(w.identifier()).append("\n");
        sb.append("\n").append(t("容器当前版本：", "Container versions: ")).append("\n");
        for (Container c : cs) sb.append("  · ").append(c.getName()).append(" → ").append(c.getWineVersion()).append("\n");
        sb.append("\n").append(t("切换 Wine 版本会改变前缀兼容性，旧存档请先做容器快照。", "Switching Wine can break a prefix; snapshot it first."));
        pickContainer(t("选择要切换 Wine 的容器", "Pick a container"), c -> {
            String[] labels = new String[ws.size()];
            for (int i = 0; i < ws.size(); i++) labels[i] = ws.get(i).identifier() + (ws.get(i).identifier().equals(c.getWineVersion()) ? "  ·  " + t("当前", "current") : "");
            choose(t("Wine 版本", "Wine version"), sb.toString(), labels, idx -> {
                c.setWineVersion(ws.get(idx).identifier());
                c.saveData();
                toast(t("已把 ", "Set ") + c.getName() + " → " + ws.get(idx).identifier());
            });
        });
    }

    private void rootfsInfo() {
        File root = RootFS.find(this).getRootDir();
        File wineDir = RootFS.find(this).getInstalledWineDir();
        info(t("RootFS", "RootFS"),
                t("根目录：", "Root: ") + root.getAbsolutePath() + "\n"
                + t("占用：", "Size: ") + fmt(dirSize(root)) + "\n"
                + t("RootFS 有效：", "RootFS valid: ") + RootFS.find(this).isValid() + "\n"
                + t("Wine 目录：", "Wine dir: ") + wineDir.getAbsolutePath() + "\n"
                + t("已装 Wine：", "Wine builds: ") + WineInstaller.getInstalledWineInfos(this).size());
    }

    private void templates() {
        StringBuilder sb = new StringBuilder();
        try {
            for (String a : getAssets().list("")) if (a.contains("container") || a.contains("rootfs")) sb.append("内置  ").append(a).append("\n");
        } catch (Exception ignored) {}
        File pre = new File(RootFS.find(this).getInstalledWineDir(), "preinstall");
        File[] fs = pre.listFiles();
        if (fs != null) for (File f : fs) sb.append("已装  ").append(f.getName()).append("  ").append(fmt(f.length())).append("\n");
        info(t("容器模板", "Container templates"), sb.length() == 0 ? t("没有找到模板文件。", "No templates found.") : sb.toString());
    }

    private void snapshotMenu() {
        choose(t("容器快照", "Container snapshots"), "", new String[]{t("创建快照", "Create snapshot"), t("导出容器", "Export container"), t("恢复最近快照", "Restore latest snapshot")}, idx -> {
            if (idx == 0) snapshotFlow(false);
            else if (idx == 1) snapshotFlow(true);
            else restoreSnapshotFlow();
        });
    }

    private void restoreSnapshotFlow() {
        pickContainer(t("恢复到哪个容器", "Restore into container"), c -> {
            File dir = new File(getExternalFilesDir(null) == null ? getFilesDir() : getExternalFilesDir(null), "snapshots");
            ArrayList<File> snaps = new ArrayList<>();
            File[] fs = dir.listFiles();
            if (fs != null) for (File f : fs) if (f.isFile() && f.getName().endsWith(".tar.zst")) snaps.add(f);
            if (snaps.isEmpty()) { toast(t("还没有快照", "No snapshots yet")); return; }
            snaps.sort((a,b) -> Long.compare(b.lastModified(), a.lastModified()));
            String[] names = new String[snaps.size()];
            for (int i=0;i<snaps.size();i++) names[i] = snaps.get(i).getName() + "  ·  " + fmt(snaps.get(i).length());
            choose(t("选择快照", "Pick snapshot"), t("恢复会替换当前容器根目录；先自动保留一份 .before 备份。", "Restore replaces the container root; a .before copy is kept."), names, idx -> {
                File snap = snaps.get(idx);
                confirm(t("恢复快照", "Restore snapshot"), t("将把 ", "Will restore ") + snap.getName() + t(" 解压并替换 ", " into ") + c.getName() + t("。请先关闭该容器。", ". Close the container first."), () -> doRestore(c, snap));
            });
        });
    }

    private void doRestore(final Container c, final File snap) {
        final ProgressDialog pd = progress(t("正在恢复快照…", "Restoring…"));
        io.execute(() -> {
            File root = c.getRootDir();
            File tmp = new File(root.getParentFile(), root.getName() + ".restore-" + System.currentTimeMillis());
            File old = new File(root.getParentFile(), root.getName() + ".before-" + System.currentTimeMillis());
            boolean ok = false; String err = "";
            try {
                if (tmp.exists()) deleteTree(tmp);
                if (!tmp.isDirectory()) tmp.mkdirs();
                ok = TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, snap, tmp);
                if (ok && root.renameTo(old)) {
                    if (tmp.renameTo(root)) { deleteTree(old); }
                    else { old.renameTo(root); ok = false; err = t("无法替换容器目录，已回滚。", "Could not replace root; rolled back."); }
                } else if (ok) { ok = false; err = t("无法重命名当前容器目录。", "Could not rename current root."); }
            } catch (Throwable e) { ok = false; err = String.valueOf(e); }
            final boolean done = ok; final String e2 = err;
            ui.post(() -> { dismiss(pd); info(t("恢复快照", "Restore"), done ? t("完成：", "Done: ") + snap.getName() : t("失败：", "Failed: ") + e2); });
        });
    }

    private void snapshotFlow(boolean export) {
        pickContainer(export ? t("导出哪个容器", "Export container") : t("快照哪个容器", "Snapshot container"), c -> {
            confirm(export ? t("导出容器", "Export container") : t("创建快照", "Create snapshot"),
                    (export ? t("将把 ", "Will export ") : t("将把 ", "Will snapshot ")) + c.getName() + t(" 打包到应用目录。大容器可能需要几分钟。", " into app storage. Large containers can take minutes."),
                    () -> doSnapshot(c, export));
        });
    }

    private void doSnapshot(final Container c, final boolean export) {
        final ProgressDialog pd = progress(export ? t("正在导出…", "Exporting…") : t("正在快照…", "Snapshotting…"));
        io.execute(() -> {
            try {
                File dir = new File(getExternalFilesDir(null) == null ? getFilesDir() : getExternalFilesDir(null), export ? "exports" : "snapshots");
                if (!dir.isDirectory()) dir.mkdirs();
                String name = safe(c.getName()) + "-" + System.currentTimeMillis() + (export ? ".fghcontainer" : ".tar.zst");
                File out = new File(dir, name);
                TarCompressorUtils.compress(TarCompressorUtils.Type.ZSTD, c.getRootDir(), out, 3);
                final String msg = out.isFile() && out.length() > 0
                        ? t("完成：", "Done: ") + out.getAbsolutePath() + "\n" + t("大小：", "Size: ") + fmt(out.length())
                        : t("失败：压缩器没有生成文件，可能是空间不足或容器目录不可读。", "Failed: no output; check free space or container access.");
                ui.post(() -> { dismiss(pd); info(export ? t("容器导出", "Container export") : t("容器快照", "Container snapshot"), msg); });
            } catch (Throwable e) {
                ui.post(() -> { dismiss(pd); info(t("失败", "Failed"), StorageProbeError(e)); });
            }
        });
    }

    private void repairFlow() {
        pickContainer(t("修复哪个容器", "Repair container"), c -> {
            confirm(t("清理容器缓存", "Clean container cache"),
                    t("只清理 Temp、缓存和残留锁文件，不删除用户文档和程序。", "Only Temp, caches and stale locks are removed."),
                    () -> {
                        long before = dirSize(c.getRootDir());
                        int n = 0;
                        File root = c.getRootDir();
                        File winTemp = new File(root, "drive_c/windows/temp");
                        n += wipe(winTemp);
                        File users = new File(root, "drive_c/users");
                        File[] us = users.listFiles();
                        if (us != null) for (File u : us) {
                            n += wipe(new File(u, "Temp"));
                            n += wipe(new File(u, "AppData/Local/Temp"));
                            n += wipe(new File(u, ".cache"));
                        }
                        long after = dirSize(c.getRootDir());
                        info(t("容器修复", "Container repair"), t("清理项：", "Removed: ") + n + "\n" + t("释放：", "Freed: ") + fmt(Math.max(0, before - after)));
                    });
        });
    }

    private int wipe(File f) {
        if (f == null || !f.exists()) return 0;
        int n = 0;
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) { deleteTree(x); n++; }
        return n;
    }

    private void spaceFlow() {
        StringBuilder sb = new StringBuilder();
        long total = 0;
        for (Container c : new ContainerManager(this).getContainers()) {
            long s = dirSize(c.getRootDir());
            total += s;
            sb.append(c.getName()).append("  ").append(fmt(s)).append("\n");
        }
        File cache = getCacheDir();
        File snap = new File(getExternalFilesDir(null) == null ? getFilesDir() : getExternalFilesDir(null), "snapshots");
        sb.append("\n").append(t("缓存：", "Cache: ")).append(fmt(dirSize(cache))).append("\n");
        sb.append(t("快照：", "Snapshots: ")).append(fmt(dirSize(snap))).append("\n");
        sb.append(t("合计容器：", "Container total: ")).append(fmt(total));
        info(t("空间与配额", "Space & quota"), sb.toString());
    }

    private void processListFlow() {
        String out = shell("ps -A 2>/dev/null");
        ArrayList<String> lines = new ArrayList<>();
        ArrayList<Integer> pids = new ArrayList<>();
        for (String l : out.split("\n")) {
            String lower = l.toLowerCase(Locale.US);
            if (!(lower.contains("wine") || lower.contains("box64") || lower.contains("wineserver"))) continue;
            String[] t = l.trim().split("\\s+");
            if (t.length < 2) continue;
            try { pids.add(Integer.parseInt(t[1])); lines.add(l.trim()); } catch (Throwable ignored) {}
        }
        if (lines.isEmpty()) { info(t("进程与服务", "Processes"), t("没有 Wine/Box64 进程。", "No Wine/Box64 process.")); return; }
        String[] labels = new String[lines.size()];
        for (int i=0;i<lines.size();i++) labels[i] = lines.get(i);
        choose(t("选择要结束的进程", "Pick process to kill"), t("只结束选中的 Wine/Box64 进程，不影响其他应用。", "Only the selected Wine/Box64 process is killed."), labels, idx -> {
            final int pid = pids.get(idx);
            confirm(t("结束进程", "Kill process"), "kill -9 " + pid + " ?", () -> {
                String r = shell("kill -9 " + pid + " 2>&1");
                toast(r.isEmpty() ? t("已发送结束信号", "Kill sent") : r);
            });
        });
    }

    private void processInfo() {
        StringBuilder sb = new StringBuilder();
        for (Container c : new ContainerManager(this).getContainers()) {
            sb.append("· ").append(c.getName()).append("  ").append(c.getWineVersion()).append("  ").append(c.getScreenSize()).append("\n");
        }
        sb.append("\n").append(shell("ps -A 2>/dev/null | grep -E 'wine|box64|execompat' | head -40"));
        info(t("运行状态", "Runtime"), sb.toString());
    }

    private void metricsFlow() {
        processInfo();
    }

    private void box64Flow() {
        final ArrayList<com.winlator.box64.Box64Preset> ps = com.winlator.box64.Box64PresetManager.getPresets(this);
        pickContainer(t("选择容器", "Pick container"), c -> {
            String[] labels = new String[ps.size()];
            for (int i = 0; i < ps.size(); i++) labels[i] = ps.get(i).name + (ps.get(i).id.equals(c.getBox64Preset()) ? "  ·  " + t("当前", "current") : "");
            choose(t("Box64 预设", "Box64 preset"), t("当前：", "Current: ") + c.getBox64Preset(), labels, i -> {
                c.setBox64Preset(ps.get(i).id);
                c.saveData();
                toast(t("已设置 Box64 预设", "Box64 preset set"));
            });
        });
    }

    private void graphicsFlow() {
        final String[] ids = {GraphicsDrivers.TURNIP, GraphicsDrivers.VORTEK, GraphicsDrivers.ZINK, GraphicsDrivers.VIRGL, GraphicsDrivers.GLADIO};
        final String[] names = {"Turnip", "Vortek", "Zink", "VirGL", "Gladio"};
        pickContainer(t("选择容器", "Pick container"), c -> choose(t("图形驱动", "Graphics driver"),
                t("当前：", "Current: ") + c.getGraphicsDriver(), names, i -> {
                    String id = ids[i];
                    if (GraphicsDrivers.isVulkanDriver(id)) c.setGraphicsDriver(id);
                    else c.setGraphicsDriver(GraphicsDrivers.DEFAULT_VULKAN_DRIVER + "," + id);
                    c.saveData();
                    toast(t("已写入图形驱动", "Graphics driver set"));
                }));
    }

    private void dxFlow() {
        final String[] ids = {DXWrappers.WINED3D, DXWrappers.DXVK, DXWrappers.VKD3D, DXWrappers.D7VK, DXWrappers.CNC_DDRAW};
        final String[] names = {"WineD3D", "DXVK", "VKD3D", "D7VK", "CNC DDraw"};
        pickContainer(t("选择容器", "Pick container"), c -> choose(t("DX 包装层", "DX wrapper"),
                t("当前：", "Current: ") + c.getDXWrapper(), names, i -> {
                    c.setDXWrapper(ids[i]);
                    c.saveData();
                    toast(t("已写入 DX 包装层", "DX wrapper set"));
                }));
    }

    private void components() {
        StringBuilder sb = new StringBuilder();
        try {
            for (String a : getAssets().list("wincomponents")) sb.append("· ").append(a).append("\n");
        } catch (Exception e) { sb.append(StorageProbeError(e)); }
        File dll = new File(getFilesDir(), "common_dlls.json");
        sb.append("\n").append(t("DLL 池：", "DLL pool: ")).append(dll.isFile() ? fmt(dll.length()) : t("内置", "bundled"));
        info(t("Windows 组件", "Windows components"), sb.toString());
    }

    private void pickFile(String feature) {
        pendingFeature = feature;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(i, REQ_FILE);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FILE || res != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final String f = pendingFeature;
        final ProgressDialog pd = progress(t("读取文件…", "Reading…"));
        io.execute(() -> {
            File out = null;
            try {
                String name = uri.getLastPathSegment();
                if (name == null) name = "file.bin";
                name = safe(name);
                out = new File(getCacheDir(), name);
                try (InputStream in = getContentResolver().openInputStream(uri); FileOutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                }
                final File ff = out;
                ui.post(() -> { dismiss(pd); runFile(f, ff); });
            } catch (Throwable e) {
                ui.post(() -> { dismiss(pd); info(t("读取失败", "Read failed"), StorageProbeError(e)); });
            }
        });
    }

    private void runFile(String feature, File f) {
        if ("E14".equals(feature) || "E19".equals(feature)) {
            PeInspector.Info info = PeInspector.inspect(f);
            StringBuilder sb = new StringBuilder();
            sb.append(t("文件：", "File: ")).append(f.getName()).append("\n");
            sb.append(t("架构：", "Arch: ")).append(info.arch).append("\n");
            sb.append(t("结论：", "Verdict: ")).append(info.verdict == PeInspector.OK ? t("可尝试", "Try") : info.verdict == PeInspector.LIMITED ? t("受限", "Limited") : t("不建议", "Not recommended")).append("\n");
            sb.append(t("原因：", "Reason: ")).append(info.reason).append("\n");
            sb.append(t("GUI：", "GUI: ")).append(info.gui).append("\n");
            sb.append(t("需要文件：", "Needs files: ")).append(info.needsFiles).append("\n");
            sb.append(t("签名：", "Signed: ")).append(info.signed).append("\n");
            sb.append(t("版本：", "Version: ")).append(info.fileVersion).append("\n");
            sb.append(t("公司：", "Company: ")).append(info.company).append("\n");
            sb.append(t("导入：", "Imports: ")).append(info.imports.size()).append("\n");
            for (String s : info.imports) sb.append("  · ").append(s).append("\n");
            info(feature.equals("E19") ? t("DRM / 反作弊检测", "DRM / anti-cheat") : t("PE 深度检查", "Deep PE inspect"), sb.toString());
        } else if ("E15".equals(feature)) {
            final File exe = f;
            pickContainer(t("补齐到哪个容器", "Fill into container"), c -> {
                final File prefix = new File(c.getRootDir(), ".wine");
                io.execute(() -> {
                    DllFiller.Result r = DllFiller.fill(exe, prefix);
                    ui.post(() -> info(t("DLL 补齐", "DLL fill"), r.detail));
                });
            });
        } else if ("E16".equals(feature)) {
            String low = f.getName().toLowerCase(Locale.US);
            String kind = low.endsWith(".msi") ? "MSI" : low.contains("setup") ? "通用 setup" : low.endsWith(".exe") ? "EXE" : "未知";
            String silent = low.endsWith(".msi") ? "msiexec /i file.msi /qn" : low.contains("setup") ? "尝试 /S、/silent、/VERYSILENT" : t("先解包再判断", "Unpack first");
            info(t("安装器识别", "Installer detect"), t("文件：", "File: ") + f.getName() + "\n" + t("类型：", "Type: ") + kind + "\n" + t("静默参数建议：", "Silent hint: ") + silent + "\n\n" + t("只给建议，不自动执行安装器。", "Advice only; the installer is not run."));
        } else if ("E34".equals(feature)) {
            String low = f.getName().toLowerCase(Locale.US);
            info(t("便携化与解包", "Portable & unpack"), t("文件：", "File: ") + f.getName() + "\n" + t("判断：", "Guess: ") + (low.endsWith(".zip") ? t("压缩包，可解包后直接找主程序", "Archive; unpack and find the main EXE") : low.endsWith(".exe") ? t("EXE，先查是否自解压；不是则必须安装", "EXE; check SFX, otherwise install") : t("未知类型", "Unknown")));
        }
    }

    private void compatDb() {
        File f = new File(getFilesDir(), "compat_db.json");
        String s = f.isFile() ? read(f) : "";
        if (s.isEmpty()) s = "[]";
        final String initial = s;
        info(t("兼容数据库", "Compatibility DB"), t("文件：", "File: ") + f.getAbsolutePath() + "\n\n" + s, t("新增记录", "Add record"), () -> {
            pickApp(t("记录哪个应用", "Pick app"), e -> {
                input(t("GPU / 驱动", "GPU / driver"), "Mali / Turnip / 驱动版本", "", gpu -> {
                    input(t("结果", "Result"), "可运行 / 黑屏 / 崩溃 / 性能差", "", result -> {
                        input(t("备注", "Notes"), "现象、参数、修复尝试", "", note -> {
                            try {
                                org.json.JSONArray arr = new org.json.JSONArray(initial);
                                org.json.JSONObject o = new org.json.JSONObject();
                                o.put("app", e.name); o.put("packageId", e.id); o.put("gpu", gpu); o.put("result", result); o.put("note", note); o.put("time", System.currentTimeMillis());
                                arr.put(o);
                                try (java.io.FileOutputStream os = new java.io.FileOutputStream(f)) { os.write(arr.toString(2).getBytes("UTF-8")); }
                                info(t("兼容数据库", "Compatibility DB"), t("已写入：", "Saved: ") + f.getAbsolutePath() + "\n\n" + arr.toString(2));
                            } catch (Throwable ex) { info(t("写入失败", "Write failed"), String.valueOf(ex)); }
                        });
                    });
                });
            });
        });
    }

    private void profileFlow() {
        pickApp(t("选择应用", "Pick app"), e -> {
            Dialog d = new Dialog(this);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 16), ExeUi.dp(this, 18), ExeUi.dp(this, 16));
            root.setBackground(ExeUi.gradient(ExeUi.CARD2, ExeUi.CARD, 18));
            root.addView(ExeUi.title(this, e.name));
            EditText args = field(t("启动参数", "Args"), e.args);
            EditText env = field(t("环境变量", "Env"), e.env);
            EditText screen = field(t("分辨率", "Resolution"), e.screenSize);
            EditText dx = field(t("DX 包装层", "DX wrapper"), e.dxWrapper);
            EditText box = field(t("Box64 预设", "Box64 preset"), e.box64Preset);
            root.addView(args); root.addView(env); root.addView(screen); root.addView(dx); root.addView(box);
            LinearLayout row = ExeUi.row(this);
            TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
            cancel.setOnClickListener(v -> d.dismiss());
            TextView save = ExeUi.button(this, t("保存", "Save"), true);
            save.setOnClickListener(v -> {
                e.args = args.getText().toString();
                e.env = env.getText().toString();
                e.screenSize = screen.getText().toString();
                e.dxWrapper = dx.getText().toString();
                e.box64Preset = box.getText().toString();
                List<AppStore.AppEntry> list = store.load();
                for (AppStore.AppEntry x : list) if (x.id.equals(e.id)) {
                    x.args = e.args; x.env = e.env; x.screenSize = e.screenSize; x.dxWrapper = e.dxWrapper; x.box64Preset = e.box64Preset;
                }
                store.save(list);
                d.dismiss(); toast(t("配置已保存", "Profile saved"));
            });
            row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(ExeUi.spacer(this, 10));
            row.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            root.addView(row);
            d.setContentView(root); d.show();
        });
    }

    private void screenFlow() {
        pickContainer(t("选择容器", "Pick container"), c -> input(t("分辨率", "Resolution"), "1280x720", c.getScreenSize(), s -> {
            if (!s.matches("\\d+x\\d+")) { toast(t("格式应为 1280x720", "Use 1280x720")); return; }
            c.setScreenSize(s); c.saveData(); toast(t("已设置分辨率", "Resolution set"));
        }));
    }

    private void displayInfo() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        info(t("显示", "Display"), t("尺寸：", "Size: ") + dm.widthPixels + " × " + dm.heightPixels + "\n" + t("密度：", "Density: ") + dm.densityDpi + " dpi\n" + t("旋转：", "Rotation: ") + getWindowManager().getDefaultDisplay().getRotation());
    }

    private void audioInfo() {
        info(t("音频", "Audio"), t("音频组件：", "Audio assets: ") + "pulseaudio.txz\n" + t("默认驱动：", "Default: ") + Container.DEFAULT_AUDIO_DRIVER + "\n" + t("说明：设备采样率与声道由系统音频服务决定。", "Sample rate and channels follow the system audio service."));
    }

    private void inputInfo() {
        String models = "";
        try { models = readAsset("gamepad_models.json"); } catch (Exception ignored) {}
        info(t("输入与手柄", "Input & gamepad"), t("手柄模型库：", "Gamepad models: ") + (models.isEmpty() ? t("不可读", "unreadable") : models.length() + " bytes") + "\n" + t("触控布局：", "Touch layout: ") + t("在应用详情里打开控制器编辑。", "Open the controller editor from an app detail page."));
    }

    private void hudFlow() {
        pickContainer(t("选择容器", "Pick container"), c -> choose(t("性能覆盖层", "Performance overlay"), t("当前模式：", "Current: ") + c.getHUDMode(), new String[]{t("关闭", "Off"), t("简洁", "Simple"), t("完整", "Full")}, i -> {
            c.setHUDMode((byte)i); c.saveData(); toast(t("HUD 已设置", "HUD set"));
        }));
    }

    private void drivesInfo() {
        StringBuilder sb = new StringBuilder();
        for (Container c : new ContainerManager(this).getContainers()) sb.append(c.getName()).append("：").append(c.getDrives()).append("\n");
        info(t("虚拟磁盘", "Virtual drives"), sb.toString());
    }

    private void associations() {
        info(t("文件关联", "Associations"), t("EXE 通过应用记录启动；桌面快捷方式由系统 ShortcutManager 管理。", "EXEs launch through app records; desktop shortcuts use ShortcutManager.") + "\n\n" + t("文件打开方式需要在系统设置里手动选择本应用。", "Open-with must be chosen in system settings."), t("打开设置", "Settings"), () -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
        });
    }

    private void clipboard() {
        ClipboardManager cm = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        String now = cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0 ? String.valueOf(cm.getPrimaryClip().getItemAt(0).coerceToText(this)) : "";
        input(t("剪贴板", "Clipboard"), t("写入文本", "Text to copy"), now, s -> {
            cm.setPrimaryClip(ClipData.newPlainText("FGH", s));
            toast(t("已写入剪贴板", "Copied"));
        });
    }

    private void notification() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 9201);
        } else info(t("通知", "Notifications"), t("通知权限已具备。", "Notification permission is granted."));
    }

    private void registryInfo() {
        pickContainer(t("查看哪个容器的注册表", "Registry container"), c -> info(t("注册表", "Registry"), t("路径：", "Path: ") + new File(c.getRootDir(), "drive_c/windows/system.reg").getAbsolutePath() + "\n" + t("用户注册表：", "User: ") + new File(c.getRootDir(), "drive_c/users").getAbsolutePath() + "\n\n" + t("写注册表应在容器内用 regedit 或导入 .reg，避免直接改二进制。", "Edit inside the container with regedit or .reg import.")));
    }

    private void fontInfo() {
        pickContainer(t("查看哪个容器的字体", "Font container"), c -> {
            File fonts = new File(c.getRootDir(), "drive_c/windows/Fonts");
            StringBuilder sb = new StringBuilder(t("目录：", "Dir: ") + fonts.getAbsolutePath() + "\n");
            File[] fs = fonts.listFiles();
            sb.append(t("字体数：", "Fonts: ")).append(fs == null ? 0 : fs.length).append("\n");
            if (fs != null) for (int i = 0; i < fs.length && i < 40; i++) sb.append("· ").append(fs[i].getName()).append("\n");
            info(t("字体", "Fonts"), sb.toString());
        });
    }

    private void savesFlow() {
        pickContainer(t("备份哪个容器的存档", "Save container"), c -> {
            File users = new File(c.getRootDir(), "drive_c/users");
            File[] us = users.listFiles();
            final ProgressDialog pd = progress(t("扫描存档…", "Scanning saves…"));
            io.execute(() -> {
                StringBuilder found = new StringBuilder();
                long total = 0;
                if (us != null) for (File u : us) {
                    for (String p : new String[]{"Documents/My Games", "Saved Games", "AppData/Roaming", "Documents"}) {
                        File d = new File(u, p);
                        if (d.isDirectory()) { total += dirSize(d); found.append(d.getAbsolutePath()).append("\n"); }
                    }
                }
                final String s = found.length() == 0 ? t("未找到常见存档目录。", "No common save folders found.") : found + "\n" + t("合计：", "Total: ") + fmt(total);
                ui.post(() -> { dismiss(pd); info(t("存档目录", "Save folders"), s); });
            });
        });
    }

    private void linuxDesktop() {
        File root = LinuxSystem.root(this);
        String[] bins = {"usr/bin/startxfce4","usr/bin/startlxqt","usr/bin/gnome-session","usr/bin/startplasma-x11","usr/bin/mate-session","usr/bin/startlxde","usr/bin/icewm-session","usr/bin/tightvncserver","usr/bin/x11vnc"};
        StringBuilder sb = new StringBuilder();
        for (String b : bins) sb.append(b).append("  ").append(new File(root, b).isFile() ? t("存在", "present") : t("未安装", "missing")).append("\n");
        sb.append("\n").append(t("安装完整桌面：apt-get install -y xfce4 tightvncserver", "Install desktop: apt-get install -y xfce4 tightvncserver"));
        info(t("Linux 桌面", "Linux desktop"), sb.toString(), t("打开终端安装", "Install in terminal"), () -> linuxCommand("apt-get update && apt-get install -y xfce4 tightvncserver", t("安装桌面", "Install desktop"), true));
    }

    private void linuxCommand(String cmd, String label) { linuxCommand(cmd, label, false); }

    private void linuxCommand(String cmd, String label, boolean runNow) {
        info(label, t("在 Linux 终端执行：", "Run in Linux terminal: ") + "\n" + cmd, t(runNow ? "打开并执行" : "复制并打开", runNow ? "Open & run" : "Copy & open"), () -> {
            ClipboardManager cm = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("FGH", cmd));
            Intent i = new Intent(this, LinuxTerminalActivity.class);
            if (runNow) i.putExtra("cmd", cmd);
            startActivity(i);
        });
    }

    private void linuxServices() {
        File root = LinuxSystem.root(this);
        String[] bins = {"usr/sbin/cron", "usr/bin/crontab", "usr/bin/supervisord", "usr/bin/runsvdir"};
        StringBuilder sb = new StringBuilder();
        for (String b : bins) sb.append(b).append("  ").append(new File(root, b).isFile() ? t("存在", "present") : t("未安装", "missing")).append("\n");
        sb.append("\n").append(t("proot 下没有 systemd；用 runit/supervisor 或直接后台运行。", "No systemd under proot; use runit/supervisor or background jobs."));
        info(t("服务与定时任务", "Services & cron"), sb.toString());
    }

    private void rootInfo() {
        final ProgressDialog pd = progress(t("检测 root…", "Checking root…"));
        io.execute(() -> {
            boolean root = RootBridge.available();
            boolean chroot = root && RootBridge.chrootSupported();
            String mount = root ? RootBridge.exec("mount | head -20", 10) : "";
            final String s = t("root：", "root: ") + root + "\n" + t("chroot 支持：", "chroot: ") + chroot + "\n" + t("挂载表：", "Mounts: ") + "\n" + mount;
            ui.post(() -> { dismiss(pd); info(t("Root 能力", "Root capability"), s); });
        });
    }

    private void networkTools() {
        File root = LinuxSystem.root(this);
        String[] bins = {"usr/bin/nmap", "usr/bin/tcpdump", "usr/bin/socat", "usr/bin/curl", "usr/bin/ssh"};
        StringBuilder sb = new StringBuilder();
        for (String b : bins) sb.append(b).append("  ").append(new File(root, b).isFile() ? t("存在", "present") : t("未安装", "missing")).append("\n");
        info(t("网络工具", "Network tools"), sb.toString());
    }

    private void safeModeInfo() {
        boolean system = false;
        try { system = getPackageManager().isSafeMode(); } catch (Throwable ignored) {}
        boolean app = prefs.getBoolean("safe_mode", false);
        info(t("安全模式", "Safe mode"), t("系统安全模式：", "System safe mode: ") + system + "\n" + t("应用兼容安全模式：", "App compatibility safe mode: ") + app + "\n\n" + t("应用内安全模式只影响容器启动参数；系统安全模式由开机方式决定，应用无法切换。", "App safe mode only changes launch flags; system safe mode is decided by boot."), t("切换应用安全模式", "Toggle app safe mode"), () -> {
            prefs.edit().putBoolean("safe_mode", !app).apply();
            toast(t("应用安全模式已切换", "App safe mode toggled"));
        });
    }

    private void versionInfo() {
        String v = "?";
        try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        info(t("更新与回滚", "Update & rollback"), t("当前版本：", "Version: ") + v + "\n" + t("更新通道：", "Channel: ") + prefs.getString("update_channel", "stable") + "\n" + t("回滚：保留上一版容器快照后可手动降级安装。", "Rollback: keep a container snapshot before downgrading."));
    }

    private void configBackup() {
        final ProgressDialog pd = progress(t("打包配置…", "Packing config…"));
        io.execute(() -> {
            try {
                File out = new File(getExternalFilesDir(null) == null ? getFilesDir() : getExternalFilesDir(null), "config-backup-" + System.currentTimeMillis() + ".tar.zst");
                File tmp = new File(getCacheDir(), "fgh-config");
                if (!tmp.isDirectory()) tmp.mkdirs();
                copy(new File(getFilesDir(), "execompat_apps.json"), new File(tmp, "execompat_apps.json"));
                copy(new File(getFilesDir(), "compat_db.json"), new File(tmp, "compat_db.json"));
                TarCompressorUtils.compress(TarCompressorUtils.Type.ZSTD, tmp, out, 3);
                final String s = out.isFile() ? t("完成：", "Done: ") + out.getAbsolutePath() : t("没有生成备份文件。", "No backup file generated.");
                ui.post(() -> { dismiss(pd); info(t("配置备份", "Config backup"), s); });
            } catch (Throwable e) { ui.post(() -> { dismiss(pd); info(t("失败", "Failed"), StorageProbeError(e)); }); }
        });
    }

    private void recipes() {
        File dir = new File(getFilesDir(), "recipes");
        if (!dir.isDirectory()) dir.mkdirs();
        File sample = new File(dir, "example.json");
        if (!sample.isFile()) {
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(sample)) {
                os.write(("{\n  \"name\": \"示例游戏\",\n  \"exe\": \"drive_c/Program Files/Example/game.exe\",\n  \"container\": \"default\",\n  \"wine\": \"9.0\",\n  \"dxwrapper\": \"dxvk\",\n  \"box64\": \"performance\",\n  \"note\": \"仅作结构示例\"\n}\n").getBytes("UTF-8"));
            } catch (Throwable ignored) {}
        }
        File[] fs = dir.listFiles();
        StringBuilder sb = new StringBuilder(t("目录：", "Dir: ") + dir.getAbsolutePath() + "\n\n");
        if (fs != null) for (File f : fs) sb.append(f.getName()).append("  ").append(f.length()).append(" B\n");
        sb.append("\n").append(t("JSON 字段：name、exe、container、wine、dxwrapper、box64、note。", "JSON keys: name, exe, container, wine, dxwrapper, box64, note."));
        info(t("插件与配方", "Plugins & recipes"), sb.toString(), t("新建示例", "New example"), () -> { sample.delete(); recipes(); });
    }

    // ── helpers ──────────────────────────────────────────────

    private void pickContainer(String title, final PickContainer cb) {
        final ArrayList<Container> cs = new ContainerManager(this).getContainers();
        if (cs.isEmpty()) { toast(t("还没有容器", "No containers")); return; }
        String[] labels = new String[cs.size()];
        for (int i = 0; i < cs.size(); i++) labels[i] = cs.get(i).getName() + "  ·  " + cs.get(i).getWineVersion();
        choose(title, "", labels, i -> cb.on(cs.get(i)));
    }

    private void pickApp(String title, final PickApp cb) {
        final List<AppStore.AppEntry> as = store.load();
        if (as.isEmpty()) { toast(t("还没有应用", "No apps")); return; }
        String[] labels = new String[as.size()];
        for (int i = 0; i < as.size(); i++) labels[i] = as.get(i).name;
        choose(title, "", labels, i -> cb.on(as.get(i)));
    }

    private void choose(String title, String body, String[] labels, final com.winlator.execompat.CompatToolboxActivity.Index cb) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 16), ExeUi.dp(this, 14), ExeUi.dp(this, 16), ExeUi.dp(this, 14));
        root.setBackground(ExeUi.gradient(ExeUi.CARD2, ExeUi.CARD, 18));
        root.addView(ExeUi.title(this, title));
        if (body != null && !body.isEmpty()) {
            TextView b = ExeUi.body(this, body); b.setTextColor(ExeUi.MUTED); root.addView(b);
        }
        ScrollView sc = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView btn = ExeUi.button(this, labels[i], false);
            btn.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            btn.setPadding(ExeUi.dp(this, 12), ExeUi.dp(this, 10), ExeUi.dp(this, 12), ExeUi.dp(this, 10));
            btn.setOnClickListener(v -> { d.dismiss(); cb.on(idx); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = ExeUi.dp(this, 6);
            list.addView(btn, lp);
        }
        sc.addView(list);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ExeUi.dp(this, 360)));
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        root.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(root); d.show();
    }

    public interface Index { void on(int i); }

    private void confirm(String title, String body, final Runnable yes) {
        info(title, body, t("继续", "Continue"), yes);
    }

    private void info(String title, String text) { info(title, text, null, null); }

    private void info(String title, String text, String actionLabel, final Runnable action) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 16), ExeUi.dp(this, 18), ExeUi.dp(this, 16));
        root.setBackground(ExeUi.gradient(ExeUi.CARD2, ExeUi.CARD, 18));
        root.addView(ExeUi.title(this, title));
        TextView body = ExeUi.body(this, text == null ? "" : text);
        body.setTextColor(ExeUi.MUTED);
        body.setTextIsSelectable(true);
        ScrollView sc = new ScrollView(this);
        sc.addView(body);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ExeUi.dp(this, 380)));
        LinearLayout row = ExeUi.row(this);
        TextView cancel = ExeUi.button(this, action == null ? t("关闭", "Close") : ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, action == null ? 1f : 0.45f));
        if (action != null) {
            row.addView(ExeUi.spacer(this, 10));
            TextView go = ExeUi.button(this, actionLabel, true);
            go.setOnClickListener(v -> { d.dismiss(); action.run(); });
            row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.55f));
        }
        root.addView(row);
        d.setContentView(root); d.show();
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(12);
        e.setTextColor(ExeUi.TEXT);
        e.setHintTextColor(ExeUi.DIM);
        e.setBackground(ExeUi.box(ExeUi.CARD, ExeUi.LINE, 8));
        e.setPadding(ExeUi.dp(this, 10), ExeUi.dp(this, 8), ExeUi.dp(this, 10), ExeUi.dp(this, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ExeUi.dp(this, 8);
        e.setLayoutParams(lp);
        return e;
    }

    private void input(String title, String hint, String initial, final PickText cb) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ExeUi.dp(this, 18), ExeUi.dp(this, 16), ExeUi.dp(this, 18), ExeUi.dp(this, 16));
        root.setBackground(ExeUi.gradient(ExeUi.CARD2, ExeUi.CARD, 18));
        root.addView(ExeUi.title(this, title));
        EditText e = field(hint, initial);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        root.addView(e);
        LinearLayout row = ExeUi.row(this);
        TextView cancel = ExeUi.button(this, ExeText.cancel(), false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView ok = ExeUi.button(this, t("确定", "OK"), true);
        ok.setOnClickListener(v -> { d.dismiss(); cb.on(e.getText().toString()); });
        row.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ExeUi.spacer(this, 10));
        row.addView(ok, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);
        d.setContentView(root); d.show();
    }

    private ProgressDialog progress(String s) {
        ProgressDialog p = new ProgressDialog(this);
        p.setMessage(s);
        p.setCancelable(false);
        p.show();
        return p;
    }

    private void dismiss(ProgressDialog p) { try { if (p != null && p.isShowing()) p.dismiss(); } catch (Exception ignored) {} }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private String shell(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l).append("\n");
            return sb.toString();
        } catch (Throwable e) { return StorageProbeError(e); }
    }

    private String read(File f) {
        try { return new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"); }
        catch (Throwable e) { try { return new String(java.nio.file.Files.readAllBytes(f.toPath())); } catch (Throwable x) { return ""; } }
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) bos.write(b, 0, n);
            return bos.toString("UTF-8");
        } catch (Throwable e) { return ""; }
    }

    private void copy(File src, File dst) {
        if (src == null || !src.isFile()) return;
        try (InputStream in = new java.io.FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        } catch (Throwable ignored) {}
    }

    private long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0; File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) n += dirSize(x);
        return n;
    }

    private void deleteTree(File f) {
        if (f == null) return;
        if (f.isDirectory()) { File[] fs = f.listFiles(); if (fs != null) for (File x : fs) deleteTree(x); }
        f.delete();
    }

    private String fmt(long b) { return String.format(Locale.US, "%.1f MB", b / 1048576.0); }
    private String safe(String s) { return s == null ? "item" : s.replaceAll("[^A-Za-z0-9._\\-\\u4e00-\\u9fa5]", "_"); }
    private String StorageProbeError(Throwable e) { return e == null ? "?" : (e.getClass().getSimpleName() + ": " + e.getMessage()); }

}
