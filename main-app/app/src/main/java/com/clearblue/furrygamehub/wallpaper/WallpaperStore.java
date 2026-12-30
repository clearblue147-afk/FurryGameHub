package com.clearblue.furrygamehub.wallpaper;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.os.Build;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 液态玻璃背景清单：12 张内置照片 + 自定义 + 随机。所有显示都按居中裁切，绝不拉伸。 */
public final class WallpaperStore {
    public static final String RANDOM = "random";
    public static final String CUSTOM = "custom";
    public static final String ONLINE_PREFIX = "online:";
    public static final String DEFAULT = RANDOM;

    public static final int[] WALLS = {
            R.drawable.wall_01, R.drawable.wall_02, R.drawable.wall_03, R.drawable.wall_04,
            R.drawable.wall_05, R.drawable.wall_06, R.drawable.wall_07, R.drawable.wall_08,
            R.drawable.wall_09, R.drawable.wall_10, R.drawable.wall_11, R.drawable.wall_12};

    /** 同一次启动里随机保持不变；进程结束后下一次启动重新抽。 */
    private static int sessionPick = -1;

    private WallpaperStore() {}

    public static String key(Context c) {
        String v = LocaleHelper.wallpaper(c);
        if (RANDOM.equals(v) || CUSTOM.equals(v)) return v;
        if (isOnlineKey(v) && onlineItem(c, v) != null) return v;
        int n = optionIndex(v);
        return n >= 0 ? v : DEFAULT;
    }

    public static void setKey(Context c, String key) {
        String v;
        if (RANDOM.equals(key) || CUSTOM.equals(key)) v = key;
        else if (isOnlineKey(key) && onlineItem(c, key) != null) v = key;
        else if (optionIndex(key) >= 0) v = key;
        else v = DEFAULT;
        LocaleHelper.setWallpaper(c, v);
    }

    public static boolean isOnlineKey(String key) {
        return key != null && key.startsWith(ONLINE_PREFIX);
    }

    public static int optionIndex(String key) {
        if (key == null) return -1;
        if (key.startsWith("w")) {
            try { int n = Integer.parseInt(key.substring(1)); return n >= 1 && n <= WALLS.length ? n - 1 : -1; }
            catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        }
        return -1;
    }

    public static String optionKey(int index) {
        return "w" + (index + 1);
    }

    /** 每次冷启动重新抽一张：同一进程内、转屏和页面重建期间保持不变。 */
    public static void reroll() {
        sessionPick = new Random().nextInt(WALLS.length);
    }

    public static int randomIndex() {
        if (sessionPick < 0) reroll();
        return sessionPick;
    }

