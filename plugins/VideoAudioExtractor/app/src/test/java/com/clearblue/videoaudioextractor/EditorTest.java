package com.clearblue.videoaudioextractor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * 编辑工作区与波形面板自检：
 * 每一次操作都真实改写了处理结果（可核对幅度、段数），选区只影响选中的区间，
 * 波形面板拖动能拉出选区、点一下能取消并把播放头挪过去。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class EditorTest {

    private static final int RATE = 8000;
    private static final int AMP = 16000;

    private static short[] tone(int ms) {
        int n = RATE * ms / 1000;
        short[] out = new short[n];
        for (int i = 0; i < n; i++) out[i] = (short) ((i / 20) % 2 == 0 ? AMP : -AMP);
        return out;
    }

    private static short[] silence(int ms) {
        return new short[RATE * ms / 1000];
    }

    private static short[] joined(short[]... parts) {
        int n = 0;
        for (short[] p : parts) n += p.length;
        short[] out = new short[n];
        int at = 0;
        for (short[] p : parts) {
            System.arraycopy(p, 0, out, at, p.length);
            at += p.length;
        }
        return out;
    }

    /** 响 → 静（gapMs）→ 响。 */
    private static short[] gap(int gapMs) {
        return joined(tone(100), silence(gapMs), tone(100));
    }

    private static float peak(short[] a) {
        int max = 0;
        for (short v : a) max = Math.max(max, Math.abs(v));
        return max / 32767f;
    }

    @Test
    public void gainChangesPeakAndIsRecordedInParameters() {
        Editor ed = new Editor(tone(500), RATE, 1);
        float before = ed.peak();
        ed.applyGain(0.5f);
        assertEquals(0.5f, ed.appliedGain, 0.001f);
        assertEquals("峰值应减半", before / 2f, ed.peak(), 0.01f);

        ed.applyGain(8f);
        assertEquals("超出范围会削波到满幅", 1f, ed.peak(), 0.001f);
    }

    @Test
    public void fadeInAndFadeOutAreVisibleInTheWaveform() {
        Editor ed = new Editor(tone(1000), RATE, 1);
        ed.applyFadeIn(100);
        assertEquals(100, ed.appliedFadeInMs);
        short[] a = ed.workingRef();
        assertTrue("开头应被压到接近 0", Math.abs(a[0]) < 200);
        assertEquals("中段保持原样", AMP, Math.abs(a[4000]));

        Editor ed2 = new Editor(tone(1000), RATE, 1);
        ed2.applyFadeOut(100);
        assertEquals(100, ed2.appliedFadeOutMs);
        short[] b = ed2.workingRef();
        assertTrue("结尾应被压到接近 0", Math.abs(b[b.length - 1]) < 200);
        assertEquals("中段保持原样", AMP, Math.abs(b[4000]));
    }

    @Test
    public void silenceMutesQuietGapsAndCountsThem() {
        Editor ed = new Editor(gap(200), RATE, 1);
        int segments = ed.muteBelowDb(-45f);
        assertEquals("100ms 响 + 200ms 静 + 100ms 响 只有一段静音", 1, segments);
        assertEquals(1, ed.mutedSegments);
        assertEquals(-45f, ed.appliedThresholdDb, 0.001f);

        short[] a = ed.workingRef();
        for (int i = 800; i < 2400; i++) {
            assertEquals("静音段应被置 0", 0, a[i]);
        }
        assertEquals("响的部分不动", AMP, Math.abs(a[3000]));
    }

    @Test
    public void fillBringsBackShortGapsUsingNeighbourSamples() {
        Editor ed = new Editor(gap(200), RATE, 1);
        short[] before = ed.workingRef();
        for (int i = 800; i < 2400; i++) assertEquals(0, before[i]);

        int filled = ed.fillBelowDb(-45f, 500);
        assertEquals("200ms 的间隙在「最短 0.5 秒」下算短间隙", 1, filled);
        assertEquals(1, ed.filledSegments);

        short[] after = ed.workingRef();
        int zero = 0;
        for (int i = 800; i < 2400; i++) {
            if (after[i] == 0) zero++;
        }
        assertTrue("补全后间隙里基本不该再是纯静音", zero < 40);
    }

    @Test
    public void longGapsAreLeftAloneByFill() {
        Editor ed = new Editor(gap(200), RATE, 1);
        int filled = ed.fillBelowDb(-45f, 50);
        assertEquals("间隙比「最短」长时不补全", 0, filled);
    }

    @Test
    public void trimRemovesEdgeSilenceAndKeepsBothWavesAligned() {
        Editor ed = new Editor(joined(silence(100), tone(100), silence(100)), RATE, 1);
        assertEquals(300, ed.durationMs());

        int removed = ed.trimEdges(-45f, 80);
        assertEquals("首尾各 100ms 共去掉 200ms", 200, removed);
        assertEquals(200, ed.trimmedMs);
        assertEquals("剩下的正好是中间那 100ms", 100, ed.durationMs());
        assertEquals("两个波形要一起裁，长度必须一致",
                ed.originalRef().length, ed.workingRef().length);
    }

    @Test
    public void keyframesOnlyTakeEffectWhenApplied() {
        Editor ed = new Editor(tone(500), RATE, 1);
        List<Keyframe> keys = new ArrayList<Keyframe>();
        keys.add(new Keyframe(0, 0.5f, Curve.of(Curve.LINEAR)));
        ed.keysPending = true;
        float before = ed.peak();

        ed.applyKeyframes(keys);
        assertEquals(1, ed.keyframesApplied);
        assertFalse("写进波形后就不该再是待应用", ed.keysPending);
        assertEquals("包络 0.5 应把峰值压到一半", before / 2f, ed.peak(), 0.02f);
    }

    // ---------- 撤回、去除与裁剪 ----------

    /** 连续撤回：每一步都能退，退光了就明确说没有可退的。 */
    @Test
    public void undoStepsBackThroughEveryEdit() {
        Editor ed = new Editor(tone(500), RATE, 1);
        float peak0 = ed.peak();

        ed.applyGain(0.5f);
        ed.applyGain(0.25f);
        assertEquals(2, ed.undoCount());
        assertEquals("两次增益是叠乘的", peak0 * 0.125f, ed.peak(), 0.01f);

        assertTrue(ed.undo());
        assertEquals("退回上一步的增益", 0.5f, ed.appliedGain, 0.001f);
        assertEquals("波形也退回去了", peak0 / 2f, ed.peak(), 0.02f);

        assertTrue(ed.undo());
        assertEquals(1f, ed.appliedGain, 0.001f);
        assertEquals(peak0, ed.peak(), 0.001f);

        assertFalse("退光了就应报不可撤回", ed.undo());
        assertFalse(ed.canUndo());
    }

    /** 去除选中：这一段真的被删掉，两段之间的静音消失，两个波形仍然对齐。 */
    @Test
    public void removeSelectionDeletesTheSegmentForGood() {
        Editor ed = new Editor(joined(tone(100), silence(100), tone(100)), RATE, 1);
        assertEquals(300, ed.durationMs());
        assertFalse("没有选区时应拒绝执行", ed.removeSelection() > 0);

        ed.setSelection(100, 200);
        int removed = ed.removeSelection();
        assertEquals("正好去掉选中的 100ms", 100, removed);
        assertEquals(200, ed.durationMs());
        assertEquals(100, ed.removedMs);
        assertEquals("两个波形要一起删，保持对齐",
                ed.originalRef().length, ed.workingRef().length);

        int zero = 0;
        for (short v : ed.workingRef()) if (v == 0) zero++;
        assertTrue("被去掉的静音段不该还留在波形里", zero < 40);
    }

    /** 裁剪保留选中：只留下选中的那一段，其余不再显示。 */
    @Test
    public void cropKeepsOnlyTheSelection() {
        Editor ed = new Editor(joined(tone(100), silence(100), tone(100)), RATE, 1);

        ed.setSelection(100, 200);
        int cropped = ed.cropToSelection();
        assertEquals("裁掉的正好是选中以外的 200ms", 200, cropped);
        assertEquals(100, ed.durationMs());
        assertEquals("记录裁掉的总量", 200, ed.croppedMs);
        assertEquals(0f, ed.peak(), 0.001f);
        assertEquals(ed.originalRef().length, ed.workingRef().length);
    }

    /** 裁剪与去除都能撤回，长度也一起退回去。 */
    @Test
    public void undoBringsBackTheRemovedMaterial() {
        Editor ed = new Editor(joined(tone(100), silence(100), tone(100)), RATE, 1);
        float peak0 = ed.peak();

        ed.setSelection(100, 200);
        ed.cropToSelection();
        assertEquals(100, ed.durationMs());

        assertTrue(ed.undo());
        assertEquals("长度应退回裁剪前", 300, ed.durationMs());
        assertEquals("内容也应退回裁剪前", peak0, ed.peak(), 0.001f);
        assertEquals(0, ed.croppedMs);

        ed.setSelection(100, 200);
        ed.removeSelection();
        assertEquals(200, ed.durationMs());
        assertTrue(ed.undo());
        assertEquals(300, ed.durationMs());
        assertEquals(0, ed.removedMs);
    }

    /** 补全仍然只看选区：选区外的静音间隙不动。 */
    @Test
    public void fillOnSelectionLeavesTheRestAlone() {
        Editor ed = new Editor(joined(tone(100), silence(100), tone(100), silence(100), tone(100)),
                RATE, 1);
        ed.setSelection(0, 300);
        int filled = ed.fillBelowDb(-45f, 500);
        assertEquals("选区内那一段短静音应被补全", 1, filled);

        short[] a = ed.workingRef();
        int zeroInFirstGap = 0;
        for (int i = 800; i < 1600; i++) if (a[i] == 0) zeroInFirstGap++;
        int zeroInSecondGap = 0;
        for (int i = 2400; i < 3200; i++) if (a[i] == 0) zeroInSecondGap++;
        assertTrue("选区内的静音应被补回", zeroInFirstGap < 40);
        assertEquals("选区外的静音原样不动", 800, zeroInSecondGap);
    }

    // ---------- 第二轨合并 ----------

    /** 合并：重合部分叠在一起，较长的一段多出来的部分原样保留；这一步也能撤回。 */
    @Test
    public void mergeMixesOverlapAndKeepsTheLongerTail() {
        Editor ed = new Editor(tone(1000), RATE, 1);
        short[] other = new short[4000];
        for (int i = 0; i < other.length; i++) other[i] = (short) -AMP;

        int len = ed.mergeWith(other, RATE, 1);
        assertEquals("长度按较长的一段", 1000, len);
        short[] w = ed.workingRef();
        assertEquals("重合部分应是两段的平均", 0, w[0]);
        assertEquals("多出来的尾部原样保留", AMP, Math.abs(w[6000]));
        assertTrue("合并应记一步撤回", ed.canUndo());

        assertTrue(ed.undo());
        assertEquals("撤回后回到合并前", AMP, Math.abs(ed.workingRef()[0]));
        assertEquals(1000, ed.durationMs());
    }

    /** 采样率不同的两段也能合并：先对齐再叠。 */
    @Test
    public void mergeAlignsDifferentSampleRates() {
        Editor ed = new Editor(tone(1000), RATE, 1);
        short[] other = new short[8000];
        for (int i = 0; i < other.length; i++) other[i] = (short) -AMP;

        int len = ed.mergeWith(other, RATE * 2, 1);
        assertEquals("另一半是 16 kHz、500ms，重采样后同长", 1000, len);
        assertEquals("对齐之后仍能对消", 0, ed.workingRef()[0]);
    }

    /** 没有内容可合并时什么也不该发生，也不该占一步撤回。 */
    @Test
    public void mergeWithNothingChangesNothing() {
        Editor ed = new Editor(tone(100), RATE, 1);
        assertEquals(100, ed.mergeWith(null, RATE, 1));
        assertEquals(100, ed.mergeWith(new short[0], RATE, 1));
        assertFalse(ed.canUndo());
    }

    @Test
    public void resetGoesBackToTheOriginalWaveform() {
        Editor ed = new Editor(tone(500), RATE, 1);
        float before = ed.peak();
        ed.applyGain(0.25f);
        ed.muteBelowDb(-45f);
        ed.reset();

        assertEquals(1f, ed.appliedGain, 0.001f);
        assertEquals(0, ed.mutedSegments);
        assertEquals(before, ed.peak(), 0.001f);
        assertEquals(ed.originalRef().length, ed.workingRef().length);
    }

    @Test
    public void selectionLimitsTheChangeToTheSelectedRange() {
        Editor ed = new Editor(tone(1000), RATE, 1);
        ed.setSelection(200, 600);
        assertTrue(ed.hasSelection());
        assertEquals(200, ed.selStartMs());
        assertEquals(600, ed.selEndMs());

        ed.applyGain(0.5f);
        short[] a = ed.workingRef();
        assertEquals("选区外不动", AMP, Math.abs(a[0]));
        assertEquals("选区内减半", AMP / 2, Math.abs(a[3000]));
    }

    @Test
    public void selectionNeedsToBeLongEnough() {
        Editor ed = new Editor(tone(1000), RATE, 1);
        ed.setSelection(100, 105);
        assertFalse("太短的区间视为取消选择", ed.hasSelection());
        ed.setSelection(600, 200);
        assertEquals("会自动排序", 200, ed.selStartMs());
        assertEquals(600, ed.selEndMs());
    }

    @Test
    public void waveViewDragCreatesSelectionAndTapClearsIt() {
        Context app = RuntimeEnvironment.getApplication();
        Editor ed = new Editor(tone(1000), RATE, 1);
        WaveView w = new WaveView(app);
        w.setPalette(Palette.of(app));
        w.setEditor(ed);
        w.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY));
        w.layout(0, 0, 600, 200);

        long t = 1000L;
        w.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 120f, 100f, 0));
        w.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_MOVE, 420f, 100f, 0));
        w.dispatchTouchEvent(MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, 420f, 100f, 0));

        assertTrue("拖动应拉出选区", ed.hasSelection());
        assertTrue("选区终点应在起点之后", ed.selEndMs() > ed.selStartMs());

        w.dispatchTouchEvent(MotionEvent.obtain(t, t + 100, MotionEvent.ACTION_DOWN, 300f, 100f, 0));
        w.dispatchTouchEvent(MotionEvent.obtain(t, t + 120, MotionEvent.ACTION_UP, 300f, 100f, 0));

        assertFalse("点一下应取消选区", ed.hasSelection());
        assertTrue("点一下应把播放头挪过去", w.playheadMs() > 0);
    }

    @Test
    public void waveViewShowsNothingToEditWhenNoEditor() {
        Context app = RuntimeEnvironment.getApplication();
        WaveView w = new WaveView(app);
        w.setPalette(Palette.of(app));
        assertEquals("没有工作区时波形为空", 0, w.msAt(300f));
        assertFalse("没有工作区时不接收触摸", w.onTouchEvent(
                MotionEvent.obtain(1L, 1L, MotionEvent.ACTION_DOWN, 10f, 10f, 0)));
    }

    // ---------- 进度拖动、横向放大与居中跟随 ----------

    private static void layout(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
    }

    private static void touch(View v, int action, float x, long t) {
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, action, x, Math.max(1f, v.getHeight() / 2f), 0));
    }

    /** 播放进度条：拖动就改播放位置。 */
    @Test
    public void seekStripDragMovesThePlaybackPosition() {
        Context app = RuntimeEnvironment.getApplication();
        SeekStrip strip = new SeekStrip(app);
        strip.setPalette(Palette.of(app));
        strip.setDuration(1000);
        final int[] got = {-1};
        strip.setListener(new SeekStrip.OnSeek() {
            @Override
            public void onSeek(int ms) {
                got[0] = ms;
            }
        });
        layout(strip, 600, 36);

        touch(strip, MotionEvent.ACTION_DOWN, 300f, 1000L);
        touch(strip, MotionEvent.ACTION_MOVE, 450f, 1020L);
        touch(strip, MotionEvent.ACTION_UP, 450f, 1040L);

        assertTrue("拖动后位置应变大", strip.positionMs() > 500);
        assertEquals("回调应报出同一个位置", strip.positionMs(), got[0]);
        assertTrue("位置不应超出总时长", strip.positionMs() <= 1000);
    }

    /** 横向放大：只把时间轴拉长，纵向幅度与面板高度都不变。 */
    @Test
    public void zoomingStretchesTheTimeAxisOnly() {
        Context app = RuntimeEnvironment.getApplication();
        Editor ed = new Editor(tone(1000), RATE, 1);
        WaveView w = new WaveView(app);
        w.setPalette(Palette.of(app));
        w.setEditor(ed);
        layout(w, 600, 200);
        int heightBefore = w.getHeight();

        float span1 = w.msAt(500f) - w.msAt(100f);
        w.setZoom(4f);
        float span4 = w.msAt(500f) - w.msAt(100f);

        assertEquals(4f, w.zoom(), 0.001f);
        assertEquals("显示窗口应缩短到四分之一", 250, w.windowMs());
        assertTrue("同样一段像素覆盖更少时间＝横向被拉长", span4 < span1);
        assertEquals("拉长正好是倍数关系", span1 / 4f, span4, span1 * 0.05f);
        assertEquals("面板高度不变，纵向没有跟着放大", heightBefore, w.getHeight());
        w.setZoom(1f);
        assertEquals("整段显示时窗口就是全长", ed.durationMs(), w.windowMs());
    }

    /** 放大后按位置居中：指定位置上就落在显示窗口的正中间。 */
    @Test
    public void centeringLocksThePositionInTheMiddleOfTheWindow() {
        Context app = RuntimeEnvironment.getApplication();
        Editor ed = new Editor(tone(4000), RATE, 1);
        WaveView w = new WaveView(app);
        w.setPalette(Palette.of(app));
        w.setEditor(ed);
        layout(w, 600, 200);
        w.setZoom(8f);
        assertEquals(500, w.windowMs());

        w.centerOn(2000);
        assertTrue("窗口中心应落在指定位置", Math.abs(w.centerMs() - 2000) <= 2);
        assertTrue("窗口不能越过结尾", w.viewStartMs() + w.windowMs() <= ed.durationMs());

        w.centerOn(50);
        assertEquals("靠近开头时窗口左端夹到 0", 0, w.viewStartMs());
        w.centerOn(3990);
        assertEquals("靠近结尾时窗口右端夹到末尾", ed.durationMs() - w.windowMs(), w.viewStartMs());
    }

    /** 扩展进度条：拖两端收窄窗口（放大），拖中间平移视角。 */
    @Test
    public void overviewStripEdgeDragZoomsAndBodyDragPans() {
        Context app = RuntimeEnvironment.getApplication();
        Editor ed = new Editor(tone(4000), RATE, 1);
        OverviewStrip ov = new OverviewStrip(app);
        ov.setPalette(Palette.of(app));
        ov.setEditor(ed);
        final int[] win = {0, 0};
        ov.setListener(new OverviewStrip.Listener() {
            @Override
            public void onWindowChanged(int s, int w) {
                win[0] = s;
                win[1] = w;
            }
        });
        ov.setWindow(1000, 1000);
        layout(ov, 600, 36);

        /* 拖右端向左 → 窗口收窄 */
        float xRight = ov.xAt(2000);
        touch(ov, MotionEvent.ACTION_DOWN, xRight, 1000L);
        touch(ov, MotionEvent.ACTION_MOVE, ov.xAt(1500), 1020L);
        touch(ov, MotionEvent.ACTION_UP, ov.xAt(1500), 1040L);
        assertTrue("窗口应被收窄＝横向放大", win[1] < 1000);
        assertEquals("收窄时左端不动", 1000, win[0]);

        /* 拖中间 → 平移 */
        int before = win[0];
        float midX = (ov.xAt(win[0]) + ov.xAt(win[0] + win[1])) / 2f;
        touch(ov, MotionEvent.ACTION_DOWN, midX, 2000L);
        touch(ov, MotionEvent.ACTION_MOVE, midX + 100f, 2020L);
        touch(ov, MotionEvent.ACTION_UP, midX + 100f, 2040L);
        assertNotEquals("平移应改变窗口左端", before, win[0]);
        assertEquals("平移不改窗口长度", 500, win[1]);
    }

    @Test
    public void editorWithoutAudioKeepsSafeDefaults() {
        Editor ed = new Editor(null, RATE, 1);
        assertEquals(0, ed.frameCount());
        assertEquals(0f, ed.peak(), 0.0001f);
        assertNotEquals(0, ed.channels);
        assertEquals(1, ed.channels);
    }
}