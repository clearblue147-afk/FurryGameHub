package com.clearblue.furrywall;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.view.Surface;

import java.io.File;
import java.nio.ByteBuffer;

/** 把源视频降到指定短边/帧率；动态壁纸不需要音轨，输出 MP4 视频轨。 */
public final class VideoTranscoder {
    private VideoTranscoder() {}

    public static boolean transcode(File in, File out, int width, int height, int fps) {
        if (width <= 0 || height <= 0) return false;
        width = even(width); height = even(height);
        MediaExtractor extractor = null;
        MediaCodec decoder = null, encoder = null;
        Surface surface = null;
        MediaMuxer muxer = null;
        try {
            extractor = new MediaExtractor();
            extractor.setDataSource(in.getAbsolutePath());
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) { track = i; format = f; break; }
            }
            if (track < 0 || format == null) return false;
            extractor.selectTrack(track);
            String mime = format.getString(MediaFormat.KEY_MIME);
            int srcW = format.getInteger(MediaFormat.KEY_WIDTH);
            int srcH = format.getInteger(MediaFormat.KEY_HEIGHT);
            if (srcW <= 0 || srcH <= 0) return false;
            int outW = width, outH = height;
            if (outW > srcW || outH > srcH) { outW = even(srcW); outH = even(srcH); }
            int rate = fps > 0 ? fps : (format.containsKey(MediaFormat.KEY_FRAME_RATE)
                    ? format.getInteger(MediaFormat.KEY_FRAME_RATE) : 30);
            if (rate <= 0) rate = 30;

            encoder = MediaCodec.createEncoderByType("video/avc");
            MediaFormat encFmt = MediaFormat.createVideoFormat("video/avc", outW, outH);
            encFmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            encFmt.setInteger(MediaFormat.KEY_BIT_RATE, Math.max(2_000_000, outW * outH * 3));
            encFmt.setInteger(MediaFormat.KEY_FRAME_RATE, rate);
            encFmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                encFmt.setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR);
            }
            encoder.configure(encFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            surface = encoder.createInputSurface();
            encoder.start();

            decoder = MediaCodec.createDecoderByType(mime);
            decoder.configure(format, surface, null, 0);
            decoder.start();

            muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int muxTrack = -1;
            boolean muxStarted = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            long frameNs = 1_000_000_000L / rate;
            long nextPts = 0;

            while (!outputDone) {
                if (!inputDone) {
                    int inIdx = decoder.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer buf = decoder.getInputBuffer(inIdx);
                        int size = extractor.readSampleData(buf, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int decStatus = decoder.dequeueOutputBuffer(info, 10000);
                if (decStatus >= 0) {
                    boolean render = true;
                    if (fps > 0 && info.presentationTimeUs * 1000L < nextPts) render = false;
                    if (render && fps > 0) nextPts = info.presentationTimeUs * 1000L + frameNs;
                    decoder.releaseOutputBuffer(decStatus, render);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        // decoder EOS -> encoder EOS
                        int encIdx = encoder.dequeueInputBuffer(10000);
                        if (encIdx >= 0) encoder.queueInputBuffer(encIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    }
                }

                int encStatus = encoder.dequeueOutputBuffer(info, 10000);
                if (encStatus == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    muxTrack = muxer.addTrack(encoder.getOutputFormat());
                    muxer.start();
                    muxStarted = true;
                } else if (encStatus >= 0) {
                    ByteBuffer outBuf = encoder.getOutputBuffer(encStatus);
                    if (outBuf != null && info.size > 0 && muxStarted) {
                        outBuf.position(info.offset);
                        outBuf.limit(info.offset + info.size);
                        muxer.writeSampleData(muxTrack, outBuf, info);
                    }
                    encoder.releaseOutputBuffer(encStatus, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                }
                if (inputDone && decStatus == MediaCodec.INFO_TRY_AGAIN_LATER && encStatus == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    // 给编码器最后一次冲刷的机会；正常路径会在 EOS 时结束
                }
            }
            return out.length() > 1000;
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (muxer != null) { muxer.stop(); muxer.release(); } } catch (Throwable ignored) {}
            try { if (decoder != null) { decoder.stop(); decoder.release(); } } catch (Throwable ignored) {}
            try { if (encoder != null) { encoder.stop(); encoder.release(); } } catch (Throwable ignored) {}
            try { if (surface != null) surface.release(); } catch (Throwable ignored) {}
            try { if (extractor != null) extractor.release(); } catch (Throwable ignored) {}
        }
    }

    private static int even(int v) { return v % 2 == 0 ? v : v - 1; }
}
