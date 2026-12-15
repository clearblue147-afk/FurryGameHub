package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Environment;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 导出源文件中的文字字幕轨。只处理系统能读出的文本轨，图像字幕不冒充文字。 */
final class SubtitleExport {
    private SubtitleExport() {}

    static String run(Context c, Uri uri, String sourceName) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(c, uri, null);
            int exported = 0;
            int imageTracks = 0;
            StringBuilder names = new StringBuilder();
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("image/") || mime.contains("pgs") || mime.contains("vobsub")) {
                    imageTracks++;
                    continue;
                }
                if (!isText(mime)) continue;
                String lang = f.containsKey(MediaFormat.KEY_LANGUAGE)
                        ? f.getString(MediaFormat.KEY_LANGUAGE) : "";
                String base = sourceName == null || sourceName.length() == 0 ? "subtitle" : sourceName;
                int dot = base.lastIndexOf('.');
                if (dot > 0) base = base.substring(0, dot);
                String ext = mime.contains("ttml") ? ".xml" : ".srt";
                File dir = c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) dir = c.getFilesDir();
                File out = new File(dir, base + (lang.length() > 0 ? "-" + lang : "") + "-字幕" + (exported + 1) + ext);
                writeTrack(ex, i, mime, out);
                exported++;
                if (names.length() > 0) names.append("、");
                names.append(out.getName());
            }
            if (exported == 0) {
                if (imageTracks > 0) return "这个文件只有图像字幕，没有可导出的文字字幕";
                return "这个文件没有字幕轨";
            }
            return "已导出 " + exported + " 条字幕：" + names;
        } finally {
            ex.release();
        }
    }

    private static boolean isText(String mime) {
        return mime.startsWith("text/")
                || mime.equals("application/x-subrip")
                || mime.equals("application/ttml+xml")
                || mime.contains("subrip") || mime.contains("ttml") || mime.contains("webvtt");
    }

    private static void writeTrack(MediaExtractor ex, int track, String mime, File out) throws Exception {
        ex.selectTrack(track);
        List<long[]> times = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        ByteBuffer buf = ByteBuffer.allocate(256 * 1024);
        while (true) {
            buf.clear();
            int size = ex.readSampleData(buf, 0);
            long time = ex.getSampleTime();
            if (size < 0 || time < 0) break;
            byte[] data = new byte[size];
            buf.position(0);
            buf.get(data, 0, size);
            String text = new String(data, "UTF-8").replace("\u0000", "").trim();
            if (text.length() > 0) {
                times.add(new long[]{time, 0});
                texts.add(text);
            }
            ex.advance();
        }
        ex.unselectTrack(track);
        if (texts.isEmpty()) throw new IllegalStateException("字幕轨是空的");
        for (int i = 0; i < times.size(); i++) {
            times.get(i)[1] = i + 1 < times.size() ? times.get(i + 1)[0]
                    : times.get(i)[0] + 2_000_000L;
        }
        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(out), "UTF-8"));
        try {
            if (mime.contains("ttml") || mime.contains("webvtt")) {
                for (String t : texts) { w.write(t); w.newLine(); }
            } else {
                for (int i = 0; i < texts.size(); i++) {
                    w.write(String.valueOf(i + 1)); w.newLine();
                    w.write(stamp(times.get(i)[0]) + " --> " + stamp(times.get(i)[1])); w.newLine();
                    w.write(texts.get(i)); w.newLine(); w.newLine();
                }
            }
        } finally {
            w.close();
        }
    }

    private static String stamp(long us) {
        long ms = us / 1000;
        long h = ms / 3600000; ms %= 3600000;
        long m = ms / 60000; ms %= 60000;
        long s = ms / 1000; ms %= 1000;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, ms);
    }
}
