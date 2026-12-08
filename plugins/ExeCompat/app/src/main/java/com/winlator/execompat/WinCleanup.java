package com.winlator.execompat;

import com.winlator.container.Container;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 清掉 Wine 前缀里那些“装了也永远不点”的捆绑 demo：
 * winemine（扫雷）、winefile（Wine 自带文件管理器）、Internet Explorer / Windows Media Player 的空壳，
 * 以及开始菜单里指向它们的快捷方式。
 *
 * 只删名单里明确列出的东西，系统 DLL、Wine 运行所需组件一概不动。
 */
public final class WinCleanup {

    private WinCleanup() {}

    /** 相对 C: 盘根目录的路径，文件或目录都可以。 */
    private static final String[] TARGETS = {
            "windows/system32/winemine.exe",
            "windows/system32/winefile.exe",
            "windows/system32/wineconsole.exe",
            "Program Files/Internet Explorer",
            "Program Files (x86)/Internet Explorer",
            "Program Files/Windows Media Player",
            "Program Files (x86)/Windows Media Player",
            "Program Files/Windows NT/Accessories/wordpad.exe",
            "Program Files/Common Files/Wine",
    };

    /** 开始菜单里属于上面这些程序的快捷方式，按文件名匹配。 */
    private static final String[] LNK_KEYS = {
            "winemine.lnk", "winefile.lnk", "notepad.lnk", "wordpad.lnk",
            "internet explorer.lnk", "windows media player.lnk", "wine help.lnk",
    };

    public static final class Result {
        public final List<String> removed = new ArrayList<>();
        public final List<String> failed = new ArrayList<>();
        public long bytes;
        public long beforeFree;
        public long afterFree;

        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append("清理 ").append(removed.size()).append(" 项，释放 ").append(LinuxSystem.humanSize(bytes));
            if (!failed.isEmpty()) sb.append("；").append(failed.size()).append(" 项没删掉");
            return sb.toString();
        }
    }

    public static File driveC(Container c) {
        if (c == null) return null;
        File f = new File(c.getRootDir(), ".wine/drive_c");
        return f.isDirectory() ? f : null;
    }

    /** 预扫描：返回存在且可删的条目（用于页面显示体积）。 */
    public static List<String[]> scan(Container c) {
        List<String[]> out = new ArrayList<>();
        File root = driveC(c);
        if (root == null) return out;
        for (String rel : TARGETS) {
            File f = new File(root, rel);
            if (f.exists()) out.add(new String[]{rel, f.isDirectory() ? "目录" : "文件",
                    LinuxSystem.humanSize(LinuxSystem.dirSize(f))});
        }
        for (File lnk : startMenuLinks(root)) {
            out.add(new String[]{relative(root, lnk), "快捷方式", LinuxSystem.humanSize(lnk.length())});
        }
        return out;
    }

    public static Result clean(Container c) {
        Result r = new Result();
        File root = driveC(c);
        if (root == null) return r;
        r.beforeFree = root.getUsableSpace();

        for (String rel : TARGETS) {
            File f = new File(root, rel);
            if (!f.exists()) continue;
            long size = LinuxSystem.dirSize(f);
            LinuxSystem.deleteTree(f);
            if (f.exists()) r.failed.add(rel);
            else { r.removed.add(rel); r.bytes += size; }
        }

        for (File lnk : startMenuLinks(root)) {
            long size = lnk.length();
            if (lnk.delete()) { r.removed.add(relative(root, lnk)); r.bytes += size; }
            else r.failed.add(relative(root, lnk));
        }

        r.afterFree = root.getUsableSpace();
        return r;
    }

    private static List<File> startMenuLinks(File driveC) {
        List<File> out = new ArrayList<>();
        File[] roots = {
                new File(driveC, "ProgramData/Microsoft/Windows/Start Menu/Programs"),
                new File(driveC, "users"),
        };
        for (File dir : roots) {
            if (!dir.isDirectory()) continue;
            if (dir.getName().equals("users")) {
                File[] users = dir.listFiles();
                if (users == null) continue;
                for (File u : users) {
                    collect(new File(u, "Start Menu/Programs"), out);
                    // 桌面上的扫雷/winefile 快捷方式也一起清，Windows 原生桌面会直接显示这些图标。
                    collect(new File(u, "Desktop"), out);
                }
            } else {
                collect(dir, out);
            }
        }
        return out;
    }

    private static void collect(File dir, List<File> out) {
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) collect(f, out);
            else {
                String n = f.getName().toLowerCase(java.util.Locale.US);
                for (String k : LNK_KEYS) {
                    if (n.equals(k)) { out.add(f); break; }
                }
            }
        }
    }

    private static String relative(File root, File f) {
        String a = root.getAbsolutePath();
        String b = f.getAbsolutePath();
        return b.startsWith(a) ? b.substring(a.length() + 1) : b;
    }
}
