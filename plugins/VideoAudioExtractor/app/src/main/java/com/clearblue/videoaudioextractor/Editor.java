package com.clearblue.videoaudioextractor;

import java.util.ArrayList;
import java.util.List;

/**
 * 编辑工作区：保存解码出来的原始波形与可编辑的处理结果，并提供选区与各类处理操作。
 *
 * 设计要点（对应「改没改要看得见」）：
 * 1. 每一次操作都真实改写 {@link #working}，波形图据此重绘，幅度变化肉眼可见；
 * 2. 每个操作都留下「已生效参数」（增益、淡入淡出时长、阈值、最短静音、段数），
 *    界面「当前参数」直接读这些值显示，不需要用户凭记忆猜；
 * 3. 有选区时按选区处理，没有选区时按整段处理，选区与整段都在界面上写明。
 */
public final class Editor {

    public final int sampleRate;
    public final int channels;

    /** 原始波形（载入时的初始状态，用于「重置」与「补全」参考）。 */
    private short[] original;
    /** 处理结果波形（导出与播放用这一份）。 */
    private short[] working;

    /* ---- 已生效参数：界面直接读这些字段显示「当前参数」 ---- */
    public float appliedGain = 1f;
    public int appliedFadeInMs;
    public int appliedFadeOutMs;
    public float appliedThresholdDb = -45f;
    public int appliedMinMs = 80;
    public int mutedSegments;
    public int filledSegments;
    public int trimmedMs;
    public int removedMs;
    public int croppedMs;
    public int keyframesApplied;
    /** 关键帧列表改动后还没写进波形时置真，界面显示「待应用」。 */
    public boolean keysPending;

    private int selStartMs = -1;
    private int selEndMs = -1;

    /** 撤回栈：每一步可回退的操作都先存一份快照（按总字节数控制占用，长音频也能存几步）。 */
    private static final int MAX_HISTORY = 20;
    private static final long MAX_HISTORY_BYTES = 48L * 1024 * 1024;
    private final List<Snapshot> history = new ArrayList<Snapshot>();
    private long historyBytes;

    public Editor(short[] pcm, int sampleRate, int channels) {
        this.sampleRate = sampleRate <= 0 ? 44100 : sampleRate;
        this.channels = channels <= 0 ? 1 : channels;
        this.original = pcm == null ? new short[0] : pcm;
        this.working = copyOf(this.original, 0, this.original.length);
    }

    // ---------- 基本读数 ----------

    public short[] originalRef() {
        return original;
    }

    public short[] workingRef() {
        return working;
    }

    public int frameCount() {
        return working.length / Math.max(1, channels);
    }

    public int durationMs() {
        return (int) (frameCount() * 1000L / Math.max(1, sampleRate));
    }

    /** 处理结果的峰值（0-1），用于「已应用：增益 ×1.5，峰值 0.86」这类可核对反馈。 */
    public float peak() {
        return peakOf(working);
    }

    public float originalPeak() {
        return peakOf(original);
    }

    private static float peakOf(short[] a) {
        if (a == null || a.length == 0) return 0f;
        int max = 0;
        for (int i = 0; i < a.length; i++) {
            int v = Math.abs(a[i]);
            if (v > max) max = v;
        }
        return max / 32767f;
    }

    // ---------- 选区 ----------

    public boolean hasSelection() {
        return selStartMs >= 0 && selEndMs > selStartMs;
    }

    public int selStartMs() {
        return selStartMs;
    }

    public int selEndMs() {
        return selEndMs;
    }

    /** 设定选区（自动排序、裁剪到有效范围）；区间太短视为取消选择。 */
    public void setSelection(int aMs, int bMs) {
        int dur = durationMs();
        int a = clamp(aMs, 0, dur);
        int b = clamp(bMs, 0, dur);
        if (a > b) {
            int t = a;
            a = b;
            b = t;
        }
        if (b - a < 30) {
            clearSelection();
            return;
        }
        selStartMs = a;
        selEndMs = b;
    }

    public void clearSelection() {
        selStartMs = -1;
        selEndMs = -1;
    }

    // ---------- 处理操作 ----------

    /** 整体音量（有选区只作用于选区），峰值超范围时削波。 */
    public void applyGain(float gain) {
        float g = Math.max(0f, gain);
        pushHistory();
        int[] r = activeRange();
        if (isSelectionRange(r)) {
            short[] part = copyOf(working, r[0], r[1]);
            AudioProcessor.applyGain(part, g);
            paste(part, r[0]);
        } else {
            AudioProcessor.applyGain(working, g);
        }
        appliedGain = g;
    }

