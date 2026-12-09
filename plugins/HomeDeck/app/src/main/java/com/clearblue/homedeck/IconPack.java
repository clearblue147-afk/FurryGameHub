package com.clearblue.homedeck;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 第三方图标包：扫描系统里带 appfilter.xml 的包，按 ComponentName 映射图标。
 * 不依赖任何启动器协议，只要图标包本身提供 appfilter 就能吃到。
 */
final class IconPack {

    private static String current;
    private static Map<String, String> mapping = new HashMap<>();
    private static Resources packRes;

    private IconPack() {
    }

    static String current() {
        return current;
    }

    /** 列出候选图标包（耗时，建议放子线程）。 */
    static List<String[]> list(Context ctx) {
        List<String[]> out = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        for (ApplicationInfo ai : apps) {
            try {
                Resources r = pm.getResourcesForApplication(ai.packageName);
                if (r.getIdentifier("appfilter", "xml", ai.packageName) == 0) continue;
                CharSequence label = pm.getApplicationLabel(ai);
                out.add(new String[]{ai.packageName, label == null ? ai.packageName : label.toString()});
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 切换图标包，pkg 为 null 时回到系统图标。 */
    static synchronized void apply(Context ctx, String pkg) {
        current = pkg;
        mapping = new HashMap<>();
        packRes = null;
        if (pkg != null && !pkg.isEmpty()) {
            try {
                PackageManager pm = ctx.getPackageManager();
                packRes = pm.getResourcesForApplication(pkg);
                int id = packRes.getIdentifier("appfilter", "xml", pkg);
                if (id != 0) parse(packRes, id);
            } catch (Throwable t) {
                packRes = null;
                mapping.clear();
            }
        }
    }

    private static void parse(Resources res, int id) {
        InputStream in = null;
        try {
            in = res.openRawResource(id);
            XmlPullParser xp = Xml.newPullParser();
            xp.setInput(in, "utf-8");
            int ev = xp.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && "item".equals(xp.getName())) {
                    String comp = xp.getAttributeValue(null, "component");
                    String draw = xp.getAttributeValue(null, "drawable");
                    if (comp != null && draw != null) {
                        String key = normalize(comp);
                        if (!key.isEmpty()) mapping.put(key, draw);
                        int slash = key.indexOf('/');
                        if (slash > 0) mapping.put(key.substring(0, slash), draw);
                    }
                }
                ev = xp.next();
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static String normalize(String comp) {
        String c = comp.trim();
        if (c.startsWith("ComponentInfo{")) c = c.substring("ComponentInfo{".length());
        if (c.endsWith("}")) c = c.substring(0, c.length() - 1);
        return c.replace(' ', '/').replace("//", "/");
    }

    /** 为某个应用取图标；没有映射时返回 null，由调用方回落到系统图标。 */
    static synchronized Drawable icon(Context ctx, String pkg) {
        if (current == null || packRes == null || pkg == null) return null;
        try {
            String key = componentKey(ctx.getPackageManager(), pkg);
            String name = key == null ? null : mapping.get(key);
            if (name == null) name = mapping.get(pkg);
            if (name == null) return null;
            int rid = packRes.getIdentifier(name, "drawable", current);
            if (rid == 0) rid = packRes.getIdentifier(name, "mipmap", current);
            if (rid == 0) return null;
            Drawable d;
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                d = packRes.getDrawable(rid, null);
            } else {
                d = packRes.getDrawable(rid);
            }
            return d;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String componentKey(PackageManager pm, String pkg) {
        try {
            android.content.Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null && launch.getComponent() != null) {
                return launch.getComponent().getPackageName() + "/"
                        + launch.getComponent().getClassName();
            }
        } catch (Throwable ignored) {
        }
        return pkg;
    }
}
