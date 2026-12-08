package com.winlator.execompat;

import java.util.Locale;

public final class ExeText {
    private static final int CN = 0, TW = 1, EN = 2;

    private ExeText() {}

    private static int lang() {
        String code = Locale.getDefault().getLanguage();
        if (!code.equals("zh")) return EN;
        String country = Locale.getDefault().getCountry();
        return (country.equals("TW") || country.equals("HK") || country.equals("MO")) ? TW : CN;
    }

    public static String t(String cn, String tw, String en) {
        int l = lang();
        return l == CN ? cn : (l == TW ? tw : en);
    }

    public static String appName() { return t("EXE兼容", "EXE相容", "EXE Compat"); }
    public static String kicker() { return "LOCAL RUNTIME / WINE + BOX64"; }
    public static String subtitle() {
        return t("本机运行 Windows 程序 · 不上传、不依赖服务器",
                "本機執行 Windows 程式 · 不上傳、不依賴伺服器",
                "Run Windows apps on-device. No uploads. No servers.");
    }
    public static String tabEngine() { return t("引擎", "引擎", "ENGINE"); }
    public static String tabCompat() { return t("兼容", "相容", "COMPAT"); }
    public static String tabSettings() { return t("设置", "設定", "SETTINGS"); }

    public static String startTitle() { return t("正在启动", "正在啟動", "Starting"); }
    public static String startFailed() { return t("启动失败", "啟動失敗", "Startup failed"); }
    public static String preparing() { return t("准备运行环境…", "準備執行環境…", "Preparing runtime…"); }
    public static String stagePatches() { return t("应用系统补丁与注册表…", "套用系統修補與登錄檔…", "Applying system patches and registry…"); }
    public static String stageComponents() { return t("解压图形与音频组件…", "解壓圖形與音訊元件…", "Extracting graphics and audio components…"); }
    public static String stageXServer() { return t("启动 X 服务与 Wine…", "啟動 X 服務與 Wine…", "Starting X server and Wine…"); }
    public static String stageWindow() { return t("等待 Windows 窗口…", "等待 Windows 視窗…", "Waiting for a Windows window…"); }
    public static String stageDone() { return t("启动完成", "啟動完成", "Started"); }
    public static String retry() { return t("重试", "重試", "Retry"); }
    public static String exit() { return t("退出", "退出", "Exit"); }
    public static String timeoutMsg(String stage) {
        return t("启动超时：90 秒内没有出现可渲染的 Windows 窗口。\n最后阶段：" + stage,
                "啟動逾時：90 秒內沒有出現可轉譯的 Windows 視窗。\n最後階段：" + stage,
                "Startup timed out: no renderable Windows window within 90s.\nLast stage: " + stage);
    }
    public static String wineExitMsg(int code) {
        return t("Wine / box64 进程提前退出，状态码 " + code + (code == 139 ? "（SIGSEGV）" : ""),
                "Wine / box64 程序提前結束，狀態碼 " + code + (code == 139 ? "（SIGSEGV）" : ""),
                "Wine / box64 exited early with status " + code + (code == 139 ? " (SIGSEGV)" : ""));
    }
    public static String windowThenExit(int sec, int status) {
        return t("窗口出现过，运行 " + sec + " 秒后退出（状态 " + status + "）",
                "視窗出現過，執行 " + sec + " 秒後結束（狀態 " + status + "）",
                "A window appeared, then the process exited after " + sec + "s (status " + status + ")");
    }
    public static String suspectTitle() {
        return t("疑似原因（从日志里自动摘出的报错行）", "疑似原因（從日誌自動摘出的錯誤行）", "Likely cause (error lines pulled from the log)");
    }
    public static String runnerLogTitle() {
        return t("启动批处理日志", "啟動批次檔日誌", "Runner batch log");
    }
    public static String noSuspect() {
        return t("日志里没有明显的 err/not found/exception 行，请把完整日志发我。",
                "日誌裡沒有明顯的 err/not found/exception 行，請把完整日誌發我。",
                "No obvious err / not found / exception line in the log; please send me the full log.");
    }
    public static String downloadRemaining(String time) {
        return t("剩余 " + time, "剩餘 " + time, "ETA " + time);
    }
    public static String releaseFiles(int files, int percent) {
        return t("已释放 " + files + " 个文件 · 已完成 " + percent + "%",
                "已釋放 " + files + " 個檔案 · 已完成 " + percent + "%",
                files + " files extracted · " + percent + "%");
    }
    public static String sha256(String shortHash) {
        return t("SHA-256 · " + shortHash, "SHA-256 · " + shortHash, "SHA-256 · " + shortHash);
    }
    public static String dynarecToggle() {
        return t("Box64 dynarec", "Box64 dynarec", "Box64 dynarec");
    }
    public static String dynarecHint() {
        return t("默认开启。若启动仍报状态码 139，可关闭后重试；关闭会明显变慢，但可绕开 dynarec 崩溃。",
                "預設開啟。若啟動仍報狀態碼 139，可關閉後重試；關閉會明顯變慢，但可繞開 dynarec 崩潰。",
                "On by default. If startup still exits 139, turn it off and retry; much slower, but avoids dynarec crashes.");
    }
    public static String noProcessOutput() {
        return t("进程没有输出，可能被 box64 直接 SIGSEGV；可关闭 dynarec 后重试。",
                "程序沒有輸出，可能被 box64 直接 SIGSEGV；可關閉 dynarec 後重試。",
                "No process output; box64 may have crashed with SIGSEGV. Turn dynarec off and retry.");
    }
    public static String copyLog() {
        return t("复制日志", "複製日誌", "Copy log");
    }
    public static String logCopied() {
        return t("日志已复制", "日誌已複製", "Log copied");
    }
    public static String logSaved(String path) {
        return t("日志已复制，并保存到 " + path, "日誌已複製，並儲存到 " + path, "Log copied and saved to " + path);
    }
    public static String startupOutput() {
        return t("进程输出（末尾）", "程序輸出（末尾）", "Process output (tail)");
    }

