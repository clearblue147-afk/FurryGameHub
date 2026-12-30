package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.clearblue.furrygamehub.L10n;

import java.lang.reflect.Field;
import java.util.IdentityHashMap;

/**
 * 全局防连点：整页所有带点击事件的控件统一加一道闸门。
 *
 * 背景（用户实测）：不少按键连点两下，第二下还会再发一次上传/连接，
 * 几秒内连着打几次，通道就被自己堵死，最后一条都连不上；
 * 而只点一次又没有即时反馈，用户以为没点上，于是继续点——越点越糟。
 *
 * 做法：把每个控件已有的 OnClickListener 换成 {@link Guard}，同一个控件
 * 620 毫秒内只放行一次；被挡掉的那一次弹一句「已经收到了，别连点」，
 * 这样「点一下没反应」时用户至少知道系统收到了，不会再去补点。
 *
 * 只动点击，不动长按、滑动、输入框；视图树变化（切换页签、折叠区块展开）后
 * 会重新扫一遍，新出现的按钮同样受保护。
 */
public final class Clicks {

    /** 同一个控件两次点击的最小间隔。 */
    private static final long GAP = 620L;

    /** 「别连点」这句提示本身的节流：整页 1.4 秒最多一句，免得连点十下弹十句。 */
    private static final long WARN_GAP = 1400L;

    /** 扫树时的护栏：再深的页面也不至于扫到上万节点。 */
    private static final int MAX_NODES = 4000;

    /** 各控件上一次放行的时间。 */
    private static final IdentityHashMap<View, Long> LAST = new IdentityHashMap<View, Long>();

    private static long warnAt;

    private Clicks() {
    }

    /** 给一个 Activity 装闸门：建好后扫一次，之后树变了再扫。 */
    public static void install(final Activity a) {
        if (a == null || a.getWindow() == null) return;
        final View root;
        try {
            root = a.getWindow().getDecorView();
        } catch (Throwable t) {
            return;
        }
        if (root == null) return;
        final Guardier g = new Guardier(a, root);
        root.post(new Runnable() {
            @Override public void run() {
                g.sweep();
                root.addOnLayoutChangeListener(g);
            }
        });
    }

    /** 某个控件现在是不是该被挡住（业务代码想自己判断时用）。 */
    public static boolean tooSoon(View v) {
        if (v == null) return false;
        synchronized (LAST) {
            Long at = LAST.get(v);
            return at != null && System.currentTimeMillis() - at < GAP;
        }
    }

    /**
     * 让某个控件在接下来 ms 毫秒内都别再响应点击：跑一次要好几秒的网络操作时用，
     * 免得「点一次没动静」又去补点。时间到了自动恢复，不用谁去解。
     */
    public static void hold(View v, long ms) {
        if (v == null) return;
        synchronized (LAST) {
            if (LAST.size() > MAX_NODES) LAST.clear();
            LAST.put(v, System.currentTimeMillis() + Math.max(0, ms) - GAP);
        }
    }

    /** 记一次放行。 */
    static void mark(View v) {
        synchronized (LAST) {
            if (LAST.size() > MAX_NODES) LAST.clear();
            LAST.put(v, System.currentTimeMillis());
        }
    }

    /** 被挡掉时来说一句：让用户知道「系统收到了，只是别连点」。 */
    static void warn(final Activity a) {
        long now = System.currentTimeMillis();
        synchronized (LAST) {
            if (now - warnAt < WARN_GAP) return;
            warnAt = now;
        }
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    Toast.makeText(a, L10n.tr(a, "已经收到了，不用连点", "已經收到了，不用連點",
                            "Got it — no need to tap twice"), Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {
                    com.clearblue.furrygamehub.core.Err.silent(ignored, "Clicks");
                }
            }
        });
    }

    /** 包一层：先判闸门，再交给原来的点击逻辑。 */
    private static final class Guard implements View.OnClickListener {
        private final View.OnClickListener inner;

        Guard(View.OnClickListener inner) {
            this.inner = inner;
        }

        @Override public void onClick(View v) {
            if (tooSoon(v)) {
                warn(v == null || v.getContext() instanceof Activity
                        ? (Activity) v.getContext() : null);
                return;
            }
            mark(v);
            try {
                inner.onClick(v);
            } catch (Throwable t) {
                com.clearblue.furrygamehub.core.Err.silent(t, "Clicks");
            }
        }
    }

    /** 一个页面的扫描器：树变化时重新给新控件加闸门。 */
    private static final class Guardier implements View.OnLayoutChangeListener {
        private final Activity act;
        private final View root;
        private long lastSweep;

        Guardier(Activity a, View root) {
            this.act = a;
            this.root = root;
        }

        @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                            int ol, int ot, int orr, int ob) {
            long now = System.currentTimeMillis();
            if (now - lastSweep < 150) return;
            lastSweep = now;
            root.post(new Runnable() {
                @Override public void run() {
                    sweep();
                }
            });
        }

        void sweep() {
            try {
                int[] budget = new int[]{MAX_NODES};
                walk(root, budget);
            } catch (Throwable t) {
                com.clearblue.furrygamehub.core.Err.silent(t, "Clicks");
            }
        }

        private void walk(View v, int[] budget) {
            if (v == null || budget[0] <= 0) return;
            budget[0]--;
            wrap(v);
            if (!(v instanceof ViewGroup)) return;
            ViewGroup g = (ViewGroup) v;
            int n = g.getChildCount();
            for (int i = 0; i < n && budget[0] > 0; i++) {
                walk(g.getChildAt(i), budget);
            }
        }
    }

    /**
     * 反射把控件上已有的点击监听换成 Guard（已换过就不再套第二层）。
     * 读 `mListenerInfo` 属于非公开字段：取不到就跳过这个控件（只是少一层闸门，
     * 上传侧 CloudCard 还有「同一文件不并发写」的兜底），不会因此崩。
     */
    @android.annotation.SuppressLint("DiscouragedPrivateApi")
    private static void wrap(View v) {
        try {
            Field lf = View.class.getDeclaredField("mListenerInfo");
            lf.setAccessible(true);
            Object info = lf.get(v);
            if (info == null) return;
            Field cf = info.getClass().getDeclaredField("mOnClickListener");
            cf.setAccessible(true);
            Object cur = cf.get(info);
            if (cur == null || cur instanceof Guard) return;
            if (!(cur instanceof View.OnClickListener)) return;
            cf.set(info, new Guard((View.OnClickListener) cur));
        } catch (Throwable ignored) {
            /* 某些系统版本不让反射读监听器：那就这一台不加闸门，不因此崩 */
            com.clearblue.furrygamehub.core.Err.silent(ignored, "Clicks");
        }
    }
}
