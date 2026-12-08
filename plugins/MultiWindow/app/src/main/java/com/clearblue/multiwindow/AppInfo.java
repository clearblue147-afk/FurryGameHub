package com.clearblue.multiwindow;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 一个可铺开的 launcher 应用。 */
public final class AppInfo {
    public final String pkg;
    public final String activity;
    public final String label;
    public final boolean system;
    public final Drawable icon;

    AppInfo(String pkg, String activity, String label, boolean system, Drawable icon) {
        this.pkg = pkg;
        this.activity = activity;
        this.label = label;
        this.system = system;
        this.icon = icon;
    }

    public String component() {
        return pkg + "/" + activity;
    }

    /** 只列出真正能从桌面打开的应用；跳过本插件、主软件和桌面本身。 */
    public static List<AppInfo> load(Context c) {
        List<AppInfo> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        Set<String> seen = new HashSet<>();
        String home = homePackage(pm);

        Intent launcher = new Intent(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris;
        try {
            ris = pm.queryIntentActivities(launcher, 0);
        } catch (Throwable t) {
            ris = new ArrayList<>();
        }
        for (ResolveInfo ri : ris) {
            try {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (pkg == null || seen.contains(pkg)) continue;
                if (pkg.equals(c.getPackageName())) continue;
                if (pkg.equals("com.clearblue.furrygamehub")) continue;
                if (home != null && home.equals(pkg)) continue;
                if (pkg.equals("com.android.systemui")) continue;
                if (pkg.equals("moe.shizuku.privileged.api")) continue;

                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                CharSequence label = ai.loadLabel(pm);
                Drawable icon = ai.loadIcon(pm);
                boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                out.add(new AppInfo(pkg, ri.activityInfo.name,
                        label == null ? pkg : label.toString(), system, icon));
                seen.add(pkg);
            } catch (Throwable ignored) {
            }
        }

        Collections.sort(out, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                if (a.system != b.system) return a.system ? 1 : -1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }


    /** 从存档恢复一个包名；只接受仍有启动入口的应用。 */
    public static AppInfo one(Context c, String pkg) throws Exception {
        PackageManager pm = c.getPackageManager();
        Intent i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return null;
        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
        String activity = i.getComponent() == null ? null : i.getComponent().getClassName();
        if (activity == null) return null;
        CharSequence label = ai.loadLabel(pm);
        Drawable icon = ai.loadIcon(pm);
        boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        return new AppInfo(pkg, activity, label == null ? pkg : label.toString(), system, icon);
    }

    private static String homePackage(PackageManager pm) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) return ri.activityInfo.packageName;
        } catch (Throwable ignored) {
        }
        return null;
    }
}
