package com.clearblue.homedeck;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 图标缓存 + 异步加载：同一张图标不会在每次回到桌面时重新解码，
 * 列表再长也不会把主线程卡住。
 */
final class IconCache {

    private static LruCache<String, Drawable> cache;
    private static ExecutorService pool;
    private static Handler main;
    private static volatile long generation;
    private static volatile Set<String> defaultPkgs = Collections.emptySet();

    private IconCache() {
    }

    private static synchronized void ensure() {
        if (cache != null) return;
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 6);
        cache = new LruCache<String, Drawable>(maxKb) {
            @Override
            protected int sizeOf(String key, Drawable value) {
                int b = value.getIntrinsicWidth() * value.getIntrinsicHeight() * 4;
                return Math.max(4, b / 1024);
            }
        };
        pool = Executors.newFixedThreadPool(3);
        main = new Handler(Looper.getMainLooper());
    }

    static void warm(Context c, String pkg) {
        ensure();
        if (cache.get(pkg) != null) return;
        load(c, null, pkg);
    }

    /** 绑定到 ImageView，异步解码完成后回填（视图被复用则丢弃结果）。 */
    static void setDefaultPkgs(Set<String> pkgs) {
        defaultPkgs = pkgs == null ? Collections.<String>emptySet() : pkgs;
    }

    static void load(final Context ctx, final ImageView view, final String pkg) {
        ensure();
        if (defaultPkgs.contains(pkg)) {
            if (view != null) {
                view.setTag(pkg);
                view.setImageResource(android.R.drawable.sym_def_app_icon);
            }
            return;
        }
        Drawable d = cache.get(pkg);
        if (d != null) {
            if (view != null) {
                view.setImageDrawable(d);
                view.setTag(pkg);
            }
            return;
        }
        if (view != null) view.setTag(pkg);
        final Context app = ctx.getApplicationContext();
        final long gen = generation;
        pool.execute(new Runnable() {
            @Override
            public void run() {
                Drawable got = null;
                try {
                    got = IconPack.icon(app, pkg);
                } catch (Throwable ignored) {
                }
                if (got == null) {
                    try {
                        got = app.getPackageManager().getApplicationIcon(pkg);
                    } catch (Throwable ignored) {
                    }
                }
                final Drawable result = got;
                if (result != null && gen == generation) cache.put(pkg, result);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (view == null || gen != generation) return;
                        if (!pkg.equals(view.getTag())) return;
                        if (result != null) view.setImageDrawable(result);
                        else view.setImageResource(android.R.drawable.sym_def_app_icon);
                    }
                });
            }
        });
    }

    /** 切换图标包后整池清掉，下一次绑定就会重新取图。 */
    static synchronized void clear() {
        ensure();
        generation++;
        cache.evictAll();
    }

    /** 已卸载的应用要把缓存吐掉，否则图标会一直占内存。 */
    static void forget(String pkg) {
        ensure();
        cache.remove(pkg);
    }

    static String label(PackageManager pm, String pkg) {
        String custom = DeskConfig.customLabel(pkg);
        if (custom != null && !custom.isEmpty()) return custom;
        try {
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Throwable t) {
            return pkg;
        }
    }
}
