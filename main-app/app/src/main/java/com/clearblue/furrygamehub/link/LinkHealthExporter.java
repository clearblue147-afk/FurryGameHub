package com.clearblue.furrygamehub.link;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.Context;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

/**
 * 把 LinkStore 里的全部结果流式写成 CSV + JSON，避免四万条一次性进内存。
 * CSV 给表格软件，JSON 给脚本或创作者做二次处理。
 */
public final class LinkHealthExporter {

    private LinkHealthExporter() {}

    public static File[] writeAll(final Context c, final Map<String, LinkHealth.Target> titles) throws Exception {
        return write(c, titles, 0);
    }

    /** 导出指定历史轮次；文件独立性用于避免和当前结果混在一起。 */
    public static File[] writeArchive(final Context c, final Map<String, LinkHealth.Target> titles,
                                      final long round) throws Exception {
        return write(c, titles, round);
    }

    private static File[] write(final Context c, final Map<String, LinkHealth.Target> titles,
                                final long round) throws Exception {
        File dir = new File(c.getCacheDir(), "link-export");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("无法创建导出目录");
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new Date());
        String tag = round > 0 ? "-round-" + round : "";
        File csv = new File(dir, "FGH-link-health" + tag + "-" + stamp + ".csv");
        File json = new File(dir, "FGH-link-health" + tag + "-" + stamp + ".json");
        final SimpleDateFormat time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
        final int[] n = {0};

        BufferedWriter cw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(csv), "UTF-8"));
        try {
            cw.write('\ufeff');
            cw.write("名称,分类,页面,链接,状态,HTTP,说明,检测时间,重试次数\r\n");
            LinkStore.RowSink csvSink = new LinkStore.RowSink() {
                @Override public void row(LinkHealth.Result r) {
                    try {
                        LinkHealth.Target t = titles == null ? null : titles.get(r.url);
                        cw.write(csv(title(r, t)));
                        cw.write(',');
                        cw.write(csv(section(r, t)));
                        cw.write(',');
                        cw.write(csv(page(r, t)));
                        cw.write(',');
                        cw.write(csv(r.url));
                        cw.write(',');
                        cw.write(csv(LinkHealth.statusLabel(c, r.status)));
                        cw.write(',');
                        cw.write(String.valueOf(r.code));
                        cw.write(',');
                        cw.write(csv(r.message));
                        cw.write(',');
                        cw.write(csv(r.checkedAt > 0 ? time.format(new Date(r.checkedAt)) : ""));
                        cw.write(',');
                        cw.write(String.valueOf(r.retries));
                        cw.write("\r\n");
                        n[0]++;
                    } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthExporter"); }
                }
            };
            if (round > 0) LinkStore.get(c).forEachArchive(round, csvSink);
            else LinkStore.get(c).forEach(csvSink);
        } finally {
            try { cw.close(); } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthExporter"); }
        }

        BufferedWriter jw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(json), "UTF-8"));
        try {
            jw.write("[\n");
            final boolean[] first = {true};
            LinkStore.RowSink jsonSink = new LinkStore.RowSink() {
                @Override public void row(LinkHealth.Result r) {
                    try {
                        LinkHealth.Target t = titles == null ? null : titles.get(r.url);
                        if (!first[0]) jw.write(",\n");
                        first[0] = false;
                        jw.write("{\"title\":\"");
                        jw.write(json(title(r, t)));
                        jw.write("\",\"section\":\"");
                        jw.write(json(section(r, t)));
                        jw.write("\",\"page\":\"");
                        jw.write(json(page(r, t)));
                        jw.write("\",\"url\":\"");
                        jw.write(json(r.url));
                        jw.write("\",\"status\":\"");
                        jw.write(json(r.status));
                        jw.write("\",\"status_label\":\"");
                        jw.write(json(LinkHealth.statusLabel(c, r.status)));
                        jw.write("\",\"http\":");
                        jw.write(String.valueOf(r.code));
                        jw.write(",\"message\":\"");
                        jw.write(json(r.message));
                        jw.write("\",\"checked_at\":");
                        jw.write(String.valueOf(r.checkedAt));
                        jw.write(",\"checked_at_text\":\"");
                        jw.write(json(r.checkedAt > 0 ? time.format(new Date(r.checkedAt)) : ""));
                        jw.write("\",\"retries\":");
                        jw.write(String.valueOf(r.retries));
                        jw.write('}');
                    } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthExporter"); }
                }
            };
            if (round > 0) LinkStore.get(c).forEachArchive(round, jsonSink);
            else LinkStore.get(c).forEach(jsonSink);
            jw.write("\n]\n");
        } finally {
            try { jw.close(); } catch (Exception ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "LinkHealthExporter"); }
        }

        if (n[0] == 0) {
            csv.delete();
            json.delete();
            throw new IOException("还没有检测结果");
        }
        return new File[]{csv, json};
    }

    private static String title(LinkHealth.Result r, LinkHealth.Target t) {
        if (r != null && r.title != null && r.title.length() > 0) return r.title;
        return t == null ? "" : t.title;
    }

    private static String section(LinkHealth.Result r, LinkHealth.Target t) {
        if (r != null && r.section != null && r.section.length() > 0) return r.section;
        return t == null ? "" : t.section;
    }

    private static String page(LinkHealth.Result r, LinkHealth.Target t) {
        if (r != null && r.page != null && r.page.length() > 0) return r.page;
        return t == null ? "" : t.page;
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.indexOf('"') >= 0 || s.indexOf(',') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    private static String json(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch));
                    else b.append(ch);
            }
        }
        return b.toString();
    }
}
