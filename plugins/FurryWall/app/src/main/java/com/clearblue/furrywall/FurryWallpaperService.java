package com.clearblue.furrywall;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 单/双壁纸动态引擎：
 * - 图片：按方向取竖屏/横屏，旋转交叉淡入；
 * - GIF：Movie 循环；
 * - 视频：MediaPlayer 静音循环；
 * - 3D/摇晃：图片按传感器做轻微位移/旋转，视频/GIF 做轻微位移。
 */
public class FurryWallpaperService extends WallpaperService {
    @Override public Engine onCreateEngine() { return new FWEngine(); }

    private final class FWEngine extends Engine {
        private final Handler ui = new Handler(Looper.getMainLooper());
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint black = new Paint();
        private WallpaperConfig config;
        private WallpaperItem currentItem;
        private WallpaperItem pendingItem;
        private Bitmap currentBmp, pendingBmp;
        private final java.util.List<Bitmap> currentLayers = new java.util.ArrayList<Bitmap>();
        private Movie currentGif, pendingGif;
        private MediaPlayer player;
        private SurfaceHolder holder;
        private boolean visible;
        private boolean landscape;
        private int width, height;
        private float fade = 1f;
        private long fadeStart;
        private ShakeParallax shake;
        private float dx, dy, ax, ay;
        private float offsetX;
        private boolean rotate90;
        private final java.util.List<Float> currentLayerAngles = new java.util.ArrayList<Float>();
        private long gifStart;
        private long motionStart;
        private Runnable drawTick;
        private boolean loading;
        private SharedPreferences configPrefs;
        private SharedPreferences.OnSharedPreferenceChangeListener configWatcher;

