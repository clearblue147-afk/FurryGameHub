package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** 预览页的多层画布；与桌面壁纸共用 Depth3D，不在 View 上另做一套 transform。 */
public final class LayerCanvasView extends View {
    public interface Ready { void onReady(boolean ok); }

    private final List<Bitmap> bitmaps = new ArrayList<Bitmap>();
    private final List<Float> angles = new ArrayList<Float>();
    private float dx, dy, ax, ay;
    private boolean rotate90;
    private int token;
    private Ready ready;

    public LayerCanvasView(Context c) { super(c); setBackgroundColor(Color.BLACK); }

    public void setReady(Ready r) { ready = r; }

    public void setItem(final WallpaperItem item) {
        token++;
        final int my = token;
        recycle();
        post(new Runnable() {
            @Override public void run() {
                new Thread(new Runnable() {
                    @Override public void run() {
                        final List<Bitmap> bs = new ArrayList<Bitmap>();
                        final List<Float> as = new ArrayList<Float>();
                        if (item != null && item.hasLayers()) {
                            for (WallpaperLayer l : LayerRenderer.sorted(item)) {
                                Bitmap b = LayerRenderer.decode(l.path, 2160);
                                if (b != null) { bs.add(b); as.add(l.angle); }
                            }
                        } else {
                            Bitmap b = item == null ? null : ImageLoader.full(getContext(), item, 2160);
                            if (b != null) { bs.add(b); as.add(5f); }
                        }
                        post(new Runnable() {
                            @Override public void run() {
                                if (my != token) {
                                    for (Bitmap b : bs) if (b != null) b.recycle();
                                    return;
                                }
                                bitmaps.clear(); bitmaps.addAll(bs);
                                angles.clear(); angles.addAll(as);
                                if (ready != null) ready.onReady(!bitmaps.isEmpty());
                                invalidate();
                            }
                        });
                    }
                }, "fw-layer-preview").start();
            }
        });
    }

    public void setDepth(float dx, float dy, float ax, float ay) {
        this.dx = dx; this.dy = dy; this.ax = ax; this.ay = ay;
        invalidate();
    }

    public void clearDepth() { setDepth(0, 0, 0, 0); }

    public void setRotate90(boolean on) { rotate90 = on; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.drawColor(Color.BLACK);
        for (int i = 0; i < bitmaps.size(); i++) {
            float angle = i < angles.size() ? angles.get(i) : 5f;
            Depth3D.draw(c, bitmaps.get(i), dx, dy, ax, ay, angle, 1f, rotate90);
        }
    }

    @Override protected void onDetachedFromWindow() {
        token++;
        recycle();
        super.onDetachedFromWindow();
    }

    private void recycle() {
        for (Bitmap b : bitmaps) if (b != null && !b.isRecycled()) b.recycle();
        bitmaps.clear(); angles.clear();
    }
}
