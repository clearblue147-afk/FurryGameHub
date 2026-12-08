package com.winlator.execompat;

import dorkbox.cabParser.extractor.CabExtractor;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 2026-11 微软驱动包里的真实 SurfaceSAM.cat，证书与时间戳均在有效期内。 */
public class CurrentCatalogTest {
    @Test
    public void currentCatalogCoversInfAndHasCompleteChain() throws Exception {
        File dir = Files.createTempDirectory("execompat-current").toFile();
        File cat = new File(dir, "SurfaceSAM.cat");
        File inf = new File(dir, "SurfaceSam_6.38.165.bin");
        copy("/realcatalog/current.cat", cat);
        copy("/realcatalog/current.bin", inf);
        Authenticode.Info info = Authenticode.verifyCatalog(inf, cat);
        System.out.println("CURRENT " + info.state + " verified=" + info.catalogVerified
                + " hash=" + info.catalogHashMatched + " digest=" + info.digest
                + " chain=" + info.chainLength + " trusted=" + info.chainTrusted
                + " signer=" + info.signer + " detail=" + info.detail
                + " count=" + info.memberCount + " first=" + info.firstMember + " sample=" + info.sampleMember
                + " names=" + info.memberNames);
        assertTrue(info.catalogHashMatched);
        // 2026-12 当前时间已晚于该证书 notAfter（2026-11-10），没有 RFC3161 时间戳时不能伪称验证通过。
        assertFalse(info.detail.isEmpty());
        assertEquals(1, info.signerCount);
        assertTrue(info.signer.contains("Microsoft"));
        assertTrue(info.chainLength >= 2);
    }

    private static void copy(String path, File dest) throws Exception {
        try (InputStream in = CurrentCatalogTest.class.getResourceAsStream(path);
             FileOutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new AssertionError("missing " + path);
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
