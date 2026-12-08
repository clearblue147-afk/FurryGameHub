package com.clearblue.mcskin;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.util.ArrayDeque;

/**
 * 皮肤数据本体。像素边长 size 跟项目档位一致（16/32/60/64/128/256/512/1024），
 * 布局坐标一律用 Minecraft 的 64×64 逻辑坐标，内部按 size 做比例映射：
 * 高档位一个逻辑像素对应 size/64 的方块，低档位多个逻辑像素落在同一个像素上。
 */
final class Skin {

    /** 布局逻辑空间边长，永远是 64。 */
    static final int BASE = 64;

    final int size;
    final int[] px;

    private Skin(int size) {
        this.size = clampSize(size);
        this.px = new int[this.size * this.size];
    }

    static int clampSize(int s) {
        if (s < 16) return 16;
        if (s > 2048) return 2048;
        return s;
    }

    static Skin blank() { return new Skin(BASE); }

    static Skin blank(int size) { return new Skin(size); }

    Skin copy() {
        Skin s = new Skin(size);
        System.arraycopy(px, 0, s.px, 0, px.length);
        return s;
    }

    /** 把另一份数据贴进来：尺寸不同就按最近邻重采样到本画布尺寸。 */
    void paste(Skin other) {
        if (other == null) return;
        if (other.size == size) {
            System.arraycopy(other.px, 0, px, 0, Math.min(px.length, other.px.length));
            return;
        }
        for (int y = 0; y < size; y++) {
            int sy = Math.min(other.size - 1, (int) ((long) y * other.size / size));
            for (int x = 0; x < size; x++) {
                int sx = Math.min(other.size - 1, (int) ((long) x * other.size / size));
                px[y * size + x] = other.px[sy * other.size + sx];
            }
        }
    }

    // ---------------- 像素坐标（等于画布格子坐标） --------------

    int pget(int x, int y) {
        if (x < 0 || y < 0 || x >= size || y >= size) return 0;
        return px[y * size + x];
    }

    void pset(int x, int y, int color) {
        if (x < 0 || y < 0 || x >= size || y >= size) return;
        px[y * size + x] = color;
    }

    private int start(int l) {
        int v = (int) Math.floor(l * (double) size / BASE);
        return Math.max(0, Math.min(size - 1, v));
    }

    private int end(int l) {
        int v = (int) Math.ceil((l + 1) * (double) size / BASE);
        v = Math.max(start(l) + 1, v);
        return Math.min(size, v);
    }

    // ---------------- 逻辑坐标（0..64 的 Minecraft 布局） --------------

    int get(int lx, int ly) {
        if (lx < 0 || ly < 0 || lx >= BASE || ly >= BASE) return 0;
        int x0 = start(lx), x1 = end(lx), y0 = start(ly), y1 = end(ly);
        return px[((y0 + y1 - 1) / 2) * size + ((x0 + x1 - 1) / 2)];
    }