    public static String engineTitle() { return t("兼容引擎", "相容引擎", "Compatibility engine"); }
    public static String engineReady(int n) {
        return t("已就绪 · " + n + " 个容器", "已就緒 · " + n + " 個容器", "Ready · " + n + " container" + (n == 1 ? "" : "s"));
    }
    public static String engineNoRoot() { return t("未初始化", "未初始化", "Not initialized"); }
    public static String engineNoContainer() { return t("系统文件已安装 · 尚未创建容器", "系統檔案已安裝 · 尚未建立容器", "Runtime installed · no container yet"); }
    public static String engineInitHint() {
        return t("首次初始化会解压系统文件，可能需要几分钟。", "首次初始化會解壓系統檔案，可能需要幾分鐘。", "First setup unpacks the runtime and may take a few minutes.");
    }
    public static String engineContainerHint() {
        return t("创建容器会准备 Wine 前缀，大约需要 1～3 分钟。", "建立容器會準備 Wine 前綴，大約需要 1～3 分鐘。", "Creating a container prepares a Wine prefix and takes about 1–3 minutes.");
    }
    public static String engineReadyHint() { return t("可以直接导入 EXE 并运行。", "可以直接匯入 EXE 並執行。", "You can import and run an EXE now."); }
    public static String btnInit() { return t("初始化引擎", "初始化引擎", "Initialize engine"); }
    public static String btnOpen() { return t("打开引擎", "開啟引擎", "Open engine"); }
    public static String btnCreate() { return t("创建默认容器", "建立預設容器", "Create default container"); }
    public static String btnRefresh() { return t("刷新状态", "重新整理", "Refresh"); }
    public static String btnImport() { return t("导入 Windows 程序", "匯入 Windows 程式", "Import a Windows app"); }
    public static String importHint() {
        return t("只复制到本机，不上传；支持单文件、文件夹、ZIP/7Z/TAR 和 MSI。",
                "只複製到本機，不上傳；支援單檔、資料夾、ZIP/7Z/TAR 和 MSI。",
                "Copied locally only. Supports a single file, folder, ZIP/7Z/TAR and MSI.");
    }
    public static String importedTitle(int n) { return t("已导入 " + n + " 个", "已匯入 " + n + " 個", "Imported (" + n + ")"); }
    public static String emptyApps() { return t("还没有导入 EXE。先选一个 Windows 程序试试。", "還沒有匯入 EXE。先選一個 Windows 程式試試。", "No EXE imported yet. Pick a Windows app to begin."); }
    public static String run() { return t("运行", "執行", "RUN"); }
    public static String remove() { return t("删除", "刪除", "DELETE"); }
    public static String detail() { return t("详情", "詳情", "DETAILS"); }
    public static String importedAt() { return t("导入时间", "匯入時間", "Imported"); }
    public static String fileSize() { return t("文件大小", "檔案大小", "Size"); }

    public static String compatTitle() { return t("兼容范围", "相容範圍", "Compatibility range"); }
    public static String compatLead() {
        return t("能否运行取决于 EXE 架构、依赖库、图形接口和 DRM。标为可适配也不代表 100% 成功。",
                "能否執行取決於 EXE 架構、依賴庫、圖形介面和 DRM。標為可適配也不代表 100% 成功。",
                "Results depend on architecture, dependencies, graphics API and DRM. \u201cSupported\u201d is not a 100% guarantee.");
    }
    public static String compatYes() { return t("可适配", "可適配", "SUPPORTED"); }
    public static String compatMaybe() { return t("有限适配", "有限適配", "LIMITED"); }
    public static String compatNo() { return t("不可适配", "不可適配", "NOT SUPPORTED"); }

