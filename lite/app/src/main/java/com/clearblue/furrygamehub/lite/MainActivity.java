package com.clearblue.furrygamehub.lite;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

public class MainActivity extends Activity {

    public static final int TAB_HOME = 0;
    public static final int TAB_APPS = 1;
    public static final int TAB_SITES = 2;
    public static final int TAB_SETTINGS = 3;
    public static final int TAB_ABOUT = 4;

    private Ui.Palette p;
    private Data data;
    private FrameLayout content;
    private LinearLayout nav;
    private TextView[] navItems;
    private int tab = TAB_HOME;

    @Override
    protected void attachBaseContext(Context base) {
        String lang = base.getSharedPreferences("lite", MODE_PRIVATE).getString("lang", "zh");
        Locale locale;
        if ("en".equals(lang)) locale = new Locale("en", "US");
        else if ("tw".equals(lang)) locale = Locale.TRADITIONAL_CHINESE;
        else locale = Locale.SIMPLIFIED_CHINESE;
        Locale.setDefault(locale);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        p = Ui.palette(this);
        paintWindow();

        try {
            data = Data.load(this);
        } catch (Throwable t) {
            TextView err = Ui.tv(this, t.toString(), 13, p.text, false);
            err.setPadding(Ui.dp(this, 20), Ui.dp(this, 40), Ui.dp(this, 20), Ui.dp(this, 20));
            setContentView(err);
            return;
        }

        LinearLayout root = Ui.col(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(p.bg);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View line = new View(this);
        line.setBackgroundColor(p.divider);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        nav = Ui.row(this);
        nav.setBackgroundColor(p.surface);
        nav.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        root.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 58)));

        int[] labels = {R.string.nav_home, R.string.nav_apps, R.string.nav_sites,
                R.string.nav_settings, R.string.nav_about};
        navItems = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView item = Ui.tv(this, getString(labels[i]), 12.5f, p.textSub, false);
            item.setGravity(Gravity.CENTER);
            navItems[i] = item;
            nav.addView(item, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            final int index = i;
            Ui.click(item, new Runnable() {
                @Override public void run() { showTab(index); }
            });
        }

        setContentView(root);
        showTab(TAB_HOME);
    }

    private void paintWindow() {
        Window w = getWindow();
        w.setStatusBarColor(p.bg);
        w.setNavigationBarColor(p.bg);
        int flags = w.getDecorView().getSystemUiVisibility();
        if (!p.dark) {
            if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    public void showTab(int index) {
        tab = index;
        View page;
        switch (index) {
            case TAB_APPS: page = new AppsPage(this, p, data).build(); break;
            case TAB_SITES: page = new SitesPage(this, p, data).build(); break;
            case TAB_SETTINGS: page = InfoPages.settings(this, p, data); break;
            case TAB_ABOUT: page = InfoPages.about(this, p); break;
            default: page = InfoPages.home(this, p, data); break;
        }
        content.removeAllViews();
        content.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.setAlpha(0f);
        page.setTranslationY(Ui.dp(this, 6));
        page.animate().alpha(1f).translationY(0f).setDuration(160).start();
        updateNav();
    }

    private void updateNav() {
        if (navItems == null) return;
        for (int i = 0; i < navItems.length; i++) {
            boolean on = i == tab;
            navItems[i].setTextColor(on ? p.primary : p.textSub);
            navItems[i].setTypeface(navItems[i].getTypeface(),
                    on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            navItems[i].animate().scaleX(on ? 1.04f : 1f).scaleY(on ? 1.04f : 1f)
                    .setDuration(140).start();
        }
    }

    public Ui.Palette palette() { return p; }

    public Data data() { return data; }

    @Override
    public void onBackPressed() {
        if (tab != TAB_HOME) showTab(TAB_HOME);
        else super.onBackPressed();
    }
}
