package com.clearblue.storagelab;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import java.io.File;

/** 优先交给独立「文件管理」插件；未安装时用系统能预览文件的应用，再退回系统目录选择器。 */
public final class FileLink {
    public static final String FILE_MANAGER_PKG = "com.clearblue.filemanager";
    public static final String FILE_MANAGER_ACT = "com.clearblue.filemanager.MainActivity";
    public static final String EXTRA_PATH = "fgh_path";

    private FileLink() {}

    public static boolean fileManagerInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(FILE_MANAGER_PKG, 0);
            return true;
        } catch (Throwable ignored) { return false; }
    }

    public static void open(Context c, String path) {
        File f = new File(path == null ? Environment.getExternalStorageDirectory().getAbsolutePath() : path);
        if (fileManagerInstalled(c)) {
            Intent i = new Intent();
            i.setComponent(new ComponentName(FILE_MANAGER_PKG, FILE_MANAGER_ACT));
            i.putExtra(EXTRA_PATH, f.getAbsolutePath());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            try { c.startActivity(i); return; } catch (Throwable ignored) {}
        }
        if (f.isFile()) openFileElsewhere(c, f);
        else openFolderElsewhere(c, f);
    }

    private static void openFileElsewhere(Context c, File f) {
        Uri uri = FmProvider.uriFor(c, f);
        String ext = MimeTypeMap.getFileExtensionFromUrl(f.getName());
        String mime = ext == null ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase());
        if (mime == null) mime = "*/*";
        Intent view = new Intent(Intent.ACTION_VIEW);
        view.setDataAndType(uri, mime);
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(Intent.createChooser(view, "选择能预览此文件的应用"));
        } catch (Throwable e) {
            Toast.makeText(c, "没有可预览此文件的应用", Toast.LENGTH_SHORT).show();
        }
    }

    private static void openFolderElsewhere(Context c, File f) {
        String docId = externalDocId(f);
        if (docId != null) {
            Uri doc = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId);
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(doc, DocumentsContract.Document.MIME_TYPE_DIR);
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            PackageManager pm = c.getPackageManager();
            if (view.resolveActivity(pm) != null) {
                try { c.startActivity(view); return; } catch (Throwable ignored) {}
            }
        }
        Intent tree = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        tree.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if (docId != null) {
            try { tree.putExtra("android.provider.extra.INITIAL_URI", DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents", docId)); } catch (Throwable ignored) {}
        }
        try { c.startActivity(Intent.createChooser(tree, "选择文件管理器")); }
        catch (Throwable e) { Toast.makeText(c, "没有可用的文件管理器", Toast.LENGTH_SHORT).show(); }
    }

    private static String externalDocId(File f) {
        String root = Environment.getExternalStorageDirectory().getAbsolutePath();
        String path = f.getAbsolutePath();
        if (path.equals(root)) return "primary:";
        if (!path.startsWith(root + "/")) return null;
        return "primary:" + path.substring(root.length() + 1);
    }
}
