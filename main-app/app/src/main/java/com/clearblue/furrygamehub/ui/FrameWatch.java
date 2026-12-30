package com.clearblue.furrygamehub.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewTreeObserver;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 掉帧统计：按页面记"这一屏有多少帧超时了"。
 *
 * 自绘滚动、大列表、模糊底这些活都在主线程画，卡不卡只有真机知道。
 * 这里用 Choreographer 的帧回调量相邻两帧的间隔：正常 16.7ms 左右，
 * 超过 40ms 记一次"慢帧"，每次页面停留结束时把这屏的统计写进偏好。
 *
 * 数据只留最近二十屏，够看出是哪一页在拖后腿，又不至于变成一个长期日志。
 */
public final class FrameWatch {

    private static final String PREF = "fgh_frames";
    private static final String KEY = "list";
    private static final String KEY_ON = "enabled";
    private static final int KEEP = 20;
    /** 超过这个间隔算一帧慢：16.7ms 的两倍多，能明显看出顿一下。 */
    private static final long SLOW_NS = 40L * 1000L * 1000L;

    private static boolean running;
    /** 弱引用：只在页面活着的时候需要它，页面没了就允许回收（静态强引用会拖住整棵树）。 */
    private static java.lang.ref.WeakReference<View> tracked;
    private static long lastNs;
    private static long frames;
    private static long slowFrames;
    private static long worstNs;
    private static String page = "";

    private FrameWatch() {}

    /**
     * 只在「真的画了一帧」时被叫一次。
     *
     * 以前这里是一层往 Choreographer 里不断重排的帧回调：停在任何一个静止页面上，
     * 它也会把每一帧都要回来一次，等于拿 60Hz 的唤醒换一份统计。
     * 改成挂在绘制回调上之后，页面不动就没有一次回调，动起来才逐帧量。
     */
    private static final ViewTreeObserver.OnDrawListener CB = new ViewTreeObserver.OnDrawListener() {
        @Override public void onDraw() {
            long ns = System.nanoTime();
            if (!running) return;
            if (lastNs > 0) {
                long gap = ns - lastNs;
                if (gap > 0 && gap < 2000L * 1000L * 1000L) {
                    frames++;
                    if (gap > SLOW_NS) slowFrames++;
                    if (gap > worstNs) worstNs = gap;
                }
            }
            lastNs = ns;
        }
    };

    /** 页面可见时开始量：挂到这一屏的视图树上；同一页面重复调用不会重复挂。 */
    public static void begin(View root, String pageName) {
        if (running) return;
        if (root == null) return;
        running = true;
        page = pageName == null ? "" : pageName;
        lastNs = 0;
        frames = 0;
        slowFrames = 0;
        worstNs = 0;
        try {
            ViewTreeObserver vt = root.getViewTreeObserver();
            vt.addOnDrawListener(CB);
            tracked = new java.lang.ref.WeakReference<View>(root);
        } catch (Throwable t) {
            tracked = null;
            running = false;
        }
    }

    /** 页面不可见时收尾：先把回调摘掉，再判断这段够不够长。 */
    public static void end(Context c) {
        View root = tracked == null ? null : tracked.get();
        tracked = null;
        if (root != null) {
            try {
                ViewTreeObserver vt = root.getViewTreeObserver();
                if (vt.isAlive()) vt.removeOnDrawListener(CB);
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FrameWatch"); }
        }
        if (!running) return;
        running = false;
        long f = frames;
        long s = slowFrames;
        long w = worstNs;
        frames = 0;
        slowFrames = 0;
        worstNs = 0;
        if (c == null || f < 30) return;
        try {
            JSONObject one = new JSONObject();
            one.put("pg", page);
            one.put("f", f);
            one.put("s", s);
            one.put("w", w / 1000000L);
            one.put("at", System.currentTimeMillis());
            SharedPreferences sp = c.getApplicationContext()
                    .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString(KEY, "[]"));
            JSONArray out = new JSONArray();
            out.put(one);
            for (int i = 0; i < arr.length() && out.length() < KEEP; i++) out.put(arr.opt(i));
            sp.edit().putString(KEY, out.toString()).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FrameWatch"); }
    }

    /** 一屏的慢帧率概览，给设置里的诊断卡用；没有数据时返回空串。 */
    public static String summary(Context c) {
        try {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString(KEY, "[]"));
            if (arr.length() == 0) return "";
            long f = 0, s = 0, w = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                f += o.optLong("f");
                s += o.optLong("s");
                if (o.optLong("w") > w) w = o.optLong("w");
            }
            if (f <= 0) return "";
            int pct = (int) Math.round(s * 100.0 / f);
            return f + " 帧 · 慢帧 " + s + "（" + pct + "%）· 最慢 " + w + " ms";
        } catch (Throwable t) {
            return "";
        }
    }

    /** 每页明细，一行一屏，给诊断页展开看。 */
    public static String detail(Context c) {
        try {
            SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString(KEY, "[]"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                long f = o.optLong("f");
                long s = o.optLong("s");
                if (f <= 0) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(o.optString("pg", "—")).append("  ")
                        .append(f).append(" 帧，慢 ").append(s).append("，最慢 ")
                        .append(o.optLong("w")).append(" ms");
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clear(Context c) {
        try {
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(KEY).apply();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "FrameWatch"); }
    }
}
