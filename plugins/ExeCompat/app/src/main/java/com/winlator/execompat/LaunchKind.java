package com.winlator.execompat;

import java.io.File;
import java.util.Locale;

/** 可被导入并作为启动入口的 Windows 文件类型。 */
public final class LaunchKind {
    public static final String EXE = "EXE";
    public static final String MSI = "MSI";
    public static final String BAT = "BAT";
    public static final String CMD = "CMD";
    public static final String LNK = "LNK";
    public static final String SCR = "SCR";
    public static final String CPL = "CPL";
    public static final String JAR = "JAR";
    public static final String PY = "PY";
    public static final String PYW = "PYW";
    public static final String COM = "COM";
    public static final String SWF = "SWF";
    public static final String AIR = "AIR";
    public static final String VBS = "VBS";
    public static final String JS = "JS";
    public static final String WSF = "WSF";
    public static final String HTA = "HTA";
    public static final String PS1 = "PS1";
    public static final String PS1M = "PSM1";
    public static final String MSIX = "MSIX";
    public static final String APPX = "APPX";
    public static final String MSU = "MSU";
    public static final String CAB = "CAB";

    private LaunchKind() {}

    public static String of(String path) {
        if (path == null) return "";
        String name = path.toLowerCase(Locale.ENGLISH);
        if (name.endsWith(".exe")) return EXE;
        if (name.endsWith(".msi") || name.endsWith(".msp")) return MSI;
        if (name.endsWith(".msix") || name.endsWith(".msixbundle")) return MSIX;
        if (name.endsWith(".appx") || name.endsWith(".appxbundle")) return APPX;
        if (name.endsWith(".msu")) return MSU;
        if (name.endsWith(".cab")) return CAB;
        if (name.endsWith(".bat")) return BAT;
        if (name.endsWith(".cmd")) return CMD;
        if (name.endsWith(".lnk")) return LNK;
        if (name.endsWith(".scr")) return SCR;
        if (name.endsWith(".cpl")) return CPL;
        if (name.endsWith(".jar")) return JAR;
        if (name.endsWith(".pyw")) return PYW;
        if (name.endsWith(".py")) return PY;
        if (name.endsWith(".com")) return COM;
        if (name.endsWith(".swf")) return SWF;
        if (name.endsWith(".air")) return AIR;
        if (name.endsWith(".vbs") || name.endsWith(".vbe")) return VBS;
        if (name.endsWith(".js") || name.endsWith(".jse")) return JS;
        if (name.endsWith(".wsf") || name.endsWith(".wsh")) return WSF;
        if (name.endsWith(".hta")) return HTA;
        if (name.endsWith(".psm1")) return PS1M;
        if (name.endsWith(".ps1")) return PS1;
        return "";
    }

    public static boolean supported(File f) {
        return f != null && f.isFile() && !of(f.getName()).isEmpty();
    }

    public static int priority(String kind) {
        if (EXE.equals(kind)) return 0;
        if (MSI.equals(kind)) return 1;
        if (BAT.equals(kind) || CMD.equals(kind)) return 2;
        if (LNK.equals(kind)) return 3;
        if (JAR.equals(kind)) return 4;
        if (PY.equals(kind) || PYW.equals(kind)) return 5;
        if (SCR.equals(kind)) return 6;
        if (CPL.equals(kind)) return 7;
        if (AIR.equals(kind) || SWF.equals(kind)) return 8;
        if (HTA.equals(kind) || VBS.equals(kind) || JS.equals(kind) || WSF.equals(kind)) return 9;
        if (PS1.equals(kind) || PS1M.equals(kind)) return 10;
        if (COM.equals(kind)) return 11;
        if (MSIX.equals(kind) || APPX.equals(kind) || MSU.equals(kind) || CAB.equals(kind)) return 12;
        return 20;
    }

    /** 需要 shell 宿主或额外运行时，不能保证容器里已经安装。 */
    public static boolean needsHost(String kind) {
        return MSI.equals(kind) || JAR.equals(kind) || PY.equals(kind) || PYW.equals(kind)
                || CPL.equals(kind) || SWF.equals(kind) || AIR.equals(kind)
                || VBS.equals(kind) || JS.equals(kind) || WSF.equals(kind)
                || HTA.equals(kind) || PS1.equals(kind) || PS1M.equals(kind)
                || MSIX.equals(kind) || APPX.equals(kind) || MSU.equals(kind) || CAB.equals(kind);
    }

    public static boolean isScript(String kind) {
        return BAT.equals(kind) || CMD.equals(kind) || VBS.equals(kind) || JS.equals(kind)
                || WSF.equals(kind) || HTA.equals(kind) || PS1.equals(kind) || PS1M.equals(kind);
    }

    public static String label(String kind) {
        if (EXE.equals(kind)) return ExeText.t("Windows 程序", "Windows 程式", "Windows app");
        if (MSI.equals(kind)) return ExeText.t("MSI 安装包", "MSI 安裝包", "MSI installer");
        if (BAT.equals(kind) || CMD.equals(kind)) return ExeText.t("批处理启动器", "批次啟動器", "Batch launcher");
        if (LNK.equals(kind)) return ExeText.t("快捷方式", "捷徑", "Shortcut");
        if (JAR.equals(kind)) return "Java / JAR";
        if (PY.equals(kind) || PYW.equals(kind)) return "Python";
        if (SCR.equals(kind)) return ExeText.t("屏幕保护程序", "螢幕保護程式", "Screen saver");
        if (CPL.equals(kind)) return ExeText.t("控制面板项", "控制台項目", "Control panel item");
        if (SWF.equals(kind) || AIR.equals(kind)) return ExeText.t("Flash / AIR 程序", "Flash / AIR 程式", "Flash / AIR app");
        if (PS1.equals(kind) || PS1M.equals(kind)) return "PowerShell";
        if (VBS.equals(kind) || JS.equals(kind) || WSF.equals(kind)) return ExeText.t("脚本", "指令碼", "Script");
        if (HTA.equals(kind)) return "HTA";
        if (COM.equals(kind)) return ExeText.t("DOS 程序", "DOS 程式", "DOS program");
        if (MSIX.equals(kind) || APPX.equals(kind)) return ExeText.t("MSIX/APPX 应用包", "MSIX/APPX 應用包", "MSIX/APPX package");
        if (MSU.equals(kind)) return ExeText.t("Windows 更新包", "Windows 更新包", "Windows update package");
        if (CAB.equals(kind)) return ExeText.t("CAB 压缩包", "CAB 壓縮包", "CAB archive");
        return kind == null ? "?" : kind;
    }
}
