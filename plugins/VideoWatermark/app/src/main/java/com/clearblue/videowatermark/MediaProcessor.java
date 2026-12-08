package com.clearblue.videowatermark;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

/** 真实的视频重编码：逐帧解码 + 画保护层 + H.264 编码 + 原音频轨道。 */
public final class MediaProcessor {

    public interface Listener { void progress(int percent, String message); }

    private MediaProcessor() {}

    public static File process(Context ctx, Uri uri, ProtectSettings st, File out, Listener l)
            throws Exception {
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        MediaExtractor ex = new MediaExtractor();
        MediaCodec enc = null;
        MediaMuxer mux = null;
        FrameGrabber grabber = null;
        try {
            mmr.setDataSource(ctx, uri);
            String durS = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durationMs = durS == null ? 0 : Long.parseLong(durS);
            int sw = intMeta(mmr, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH, 720);
            int sh = intMeta(mmr, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT, 1280);
            int rotation = intMeta(mmr, MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION, 0);
            boolean swap = rotation == 90 || rotation == 270;
            int rawW = swap ? sh : sw;
            int rawH = swap ? sw : sh;

            ex.setDataSource(ctx, uri, null);
            int videoTrack = -1, audioTrack = -1;
            MediaFormat audioFmt = null;
            MediaFormat videoFmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (videoTrack < 0 && mime != null && mime.startsWith("video/")) {
                    videoTrack = i;
                    videoFmt = f;
                } else if (audioTrack < 0 && mime != null && mime.startsWith("audio/")) {
                    audioTrack = i;
                    audioFmt = f;
                }
            }
            if (videoTrack < 0) throw new Exception("这个文件没有视频轨道");

            // 分辨率：原画质或指定短边 1080/720/180；帧率：原帧率或指定值。
            int targetShort = 0;
            if (st.exportResolution == 1) targetShort = 1080;
            else if (st.exportResolution == 2) targetShort = 720;
            else if (st.exportResolution == 3) targetShort = 180;
            float outScale = 1f;
            if (targetShort > 0) outScale = targetShort / (float) Math.min(rawW, rawH);
            int outW = even(Math.max(2, Math.round(rawW * outScale)));
            int outH = even(Math.max(2, Math.round(rawH * outScale)));
            int sourceFps = 30;
            if (videoFmt != null && videoFmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                try { sourceFps = (int) Math.round(videoFmt.getFloat(MediaFormat.KEY_FRAME_RATE)); }
                catch (Throwable ignored) {
                    try { sourceFps = videoFmt.getInteger(MediaFormat.KEY_FRAME_RATE); }
                    catch (Throwable ignored2) {}
                }
            }
            if (sourceFps <= 0 || sourceFps > 120) sourceFps = 30;
            int fps = st.exportFps > 0 ? st.exportFps : sourceFps;
            if (fps <= 0 || fps > 120) fps = sourceFps;

            mux = new MediaMuxer(out.getAbsolutePath(),
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int muxAudio = -1;
            if (audioFmt != null) {
                try { muxAudio = mux.addTrack(audioFmt); } catch (Throwable ignored) {}
            }

            MediaFormat fmt = MediaFormat.createVideoFormat("video/avc", outW, outH);
            enc = MediaCodec.createEncoderByType("video/avc");
            int colorFmt = chooseColorFormat(enc);
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFmt);
            fmt.setInteger(MediaFormat.KEY_BIT_RATE, Math.min(12_000_000, outW * outH * 3));
            fmt.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
            fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
            enc.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            enc.start();
            // 优先用硬件解码器顺序取帧；比 MediaMetadataRetriever 逐帧 seek 快很多。
            grabber = FrameGrabber.create(ctx, uri);

            int muxVideo = -1;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long frameUs = 1_000_000L / fps;
            int frameCount = Math.max(1, (int) Math.ceil(durationMs / 1000.0 * fps));
            Bitmap last = null;
            boolean started = false;
            long pts = 0;
            final Bitmap outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            final Canvas outCanvas = new Canvas(outBmp);
            final Paint drawPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
            final int[] argb = new int[outW * outH];
            final byte[] yPlane = new byte[outW * outH];
            final byte[] uPlane = new byte[(outW / 2) * (outH / 2)];
            final byte[] vPlane = new byte[(outW / 2) * (outH / 2)];

            // 导出前把水印合成成静态图层，整段视频只生成一次，逐帧只贴图。
            st.previewMode = true;
            Bitmap textLayer = null, imageLayer = null, moireLayer = null;
            if (st.textEnabled || st.selfEnabled) {
                textLayer = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
                OverlayRenderer.drawTextLayer(new Canvas(textLayer), outW, outH, st);
            }
            if (st.imageEnabled && st.watermarkBitmap != null) {
                imageLayer = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
                OverlayRenderer.drawImageLayer(new Canvas(imageLayer), outW, outH, st);
            }
            if (st.moireEnabled) {
                moireLayer = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
                OverlayRenderer.drawMoireLayer(new Canvas(moireLayer), outW, outH, st);
            }
            st.previewMode = false;
            Paint textPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
            PorterDuff.Mode tm = OverlayRenderer.blendMode(st.textBlend, st);
            if (tm != PorterDuff.Mode.SRC_OVER) textPaint.setXfermode(new PorterDuffXfermode(tm));
            Paint moirePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
            PorterDuff.Mode mm = OverlayRenderer.blendMode(st.moireBlend, st);
            if (mm != PorterDuff.Mode.SRC_OVER) moirePaint.setXfermode(new PorterDuffXfermode(mm));

            for (int i = 0; i < frameCount; i++) {
                Bitmap frame = null;
                if (grabber != null) {
                    try { frame = grabber.at(i * frameUs); } catch (Throwable ignored) { grabber = null; }
                }
                if (frame == null && grabber == null) {
                    try {
                        frame = mmr.getFrameAtTime(i * frameUs,
                                MediaMetadataRetriever.OPTION_CLOSEST);
                    } catch (Throwable ignored) {}
                }
                if (frame == null) frame = last;
                if (frame == null) continue;
                last = frame;
                outCanvas.drawColor(Color.BLACK);
                int fw = frame.getWidth(), fh = frame.getHeight();
                int vw = swap ? fh : fw, vh = swap ? fw : fh;
                float sc = Math.max(outW / (float) vw, outH / (float) vh);
                int dw = Math.round(fw * sc), dh = Math.round(fh * sc);
                Rect dst = new Rect((outW - dw) / 2, (outH - dh) / 2,
                        (outW + dw) / 2, (outH + dh) / 2);
                outCanvas.save();
                if (swap) outCanvas.rotate(rotation, outW / 2f, outH / 2f);
                outCanvas.drawBitmap(frame, null, dst, drawPaint);
                outCanvas.restore();
                if (textLayer != null) outCanvas.drawBitmap(textLayer, 0, 0, textPaint);
                if (imageLayer != null) outCanvas.drawBitmap(imageLayer, 0, 0, null);
                if (moireLayer != null) outCanvas.drawBitmap(moireLayer, 0, 0, moirePaint);
                feed(enc, outBmp, pts, colorFmt, argb, yPlane, uPlane, vPlane);

                while (true) {
                    int oi = enc.dequeueOutputBuffer(info, 0);
                    if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) break;
                    if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        muxVideo = mux.addTrack(enc.getOutputFormat());
                        if (!started) { mux.start(); started = true; }
                    } else if (oi >= 0) {
                        ByteBuffer bb = enc.getOutputBuffer(oi);
                        if (bb != null && info.size > 0 && muxVideo >= 0) {
                            bb.position(info.offset);
                            bb.limit(info.offset + info.size);
                            mux.writeSampleData(muxVideo, bb, info);
                        }
                        enc.releaseOutputBuffer(oi, false);
                    } else break;
                }
                pts += frameUs;
                if (l != null) l.progress(5 + (int) ((i + 1) * 78L / frameCount),
                        "正在处理第 " + (i + 1) + " / " + frameCount + " 帧");
            }

            if (grabber != null) { grabber.release(); grabber = null; }
            if (textLayer != null) textLayer.recycle();
            if (imageLayer != null) imageLayer.recycle();
            if (moireLayer != null) moireLayer.recycle();

            // 结束编码器
            int inIdx = enc.dequeueInputBuffer(100000);
            if (inIdx >= 0) {
                enc.queueInputBuffer(inIdx, 0, 0, pts,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            }
            boolean eos = false;
            long deadline = System.currentTimeMillis() + 30000;
            while (!eos && System.currentTimeMillis() < deadline) {
                int oi = enc.dequeueOutputBuffer(info, 20000);
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (muxVideo < 0) {
                        muxVideo = mux.addTrack(enc.getOutputFormat());
                    }
                    if (!started) { mux.start(); started = true; }
                } else if (oi >= 0) {
                    if (info.flags != 0 && (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eos = true;
                    ByteBuffer bb = enc.getOutputBuffer(oi);
                    if (bb != null && info.size > 0 && muxVideo >= 0) {
                        bb.position(info.offset);
                        bb.limit(info.offset + info.size);
                        mux.writeSampleData(muxVideo, bb, info);
                    }
                    enc.releaseOutputBuffer(oi, false);
                }
            }
            if (!started) throw new Exception("编码器没有输出视频格式");

            // 复制原音频
            if (audioTrack >= 0 && muxAudio >= 0) {
                ex.selectTrack(audioTrack);
                ByteBuffer ab = ByteBuffer.allocate(512 * 1024);
                while (true) {
                    int size = ex.readSampleData(ab, 0);
                    if (size < 0) break;
                    long t = ex.getSampleTime();
                    ab.position(0);
                    ab.limit(size);
                    info.set(0, size, t, 0);
                    mux.writeSampleData(muxAudio, ab, info);
                    ex.advance();
                }
            }
            if (l != null) l.progress(96, "正在写入音频");
            return out;
        } finally {
            try { if (grabber != null) grabber.release(); } catch (Throwable ignored) {}
            try { if (enc != null) { enc.stop(); enc.release(); } } catch (Throwable ignored) {}
            try { if (mux != null) { mux.stop(); mux.release(); } } catch (Throwable ignored) {}
            try { ex.release(); } catch (Throwable ignored) {}
            try { mmr.release(); } catch (Throwable ignored) {}
        }
    }

    /** 顺序硬件解码取帧，避免 MediaMetadataRetriever 每帧重新 seek。 */
    private static final class FrameGrabber {
        private final MediaExtractor ex;
        private final MediaCodec dec;
        private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        private boolean inputDone, outputDone;
        private Bitmap bmp, cached;
        private int[] pixels;
        private long lastPts = -1;

        static FrameGrabber create(Context ctx, Uri uri) {
            try { return new FrameGrabber(ctx, uri); }
            catch (Throwable t) { return null; }
        }

        private FrameGrabber(Context ctx, Uri uri) throws Exception {
            ex = new MediaExtractor();
            ex.setDataSource(ctx, uri, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) {
                    track = i; fmt = f; break;
                }
            }
            if (track < 0 || fmt == null) throw new Exception("没有视频轨道");
            ex.selectTrack(track);
            dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            dec.configure(fmt, null, null, 0);
            dec.start();
        }

        Bitmap next() throws Exception {
            while (!outputDone) {
                feedInput();
                int oi = dec.dequeueOutputBuffer(info, 10000);
                if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) continue;
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) continue;
                if (oi < 0) continue;

                boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                lastPts = info.presentationTimeUs;
                Image image = dec.getOutputImage(oi);
                Bitmap out = image == null ? null : toBitmap(image);
                dec.releaseOutputBuffer(oi, false);
                if (eos) outputDone = true;
                if (out != null) return out;
                if (outputDone) return null;
            }
            return null;
        }

        private void feedInput() {
            if (inputDone) return;
            int idx = dec.dequeueInputBuffer(0);
            if (idx < 0) return;
            ByteBuffer bb = dec.getInputBuffer(idx);
            int size = ex.readSampleData(bb, 0);
            if (size < 0) {
                dec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                inputDone = true;
                return;
            }
            dec.queueInputBuffer(idx, 0, size, ex.getSampleTime(), 0);
            ex.advance();
        }

        /** 取目标时间点对应的一帧；低帧率时跳过中间帧，高帧率时复用。 */
        Bitmap at(long targetUs) throws Exception {
            if (cached == null) cached = next();
            while (cached != null && lastPts < targetUs) {
                Bitmap b = next();
                if (b == null) break;
                cached = b;
            }
            return cached;
        }

        private Bitmap toBitmap(Image image) {
            int w = image.getWidth(), h = image.getHeight();
            if (w <= 0 || h <= 0) return null;
            Image.Plane[] ps = image.getPlanes();
            if (ps.length < 2) return null;
            if (bmp == null || bmp.getWidth() != w || bmp.getHeight() != h) {
                bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                pixels = new int[w * h];
            }
            ByteBuffer yb = ps[0].getBuffer();
            int yRow = ps[0].getRowStride(), yPix = ps[0].getPixelStride();
            ByteBuffer ub = ps[1].getBuffer();
            int uRow = ps[1].getRowStride(), uPix = ps[1].getPixelStride();
            ByteBuffer vb = ps.length >= 3 ? ps[2].getBuffer() : ub;
            int vRow = ps.length >= 3 ? ps[2].getRowStride() : uRow;
            int vPix = ps.length >= 3 ? ps[2].getPixelStride() : uPix;
            boolean semi = ps.length < 3;

            for (int y = 0; y < h; y++) {
                int yPos = y * yRow;
                int uvPos = (y >> 1) * uRow;
                int row = y * w;
                for (int x = 0; x < w; x++) {
                    int yy = yb.get(yPos + x * yPix) & 0xff;
                    int uu, vv;
                    if (semi) {
                        int p = uvPos + (x >> 1) * uPix;
                        uu = ub.get(p) & 0xff;
                        vv = ub.get(p + 1) & 0xff;
                    } else {
                        uu = ub.get(uvPos + (x >> 1) * uPix) & 0xff;
                        vv = vb.get((y >> 1) * vRow + (x >> 1) * vPix) & 0xff;
                    }
                    int r = yy + (int) (1.402f * (vv - 128));
                    int g = yy - (int) (0.344f * (uu - 128)) - (int) (0.714f * (vv - 128));
                    int b = yy + (int) (1.772f * (uu - 128));
                    pixels[row + x] = 0xff000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
                }
            }
            bmp.setPixels(pixels, 0, w, 0, 0, w, h);
            return bmp;
        }

        void release() {
            try { dec.stop(); } catch (Throwable ignored) {}
            try { dec.release(); } catch (Throwable ignored) {}
            try { ex.release(); } catch (Throwable ignored) {}
        }
    }

    private static int intMeta(MediaMetadataRetriever m, int key, int def) {
        try {
            String s = m.extractMetadata(key);
            return s == null ? def : Integer.parseInt(s);
        } catch (Throwable ignored) { return def; }
    }

    private static int even(int v) { return v % 2 == 0 ? v : v + 1; }

    /** 选编码器真正支持的 YUV 格式；Flexible 不可用时退回 NV12/I420 字节缓冲。 */
    private static int chooseColorFormat(MediaCodec enc) {
        try {
            MediaCodecInfo.CodecCapabilities caps =
                    enc.getCodecInfo().getCapabilitiesForType("video/avc");
            int[] preferred = {
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420PackedSemiPlanar
            };
            for (int want : preferred) {
                for (int have : caps.colorFormats) if (have == want) return want;
            }
        } catch (Throwable ignored) {}
        return MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible;
    }

    /** 把 ARGB Bitmap 填进编码器的 YUV420 Flexible Image。 */
    private static void feed(MediaCodec enc, Bitmap bmp, long pts, int colorFmt,
                              int[] argb, byte[] y, byte[] u, byte[] v) throws Exception {
        int idx = -1;
        long deadline = System.currentTimeMillis() + 5000;
        while (idx < 0 && System.currentTimeMillis() < deadline) {
            idx = enc.dequeueInputBuffer(20000);
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) continue;
        }
        if (idx < 0) throw new Exception("编码器输入缓冲区超时");
        int w = bmp.getWidth(), h = bmp.getHeight();
        bmp.getPixels(argb, 0, w, 0, 0, w, h);
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int c = argb[j * w + i];
                int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
                y[j * w + i] = (byte) clamp(((66 * r + 129 * g + 25 * b + 128) >> 8) + 16);
            }
        }
        for (int j = 0; j < h / 2; j++) {
            for (int i = 0; i < w / 2; i++) {
                int c = argb[(j * 2) * w + (i * 2)];
                int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
                u[j * (w / 2) + i] = (byte) clamp(((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128);
                v[j * (w / 2) + i] = (byte) clamp(((112 * r - 94 * g - 18 * b + 128) >> 8) + 128);
            }
        }
        if (colorFmt == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible) {
            Image img = enc.getInputImage(idx);
            if (img == null) throw new Exception("编码器不支持 YUV420 Flexible");
            fill(img.getPlanes()[0], y, w, h);
            fill(img.getPlanes()[1], u, w / 2, h / 2);
            fill(img.getPlanes()[2], v, w / 2, h / 2);
            enc.queueInputBuffer(idx, 0, 0, pts, 0);
            return;
        }
        ByteBuffer buf = enc.getInputBuffer(idx);
        if (buf == null) throw new Exception("编码器输入缓冲区不可写");
        buf.clear();
        int half = w / 2, quarter = half * (h / 2);
        buf.put(y, 0, w * h);
        if (colorFmt == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar) {
            buf.put(u, 0, quarter);
            buf.put(v, 0, quarter);
        } else {
            // NV12/NV21：UV 交错。NV21 的 V 在前，这里按常见 NV12 写入 U/V。
            for (int i = 0; i < quarter; i++) {
                buf.put(u[i]);
                buf.put(v[i]);
            }
        }
        enc.queueInputBuffer(idx, 0, buf.position(), pts, 0);
    }

    private static void fill(Image.Plane plane, byte[] src, int w, int h) {
        ByteBuffer buf = plane.getBuffer();
        int rowStride = plane.getRowStride();
        int pixelStride = plane.getPixelStride();
        if (pixelStride == 1) {
            for (int row = 0; row < h; row++) {
                int base = row * rowStride;
                int count = Math.min(w, buf.limit() - base);
                if (count > 0) {
                    buf.position(base);
                    buf.put(src, row * w, count);
                }
            }
            return;
        }
        for (int row = 0; row < h; row++) {
            int base = row * rowStride;
            for (int col = 0; col < w; col++) {
                int pos = base + col * pixelStride;
                if (pos < buf.limit()) buf.put(pos, src[row * w + col]);
            }
        }
    }

    private static int clamp(int v) { return v < 0 ? 0 : (v > 255 ? 255 : v); }

    /** 真实校验导出文件：必须能读出视频轨道、时长和宽高，防止 0 字节/损坏文件被当成功。 */
    public static void verifyVideo(File f) throws Exception {
        if (f == null || !f.exists()) throw new Exception("导出文件不存在");
        if (f.length() <= 0) throw new Exception("导出文件是 0 字节");
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getAbsolutePath());
            String dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            String w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            String h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            long d = 0;
            try { d = dur == null ? 0 : Long.parseLong(dur); } catch (Throwable ignored) {}
            if (d <= 0) throw new Exception("导出视频没有有效时长");
            if (w == null || h == null || Integer.parseInt(w) <= 0 || Integer.parseInt(h) <= 0) {
                throw new Exception("导出视频没有有效画面");
            }
        } finally {
            try { r.release(); } catch (Throwable ignored) {}
        }
    }

    public static String saveToGallery(Context ctx, File file, boolean video) throws Exception {
        try {
            return saveViaMediaStore(ctx, file, video);
        } catch (Throwable first) {
            // MediaStore 失败时，若已授予“所有文件访问”，直接写公共 Movies/Pictures 再扫描。
            if (android.os.Build.VERSION.SDK_INT >= 30
                    && android.os.Environment.isExternalStorageManager()) {
                return saveDirect(ctx, file, video);
            } else {
                throw first;
            }
        }
    }

    private static String saveDirect(Context ctx, File file, boolean video) throws Exception {
        File dir = new File(android.os.Environment.getExternalStoragePublicDirectory(
                video ? android.os.Environment.DIRECTORY_MOVIES
                        : android.os.Environment.DIRECTORY_PICTURES), "视频水印摩尔纹保护");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建相册目录");
        String name = (video ? "视频水印_" : "图片水印_") + System.currentTimeMillis()
                + (video ? ".mp4" : ".png");
        File dst = new File(dir, name);
        java.io.FileInputStream in = new java.io.FileInputStream(file);
        java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close(); out.flush(); out.close();
        if (dst.length() <= 0) throw new Exception("写入相册目录失败");
        android.media.MediaScannerConnection.scanFile(ctx,
                new String[]{dst.getAbsolutePath()}, null, null);
        return name;
    }

    private static String saveViaMediaStore(Context ctx, File file, boolean video) throws Exception {
        String name = (video ? "视频水印_" : "图片水印_") + System.currentTimeMillis()
                + (video ? ".mp4" : ".png");
        android.content.ContentResolver cr = ctx.getContentResolver();
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
        cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,
                video ? "video/mp4" : "image/png");
        cv.put(android.provider.MediaStore.MediaColumns.DATE_ADDED,
                System.currentTimeMillis() / 1000);
        cv.put(android.provider.MediaStore.MediaColumns.DATE_TAKEN,
                System.currentTimeMillis());

        android.net.Uri collection;
        String album = (video ? android.os.Environment.DIRECTORY_MOVIES
                : android.os.Environment.DIRECTORY_PICTURES) + "/视频水印摩尔纹保护";
        String path = null;
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            collection = video
                    ? android.provider.MediaStore.Video.Media.getContentUri(
                            android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    : android.provider.MediaStore.Images.Media.getContentUri(
                            android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY);
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, album);
            cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
        } else {
            collection = video
                    ? android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    : android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            File dir = new File(android.os.Environment.getExternalStoragePublicDirectory(
                    video ? android.os.Environment.DIRECTORY_MOVIES
                            : android.os.Environment.DIRECTORY_PICTURES), "视频水印摩尔纹保护");
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建相册目录");
            path = new File(dir, name).getAbsolutePath();
            cv.put(android.provider.MediaStore.MediaColumns.DATA, path);
        }

        android.net.Uri out = cr.insert(collection, cv);
        if (out == null) throw new Exception("相册插入失败");
        try {
            if (path == null) {
                java.io.OutputStream os = cr.openOutputStream(out);
                if (os == null) throw new Exception("无法打开相册输出流");
                java.io.InputStream in = new java.io.FileInputStream(file);
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                in.close();
                os.flush();
                os.close();
            } else {
                java.io.FileInputStream in = new java.io.FileInputStream(file);
                java.io.FileOutputStream os = new java.io.FileOutputStream(path);
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                in.close();
                os.flush();
                os.close();
            }

            if (android.os.Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues done = new android.content.ContentValues();
                done.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
                int updated = cr.update(out, done, null, null);
                if (updated <= 0) throw new Exception("相册未能完成写入");
            } else {
                android.media.MediaScannerConnection.scanFile(ctx,
                        new String[]{path}, null, null);
            }

            // 确认 MediaStore 里真的有一条可读记录，而不是只返回“成功”。
            android.database.Cursor c = cr.query(out,
                    new String[]{android.provider.OpenableColumns.SIZE,
                            android.provider.MediaStore.MediaColumns.DISPLAY_NAME},
                    null, null, null);
            long size = -1;
            if (c != null) {
                if (c.moveToFirst()) {
                    size = c.getLong(0);
                }
                c.close();
            }
            if (size <= 0) {
                try {
                    android.content.res.AssetFileDescriptor afd =
                            cr.openAssetFileDescriptor(out, "r");
                    if (afd != null) {
                        size = afd.getLength();
                        afd.close();
                    }
                } catch (Throwable ignored) {}
            }
            if (size <= 0 && path != null) {
                size = new File(path).length();
            }
            if (size <= 0) throw new Exception("相册记录没有数据，保存失败");
            return name;
        } catch (Throwable t) {
            try { cr.delete(out, null, null); } catch (Throwable ignored) {}
            throw t;
        }
    }


}