    public static String[] yesList() {
        int l = lang();
        if (l == CN) return new String[]{
                "32/64 位 Win32 桌面工具、离线软件、便携版绿色程序",
                "视觉小说、Galgame、无 DRM 的 2D 游戏",
                "DirectX 9/10/11 的轻量 2D/3D 程序",
                "老版本办公、阅读、图片、压缩、转换工具",
                "不依赖内核驱动的行业小工具、计算器、字典",
                "少量 .NET Framework 工具（可配 Wine Mono，成功率中等）"
        };
        if (l == TW) return new String[]{
                "32/64 位 Win32 桌面工具、離線軟體、可攜版綠色程式",
                "視覺小說、Galgame、無 DRM 的 2D 遊戲",
                "DirectX 9/10/11 的輕量 2D/3D 程式",
                "舊版辦公、閱讀、圖片、壓縮、轉換工具",
                "不依賴核心驅動的行業小工具、計算機、字典",
                "少量 .NET Framework 工具（可配 Wine Mono，成功率中等）"
        };
        return new String[]{
                "32/64-bit Win32 desktop tools, offline and portable apps",
                "Visual novels, galgames and DRM-free 2D games",
                "Light 2D/3D apps using DirectX 9/10/11",
                "Older office, reader, image, archive and converter tools",
                "Small utilities that do not need kernel drivers",
                "A few .NET Framework tools with Wine Mono (medium success rate)"
        };
    }

    public static String[] maybeList() {
        int l = lang();
        if (l == CN) return new String[]{
                "DirectX 12 程序（走 VKD3D，稳定性和帧率看设备）",
                "Unity / Unreal 的轻量项目，需降低分辨率和画质",
                "依赖 IE、WebView2 或旧版浏览器内核的程序",
                "复杂安装器、多进程启动器、自动更新组件",
                "高分辨率 3D、重负载游戏和中大型商业游戏",
                "需要特定字体、编解码器或外部插件的程序"
        };
        if (l == TW) return new String[]{
                "DirectX 12 程式（走 VKD3D，穩定性和幀率看裝置）",
                "Unity / Unreal 的輕量專案，需降低解析度和畫質",
                "依賴 IE、WebView2 或舊版瀏覽器核心的程式",
                "複雜安裝器、多程序啟動器、自動更新元件",
                "高解析度 3D、重負載遊戲和中大型商業遊戲",
                "需要特定字型、編解碼器或外部外掛的程式"
        };
        return new String[]{
                "DirectX 12 apps via VKD3D; stability and FPS depend on the device",
                "Lightweight Unity / Unreal projects at reduced resolution and quality",
                "Apps depending on IE, WebView2 or legacy browser engines",
                "Complex installers, multi-process launchers and auto-updaters",
                "High-resolution 3D, heavy games and mid/large commercial titles",
                "Apps needing specific fonts, codecs or external plugins"
        };
    }

    public static String[] noList() {
        int l = lang();
        if (l == CN) return new String[]{
                "内核驱动、杀毒、防火墙、系统服务、注册表底层工具",
                "带反作弊的在线游戏：EAC、BattlEye、Vanguard 等",
                "硬件加密狗、Denuvo/SecuROM/StarForce 等 DRM",
                "UWP / Microsoft Store 应用、Windows 系统组件",
                "16 位 DOS 程序、非 PE 程序、ARM64 原生 Windows 程序",
                "依赖 Hyper-V、WSL、VMware、CUDA/ROCm 的程序",
                "需要 macOS/Linux 环境或专用硬件的程序"
        };
        if (l == TW) return new String[]{
                "核心驅動、防毒、防火牆、系統服務、登錄檔底層工具",
                "帶反作弊的線上遊戲：EAC、BattlEye、Vanguard 等",
                "硬體加密鎖、Denuvo/SecuROM/StarForce 等 DRM",
                "UWP / Microsoft Store 應用、Windows 系統元件",
                "16 位元 DOS 程式、非 PE 程式、ARM64 原生 Windows 程式",
                "依賴 Hyper-V、WSL、VMware、CUDA/ROCm 的程式",
                "需要 macOS/Linux 環境或專用硬體的程式"
        };
        return new String[]{
                "Kernel drivers, antivirus, firewalls, system services and low-level registry tools",
                "Online games with EAC, BattlEye, Vanguard or similar anti-cheat",
                "Hardware dongles and Denuvo/SecuROM/StarForce DRM",
                "UWP / Microsoft Store apps and Windows system components",
                "16-bit DOS, non-PE and ARM64-native Windows apps",
                "Apps requiring Hyper-V, WSL, VMware, CUDA or ROCm",
                "Apps requiring macOS/Linux or dedicated hardware"
        };
    }

