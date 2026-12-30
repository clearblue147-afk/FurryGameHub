package com.clearblue.furrygamehub.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.util.Base64;

import java.util.Locale;

/**
 * 管理层的通用小部件。
 *
 * 这些方法原来散在 MgmtActivity 里（4,927 行的巨石），全是"拼一个卡片 / 一行统计 / 一个胶囊按钮"
 * 这类纯构造，不碰页面状态。搬到静态方法里之后，管理层的各个面板（用户、公告、更新、合集……）
 * 都能直接用，谁都不必再往那个 Activity 里塞代码。
 *
 * 约定：c 传页面本身（Activity），p 传当前调色板，glass 是液态玻璃是否开启。
 */
public final class MgmtKit {

    private MgmtKit() {}

    /** 名片头像解码：同一个 base64 只解一次，按 96px 上限采样，避免小圆圈解一张 512 的图。 */
private static final android.util.LruCache<String, Bitmap> AV_CACHE =
            new android.util.LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) {
            return b == null ? 0 : b.getByteCount();
        }
    };

    public static Bitmap decodeAvatar(Activity c, String b64) {
        if (b64 == null || b64.length() == 0) return null;
        String key = Integer.toHexString(b64.hashCode()) + ":" + b64.length();
        Bitmap hit = AV_CACHE.get(key);
        if (hit != null && !hit.isRecycled()) return hit;
        try {
            byte[] raw = Base64.decode(b64, Base64.NO_WRAP);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            int side = Math.max(1, Math.min(o.outWidth, o.outHeight));
            int sample = 1;
            int want = Math.max(96, Ui.dp(c, 50) * 2);
            while (side / (sample * 2) >= want) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp = BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
            if (bmp != null) AV_CACHE.put(key, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public static LinearLayout.LayoutParams tileLp() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** 数字格：标签在上、数字在下。 */
    public static LinearLayout tile(Activity c, Palette p, boolean glass, String label, TextView value) {
        LinearLayout t = Ui.col(c);
        int base;
        if (SpringStyle.on(c)) base = 0x14C08A2E;
        else base = p.dark ? 0x14FFFFFF : 0x0A000000;
        t.setBackground(SpringStyle.on(c)
                ? Ui.bgStroke(c, base, 14f, SpringStyle.goldSoft(c), 1f)
                : Ui.bg(c, base, 14f));
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 9), Ui.dp(c, 10), Ui.dp(c, 9));
        TextView l = Ui.tv(c, label, 11, p.textSub, true);
        if (glass) GlassPages.legible(c, p, l);
        t.addView(l);
        if (value != null) {
            value.setTextSize(21);
            value.setPadding(0, Ui.dp(c, 2), 0, 0);
            t.addView(value);
        }
        return t;
    }

    /** 卡片容器：三套主题各用各的底。 */
    public static LinearLayout card(Activity c, Palette p, boolean glass) {
        LinearLayout box = Ui.col(c);
        box.setPadding(Ui.dp(c, 14), Ui.dp(c, 13), Ui.dp(c, 14), Ui.dp(c, 13));
        if (glass) box.setBackground(GlassStyle.panel(c, 16f));
        else if (SpringStyle.on(c)) box.setBackground(SpringStyle.panel(c, 16f));
        else box.setBackground(Ui.bg(c, p.surface, 16));
        return box;
    }

    public static TextView sectionTitle(Activity c, Palette p, boolean glass, String t) {
        TextView v = Ui.tv(c, t, 13.5f, p.text, true);
        if (glass) GlassPages.legible(c, p, v);
        if (SpringStyle.on(c)) {
            v.setTypeface(SpringStyle.typeface(c, true));
            v.setTextColor(SpringStyle.accent(c));
        }
        return v;
    }

    /** 一行「标签 —— 值 + 小字说明」，值已经是控件（异步刷新用）。 */
    public static View statRow(Activity c, Palette p, boolean glass, String label, TextView v, String sub) {
        LinearLayout box = Ui.col(c);
        box.setPadding(0, Ui.dp(c, 9), 0, Ui.dp(c, 9));
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = Ui.tv(c, label, 13, p.text, true);
        if (glass) {
            GlassPages.legible(c, p, l);
            GlassPages.legible(c, p, v);
        }
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(v);
        box.addView(row);
        TextView s = Ui.tv(c, sub, 11, p.textSub);
        s.setPadding(0, Ui.dp(c, 2), 0, 0);
        if (glass) GlassPages.legible(c, p, s);
        box.addView(s);
        return box;
    }

    /** 同上，值是纯文本。 */
    public static View stat(Activity c, Palette p, boolean glass, String label, String value, String sub) {
        LinearLayout box = Ui.col(c);
        box.setPadding(0, Ui.dp(c, 9), 0, Ui.dp(c, 9));
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = Ui.tv(c, label, 13, p.text, true);
        TextView v = Ui.tv(c, value, 20, p.primary, true);
        if (glass) {
            GlassPages.legible(c, p, l);
            GlassPages.legible(c, p, v);
        }
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(v);
        box.addView(row);
        TextView s = Ui.tv(c, sub, 11, p.textSub);
        s.setPadding(0, Ui.dp(c, 2), 0, 0);
        if (glass) GlassPages.legible(c, p, s);
        box.addView(s);
        return box;
    }

    public static View divider(Activity c, Palette p) {
        View v = new View(c);
        int col = SpringStyle.on(c) ? (0x33C08A2E) : p.divider;
        if (col == 0) col = p.dark ? 0x22FFFFFF : 0x14000000;
        v.setBackgroundColor(col);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 1))));
        return v;
    }

    public static EditText input(Activity c, Palette p, String value, String hint) {
        EditText e = new EditText(c);
        e.setTextSize(14);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        e.setHint(hint);
        e.setBackground(null);
        e.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        if (value != null && value.length() > 0) e.setText(value);
        return e;
    }

    public static LinearLayout.LayoutParams wrapLp(Activity c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 6);
        return lp;
    }

    /** 危险动作的按键：红底白字，跟普通按钮一眼分得开。 */
    public static TextView pillDanger(Activity c, Palette p, boolean glass, String text) {
        TextView t = Ui.tv(c, text, 12.5f, 0xFFFFFFFF, true);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(c, 32));
        t.setPadding(Ui.dp(c, 14), Ui.dp(c, 8), Ui.dp(c, 14), Ui.dp(c, 8));
        t.setBackground(Ui.stateBg(c, 0xFFD9483F, 0xFFB3352D, 20f));
        t.setClickable(true);
        if (glass) Ui.glassPress(c, t);
        return t;
    }

    public static TextView pill(Activity c, Palette p, boolean glass, String text, boolean primary) {
        boolean spring = SpringStyle.on(c);
        int base = primary ? p.primary : (p.dark ? 0x24FFFFFF : 0x12000000);
        int ink = primary ? (p.dark ? 0xFF07130F : 0xFFFFFFFF) : (spring ? p.text : p.textSub);
        TextView t = Ui.tv(c, text, 12.5f, ink, true);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(c, 32));
        t.setPadding(Ui.dp(c, 14), Ui.dp(c, 8), Ui.dp(c, 14), Ui.dp(c, 8));
        int pressed = Ui.mix(base, p.dark ? 0xFFFFFFFF : 0xFF000000, 0.16f);
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        android.graphics.drawable.GradientDrawable n = Ui.bg(c, base, 20f);
        android.graphics.drawable.GradientDrawable pr = Ui.bg(c, pressed, 20f);
        if (spring && !primary) {
            int gold = SpringStyle.goldSoft(c);
            n.setStroke(Math.max(1, Ui.dp(c, 1)), gold);
            pr.setStroke(Math.max(1, Ui.dp(c, 1)), gold);
        }
        sl.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, pr);
        sl.addState(new int[]{android.R.attr.state_enabled}, n);
        sl.addState(new int[0], n);
        t.setBackground(sl);
        t.setClickable(true);
        if (glass) {
            GlassPages.legible(c, p, t);
            Ui.glassPress(c, t);
        }
        return t;
    }
}
