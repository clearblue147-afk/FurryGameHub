package com.clearblue.furrygamehub.lite;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Small framework-only UI kit: mint palette, rounded cards, text rows and one dialog. */
final class Ui {

    private Ui() {
    }

    static final class Palette {
        final boolean dark;
        final int bg;
        final int surface;
        final int surfaceAlt;
        final int text;
        final int textSub;
        final int primary;
        final int onPrimary;
        final int divider;
        final int chipBg;
        final int okText;
        final int waitText;

        Palette(boolean dark) {
            this.dark = dark;
            if (dark) {
                bg = 0xFF0F1614;
                surface = 0xFF18211E;
                surfaceAlt = 0xFF1F2B27;
                text = 0xFFFFFFFF;
                textSub = 0xB3FFFFFF;
                primary = 0xFF57DFB8;
                onPrimary = 0xFF06201A;
                divider = 0xFF2A3733;
                chipBg = 0xFF1F2B27;
                okText = 0xFF57DFB8;
                waitText = 0xFFF0C36A;
            } else {
                bg = 0xFFF2FBF8;
                surface = 0xFFFFFFFF;
                surfaceAlt = 0xFFE4F6F0;
                text = 0xFF000000;
                textSub = 0xFF5A6B66;
                primary = 0xFF16B98C;
                onPrimary = 0xFFFFFFFF;
                divider = 0xFFD3EAE3;
                chipBg = 0xFFE4F6F0;
                okText = 0xFF0E8F6D;
                waitText = 0xFF9A6700;
            }
        }
    }

    static Palette palette(Activity a) {
        String t = a.getSharedPreferences("lite", Context.MODE_PRIVATE).getString("theme", "auto");
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return new Palette(dark);
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static TextView tv(Context c, CharSequence text, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    static GradientDrawable bg(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp);
        return d;
    }

    static GradientDrawable stroke(int fill, int strokeColor, float radiusDp) {
        GradientDrawable d = bg(fill, radiusDp);
        d.setStroke(1, strokeColor);
        return d;
    }

    static void pad(View v, int l, int t, int r, int b) {
        v.setPadding(l, t, r, b);
    }

    static void press(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.98f).scaleY(0.98f).setDuration(90).start();
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                        || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(130).start();
                }
                return false;
            }
        });
    }

    static void click(View v, final Runnable r) {
        v.setClickable(true);
        v.setFocusable(true);
        press(v);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { r.run(); }
        });
    }

    static TextView status(Activity a, Palette p, boolean reviewed) {
        TextView t = tv(a, a.getString(reviewed ? R.string.status_reviewed : R.string.status_unreviewed),
                11f, reviewed ? p.okText : p.waitText, true);
        t.setBackground(bg(p.chipBg, dp(a, 999)));
        pad(t, dp(a, 7), dp(a, 3), dp(a, 7), dp(a, 3));
        return t;
    }

    interface Choice {
        void onChoice(int index);
    }

    /** A compact text-only dialog. All colours come from the palette, so it works in light and dark. */
    static void choices(final Activity a, final Palette p, String title, String note,
                        String[] items, int selected, final Choice cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = col(a);
        box.setBackground(bg(p.surface, dp(a, 18)));
        pad(box, dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 14));

        box.addView(tv(a, title, 17f, p.text, true));
        if (!TextUtils.isEmpty(note)) {
            TextView n = tv(a, note, 12.5f, p.textSub, false);
            pad(n, 0, dp(a, 6), 0, dp(a, 4));
            box.addView(n);
        }

        for (int i = 0; i < items.length; i++) {
            final int index = i;
            TextView r = tv(a, items[i], 15f, i == selected ? p.primary : p.text, i == selected);
            r.setBackground(bg(i == selected ? p.surfaceAlt : Color.TRANSPARENT, dp(a, 10)));
            pad(r, dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(a, 5);
            box.addView(r, lp);
            click(r, new Runnable() {
                @Override public void run() {
                    d.dismiss();
                    cb.onChoice(index);
                }
            });
        }

        TextView cancel = tv(a, "×", 15f, p.textSub, false);
        cancel.setGravity(Gravity.CENTER);
        pad(cancel, 0, dp(a, 12), 0, dp(a, 4));
        click(cancel, new Runnable() { @Override public void run() { d.dismiss(); } });
        box.addView(cancel);

        ScrollView sc = new ScrollView(a);
        sc.addView(box);
        d.setContentView(sc);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.90f);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            w.setAttributes(lp);
        }
        d.show();
        if (w != null) w.setLayout(lpWidth(a), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static int lpWidth(Activity a) {
        return (int) (a.getResources().getDisplayMetrics().widthPixels * 0.90f);
    }

    /** Text page dialog for the short legal note. */
    static void textDialog(Activity a, Palette p, String title, String body) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = col(a);
        box.setBackground(bg(p.surface, dp(a, 18)));
        pad(box, dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 14));
        box.addView(tv(a, title, 17f, p.text, true));

        TextView t = tv(a, body, 13.5f, p.text, false);
        t.setLineSpacing(dp(a, 4), 1f);
        pad(t, 0, dp(a, 12), 0, dp(a, 8));
        ScrollView sc = new ScrollView(a);
        sc.addView(t);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        box.addView(sc, slp);

        TextView close = tv(a, "×", 18f, p.primary, true);
        close.setGravity(Gravity.CENTER);
        pad(close, 0, dp(a, 12), 0, 0);
        click(close, new Runnable() { @Override public void run() { d.dismiss(); } });
        box.addView(close);

        box.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.90f);
            lp.height = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.72f);
            w.setAttributes(lp);
        }
        d.show();
        if (w != null) w.setLayout(lpWidth(a), (int) (a.getResources().getDisplayMetrics().heightPixels * 0.72f));
    }

    static void toast(Activity a, CharSequence s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }
}