    public static String settingsTitle() { return t("显示设置", "顯示設定", "Display settings"); }
    public static String iconToggle() { return t("在桌面显示图标", "在桌面顯示圖示", "Show launcher icon"); }
    public static String iconHint() {
        return t("关闭时不在桌面显示图标，可从主软件插件页打开。默认关闭。",
                "關閉時不在桌面顯示圖示，可從主軟體外掛頁開啟。預設關閉。",
                "When off, no launcher icon is shown. Open it from the main app. Off by default.");
    }
    public static String bgToggle() { return t("后台显示", "後台顯示", "Background display"); }
    public static String bgHint() {
        return t("开启后通知栏常驻，方便切回；默认关闭。",
                "開啟後通知列常駐，方便切回；預設關閉。",
                "Keeps a status notification so you can switch back. Off by default.");
    }
    public static String projectTitle() { return t("工程信息", "工程資訊", "Project info"); }
    public static String engineLine() { return t("运行时：Wine + Box64 + DXVK / VKD3D", "執行環境：Wine + Box64 + DXVK / VKD3D", "Runtime: Wine + Box64 + DXVK / VKD3D"); }
    public static String engineVersion() { return t("引擎：Winlator 11.2 本地改造版", "引擎：Winlator 11.2 本機改造版", "Engine: Winlator 11.2, local build"); }
    public static String licenseLine() { return t("许可：GPL-3.0 / LGPL / MIT / zlib", "許可：GPL-3.0 / LGPL / MIT / zlib", "Licenses: GPL-3.0 / LGPL / MIT / zlib"); }
    public static String sourceLine() { return t("开源组件来源：github.com/brunodev85/winlator", "開源元件來源：github.com/brunodev85/winlator", "Open-source components: github.com/brunodev85/winlator"); }
    public static String resetApps() { return t("清空导入记录", "清空匯入記錄", "Clear imported list"); }
    public static String resetAppsHint() { return t("只删除本插件保存的副本和记录，不删除容器里的文件。", "只刪除本外掛保存的副本和記錄，不刪除容器裡的檔案。", "Removes local copies and records; container files are kept."); }

    public static String ok() { return t("确定", "確定", "OK"); }
    public static String cancel() { return t("取消", "取消", "CANCEL"); }
    public static String warning() { return t("兼容性警告", "相容性警告", "Compatibility warning"); }
    public static String runAnyway() { return t("仍然尝试", "仍然嘗試", "TRY ANYWAY"); }
    public static String deleteTitle() { return t("删除这个程序？", "刪除這個程式？", "Delete this app?"); }
    public static String deleteHint() { return t("将删除本插件保存的副本，容器里的文件不受影响。", "將刪除本插件保存的副本，容器裡的檔案不受影響。", "The local copy will be deleted. Container files are not affected."); }
    public static String needRoot() { return t("请先初始化兼容引擎。", "請先初始化相容引擎。", "Initialize the compatibility engine first."); }
    public static String creating() { return t("正在创建默认容器…", "正在建立預設容器…", "Creating the default container…"); }
    public static String importing() { return t("正在导入并检测…", "正在匯入並檢測…", "Importing and inspecting…"); }
    public static String launchFailed() { return t("启动失败：", "啟動失敗：", "Launch failed: "); }
    public static String importFailed() { return t("导入失败：", "匯入失敗：", "Import failed: "); }
    public static String notExe() {
        return t("请选择支持的启动文件：EXE / MSI / BAT / CMD / LNK / SCR / CPL / JAR / PY / PYW / COM / SWF / AIR / VBS / JS / WSF / HTA / PS1。",
                "請選擇支援的啟動檔案：EXE / MSI / BAT / CMD / LNK / SCR / CPL / JAR / PY / PYW / COM / SWF / AIR / VBS / JS / WSF / HTA / PS1。",
                "Choose a supported launch file: EXE / MSI / BAT / CMD / LNK / SCR / CPL / JAR / PY / PYW / COM / SWF / AIR / VBS / JS / WSF / HTA / PS1.");
    }


