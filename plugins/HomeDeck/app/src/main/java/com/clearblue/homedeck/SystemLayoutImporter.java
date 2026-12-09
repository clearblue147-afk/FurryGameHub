package com.clearblue.homedeck;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 尝试从系统桌面（Launcher3 / MIUI / One UI 等）的 favorites 数据库读取应用位置。
 * 普通应用无权读 /data/data，只有 root 或系统签名才能成功；失败时由调用方回退为应用列表顺序。
 */
final class SystemLayoutImporter {

    private SystemLayoutImporter() {
    }

    static int importLayout(Context c, DeskConfig cfg) {
        String home = defaultHome(c);
        List<String> candidates = new ArrayList<>();
        if (home != null) candidates.add(home);
        candidates.add("com.android.launcher3");
        candidates.add("com.miui.home");
        candidates.add("com.sec.android.app.launcher");
        candidates.add("com.oppo.launcher");
        candidates.add("com.vivo.launcher");

        for (String pkg : candidates) {
            File db = findDb(pkg);
            if (db == null) continue;
            int added = read(c, cfg, db);
            if (added > 0) return added;
        }
        return 0;
    }

    private static String defaultHome(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        if (ri == null || ri.activityInfo == null) return null;
        String pkg = ri.activityInfo.packageName;
        return pkg.equals(c.getPackageName()) ? null : pkg;
    }

    private static File findDb(String pkg) {
        File direct = new File("/data/data/" + pkg + "/databases/launcher.db");
        if (direct.canRead()) return direct;
        // root 设备才可能成功；不弹 su，静默失败即可。
        try {
            String cmd = "cat /data/data/" + pkg + "/databases/launcher.db > /data/local/tmp/hd_launcher.db";
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            p.waitFor();
            File copy = new File("/data/local/tmp/hd_launcher.db");
            if (copy.canRead() && copy.length() > 0) return copy;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static int read(Context c, DeskConfig cfg, File file) {
        SQLiteDatabase db = null;
        Cursor cur = null;
        try {
            db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            cur = db.rawQuery("select intent, cellX, cellY, screen from favorites "
                    + "where container=0 and itemType=0 and intent is not null "
                    + "order by screen, cellY, cellX", null);
            Set<String> seen = new HashSet<>();
            int added = 0;
            while (cur.moveToNext()) {
                String intent = cur.getString(0);
                String pkg = pkgOf(intent);
                if (pkg == null || pkg.equals(c.getPackageName()) || !seen.add(pkg)) continue;
                int screen = cur.getInt(3);
                while (cfg.pageCount() <= screen) cfg.addPage();
                if (cfg.addApp(screen, pkg)) added++;
            }
            return added;
        } catch (Throwable ignored) {
            return 0;
        } finally {
            if (cur != null) cur.close();
            if (db != null) db.close();
        }
    }

    private static String pkgOf(String intent) {
        if (intent == null) return null;
        int at = intent.indexOf("component=");
        if (at < 0) return null;
        String part = intent.substring(at + "component=".length());
        int semi = part.indexOf(';');
        if (semi >= 0) part = part.substring(0, semi);
        int slash = part.indexOf('/');
        if (slash > 0) part = part.substring(0, slash);
        return part.trim();
    }
}
