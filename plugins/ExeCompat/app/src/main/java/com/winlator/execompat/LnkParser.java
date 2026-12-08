package com.winlator.execompat;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** 极简 Shell Link (.lnk) 解析器；只读取 LinkInfo / RelativePath 的目标，不执行。 */
public final class LnkParser {
    public static final class Result {
        public boolean ok;
        public String target = "";
        public String workingDir = "";
    }

    private LnkParser() {}

    public static Result parse(File file) {
        Result r = new Result();
        if (file == null || !file.isFile()) return r;
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            long len = Math.min(raf.length(), 256 * 1024);
            byte[] b = new byte[(int)len];
            raf.readFully(b);
            if (b.length < 76 || readInt(b, 0) != 0x0000004C) return r;
            int flags = readInt(b, 20);
            int off = 76;
            boolean unicode = (flags & 0x80) != 0;
            if ((flags & 0x01) != 0) {
                if (off + 2 > b.length) return r;
                int idSize = readShort(b, off);
                off += 2 + idSize;
            }
            if ((flags & 0x02) != 0) {
                if (off + 28 > b.length) return r;
                int liSize = readInt(b, off);
                if (liSize < 28 || off + liSize > b.length) return r;
                int header = readInt(b, off + 4);
                int localBase = readInt(b, off + 16);
                int suffix = readInt(b, off + 24);
                int localBaseU = header >= 0x24 ? readInt(b, off + 28) : 0;
                int suffixU = header >= 0x24 ? readInt(b, off + 32) : 0;
                String base = localBaseU > 0 ? readUtf16(b, off + localBaseU) : readAnsi(b, off + localBase);
                String tail = suffixU > 0 ? readUtf16(b, off + suffixU) : readAnsi(b, off + suffix);
                if (!base.isEmpty()) {
                    r.target = joinWin(base, tail);
                    r.ok = true;
                }
                off += liSize;
            }
            if (r.target.isEmpty() && (flags & 0x08) != 0) {
                // 跳过 Name / RelativePath 之前的可选字符串
                if ((flags & 0x04) != 0) off += stringLen(b, off, unicode);
                if (off < b.length) {
                    String rel = unicode ? readUtf16(b, off) : readAnsi(b, off);
                    off += stringLen(b, off, unicode);
                    if (!rel.isEmpty()) { r.target = rel; r.ok = true; }
                    if ((flags & 0x10) != 0) r.workingDir = unicode ? readUtf16(b, off) : readAnsi(b, off);
                }
            }
            return r;
        } catch (Exception ex) {
            return r;
        }
    }

    private static String joinWin(String base, String tail) {
        if (base == null || base.isEmpty()) return tail == null ? "" : tail;
        if (tail == null || tail.isEmpty()) return base;
        if (base.endsWith("\\") || base.endsWith("/")) return base + tail;
        return base + "\\" + tail;
    }

    private static int stringLen(byte[] b, int off, boolean unicode) {
        int n = 0;
        if (off < 0 || off >= b.length) return 0;
        if (unicode) {
            while (off + n + 1 < b.length && !(b[off+n] == 0 && b[off+n+1] == 0)) n += 2;
            return n + 2;
        }
        while (off + n < b.length && b[off+n] != 0) n++;
        return n + 1;
    }

    private static String readAnsi(byte[] b, int off) {
        if (off <= 0 || off >= b.length) return "";
        int end = off;
        while (end < b.length && b[end] != 0) end++;
        return new String(b, off, end - off, StandardCharsets.ISO_8859_1).trim();
    }

    private static String readUtf16(byte[] b, int off) {
        if (off <= 0 || off + 1 >= b.length) return "";
        int end = off;
        while (end + 1 < b.length && !(b[end] == 0 && b[end+1] == 0)) end += 2;
        return new String(b, off, end - off, StandardCharsets.UTF_16LE).trim();
    }

    private static int readShort(byte[] b, int o) {
        if (o < 0 || o + 2 > b.length) return 0;
        return (b[o] & 0xFF) | ((b[o+1] & 0xFF) << 8);
    }

    private static int readInt(byte[] b, int o) {
        if (o < 0 || o + 4 > b.length) return 0;
        return (b[o] & 0xFF) | ((b[o+1] & 0xFF) << 8) | ((b[o+2] & 0xFF) << 16) | ((b[o+3] & 0xFF) << 24);
    }
}
