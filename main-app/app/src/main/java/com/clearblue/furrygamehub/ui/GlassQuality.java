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
import android.content.SharedPreferences;

/** 液态玻璃画质档位：流畅 / 标准 / 极致 / 实验级。只影响玻璃材质，不改薄荷。 */
public final class GlassQuality {
    public static final int SMOOTH = 0;
    public static final int STANDARD = 1;
    public static final int ULTRA = 2;
    /** 第四档：实验级，给愿意用性能换更强折射的机器。 */
    public static final int EXPERIMENTAL = 3;
    private static final String PREF = "glass_quality";

    private GlassQuality() {}

    public static int get(Context c) {
        int def = STANDARD;
        try {
            android.app.ActivityManager am = (android.app.ActivityManager)
                    c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null && am.isLowRamDevice()) def = SMOOTH;
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassQuality"); }
        int v = c.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).getInt(PREF, def);
        return Math.max(SMOOTH, Math.min(EXPERIMENTAL, v));
    }

    /** 运行时自动降档（不写进设置）：0 正常，1/2 逐级降低合成精度。 */
    private static volatile int autoDrop;

    public static void autoDrop(int n) {
        autoDrop = Math.max(0, Math.min(3, n));
        EFF_AT = 0L;      /* 档位变了，缓存立刻作废 */
    }

    /**
     * 真正画的时候用的档位：用户选的档位减去自动退让。
     *
     * 这个值被玻璃光泽、流光、透镜每帧/每节拍读，而 {@link #get} 每次都要读 SharedPreferences
     * 并问一次 ActivityManager——一秒十几次纯属白烧主线程。这里缓 2 秒，
     * 用户改档（{@link #set}）与自动降档（{@link #autoDrop}）都会立刻把缓存打掉。
     */
    public static int effective(Context c) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - EFF_AT < 2000L) return EFF_VAL;
        int v = Math.max(SMOOTH, get(c) - autoDrop);
        EFF_VAL = v;
        EFF_AT = now;
        return v;
    }

    private static long EFF_AT;
    private static int EFF_VAL = STANDARD;

    /** 当前是否被自动降过档（设置页要如实显示，不能骗人说还是原档）。 */
    public static int dropped() { return autoDrop; }

    public static void set(Context c, int v) {
        /* 用户手动改档＝重新给了性能预算，自动退让全部清零 */
        try { Perf.reset(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "GlassQuality"); }
        SharedPreferences.Editor e = c.getSharedPreferences("fgh_state", Context.MODE_PRIVATE).edit();
        e.putInt(PREF, Math.max(SMOOTH, Math.min(EXPERIMENTAL, v))).apply();
        EFF_AT = 0L;
    }

    public static String label(Context c) {
        int lang = LocaleHelper.langIndex(c);
        /* 显示「实际在跑的档」：系统自动降档之后，设置页还写着「极致」就是在骗人 */
        int v = effective(c);
        String base = lang == 2 ? (v == SMOOTH ? "Smooth" : v == ULTRA ? "Ultra" : v == EXPERIMENTAL ? "Experimental" : "Standard")
                : lang == 1 ? (v == SMOOTH ? "流暢" : v == ULTRA ? "極致" : v == EXPERIMENTAL ? "實驗級" : "標準")
                : (v == SMOOTH ? "流畅" : v == ULTRA ? "极致" : v == EXPERIMENTAL ? "实验级" : "标准");
        if (autoDrop <= 0) return base;
        return base + (lang == 2 ? " (auto-lowered)" : lang == 1 ? "（自動降級）" : "（自动降级）");
    }

    public static String[] labels(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (lang == 2) return new String[]{"Smooth", "Standard", "Ultra", "Experimental"};
        if (lang == 1) return new String[]{"流暢", "標準", "極致", "實驗級"};
        return new String[]{"流畅", "标准", "极致", "实验级"};
    }

    public static String[] details(Context c) {
        int lang = LocaleHelper.langIndex(c);
        if (lang == 2) return new String[]{
                "Lower glass sampling cost; always real-time, for older phones.",
                "Current balance of detail and smoothness.",
                "Full-resolution glass sampling and stronger lens; best look, more GPU/CPU.",
                "Experimental: every frame at full resolution with an extra-strong lens and live nav/page layers. Highest quality, highest battery and heat; use only on a fast phone."
        };
        if (lang == 1) return new String[]{
                "降低玻璃取樣成本，仍保持即時渲染，適合舊機。",
                "目前這版的細節與流暢度平衡。",
                "全解析度玻璃取樣、更強透鏡，視覺最好但更吃效能。",
                "實驗級：每幀全解析度、再加強透鏡與導航/頁面實時層；畫質最高，也最耗電發熱，只建議高性能機開啟。"
        };
        return new String[]{
                "降低玻璃采样成本，仍保持实时渲染，适合旧机。",
                "现在这版的细节与流畅度平衡。",
                "全分辨率玻璃采样、更强透镜，视觉最好但更吃性能。",
                "实验级：每帧全分辨率、再加强透镜与导航/页面实时层；画质最高，也最耗电发热，只建议高性能机开启。"
        };
    }
}
