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
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 只读导出文件提供器。链接体检结果写在应用缓存目录，通过 content:// 交给系统分享，
 * 不申请存储权限，也不会把 file:// 直接暴露给别的应用。
 */
public class ExportProvider extends ContentProvider {

    public static Uri uriFor(android.content.Context c, File file) {
        return Uri.parse("content://" + c.getPackageName() + ".exportprovider/" + file.getName());
    }

    private File fileFor(Uri uri) {
        if (uri == null) return null;
        String name = uri.getLastPathSegment();
        if (name == null || name.length() == 0 || name.contains("..")
                || name.contains("/") || name.contains("\\")) return null;
        /* 只放行真的会导出的三种后缀，别的名字一律当不存在，免得被当成任意文件读取口 */
        String low = name.toLowerCase(java.util.Locale.US);
        if (!(low.endsWith(".csv") || low.endsWith(".json") || low.endsWith(".png")
                || low.endsWith(".txt") || low.endsWith(".md"))) return null;
        File dir = new File(getContext().getCacheDir(), "link-export");
        File f = new File(dir, name);
        try {
            /* 再核对一次真实路径，防止符号链接或奇怪文件名绕出去 */
            if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) return null;
        } catch (Throwable e) {
            return null;
        }
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        File f = fileFor(uri);
        if (f == null || !f.isFile()) return null;
        String[] cols = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols, 1);
        MatrixCursor.RowBuilder row = c.newRow();
        for (String col : cols) {
            if (OpenableColumns.DISPLAY_NAME.equals(col)) row.add(f.getName());
            else if (OpenableColumns.SIZE.equals(col)) row.add(f.length());
            else row.add(null);
        }
        return c;
    }

    @Override public String getType(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name == null) return "application/octet-stream";
        String low = name.toLowerCase(java.util.Locale.US);
        /* 名片二维码导出成 PNG，跟体检 CSV 共用这一个只读出口 */
        if (low.endsWith(".png")) return "image/png";
        return name.endsWith(".json") ? "application/json" : "text/csv";
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("read only");
    }

    @Override public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read only");
    }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read only");
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = fileFor(uri);
        if (f == null || !f.isFile()) throw new FileNotFoundException(uri.toString());
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }
}
