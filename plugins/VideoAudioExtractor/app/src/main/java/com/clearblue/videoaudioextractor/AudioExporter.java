package com.clearblue.videoaudioextractor;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 导出：把处理后的 PCM 写成所选格式，落在与主软件一致的共享目录里；
 * 导出文件名与被处理文件的名字一致（多格式同时导出时在名字后带上格式标识）。
 */
public final class AudioExporter {

    /** 导出目录名（放在插件的软件名目录下）。 */
    public static final String OUT_DIR = "导出音频";

    private AudioExporter() {
    }

    /** 用户点了取消：每导完一种格式就检查一次，不再往下写别的格式。 */
    public static volatile boolean CANCEL;

    public static File outputDir(Context c) {
        File dir = new File(Storage.appDir(c), OUT_DIR);
        Storage.ensure(dir);
        return dir;
    }

    /* ---- 没写出来的原因：每种都如实告诉用户，不悄悄少写一个文件 ---- */
    public static final int FAIL_NONE = 0;
    public static final int FAIL_NO_ENCODER = 1;
    public static final int FAIL_NEED_ENDPOINT = 2;
    public static final int FAIL_OFFLINE = 3;
    public static final int FAIL_NETWORK = 4;
    public static final int FAIL_IO = 5;

    /** 一种格式的导出结果。 */
    public static final class Outcome {
        public final AudioFormat format;
        public final File file;
        public final int status;

        Outcome(AudioFormat format, File file, int status) {
            this.format = format;
            this.file = file;
            this.status = status;
        }

        public boolean ok() {
            return status == FAIL_NONE && file != null;
        }
    }

    /** 一次导出的完整结果。 */
    public static final class Report {
        public final List<Outcome> outcomes = new ArrayList<Outcome>();

        public List<File> written() {
            List<File> list = new ArrayList<File>();
            for (Outcome o : outcomes) {
                if (o.ok()) list.add(o.file);
            }
            return list;
        }

        public int failureCount() {
            int n = 0;
            for (Outcome o : outcomes) {
                if (!o.ok()) n++;
            }
            return n;
        }
    }

    /** 导出计划里所有格式，返回真正落盘的文件（写不出的格式会被跳过）。 */
    public static List<File> exportAll(Context c, String sourceName, short[] pcm, int srcRate,
                                       int srcChannels, List<AudioFormat> formats) {
        return exportAll(c, sourceName, pcm, srcRate, srcChannels, formats, "");
    }

    public static List<File> exportAll(Context c, String sourceName, short[] pcm, int srcRate,
                                       int srcChannels, List<AudioFormat> formats, String endpoint) {
        return exportDetailed(c, sourceName, pcm, srcRate, srcChannels, formats, endpoint).written();
    }

    /**
     * 逐种格式导出，并把每种的结果（成功或原因）都记下来。
     * WAV 直接写；M4A/FLAC 交给设备编码器；需要联网的格式走云端转码。
     */
    public static Report exportDetailed(Context c, String sourceName, short[] pcm, int srcRate,
                                        int srcChannels, List<AudioFormat> formats, String endpoint) {
        Report report = new Report();
        if (pcm == null || formats == null || formats.isEmpty()) return report;
        File dir = outputDir(c);
        String base = baseName(sourceName);
        boolean many = formats.size() > 1;

        for (AudioFormat f : formats) {
            if (CANCEL) break;
            String name = many ? base + "_" + f.shortId() + "." + f.ext : base + "." + f.ext;
            File out = new File(dir, name);
            int status = FAIL_IO;
            try {
                short[] data = resample(pcm, srcRate, f.sampleRate, srcChannels, f.channels);
                if (f.kind == AudioFormat.VIA_WAV) {
                    status = writeWav(out, data, f.sampleRate, f.channels, f.encoding)
                            ? FAIL_NONE : FAIL_IO;
                } else if (f.kind == AudioFormat.VIA_DEVICE) {
                    status = DeviceEncoder.encode(data, f.sampleRate, f.channels, f, out)
                            ? FAIL_NONE : FAIL_NO_ENCODER;
                } else {
                    status = exportMp3(c, data, f, out, endpoint);
                }
            } catch (Throwable t) {
                status = FAIL_IO;
            }
            if (status == FAIL_NONE && (!out.isFile() || out.length() <= 0)) status = FAIL_IO;
            report.outcomes.add(new Outcome(f, status == FAIL_NONE ? out : null, status));
        }
        return report;
    }

