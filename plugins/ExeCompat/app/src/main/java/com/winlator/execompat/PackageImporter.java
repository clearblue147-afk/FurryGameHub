package com.winlator.execompat;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import android.provider.OpenableColumns;

import androidx.documentfile.provider.DocumentFile;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 负责复制、解压、扫描启动文件、依赖判断和公共目录移动。 */
public final class PackageImporter {
    public interface Progress {
        /** percent < 0 表示不确定进度。 */
        void on(int percent, String message);
        default void onBytes(long done, long total, String message) {}
        default boolean isCancelled() { return false; }
    }

    public static final class CancelledException extends Exception {
        public CancelledException() { super("cancelled"); }
    }

    public static final class Imported {
        public File root;
        public String displayName;
        public String mode;
        public String sourceUri;
    }

    public static final class Analysis {
        public String kind = "";
        public String arch = "?";
        public int verdict = PeInspector.OK;
        public String reason = "";
        public boolean needsFiles;
        public String depNote = "";
        public String fileVersion = "";
        public String company = "";
        public boolean signed;
        public int authState = Authenticode.NONE;
        public String authDetail = "";
        public String targetPath = "";
        public String iconPath = "";
        public long size;
    }

    private static void check(Progress p) throws CancelledException {
        if (p != null && p.isCancelled()) throw new CancelledException();
    }

    public static void requireSpace(File dir, long needed) throws Exception {
        if (dir == null) return;
        File parent = dir.isDirectory() ? dir : dir.getParentFile();
        if (parent == null) return;
        if (!parent.isDirectory() && !parent.mkdirs()) throw new Exception("无法创建目录：" + parent);
        StatFs stat = new StatFs(parent.getAbsolutePath());
        long available = stat.getAvailableBytes();
        long reserve = 32L * 1024 * 1024;
        if (needed + reserve > available) {
            throw new Exception(ExeText.t("存储空间不足：需要约 " + mb(needed) + "，可用 " + mb(available),
                    "儲存空間不足：需要約 " + mb(needed) + "，可用 " + mb(available),
                    "Not enough space: need about " + mb(needed) + ", available " + mb(available)));
        }
    }

    private static String mb(long bytes) {
        return String.format(java.util.Locale.ENGLISH, "%.1f MB", bytes / 1048576f);
    }

