package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AbsListView;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

/**
 * 页面层快照：把当前页面（去掉所有玻璃卡本身）真实绘制到一张位图，供玻璃镜头采样。
 *
 * 这是 AndroidLiquidGlass 的 LayerBackdrop 在纯 framework Java 里的等价实现：
 * 玻璃不再只反射壁纸，而是反射卡片下面真实存在的标题、图标、分隔线和其它非玻璃内容。
 * 拍照时把玻璃卡整棵子树设为 INVISIBLE，避免卡片把自己的文字当成“背景”折射一遍。
 */
public final class GlassPageCapture {
    private static volatile GlassBackdrop.Snapshot current;
    private static volatile GlassBackdrop.Snapshot overlay;
    /** 导航栏自身的内容层（图标、文字，不含导航玻璃），给选中胶囊做真实折射。 */
    private static volatile GlassBackdrop.Snapshot navLayer;
    private static volatile View currentRoot;
    private static volatile boolean capturing;
    private static volatile boolean capturingPage;
    private static volatile long currentSig;
    private static volatile boolean pending;
    private static volatile boolean navPending;
    private static volatile boolean capturingNav;
    private static volatile long lastCaptureAt;
    /**
     * 页面快照采集的最小间隔。滚动时不再每个滚动事件都拍整页，而是压到约 11 帧/秒；
     * 3D 晃动和静止刷新分别用更低的频率。这样玻璃仍然跟着内容走，但不会为了
     * 一帧 10MB 的 ARGB 快照把主线程拖到掉帧。
     */
    private static final long SCROLL_CAPTURE_GAP_MS = 300;
    private static final long PARALLAX_CAPTURE_GAP_MS = 120;
    private static volatile boolean scrollCapturePending;
    private static int seq = 1;
    private static final WeakHashMap<View, Boolean> attached = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> glassViews = new WeakHashMap<>();
    private static WeakReference<View> scrollRootRef;
    private static WeakReference<View> navHostRef;
    private static WeakReference<View> navGlowRef;
    private static ViewTreeObserver.OnScrollChangedListener scrollListener;
    /** 页面快照更新后，让浮层导航等外层玻璃也重绘，否则它只会停在旧壁纸上。 */
    public static Runnable onCaptured;

    private GlassPageCapture() {}

    /** 找到带 page-root 标记的页面内容容器；导航栏不在这个容器里，会走 latest()。 */
    static View findRoot(View v) {
        View p = v;
        while (p != null) {
            Object tag = p.getTag(R.id.tag_glass_page_root);
            if (tag != null) return p;
            if (!(p.getParent() instanceof View)) return null;
            p = (View) p.getParent();
        }
        return null;
    }

    /** 卡片采样：只接受它自己页面根生成的快照；导航栏等外层玻璃用 latest()。 */
    static GlassBackdrop.Snapshot snapshotFor(View v) {
        View root = findRoot(v);
        if (root == null) return isOverlayView(v) ? overlayLatest() : null;
        return root == currentRoot ? current : null;
    }

    static boolean isNavGlass(View v) { return v != null && isOverlayView(v); }

    private static boolean isOverlayView(View v) {
        View p = v;
        while (p != null) {
            if (p.getTag(R.id.tag_glass_nav_overlay) != null) return true;
            if (!(p.getParent() instanceof View)) return false;
            p = (View) p.getParent();
        }
        return false;
    }

    static GlassBackdrop.Snapshot latest() { return current; }

