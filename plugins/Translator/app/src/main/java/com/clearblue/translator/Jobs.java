package com.clearblue.translator;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 大文件 / 多文件后台任务：逐块读写，内存不随文件变大；进度同步给灵动岛。 */
public final class Jobs {
    public static final class Job {
        public int id;
        public String name;
        public long total;
        public long done;
        public long start;
        public String status = "准备中";
        public String output;
        public volatile boolean cancel;
        public long eta() {
            if (done <= 0 || total <= 0) return -1;
            long used = System.currentTimeMillis() - start;
            return Math.max(0, used * (total - done) / done);
        }
        public int pct() {
            if (total <= 0) return status.equals("完成") ? 100 : 0;
            return (int) Math.min(100, done * 100 / total);
        }
    }

    private static final List<Job> list = new ArrayList<>();
    private static final ExecutorService ex = Executors.newFixedThreadPool(2);
    private static Context app;
    private static int seq = 1;

    public static synchronized void init(Context c) {
        app = c.getApplicationContext();
        if (!list.isEmpty()) return;
        try {
            String raw = app.getSharedPreferences("jobs_state", Context.MODE_PRIVATE)
                    .getString("list", "[]");
            org.json.JSONArray arr = new org.json.JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Job j = new Job();
                j.id = o.optInt("id", seq++);
                j.name = o.optString("name", "未命名");
                j.total = o.optLong("total", 0);
                j.done = o.optLong("done", 0);
                j.start = o.optLong("start", System.currentTimeMillis());
                j.output = o.optString("output", "");
                j.status = "上次任务已中断";
                list.add(j);
            }
        } catch (Throwable ignored) {}
    }

    public static synchronized List<Job> all() { return new ArrayList<>(list); }

    public static synchronized int activeCount() {
        int n = 0;
        for (Job j : list) {
            if ("翻译中".equals(j.status) || "准备中".equals(j.status)) n++;
        }
        return n;
    }

    public static synchronized int activePct() {
        int n = 0, p = 0;
        for (Job j : list) {
            if ("翻译中".equals(j.status) || "准备中".equals(j.status)) {
                n++; p += j.pct();
            }
        }
        return n == 0 ? 0 : p / n;
    }

    public static synchronized Job find(int id) {
        for (Job j : list) if (j.id == id) return j;
        return null;
    }

    public static synchronized void removeDone() {
        for (int i = list.size() - 1; i >= 0; i--) {
            if ("完成".equals(list.get(i).status) || "已取消".equals(list.get(i).status)
                    || "失败".equals(list.get(i).status)) list.remove(i);
        }
        push();
    }

    public static Job start(final Context c, final Uri uri, final String name,
                            final String target, final String source) {
        init(c);
        final Job job = new Job();
        synchronized (Jobs.class) {
            job.id = seq++;
            job.name = name;
            job.start = System.currentTimeMillis();
            list.add(job);
        }
        push();
        JobService.ensure(c);
        ex.execute(new Runnable() {
            @Override public void run() { exec(job, c, uri, name, target, source); }
        });
        return job;
    }

    private static void exec(Job job, Context c, Uri uri, String name, String target, String source) {
        BufferedReader br = null;
        FileOutputStream out = null;
        try {
            long size = 0;
            try {
                android.database.Cursor cur = c.getContentResolver().query(uri, null, null, null, null);
                if (cur != null) {
                    int idx = cur.getColumnIndex(android.provider.OpenableColumns.SIZE);
                    if (cur.moveToFirst() && idx >= 0) size = cur.getLong(idx);
                    cur.close();
                }
            } catch (Throwable ignored) {}
            job.total = size;

            String orig = TxtIo.path(c, uri);
            String ext = name.toLowerCase(Locale.ROOT).endsWith(".txt") ? ".txt" : Subtitles.ext(name);
            String base = name;
            if (base.toLowerCase(Locale.ROOT).endsWith(ext)) base = base.substring(0, base.length() - ext.length());
            File targetFile;
            String fileName = base + "_翻译结果_" + target + ext;
            File parent = orig == null ? null : new File(orig).getParentFile();
            if (parent != null && parent.isDirectory() && parent.canWrite()) {
                targetFile = new File(parent, fileName);
            } else {
                targetFile = new File(TxtIo.publicDir(), fileName);
            }
            int n = 1;
            String stem = fileName;
            String tail = "";
            int dot = fileName.lastIndexOf('.');
            if (dot > 0) { stem = fileName.substring(0, dot); tail = fileName.substring(dot); }
            while (targetFile.exists()) {
                targetFile = new File(targetFile.getParentFile(), stem + " (" + (++n) + ")" + tail);
            }
            out = new FileOutputStream(targetFile);
            job.output = targetFile.getAbsolutePath();
            job.status = "翻译中";
            push();

            br = new BufferedReader(new InputStreamReader(
                    c.getContentResolver().openInputStream(uri), "UTF-8"), 8192);
            StringBuilder buf = new StringBuilder();
            String line;
            long read = 0;
            while ((line = br.readLine()) != null) {
                if (job.cancel) break;
                read += line.getBytes("UTF-8").length + 1;
                buf.append(line).append('\n');
                if (buf.length() >= 900) {
                    String translated = chunk(c, buf.toString(), source, target);
                    if (translated == null) throw new RuntimeException("没有可用通道");
                    out.write(translated.getBytes("UTF-8"));
                    buf.setLength(0);
                    job.done = read;
                    if (job.total <= 0) job.total = Math.max(read, 1);
                    push();
                }
            }
            if (buf.length() > 0 && !job.cancel) {
                String translated = chunk(c, buf.toString(), source, target);
                if (translated == null) throw new RuntimeException("没有可用通道");
                out.write(translated.getBytes("UTF-8"));
                job.done = read;
                if (job.total <= 0) job.total = Math.max(read, 1);
            }
            out.flush();
            job.status = job.cancel ? "已取消" : "完成";
            job.done = job.total > 0 ? job.total : job.done;
        } catch (Throwable t) {
            job.status = "失败：" + t.getClass().getSimpleName();
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
            try { if (out != null) out.close(); } catch (Throwable ignored) {}
            push();
        }
    }

    private static String chunk(Context c, String text, String source, String target) {
        if ("auto".equals(source)) {
            if (Detect.mixed(text)) {
                StringBuilder sb = new StringBuilder();
                for (String part : text.split("\\n", -1)) {
                    if (part.trim().length() == 0) { sb.append(part).append('\n'); continue; }
                    String sl = Detect.guess(part);
                    String r = Endpoints.translate(part, sl, target, null);
                    if (r == null) return null;
                    sb.append(Store.applyGlossary(c, r)).append('\n');
                }
                return sb.toString();
            }
            return Endpoints.translate(text, "auto", target, null);
        }
        return Endpoints.translate(text, source, target, null);
    }

    public static void push() {
        JSONArray arr = new JSONArray();
        JSONArray state = new JSONArray();
        synchronized (Jobs.class) {
            for (Job j : list) {
                if ("完成".equals(j.status) || "已取消".equals(j.status)
                        || j.status.startsWith("失败")) continue;
                JSONObject o = new JSONObject();
                try {
                    o.put("id", j.id); o.put("name", j.name); o.put("total", j.total);
                    o.put("done", j.done); o.put("start", j.start);
                    o.put("output", j.output == null ? "" : j.output);
                    state.put(o);
                } catch (Throwable ignored) {}
            }
            for (Job j : list) {
                if ("完成".equals(j.status) || "已取消".equals(j.status)) continue;
                JSONObject o = new JSONObject();
                try {
                    o.put("name", j.name);
                    o.put("pct", j.pct());
                    o.put("eta", j.eta());
                    o.put("status", j.status);
                    arr.put(o);
                } catch (Throwable ignored) {}
            }
        }
        if (app == null) return;
        try {
            app.getSharedPreferences("jobs_state", Context.MODE_PRIVATE).edit()
                    .putString("list", state.toString()).apply();
        } catch (Throwable ignored) {}
        try {
            Intent i = new Intent("com.clearblue.dynamicisland.TASK");
            i.setPackage("com.clearblue.dynamicisland");
            i.putExtra("page", "task");
            i.putExtra("tasks", arr.toString());
            JSONObject page = new JSONObject();
            page.put("title", "翻译任务");
            page.put("items", arr);
            i.putExtra("page_data", page.toString());
            i.putExtra("token", app.getSharedPreferences("island", Context.MODE_PRIVATE)
                    .getString("token", ""));
            app.sendBroadcast(i);
        } catch (Throwable ignored) {}
    }
}
