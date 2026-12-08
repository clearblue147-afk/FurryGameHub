package com.inkshelf.reader;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** 书架在线更新：启动时按间隔做一次 Smart Update，串行请求避免打满 API。 */
public final class UpdateCenter {
    private UpdateCenter() {}

    public interface Cb { void done(int added, int checked); }

    public static void auto(final Context c, final Cb cb) {
        int hours = Store.autoUpdateHours(c);
        if (hours <= 0) return;
        long last = Store.lastUpdateCheck(c);
        if (last > 0 && System.currentTimeMillis() - last < hours * 3600_000L) return;
        checkAll(c, cb);
    }

    public static void checkAll(final Context c, final Cb cb) {
        final List<Store.Manga> queue = new ArrayList<>();
        for (Store.Manga m : Store.library(c)) if ("MangaDex".equals(m.source)) queue.add(m);
        Store.setLastUpdateCheck(c, System.currentTimeMillis());
        if (queue.isEmpty()) { if (cb != null) cb.done(0, 0); return; }
        final int[] added = {0};
        final int[] index = {0};
        step(c, queue, 0, added, index, cb);
    }

    private static void step(final Context c, final List<Store.Manga> queue, final int at,
                              final int[] added, final int[] index, final Cb cb) {
        if (at >= queue.size()) { if (cb != null) cb.done(added[0], queue.size()); return; }
        final Store.Manga m = queue.get(at);
        final int before = m.chapters.size();
        MangaDexSource.refresh(m, (next, error) -> {
            if (next != null) {
                int delta = Math.max(0, next.chapters.size() - before);
                added[0] += delta;
                Store.save(c, m);
            }
            index[0] = at + 1;
            step(c, queue, at + 1, added, index, cb);
        });
    }
}
