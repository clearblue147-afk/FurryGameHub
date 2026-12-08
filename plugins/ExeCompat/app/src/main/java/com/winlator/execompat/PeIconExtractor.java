package com.winlator.execompat;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/** 从 PE 资源段提取 RT_GROUP_ICON / RT_ICON，转成 PNG 供列表显示。 */
public final class PeIconExtractor {
    private static final int RT_ICON = 3;
    private static final int RT_GROUP_ICON = 14;

    private static final class Section {
        int va, vsize, raw, rawSize;
    }

    private PeIconExtractor() {}

    public static File save(File pe, File root) {
        if (pe == null || root == null || !pe.isFile()) return null;
        try {
            byte[] png = extractPng(pe);
            if (png == null || png.length == 0) return null;
            File dir = new File(root, ".execompat");
            if (!dir.isDirectory() && !dir.mkdirs()) return null;
            File out = new File(dir, "icon.png");
            try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(png); }
            return out;
        } catch (Exception ignoredException0) { Logs.ignore(ignoredException0); return null; }
    }

    public static byte[] extractPng(File pe) {
        try (RandomAccessFile raf = new RandomAccessFile(pe, "r")) {
            if (raf.length() < 64) return null;
            byte[] dos = new byte[64];
            raf.readFully(dos);
            if (dos[0] != 'M' || dos[1] != 'Z') return null;
            int peOff = i32(dos, 0x3C);
            if (peOff <= 0 || peOff > raf.length() - 24) return null;
            raf.seek(peOff);
            byte[] peh = new byte[24];
            raf.readFully(peh);
            if (!(peh[0] == 'P' && peh[1] == 'E')) return null;
            int ns = i16(peh, 6);
            int optSize = i16(peh, 20);
            byte[] opt = new byte[Math.min(optSize, 240)];
            raf.seek(peOff + 24);
            raf.readFully(opt);
            int magic = i16(opt, 0);
            int dd = magic == 0x20B ? 112 : 96;
            if (opt.length < dd + 24) return null;
            int resRva = i32(opt, dd + 16);
            int resSize = i32(opt, dd + 20);
            if (resRva <= 0 || resSize <= 0) return null;

            List<Section> secs = new ArrayList<>();
            raf.seek(peOff + 24 + optSize);
            for (int i = 0; i < ns; i++) {
                byte[] sh = new byte[40];
                raf.readFully(sh);
                Section s = new Section();
                s.vsize = i32(sh, 8);
                s.va = i32(sh, 12);
                s.rawSize = i32(sh, 16);
                s.raw = i32(sh, 20);
                secs.add(s);
            }
            long resOff = rvaToOffset(secs, resRva);
            if (resOff < 0) return null;
            byte[] res = read(raf, resOff, Math.min(resSize, 16 * 1024 * 1024));
            if (res.length < 16) return null;

            int rootCount = i16(res, 12);
            int groupDir = rootTypeDir(res, rootCount, RT_GROUP_ICON);
            int iconDir = rootTypeDir(res, rootCount, RT_ICON);
            if (groupDir < 0 || iconDir < 0) return null;

            int groupDataOff = firstDataEntry(res, groupDir);
            if (groupDataOff < 0) return null;
            int groupRva = i32(res, groupDataOff);
            int groupSize = i32(res, groupDataOff + 4);
            long groupFile = rvaToOffset(secs, groupRva);
            if (groupFile < 0) return null;
            byte[] grp = read(raf, groupFile, Math.min(groupSize, 1024 * 1024));
            if (grp.length < 6) return null;
            int count = i16(grp, 4);
            int bestId = -1, bestScore = -1;
            for (int i = 0; i < count; i++) {
                int p = 6 + i * 14;
                if (p + 14 > grp.length) break;
                int w = grp[p] == 0 ? 256 : grp[p];
                int h = grp[p + 1] == 0 ? 256 : grp[p + 1];
                int bpp = i16(grp, p + 6);
                int id = i16(grp, p + 12);
                int score = w * h * 100 + bpp;
                if (score > bestScore) { bestScore = score; bestId = id; }
            }
            if (bestId < 0) return null;

            int iconDataOff = namedDataEntry(res, iconDir, bestId);
            if (iconDataOff < 0) return null;
            int iconRva = i32(res, iconDataOff);
            int iconSize = i32(res, iconDataOff + 4);
            long iconFile = rvaToOffset(secs, iconRva);
            if (iconFile < 0 || iconSize <= 0 || iconSize > 4 * 1024 * 1024) return null;
            byte[] dib = read(raf, iconFile, iconSize);
            if (dib.length >= 8 && (dib[0] & 0xFF) == 0x89 && dib[1] == 'P' && dib[2] == 'N' && dib[3] == 'G') {
                return dib;
            }
            return dibToPng(dib);
        } catch (Exception ignoredException1) { Logs.ignore(ignoredException1); return null; }
    }

    private static int rootTypeDir(byte[] res, int rootCount, int type) {
        for (int i = 0; i < rootCount; i++) {
            int p = 16 + i * 8;
            int id = i32(res, p);
            int off = i32(res, p + 4);
            if (id == type) return (off & 0x7FFFFFFF);
        }
        return -1;
    }

    /** 目录第一项：名字项 -> 语言目录 -> 第一个数据项。 */
    private static int firstDataEntry(byte[] res, int dir) {
        if (dir < 0 || dir + 16 > res.length) return -1;
        int count = i16(res, dir + 12);
        if (count <= 0) return -1;
        int p = dir + 16;
        int off = i32(res, p + 4);
        int sub = (off & 0x80000000) != 0 ? (off & 0x7FFFFFFF) : -1;
        if (sub >= 0) {
            if (sub + 16 > res.length) return -1;
            int n = i16(res, sub + 12);
            if (n <= 0) return -1;
            int q = sub + 16;
            int data = i32(res, q + 4);
            return (data & 0x80000000) != 0 ? -1 : data;
        }
        return -1;
    }

    /** 按名字/ID 找到语言目录下第一个数据项。 */
    private static int namedDataEntry(byte[] res, int dir, int wanted) {
        if (dir < 0 || dir + 16 > res.length) return -1;
        int count = i16(res, dir + 12);
        for (int i = 0; i < count; i++) {
            int p = dir + 16 + i * 8;
            if (p + 8 > res.length) break;
            int id = i32(res, p);
            int off = i32(res, p + 4);
            if (id != wanted) continue;
            int sub = (off & 0x80000000) != 0 ? (off & 0x7FFFFFFF) : -1;
            if (sub >= 0) {
                if (sub + 16 > res.length) return -1;
                int n = i16(res, sub + 12);
                if (n <= 0) return -1;
                int q = sub + 16;
                int data = i32(res, q + 4);
                return (data & 0x80000000) != 0 ? -1 : data;
            }
            return -1;
        }
        return -1;
    }

    private static long rvaToOffset(List<Section> secs, int rva) {
        for (Section s : secs) {
            int span = Math.max(s.vsize, s.rawSize);
            if (rva >= s.va && rva < s.va + span) return s.raw + (long)(rva - s.va);
        }
        return -1;
    }

    private static byte[] read(RandomAccessFile raf, long off, int len) throws Exception {
        if (len <= 0 || off < 0 || off >= raf.length()) return new byte[0];
        int n = (int)Math.min(len, raf.length() - off);
        byte[] b = new byte[n];
        raf.seek(off);
        raf.readFully(b);
        return b;
    }

    private static byte[] dibToPng(byte[] dib) throws Exception {
        if (dib.length < 40) return null;
        int hs = i32(dib, 0);
        if (hs < 40 || hs > dib.length) return null;
        int w = i32(dib, 4);
        int rawH = i32(dib, 8);
        int h = Math.abs(rawH) / 2;
        if (w <= 0 || h <= 0 || w > 512 || h > 512) return null;
        int bpp = i16(dib, 14);
        int comp = i32(dib, 16);
        int colors = i32(dib, 32);
        if (comp != 0) return null;
        if (bpp != 1 && bpp != 4 && bpp != 8 && bpp != 24 && bpp != 32) return null;
        int pal = (bpp <= 8) ? (colors > 0 ? colors : (1 << bpp)) : 0;
        long xorOff = (long)hs + (long)pal * 4;
        long row = (((long)w * bpp + 31) / 32) * 4;
        long xorSize = row * h;
        long andOff = xorOff + xorSize;
        long andRow = ((w + 31L) / 32) * 4;
        if (xorOff >= dib.length) return null;

        int[] px = new int[w * h];
        int[] palette = new int[Math.max(2, pal)];
        for (int i = 0; i < pal; i++) {
            int p = hs + i * 4;
            if (p + 3 >= dib.length) break;
            int b = dib[p] & 0xFF, g = dib[p+1] & 0xFF, r = dib[p+2] & 0xFF;
            palette[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        for (int y = 0; y < h; y++) {
            int srcY = h - 1 - y;
            long base = xorOff + srcY * row;
            for (int x = 0; x < w; x++) {
                int argb = 0;
                if (bpp == 32) {
                    long p = base + x * 4;
                    if (p + 3 >= dib.length) continue;
                    int b = dib[(int)p] & 0xFF, g = dib[(int)p+1] & 0xFF, r = dib[(int)p+2] & 0xFF, a = dib[(int)p+3] & 0xFF;
                    argb = (a << 24) | (r << 16) | (g << 8) | b;
                } else if (bpp == 24) {
                    long p = base + x * 3;
                    if (p + 2 >= dib.length) continue;
                    int b = dib[(int)p] & 0xFF, g = dib[(int)p+1] & 0xFF, r = dib[(int)p+2] & 0xFF;
                    argb = 0xFF000000 | (r << 16) | (g << 8) | b;
                } else {
                    int idx;
                    if (bpp == 8) {
                        long p = base + x;
                        if (p >= dib.length) continue;
                        idx = dib[(int)p] & 0xFF;
                    } else if (bpp == 4) {
                        long p = base + (x / 2);
                        if (p >= dib.length) continue;
                        int v = dib[(int)p] & 0xFF;
                        idx = (x & 1) == 0 ? (v >> 4) : (v & 0xF);
                    } else {
                        long p = base + (x / 8);
                        if (p >= dib.length) continue;
                        int v = dib[(int)p] & 0xFF;
                        idx = (v >> (7 - (x & 7))) & 1;
                    }
                    argb = palette[Math.min(idx, palette.length - 1)];
                }
                // AND 掩码：1 表示透明。
                long ap = andOff + srcY * andRow + (x / 8);
                boolean transparent = ap < dib.length && ((dib[(int)ap] & 0xFF) & (0x80 >> (x & 7))) != 0;
                if (transparent) argb &= 0x00FFFFFF;
                px[y * w + x] = argb;
            }
        }
        // 32bpp 若 alpha 全 0，按不透明处理，避免整张图透明。
        if (bpp == 32) {
            boolean any = false;
            for (int c : px) if ((c >>> 24) != 0) { any = true; break; }
            if (!any) for (int i = 0; i < px.length; i++) px[i] |= 0xFF000000;
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.setPixels(px, 0, w, 0, 0, w, h);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos);
        bmp.recycle();
        return bos.toByteArray();
    }

    private static int i16(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p+1] & 0xFF) << 8);
    }

    private static int i32(byte[] b, int p) {
        return (b[p] & 0xFF) | ((b[p+1] & 0xFF) << 8) | ((b[p+2] & 0xFF) << 16) | ((b[p+3] & 0xFF) << 24);
    }
}
