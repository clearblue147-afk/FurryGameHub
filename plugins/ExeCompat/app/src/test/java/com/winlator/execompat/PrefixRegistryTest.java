package com.winlator.execompat;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PrefixRegistryTest {
    @Test public void scansUninstallAndAppPathsFromRealRegLayout() throws Exception {
        File root = new File(System.getProperty("java.io.tmpdir"), "execompat-prefix-reg-test");
        delete(root);
        File driveC = new File(root, ".wine/drive_c");
        File app = new File(driveC, "Program Files/TestApp/TestApp.exe");
        assertTrue(app.getParentFile().mkdirs());
        try (FileOutputStream out = new FileOutputStream(app)) { out.write(new byte[]{'M', 'Z'}); }

        String reg = "[Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\TestApp] 123\n"
                + "\"DisplayName\"=\"Test App\"\n"
                + "\"DisplayIcon\"=\"C:\\Program Files\\TestApp\\TestApp.exe\",0\n"
                + "\"DisplayVersion\"=\"1.0\"\n"
                + "\"Publisher\"=\"ClearBlue\"\n"
                + "\n"
                + "[Software\\Microsoft\\Windows\\CurrentVersion\\App Paths\\Other.exe] 123\n"
                + "@=\"C:\\Program Files\\TestApp\\TestApp.exe\"\n";
        File systemReg = new File(root, ".wine/system.reg");
        assertTrue(systemReg.getParentFile().isDirectory() || systemReg.getParentFile().mkdirs());
        try (FileOutputStream out = new FileOutputStream(systemReg)) {
            out.write(reg.getBytes(StandardCharsets.UTF_8));
        }

        List<PrefixRegistry.Item> items = PrefixRegistry.scanRoot(root);
        assertEquals(1, items.size());
        assertEquals("Test App", items.get(0).name);
        assertEquals("1.0", items.get(0).version);
        assertEquals("ClearBlue", items.get(0).publisher);
        assertEquals(app.getAbsolutePath(), items.get(0).exe.getAbsolutePath());
    }

    private static void delete(File f) {
        if (f == null || !f.exists()) return;
        File[] fs = f.listFiles();
        if (fs != null) for (File c : fs) delete(c);
        f.delete();
    }
}