    /**
     * 自定义壁纸按账号分开存：换账号不再共用同一张，符合「各账号资料完全隔离」。
     * 老版本那张全局文件会被当成当前账号的壁纸读一次，之后写入新文件名。
     */
    public static File customFile(Context c) {
        String id = "";
        try { id = com.clearblue.furrygamehub.data.ProfileStore.id(c); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        if (id == null || id.length() == 0) return new File(c.getFilesDir(), "glass-wallpaper-custom.jpg");
        File mine = new File(c.getFilesDir(), "wallpaper-" + id + ".jpg");
        if (mine.isFile() && mine.length() > 0) return mine;
        File legacy = new File(c.getFilesDir(), "glass-wallpaper-custom.jpg");
        if (legacy.isFile() && legacy.length() > 0) return legacy;
        return mine;
    }

    public static boolean hasCustom(Context c) {
        File f = customFile(c);
        return f.isFile() && f.length() > 0;
    }

    /** 解析为实际资源或自定义文件；找不到自定义时退回随机。 */
    public static Resolved resolve(Context c) {
        return resolve(c, key(c));
    }

    public static Resolved resolve(Context c, String key) {
        if (CUSTOM.equals(key) && hasCustom(c)) return new Resolved(0, customFile(c));
        Online online = isOnlineKey(key) ? onlineItem(c, key) : null;
        if (online != null) return new Resolved(0, online.file);
        int n = optionIndex(key);
        if (n >= 0) return new Resolved(WALLS[n], null);
        return new Resolved(WALLS[randomIndex()], null);
    }

    public static Resolved option(Context c, int index) {
        if (index >= 0 && index < WALLS.length) return new Resolved(WALLS[index], null);
        if (index == WALLS.length) return resolve(c, RANDOM);
        return resolve(c, CUSTOM);
    }

    public static String label(Context c) {
        String k = key(c);
        if (RANDOM.equals(k)) return c.getString(R.string.wallpaper_random);
        if (CUSTOM.equals(k)) return c.getString(R.string.wallpaper_custom);
        Online online = isOnlineKey(k) ? onlineItem(c, k) : null;
        if (online != null) return c.getString(R.string.wallpaper_online_label, online.author);
        int n = optionIndex(k);
        return n >= 0 ? String.format(java.util.Locale.US, "%02d", n + 1) : c.getString(R.string.wallpaper_random);
    }

    // ---------- 在线壁纸：公开图源下载到本机，索引与内置 12 张分离 ----------

    public static final class Online {
        public final String key;
        public final String id;
        public final File file;
        public final String author;
        public final String source;
        Online(String key, String id, File file, String author, String source) {
            this.key = key; this.id = id; this.file = file;
            this.author = author; this.source = source;
        }
    }

    public static File onlineDir(Context c) {
        return new File(c.getFilesDir(), "glass-wallpapers-online");
    }

    private static File onlineIndex(Context c) {
        return new File(onlineDir(c), "index.tsv");
    }



    public static List<Online> online(Context c) {
        Map<String, Online> out = loadOnlineIndex(c);
        return new ArrayList<>(out.values());
    }

    public static Online onlineItem(Context c, String key) {
        if (!isOnlineKey(key)) return null;
        return loadOnlineIndex(c).get(key);
    }

    public static int onlineCount(Context c) {
        return loadOnlineIndex(c).size();
    }

    /**
     * 下载器拿到 Bitmap 后存入应用目录；自动等比缩到最长边 1600px，
     * 不裁切，显示端再按屏幕比例居中裁切。
     */
    public static boolean saveOnline(Context c, String id, String author, String source, Bitmap bmp) {
        if (bmp == null) return false;
        FileOutputStream out = null;
        try {
            File dir = onlineDir(c);
            if (!dir.isDirectory() && !dir.mkdirs()) return false;
            String safe = safeId(id);
            if (safe.length() == 0) safe = String.valueOf(System.currentTimeMillis());
            String key = ONLINE_PREFIX + safe;
            File dst = new File(dir, "online_" + safe + ".jpg");

            Bitmap scaled = bmp;
            int max = Math.max(bmp.getWidth(), bmp.getHeight());
            if (max > 1600) {
                float k = 1600f / max;
                scaled = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * k)),
                        Math.max(1, Math.round(bmp.getHeight() * k)), true);
            }
            out = new FileOutputStream(dst, false);
            scaled.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            if (scaled != bmp) scaled.recycle();
            bmp.recycle();

