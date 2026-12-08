package com.winlator.execompat;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LnkParserTest {
    @Test public void parsesLocalBaseAndSuffix() throws Exception {
        File f = File.createTempFile("execompat", ".lnk");
        byte[] header = new byte[76];
        putInt(header, 0, 0x0000004C);
        putInt(header, 20, 0x02); // HasLinkInfo
        int liSize = 28 + "C:\\Games\\".length() + 1 + "app.exe".length() + 1;
        byte[] li = new byte[liSize];
        putInt(li, 0, liSize);
        putInt(li, 4, 28);       // LinkInfoHeaderSize
        putInt(li, 16, 28);      // LocalBasePathOffset
        putInt(li, 24, 28 + "C:\\Games\\".length() + 1); // CommonPathSuffixOffset
        System.arraycopy("C:\\Games\\".getBytes(StandardCharsets.ISO_8859_1), 0, li, 28, "C:\\Games\\".length());
        System.arraycopy("app.exe".getBytes(StandardCharsets.ISO_8859_1), 0, li, 28 + "C:\\Games\\".length() + 1, "app.exe".length());
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(header);
            out.write(li);
        }
        LnkParser.Result r = LnkParser.parse(f);
        assertTrue(r.ok);
        assertEquals("C:\\Games\\app.exe", r.target);
        f.delete();
    }

    private static void putInt(byte[] b, int o, int v) {
        b[o] = (byte)(v & 0xFF);
        b[o+1] = (byte)((v >> 8) & 0xFF);
        b[o+2] = (byte)((v >> 16) & 0xFF);
        b[o+3] = (byte)((v >> 24) & 0xFF);
    }
}
