package com.clearblue.furrygamehub.data;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 只读内容提供者：把「插件安装包目录」里已经释放出来的安装包以 content:// 形式交给系统安装器。
 * Android 7（API 24）起不允许把 file:// 直接放进 Intent 交给别的应用，必须走内容提供者；
 * 应用本身不依赖 AndroidX，这里用最朴素的 framework ContentProvider 实现（不使用 FileProvider）。
 */
public final class ApkProvider extends ContentProvider {

    /** 授权名后缀，与清单里 authorities 的写法保持一致。 */
    public static final String AUTHORITY_SUFFIX = ".apkprovider";

    /** 生成指向某个安装包文件的内容 URI。 */
    public static Uri uriFor(Context c, File apk) {
        return new Uri.Builder()
                .scheme("content")
                .authority(c.getPackageName() + AUTHORITY_SUFFIX)
                .appendPath("apk")
                .appendPath(apk.getName())
                .build();
    }

    /** 通用文件 URI：下载中心里不是安装包的文件（md/txt/zip/mp4…）交给外部应用打开时用。 */
    public static Uri uriForFile(Context c, File f) {
        return new Uri.Builder()
                .scheme("content")
                .authority(c.getPackageName() + AUTHORITY_SUFFIX)
                .appendPath("file")
                .appendPath(f.getName())
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File apk = resolve(uri);
        if (apk == null || !apk.isFile()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        java.util.List<String> seg = uri == null ? null : uri.getPathSegments();
        if (seg != null && seg.size() == 2 && "file".equals(seg.get(0))) {
            String name = seg.get(1);
            int dot = name == null ? -1 : name.lastIndexOf('.');
            if (dot >= 0) {
                String mime = android.webkit.MimeTypeMap.getSingleton()
                        .getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(java.util.Locale.US));
                if (mime != null && mime.length() > 0) return mime;
            }
            return "application/octet-stream";
        }
        return "application/vnd.android.package-archive";
    }

    /** 只认「apk/文件名」这一种路径，且只在插件安装包目录里找，避免被拿去读目录外的文件。 */
    private File resolve(Uri uri) {
        if (uri == null) return null;
        java.util.List<String> seg = uri.getPathSegments();
        if (seg == null || seg.size() != 2) return null;
        if (!"apk".equals(seg.get(0)) && !"file".equals(seg.get(0))) return null;
        String name = seg.get(1);
        if (name == null || name.length() == 0) return null;
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || "..".equals(name)) return null;
        Context c = getContext();
        if (c == null) return null;
        File dir = PluginInstaller.apkDir(c);
        File f = new File(dir, name);
        try {
            if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) return null;
        } catch (Throwable e) {
            return null;
        }
        return f;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}