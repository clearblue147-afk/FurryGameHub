package com.winlator.execompat;

import org.junit.Test;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 校验内置 cabextract 是 AArch64、16KB 页对齐且包含 Quantum 支持。 */
public class NativeCabToolTest {
    private static File tool() {
        String[] paths = {
                "src/main/jniLibs/arm64-v8a/libcabextract.so",
                "app/src/main/jniLibs/arm64-v8a/libcabextract.so"
        };
        for (String p : paths) {
            File f = new File(p);
            if (f.isFile()) return f;
        }
        throw new AssertionError("missing libcabextract.so");
    }

    @Test
    public void bundledCabextractIsArm64AndPageAligned() throws Exception {
        File f = tool();
        assertTrue("cabextract too small", f.length() > 300_000);
        byte[] head = new byte[64];
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) { raf.readFully(head); }
        assertEquals(0x7F, head[0] & 0xFF);
        assertEquals('E', head[1]);
        assertEquals('L', head[2]);
        assertEquals('F', head[3]);
        assertEquals(2, head[4]);
        assertEquals(0xB7, head[18] & 0xFF); // EM_AARCH64
        long phoff = le64(head, 0x20);
        int phentsize = le16(head, 0x36);
        int phnum = le16(head, 0x38);
        boolean load = false;
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            for (int i = 0; i < phnum; i++) {
                byte[] ph = new byte[phentsize];
                raf.seek(phoff + (long) i * phentsize);
                raf.readFully(ph);
                if (le32(ph, 0) == 1) {
                    load = true;
                    assertTrue("LOAD alignment < 16KB", le64(ph, 48) >= 0x4000);
                }
            }
        }
        assertTrue("no LOAD segment", load);
        String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.ISO_8859_1);
        assertTrue("Quantum strings missing", s.contains("Quantum size"));
    }

    private static int le16(byte[] b, int o) { return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8); }
    private static int le32(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8)
                | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }
    private static long le64(byte[] b, int o) {
        return (le32(b, o) & 0xFFFFFFFFL) | ((long) le32(b, o + 4) << 32);
    }
}
