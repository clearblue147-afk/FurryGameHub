package com.clearblue.videoaudioextractor;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** 用系统解码器把选中的音视频文件解成 16 位 PCM，供处理链与导出使用。 */
public final class AudioLoader {

    /** 载入结果：采样、声道与 PCM 数据。 */
    public static final class Loaded {
        public final short[] pcm;
        public final int sampleRate;
        public final int channels;

        Loaded(short[] pcm, int sampleRate, int channels) {
            this.pcm = pcm;
            this.sampleRate = sampleRate;
            this.channels = channels;
        }
    }

    private AudioLoader() {
    }

    public static Loaded load(Context c, Uri uri) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        extractor.setDataSource(c, uri, null);
        int track = -1;
        MediaFormat format = null;
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            MediaFormat f = extractor.getTrackFormat(i);
            String mime = f.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith("audio/")) {
                track = i;
                format = f;
                break;
            }
        }
        if (track < 0) {
            extractor.release();
            throw new IllegalStateException("没有找到音频轨道");
        }
        extractor.selectTrack(track);
        int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
        int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);

        MediaCodec codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
        codec.configure(format, null, null, 0);
        codec.start();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean inputDone = false;
        boolean outputDone = false;
        while (!outputDone) {
            if (!inputDone) {
                int inIndex = codec.dequeueInputBuffer(10000);
                if (inIndex >= 0) {
                    ByteBuffer in = codec.getInputBuffer(inIndex);
                    int size = extractor.readSampleData(in, 0);
                    if (size < 0) {
                        codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        inputDone = true;
                    } else {
                        codec.queueInputBuffer(inIndex, 0, size, extractor.getSampleTime(), 0);
                        extractor.advance();
                    }
                }
            }
            int outIndex = codec.dequeueOutputBuffer(info, 10000);
            if (outIndex >= 0) {
                ByteBuffer buf = codec.getOutputBuffer(outIndex);
                if (buf != null && info.size > 0) {
                    byte[] chunk = new byte[info.size];
                    buf.position(info.offset);
                    buf.limit(info.offset + info.size);
                    buf.get(chunk);
                    long cap = Runtime.getRuntime().maxMemory() / 3;
                    if (out.size() + (long) chunk.length > cap) {
                        codec.stop();
                        codec.release();
                        extractor.release();
                        throw new IllegalStateException(
                                "这个文件太长，整段解码会超出内存；先剪短再导");
                    }
                    out.write(chunk, 0, chunk.length);
                }
                codec.releaseOutputBuffer(outIndex, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
            } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat now = codec.getOutputFormat();
                if (now.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    rate = now.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                }
                if (now.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = now.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                }
            }
        }
        codec.stop();
        codec.release();
        extractor.release();

        byte[] raw = out.toByteArray();
        short[] pcm = new short[raw.length / 2];
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm);
        return new Loaded(pcm, rate, channels);
    }
}
