package com.clearblue.translator;

import java.util.ArrayList;
import java.util.List;

/** 字幕结构：srt / vtt 保留序号与时间轴；ass / ssa 保留 Dialogue 前缀字段。 */
public final class Subtitles {
    public static final class Cue {
        public String meta;   // srt 的序号+时间行，或 ass 的 Dialogue: 前缀
        public String text;
        Cue(String m, String t) { meta = m; text = t; }
    }

    public String kind; // srt / vtt / ass
    private final List<Cue> cues = new ArrayList<>();

    public static boolean supported(String name) {
        String n = name == null ? "" : name.toLowerCase();
        return n.endsWith(".srt") || n.endsWith(".vtt") || n.endsWith(".ass") || n.endsWith(".ssa");
    }

    public static String ext(String name) {
        int i = name == null ? -1 : name.lastIndexOf('.');
        return i < 0 ? ".srt" : name.substring(i);
    }

    public static Subtitles parse(String text, String name) {
        Subtitles s = new Subtitles();
        String n = name == null ? "" : name.toLowerCase();
        if (n.endsWith(".ass") || n.endsWith(".ssa")) {
            s.kind = "ass";
            for (String line : text.split("\n", -1)) {
                if (line.startsWith("Dialogue:")) {
                    int c = 0;
                    int cut = -1;
                    for (int i = 0; i < line.length(); i++) {
                        if (line.charAt(i) == ',') {
                            c++;
                            if (c == 9) { cut = i; break; }
                        }
                    }
                    if (cut > 0) {
                        s.cues.add(new Cue(line.substring(0, cut + 1), line.substring(cut + 1)));
                    } else {
                        s.cues.add(new Cue(line, ""));
                    }
                } else {
                    s.cues.add(new Cue(line, null));
                }
            }
            return s;
        }
        s.kind = n.endsWith(".vtt") ? "vtt" : "srt";
        String[] blocks = text.split("\n\\s*\n");
        for (String b : blocks) {
            String[] lines = b.split("\n", -1);
            if (lines.length == 0) continue;
            int t = -1;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].contains("-->")) { t = i; break; }
            }
            if (t < 0) continue;
            StringBuilder meta = new StringBuilder();
            for (int i = 0; i <= t; i++) {
                if (meta.length() > 0) meta.append('\n');
                meta.append(lines[i]);
            }
            StringBuilder body = new StringBuilder();
            for (int i = t + 1; i < lines.length; i++) {
                if (body.length() > 0) body.append('\n');
                body.append(lines[i]);
            }
            s.cues.add(new Cue(meta.toString(), body.toString()));
        }
        return s;
    }

    public String render(String[] translated) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cues.size(); i++) {
            Cue c = cues.get(i);
            if (c.text == null) {
                sb.append(c.meta);
            } else {
                sb.append(c.meta);
                if (!"ass".equals(kind)) sb.append('\n');
                String out = (translated != null && i < translated.length && translated[i] != null)
                        ? translated[i] : c.text;
                sb.append(out);
            }
            if ("srt".equals(kind) || "vtt".equals(kind)) sb.append("\n\n");
            else sb.append('\n');
        }
        return sb.toString();
    }

    public int size() { return cues.size(); }
    public String cueText(int i) { return cues.get(i).text; }
}