    void set(int lx, int ly, int color) {
        if (lx < 0 || ly < 0 || lx >= BASE || ly >= BASE) return;
        int x0 = start(lx), x1 = end(lx), y0 = start(ly), y1 = end(ly);
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) px[y * size + x] = color;
    }

    // ---------------- 位图 --------------

    Bitmap toBitmap() {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, size, 0, 0, size, size);
        return b;
    }

    /** 导出用：按档位出图，最近邻不糊边；档位等于画布尺寸时就是原尺寸。 */
    Bitmap toBitmap(int out) {
        out = clampSize(out);
        if (out == size) return toBitmap();
        Bitmap b = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888);
        int[] dstPx = new int[out * out];
        for (int y = 0; y < out; y++) {
            int sy = Math.min(size - 1, (int) ((long) y * size / out));
            for (int x = 0; x < out; x++) {
                int sx = Math.min(size - 1, (int) ((long) x * size / out));
                dstPx[y * out + x] = px[sy * size + sx];
            }
        }
        b.setPixels(dstPx, 0, out, 0, 0, out, out);
        return b;
    }

    /** 换档位时重采样：像素内容按最近邻跟着放大或缩小。 */
    Skin resize(int newSize) {
        newSize = clampSize(newSize);
        if (newSize == size) return this;
        Skin s = new Skin(newSize);
        for (int y = 0; y < newSize; y++) {
            int sy = Math.min(size - 1, (int) ((long) y * size / newSize));
            for (int x = 0; x < newSize; x++) {
                int sx = Math.min(size - 1, (int) ((long) x * size / newSize));
                s.px[y * newSize + x] = px[sy * size + sx];
            }
        }
        return s;
    }

    static Skin fromBitmap(Bitmap src) {
        if (src == null) return blank();
        int w = src.getWidth(), h = src.getHeight();
        if (w == BASE && h <= 32) {
            // 旧版 64×32 皮肤：按 1:1 拷进上半张，再补出左臂左腿和外层，不能整体拉伸
            Skin s = blank(BASE);
            int[] tmp = new int[w * h];
            src.getPixels(tmp, 0, w, 0, 0, w, h);
            for (int y = 0; y < h; y++) System.arraycopy(tmp, y * w, s.px, y * BASE, w);
            s.expandLegacy();
            return s;
        }
        int n = clampSize(Math.max(w, h));
        Skin s = blank(n);
        // 只做最近邻缩放，避免把像素边缘糊掉
        for (int y = 0; y < n; y++) {
            int sy = Math.min(h - 1, (int) ((long) y * h / n));
            for (int x = 0; x < n; x++) {
                int sx = Math.min(w - 1, (int) ((long) x * w / n));
                s.px[y * n + x] = src.getPixel(sx, sy);
            }
        }
        return s;
    }

    /** 旧版 64×32 只有右半套：把左臂左腿按“正反相同、左右侧面互换”补出来。 */
    private void expandLegacy() {
        clearRect(32, 0, 32, 16);          // 旧版没有头部外层
        clearRect(0, 32, 56, 32);          // 旧版没有下半张（含各部位外层）
        copyLimb(Model.Part.R_ARM, Model.Part.L_ARM);
        copyLimb(Model.Part.R_LEG, Model.Part.L_LEG);
    }

    private void copyLimb(Model.Part from, Model.Part to) {
        java.util.List<Model.Region> a = Model.regions(false);
        Model.Region[] src = new Model.Region[6];
        Model.Region[] dst = new Model.Region[6];
        for (Model.Region r : a) {
            if (r.layer != Model.LAYER_BASE) continue;
            if (r.part == from) src[r.face] = r;
            if (r.part == to) dst[r.face] = r;
        }
        // 正面←正面、背面←背面、顶←顶、底←底；左右侧面互换
        int[] map = {Model.F_LEFT, Model.F_FRONT, Model.F_RIGHT, Model.F_BACK, Model.F_TOP, Model.F_BOTTOM};
        for (int f = 0; f < 6; f++) copyRect(src[map[f]].rect, dst[f].rect);
    }

    private void copyRect(android.graphics.Rect s, android.graphics.Rect d) {
        int w = Math.min(s.width(), d.width()), h = Math.min(s.height(), d.height());
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                set(d.left + x, d.top + y, get(s.left + x, s.top + y));
    }

    private void clearRect(int x, int y, int w, int h) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) set(x + i, y + j, 0);
    }

    /** 油漆桶：四连通，把相连的同色区域换成新色（像素坐标）。 */
    void fill(int sx, int sy, int color) {
        if (sx < 0 || sy < 0 || sx >= size || sy >= size) return;
        int from = pget(sx, sy);
        if (from == color) return;
        boolean[] seen = new boolean[size * size];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{sx, sy});
        seen[sy * size + sx] = true;
        while (!q.isEmpty()) {
            int[] p = q.poll();
            int x = p[0], y = p[1];
            if (pget(x, y) != from) continue;
            pset(x, y, color);
            if (x > 0 && !seen[y * size + x - 1]) { seen[y * size + x - 1] = true; q.add(new int[]{x - 1, y}); }
            if (x < size - 1 && !seen[y * size + x + 1]) { seen[y * size + x + 1] = true; q.add(new int[]{x + 1, y}); }
            if (y > 0 && !seen[(y - 1) * size + x]) { seen[(y - 1) * size + x] = true; q.add(new int[]{x, y - 1}); }
            if (y < size - 1 && !seen[(y + 1) * size + x]) { seen[(y + 1) * size + x] = true; q.add(new int[]{x, y + 1}); }
        }
    }

    void clearAll() {
        for (int i = 0; i < px.length; i++) px[i] = 0;
    }

    /**
     * 从像素判断是细胳膊还是粗胳膊：
     * 粗胳膊的手臂块比细的多占两列（右臂 54/55，左臂 46/47），细胳膊那两列一定是空的。
     * 两边都空说明还没画到手臂，返回 fallback。
     */
    boolean detectSlim(boolean fallback) {
        boolean rightEmpty = areaEmpty(54, 20, 56, 32);
        boolean leftEmpty = areaEmpty(46, 52, 48, 64);
        if (rightEmpty && leftEmpty) return true;
        boolean rightAny = areaPainted(54, 20, 56, 32);
        boolean leftAny = areaPainted(46, 52, 48, 64);
        if (rightAny || leftAny) return false;
        return fallback;
    }

    private boolean areaEmpty(int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++)
                if (Color.alpha(get(x, y)) > 8) return false;
        return true;
    }

    private boolean areaPainted(int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++)
                if (Color.alpha(get(x, y)) > 8) return true;
        return false;
    }

    boolean isEmpty() {
        for (int v : px) if (Color.alpha(v) != 0) return false;
        return true;
    }

    /** 起稿模板：按分区给一套能直接穿的底色，省得从全透明开始摸不着位置。 */
    static Skin template(int size) {
        Skin s = blank(size);
        int skin = 0xFFE0AC69, shirt = 0xFF5E81AC, pant = 0xFF3B4252, hair = 0xFF4A3728;
        for (Model.Region r : Model.regions(false)) {
            if (r.layer != Model.LAYER_BASE) continue;
            int c;
            switch (r.part) {
                case HEAD: c = r.face == Model.F_TOP ? hair : skin; break;
                case BODY: c = shirt; break;
                case R_ARM: case L_ARM: c = skin; break;
                default: c = pant;
            }
            for (int y = r.rect.top; y < r.rect.bottom; y++)
                for (int x = r.rect.left; x < r.rect.right; x++) s.set(x, y, c);
        }
        // 头发盖一层在头部外层正面，看起来更像成品
        int[] hairFace = {40, 8, 48, 16};
        for (int y = hairFace[1]; y < hairFace[3]; y++)
            for (int x = hairFace[0]; x < hairFace[2]; x++) s.set(x, y, hair);
        return s;
    }

    static Skin template() {
        return template(BASE);
    }
}
