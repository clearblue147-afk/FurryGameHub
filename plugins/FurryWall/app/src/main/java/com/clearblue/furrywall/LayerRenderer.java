package com.clearblue.furrywall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 多层图片读取/合成；预览、静态壁纸、桌面服务共用同一套原图解码。 */
public final class LayerRenderer {
    private LayerRenderer() {}

    public static List<Bitmap> load(Context c, WallpaperItem item, int maxSide) {
        List<Bitmap> out = new ArrayList<Bitmap>();
        if (item == null) return out;
        if (item.hasLayers()) {
            List<WallpaperLayer> layers = sorted(item);
            for (WallpaperLayer l : layers) {
                Bitmap b = decode(l.path, maxSide);
                if (b != null) out.add(b);
            }
            return out;
        }
        Bitmap one = ImageLoader.full(c, item, maxSide);
        if (one != null) out.add(one);
        return out;
    }

    public static List<WallpaperLayer> sorted(WallpaperItem item) {
        List<WallpaperLayer> layers = new ArrayList<WallpaperLayer>();
        if (item != null && item.layers != null) layers.addAll(item.layers);
        Collections.sort(layers, new Comparator<WallpaperLayer>() {
            @Override public int compare(WallpaperLayer a, WallpaperLayer b) {
                int x = Integer.compare(a.order, b.order);
                return x != 0 ? x : a.name.compareTo(b.name);
            }
        });
        return layers;
    }

    public static Bitmap decode(String path, int maxSide) {
        if (path == null || path.length() == 0) return null;
        try {
            File f = new File(path);
            if (!f.exists() || f.length() == 0) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            while (maxSide > 0 && Math.max(o.outWidth, o.outHeight) / sample > maxSide * 2) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(path, o);
        } catch (Throwable t) { return null; }
    }

    /** 静态壁纸：按最大层尺寸合成，不压成缩略图。 */
    public static Bitmap composite(Context c, WallpaperItem item, int maxSide) {
        List<Bitmap> bmps = load(c, item, maxSide);
        if (bmps.isEmpty()) return null;
        if (bmps.size() == 1) return bmps.get(0);
        int w = 0, h = 0;
        for (Bitmap b : bmps) { w = Math.max(w, b.getWidth()); h = Math.max(h, b.getHeight()); }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawColor(Color.BLACK);
        for (Bitmap b : bmps) {
            Depth3D.draw(cv, b, 0f, 0f, 0f, 0f, 0f, 1f);
        }
        return out;
    }
}
