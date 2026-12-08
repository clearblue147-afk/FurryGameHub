package com.winlator.execompat;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 启动前把容器 system32/SysWOW64 中同名的非系统 DLL 补到程序目录。 */
public final class DllFiller {
    public static final class Result {
        public int copied;
        public int missing;
        public String arch = "?";
        public String detail = "";
    }

    private DllFiller() {}

    private static File findFile(File dir, String name) {
        if (dir == null || name == null) return null;
        File exact = new File(dir, name);
        if (exact.isFile()) return exact;
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) {
            if (f.isFile() && f.getName().equalsIgnoreCase(name)) return f;
        }
        return null;
    }

    public static Result fill(File exe, File prefixRoot) {
        Result r = new Result();
        if (exe == null || !exe.isFile() || prefixRoot == null) return r;
        PeInspector.Info info = PeInspector.inspect(exe);
        if (info.imports.isEmpty()) return r;
        File dir = exe.getParentFile();
        if (dir == null) return r;
        List<File> bases = searchBases(prefixRoot, info.arch);
        r.arch = info.arch;
        StringBuilder missing = new StringBuilder();
        for (String name : info.imports) {
            if (PeInspector.isSystemDll(name)) continue;
            File local = findFile(dir, name);
            if (local != null && local.isFile()) continue;
            File found = null;
            for (File base : bases) {
                found = findFile(base, name);
                if (found != null) break;
            }
            if (found == null) {
                if (missing.length() > 0) missing.append(", ");
                missing.append(name);
                r.missing++;
                continue;
            }
            try {
                copy(found, new File(dir, name));
                r.copied++;
            } catch (Exception e) {
                Logs.warn("copy DLL " + name, e);
                if (missing.length() > 0) missing.append(", ");
                missing.append(name);
                r.missing++;
            }
        }
        if (r.copied > 0) {
            r.detail = ExeText.t("已自动补齐 " + r.copied + " 个 DLL",
                    "已自動補齊 " + r.copied + " 個 DLL",
                    "Auto-filled " + r.copied + " DLL(s)");
        }
        if (r.missing > 0) {
            String m = ExeText.t("仍缺：" + missing,
                    "仍缺：" + missing,
                    "Still missing: " + missing);
            r.detail = r.detail.isEmpty() ? m : r.detail + "；" + m;
        }
        return r;
    }

    /** 32 位程序优先 SysWOW64，64 位程序优先 system32；目录反了会把错误位数的 DLL 补进去。 */
    static List<File> searchBases(File prefixRoot, String arch) {
        ArrayList<File> bases = new ArrayList<>();
        File drive = new File(prefixRoot, ".wine/drive_c");
        if ("x86".equalsIgnoreCase(arch)) {
            bases.add(new File(drive, "windows/SysWOW64"));
            bases.add(new File(drive, "windows/system32"));
        } else {
            bases.add(new File(drive, "windows/system32"));
            bases.add(new File(drive, "windows/SysWOW64"));
        }
        return bases;
    }

    private static void copy(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] b = new byte[64 * 1024];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        }
    }
}
