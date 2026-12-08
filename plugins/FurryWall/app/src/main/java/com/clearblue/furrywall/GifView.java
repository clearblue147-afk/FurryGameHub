package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 轻量 GIF 播放器：Movie 解码，按视口等比居中；不做 GIF 转码。 */
public final class GifView extends View {
    private Movie movie;
    private long started;
    private boolean playing;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (playing) { invalidate(); h.postDelayed(this, 33); }
        }
    };

    public GifView(Context c) {
        super(c);
        setBackgroundColor(Color.BLACK);
    }

    public void setBytes(byte[] bytes) {
        if (bytes == null) return;
        movie = Movie.decodeByteArray(bytes, 0, bytes.length);
        started = System.currentTimeMillis();
        playing = movie != null;
        if (playing) h.post(tick);
        invalidate();
    }

    public void setPath(String path) {
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(path);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close(); setBytes(out.toByteArray());
        } catch (Throwable ignored) {}
    }

    public void loadUrl(final String url) {
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(12000); c.setReadTimeout(12000);
                    c.setRequestProperty("User-Agent", "Clearwild/1.0");
                    InputStream in = c.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] b = new byte[8192]; int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    in.close();
                    final byte[] bytes = out.toByteArray();
                    post(new Runnable() { @Override public void run() { setBytes(bytes); } });
                } catch (Throwable ignored) {
                } finally { if (c != null) c.disconnect(); }
            }
        }, "fw-gif").start();
    }

    public void play() { playing = movie != null; if (playing) h.post(tick); }
    public void pause() { playing = false; h.removeCallbacks(tick); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (movie == null) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        int mw = movie.width(), mh = movie.height();
        if (mw <= 0 || mh <= 0) return;
        float scale = Math.min((float) w / mw, (float) h / mh);
        int dw = Math.round(mw * scale), dh = Math.round(mh * scale);
        int left = (w - dw) / 2, top = (h - dh) / 2;
        int dur = movie.duration();
        if (dur <= 0) dur = 1000;
        long now = System.currentTimeMillis();
        int frame = (int) (((now - started) % dur));
        movie.setTime(frame);
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        movie.draw(canvas, 0, 0);
        canvas.restore();
        if (playing) postInvalidateDelayed(33);
    }

    @Override protected void onDetachedFromWindow() {
        pause();
        super.onDetachedFromWindow();
    }
}
