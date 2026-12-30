package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 关于：从「个人 → 关于 FurryGameHub」进来的独立页。
 * 底部导航最后一项改成「个人」以后，关于不再是栏目，而是一层可返回的子页。
 */
public class AboutActivity extends Activity implements Pages.Host {

    private Palette p;
    private FrameLayout root;
    private FrameLayout host;
    private TextView back;
    private boolean built;
    /** 玻璃：壁纸层 + 视差；页面内容由 PageAbout 自己的滚动区承载。 */
    private GlassParallax parallax;
    private FrameLayout backdrop;
    private PageAbout page;
    private View scroller;

    public static void open(Activity from) {
        from.startActivity(new Intent(from, AboutActivity.class));
    }

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashLog.install(getApplicationContext());
        AppLog.init(getApplicationContext());
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        String theme = LocaleHelper.theme(this);
        boolean dark = "dark".equals(theme) || (!"light".equals(theme) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);

        root = new FrameLayout(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (GlassStyle.on(this)) {
            /* 二级页要自己铺壁纸：主界面那层壁纸不会跟着 Activity 过来。 */
            backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            parallax = new GlassParallax(this, backdrop);
        }
        host = new FrameLayout(this);
        root.addView(host, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        GlassPages.legibleTree(this, p, root);
        setContentView(root);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);

        /* 页面内容等系统栏尺寸出来再建：页头是按 SystemBars.top() 让位的，
           先建会顶到状态栏里，等 insets 到了又不会再排一次。 */
        SystemBars.reset();
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top, bottom, left, right;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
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
                SystemBars.set(top, bottom, left, right);
                if (!built) {
                    built = true;
                    v.post(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) buildPage();
                        }
                    });
                } else if (back != null) {
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) back.getLayoutParams();
                    lp.topMargin = SystemBars.top() + Ui.dp(AboutActivity.this, 14);
                    back.setLayoutParams(lp);
                }
                return insets;
            }
        });
        com.clearblue.furrygamehub.ui.Bars.edgeToEdge(getWindow());
        root.requestApplyInsets();
        /* 少数 ROM 不派发 insets 也要有内容，兜底 300ms 后强制建一次。 */
        root.postDelayed(new Runnable() {
            @Override public void run() {
                if (!built && !isFinishing()) {
                    built = true;
                    buildPage();
                }
            }
        }, 300);
    }

    private boolean isDark() {
        String theme = LocaleHelper.theme(this);
        return "dark".equals(theme) || (!"light".equals(theme) && Palette.systemDark(this));
    }

    private void buildPage() {
        if (host.getChildCount() > 0) return;
        LayoutCfg cfg = LayoutCfg.compute(this);
        page = new PageAbout(this, p, cfg, this);
        host.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        /* 独立页里没有底栏，底部只让出导航栏；否则滚到底还会多一大块空白，像被弹回去。 */
        page.fitStandalone();
        scroller = page.scroller();
        if (GlassStyle.on(this) && scroller != null) {
            scroller.setTag(R.id.tag_glass_page_root, Boolean.TRUE);
            GlassPageCapture.attach(scroller);
        }

        /* 返回：左上角一颗小圆按钮，压在页面上，不挡标题。 */
        back = Ui.tv(this, "‹", 22, p.text, true);
        back.setGravity(Gravity.CENTER);
        /* 返回键：薄荷用半透明圆胶囊，玻璃用玻璃行，新春用宣纸小方片（不再在宣纸上贴一颗白圆） */
        back.setBackground(SpringStyle.on(this) ? SpringStyle.fill(this, SpringStyle.chip(this), 2)
                : GlassStyle.on(this) ? GlassStyle.row(this, p.primary)
                : (isDark() ? Ui.bg(this, 0xFF1A1B1C, 20) : Ui.bg(this, 0xFFFFFFFF, 20)));
        back.setContentDescription(L10n.tr(this, "返回", "返回", "Back"));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        blp.gravity = Gravity.TOP | Gravity.END;
        blp.topMargin = SystemBars.top() + Ui.dp(this, 14);
        blp.rightMargin = Ui.dp(this, 16);
        root.addView(back, blp);

        /* 首帧是在玻璃卡还没定尺寸、壁纸还没解码完的时候拍的，抓到的是半张帧，
           于是刚进页面卡片里是拉长的条纹；等真正画完再重拍一次，点一下或切后台能恢复正是这个原因。 */
        if (GlassStyle.on(this)) {
            host.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    try { host.getViewTreeObserver().removeOnPreDrawListener(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AboutActivity"); }
                    recapture(page);
                    return true;
                }
            });
        }
    }

    /** 画完一帧后补拍：先一帧、再 240ms 各一次，壁纸解码慢也能追上。 */
    private void recapture(final PageAbout page) {
        if (page == null) return;
        page.postDelayed(new Runnable() {
            @Override public void run() {
                if (isFinishing()) return;
                GlassPageCapture.resumePage(AboutActivity.this, page.scroller());
            }
        }, 48);
        page.postDelayed(new Runnable() {
            @Override public void run() {
                if (isFinishing()) return;
                GlassPageCapture.resumePage(AboutActivity.this, page.scroller());
            }
        }, 240);
        page.postDelayed(new Runnable() {
            @Override public void run() {
                if (isFinishing()) return;
                GlassPageCapture.resumePage(AboutActivity.this, page.scroller());
            }
        }, 800);
    }

    @Override protected void onResume() {
        super.onResume();
        if (parallax != null) parallax.start();
        if (GlassStyle.on(this) && scroller != null) {
            GlassWallpaperView.resync(this);
            GlassPageCapture.resumePage(this, scroller);
        }
        /* 从别的栏目跳回来时 SystemBars 可能被别的窗口改过，重新问一次。 */
        if (root != null) root.requestApplyInsets();
    }

    @Override protected void onPause() {
        if (parallax != null) parallax.stop();
        if (GlassStyle.on(this)) GlassPageCapture.setActive(false);
        super.onPause();
    }

    /** 关于页里偶尔会指向别的栏目，切回主界面并落到目标页。 */
    @Override public void openTab(int index) {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(MainActivity.EXTRA_TAB, index);
        startActivity(i);
        finish();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