    /** 缓入（有选区只作用于选区开头）。 */
    public void applyFadeIn(int ms) {
        int d = Math.max(0, ms);
        if (d == 0) return;
        pushHistory();
        int[] r = activeRange();
        if (isSelectionRange(r)) {
            short[] part = copyOf(working, r[0], r[1]);
            AudioProcessor.applyFadeIn(part, sampleRate, channels, d);
            paste(part, r[0]);
        } else {
            AudioProcessor.applyFadeIn(working, sampleRate, channels, d);
        }
        appliedFadeInMs = d;
    }

    /** 缓出（有选区只作用于选区结尾）。 */
    public void applyFadeOut(int ms) {
        int d = Math.max(0, ms);
        if (d == 0) return;
        pushHistory();
        int[] r = activeRange();
        if (isSelectionRange(r)) {
            short[] part = copyOf(working, r[0], r[1]);
            AudioProcessor.applyFadeOut(part, sampleRate, channels, d);
            paste(part, r[0]);
        } else {
            AudioProcessor.applyFadeOut(working, sampleRate, channels, d);
        }
        appliedFadeOutMs = d;
    }

    /**
     * 把低于阈值的片段静音（有选区只在选区内进行）。
     * 返回被静音的片段数——界面上会显示「已静音 N 段」，改动看得见。
     */
    public int muteBelowDb(float db) {
        pushHistory();
        int[] r = activeRange();
        double limit = limit(db);
        int step = windowSamples();
        int segments = 0;
        int i = r[0];
        while (i < r[1]) {
            int end = Math.min(r[1], i + step);
            if (!quiet(i, end, limit)) {
                i = end;
                continue;
            }
            int runStart = i;
            int runEnd = end;
            while (runEnd < r[1]) {
                int next = Math.min(r[1], runEnd + step);
                if (!quiet(runEnd, next, limit)) break;
                runEnd = next;
            }
            for (int k = runStart; k < runEnd; k++) working[k] = 0;
            segments++;
            i = runEnd;
        }
        appliedThresholdDb = db;
        mutedSegments = segments;
        return segments;
    }

    /**
     * 补全短于「最短静音时长」的静音间隙：用间隙两侧的波形线性补回，
     * 只补区间内部、两端有邻居的间隙。返回补回的段数。
     */
    public int fillBelowDb(float db, int minMs) {
        pushHistory();
        int[] r = activeRange();
        double limit = limit(db);
        int step = windowSamples();
        int minSamples = Math.max(channels, sampleRate * Math.max(1, minMs) / 1000 * channels);
        int filled = 0;
        int i = r[0];
        while (i < r[1]) {
            int end = Math.min(r[1], i + step);
            if (!quiet(i, end, limit)) {
                i = end;
                continue;
            }
            int runStart = i;
            int runEnd = end;
            while (runEnd < r[1]) {
                int next = Math.min(r[1], runEnd + step);
                if (!quiet(runEnd, next, limit)) break;
                runEnd = next;
            }
            if (runEnd - runStart < minSamples && runStart > r[0] && runEnd < r[1]) {
                fillGap(runStart, runEnd);
                filled++;
            }
            i = runEnd;
        }
        appliedThresholdDb = db;
        appliedMinMs = Math.max(1, minMs);
        filledSegments = filled;
        return filled;
    }

    /** 用两侧样本线性插值补回一段静音间隙。 */
    private void fillGap(int from, int to) {
        int span = to - from;
        if (span <= 0) return;
        short[] before = new short[channels];
        short[] after = new short[channels];
        for (int c = 0; c < channels; c++) {
            int bIdx = Math.max(0, from - channels) + Math.min(c, channels - 1);
            int aIdx = Math.min(working.length - 1, to + Math.min(c, channels - 1));
            before[c] = working[bIdx];
            after[c] = working[aIdx];
        }
        for (int k = 0; k < span; k++) {
            int c = k % channels;
            float t = (k + 1f) / (span + 1f);
            working[from + k] = (short) Math.round(before[c] * (1f - t) + after[c] * t);
        }
    }

    /** 去掉首尾静音（两个波形一起裁，保持对齐）。返回去掉的毫秒数。 */
    public int trimEdges(float db, int minMs) {
        double limit = limit(db);
        int step = windowSamples();
        int from = 0;
        int to = working.length;
        while (from + step <= to && quiet(from, from + step, limit)) from += step;
        while (to - step >= from && quiet(to - step, to, limit)) to -= step;
        if (from == 0 && to == working.length) return 0;
        if (from >= to) return 0;
        pushHistory();
        int perMs = Math.max(1, sampleRate * channels / 1000);
        int removedMs = (working.length - (to - from)) / perMs;
        working = copyOf(working, from, to);
        original = copyOf(original, from, to);
        clearSelection();
        appliedThresholdDb = db;
        appliedMinMs = Math.max(1, minMs);
        trimmedMs += removedMs;
        return removedMs;
    }

