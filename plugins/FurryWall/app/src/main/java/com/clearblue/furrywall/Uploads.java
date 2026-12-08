package com.clearblue.furrywall;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 本地导入：复制进应用私有目录，不依赖外部存储权限。 */
public final class Uploads {
    private Uploads() {}

    public static List<WallpaperItem> list(Context c) {
        List<WallpaperItem> out = new ArrayList<WallpaperItem>();
        String raw = FwPrefs.str(c, FwPrefs.KEY_UPLOADS, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                WallpaperItem w = WallpaperItem.fromJson(a.optJSONObject(i));
                if (w != null && w.isLocal()) out.add(w);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static WallpaperItem importUri(Context c, Uri uri, String displayName, String mime) {
        try {
            File dir = new File(c.getFilesDir(), "uploads");
            dir.mkdirs();
            String ext = guessExt(displayName, mime);
            File f = new File(dir, "u-" + System.currentTimeMillis() + ext);
            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            FileOutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close(); out.close();
            WallpaperItem w = new WallpaperItem();
            w.key = "local:" + f.getName();
            w.sourceId = "local"; w.sourceName = "我的上传";
            w.title = displayName == null ? f.getName() : displayName;
            w.author = "本地"; w.localPath = f.getAbsolutePath();
            w.kind = mime != null && mime.startsWith("video") ? WallpaperItem.VIDEO
                    : mime != null && mime.contains("gif") ? WallpaperItem.GIF : WallpaperItem.IMAGE;
            w.thumbUrl = ""; w.fullUrl = ""; w.previewUrl = "";
            w.license = "用户本地文件";
            if (w.kind.equals(WallpaperItem.IMAGE)) {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
                w.width = o.outWidth; w.height = o.outHeight;
                if (w.width > 0) w.tags.add(w.height >= w.width ? "portrait" : "landscape");
            }
            List<WallpaperItem> all = list(c);
            all.add(0, w);
            JSONArray arr = new JSONArray();
            for (WallpaperItem x : all) arr.put(x.toJson());
            FwPrefs.set(c, FwPrefs.KEY_UPLOADS, arr.toString());
            return w;
        } catch (Throwable t) { return null; }
    }

    /** 多选图片合成一个多层壁纸；每层保留原文件，PNG 透明通道不丢。 */
    public static WallpaperItem importLayers(Context c, List<Uri> uris, List<String> names,
                                             List<String> mimes) {
        if (uris == null || uris.isEmpty()) return null;
        try {
            File dir = new File(c.getFilesDir(), "uploads");
            dir.mkdirs();
            WallpaperItem w = new WallpaperItem();
            w.key = "layers:" + System.currentTimeMillis();
            w.sourceId = "local"; w.sourceName = "我的上传";
            w.title = "多层合成 · " + uris.size() + " 层";
            w.author = "本地"; w.license = "用户本地文件";
            w.kind = WallpaperItem.IMAGE;
            for (int i = 0; i < uris.size(); i++) {
                String name = i < names.size() ? names.get(i) : null;
                String mime = i < mimes.size() ? mimes.get(i) : null;
                String ext = guessExt(name, mime);
                File f = new File(dir, "l-" + System.currentTimeMillis() + "-" + i + ext);
                InputStream in = c.getContentResolver().openInputStream(uris.get(i));
                if (in == null) continue;
                FileOutputStream out = new FileOutputStream(f);
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close(); out.close();
                WallpaperLayer l = new WallpaperLayer();
                l.path = f.getAbsolutePath();
                l.name = name == null ? ("图层 " + (i + 1)) : name;
                l.order = i;
                l.angle = i == 0 ? -4f : (i == uris.size() - 1 ? 4f : 2f);
                w.layers.add(l);
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
                w.width = Math.max(w.width, o.outWidth);
                w.height = Math.max(w.height, o.outHeight);
            }
            if (w.layers.isEmpty()) return null;
            w.localPath = w.layers.get(0).path;
            w.tags.add("layers");
            w.tags.add(w.height >= w.width ? "portrait" : "landscape");
            List<WallpaperItem> all = list(c);
            all.add(0, w);
            save(c, all);
            return w;
        } catch (Throwable t) { return null; }
    }

    public static void update(Context c, WallpaperItem item) {
        if (item == null) return;
        List<WallpaperItem> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).key.equals(item.key)) { all.set(i, item); save(c, all); return; }
        }
    }

    private static void save(Context c, List<WallpaperItem> all) {
        JSONArray a = new JSONArray();
        for (WallpaperItem x : all) a.put(x.toJson());
        FwPrefs.set(c, FwPrefs.KEY_UPLOADS, a.toString());
    }

    public static void remove(Context c, WallpaperItem w) {
        if (w == null) return;
        List<WallpaperItem> all = list(c);
        for (int i = 0; i < all.size(); i++) if (all.get(i).key.equals(w.key)) { all.remove(i); break; }
        JSONArray a = new JSONArray();
        for (WallpaperItem x : all) a.put(x.toJson());
        FwPrefs.set(c, FwPrefs.KEY_UPLOADS, a.toString());
        try { if (w.localPath != null) new File(w.localPath).delete(); } catch (Throwable ignored) {}
        if (w.layers != null) for (WallpaperLayer l : w.layers) {
            try { if (l.path != null) new File(l.path).delete(); } catch (Throwable ignored) {}
        }
    }

    private static String guessExt(String name, String mime) {
        if (name != null) {
            int d = name.lastIndexOf('.');
            if (d >= 0 && name.length() - d <= 6) return name.substring(d).toLowerCase();
        }
        if (mime != null && mime.contains("gif")) return ".gif";
        if (mime != null && mime.startsWith("video")) return ".mp4";
        return ".jpg";
    }
}
