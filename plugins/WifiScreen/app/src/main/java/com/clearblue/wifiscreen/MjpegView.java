package com.clearblue.wifiscreen;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 极简 MJPEG 播放视图：只负责收帧、解码、等比显示。 */
public final class MjpegView extends View {
    private volatile String streamUrl;
    private volatile boolean running;
    private Thread worker;
    private volatile Bitmap bitmap;
    private final Object bitmapLock = new Object();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF imageRect = new RectF();
    private volatile int lastFrameW, lastFrameH;
    private OnFrameSizeListener sizeListener;

    public interface OnFrameSizeListener { void onFrameSize(int width, int height); }

    public void setOnFrameSizeListener(OnFrameSizeListener l) {
        sizeListener = l;
        if (lastFrameW > 0 && lastFrameH > 0 && l != null) l.onFrameSize(lastFrameW, lastFrameH);
    }

    public int frameWidth() { return lastFrameW; }
    public int frameHeight() { return lastFrameH; }

    public MjpegView(Context c) { this(c, null); }
    public MjpegView(Context c, AttributeSet a) {
        super(c, a);
        setBackgroundColor(Color.BLACK);
    }

    public void start(String url) {
        stop();
        streamUrl = url;
        running = true;
        worker = new Thread(this::loop, "mjpeg-view");
        worker.start();
    }

    public void stop() {
        running = false;
        if (worker != null) worker.interrupt();
        worker = null;
        bitmap = null;
        postInvalidate();
    }

    public RectF imageRect() {
        return new RectF(imageRect);
    }

    private void loop() {
        while (running) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(streamUrl).openConnection();
                c.setConnectTimeout(6000);
                c.setReadTimeout(15000);
                c.setRequestProperty("Accept", "multipart/x-mixed-replace");
                InputStream raw = c.getInputStream();
                BufferedInputStream in = new BufferedInputStream(raw);
                while (running) {
                    String boundary = readLine(in);
                    if (boundary == null) break;
                    if (!boundary.startsWith("--")) continue;
                    int length = -1;
                    String line;
                    while ((line = readLine(in)) != null && line.length() > 0) {
                        if (line.toLowerCase(java.util.Locale.US).startsWith("content-length:")) {
                            try { length = Integer.parseInt(line.substring(15).trim()); }
                            catch (Throwable ignored) { length = -1; }
                        }
                    }
                    if (length <= 0) continue;
                    byte[] data = readBytes(in, length);
                    if (data == null) break;
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inPreferredConfig = Bitmap.Config.RGB_565;
                    Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                    if (b != null) {
                        synchronized (bitmapLock) { bitmap = b; }
                        boolean sizeChanged = b.getWidth() != lastFrameW || b.getHeight() != lastFrameH;
                        lastFrameW = b.getWidth();
                        lastFrameH = b.getHeight();
                        postInvalidate();
                        if (sizeChanged && sizeListener != null) {
                            final int fw = lastFrameW, fh = lastFrameH;
                            post(() -> {
                                OnFrameSizeListener l = sizeListener;
                                if (l != null) l.onFrameSize(fw, fh);
                            });
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
            if (running) {
                try { Thread.sleep(700); } catch (InterruptedException e) { break; }
            }
        }
    }

    private static String readLine(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int ch;
        while ((ch = in.read()) != -1) {
            if (ch == '\n') break;
            if (ch != '\r') out.write(ch);
        }
        if (ch == -1 && out.size() == 0) return null;
        return new String(out.toByteArray(), "UTF-8");
    }

    private static byte[] readBytes(InputStream in, int length) throws Exception {
        byte[] b = new byte[length];
        int off = 0;
        while (off < length) {
            int n = in.read(b, off, length - off);
            if (n < 0) return null;
            off += n;
        }
        return b;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Bitmap b;
        synchronized (bitmapLock) { b = bitmap; }
        if (b == null || b.isRecycled() || getWidth() == 0 || getHeight() == 0) return;
        float scale = Math.min(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
        float w = b.getWidth() * scale;
        float h = b.getHeight() * scale;
        float left = (getWidth() - w) / 2f;
        float top = (getHeight() - h) / 2f;
        imageRect.set(left, top, left + w, top + h);
        canvas.drawBitmap(b, null, imageRect, paint);
    }
}
