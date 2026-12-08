package com.clearblue.furrygamehub.lite;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/** Home, settings and about. No plugin, download, wallpaper or other-work blocks. */
final class InfoPages {

    private InfoPages() {
    }

    static View home(final MainActivity a, Ui.Palette p, Data d) {
        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        LinearLayout root = Ui.col(a);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(a, 20), Ui.dp(a, 26), Ui.dp(a, 20), Ui.dp(a, 20));

        TextView title = Ui.tv(a, a.getString(R.string.app_name), 21, p.text, true);
        root.addView(title);
        TextView sub = Ui.tv(a, a.getString(R.string.home_sub), 12.5f, p.textSub, false);
        sub.setPadding(0, Ui.dp(a, 6), 0, 0);
        root.addView(sub);

        root.addView(space(a, 24));
        root.addView(card(a, p, R.string.home_apps, String.valueOf(d.apps.size()),
                a.getString(R.string.home_status, d.reviewed, d.unreviewed),
                new Runnable() { @Override public void run() { a.showTab(MainActivity.TAB_APPS); } }));
        root.addView(space(a, 12));
        root.addView(card(a, p, R.string.home_sites, String.valueOf(d.domestic.size() + d.foreign.size()),
                a.getString(R.string.home_sub),
                new Runnable() { @Override public void run() { a.showTab(MainActivity.TAB_SITES); } }));

