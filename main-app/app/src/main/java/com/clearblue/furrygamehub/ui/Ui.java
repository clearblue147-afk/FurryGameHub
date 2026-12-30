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

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 纯 framework 的 UI 构造工具（8dp 基准网格、圆角、ripple、最大内容宽度）。 */
public final class Ui {

    /** 全局字号缩放：由外壳按当前排版比例设置，平板 / 折叠屏下字号略放大。 */
    private static float SCALE = 1f;

    private Ui() {
    }

    /* 粗体字型只建一次：一页里有几十个粗体标题，每次都 Typeface.create 会白建一堆同款对象。 */
    private static android.graphics.Typeface BOLD_SANS, BOLD_SERIF;

    public static void setScale(float scale) {
        SCALE = (scale <= 0f) ? 1f : scale;
    }



    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static TextView tv(Context c, CharSequence s, float sp, int color) {
        return tv(c, s, sp, color, false);
    }

    public static TextView tv(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp * SCALE);
        t.setTextColor(color);
        if (bold) {
            /* 新春风格标题用系统宋体，正文保持无衬线，避免全篇发闷。 */
            if (SpringStyle.on(c)) {
                if (BOLD_SERIF == null) BOLD_SERIF = Typeface.create("serif", Typeface.BOLD);
                t.setTypeface(BOLD_SERIF);
            } else {
                if (BOLD_SANS == null) BOLD_SANS = Typeface.create(Typeface.DEFAULT, Typeface.BOLD);
                t.setTypeface(BOLD_SANS);
            }
        }
        return t;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /**
     * 提交类控件防连点。
     *
     * 留言每处只有 2 条额度、注册/发布都会写云端：手指重一点、或网络慢以为没点上再点一次，
     * 就会白白吃掉一次额度、甚至重复发布。这里点一次先把控件置灰，900ms 后自动恢复。
     * 只作用于「这一下」，不影响同页面别的按钮。
     */
    /** 已在排队重建的页面，防止一次转屏连撞两次 onConfigurationChanged 时重建两遍。 */
    private static final java.util.WeakHashMap<android.app.Activity, Boolean> CFG_REBUILD =
            new java.util.WeakHashMap<android.app.Activity, Boolean>();

    /**
     * 转屏 / 改字号 / 切深浅色后的整页重算。
     *
     * 这些 Activity 在清单里声明了 configChanges，系统**不会**自己重建，
     * 于是页面还是竖屏时算出来的那套宽度：横过来之后内容被拉扁、搜索框被挤成一条、
     * 按钮挤在一起。这里主动重建一次，让页面按新窗口重新量。延后 120ms 是为了
     * 等窗口尺寸回调走完，否则重建时拿到的还是旧宽度。
     */
    public static void rebuildOnConfigChange(final android.app.Activity a) {
        if (a == null || a.isFinishing()) return;
        if (CFG_REBUILD.containsKey(a)) return;
        CFG_REBUILD.put(a, Boolean.TRUE);
        android.view.View root = a.getWindow() != null ? a.getWindow().getDecorView() : null;
        if (root == null) { CFG_REBUILD.remove(a); return; }
        root.postDelayed(new Runnable() {
            @Override public void run() {
                CFG_REBUILD.remove(a);
                if (a.isFinishing() || a.isDestroyed()) return;
                try {
                    a.recreate();
                } catch (Throwable t) {
                    com.clearblue.furrygamehub.core.Err.silent(t, "Ui.cfgRebuild");
                }
            }
        }, 120L);
    }

    /** 把任意点击监听包一层防连点，写法只需把 `new View.OnClickListener(){…}` 换成 `Ui.onceTap(new …{…})`。 */
    public static View.OnClickListener onceTap(final View.OnClickListener inner) {
        return new View.OnClickListener() {
            @Override public void onClick(final View v) {
                once(v, new Runnable() {
                    @Override public void run() { inner.onClick(v); }
                });
            }
        };
    }

