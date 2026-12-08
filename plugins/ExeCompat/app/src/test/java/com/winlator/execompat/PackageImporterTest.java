package com.winlator.execompat;

import org.junit.Test;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PackageImporterTest {
    @Test public void archiveDetectionCoversWindowsPackages() {
        assertTrue(PackageImporter.isArchive("app.zip"));
        assertTrue(PackageImporter.isArchive("app.7z"));
        assertTrue(PackageImporter.isArchive("app.rar"));
        assertTrue(PackageImporter.isArchive("app.msix"));
        assertTrue(PackageImporter.isArchive("app.msixbundle"));
        assertTrue(PackageImporter.isArchive("app.appx"));
        assertFalse(PackageImporter.isArchive("app.exe"));
        assertFalse(PackageImporter.isArchive("app.msi"));
        assertTrue(PackageImporter.isArchive("app.cab"));
        assertTrue(PackageImporter.isArchive("app.msu"));
    }

    @Test public void relativePathStaysInsideRoot() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "execompat-test-root");
        root.mkdirs();
        File child = new File(root, "bin/game.exe");
        assertEquals("bin/game.exe", PackageImporter.relative(root, child));
        assertEquals("game.exe", PackageImporter.relative(new File(root, "file.exe"), child));
        assertEquals("", PackageImporter.relative(root, null));
    }

    @Test public void launchKindsAreRecognized() {
        assertEquals(LaunchKind.EXE, LaunchKind.of("Game.EXE"));
        assertEquals(LaunchKind.MSI, LaunchKind.of("setup.msi"));
        assertEquals(LaunchKind.LNK, LaunchKind.of("shortcut.lnk"));
        assertEquals(LaunchKind.MSIX, LaunchKind.of("bundle.msixbundle"));
        assertEquals("", LaunchKind.of("readme.txt"));
    }
}
