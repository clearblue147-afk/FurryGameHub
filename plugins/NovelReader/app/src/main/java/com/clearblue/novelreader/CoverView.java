package com.clearblue.novelreader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import java.io.File;

/**
 * 只显示来源提供的真实封面。没有封面、加载失败时保持透明并把自身隐藏，
 * 绝不再用书名生成“伪封面”。这样列表里没有封面的书就不会多出一个色块。
 */
public final class CoverView extends View {
    public interface Listener { void onCover(boolean hasCover); }

    private Bitmap bitmap;
    private String url = "";
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Listener listener;
    private String currentToken = "";

    public CoverView(Context c) { super(c); setBackgroundColor(Color.TRANSPARENT); }

    public void setListener(Listener l) { listener = l; }

    public boolean hasCover() { return bitmap != null; }

    public void setCover(String pathOrUrl) {
        bitmap = null;
        url = pathOrUrl == null ? "" : pathOrUrl;
        currentToken = url;
        invalidate();
        if (url.length() == 0) { hideAndNotify(); return; }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            String token = currentToken;
            ImageLoader.load(url, b -> {
                if (!token.equals(currentToken)) return;
                bitmap = b;
                if (bitmap == null) hideAndNotify(); else { setVisibility(VISIBLE); invalidate(); if (listener != null) listener.onCover(true); }
            });
        } else {
            try { bitmap = BitmapFactory.decodeFile(url); } catch (Throwable ignored) { }
            if (bitmap == null) hideAndNotify(); else { setVisibility(VISIBLE); invalidate(); if (listener != null) listener.onCover(true); }
        }
    }

    private void hideAndNotify() {
        bitmap = null;
        setVisibility(GONE);
        if (listener != null) listener.onCover(false);
    }

    @Override protected void onDraw(Canvas c) {
        if (bitmap == null) return;
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        RectF r = new RectF(0, 0, w, h);
        float rad = Ui.dp(getContext(), 9);
        Path clip = new Path(); clip.addRoundRect(r, rad, rad, Path.Direction.CW); c.clipPath(clip);
        c.drawBitmap(bitmap, srcRect(), r, paint);
        paint.setColor(0x22000000);
        c.drawLine(0, h - 1, w - 1, h - 1, paint);
    }

    private Rect srcRect() {
        int bw = bitmap.getWidth(), bh = bitmap.getHeight();
        float target = getWidth() / (float) getHeight();
        float src = bw / (float) bh;
        if (src > target) {
            int nw = (int) (bh * target);
            return new Rect((bw - nw) / 2, 0, (bw + nw) / 2, bh);
        }
        int nh = (int) (bw / target);
        return new Rect(0, (bh - nh) / 2, bw, (bh + nh) / 2);
    }
}
