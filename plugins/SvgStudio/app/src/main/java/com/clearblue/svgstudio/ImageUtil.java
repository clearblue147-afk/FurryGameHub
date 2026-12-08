package com.clearblue.svgstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** 图片读取：限制最大边、纠正相机方向、统一写成 PNG 底图。 */
public final class ImageUtil {
    public static final int MAX_SIDE = 2200;

    private ImageUtil() {}

    public static final class Loaded {
        public Bitmap bitmap;
        public String name;
        public Loaded(Bitmap b, String n) { bitmap = b; name = n; }
    }

    public static Loaded load(Context c, Uri uri) {
        String name = "";
        try (Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int idx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = cur.getString(idx);
            }
        } catch (Throwable ignored) {}
        if (name == null) name = "";
        name = stripExt(name.trim());

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        } catch (Throwable t) {
            return null;
        }
        int sample = 1;
        int max = Math.max(bounds.outWidth, bounds.outHeight);
        while (max / sample > MAX_SIDE) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bmp = null;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        } catch (Throwable ignored) {}
        if (bmp == null) return null;

        int rotation = 0;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            ExifInterface exif = new ExifInterface(in);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
            else if (o == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
            else if (o == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
        } catch (Throwable ignored) {}
        if (rotation != 0) {
            Matrix m = new Matrix();
            m.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (rotated != bmp) bmp.recycle();
            bmp = rotated;
        }
        bmp = limit(bmp, MAX_SIDE);
        if (name.length() == 0) name = "image";
        return new Loaded(bmp, name);
    }

    private static Bitmap limit(Bitmap src, int maxSide) {
        int max = Math.max(src.getWidth(), src.getHeight());
        if (max <= maxSide) return src;
        float s = maxSide / (float) max;
        Bitmap out = Bitmap.createScaledBitmap(src, Math.max(1, Math.round(src.getWidth() * s)),
                Math.max(1, Math.round(src.getHeight() * s)), true);
        if (out != src) src.recycle();
        return out;
    }

    public static boolean savePng(Context c, Bitmap bmp, File out) {
        try {
            File parent = out.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            File tmp = new File(out.getAbsolutePath() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)) return false;
                fos.flush();
                fos.getFD().sync();
            }
            if (out.exists()) out.delete();
            return tmp.renameTo(out);
        } catch (Throwable t) {
            return false;
        }
    }

    public static Bitmap loadFile(String path) {
        if (path == null) return placeholder();
        try {
            Bitmap b = BitmapFactory.decodeFile(path);
            return b != null ? b : placeholder();
        } catch (Throwable t) {
            return placeholder();
        }
    }

    public static Bitmap placeholder() {
        Bitmap b = Bitmap.createBitmap(900, 900, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.LinearGradient(0, 0, 900, 900,
                new int[]{0xFFE7FAF4, 0xFFBFEFE2}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 900, 900, p);
        p.setShader(null);
        p.setColor(0x3316B98C);
        for (int i = 0; i < 14; i++) {
            c.drawCircle((i * 173) % 900, (i * 291) % 900, 9 + (i % 5) * 4, p);
        }
        return b;
    }

    private static String stripExt(String n) {
        int dot = n.lastIndexOf('.');
        if (dot > 0) n = n.substring(0, dot);
        return n;
    }
}
