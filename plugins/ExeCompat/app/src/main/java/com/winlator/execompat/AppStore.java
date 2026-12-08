package com.winlator.execompat;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AppStore {
    public static final class AppEntry {
        public String id;
        public String name;
        /** 兼容旧字段：启动文件路径。 */
        public String path;
        public String rootPath;
        public String launchPath;
        public String runnerPath;
        public String launchName;
        public String kind;
        public String mode;
        public String arch;
        public int verdict;
        public String reason;
        public boolean needsFiles;
        public String depNote;
        public long size;
        public long time;
        public boolean isPublic;
        public String hash;
        public int containerId = -1;
        public String containerPath;
        public String args;
        public String cwd;
        public String env;
        public String screenSize;
        public String dxWrapper;
        public String box64Preset;
        public String fileVersion;
        public String company;
        /** PE 安全目录是否带 Authenticode 证书表。 */
        public boolean signed;
        public int authState = Authenticode.NONE;
        public String authDetail = "";
        /** LNK 快捷方式解析出的目标路径。 */
        public String targetPath;
        /** 从 PE 资源提取的 PNG 图标路径；空表示使用默认图标。 */
        public String iconPath;
        public String sourceUri;
        public long lastRun;
        public String publicTreeUri;
        public String publicDirName;
        public String publicUri;
        /** 旧版直接路径移动到公共目录前，本地副本的路径；用于批量恢复。 */
        public String localRootPath;

        public File root() {
            String p = rootPath != null && !rootPath.isEmpty() ? rootPath : path;
            return new File(p == null ? "" : p);
        }

        public File launch() {
            String p = launchPath != null && !launchPath.isEmpty() ? launchPath : path;
            return new File(p == null ? "" : p);
        }

        public File runner() {
            if (runnerPath != null && !runnerPath.isEmpty()) return new File(runnerPath);
            return launch();
        }
    }

    private final Context context;
    private Runnable onSaveError;

    public AppStore(Context context) {
        this.context = context.getApplicationContext();
    }

    public void setOnSaveError(Runnable callback) {
        onSaveError = callback;
    }

    public synchronized List<AppEntry> load() {
        ArrayList<AppEntry> list = new ArrayList<>();
        File f = file();
        File bak = backupFile();
        try {
            if (!f.isFile() && bak.isFile()) f = bak;
            if (!f.isFile()) return list;
            JSONArray arr = new JSONArray(read(f));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                AppEntry e = new AppEntry();
                e.path = o.optString("path", "");
                e.id = o.optString("id", "old-" + i);
                e.name = o.optString("name", "");
                e.rootPath = o.optString("rootPath", e.path);
                e.launchPath = o.optString("launchPath", e.path);
                e.runnerPath = o.optString("runnerPath", e.launchPath);
                e.launchName = o.optString("launchName", new File(e.launchPath).getName());
                e.kind = o.optString("kind", LaunchKind.of(e.launchPath));
                e.mode = o.optString("mode", "single");
                e.arch = o.optString("arch", "?");
                e.verdict = o.optInt("verdict", 2);
                e.reason = o.optString("reason", "");
                e.needsFiles = o.optBoolean("needsFiles", false);
                e.depNote = o.optString("depNote", "");
                e.size = o.optLong("size");
                e.time = o.optLong("time");
                e.isPublic = o.optBoolean("isPublic", false);
                e.hash = o.optString("hash", "");
                e.containerId = o.optInt("containerId", -1);
                e.containerPath = o.optString("containerPath", "");
                e.args = o.optString("args", "");
                e.cwd = o.optString("cwd", "");
                e.env = o.optString("env", "");
                e.screenSize = o.optString("screenSize", "");
                e.dxWrapper = o.optString("dxWrapper", "");
                e.box64Preset = o.optString("box64Preset", "");
                e.fileVersion = o.optString("fileVersion", "");
                e.company = o.optString("company", "");
                e.signed = o.optBoolean("signed", false);
                e.authState = o.optInt("authState", e.signed ? Authenticode.CHAIN_OK : Authenticode.NONE);
                e.authDetail = o.optString("authDetail", "");
                e.targetPath = o.optString("targetPath", "");
                e.iconPath = o.optString("iconPath", "");
                e.sourceUri = o.optString("sourceUri", "");
                e.lastRun = o.optLong("lastRun");
                e.publicTreeUri = o.optString("publicTreeUri", "");
                e.publicDirName = o.optString("publicDirName", "");
                e.publicUri = o.optString("publicUri", "");
                e.localRootPath = o.optString("localRootPath", "");
                list.add(e);
            }
        }
        catch (Exception ignoredException0) { Logs.ignore(ignoredException0);
            try {
                if (bak.isFile()) list.clear();
                if (bak.isFile()) {
                    JSONArray arr = new JSONArray(read(bak));
                    for (int i = 0; i < arr.length(); i++) list.add(fromJson(arr.getJSONObject(i), i));
                }
            }
            catch (Exception ignoredException1) { Logs.ignore(ignoredException1); }
        }
        Collections.sort(list, (a, b) -> Long.compare(b.time, a.time));
        return list;
    }

    public synchronized void save(List<AppEntry> list) {
        File f = file();
        File tmp = new File(context.getFilesDir(), "execompat_apps.json.tmp");
        File bak = backupFile();
        try {
            JSONArray arr = new JSONArray();
            for (AppEntry e : list) arr.put(toJson(e));
            write(tmp, arr.toString());
            if (f.isFile()) {
                if (bak.isFile()) bak.delete();
                if (!f.renameTo(bak)) copy(f, bak);
            }
            if (!tmp.renameTo(f)) {
                copy(tmp, f);
                tmp.delete();
            }
        }
        catch (Exception ignoredException2) { Logs.ignore(ignoredException2);
            try {
                if (tmp.isFile()) copy(tmp, f);
                if (tmp.isFile()) tmp.delete();
            }
            catch (Exception ignoredException3) { Logs.ignore(ignoredException3); }
            Runnable cb = onSaveError;
            if (cb != null) cb.run();
        }
    }

    public File importsDir() {
        File dir = new File(context.getExternalFilesDir(null), "imports");
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    /** 只删 JSON，不碰任何程序文件。 */
    public void clearRecords() {
        file().delete();
        backupFile().delete();
    }

    /** 删除本插件私有目录和公共目录里的副本；不碰容器。 */
    public void deleteLocalCopies() {
        for (AppEntry e : load()) {
            if ("container".equals(e.mode)) continue;
            try {
                File root = e.root();
                if (root.isDirectory()) PackageImporter.deleteRecursive(root);
                else root.delete();
            } catch (Exception ignoredException4) { Logs.ignore(ignoredException4); }
        }
    }

    public void clear() {
        deleteLocalCopies();
        clearRecords();
    }

    private File file() {
        return new File(context.getFilesDir(), "execompat_apps.json");
    }

    private File backupFile() {
        return new File(context.getFilesDir(), "execompat_apps.json.bak");
    }

    private static JSONObject toJson(AppEntry e) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", e.id);
        o.put("name", e.name);
        o.put("path", e.path);
        o.put("rootPath", e.rootPath);
        o.put("launchPath", e.launchPath);
        o.put("runnerPath", e.runnerPath);
        o.put("launchName", e.launchName);
        o.put("kind", e.kind);
        o.put("mode", e.mode);
        o.put("arch", e.arch);
        o.put("verdict", e.verdict);
        o.put("reason", e.reason);
        o.put("needsFiles", e.needsFiles);
        o.put("depNote", e.depNote);
        o.put("size", e.size);
        o.put("time", e.time);
        o.put("isPublic", e.isPublic);
        o.put("hash", e.hash);
        o.put("containerId", e.containerId);
        o.put("containerPath", e.containerPath);
        o.put("args", e.args);
        o.put("cwd", e.cwd);
        o.put("env", e.env);
        o.put("screenSize", e.screenSize);
        o.put("dxWrapper", e.dxWrapper);
        o.put("box64Preset", e.box64Preset);
        o.put("fileVersion", e.fileVersion);
        o.put("company", e.company);
        o.put("signed", e.signed);
        o.put("authState", e.authState);
        o.put("authDetail", e.authDetail);
        o.put("targetPath", e.targetPath);
        o.put("iconPath", e.iconPath);
        o.put("sourceUri", e.sourceUri);
        o.put("lastRun", e.lastRun);
        o.put("publicTreeUri", e.publicTreeUri);
        o.put("publicDirName", e.publicDirName);
        o.put("publicUri", e.publicUri);
        o.put("localRootPath", e.localRootPath);
        return o;
    }

    public static AppEntry fromJson(JSONObject o, int i) throws Exception {
        AppEntry e = new AppEntry();
        e.path = o.optString("path", "");
        e.id = o.optString("id", "old-" + i);
        e.name = o.optString("name", "");
        e.rootPath = o.optString("rootPath", e.path);
        e.launchPath = o.optString("launchPath", e.path);
        e.runnerPath = o.optString("runnerPath", e.launchPath);
        e.launchName = o.optString("launchName", new File(e.launchPath).getName());
        e.kind = o.optString("kind", LaunchKind.of(e.launchPath));
        e.mode = o.optString("mode", "single");
        e.arch = o.optString("arch", "?");
        e.verdict = o.optInt("verdict", 2);
        e.reason = o.optString("reason", "");
        e.needsFiles = o.optBoolean("needsFiles", false);
        e.depNote = o.optString("depNote", "");
        e.size = o.optLong("size");
        e.time = o.optLong("time");
        e.isPublic = o.optBoolean("isPublic", false);
        e.hash = o.optString("hash", "");
        e.containerId = o.optInt("containerId", -1);
        e.containerPath = o.optString("containerPath", "");
        e.args = o.optString("args", "");
        e.cwd = o.optString("cwd", "");
        e.env = o.optString("env", "");
        e.screenSize = o.optString("screenSize", "");
        e.dxWrapper = o.optString("dxWrapper", "");
        e.box64Preset = o.optString("box64Preset", "");
        e.fileVersion = o.optString("fileVersion", "");
        e.company = o.optString("company", "");
        e.signed = o.optBoolean("signed", false);
        e.authState = o.optInt("authState", e.signed ? Authenticode.CHAIN_OK : Authenticode.NONE);
        e.authDetail = o.optString("authDetail", "");
        e.targetPath = o.optString("targetPath", "");
        e.iconPath = o.optString("iconPath", "");
        e.sourceUri = o.optString("sourceUri", "");
        e.lastRun = o.optLong("lastRun");
        e.publicTreeUri = o.optString("publicTreeUri", "");
        e.publicDirName = o.optString("publicDirName", "");
        e.publicUri = o.optString("publicUri", "");
        e.localRootPath = o.optString("localRootPath", "");
        return e;
    }

    private static String read(File f) throws Exception {
        byte[] b = new byte[(int)f.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { in.read(b); }
        return new String(b, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static void write(File f, String s) throws Exception {
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            out.write(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static void copy(File src, File dst) throws Exception {
        try (java.io.FileInputStream in = new java.io.FileInputStream(src);
             java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
