package com.clearblue.filemanager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

public class EditorToolsTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void textyCoversCodeConfigAndUnknown() throws Exception {
        File md = tmp.newFile("a.md");
        File cfg = tmp.newFile("b.conf");
        File java = tmp.newFile("C.java");
        File bin = tmp.newFile("d.apk");
        File noExt = tmp.newFile("README");
        assertTrue(Files.isTexty(md));
        assertTrue(Files.isTexty(cfg));
        assertTrue(Files.isTexty(java));
        assertTrue(Files.isTexty(noExt));
        assertFalse(Files.isTexty(bin));
    }

    @Test
    public void writeAndReadRoundTripLeavesBackup() throws Exception {
        File f = tmp.newFile("note.txt");
        Files.writeText(f, "第一行\n第二行");
        assertEquals("第一行\n第二行", Files.readText(f, 1024));
        Files.writeText(f, "改过了");
        assertEquals("改过了", Files.readText(f, 1024));
        assertTrue("第二次保存应留下 .bak", new File(f.getAbsolutePath() + ".bak").isFile());
    }

    @Test
    public void newFileKeepsUserExtension() throws Exception {
        File dir = tmp.newFolder("d");
        File made = Files.newFile(dir, "清单.csv");
        assertNotNull(made);
        assertEquals("csv", Files.ext(made.getName()));
        File plain = Files.newFile(dir, "无扩展名");
        assertNotNull(plain);
        assertEquals("无扩展名.txt", plain.getName());
    }

    @Test
    public void zipAndUnzipRoundTrip() throws Exception {
        File dir = tmp.newFolder("src");
        File a = new File(dir, "a.txt");
        Files.writeText(a, "hello");
        File sub = new File(dir, "sub");
        sub.mkdirs();
        Files.writeText(new File(sub, "b.md"), "# b");

        File zip = Files.zip(java.util.Arrays.asList(dir), tmp.getRoot(), "pack");
        assertNotNull(zip);
        assertTrue(zip.length() > 0);

        File out = new File(tmp.getRoot(), "out");
        int count = Files.unzip(zip, out);
        assertEquals(2, count);
        File restored = new File(out, "src/a.txt");
        assertTrue(restored.isFile());
        assertEquals("hello", Files.readText(restored, 100));
    }

    @Test
    public void trashKeepsOriginalNameAndRestores() throws Exception {
        File dir = tmp.newFolder("home");
        File f = new File(dir, "草案.txt");
        Files.writeText(f, "x");
        File trash = new File(tmp.getRoot(), "trash");

        int moved = Files.moveToTrash(java.util.Collections.singletonList(f), trash);
        assertEquals(1, moved);
        assertFalse(f.exists());

        File[] entries = trash.listFiles();
        assertNotNull(entries);
        assertEquals(1, entries.length);
        assertEquals("草案.txt", Files.trashOriginalName(entries[0]));
        assertTrue(Files.trashStamp(entries[0]) > 0);

        File back = Files.restore(entries[0], dir);
        assertNotNull(back);
        assertTrue(back.isFile());
        assertEquals("草案.txt", back.getName());
    }

    @Test
    public void readTextTruncatesAtLimit() throws Exception {
        File f = tmp.newFile("big.log");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 500; i++) sb.append("0123456789");
        Files.writeText(f, sb.toString());
        String got = Files.readText(f, 100);
        assertNotNull(got);
        assertEquals(100, got.length());
    }
}
