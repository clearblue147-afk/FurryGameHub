package com.clearblue.filemanager;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 把自己选中的文件临时交给别的应用读（分享 / 发送）。
 * 只读、不导出、不暴露目录结构：URI 里带的是文件相对路径，只有拿到授权的应用能读一次。
 */
public class FmProvider extends ContentProvider {

    public static final String AUTHORITY = "com.clearblue.filemanager.files";
    private static final String BASE = "content://" + AUTHORITY + "/f/";

    public static Uri uriFor(Context c, File f) {
        String path = f.getAbsolutePath();
        return Uri.parse(BASE + Uri.encode(relative(path)));
    }

    private static String relative(String absolute) {
        String root = Files.root().getAbsolutePath();
        if (absolute.startsWith(root)) {
            String rel = absolute.substring(root.length());
            if (rel.startsWith("/")) rel = rel.substring(1);
            return rel;
        }
        return absolute;
    }

    private static File resolve(String encoded) {
        String rel = Uri.decode(encoded);
        if (rel == null || rel.length() == 0) return null;
        if (rel.startsWith("/")) return new File(rel);
        return new File(Files.root(), rel);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String path = uri.getPath();
        if (path != null && path.startsWith("/f/")) path = path.substring(3);
        File f = resolve(path);
        if (f == null || !f.isFile()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        String path = uri.getPath();
        if (path != null && path.startsWith("/f/")) path = path.substring(3);
        File f = resolve(path);
        if (f == null) return null;
        String[] cols = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
            else row[i] = null;
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "*/*";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
