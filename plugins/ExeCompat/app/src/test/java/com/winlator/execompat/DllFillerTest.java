package com.winlator.execompat;

import org.junit.Test;

import java.io.File;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class DllFillerTest {
    @Test public void x86PrefersSysWow64() {
        File root = new File(System.getProperty("java.io.tmpdir"), "execompat-dll-arch");
        List<File> bases = DllFiller.searchBases(root, "x86");
        assertEquals(new File(root, ".wine/drive_c/windows/SysWOW64"), bases.get(0));
        assertEquals(new File(root, ".wine/drive_c/windows/system32"), bases.get(1));
    }

    @Test public void x64PrefersSystem32() {
        File root = new File(System.getProperty("java.io.tmpdir"), "execompat-dll-arch");
        List<File> bases = DllFiller.searchBases(root, "x64");
        assertEquals(new File(root, ".wine/drive_c/windows/system32"), bases.get(0));
        assertEquals(new File(root, ".wine/drive_c/windows/SysWOW64"), bases.get(1));
    }
}
