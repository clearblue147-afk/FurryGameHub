package com.winlator.execompat;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public final class PeInspector {
    public static final int OK = 0, LIMITED = 1, NO = 2;

    public static final class Info {
        public int verdict = NO;
        public String arch = "?";
        public String reason = "";
        public boolean gui;
        public boolean needsFiles;
        public String fileVersion = "";
        public String productName = "";
        public String company = "";
        public boolean signed;
        public final List<String> imports = new ArrayList<>();
    }

    private static final String[] HARD_BLOCK = {
            "easyanticheat", "battleye", "beservice", "vgk.sys", "vgk.dll",
            "denuvo", "securom", "starforce", "winring0", "ntoskrnl.exe",
            "hal.dll", "mhyprot", "nprotect", "xigncode", "gameguard"
    };

    private static final String[] SOFT_BLOCK = {
            "webview2loader", "mscoree", "dotnetfx", "unityplayer", "d3d12",
            "vulkan-1", "nvapi", "amd_ags", "cuda", "rocm"
    };

    /** Wine 自带、不需要用户额外提供的基础 DLL。 */
    private static final HashSet<String> SYSTEM_DLL = new HashSet<>();
    static {
        String[] names = {
                "kernel32.dll", "user32.dll", "gdi32.dll", "advapi32.dll", "shell32.dll",
                "ole32.dll", "oleaut32.dll", "comctl32.dll", "comdlg32.dll", "winmm.dll",
                "ws2_32.dll", "msvcrt.dll", "ntdll.dll", "shlwapi.dll", "version.dll",
                "uxtheme.dll", "dwmapi.dll", "d3d9.dll", "d3d11.dll", "dxgi.dll",
                "d3dcompiler_43.dll", "d3dcompiler_47.dll", "opengl32.dll", "glu32.dll",
                "wininet.dll", "urlmon.dll", "crypt32.dll", "sechost.dll", "rpcrt4.dll",
                "setupapi.dll", "cfgmgr32.dll", "psapi.dll", "dbghelp.dll", "iphlpapi.dll",
                "netapi32.dll", "userenv.dll", "wtsapi32.dll", "avicap32.dll", "msacm32.dll",
                "oleacc.dll", "imm32.dll", "msimg32.dll", "winspool.drv", "odbc32.dll",
                "mpr.dll", "dnsapi.dll", "bcrypt.dll", "ncrypt.dll", "powrprof.dll",
                "shcore.dll", "combase.dll", "windowscodecs.dll", "propsys.dll",
                "fwpuclnt.dll", "dhcpcsvc.dll", "mswsock.dll", "normaliz.dll",
                "riched20.dll", "riched32.dll", "msxml3.dll", "msxml6.dll", "wintrust.dll",
                "cabinet.dll", "imagehlp.dll", "vcruntime140.dll", "vcruntime140_1.dll",
                "msvcp140.dll", "concrt140.dll", "ucrtbase.dll",
                "api-ms-win-crt-runtime-l1-1-0.dll"
        };
        for (String s : names) SYSTEM_DLL.add(s);
    }

    private PeInspector() {}

    public static Info inspect(File file) {
        Info info = new Info();
        if (file == null || !file.isFile()) {
            info.reason = ExeText.t("文件不存在", "檔案不存在", "File not found");
            return info;
        }

        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            if (raf.length() < 64) {
                info.reason = ExeText.t("文件过小，不是有效 EXE", "檔案過小，不是有效 EXE", "Too small to be a valid EXE");
                return info;
            }
            byte[] dos = new byte[64];
            raf.readFully(dos);
            if (dos[0] != 'M' || dos[1] != 'Z') {
                info.reason = ExeText.t("不是 Windows PE 程序", "不是 Windows PE 程式", "Not a Windows PE executable");
                return info;
            }

            int peOffset = readIntLE(dos, 0x3C);
            if (peOffset <= 0 || peOffset > raf.length() - 24) {
                info.reason = ExeText.t("DOS 头异常，可能是 16 位程序", "DOS 頭異常，可能是 16 位元程式", "Invalid DOS header; possibly 16-bit");
                return info;
            }

            raf.seek(peOffset);
            byte[] pe = new byte[24];
            raf.readFully(pe);
            if (!(pe[0] == 'P' && pe[1] == 'E' && pe[2] == 0 && pe[3] == 0)) {
                info.reason = ExeText.t("没有 PE 头，可能是 16 位 DOS 程序", "沒有 PE 頭，可能是 16 位元 DOS 程式", "No PE header; possibly 16-bit DOS");
                return info;
            }

            int machine = readShortLE(pe, 4);
            int numSections = readShortLE(pe, 6);
            int optionalSize = readShortLE(pe, 20);
            int characteristics = readShortLE(pe, 22);
            boolean exe = (characteristics & 0x0002) != 0;

            byte[] opt = new byte[Math.min(optionalSize, 240)];
            raf.seek(peOffset + 24);
            raf.readFully(opt);

            int magic = readShortLE(opt, 0);
            int subsystem = readShortLE(opt, 68);
            info.gui = subsystem == 2;
            int dataDir = magic == 0x20B ? 112 : 96;
            if (opt.length >= dataDir + 40) {
                int certOffset = readIntLE(opt, dataDir + 32);
                int certSize = readIntLE(opt, dataDir + 36);
                info.signed = certOffset > 0 && certSize > 0;
            }

            switch (machine) {
                case 0x014C: info.arch = "x86"; break;
                case 0x8664: info.arch = "x64"; break;
                case 0xAA64: info.arch = "ARM64"; break;
                default: info.arch = "0x" + Integer.toHexString(machine).toUpperCase(Locale.ENGLISH); break;
            }

            if (!exe) {
                info.verdict = NO;
                info.reason = ExeText.t("这是 DLL，不是可执行程序", "這是 DLL，不是可執行程式", "This is a DLL, not an executable");
                return info;
            }
            if (machine == 0xAA64) {
                info.verdict = NO;
                info.reason = ExeText.t("ARM64 原生 Windows 程序，当前引擎不支持", "ARM64 原生 Windows 程式，目前引擎不支援", "ARM64-native Windows app; the engine cannot run it");
                return info;
            }
            if (machine != 0x014C && machine != 0x8664) {
                info.verdict = NO;
                info.reason = ExeText.t("非 x86/x64 架构", "非 x86/x64 架構", "Unsupported architecture");
                return info;
            }
            if (subsystem == 1) {
                info.verdict = NO;
                info.reason = ExeText.t("内核/原生子系统程序，不能在 Wine 中运行", "核心/原生子系統程式，不能在 Wine 中執行", "Native/kernel subsystem app; cannot run under Wine");
                return info;
            }
            if (magic != 0x10B && magic != 0x20B) {
                info.verdict = NO;
                info.reason = ExeText.t("未知 PE 可选头", "未知 PE 可選頭", "Unknown PE optional header");
                return info;
            }

            // 读导入表：判断有没有非系统 DLL，帮助用户区分“单文件”与“依赖同目录文件”。
            try {
                List<String> deps = readImports(raf, peOffset, optionalSize, numSections, magic);
                if (!deps.isEmpty()) {
                    HashSet<String> uniq = new HashSet<>();
                    for (String d : deps) {
                        String key = d.toLowerCase(Locale.ENGLISH);
                        if (uniq.add(key)) info.imports.add(d);
                    }
                    for (String d : info.imports) {
                        if (!isSystemDll(d)) info.needsFiles = true;
                    }
                }
            }
            catch (Exception ignoredException0) { Logs.ignore(ignoredException0); }

            readVersionInfo(file, info);
            String head = readHead(file, 2 * 1024 * 1024).toLowerCase(Locale.ENGLISH);
            for (String key : HARD_BLOCK) {
                if (head.contains(key)) {
                    info.verdict = NO;
                    info.reason = ExeText.t("检测到驱动/反作弊/DRM 特征：" + key,
                            "檢測到驅動/反作弊/DRM 特徵：" + key,
                            "Driver, anti-cheat or DRM marker: " + key);
                    return info;
                }
            }

            for (String key : SOFT_BLOCK) {
                if (head.contains(key)) {
                    info.verdict = LIMITED;
                    info.reason = ExeText.t("检测到高风险依赖：" + key + "；可能只能部分运行",
                            "檢測到高風險依賴：" + key + "；可能只能部分執行",
                            "Risky dependency: " + key + "; partial compatibility expected");
                    return info;
                }
            }

            info.verdict = OK;
            if (info.needsFiles) {
                info.reason = ExeText.t("未发现明显阻断特征；但依赖外部 DLL：" + shortList(info.imports)
                                + "，单文件导入可能缺少同目录文件。",
                        "未發現明顯阻斷特徵；但依賴外部 DLL：" + shortList(info.imports)
                                + "，單檔匯入可能缺少同目錄檔案。",
                        "No hard blocker detected, but it imports external DLLs: " + shortList(info.imports)
                                + ". A single-file import may miss companion files.");
            }
            else {
                info.reason = ExeText.t("未发现明显阻断特征；可导入后实测。",
                        "未發現明顯阻斷特徵；可匯入後實測。",
                        "No hard blocker detected. Test after import.");
            }
            return info;
        }
        catch (Exception e) {
            info.verdict = NO;
            info.reason = ExeText.t("无法读取 PE 头：" + e.getMessage(),
                    "無法讀取 PE 頭：" + e.getMessage(),
                    "Cannot read PE header: " + e.getMessage());
            return info;
        }
    }

    /** 读取 PE 导入表里的 DLL 名；不依赖额外的原生库。 */
    private static List<String> readImports(RandomAccessFile raf, int peOffset, int optionalSize,
                                            int numSections, int magic) throws Exception {
        ArrayList<String> out = new ArrayList<>();
        int dirOff = magic == 0x20B ? 112 : 96;
        int importEntry = dirOff + 8; // data directory[1]
        raf.seek(peOffset + 24 + importEntry);
        int importRva = readInt(raf);
        int importSize = readInt(raf);
        if (importRva == 0 || importSize == 0 || numSections <= 0 || numSections > 96) return out;

        long sectionTable = (long)peOffset + 24 + optionalSize;
        int sectionCount = 0;
        int[] va = new int[96];
        int[] vsize = new int[96];
        int[] raw = new int[96];
        int[] rawSize = new int[96];
        for (int i = 0; i < numSections; i++) {
            raf.seek(sectionTable + i * 40L);
            raf.skipBytes(8);
            int vSize = readInt(raf);
            int vAddr = readInt(raf);
            int rSize = readInt(raf);
            int rPtr = readInt(raf);
            if (vAddr == 0) continue;
            va[sectionCount] = vAddr;
            vsize[sectionCount] = Math.max(vSize, rSize);
            raw[sectionCount] = rPtr;
            rawSize[sectionCount] = rSize;
            sectionCount++;
        }

        int descOff = rvaToOffset(importRva, va, vsize, raw, rawSize, sectionCount);
        if (descOff < 0) return out;
        for (int i = 0; i < 128; i++) {
            raf.seek(descOff + i * 20L);
            raf.skipBytes(12);
            int nameRva = readInt(raf);
            if (nameRva == 0) break;
            int nameOff = rvaToOffset(nameRva, va, vsize, raw, rawSize, sectionCount);
            if (nameOff < 0) continue;
            String name = readCString(raf, nameOff, 260);
            if (!name.isEmpty()) out.add(name);
        }
        return out;
    }

    private static int rvaToOffset(int rva, int[] va, int[] vsize, int[] raw, int[] rawSize, int count) {
        for (int i = 0; i < count; i++) {
            if (rva >= va[i] && rva < va[i] + vsize[i]) {
                int delta = rva - va[i];
                if (delta >= rawSize[i] && rawSize[i] > 0) return -1;
                return raw[i] + delta;
            }
        }
        return -1;
    }

    private static String readCString(RandomAccessFile raf, long off, int max) {
        StringBuilder sb = new StringBuilder();
        try {
            raf.seek(off);
            for (int i = 0; i < max; i++) {
                int c = raf.read();
                if (c < 0 || c == 0) break;
                if (c >= 32 && c < 127) sb.append((char)c);
            }
        }
        catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
        return sb.toString();
    }

    private static int readInt(RandomAccessFile raf) throws Exception {
        int a = raf.read();
        int b = raf.read();
        int c = raf.read();
        int d = raf.read();
        if (a < 0 || b < 0 || c < 0 || d < 0) return 0;
        return a | (b << 8) | (c << 16) | (d << 24);
    }

    public static boolean isSystemDll(String name) {
        String n = name.toLowerCase(Locale.ENGLISH);
        if (SYSTEM_DLL.contains(n)) return true;
        return n.startsWith("api-ms-win-") || n.startsWith("ext-ms-");
    }

    private static String shortList(List<String> names) {
        if (names == null || names.isEmpty()) return "-";
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String s : names) {
            if (isSystemDll(s)) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
            if (++n >= 3) break;
        }
        if (sb.length() == 0) return "-";
        int more = 0;
        for (String s : names) if (!isSystemDll(s)) more++;
        if (more > 3) sb.append(" +").append(more - 3);
        return sb.toString();
    }

    private static void readVersionInfo(File file, Info info) {
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
                byte[] buf = new byte[64 * 1024];
                long left = Math.min(raf.length(), 4L * 1024 * 1024);
                while (left > 0) {
                    int n = (int)Math.min(buf.length, left);
                    raf.readFully(buf, 0, n);
                    bos.write(buf, 0, n);
                    left -= n;
                }
            }
            String text = new String(bos.toByteArray(), StandardCharsets.UTF_16LE);
            info.fileVersion = versionValue(text, "FileVersion");
            info.productName = versionValue(text, "ProductName");
            info.company = versionValue(text, "CompanyName");
        } catch (Exception ignoredException2) { Logs.ignore(ignoredException2); }
    }

    private static String versionValue(String text, String key) {
        int from = 0;
        while (true) {
            int i = text.indexOf(key, from);
            if (i < 0) return "";
            int p = i + key.length();
            while (p < text.length() && (text.charAt(p) == '\u0000' || Character.isWhitespace(text.charAt(p)))) p++;
            StringBuilder sb = new StringBuilder();
            while (p < text.length() && sb.length() < 96) {
                char c = text.charAt(p++);
                if (c == '\u0000' || c < 0x20) break;
                sb.append(c);
            }
            String v = sb.toString().trim();
            if (!v.isEmpty() && !v.equals(key)) return v;
            from = i + 1;
        }
    }

    private static String readHead(File file, int max) {
        StringBuilder sb = new StringBuilder();
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            byte[] buf = new byte[64 * 1024];
            long left = Math.min(raf.length(), max);
            while (left > 0) {
                int n = (int)Math.min(buf.length, left);
                raf.readFully(buf, 0, n);
                sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                left -= n;
            }
        }
        catch (Exception ignoredException3) { Logs.ignore(ignoredException3); }
        return sb.toString();
    }

    private static int readShortLE(byte[] b, int off) {
        if (off + 2 > b.length) return 0;
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static int readIntLE(byte[] b, int off) {
        if (off + 4 > b.length) return 0;
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8) | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }
}
