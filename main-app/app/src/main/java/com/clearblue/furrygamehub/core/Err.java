package com.clearblue.furrygamehub.core;

import java.util.HashSet;

/**
 * 空 catch 的收口。
 *
 * 全工程有八百多处 {@code catch (...) {}}：写的时候是为了「这一处失败也别把页面搞崩」，
 * 但真出问题时什么都没留下——之前「指纹解锁从上线起就没生效」就是因为
 * SecurityException 被空 catch 吃掉，日志里一个字都没有。
 *
 * 这里不改任何控制流，只在吞掉异常的同时往运行日志里留一条，并且做了两层限流：
 * 同一处、同一类异常整个进程只记第一次；全局最短间隔 300ms。
 * 日志本身是同步写文件，不这么限流会把一次批量失败写成几百 KB。
 */
public final class Err {

    private static final long MIN_GAP_MS = 300L;
    private static final int MAX_KEYS = 500;

    private static final HashSet<String> SEEN = new HashSet<String>();
    private static long last = 0L;

    private Err() {}

    /**
     * 记录一次「被吞掉的异常」。
     *
     * @param t     异常本身，可为 null
     * @param where 出事的地方，一般写类名，便于在日志里定位
     */
    public static void silent(Throwable t, String where) {
        try {
            String w = where == null ? "-" : where;
            String key = w + "|" + (t == null ? "-" : t.getClass().getName());
            long now = System.currentTimeMillis();
            synchronized (SEEN) {
                if (SEEN.size() < MAX_KEYS && !SEEN.add(key)) return;
                if (now - last < MIN_GAP_MS) return;
                last = now;
            }
            AppLog.add("silent:" + w, String.valueOf(t));
        } catch (Throwable keepSilent) {
            /* 连记录都失败了就只能继续安静，绝不允许这里再抛 */
        }
    }
}