    public static String sha256(File f) throws Exception {
        if (f == null || !f.isFile()) return "";
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[256 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    public static boolean isArchive(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(java.util.Locale.ENGLISH);
        return n.endsWith(".zip") || n.endsWith(".7z") || n.endsWith(".rar")
                || n.endsWith(".tar") || n.endsWith(".tgz") || n.endsWith(".tar.gz")
                || n.endsWith(".gzip") || n.endsWith(".gz")
                || n.endsWith(".cab") || n.endsWith(".msu")
                || n.endsWith(".msix") || n.endsWith(".msixbundle")
                || n.endsWith(".appx") || n.endsWith(".appxbundle");
    }

    private static Context appContext;

    private PackageImporter() {}

    private static void remember(Context context) {
        if (context != null) appContext = context.getApplicationContext();
    }

    public static Imported single(Context context, Uri uri, String fileName, Progress p) throws Exception {
        remember(context);
        String base = baseName(fileName, "WindowsApp");
        String stamp = sourceStamp(context, uri, "single");
        File root = resumableDir(context.getExternalFilesDir(null), "imports", base, stamp);
        if (!root.isDirectory() && !root.mkdirs()) throw new Exception("无法创建导入目录");
        try {
            writeStamp(root, stamp);
            File out = new File(root, safeFileName(fileName));
            requireSpace(out, querySize(context.getContentResolver(), uri));
            copyUri(context.getContentResolver(), uri, out, p);
            Imported im = new Imported();
            im.root = root;
            im.displayName = base;
            im.mode = "single";
            return im;
        }
        catch (Exception ex) {
            boolean partial = false;
            File[] fs = root.listFiles();
            if (fs != null) for (File f : fs) if (f.getName().endsWith(".part")) partial = true;
            if (!partial) deleteRecursive(root);
            throw ex;
        }
    }

    public static Imported msi(Context context, Uri uri, String fileName, Progress p) throws Exception {
        Imported im = single(context, uri, fileName, p);
        im.mode = "msi";
        return im;
    }

    public static Imported tree(Context context, Uri treeUri, String fallbackName, Progress p) throws Exception {
        remember(context);
        DocumentFile tree = DocumentFile.fromTreeUri(context, treeUri);
        if (tree == null || !tree.isDirectory()) throw new Exception("无法读取所选文件夹");
        String name = tree.getName();
        if (name == null || name.isEmpty()) name = fallbackName;
        String stamp = sourceStamp(context, treeUri, "folder");
        File root = resumableDir(context.getExternalFilesDir(null), "imports", baseName(name, "Folder"), stamp);
        if (!root.isDirectory() && !root.mkdirs()) throw new Exception("无法创建导入目录");
        writeStamp(root, stamp);
        File marker = new File(root, ".folder.part");
        try { if (!marker.exists()) marker.createNewFile(); } catch (Exception ignoredException0) { Logs.ignore(ignoredException0); }

        p.on(-1, ExeText.t("正在统计文件…", "正在統計檔案…", "Counting files…"));
        long[] total = new long[]{0};
        countDocument(tree, total, 0);
        if (total[0] <= 0) total[0] = 1;
        try {
            requireSpace(root, total[0]);
            long[] done = new long[]{0};
            copyDocument(tree, root, total[0], done, context.getContentResolver(), p);
            marker.delete();
            Imported im = new Imported();
            im.root = root;
            im.displayName = baseName(name, "Folder");
            im.mode = "folder";
            return im;
        }
        catch (Exception ex) {
            // 保留含 .part / .folder.part 的目录，下次选择同一文件夹可续传。
            throw ex;
        }
    }

    public static Imported zip(Context context, Uri uri, String fileName, Progress p) throws Exception {
        remember(context);
        String base = baseName(fileName, "ZipApp");
        File importRoot = new File(context.getExternalFilesDir(null), "imports");
        if (!importRoot.isDirectory()) importRoot.mkdirs();
        String stamp = sourceStamp(context, uri, "zip");
        File tmp = new File(importRoot, "tmp-" + safeName(base) + "-" + shortHash(stamp) + ".pkg");
        prepareStampedFile(tmp, stamp);
        File root = null;
        boolean ok = false;
        try {
            requireSpace(tmp, querySize(context.getContentResolver(), uri));
            copyUri(context.getContentResolver(), uri, tmp, new Progress() {
                @Override public void on(int percent, String message) {
                    p.on(percent < 0 ? -1 : Math.min(35, percent * 35 / 100), message);
                }
            });
            root = uniqueDir(importRoot, base);
            if (!root.isDirectory() && !root.mkdirs()) throw new Exception("无法创建解压目录");
            requireSpace(root, Math.max(tmp.length() * 2, tmp.length() + 16L * 1024 * 1024));
            extractArchive(tmp, root, fileName, p);
            extractNestedPackages(root, p);
            Imported im = new Imported();
            im.root = root;
            im.displayName = base;
            im.mode = "zip";
            ok = true;
            return im;
        }
        catch (Exception ex) {
            if (root != null) deleteRecursive(root);
            throw ex;
        }
        finally {
            if (ok && tmp.isFile()) tmp.delete();
            if (ok) {
                File part = new File(tmp.getAbsolutePath() + ".part");
                if (part.isFile()) part.delete();
                new File(tmp.getAbsolutePath() + ".src").delete();
                new File(tmp.getAbsolutePath() + ".part.src").delete();
            }
        }
    }

    public static List<File> scanLaunchFiles(File root) {
        ArrayList<File> out = new ArrayList<>();
        if (root == null || !root.isDirectory()) return out;
        walkCandidates(root, out, 0);
        Collections.sort(out, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                int pa = LaunchKind.priority(LaunchKind.of(a.getName()));
                int pb = LaunchKind.priority(LaunchKind.of(b.getName()));
                if (pa != pb) return pa - pb;
                int da = depth(root, a);
                int db = depth(root, b);
                if (da != db) return da - db;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        return out;
    }

    public static Analysis analyze(File root, File launch, String mode) {
        Analysis a = new Analysis();
        a.kind = LaunchKind.of(launch == null ? "" : launch.getName());
        a.size = dirSize(root);

        PeInspector.Info pe = null;
        if (LaunchKind.EXE.equals(a.kind) || LaunchKind.SCR.equals(a.kind) || LaunchKind.CPL.equals(a.kind)) {
            pe = PeInspector.inspect(launch);
            a.arch = pe.arch;
            a.verdict = pe.verdict;
            a.reason = pe.reason;
            a.needsFiles = pe.needsFiles;
            a.fileVersion = pe.fileVersion;
            a.company = pe.company;
            a.signed = pe.signed;
            Authenticode.Info auth = Authenticode.verify(launch);
            a.authState = auth.state;
            a.authDetail = auth.detail;
            File icon = PeIconExtractor.save(launch, root);
            if (icon != null) a.iconPath = icon.getAbsolutePath();
        }
        else {
            a.arch = a.kind;
            a.verdict = PeInspector.OK;
            if (LaunchKind.LNK.equals(a.kind) && launch != null) {
                LnkParser.Result lnk = LnkParser.parse(launch);
                if (lnk.ok) {
                    a.targetPath = lnk.target;
                    a.depNote = ExeText.t("快捷方式目标：" + lnk.target,
                            "捷徑目標：" + lnk.target,
                            "Shortcut target: " + lnk.target);
                }
            }
            if (LaunchKind.MSI.equals(a.kind)) {
                a.reason = ExeText.t("MSI 安装包；运行时会调用 msiexec 安装到 Wine 前缀。",
                        "MSI 安裝包；執行時會呼叫 msiexec 安裝到 Wine 前綴。",
                        "MSI installer; runs through msiexec into the Wine prefix.");
            }
            else if (LaunchKind.BAT.equals(a.kind) || LaunchKind.CMD.equals(a.kind)) {
                a.reason = ExeText.t("批处理启动器；会保留同目录文件并在其目录内执行。",
                        "批次啟動器；會保留同目錄檔案並在其目錄內執行。",
                        "Batch launcher; keeps companion files and runs inside its own directory.");
            }
            else if (LaunchKind.MSIX.equals(a.kind) || LaunchKind.APPX.equals(a.kind)) {
                a.verdict = PeInspector.NO;
                a.reason = ExeText.t("MSIX/APPX 是 Windows 应用包，依赖 Windows AppModel，Wine 不能直接安装运行。",
                        "MSIX/APPX 是 Windows 應用包，依賴 Windows AppModel，Wine 不能直接安裝執行。",
                        "MSIX/APPX is a Windows app package tied to AppModel; Wine cannot install or run it directly.");
            }
            else if (LaunchKind.MSU.equals(a.kind)) {
                a.verdict = PeInspector.NO;
                a.reason = ExeText.t("MSU 是 Windows 系统更新包，不是可运行程序。",
                        "MSU 是 Windows 系統更新包，不是可執行程序。",
                        "MSU is a Windows update package, not a runnable app.");
            }
            else if (LaunchKind.CAB.equals(a.kind)) {
                a.verdict = PeInspector.NO;
                a.reason = ExeText.t("CAB 是压缩/驱动包，请解压后选择真正的启动文件。",
                        "CAB 是壓縮/驅動包，請解壓後選擇真正的啟動檔。",
                        "CAB is an archive/driver package; extract it and choose the real launcher.");
            }
            else if (LaunchKind.JAR.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("JAR 需要容器内已安装 Java/JRE；未安装时会启动失败。",
                        "JAR 需要容器內已安裝 Java/JRE；未安裝時會啟動失敗。",
                        "JAR needs Java/JRE inside the container; launch fails if it is missing.");
            }
            else if (LaunchKind.PY.equals(a.kind) || LaunchKind.PYW.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("Python 程序需要容器内已安装 Python；未安装时无法运行。",
                        "Python 程式需要容器內已安裝 Python；未安裝時無法執行。",
                        "Python app needs Python inside the container; it cannot run without it.");
            }
            else if (LaunchKind.SWF.equals(a.kind) || LaunchKind.AIR.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("需要 Flash Player 或 Adobe AIR 运行时；当前引擎不内置。",
                        "需要 Flash Player 或 Adobe AIR 執行時；目前引擎不內建。",
                        "Needs Flash Player or Adobe AIR; the engine does not bundle them.");
            }
            else if (LaunchKind.CPL.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("控制面板项，会交给 control.exe；不属于普通软件主程序。",
                        "控制台項目，會交給 control.exe；不屬於普通軟體主程式。",
                        "Control panel item, passed to control.exe; not a normal app entry.");
            }
            else if (LaunchKind.LNK.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("快捷方式；目标路径必须仍存在于容器内，否则会失效。",
                        "捷徑；目標路徑必須仍存在於容器內，否則會失效。",
                        "Shortcut; its target must still exist in the container.");
            }
            else if (LaunchKind.PS1.equals(a.kind) || LaunchKind.PS1M.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("PowerShell 脚本需要容器内 PowerShell；未安装时无法运行。",
                        "PowerShell 指令碼需要容器內 PowerShell；未安裝時無法執行。",
                        "PowerShell script needs PowerShell in the container.");
            }
            else if (LaunchKind.VBS.equals(a.kind) || LaunchKind.JS.equals(a.kind) || LaunchKind.WSF.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("Windows Script Host 脚本，依赖 wscript；可能被安全策略拦截。",
                        "Windows Script Host 指令碼，依賴 wscript；可能被安全策略攔截。",
                        "Windows Script Host script; depends on wscript and may be blocked.");
            }
            else if (LaunchKind.HTA.equals(a.kind)) {
                a.verdict = PeInspector.LIMITED;
                a.reason = ExeText.t("HTA 程序依赖 mshta 和旧版浏览器内核。",
                        "HTA 程式依賴 mshta 和舊版瀏覽器核心。",
                        "HTA app depends on mshta and the legacy browser engine.");
            }
            else if (LaunchKind.COM.equals(a.kind)) {
                a.verdict = PeInspector.NO;
                a.reason = ExeText.t("16 位 DOS 程序，Box64 环境不支持。",
                        "16 位元 DOS 程式，Box64 環境不支援。",
                        "16-bit DOS program; the Box64 environment cannot run it.");
            }
            else if (LaunchKind.SCR.equals(a.kind)) {
                a.reason = ExeText.t("屏幕保护程序，本质是 PE 程序。",
                        "螢幕保護程式，本質是 PE 程式。",
                        "Screen saver; it is a PE executable.");
            }
            else {
                a.verdict = PeInspector.NO;
                a.reason = ExeText.t("不是可识别的启动文件", "不是可辨識的啟動檔案", "Unrecognized launch file");
            }
        }

        String companions = companionSummary(root, launch);
        if (!companions.isEmpty()) {
            a.needsFiles = true;
            a.depNote = companions;
        }
        else if (a.needsFiles && pe != null && !pe.imports.isEmpty()) {
            a.depNote = ExeText.t("外部 DLL：" + joinImports(pe),
                    "外部 DLL：" + joinImports(pe),
                    "External DLLs: " + joinImports(pe));
        }
        else if (LaunchKind.isScript(a.kind) || LaunchKind.JAR.equals(a.kind)
                || LaunchKind.PY.equals(a.kind) || LaunchKind.PYW.equals(a.kind)
                || LaunchKind.MSI.equals(a.kind) || LaunchKind.SWF.equals(a.kind)
                || LaunchKind.AIR.equals(a.kind) || LaunchKind.CPL.equals(a.kind)
                || LaunchKind.LNK.equals(a.kind)) {
            if (a.depNote.isEmpty()) a.depNote = ExeText.t("需要同目录文件或外部运行时", "需要同目錄檔案或外部執行時", "Needs companion files or an external runtime");
            a.needsFiles = true;
        }

        if (a.depNote.isEmpty()) {
            a.depNote = ExeText.t("未发现同目录依赖，按单文件入口处理",
                    "未發現同目錄依賴，按單檔入口處理",
                    "No companion dependency found; treated as a single-file entry");
        }
        return a;
    }

    public static File prepareRunner(File root, File launch, String kind) throws Exception {
        return prepareRunner(root, launch, kind, "", "", "");
    }


    /**
     * 0039：老版本生成的 .execompat_run.bat 里有 start + pause，启动失败会卡在
     * "Press any key to continue..."。启动前把它就地升级成新写法（能拿到真实退出码，不再 pause）。
     */
    /**
     * 0039：老版本生成的 .execompat_run.bat 用 start + pause，启动失败会停在
     * "Press any key to continue..."。这里做纯文本改写（不猜路径）：去掉 start、去掉 pause，
     * 换成能拿真实退出码的写法。
     */
    /**
     * 0043/0044：旧 bat 里的 `start "" "x.bat"` 被删成 `"x.bat"` 之后，wine 的 cmd 会报
     * "Can't recognize ..."，因为批处理文件必须用 call。这里整篇重生成。
     * 0044：默认用绝对 DOS 路径，并且不再写 `if not exist`——Wine cmd 在 65001 代码页下
     * 对中文路径做存在性判断会误判成 missing（实测），直接 call 让 cmd 自己报错更可信。
     */
    public static void upgradeRunner(File bat) {
        upgradeRunner(bat, null);
    }

    public static void upgradeRunner(File bat, String targetOverride) {
        try {
            if (bat == null || !bat.isFile()) return;
            String target = targetOverride;
            String args = "";
            if (target == null) {
                String[] parsed = parseRunnerTarget(bat);
                if (parsed == null || parsed[0] == null || parsed[0].isEmpty()) return;
                target = parsed[0];
                args = parsed[1] == null ? "" : parsed[1].trim();
            }
            else {
                String[] parsed = parseRunnerTarget(bat);
                if (parsed != null && parsed[1] != null) args = parsed[1].trim();
            }
            boolean batch = isBatchTarget(target);
            // 0046：wine cmd 的 call 对带引号路径会报 Can't recognize '"x.bat"'（实测），
            // 改用 start /wait "" "x.bat"：start 会为新批处理另起 cmd，引号能被正确剥掉，并且 /wait 能等到真实退出码。
            String body = (batch ? "start /wait \"\" \"" : "\"") + target + "\"" + (args.isEmpty() ? "" : " " + args)
                    + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
            String text = "@echo off\r\nsetlocal\r\nchcp 65001 >nul\r\ncd /d \"%~dp0\"\r\n"
                    + "set \"EXECOMPAT_LOG=%~dp0.execompat_run.log\"\r\n"
                    + ">>\"%EXECOMPAT_LOG%\" echo [%date% %time%] relaunch " + target.replace("\"", "") + "\r\n"
                    + ">>\"%EXECOMPAT_LOG%\" echo cwd=%CD%\r\n"
                    + body
                    + "set \"RC=%errorlevel%\"\r\n"
                    + ">>\"%EXECOMPAT_LOG%\" echo [exit] %RC%\r\n"
                    + "exit /b %RC%\r\n";
            try (FileOutputStream out = new FileOutputStream(bat)) {
                out.write(text.getBytes("UTF-8"));
            }
        }
        catch (Throwable ignored) {}
    }

    /** 把容器内的宿主路径换成 Windows 侧路径（…/drive_c/xxx → C:\\xxx）。 */
    public static String toDosPath(File file) {
        if (file == null) return null;
        String path = file.getAbsolutePath();
        int idx = path.indexOf("/drive_c/");
        if (idx < 0) return null;
        String rest = path.substring(idx + "/drive_c/".length());
        return "C:\\" + rest.replace('/', '\\');
    }

    /** 递归找同名文件（入口相对路径在 Wine 里解析不到时的兜底）。 */
    public static File findByName(File dir, String name, int depth) {
        if (dir == null || !dir.isDirectory() || depth > 6 || name == null || name.isEmpty()) return null;
        File[] list = dir.listFiles();
        if (list == null) return null;
        for (File f : list) if (f.isFile() && f.getName().equalsIgnoreCase(name)) return f;
        for (File f : list) {
            if (!f.isDirectory()) continue;
            File hit = findByName(f, name, depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }

    public static String[] parseRunnerTarget(File bat) {
        try {
            if (bat == null || !bat.isFile()) return null;
            String text = com.winlator.core.FileUtils.readString(bat);
            if (text == null) return null;
            for (String raw : text.split("\r?\n")) {
                String line = raw.trim();
                if (line.isEmpty()) continue;
                String lower = line.toLowerCase(Locale.ENGLISH);
                String rest;
                if (lower.startsWith("start")) {
                    rest = line.substring(5).trim();
                    // start 后面可能跟一个空标题 ""，要跳过这一对引号
                    if (rest.startsWith("\"\"")) rest = rest.substring(2).trim();
                }
                else if (lower.startsWith("call ")) rest = line.substring(5).trim();
                else if (line.startsWith("\"")) rest = line;
                else continue;
                if (!rest.startsWith("\"")) continue;
                int q2 = rest.indexOf('"', 1);
                if (q2 < 0) continue;
                String target = rest.substring(1, q2).trim();
                if (target.isEmpty()) continue;
                String args = rest.substring(q2 + 1).trim();
                int cut = args.indexOf(">>");
                if (cut >= 0) args = args.substring(0, cut).trim();
                return new String[]{target, args};
            }
        }
        catch (Throwable ignored) {}
        return null;
    }

    /** 从导入目录里挑一个最像入口的文件：优先非 runner 的 .bat/.cmd，其次 .exe/.jar。 */
    public static File guessEntry(File dir) {
        if (dir == null || !dir.isDirectory()) return null;
        File bat = null, cmd = null, exe = null;
        for (File f : listFilesRecursive(dir, 0)) {
            String n = f.getName().toLowerCase(Locale.ENGLISH);
            if (n.equals(".execompat_run.bat") || n.equals(".execompat_run.log")) continue;
            if (bat == null && n.endsWith(".bat")) bat = f;
            else if (cmd == null && n.endsWith(".cmd")) cmd = f;
            else if (exe == null && n.endsWith(".exe")) exe = f;
        }
        return bat != null ? bat : (cmd != null ? cmd : exe);
    }

    public static java.util.List<File> listFilesRecursive(File dir, int depth) {
        java.util.List<File> out = new java.util.ArrayList<>();
        if (dir == null || !dir.isDirectory() || depth > 5) return out;
        File[] list = dir.listFiles();
        if (list == null) return out;
        java.util.Arrays.sort(list, new java.util.Comparator<File>() {
            public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
        });
        for (File f : list) {
            if (f.isDirectory()) out.addAll(listFilesRecursive(f, depth + 1));
            else out.add(f);
        }
        return out;
    }

    public static boolean isBatchTarget(String target) {
        if (target == null) return false;
        String l = target.toLowerCase(Locale.ENGLISH);
        return l.endsWith(".bat") || l.endsWith(".cmd");
    }

    /** 从容器路径里找出 drive_c 根目录（…/drive_c/xxx → …/drive_c）。 */
    public static File driveCRoot(File file) {
        if (file == null) return null;
        String path = file.getAbsolutePath();
        int idx = path.indexOf("/drive_c/");
        if (idx < 0) return null;
        return new File(path.substring(0, idx + "/drive_c".length()));
    }

    /**
     * 0046：脚本入口里如果写的是 `javaw -jar "x.jar"`，直接把 jar 抽出来自己启动，
     * 完全不经过 cmd / call / 中文路径这一串容易出错的环节。
     * 返回 {jar 绝对路径, jar 之前的额外参数}，找不到返回 null。
     */
    public static String[] detectJarEntry(File script) {
        try {
            if (script == null || !script.isFile()) return null;
            String text = com.winlator.core.FileUtils.readString(script);
            if (text == null) return null;
            for (String raw : text.split("\r?\n")) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("::") || line.startsWith("rem ")) continue;
                String lower = line.toLowerCase(Locale.ENGLISH);
                int jarIdx = lower.indexOf("-jar ");
                if (jarIdx < 0) continue;
                // 前面必须真的是 java / javaw
                String head = lower.substring(0, jarIdx);
                if (head.indexOf("javaw") < 0 && head.indexOf("java ") < 0 && !head.endsWith("java")) continue;
                String rest = line.substring(jarIdx + 5).trim();
                String jar;
                String args;
                if (rest.startsWith("\"")) {
                    int q2 = rest.indexOf('"', 1);
                    if (q2 < 0) continue;
                    jar = rest.substring(1, q2);
                    args = rest.substring(q2 + 1).trim();
                }
                else {
                    int sp = rest.indexOf(' ');
                    jar = sp < 0 ? rest : rest.substring(0, sp);
                    args = sp < 0 ? "" : rest.substring(sp + 1).trim();
                }
                jar = jar.replace("\"", "").trim();
                if (jar.isEmpty()) continue;
                String rel = jar.replace("%~dp0", "").replace("%CD%\\", "").replace("%CD%/", "")
                        .replace("\\", "/").replace("./", "");
                File f = new File(rel.startsWith("/") ? rel : new File(script.getParentFile(), rel).getAbsolutePath());
                if (!f.isFile()) {
                    File hit = findByName(script.getParentFile(), new File(rel).getName(), 0);
                    if (hit != null) f = hit;
                }
                if (!f.isFile()) continue;
                return new String[]{f.getAbsolutePath(), args};
            }
        }
        catch (Throwable ignored) {}
        return null;
    }

    /**
     * 0046：把入口脚本连同它同目录的小文件复制到纯 ASCII 路径 C:\ecx\<stem>，
     * 绕开 wine cmd 对中文文件名和带空格路径的解析问题；返回复制后的脚本。
     */
    public static File mirrorToAscii(File script, File driveC) {
        try {
            if (script == null || !script.isFile() || driveC == null) return null;
            File dir = new File(driveC, "ecx");
            String stem = baseName(script.getName(), "app").replaceAll("[^A-Za-z0-9_\\-]", "");
            if (stem.isEmpty()) stem = "app";
            File dest = new File(dir, stem);
            if (!dest.isDirectory() && !dest.mkdirs()) return null;
            File[] siblings = script.getParentFile().listFiles();
            if (siblings != null) {
                for (File f : siblings) {
                    if (!f.isFile() || f.length() > 64L * 1024 * 1024) continue;
                    String n = f.getName().toLowerCase(Locale.ENGLISH);
                    if (n.equals(".execompat_run.bat") || n.equals(".execompat_run.log") || n.equals(".execompat_hash")) continue;
                    File out = new File(dest, f.getName());
                    if (!out.isFile() || out.length() != f.length()) com.winlator.core.FileUtils.copy(f, out);
                }
            }
            File copy = new File(dest, script.getName());
            if (!copy.isFile()) com.winlator.core.FileUtils.copy(script, copy);
            // pause 会把无人值守的启动卡死，镜像里一律去掉
            String body = com.winlator.core.FileUtils.readString(copy);
            if (body != null && body.toLowerCase(Locale.ENGLISH).contains("pause")) {
                StringBuilder sb = new StringBuilder();
                for (String line : body.split("\r?\n")) {
                    String t = line.trim().toLowerCase(Locale.ENGLISH);
                    if (t.equals("pause") || t.startsWith("pause ")) {
                        sb.append("echo [pause skipped]\r\n");
                    }
                    else sb.append(line).append("\r\n");
                }
                com.winlator.core.FileUtils.writeString(copy, sb.toString());
            }
            return copy;
        }
        catch (Throwable ignored) {}
        return null;
    }

    /** 0046：JRE 装好之后，直接把 java.exe 拉起来（不经过任何 bat / cmd / call）。 */
    /**
     * 0047：单次 java 启动不够用——真机上 JVM 在 box64 下会在类链接阶段
     * "Failed to link speciesData to speciesCode" 崩掉。这里改成自动重试阶梯：
     * 每一档换一组 JVM 参数 / box64 兼容开关，前一档非 0 退出就试下一档，
     * 每档的退出码都写进日志，最后停在失败页时能直接看出哪档走到了哪一步。
     */
    public static boolean writeJavaRunner(File bat, File driveC, File jar, String extraArgs) {
        try {
            if (bat == null || driveC == null || jar == null) return false;
            String jarDos = dosOf(driveC, jar);
            if (jarDos == null) return false;
            String extra = extraArgs == null ? "" : (" " + extraArgs);
            // 每档：java 参数 + 该档额外设的 box64 环境变量
            String[][] tries = new String[][]{
                    // 1) 关掉 CDS 共享归档：Wine 下 mmap 的 classes.jsa 经常读坏，导致 species 类链接失败
                    {"-Xshare:off -Xss4m -XX:+UseSerialGC -XX:ReservedCodeCacheSize=64m", ""},
                    // 2) 再关压缩指针/压缩类指针，并收紧 box64 的强内存与基本块
                    {"-Xshare:off -Xss4m -XX:-UseCompressedOops -XX:-UseCompressedClassPointers -XX:+UseSerialGC",
                     "set \"BOX64_DYNAREC_STRONGMEM=3\"\r\nset \"BOX64_DYNAREC_BIGBLOCK=0\"\r\nset \"BOX64_DYNAREC_SAFEFLAGS=2\"\r\n"},
                    // 3) 只跑 C1，避免 C2 生成的代码在 dynarec 下出错
                    {"-Xshare:off -Xss4m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC",
                     "set \"BOX64_DYNAREC_BIGBLOCK=0\"\r\nset \"BOX64_DYNAREC_SAFEFLAGS=2\"\r\n"},
                    // 4) 纯解释执行：不依赖 JIT 生成的机器码
                    {"-Xint -Xshare:off -Xss4m",
                     "set \"BOX64_DYNAREC_BIGBLOCK=0\"\r\nset \"BOX64_DYNAREC_SAFEFLAGS=2\"\r\n"},
                    // 5) 0050：连 box64 的 dynarec 也关掉，HotSpot 自己的 C++ 用解释器跑——
                    //    实测崩在 java.exe 内部的 MethodHandle 链接处（RCX=cafebabe），dynarec 直译那一段是元凶
                    {"-Xint -Xshare:off -Xss4m -XX:-UseCompressedOops -XX:-UseCompressedClassPointers -XX:+UseSerialGC",
                     "set \"BOX64_DYNAREC=0\"\r\n"},
                    // 6) 同 5，再把栈压小、关掉部分优化，尽量少走复杂路径
                    {"-Xint -Xshare:off -Xss2m -XX:-UseCompressedOops -XX:-UseCompressedClassPointers",
                     "set \"BOX64_DYNAREC=0\"\r\nset \"BOX64_DYNAREC_SAFEFLAGS=0\"\r\n"}
            };
            StringBuilder sb = new StringBuilder();
            sb.append("@echo off\r\nsetlocal EnableExtensions\r\nchcp 65001 >nul\r\ncd /d \"%~dp0\"\r\n")
              .append("set \"EXECOMPAT_LOG=%~dp0.execompat_run.log\"\r\n")
              .append("set \"EXECOMPAT_JRE=C:\\ecx\\jre\"\r\n")
              .append("set \"JAVA_HOME=%EXECOMPAT_JRE%\"\r\n")
              .append("set \"PATH=%EXECOMPAT_JRE%\\bin;%EXECOMPAT_JRE%\\bin\\server;%PATH%\"\r\n")
              .append(">>\"%EXECOMPAT_LOG%\" echo [%date% %time%] java ladder jar=\"")
              .append(jarDos.replace("\"", "")).append("\"\r\n")
              .append("if not defined EXECOMPAT_JAVA_OPTS set \"EXECOMPAT_JAVA_OPTS=\"\r\n")
              .append("if not exist \"%EXECOMPAT_JRE%\\bin\\java.exe\" (>>\"%EXECOMPAT_LOG%\" echo [error] jre missing & exit /b 4)\r\n")
              .append("if not \"%EXECOMPAT_JAVA_OPTS%\"==\"\" (>>\"%EXECOMPAT_LOG%\" echo [override] %EXECOMPAT_JAVA_OPTS% & \"%EXECOMPAT_JRE%\\bin\\java.exe\" %EXECOMPAT_JAVA_OPTS% -jar \"")
              .append(jarDos).append("\"").append(extra)
              .append(" >>\"%EXECOMPAT_LOG%\" 2>&1 & set \"RC=%errorlevel%\" & >>\"%EXECOMPAT_LOG%\" echo [override exit] %RC% & exit /b %RC%)\r\n")
              .append("set \"RC=1\"\r\n");
            for (int i = 0; i < tries.length; i++) {
                int n = i + 1;
                String tag = "%~dp0.exactry" + n + ".log";
                if (n == 1) sb.append(":N1\r\n");
                sb.append(tries[i][1])
                  .append(">>\"%EXECOMPAT_LOG%\" echo [try ").append(n).append("] ").append(tries[i][0]).append("\r\n")
                  .append("\"%EXECOMPAT_JRE%\\bin\\java.exe\" ").append(tries[i][0])
                  .append(" -jar \"").append(jarDos).append("\"").append(extra)
                  .append(" >\"").append(tag).append("\" 2>&1\r\n")
                  .append("set \"RC=%errorlevel%\"\r\n")
                  .append("type \"").append(tag).append("\" >>\"%EXECOMPAT_LOG%\"\r\n")
                  .append(">>\"%EXECOMPAT_LOG%\" echo [try ").append(n).append(" exit] %RC%\r\n")
                  .append("if not \"%RC%\"==\"0\" goto ").append(n < tries.length ? "N" + (n + 1) : "DONE").append("\r\n")
                  // 退出码 0 但日志里有崩溃痕迹：不能当成功，继续降级
                  .append("findstr /C:\"SIGSEGV\" /C:\"Emit Signal 11\" /C:\"cafebabe\" /C:\"InternalError\" \"")
                  .append(tag).append("\" >nul 2>nul\r\n")
                  .append("if errorlevel 1 exit /b 0\r\n")
                  .append(">>\"%EXECOMPAT_LOG%\" echo [try ").append(n).append(" crash-marker] 退出码 0 但检测到 JVM/box64 崩溃，继续降级\r\n")
                  .append("goto ").append(n < tries.length ? "N" + (n + 1) : "DONE").append("\r\n")
                  .append(":N").append(n + 1).append("\r\n");
            }
            sb.append(":DONE\r\n").append(">>\"%EXECOMPAT_LOG%\" echo [ladder] 全部档位均失败，最后退出码 %RC%\r\n")
              .append("exit /b %RC%\r\n");
            try (FileOutputStream out = new FileOutputStream(bat)) {
                out.write(sb.toString().getBytes("UTF-8"));
            }
            return true;
        }
        catch (Throwable ignored) {}
        return false;
    }

    /** drive_c 下的文件转 C:\\ 形式。 */
    public static String dosOf(File driveC, File f) {
        try {
            String base = driveC.getAbsolutePath();
            String p = f.getAbsolutePath();
            if (p.startsWith(base)) p = p.substring(base.length());
            return ("C:" + p).replace('/', '\\');
        }
        catch (Throwable t) { return null; }
    }

    public static File prepareRunner(File root, File launch, String kind, String args, String cwd, String env) throws Exception {
        args = args == null ? "" : args.trim();
        cwd = cwd == null ? "" : cwd.trim();
        env = env == null ? "" : env;
        boolean direct = kind == null || kind.isEmpty() || LaunchKind.EXE.equals(kind)
                || LaunchKind.SCR.equals(kind) || LaunchKind.LNK.equals(kind)
                || LaunchKind.COM.equals(kind);
        if (direct && args.isEmpty() && cwd.isEmpty() && env.trim().isEmpty()) return launch;

        File base = root != null && root.isDirectory() ? root : (launch != null ? launch.getParentFile() : root);
        if (base == null) throw new Exception("无法确定工作目录");
        String rel = relative(root, launch).replace('/', '\\');
        String header = "@echo off\r\nsetlocal\r\nchcp 65001 >nul\r\ncd /d \"%~dp0\"\r\n"
                + "set \"EXECOMPAT_LOG=%~dp0.execompat_run.log\"\r\n"
                + ">>\"%EXECOMPAT_LOG%\" echo [%date% %time%] start " + rel.replace("\"", "") + "\r\n"
                + ">>\"%EXECOMPAT_LOG%\" echo cwd=%CD%\r\n"
                + "if not exist \"" + rel + "\" (>>\"%EXECOMPAT_LOG%\" echo [error] entry missing: " + rel.replace("\"", "") + " & exit /b 3)\r\n";
        if (!cwd.isEmpty()) {
            String work = cwd.startsWith("~") ? cwd : (cwd.matches("^[A-Za-z]:[\\\\/].*") ? cwd : "%~dp0" + cwd);
            header += "cd /d \"" + work + "\"\r\n";
        }
        StringBuilder envLines = new StringBuilder();
        for (String line : env.split("\\r?\\n")) {
            String v = line.trim();
            if (v.isEmpty() || !v.contains("=")) continue;
            if (v.contains("\"")) continue;
            envLines.append("set \"").append(v).append("\"\r\n");
        }
        String body;
        String arg = args.isEmpty() ? "" : " " + args;
        if (LaunchKind.BAT.equals(kind) || LaunchKind.CMD.equals(kind)) {
            body = "call \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.MSI.equals(kind)) {
            String mode = launch != null && launch.getName().toLowerCase(Locale.ENGLISH).endsWith(".msp") ? "/p" : "/i";
            body = "msiexec " + mode + " \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.JAR.equals(kind)) {
            body = "javaw -jar \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.PY.equals(kind) || LaunchKind.PYW.equals(kind)) {
            body = (LaunchKind.PYW.equals(kind) ? "pythonw" : "python") + " \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.CPL.equals(kind)) {
            body = "control.exe \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.PS1.equals(kind) || LaunchKind.PS1M.equals(kind)) {
            body = "powershell -NoProfile -ExecutionPolicy Bypass -File \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.VBS.equals(kind) || LaunchKind.JS.equals(kind) || LaunchKind.WSF.equals(kind)) {
            body = "wscript \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else if (LaunchKind.HTA.equals(kind)) {
            body = "mshta \"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        else {
            // 直接调用，不用 start：start 的 errorlevel 永远是 0，看不出真实失败原因。
            body = "\"" + rel + "\"" + arg + " >>\"%EXECOMPAT_LOG%\" 2>&1\r\n";
        }
        // 0039：原来这里带 pause，程序一失败就卡在 "Press any key to continue..."，
        // 界面还停在控制台窗口上，用户只能手动按。现在失败直接写日志并退出，交给 App 的失败页。
        body += "set \"RC=%errorlevel%\"\r\n"
              + ">>\"%EXECOMPAT_LOG%\" echo [exit] %RC%\r\n"
              + "exit /b %RC%\r\n";
        // 0046：把内置 JRE 挂进 PATH，.jar 入口与脚本里的 where javaw 都能直接命中
        String jrePath = "set \"JAVA_HOME=C:\\ecx\\jre\"\r\n"
                + "set \"PATH=C:\\ecx\\jre\\bin;C:\\ecx\\jre\\bin\\server;%PATH%\"\r\n";
        File runner = new File(base, ".execompat_run.bat");
        try (FileOutputStream out = new FileOutputStream(runner)) {
            out.write((header + jrePath + envLines + body).getBytes("UTF-8"));
        }
        return runner;
    }

    public static File moveToPublic(File root, String displayName, Progress p) throws Exception {
        File publicRoot = publicRoot();
        if (!publicRoot.isDirectory() && !publicRoot.mkdirs()) throw new Exception("无法创建公共目录");
        File dest = uniqueDir(publicRoot, baseName(displayName, "App"));
        try {
            requireSpace(dest, dirSize(root));
            copyDir(root, dest, p);
        }
        catch (Exception e) {
            deleteRecursive(dest);
            throw e;
        }
        deleteRecursive(root);
        return dest;
    }

    public static File publicRoot() {
        return new File(Environment.getExternalStorageDirectory(), "FurryGameHub/EXE兼容");
    }

    public static void copyToContainer(File root, File dest, Progress p) throws Exception {
        requireSpace(dest, dirSize(root));
        deleteRecursive(dest);
        copyDir(root, dest, p);
    }

    public static String relative(File root, File file) {
        if (root == null || file == null) return file == null ? "" : file.getName();
        if (!root.isDirectory()) return file.getName();
        String r = root.getAbsolutePath();
        String f = file.getAbsolutePath();
        if (f.startsWith(r + File.separator)) return f.substring(r.length() + 1);
        return file.getName();
    }

    public static long dirSize(File f) {
        if (f == null) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        File[] children = f.listFiles();
        if (children != null) for (File c : children) n += dirSize(c);
        return n;
    }

    public static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteRecursive(c);
        }
        try { f.delete(); } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
    }

    private static File resumableDir(File parent, String prefix, String name, String stamp) {
        File base = new File(parent, prefix);
        if (!base.isDirectory()) base.mkdirs();
        File dir = new File(base, name);
        if (dir.isDirectory()) {
            boolean partial = new File(dir, ".folder.part").isFile() || hasPartFile(dir, 0);
            if (partial && stampMatches(dir, stamp)) return dir;
            if (partial) deleteRecursive(dir);
        }
        return uniqueDir(base, name);
    }

    private static boolean hasPartFile(File dir, int depth) {
        if (dir == null || depth > 8) return false;
        File[] fs = dir.listFiles();
        if (fs == null) return false;
        for (File f : fs) {
            if (f.isFile() && f.getName().endsWith(".part")) return true;
            if (f.isDirectory() && hasPartFile(f, depth + 1)) return true;
        }
        return false;
    }

    private static String sourceStamp(Context context, Uri uri, String mode) {
        long size = 0, modified = 0;
        try { size = querySize(context.getContentResolver(), uri); } catch (Exception ignoredException2) { Logs.ignore(ignoredException2); }
        try {
            DocumentFile doc = "folder".equals(mode) ? DocumentFile.fromTreeUri(context, uri)
                    : DocumentFile.fromSingleUri(context, uri);
            if (doc != null) modified = doc.lastModified();
        } catch (Exception ignoredException3) { Logs.ignore(ignoredException3); }
        String sample = modified == 0 && size > 0 ? sampleHash(context.getContentResolver(), uri, size) : "";
        return (uri == null ? "" : uri.toString()) + "|" + mode + "|" + size + "|" + modified
                + (sample.isEmpty() ? "" : "|" + sample);
    }

    /**
     * 部分 ContentProvider 的 lastModified 恒为 0，仅靠 URI+size 无法识别同名同大小但内容已变的文件。
     * 这类源额外取首尾各 64KB 的 SHA-256 作为来源指纹；只在续传元数据缺失时读，不参与正常复制。
     */
    private static String sampleHash(ContentResolver cr, Uri uri, long size) {
        if (cr == null || uri == null || size <= 0) return "";
        try (android.content.res.AssetFileDescriptor afd = cr.openAssetFileDescriptor(uri, "r")) {
            if (afd == null) return "";
            long start = afd.getStartOffset();
            long length = afd.getLength();
            if (length <= 0) length = size;
            try (FileInputStream in = new FileInputStream(afd.getParcelFileDescriptor().getFileDescriptor())) {
                in.getChannel().position(start);
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] head = new byte[(int) Math.min(64 * 1024, length)];
                int n = in.read(head);
                if (n > 0) md.update(head, 0, n);
                long tailStart = Math.max(0, length - 64 * 1024);
                if (tailStart > 0) in.getChannel().position(start + tailStart);
                byte[] tail = new byte[(int) Math.min(64 * 1024, length)];
                n = in.read(tail);
                if (n > 0) md.update(tail, 0, n);
                return hex(md.digest());
            }
        } catch (Exception ignoredException8) {
            Logs.ignore(ignoredException8);
        }
        // 管道型 Provider 不能 seek：大小可控时退化为整文件 SHA-256，避免只靠 URI+大小误判。
        if (size > 128L * 1024 * 1024) return "";
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) return "";
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            return hex(md.digest());
        } catch (Exception ignoredException9) {
            Logs.ignore(ignoredException9);
            return "";
        }
    }

    private static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder(data.length * 2);
        for (byte b : data) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static File stampFile(File target) {
        if (target == null) return null;
        return target.isDirectory() ? new File(target, ".execompat-source")
                : new File(target.getAbsolutePath() + ".src");
    }

    private static void writeStamp(File target, String stamp) {
        File meta = stampFile(target);
        if (meta == null || stamp == null || stamp.isEmpty()) return;
        try {
            File parent = meta.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) return;
            try (FileOutputStream out = new FileOutputStream(meta)) {
                out.write(stamp.getBytes("UTF-8"));
            }
        } catch (Exception ignoredException4) { Logs.ignore(ignoredException4); }
    }

    private static boolean stampMatches(File target, String stamp) {
        File meta = stampFile(target);
        if (meta == null || !meta.isFile() || stamp == null) return false;
        try {
            byte[] b = new byte[(int) meta.length()];
            try (FileInputStream in = new FileInputStream(meta)) { in.read(b); }
            return stamp.equals(new String(b, "UTF-8").trim());
        } catch (Exception ignoredException5) { Logs.ignore(ignoredException5); return false; }
    }

    private static void prepareStampedFile(File file, String stamp) {
        if (file == null) return;
        File part = new File(file.getAbsolutePath() + ".part");
        if ((file.isFile() || part.isFile()) && !stampMatches(file, stamp)) {
            file.delete();
            part.delete();
            new File(file.getAbsolutePath() + ".src").delete();
            new File(part.getAbsolutePath() + ".src").delete();
        }
        writeStamp(file, stamp);
    }

    private static String shortHash(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((s == null ? "" : s).getBytes("UTF-8"));
            return String.format("%08x", ((d[0] & 0xFF) << 24) | ((d[1] & 0xFF) << 16)
                    | ((d[2] & 0xFF) << 8) | (d[3] & 0xFF));
        } catch (Exception ignoredException6) { Logs.ignore(ignoredException6); return "00000000"; }
    }

    private static File uniqueDir(File parent, String name) {
        if (!parent.isDirectory()) parent.mkdirs();
        File dir = new File(parent, name);
        if (!dir.exists()) return dir;
        int n = 2;
        while (new File(parent, name + "-" + n).exists()) n++;
        return new File(parent, name + "-" + n);
    }

    private static File uniqueDir(File parent, String prefix, String name) {
        File base = new File(parent, prefix);
        if (!base.isDirectory()) base.mkdirs();
        return uniqueDir(base, name);
    }

    private static String baseName(String name, String fallback) {
        String s = safeName(name);
        if (s.isEmpty()) s = fallback;
        if (s.toLowerCase(Locale.ENGLISH).endsWith(".exe") || s.toLowerCase(Locale.ENGLISH).endsWith(".msi")
                || s.toLowerCase(Locale.ENGLISH).endsWith(".zip") || s.toLowerCase(Locale.ENGLISH).endsWith(".bat")
                || s.toLowerCase(Locale.ENGLISH).endsWith(".cmd")) {
            s = s.substring(0, s.lastIndexOf('.'));
        }
        return s.isEmpty() ? fallback : s;
    }

    private static String safeName(String name) {
        if (name == null) return "";
        String s = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        if (s.length() > 48) s = s.substring(0, 48);
        return s;
    }

    private static String safeFileName(String name) {
        String s = name == null ? "app.exe" : name.replaceAll("[\\\\/:*?\"<>|]", "_");
        return s.isEmpty() ? "app.exe" : s;
    }

    private static void copyUri(ContentResolver cr, Uri uri, File out, Progress p) throws Exception {
        long total = querySize(cr, uri);
        File part = new File(out.getAbsolutePath() + ".part");
        long existing = part.isFile() ? part.length() : 0;
        if (total > 0 && existing > total) {
            part.delete();
            existing = 0;
        }
        if (existing > 0 && total > 0 && existing >= total) {
            if (part.renameTo(out)) return;
            existing = 0;
            part.delete();
        }
        try (InputStream in = cr.openInputStream(uri);
             OutputStream os = new FileOutputStream(part, existing > 0)) {
            long skipped = 0;
            while (existing > 0 && skipped < existing) {
                long n = in.skip(existing - skipped);
                if (n <= 0) { in.read(); n = 1; }
                skipped += n;
            }
            byte[] buf = new byte[128 * 1024];
            long done = existing;
            int n;
            while ((n = in.read(buf)) > 0) {
                check(p);
                os.write(buf, 0, n);
                done += n;
                p.onBytes(done, total, ExeText.t("正在复制…", "正在複製…", "Copying…"));
                if (total > 0) p.on((int)Math.min(100, done * 100 / total), ExeText.t("正在复制…", "正在複製…", "Copying…"));
                else p.on(-1, ExeText.t("正在复制…", "正在複製…", "Copying…"));
            }
        }
        if (out.isFile()) out.delete();
        if (!part.renameTo(out)) throw new Exception("无法完成复制：" + out.getName());
    }

    private static long querySize(ContentResolver cr, Uri uri) {
        try (Cursor c = cr.query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0) return c.getLong(idx);
            }
        }
        catch (Exception ignoredException7) { Logs.ignore(ignoredException7); }
        return 0;
    }

    private static void countDocument(DocumentFile doc, long[] total, int depth) {
        if (doc == null || depth > 24) return;
        if (doc.isDirectory()) {
            DocumentFile[] children = doc.listFiles();
            if (children != null) for (DocumentFile c : children) countDocument(c, total, depth + 1);
        }
        else if (doc.isFile()) total[0] += Math.max(1, doc.length());
    }

    private static void copyDocument(DocumentFile doc, File dest, long total, long[] done,
                                     ContentResolver cr, Progress p) throws Exception {
        if (doc == null) return;
        if (doc.isDirectory()) {
            if (!dest.isDirectory() && !dest.mkdirs()) throw new Exception("无法创建目录：" + dest.getName());
            DocumentFile[] children = doc.listFiles();
            if (children != null) for (DocumentFile c : children) {
                copyDocument(c, new File(dest, safeFileName(c.getName())), total, done, cr, p);
            }
        }
        else if (doc.isFile()) {
            long expected = doc.length();
            String sample = doc.lastModified() == 0 && expected > 0
                    ? sampleHash(cr, doc.getUri(), expected) : "";
            String fileStamp = doc.getUri().toString() + "|" + expected + "|" + doc.lastModified()
                    + (sample.isEmpty() ? "" : "|" + sample);
            if (dest.isFile() && expected > 0 && dest.length() == expected && stampMatches(dest, fileStamp)) {
                done[0] += expected;
                p.on((int)Math.min(100, done[0] * 100 / Math.max(1, total)), ExeText.t(
                        "跳过已完成文件… " + (done[0] / 1024 / 1024) + " MB",
                        "跳過已完成檔案… " + (done[0] / 1024 / 1024) + " MB",
                        "Skipping completed files… " + (done[0] / 1024 / 1024) + " MB"));
                return;
            }
            File part = new File(dest.getAbsolutePath() + ".part");
            long existing = part.isFile() ? part.length() : 0;
            if ((expected > 0 && existing > expected) || (existing > 0 && !stampMatches(part, fileStamp))) {
                part.delete();
                existing = 0;
            }
            writeStamp(part, fileStamp);
            try (InputStream in = cr.openInputStream(doc.getUri());
                 OutputStream out = new FileOutputStream(part, existing > 0)) {
                if (in == null) throw new Exception("无法读取：" + doc.getName());
                long skipped = 0;
                while (existing > 0 && skipped < existing) {
                    long n = in.skip(existing - skipped);
                    if (n <= 0) { if (in.read() < 0) break; n = 1; }
                    skipped += n;
                }
                done[0] += existing;
                byte[] buf = new byte[128 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    check(p);
                    out.write(buf, 0, n);
                    done[0] += n;
                    p.onBytes(done[0], total, ExeText.t("正在复制文件…", "正在複製檔案…", "Copying files…"));
                    p.on((int)Math.min(100, done[0] * 100 / Math.max(1, total)),
                            ExeText.t("正在复制文件… " + (done[0] / 1024 / 1024) + " MB",
                                    "正在複製檔案… " + (done[0] / 1024 / 1024) + " MB",
                                    "Copying files… " + (done[0] / 1024 / 1024) + " MB"));
                }
            }
            if (dest.isFile()) dest.delete();
            if (!part.renameTo(dest)) throw new Exception("无法完成复制：" + dest.getName());
            writeStamp(dest, fileStamp);
        }
    }

    private static void extractZip(File zipFile, File root, Progress p) throws Exception {
        boolean gbk = false;
        long uncompressed = 0;
        try (ZipFile probe = new ZipFile(zipFile)) {
            java.util.Enumeration<? extends ZipEntry> en = probe.entries();
            while (en.hasMoreElements()) {
                ZipEntry entry = en.nextElement();
                String n = entry.getName();
                if (n.contains("\uFFFD")) gbk = true;
                if (entry.getSize() > 0) uncompressed += entry.getSize();
            }
        }
        if (uncompressed > 0) {
            long archive = Math.max(1, zipFile.length());
            if (uncompressed > 3L * 1024 * 1024 * 1024 || (uncompressed > 100L * 1024 * 1024 && uncompressed / archive > 120)) {
                throw new Exception(ExeText.t("压缩包解压后异常巨大，已按 ZIP 炸弹拦截。",
                        "壓縮包解壓後異常巨大，已按 ZIP 炸彈攔截。",
                        "The archive expands abnormally; blocked as a possible ZIP bomb."));
            }
            requireSpace(root, uncompressed);
        }
        if (gbk) {
            extractZipGbk(zipFile, root, p);
            return;
        }
        try (ZipFile zip = new ZipFile(zipFile)) {
            int total = zip.size();
            int done = 0;
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                check(p);
                ZipEntry entry = en.nextElement();
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("__MACOSX/") || name.equals("__MACOSX")) {
                    done++;
                    continue;
                }
                File out = new File(root, name);
                String canonicalRoot = root.getCanonicalPath();
                String canonicalOut = out.getCanonicalPath();
                if (!canonicalOut.startsWith(canonicalRoot + File.separator) && !canonicalOut.equals(canonicalRoot)) {
                    throw new Exception("压缩包路径非法：" + name);
                }
                if (entry.isDirectory()) {
                    if (!out.isDirectory() && !out.mkdirs()) throw new Exception("无法创建目录：" + name);
                }
                else {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.isDirectory()) parent.mkdirs();
                    try (InputStream in = zip.getInputStream(entry); OutputStream os = new FileOutputStream(out)) {
                        byte[] buf = new byte[128 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    }
                }
                done++;
                p.on(35 + (int)(Math.min(100, done * 100 / Math.max(1, total)) * 0.65),
                        ExeText.t("正在解压… " + done + "/" + total,
                                "正在解壓… " + done + "/" + total,
                                "Extracting… " + done + "/" + total));
            }
        }
    }

    private static void extractZipGbk(File zipFile, File root, Progress p) throws Exception {
        try (org.apache.commons.compress.archivers.zip.ZipFile zip =
                     new org.apache.commons.compress.archivers.zip.ZipFile(zipFile, "GBK")) {
            int total = 0;
            java.util.Enumeration<org.apache.commons.compress.archivers.zip.ZipArchiveEntry> probe = zip.getEntries();
            while (probe.hasMoreElements()) { probe.nextElement(); total++; }
            int done = 0;
            java.util.Enumeration<org.apache.commons.compress.archivers.zip.ZipArchiveEntry> en = zip.getEntries();
            while (en.hasMoreElements()) {
                check(p);
                org.apache.commons.compress.archivers.zip.ZipArchiveEntry entry = en.nextElement();
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("__MACOSX/") || name.equals("__MACOSX")) { done++; continue; }
                File out = safeTarget(root, name);
                if (entry.isDirectory()) {
                    if (!out.isDirectory() && !out.mkdirs()) throw new Exception("无法创建目录：" + name);
                }
                else {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.isDirectory()) parent.mkdirs();
                    try (InputStream in = zip.getInputStream(entry); OutputStream os = new FileOutputStream(out)) {
                        byte[] buf = new byte[128 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            check(p);
                            os.write(buf, 0, n);
                        }
                    }
                }
                done++;
                p.on(35 + (int)(Math.min(100, done * 100 / Math.max(1, total)) * 0.65),
                        ExeText.t("正在解压… " + done + "/" + total,
                                "正在解壓… " + done + "/" + total,
                                "Extracting… " + done + "/" + total));
            }
        }
    }

    private static void extractNestedPackages(File root, Progress p) throws Exception {
        extractNestedPackages(root, p, 0);
    }

    private static void extractNestedPackages(File root, Progress p, int depth) throws Exception {
        if (root == null || !root.isDirectory()) return;
        if (depth > 4) {
            Logs.warn("nested package depth limit reached at " + root, null);
            return;
        }
        File[] files = root.listFiles();
        if (files == null) return;
        for (File f : files) {
            String n = f.getName().toLowerCase(java.util.Locale.ENGLISH);
            if (!f.isFile()) continue;
            if (!(n.endsWith(".msix") || n.endsWith(".appx")
                    || n.endsWith(".msixbundle") || n.endsWith(".appxbundle")
                    || n.endsWith(".cab") || n.endsWith(".msu"))) continue;
            File sub = new File(root, f.getName() + ".d");
            if (!sub.isDirectory() && !sub.mkdirs()) continue;
            try {
                if (n.endsWith(".cab") || n.endsWith(".msu")) extractCab(f, sub, p);
                else extractArchive(f, sub, f.getName(), p);
                if (n.endsWith(".msixbundle") || n.endsWith(".appxbundle")
                        || n.endsWith(".cab") || n.endsWith(".msu")) extractNestedPackages(sub, p, depth + 1);
            } catch (Exception ex) {
                deleteRecursive(sub);
                Logs.warn("nested package " + f.getName(), ex);
                if (p != null) p.on(-1, ExeText.t("跳过无法解包的子包：" + f.getName(),
                        "跳過無法解包的子包：" + f.getName(),
                        "Skipped a package that could not be unpacked: " + f.getName()));
            }
        }
    }

    /** 多卷或 Quantum 交给内置 cabextract；普通 CAB 仍走 CabParser。 */
    private static int i16(byte[] b, int off) {
        if (b == null || off < 0 || off + 2 > b.length) return 0;
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static int i32(byte[] b, int off) {
        if (b == null || off < 0 || off + 4 > b.length) return 0;
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    private static byte[] readAt(File file, long offset, int length) throws Exception {
        byte[] buf = new byte[length];
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(file, "r")) {
            if (offset < 0 || offset >= raf.length()) return new byte[0];
            raf.seek(offset);
            int n = 0;
            while (n < length) {
                int r = raf.read(buf, n, length - n);
                if (r <= 0) break;
                n += r;
            }
            if (n == length) return buf;
            byte[] part = new byte[n];
            System.arraycopy(buf, 0, part, 0, n);
            return part;
        }
    }

    private static int cabVolumeIndex(File file) throws Exception {
        byte[] h = readAt(file, 0, 36);
        if (h.length < 36 || h[0] != 'M' || h[1] != 'S' || h[2] != 'C' || h[3] != 'F') return 0;
        return i16(h, 34);
    }

    private static boolean hasFirstCabVolume(File file) throws Exception {
        File dir = file.getParentFile();
        if (dir == null) return false;
        File[] fs = dir.listFiles();
        if (fs == null) return false;
        for (File f : fs) {
            if (f.equals(file) || !f.isFile()) continue;
            String n = f.getName().toLowerCase(java.util.Locale.ENGLISH);
            if (!n.endsWith(".cab")) continue;
            try {
                if (cabVolumeIndex(f) == 0 && readAt(f, 0, 4).length == 4) return true;
            } catch (Exception ignoredException) { Logs.ignore(ignoredException); }
        }
        return false;
    }

    private static boolean needsNativeCab(File file) throws Exception {
        byte[] h = readAt(file, 0, 36);
        if (h.length < 36 || h[0] != 'M' || h[1] != 'S' || h[2] != 'C' || h[3] != 'F') return false;
        int flags = i16(h, 30);
        int index = i16(h, 34);
        if ((flags & 0x0003) != 0 || index != 0) return true;
        int coffFiles = i32(h, 16);
        byte[] data = readAt(file, coffFiles, 10);
        return data.length >= 10 && i16(data, 4) != 0 && i16(data, 8) == 2;
    }

    private static void extractCabNative(File file, File root, Progress p) throws Exception {
        if (appContext == null) throw new Exception("内部错误：缺少应用上下文");
        File bin = new File(appContext.getApplicationInfo().nativeLibraryDir, "libcabextract.so");
        if (!bin.isFile()) {
            throw new Exception(ExeText.t("内置 cabextract 缺失，无法处理 Quantum/多卷 CAB",
                    "內置 cabextract 缺失，無法處理 Quantum/多卷 CAB",
                    "Bundled cabextract is missing; cannot handle Quantum or multi-volume CAB"));
        }
        File staging = new File(root, ".cabx-" + Long.toHexString(System.nanoTime()));
        if (!staging.isDirectory() && !staging.mkdirs()) throw new Exception("无法创建 CAB 临时目录");
        boolean ok = false;
        try {
            if (p != null) p.on(-1, ExeText.t("正在解包 Quantum/多卷 CAB…",
                    "正在解包 Quantum/多卷 CAB…", "Extracting Quantum or multi-volume CAB…"));
            ProcessBuilder pb = new ProcessBuilder(bin.getAbsolutePath(), "-q", "-d",
                    staging.getAbsolutePath(), file.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            final StringBuilder log = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (InputStream in = proc.getInputStream()) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        if (log.length() < 8192) log.append(new String(buf, 0, n, Charset.defaultCharset()));
                    }
                } catch (Exception ignoredException) { Logs.ignore(ignoredException); }
            }, "cabextract-log");
            reader.setDaemon(true);
            reader.start();
            boolean done = proc.waitFor(10, TimeUnit.MINUTES);
            if (!done) {
                proc.destroyForcibly();
                throw new Exception(ExeText.t("CAB 解包超时，已停止", "CAB 解包逾時，已停止", "CAB extraction timed out"));
            }
            int code = proc.exitValue();
            if (code != 0) {
                String msg = log.toString().trim();
                throw new Exception(ExeText.t("CAB 解包失败（" + code + "）" + (msg.isEmpty() ? "" : "：" + msg),
                        "CAB 解包失敗（" + code + "）" + (msg.isEmpty() ? "" : "：" + msg),
                        "CAB extraction failed (" + code + ")" + (msg.isEmpty() ? "" : ": " + msg)));
            }
            final long MAX_TOTAL = 4L * 1024 * 1024 * 1024;
            final long MAX_FILE = Math.max(64L * 1024 * 1024,
                    Math.min(512L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 4));
            final int MAX_FILES = 100000;
            long[] total = {0};
            int[] count = {0};
            moveCabTree(staging, root, total, count, MAX_TOTAL, MAX_FILE, MAX_FILES, p);
            ok = true;
            if (p != null) p.on(-1, ExeText.t("CAB/MSU 解包完成", "CAB/MSU 解包完成", "CAB/MSU extraction complete"));
        } finally {
            deleteRecursive(staging);
            if (!ok) deleteRecursive(staging);
        }
    }

    private static void moveCabTree(File src, File dst, long[] total, int[] count,
                                    long maxTotal, long maxFile, int maxFiles, Progress p) throws Exception {
        moveCabTree(src, dst, "", total, count, maxTotal, maxFile, maxFiles, p);
    }

    private static void moveCabTree(File src, File dst, String prefix, long[] total, int[] count,
                                    long maxTotal, long maxFile, int maxFiles, Progress p) throws Exception {
        File[] children = src.listFiles();
        if (children == null) return;
        for (File child : children) {
            check(p);
            String name = prefix.isEmpty() ? child.getName() : prefix + "/" + child.getName();
            if (child.isDirectory()) {
                File outDir = safeTarget(dst, name);
                if (!outDir.isDirectory() && !outDir.mkdirs()) throw new Exception("无法创建目录：" + outDir.getName());
                moveCabTree(child, dst, name, total, count, maxTotal, maxFile, maxFiles, p);
                child.delete();
            } else if (child.isFile()) {
                if (++count[0] > maxFiles) throw new Exception("CAB 文件数超过上限");
                long size = child.length();
                if (size > maxFile) throw new Exception("CAB 单文件超过上限：" + child.getName());
                total[0] += size;
                if (total[0] > maxTotal) throw new Exception("CAB 解压总量超过上限");
                File out = safeTarget(dst, name);
                File parent = out.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs())
                    throw new Exception("无法创建目录：" + parent.getName());
                ensureFree(parent);
                if (out.exists()) out.delete();
                if (!child.renameTo(out)) {
                    try (InputStream in = new FileInputStream(child); OutputStream os = new FileOutputStream(out)) {
                        byte[] buf = new byte[128 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    }
                    child.delete();
                }
                if (p != null) p.on(-1, ExeText.t("正在整理… " + count[0] + " 个文件",
                        "正在整理… " + count[0] + " 個檔案", "Organizing… " + count[0] + " files"));
            }
        }
    }

    private static void extractCab(File file, File root, Progress p) throws Exception {
        int volumeIndex = cabVolumeIndex(file);
        if (volumeIndex > 0) {
            if (hasFirstCabVolume(file)) {
                Logs.warn("skip cab volume " + volumeIndex + ": " + file.getName(), null);
                return;
            }
            throw new Exception(ExeText.t("这是 CAB 第 " + volumeIndex + " 卷，请选择第 1 卷",
                    "這是 CAB 第 " + volumeIndex + " 卷，請選擇第 1 卷",
                    "This is CAB volume " + volumeIndex + "; select volume 1"));
        }
        if (needsNativeCab(file)) {
            extractCabNative(file, root, p);
            return;
        }
        if (p != null) p.on(-1, ExeText.t("正在解包 CAB/MSU…", "正在解包 CAB/MSU…", "Extracting CAB/MSU…"));
        final long MAX_TOTAL = 4L * 1024 * 1024 * 1024;
        // CabParser 会把单个成员整块交给 saver，上限必须同时受堆内存约束，否则大文件会先 OOM。
        final long MAX_FILE = Math.max(64L * 1024 * 1024,
                Math.min(512L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 4));
        final int MAX_FILES = 100000;
        try {
            dorkbox.cabParser.extractor.CabExtractor probe =
                    new dorkbox.cabParser.extractor.CabExtractor(file, entry -> true, root);
            dorkbox.cabParser.structure.CabFileEntry[] entries = probe.getFiles();
            if (entries != null) {
                if (entries.length > MAX_FILES) throw new Exception("CAB 文件数异常：" + entries.length);
                long total = 0;
                for (dorkbox.cabParser.structure.CabFileEntry e : entries) {
                    long size = Math.max(0, e.getSize());
                    if (size > MAX_FILE) throw new Exception("CAB 单文件异常巨大：" + e.getName());
                    total += size;
                    if (total > MAX_TOTAL) throw new Exception("CAB 解压总量异常巨大，已拦截");
                }
                requireSpace(root, total);
            }
            final long[] total = {0};
            final int[] count = {0};
            final int[] failed = {0};
            dorkbox.cabParser.extractor.CabFileSaver saver =
                    new dorkbox.cabParser.extractor.CabFileSaver() {
                @Override public void save(ByteArrayOutputStream data,
                                           dorkbox.cabParser.structure.CabFileEntry entry) {
                    try {
                        if (++count[0] > MAX_FILES) throw new Exception("CAB 文件数超过上限");
                        long size = data == null ? 0 : data.size();
                        if (size > MAX_FILE) throw new Exception("CAB 单文件超过上限");
                        total[0] += size;
                        if (total[0] > MAX_TOTAL) throw new Exception("CAB 解压总量超过上限");
                        File out = safeTarget(root, entry.getName().replace('\\', '/'));
                        File parent = out.getParentFile();
                        if (parent != null && !parent.isDirectory() && !parent.mkdirs())
                            throw new Exception("无法创建目录：" + parent.getName());
                        ensureFree(parent);
                        try (OutputStream os = new FileOutputStream(out)) { data.writeTo(os); }
                    } catch (Exception e) {
                        failed[0]++;
                        throw new RuntimeException(e.getMessage() == null ? e.toString() : e.getMessage());
                    }
                }
                @Override public int getSucceeded() { return count[0] - failed[0]; }
                @Override public int getFailed() { return failed[0]; }
            };
            boolean ok = new dorkbox.cabParser.extractor.CabExtractor(file, entry -> true, saver).extract();
            if (!ok) throw new Exception("CAB 解包返回失败");
        } catch (Exception ex) {
            throw new Exception(ExeText.t("CAB/MSU 解包失败：" + ex.getMessage(),
                    "CAB/MSU 解包失敗：" + ex.getMessage(),
                    "CAB/MSU extraction failed: " + ex.getMessage()));
        }
        if (p != null) p.on(-1, ExeText.t("CAB/MSU 解包完成", "CAB/MSU 解包完成", "CAB/MSU extraction complete"));
    }

    private static void extractRar(File file, File root, Progress p) throws Exception {
        try (com.github.junrar.Archive archive = new com.github.junrar.Archive(file)) {
            if (archive.isEncrypted() || archive.isPasswordProtected()) {
                throw new Exception(ExeText.t("加密 RAR 暂不支持；请先解压成普通文件。",
                        "加密 RAR 暫不支援；請先解壓成普通檔案。",
                        "Encrypted RAR is not supported; extract it first."));
            }
            java.util.List<com.github.junrar.rarfile.FileHeader> headers = archive.getFileHeaders();
            int total = headers.size();
            int done = 0;
            for (com.github.junrar.rarfile.FileHeader h : headers) {
                check(p);
                String name = h.getFileNameString();
                if (name == null || name.isEmpty()) name = h.getFileNameW();
                if (name == null) { done++; continue; }
                name = name.replace('\\', '/');
                if (name.startsWith("__MACOSX/") || name.equals("__MACOSX")) { done++; continue; }
                File out = safeTarget(root, name);
                if (h.isDirectory()) {
                    if (!out.isDirectory() && !out.mkdirs()) throw new Exception("无法创建目录：" + name);
                }
                else {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.isDirectory()) parent.mkdirs();
                    ensureFree(parent);
                    try (OutputStream os = new FileOutputStream(out)) {
                        archive.extractFile(h, os);
                    }
                }
                done++;
                p.on(35 + (int)(Math.min(100, done * 100 / Math.max(1, total)) * 0.65),
                        ExeText.t("正在解压… " + done + "/" + total,
                                "正在解壓… " + done + "/" + total,
                                "Extracting… " + done + "/" + total));
            }
        }
    }

    private static void extractArchive(File file, File root, String originalName, Progress p) throws Exception {
        String n = originalName == null ? "" : originalName.toLowerCase(java.util.Locale.ENGLISH);
        if (n.endsWith(".zip") || n.endsWith(".msix") || n.endsWith(".msixbundle")
                || n.endsWith(".appx") || n.endsWith(".appxbundle")) {
            extractZip(file, root, p);
        }
        else if (n.endsWith(".7z")) {
            extractSevenZ(file, root, p);
        }
        else if (n.endsWith(".tar")) {
            extractTar(file, root, false, p);
        }
        else if (n.endsWith(".tar.gz") || n.endsWith(".tgz")) {
            extractTar(file, root, true, p);
        }
        else if (n.endsWith(".gz") || n.endsWith(".gzip")) {
            extractGzip(file, root, originalName, p);
        }
        else if (n.endsWith(".rar")) {
            extractRar(file, root, p);
        }
        else if (n.endsWith(".cab") || n.endsWith(".msu")) {
            extractCab(file, root, p);
        }
        else throw new Exception(ExeText.t("不支持的压缩包格式", "不支援的壓縮包格式", "Unsupported archive type"));
    }

    private static void ensureFree(File dir) throws Exception {
        if (dir == null) return;
        long free = dir.getUsableSpace();
        if (free > 0 && free < 64L * 1024 * 1024) {
            throw new Exception(ExeText.t("存储空间不足（少于 64 MB），已停止解压",
                    "儲存空間不足（少於 64 MB），已停止解壓",
                    "Not enough free space (under 64 MB); extraction stopped"));
        }
    }

    private static void extractSevenZ(File file, File root, Progress p) throws Exception {
        try (SevenZFile z = new SevenZFile(file)) {
            int total = 0;
            for (SevenZArchiveEntry e : z.getEntries()) total++;
            int done = 0;
            SevenZArchiveEntry entry;
            while ((entry = z.getNextEntry()) != null) {
                check(p);
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("__MACOSX/") || name.equals("__MACOSX")) { done++; continue; }
                File out = safeTarget(root, name);
                if (entry.isDirectory()) {
                    if (!out.isDirectory() && !out.mkdirs()) throw new Exception("无法创建目录：" + name);
                }
                else {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.isDirectory()) parent.mkdirs();
                    ensureFree(parent);
                    try (OutputStream os = new FileOutputStream(out)) {
                        byte[] buf = new byte[128 * 1024];
                        int n;
                        while ((n = z.read(buf)) > 0) {
                            check(p);
                            os.write(buf, 0, n);
                        }
                    }
                }
                done++;
                p.on(35 + (int)(Math.min(100, done * 100 / Math.max(1, total)) * 0.65),
                        ExeText.t("正在解压… " + done + "/" + total,
                                "正在解壓… " + done + "/" + total,
                                "Extracting… " + done + "/" + total));
            }
        }
    }

    private static void extractTar(File file, File root, boolean gzip, Progress p) throws Exception {
        try (InputStream raw = new FileInputStream(file);
             InputStream in = gzip ? new GzipCompressorInputStream(raw) : raw;
             TarArchiveInputStream tar = new TarArchiveInputStream(in)) {
            TarArchiveEntry entry;
            int done = 0;
            while ((entry = tar.getNextEntry()) != null) {
                check(p);
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("__MACOSX/") || name.equals("__MACOSX")) continue;
                if (entry.isSymbolicLink() || entry.isLink()) continue;
                File out = safeTarget(root, name);
                if (entry.isDirectory()) {
                    if (!out.isDirectory() && !out.mkdirs()) throw new Exception("无法创建目录：" + name);
                }
                else {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.isDirectory()) parent.mkdirs();
                    ensureFree(parent);
                    try (OutputStream os = new FileOutputStream(out)) {
                        byte[] buf = new byte[128 * 1024];
                        int n;
                        while ((n = tar.read(buf)) > 0) {
                            check(p);
                            os.write(buf, 0, n);
                        }
                    }
                }
                done++;
                p.on(-1, ExeText.t("正在解压… " + done, "正在解壓… " + done, "Extracting… " + done));
            }
        }
    }

    private static void extractGzip(File file, File root, String originalName, Progress p) throws Exception {
        String name = originalName == null ? file.getName() : originalName;
        if (name.toLowerCase(java.util.Locale.ENGLISH).endsWith(".gz")) name = name.substring(0, name.length() - 3);
        if (name.toLowerCase(java.util.Locale.ENGLISH).endsWith(".gzip")) name = name.substring(0, name.length() - 5);
        File out = safeTarget(root, name.isEmpty() ? "app.bin" : name);
        ensureFree(out.getParentFile());
        try (InputStream in = new GzipCompressorInputStream(new FileInputStream(file));
             OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[128 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                check(p);
                os.write(buf, 0, n);
            }
        }
        p.on(100, ExeText.t("解压完成", "解壓完成", "Extraction complete"));
    }

    private static File safeTarget(File root, String name) throws Exception {
        File out = new File(root, name);
        String canonicalRoot = root.getCanonicalPath();
        String canonicalOut = out.getCanonicalPath();
        if (!canonicalOut.startsWith(canonicalRoot + File.separator) && !canonicalOut.equals(canonicalRoot)) {
            throw new Exception("压缩包路径非法：" + name);
        }
        return out;
    }

    public static void copyDir(File src, File dest, Progress p) throws Exception {
        if (src == null || !src.exists()) throw new Exception("源文件不存在");
        long total = Math.max(1, dirSize(src));
        long[] done = new long[]{0};
        copyDirInner(src, dest, total, done, p);
    }

    private static void copyDirInner(File src, File dest, long total, long[] done, Progress p) throws Exception {
        if (src.isDirectory()) {
            if (!dest.isDirectory() && !dest.mkdirs()) throw new Exception("无法创建目录：" + dest.getName());
            File[] children = src.listFiles();
            if (children != null) for (File c : children) copyDirInner(c, new File(dest, c.getName()), total, done, p);
        }
        else {
            File parent = dest.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[128 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    check(p);
                    out.write(buf, 0, n);
                    done[0] += n;
                    p.onBytes(done[0], total, ExeText.t("正在复制文件…", "正在複製檔案…", "Copying files…"));
                    p.on((int)Math.min(100, done[0] * 100 / total),
                            ExeText.t("正在复制文件… " + (done[0] / 1024 / 1024) + " MB",
                                    "正在複製檔案… " + (done[0] / 1024 / 1024) + " MB",
                                    "Copying files… " + (done[0] / 1024 / 1024) + " MB"));
                }
            }
        }
    }

    private static void walkCandidates(File dir, List<File> out, int depth) {
        if (depth > 12 || out.size() > 5000) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File f : children) {
            if (f.isDirectory()) {
                String n = f.getName().toLowerCase(Locale.ENGLISH);
                if (n.equals("_commonredist") || n.equals("redist") || n.equals("directx")
                        || n.equals("dotnet") || n.equals("jre") || n.equals("runtime")
                        || n.equals("node_modules") || n.equals(".git") || n.equals("__macosx")) continue;
                walkCandidates(f, out, depth + 1);
            }
            else if (LaunchKind.supported(f) && !isHelper(f.getName())) {
                out.add(f);
            }
        }
    }

    private static boolean isHelper(String name) {
        String n = name.toLowerCase(Locale.ENGLISH);
        return n.startsWith(".execompat_run") || n.startsWith("unins") || n.contains("crashpad_handler")
                || n.contains("unitycrashhandler") || n.equals("dxsetup.exe")
                || n.equals("dxwebsetup.exe") || n.equals("vcredist_x86.exe")
                || n.equals("vcredist_x64.exe") || n.equals("vc_redist.x86.exe")
                || n.equals("vc_redist.x64.exe") || n.startsWith("dotnetfx");
    }

    private static int depth(File root, File f) {
        String r = root.getAbsolutePath();
        String p = f.getAbsolutePath();
        if (!p.startsWith(r)) return 99;
        String rest = p.substring(r.length());
        int n = 0;
        for (int i = 0; i < rest.length(); i++) if (rest.charAt(i) == File.separatorChar) n++;
        return n;
    }

    private static String companionSummary(File root, File launch) {
        if (root == null || !root.isDirectory()) return "";
        int dll = 0, assets = 0, data = 0, config = 0, otherExe = 0;
        ArrayList<String> dirs = new ArrayList<>();
        File[] children = root.listFiles();
        if (children != null) for (File c : children) {
            if (c.isDirectory()) {
                String n = c.getName().toLowerCase(Locale.ENGLISH);
                if (n.equals("resources") || n.equals("data") || n.equals("assets") || n.equals("lib")
                        || n.equals("locales") || n.equals("plugins") || n.equals("jre")
                        || n.equals("runtime") || n.equals("monobleedingedge") || n.equals("game_data")
                        || n.endsWith("_data")) {
                    dirs.add(c.getName());
                }
            }
        }
        ArrayList<File> all = new ArrayList<>();
        walkAll(root, all, 0);
        for (File f : all) {
            if (f.equals(launch)) continue;
            String n = f.getName().toLowerCase(Locale.ENGLISH);
            if (n.endsWith(".dll") || n.endsWith(".ocx") || n.endsWith(".ax")) dll++;
            else if (n.endsWith(".exe") || n.endsWith(".scr") || n.endsWith(".com")) otherExe++;
            else if (n.endsWith(".pak") || n.endsWith(".assets") || n.endsWith(".bundle")
                    || n.endsWith(".uasset") || n.endsWith(".umap") || n.endsWith(".resS".toLowerCase())
                    || n.endsWith(".bank") || n.endsWith(".wad") || n.endsWith(".arc")) assets++;
            else if (n.endsWith(".dat") || n.endsWith(".db") || n.endsWith(".sqlite") || n.endsWith(".sav")) data++;
            else if (n.endsWith(".ini") || n.endsWith(".cfg") || n.endsWith(".conf")
                    || n.endsWith(".json") || n.endsWith(".xml")) config++;
        }
        if (dll == 0 && assets == 0 && data == 0 && config == 0 && otherExe == 0 && dirs.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(ExeText.t("同目录：", "同目錄：", "Companion files: "));
        boolean first = true;
        if (dll > 0) { sb.append(dll).append(" DLL"); first = false; }
        if (otherExe > 0) { if (!first) sb.append(", "); sb.append(otherExe).append(ExeText.t(" 个其他启动文件", " 個其他啟動檔案", " other launch files")); first = false; }
        if (assets > 0) { if (!first) sb.append(", "); sb.append(assets).append(ExeText.t(" 个资源包", " 個資源包", " asset packs")); first = false; }
        if (data > 0) { if (!first) sb.append(", "); sb.append(data).append(ExeText.t(" 个数据文件", " 個資料檔案", " data files")); first = false; }
        if (config > 0) { if (!first) sb.append(", "); sb.append(config).append(ExeText.t(" 个配置", " 個設定", " config files")); first = false; }
        if (!dirs.isEmpty()) { if (!first) sb.append(", "); sb.append(dirs.get(0)); if (dirs.size() > 1) sb.append(" +").append(dirs.size() - 1); }
        return sb.toString();
    }

    private static void walkAll(File dir, List<File> out, int depth) {
        if (depth > 8 || out.size() > 8000) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File c : children) {
            if (c.isDirectory()) {
                String n = c.getName().toLowerCase(Locale.ENGLISH);
                if (n.equals("_commonredist") || n.equals("redist") || n.equals("directx") || n.equals("dotnet")) continue;
                walkAll(c, out, depth + 1);
            }
            else out.add(c);
        }
    }

    private static String joinImports(PeInspector.Info info) {
        if (info == null) return "-";
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String s : info.imports) {
            String low = s.toLowerCase(Locale.ENGLISH);
            if (low.equals("kernel32.dll") || low.equals("user32.dll") || low.equals("gdi32.dll")
                    || low.equals("advapi32.dll") || low.equals("shell32.dll") || low.equals("ole32.dll")
                    || low.equals("oleaut32.dll") || low.equals("comctl32.dll") || low.equals("ntdll.dll")
                    || low.startsWith("api-ms-win-")) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
            if (++n >= 4) break;
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }
}
