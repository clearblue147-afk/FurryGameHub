package com.clearblue.filemanager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** 文件操作的纯 Java 自检：分类、大小、排序、重名、复制、移动、删除、命名校验。 */
public class FilesTest {

    private File box;

    @Before
    public void setUp() throws Exception {
        box = new File(System.getProperty("java.io.tmpdir"),
                "fm-test-" + System.nanoTime());
        assertTrue(box.mkdirs());
    }

    @After
    public void tearDown() {
        Files.deleteRecursive(box);
    }

    private File make(String name, int size) throws Exception {
        File f = new File(box, name);
        if (name.endsWith("/")) {
            f.mkdirs();
            return f;
        }
        FileOutputStream o = new FileOutputStream(f);
        o.write(new byte[size]);
        o.close();
        return f;
    }

    @Test
    public void categoriesFollowExtension() {
        assertEquals(Files.CAT_VIDEO, Files.categoryByExt("mp4"));
        assertEquals(Files.CAT_ALL, Files.categoryByExt("JPG"));
        assertEquals(Files.CAT_IMAGE, Files.categoryByExt("jpg"));
        assertEquals(Files.CAT_AUDIO, Files.categoryByExt("flac"));
        assertEquals(Files.CAT_DOC, Files.categoryByExt("pdf"));
        assertEquals(Files.CAT_APK, Files.categoryByExt("apk"));
        assertEquals(Files.CAT_ZIP, Files.categoryByExt("zip"));
        assertTrue(Files.categoryByExt("unknown") == Files.CAT_ALL);
    }

    @Test
    public void extReadsLastDot() {
        assertEquals("tar", Files.ext("a.b.tar"));
        assertEquals("", Files.ext("noext"));
        assertEquals("", Files.ext("trailing."));
    }

    @Test
    public void humanSizeIsReadable() {
        assertEquals("512 B", Files.human(512));
        assertTrue(Files.human(2048).endsWith("KB"));
        assertTrue(Files.human(5 * 1024 * 1024).endsWith("MB"));
        assertTrue(Files.human(3L * 1024 * 1024 * 1024).endsWith("GB"));
    }

    @Test
    public void cleanNameRejectsPaths() {
        assertEquals("照片.jpg", Files.cleanName("  照片.jpg  "));
        assertEquals("", Files.cleanName("a/b"));
        assertEquals("", Files.cleanName(".."));
        assertEquals("", Files.cleanName(" "));
    }

    @Test
    public void listPutsFoldersFirstAndSortsByName() throws Exception {
        make("b.txt", 10);
        make("a.txt", 20);
        make("sub/", 0);
        List<File> rows = Files.list(box, true, Files.SORT_NAME);
        assertEquals(3, rows.size());
        assertTrue(rows.get(0).isDirectory());
        assertEquals("a.txt", rows.get(1).getName());
        assertEquals("b.txt", rows.get(2).getName());
    }

    @Test
    public void hiddenItemsCanBeFiltered() throws Exception {
        make(".secret.txt", 5);
        make("open.txt", 5);
        assertEquals(1, Files.list(box, false, Files.SORT_NAME).size());
        assertEquals(2, Files.list(box, true, Files.SORT_NAME).size());
    }

    @Test
    public void newFolderAndRenameWork() throws Exception {
        File made = Files.newFolder(box, "新相册");
        assertNotNull(made);
        assertTrue(made.isDirectory());
        assertNull(Files.newFolder(box, "新相册"));

        File renamed = Files.rename(made, "旧相册");
        assertNotNull(renamed);
        assertEquals("旧相册", renamed.getName());
        assertFalse(made.exists());
    }

    @Test
    public void copyAvoidsNameClash() throws Exception {
        File src = make("歌.mp3", 128);
        File dest = new File(box, "另存");
        assertTrue(dest.mkdirs());
        File a = Files.copy(src, dest);
        assertNotNull(a);
        assertEquals("歌.mp3", a.getName());
        File b = Files.copy(src, dest);
        assertNotNull(b);
        assertTrue(b.getName().contains("(1)"));
        assertTrue(b.length() == 128);
    }

    @Test
    public void moveTakesTheFileAway() throws Exception {
        File from = make("移动.txt", 64);
        File dir = new File(box, "目标");
        assertTrue(dir.mkdirs());
        File moved = Files.move(from, dir);
        assertNotNull(moved);
        assertFalse(from.exists());
        assertTrue(moved.isFile() && moved.length() == 64);
    }

    @Test
    public void moveIntoOwnChildIsRefused() throws Exception {
        File dir = new File(box, "父");
        File child = new File(dir, "子");
        assertTrue(child.mkdirs());
        assertNull(Files.move(dir, child));
    }

    @Test
    public void deleteRemovesTree() throws Exception {
        File dir = new File(box, "树");
        File sub = new File(dir, "内层");
        assertTrue(sub.mkdirs());
        File f = new File(sub, "x.bin");
        FileOutputStream o = new FileOutputStream(f);
        o.write(new byte[32]);
        o.close();
        List<File> one = new ArrayList<File>();
        one.add(dir);
        assertEquals(1, Files.delete(one));
        assertFalse(dir.exists());
    }

    @Test
    public void searchMatchesNamesRecursively() throws Exception {
        File a = make("报告.pdf", 10);
        File dir = new File(box, "层");
        dir.mkdirs();
        File b = new File(dir, "年度报告.pdf");
        FileOutputStream o = new FileOutputStream(b);
        o.write(new byte[10]);
        o.close();
        List<File> found = Files.search(box, "报告", true, 50);
        assertEquals(2, found.size());
        assertTrue(found.contains(a) && found.contains(b));
    }

    @Test
    public void deepSizeCountsNestedFiles() throws Exception {
        File dir = new File(box, "d");
        File sub = new File(dir, "s");
        assertTrue(sub.mkdirs());
        FileOutputStream o = new FileOutputStream(new File(sub, "a"));
        o.write(new byte[100]);
        o.close();
        assertTrue(Files.deepSize(dir, 4) >= 100);
    }
}