    public static void once(final View v, final Runnable r) {
        if (v == null || r == null) return;
        if (!v.isEnabled()) return;
        v.setEnabled(false);
        final float was = v.getAlpha();
        v.setAlpha(0.5f);
        try {
            r.run();
        } catch (Throwable t) {
            com.clearblue.furrygamehub.core.Err.silent(t, "Ui.once");
        }
        v.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    v.setEnabled(true);
                    v.setAlpha(was);
                } catch (Throwable t) {
                    com.clearblue.furrygamehub.core.Err.silent(t, "Ui.once-restore");
                }
            }
        }, 900L);
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static GradientDrawable bg(Context c, int color, float radiusDp) {
        if (SpringStyle.on(c)) {
            return SpringStyle.fill(c, color, radiusDp);
        }
        if (GlassStyle.shouldGlass(c, color, radiusDp)) {
            return GlassStyle.fill(c, color, radiusDp);
        }
        /* 半透明中性面（浅色 7% 黑、白色 12% 这类调用方写死的色）也要跟着明暗走，
           否则深色玻璃下会留下一块固定的浅色框。 */
        GradientDrawable adaptive = GlassStyle.adaptive(c, color, radiusDp);
        if (adaptive != null) return adaptive;
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable bgStroke(Context c, int color, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable d = bg(c, color, radiusDp);
        if (SpringStyle.on(c)) {
            d.setStroke(Math.max(1, dp(c, Math.max(0.8f, strokeDp))),
                    SpringStyle.goldSoft(c));
        } else if (GlassStyle.shouldGlass(c, color, radiusDp)) {
            d.setStroke(Math.max(1, dp(c, 1)),
                    GlassStyle.dark(c) ? 0x42FFFFFF : 0x8CFFFFFF);
        } else {
            d.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        }
        return d;
    }

    public static Drawable ripple(Context c, Drawable content, int rippleColor) {
        /* 必须给 mask：没有 mask 的 ripple 是无边界的，会从触点一直扩到整块最远角，冒出一个大圆 */
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(c, 10));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    /**
     * 按压底色：按下去才浮出一层浅色，松手立刻消失，形状是跟着控件走的圆角块，不会扩成大圆。
     * 适合纯文字行这种「平时没有底色」的条目。
     */
    public static Drawable pressTint(Context c, float radiusDp, int tint) {
        int r = dp(c, radiusDp);
        /* 玻璃面板本身是半透明的，12% 的按压色压在壁纸上几乎看不出来；
           这里只在玻璃下把透明度提到「按下去有反应」的档位，颜色不变。 */
        if (GlassStyle.on(c)) {
            int a = (tint >>> 24) & 0xFF;
            int want = GlassStyle.dark(c) ? 0x33 : 0x1F;
            if (a < want) tint = (want << 24) | (tint & 0x00FFFFFF);
        }
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0x00000000);
        normal.setCornerRadius(r);
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(tint);
        pressed.setCornerRadius(r);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sl.addState(new int[0], normal);
        return sl;
    }

    /**
     * 淡色 tint 底（卡片里的小胶囊、开关的「已开」底色）。
     *
     * 页面里这类块长期写着「薄荷绿 + 某个透明度」两个字面值，薄荷主题下没问题，
     * 一换到新春就变成宣纸上的一块薄荷绿、换到玻璃又是白底上的一块绿。
     * 这里只换色相不换透明度：新春给金色、玻璃给白色，薄荷原样不动。
     */
    public static int tint(Context c, int mintArgb) {
        int a = (mintArgb >>> 24) & 0xFF;
        /* 只接管半透明淡块：实色块（警示红、主色底）是语义色，不能改 */
        if (a == 0 || a > 0xE0) return mintArgb;
        if (SpringStyle.on(c)) return (a << 24) | 0xA97832;
        if (GlassStyle.on(c)) return (a << 24) | 0xFFFFFF;
        return mintArgb;
    }

    /** 颜色混合：t=0 保持原色，t=1 变成 toward。用于按压态变深/变亮。 */
    public static int mix(int color, int toward, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int a = (int) (((color >>> 24) & 0xFF) * (1 - k) + ((toward >>> 24) & 0xFF) * k);
        int r = (int) (((color >> 16) & 0xFF) * (1 - k) + ((toward >> 16) & 0xFF) * k);
        int g = (int) (((color >> 8) & 0xFF) * (1 - k) + ((toward >> 8) & 0xFF) * k);
        int b = (int) ((color & 0xFF) * (1 - k) + (toward & 0xFF) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * 按压变色的圆角底：平时 normal，按下去 pressed，松手立刻回来。
     * 按键、整行、胶囊片都用它，不再靠系统涟漪猜颜色。
     */
    public static Drawable stateBg(Context c, int normal, int pressed, float radiusDp) {
        GradientDrawable n = bg(c, normal, radiusDp);
        GradientDrawable pr = bg(c, pressed, radiusDp);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, pr);
        sl.addState(new int[]{android.R.attr.state_enabled}, n);
        sl.addState(new int[0], n);
        return sl;
    }

    /** 按压态圆角底：自动按当前主题算「压下去」的颜色（深色主题变亮，浅色主题变深）。 */
    public static Drawable pressable(Context c, Palette p, int base, float radiusDp) {
        boolean dark = p != null && p.dark;
        int pressed = mix(base, dark ? 0xFFFFFFFF : 0xFF000000, 0.14f);
        return stateBg(c, base, pressed, radiusDp);
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    public static void lp(View v, int w, int h) {
        v.setLayoutParams(new LinearLayout.LayoutParams(w, h));
    }

    public static void lp(View v, int w, int h, float weight) {
        v.setLayoutParams(new LinearLayout.LayoutParams(w, h, weight));
    }

    public static View spacer(Context c, float hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, hDp)));
        return v;
    }

    public static View hspacer(Context c, float wDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, wDp), 1));
        return v;
    }

    public static View divider(Context c, Palette p) {
        View v = new View(c);
        v.setBackgroundColor(p.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    /**
     * 图标资源 id 缓存：13k 条应用库滚动时，getIdentifier 的字符串查表是明显热点。
     * 资源 id 在进程内稳定，按资源名缓存即可；未命中才查询一次。
     */
    private static final java.util.HashMap<String, Integer> DRAWABLE_IDS =
            new java.util.HashMap<String, Integer>();

    /** 打包进 assets/icons 的 20×20 图标用小图缓存，避免每次绑定都解码。 */
    /** 图标缓存按字节算（16 MB）。按「420 条」算的话，一条 200 KB 的大图就能吃掉八成预算。 */
    private static final android.util.LruCache<String, android.graphics.Bitmap> ICON_CACHE =
            new android.util.LruCache<String, android.graphics.Bitmap>(16 * 1024 * 1024) {
                @Override protected int sizeOf(String k, android.graphics.Bitmap b) {
                    return b == null ? 0 : b.getByteCount();
                }
            };

    /** 列表里的图标最大只画到 50dp，3 倍屏也就 150px；按 160px 取样，RGB_565 再省一半内存。 */
    private static android.graphics.BitmapFactory.Options iconOpts() {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
        o.inDither = false;
        return o;
    }

    /** 先从流里量尺寸再按 2 的幂降采样；解不出来返回 null，交给占位图。 */
    private static android.graphics.Bitmap decodeIcon(byte[] data) {
        try {
            android.graphics.BitmapFactory.Options b = new android.graphics.BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, b);
            int scale = 1;
            int longSide = Math.max(b.outWidth, b.outHeight);
            while (longSide / (scale * 2) >= 160) scale *= 2;
            android.graphics.BitmapFactory.Options o = iconOpts();
            o.inSampleSize = scale;
            return android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, o);
        } catch (Throwable t) {
            return null;
        }
    }

    private static android.graphics.Bitmap decodeIcon(java.io.InputStream in) {
        try {
            /* 资源流不能 seek，先整段读进内存再量尺寸；图标本来就小，多占的这点远小于整张解码 */
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return decodeIcon(bo.toByteArray());
        } catch (Throwable t) {
            return null;
        }
    }

    /** 统一入口：资源名直接换资源；@d:id 走库内图标 BLOB；@a:file 走旧 assets 图标。 */
    public static void icon(android.widget.ImageView v, String key) {
        if (v == null) return;
        if (key != null && key.startsWith("@d:")) {
            long id;
            try { id = Long.parseLong(key.substring(3)); } catch (Throwable t) { id = -1; }
            android.graphics.Bitmap bmp = ICON_CACHE.get(key);
            if (bmp == null && id > 0) {
                try {
                    byte[] data = AppDb.get(v.getContext()).iconData(id);
                    if (data != null && data.length > 0) bmp = decodeIcon(data);
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Ui"); }
                if (bmp != null) ICON_CACHE.put(key, bmp);
            }
            if (bmp != null) {
                v.setImageBitmap(bmp);
                return;
            }
            v.setImageResource(R.drawable.ic_generic_50);
            return;
        }
        if (key != null && key.startsWith("@a:")) {
            String file = key.substring(3);
            android.graphics.Bitmap bmp = ICON_CACHE.get(file);
            if (bmp == null) {
                try {
                    java.io.InputStream is = v.getContext().getAssets().open("icons/" + file);
                    bmp = decodeIcon(is);
                    is.close();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "Ui"); }
                if (bmp != null) ICON_CACHE.put(file, bmp);
            }
            if (bmp != null) {
                v.setImageBitmap(bmp);
                return;
            }
            v.setImageResource(R.drawable.ic_generic_50);
            return;
        }
        v.setImageResource(drawable(v.getContext(), key));
    }

    public static int drawable(Context c, String name) {
        if (name == null || name.length() == 0) return R.drawable.ic_generic_50;
        synchronized (DRAWABLE_IDS) {
            Integer cached = DRAWABLE_IDS.get(name);
            if (cached != null) return cached;
            int id = c.getResources().getIdentifier(name, "drawable", c.getPackageName());
            if (id == 0) id = R.drawable.ic_generic_50;
            DRAWABLE_IDS.put(name, id);
            return id;
        }
    }

    /**
     * 整行可点区域：叠加 ripple 并按需补一层抬升底色。
     * 控件若已有底色（例如分类片的选中色）则保留该底色，不再覆盖成通用底色——
     * 否则选中片上「浅色字 + 被覆盖成浅色底」会看不见文字。已是 ripple 的不重复叠加。
     */
    public static void clickable(Context c, View v, Palette p, float radiusDp) {
        Drawable base = v.getBackground();
        if (SpringStyle.on(c)) {
            /* 新春不用薄荷的水面涟漪：按下去是宣纸上压一层金色，松手立刻回原样。
               这里原来直接走薄荷分支，深色宣纸上会冒出一个绿色涟漪。 */
            if (base instanceof android.graphics.drawable.StateListDrawable) return;
            if (base instanceof RippleDrawable) base = null;
            if (base == null) base = bg(c, p.raised(), radiusDp);
            android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
            sl.addState(new int[]{android.R.attr.state_pressed},
                    SpringStyle.fill(c, SpringStyle.dark(c) ? 0x33241F18 : 0x22A97832, radiusDp));
            sl.addState(new int[0], base);
            v.setBackground(sl);
            v.setClickable(true);
            v.setFocusable(true);
            return;
        }
        if (GlassStyle.on(c)) {
            /* 液态玻璃不使用水面涟漪：按下去是轻微缩小 + 提亮，松手用 iOS 弹性回位。 */
            if (base instanceof RippleDrawable) base = null;
            if (base == null) base = GlassStyle.row(c, p.primary);
            v.setBackground(base);
            v.setClickable(true);
            v.setFocusable(true);
            glassPress(c, v);
            return;
        }
        if (base instanceof RippleDrawable) return;
        if (base == null) base = bg(c, p.raised(), radiusDp);
        v.setBackground(ripple(c, base, p.dark ? 0x33FFFFFF : 0x3316B98C));
        v.setClickable(true);
        v.setFocusable(true);
    }

    /** iOS 式按压：轻微缩小 + 跟手高光 + 朝手指方向让一点；松手弹回原位。 */
    public static void glassPress(Context c, View v) {
        if (!GlassStyle.on(c)) return;
        GlassTouch.install(v);
    }

    /** 列表行的底色：不把行标记为可点，点击交给列表自身处理（否则列表吸不到点击）。 */
    public static void rowSurface(Context c, View v, Palette p, float radiusDp) {
        v.setBackground(bg(c, p.surface, radiusDp));
    }

    /** 列表自身的按压涟漪：作为列表 selector 使用，不改变每一行的底色。 */
    public static Drawable pressRipple(Context c, Palette p, float radiusDp) {
        if (SpringStyle.on(c)) {
            /* 新春：宣纸色的透明底，按下去压一层金；不再出现薄荷绿涟漪 */
            GradientDrawable normal = bg(c, 0x00000000, radiusDp);
            android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
            sl.addState(new int[]{android.R.attr.state_pressed},
                    SpringStyle.fill(c, SpringStyle.dark(c) ? 0x33241F18 : 0x22A97832, radiusDp));
            sl.addState(new int[0], normal);
            return sl;
        }
        if (GlassStyle.on(c)) {
            /* 玻璃不用涟漪：按压反馈由 GlassTouch 的缩小 + 提亮负责，这里给一层透明底兜住行。 */
            GradientDrawable clear = bg(c, 0x00000000, radiusDp);
            return clear;
        }
        return ripple(c, bg(c, 0x00000000, radiusDp), p.dark ? 0x33FFFFFF : 0x3316B98C);
    }

    /** 卡片底：液态玻璃 / 新春（金边）/ 普通主题三档统一，页面不必各写一遍。 */
    public static Drawable panelBg(Context c, Palette p, float radiusDp) {
        if (GlassStyle.on(c)) return GlassStyle.panel(c, radiusDp);
        if (SpringStyle.on(c)) return SpringStyle.panel(c, radiusDp);
        return bg(c, p.surface, radiusDp);
    }

    public static ScrollView scroll(Context c) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        return s;
    }

    /** 列表行：图标(可选) + 标题 + 副信息，高度按内容自适应但不小于 72dp。 */
    public static int rowMinHeight(Context c, boolean twoLine) {
        return dp(c, twoLine ? 76 : 60);
    }
}