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
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 插件核心逻辑自检：曲线、去静音、缓入缓出、音量、关键帧包络、格式目录与导出、目录与日志规则。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AudioCoreTest {

    private Context app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        Storage.refreshRoot();
    }

    /** 曲线：端点固定、单调不减，自定义曲线也成立。 */
    @Test
    public void curvesAreWellBehavedAndCustomisable() {
        int[] types = {Curve.LINEAR, Curve.EASE_IN, Curve.EASE_OUT, Curve.EASE_IN_OUT,
                Curve.EXP, Curve.SMOOTH};
        for (int type : types) {
            Curve c = Curve.of(type);
            assertEquals("起点应为 0", 0f, c.at(0f), 0.01f);
            assertEquals("终点应为 1", 1f, c.at(1f), 0.01f);
            float prev = -1f;
            for (int i = 0; i <= 10; i++) {
                float v = c.at(i / 10f);
                assertTrue("曲线应单调不减", v >= prev - 0.0001f);
                prev = v;
            }
        }
        Curve custom = Curve.custom(0.9f, 0.1f, 0.1f, 0.9f);
        assertEquals(0f, custom.at(0f), 0.01f);
        assertEquals(1f, custom.at(1f), 0.01f);
        assertEquals("自定义曲线应能往返保存", Curve.CUSTOM, Curve.fromId(custom.id()).type);
    }

    /** 关键帧：位置与音量可调，序列化能往返。 */
    @Test
    public void keyframesRoundTrip() {
        Keyframe k = new Keyframe(1200, 0.5f, Curve.of(Curve.EASE_IN_OUT));
        Keyframe back = Keyframe.parse(k.toString());
        assertEquals(1200, back.timeMs);
        assertEquals(0.5f, back.gain, 0.001f);
        assertEquals(Curve.EASE_IN_OUT, back.curve.type);
    }

    /** 去静音：只有首尾的空白段被去掉。 */
    @Test
    public void trimSilenceDropsLeadingAndTrailingSilence() {
        short[] pcm = new short[8000];
        for (int i = 2000; i < 6000; i++) pcm[i] = 12000;
        short[] out = AudioProcessor.trimSilence(pcm, 8000, 1, -45f, 100);
        assertTrue("应去掉首尾静音", out.length < pcm.length);
        assertTrue("中间有声部分应保留", out.length > 3000);
        int lead = 0;
        while (lead < out.length && out[lead] == 0) lead++;
        assertTrue("开头静音应只剩不到一个判定窗", lead < 800);
    }

    /** 缓入缓出：首尾被压到接近 0，中间不变。 */
    @Test
    public void fadesShrinkBothEnds() {
        short[] pcm = new short[16000];
        for (int i = 0; i < pcm.length; i++) pcm[i] = 10000;
        AudioProcessor.applyFadeIn(pcm, 8000, 1, 500);
        AudioProcessor.applyFadeOut(pcm, 8000, 1, 500);
        assertTrue("开头应被压低", Math.abs(pcm[0]) < 200);
        assertTrue("结尾应被压低", Math.abs(pcm[pcm.length - 1]) < 200);
        assertEquals("中间应保持原样", 10000, pcm[8000]);
    }

    /** 整体音量与削波。 */
    @Test
    public void gainScalesAndClips() {
        short[] pcm = {1000, -2000, 30000};
        AudioProcessor.applyGain(pcm, 2f);
        assertEquals(2000, pcm[0]);
        assertEquals(-4000, pcm[1]);
        assertEquals("超出范围应削波", Short.MAX_VALUE, pcm[2]);
    }

    /** 关键帧包络：按曲线在关键帧之间插值，首尾沿用端点值。 */
    @Test
    public void envelopeFollowsKeyframesAndCurve() {
        short[] pcm = new short[8000];
        for (int i = 0; i < pcm.length; i++) pcm[i] = 10000;
        List<Keyframe> keys = new ArrayList<Keyframe>();
        keys.add(new Keyframe(0, 0f, Curve.of(Curve.LINEAR)));
        keys.add(new Keyframe(1000, 1f, Curve.of(Curve.LINEAR)));
        AudioProcessor.applyEnvelope(pcm, 8000, 1, keys);
        assertTrue("起点应在最低音量", Math.abs(pcm[0]) < 100);
        assertTrue("中途音量应在上升", pcm[1000] > 0 && pcm[1000] < 10000);
        assertTrue("末段应接近满音量", pcm[pcm.length - 1] > 9500);
    }

    /** 处理链顺序：去静音后再缓入缓出，首样本应接近 0。 */
    @Test
    public void processChainsTrimThenFades() {
        short[] pcm = new short[16000];
        for (int i = 1000; i < 15000; i++) pcm[i] = 8000;
        AudioProcessor.Settings s = new AudioProcessor.Settings();
        s.trimSilence = true;
        s.silenceDb = -45f;
        s.minSilenceMs = 100;
        s.fadeInMs = 200;
        s.fadeOutMs = 200;
        s.gain = 1.5f;
        short[] out = AudioProcessor.process(pcm, 8000, 1, s);
        assertNotNull(out);
        assertTrue("应比原来短", out.length < pcm.length);
        assertTrue("缓入后首样本应接近 0", Math.abs(out[0]) < 300);
    }

    /** 格式目录：30 种组合且 id 唯一。 */
    @Test
    public void formatCatalogIsWideAndUnique() {
        List<AudioFormat> list = AudioFormat.catalog();
        assertEquals("WAV 三种位深 × 五种采样率 × 单双声道", 30, list.size());
        Set<String> ids = new HashSet<String>();
        for (AudioFormat f : list) {
            assertTrue("id 应唯一", ids.add(f.id));
            assertTrue("都应是 wav 扩展名", "wav".equals(f.ext));
        }
        assertNotNull(AudioFormat.byId("wav16_44100_2"));
    }

    /** 导出：文件名与被处理文件一致、写入插件自己的共享目录、WAV 头正确。 */
    @Test
    public void exportWritesWavWithSourceNameIntoSharedFolder() throws Exception {
        short[] pcm = new short[4410];
        for (int i = 0; i < pcm.length; i++) pcm[i] = 3000;

        List<AudioFormat> one = new ArrayList<AudioFormat>();
        one.add(AudioFormat.byId("wav16_44100_2"));
        List<File> files = AudioExporter.exportAll(app, "我的录音.mp3", pcm, 44100, 2, one);
        assertEquals("应导出 1 个文件", 1, files.size());
        File out = files.get(0);
        assertEquals("导出文件名应与被处理文件一致", "我的录音.wav", out.getName());
        assertEquals("应落在插件的共享目录里", AudioExporter.outputDir(app), out.getParentFile());
        assertTrue("目录应包含插件自己的软件名",
                out.getAbsolutePath().contains(Storage.appName(app)));

        byte[] head = new byte[44];
        FileInputStream in = new FileInputStream(out);
        assertEquals("应读满 WAV 头", 44, in.read(head));
        in.close();
        assertEquals('R', head[0]);
        assertEquals('I', head[1]);
        assertEquals("PCM 数据长度应与样本数一致", pcm.length * 2, readInt(head, 40));

        /* 多格式同时导出时名字要区分开 */
        List<AudioFormat> many = new ArrayList<AudioFormat>();
        many.add(AudioFormat.byId("wav16_44100_2"));
        many.add(AudioFormat.byId("wav24_48000_1"));
        List<File> multi = AudioExporter.exportAll(app, "录音.wav", pcm, 44100, 2, many);
        assertEquals("两种格式都应导出", 2, multi.size());
        assertFalse("多格式导出文件名不能撞在一起", multi.get(0).getName().equals(multi.get(1).getName()));
        assertTrue("多格式导出仍以源文件名为前缀", multi.get(0).getName().startsWith("录音"));
    }

    private int readInt(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    /** 目录结构、独立偏好与 7 天日志清理规则。 */
    @Test
    public void storageTreePrefsAndLogRetentionFollowSharedRules() throws Exception {
        assertTrue(Storage.ensureTree(app));
        assertEquals("主目录应与主软件共用", "FurryGameHub", Storage.root(app).getName());
        assertEquals("软件名目录应为插件名", Storage.appName(app), Storage.appDir(app).getName());
        assertEquals("日志", Storage.logDir(app).getName());
        assertEquals("日常日志", Storage.dailyDir(app).getName());
        assertEquals("崩溃日志", Storage.crashDir(app).getName());
        assertEquals("插件偏好文件应与主软件分开", "vae_prefs", LocaleHelper.PREF);

        File oldDaily = new File(Storage.dailyDir(app), "operate_old.log");
        File oldCrash = new File(Storage.crashDir(app), "crash_old.log");
        assertTrue(oldDaily.createNewFile());
        assertTrue(oldCrash.createNewFile());
        long eightDays = 8L * 24L * 60L * 60L * 1000L;
        assertTrue(oldDaily.setLastModified(System.currentTimeMillis() - eightDays));
        assertTrue(oldCrash.setLastModified(System.currentTimeMillis() - eightDays));

        assertEquals("只清过期日常日志", 1, Storage.cleanupOldLogs(app));
        assertFalse(oldDaily.exists());
        assertTrue("崩溃日志保留", oldCrash.exists());
    }
}