    public static String selectModeTitle() { return t("选择导入方式", "選擇匯入方式", "Choose import mode"); }
    public static String selectModeHint() { return t("带附属文件的软件优先用文件夹或 ZIP；只选一个 exe 可能缺 DLL 和资源。",
            "帶附屬檔案的軟體優先使用資料夾或 ZIP；只選一個 exe 可能缺 DLL 和資源。",
            "For apps with companion files use Folder or ZIP; a single EXE may miss DLLs and assets."); }
    public static String modeSingle() { return t("单文件", "單檔", "Single file"); }
    public static String modeSingleHint() { return t("EXE、BAT、JAR、PY 等一个启动文件", "EXE、BAT、JAR、PY 等一個啟動檔案", "One EXE, BAT, JAR, PY or similar file"); }
    public static String modeFolder() { return t("文件夹", "資料夾", "Folder"); }
    public static String modeFolderHint() { return t("整个软件目录，保留 DLL、资源、配置", "整個軟體目錄，保留 DLL、資源、設定", "Whole app folder, keeping DLLs, assets and config"); }
    public static String modeZip() { return t("ZIP / 7Z / TAR 压缩包", "ZIP / 7Z / TAR 壓縮包", "ZIP / 7Z / TAR archive"); }
    public static String modeZipHint() { return t("解压后手动选择启动文件，保留目录结构；支持 ZIP、7Z、TAR、TAR.GZ、GZ", "解壓後手動選擇啟動檔案，保留目錄結構；支援 ZIP、7Z、TAR、TAR.GZ、GZ", "Extract, then choose the launch file; supports ZIP, 7Z, TAR, TAR.GZ and GZ"); }
    public static String modeMsiHint() { return t("MSI 安装包，交给 msiexec", "MSI 安裝包，交給 msiexec", "MSI installer via msiexec"); }
    public static String chooseFile() { return t("选择单文件", "選擇單檔", "Choose a single file"); }
    public static String chooseFolder() { return t("选择软件文件夹", "選擇軟體資料夾", "Choose the app folder"); }
    public static String chooseZip() { return t("选择 ZIP", "選擇 ZIP", "Choose a ZIP"); }
    public static String chooseMsi() { return t("选择 MSI", "選擇 MSI", "Choose an MSI"); }
    public static String unsupported() { return t("不支持这个文件", "不支援這個檔案", "Unsupported file"); }
    public static String scanning() { return t("正在扫描启动文件…", "正在掃描啟動檔案…", "Scanning launch files…"); }
    public static String noLaunchFile() { return t("没有找到可启动的文件。请确认文件夹里包含 EXE、BAT、JAR 等启动文件。",
            "沒有找到可啟動的檔案。請確認資料夾裡包含 EXE、BAT、JAR 等啟動檔案。",
            "No launch file found. Make sure the folder contains an EXE, BAT, JAR or similar file."); }
    public static String selectLaunchTitle() { return t("选择启动文件", "選擇啟動檔案", "Choose the launch file"); }
    public static String candidateCap() { return t("候选太多，只显示前 240 个；请缩小文件夹或把主程序放到更浅的目录。", "候選太多，只顯示前 240 個；請縮小資料夾或把主程式放到更淺的目錄。", "Too many candidates; only the first 240 are shown. Narrow the folder or put the main program closer to the top."); }
    public static String selectLaunchHint() { return t("这个文件夹里有多个候选，插件不会替你猜；请手动点一个主程序或启动器。",
            "這個資料夾裡有多個候選，外掛不會替你猜；請手動點一個主程式或啟動器。",
            "This package has several candidates. Pick the main program or launcher yourself."); }
    public static String copying() { return t("正在复制…", "正在複製…", "Copying…"); }
    public static String extracting() { return t("正在解压…", "正在解壓…", "Extracting…"); }
    public static String analyzing() { return t("正在检查依赖与启动方式…", "正在檢查依賴與啟動方式…", "Checking dependencies and launch mode…"); }
    public static String moving() { return t("正在移动到公共目录…", "正在移動到公共目錄…", "Moving to the public folder…"); }
    public static String moveTitle() { return t("导入成功，放在哪里？", "匯入成功，放在哪裡？", "Imported. Where should it go?"); }
    public static String moveBody() { return t("可以移动到 FurryGameHub/EXE兼容，插件会在里面为这个软件单独建一个文件夹，避免和其他软件串文件；也可以留在插件私有目录。",
            "可以移動到 FurryGameHub/EXE相容，外掛會在裡面為這個軟體單獨建立一個資料夾，避免和其他軟體串檔案；也可以留在外掛私有目錄。",
            "Move it to FurryGameHub/EXE Compat, where the plugin creates a separate folder for this app to avoid file conflicts. Or keep it in the plugin private folder."); }
    public static String moveToPublic() { return t("移动到公共目录", "移動到公共目錄", "MOVE TO PUBLIC"); }
    public static String keepLocal() { return t("留在原地", "留在原地", "KEEP HERE"); }
    public static String publicLabel() { return t("公共目录：FurryGameHub/EXE兼容", "公共目錄：FurryGameHub/EXE相容", "Public folder: FurryGameHub/EXE Compat"); }
    public static String storageDenied() { return t("没有存储权限，不能写入公共目录；已保留在插件私有目录。",
            "沒有儲存權限，不能寫入公共目錄；已保留在外掛私有目錄。",
            "No storage permission, so the public folder cannot be written. It stays in the plugin private folder."); }
    public static String moveFailed() { return t("移动失败，已保留在插件私有目录：", "移動失敗，已保留在外掛私有目錄：", "Move failed; kept in the plugin private folder: "); }
    public static String needsFiles() { return t("依赖同目录文件", "依賴同目錄檔案", "Needs companion files"); }
    public static String standalone() { return t("独立单文件", "獨立單檔", "Standalone"); }
    public static String needsFilesWarn() { return t("检测到这个程序依赖同目录的 DLL、资源或配置，但当前是单文件导入；缺少这些文件可能启动失败。建议改用文件夹或 ZIP 重新导入。",
            "檢測到這個程式依賴同目錄的 DLL、資源或設定，但目前是單檔匯入；缺少這些檔案可能啟動失敗。建議改用資料夾或 ZIP 重新匯入。",
            "This program appears to need DLLs, assets or config next to it, but it was imported as a single file. It may fail. Re-import the folder or ZIP instead."); }
    public static String launchFileLabel() { return t("启动文件：", "啟動檔案：", "Launch file: "); }
    public static String modeLabel() { return t("导入方式：", "匯入方式：", "Import mode: "); }
    public static String locationLabel() { return t("存储位置：", "儲存位置：", "Location: "); }
    public static String publicLocation() { return t("公共目录", "公共目錄", "Public folder"); }
    public static String localLocation() { return t("插件私有目录", "外掛私有目錄", "Plugin private folder"); }
    public static String depLabel() { return t("依赖判断：", "依賴判斷：", "Dependencies: "); }
    public static String runnerLabel() { return t("启动器：", "啟動器：", "Runner: "); }
    public static String openFolder() { return t("打开所在文件夹", "開啟所在資料夾", "Open containing folder"); }
    public static String noFolderApp() { return t("当前系统没有可用的文件管理器。", "目前系統沒有可用的檔案管理器。", "No file manager is available."); }
    public static String advanced() { return t("高级启动", "進階啟動", "ADVANCED LAUNCH"); }
    public static String modeName(String mode) {
        if ("folder".equals(mode)) return modeFolder();
        if ("zip".equals(mode)) return modeZip();
        if ("msi".equals(mode)) return "MSI";
        return modeSingle();
    }