        sc.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    private static View card(Activity a, Ui.Palette p, int label, String count, String note,
                             final Runnable onClick) {
        LinearLayout box = Ui.col(a);
        box.setBackground(Ui.bg(p.surface, Ui.dp(a, 16)));
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 17), Ui.dp(a, 18), Ui.dp(a, 17));
        Ui.click(box, onClick);

        LinearLayout top = Ui.row(a);
        LinearLayout names = Ui.col(a);
        names.addView(Ui.tv(a, a.getString(label), 16.5f, p.text, true));
        TextView n = Ui.tv(a, note, 12, p.textSub, false);
        n.setPadding(0, Ui.dp(a, 6), 0, 0);
        names.addView(n);
        top.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView number = Ui.tv(a, count, 27, p.primary, true);
        number.setGravity(Gravity.END);
        top.addView(number);
        box.addView(top);
        return box;
    }

    static View settings(final MainActivity a, final Ui.Palette p, final Data d) {
        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        LinearLayout root = Ui.col(a);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(a, 20), Ui.dp(a, 26), Ui.dp(a, 20), Ui.dp(a, 20));
        root.addView(Ui.tv(a, a.getString(R.string.settings_title), 24, p.text, true));
        root.addView(space(a, 18));

        LinearLayout group = group(a, p);
        group.addView(row(a, p, R.string.settings_language, languageLabel(a), new Runnable() {
            @Override public void run() { languageDialog(a, p); }
        }));
        group.addView(split(a, p));
        group.addView(row(a, p, R.string.settings_theme, themeLabel(a), new Runnable() {
            @Override public void run() { themeDialog(a, p); }
        }));
        root.addView(group);
        root.addView(space(a, 12));

        LinearLayout group2 = group(a, p);
        group2.addView(row(a, p, R.string.settings_clear_cache, "", new Runnable() {
            @Override public void run() {
                long n = clearCache(a);
                Ui.toast(a, a.getString(n > 0 ? R.string.clear_done : R.string.clear_none));
            }
        }));
        group2.addView(split(a, p));
        group2.addView(row(a, p, R.string.settings_terms, "", new Runnable() {
            @Override public void run() {
                Ui.textDialog(a, p, a.getString(R.string.terms_title), a.getString(R.string.terms_text));
            }
        }));
        group2.addView(split(a, p));
        group2.addView(row(a, p, R.string.settings_about, "", new Runnable() {
            @Override public void run() { a.showTab(MainActivity.TAB_ABOUT); }
        }));
        root.addView(group2);

        sc.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    static View about(final MainActivity a, final Ui.Palette p) {
        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        LinearLayout root = Ui.col(a);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(a, 20), Ui.dp(a, 26), Ui.dp(a, 20), Ui.dp(a, 20));
        root.addView(Ui.tv(a, a.getString(R.string.about_title), 24, p.text, true));
        root.addView(space(a, 18));

        LinearLayout first = Ui.col(a);
        first.setBackground(Ui.bg(p.surface, Ui.dp(a, 16)));
        first.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        first.addView(Ui.tv(a, a.getString(R.string.app_name), 18, p.text, true));
        TextView version = Ui.tv(a, a.getString(R.string.about_version, BuildConfig.VERSION_NAME),
                12.5f, p.textSub, false);
        version.setPadding(0, Ui.dp(a, 6), 0, 0);
        first.addView(version);
        TextView lite = Ui.tv(a, a.getString(R.string.about_lite), 13.5f, p.text, false);
        lite.setPadding(0, Ui.dp(a, 14), 0, 0);
        lite.setLineSpacing(Ui.dp(a, 3), 1f);
        first.addView(lite);
        root.addView(first);

        root.addView(space(a, 12));
        LinearLayout second = Ui.col(a);
        second.setBackground(Ui.bg(p.surface, Ui.dp(a, 16)));
        second.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        second.addView(body(a, p, a.getString(R.string.about_data)));
        second.addView(body(a, p, a.getString(R.string.about_disclaimer)));
        second.addView(body(a, p, a.getString(R.string.about_privacy)));
        second.addView(body(a, p, a.getString(R.string.about_license)));
        root.addView(second);

        sc.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    private static TextView body(Activity a, Ui.Palette p, String s) {
        TextView t = Ui.tv(a, s, 13, p.textSub, false);
        t.setLineSpacing(Ui.dp(a, 3), 1f);
        t.setPadding(0, 0, 0, Ui.dp(a, 12));
        return t;
    }

    private static LinearLayout group(Activity a, Ui.Palette p) {
        LinearLayout g = Ui.col(a);
        g.setBackground(Ui.bg(p.surface, Ui.dp(a, 16)));
        return g;
    }

    private static View row(Activity a, Ui.Palette p, int label, String value, final Runnable onClick) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(a, 16), Ui.dp(a, 15), Ui.dp(a, 16), Ui.dp(a, 15));
        Ui.click(r, onClick);
        TextView l = Ui.tv(a, a.getString(label), 15, p.text, false);
        r.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && value.length() > 0) {
            TextView v = Ui.tv(a, value, 13, p.primary, false);
            v.setGravity(Gravity.END);
            r.addView(v);
        } else {
            TextView chevron = Ui.tv(a, "›", 18, p.primary, true);
            chevron.setGravity(Gravity.END);
            r.addView(chevron);
        }
        return r;
    }

    private static View split(Activity a, Ui.Palette p) {
        View v = new View(a);
        v.setBackgroundColor(p.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = Ui.dp(a, 16);
        lp.rightMargin = Ui.dp(a, 16);
        v.setLayoutParams(lp);
        return v;
    }

    private static View space(Activity a, int dp) {
        View v = new View(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, Ui.dp(a, dp)));
        return v;
    }

    private static String languageLabel(Activity a) {
        String lang = a.getSharedPreferences("lite", Context.MODE_PRIVATE).getString("lang", "zh");
        if ("en".equals(lang)) return a.getString(R.string.lang_en);
        if ("tw".equals(lang)) return a.getString(R.string.lang_zh_tw);
        return a.getString(R.string.lang_zh_cn);
    }

    private static String themeLabel(Activity a) {
        String theme = a.getSharedPreferences("lite", Context.MODE_PRIVATE).getString("theme", "auto");
        if ("dark".equals(theme)) return a.getString(R.string.theme_dark);
        if ("light".equals(theme)) return a.getString(R.string.theme_light);
        return a.getString(R.string.theme_auto);
    }

    private static void languageDialog(final MainActivity a, Ui.Palette p) {
        String[] labels = {a.getString(R.string.lang_zh_cn), a.getString(R.string.lang_zh_tw),
                a.getString(R.string.lang_en)};
        String[] codes = {"zh", "tw", "en"};
        String cur = a.getSharedPreferences("lite", Context.MODE_PRIVATE).getString("lang", "zh");
        int selected = 0;
        for (int i = 0; i < codes.length; i++) if (codes[i].equals(cur)) selected = i;
        final String[] values = codes;
        Ui.choices(a, p, a.getString(R.string.settings_language), null, labels, selected,
                new Ui.Choice() {
                    @Override public void onChoice(int index) {
                        a.getSharedPreferences("lite", Context.MODE_PRIVATE).edit()
                                .putString("lang", values[index]).apply();
                        a.recreate();
                    }
                });
    }

    private static void themeDialog(final MainActivity a, Ui.Palette p) {
        String[] labels = {a.getString(R.string.theme_auto), a.getString(R.string.theme_light),
                a.getString(R.string.theme_dark)};
        String[] codes = {"auto", "light", "dark"};
        String cur = a.getSharedPreferences("lite", Context.MODE_PRIVATE).getString("theme", "auto");
        int selected = 0;
        for (int i = 0; i < codes.length; i++) if (codes[i].equals(cur)) selected = i;
        final String[] values = codes;
        Ui.choices(a, p, a.getString(R.string.settings_theme), null, labels, selected,
                new Ui.Choice() {
                    @Override public void onChoice(int index) {
                        a.getSharedPreferences("lite", Context.MODE_PRIVATE).edit()
                                .putString("theme", values[index]).apply();
                        a.recreate();
                    }
                });
    }

    private static long clearCache(Activity a) {
        long n = wipe(a.getCacheDir());
        try {
            if (a.getExternalCacheDir() != null) n += wipe(a.getExternalCacheDir());
        } catch (Throwable ignored) {
        }
        return n;
    }

    private static long wipe(File f) {
        if (f == null) return 0;
        long n = 0;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) n += wipe(k);
        } else {
            n = f.length();
            f.delete();
        }
        return n;
    }
}
