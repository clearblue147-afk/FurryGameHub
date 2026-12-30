package com.clearblue.furrygamehub.core;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 维护中心：独立整页 + 可滚动内容，按玻璃主题、安全区、横屏和大屏一起适配。 */
public class MaintenanceActivity extends Activity implements com.clearblue.furrygamehub.ui.Refreshable {
    private Palette p;
    private LayoutCfg cfg;
    private ScrollView pageRoot;
    private GlassParallax backdropParallax;

    static void open(Activity a) {
        a.startActivity(new android.content.Intent(a, MaintenanceActivity.class));
    }

    /** 下拉刷新：这一页把自己重建一遍，数据重新读。 */
    @Override public void reload() {
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "MaintenanceActivity"); }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        AppLog.init(getApplicationContext());
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build(cfg);
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this)) {
            /* 维护中心自己也有壁纸层；从别的透明页回来时先恢复本页尺寸的全局壁纸快照。 */
            GlassWallpaperView.resync(this);
            if (pageRoot != null) GlassPageCapture.resumePage(this, pageRoot);
        }
    }

    @Override
    protected void onPause() {
        GlassPageCapture.setActive(false);
        if (backdropParallax != null) backdropParallax.stop();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !Sheet.hasVisible(this)) GlassBlur.reset(this);
    }

    @Override
    public void onConfigurationChanged(Configuration nc) {
        super.onConfigurationChanged(nc);
        if (backdropParallax != null) backdropParallax.stop();
        applyTheme();
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this, nc);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        android.view.View content = build(cfg);
        GlassPages.legibleTree(this, p, content);
        setContentView(content);
        if (backdropParallax != null) backdropParallax.start();
        if (GlassStyle.on(this) && pageRoot != null) GlassPageCapture.focus(pageRoot);
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private View build(LayoutCfg cfg) {
        boolean glass = GlassStyle.on(this);
        FrameLayout root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);

        if (glass) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            backdropParallax = new GlassParallax(this, backdrop);
        } else {
            backdropParallax = null;
        }

        BounceScrollView sv = new BounceScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        pageRoot = sv;
        if (glass) sv.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
        applySystemBarInsets(sv);

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, cfg.pad), Ui.dp(this, cfg.pad * 0.72f),
                Ui.dp(this, cfg.pad), Ui.dp(this, cfg.pad));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        if (glass) {
            head.setBackground(GlassStyle.panel(this, 22));
            head.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
            head.setMinimumHeight(Ui.dp(this, 48));
        }
        TextView back = Ui.tv(this, "◀", 16, p.primary, true);
        back.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        Ui.clickable(this, back, p, 10);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        head.addView(Ui.tv(this, L10n.tr(this, "维护中心", "維護中心", "Maintenance"), 24, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(head);
        col.addView(Ui.tv(this, L10n.tr(this,
                "搜索、网络、插件、日志、备份与自检都在这里，整页上下滑动查看。",
                "搜尋、網路、外掛、記錄、備份與自檢都在這裡，整頁上下滑動查看。",
                "Search, network, plugins, logs, backup and self-check — scroll this page."),
                13, p.textSub));
        col.addView(Ui.spacer(this, 10));

        Maintenance.fillCenter(this, p, col);
        col.addView(Ui.spacer(this, 24));

        FrameLayout contentHost = new FrameLayout(this);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int maxW = cfg.maxW > 0 ? Ui.dp(this, cfg.maxW) : screenW;
        int colW = Math.min(Math.max(1, screenW - Ui.dp(this, cfg.pad * 2)), maxW);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                colW, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;
        contentHost.addView(col, colLp);
        sv.addView(contentHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (glass) GlassPageCapture.attach(sv);
        return root;
    }

    /** 状态栏、挖孔、手势条和横屏左右安全区都让给内容，不再被页头顶住。 */
    private void applySystemBarInsets(final View v) {
        v.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                int top, bottom, left, right;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    top = bars.top;
                    bottom = bars.bottom;
                    left = bars.left;
                    right = bars.right;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                }
                view.setPadding(Math.max(0, left), Math.max(0, top),
                        Math.max(0, right), Math.max(0, bottom));
                return insets;
            }
        });
        v.requestApplyInsets();
    }
}