    public static String verdict(int v) {
        return v == 0 ? compatYes() : (v == 1 ? compatMaybe() : compatNo());
    }

    public static String cancelled() { return t("已取消，未完成的副本已清理。", "已取消，未完成的副本已清理。", "Cancelled; incomplete copies were cleaned up."); }
    public static String search() { return t("搜索", "搜尋", "Search"); }
    public static String searchTitle() { return t("搜索 / 筛选", "搜尋 / 篩選", "Search / filter"); }
    public static String searchHint() { return t("名称、启动文件、架构、判定…", "名稱、啟動檔案、架構、判定…", "Name, launch file, arch, verdict…"); }
    public static String clear() { return t("清空", "清空", "Clear"); }
    public static String noSearchResult() { return t("没有匹配的程序。换个关键词或切回“全部”。", "沒有符合的程式。換個關鍵字或切回「全部」。", "No matching app. Try another keyword or switch back to All."); }
    public static String filterAll() { return t("全部", "全部", "ALL"); }
    public static String filterGood() { return t("可适配", "可適配", "OK"); }
    public static String filterMaybe() { return t("有限", "有限", "LIMITED"); }
    public static String filterNo() { return t("不可", "不可", "NO"); }
    public static String appSettings() { return t("设置", "設定", "EDIT"); }
    public static String appSettingsTitle() { return t("应用设置", "應用程式設定", "App profile"); }
    public static String appSettingsHint() { return t("参数、工作目录、环境变量、屏幕尺寸、DX wrapper 和 Box64 preset 会写入该应用专属快捷方式，不影响其他应用；改名只影响列表显示。", "參數、工作目錄、環境變數、螢幕尺寸、DX wrapper 和 Box64 preset 會寫入該應用專屬捷徑，不影響其他應用；改名只影響列表顯示。", "Args, working directory, env vars, screen size, DX wrapper and Box64 preset are written into this app's own shortcut and do not affect other apps; renaming only changes the list label."); }
    public static String screenSizeInvalid() { return t("屏幕尺寸格式应为 宽x高，例如 1280x720", "螢幕尺寸格式應為 寬x高，例如 1280x720", "Screen size must be WIDTHxHEIGHT, e.g. 1280x720"); }
    public static String screenSizeHint() { return t("屏幕尺寸，留空沿用容器；例如 1280x720", "螢幕尺寸，留空沿用容器；例如 1280x720", "Screen size, blank to inherit the container; e.g. 1280x720"); }
    public static String dxWrapperHint() { return t("DX wrapper，留空沿用容器；例如 wine / dxvk / vkd3d", "DX wrapper，留空沿用容器；例如 wine / dxvk / vkd3d", "DX wrapper, blank to inherit; e.g. wine / dxvk / vkd3d"); }
    public static String box64Hint() { return t("Box64 preset，留空沿用容器；例如 performance / compatibility", "Box64 preset，留空沿用容器；例如 performance / compatibility", "Box64 preset, blank to inherit; e.g. performance / compatibility"); }
    public static String nameHint() { return t("显示名称", "顯示名稱", "Display name"); }
    public static String argsHint() { return t("启动参数，例如 -windowed -nologo", "啟動參數，例如 -windowed -nologo", "Launch arguments, e.g. -windowed -nologo"); }
    public static String cwdHint() { return t("工作目录：包内相对路径或 C:\\路径（留空为包根目录）", "工作目錄：包內相對路徑或 C:\\路徑（留空為包根目錄）", "Working directory: relative path or C:\\path (blank = package root)"); }
    public static String envHint() { return t("环境变量，每行 KEY=VALUE", "環境變數，每行 KEY=VALUE", "Env vars, one KEY=VALUE per line"); }
    public static String containerLabel() { return t("容器：", "容器：", "Container: "); }
    public static String autoContainer() { return t("自动选择 / 首次运行时询问", "自動選擇 / 首次執行時詢問", "Auto / ask on first run"); }
    public static String save() { return t("保存", "儲存", "SAVE"); }
    public static String saved() { return t("已保存；下次运行会重新准备启动器。", "已儲存；下次執行會重新準備啟動器。", "Saved. The runner will be prepared on next launch."); }
    public static String duplicateTitle() { return t("发现相同文件", "發現相同檔案", "Duplicate detected"); }
    public static String duplicateBody() { return t("已有相同 SHA-256 的程序，是否用新导入替换旧记录？旧副本和容器副本会删除。", "已有相同 SHA-256 的程式，是否用新匯入替換舊記錄？舊副本和容器副本會刪除。", "An app with the same SHA-256 exists. Replace the old record? Its local and container copies will be deleted."); }
    public static String replace() { return t("替换", "替換", "Replace"); }
    public static String keepBoth() { return t("保留两份", "保留兩份", "Keep both"); }
    public static String rootUpdateHint() { return t("系统文件版本过旧，需要重新初始化引擎后再运行。", "系統檔案版本過舊，需要重新初始化引擎後再執行。", "The runtime is outdated. Re-initialize the engine before running."); }
    public static String selectContainerTitle() { return t("选择容器", "選擇容器", "Choose a container"); }
    public static String selectContainerHint() { return t("这个程序还没有绑定容器。选择后会把容器 ID 记住，下次直接使用。", "這個程式還沒有綁定容器。選擇後會把容器 ID 記住，下次直接使用。", "This app has no container yet. Pick one and the ID will be remembered."); }

