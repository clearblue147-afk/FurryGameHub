package com.clearblue.videoaudioextractor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 纯逻辑音频处理链：去首尾静音 → 关键帧音量包络 → 整体音量 → 缓入缓出。
 * 全部对 16 位 PCM 采样数组操作，方便单独验证。
 */
public final class AudioProcessor {

    /** 一次处理用到的参数。 */
    public static final class Settings {
        public boolean trimSilence = true;
        public float silenceDb = -45f;
        public int minSilenceMs = 120;
        public int fadeInMs = 150;
        public int fadeOutMs = 300;
        public float gain = 1f;
        public final List<Keyframe> keyframes = new ArrayList<Keyframe>();
    }

    private AudioProcessor() {
    }

    /** 去掉开头与结尾的静音（按阈值与最短静音时长判定）。 */
    public static short[] trimSilence(short[] src, int sampleRate, int channels,
                                      float silenceDb, int minSilenceMs) {
        if (src == null || src.length == 0) return src;
        double limit = Math.pow(10, silenceDb / 20.0) * 32767.0;
        int window = Math.max(1, sampleRate * Math.max(1, minSilenceMs) / 1000 * Math.max(1, channels));
        int start = 0;
        while (start + window <= src.length && quiet(src, start, start + window, limit)) start += window;
        int end = src.length;
        while (end - window >= start && quiet(src, end - window, end, limit)) end -= window;
        if (start >= end) return new short[0];
        short[] out = new short[end - start];
        System.arraycopy(src, start, out, 0, out.length);
        return out;
    }

    private static boolean quiet(short[] pcm, int from, int to, double limit) {
        for (int i = from; i < to; i++) {
            if (Math.abs(pcm[i]) > limit) return false;
        }
        return true;
    }

    /** 整体音量（1.0 保持不变），超出范围做削波。 */
    public static void applyGain(short[] pcm, float gain) {
        if (pcm == null || gain == 1f) return;
        for (int i = 0; i < pcm.length; i++) {
            long v = Math.round(pcm[i] * gain);
            pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, v));
        }
    }

    /** 按关键帧位置与曲线生成音量包络（关键帧之前用第一个值，之后用最后一个值）。 */
    public static void applyEnvelope(short[] pcm, int sampleRate, int channels, List<Keyframe> keyframes) {
        if (pcm == null || keyframes == null || keyframes.isEmpty()) return;
        List<Keyframe> keys = new ArrayList<Keyframe>(keyframes);
        Collections.sort(keys, new Comparator<Keyframe>() {
            @Override
            public int compare(Keyframe a, Keyframe b) {
                return a.timeMs - b.timeMs;
            }
        });

        int frames = pcm.length / Math.max(1, channels);
        if (frames == 0) return;
        int perFrame = Math.max(1, channels);
        int keyIndex = 0;
        for (int f = 0; f < frames; f++) {
            int ms = (int) (f * 1000L / Math.max(1, sampleRate));
            while (keyIndex + 1 < keys.size() && ms > keys.get(keyIndex + 1).timeMs) keyIndex++;
            float factor;
            if (keyIndex + 1 >= keys.size()) {
                factor = keys.get(keys.size() - 1).gain;
            } else {
                Keyframe from = keys.get(keyIndex);
                Keyframe to = keys.get(keyIndex + 1);
                int span = Math.max(1, to.timeMs - from.timeMs);
                float t = (ms - from.timeMs) / (float) span;
                if (t < 0f) t = 0f;
                float curve = from.curve.at(t);
                factor = from.gain + (to.gain - from.gain) * curve;
            }
            for (int c = 0; c < perFrame; c++) {
                int idx = f * perFrame + c;
                if (idx >= pcm.length) break;
                long v = Math.round(pcm[idx] * factor);
                pcm[idx] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, v));
            }
        }
    }

    /** 缓入：开头 durationMs 内音量由 0 渐增到原始水平。 */
    public static void applyFadeIn(short[] pcm, int sampleRate, int channels, int durationMs) {
        if (pcm == null || durationMs <= 0) return;
        int total = samples(sampleRate, durationMs);
        int stride = Math.max(1, channels);
        for (int i = 0; i < total && i < pcm.length; i += stride) {
            float k = (i + 1) / (float) total;
            for (int c = 0; c < stride; c++) {
                int idx = i + c;
                if (idx < pcm.length) pcm[idx] = (short) Math.round(pcm[idx] * k);
            }
        }
    }

    /** 缓出：结尾 durationMs 内音量渐减到 0。 */
    public static void applyFadeOut(short[] pcm, int sampleRate, int channels, int durationMs) {
        if (pcm == null || durationMs <= 0) return;
        int total = samples(sampleRate, durationMs);
        int stride = Math.max(1, channels);
        int start = Math.max(0, pcm.length - total);
        for (int i = start; i < pcm.length; i += stride) {
            float k = 1f - (i - start) / (float) total;
            for (int c = 0; c < stride; c++) {
                int idx = i + c;
                if (idx < pcm.length) pcm[idx] = (short) Math.round(pcm[idx] * k);
            }
        }
    }

    private static int samples(int sampleRate, int ms) {
        return Math.max(1, sampleRate * ms / 1000);
    }

    /** 完整链路：去静音 → 关键帧包络 → 整体音量 → 缓入缓出。 */
    public static short[] process(short[] src, int sampleRate, int channels, Settings s) {
        if (src == null) return null;
        short[] pcm = src;
        if (s.trimSilence) {
            pcm = trimSilence(pcm, sampleRate, channels, s.silenceDb, s.minSilenceMs);
        }
        short[] work = new short[pcm.length];
        System.arraycopy(pcm, 0, work, 0, pcm.length);

        applyEnvelope(work, sampleRate, channels, s.keyframes);
        applyGain(work, s.gain);
        applyFadeIn(work, sampleRate, channels, s.fadeInMs);
        applyFadeOut(work, sampleRate, channels, s.fadeOutMs);
        return work;
    }
}