    /**
     * 弹窗打开前先确保它下面的 Activity 已经有一张页面层快照。
     * 否则弹窗里的玻璃只能退回壁纸，看起来就是一块固定底板，透不出下面的图案。
     */
    static void ensure(Activity a) {
        if (a == null) return;
        try {
            View root = tagged(a.getWindow().getDecorView());
            if (root == null) return;
            if (current == null || currentRoot != root) request(root);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); }
    }

    private static View tagged(View v) {
        if (v == null) return null;
        if (v.getTag(R.id.tag_glass_page_root) != null) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = tagged(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 选中胶囊采样导航栏自己的图标层；没有图标层时才退回壁纸。 */
    static GlassBackdrop.Snapshot navSnapshot() { return navLayer; }

    public static void setNavHost(View v) { navHostRef = v == null ? null : new WeakReference<>(v); }
    public static void setNavGlow(View v) { navGlowRef = v == null ? null : new WeakReference<>(v); }

    static boolean isNavGlow(View v) {
        View p = v;
        while (p != null) {
            if (p.getTag(R.id.tag_glass_nav_glow) != null) return true;
            if (!(p.getParent() instanceof View)) return false;
            p = (View) p.getParent();
        }
        return false;
    }

    /** 浮层导航看到的是「包含真实卡片」的页面；卡片自己看到的是去掉所有玻璃后的页面。 */
    /** 没有 overlay 时回到壁纸，而不是拿内容边缘去 clamp；rail 在页面右侧，采页面会出条带。 */
    static GlassBackdrop.Snapshot overlayLatest() { return overlay; }

    static boolean isCapturing() { return capturing; }

    public static void attach(final View root) {
        if (root == null) return;
        synchronized (attached) {
            if (attached.containsKey(root)) {
                request(root);
                return;
            }
            attached.put(root, Boolean.TRUE);
        }
        /* 不常驻 OnPreDrawListener：它会在 capture 里 invalidate 之后再次触发，
           在 Robolectric / 低端机上形成「拍一帧→重绘→再拍」的循环。
           滚动监听负责在硬件加速的 display list 平移时也重新拍页面；
           拍完后再把所有玻璃卡 invalidate 一次，用户不点击也会刷新。 */
        bindScroll(root);
        request(root);
        startRefreshLoop(root);
    }

    /** 卡片在每次 draw 时登记；页面快照更新后统一 invalidate，避免只等点击。 */
    static void registerGlass(View v) {
        if (v != null) glassViews.put(v, Boolean.TRUE);
    }

    private static void bindScroll(final View root) {
        View old = scrollRootRef == null ? null : scrollRootRef.get();
        if (old != null && old != root && scrollListener != null) {
            try { old.getViewTreeObserver().removeOnScrollChangedListener(scrollListener); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); }
        }
        scrollRootRef = new WeakReference<>(root);
        if (scrollListener == null) {
            scrollListener = new ViewTreeObserver.OnScrollChangedListener() {
                @Override public void onScrollChanged() {
                    View r = scrollRootRef == null ? null : scrollRootRef.get();
                    if (r != null) requestScroll(r);
                }
            };
        }
        try { root.getViewTreeObserver().addOnScrollChangedListener(scrollListener); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); }
    }

    private static void invalidateGlass() {
        for (View v : glassViews.keySet()) {
            if (v != null && v.isAttachedToWindow()) v.postInvalidateOnAnimation();
        }
    }

    /** 从详情/浏览器回到主页时，把实时刷新和页面快照重新指向主页内容。 */
    public static void focus(View root) {
        if (root == null) return;
        scrollRootRef = new WeakReference<>(root);
        bindScroll(root);
        request(root);
        startRefreshLoop(root);
    }

    /** 从详情/浏览器回来时不能复用详情页那一帧：窗口位置和系统栏可能都变了。 */
    public static void resume(View root) {
        if (root == null) return;
        current = null;
        overlay = null;
        navLayer = null;
        currentRoot = null;
        currentSig = 0;
        focus(root);
        root.postOnAnimation(new Runnable() {
            @Override public void run() {
                if (!root.isAttachedToWindow()) return;
                /* 第一帧可能还在应用系统栏 inset，等布局稳定后再拍一次。 */
                current = null;
                overlay = null;
                currentRoot = null;
                currentSig = 0;
                request(root);
            }
        });
    }

    /**
     * 滚动专用入口：按 SCROLL_CAPTURE_GAP_MS 节流，并保留一次尾帧。
     * 手指停下后即使没有新的滚动事件，也会在间隔结束时补拍最后位置。
     */
    static void requestScroll(final View v) {
        if (lowPower || !active || animating || pending || capturingPage) return;
        final View root = findRoot(v);
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) return;
        if (!GlassStyle.on(root.getContext())) return;
        long now = android.os.SystemClock.uptimeMillis();
        long wait = SCROLL_CAPTURE_GAP_MS - (now - lastCaptureAt);
        if (wait > 0) {
            if (scrollCapturePending) return;
            scrollCapturePending = true;
            root.postOnAnimationDelayed(new Runnable() {
                @Override public void run() {
                    scrollCapturePending = false;
                    if (active && !animating && !pending && !capturingPage) request(root);
                }
            }, wait);
            return;
        }
        request(root);
    }

    public static void request(View v) {
        if (lowPower) return;
        if (!active) return;
        final View root = findRoot(v);
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) return;
        /* 精简模式/未启用玻璃时完全不要拍整页，避免白白分配 ARGB 位图和像素数组。 */
        if (!GlassStyle.on(root.getContext())) return;
        if (animating || pending || capturingPage) return;
        long sig = signature(root);
        if (current != null && root == currentRoot && sig == currentSig) {
            /* 页面没变也要保证导航 overlay 存在；首次拖动时 overlay 可能是空的。 */
            if (!overlayNeeded || overlay != null) return;
        }
        pending = true;
        root.postOnAnimation(new Runnable() {
            @Override public void run() {
                pending = false;
                capture(root);
            }
        });
    }

    /** 导航图标/选中态变了才重拍导航层；拖动胶囊本身不需要每帧重拍整条导航。 */
    public static void requestNav() {
        if (!active) return;
        final View navHost = navHostRef == null ? null : navHostRef.get();
        if (navHost == null || navHost.getWidth() <= 0 || navHost.getHeight() <= 0) return;
        if (capturingNav || navPending) return;
        navPending = true;
        navHost.postOnAnimation(new Runnable() {
            @Override public void run() {
                navPending = false;
                captureNavLayer();
            }
        });
    }

    /**
     * 导航图标层：壁纸/页面底 + 导航图标，去掉导航面板与选中胶囊本身。
     * 选中胶囊升到图标上方后，透镜采这一层，图标才会以真实折射出现，而不是被直接盖住。
     */
    private static void captureNavLayer() {
        if (!active) return;
        final View navHost = navHostRef == null ? null : navHostRef.get();
        if (navHost == null) return;
        int w = navHost.getWidth(), h = navHost.getHeight();
        if (w <= 0 || h <= 0) return;
        int[] loc = new int[2];
        navHost.getLocationInWindow(loc);
        Bitmap page = null;
        Drawable oldBg = navHost.getBackground();
        View glow = navGlowRef == null ? null : navGlowRef.get();
        int oldGlow = glow == null ? View.GONE : glow.getVisibility();
        capturingNav = true;
        try {
            page = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(page);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            GlassBackdrop.Snapshot base = railMode ? GlassBackdrop.get()
                    : (overlay != null ? overlay : GlassBackdrop.get());
            Bitmap baseBitmap = base == null ? null : base.bitmap();
            if (baseBitmap != null && !baseBitmap.isRecycled()) {
                if (base == GlassBackdrop.get()) {
                    drawBackdrop(canvas, baseBitmap, loc[0], loc[1], paint, navHost);
                } else {
                    /* overlay 里的壁纸已经按当前 3D 角度画过，不能再转第二次。 */
                    canvas.drawBitmap(baseBitmap, -loc[0], -loc[1], paint);
                }
            }
            navHost.setBackground(null);
            if (glow != null) glow.setVisibility(View.INVISIBLE);
            try {
                canvas.save();
                navHost.draw(canvas);
                canvas.restore();
            } finally {
                navHost.setBackground(oldBg);
                if (glow != null) glow.setVisibility(oldGlow);
            }
            navLayer = GlassBackdrop.fromBitmap(page, loc[0], loc[1], seq++);
            invalidateGlass();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); } finally {
            capturingNav = false;
            if (page != null && !page.isRecycled()) page.recycle();
        }
    }

    private static boolean refreshLoopStarted;

    /**
     * 玻璃页面的低频实时刷新：只有页面真的变了才重拍。
     *
     * 以前固定每 120ms 强制拍一张整屏 ARGB 位图，1080p 屏每张约 10MB，
     * 叠加 overlay/导航层后每秒要分配几十 MB，GC 一抖就是明显卡顿，严重时 ANR。
     * 现在静止时降到 700ms 且走签名比较，只有滚动、翻页、背景 3D 晃动才真正重建快照。
     */
    private static void startRefreshLoop(final View root) {
        /* Robolectric 没有真实帧时钟，持续 postOnAnimation 会让单测排空队列时假死。 */
        if (refreshLoopStarted || !active
                || android.os.Build.FINGERPRINT.contains("robolectric")) return;
        refreshLoopStarted = true;
        /* 用定时器而不是「每一帧都排一次」：每帧都排会让应用永远不进入空闲，
           锁屏前后、页面静止时也一直在跑，这在中等机型上就是白白吃电和卡顿的来源。
           滚动时的刷新由 OnScrollChangedListener 负责，这里只补「静止后变化」的那一份。 */
        root.postDelayed(new Runnable() {
            @Override public void run() {
                if (!active) {
                    refreshLoopStarted = false;
                    return;
                }
                View r = scrollRootRef == null ? null : scrollRootRef.get();
                if (r == null || !r.isAttachedToWindow() || !r.isShown()) {
                    refreshLoopStarted = false;
                    return;
                }
                long now = android.os.SystemClock.uptimeMillis();
                /* 背景 3D 晃动时 220ms 一拍；完全静止时 700ms 一拍，并且不再 force，
                   页面签名没变就直接跳过，避免为空闲页面持续分配整屏位图。 */
                long gap = heavyPage(r) ? 1500 : (GlassParallax.isMoving() ? 400 : 900);
                if (!animating && now - lastCaptureAt >= gap) capture(r, false);
                r.postDelayed(this, 300L);
            }
        }, 300L);
    }

    /**
     * 页面是不是「重页面」：管理层这种几百上千个控件的长页面，
     * 每拍一次都要把整屏重画一遍，再叠加 overlay 就是两三遍。
     * 重页面降频到 1.5 秒一拍，并且不再拼 overlay 层，先把卡顿压下去。
     */
    private static final WeakHashMap<View, long[]> HEAVY = new WeakHashMap<View, long[]>();

    /** 当前可视区高度（只算窗口被子层占掉的那部分）与页面顶在窗口里的 y。 */
    private static int[] viewportBox(View root) {
        int vh = 1080, sy = 0;
        try {
            android.util.DisplayMetrics dm = root.getResources().getDisplayMetrics();
            vh = dm.heightPixels;
            int[] tmp = new int[2];
            root.getLocationInWindow(tmp);
            sy = tmp[1];
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); }
        if (vh <= 0) vh = 1080;
        return new int[]{vh, sy};
    }

    private static boolean heavyPage(View root) {
        long now = android.os.SystemClock.uptimeMillis();
        long[] memo = HEAVY.get(root);
        if (memo != null && now - memo[0] < 5000L) return memo[1] == 1L;
        int n = nodes(root, 900);
        long[] put = new long[]{now, n >= 600 ? 1L : 0L};
        HEAVY.put(root, put);
        return put[1] == 1L;
    }

    private static int nodes(View v, int cap) {
        int n = 1;
        if (!(v instanceof ViewGroup)) return n;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount() && n < cap; i++) n += nodes(g.getChildAt(i), cap - n);
        return n;
    }

    private static long signature(View root) {
        long sig = 1469598103934665603L;
        sig = mix(sig, root.getWidth());
        sig = mix(sig, root.getHeight());
        /* 同一个页面根也可能因为系统栏/窗口 inset 整体上下移动；位置变了必须重拍，
           否则旧快照的 originY 会让玻璃里的背景整体偏上/偏下。 */
        int[] rootLoc = new int[2];
        root.getLocationInWindow(rootLoc);
        sig = mix(sig, rootLoc[0]);
        sig = mix(sig, rootLoc[1]);
        if (!(root instanceof ViewGroup)) return sig;
        ViewGroup g = (ViewGroup) root;
        sig = mix(sig, g.getChildCount());
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            sig = mix(sig, c.hashCode());
            sig = mix(sig, Float.floatToIntBits(c.getTranslationX()));
            sig = mix(sig, Float.floatToIntBits(c.getTranslationY()));
        }
        sig = scrollSignature(root, sig);
        return sig;
    }

    private static long scrollSignature(View v, long sig) {
        /* 回弹/下拉时内容只改 translationY，不产生 scrollY 变化；签名必须带上位移，
           否则到顶/到底后继续拖，captureBase 会认为页面没变而直接跳过。 */
        sig = mix(sig, Float.floatToIntBits(v.getTranslationY()));
        sig = mix(sig, Float.floatToIntBits(v.getTranslationX()));
        if (v instanceof ScrollView) {
            ScrollView s = (ScrollView) v;
            sig = mix(sig, s.getScrollY());
        } else if (v instanceof AbsListView) {
            AbsListView l = (AbsListView) v;
            sig = mix(sig, l.getFirstVisiblePosition());
            sig = mix(sig, l.getLastVisiblePosition());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) sig = scrollSignature(g.getChildAt(i), sig);
        }
        return sig;
    }

    private static long mix(long h, int v) {
        h ^= v;
        h *= 1099511628211L;
        return h;
    }

    private static void capture(View root) { capture(root, false); }

    private static void capture(View root, boolean force) {
        if (!active || animating || capturingPage) return;
        capturingPage = true;
        try {
            boolean changed = captureBase(root, force);
            /* overlay 和导航层都只是 base 的派生快照：base 没变就没必要再画两遍整页。 */
            if (!changed && !force) return;
            int quality = GlassQuality.get(root.getContext());
            if (overlayNeeded && quality != GlassQuality.SMOOTH && !heavyPage(root)) {
                /* overlay 要再画一遍整页和卡片，是最贵的一步。
                   标准档每四帧同步一次，极致档每两帧；导航仍然实时，但竖屏滚动不会双份卡顿。 */
                if (quality >= GlassQuality.ULTRA || (overlayFrame++ % 4 == 0)) {
                    captureOverlay(root);
                }
            }
            /* 竖屏底部导航浮在页面上：页面层更新后同步重拍导航图标层，
               这样导航玻璃折射的也是正在滚动/变化的真实页面，而不是一张旧图。 */
            if (!railMode) captureNavLayer();
            lastCaptureAt = android.os.SystemClock.uptimeMillis();
        } finally {
            capturingPage = false;
        }
    }

    /** 页面卡片采样层：玻璃卡整棵子树隐藏，只留下它们下面真实的文字/图标。 */
    private static boolean captureBase(View root, boolean force) {
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return false;
        int[] loc = new int[2];
        root.getLocationInWindow(loc);
        long sig = signature(root);
        if (!force && root == currentRoot && sig == currentSig && current != null) return false;

        Bitmap page = null;
        boolean changed = false;
        /*
         * 只拍「看得见的那一段」，不再把整页调成一张位图。
         *
         * 以前这里按 root 的完整高度建位图，而快照要留四层像素（原图 + 1/2 + 1/4 + 1/8）。
         * 管理层那种长页面高几百上千 dp，一页拍下来就是几百兆的 int 数组：一分配就 OOM，
         * 分配前后反复 GC，主线程被按住几秒——「点开管理层，过一会就无响应、最后停止运行」就出在这。
         * 现在高度封顶到屏幕的两倍（像素数另有硬上限），窗口跟着当前可视区滑动，玻璃照样折射真实内容。
         */
        int[] win = viewportBox(root);
        int vh = win[0], screenY = win[1];
        int maxH = Math.max(vh * 2, vh + 1);
        int capH = h;
        if (capH > maxH) {
            int visTop = Math.max(0, -loc[1]);
            int top = Math.max(0, Math.min(visTop - (maxH - vh) / 2, h - maxH));
            capH = maxH;
            _windowTop = top;
        } else {
            _windowTop = 0;
        }
        /* 像素硬上限：约 3.6M 像素，避免高分辨率机型一张快照就几十兆 */
        long maxPixels = 3600000L;
        if ((long) w * capH > maxPixels) capH = (int) Math.max(vh, maxPixels / Math.max(1, w));
        if (capH < 1) capH = 1;
        final int clipTop = _windowTop;
        try {
            page = Bitmap.createBitmap(w, capH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(page);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.translate(0, -clipTop);

            /* 先铺当前壁纸，页面本身是透明的；这样卡片折射的是「壁纸 + 真实页面内容」。 */
            GlassBackdrop.Snapshot wall = GlassBackdrop.get();
            Bitmap wallBitmap = wall == null ? null : wall.bitmap();
            if (wallBitmap != null && !wallBitmap.isRecycled()) {
                drawBackdrop(canvas, wallBitmap, loc[0], loc[1] + clipTop, paint, root);
            }

            List<View> hidden = new ArrayList<>();
            List<Integer> oldVisibility = new ArrayList<>();
            hideGlass(root, hidden, oldVisibility);
            try {
                canvas.save();
                root.draw(canvas);
                canvas.restore();
            } finally {
                for (int i = 0; i < hidden.size(); i++) {
                    View v = hidden.get(i);
                    if (v != null) v.setVisibility(oldVisibility.get(i));
                }
            }

            GlassBackdrop.Snapshot snapshot = GlassBackdrop.fromBitmap(page, loc[0], loc[1] + clipTop, seq++);
            if (snapshot != null) {
                current = snapshot;
                currentRoot = root;
                currentSig = sig;
                changed = true;
                /* 不再 invalidate 整页：那会把页面容器和所有卡片一起重录，
                   滚动时特别重，也容易留下旧帧；只刷新登记过的玻璃卡。 */
                invalidateGlass();
                Runnable cb = onCaptured;
                if (cb != null) cb.run();
            }
        } catch (Throwable ignored) {
            /* 页面正在测量/回收时跳过这一帧，下一帧再拍，不让一次失败把玻璃卡死。 */
        } finally {
            if (page != null && !page.isRecycled()) page.recycle();
        }
        return changed;
    }

    /** 导航浮层采样层：真实绘制页面（包括卡片文字和卡片本身），但玻璃只画壁纸底，避免递归。 */
    private static void captureOverlay(View root) {
        if (!active) return;
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        int[] loc = new int[2];
        root.getLocationInWindow(loc);
        Bitmap page = null;
        try {
            /* 同样只拍可视窗口那一段：整页高度建位图在长页面上会直接 OOM */
            int[] win = viewportBox(root);
            int vh = win[0];
            int maxH = Math.max(vh * 2, vh + 1);
            int capH = h;
            int clipTop = 0;
            if (capH > maxH) {
                int visTop = Math.max(0, -loc[1]);
                clipTop = Math.max(0, Math.min(visTop - (maxH - vh) / 2, h - maxH));
                capH = maxH;
            }
            long maxPixels = 3600000L;
            if ((long) w * capH > maxPixels) capH = (int) Math.max(vh, maxPixels / Math.max(1, w));
            if (capH < 1) capH = 1;
            page = Bitmap.createBitmap(w, capH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(page);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.translate(0, -clipTop);
            GlassBackdrop.Snapshot wall = GlassBackdrop.get();
            Bitmap wallBitmap = wall == null ? null : wall.bitmap();
            if (wallBitmap != null && !wallBitmap.isRecycled()) {
                drawBackdrop(canvas, wallBitmap, loc[0], loc[1] + clipTop, paint, root);
            }
            capturing = true;
            try {
                canvas.save();
                root.draw(canvas);
                canvas.restore();
            } finally {
                capturing = false;
            }
            GlassBackdrop.Snapshot oldOverlay = overlay;
            overlay = GlassBackdrop.fromBitmap(page, loc[0], loc[1] + clipTop, seq++);
            if (oldOverlay != overlay) invalidateGlass();
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); } finally {
            capturing = false;
            if (page != null && !page.isRecycled()) page.recycle();
        }
    }

    public static void setOverlayNeeded(boolean needed) { overlayNeeded = needed; }

    /** 横屏侧边栏：浮层下面就是壁纸，不采页面层，避免把内容层复制进竖向导航。 */
    public static void setRailMode(boolean rail) { railMode = rail; }
    static boolean isRailMode() { return railMode; }

    /** 前后台切换：退到后台立即停止页面/导航快照，回前台再恢复。 */
    public static void setActive(boolean v) {
        active = v;
        if (!v) {
            pending = false;
            navPending = false;
        } else {
            View r = scrollRootRef == null ? null : scrollRootRef.get();
            if (r != null && r.isAttachedToWindow()) {
                refreshLoopStarted = false;
                request(r);
                startRefreshLoop(r);
            }
        }
    }

    static boolean isActive() { return active; }

    /**
     * 二级页面的统一采集生命周期。以前只有 MainActivity 会 setActive(true)，
     * 从主页进入详情/下载/链接体检时，主页 onPause 先把 active 置 false，二级页又没人打开，
     * 结果二级页只拿到上一页的旧快照或壁纸，和主页完全是两套采集。
     */
    public static void resumePage(Activity a, View root) {
        if (a == null || root == null || !GlassStyle.on(a)) {
            setActive(false);
            return;
        }
        setActive(true);
        /* 二级页自己的壁纸尺寸可能被更深的透明 Activity 改过，先按当前页重建壁纸底。 */
        try { GlassWallpaperView.resync(a); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassPageCapture"); }
        resume(root);
    }

    /** 翻页动画期间冻结页面层：玻璃只显示固定的屏幕壁纸，不再把动画中的复制页带着走。 */
    public static void setAnimating(boolean v) {
        animating = v;
        if (!v) invalidateGlass();
    }
    static boolean isAnimating() { return animating; }

    /** 截图/测试用：不等下一帧，立刻拍一张当前页面。 */
    public static void captureNow(View root) { if (root != null) capture(root); }

    private static long lastParallaxAt;

    /**
     * 背景 3D 每变化一点就立刻重拍页面层，而不是只等低频刷新。
     * 玻璃卡里的壁纸/文字快照必须和真实背景同一角度，否则看起来仍是平面贴图。
     */
    static void requestParallax() {
        if (!active) return;
        View r = scrollRootRef == null ? null : scrollRootRef.get();
        if (r == null || !r.isAttachedToWindow() || r.getWidth() <= 0) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastParallaxAt < PARALLAX_CAPTURE_GAP_MS) return;
        lastParallaxAt = now;
        /* 先让所有玻璃按新角度重画（卡片内采样偏移即时生效），再重拍页面层。 */
        invalidateGlass();
        final View root = r;
        root.postOnAnimation(new Runnable() {
            @Override public void run() {
                if (!animating) capture(root, true);
            }
        });
    }

    /** 壁纸换了以后，页面层快照里的壁纸底也过期了，下一帧重拍。 */
    static void clear() {
        current = null;
        overlay = null;
        navLayer = null;
        currentRoot = null;
        currentSig = 0;
    }
    private static volatile boolean overlayNeeded = true;
    private static volatile boolean railMode;
    private static volatile boolean animating;
    /** 低功耗：帧时间跟不上时不再拍页面快照，玻璃退回「只用壁纸/底色」，卡片不再逐张重新合成。 */
    /** 本次快照窗口在页面坐标系里的顶端（0 表示没有裁，整页都在窗口里）。 */
    private static int _windowTop;
    private static volatile boolean lowPower;
    static void setLowPower(boolean v) {
        lowPower = v;
        if (v) {
            current = null;
            overlay = null;
            currentRoot = null;
            currentSig = 0;
        }
    }

    private static volatile boolean active = true;
    private static int overlayFrame;

    /**
     * 壁纸底必须和真实背景层一起按 3D 角度变换，玻璃页面/导航采到的才是
     * 「正在晃动的那张壁纸」，而不是一张固定的平面图。
     */
    private static void drawBackdrop(Canvas canvas, Bitmap wall, int ox, int oy,
                                     Paint paint, View anchor) {
        if (wall == null || wall.isRecycled()) return;
        float density = anchor == null ? 1f
                : anchor.getResources().getDisplayMetrics().density;
        Matrix m = GlassParallax.wallpaperMatrix(wall.getWidth(), wall.getHeight(), density);
        m.postTranslate(-ox, -oy);
        canvas.drawBitmap(wall, m, paint);
    }

    private static void hideGlass(View v, List<View> hidden, List<Integer> oldVisibility) {
        Drawable bg = v.getBackground();
        if (bg instanceof GlassOpticsDrawable && v.getVisibility() != View.GONE) {
            hidden.add(v);
            oldVisibility.add(v.getVisibility());
            v.setVisibility(View.INVISIBLE);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) hideGlass(g.getChildAt(i), hidden, oldVisibility);
        }
    }
}