    /** 把关键帧音量包络写进处理结果（一次写入，界面显示「已应用」）。 */
    public void applyKeyframes(List<Keyframe> keys) {
        pushHistory();
        if (keys == null || keys.isEmpty()) {
            keyframesApplied = 0;
            keysPending = false;
            return;
        }
        AudioProcessor.applyEnvelope(working, sampleRate, channels, keys);
        keyframesApplied = keys.size();
        keysPending = false;
    }

    /**
     * 去掉选中区域：这一段从处理结果里删掉，波形上不再显示，导出也不会再包含它。
     * 两个波形一起删，保持对齐。返回去掉的毫秒数。
     */
    public int removeSelection() {
        if (!hasSelection()) return 0;
        int perMs = Math.max(1, sampleRate * channels / 1000);
        int from = clamp(selStartMs * perMs, 0, working.length);
        int to = clamp(selEndMs * perMs, from, working.length);
        if (to - from < perMs) return 0;
        pushHistory();
        int removed = (to - from) / perMs;
        int keepLen = working.length - (to - from);
        if (keepLen < perMs) return 0;
        working = concat(working, 0, from, to, working.length);
        original = concat(original, 0, from, to, original.length);
        clearSelection();
        removedMs += removed;
        return removed;
    }

    /**
     * 裁剪成选中区域：只保留选中的那一段，其余全部裁掉，波形上也不再显示。
     * 返回裁掉的毫秒数。
     */
    public int cropToSelection() {
        if (!hasSelection()) return 0;
        int perMs = Math.max(1, sampleRate * channels / 1000);
        int from = clamp(selStartMs * perMs, 0, working.length);
        int to = clamp(selEndMs * perMs, from, working.length);
        if (to - from < perMs) return 0;
        pushHistory();
        int cropped = (working.length - (to - from)) / perMs;
        working = copyOf(working, from, to);
        original = copyOf(original, from, to);
        clearSelection();
        croppedMs += cropped;
        return cropped;
    }