    public static String securityTitle() { return t("运行 Windows 程序的风险", "執行 Windows 程式的風險", "Running Windows binaries"); }
    public static String securityBody() { return t("Wine/Box64 会执行任意 Windows 二进制，程序仍可访问网络和容器内文件。只导入你信任的软件；不要在容器里保存隐私文件。插件不做云沙箱，也不承诺杀毒。",
            "Wine/Box64 會執行任意 Windows 二進位，程式仍可存取網路和容器內檔案。只匯入你信任的軟體；不要在容器裡保存隱私檔案。此外掛不做雲端沙箱，也不承諾防毒。",
            "Wine/Box64 runs arbitrary Windows binaries, and apps can still access the network and container files. Import only software you trust; do not keep private files in the container. This plugin is not a cloud sandbox or antivirus."); }

    public static String candidateSearch() { return t("搜索候选启动文件…", "搜尋候選啟動檔…", "Search launch files…"); }
    public static String candidateCount(int total, int page, int pages) {
        return t("共 " + total + " 个候选 · 第 " + page + "/" + pages + " 页",
                "共 " + total + " 個候選 · 第 " + page + "/" + pages + " 頁",
                total + " candidates · page " + page + "/" + pages);
    }
    public static String prev() { return t("上一页", "上一頁", "PREV"); }
    public static String next() { return t("下一页", "下一頁", "NEXT"); }

    public static String batchDone() { return t("批量导入完成", "批次匯入完成", "Batch import complete"); }
    public static String batchDoneBody(int n) { return t("已导入 " + n + " 个单文件，全部留在插件私有目录；可稍后逐个移动或设置。",
            "已匯入 " + n + " 個單檔，全部留在外掛私有目錄；可稍後逐個移動或設定。",
            n + " single files imported and kept in the plugin private folder; move or configure them later."); }

    public static String publicTitle() { return t("公共目录", "公共目錄", "Public folder"); }
    public static String publicDefaultHint() { return t("当前使用旧版直接路径 FurryGameHub/EXE兼容；Android 11+ 可能被系统拦截，建议在设置里选一棵 SAF 目录树。",
            "目前使用舊版直接路徑 FurryGameHub/EXE相容；Android 11+ 可能被系統攔截，建議在設定裡選一棵 SAF 目錄樹。",
            "Currently using the legacy raw path FurryGameHub/EXE Compat; Android 11+ may block it. Pick a SAF tree in Settings."); }
    public static String publicSelected(String uri) { return t("已选择 SAF 公共根：", "已選擇 SAF 公共根：", "SAF public root: ") + uri; }
    public static String selectPublic() { return t("选择公共目录", "選擇公共目錄", "Choose public folder"); }
    public static String batchMovePublic() { return t("全部移到公共目录", "全部移到公共目錄", "Move all to public folder"); }
    public static String batchRestore() { return t("全部恢复到本地", "全部恢復到本機", "Restore all to local"); }
    public static String scanContainer() { return t("扫描容器已安装程序", "掃描容器已安裝程式", "Scan installed programs in container"); }
    public static String scanContainerHint() { return t("从容器 drive_c 的 Program Files 里查找 EXE，直接登记为应用，不复制文件。", "從容器 drive_c 的 Program Files 裡尋找 EXE，直接登記為應用，不複製檔案。", "Find EXEs under the container drive_c Program Files and register them without copying."); }
    public static String scanEmpty() { return t("没有找到可登记的 EXE", "沒有找到可登記的 EXE", "No registerable EXE found"); }
    public static String scanAddAll() { return t("全部添加", "全部新增", "Add all"); }
    public static String cleanContainerCache() { return t("清理容器副本缓存", "清理容器副本快取", "Clean container copies"); }
    public static String defaultPublic() { return t("用默认路径", "用預設路徑", "Use default path"); }
    public static String publicSaved() { return t("公共目录已保存，移动时会按 App 建子目录。", "公共目錄已儲存，移動時會按 App 建立子目錄。", "Public folder saved; each app gets its own sub-folder."); }
    public static String publicPickFail() { return t("无法保存这棵目录树的权限，请重新选择。", "無法儲存這棵目錄樹的權限，請重新選擇。", "Cannot persist this tree permission; choose it again."); }
    public static String restoring() { return t("正在从公共目录恢复本地副本…", "正在從公共目錄恢復本機副本…", "Restoring local copy from the public folder…"); }
    public static String publicRestoreFail() { return t("公共副本恢复失败：", "公共副本恢復失敗：", "Failed to restore the public copy: "); }