            Map<String, Online> index = loadOnlineIndex(c);
            index.put(key, new Online(key, safe, dst,
                    clean(author), clean(source)));
            writeOnlineIndex(c, index);
            return true;
        } catch (Throwable t) {
            try { bmp.recycle(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
            return false;
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        }
    }

    /** 删除指定在线壁纸；返回实际删掉的文件数量。 */
    public static int removeOnline(Context c, Collection<String> keys) {
        int n = 0;
        Map<String, Online> index = loadOnlineIndex(c);
        if (keys != null) {
            for (String key : new ArrayList<>(keys)) {
                Online o = index.remove(key);
                if (o != null) {
                    try { if (o.file.isFile() && o.file.delete()) n++; } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
                }
            }
        }
        writeOnlineIndex(c, index);
        return n;
    }

    public static boolean removeCustom(Context c) {
        try {
            File f = customFile(c);
            return !f.exists() || f.delete();
        } catch (Throwable t) {
            return false;
        }
    }

    private static Map<String, Online> loadOnlineIndex(Context c) {
        Map<String, Online> out = new LinkedHashMap<>();
        File idx = onlineIndex(c);
        if (!idx.isFile()) return out;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream(idx), StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                if (f.length < 2 || f[0].length() == 0) continue;
                File file = new File(onlineDir(c), f[1]);
                if (!file.isFile() || file.length() <= 0) continue;
                String author = f.length > 2 ? f[2] : "";
                String source = f.length > 3 ? f[3] : "";
                out.put(f[0], new Online(f[0], f[0].substring(ONLINE_PREFIX.length()),
                        file, author, source));
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); } finally {
            try { if (r != null) r.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        }
        return out;
    }

    private static void writeOnlineIndex(Context c, Map<String, Online> index) {
        OutputStreamWriter w = null;
        try {
            File dir = onlineDir(c);
            if (!dir.isDirectory()) dir.mkdirs();
            w = new OutputStreamWriter(new FileOutputStream(onlineIndex(c), false), StandardCharsets.UTF_8);
            for (Online o : index.values()) {
                w.write(o.key); w.write('\t');
                w.write(o.file.getName()); w.write('\t');
                w.write(clean(o.author)); w.write('\t');
                w.write(clean(o.source)); w.write('\n');
            }
            w.flush();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); } finally {
            try { if (w != null) w.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        }
    }

    private static String safeId(String id) {
        String s = id == null ? "" : id.trim();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '_' || ch == '-') b.append(ch);
        }
        return b.toString();
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    /** 设置页的清除入口用它显示当前在线/自定义图片数量。 */
    public static String dataLabel(Context c) {
        int n = onlineCount(c);
        if (hasCustom(c)) {
            return n > 0 ? c.getString(R.string.wallpaper_data_both, n)
                    : c.getString(R.string.wallpaper_data_custom);
        }
        return c.getString(R.string.wallpaper_data_online, n);
    }

    /**
     * 把用户选中的图片等比缩到最长边 1600px 再存进应用目录。
     * 这里只做等比缩小，不裁切也不改变长宽比；显示端再按屏幕比例居中裁切。
     */
    public static boolean saveCustom(Context c, Uri uri) {
        InputStream in = null;
        FileOutputStream out = null;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return false;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, bounds);
            in.close();
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return false;

            int max = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (max / (sample * 2) >= 1600) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            if (bmp == null) return false;
            bmp = applyExif(c, uri, bmp);
            if (Math.max(bmp.getWidth(), bmp.getHeight()) > 1600) {
                float k = 1600f / Math.max(bmp.getWidth(), bmp.getHeight());
                Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * k)),
                        Math.max(1, Math.round(bmp.getHeight() * k)), true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            File dst = customFile(c);
            File parent = dst.getParentFile();
            if (parent != null) parent.mkdirs();
            out = new FileOutputStream(dst, false);
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            bmp.recycle();
            setKey(c, CUSTOM);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
            try { if (out != null) out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        }
    }

    /** 相册里的相机照片常带 EXIF 旋转；先摆正再等比缩放，避免自定义背景横躺。 */
    private static Bitmap applyExif(Context c, Uri uri, Bitmap src) {
        if (src == null || Build.VERSION.SDK_INT < 24) return src;
        InputStream in = null;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) return src;
            ExifInterface exif = new ExifInterface(in);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            float degrees = 0f;
            if (o == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90f;
            else if (o == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180f;
            else if (o == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270f;
            if (degrees == 0f) return src;
            Matrix m = new Matrix();
            m.postRotate(degrees);
            Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            if (out != src) src.recycle();
            return out;
        } catch (Throwable t) {
            return src;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "WallpaperStore"); }
        }
    }

    public static final class Resolved {
        public final int resId;
        public final File file;
        Resolved(int resId, File file) { this.resId = resId; this.file = file; }
        public boolean isFile() { return file != null; }
    }
}