        @Override public void onCreate(SurfaceHolder surfaceHolder) {
            super.onCreate(surfaceHolder);
            holder = surfaceHolder;
            config = WallpaperConfig.read(FurryWallpaperService.this);
            setOffsetNotificationsEnabled(true);
            black.setColor(Color.BLACK);
            drawTick = new Runnable() {
                @Override public void run() {
                    drawFrame();
                    if (visible) ui.postDelayed(this, currentItem != null && currentItem.isVideo() ? 120 : 33);
                }
            };
            configPrefs = FwPrefs.p(FurryWallpaperService.this);
            configWatcher = new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            config = WallpaperConfig.read(FurryWallpaperService.this);
                            setupShake();
                            pickItem(true);
                        }
                    });
                }
            };
            configPrefs.registerOnSharedPreferenceChangeListener(configWatcher);
            setupShake();
        }

        private void setupShake() {
            if (shake != null) shake.stop();
            // 关闭 3D 时不能只停传感器：上一帧的位移/角度也要归零，否则壁纸会停在倾斜状态。
            dx = dy = ax = ay = 0f;
            if (currentItem != null && !currentItem.isVideo()) invalidate();
            int effect = !FwPrefs.bool(FurryWallpaperService.this, FwPrefs.KEY_3D, false)
                    ? 0 : FwPrefs.integer(FurryWallpaperService.this, FwPrefs.KEY_EFFECT, 2);
            shake = new ShakeParallax(FurryWallpaperService.this, new ShakeParallax.Listener() {
                @Override public void onParallax(float x, float y, float rx, float ry) {
                    dx = x; dy = y; ax = rx; ay = ry;
                    if (currentItem != null && !currentItem.isVideo()) invalidate();
                }
            });
            shake.setEffect(effect);
            if (visible) shake.start();
        }

        @Override public void onVisibilityChanged(boolean v) {
            visible = v;
            if (v) {
                config = WallpaperConfig.read(FurryWallpaperService.this);
                setupShake();
                if (shake != null) shake.start();
                pickItem(true);
                if (currentItem != null && currentItem.isVideo() && player != null) {
                    try { player.start(); } catch (Throwable ignored) {}
                }
                ui.removeCallbacks(drawTick);
                ui.post(drawTick);
            } else {
                if (shake != null) shake.stop();
                ui.removeCallbacks(drawTick);
                if (player != null) { try { player.pause(); } catch (Throwable ignored) {} }
            }
        }

        @Override public void onSurfaceChanged(SurfaceHolder h, int format, int w, int hh) {
            super.onSurfaceChanged(h, format, w, hh);
            holder = h;
            width = w; height = hh;
            boolean nowLandscape = w > hh;
            if (nowLandscape != landscape) {
                landscape = nowLandscape;
                pickItem(true);
            } else {
                pickItem(false);
            }
            drawFrame();
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder h) {
            super.onSurfaceDestroyed(h);
            visible = false;
            ui.removeCallbacks(drawTick);
            releasePlayer();
        }

        @Override public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep,
                                              float yOffsetStep, int xPixelOffset, int yPixelOffset) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset);
            offsetX = (xOffset - 0.5f) * 2f;
            if (currentItem != null && !currentItem.isVideo()) invalidate();
        }

        private void pickItem(boolean animate) {
            if (config == null) config = WallpaperConfig.read(FurryWallpaperService.this);
            WallpaperItem chosen = config.current(landscape);
            if (chosen == null) { currentItem = null; currentBmp = null; currentGif = null; currentLayers.clear(); currentLayerAngles.clear(); rotate90 = false; wakeDraw(); return; }
            boolean rotateNow = config.rotateLandscape && chosen == config.landscape && chosen.portrait();
            boolean changed = currentItem == null || !currentItem.key.equals(chosen.key) || rotate90 != rotateNow;
            rotate90 = rotateNow;
            if (!changed && (currentBmp != null || currentGif != null || player != null)) return;
            if (currentItem != null && animate) {
                pendingItem = chosen;
                loadInto(chosen, true);
            } else {
                currentItem = chosen;
                loadInto(chosen, false);
            }
        }

        private void loadInto(final WallpaperItem item, final boolean animate) {
            loading = true;
            releasePlayer();
            if (item.isVideo()) {
                pendingItem = null;
                currentItem = item;
                currentLayers.clear(); currentLayerAngles.clear();
                startVideo(item);
                return;
            }
            if (item.hasLayers()) {
                final WallpaperItem layerItem = item;
                new Thread(new Runnable() {
                    @Override public void run() {
                        final java.util.List<Bitmap> loaded = new java.util.ArrayList<Bitmap>();
                        final java.util.List<Float> angles = new java.util.ArrayList<Float>();
                        for (WallpaperLayer l : LayerRenderer.sorted(layerItem)) {
                            Bitmap b = LayerRenderer.decode(l.path, 2160);
                            if (b != null) { loaded.add(b); angles.add(l.angle); }
                        }
                        ui.post(new Runnable() {
                            @Override public void run() {
                                loading = false;
                                currentLayers.clear();
                                currentLayers.addAll(loaded);
                                currentLayerAngles.clear();
                                currentLayerAngles.addAll(angles);
                                currentBmp = loaded.isEmpty() ? null : loaded.get(0);
                                currentGif = null;
                                currentItem = layerItem;
                                wakeDraw();
                            }
                        });
                    }
                }, "fw-layer-load").start();
                return;
            }
            new Thread(new Runnable() {
                @Override public void run() {
                    if (item.isGif()) {
                        byte[] bytes = readGif(item);
                        final Movie movie = bytes == null ? null : Movie.decodeByteArray(bytes, 0, bytes.length);
                        ui.post(new Runnable() {
                            @Override public void run() {
                                loading = false;
                                currentLayers.clear(); currentLayerAngles.clear();
                                if (animate) {
                                    pendingGif = movie;
                                    startFade();
                                } else {
                                    currentGif = movie; currentBmp = null;
                                    gifStart = System.currentTimeMillis();
                                }
                                wakeDraw();
                            }
                        });
                    } else {
                        final Bitmap b = ImageLoader.full(FurryWallpaperService.this, item, 0);
                        ui.post(new Runnable() {
                            @Override public void run() {
                                loading = false;
                                currentLayers.clear(); currentLayerAngles.clear();
                                if (animate) {
                                    pendingBmp = b;
                                    startFade();
                                } else {
                                    currentBmp = b; currentGif = null;
                                    currentItem = item;
                                }
                                wakeDraw();
                            }
                        });
                    }
                }
            }, "fw-engine-load").start();
        }

        private void startFade() {
            fade = 0f;
            fadeStart = System.currentTimeMillis();
            if (pendingItem != null) currentItem = pendingItem;
        }

        private void startVideo(final WallpaperItem item) {
            if (item == null || holder == null) { loading = false; return; }
            if (item.isLocal() && item.localPath != null) {
                playVideo(item, item.localPath);
                return;
            }
            final String remote = item.fullUrl;
            if (remote == null || remote.length() == 0) { loading = false; return; }
            loading = true;
            new Thread(new Runnable() {
                @Override public void run() {
                    final java.io.File f = MediaCache.video(FurryWallpaperService.this, remote);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (f == null || !f.exists() || f.length() <= 1024) {
                                loading = false;
                                loadPreviewFallback(item);
                            } else {
                                playVideo(item, f.getAbsolutePath());
                            }
                        }
                    });
                }
            }, "fw-video-cache").start();
        }

        private void playVideo(final WallpaperItem item, final String path) {
            try {
                if (path == null || path.length() == 0 || holder == null) { loading = false; return; }
                player = new MediaPlayer();
                player.setSurface(holder.getSurface());
                player.setLooping(true);
                player.setVolume(0f, 0f);
                player.setDataSource(path);
                player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                    @Override public void onPrepared(MediaPlayer mp) {
                        loading = false;
                        mp.start();
                        wakeDraw();
                    }
                });
                player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                        loading = false;
                        releasePlayer();
                        // 10bit/AV1 等系统解码器不支持时回退预览图，避免黑屏。
                        loadPreviewFallback(item);
                        return true;
                    }
                });
                player.prepareAsync();
            } catch (Throwable t) {
                loading = false;
                releasePlayer();
                loadPreviewFallback(item);
            }
        }

        private void loadPreviewFallback(final WallpaperItem item) {
            new Thread(new Runnable() {
                @Override public void run() {
                    final Bitmap b = ImageLoader.full(FurryWallpaperService.this, item, 0);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            currentItem = item;
                            currentBmp = b;
                            currentGif = null;
                            pendingBmp = null;
                            pendingGif = null;
                            loading = false;
                            wakeDraw();
                        }
                    });
                }
            }, "fw-video-fallback").start();
        }

        private void releasePlayer() {
            if (player != null) {
                try { player.stop(); } catch (Throwable ignored) {}
                try { player.release(); } catch (Throwable ignored) {}
                player = null;
            }
        }

        private byte[] readGif(WallpaperItem item) {
            try {
                InputStream in;
                if (item.isLocal()) in = new FileInputStream(item.localPath);
                else {
                    HttpURLConnection c = (HttpURLConnection) new URL(item.fullUrl).openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(20000);
                    c.setRequestProperty("User-Agent", "Clearwild/1.0");
                    if (c.getResponseCode() < 200 || c.getResponseCode() >= 300) return null;
                    in = c.getInputStream();
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
                in.close();
                return out.toByteArray();
            } catch (Throwable t) { return null; }
        }

        /** 系统动态壁纸预览页不一定走 onVisibilityChanged(true)，加载完成后主动补一帧，避免首次确认前黑屏。 */
        private void wakeDraw() {
            ui.removeCallbacks(drawTick);
            ui.post(drawTick);
        }

        private void drawFrame() {
            // MediaPlayer 直接占用 Surface；视频失败回退成 bitmap 时仍要画 Canvas。
            if (currentItem != null && currentItem.isVideo() && player != null) return;
            SurfaceHolder h = getSurfaceHolder();
            if (h == null) return;
            Canvas canvas = null;
            try { canvas = h.lockCanvas(); } catch (Throwable t) { return; }
            if (canvas == null) return;
            try {
                canvas.drawRect(0, 0, canvas.getWidth(), canvas.getHeight(), black);
                if (currentItem == null && pendingItem == null) {
                    drawEmpty(canvas);
                    return;
                }
                if (fade < 1f) {
                    fade = Math.min(1f, (System.currentTimeMillis() - fadeStart) / 700f);
                }
                if (!currentLayers.isEmpty()) drawLayers(canvas, 1f);
                else if (currentBmp != null) drawBitmap(canvas, currentBmp, 1f - (pendingBmp != null ? fade : 0f));
                else if (currentGif != null) drawGif(canvas, currentGif, 1f - (pendingGif != null ? fade : 0f));
                if (fade < 1f && pendingBmp != null) drawBitmap(canvas, pendingBmp, fade);
                if (fade < 1f && pendingGif != null) drawGif(canvas, pendingGif, fade);
                if (fade >= 1f && pendingBmp != null) {
                    currentBmp = pendingBmp; pendingBmp = null; currentGif = null; currentItem = pendingItem; pendingItem = null;
                }
                if (fade >= 1f && pendingGif != null) {
                    currentGif = pendingGif; pendingGif = null; currentBmp = null; currentItem = pendingItem; pendingItem = null;
                }
            } finally { try { h.unlockCanvasAndPost(canvas); } catch (Throwable ignored) {} }
        }

        private void drawEmpty(Canvas c) {
            paint.setShader(new LinearGradient(0, 0, c.getWidth(), c.getHeight(),
                    new int[]{0xFFF2FBF8, 0xFFE4F6F0, 0xFFF2FBF8}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, c.getWidth(), c.getHeight(), paint);
            paint.setShader(null);
            paint.setColor(MintPalette.PRIMARY);
            paint.setTextSize(28);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(L.tr(FurryWallpaperService.this, "澄野壁纸"), c.getWidth() / 2f, c.getHeight() / 2f, paint);
        }

        private void drawBitmap(Canvas c, Bitmap b, float alpha) {
            // 与预览页共用 Depth3D：中心固定，轻微顺倾斜方向位移，反向角度由层配置控制。
            Depth3D.draw(c, b, dx, dy, ax, ay, Depth3D.MAX_DEG, alpha, rotate90);
        }

        private void drawLayers(Canvas c, float alpha) {
            for (int i = 0; i < currentLayers.size(); i++) {
                float angle = i < currentLayerAngles.size() ? currentLayerAngles.get(i) : Depth3D.MAX_DEG;
                Depth3D.draw(c, currentLayers.get(i), dx, dy, ax, ay, angle, alpha, rotate90);
            }
        }

        private void drawGif(Canvas c, Movie m, float alpha) {
            if (m == null) return;
            int w = c.getWidth(), h = c.getHeight();
            int mw = m.width(), mh = m.height();
            if (mw <= 0 || mh <= 0) return;
            float scale = Math.max((float) w / mw, (float) h / mh);
            float dw = mw * scale, dh = mh * scale;
            float left = (w - dw) / 2f + dx * w * 0.022f;
            float top = (h - dh) / 2f + dy * h * 0.022f;
            int dur = m.duration(); if (dur <= 0) dur = 1000;
            long now = System.currentTimeMillis();
            m.setTime((int) ((now - gifStart) % dur));
            android.graphics.Camera cam = new android.graphics.Camera();
            Matrix matrix = new Matrix();
            cam.save();
            float density = getResources().getDisplayMetrics().density;
            cam.setLocation(0, 0, -8f * density);
            cam.rotate(clampDeg(ax), clampDeg(ay), 0);
            cam.getMatrix(matrix);
            matrix.postScale(scale, scale);
            matrix.postTranslate(left, top);
            cam.restore();
            int layer = c.saveLayerAlpha(0, 0, w, h, (int) (255 * Math.max(0f, Math.min(1f, alpha))));
            c.save();
            c.concat(matrix);
            m.draw(c, 0, 0);
            c.restore();
            c.restoreToCount(layer);
        }

        private float clampDeg(float v) {
            return Math.max(-ShakeParallax.MAX_DEG, Math.min(ShakeParallax.MAX_DEG, v));
        }

        private void invalidate() {
            // WallpaperService 没有 View.invalidate；下一次 drawTick 会重绘
        }

        @Override public void onDestroy() {
            ui.removeCallbacks(drawTick);
            if (shake != null) shake.stop();
            releasePlayer();
            if (configPrefs != null && configWatcher != null) {
                configPrefs.unregisterOnSharedPreferenceChangeListener(configWatcher);
            }
            super.onDestroy();
        }
    }
}
