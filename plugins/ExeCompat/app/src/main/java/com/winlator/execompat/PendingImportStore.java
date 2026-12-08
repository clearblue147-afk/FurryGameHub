package com.winlator.execompat;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 导入任务日志：进程被杀/重启后至少能提示并重试未完成的导入。 */
public final class PendingImportStore {
    public static final class Task {
        public String mode;
        public String uri;
        public String name;
        public long time;
        public long bytesDone;
        public long bytesTotal;
        public int percent = -1;
        public String state = "pending";
        public String root = "";
        public long updatedAt;

        public Task() {}
        public Task(String mode, String uri, String name) {
            this.mode = mode;
            this.uri = uri;
            this.name = name;
            this.time = System.currentTimeMillis();
            this.updatedAt = time;
        }
    }

    private final Context context;

    public PendingImportStore(Context context) {
        this.context = context.getApplicationContext();
    }

    private File file() {
        return new File(context.getFilesDir(), "execompat_pending.json");
    }

    public synchronized List<Task> load() {
        ArrayList<Task> out = new ArrayList<>();
        File f = file();
        if (!f.isFile()) return out;
        try {
            String text = read(f);
            JSONArray arr = new JSONArray(text);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Task t = new Task();
                t.mode = o.optString("mode", "single");
                t.uri = o.optString("uri", "");
                t.name = o.optString("name", "");
                t.time = o.optLong("time");
                t.bytesDone = o.optLong("bytesDone");
                t.bytesTotal = o.optLong("bytesTotal");
                t.percent = o.optInt("percent", -1);
                t.state = o.optString("state", "pending");
                t.root = o.optString("root", "");
                t.updatedAt = o.optLong("updatedAt", t.time);
                if (!t.uri.isEmpty()) out.add(t);
            }
        } catch (Exception ignoredException0) { Logs.ignore(ignoredException0); }
        return out;
    }

    public synchronized void update(String uri, int percent, long done, long total, String state, String root) {
        if (uri == null || uri.isEmpty()) return;
        List<Task> list = load();
        boolean changed = false;
        for (Task t : list) {
            if (!uri.equals(t.uri)) continue;
            if (percent >= 0) t.percent = percent;
            if (done >= 0) t.bytesDone = done;
            if (total >= 0) t.bytesTotal = total;
            if (state != null && !state.isEmpty()) t.state = state;
            if (root != null && !root.isEmpty()) t.root = root;
            t.updatedAt = System.currentTimeMillis();
            changed = true;
        }
        if (changed) save(list);
    }

    public synchronized void add(Task task) {
        if (task == null || task.uri == null || task.uri.isEmpty()) return;
        List<Task> list = load();
        for (Task t : list) {
            if (task.uri.equals(t.uri) && task.mode.equals(t.mode)) return;
        }
        list.add(task);
        save(list);
    }

    public synchronized void remove(String uri) {
        if (uri == null || uri.isEmpty()) return;
        List<Task> list = load();
        for (int i = list.size() - 1; i >= 0; i--) {
            Task t = list.get(i);
            if (uri.equals(t.uri)) list.remove(i);
        }
        save(list);
    }

    public synchronized void clear() {
        file().delete();
    }

    private synchronized void save(List<Task> list) {
        File f = file();
        File tmp = new File(context.getFilesDir(), "execompat_pending.json.tmp");
        try {
            JSONArray arr = new JSONArray();
            for (Task t : list) {
                JSONObject o = new JSONObject();
                o.put("mode", t.mode);
                o.put("uri", t.uri);
                o.put("name", t.name);
                o.put("time", t.time);
                o.put("bytesDone", t.bytesDone);
                o.put("bytesTotal", t.bytesTotal);
                o.put("percent", t.percent);
                o.put("state", t.state);
                o.put("root", t.root);
                o.put("updatedAt", t.updatedAt);
                arr.put(o);
            }
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(f)) {
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                }
                tmp.delete();
            }
        } catch (Exception ignoredException1) { Logs.ignore(ignoredException1);
            if (tmp.isFile()) tmp.delete();
        }
    }

    private static String read(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = in.read(b);
            if (n <= 0) return "";
            return new String(b, 0, n, StandardCharsets.UTF_8);
        }
    }
}
