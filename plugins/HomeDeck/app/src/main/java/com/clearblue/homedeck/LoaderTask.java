package com.clearblue.homedeck;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 后台扫描 Launcher Activity；界面只接收不可变列表。 */
final class LoaderTask {

    interface Callback {
        void onLoaded(List<AppInfo> apps);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private LoaderTask() {
    }

    static void load(final Context context, final Callback callback) {
        final Context app = context.getApplicationContext();
        IO.execute(new Runnable() {
            @Override
            public void run() {
                final List<AppInfo> list = scan(app);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onLoaded(list);
                    }
                });
            }
        });
    }

    static void loadSystem(final Context context, final Callback callback) {
        final Context app = context.getApplicationContext();
        IO.execute(new Runnable() {
            @Override
            public void run() {
                final List<AppInfo> list = scanSystem(app);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onLoaded(list);
                    }
                });
            }
        });
    }

    private static List<AppInfo> scanSystem(Context context) {
        PackageManager pm = context.getPackageManager();
        List<ApplicationInfo> installed;
        try {
            installed = pm.getInstalledApplications(
                    PackageManager.MATCH_UNINSTALLED_PACKAGES
                            | PackageManager.MATCH_DISABLED_COMPONENTS);
        } catch (Throwable t) {
            installed = pm.getInstalledApplications(0);
        }
        List<AppInfo> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ApplicationInfo ai : installed) {
            if (ai == null || ai.packageName == null) continue;
            int flags = ai.flags;
            if ((flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0) continue;
            if (ai.packageName.equals(context.getPackageName()) || !seen.add(ai.packageName)) continue;
            CharSequence label = null;
            try { label = ai.loadLabel(pm); } catch (Throwable ignored) {}
            String name = label == null || label.length() == 0 ? ai.packageName : label.toString();
            boolean noIcon = ai.icon == 0;
            list.add(new AppInfo(ai.packageName, name, noIcon));
        }
        Collections.sort(list, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }

    private static List<AppInfo> scan(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(main, 0);
        Set<String> seen = new HashSet<>();
        List<AppInfo> list = new ArrayList<>();
        for (ResolveInfo ri : found) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg == null || pkg.equals(context.getPackageName()) || !seen.add(pkg)) continue;
            String label;
            try {
                label = IconCache.label(pm, pkg);
            } catch (Throwable t) {
                label = pkg;
            }
            list.add(new AppInfo(pkg, label));
        }
        Collections.sort(list, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }
}
