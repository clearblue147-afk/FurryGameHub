package com.clearblue.mcskin;

import android.content.Context;
import android.graphics.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * 64×64 皮肤的分区模型。
 *
 * 一个方块（头/身/臂/腿）在贴图上占 2*(w+d) 宽、d+h 高的一块：
 * [右侧 d][正面 w][左侧 d][背面 w]，上面一行是顶面和底面。
 * 这套公式对 8×8×8 的头、8×12×4 的身体、4×12×4 的手臂和腿都成立，
 * 纤细手臂只把 w 从 4 换成 3，位置自然跟着变。
 */
final class Model {

    static final int F_RIGHT = 0, F_FRONT = 1, F_LEFT = 2, F_BACK = 3, F_TOP = 4, F_BOTTOM = 5;
    static final int LAYER_BASE = 0, LAYER_OVERLAY = 1;

    enum Part {
        HEAD("头部", "頭部", "Head", 0, 0, 32, 0, 8, 8, 8),
        BODY("身体", "身體", "Body", 16, 16, 16, 32, 8, 12, 4),
        R_ARM("右臂", "右臂", "Right arm", 40, 16, 40, 32, 4, 12, 4),
        R_LEG("右腿", "右腿", "Right leg", 0, 16, 0, 32, 4, 12, 4),
        L_LEG("左腿", "左腿", "Left leg", 16, 48, 0, 48, 4, 12, 4),
        L_ARM("左臂", "左臂", "Left arm", 32, 48, 48, 48, 4, 12, 4);

        final String cn, tw, en;
        final int bx, by, obx, oby, w, h, d;

        Part(String cn, String tw, String en, int bx, int by, int obx, int oby, int w, int h, int d) {
            this.cn = cn; this.tw = tw; this.en = en;
            this.bx = bx; this.by = by; this.obx = obx; this.oby = oby;
            this.w = w; this.h = h; this.d = d;
        }

        String label(Context c) { return Tr.lang(c) == Tr.TW ? tw : Tr.lang(c) == Tr.EN ? en : cn; }

        int width(boolean slim) {
            return (this == R_ARM || this == L_ARM) && slim ? 3 : w;
        }

        int originX(int layer) { return layer == LAYER_BASE ? bx : obx; }

        int originY(int layer) { return layer == LAYER_BASE ? by : oby; }
    }

    /** 贴图上的一块矩形，对应模型某个面。 */
    static final class Region {
        final Part part;
        final int face;
        final int layer;
        final Rect rect;

        Region(Part part, int face, int layer, Rect rect) {
            this.part = part; this.face = face; this.layer = layer; this.rect = rect;
        }
    }

    /** 3D 里的一个盒子（基础层或外层）。 */
    static final class Box {
        final Part part;
        final int layer;
        final float x0, y0, z0, x1, y1, z1;
        final Region[] faces = new Region[6];

        Box(Part part, int layer, float x0, float y0, float z0, float x1, float y1, float z1) {
            this.part = part; this.layer = layer;
            this.x0 = x0; this.y0 = y0; this.z0 = z0;
            this.x1 = x1; this.y1 = y1; this.z1 = z1;
        }
    }

    private Model() {}

    /** 窄区域用的短名字，避免标注挤不下。 */
    static String shortPart(Context c, Part p) {
        int l = Tr.lang(c);
        String cn, tw, en;
        switch (p) {
            case HEAD: cn = "头"; tw = "頭"; en = "Head"; break;
            case BODY: cn = "身"; tw = "身"; en = "Body"; break;
            case R_ARM: cn = "右臂"; tw = "右臂"; en = "R arm"; break;
            case L_ARM: cn = "左臂"; tw = "左臂"; en = "L arm"; break;
            case R_LEG: cn = "右腿"; tw = "右腿"; en = "R leg"; break;
            default: cn = "左腿"; tw = "左腿"; en = "L leg"; break;
        }
        return l == Tr.TW ? tw : l == Tr.EN ? en : cn;
    }