    /**
     * MP3：先在本机编码（LAME 的 Java 移植），编不出来才退回云端转码。
     * 这样没配转码地址、或者离线的时候也能正常导出。
     */
    private static int exportMp3(Context c, short[] data, AudioFormat f, File out, String endpoint) {
        File tmp = null;
        try {
            tmp = new File(c.getCacheDir(), "mp3_source.wav");
            if (!writeWav(tmp, data, f.sampleRate, f.channels, AudioFormat.PCM16)) return FAIL_IO;
            if (Mp3Encoder.encode(tmp, bitrateOf(f), out)) return FAIL_NONE;
        } catch (Throwable t) {
            /* 本地编码失败，继续尝试云端 */
        } finally {
            if (tmp != null && tmp.isFile()) {
                try {
                    tmp.delete();
                } catch (Throwable ignored) {
                }
            }
        }
        if (out.exists() && out.length() <= 0) {
            try {
                out.delete();
            } catch (Throwable ignored) {
            }
        }
        if (endpoint == null || endpoint.trim().length() == 0) return FAIL_NO_ENCODER;
        if (!CloudEncoder.isOnline(c)) return FAIL_OFFLINE;
        return exportViaCloud(c, data, f, out, endpoint);
    }

    /** 从格式标识里取码率：mp3_320_44100_2 → 320。 */
    private static int bitrateOf(AudioFormat f) {
        String id = f == null || f.id == null ? "" : f.id;
        int a = id.indexOf('_');
        int b = id.indexOf('_', a + 1);
        if (a > 0 && b > a) {
            try {
                return Integer.parseInt(id.substring(a + 1, b));
            } catch (Throwable ignored) {
            }
        }
        return 128;
    }

