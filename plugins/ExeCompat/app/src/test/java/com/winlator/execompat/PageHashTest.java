package com.winlator.execompat;

import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Random;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 验证 PageHashes=true 的目录成员：按 4096 字节分页摘要拼接匹配，末页按实际长度。 */
public class PageHashTest {
    @Test
    public void pageHashesMatchLastPartialPage() throws Exception {
        File f = Files.createTempFile("execompat-page", ".bin").toFile();
        byte[] data = new byte[4096 * 2 + 137];
        new Random(42).nextBytes(data);
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(data); }
        String alg = "SHA-256";
        ByteArrayOutputStream expected = new ByteArrayOutputStream();
        MessageDigest md = MessageDigest.getInstance(alg);
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] page = new byte[4096];
            int n;
            while ((n = in.read(page)) > 0) {
                md.reset();
                md.update(page, 0, n);
                expected.write(md.digest());
            }
        }
        assertTrue(Authenticode.matchesPageHashes(f, expected.toByteArray(), alg));
        byte[] wrong = expected.toByteArray();
        wrong[0] ^= 0x5A;
        assertFalse(Authenticode.matchesPageHashes(f, wrong, alg));
    }
}