    static String faceName(Context c, int face) {
        int l = Tr.lang(c);
        String[] cn = {"侧", "正", "侧", "背", "顶", "底"};
        String[] tw = {"側", "正", "側", "背", "頂", "底"};
        String[] en = {"side", "front", "side", "back", "top", "bottom"};
        return l == Tr.TW ? tw[face] : l == Tr.EN ? en[face] : cn[face];
    }

    static List<Region> regions(boolean slim) {
        List<Region> out = new ArrayList<>();
        for (Part p : Part.values()) {
            int w = p.width(slim);
            addBox(out, p, LAYER_BASE, p.bx, p.by, w, p.h, p.d);
            addBox(out, p, LAYER_OVERLAY, p.obx, p.oby, w, p.h, p.d);
        }
        return out;
    }

    private static void addBox(List<Region> out, Part p, int layer, int bx, int by, int w, int h, int d) {
        int top = by, body = by + d;
        out.add(new Region(p, F_RIGHT, layer, new Rect(bx, body, bx + d, body + h)));
        out.add(new Region(p, F_FRONT, layer, new Rect(bx + d, body, bx + d + w, body + h)));
        out.add(new Region(p, F_LEFT, layer, new Rect(bx + d + w, body, bx + d + w + d, body + h)));
        out.add(new Region(p, F_BACK, layer, new Rect(bx + d + w + d, body, bx + d + w + d + w, body + h)));
        out.add(new Region(p, F_TOP, layer, new Rect(bx + d, top, bx + d + w, top + d)));
        out.add(new Region(p, F_BOTTOM, layer, new Rect(bx + d + w, top, bx + d + w + w, top + d)));
    }

    /** 组装 3D 盒子：经典/纤细手臂只改宽度，位置跟着贴合。 */
    static List<Box> boxes(boolean slim) {
        List<Box> out = new ArrayList<>();
        for (Part p : Part.values()) {
            float w = p == Part.HEAD ? 8 : p == Part.BODY ? 8 : p.width(slim);
            float[] c = boxCenter(p, w);
            float hw = w / 2f;
            float hh = (p == Part.HEAD ? 8 : 12) / 2f;
            float hd = (p == Part.HEAD ? 8 : 4) / 2f;
            addBox3D(out, p, LAYER_BASE, c[0], c[1], c[2], hw, hh, hd, 0f, slim);
            addBox3D(out, p, LAYER_OVERLAY, c[0], c[1], c[2], hw, hh, hd, 0.7f, slim);
        }
        return out;
    }

    private static void addBox3D(List<Box> out, Part p, int layer, float cx, float cy, float cz,
                                 float hw, float hh, float hd, float grow, boolean slim) {
        Box b = new Box(p, layer,
                cx - hw - grow / 2f, cy - hh - grow / 2f, cz - hd - grow / 2f,
                cx + hw + grow / 2f, cy + hh + grow / 2f, cz + hd + grow / 2f);
        List<Region> regs = regionsFor(p, layer, slim);
        for (int i = 0; i < 6; i++) b.faces[i] = regs.get(i);
        out.add(b);
    }

    private static List<Region> regionsFor(Part p, int layer, boolean slim) {
        List<Region> tmp = new ArrayList<>();
        addBox(tmp, p, layer, p.originX(layer), p.originY(layer), p.width(slim), p.h, p.d);
        return tmp;
    }

    /** 模型里的位置（单位=1 皮肤像素，y 向上，脚底在 0）。 */
    private static float[] boxCenter(Part p, float w) {
        switch (p) {
            case HEAD: return new float[]{0f, 28f, 0f};
            case BODY: return new float[]{0f, 18f, 0f};
            case R_ARM: return new float[]{-(4f + w / 2f), 18f, 0f};
            case L_ARM: return new float[]{(4f + w / 2f), 18f, 0f};
            case R_LEG: return new float[]{-2f, 6f, 0f};
            default: return new float[]{2f, 6f, 0f};
        }
    }
}
