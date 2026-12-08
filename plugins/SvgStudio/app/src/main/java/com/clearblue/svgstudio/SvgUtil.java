package com.clearblue.svgstudio;

import android.graphics.Bitmap;
import android.util.Base64;

import com.caverock.androidsvg.SVG;

import java.io.ByteArrayOutputStream;

/** SVG 包裹、校验与导出。用户写的是片段，导出时自动补全外层和底图。 */
public final class SvgUtil {
    private SvgUtil() {}

    public static String body(String code) {
        if (code == null) return "";
        String t = code.trim();
        int s = t.indexOf("<svg");
        if (s >= 0) {
            int gt = t.indexOf('>', s);
            int e = t.lastIndexOf("</svg>");
            if (gt >= 0 && e > gt) return t.substring(gt + 1, e);
        }
        return code;
    }

    public static String wrap(String code, int w, int h) {
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" "
                + "width=\"" + w + "\" height=\"" + h + "\" viewBox=\"0 0 " + w + " " + h + "\">\n"
                + body(code) + "\n</svg>";
    }

    public static SVG parse(String code, int w, int h) throws Exception {
        return SVG.getFromString(wrap(code, w, h));
    }

    public static boolean valid(String code, int w, int h) {
        try {
            parse(code, w, h);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 导出的 SVG 不是只有几个图形：会把原图以 data URI 一起塞进去，换设备打开也完整。 */
    public static String export(String code, Bitmap base, int w, int h) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        base.compress(Bitmap.CompressFormat.PNG, 100, bos);
        String b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" "
                + "width=\"" + w + "\" height=\"" + h + "\" viewBox=\"0 0 " + w + " " + h + "\">\n"
                + "  <image x=\"0\" y=\"0\" width=\"" + w + "\" height=\"" + h
                + "\" preserveAspectRatio=\"xMidYMid slice\" "
                + "href=\"data:image/png;base64," + b64 + "\"/>\n"
                + body(code) + "\n</svg>\n";
    }

    public static String safeName(String name) {
        String n = name == null ? "svg" : name.trim();
        if (n.length() == 0) n = "svg";
        n = n.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_");
        if (n.toLowerCase().endsWith(".svg")) n = n.substring(0, n.length() - 4);
        if (n.length() > 80) n = n.substring(0, 80);
        return n;
    }
}