    /**
     * 合并另一段音频：重合的部分叠在一起（音量取平均，避免削波），
     * 较长的那一段多出来的部分原样保留。采样率与声道数会自动对齐。
     * 返回合并后的毫秒长度。
     */
    public int mergeWith(short[] other, int otherRate, int otherChannels) {
        if (other == null || other.length == 0) return durationMs();
        pushHistory();
        short[] b = AudioExporter.resample(other, otherRate, sampleRate, otherChannels, channels);
        int n = Math.max(working.length, b.length);
        short[] mixed = new short[n];
        for (int i = 0; i < n; i++) {
            boolean inA = i < working.length;
            boolean inB = i < b.length;
            int v;
            if (inA && inB) {
                v = Math.round((working[i] + b[i]) / 2f);
            } else if (inA) {
                v = working[i];
            } else {
                v = b[i];
            }
            mixed[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, v));
        }
        working = mixed;
        original = copyOf(mixed, 0, mixed.length);
        clearSelection();
        return durationMs();
    }

    // ---------- 撤回 ----------

    public boolean canUndo() {
        return !history.isEmpty();
    }

    public int undoCount() {
        return history.size();
    }

    /** 回退一步。返回是否真的回退过。 */
    public boolean undo() {
        if (history.isEmpty()) return false;
        Snapshot s = history.remove(history.size() - 1);
        historyBytes -= (long) s.working.length * 2;
        working = s.working;
        original = s.original;
        appliedGain = s.gain;
        appliedFadeInMs = s.fadeIn;
        appliedFadeOutMs = s.fadeOut;
        appliedThresholdDb = s.threshold;
        appliedMinMs = s.min;
        mutedSegments = s.muted;
        filledSegments = s.filled;
        trimmedMs = s.trimmed;
        removedMs = s.removed;
        croppedMs = s.cropped;
        keyframesApplied = s.keys;
        keysPending = s.keysPending;
        selStartMs = s.selStart;
        selEndMs = s.selEnd;
        return true;
    }

    private void pushHistory() {
        Snapshot s = new Snapshot(copyOf(working, 0, working.length), original,
                appliedGain, appliedFadeInMs, appliedFadeOutMs, appliedThresholdDb, appliedMinMs,
                mutedSegments, filledSegments, trimmedMs, removedMs, croppedMs, keyframesApplied,
                keysPending, selStartMs, selEndMs);
        history.add(s);
        historyBytes += (long) s.working.length * 2;
        while (history.size() > MAX_HISTORY
                || (historyBytes > MAX_HISTORY_BYTES && history.size() > 1)) {
            Snapshot old = history.remove(0);
            historyBytes -= (long) old.working.length * 2;
        }
    }

    /** 一步操作的快照：处理结果、原始参考与各项已生效参数。 */
    private static final class Snapshot {
        final short[] working;
        final short[] original;
        final float gain;
        final int fadeIn;
        final int fadeOut;
        final float threshold;
        final int min;
        final int muted;
        final int filled;
        final int trimmed;
        final int removed;
        final int cropped;
        final int keys;
        final boolean keysPending;
        final int selStart;
        final int selEnd;

        Snapshot(short[] working, short[] original, float gain, int fadeIn, int fadeOut,
                 float threshold, int min, int muted, int filled, int trimmed, int removed,
                 int cropped, int keys, boolean keysPending, int selStart, int selEnd) {
            this.working = working;
            this.original = original;
            this.gain = gain;
            this.fadeIn = fadeIn;
            this.fadeOut = fadeOut;
            this.threshold = threshold;
            this.min = min;
            this.muted = muted;
            this.filled = filled;
            this.trimmed = trimmed;
            this.removed = removed;
            this.cropped = cropped;
            this.keys = keys;
            this.keysPending = keysPending;
            this.selStart = selStart;
            this.selEnd = selEnd;
        }
    }

    /** 恢复到原始波形。 */
    public void reset() {
        pushHistory();
        working = copyOf(original, 0, original.length);
        appliedGain = 1f;
        appliedFadeInMs = 0;
        appliedFadeOutMs = 0;
        mutedSegments = 0;
        filledSegments = 0;
        trimmedMs = 0;
        removedMs = 0;
        croppedMs = 0;
        keyframesApplied = 0;
        keysPending = false;
        clearSelection();
    }

    /** 整段（或选区）的平均响度，用于确认改动幅度。 */
    public float rms() {
        short[] a = working;
        if (a == null || a.length == 0) return 0f;
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            double v = a[i] / 32768.0;
            sum += v * v;
        }
        return (float) Math.sqrt(sum / a.length);
    }

    // ---------- 内部工具 ----------

    /** 当前作用范围（采样下标，左闭右开）：有选区用选区，否则整段。 */
    private int[] activeRange() {
        if (hasSelection()) {
            int perMs = Math.max(1, sampleRate * channels / 1000);
            int from = clamp(selStartMs * perMs, 0, working.length);
            int to = clamp(selEndMs * perMs, 0, working.length);
            if (to > from) return new int[]{from, to};
        }
        return new int[]{0, working.length};
    }

    private boolean isSelectionRange(int[] r) {
        return hasSelection() && r[1] > r[0];
    }

    private int windowSamples() {
        return Math.max(channels, sampleRate / 100 * channels);
    }

    private double limit(float db) {
        return Math.pow(10, db / 20.0) * 32767.0;
    }

    private boolean quiet(int from, int to, double limit) {
        if (from < 0 || to > working.length || from >= to) return false;
        for (int i = from; i < to; i++) {
            if (Math.abs(working[i]) > limit) return false;
        }
        return true;
    }

    /** 取 src 的 [a1,b1) 与 [a2,b2) 拼成一段（去掉中间那截用）。 */
    private static short[] concat(short[] src, int a1, int b1, int a2, int b2) {
        if (src == null) return new short[0];
        int x1 = clamp(a1, 0, src.length);
        int y1 = clamp(b1, x1, src.length);
        int x2 = clamp(a2, 0, src.length);
        int y2 = clamp(b2, x2, src.length);
        short[] out = new short[(y1 - x1) + (y2 - x2)];
        System.arraycopy(src, x1, out, 0, y1 - x1);
        System.arraycopy(src, x2, out, y1 - x1, y2 - x2);
        return out;
    }

    private static short[] copyOf(short[] src, int from, int to) {
        if (src == null) return new short[0];
        int a = clamp(from, 0, src.length);
        int b = clamp(to, a, src.length);
        short[] out = new short[b - a];
        System.arraycopy(src, a, out, 0, out.length);
        return out;
    }

    private void paste(short[] part, int at) {
        if (part == null) return;
        int n = Math.min(part.length, working.length - at);
        if (n <= 0) return;
        System.arraycopy(part, 0, working, at, n);
    }

    private static int clamp(int v, int lo, int hi) {
        if (v < lo) return lo;
        return v > hi ? hi : v;
    }
}