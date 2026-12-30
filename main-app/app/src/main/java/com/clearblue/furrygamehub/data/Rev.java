package com.clearblue.furrygamehub.data;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 本机数据版本号，按「改了哪一块」分开记。
 *
 * 以前只有一个总数：任何一处写入都会让当前页整页重画，结果是「点开页面就整页刷新、弹窗刚开就没了」，
 * 改个称号也把整页重建一遍。现在每块数据各有自己的号，页面回来时只重画被改过的那几块。
 *
 * 三条硬规则（都是线上砸出来的）：
 * 1. 有弹窗在显示时，绝不重画——重画会把刚打开的弹窗直接干掉；
 * 2. 刚进页面的一小段时间内不重画——那会儿后台正在同步在线、统计、云端称号；
 * 3. 真要重画也延后一拍，等焦点和弹窗状态稳下来。
 */
public final class Rev {

    /* 数据块名：写入方挑一个，页面按块决定重画哪一部分 */
    /** 主题、语言、动画这些要整页换皮。 */
    public static final String THEME = "theme";
    /** 名字、简介、标签、头像、背景图。 */
    public static final String PROFILE = "profile";
    /** 精选图片。 */
    public static final String PHOTO = "photo";
    /** 收藏夹。 */
    public static final String FAV = "fav";
    /** 网页/工具里的数据。 */
    public static final String WEB = "web";
    /** 留言与点赞。 */
    public static final String MSG = "msg";
    /** 合集（自己的与订阅的）。 */
    public static final String COL = "col";
    /** 称号、称号配色。 */
    public static final String TITLE = "title";
    /** 等级、经验、签到。 */
    public static final String XP = "xp";
    /** 账号身份（切换、注销、注册）。 */
    public static final String ACCOUNT = "account";
    /** 管理层开关、激活状态。 */
    public static final String MGMT = "mgmt";
    /** 说不清是哪儿，只好整页。 */
    public static final String ALL = "all";

    private static final long WARM_UP = 2500L;
    private static final long SETTLE = 260L;

    private static final Map<String, Long> VERS = new HashMap<String, Long>();
    private static final WeakHashMap<Activity, Seen> STATE = new WeakHashMap<Activity, Seen>();

    private Rev() {}

    static final class Seen {
        final Map<String, Long> v = new HashMap<String, Long>();
        final long born = System.currentTimeMillis();
    }

    private static long cur(String k) {
        Long v = VERS.get(k);
        return v == null ? 0L : v;
    }

    private static void put(String k) {
        synchronized (VERS) {
            VERS.put(k, cur(k) + 1L);
        }
    }

    /** 不知道是哪一块：按「整页」记。 */
    public static void bump() {
        bump(ALL);
    }

    public static void bump(String scope) {
        if (scope == null || scope.length() == 0) scope = ALL;
        put(scope);
        /* 整页级的变化也算到总数上，方便只关心「有没有变」的地方 */
        put(ALL);
    }



    /** 页面画完了：把当前各块版本记成已看过。 */
    public static void markRendered(Activity a) {
        if (a == null) return;
        Seen s = STATE.get(a);
        if (s == null) {
            s = new Seen();
            STATE.put(a, s);
        }
        synchronized (VERS) {
            s.v.clear();
            s.v.putAll(VERS);
        }
    }

    /**
     * 从上次看过到现在，哪几块变了。顺手把它们记成已看过（不会重复触发）。
     * 刚进页面 2.5 秒内直接返回空集：那会儿后台同步的写入不算用户改动。
     */
    public static Set<String> changed(Activity a) {
        Set<String> out = new HashSet<String>();
        if (a == null) return out;
        Seen s = STATE.get(a);
        if (s == null) {
            markRendered(a);
            return out;
        }
        if (System.currentTimeMillis() - s.born < WARM_UP) {
            markRendered(a);
            return out;
        }
        synchronized (VERS) {
            for (Map.Entry<String, Long> e : VERS.entrySet()) {
                long was = s.v.containsKey(e.getKey()) ? s.v.get(e.getKey()) : 0L;
                if (e.getValue() > was) out.add(e.getKey());
            }
            s.v.clear();
            s.v.putAll(VERS);
        }
        return out;
    }

    private static boolean busy(Activity a) {
        if (a.isFinishing()) return true;
        if (a.isDestroyed()) return true;
        try {
            if (com.clearblue.furrygamehub.ui.Sheet.hasVisible(a)) return true;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Rev"); }
        try {
            if (com.clearblue.furrygamehub.ui.SpringStyle.isPageTurnRunning()) return true;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Rev"); }
        return false;
    }

    /** 老口径：只要有任何一块变了就整页重画（只留给确实只能整页刷的地方用）。 */
    public static void touch(final Activity a, final Runnable refresh) {
        if (a == null || refresh == null) return;
        /* 先看有没有弹窗：有的话这次的变化先留着，等弹窗关掉再刷，不能被白白吃掉 */
        if (busy(a)) return;
        final Set<String> changed = changed(a);
        if (changed.isEmpty()) return;
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                if (busy(a)) return;
                try {
                    refresh.run();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Rev"); }
            }
        }, SETTLE);
    }

    /** 想知道「改了哪几块」再自己决定怎么刷的地方用这个。 */
    public static void touchScoped(final Activity a, final Scoped cb) {
        if (a == null || cb == null) return;
        if (busy(a)) return;
        final Set<String> changed = changed(a);
        if (changed.isEmpty()) return;
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                if (busy(a)) return;
                try {
                    cb.refresh(changed);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Rev"); }
            }
        }, SETTLE);
    }

    public interface Scoped {
        void refresh(Set<String> scopes);
    }
}