    public static String floatingTitle() { return t("EXE兼容 悬浮球", "EXE相容 懸浮球", "EXE Compat orb"); }
    public static String shortcutCreateFailed() { return t("专属快捷方式写入失败：", "專屬捷徑寫入失敗：", "Failed to write app shortcut: "); }
    public static String pendingTitle() { return t("恢复上次导入", "恢復上次匯入", "Resume unfinished import"); }
    public static String pendingBody(int n) { return t("检测到 " + n + " 个上次未完成的导入；源文件仍可读时会按队列逐个重试。", "偵測到 " + n + " 個上次未完成的匯入；來源檔仍可讀時會按佇列逐個重試。", n + " unfinished import(s) found; retry one by one if the source is still readable."); }
    public static String pendingRetry() { return t("继续导入", "繼續匯入", "Retry"); }
    public static String pendingClear() { return t("清除记录", "清除記錄", "Discard"); }

    public static String packageMissing() { return t("应用记录不存在，可能已被移除", "應用記錄不存在，可能已被移除", "The app record is missing and may have been removed"); }
    public static String shortcut() { return t("快捷方式", "捷徑", "Shortcut"); }
    public static String shortcutUnsupported() { return t("桌面不支持固定快捷方式，可长按桌面手动添加", "桌面不支援固定捷徑，可長按桌面手動新增", "Home screen does not support pinning; add it manually by long-pressing the home screen"); }
    public static String shortcutRequested() { return t("已请求添加桌面快捷方式", "已請求新增桌面捷徑", "Shortcut request sent to the home screen"); }
    public static String sortRecent() { return t("最近", "最近", "Recent"); }
    public static String sortName() { return t("名称", "名稱", "Name"); }
    public static String sortSize() { return t("大小", "大小", "Size"); }

    public static String floatingIdle() { return t("后台待命；点球展开导入、游戏和快捷入口。", "背景待命；點球展開匯入、遊戲和快捷入口。", "Standing by in background; tap the orb for imports, games and shortcuts."); }
    public static String floatingImporting() { return t("正在导入", "正在匯入", "Importing"); }
    public static String floatingWorking() { return t("正在处理…", "正在處理…", "Working…"); }
    public static String floatingGame() { return t("游戏运行中", "遊戲執行中", "Game running"); }
    public static String floatingGameHint() { return t("游戏已在后台，点“返回游戏”继续。", "遊戲已在背景，點「返回遊戲」繼續。", "The game is in the background; tap Back to game to continue."); }
    public static String floatingOpen() { return t("打开插件", "開啟外掛", "Open plugin"); }
    public static String floatingBackGame() { return t("返回游戏", "返回遊戲", "Back to game"); }
    public static String floatingCancelImport() { return t("取消导入", "取消匯入", "Cancel import"); }
    public static String floatingCancelling() { return t("已请求取消，当前步骤结束后停止。", "已請求取消，目前步驟結束後停止。", "Cancellation requested; it stops after the current step."); }
    public static String floatingClose() { return t("关闭小球", "關閉小球", "Close orb"); }
    public static String floatingHint() { return t("拖动小球可吸附到屏幕左右边缘；长按球不会关闭。", "拖動小球可吸附到螢幕左右邊緣；長按球不會關閉。", "Drag the orb to snap to the left or right edge; long-press does not close it."); }
    public static String floatingOpenFail() { return t("打不开目标页面", "打不開目標頁面", "Cannot open the target screen"); }
    public static String floatingToggle() { return t("悬浮球", "懸浮球", "Floating orb"); }
    public static String floatingToggleHint() { return t("切到后台时显示小球；点开可看导入进度、游戏状态，或返回插件。", "切到背景時顯示小球；點開可看匯入進度、遊戲狀態，或返回外掛。", "Show an orb in the background for import progress, game status and quick return."); }
    public static String floatingGrant() { return t("开启悬浮窗权限", "開啟懸浮窗權限", "Allow overlay"); }
    public static String floatingPermissionHint() { return t("悬浮球需要“显示在其他应用上层”权限；授权后切到后台才会出现。", "懸浮球需要「顯示在其他應用上層」權限；授權後切到背景才會出現。", "The orb needs the “display over other apps” permission; it appears only after you grant it and leave the plugin."); }
    public static String floatingPermissionDenied() { return t("没有悬浮窗权限，小球不会显示。", "沒有懸浮窗權限，小球不會顯示。", "Overlay permission is missing, so the orb will not appear."); }

    public static String floatingImport() { return t("导入", "匯入", "Import"); }
    public static String floatingSettings() { return t("设置", "設定", "Settings"); }
    public static String floatingExport() { return t("导出记录", "匯出記錄", "Export records"); }
    public static String exportTitle() { return t("导出应用记录", "匯出應用記錄", "Export app records"); }
    public static String exportEmpty() { return t("还没有应用记录，先导入一个程序。", "還沒有應用記錄，先匯入一個程式。", "No app records yet; import a program first."); }
    public static String exportFailed() { return t("导出失败：", "匯出失敗：", "Export failed: "); }
}
