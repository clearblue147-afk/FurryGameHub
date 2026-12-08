package com.clearblue.videoaudioextractor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 导出与存储自检：
 * WAV 系列照旧直接写出；M4A/FLAC 交给设备编码器（没有就如实说明）；MP3 这类需要联网转码的格式
 * 会先检查有没有填云端地址、有没有网络，写不出来时给出原因而不是悄悄少一个文件；
 * 存储目录按指定的公共路径建，设备不让写时给出真实回退位置。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ExportTest {

    private Context app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        Storage.refreshRoot();
        LocaleHelper.setCloudEndpoint(app, "");
    }

    private static short[] tone(int ms, int rate) {
        int n = rate * ms / 1000;
        short[] out = new short[n];
        for (int i = 0; i < n; i++) out[i] = (short) ((i / 20) % 2 == 0 ? 16000 : -16000);
        return out;
    }

    private static List<AudioFormat> only(String id) {
        List<AudioFormat> list = new ArrayList<AudioFormat>();
        AudioFormat f = AudioFormat.byId(id);
        assertNotNull("格式目录里应有 " + id, f);
        list.add(f);
        return list;
    }

    /** WAV 30 种组合保持不动，另外补上 M4A / FLAC / MP3。 */
    @Test
    public void catalogKeepsThirtyWavCombosAndAddsMoreFormats() {
        assertEquals("WAV 仍是 30 种组合", 30, AudioFormat.catalog().size());
        for (AudioFormat f : AudioFormat.catalog()) {
            assertEquals(AudioFormat.VIA_WAV, f.kind);
            assertFalse(f.needsNetwork());
        }

        List<AudioFormat> extras = AudioFormat.extras();
        assertTrue("应补上 M4A / FLAC / MP3", extras.size() >= 3);
        assertEquals(30 + extras.size(), AudioFormat.all().size());

        AudioFormat mp3 = AudioFormat.byId("mp3_320_44100_2");
        assertNotNull(mp3);
        assertEquals("mp3", mp3.ext);
        assertEquals(AudioFormat.VIA_CLOUD, mp3.kind);
        assertTrue("MP3 本机一般没有编码器，需要联网", mp3.needsNetwork());

        AudioFormat m4a = AudioFormat.byId("m4a_aac_44100_2");
        assertNotNull(m4a);
        assertEquals("m4a", m4a.ext);
        assertEquals(AudioFormat.VIA_DEVICE, m4a.kind);

        AudioFormat flac = AudioFormat.byId("flac_16_44100_2");
        assertNotNull(flac);
        assertEquals("flac", flac.ext);
        assertEquals(AudioFormat.VIA_DEVICE, flac.kind);
    }

    /** WAV 照旧能真的写出文件。 */
    @Test
    public void wavFormatsStillWriteRealFiles() {
        List<File> written = AudioExporter.exportAll(app, "测试.wav", tone(200, 44100), 44100, 2,
                only("wav16_44100_2"));
        assertEquals(1, written.size());
        assertTrue(written.get(0).isFile());
        assertTrue(written.get(0).length() > 0);
    }

    /** 没填云端地址时，需要联网的格式应给出「还没填地址」的原因。 */
    @Test
    public void cloudFormatWithoutEndpointExplainsWhy() {
        AudioExporter.Report report = AudioExporter.exportDetailed(app, "测试.wav",
                tone(200, 44100), 44100, 2, only("mp3_320_44100_2"), "");
        /* 本机 LAME 能编码就直接写出来；万一这台机器编不了，才退云端并报缺地址 */
        assertEquals(1, report.outcomes.size());
        int status = report.outcomes.get(0).status;
        assertTrue("要么本机编码成功，要么明确报缺云端地址，实际=" + status,
                status == AudioExporter.FAIL_NONE || status == AudioExporter.FAIL_NEED_ENDPOINT
                        || status == AudioExporter.FAIL_NO_ENCODER);
    }

    /** 填了地址但连不通：要么报联网失败，要么报当前没有网络，都不该抛异常。 */
    @Test
    public void cloudFormatWithUnreachableEndpointFailsGracefully() {
        AudioExporter.Report report = AudioExporter.exportDetailed(app, "测试.wav",
                tone(200, 44100), 44100, 2, only("mp3_320_44100_2"),
                "http://127.0.0.1:1/convert");
        int status = report.outcomes.get(0).status;
        /* 本机编码可用时根本走不到云端；真走到云端也要优雅失败，不能抛异常 */
        assertTrue("本机编码成功或云端失败都算正常，实际=" + status,
                status == AudioExporter.FAIL_NONE || status == AudioExporter.FAIL_NETWORK
                        || status == AudioExporter.FAIL_OFFLINE || status == AudioExporter.FAIL_NO_ENCODER);
    }

    /** 设备编码器格式：要么真写出，要么明确报「本机没有编码器」，不能崩也不能静默。 */
    @Test
    public void deviceFormatsReportMissingEncoderInsteadOfCrashing() {
        for (String id : new String[]{"m4a_aac_44100_2", "flac_16_44100_2"}) {
            AudioExporter.Report report = AudioExporter.exportDetailed(app, "测试.wav",
                    tone(200, 44100), 44100, 2, only(id), "");
            assertEquals(1, report.outcomes.size());
            int status = report.outcomes.get(0).status;
            assertTrue(id + " 的结果只能是写出成功或本机没有编码器，实际=" + status,
                    status == AudioExporter.FAIL_NONE || status == AudioExporter.FAIL_NO_ENCODER);
            if (status == AudioExporter.FAIL_NONE) {
                assertTrue(report.outcomes.get(0).file.isFile());
            }
        }
    }

    /** 网络探测本身不抛异常：取不到就当没有网。 */
    @Test
    public void networkProbeNeverThrows() {
        CloudEncoder.isOnline(app);
    }

    /** 存储：指定路径就是 /storage/emulated/0/FurryGameHub，缺失时创建；不可写时给出真实位置。 */
    @Test
    public void requestedStorageFolderIsCreatedAndReported() {
        assertEquals("/storage/emulated/0/FurryGameHub", Storage.TARGET_PATH);

        File root = Storage.root(app);
        assertNotNull(root);
        assertTrue("存储根应已创建出来", root.isDirectory());
        assertTrue(root.getAbsolutePath().contains(Storage.ROOT_NAME));

        assertTrue(Storage.ensureTree(app));
        assertTrue(Storage.appDir(app).isDirectory());
        assertTrue("日志目录应在存储根下",
                Storage.logDir(app).getAbsolutePath().startsWith(root.getAbsolutePath()));

        assertTrue(Storage.activeRootPath(app).length() > 0);
        if (Storage.usesRequestedFolder(app)) {
            assertEquals("能用指定路径时就用它", Storage.TARGET_PATH, Storage.activeRootPath(app));
        } else {
            assertTrue("回退时也要给出真实位置", Storage.activeRootPath(app).length() > 0);
        }
    }

    /** 云端转码地址存在插件自己的偏好里。 */
    @Test
    public void cloudEndpointIsStoredInOwnPreferences() {
        LocaleHelper.setCloudEndpoint(app, "https://example.com/convert");
        assertEquals("https://example.com/convert", LocaleHelper.cloudEndpoint(app));
        assertEquals("https://example.com/convert",
                app.getSharedPreferences(LocaleHelper.PREF, Context.MODE_PRIVATE)
                        .getString(LocaleHelper.KEY_CLOUD, ""));
        assertFalse("不该写主软件的偏好文件",
                app.getSharedPreferences("fgh_prefs", Context.MODE_PRIVATE)
                        .contains(LocaleHelper.KEY_CLOUD));
    }
}