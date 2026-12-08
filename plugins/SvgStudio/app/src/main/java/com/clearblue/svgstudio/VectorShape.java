package com.clearblue.svgstudio;

import android.graphics.Path;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 矢量绘制模型：点、每个点左右两侧的控制点、是否填充。
 * 相邻两点都开启曲线时，把两端的控制点合成一条三次贝塞尔曲线。
 */
public final class VectorShape {
    public static class Pt {
        public float x, y;
        public boolean curve;
        public float inDx, inDy, outDx, outDy;

        public Pt(float x, float y) {
            this.x = x;
            this.y = y;
        }

        public float inX() { return x + inDx; }
        public float inY() { return y + inDy; }
        public float outX() { return x + outDx; }
        public float outY() { return y + outDy; }
    }

    public final List<Pt> points = new ArrayList<Pt>();
    public boolean filled = true;
    /** 本图层自己的颜色（#RRGGBB），空字符串表示沿用全局画笔色。 */
    public String color = "";

    public boolean isEmpty() { return points.isEmpty(); }
    public int size() { return points.size(); }
    public Pt get(int i) { return points.get(i); }

    /** 取本图层颜色，不合法时退回给定的 #RRGGBB。 */
    public String colorOr(String fallback) {
        if (color != null && color.matches("#[0-9a-fA-F]{6}")) return color.toUpperCase(Locale.US);
        return fallback;
    }

    public Pt add(float x, float y) {
        Pt p = new Pt(x, y);
        points.add(p);
        if (points.size() >= 3) filled = true;
        return p;
    }

    public Pt addAt(int index, float x, float y) {
        Pt p = new Pt(x, y);
        int at = Math.max(0, Math.min(points.size(), index));
        points.add(at, p);
        if (points.size() >= 3) filled = true;
        return p;
    }

    public void remove(int index) {
        if (index < 0 || index >= points.size()) return;
        points.remove(index);
    }

    public void clear() {
        points.clear();
        filled = true;
    }

    public void movePoint(int index, float x, float y) {
        if (index < 0 || index >= points.size()) return;
        Pt p = points.get(index);
        p.x = x;
        p.y = y;
    }

    public void moveHandle(int index, int which, float x, float y) {
        if (index < 0 || index >= points.size()) return;
        Pt p = points.get(index);
        if (which == 1) {
            p.inDx = x - p.x;
            p.inDy = y - p.y;
        } else if (which == 2) {
            p.outDx = x - p.x;
            p.outDy = y - p.y;
        }
    }

    /**
     * 开启 / 关闭某个点的曲线。开启时在这个点两侧各长出一个控制点。
     * 控制点先放在相邻边的三分之一处，再朝形状外侧推一点，方便直接看出弯曲方向。
     */
    public void setCurve(int index, boolean on, int docW, int docH) {
        if (index < 0 || index >= points.size()) return;
        Pt p = points.get(index);
        p.curve = on;
        if (!on) return;
        int n = points.size();
        Pt prev = points.get(index == 0 ? n - 1 : index - 1);
        Pt next = points.get((index + 1) % n);

        float cx = 0, cy = 0;
        for (Pt q : points) { cx += q.x; cy += q.y; }
        cx /= n;
        cy /= n;
        float ox = p.x - cx, oy = p.y - cy;
        float olen = (float) Math.hypot(ox, oy);
        if (olen < 1f) { ox = 0; oy = -1; olen = 1f; }
        ox /= olen;
        oy /= olen;
        float bend = Math.max(8f, Math.min(docW, docH) * 0.055f);

        p.inDx = (prev.x - p.x) * 0.34f + ox * bend;
        p.inDy = (prev.y - p.y) * 0.34f + oy * bend;
        p.outDx = (next.x - p.x) * 0.34f + ox * bend;
        p.outDy = (next.y - p.y) * 0.34f + oy * bend;
    }

