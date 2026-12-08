package com.winlator.execompat;

import com.winlator.container.Container;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 从 Wine system.reg/user.reg 反向找已安装程序：Uninstall、App Paths、Applications、Run、MUI cache。 */
public final class PrefixRegistry {
    public static final class Item {
        public String name;
        public File exe;
        public String version = "";
        public String publisher = "";
        public String installDate = "";
    }

    private PrefixRegistry() {}

    public static List<Item> scan(Container c) {
        return c == null ? new ArrayList<>() : scanRoot(c.getRootDir());
    }

    static List<Item> scanRoot(File root) {
        ArrayList<Item> out = new ArrayList<>();
        if (root == null) return out;
        File[] regs = {new File(root, "system.reg"), new File(root, "user.reg"), new File(root, ".wine/system.reg"), new File(root, ".wine/user.reg")};
        for (File reg : regs) if (reg.isFile()) parse(reg, new File(root, ".wine/drive_c"), out);
        return out;
    }

    private static void parse(File reg, File driveC, List<Item> out) {
        String section = "";
        String displayName = "", displayIcon = "", installLocation = "";
        String displayVersion = "", publisher = "", installDate = "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(reg), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("[")) {
                    flushUninstall(section, displayName, displayIcon, installLocation, displayVersion, publisher, installDate, driveC, out);
                    int end = line.indexOf(']');
                    section = end > 1 ? line.substring(1, end) : "";
                    displayName = displayIcon = installLocation = displayVersion = publisher = installDate = "";
                    continue;
                }
                String[] kv = splitValue(line);
                if (kv == null) continue;
                String key = kv[0], val = kv[1];
                String low = section.toLowerCase(Locale.ENGLISH);
                if (low.contains("uninstall")) {
                    if (key.equalsIgnoreCase("DisplayName")) displayName = unquote(val);
                    else if (key.equalsIgnoreCase("DisplayIcon")) displayIcon = unquote(val);
                    else if (key.equalsIgnoreCase("InstallLocation")) installLocation = unquote(val);
                    else if (key.equalsIgnoreCase("DisplayVersion")) displayVersion = unquote(val);
                    else if (key.equalsIgnoreCase("Publisher")) publisher = unquote(val);
                    else if (key.equalsIgnoreCase("InstallDate")) installDate = unquote(val);
                } else if (low.contains("\\app paths\\")) {
                    if (key.equals("@") || key.equals("")) add(out, extractExe(val), appName(section), driveC);
                } else if (low.contains("\\applications\\") && (low.endsWith("\\command") || low.endsWith("\\command"))) {
                    if (key.equals("@") || key.equals("")) add(out, extractExe(val), appName(section), driveC);
                } else if (low.endsWith("\\run") || low.endsWith("\\runonce")) {
                    add(out, extractExe(val), key.equals("@") ? appName(section) : key, driveC);
                } else if (low.contains("mui cache") || low.contains("\\muicache")) {
                    add(out, extractExe(key), unquote(val), driveC);
                }
            }
            flushUninstall(section, displayName, displayIcon, installLocation, displayVersion, publisher, installDate, driveC, out);
        } catch (Exception e) { Logs.warn("registry " + reg.getName(), e); }
    }

    private static void flushUninstall(String section, String name, String icon, String location,
                                       String version, String publisher, String installDate,
                                       File driveC, List<Item> out) {
        if (section == null || !section.toLowerCase(Locale.ENGLISH).contains("uninstall")) return;
        String exePath = extractExe(icon);
        if (exePath.isEmpty() && !location.isEmpty()) {
            File dir = windowsPath(location, driveC);
            File[] fs = dir == null ? null : dir.listFiles();
            if (fs != null) for (File f : fs) if (f.isFile() && f.getName().toLowerCase(Locale.ENGLISH).endsWith(".exe")) { exePath = f.getAbsolutePath(); break; }
        }
        add(out, exePath, name, driveC, version, publisher, installDate);
    }

    private static void add(List<Item> out, String exePath, String name, File driveC) {
        add(out, exePath, name, driveC, "", "", "");
    }

    private static void add(List<Item> out, String exePath, String name, File driveC,
                            String version, String publisher, String installDate) {
        if (exePath == null) return;
        String p = exePath.trim().replace("\"", "");
        if (p.isEmpty()) return;
        if (!p.toLowerCase(Locale.ENGLISH).endsWith(".exe")) return;
        File exe = windowsPath(p, driveC);
        if (exe == null || !exe.isFile()) return;
        String abs = exe.getAbsolutePath();
        for (Item it : out) if (it.exe != null && it.exe.getAbsolutePath().equals(abs)) return;
        Item item = new Item();
        item.name = name == null || name.trim().isEmpty() ? exe.getName().replaceFirst("(?i)\\.exe$", "") : name.trim();
        item.exe = exe;
        item.version = version == null ? "" : version;
        item.publisher = publisher == null ? "" : publisher;
        item.installDate = installDate == null ? "" : installDate;
        out.add(item);
    }

    private static String appName(String section) {
        int p = section.lastIndexOf('\\');
        if (p < 0 || p + 1 >= section.length()) return "";
        String n = section.substring(p + 1);
        if (n.toLowerCase(Locale.ENGLISH).endsWith(".exe")) n = n.substring(0, n.length() - 4);
        return n;
    }

    /** 从 DisplayIcon/Commands/Run 值里取出可执行文件路径，去掉参数、引号和图标索引。 */
    private static String extractExe(String value) {
        String s = unquote(value);
        if (s.isEmpty()) return "";
        if (s.charAt(0) == '"') {
            int end = s.indexOf('"', 1);
            if (end > 1) s = s.substring(1, end);
        } else {
            int q = s.indexOf(".exe", 0);
            if (q < 0) q = s.toLowerCase(Locale.ENGLISH).indexOf(".exe");
            if (q >= 0) s = s.substring(0, q + 4);
        }
        int comma = s.lastIndexOf(',');
        if (comma > 0 && comma > s.lastIndexOf('\\') && comma > s.lastIndexOf('/')) s = s.substring(0, comma);
        int pct = s.indexOf('%');
        if (pct > 0 && pct > s.lastIndexOf('\\') && pct > s.lastIndexOf('/')) s = s.substring(0, pct).trim();
        return s.trim();
    }

    private static File windowsPath(String path, File driveC) {
        String p = path.trim().replace("\"", "");
        if (p.length() < 3 || p.charAt(1) != ':' || (p.charAt(2) != '\\' && p.charAt(2) != '/')) return null;
        String rel = p.substring(3).replace('\\', File.separatorChar).replace('/', File.separatorChar);
        return new File(driveC, rel);
    }

    private static String[] splitValue(String line) {
        int eq = line.indexOf('=');
        if (eq <= 0) return null;
        if (line.startsWith("@=")) return new String[]{"@", line.substring(2)};
        if (!line.startsWith("\"")) return null;
        int close = line.indexOf('"', 1);
        if (close < 0 || close > eq) return null;
        String key = line.substring(1, close);
        String val = line.substring(eq + 1);
        return new String[]{key, val};
    }

    private static String unquote(String s) {
        s = s.trim();
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') s = s.substring(1, s.length() - 1);
        return s.replace("\\\\", "\\").replace("\\\"", "\"");
    }
}
