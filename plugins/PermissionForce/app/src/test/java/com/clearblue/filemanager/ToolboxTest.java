package com.clearblue.filemanager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 工具箱里那批「小众功能」的逻辑单测：tar.gz / 拆分合并 / 校验和 / AES / 搜索 / 分析。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ToolboxTest {

    private File root;

    @Before
    public void setUp() {
        root = new File("build/tmp/toolbox-" + System.nanoTime());
        assertTrue(root.mkdirs());
    }

    @After
    public void tearDown() {
        delete(root);
    }

    private void delete(File f) {
        if (f == null) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) delete(k);
        }
        f.delete();
    }

    private File write(String name, String body) throws Exception {
        File f = new File(root, name);
        FileOutputStream out = new FileOutputStream(f);
        try {
            out.write(body.getBytes("UTF-8"));
        } finally {
            out.close();
        }
        return f;
    }

    @Test
    public void tarGzRoundTripKeepsContent() throws Exception {
        File sub = new File(root, "sub");
        assertTrue(sub.mkdirs());
        write("a.txt", "hello");
        File b = new File(sub, "b.txt");
        FileOutputStream o = new FileOutputStream(b);
        try {
            o.write("world".getBytes("UTF-8"));
        } finally {
            o.close();
        }
        File gz = Files.tarGz(java.util.Collections.singletonList(root), root.getParentFile(),
                "pack");
        assertNotNull(gz);
        assertTrue(gz.length() > 0);
        File outDir = new File(root.getParentFile(), "out-" + System.nanoTime());
        int count = Files.untarGz(gz, outDir);
        assertTrue("至少解出一个文件", count >= 1);
        File got = new File(outDir, root.getName() + "/a.txt");
        assertTrue(got.exists());
        assertEquals("hello", new String(java.nio.file.Files.readAllBytes(got.toPath()), "UTF-8"));
    }

    @Test
    public void splitThenMergeRestoresBytes() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 25000; i++) sb.append("0123456789");
        File src = write("big.bin", sb.toString());
        List<File> parts = Files.split(src, root, 64 * 1024);
        assertTrue(parts.size() >= 2);
        File merged = Files.merge(parts, root, "merged.bin");
        assertNotNull(merged);
        assertEquals(src.length(), merged.length());
        assertEquals(Files.checksum(src, "MD5"), Files.checksum(merged, "MD5"));
    }

    @Test
    public void checksumIsStableForDifferentAlgos() throws Exception {
        File f = write("c.txt", "abc");
        assertEquals("900150983cd24fb0d6963f7d28e17f72", Files.checksum(f, "MD5"));
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", Files.checksum(f, "SHA-1"));
        assertEquals(64, Files.checksum(f, "SHA-256").length());
    }

    @Test
    public void aesRoundTripNeedsRightPassword() throws Exception {
        File src = write("secret.txt", "top secret content");
        File enc = Files.aesEncrypt(src, "pw123");
        assertNotNull(enc);
        assertTrue(enc.getName().endsWith(".aes"));
        File dec = Files.aesDecrypt(enc, "pw123");
        assertNotNull(dec);
        assertEquals("top secret content", new String(
                java.nio.file.Files.readAllBytes(dec.toPath()), "UTF-8"));
        File wrong = Files.aesDecrypt(enc, "nope");
        assertTrue(wrong == null || !wrong.exists());
    }

    @Test
    public void zipEntriesCanListAndExtractOne() throws Exception {
        write("x.txt", "x");
        write("y.txt", "y");
        List<File> items = new ArrayList<File>();
        items.add(new File(root, "x.txt"));
        items.add(new File(root, "y.txt"));
        File zip = Files.zip(items, root, "pair");
        assertNotNull(zip);
        List<String[]> entries = Files.zipEntries(zip);
        assertEquals(2, entries.size());
        File outDir = new File(root, "one");
        assertTrue(Files.unzipEntry(zip, "x.txt", outDir));
        assertTrue(new File(outDir, "x.txt").exists());
        assertTrue(!new File(outDir, "y.txt").exists());
    }

    @Test
    public void deepSearchFiltersByExtAndSize() throws Exception {
        File sub = new File(root, "docs");
        assertTrue(sub.mkdirs());
        write("docs/report.PDF", "content here");
        write("docs/note.txt", "small");
        List<File> byExt = Files.deepSearch(root, "PDF", false, 0, "pdf", 20);
        assertEquals(1, byExt.size());
        assertTrue(byExt.get(0).getName().endsWith("PDF"));
        List<File> bySize = Files.deepSearch(root, "note", false, 100, "txt", 20);
        assertEquals(0, bySize.size());
    }


    @Test
    public void sevenZipEntriesAndExtract() throws Exception {
        File sevenZ = new File(root, "pack.7z");
        org.apache.commons.compress.archivers.sevenz.SevenZOutputFile out =
                new org.apache.commons.compress.archivers.sevenz.SevenZOutputFile(sevenZ);
        try {
            byte[] body = "seven zip content".getBytes("UTF-8");
            org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry e =
                    new org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry();
            e.setName("inner.txt");
            e.setSize(body.length);
            out.putArchiveEntry(e);
            out.write(body);
            out.closeArchiveEntry();
        } finally {
            out.close();
        }
        List<String[]> entries = Files.archiveEntries(sevenZ);
        assertEquals(1, entries.size());
        assertEquals("inner.txt", entries.get(0)[0]);

        File dest = new File(root, "seven-out");
        assertTrue(Files.extractEntry(sevenZ, "inner.txt", dest));
        File got = new File(dest, "inner.txt");
        assertTrue(got.exists());
        assertEquals("seven zip content", new String(
                java.nio.file.Files.readAllBytes(got.toPath()), "UTF-8"));
    }

    @Test
    public void tarEntriesListedAndExtracted() throws Exception {
        write("t1.txt", "one");
        write("t2.txt", "two");
        File tgz = Files.tarGz(java.util.Arrays.asList(new File(root, "t1.txt"),
                new File(root, "t2.txt")), root, "pair.tar.gz");
        assertNotNull(tgz);
        List<String[]> entries = Files.archiveEntries(tgz);
        assertEquals(2, entries.size());
        File dest = new File(root, "tar-out");
        int count = Files.extractArchive(tgz, dest);
        assertEquals(2, count);
        assertTrue(new File(dest, "t1.txt").exists());
    }

    @Test
    public void archiveTypeDetection() throws Exception {
        assertTrue(Files.isArchive(new File("a.zip")));
        assertTrue(Files.isArchive(new File("a.rar")));
        assertTrue(Files.isArchive(new File("a.7z")));
        assertTrue(Files.isArchive(new File("a.tar.gz")));
        assertTrue(!Files.isArchive(new File("a.txt")));
        assertTrue(Files.isHtml(new File("a.html")));
        assertTrue(Files.isHtml(new File("a.HTM")));
        assertTrue(!Files.isHtml(new File("a.txt")));
    }

    @Test
    public void analyzerFindsLargeDuplicateAndEmpty() throws Exception {
        write("big1.bin", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        write("big2.bin", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        File empty = new File(root, "empty");
        assertTrue(empty.mkdirs());

        List<File> large = Files.largeFiles(root, 10, 20);
        assertTrue(large.size() >= 2);

        List<List<File>> dups = Files.duplicates(root, 10);
        assertTrue("同名同体积应被归为一组", dups.size() >= 1);

        List<File> empties = Files.emptyDirs(root, 20);
        assertEquals(1, empties.size());
    }
}
