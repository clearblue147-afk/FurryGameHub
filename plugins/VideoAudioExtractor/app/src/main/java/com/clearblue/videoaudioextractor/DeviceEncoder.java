package com.clearblue.videoaudioextractor;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;

/**
 * 交给设备自带编码器写出 M4A(AAC) 与 FLAC。
 *
 * 不是每台设备都带这些编码器，所以每一步都可能失败：失败就返回 false，
 * 由导出结果如实告诉用户「这台设备没有该格式的编码器」，而不是悄悄少写一个文件。
 */
public final class DeviceEncoder {

    private static final String MIME_AAC = "audio/mp4a-latm";
    private static final String MIME_FLAC = "audio/flac";
    private static final int BITRATE_AAC = 192000;
    private static final int TIMEOUT_US = 5000;

    private DeviceEncoder() {
    }

    /** 这台设备能不能写这种格式。 */
    public static boolean canEncode(AudioFormat f) {
        if (f == null) return false;
        String mime = mimeOf(f);
        if (mime == null) return false;
        MediaCodec codec = null;
        try {
            codec = MediaCodec.createEncoderByType(mime);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            release(codec);
        }
    }

    /** 写出文件；失败返回 false。 */
    public static boolean encode(short[] pcm, int rate, int channels, AudioFormat f, File out) {
        if (f == null || pcm == null || pcm.length == 0) return false;
        String mime = mimeOf(f);
        if (mime == null) return false;
        if (MIME_FLAC.equals(mime)) return encodeFlac(pcm, rate, channels, out);
        return encodeAac(pcm, rate, channels, out);
    }

    private static String mimeOf(AudioFormat f) {
        if ("m4a".equals(f.ext)) return MIME_AAC;
        if ("flac".equals(f.ext)) return MIME_FLAC;
        return null;
    }

    // ---------- M4A(AAC)：编码后用 MediaMuxer 装进 MP4 容器 ----------

    private static boolean encodeAac(short[] pcm, int rate, int ch, File out) {
        MediaCodec codec = null;
        MediaMuxer muxer = null;
        boolean started = false;
        boolean ok = false;
        try {
            MediaFormat fmt = MediaFormat.createAudioFormat(MIME_AAC, rate, Math.max(1, ch));
            fmt.setInteger(MediaFormat.KEY_BIT_RATE, BITRATE_AAC);
            fmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);

            codec = MediaCodec.createEncoderByType(MIME_AAC);
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();

            muxer = new MediaMuxer(out.getAbsolutePath(),
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int track = -1;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            ByteBuffer[] inputs = codec.getInputBuffers();
            int channels = Math.max(1, ch);
            int frames = pcm.length / channels;
            int fed = 0;
            boolean eos = false;

            encode:
            while (!eos) {
                int inIdx = codec.dequeueInputBuffer(TIMEOUT_US);
                if (inIdx >= 0) {
                    ByteBuffer buf = inputs[inIdx];
                    buf.clear();
                    int samples = Math.min(buf.capacity() / 2, (frames - fed) * channels);
                    samples -= samples % channels;
                    if (samples <= 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        eos = true;
                    } else {
                        for (int i = 0; i < samples; i++) buf.putShort(pcm[fed * channels + i]);
                        codec.queueInputBuffer(inIdx, 0, samples * 2, fed * 1000000L / rate, 0);
                        fed += samples / channels;
                    }
                }

                while (true) {
                    int outIdx = codec.dequeueOutputBuffer(info, 0);
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!started) {
                            track = muxer.addTrack(codec.getOutputFormat());
                            muxer.start();
                            started = true;
                        }
                        continue;
                    }
                    if (outIdx < 0) break;
                    ByteBuffer ob = codec.getOutputBuffer(outIdx);
                    if (ob != null && info.size > 0) {
                        if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0;
                        if (info.size > 0) {
                            ob.position(info.offset);
                            ob.limit(info.offset + info.size);
                            if (!started) {
                                track = muxer.addTrack(codec.getOutputFormat());
                                muxer.start();
                                started = true;
                            }
                            muxer.writeSampleData(track, ob, info);
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        ok = started;
                        break encode;
                    }
                }
            }
        } catch (Throwable t) {
            ok = false;
        } finally {
            release(codec);
            if (muxer != null) {
                if (started) {
                    try {
                        muxer.stop();
                    } catch (Throwable ignored) {
                    }
                }
                try {
                    muxer.release();
                } catch (Throwable ignored) {
                }
            }
        }
        return ok && out.isFile() && out.length() > 0;
    }

    // ---------- FLAC：编码器直接吐 FLAC 流 ----------

    private static boolean encodeFlac(short[] pcm, int rate, int ch, File out) {
        MediaCodec codec = null;
        OutputStream os = null;
        try {
            MediaFormat fmt = MediaFormat.createAudioFormat(MIME_FLAC, rate, Math.max(1, ch));
            fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);

            codec = MediaCodec.createEncoderByType(MIME_FLAC);
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();

            os = new FileOutputStream(out, false);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            ByteBuffer[] inputs = codec.getInputBuffers();
            int channels = Math.max(1, ch);
            int frames = pcm.length / channels;
            int fed = 0;
            boolean eos = false;

            while (!eos) {
                int inIdx = codec.dequeueInputBuffer(TIMEOUT_US);
                if (inIdx >= 0) {
                    ByteBuffer buf = inputs[inIdx];
                    buf.clear();
                    int samples = Math.min(buf.capacity() / 2, (frames - fed) * channels);
                    samples -= samples % channels;
                    if (samples <= 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        eos = true;
                    } else {
                        for (int i = 0; i < samples; i++) buf.putShort(pcm[fed * channels + i]);
                        codec.queueInputBuffer(inIdx, 0, samples * 2, fed * 1000000L / rate, 0);
                        fed += samples / channels;
                    }
                }

                while (true) {
                    int outIdx = codec.dequeueOutputBuffer(info, 0);
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) continue;
                    if (outIdx < 0) break;
                    ByteBuffer ob = codec.getOutputBuffer(outIdx);
                    if (ob != null && info.size > 0) {
                        byte[] chunk = new byte[info.size];
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        ob.get(chunk);
                        os.write(chunk);
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        eos = true;
                        break;
                    }
                }
            }
            os.flush();
            return out.isFile() && out.length() > 0;
        } catch (Throwable t) {
            return false;
        } finally {
            close(os);
            release(codec);
        }
    }

    private static void release(MediaCodec codec) {
        if (codec == null) return;
        try {
            codec.stop();
        } catch (Throwable ignored) {
        }
        try {
            codec.release();
        } catch (Throwable ignored) {
        }
    }

    private static void close(OutputStream os) {
        if (os == null) return;
        try {
            os.close();
        } catch (Throwable ignored) {
        }
    }
}