package com.clearblue.svgstudio;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 把代码区里的矢量图形重新读回 VectorScene。
 * 只解析本插件自己写入的 vector 块，或者带 data-vector-layer 的图层组，
 * 避免把导入 SVG 里的几百条无关图形误当成可编辑图层。
 */
public final class VectorCodeParser {
    private static final String START = "<!-- vector-shape:start -->";
    private static final String END = "<!-- vector-shape:end -->";

    private static final Pattern GROUP = Pattern.compile(
            "<g\\b[^>]*data-vector-layer\\b[^>]*>(.*?)</g>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static final Pattern SHAPE = Pattern.compile(
            "<(path|polygon|polyline|rect|circle|line|ellipse)\\b[^>]*>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static final Pattern NUMBER = Pattern.compile(
            "[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

    private VectorCodeParser() {}

    /** 返回 null 表示当前代码没有矢量块，调用方应保留原来的矢量草稿。 */
    public static VectorScene parse(String code) {
        if (code == null) return null;
        String body = null;
        int a = code.indexOf(START);
        if (a >= 0) {
            int b = code.indexOf(END, a);
            if (b > a) body = code.substring(a + START.length(), b);
        }
        if (body == null) {
            if (code.indexOf("data-vector-layer") < 0) return null;
            body = code;
        }

        VectorScene scene = new VectorScene();
        Matcher gm = GROUP.matcher(body);
        boolean grouped = false;
        while (gm.find()) {
            grouped = true;
            String open = gm.group();
            int gt = open.indexOf('>');
            String groupTag = gt >= 0 ? open.substring(0, gt + 1) : open;
            boolean fill = fillOf(groupTag);
            int before = scene.layers.size();
            parseShapes(gm.group(1), fill, colorOf(groupTag, ""), scene);
            if (scene.layers.size() == before) {
                // 空图层也保留，切回代码再回矢量时图层条不会少一层。
                VectorShape empty = new VectorShape();
                empty.color = colorOf(groupTag, "");
                scene.layers.add(empty);
            }
        }
        if (!grouped) parseShapes(body, true, "", scene);
        scene.ensure();
        return scene;
    }

    private static void parseShapes(String src, boolean defaultFill, String inheritedColor,
                                    VectorScene scene) {
        if (src == null) return;
        Matcher m = SHAPE.matcher(src);
        while (m.find()) {
            String tag = m.group();
            String name = m.group(1).toLowerCase();
            String fillAttr = attr(tag, "fill");
            boolean filled = fillAttr == null ? defaultFill
                    : !fillAttr.trim().equalsIgnoreCase("none");
            String color = colorOf(tag, inheritedColor);
            if (name.equals("path")) {
                String d = attr(tag, "d");
                if (d == null || d.trim().isEmpty()) continue;
                for (VectorShape s : parsePath(d, filled)) {
                    if (!s.isEmpty()) {
                        s.color = color;
                        scene.layers.add(s);
                    }
                }
            } else if (name.equals("polygon") || name.equals("polyline")) {
                VectorShape s = parsePoly(attr(tag, "points"), filled);
                if (!s.isEmpty()) {
                    s.color = color;
                    scene.layers.add(s);
                }
            } else if (name.equals("rect")) {
                VectorShape s = parseRect(tag, filled);
                if (!s.isEmpty()) {
                    s.color = color;
                    scene.layers.add(s);
                }
            } else if (name.equals("circle") || name.equals("ellipse")) {
                VectorShape s = parseCenter(tag, name, filled);
                if (!s.isEmpty()) {
                    s.color = color;
                    scene.layers.add(s);
                }
            } else if (name.equals("line")) {
                VectorShape s = parseLine(tag);
                if (!s.isEmpty()) {
                    s.color = color;
                    scene.layers.add(s);
                }
            }
        }
    }

    private static String colorOf(String tag, String fallback) {
        String fill = attr(tag, "fill");
        if (fill != null && fill.trim().matches("#[0-9a-fA-F]{3,8}")) return fill.trim();
        String stroke = attr(tag, "stroke");
        if (stroke != null && stroke.trim().matches("#[0-9a-fA-F]{3,8}")) return stroke.trim();
        return fallback == null ? "" : fallback;
    }

    private static boolean fillOf(String tag) {
        String f = attr(tag, "fill");
        return f == null || !f.trim().equalsIgnoreCase("none");
    }

    private static String attr(String tag, String name) {
        if (tag == null) return null;
        Pattern p = Pattern.compile("\\b" + Pattern.quote(name)
                + "\\s*=\\s*[\"']([^\"']*)[\"']", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(tag);
        return m.find() ? m.group(1) : null;
    }

    private static float number(String s, float fallback) {
        if (s == null) return fallback;
        try { return Float.parseFloat(s.trim()); } catch (Throwable t) { return fallback; }
    }

    private static VectorShape parseRect(String tag, boolean filled) {
        VectorShape s = new VectorShape();
        s.filled = filled;
        float x = number(attr(tag, "x"), 0f);
        float y = number(attr(tag, "y"), 0f);
        float w = number(attr(tag, "width"), 0f);
        float h = number(attr(tag, "height"), 0f);
        if (w <= 0f || h <= 0f) return s;
        s.add(x, y);
        s.add(x + w, y);
        s.add(x + w, y + h);
        s.add(x, y + h);
        s.filled = filled;
        return s;
    }

    private static VectorShape parseCenter(String tag, String name, boolean filled) {
        VectorShape s = new VectorShape();
        s.filled = filled;
        float cx = number(attr(tag, "cx"), 0f);
        float cy = number(attr(tag, "cy"), 0f);
        float rx = name.equals("circle")
                ? number(attr(tag, "r"), 0f) : number(attr(tag, "rx"), 0f);
        float ry = name.equals("circle")
                ? rx : number(attr(tag, "ry"), 0f);
        if (rx <= 0f && ry <= 0f) return s;
        s.add(cx, cy);
        return s;
    }

    private static VectorShape parseLine(String tag) {
        VectorShape s = new VectorShape();
        s.filled = false;
        float x1 = number(attr(tag, "x1"), 0f);
        float y1 = number(attr(tag, "y1"), 0f);
        float x2 = number(attr(tag, "x2"), 0f);
        float y2 = number(attr(tag, "y2"), 0f);
        s.add(x1, y1);
        s.add(x2, y2);
        s.filled = false;
        return s;
    }

    private static VectorShape parsePoly(String raw, boolean filled) {
        VectorShape s = new VectorShape();
        s.filled = filled;
        if (raw == null) return s;
        Matcher m = NUMBER.matcher(raw);
        List<Float> vals = new ArrayList<Float>();
        while (m.find()) vals.add(number(m.group(), 0f));
        for (int i = 0; i + 1 < vals.size(); i += 2) {
            s.add(vals.get(i), vals.get(i + 1));
        }
        s.filled = filled;
        return s;
    }

    private static List<VectorShape> parsePath(String d, boolean filled) {
        List<VectorShape> out = new ArrayList<VectorShape>();
        List<String> tokens = tokenize(d);
        VectorShape shape = new VectorShape();
        shape.filled = filled;

        float x = 0f, y = 0f, sx = 0f, sy = 0f;
        float lastC2x = 0f, lastC2y = 0f;
        float lastQx = 0f, lastQy = 0f;
        String cmd = null;
        String lastCmd = "";
        int i = 0;
        while (i < tokens.size()) {
            String t = tokens.get(i);
            if (isCommand(t)) {
                cmd = t;
                i++;
                if (t.equalsIgnoreCase("z")) {
                    x = sx;
                    y = sy;
                    lastCmd = t;
                    continue;
                }
            }
            if (cmd == null || i >= tokens.size()) break;
            char c = Character.toUpperCase(cmd.charAt(0));
            boolean rel = Character.isLowerCase(cmd.charAt(0));

            if (c == 'M') {
                if (i + 1 >= tokens.size()) break;
                float nx = number(tokens.get(i++), 0f);
                float ny = number(tokens.get(i++), 0f);
                if (rel) { nx += x; ny += y; }
                if (!shape.isEmpty()) {
                    out.add(shape);
                    shape = new VectorShape();
                    shape.filled = filled;
                }
                shape.add(nx, ny);
                x = nx; y = ny; sx = x; sy = y;
                cmd = rel ? "l" : "L";
                lastCmd = "M";
            } else if (c == 'L') {
                if (i + 1 >= tokens.size()) break;
                float nx = number(tokens.get(i++), 0f);
                float ny = number(tokens.get(i++), 0f);
                if (rel) { nx += x; ny += y; }
                shape.add(nx, ny);
                x = nx; y = ny;
                lastCmd = cmd;
            } else if (c == 'H') {
                if (i >= tokens.size()) break;
                float nx = number(tokens.get(i++), 0f);
                if (rel) nx += x;
                shape.add(nx, y);
                x = nx;
                lastCmd = cmd;
            } else if (c == 'V') {
                if (i >= tokens.size()) break;
                float ny = number(tokens.get(i++), 0f);
                if (rel) ny += y;
                shape.add(x, ny);
                y = ny;
                lastCmd = cmd;
            } else if (c == 'C' || c == 'S') {
                int need = c == 'C' ? 6 : 4;
                if (i + need - 1 >= tokens.size()) break;
                float c1x, c1y;
                if (c == 'C') {
                    c1x = number(tokens.get(i++), x);
                    c1y = number(tokens.get(i++), y);
                    if (rel) { c1x += x; c1y += y; }
                } else {
                    if (lastCmd.equalsIgnoreCase("C") || lastCmd.equalsIgnoreCase("S")) {
                        c1x = 2f * x - lastC2x;
                        c1y = 2f * y - lastC2y;
                    } else {
                        c1x = x;
                        c1y = y;
                    }
                }
                float c2x = number(tokens.get(i++), x);
                float c2y = number(tokens.get(i++), y);
                float nx = number(tokens.get(i++), x);
                float ny = number(tokens.get(i++), y);
                if (rel) { c2x += x; c2y += y; nx += x; ny += y; }
                if (!shape.isEmpty()) {
                    VectorShape.Pt prev = shape.get(shape.size() - 1);
                    prev.curve = true;
                    prev.outDx = c1x - prev.x;
                    prev.outDy = c1y - prev.y;
                    VectorShape.Pt np = shape.add(nx, ny);
                    np.curve = true;
                    np.inDx = c2x - np.x;
                    np.inDy = c2y - np.y;
                }
                lastC2x = c2x; lastC2y = c2y;
                x = nx; y = ny;
                lastCmd = cmd;
            } else if (c == 'Q' || c == 'T') {
                int need = c == 'Q' ? 4 : 2;
                if (i + need - 1 >= tokens.size()) break;
                float qx, qy;
                if (c == 'Q') {
                    qx = number(tokens.get(i++), x);
                    qy = number(tokens.get(i++), y);
                    if (rel) { qx += x; qy += y; }
                } else {
                    if (lastCmd.equalsIgnoreCase("Q") || lastCmd.equalsIgnoreCase("T")) {
                        qx = 2f * x - lastQx;
                        qy = 2f * y - lastQy;
                    } else {
                        qx = x;
                        qy = y;
                    }
                }
                float nx = number(tokens.get(i++), x);
                float ny = number(tokens.get(i++), y);
                if (rel) { nx += x; ny += y; }
                if (!shape.isEmpty()) {
                    VectorShape.Pt prev = shape.get(shape.size() - 1);
                    // Q 用两条三次控制点等价表示，读回后形状不跑偏。
                    prev.curve = true;
                    prev.outDx = (qx - prev.x) * 2f / 3f;
                    prev.outDy = (qy - prev.y) * 2f / 3f;
                    VectorShape.Pt np = shape.add(nx, ny);
                    np.curve = true;
                    np.inDx = (qx - np.x) * 2f / 3f;
                    np.inDy = (qy - np.y) * 2f / 3f;
                }
                lastQx = qx; lastQy = qy;
                x = nx; y = ny;
                lastCmd = cmd;
            } else if (c == 'A') {
                if (i + 6 >= tokens.size()) break;
                i += 6;
                float nx = number(tokens.get(i++), x);
                float ny = number(tokens.get(i++), y);
                if (rel) { nx += x; ny += y; }
                shape.add(nx, ny);
                x = nx; y = ny;
                lastCmd = cmd;
            } else {
                // 未知命令：跳过一个记号，避免死循环。
                i++;
                cmd = null;
            }
        }
        if (!shape.isEmpty()) {
            shape.filled = filled;
            out.add(shape);
        }
        for (VectorShape part : out) part.filled = filled;
        return out;
    }

    private static List<String> tokenize(String d) {
        List<String> out = new ArrayList<String>();
        if (d == null) return out;
        int i = 0;
        while (i < d.length()) {
            char c = d.charAt(i);
            if (Character.isLetter(c)) {
                out.add(String.valueOf(c));
                i++;
            } else if (c == '-' || c == '+' || c == '.' || Character.isDigit(c)) {
                int start = i;
                i++;
                while (i < d.length()) {
                    char n = d.charAt(i);
                    if (Character.isDigit(n) || n == '.' || n == 'e' || n == 'E') {
                        i++;
                    } else if ((n == '-' || n == '+')
                            && (d.charAt(i - 1) == 'e' || d.charAt(i - 1) == 'E')) {
                        i++;
                    } else {
                        break;
                    }
                }
                out.add(d.substring(start, i));
            } else {
                i++;
            }
        }
        return out;
    }

    private static boolean isCommand(String s) {
        return s != null && s.length() == 1 && Character.isLetter(s.charAt(0));
    }
}
