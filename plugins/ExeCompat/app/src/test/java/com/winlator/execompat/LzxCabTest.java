package com.winlator.execompat;

import dorkbox.cabParser.extractor.CabExtractor;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 真实 Windows 7 MSU：CFFOLDER typeCompress=0x1503（LZX），用同一 CabParser 解包验证。 */
public class LzxCabTest {
    @Test
    public void realLzxCabExtractsAllEntries() throws Exception {
        File dir = Files.createTempDirectory("execompat-lzx").toFile();
        File msu = new File(dir, "update.msu");
        try (InputStream in = LzxCabTest.class.getResourceAsStream("/cabs/real_lzx.msu");
             FileOutputStream out = new FileOutputStream(msu)) {
            if (in == null) throw new AssertionError("missing cabs/real_lzx.msu");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        byte[] head = Files.readAllBytes(msu.toPath());
        assertEquals('M', head[0]);
        assertEquals('S', head[1]);
        assertEquals('C', head[2]);
        assertEquals('F', head[3]);

        File outDir = new File(dir, "out");
        CabExtractor extractor = new CabExtractor(msu, entry -> true, outDir);
        assertTrue(extractor.extract());
        assertEquals(4, extractor.getFiles().length);
        File inner = new File(outDir, "Windows6.1-KB3046049-x86.cab");
        assertTrue(inner.isFile());
        assertTrue(inner.length() > 1024 * 1024);
    }
}
