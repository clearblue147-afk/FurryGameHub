package com.clearblue.furrywall;

import java.util.ArrayList;
import java.util.List;

/** 只提供源真实拥有的档位：严格低于原始短边；不虚构 2K/4K。 */
public final class Caps {
    public static final int[] RES = {2160, 1440, 1080, 720, 420};
    public static final int[] FPS = {60, 30, 24, 15};

    public static final class Option {
        public final int value;
        public final String label;
        Option(int v, String l) { value = v; label = l; }
        public String toString() { return label; }
    }

    private Caps() {}

    public static int shortSide(WallpaperItem w) {
        if (w == null || w.width <= 0 || w.height <= 0) return 0;
        return Math.min(w.width, w.height);
    }

    public static List<Option> saveRes(WallpaperItem w) {
        return saveRes(w, 0);
    }

    /** maxShort <= 0 表示不额外限制；只列严格低于源短边的真实档位；原始档不算升档。 */
    public static List<Option> saveRes(WallpaperItem w, int maxShort) {
        List<Option> out = new ArrayList<Option>();
        int base = shortSide(w);
        if (base <= 0) return out;
        if (maxShort <= 0) out.add(new Option(0, "原始"));
        for (int r : RES) if (r < base && (maxShort <= 0 || r <= maxShort)) out.add(new Option(r, labelRes(r)));
        return out;
    }

    public static List<Option> playRes(WallpaperItem w) {
        return playRes(w, 0);
    }

    public static List<Option> playRes(WallpaperItem w, int maxShort) {
        List<Option> out = new ArrayList<Option>();
        int base = shortSide(w);
        if (base <= 0) {
            out.add(new Option(0, "原始"));
            return out;
        }
        out.add(new Option(0, "原始"));
        for (int r : RES) if (r < base && (maxShort <= 0 || r <= maxShort)) out.add(new Option(r, labelRes(r)));
        return out;
    }

    public static List<Option> saveFps(WallpaperItem w) {
        List<Option> out = new ArrayList<Option>();
        if (w == null || w.fps <= 0) return out;
        out.add(new Option(0, "原始"));
        for (int f : FPS) if (f < w.fps) out.add(new Option(f, f + " fps"));
        return out;
    }

    public static List<Option> playFps(WallpaperItem w) {
        List<Option> out = new ArrayList<Option>();
        if (w == null || w.fps <= 0) { out.add(new Option(0, "原始")); return out; }
        out.add(new Option(0, "原始"));
        for (int f : FPS) if (f < w.fps) out.add(new Option(f, f + " fps"));
        return out;
    }

    public static String labelRes(int r) {
        if (r >= 2160) return "4K";
        if (r >= 1440) return "2K";
        if (r >= 1080) return "1080p";
        if (r >= 720) return "720p";
        return "420p";
    }

    public static int[] targetSize(WallpaperItem w, int shortTarget) {
        if (w == null || w.width <= 0 || w.height <= 0) return new int[]{0, 0};
        int base = Math.min(w.width, w.height);
        int target = shortTarget <= 0 ? base : Math.min(shortTarget, base);
        if (w.height >= w.width) {
            int h = target;
            int wid = Math.max(1, Math.round((float) w.width * target / w.height));
            return new int[]{wid, h};
        } else {
            int wid = target;
            int h = Math.max(1, Math.round((float) w.height * target / w.width));
            return new int[]{wid, h};
        }
    }

    public static String describe(WallpaperItem w) {
        if (w == null) return "";
        String r = w.width > 0 ? (Math.min(w.width, w.height) + "×" + Math.max(w.width, w.height)) : "尺寸未知";
        String f = w.fps > 0 ? (Math.round(w.fps) + " fps") : "";
        return r + (f.length() > 0 ? " · " + f : "");
    }
}