    public String toSvg(int docW, int docH, String hex) {
        if (points.isEmpty()) return "";
        if (points.size() == 1) {
            Pt p = points.get(0);
            float r = Math.max(3f, Math.min(docW, docH) * 0.012f);
            return "<circle cx=\"" + f(p.x) + "\" cy=\"" + f(p.y) + "\" r=\"" + f(r)
                    + "\" fill=\"" + hex + "\"/>";
        }
        boolean closed = points.size() >= 3;
        String fill = (filled && closed) ? hex : "none";
        float sw = Math.max(2f, Math.min(docW, docH) / 110f);
        String d = pathData();
        return "<path d=\"" + d + "\" fill=\"" + fill + "\""
                + (closed && filled ? "" : " stroke=\"" + hex + "\" stroke-width=\"" + f(sw)
                + "\" stroke-linejoin=\"round\" stroke-linecap=\"round\"") + "/>";
    }

    public String pathData() {
        if (points.isEmpty()) return "";
        StringBuilder d = new StringBuilder();
        d.append("M ").append(f(points.get(0).x)).append(' ').append(f(points.get(0).y));
        int n = points.size();
        boolean closed = n >= 3;
        int edges = closed ? n : n - 1;
        for (int i = 0; i < edges; i++) {
            Pt a = points.get(i);
            Pt b = points.get((i + 1) % n);
            if (a.curve && b.curve) {
                d.append(" C ").append(f(a.outX())).append(' ').append(f(a.outY()))
                        .append(' ').append(f(b.inX())).append(' ').append(f(b.inY()))
                        .append(' ').append(f(b.x)).append(' ').append(f(b.y));
            } else if (a.curve) {
                d.append(" Q ").append(f(a.outX())).append(' ').append(f(a.outY()))
                        .append(' ').append(f(b.x)).append(' ').append(f(b.y));
            } else if (b.curve) {
                d.append(" Q ").append(f(b.inX())).append(' ').append(f(b.inY()))
                        .append(' ').append(f(b.x)).append(' ').append(f(b.y));
            } else {
                d.append(" L ").append(f(b.x)).append(' ').append(f(b.y));
            }
        }
        if (closed) d.append(" Z");
        return d.toString();
    }

    public void buildPath(Path path) {
        path.reset();
        if (points.isEmpty()) return;
        path.moveTo(points.get(0).x, points.get(0).y);
        int n = points.size();
        boolean closed = n >= 3;
        int edges = closed ? n : n - 1;
        for (int i = 0; i < edges; i++) {
            Pt a = points.get(i);
            Pt b = points.get((i + 1) % n);
            if (a.curve && b.curve) {
                path.cubicTo(a.outX(), a.outY(), b.inX(), b.inY(), b.x, b.y);
            } else if (a.curve) {
                path.quadTo(a.outX(), a.outY(), b.x, b.y);
            } else if (b.curve) {
                path.quadTo(b.inX(), b.inY(), b.x, b.y);
            } else {
                path.lineTo(b.x, b.y);
            }
        }
        if (closed) path.close();
    }

    public String toJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("filled", filled);
            root.put("color", color == null ? "" : color);
            JSONArray arr = new JSONArray();
            for (Pt p : points) {
                JSONObject o = new JSONObject();
                o.put("x", p.x);
                o.put("y", p.y);
                o.put("curve", p.curve);
                o.put("inDx", p.inDx);
                o.put("inDy", p.inDy);
                o.put("outDx", p.outDx);
                o.put("outDy", p.outDy);
                arr.put(o);
            }
            root.put("points", arr);
            return root.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static VectorShape fromJson(String json) {
        VectorShape s = new VectorShape();
        if (json == null || json.length() == 0) return s;
        try {
            JSONObject root = new JSONObject(json);
            s.filled = root.optBoolean("filled", true);
            s.color = root.optString("color", "");
            JSONArray arr = root.optJSONArray("points");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Pt p = new Pt((float) o.optDouble("x", 0), (float) o.optDouble("y", 0));
                    p.curve = o.optBoolean("curve", false);
                    p.inDx = (float) o.optDouble("inDx", 0);
                    p.inDy = (float) o.optDouble("inDy", 0);
                    p.outDx = (float) o.optDouble("outDx", 0);
                    p.outDy = (float) o.optDouble("outDy", 0);
                    s.points.add(p);
                }
            }
        } catch (Throwable ignored) {}
        return s;
    }

    private static String f(float v) {
        return String.format(Locale.US, "%.1f", v);
    }
}