    /** 需要联网的格式：先写一份临时 WAV，再交给云端转码。 */
    private static int exportViaCloud(Context c, short[] data, AudioFormat f, File out, String endpoint) {
        if (endpoint == null || endpoint.trim().length() == 0) return FAIL_NEED_ENDPOINT;
        if (!CloudEncoder.isOnline(c)) return FAIL_OFFLINE;
        File tmp = null;
        try {
            tmp = new File(c.getCacheDir(), "cloud_upload.wav");
            if (!writeWav(tmp, data, f.sampleRate, f.channels, AudioFormat.PCM16)) return FAIL_IO;
            return CloudEncoder.convert(tmp, endpoint, f.ext, out) == null ? FAIL_NETWORK : FAIL_NONE;
        } catch (Throwable t) {
            return FAIL_NETWORK;
        } finally {
            if (tmp != null && tmp.isFile()) {
                try {
                    tmp.delete();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** 取源文件的主名（不含扩展名）。 */
    public static String baseName(String sourceName) {
        if (sourceName == null || sourceName.length() == 0) return "audio";
        int slash = Math.max(sourceName.lastIndexOf('/'), sourceName.lastIndexOf('\\'));
        String name = slash >= 0 ? sourceName.substring(slash + 1) : sourceName;
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        return name.length() == 0 ? "audio" : name;
    }

    /** 声道数与采样率的简单转换（同采样率同声道时直接返回原数组）。 */
    public static short[] resample(short[] src, int srcRate, int dstRate, int srcCh, int dstCh) {
        int frames = src.length / Math.max(1, srcCh);
        int outFrames = srcRate == dstRate ? frames : Math.max(1, Math.round(frames * (float) dstRate / srcRate));
        short[] out = new short[outFrames * Math.max(1, dstCh)];
        for (int i = 0; i < outFrames; i++) {
            int srcFrame = srcRate == dstRate ? i : Math.min(frames - 1, (int) ((long) i * srcRate / dstRate));
            for (int c = 0; c < dstCh; c++) {
                int srcCh2 = Math.min(c, srcCh - 1);
                out[i * dstCh + c] = src[srcFrame * srcCh + srcCh2];
            }
        }
        return out;
    }

    /** 写 WAV：16 位 / 24 位 / 32 位浮点。 */
    public static boolean writeWav(File file, short[] pcm, int rate, int channels, int encoding) {
        OutputStream out = null;
        try {
            int bits = encoding == AudioFormat.PCM24 ? 24 : encoding == AudioFormat.PCM32F ? 32 : 16;
            int bytesPerSample = bits / 8;
            int dataSize = pcm.length * bytesPerSample;
            byte[] header = wavHeader(dataSize, rate, channels, bits, encoding == AudioFormat.PCM32F ? 3 : 1);
            out = new FileOutputStream(file, false);
            out.write(header);
            byte[] buf = new byte[Math.max(1, bytesPerSample) * 4096];
            int idx = 0;
            while (idx < pcm.length) {
                int n = Math.min(4096, pcm.length - idx);
                int off = 0;
                for (int i = 0; i < n; i++) {
                    short v = pcm[idx + i];
                    if (bits == 16) {
                        buf[off++] = (byte) (v & 0xFF);
                        buf[off++] = (byte) ((v >> 8) & 0xFF);
                    } else if (bits == 24) {
                        int s = v << 8;
                        buf[off++] = (byte) (s & 0xFF);
                        buf[off++] = (byte) ((s >> 8) & 0xFF);
                        buf[off++] = (byte) ((s >> 16) & 0xFF);
                    } else {
                        float f = v / 32768f;
                        int b = Float.floatToIntBits(f);
                        buf[off++] = (byte) (b & 0xFF);
                        buf[off++] = (byte) ((b >> 8) & 0xFF);
                        buf[off++] = (byte) ((b >> 16) & 0xFF);
                        buf[off++] = (byte) ((b >> 24) & 0xFF);
                    }
                }
                out.write(buf, 0, off);
                idx += n;
            }
            out.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            close(out);
        }
    }

    /** 标准 44 字节 WAV 头。 */
    static byte[] wavHeader(int dataSize, int rate, int channels, int bits, int format) {
        int byteRate = rate * channels * bits / 8;
        int blockAlign = channels * bits / 8;
        byte[] h = new byte[44];
        put(h, 0, "RIFF");
        putInt(h, 4, 36 + dataSize);
        put(h, 8, "WAVE");
        put(h, 12, "fmt ");
        putInt(h, 16, 16);
        putShort(h, 20, format);
        putShort(h, 22, channels);
        putInt(h, 24, rate);
        putInt(h, 28, byteRate);
        putShort(h, 32, blockAlign);
        putShort(h, 34, bits);
        put(h, 36, "data");
        putInt(h, 40, dataSize);
        return h;
    }

    private static void put(byte[] h, int off, String s) {
        for (int i = 0; i < s.length(); i++) h[off + i] = (byte) s.charAt(i);
    }

    private static void putInt(byte[] h, int off, int v) {
        h[off] = (byte) (v & 0xFF);
        h[off + 1] = (byte) ((v >> 8) & 0xFF);
        h[off + 2] = (byte) ((v >> 16) & 0xFF);
        h[off + 3] = (byte) ((v >> 24) & 0xFF);
    }

    private static void putShort(byte[] h, int off, int v) {
        h[off] = (byte) (v & 0xFF);
        h[off + 1] = (byte) ((v >> 8) & 0xFF);
    }

    private static void close(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Throwable ignored) {
        }
    }
}
